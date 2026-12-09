import unittest
import academic


class AcademicTest(unittest.TestCase):
    def test_weights_and_rounding(self):
        self.assertEqual(8.5, academic.course_score(10, 9, 8))
        self.assertEqual(0, academic.course_score(0, 0, 0))
        self.assertEqual(10, academic.course_score(10, 10, 10))
        self.assertEqual(7.56, academic.course_score(7.55, 7.55, 7.56))

    def test_credit_weighted_gpa_and_repeats(self):
        rows = [
            {"course_code": "A", "credits": 3, "score": 3, "counts_toward_degree": 1},
            {"course_code": "A", "credits": 3, "score": 8, "counts_toward_degree": 1},
            {"course_code": "B", "credits": 2, "score": 6, "counts_toward_degree": 1},
            {"course_code": "C", "credits": 2, "score": 2, "counts_toward_degree": 1},
            {"course_code": "PE", "credits": 4, "score": 10, "counts_toward_degree": 0},
        ]
        result = academic.summarize_grades(rows, 125)
        self.assertEqual(5, result["earned_credits"])
        self.assertEqual(7, result["attempted_credits"])
        self.assertEqual(5.71, result["gpa"])
        self.assertEqual(120, result["remaining_credits"])
        self.assertEqual(3, result["course_count"])

    def test_course_learning_status_uses_highest_attempt(self):
        rows = [
            {"course_code": "A", "score": 3, "term": "HK1"},
            {"course_code": "A", "score": 8.5, "term": "HK2"},
            {"course_code": "B", "score": 3.9, "term": "HK1"},
            {"course_code": "C", "score": 4, "term": "HK1"},
        ]
        result = academic.course_learning_results(rows)
        self.assertEqual("passed", result["A"]["learning_status"])
        self.assertEqual(8.5, result["A"]["best_score"])
        self.assertEqual("HK2", result["A"]["result_term"])
        self.assertEqual("failed", result["B"]["learning_status"])
        self.assertEqual("passed", result["C"]["learning_status"])
        self.assertEqual({}, academic.course_learning_results([]))

    def test_study_groups_follow_curriculum_not_title_keywords(self):
        self.assertEqual(
            "software",
            academic.course_study_group({"code": "COMP361", "category": "Công nghệ phần mềm"}),
        )
        self.assertEqual(
            "ai", academic.course_study_group({"code": "COMP373", "category": "Khoa học dữ liệu"})
        )
        self.assertEqual(
            "software", academic.course_study_group({"code": "COMP382", "category": "Tốt nghiệp"})
        )
        self.assertEqual(
            "ai", academic.course_study_group({"code": "COMP384", "category": "Tốt nghiệp"})
        )
        self.assertEqual(
            "common",
            academic.course_study_group(
                {"code": "COMP261", "category": "Cơ sở ngành", "name": "Trí tuệ nhân tạo"}
            ),
        )
        self.assertEqual(
            "common", academic.course_study_group({"code": "COMP383", "category": "Tốt nghiệp"})
        )

    def test_letter_grade_boundaries(self):
        for value, letter, point in [
            (10, "A", 4),
            (9.99, "A", 4),
            (8.5, "A", 4),
            (8.49, "B+", 3.5),
            (8, "B+", 3.5),
            (7.99, "B", 3),
            (7, "B", 3),
            (6.99, "C+", 2.5),
            (6.5, "C+", 2.5),
            (6.49, "C", 2),
            (5.5, "C", 2),
            (5.49, "D+", 1.5),
            (5, "D+", 1.5),
            (4.99, "D", 1),
            (4, "D", 1),
            (3.99, "F", 0),
            (0, "F", 0),
        ]:
            with self.subTest(score=value):
                result = academic.grade_scale(value)
                self.assertEqual(letter, result["letter_grade"])
                self.assertEqual(point, result["grade_point"])

    def test_gpa4_is_credit_weighted_letter_points(self):
        rows = [
            {"course_code": "A", "credits": 3, "score": 8.5, "counts_toward_degree": 1},
            {"course_code": "B", "credits": 2, "score": 7, "counts_toward_degree": 1},
            {"course_code": "C", "credits": 1, "score": 3.9, "counts_toward_degree": 1},
            {"course_code": "PE", "credits": 4, "score": 10, "counts_toward_degree": 0},
        ]
        self.assertEqual(3.0, academic.summarize_grades(rows, 125)["gpa4"])
        self.assertIsNone(academic.summarize_grades([], 125)["gpa4"])

    def test_gpa4_preserves_plus_half_points(self):
        rows = [
            {"course_code": "A", "credits": 3, "score": 8.2, "counts_toward_degree": 1},
            {"course_code": "B", "credits": 2, "score": 6.7, "counts_toward_degree": 1},
            {"course_code": "C", "credits": 1, "score": 5.2, "counts_toward_degree": 1},
        ]
        self.assertEqual(2.83, academic.summarize_grades(rows, 125)["gpa4"])

    def test_empty_gpa(self):
        self.assertIsNone(academic.summarize_grades([], 125)["gpa"])


if __name__ == "__main__":
    unittest.main(verbosity=2)
