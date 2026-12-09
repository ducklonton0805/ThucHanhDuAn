package com.example.duancongnghe;

import static org.junit.Assert.*;

import org.junit.Test;

public class SearchHistoryTest {
  @Test
  public void remembersNewestAndDeduplicatesWithoutAccents() {
    SearchHistory h = new SearchHistory();
    h.remember("  Cơ   sở dữ liệu  ");
    h.remember("Java");
    h.remember("co so du lieu");
    assertEquals(2, h.items().size());
    assertEquals("co so du lieu", h.items().get(0));
    assertEquals("Java", h.items().get(1));
    h.remove("CƠ SỞ DỮ LIỆU");
    assertEquals(1, h.items().size());
  }

  @Test
  public void boundedEmptySafeAndIndependent() {
    SearchHistory h = new SearchHistory(), other = new SearchHistory();
    h.remember(" ");
    assertTrue(h.items().isEmpty());
    for (int i = 0; i < 20; i++) h.remember("COMP" + i);
    assertEquals(8, h.items().size());
    assertEquals("COMP19", h.items().get(0));
    assertTrue(other.items().isEmpty());
    h.remember(new String(new char[120]).replace('\0', 'a'));
    assertEquals(80, h.items().get(0).length());
    try {
      h.items().clear();
      fail("History list must be immutable");
    } catch (UnsupportedOperationException expected) {
    }
  }
}
