"""Máy chủ HNUE cục bộ. API cục bộ dùng SQL Server qua pyodbc."""

import argparse
import hashlib
import hmac
import json
import os
import secrets
import sys
import threading
import time
from contextlib import contextmanager
from http.server import BaseHTTPRequestHandler, ThreadingHTTPServer
from pathlib import Path

ROOT = Path(__file__).resolve().parent
import database_sqlserver as storage
from academic import (
    course_score,
    grade_scale,
    grade_result,
    summarize_grades,
    course_learning_results,
    course_study_group,
)

DATABASE_LOCK = threading.RLock()
LOGIN_ATTEMPTS = {}


@contextmanager
def database():
    conn = storage.connect()
    try:
        with conn:
            yield conn
    finally:
        conn.close()


def password_hash(password):
    salt = secrets.token_bytes(16)
    value = hashlib.scrypt(password.encode(), salt=salt, n=16384, r=8, p=1)
    return salt.hex() + ":" + value.hex()


def verify_password(password, encoded):
    salt, digest = encoded.split(":")
    result = hashlib.scrypt(password.encode(), salt=bytes.fromhex(salt), n=16384, r=8, p=1)
    return hmac.compare_digest(result.hex(), digest)


def initialize():
    storage.create_database()
    with database() as conn:
        conn.executescript(None)
        if not conn.execute("SELECT 1 FROM users WHERE role='admin'").fetchone():
            password = os.environ.get("HNUE_ADMIN_PASSWORD", "")
            if len(password) < 10:
                raise RuntimeError(
                    "Đặt HNUE_ADMIN_PASSWORD ít nhất 10 ký tự để cấp admin đầu tiên."
                )
            conn.execute(
                "INSERT INTO users(username,name,password_hash,role) VALUES(?,?,?,'admin')",
                ("admin", "Quản trị HNUE", password_hash(password)),
            )


class ApiError(Exception):
    def __init__(self, status, message):
        self.status, self.message = status, message


def require(condition, message, status=400):
    if not condition:
        raise ApiError(status, message)


def text(body, key, maximum=300, required=True):
    value = body.get(key, "")
    require(isinstance(value, str), "Trường " + key + " phải là chuỗi.")
    value = value.strip()
    require((bool(value) or not required) and len(value) <= maximum, "Kiểm tra trường " + key + ".")
    return value


def number(body, key, lower, upper, integer=False):
    value = body.get(key)
    require(
        type(value) in (int, float) and lower <= value <= upper, "Giá trị " + key + " không hợp lệ."
    )
    if integer:
        require(int(value) == value, "Trường " + key + " cần số nguyên.")
        return int(value)
    return value


def audit(conn, user, action, target):
    conn.execute(
        "INSERT INTO audit(actor_id,action,object_id,created) VALUES(?,?,?,?)",
        (user["id"], action, str(target), int(time.time())),
    )


def notification_unread_count(conn, user_id):
    return conn.execute(
        "SELECT COUNT(*) FROM notifications n LEFT JOIN notification_reads r "
        "ON r.notification_id=n.id AND r.user_id=? WHERE r.notification_id IS NULL",
        (user_id,),
    ).fetchone()[0]


def public_user(row):
    return {
        key: row[key]
        for key in (
            "id",
            "username",
            "name",
            "role",
            "active",
            "must_change",
            "email",
            "phone",
            "major",
            "cohort",
        )
    }


def settings(conn):
    return {row["key"]: row["value"] for row in conn.execute("SELECT * FROM settings")}


def student_grades(conn, student_id):
    return [
        grade_result(dict(r))
        for r in conn.execute(
            "SELECT g.*,c.name,c.credits,c.counts_toward_degree FROM grades g JOIN courses c ON c.code=g.course_code "
            "WHERE g.student_id=? ORDER BY term,course_code",
            (student_id,),
        )
    ]


