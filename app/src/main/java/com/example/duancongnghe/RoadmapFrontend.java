package com.example.duancongnghe;

import android.view.View;
import android.widget.EditText;
import android.widget.LinearLayout;
import java.util.ArrayList;
import java.util.List;
import java.util.TreeSet;

/** XML presentation + session-only example state. Intentionally no ApiClient dependency. */
final class RoadmapFrontend {
  private final MainActivity a;
  private final Ui ui;
  private final RoadmapDrafts drafts = new RoadmapDrafts();
  private String pendingGoal = "";
  private int pendingDirection, pendingPace, pendingStart = 4;
  private static final String[] PACES = {"Cân bằng", "Nhẹ nhàng", "Tập trung"};
  private static final String[] TERMS = {
    "Học kỳ 1",
    "Học kỳ 2",
    "Học kỳ 3",
    "Học kỳ 4",
    "Học kỳ 5",
    "Học kỳ 6",
    "Học kỳ 7",
    "Học kỳ 8",
    "Học kỳ 9",
    "Học kỳ 10",
    "Học kỳ 11",
    "Học kỳ 12"
  };

  RoadmapFrontend(MainActivity a) {
    this.a = a;
    ui = a.ui;
  }

  private LinearLayout list(View v, int id) {
    return v.findViewById(id);
  }

  private ChoiceField choice(View v, int id, String[] labels, int selected) {
    ChoiceField f = v.findViewById(id);
    f.setOptions(labels, selected);
    return f;
  }

  private int terms(RoadmapDrafts.Plan p) {
    TreeSet<Integer> t = new TreeSet<>();
    for (RoadmapDrafts.Course c : p.courses) t.add(c.term);
    return t.size();
  }

  void overview() {
    View v = ui.screen(R.layout.screen_roadmap_overview);
    Ui.text(v, R.id.rp_count, "Lộ trình của tôi · " + drafts.plans.size());
    Ui.show(v.findViewById(R.id.rp_empty), drafts.plans.isEmpty());
    for (RoadmapDrafts.Plan p : drafts.plans) {
      View card = ui.inflate(R.layout.item_roadmap_plan, list(v, R.id.rp_plans));
      Ui.text(card, R.id.rp_card_name, p.name);
      Ui.text(
          card,
          R.id.rp_card_summary,
          p.credits() + " tín chỉ · " + terms(p) + " học kỳ · " + p.pace);
      Ui.text(card, R.id.rp_card_goal, p.goal);
      Ui.click(card, R.id.rp_card_open, () -> a.open("Chi tiết lộ trình", () -> detail(p)));
    }
    Ui.click(
        v,
        R.id.rp_start,
        () ->
            a.open(
                "Đề xuất lộ trình",
                () -> preferences(pendingGoal, pendingDirection, pendingPace, pendingStart)));
    Ui.click(v, R.id.rp_manual, () -> a.open("Tạo lộ trình", () -> edit(null)));
  }

  void addCatalogCourse(String code, String name, int credits) {
    View v = ui.screen(R.layout.screen_roadmap_add);
    Ui.text(v, R.id.rp_catalog_course, code + " · " + credits + " tín chỉ\n" + name);
    List<RoadmapDrafts.Plan> available = new ArrayList<>();
    for (RoadmapDrafts.Plan p : drafts.plans) {
      boolean used = false;
      for (RoadmapDrafts.Course c : p.courses) if (c.code.equals(code)) used = true;
      if (!used) available.add(p);
    }
    ChoiceField plan =
        choice(
            v, R.id.rp_catalog_plan, available.stream().map(p -> p.name).toArray(String[]::new), 0);
    ChoiceField term = choice(v, R.id.rp_catalog_term, TERMS, 4);
    if (available.isEmpty()) {
      plan.setEnabled(false);
      v.findViewById(R.id.rp_catalog_save).setEnabled(false);
      Ui.text(
          v,
          R.id.rp_catalog_save,
          drafts.plans.isEmpty()
              ? "Tạo lộ trình trước khi thêm môn"
              : "Môn đã có trong tất cả lộ trình");
    }
    Ui.click(
        v,
        R.id.rp_catalog_save,
        () -> {
          RoadmapDrafts.Plan p = available.get(plan.selected());
          p.add(new RoadmapDrafts.Course(code, name, credits, term.selected() + 1));
          a.tab(2);
          a.open("Chi tiết lộ trình", () -> detail(p));
          ui.toast("Đã thêm vào bản xem trước.");
        });
    Ui.click(v, R.id.rp_catalog_overview, () -> a.tab(2));
  }

