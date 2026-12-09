"""Catalog must preserve multi-prerequisites and avoid a query per course."""
import unittest
import server

class CatalogReadTest(unittest.TestCase):
    def test_batch_prerequisites_and_legacy_fallback(self):
        class Connection:
            def __init__(self): self.calls=[]
            def execute(self,sql,params=()):
                self.calls.append(sql)
                if sql.startswith("SELECT g.*"): return []
                if sql.startswith("SELECT * FROM courses"):
                    return [
                        {"code":"A","name":"A","credits":3,"category":"Chung","prerequisite":"X"},
                        {"code":"B","name":"B","credits":3,"category":"Chung","prerequisite":"Y"},
                    ]
                if sql.startswith("SELECT course_code,prerequisite_code"):
                    return [
                        {"course_code":"B","prerequisite_code":"Y","review_required":0},
                        {"course_code":"B","prerequisite_code":"Z","review_required":1},
                    ]
                raise AssertionError("Per-course SQL query in catalog: "+sql)
        conn=Connection();rows=server.catalog(conn,7)
        self.assertEqual(3,len(conn.calls))
        self.assertEqual([{"prerequisite_code":"X","review_required":0}],rows[0]["prerequisites"])
        self.assertEqual([{"prerequisite_code":"Y","review_required":0},{"prerequisite_code":"Z","review_required":1}],rows[1]["prerequisites"])
        self.assertTrue(all(row["learning_status"]=="not_taken" for row in rows))
