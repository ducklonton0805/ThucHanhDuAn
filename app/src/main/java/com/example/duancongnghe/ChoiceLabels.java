package com.example.duancongnghe;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Presentation labels only; callers keep their original keys and option order. */
final class ChoiceLabels {
  private static final Pattern TERM =
      Pattern.compile("(?iu)^HK\\s*(\\d{1,2})\\s+(\\d{4})\\s*[-–—/]\\s*(\\d{4})$");
  private static final Pattern NUMBER = Pattern.compile("(?iu)^(?:Kỳ|Ky)\\s+(\\d{1,2})$");

  static String display(String raw) {
    String value = raw.trim();
    Matcher term = TERM.matcher(value), number = NUMBER.matcher(value);
    if (term.matches())
      return "Học kỳ " + term.group(1) + " · " + term.group(2) + "–" + term.group(3);
    if (number.matches()) return "Học kỳ " + number.group(1);
    return value;
  }

  static String primary(String raw) {
    Matcher term = TERM.matcher(raw.trim());
    if (term.matches()) return "Học kỳ " + term.group(1);
    int separator = raw.indexOf(" · ");
    return separator > 0 ? raw.substring(separator + 3).trim() : display(raw);
  }

  static String secondary(String raw) {
    Matcher term = TERM.matcher(raw.trim());
    if (term.matches()) return "Năm học " + term.group(2) + "–" + term.group(3);
    int separator = raw.indexOf(" · ");
    return separator > 0 ? raw.substring(0, separator).trim() : "";
  }

  static String searchKey(String raw) {
    String alias = raw.replace('–', ' ').replace('—', ' ').replace('-', ' ');
    return AcademicText.searchKey(raw + " " + display(raw) + " " + alias);
  }
}
