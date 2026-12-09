package com.example.duancongnghe;

import static org.junit.Assert.*;

import org.junit.Test;

public class ChoiceLabelsTest {
  @Test
  public void semesterLabelsAreReadableWithoutChangingRawKeys() {
    assertEquals("Học kỳ 1 · 2024–2025", ChoiceLabels.display("HK1 2024–2025"));
    assertEquals("Học kỳ 2 · 2024–2025", ChoiceLabels.display("HK2 2024-2025"));
    assertEquals("Học kỳ 1", ChoiceLabels.primary("HK1 2024–2025"));
    assertEquals("Năm học 2024–2025", ChoiceLabels.secondary("HK1 2024–2025"));
    assertEquals("Học kỳ 5", ChoiceLabels.display("Kỳ 5"));
    assertEquals("Tất cả học kỳ", ChoiceLabels.display("Tất cả học kỳ"));
  }

  @Test
  public void courseAndStudentMetadataStaySeparate() {
    assertEquals("Cơ sở dữ liệu", ChoiceLabels.primary("COMP211 · Cơ sở dữ liệu"));
    assertEquals("COMP211", ChoiceLabels.secondary("COMP211 · Cơ sở dữ liệu"));
    assertEquals("Trần Quốc Huy", ChoiceLabels.primary("sv01 · Trần Quốc Huy"));
    assertEquals("Đã đạt", ChoiceLabels.primary("Đã đạt"));
    assertEquals("", ChoiceLabels.secondary("Đã đạt"));
  }

  @Test
  public void searchAcceptsOldSemesterCodesAndAccentlessNames() {
    assertTrue(
        ChoiceLabels.searchKey("HK1 2024–2025").contains(AcademicText.searchKey("hoc ky 1")));
    assertTrue(ChoiceLabels.searchKey("HK1 2024–2025").contains(AcademicText.searchKey("hk1")));
    assertTrue(ChoiceLabels.searchKey("Kỳ 5").contains(AcademicText.searchKey("ky5")));
    assertTrue(
        ChoiceLabels.searchKey("COMP211 · Cơ sở dữ liệu")
            .contains(AcademicText.searchKey("co so du lieu")));
  }
}
