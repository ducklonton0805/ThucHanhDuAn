"""Nhập CTĐT theo snapshot chính thức. Chạy lặp lại không tạo bản ghi trùng."""

import sys, json, time, collections
from pathlib import Path

ROOT = Path(__file__).resolve().parent
import database_sqlserver as db


def resolve_records(records):
    """Application identity correction requested 2026-12-08; keep the source snapshot untouched."""
    if any(row["code"] == "COMP107" and row["name"] != "Tiếng Việt thực hành" for row in records):
        raise ValueError("COMP107 is already assigned to a different course")
    result = []
    for record in records:
        row = dict(record)
        if row["code"] == "COMP106" and row["name"] == "Tiếng Việt thực hành":
            row["code"] = "COMP107"
        result.append(row)
    return result


def import_curriculum(path):
    payload = json.loads(Path(path).read_text(encoding="utf-8-sig"))
    records = resolve_records(payload["records"])
    assert {r["row"] for r in records} == set(range(1, 73))
    grouped = collections.defaultdict(list)
    for r in records:
        grouped[r["code"]].append(r)
    assert len(records) == 75 and len(grouped) == 75
    conn = db.connect_raw()
    try:
        cur = conn.cursor()
        snapshot = ROOT / "data/backups" / ("before-import-" + str(time.time_ns()) + ".json")
        if not snapshot.exists():

            def rows(sql):
                result = conn.cursor().execute(sql)
                return [dict(zip([x[0] for x in result.description], r)) for r in result.fetchall()]

            snapshot.parent.mkdir(parents=True, exist_ok=True)
            snapshot.write_text(
                json.dumps(
                    {
                        "courses": rows("SELECT * FROM courses"),
                        "settings": rows("SELECT * FROM settings"),
                    },
                    ensure_ascii=False,
                    indent=2,
                ),
                encoding="utf8",
            )
        cur.execute((ROOT / "schema.sql").read_text(encoding="utf-8-sig"))
        while cur.nextset():
            pass
        version = payload["version"]
        cur.execute(
            """MERGE curricula AS t USING(SELECT ? code) AS s ON t.code=s.code
            WHEN MATCHED THEN UPDATE SET title=?,major_code=?,published_date=?,source_url=?,source_sha256=?,
            required_credits=?,duration_years=?,structure_json=?,source_text=?,imported_at=?
            WHEN NOT MATCHED THEN INSERT(code,title,major_code,published_date,source_url,source_sha256,
            required_credits,duration_years,structure_json,source_text,imported_at) VALUES(?,?,?,?,?,?,?,?,?,?,?);""",
            [version]
            + [
                payload["title"],
                payload["major_code"],
                payload["source_date"],
                payload["source_url"],
                payload["sha256"],
                payload["required_credits"],
                payload["duration_years"],
                json.dumps(payload["structure"], ensure_ascii=False),
                payload["overview"],
                int(time.time()),
            ]
            + [
                version,
                payload["title"],
                payload["major_code"],
                payload["source_date"],
                payload["source_url"],
                payload["sha256"],
                payload["required_credits"],
                payload["duration_years"],
                json.dumps(payload["structure"], ensure_ascii=False),
                payload["overview"],
                int(time.time()),
            ],
        )
        cur.execute("DELETE FROM course_prerequisites WHERE program_code=?", version)
        cur.execute("DELETE FROM curriculum_entries WHERE program_code=?", version)
        cur.execute("DELETE FROM curriculum_issues WHERE program_code=?", version)
        for code, rs in grouped.items():
            row = rs[0]
            ambiguity = len({r["name"] for r in rs}) > 1
            name = " / ".join(dict.fromkeys(r["name"] for r in rs))
            note = (
                "Mã bị trùng tên trên trang nguồn, cần xác minh trước khi áp dụng quy tắc."
                if ambiguity
                else (
                    "Dòng tiên quyết liệt kê nhiều mã thuộc các định hướng, cần xác minh logic."
                    if row["row"] == 50
                    else ""
                )
            )
            if code == "COMP107":
                note += " Mã ứng dụng COMP107 theo yêu cầu; mã COMP106 trên nguồn trùng với Nhập môn Khoa học máy tính."
            if row["row"] == 18:
                note += " Dòng 18 gộp ba lựa chọn; giữ nguyên dữ liệu gốc để đối chiếu."
            if row["row"] == 71:
                note += " Một trong các lựa chọn chuyên đề tốt nghiệp, không cộng cả hai."
            review = int(ambiguity or row["row"] == 50)
            category = row["group"]
            desc = (
                "Khối kiến thức: "
                + row["group"]
                + ". Quy tắc chọn theo nguồn: "
                + row["selection"]
                + "."
            )
            current = cur.execute(
                "SELECT name,source_program FROM courses WHERE code=?", code
            ).fetchone()
            if current and current[1] is None and current[0] != name:
                raise RuntimeError("Mã đã được dùng cho dữ liệu khác: " + code)
            if current:
                cur.execute(
                    """UPDATE courses SET name=?,credits=?,category=?,description=?,prerequisite=NULL,
                    source_program=?,source_note=?,review_required=?,counts_toward_degree=?,active=1 WHERE code=?""",
                    name,
                    row["credits"],
                    category,
                    desc,
                    version,
                    note,
                    review,
                    int(row["counts_toward_degree"]),
                    code,
                )
            else:
                cur.execute(
                    """INSERT INTO courses(code,name,credits,category,description,source_program,source_note,
                    review_required,counts_toward_degree) VALUES(?,?,?,?,?,?,?,?,?)""",
                    code,
                    name,
                    row["credits"],
                    category,
                    desc,
                    version,
                    note,
                    review,
                    int(row["counts_toward_degree"]),
                )
        for row in records:
            cur.execute(
                """INSERT INTO curriculum_entries VALUES(?,?,?,?,?,?,?,?,?)""",
                version,
                row["row"],
                row["variant"],
                row["code"],
                row["name"],
                row["credits"],
                row["group"],
                row["selection"],
                json.dumps(row["raw"], ensure_ascii=False),
            )
            for prior in row["prerequisites"]:
                cur.execute(
                    """IF NOT EXISTS(SELECT 1 FROM course_prerequisites WHERE program_code=? AND course_code=? AND prerequisite_code=?)
                    INSERT INTO course_prerequisites VALUES(?,?,?,?)""",
                    version,
                    row["code"],
                    prior,
                    version,
                    row["code"],
                    prior,
                    int(row["row"] == 50),
                )
            # Legacy single-reference field remains for older clients; full list is in the relation table.
            if row["prerequisites"]:
                cur.execute(
                    "UPDATE courses SET prerequisite=? WHERE code=?",
                    row["prerequisites"][0],
                    row["code"],
                )
        for index, issue in enumerate(payload["issues"], 1):
            cur.execute(
                "INSERT INTO curriculum_issues VALUES(?,?,?)",
                version,
                index,
                json.dumps(issue, ensure_ascii=False),
            )
        cur.execute(
            "UPDATE settings SET value=? WHERE [key]='required_credits'",
            payload["required_credits"],
        )
        actual = cur.execute(
            "SELECT COUNT(*) FROM courses WHERE source_program=?", version
        ).fetchone()[0]
        entries = cur.execute(
            "SELECT COUNT(*) FROM curriculum_entries WHERE program_code=?", version
        ).fetchone()[0]
        edges = cur.execute(
            "SELECT COUNT(*) FROM course_prerequisites WHERE program_code=?", version
        ).fetchone()[0]
        assert (actual, entries, edges) == (75, 75, 46), (actual, entries, edges)
        conn.commit()
        report = {
            "database": db.DATABASE,
            "program": version,
            "source_url": payload["source_url"],
            "source_sha256": payload["sha256"],
            "numbered_rows": 72,
            "source_entries": entries,
            "unique_courses": actual,
            "code_resolutions": [
                {
                    "source_code": "COMP106",
                    "course": "Tiếng Việt thực hành",
                    "application_code": "COMP107",
                }
            ],
            "prerequisite_links": edges,
            "credits_required": 125,
            "issues": payload["issues"],
            "physical_education_and_defense_counted": False,
        }
        (ROOT / "data").mkdir(exist_ok=True)
        (ROOT / "data/import-report.json").write_text(
            json.dumps(report, ensure_ascii=False, indent=2), encoding="utf8"
        )
        return report
    except Exception:
        conn.rollback()
        raise
    finally:
        conn.close()


if __name__ == "__main__":
    path = Path(sys.argv[1]) if len(sys.argv) > 1 else ROOT / "seed/curriculum.json"
    print(json.dumps(import_curriculum(path), ensure_ascii=True))