def prerequisites(conn, course):
    rows = [
        dict(row)
        for row in conn.execute(
            "SELECT prerequisite_code,review_required FROM course_prerequisites WHERE course_code=? ORDER BY prerequisite_code",
            (course["code"],),
        )
    ]
    if not rows and course.get("prerequisite"):
        rows = [{"prerequisite_code": course["prerequisite"], "review_required": 0}]
    return rows


def catalog(conn, student_id=None):
    learning = (
        course_learning_results(student_grades(conn, student_id)) if student_id is not None else {}
    )
    # Read the relation once instead of one SQL round trip for every course.
    prerequisite_map = {}
    for row in conn.execute(
        "SELECT course_code,prerequisite_code,review_required FROM course_prerequisites ORDER BY course_code,prerequisite_code"
    ):
        prerequisite_map.setdefault(row["course_code"], []).append(
            {"prerequisite_code": row["prerequisite_code"], "review_required": row["review_required"]}
        )
    result = []
    for row in list(conn.execute("SELECT * FROM courses WHERE active=1 ORDER BY code")):
        item = dict(row)
        item["prerequisites"] = prerequisite_map.get(item["code"], [])
        if not item["prerequisites"] and item.get("prerequisite"):
            item["prerequisites"] = [{"prerequisite_code": item["prerequisite"], "review_required": 0}]
        item["study_group"] = course_study_group(item)
        if student_id is not None:
            item.update(
                learning.get(
                    item["code"],
                    {
                        "learning_status": "not_taken",
                        "best_score": None,
                        "result_term": None,
                        "best_letter_grade": None,
                        "best_grade_point": None,
                    },
                )
            )
        result.append(item)
    return result


def plan_details(conn, plan):
    result = dict(plan)
    result["items"] = [
        dict(row)
        for row in conn.execute(
            "SELECT i.course_code,i.term,c.name,c.credits,c.prerequisite FROM plan_items i "
            "JOIN courses c ON c.code=i.course_code WHERE plan_id=? ORDER BY term,c.name",
            (plan["id"],),
        )
    ]
    passed = {
        r[0]
        for r in conn.execute(
            "SELECT course_code FROM grades WHERE student_id=? AND score>=4", (plan["student_id"],)
        )
    }
    placements = {item["course_code"]: item["term"] for item in result["items"]}
    warnings = []
    totals = {}
    for item in result["items"]:
        totals[item["term"]] = totals.get(item["term"], 0) + item["credits"]
        course = dict(
            conn.execute("SELECT * FROM courses WHERE code=?", (item["course_code"],)).fetchone()
        )
        if course["review_required"]:
            warnings.append(
                item["course_code"]
                + ": dữ liệu nguồn cần xác minh. "
                + (course["source_note"] or "")
            )
        for link in prerequisites(conn, course):
            prior = link["prerequisite_code"]
            if link["review_required"]:
                warnings.append(
                    item["course_code"] + ": cần xác minh điều kiện " + prior + " theo nguồn."
                )
            elif prior not in passed and (
                prior not in placements or placements[prior] >= item["term"]
            ):
                warnings.append(item["course_code"] + " cần đạt " + prior + " ở kỳ trước.")
    limit = settings(conn)["credit_limit"]
    warnings += [
        f"Kỳ {term} có {total} tín chỉ, vượt mức {limit}."
        for term, total in totals.items()
        if total > limit
    ]
    result["warnings"], result["total_credits"] = warnings, sum(totals.values())
    return result


def owned(conn, table, identity, user):
    require(table in ("plans", "requests"), "Đối tượng không hợp lệ.")
    row = conn.execute("SELECT * FROM " + table + " WHERE id=?", (identity,)).fetchone()
    require(row is not None, "Không tìm thấy dữ liệu.", 404)
    require(
        user["role"] == "admin" or row["student_id"] == user["id"], "Không có quyền truy cập.", 403
    )
    return row