  private void preferences(String goal, int direction, int pace, int start) {
    View v = ui.screen(R.layout.screen_roadmap_preferences);
    EditText field = v.findViewById(R.id.rp_goal);
    field.setText(goal);
    ChoiceField d =
        choice(
            v,
            R.id.rp_direction,
            new String[] {"Kỹ thuật phần mềm", "Trí tuệ nhân tạo", "Chưa xác định"},
            direction);
    ChoiceField speed = choice(v, R.id.rp_pace, PACES, pace);
    ChoiceField term = choice(v, R.id.rp_start_term, java.util.Arrays.copyOf(TERMS, 10), start);
    Ui.click(
        v,
        R.id.rp_generate,
        () -> {
          if (!Ui.required(field, "Nhập mục tiêu học tập để tiếp tục.")) return;
          String value = Ui.value(field);
          int di = d.selected(), sp = speed.selected(), st = term.selected();
          pendingGoal = value;
          pendingDirection = di;
          pendingPace = sp;
          pendingStart = st;
          a.open("Phương án gợi ý", () -> suggestions(value, di, sp, st));
        });
  }

  private void suggestions(String goal, int direction, int pace, int start) {
    View v = ui.screen(R.layout.screen_roadmap_suggestions);
    Ui.text(v, R.id.rp_goal_summary, goal);
    // Put the preferred pace first; all options remain examples, not an AI response.
    int[] order = {pace, (pace + 1) % 3, (pace + 2) % 3};
    String[] reasons = {
      "Chia đều khối lượng, dành thời gian cho thực hành và củng cố kiến thức.",
      "Ít học phần mỗi kỳ hơn, phù hợp để hình dung một lịch học thư thả.",
      "Tập trung nhiều học phần hơn ở kỳ đầu, dành kỳ sau cho các mục tiêu khác."
    };
    for (int index : order) {
      RoadmapDrafts.Plan p = RoadmapDrafts.suggestion(PACES[index]);
      p.goal = goal;
      for (RoadmapDrafts.Course c : p.courses) c.term += start - 4;
      View card = ui.inflate(R.layout.item_roadmap_suggestion, list(v, R.id.rp_suggestions));
      Ui.text(
          card, R.id.rp_suggestion_name, PACES[index] + (index == pace ? " · Bạn ưu tiên" : ""));
      Ui.text(card, R.id.rp_suggestion_summary, p.credits() + " tín chỉ · " + terms(p) + " học kỳ");
      Ui.text(
          card,
          R.id.rp_suggestion_reason,
          reasons[index] + " Đây là phân bổ mẫu, chưa phân tích điều kiện học vụ.");
      Ui.click(
          card,
          R.id.rp_use,
          () -> {
            RoadmapDrafts.Plan saved = drafts.save(p);
            a.tab(2);
            a.open("Chi tiết lộ trình", () -> detail(saved));
            ui.toast("Đã thêm phương án vào bản xem trước.");
          });
    }
    Ui.click(v, R.id.rp_change_goal, a::back);
  }

  private void detail(RoadmapDrafts.Plan p) {
    View v = ui.screen(R.layout.screen_roadmap_detail);
    Ui.text(v, R.id.rp_detail_name, p.name);
    Ui.text(v, R.id.rp_detail_goal, p.goal);
    Ui.text(v, R.id.rp_detail_meta, "Bản nháp · " + p.pace + " · Dữ liệu ví dụ");
    Ui.text(v, R.id.rp_summary, p.credits() + " tín chỉ · " + terms(p) + " học kỳ");
    TreeSet<Integer> semesters = new TreeSet<>();
    for (RoadmapDrafts.Course c : p.courses) semesters.add(c.term);
    for (int term : semesters) {
      View group = ui.inflate(R.layout.item_roadmap_term, list(v, R.id.rp_terms));
      int credits = 0;
      for (RoadmapDrafts.Course c : p.courses)
        if (c.term == term) {
          credits += c.credits;
          View row = ui.inflate(R.layout.item_roadmap_course, list(group, R.id.rp_term_courses));
          Ui.text(row, R.id.rp_course_meta, c.code + " · " + c.credits + " tín chỉ");
          Ui.text(row, R.id.rp_course_name, c.name);
          Ui.click(
              row, R.id.rp_course_edit, () -> a.open("Chỉnh sửa học phần", () -> course(p, c)));
        }
      Ui.text(group, R.id.rp_term_title, "Học kỳ " + term + " · " + credits + " tín chỉ");
    }
    Ui.show(v.findViewById(R.id.rp_course_empty), p.courses.isEmpty());
    Ui.click(v, R.id.rp_add_course, () -> a.open("Thêm học phần", () -> course(p, null)));
    Ui.click(v, R.id.rp_edit, () -> a.open("Chỉnh sửa lộ trình", () -> edit(p)));
    Ui.click(
        v,
        R.id.rp_delete,
        () ->
            ui.confirm(
                "Xóa lộ trình?",
                "Xóa “" + p.name + "” khỏi bản xem trước?",
                "Xóa lộ trình",
                "Hủy",
                () -> {
                  drafts.remove(p.id);
                  a.back();
                  ui.toast("Đã xóa lộ trình ví dụ.");
                }));
  }

