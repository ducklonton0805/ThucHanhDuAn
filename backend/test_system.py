import hashlib
import json
import os
import tempfile
import secrets
import threading
import unittest
import urllib.error
import urllib.request
from pathlib import Path
import server


class SystemTest(unittest.TestCase):
    @classmethod
    def setUpClass(cls):
        cls.temp = tempfile.TemporaryDirectory()
        server.storage.DATABASE = "HNUE_Test_" + secrets.token_hex(5)
        os.environ["HNUE_ADMIN_PASSWORD"] = "Temporary-admin-2026"
        server.initialize()
        cls.http = server.ThreadingHTTPServer(("127.0.0.1", 0), server.Handler)
        cls.thread = threading.Thread(target=cls.http.serve_forever, daemon=True)
        cls.thread.start()
        cls.base = "http://127.0.0.1:" + str(cls.http.server_port) + "/api"

    @classmethod
    def tearDownClass(cls):
        cls.http.shutdown()
        cls.http.server_close()
        name = server.storage.DATABASE
        if not name.startswith("HNUE_Test_"):
            raise RuntimeError("Unexpected test database")
        conn = server.storage.connect_raw("master", autocommit=True)
        try:
            conn.execute("DROP DATABASE [" + name + "]")
        finally:
            conn.close()
        cls.temp.cleanup()

    def call(self, path, body=None, token=None, status=200):
        request = urllib.request.Request(
            self.base + path,
            data=None if body is None else json.dumps(body).encode(),
            headers={
                "Content-Type": "application/json",
                **({"Authorization": "Bearer " + token} if token else {}),
            },
        )
        try:
            response = urllib.request.urlopen(request)
        except urllib.error.HTTPError as error:
            response = error
        self.assertEqual(
            status, response.code, response.read().decode() if response.code != status else ""
        )
        return json.loads(response.read())

    def test_complete_flow_and_permissions(self):
        self.call("/admin/users", status=401)
        result = self.call("/login", {"username": "admin", "password": "Temporary-admin-2026"})
        admin = result["token"]
        self.call("/admin/users", token=admin, status=403)
        self.call(
            "/password", {"current": "Temporary-admin-2026", "new": "Admin-updated-2026"}, admin
        )
        for code in ("S1", "S2"):
            self.call(
                "/admin/users",
                {
                    "username": code,
                    "name": "Student " + code,
                    "role": "student",
                    "major": "CNTT",
                    "cohort": "K24",
                    "password": "School-issued-2026",
                },
                admin,
            )
        students = self.call("/admin/users", token=admin)
        s1 = next(x["id"] for x in students if x["username"] == "S1")
        result = self.call("/login", {"username": "S1", "password": "School-issued-2026"})
        student = result["token"]
        self.call(
            "/password", {"current": "School-issued-2026", "new": "Student-personal-2026"}, student
        )
        self.call("/admin/users", token=student, status=403)
        self.call(
            "/admin/users",
            {
                "username": "HACK",
                "name": "x",
                "role": "admin",
                "password": "x" * 12,
                "major": "x",
                "cohort": "x",
            },
            student,
            status=403,
        )
        for code, prior in (("A", ""), ("B", "A")):
            self.call(
                "/admin/course",
                {
                    "code": code,
                    "name": "Course " + code,
                    "credits": 3,
                    "category": "Bắt buộc",
                    "prerequisite": prior,
                    "description": "test",
                },
                admin,
            )
        self.call(
            "/admin/course",
            {
                "code": "A",
                "name": "A",
                "credits": 3,
                "category": "Bắt buộc",
                "prerequisite": "B",
                "description": "",
            },
            admin,
            status=400,
        )
        self.assertEqual(2, len(self.call("/courses", token=student)))
        self.assertTrue(
            all(c["learning_status"] == "not_taken" for c in self.call("/courses", token=student))
        )
        self.assertTrue(
            all(c["study_group"] == "common" for c in self.call("/courses", token=student))
        )
        self.assertTrue(all("learning_status" not in c for c in self.call("/courses", token=admin)))

        self.call(
            "/admin/grades",
            {
                "student_id": s1,
                "course_code": "A",
                "term": "HK1",
                "attendance_score": 10,
                "midterm_score": 9,
                "final_score": 8,
            },
            admin,
        )
        self.assertEqual(8.5, self.call("/grades", token=student)[0]["score"])
        summary = self.call("/academic-summary", token=student)
        self.assertEqual(8.5, summary["gpa"])
        self.assertEqual(4.0, summary["gpa4"])
        self.assertEqual("A", self.call("/grades", token=student)[0]["letter_grade"])
        self.assertEqual(4, self.call("/grades", token=student)[0]["grade_point"])

        self.assertEqual(3, summary["earned_credits"])
        self.call(
            "/admin/grades",
            {
                "student_id": s1,
                "course_code": "A",
                "term": "HK1",
                "attendance_score": 11,
                "midterm_score": 9,
                "final_score": 8,
            },
            admin,
            status=400,
        )
        self.call(
            "/admin/grades",
            {"student_id": s1, "course_code": "A", "term": "HK1", "score": 10},
            admin,
            status=400,
        )
        self.assertEqual(8.5, self.call("/grades", token=student)[0]["score"])
        # Totals supplied by the client never override the three server-calculated components.
        self.call(
            "/admin/grades",
            {
                "student_id": s1,
                "course_code": "A",
                "term": "HK1",
                "score": 0,
                "attendance_score": 10,
                "midterm_score": 9,
                "final_score": 8,
            },
            admin,
        )
        self.assertEqual(8.5, self.call("/grades", token=student)[0]["score"])

        courses = {c["code"]: c for c in self.call("/courses", token=student)}
        self.assertEqual("passed", courses["A"]["learning_status"])
        self.assertEqual(8.5, courses["A"]["best_score"])
        self.assertEqual("not_taken", courses["B"]["learning_status"])
        self.call(
            "/admin/grades",
            {
                "student_id": s1,
                "course_code": "B",
                "term": "HK1",
                "attendance_score": 3,
                "midterm_score": 3,
                "final_score": 3,
            },
            admin,
        )
        courses = {c["code"]: c for c in self.call("/courses", token=student)}
        self.assertEqual("failed", courses["B"]["learning_status"])
        self.assertEqual(3, courses["B"]["best_score"])
        plan = self.call("/plans", {"name": "Plan 1", "goal": "Graduate"}, student)
        plan = self.call(
            "/plan/item",
            {"id": plan["id"], "version": plan["version"], "course_code": "B", "term": 1},
            student,
        )
        self.assertEqual([], plan["warnings"])
        self.call(
            "/plan/item",
            {"id": plan["id"], "version": 1, "course_code": "A", "term": 1},
            student,
            status=409,
        )
        self.call(
            "/plan/status",
            {"id": plan["id"], "version": plan["version"], "status": "Chờ xem xét"},
            student,
        )
        self.assertTrue(self.call("/admin/plans", token=admin))
        requests = self.call("/requests", {"title": "Help", "message": "Question"}, student)
        identity = requests[0]["id"]
        self.call("/admin/reply", {"id": identity, "response": "Answer"}, admin)
        self.assertEqual("Answer", self.call("/requests", token=student)[0]["response"])
        self.call("/request/rating", {"id": identity, "rating": 5}, student)
        other = self.call("/login", {"username": "S2", "password": "School-issued-2026"})["token"]
        self.call(
            "/password", {"current": "School-issued-2026", "new": "Second-personal-2026"}, other
        )
        self.assertTrue(
            all(
                c["learning_status"] == "not_taken" and c["best_score"] is None
                for c in self.call("/courses", token=other)
            )
        )
        self.call("/request/rating", {"id": identity, "rating": 1}, other, status=403)
        self.call("/plan/history", {"id": plan["id"]}, other, status=403)
        self.call("/notifications/unread-count", status=401)
        self.assertEqual(0, self.call("/notifications/unread-count", token=student)["unread_count"])
        self.call("/admin/notification", {"title": "New term", "body": "Prepare"}, admin)
        notes = self.call("/notifications", token=student)
        self.assertEqual(1, self.call("/notifications/unread-count", token=student)["unread_count"])
        self.assertEqual(1, self.call("/notifications/unread-count", token=other)["unread_count"])
        marked = self.call("/notification/read", {"id": notes[0]["id"]}, student)
        self.assertEqual(0, marked["unread_count"])
        self.assertEqual(
            0, self.call("/notification/read", {"id": notes[0]["id"]}, student)["unread_count"]
        )
        self.assertEqual(1, self.call("/notifications", token=student)[0]["is_read"])
        self.assertEqual(0, self.call("/notifications", token=other)[0]["is_read"])
        self.assertEqual(1, self.call("/notifications/unread-count", token=other)["unread_count"])
        self.call("/notification/read", {"id": 99999999}, student, status=404)
        self.call("/admin/notification", {"title": "Second notice", "body": "Later"}, admin)
        self.assertEqual(1, self.call("/notifications/unread-count", token=student)["unread_count"])
        self.call("/advice", {"question": "Courses?"}, student)
        self.assertTrue(self.call("/advice", token=student))
        self.call("/admin/account", {"id": s1, "active": 0}, admin)
        self.call("/grades", token=student, status=401)
        self.call("/login", {"username": "S1", "password": "Student-personal-2026"}, status=401)
        with server.database() as conn:
            encoded = conn.execute("SELECT password_hash FROM users WHERE id=?", (s1,)).fetchone()[
                0
            ]
            self.assertNotIn("Student-personal", encoded)

            self.assertGreater(conn.execute("SELECT count(*) FROM audit").fetchone()[0], 0)
        self.assertTrue(self.call("/admin/plans", token=admin))
        self.call("/logout", {}, admin)
        self.call("/admin/users", token=admin, status=401)


if __name__ == "__main__":
    unittest.main(verbosity=2)
