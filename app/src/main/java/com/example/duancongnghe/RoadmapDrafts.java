package com.example.duancongnghe;

import java.util.ArrayList;
import java.util.List;

/** Frontend-only examples. No API, persistence or academic eligibility decisions. */
final class RoadmapDrafts {
  static final class Course {
    final String code, name;
    final int credits;
    int term;

    Course(String code, String name, int credits, int term) {
      this.code = code;
      this.name = name;
      this.credits = credits;
      this.term = term;
    }

    Course copy() {
      return new Course(code, name, credits, term);
    }
  }

  static final class Plan {
    long id;
    String name, goal, pace;
    final List<Course> courses = new ArrayList<>();

    Plan(String name, String goal, String pace) {
      this.name = name;
      this.goal = goal;
      this.pace = pace;
    }

    int credits() {
      int n = 0;
      for (Course c : courses) n += c.credits;
      return n;
    }

    boolean add(Course c) {
      for (Course x : courses) if (x.code.equals(c.code)) return false;
      courses.add(c);
      return true;
    }

    Plan copy() {
      Plan p = new Plan(name, goal, pace);
      p.id = id;
      for (Course c : courses) p.courses.add(c.copy());
      return p;
    }
  }

  final List<Plan> plans = new ArrayList<>();
  private long nextId = 1;

  RoadmapDrafts() {
    save(suggestion("Cân bằng"));
    save(suggestion("Nhẹ nhàng"));
  }

  Plan save(Plan source) {
    Plan p = source.copy();
    p.id = nextId++;
    plans.add(p);
    return p;
  }

  boolean remove(long id) {
    return plans.removeIf(p -> p.id == id);
  }

  static List<Course> catalog() {
    List<Course> c = new ArrayList<>();
    c.add(new Course("COMP267", "Lập trình hướng đối tượng", 3, 5));
    c.add(new Course("COMP271", "Cấu trúc dữ liệu và giải thuật", 3, 5));
    c.add(new Course("COMP211", "Cơ sở dữ liệu", 3, 5));
    c.add(new Course("COMP272", "Lập trình ứng dụng với Java", 3, 6));
    c.add(new Course("COMP301", "Phân tích thiết kế hệ thống", 3, 6));
    c.add(new Course("COMP370", "Lập trình nâng cao (Python)", 3, 6));
    return c;
  }

  static Plan suggestion(String pace) {
    Plan p =
        new Plan(
            "Lộ trình " + pace.toLowerCase(java.util.Locale.ROOT),
            "Củng cố nền tảng và phát triển kỹ năng phần mềm",
            pace);
    int i = 0;
    for (Course c : catalog()) {
      if (pace.equals("Nhẹ nhàng")) c.term = 5 + i / 2;
      else if (pace.equals("Tập trung")) c.term = 5 + i / 4;
      p.add(c);
      i++;
    }
    return p;
  }
}
