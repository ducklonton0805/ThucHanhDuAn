package com.example.duancongnghe;

import android.view.View;
import android.widget.AdapterView;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;
import com.google.android.material.button.MaterialButton;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import org.json.JSONArray;
import org.json.JSONObject;

/** Routes and binds XML screens to the existing role-protected API. No widget construction. */
final class ServerScreens {
  final ApiClient api;
  JSONObject user;
  private final MainActivity a;
  private final Ui ui;
  private View active;
  private int generation;
  private boolean saving;
  private int notificationUnread = -1;

  private interface Result {
    void draw(Object value);
  }

  private interface Row {
    void draw(JSONObject row);
  }

  ServerScreens(MainActivity activity) {
    a = activity;
    ui = a.ui;
    api = new ApiClient(a);
  }

  boolean loggedIn() {
    return user != null;
  }

  boolean admin() {
    return loggedIn() && user.optString("role").equals("admin");
  }

  void page() {
    generation++;
    active = null;
  }

  private View screen(int layout) {
    active = ui.screen(layout);
    return active;
  }

  private <T extends View> T v(int id) {
    return active.findViewById(id);
  }

  private LinearLayout list(int id) {
    return v(id);
  }

  private EditText edit(int id) {
    return v(id);
  }

  private ChoiceField choice(int id) {
    return v(id);
  }

  private String value(int id) {
    return Ui.value(edit(id));
  }

  private void text(int id, String value) {
    Ui.text(active, id, value);
  }

  private void fact(int id, String value) {
    ui.fact(v(id), value);
  }

  private void show(int id, boolean visible) {
    Ui.show(v(id), visible);
  }

  private void on(int id, Runnable action) {
    Ui.click(active, id, action);
  }

  private String score(double value) {
    return String.format(Locale.US, "%.2f", value);
  }

  private String point(JSONObject row, String key) {
    return String.format(Locale.US, "%.1f", row.optDouble(key));
  }

  private void each(JSONArray rows, Row action) {
    for (int i = 0; i < rows.length(); i++) action.draw(rows.optJSONObject(i));
  }

  private List<JSONObject> objects(JSONArray rows) {
    List<JSONObject> result = new ArrayList<>();
    each(rows, result::add);
    return result;
  }

  private String[] labels(List<JSONObject> rows, String key, String name) {
    return rows.stream()
        .map(r -> r.optString(key) + " · " + r.optString(name))
        .toArray(String[]::new);
  }

  private void load(String path, JSONObject body, Result result) {
    int token = generation;
    LinearLayout messages = list(R.id.page_messages);
    View status = ui.inflate(R.layout.view_loading, messages);
    api.request(
        path,
        body,
        (value, error) -> {
          if (token != generation) return;
          messages.removeView(status);
          if (error != null) {
            View failure = ui.inflate(R.layout.view_error, messages);
            ui.bindNotice(failure.findViewById(R.id.error_notice), "Chưa hoàn thành", error, true);
            Ui.click(failure, R.id.error_retry, a::redraw);
            return;
          }
          result.draw(value);
        });
  }

  private void save(String path, JSONObject body, Runnable next) {
    if (saving) return;
    saving = true;
    int token = generation;
    api.request(
        path,
        body,
        (value, error) -> {
          saving = false;
          if (token != generation) return;
          if (error != null) {
            ui.toast(error);
            return;
          }
          ui.toast("Đã lưu thay đổi.");
          next.run();
        });
  }

  interface LoginFailure {
    void show(String message, boolean invalidCredentials);
  }

  void login(String username, String password, View button, LoginFailure failure) {
    button.setEnabled(false);
    api.request(
        "/login",
        ApiClient.json("username", username, "password", password),
        (value, error) -> {
          button.setEnabled(true);
          if (error != null) {
            boolean invalid =
                value instanceof JSONObject && ((JSONObject) value).optInt("_http_status") == 401;
            failure.show(
                invalid ? a.getString(R.string.login_invalid_credentials) : error, invalid);
            return;
          }
          JSONObject result = (JSONObject) value;
          api.token = result.optString("token");
          user = result.optJSONObject("user");
          a.enterSession();
        });
  }

  void logout() {
    roadmapFrontend = null;
    if (!api.token.isEmpty()) api.request("/logout", ApiClient.json(), (value, error) -> {});
    api.token = "";
    user = null;
    saving = false;
    notificationUnread = -1;
    generation++;
  }

  void tab(int index) {
    if (user.optInt("must_change") == 1) {
      password();
      return;
    }
    if (admin()) {
      switch (index) {
        case 0:
          adminHome();
          break;
        case 1:
          users();
          break;
        case 2:
          catalog();
          break;
        case 3:
          support();
          break;
        default:
          profile();
      }
    } else {
      switch (index) {
        case 0:
          home();
          break;
        case 1:
          catalog();
          break;
        case 2:
          plans();
          break;
        case 3:
          results();
          break;
        default:
          profile();
      }
    }
  }

