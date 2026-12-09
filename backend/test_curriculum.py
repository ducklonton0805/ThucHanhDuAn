import json, unittest
from pathlib import Path
import import_curriculum as curriculum


class CurriculumIdentityTest(unittest.TestCase):
    def setUp(self):
        self.records = json.loads(
            (Path(__file__).parent / "seed/curriculum.json").read_text(encoding="utf-8-sig")
        )["records"]

    def test_distinct_courses_share_no_database_identity(self):
        resolved = curriculum.resolve_records(self.records)
        names = {r["name"]: r for r in resolved}
        self.assertEqual("COMP107", names["Tiếng Việt thực hành"]["code"])
        self.assertEqual("COMP106", names["Nhập môn Khoa học máy tính"]["code"])
        self.assertEqual(75, len({r["code"] for r in resolved}))
        self.assertEqual(2, names["Tiếng Việt thực hành"]["credits"])
        self.assertEqual(2, names["Nhập môn Khoa học máy tính"]["credits"])

    def test_source_and_prerequisites_preserved_and_resolution_repeatable(self):
        before = json.dumps(self.records, ensure_ascii=False, sort_keys=True)
        once = curriculum.resolve_records(self.records)
        self.assertEqual(once, curriculum.resolve_records(once))
        self.assertEqual(before, json.dumps(self.records, ensure_ascii=False, sort_keys=True))
        oop = next(r for r in once if r["code"] == "COMP267")
        self.assertIn("COMP106", oop["prerequisites"])
        self.assertNotIn("COMP107", oop["prerequisites"])
