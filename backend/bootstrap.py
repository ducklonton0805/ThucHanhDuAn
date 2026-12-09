"""Initialize the local development dataset shipped with the repository.

Only --development creates the documented shared local accounts. Existing accounts,
passwords, grades and plans are never reset. Runtime/private backups are not inputs.
"""

import argparse
import json
import time
from pathlib import Path
import server
import import_curriculum

SEED = Path(__file__).with_name("seed")


def development_setup():
    server.storage.create_database()
    with server.database() as conn:
        conn.executescript(None)
        if not conn.execute("SELECT 1 FROM users WHERE username='admin'").fetchone():
            conn.execute(
                "INSERT INTO users(username,name,password_hash,role,must_change,cohort) VALUES(?,?,?,'admin',0,?)",
                ("admin", "Quản trị HNUE", server.password_hash("admin123"), "K73"),
            )
        program = json.loads((SEED / "curriculum.json").read_text(encoding="utf-8-sig"))["version"]
        imported = conn.execute(
            "SELECT COUNT(*) FROM courses WHERE source_program=?", (program,)
        ).fetchone()[0]
    if not imported:
        import_curriculum.import_curriculum(SEED / "curriculum.json")

    payload = json.loads((SEED / "students.json").read_text(encoding="utf-8"))
    created = {}
    with server.database() as conn:
        for profile in payload["students"]:
            username = profile["username"]
            if conn.execute("SELECT 1 FROM users WHERE username=?", (username,)).fetchone():
                continue
            uid = conn.execute(
                "INSERT INTO users(username,name,password_hash,role,must_change,major,cohort) VALUES(?,?,?,'student',0,?,?)",
                (
                    username,
                    profile["name"],
                    server.password_hash(username),
                    profile["major"],
                    profile["cohort"],
                ),
            ).lastrowid
            created[username] = uid
            for row in profile["grades"]:
                total = server.course_score(
                    row["attendance_score"], row["midterm_score"], row["final_score"]
                )
                conn.execute(
                    "INSERT INTO grades(student_id,course_code,term,score,attendance_score,midterm_score,final_score) VALUES(?,?,?,?,?,?,?)",
                    (
                        uid,
                        row["course_code"],
                        row["term"],
                        total,
                        row["attendance_score"],
                        row["midterm_score"],
                        row["final_score"],
                    ),
                )
        uid = created.get("sv01")
        if uid is not None:
            now = int(time.time())
            for name, code in (
                ("Kế hoạch học kỳ tiếp theo", "COMP306"),
                ("Kế hoạch cân bằng", "COMM107"),
            ):
                pid = conn.execute(
                    "INSERT INTO plans(student_id,name,goal,updated) VALUES(?,?,?,?)",
                    (uid, name, "Sắp xếp học phần theo từng học kỳ.", now),
                ).lastrowid
                conn.execute(
                    "INSERT INTO plan_items(plan_id,course_code,term) VALUES(?,?,?)", (pid, code, 4)
                )
            for title, response in (
                ("Hỗ trợ đăng ký học phần", ""),
                ("Xác nhận kế hoạch", "Đã kiểm tra kế hoạch học tập."),
            ):
                conn.execute(
                    "INSERT INTO requests(student_id,title,message,response,status,created) VALUES(?,?,?,?,?,?)",
                    (
                        uid,
                        title,
                        "Nhờ nhà trường hỗ trợ kiểm tra kế hoạch học tập.",
                        response,
                        "Đã phản hồi" if response else "Chờ phản hồi",
                        now,
                    ),
                )
            if not conn.execute("SELECT 1 FROM notifications").fetchone():
                conn.execute(
                    "INSERT INTO notifications(title,body,created) VALUES(?,?,?)",
                    (
                        "Lịch học kỳ mới",
                        "Sinh viên kiểm tra kết quả học tập và chuẩn bị kế hoạch học kỳ tiếp theo.",
                        now,
                    ),
                )
    return {
        "database": server.storage.DATABASE,
        "new_students": sorted(created),
        "curriculum_imported": not bool(imported),
    }


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument(
        "--development",
        action="store_true",
        help="Create local development accounts and seed curriculum/grades; never use on a public deployment.",
    )
    args = parser.parse_args()
    if args.development:
        print(json.dumps(development_setup(), ensure_ascii=False))
    else:
        server.initialize()
        print("Schema ready; existing accounts and data preserved.")


if __name__ == "__main__":
    main()