  private void summary(View root) {
    Ui.text(root, R.id.summary_credits, "—");
    Ui.text(root, R.id.summary_gpa, "—");
    load(
        "/academic-summary",
        null,
        value -> {
          JSONObject row = (JSONObject) value;
          int done = row.optInt("earned_credits"), required = row.optInt("required_credits");
          Ui.text(root, R.id.summary_credits, done + " / " + required);
          Ui.text(root, R.id.summary_gpa, row.isNull("gpa4") ? "—" : score(row.optDouble("gpa4")));
          Ui.text(
              root,
              R.id.summary_gpa10,
              "Trung bình hệ 10: " + (row.isNull("gpa") ? "—" : score(row.optDouble("gpa"))));
          Ui.text(
              root,
              R.id.summary_remaining,
              "Còn "
                  + row.optInt("remaining_credits")
                  + " tín chỉ · Hoàn thành "
                  + (required > 0 ? done * 100 / required : 0)
                  + "%");
          android.widget.ProgressBar bar = root.findViewById(R.id.summary_progress);
          bar.setMax(required);
          bar.setProgress(done);
          bar.setContentDescription(done + " trên " + required + " tín chỉ");
        });
  }

  private void home() {
    View root = screen(R.layout.screen_student_home);
    text(R.id.student_name, user.optString("name"));
    text(R.id.student_meta, user.optString("major") + " · " + user.optString("cohort"));
    summary(root);
    on(R.id.home_results, () -> a.tab(3));
    on(R.id.home_plans, () -> a.tab(2));
    on(R.id.home_notifications, () -> a.open("Thông báo", this::notifications));
    on(R.id.home_support, () -> a.open("Yêu cầu hỗ trợ", this::support));
    on(R.id.home_ai, () -> a.open("Trợ lý AI", this::advice));
  }

  private void adminHome() {
    screen(R.layout.screen_admin_home);
    load(
        "/admin/dashboard",
        null,
        value -> {
          JSONObject row = (JSONObject) value;
          text(R.id.admin_student_count, String.valueOf(row.optInt("students")));
          text(R.id.admin_course_count, String.valueOf(row.optInt("courses")));
        });
    on(R.id.admin_users, () -> a.tab(1));
    on(R.id.admin_grades, () -> a.open("Quản lý điểm", this::adminGrades));
    on(R.id.admin_plans, () -> a.open("Lộ trình sinh viên", this::plans));
    on(R.id.admin_notifications, () -> a.open("Thông báo", this::notifications));
    on(R.id.admin_settings, () -> a.open("Cấu hình học vụ", this::settings));
    on(R.id.admin_audit, () -> a.open("Nhật ký", this::audit));
  }

  private void users() {
    screen(R.layout.screen_users);
    on(R.id.users_create, () -> a.open("Cấp tài khoản", this::createUser));
    load(
        "/admin/users",
        null,
        value ->
            each(
                (JSONArray) value,
                row ->
                    ui.item(
                        list(R.id.users_list),
                        row.optString("name"),
                        row.optString("username")
                            + " · "
                            + (row.optString("role").equals("admin")
                                ? "Quản trị viên"
                                : "Sinh viên")
                            + " · "
                            + (row.optInt("active") == 1 ? "Hoạt động" : "Đã khóa"),
                        R.drawable.ic_person,
                        () -> a.open("Chi tiết tài khoản", () -> account(row)))));
  }

  private void createUser() {
    screen(R.layout.screen_user_create);
    choice(R.id.user_role).setOptions(new String[] {"Sinh viên", "Quản trị viên"}, 0);
    on(
        R.id.user_save,
        () ->
            save(
                "/admin/users",
                ApiClient.json(
                    "username",
                    value(R.id.user_username),
                    "name",
                    value(R.id.user_name),
                    "role",
                    choice(R.id.user_role).selected() == 0 ? "student" : "admin",
                    "major",
                    value(R.id.user_major),
                    "cohort",
                    value(R.id.user_cohort),
                    "password",
                    edit(R.id.user_password).getText().toString()),
                a::back));
  }

  private void account(JSONObject row) {
    screen(R.layout.screen_account_detail);
    text(R.id.page_title, row.optString("name"));
    text(R.id.page_subtitle, row.optString("username"));
    fact(R.id.account_major, row.optString("major") + " · " + row.optString("cohort"));
    show(R.id.account_student_actions, row.optString("role").equals("student"));
    text(R.id.account_toggle, row.optInt("active") == 1 ? "Khóa tài khoản" : "Mở tài khoản");
    on(
        R.id.account_toggle,
        () ->
            ui.confirm(
                "Xác nhận thay đổi quyền truy cập?",
                "",
                "Xác nhận",
                "Hủy",
                () ->
                    save(
                        "/admin/account",
                        ApiClient.json("id", row.optInt("id"), "active", 1 - row.optInt("active")),
                        a::back)));
    on(
        R.id.account_reset,
        () ->
            save(
                "/admin/account",
                ApiClient.json(
                    "id",
                    row.optInt("id"),
                    "password",
                    edit(R.id.account_password).getText().toString()),
                a::back));
  }

  private String state(JSONObject c) {
    switch (c.optString("learning_status")) {
      case "passed":
        return "Đã đạt";
      case "failed":
        return "Chưa đạt";
      default:
        return "Chưa có điểm";
    }
  }

  private void courseRow(LinearLayout parent, JSONObject course) {
    courseRow(parent, course, () -> {});
  }

  private void courseRow(LinearLayout parent, JSONObject course, Runnable beforeOpen) {
    View row = ui.inflate(R.layout.item_course, parent);
    Ui.text(row, R.id.item_title, course.optString("name"));
    Ui.text(
        row,
        R.id.item_subtitle,
        course.optString("code") + " · " + course.optInt("credits") + " tín chỉ");
    ((ImageView) row.findViewById(R.id.item_icon)).setImageResource(R.drawable.ic_book);
    TextView badge = row.findViewById(R.id.course_status);
    Ui.show(badge, !admin());
    String status =
        state(course)
            + (course.isNull("best_score")
                ? ""
                : " · "
                    + course.optString("best_letter_grade")
                    + " · "
                    + score(course.optDouble("best_score"))
                    + " / 10");
    ui.statusBadge(
        badge,
        status,
        course.optString("learning_status").equals("passed"),
        course.optString("learning_status").equals("failed"));
    row.setOnClickListener(v -> {
      beforeOpen.run();
      a.open("Chi tiết học phần", () -> course(course));
    });
  }

