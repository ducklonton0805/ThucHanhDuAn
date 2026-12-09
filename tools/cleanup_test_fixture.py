"""Clean only the stopped fixture database recorded by start_test_fixture.py."""

from pathlib import Path
import json
import re
import sys

ROOT = Path(__file__).resolve().parents[1]
sys.path.insert(0, str(ROOT / "backend"))
import server

metadata = ROOT / "tools/.runtime/fixture.json"
if not metadata.exists():
    print("No fixture metadata to clean.")
    raise SystemExit(0)
data = json.loads(metadata.read_text(encoding="utf-8"))
name = data["database"]
if not re.fullmatch(r"HNUE_XmlTest_[0-9a-f]{12}", name):
    raise RuntimeError("Refusing to drop a non-fixture database")
conn = server.storage.connect_raw("master", autocommit=True)
try:
    if conn.execute("SELECT 1 FROM sys.databases WHERE name=?", name).fetchone():
        conn.execute("ALTER DATABASE [" + name + "] SET SINGLE_USER WITH ROLLBACK IMMEDIATE")
        conn.execute("DROP DATABASE [" + name + "]")
finally:
    conn.close()
metadata.unlink()
print("Removed isolated fixture database: " + name)
