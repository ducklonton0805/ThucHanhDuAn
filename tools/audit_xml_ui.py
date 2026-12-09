"""Verify current XML screens and protected API paths; no machine-specific dependencies."""

from pathlib import Path
import json
import re
import xml.etree.ElementTree as ET

ROOT = Path(__file__).resolve().parents[1]
JAVA = ROOT / "app/src/main/java/com/example/duancongnghe"
LAYOUT = ROOT / "app/src/main/res/layout"
manifest = json.loads((ROOT / "docs/xml_screen_manifest.json").read_text(encoding="utf-8"))
expected = {row["layout"] for row in manifest}
actual = {file.stem for file in LAYOUT.glob("screen_*.xml")}
assert expected == actual, ("Screen manifest mismatch", expected ^ actual)
for file in (ROOT / "app/src/main/res").rglob("*.xml"):
    ET.parse(file)
constructor = re.compile(
    r"new\s+(?:(?:android\.\w+)\.)?(TextView|EditText|Spinner|LinearLayout|MaterialButton|ImageView|FrameLayout|ChoiceField|ChoiceSpinner)\s*\("
)
for file in JAVA.glob("*.java"):
    source = file.read_text(encoding="utf-8")
    assert not constructor.search(source), ("Widget must be inflated from XML", file.name)
    if file.name != "MainActivity.java":
        assert not re.search(
            r"\.setPadding\(|\.setTextSize\(|\.setTypeface\(|new\s+\w+\.LayoutParams", source
        ), ("Move geometry/style into XML", file.name)
contract = json.loads((ROOT / "docs/xml_migration_contract.json").read_text(encoding="utf-8"))
client = set()
for file in JAVA.glob("*.java"):
    client.update(re.findall(r'"(/[a-z][a-z/-]*)"', file.read_text(encoding="utf-8")))
server = set(
    re.findall(r'"(/api/[a-z][a-z/-]*)"', (ROOT / "backend/server.py").read_text(encoding="utf-8"))
)
assert set(contract["client_paths"]) <= client, "A protected client route was removed"
assert set(contract["server_paths"]) <= server, "A protected server endpoint was removed"
print(
    f"PASS: {len(actual)} XML screens, parsed resources, XML-only widgets and preserved API paths"
)