  private void catalog() {
    View root = screen(R.layout.screen_catalog);
    final int token = generation;
    if (admin()) text(R.id.page_title, "Quản lý học phần");
    String[] keys = {"", "common", "software", "ai"};
    String[] notes = {
      "Môn chung và các định hướng trong chương trình.",
      "Học vấn chung, nền tảng CNTT và học phần dùng chung.",
      "Định hướng Công nghệ phần mềm trong CTĐT HNUE.",
      "Nhóm Khoa học dữ liệu trong CTĐT HNUE."
    };
    int[] selected = {0};
    int[] ids = {R.id.group_all, R.id.group_common, R.id.group_software, R.id.group_ai};
    MaterialButton[] groups = new MaterialButton[4];
    for (int i = 0; i < 4; i++) {
      groups[i] = root.findViewById(ids[i]);
      groups[i].setEnabled(false);
    }
    show(R.id.catalog_create, admin());
    show(R.id.catalog_status, !admin());
    on(R.id.catalog_create, () -> a.open("Học phần", () -> editCourse(null)));
    on(R.id.catalog_curriculum, () -> a.open("Chương trình đào tạo", this::curriculum));
    ChoiceField filter = choice(R.id.catalog_status);
    filter.setOptions(new String[] {"Tất cả", "Đã đạt", "Chưa đạt", "Chưa có điểm"}, 0);
    EditText search = edit(R.id.catalog_search);
    CatalogSearchHistory recent =
        new CatalogSearchHistory(
            a,
            root,
            user.optString("id") + "|" + user.optString("username") + "|" + user.optString("role"));
    LinearLayout rows = list(R.id.catalog_list);
    load(
        "/courses",
        null,
        value -> {
          JSONArray courses = (JSONArray) value;
          List<String> searchKeys = new ArrayList<>();
          each(
              courses,
              c ->
                  searchKeys.add(
                      AcademicText.searchKey(c.optString("code") + " " + c.optString("name"))));
          Runnable render =
              () -> {
                if (token != generation) return;
                rows.removeAllViews();
                Ui.text(root, R.id.page_subtitle, notes[selected[0]]);
                for (int i = 0; i < 4; i++) {
                  boolean active = i == selected[0];
                  groups[i].setSelected(active);
                }
                String query = AcademicText.searchKey(Ui.value(search));
                String[] states = {"", "passed", "failed", "not_taken"};
                String chosen = admin() ? "" : states[Math.max(0, filter.selected())];
                int count = 0;
                for (int i = 0; i < courses.length(); i++) {
                  JSONObject c = courses.optJSONObject(i);
                  if (!searchKeys.get(i).contains(query)) continue;
                  if (!chosen.isEmpty() && !chosen.equals(c.optString("learning_status"))) continue;
                  if (selected[0] != 0 && !keys[selected[0]].equals(c.optString("study_group")))
                    continue;
                  count++;
                  courseRow(rows, c, recent::remember);
                }
                Ui.text(
                    root,
                    R.id.catalog_count,
                    count + " học phần" + (admin() ? "" : " · Theo kết quả của bạn"));
                if (count == 0)
                  ui.notice(
                      rows,
                      "Không có học phần phù hợp",
                      "Thử nhóm học phần, từ khóa hoặc trạng thái khác.",
                      false);
              };
          for (int i = 0; i < 4; i++) {
            final int index = i;
            groups[i].setEnabled(true);
            groups[i].setOnClickListener(v -> {
              selected[0] = index;
              render.run();
            });
          }
          filter
              .spinner()
              .setOnItemSelectedListener(
                  new AdapterView.OnItemSelectedListener() {
                    public void onNothingSelected(AdapterView<?> parent) {}

                    public void onItemSelected(
                        AdapterView<?> parent, View view, int position, long id) {
                      render.run();
                    }
                  });
          search.addTextChangedListener(new SimpleTextWatcher(render));
          render.run();
        });
  }

  private void course(JSONObject c) {
    screen(R.layout.screen_course_detail);
    text(R.id.course_meta, c.optString("code") + " · " + c.optInt("credits") + " tín chỉ");
    text(R.id.course_name, c.optString("name"));
    show(R.id.course_state, !admin() && c.has("learning_status"));
    show(R.id.course_result, !admin() && c.has("learning_status"));
    if (!admin() && c.has("learning_status")) {
      ui.statusBadge(
          v(R.id.course_state),
          state(c),
          c.optString("learning_status").equals("passed"),
          c.optString("learning_status").equals("failed"));
      fact(
          R.id.course_result,
          c.isNull("best_score")
              ? "Chưa có kết quả học phần."
              : "Điểm cao nhất: "
                  + score(c.optDouble("best_score"))
                  + " / 10 · "
                  + c.optString("best_letter_grade")
                  + " · "
                  + point(c, "best_grade_point")
                  + " / 4\n"
                  + c.optString("result_term"));
    }
    fact(R.id.course_category, c.optString("category"));
    String desc = c.optString("description");
    show(R.id.course_description, !desc.isEmpty() && !desc.contains("Quy tắc chọn theo nguồn"));
    fact(R.id.course_description, desc);
    show(R.id.course_edit, admin());
    show(R.id.course_add, !admin());
    on(R.id.course_edit, () -> a.open("Chỉnh học phần", () -> editCourse(c)));
    on(
        R.id.course_add,
        () ->
            a.open(
                "Thêm vào lộ trình",
                () ->
                    roadmap()
                        .addCatalogCourse(
                            c.optString("code"), c.optString("name"), c.optInt("credits"))));
  }

