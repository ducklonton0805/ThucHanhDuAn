package com.example.duancongnghe;

import java.text.Normalizer;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Pure text helpers shared by course search and semester sorting. */
final class AcademicText {
  private static final Pattern MARKS = Pattern.compile("\\p{M}+");
  private static final Pattern SPACE = Pattern.compile("\\s+");
  private static final Pattern YEAR = Pattern.compile("(?:19|20)\\d{2}");
  private static final Pattern TERM = Pattern.compile("(?:hk|hoc\\s*ky)\\s*(\\d{1,2})(?=\\D|$)");

  private static String folded(String value) {
    return MARKS
        .matcher(Normalizer.normalize(value, Normalizer.Form.NFD))
        .replaceAll("")
        .replace('đ', 'd')
        .replace('Đ', 'D')
        .toLowerCase(Locale.ROOT);
  }

  static String searchKey(String value) {
    return SPACE.matcher(folded(value)).replaceAll("");
  }

  private static int year(String value) {
    Matcher match = YEAR.matcher(value);
    return match.find() ? Integer.parseInt(match.group()) : Integer.MAX_VALUE;
  }

  private static int term(String value) {
    Matcher match = TERM.matcher(folded(value));
    return match.find() ? Integer.parseInt(match.group(1)) : Integer.MAX_VALUE;
  }

  static int compareTerms(String left, String right) {
    int result = Integer.compare(year(left), year(right));
    if (result == 0) result = Integer.compare(term(left), term(right));
    return result == 0 ? folded(left).compareTo(folded(right)) : result;
  }
}
