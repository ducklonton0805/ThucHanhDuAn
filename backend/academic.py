"""Pure academic policies shared by the SQL API and data bootstrap."""

from decimal import Decimal, ROUND_HALF_UP


def course_score(attendance, midterm, final):
    value = (
        Decimal(str(attendance)) * Decimal("0.1")
        + Decimal(str(midterm)) * Decimal("0.3")
        + Decimal(str(final)) * Decimal("0.6")
    )
    return float(value.quantize(Decimal("0.01"), rounding=ROUND_HALF_UP))


def grade_scale(score):
    for lower, letter, point in (
        (8.5, "A", 4),
        (8, "B+", 3.5),
        (7, "B", 3),
        (6.5, "C+", 2.5),
        (5.5, "C", 2),
        (5, "D+", 1.5),
        (4, "D", 1),
    ):
        if score >= lower:
            return {"letter_grade": letter, "grade_point": point}
    return {"letter_grade": "F", "grade_point": 0}


def grade_result(row):
    return {**row, **grade_scale(row["score"])}


def summarize_grades(rows, required):
    best = {}
    for row in rows:
        code = row["course_code"]
        if row["counts_toward_degree"] and (code not in best or row["score"] > best[code]["score"]):
            best[code] = row
    credits = sum(r["credits"] for r in best.values())
    earned = sum(r["credits"] for r in best.values() if r["score"] >= 4)
    weighted = sum(Decimal(str(r["score"])) * r["credits"] for r in best.values())
    gpa = (
        float((weighted / credits).quantize(Decimal("0.01"), rounding=ROUND_HALF_UP))
        if credits
        else None
    )
    weighted4 = sum(
        Decimal(str(grade_scale(r["score"])["grade_point"])) * r["credits"] for r in best.values()
    )
    gpa4 = (
        float((weighted4 / credits).quantize(Decimal("0.01"), rounding=ROUND_HALF_UP))
        if credits
        else None
    )
    return {
        "gpa": gpa,
        "gpa4": gpa4,
        "earned_credits": earned,
        "attempted_credits": credits,
        "remaining_credits": max(0, required - earned),
        "required_credits": required,
        "course_count": len(best),
        "policy": "highest_per_course",
        "scale": 10,
    }


def course_learning_results(grades):
    best = {}
    for row in grades:
        code = row["course_code"]
        if code not in best or row["score"] > best[code]["score"]:
            best[code] = row
    return {
        code: {
            "learning_status": "passed" if row["score"] >= 4 else "failed",
            "best_score": row["score"],
            "result_term": row["term"],
            "best_letter_grade": grade_scale(row["score"])["letter_grade"],
            "best_grade_point": grade_scale(row["score"])["grade_point"],
        }
        for code, row in best.items()
    }


def course_study_group(course):
    # Source labels stay unchanged; this is a display/filter taxonomy.
    if course["category"] == "Công nghệ phần mềm" or course["code"] == "COMP382":
        return "software"
    if course["category"] == "Khoa học dữ liệu" or course["code"] == "COMP384":
        return "ai"
    return "common"