  private void curriculum() {
    screen(R.layout.screen_curriculum);
    load(
        "/curricula",
        null,
        value -> {
          JSONArray programs = (JSONArray) value;
          if (programs.length() == 0) {
            ui.notice(
                list(R.id.curriculum_list),
                "Chưa có chương trình",
                "Chương trình sẽ hiển thị khi được cập nhật.",
                false);
            return;
          }
          load(
              "/courses",
              null,
              coursesValue ->
                  each(
                      programs,
                      p -> {
                        View card =
                            ui.inflate(
                                R.layout.item_curriculum_program, list(R.id.curriculum_list));
                        Ui.text(card, R.id.program_title, p.optString("title"));
                        ui.fact(
                            card.findViewById(R.id.program_major),
                            p.optString("major_code") + " · " + p.optString("title"));
                        ui.fact(
                            card.findViewById(R.id.program_summary),
                            p.optInt("duration_years")
                                + " năm · "
                                + p.optInt("required_credits")
                                + " tín chỉ");
                        JSONArray groups = p.optJSONArray("structure");
                        if (groups != null)
                          for (int i = 0; i < groups.length(); i++) {
                            JSONArray g = groups.optJSONArray(i);
                            ui.fact(
                                card.findViewById(R.id.program_groups),
                                g.optString(0),
                                g.optInt(1) + " tín chỉ");
                          }
                        each(
                            (JSONArray) coursesValue,
                            c -> {
                              if (c.optString("source_program").equals(p.optString("code")))
                                courseRow(card.findViewById(R.id.program_courses), c);
                            });
                      }));
        });
  }

  private void editCourse(JSONObject old) {
    screen(R.layout.screen_course_edit);
    if (old != null) {
      text(R.id.edit_code, old.optString("code"));
      v(R.id.edit_code).setEnabled(false);
      text(R.id.edit_name, old.optString("name"));
      text(R.id.edit_credits, old.optString("credits"));
      text(R.id.edit_category, old.optString("category"));
      text(R.id.edit_prior, old.isNull("prerequisite") ? "" : old.optString("prerequisite"));
      String desc = old.optString("description");
      text(R.id.edit_description, desc.contains("Quy tắc chọn theo nguồn") ? "" : desc);
    }
    on(
        R.id.edit_course_save,
        () -> {
          Integer credits = integer(edit(R.id.edit_credits));
          if (credits == null) return;
          save(
              "/admin/course",
              ApiClient.json(
                  "code",
                  value(R.id.edit_code),
                  "name",
                  value(R.id.edit_name),
                  "credits",
                  credits,
                  "category",
                  value(R.id.edit_category),
                  "prerequisite",
                  value(R.id.edit_prior),
                  "description",
                  value(R.id.edit_description)),
              () -> a.tab(2));
        });
  }

  private void results() {
    View root = screen(R.layout.screen_results);
    summary(root);
    on(
        R.id.results_calculation,
        () -> a.open("Cách tính điểm", () -> screen(R.layout.screen_calculation)));
    ChoiceField filter = choice(R.id.results_term);
    LinearLayout rows = list(R.id.results_list);
    load(
        "/grades",
        null,
        value -> {
          List<JSONObject> ordered = objects((JSONArray) value);
          ordered.sort((l, r) -> {
            int cmp = AcademicText.compareTerms(l.optString("term"), r.optString("term"));
            return cmp != 0
                ? cmp
                : l.optString("course_code").compareTo(r.optString("course_code"));
          });
          if (ordered.isEmpty())
            ui.notice(
                rows, "Chưa có kết quả", "Điểm sẽ xuất hiện sau khi nhà trường cập nhật.", false);
          List<String> terms = new ArrayList<>();
          terms.add("Tất cả học kỳ");
          for (JSONObject g : ordered)
            if (!terms.contains(g.optString("term"))) terms.add(g.optString("term"));
          filter.setOptions(terms.toArray(new String[0]), 0);
          filter
              .spinner()
              .setOnItemSelectedListener(
                  new AdapterView.OnItemSelectedListener() {
                    public void onNothingSelected(AdapterView<?> parent) {}

                    public void onItemSelected(
                        AdapterView<?> parent, View view, int position, long id) {
                      rows.removeAllViews();
                      if (ordered.isEmpty())
                        ui.notice(
                            rows,
                            "Chưa có kết quả",
                            "Điểm sẽ xuất hiện sau khi nhà trường cập nhật.",
                            false);
                      for (JSONObject g : ordered)
                        if (position == 0 || g.optString("term").equals(terms.get(position)))
                          gradeRow(rows, g, false);
                    }
                  });
        });
  }

