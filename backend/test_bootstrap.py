"""Fresh-clone seed and idempotency; only creates a uniquely named test database."""

import secrets
import unittest
import bootstrap
import server


class BootstrapTest(unittest.TestCase):
    @classmethod
    def setUpClass(cls):
        cls.previous = server.storage.DATABASE
        cls.name = "HNUE_SetupTest_" + secrets.token_hex(5)
        server.storage.DATABASE = cls.name

    @classmethod
    def tearDownClass(cls):
        assert cls.name.startswith("HNUE_SetupTest_")
        conn = server.storage.connect_raw("master", autocommit=True)
        try:
            conn.execute("DROP DATABASE [" + cls.name + "]")
        finally:
            conn.close()
            server.storage.DATABASE = cls.previous

    def test_fresh_setup_and_repeat_preserve_password_and_data(self):
        bootstrap.development_setup()
        with server.database() as conn:
            self.assertEqual(
                75, conn.execute("SELECT COUNT(*) FROM courses WHERE active=1").fetchone()[0]
            )
            self.assertEqual(
                46, conn.execute("SELECT COUNT(*) FROM course_prerequisites").fetchone()[0]
            )
            for username, password in (("admin", "admin123"), ("sv01", "sv01"), ("sv50", "sv50")):
                row = conn.execute("SELECT * FROM users WHERE username=?", (username,)).fetchone()
                self.assertTrue(server.verify_password(password, row["password_hash"]))
                self.assertEqual(0, row["must_change"])
            row = conn.execute("SELECT * FROM users WHERE username='sv01'").fetchone()
            summary = server.summarize_grades(server.student_grades(conn, row["id"]), 125)
            self.assertEqual(50, summary["earned_credits"])
            self.assertEqual(7.74, summary["gpa"])
            self.assertEqual(3.18, summary["gpa4"])
            conn.execute(
                "UPDATE users SET password_hash=? WHERE username='sv01'",
                (server.password_hash("Changed-personal-2026"),),
            )
            before = {
                t: conn.execute("SELECT COUNT(*) FROM " + t).fetchone()[0]
                for t in ("users", "grades", "plans", "notifications", "requests")
            }
        bootstrap.development_setup()
        with server.database() as conn:
            after = {t: conn.execute("SELECT COUNT(*) FROM " + t).fetchone()[0] for t in before}
            self.assertEqual(before, after)
            row = conn.execute("SELECT * FROM users WHERE username='sv01'").fetchone()
            self.assertTrue(server.verify_password("Changed-personal-2026", row["password_hash"]))
