package com.example.duancongnghe;

import static org.junit.Assert.*;

import org.junit.Test;

public class RoadmapDraftsTest {
  @Test
  public void crudAndCopiesDoNotMutateSuggestions() {
    RoadmapDrafts s = new RoadmapDrafts();
    assertEquals(2, s.plans.size());
    RoadmapDrafts.Plan template = RoadmapDrafts.suggestion("Cân bằng");
    RoadmapDrafts.Plan p = s.save(template);
    p.name = "Đổi tên";
    p.courses.remove(0);
    assertEquals(6, template.courses.size());
    assertEquals(3, s.plans.size());
    assertTrue(s.remove(p.id));
    assertFalse(s.remove(p.id));
    assertEquals(2, s.plans.size());
  }

  @Test
  public void duplicateCoursesAndCreditTotals() {
    RoadmapDrafts.Plan p = RoadmapDrafts.suggestion("Cân bằng");
    assertEquals(18, p.credits());
    assertFalse(p.add(p.courses.get(0).copy()));
    p.courses.get(0).term = 6;
    assertEquals(6, p.courses.get(0).term);
    RoadmapDrafts s = new RoadmapDrafts();
    s.plans.clear();
    assertTrue(s.plans.isEmpty());
  }
}