  private void gradeRow(LinearLayout parent, JSONObject grade, boolean management) {
    View row = ui.inflate(R.layout.item_grade, parent);
    Ui.text(row, R.id.grade_name, grade.optString(management ? "course" : "name"));
    Ui.text(
        row,
        R.id.grade_meta,
        management
            ? grade.optString("course_code") + " · " + grade.optString("student")
            : grade.optString("course_code") + " · " + grade.optInt("credits") + " tín chỉ");
    Ui.text(row, R.id.grade_total, score(grade.optDouble("score")));
    Ui.text(
        row,
        R.id.grade_letter,
        grade.optString("letter_grade") + " · " + point(grade, "grade_point") + " / 4");
    boolean passed = grade.optDouble("score") >= 4;
    row.findViewById(R.id.grade_total).setActivated(!passed);
    ui.statusBadge(
        row.findViewById(R.id.grade_status), passed ? "Đã đạt" : "Chưa đạt", passed, !passed);
    Ui.text(
        row,
        R.id.grade_state,
        grade.optString("term") + " · " + (management ? "Chỉnh sửa điểm" : "Xem chi tiết"));
    row.setOnClickListener(v ->
        a.open(
            management ? "Cập nhật điểm" : "Điểm thành phần",
            () -> {
              if (management) gradeForm(grade);
              else gradeDetail(grade);
            }));
  }

  private void gradeDetail(JSONObject grade) {
    screen(R.layout.screen_grade_detail);
    text(
        R.id.grade_detail_meta,
        grade.optString("course_code") + " · " + grade.optInt("credits") + " tín chỉ");
    text(R.id.grade_detail_name, grade.optString("name"));
    text(R.id.grade_detail_term, grade.optString("term"));
    boolean passed = grade.optDouble("score") >= 4;
    ui.statusBadge(v(R.id.grade_detail_status), passed ? "Đã đạt" : "Chưa đạt", passed, !passed);
    fact(R.id.grade_detail_total, score(grade.optDouble("score")));
    fact(
        R.id.grade_detail_letter,
        grade.optString("letter_grade") + " · " + point(grade, "grade_point") + " / 4");
    boolean components =
        !grade.isNull("attendance_score")
            && !grade.isNull("midterm_score")
            && !grade.isNull("final_score");
    show(R.id.grade_missing, !components);
    show(R.id.grade_components, components);
    if (components) {
      fact(R.id.grade_attendance, score(grade.optDouble("attendance_score")));
      fact(R.id.grade_midterm, score(grade.optDouble("midterm_score")));
      fact(R.id.grade_final, score(grade.optDouble("final_score")));
    }
    fact(R.id.grade_credits, grade.optInt("credits") + " tín chỉ");
  }

  private void adminGrades() {
    screen(R.layout.screen_admin_grades);
    on(R.id.admin_grade_create, () -> a.open("Nhập điểm", () -> gradeForm(null)));
    load(
        "/admin/grades",
        null,
        value -> {
          JSONArray rows = (JSONArray) value;
          if (rows.length() == 0)
            ui.notice(
                list(R.id.admin_grade_list),
                "Chưa có điểm",
                "Bấm Nhập điểm để cập nhật kết quả học tập.",
                false);
          each(rows, g -> gradeRow(list(R.id.admin_grade_list), g, true));
        });
  }

  private void gradeForm(JSONObject old) {
    screen(R.layout.screen_grade_edit);
    if (old != null) text(R.id.page_title, "Cập nhật điểm");
    v(R.id.grade_save).setEnabled(false);
    load(
        "/admin/users",
        null,
        usersValue ->
            load(
                "/courses",
                null,
                coursesValue -> {
                  List<JSONObject> users = objects((JSONArray) usersValue);
                  users.removeIf(u -> !u.optString("role").equals("student"));
                  List<JSONObject> courses = objects((JSONArray) coursesValue);
                  if (users.isEmpty() || courses.isEmpty()) {
                    ui.notice(
                        list(R.id.page_messages),
                        "Thiếu danh mục",
                        "Cấp sinh viên và học phần trước.",
                        false);
                    return;
                  }
                  int userIndex = 0, courseIndex = 0;
                  if (old != null) {
                    for (int i = 0; i < users.size(); i++)
                      if (users.get(i).optInt("id") == old.optInt("student_id")) userIndex = i;
                    for (int i = 0; i < courses.size(); i++)
                      if (courses.get(i).optString("code").equals(old.optString("course_code")))
                        courseIndex = i;
                  }
                  ChoiceField student = choice(R.id.grade_student),
                      course = choice(R.id.grade_course);
                  student.setOptions(labels(users, "username", "name"), userIndex);
                  course.setOptions(labels(courses, "code", "name"), courseIndex);
                  EditText term = edit(R.id.grade_term),
                      attendance = edit(R.id.grade_attendance_input),
                      midterm = edit(R.id.grade_midterm_input),
                      finalScore = edit(R.id.grade_final_input);
                  TextView preview = v(R.id.grade_preview);
                  if (old != null) {
                    term.setText(old.optString("term"));
                    student.setEnabled(false);
                    course.setEnabled(false);
                    term.setEnabled(false);
                    if (!old.isNull("attendance_score"))
                      attendance.setText(old.optString("attendance_score"));
                    if (!old.isNull("midterm_score"))
                      midterm.setText(old.optString("midterm_score"));
                    if (!old.isNull("final_score"))
                      finalScore.setText(old.optString("final_score"));
                  }
                  Runnable calculate =
                      () -> {
                        try {
                          preview.setText(
                              "Tổng kết dự kiến: "
                                  + score(
                                      parsedScore(attendance) * .1
                                          + parsedScore(midterm) * .3
                                          + parsedScore(finalScore) * .6)
                                  + " / 10");
                        } catch (IllegalArgumentException error) {
                          preview.setText("Nhập đủ ba điểm từ 0 đến 10");
                        }
                      };
                  attendance.addTextChangedListener(new SimpleTextWatcher(calculate));
                  midterm.addTextChangedListener(new SimpleTextWatcher(calculate));
                  finalScore.addTextChangedListener(new SimpleTextWatcher(calculate));
                  calculate.run();
                  v(R.id.grade_save).setEnabled(true);
                  on(
                      R.id.grade_save,
                      () -> {
                        try {
                          double x = parsedScore(attendance),
                              y = parsedScore(midterm),
                              z = parsedScore(finalScore);
                          if (!Ui.required(term, "Nhập học kỳ")) return;
                          save(
                              "/admin/grades",
                              ApiClient.json(
                                  "student_id",
                                  users.get(student.selected()).optInt("id"),
                                  "course_code",
                                  courses.get(course.selected()).optString("code"),
                                  "term",
                                  Ui.value(term),
                                  "attendance_score",
                                  x,
                                  "midterm_score",
                                  y,
                                  "final_score",
                                  z),
                              a::back);
                        } catch (IllegalArgumentException error) {
                          ui.toast("Mỗi điểm thành phần cần nằm trong khoảng 0 đến 10.");
                        }
                      });
                }));
  }

