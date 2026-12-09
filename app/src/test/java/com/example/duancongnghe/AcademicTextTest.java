package com.example.duancongnghe;

import static org.junit.Assert.*;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import org.junit.Test;

public class AcademicTextTest {
  @Test
  public void vietnameseSearchIgnoresAccentsCaseAndSpaces() {
    assertEquals(AcademicText.searchKey("Cơ sở dữ liệu"), AcademicText.searchKey("co so du lieu"));
    assertEquals(
        AcademicText.searchKey("Đồ hoạ máy tính"), AcademicText.searchKey("do hoa may tinh"));
    assertEquals(AcademicText.searchKey("COMP 103"), AcademicText.searchKey("comp103"));
    assertTrue(AcademicText.searchKey("Toán rời rạc").contains(AcademicText.searchKey("toan roi")));
    assertTrue(
        AcademicText.searchKey("Hệ quản trị Cơ sở dữ liệu")
            .contains(AcademicText.searchKey("HE QUAN TRI")));
  }

  @Test
  public void semesterOrderIsYearThenSemester() {
    List<String> terms =
        new ArrayList<>(
            Arrays.asList(
                "HK1 2025–2026",
                "HK2 2024–2025",
                "HK1 2024–2025",
                "Học kỳ 3 2024–2025",
                "Chưa xác định"));
    terms.sort(AcademicText::compareTerms);
    assertEquals(
        Arrays.asList(
            "HK1 2024–2025",
            "HK2 2024–2025",
            "Học kỳ 3 2024–2025",
            "HK1 2025–2026",
            "Chưa xác định"),
        terms);
  }
}