class Handler(BaseHTTPRequestHandler):
    server_version = "HNUE"

    def log_message(self, format, *args):
        pass

    def respond(self, status, data):
        payload = json.dumps(data, ensure_ascii=False).encode()
        self.send_response(status)
        self.send_header("Content-Type", "application/json; charset=utf-8")
        self.send_header("Content-Length", str(len(payload)))
        self.send_header("Cache-Control", "no-store")
        self.send_header("X-Content-Type-Options", "nosniff")
        self.end_headers()
        self.wfile.write(payload)

    def do_GET(self):
        self.handle_api("GET")

    def do_POST(self):
        self.handle_api("POST")

    def handle_api(self, method):
        try:
            body = {}
            if method == "POST":
                size = int(self.headers.get("Content-Length", "0"))
                require(0 < size <= 65536, "Yêu cầu quá lớn hoặc rỗng.", 413)
                body = json.loads(self.rfile.read(size))
                require(isinstance(body, dict), "Cần dữ liệu JSON object.")
            path = self.path.split("?")[0].rstrip("/")
            with DATABASE_LOCK, database() as conn:
                if path == "/api/login" and method == "POST":
                    result = self.login(conn, body)
                elif path == "/api/health" and method == "GET":
                    result = {"status": "ok"}
                else:
                    raw = self.headers.get("Authorization", "").removeprefix("Bearer ")
                    token_hash = hashlib.sha256(raw.encode()).hexdigest()
                    user = conn.execute(
                        "SELECT u.* FROM users u JOIN sessions s ON u.id=s.user_id "
                        "WHERE s.token_hash=? AND s.expires>? AND u.active=1",
                        (token_hash, int(time.time())),
                    ).fetchone()
                    require(user is not None, "Phiên hết hạn. Đăng nhập lại.", 401)
                    require(
                        not user["must_change"]
                        or path in ("/api/password", "/api/logout", "/api/me"),
                        "Đổi mật khẩu được cấp trước khi tiếp tục.",
                        403,
                    )
                    result = self.dispatch(conn, user, path, method, body, token_hash)
            self.respond(200, result)
        except ApiError as error:
            self.respond(error.status, {"error": error.message})
        except (ValueError, TypeError, KeyError, json.JSONDecodeError):
            self.respond(400, {"error": "Dữ liệu gửi lên không hợp lệ."})
        except storage.IntegrityError:
            self.respond(
                409, {"error": "Dữ liệu bị trùng hoặc đang có liên kết. Kiểm tra lại thông tin."}
            )
        except Exception:
            self.respond(500, {"error": "Máy chủ gặp lỗi. Vui lòng thử lại."})

    def login(self, conn, body):
        username = text(body, "username", 100)
        password = text(body, "password", 200)
        now = time.time()
        key = (self.client_address[0], username.casefold())
        failures = [t for t in LOGIN_ATTEMPTS.get(key, []) if now - t < 300]
        require(len(failures) < 8, "Thử lại sau 5 phút.", 429)
        user = conn.execute("SELECT * FROM users WHERE username=?", (username,)).fetchone()
        if (
            user is None
            or not verify_password(password, user["password_hash"])
            or not user["active"]
        ):
            LOGIN_ATTEMPTS[key] = failures + [now]
            raise ApiError(401, "Thông tin đăng nhập chưa đúng hoặc tài khoản đã khóa.")
        LOGIN_ATTEMPTS.pop(key, None)
        token = secrets.token_urlsafe(32)
        conn.execute("DELETE FROM sessions WHERE expires<?", (int(now),))
        conn.execute(
            "INSERT INTO sessions VALUES(?,?,?)",
            (hashlib.sha256(token.encode()).hexdigest(), user["id"], int(now) + 28800),
        )
        return {"token": token, "user": public_user(user)}

    def dispatch(self, conn, user, path, method, body, token_hash):
        is_admin = user["role"] == "admin"
        if path.startswith("/api/admin/"):
            require(is_admin, "Chỉ quản trị viên được thực hiện.", 403)
        if path == "/api/me":
            if method == "POST":
                conn.execute(
                    "UPDATE users SET email=?,phone=? WHERE id=?",
                    (text(body, "email", 200, False), text(body, "phone", 30, False), user["id"]),
                )
            return public_user(
                conn.execute("SELECT * FROM users WHERE id=?", (user["id"],)).fetchone()
            )
        if path == "/api/logout" and method == "POST":
            conn.execute("DELETE FROM sessions WHERE token_hash=?", (token_hash,))
            return {"message": "Đã đăng xuất."}
        if path == "/api/password" and method == "POST":
            require(
                verify_password(text(body, "current", 200), user["password_hash"]),
                "Mật khẩu hiện tại chưa đúng.",
                403,
            )
            new = text(body, "new", 200)
            require(len(new) >= 10, "Mật khẩu mới cần ít nhất 10 ký tự.")
            require(
                not verify_password(new, user["password_hash"]),
                "Chọn mật khẩu mới khác mật khẩu hiện tại.",
            )
            conn.execute(
                "UPDATE users SET password_hash=?,must_change=0 WHERE id=?",
                (password_hash(new), user["id"]),
            )
            conn.execute(
                "DELETE FROM sessions WHERE user_id=? AND token_hash<>?", (user["id"], token_hash)
            )
            audit(conn, user, "change-password", user["id"])
            return {"message": "Đã đổi mật khẩu."}
        if path == "/api/admin/dashboard" and method == "GET":
            return {
                "students": conn.execute(
                    "SELECT COUNT(*) FROM users WHERE role='student'"
                ).fetchone()[0],
                "courses": conn.execute("SELECT COUNT(*) FROM courses WHERE active=1").fetchone()[
                    0
                ],
            }
        if path == "/api/admin/users":
            if method == "POST":
                role = text(body, "role", 20)
                require(role in ("student", "admin"), "Vai trò không hợp lệ.")
                password = text(body, "password", 200)
                require(len(password) >= 10, "Mật khẩu cần ít nhất 10 ký tự.")
                identity = conn.execute(
                    "INSERT INTO users(username,name,password_hash,role,major,cohort) VALUES(?,?,?,?,?,?)",
                    (
                        text(body, "username", 100),
                        text(body, "name", 150),
                        password_hash(password),
                        role,
                        text(body, "major", 150),
                        text(body, "cohort", 50),
                    ),
                ).lastrowid
                audit(conn, user, "create-user", identity)
            return [public_user(r) for r in conn.execute("SELECT * FROM users ORDER BY id DESC")]
        if path == "/api/admin/account" and method == "POST":
            identity = number(body, "id", 1, 10**9, True)
            target = conn.execute("SELECT * FROM users WHERE id=?", (identity,)).fetchone()
            require(target is not None, "Không tìm thấy tài khoản.", 404)
            require(target["role"] == "student", "Chức năng này chỉ quản lý tài khoản sinh viên.")
            if "password" in body:
                password = text(body, "password", 200)
                require(len(password) >= 10, "Mật khẩu cần ít nhất 10 ký tự.")
                conn.execute(
                    "UPDATE users SET password_hash=?,must_change=1 WHERE id=?",
                    (password_hash(password), identity),
                )
            else:
                active = number(body, "active", 0, 1, True)
                conn.execute("UPDATE users SET active=? WHERE id=?", (active, identity))
            conn.execute("DELETE FROM sessions WHERE user_id=?", (identity,))
            audit(conn, user, "update-account", identity)
            return {"message": "Đã cập nhật tài khoản và thu hồi phiên."}
        if path == "/api/courses" and method == "GET":
            return catalog(conn, None if is_admin else user["id"])
        if path == "/api/admin/course" and method == "POST":
            code = text(body, "code", 30)
            prior = text(body, "prerequisite", 30, False) or None
            require(code != prior, "Học phần không thể là tiên quyết của chính nó.")
            seen = {code}
            cursor = prior
            while cursor:
                require(cursor not in seen, "Quan hệ tiên quyết tạo vòng lặp.")
                seen.add(cursor)
                row = conn.execute(
                    "SELECT prerequisite FROM courses WHERE code=?", (cursor,)
                ).fetchone()
                require(row is not None, "Học phần tiên quyết chưa tồn tại.")
                cursor = row[0]
            conn.execute(
                "INSERT INTO courses(code,name,credits,category,prerequisite,description) VALUES(?,?,?,?,?,?) "
                "ON CONFLICT(code) DO UPDATE SET name=excluded.name,credits=excluded.credits,"
                "category=excluded.category,prerequisite=excluded.prerequisite,description=excluded.description",
                (
                    code,
                    text(body, "name", 200),
                    number(body, "credits", 1, 15, True),
                    text(body, "category", 50),
                    prior,
                    text(body, "description", 2000, False),
                ),
            )
            audit(conn, user, "upsert-course", code)
            return {"message": "Đã lưu học phần."}
        if path == "/api/academic-summary" and method == "GET":
            return summarize_grades(
                student_grades(conn, user["id"]), settings(conn)["required_credits"]
            )
        if path == "/api/grades" and method == "GET":
            return student_grades(conn, user["id"])
        if path == "/api/admin/grades":
            if method == "POST":
                identity = number(body, "student_id", 1, 10**9, True)
                require(
                    conn.execute(
                        "SELECT 1 FROM users WHERE id=? AND role='student'", (identity,)
                    ).fetchone(),
                    "Chọn tài khoản sinh viên.",
                )
                attendance = number(body, "attendance_score", 0, 10)
                midterm = number(body, "midterm_score", 0, 10)
                final = number(body, "final_score", 0, 10)
                score = course_score(attendance, midterm, final)
                conn.execute(
                    "INSERT INTO grades(student_id,course_code,term,score,attendance_score,midterm_score,final_score) VALUES(?,?,?,?,?,?,?) "
                    "ON CONFLICT(student_id,course_code,term) DO UPDATE SET score=excluded.score,"
                    "attendance_score=excluded.attendance_score,midterm_score=excluded.midterm_score,final_score=excluded.final_score",
                    (
                        identity,
                        text(body, "course_code", 30),
                        text(body, "term", 80),
                        score,
                        attendance,
                        midterm,
                        final,
                    ),
                )
                audit(conn, user, "save-grade", identity)
            return [
                grade_result(dict(r))
                for r in conn.execute(
                    "SELECT g.*,u.name student,c.name course FROM grades g JOIN users u ON u.id=g.student_id "
                    "JOIN courses c ON c.code=g.course_code ORDER BY g.id DESC"
                )
            ]
        if path == "/api/curricula" and method == "GET":
            result = []
            for row in list(
                conn.execute(
                    "SELECT code,title,major_code,published_date,source_url,required_credits,duration_years,structure_json FROM curricula"
                )
            ):
                item = dict(row)
                item["structure"] = json.loads(item.pop("structure_json"))
                item["entries"] = [
                    dict(r)
                    for r in conn.execute(
                        "SELECT row_number,variant,course_code,source_name,credits,group_name,selection_rule FROM curriculum_entries WHERE program_code=? ORDER BY row_number,variant",
                        (item["code"],),
                    )
                ]
                item["issues"] = [
                    json.loads(r["detail"])
                    for r in conn.execute(
                        "SELECT detail FROM curriculum_issues WHERE program_code=? ORDER BY issue_number",
                        (item["code"],),
                    )
                ]
                result.append(item)
            return result
        if path == "/api/settings" and method == "GET":
            return settings(conn)
        if path == "/api/admin/settings" and method == "POST":
            for key in ("required_credits", "credit_limit"):
                conn.execute(
                    "UPDATE settings SET value=? WHERE key=?",
                    (number(body, key, 1, 300, True), key),
                )
            audit(conn, user, "update-settings", "academic")
            return settings(conn)
        if path in ("/api/plans", "/api/admin/plans"):
            if method == "POST":
                require(not is_admin, "Sinh viên tạo lộ trình.")
                identity = conn.execute(
                    "INSERT INTO plans(student_id,name,goal,updated) VALUES(?,?,?,?)",
                    (
                        user["id"],
                        text(body, "name", 150),
                        text(body, "goal", 300),
                        int(time.time()),
                    ),
                ).lastrowid
                return plan_details(
                    conn, conn.execute("SELECT * FROM plans WHERE id=?", (identity,)).fetchone()
                )
            rows = conn.execute(
                "SELECT p.*,u.name student FROM plans p JOIN users u ON u.id=p.student_id "
                + ("" if is_admin else "WHERE student_id=? ")
                + "ORDER BY p.id DESC",
                () if is_admin else (user["id"],),
            )
            return [plan_details(conn, r) for r in list(rows)]
        if path in ("/api/plan/item", "/api/plan/status", "/api/plan/history"):
            identity = number(body, "id", 1, 10**9, True)
            plan = owned(conn, "plans", identity, user)
            if path == "/api/plan/history":
                return [
                    dict(r)
                    for r in conn.execute(
                        "SELECT * FROM plan_versions WHERE plan_id=? ORDER BY version DESC",
                        (identity,),
                    )
                ]
            require(
                body.get("version") == plan["version"],
                "Lộ trình đã thay đổi. Tải lại trước khi sửa.",
                409,
            )
            if path == "/api/plan/item":
                require(not is_admin, "Sinh viên chỉnh học phần trong lộ trình.", 403)
                code = text(body, "course_code", 30)
                if body.get("remove") is True:
                    conn.execute(
                        "DELETE FROM plan_items WHERE plan_id=? AND course_code=?", (identity, code)
                    )
                else:
                    conn.execute(
                        "INSERT INTO plan_items VALUES(?,?,?) ON CONFLICT(plan_id,course_code) DO UPDATE SET term=excluded.term",
                        (identity, code, number(body, "term", 1, 12, True)),
                    )
                status = "Nháp"
            else:
                status = text(body, "status", 50)
                require(
                    status
                    in (("Đã xem xét", "Cần điều chỉnh") if is_admin else ("Nháp", "Chờ xem xét")),
                    "Trạng thái không được phép.",
                    403,
                )
                if status == "Chờ xem xét":
                    details = plan_details(conn, plan)
                    require(
                        details["items"] and not details["warnings"],
                        "Sửa cảnh báo và thêm học phần trước khi gửi.",
                    )
            conn.execute(
                "INSERT INTO plan_versions(plan_id,version,snapshot,created) VALUES(?,?,?,?)",
                (
                    identity,
                    plan["version"],
                    json.dumps(plan_details(conn, plan), ensure_ascii=False),
                    int(time.time()),
                ),
            )
            conn.execute(
                "UPDATE plans SET version=version+1,status=?,updated=? WHERE id=?",
                (status, int(time.time()), identity),
            )
            audit(conn, user, "update-plan", identity)
            return plan_details(
                conn, conn.execute("SELECT * FROM plans WHERE id=?", (identity,)).fetchone()
            )
        if path in ("/api/requests", "/api/admin/requests"):
            if method == "POST":
                require(not is_admin, "Sinh viên tạo yêu cầu.")
                conn.execute(
                    "INSERT INTO requests(student_id,title,message,created) VALUES(?,?,?,?)",
                    (
                        user["id"],
                        text(body, "title", 200),
                        text(body, "message", 4000),
                        int(time.time()),
                    ),
                )
            rows = conn.execute(
                "SELECT r.*,u.name student FROM requests r JOIN users u ON u.id=r.student_id "
                + ("" if is_admin else "WHERE student_id=? ")
                + "ORDER BY r.id DESC",
                () if is_admin else (user["id"],),
            )
            return [dict(r) for r in rows]
        if path == "/api/admin/reply" and method == "POST":
            identity = number(body, "id", 1, 10**9, True)
            owned(conn, "requests", identity, user)
            conn.execute(
                "UPDATE requests SET response=?,status=N'Đã phản hồi' WHERE id=?",
                (text(body, "response", 4000), identity),
            )
            audit(conn, user, "reply-request", identity)
            return {"message": "Đã phản hồi."}
        if path == "/api/request/rating" and method == "POST":
            identity = number(body, "id", 1, 10**9, True)
            row = owned(conn, "requests", identity, user)
            require(
                not is_admin and bool(row["response"]), "Chỉ đánh giá yêu cầu đã có phản hồi.", 403
            )
            conn.execute(
                "UPDATE requests SET rating=? WHERE id=?",
                (number(body, "rating", 1, 5, True), identity),
            )
            return {"message": "Đã lưu đánh giá."}
        if path == "/api/notifications/unread-count" and method == "GET":
            return {"unread_count": notification_unread_count(conn, user["id"])}
        if path == "/api/notifications" and method == "GET":
            return [
                dict(r)
                for r in conn.execute(
                    "SELECT n.*,EXISTS(SELECT 1 FROM notification_reads r WHERE r.notification_id=n.id AND r.user_id=?) "
                    "AS is_read FROM notifications n ORDER BY id DESC",
                    (user["id"],),
                )
            ]
        if path == "/api/admin/notification" and method == "POST":
            conn.execute(
                "INSERT INTO notifications(title,body,created) VALUES(?,?,?)",
                (text(body, "title", 200), text(body, "body", 4000), int(time.time())),
            )
            audit(conn, user, "publish-notification", "all")
            return {"message": "Đã đăng thông báo."}
        if path == "/api/notification/read" and method == "POST":
            identity = number(body, "id", 1, 10**9, True)
            require(
                conn.execute("SELECT 1 FROM notifications WHERE id=?", (identity,)).fetchone()
                is not None,
                "Không tìm thấy thông báo.",
                404,
            )
            conn.execute(
                "INSERT OR IGNORE INTO notification_reads VALUES(?,?)", (user["id"], identity)
            )
            return {
                "message": "Đã đánh dấu đã đọc.",
                "unread_count": notification_unread_count(conn, user["id"]),
            }
        if path == "/api/admin/audit" and method == "GET":
            return [
                dict(r)
                for r in conn.execute(
                    "SELECT a.*,u.username FROM audit a LEFT JOIN users u ON u.id=a.actor_id ORDER BY a.id DESC LIMIT 100"
                )
            ]
        if path == "/api/advice":
            if method == "POST":
                question = text(body, "question", 1000)
                grades = conn.execute(
                    "SELECT DISTINCT course_code FROM grades WHERE student_id=? AND score>=4",
                    (user["id"],),
                )
                passed = {r[0] for r in grades}
                choices = [
                    r["code"] + " · " + r["name"]
                    for r in conn.execute("SELECT * FROM courses WHERE active=1")
                    if r["code"] not in passed
                    and (not r["prerequisite"] or r["prerequisite"] in passed)
                ]
                answer = (
                    "Tư vấn theo quy tắc học vụ của hệ thống. Các học phần có tiên quyết đã đáp ứng: "
                    + (
                        "; ".join(choices)
                        if choices
                        else "Chưa có đề xuất. Cần bổ sung dữ liệu học phần hoặc kết quả."
                    )
                )
                conn.execute(
                    "INSERT INTO conversations(student_id,question,answer,created) VALUES(?,?,?,?)",
                    (user["id"], question, answer, int(time.time())),
                )
            return [
                dict(r)
                for r in conn.execute(
                    "SELECT * FROM conversations WHERE student_id=? ORDER BY id DESC", (user["id"],)
                )
            ]
        raise ApiError(404, "Không tìm thấy chức năng.")


def main():
    parser = argparse.ArgumentParser()
    parser.add_argument("--port", type=int, default=8765)
    args = parser.parse_args()
    initialize()
    print(
        f"HNUE API http://127.0.0.1:{args.port} — SQL Server {storage.INSTANCE}/{storage.DATABASE}",
        flush=True,
    )
    ThreadingHTTPServer(("127.0.0.1", args.port), Handler).serve_forever()


if __name__ == "__main__":
    main()