  private double parsedScore(EditText field) {
    try {
      double result = Double.parseDouble(Ui.value(field).replace(',', '.'));
      if (!Double.isFinite(result) || result < 0 || result > 10) throw new NumberFormatException();
      return result;
    } catch (NumberFormatException e) {
      throw new IllegalArgumentException(e);
    }
  }

  private Integer integer(EditText field) {
    try {
      return Integer.parseInt(Ui.value(field));
    } catch (NumberFormatException e) {
      field.setError("Nhập số nguyên.");
      return null;
    }
  }

  private RoadmapFrontend roadmapFrontend;

  private RoadmapFrontend roadmap() {
    if (roadmapFrontend == null) roadmapFrontend = new RoadmapFrontend(a);
    return roadmapFrontend;
  }

  private void plans() {
    if (!admin()) {
      roadmap().overview();
      return;
    }
    screen(R.layout.screen_plans);
    load(
        "/admin/plans",
        null,
        value -> {
          JSONArray rows = (JSONArray) value;
          if (rows.length() == 0)
            ui.notice(
                list(R.id.plans_list),
                "Chưa có lộ trình",
                "Lộ trình sinh viên sẽ xuất hiện tại đây.",
                false);
          each(
              rows,
              p ->
                  ui.item(
                      list(R.id.plans_list),
                      p.optString("name"),
                      p.optString("student")
                          + " · "
                          + p.optString("status")
                          + " · "
                          + p.optInt("total_credits")
                          + " tín chỉ",
                      R.drawable.ic_route,
                      () -> a.open("Chi tiết lộ trình", () -> planDetail(p))));
        });
  }

  private void planDetail(JSONObject plan) {
    screen(R.layout.screen_plan_detail);
    text(R.id.plan_detail_name, plan.optString("name"));
    text(
        R.id.plan_detail_status,
        plan.optString("status") + " · Phiên bản " + plan.optInt("version"));
    fact(R.id.plan_detail_goal, plan.optString("goal"));
    JSONArray items = plan.optJSONArray("items");
    int term = -1;
    LinearLayout parent = list(R.id.plan_items);
    for (int i = 0; i < items.length(); i++) {
      JSONObject item = items.optJSONObject(i);
      if (term != item.optInt("term")) {
        term = item.optInt("term");
        View group = ui.inflate(R.layout.item_plan_term, list(R.id.plan_items));
        Ui.text(group, R.id.plan_term_title, "Học kỳ " + term);
        parent = group.findViewById(R.id.plan_term_items);
      }
      ui.item(
          parent,
          item.optString("name"),
          item.optString("course_code") + " · " + item.optInt("credits") + " tín chỉ",
          R.drawable.ic_book,
          () -> {});
    }
    if (items.length() == 0)
      ui.notice(
          list(R.id.plan_notices), "Chưa chọn học phần", "Lộ trình này chưa có học phần.", false);
    JSONArray warnings = plan.optJSONArray("warnings");
    if (warnings.length() == 0)
      ui.notice(
          list(R.id.plan_notices),
          "Kiểm tra học vụ",
          "Không có cảnh báo tiên quyết hoặc tải tín chỉ theo dữ liệu hiện tại.",
          false);
    for (int i = 0; i < warnings.length(); i++) {
      String warning = warnings.optString(i);
      if (warning.contains("nguồn") || warning.contains("xác minh"))
        warning = warning.split(":")[0] + ": liên hệ phòng đào tạo để kiểm tra điều kiện đăng ký.";
      ui.notice(list(R.id.plan_notices), "Cần điều chỉnh", warning, true);
    }
    on(
        R.id.plan_approve,
        () ->
            save(
                "/plan/status",
                ApiClient.json(
                    "id",
                    plan.optInt("id"),
                    "version",
                    plan.optInt("version"),
                    "status",
                    "Đã xem xét"),
                a::back));
    on(
        R.id.plan_adjust,
        () ->
            save(
                "/plan/status",
                ApiClient.json(
                    "id",
                    plan.optInt("id"),
                    "version",
                    plan.optInt("version"),
                    "status",
                    "Cần điều chỉnh"),
                a::back));
    on(R.id.plan_history, () -> a.open("Lịch sử lộ trình", () -> planHistory(plan)));
  }

