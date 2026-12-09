"""Isolated Android regression API. Run using backend/.venv Python; Ctrl+C cleans its DB."""

import argparse
import json
import os
from pathlib import Path
import secrets
import sys
import time

ROOT = Path(__file__).resolve().parents[1]
sys.path.insert(0, str(ROOT / "backend"))
import bootstrap
import server


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--port", type=int, default=18765)
    args = parser.parse_args()
    name = "HNUE_XmlTest_" + secrets.token_hex(6)
    server.storage.DATABASE = name
    runtime = ROOT / "tools/.runtime"
    runtime.mkdir(exist_ok=True)
    try:
        bootstrap.development_setup()
        with server.database() as conn:
            conn.execute(
                "INSERT INTO users(username,name,password_hash,role,must_change,cohort) VALUES(?,?,?,'student',1,'K73')",
                ("firstlogin", "Sinh viên cấp mới", server.password_hash("Temporary-2026")),
            )

        class TestHandler(server.Handler):
            def dispatch(self, conn, user, path, method, body, token_hash):
                if path == "/api/courses" and (runtime / "xml-fail-courses.flag").exists():
                    raise server.ApiError(503, "Máy chủ đang bận. Vui lòng thử lại.")
                if path == "/api/notification/read" and (runtime / "xml-fail-read.flag").exists():
                    raise server.ApiError(503, "Chưa lưu được trạng thái thông báo.")
                if path == "/api/notification/read" and (runtime / "xml-delay-read.flag").exists():
                    time.sleep(1)
                return super().dispatch(conn, user, path, method, body, token_hash)

        http = server.ThreadingHTTPServer(("127.0.0.1", args.port), TestHandler)
        metadata = {"database": name, "port": args.port, "pid": os.getpid()}
        (runtime / "fixture.json").write_text(json.dumps(metadata), encoding="utf-8")
        print(json.dumps({"ready": True, **metadata}), flush=True)
        try:
            http.serve_forever()
        except KeyboardInterrupt:
            pass
        finally:
            http.server_close()
    finally:
        if not name.startswith("HNUE_XmlTest_"):
            raise RuntimeError("Refusing to drop a non-test database")
        conn = server.storage.connect_raw("master", autocommit=True)
        try:
            conn.execute("ALTER DATABASE [" + name + "] SET SINGLE_USER WITH ROLLBACK IMMEDIATE")
            conn.execute("DROP DATABASE [" + name + "]")
        finally:
            conn.close()
        (runtime / "fixture.json").unlink(missing_ok=True)


if __name__ == "__main__":
    main()