  private void edit(RoadmapDrafts.Plan original) {
    View v = ui.screen(R.layout.screen_roadmap_edit);
    Ui.text(
        v, R.id.rp_form_title, original == null ? "Tạo lộ trình thủ công" : "Chỉnh sửa lộ trình");
    EditText name = v.findViewById(R.id.rp_name), goal = v.findViewById(R.id.rp_edit_goal);
    if (original != null) {
      name.setText(original.name);
      goal.setText(original.goal);
    }
    int pace = 0;
    if (original != null)
      for (int i = 0; i < PACES.length; i++) if (PACES[i].equals(original.pace)) pace = i;
    ChoiceField speed = choice(v, R.id.rp_edit_pace, PACES, pace);
    Ui.click(
        v,
        R.id.rp_save,
        () -> {
          if (!Ui.required(name, "Nhập tên lộ trình.")
              || !Ui.required(goal, "Nhập mục tiêu học tập.")) return;
          if (original == null)
            drafts.save(
                new RoadmapDrafts.Plan(Ui.value(name), Ui.value(goal), PACES[speed.selected()]));
          else {
            original.name = Ui.value(name);
            original.goal = Ui.value(goal);
            original.pace = PACES[speed.selected()];
          }
          a.back();
          ui.toast("Đã lưu trong bản xem trước.");
        });
    Ui.click(v, R.id.rp_cancel, a::back);
  }

  private void course(RoadmapDrafts.Plan p, RoadmapDrafts.Course original) {
    View v = ui.screen(R.layout.screen_roadmap_course);
    List<RoadmapDrafts.Course> available = new ArrayList<>();
    for (RoadmapDrafts.Course c : RoadmapDrafts.catalog()) {
      boolean used = false;
      for (RoadmapDrafts.Course x : p.courses) if (x.code.equals(c.code)) used = true;
      if (!used || original != null && original.code.equals(c.code)) available.add(c);
    }
    if (original != null && available.stream().noneMatch(c -> c.code.equals(original.code)))
      available.add(original.copy());
    String[] labels = new String[available.size()];
    int selected = 0;
    for (int i = 0; i < labels.length; i++) {
      RoadmapDrafts.Course c = available.get(i);
      labels[i] = c.code + " · " + c.name;
      if (original != null && original.code.equals(c.code)) selected = i;
    }
    ChoiceField courses = choice(v, R.id.rp_course, labels, selected);
    courses.setEnabled(original == null && !available.isEmpty());
    ChoiceField term =
        choice(v, R.id.rp_course_term, TERMS, original == null ? 4 : original.term - 1);
    Ui.show(v.findViewById(R.id.rp_course_remove), original != null);
    if (available.isEmpty()) {
      Ui.text(v, R.id.rp_course_save, "Đã thêm tất cả học phần ví dụ");
      v.findViewById(R.id.rp_course_save).setEnabled(false);
    }
    Ui.click(
        v,
        R.id.rp_course_save,
        () -> {
          if (original != null) original.term = term.selected() + 1;
          else {
            RoadmapDrafts.Course c = available.get(courses.selected()).copy();
            c.term = term.selected() + 1;
            p.add(c);
          }
          a.back();
        });
    Ui.click(
        v,
        R.id.rp_course_remove,
        () ->
            ui.confirm(
                "Xóa học phần?",
                original == null ? "" : original.name,
                "Xóa",
                "Hủy",
                () -> {
                  p.courses.remove(original);
                  a.back();
                }));
  }
}