  private void planHistory(JSONObject plan) {
    screen(R.layout.screen_plan_history);
    text(R.id.page_subtitle, plan.optString("name"));
    load(
        "/plan/history",
        ApiClient.json("id", plan.optInt("id")),
        value -> {
          JSONArray rows = (JSONArray) value;
          if (rows.length() == 0)
            ui.notice(
                list(R.id.history_list),
                "Chưa có thay đổi",
                "Phiên bản trước sẽ được lưu mỗi khi bạn cập nhật.",
                false);
          each(
              rows,
              version -> {
                View card = ui.inflate(R.layout.item_plan_version, list(R.id.history_list));
                JSONObject snapshot;
                try {
                  snapshot = new JSONObject(version.optString("snapshot"));
                } catch (org.json.JSONException e) {
                  snapshot = new JSONObject();
                }
                String date =
                    new java.text.SimpleDateFormat("dd/MM/yyyy HH:mm", Locale.getDefault())
                        .format(new java.util.Date(version.optLong("created") * 1000L));
                Ui.text(
                    card,
                    R.id.version_title,
                    "Phiên bản " + version.optInt("version") + " · " + date);
                ui.fact(
                    card.findViewById(R.id.version_summary),
                    snapshot.optString("status")
                        + " · "
                        + snapshot.optInt("total_credits")
                        + " tín chỉ");
                JSONArray items = snapshot.optJSONArray("items");
                if (items != null)
                  each(
                      items,
                      item ->
                          ui.fact(
                              card.findViewById(R.id.version_items),
                              item.optString("name"),
                              "Kỳ "
                                  + item.optInt("term")
                                  + " · "
                                  + item.optInt("credits")
                                  + " tín chỉ"));
              });
        });
  }

  private void support() {
    screen(R.layout.screen_support);
    if (admin()) text(R.id.page_subtitle, "Phản hồi yêu cầu của sinh viên.");
    show(R.id.request_create, !admin());
    on(R.id.request_create, () -> a.open("Tạo yêu cầu", this::createRequest));
    load(
        admin() ? "/admin/requests" : "/requests",
        null,
        value -> {
          JSONArray rows = (JSONArray) value;
          if (rows.length() == 0)
            ui.notice(
                list(R.id.requests_list),
                "Chưa có yêu cầu",
                "Yêu cầu mới sẽ xuất hiện tại đây.",
                false);
          each(
              rows,
              r ->
                  ui.item(
                      list(R.id.requests_list),
                      r.optString("title"),
                      r.optString("student") + " · " + r.optString("status"),
                      R.drawable.ic_chat,
                      () -> a.open("Trao đổi", () -> requestDetail(r))));
        });
  }

  private void createRequest() {
    screen(R.layout.screen_request_create);
    on(
        R.id.request_save,
        () ->
            save(
                "/requests",
                ApiClient.json(
                    "title", value(R.id.request_title), "message", value(R.id.request_message)),
                a::back));
  }

  private void requestDetail(JSONObject row) {
    screen(R.layout.screen_request_detail);
    text(R.id.request_detail_title, row.optString("title"));
    text(R.id.request_detail_status, row.optString("status"));
    fact(R.id.request_detail_message, row.optString("message"));
    boolean replied = !row.optString("response").isEmpty();
    show(R.id.request_detail_response, replied);
    fact(R.id.request_detail_response, row.optString("response"));
    show(R.id.request_admin_actions, admin());
    show(R.id.request_student_actions, !admin() && replied);
    if (admin()) {
      text(R.id.request_response, row.optString("response"));
      on(
          R.id.request_reply,
          () ->
              save(
                  "/admin/reply",
                  ApiClient.json("id", row.optInt("id"), "response", value(R.id.request_response)),
                  a::back));
    } else if (replied) {
      ChoiceField rating = choice(R.id.request_rating);
      rating.setOptions(new String[] {"1 sao", "2 sao", "3 sao", "4 sao", "5 sao"}, 4);
      on(
          R.id.request_rate,
          () ->
              save(
                  "/request/rating",
                  ApiClient.json("id", row.optInt("id"), "rating", rating.selected() + 1),
                  a::back));
    }
  }

  int notificationUnreadCount() {
    return notificationUnread;
  }

  void refreshNotificationBadge() {
    if (!loggedIn() || user.optInt("must_change") == 1) return;
    int pageToken = generation;
    api.request(
        "/notifications/unread-count",
        null,
        (value, error) -> {
          if (pageToken != generation || error != null) return;
          notificationUnread = ((JSONObject) value).optInt("unread_count");
          a.setNotificationCount(notificationUnread);
        });
  }

  void openNotifications() {
    if (!loggedIn() || user.optInt("must_change") == 1) return;
    if (active != null && active.getId() == R.id.screen_notifications) {
      a.redraw();
      return;
    }
    a.open("Thông báo", this::notifications);
  }

  private void notifications() {
    screen(R.layout.screen_notifications);
    show(R.id.notification_create, admin());
    on(R.id.notification_create, () -> a.open("Tạo thông báo", this::createNotification));
    load(
        "/notifications",
        null,
        value -> {
          JSONArray rows = (JSONArray) value;
          if (rows.length() == 0)
            ui.notice(
                list(R.id.notifications_list),
                "Chưa có thông báo",
                "Thông báo mới sẽ xuất hiện tại đây.",
                false);
          each(
              rows,
              r -> {
                View card = ui.inflate(R.layout.item_notification, list(R.id.notifications_list));
                boolean unread = r.optInt("is_read") == 0;
                card.setActivated(unread);
                Ui.text(card, R.id.notification_title, r.optString("title"));
                Ui.text(card, R.id.notification_preview, r.optString("body"));
                Ui.text(card, R.id.notification_status, unread ? "Chưa đọc" : "Đã đọc");
                Ui.show(card.findViewById(R.id.notification_unread_dot), unread);
                card.setOnClickListener(
                    v -> a.open("Nội dung thông báo", () -> notificationDetail(r)));
              });
        });
  }

