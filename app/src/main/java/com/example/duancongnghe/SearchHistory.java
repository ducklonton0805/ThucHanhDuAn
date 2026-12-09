package com.example.duancongnghe;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/** Bounded recent queries; no keystroke logging. */
final class SearchHistory {
  private final List<String> queries = new ArrayList<>();

  List<String> items() {
    return Collections.unmodifiableList(new ArrayList<>(queries));
  }

  void remember(String query) {
    String value = query.trim().replaceAll("\\s+", " ");
    if (value.length() > 80) value = value.substring(0, 80);
    if (value.isEmpty() || AcademicText.searchKey(value).isEmpty()) return;
    remove(value);
    queries.add(0, value);
    while (queries.size() > 8) queries.remove(queries.size() - 1);
  }

  void remove(String query) {
    String key = AcademicText.searchKey(query);
    queries.removeIf(s -> AcademicText.searchKey(s).equals(key));
  }
}