  private void createNotification() {
    screen(R.layout.screen_notification_create);
    on(
        R.id.notification_save,
        () ->
            save(
                "/admin/notification",
                ApiClient.json(
                    "title", value(R.id.notification_title), "body", value(R.id.notification_body)),
                a::back));
  }

  private void notificationDetail(JSONObject row) {
    screen(R.layout.screen_notification_detail);
    text(R.id.notification_detail_title, row.optString("title"));
    fact(R.id.notification_detail_body, row.optString("body"));
    markNotificationRead(row);
  }

  private void markNotificationRead(JSONObject row) {
    if (row.optInt("is_read") == 1) return;
    int pageToken = generation;
    api.request(
        "/notification/read",
        ApiClient.json("id", row.optInt("id")),
        (value, error) -> {
          if (error != null) {
            if (pageToken != generation) return;
            LinearLayout messages = list(R.id.page_messages);
            View failure = ui.inflate(R.layout.view_error, messages);
            ui.bindNotice(
                failure.findViewById(R.id.error_notice),
                "Chưa lưu trạng thái đã đọc",
                "Vui lòng kiểm tra kết nối và thử lại.",
                true);
            Ui.click(
                failure,
                R.id.error_retry,
                () -> {
                  messages.removeView(failure);
                  markNotificationRead(row);
                });
            return;
          }
          try {
            row.put("is_read", 1);
          } catch (org.json.JSONException ignored) {
          }
          JSONObject result = (JSONObject) value;
          if (result.has("unread_count")) {
            notificationUnread = result.optInt("unread_count");
            a.setNotificationCount(notificationUnread);
          } else refreshNotificationBadge();
        });
  }

  private void advice() {
    screen(R.layout.screen_advice);
    on(R.id.ai_send, () -> ui.toast("Tính năng tư vấn sẽ được bổ sung sau."));
  }

  private void settings() {
    screen(R.layout.screen_settings);
    v(R.id.settings_save).setEnabled(false);
    v(R.id.settings_notice).setActivated(true);
    load(
        "/settings",
        null,
        value -> {
          JSONObject row = (JSONObject) value;
          text(R.id.settings_required, row.optString("required_credits"));
          text(R.id.settings_limit, row.optString("credit_limit"));
          v(R.id.settings_save).setEnabled(true);
          on(
              R.id.settings_save,
              () -> {
                Integer required = integer(edit(R.id.settings_required)),
                    limit = integer(edit(R.id.settings_limit));
                if (required == null || limit == null) return;
                save(
                    "/admin/settings",
                    ApiClient.json("required_credits", required, "credit_limit", limit),
                    a::back);
              });
        });
  }

  private void audit() {
    screen(R.layout.screen_audit);
    load(
        "/admin/audit",
        null,
        value ->
            each(
                (JSONArray) value,
                row ->
                    ui.fact(
                        list(R.id.audit_list),
                        row.optString("username") + " · " + row.optString("action"),
                        "Đối tượng "
                            + row.optString("object_id")
                            + " · "
                            + new java.util.Date(row.optLong("created") * 1000L))));
  }

  private void profile() {
    screen(R.layout.screen_profile);
    text(R.id.profile_name, user.optString("name"));
    text(R.id.profile_avatar, admin() ? "QT" : "SV");
    String cohort = user.optString("cohort").trim();
    text(
        R.id.profile_role,
        admin()
            ? "Quản trị viên · " + user.optString("username")
            : "MSV: "
                + user.optString("username")
                + " · "
                + (cohort.isEmpty() ? "Khóa: Chưa cập nhật" : "Khóa " + cohort));
    fact(R.id.profile_account, user.optString("username"));
    show(R.id.profile_account, admin());
    show(R.id.profile_student_info, !admin());
    fact(R.id.profile_major, user.optString("major"));
    on(R.id.profile_password, () -> a.open("Đổi mật khẩu", this::password));
    on(
        R.id.profile_logout,
        () -> ui.confirm("Đăng xuất khỏi tài khoản?", "", "Đăng xuất", "Hủy", a::logout));
  }

  private void password() {
    screen(R.layout.screen_password);
    if (user.optInt("must_change") == 1)
      text(R.id.page_subtitle, "Đổi mật khẩu nhà trường cấp để bắt đầu sử dụng.");
    on(
        R.id.password_save,
        () -> {
          EditText next = edit(R.id.password_next), confirm = edit(R.id.password_confirm);
          if (!next.getText().toString().equals(confirm.getText().toString())) {
            confirm.setError("Mật khẩu chưa khớp.");
            return;
          }
          save(
              "/password",
              ApiClient.json(
                  "current",
                  edit(R.id.password_current).getText().toString(),
                  "new",
                  next.getText().toString()),
              () -> {
                try {
                  user.put("must_change", 0);
                } catch (org.json.JSONException ignored) {
                }
                a.tab(0);
              });
        });
    on(R.id.password_login, a::logout);
  }
}
