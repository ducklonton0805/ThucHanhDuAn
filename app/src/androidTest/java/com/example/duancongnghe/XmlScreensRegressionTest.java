package com.example.duancongnghe;

import static androidx.test.espresso.Espresso.*;
import static androidx.test.espresso.action.ViewActions.*;
import static androidx.test.espresso.matcher.ViewMatchers.*;
import static org.hamcrest.Matchers.allOf;
import static org.junit.Assert.*;

import android.graphics.Bitmap;
import android.graphics.Rect;
import android.util.Log;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;
import androidx.test.core.app.ActivityScenario;
import androidx.test.espresso.UiController;
import androidx.test.espresso.ViewAction;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.platform.app.InstrumentationRegistry;
import java.io.*;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.util.*;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.function.Predicate;
import org.hamcrest.Matcher;
import org.json.JSONArray;
import org.json.JSONObject;
import org.junit.Test;
import org.junit.runner.RunWith;

/** Full XML regression. Guarded: requires the isolated XML fixture, never the production DB. */
@RunWith(AndroidJUnit4.class)
public class XmlScreensRegressionTest {
  private ActivityScenario<MainActivity> scenario;
  private final Set<String> visited = new TreeSet<>();
  private String admin;
  private String student;

  private JSONObject api(String path, JSONObject body, String token, int expected)
      throws Exception {
    HttpURLConnection c =
        (HttpURLConnection) new URL("http://127.0.0.1:8765/api" + path).openConnection();
    c.setConnectTimeout(8000);
    c.setReadTimeout(12000);
    if (token != null) c.setRequestProperty("Authorization", "Bearer " + token);
    if (body != null) {
      c.setRequestMethod("POST");
      c.setDoOutput(true);
      c.setRequestProperty("Content-Type", "application/json");
      try (OutputStream out = c.getOutputStream()) {
        out.write(body.toString().getBytes(StandardCharsets.UTF_8));
      }
    }
    int status = c.getResponseCode();
    InputStream input = status < 400 ? c.getInputStream() : c.getErrorStream();
    ByteArrayOutputStream bytes = new ByteArrayOutputStream();
    byte[] buffer = new byte[4096];
    int count;
    while ((count = input.read(buffer)) != -1) bytes.write(buffer, 0, count);
    input.close();
    c.disconnect();
    assertEquals(path + " status", expected, status);
    String json = bytes.toString("UTF-8");
    return json.startsWith("[")
        ? new JSONObject().put("rows", new JSONArray(json))
        : new JSONObject(json);
  }

  private JSONArray getHistory(int id, String token) throws Exception {
    return api("/plan/history", ApiClient.json("id", id), token, 200).getJSONArray("rows");
  }

  private JSONArray get(String path, String token) throws Exception {
    return api(path, null, token, 200).getJSONArray("rows");
  }

  private String token(String username, String password) throws Exception {
    return api("/login", ApiClient.json("username", username, "password", password), null, 200)
        .getString("token");
  }

  private JSONObject find(JSONArray rows, String key, String value) throws Exception {
    for (int i = 0; i < rows.length(); i++) {
      JSONObject row = rows.getJSONObject(i);
      if (row.optString(key).equals(value)) return row;
    }
    throw new AssertionError("Missing " + key + "=" + value);
  }

  private void fixtureGuard() throws Exception {
    org.junit.Assume.assumeTrue(
        "Requires explicit isolated XML fixture; never run writes on the primary API",
        "true".equals(InstrumentationRegistry.getArguments().getString("xmlFixture")));
    admin = token("admin", "admin123");
    find(get("/admin/users", admin), "username", "firstlogin");
    // A production database has no fixture marker account. Fail before any UI write.
    assertTrue(get("/admin/users", admin).length() >= 4);
  }

  private void waitFor(Predicate<MainActivity> condition, String message) throws Exception {
    for (int i = 0; i < 100; i++) {
      AtomicBoolean done = new AtomicBoolean();
      scenario.onActivity(a -> done.set(condition.test(a)));
      if (done.get()) return;
      Thread.sleep(100);
    }
    fail(message);
  }

  private void screen(int id) throws Exception {
    waitFor(
        a -> {
          View v = a.findViewById(id);
          return v != null && v.isShown();
        },
        "Missing screen " + id);
    if (id == R.id.screen_plans)
      waitFor(
          a -> {
            ViewGroup plans = a.findViewById(R.id.plans_list);
            return plans != null
                && plans.getChildCount() > 0
                && a.findViewById(R.id.loading_label) == null;
          },
          "Server plans loaded");
    scenario.onActivity(a -> {
      String name = a.getResources().getResourceEntryName(id);
      visited.add(name);
      Log.i("XmlRegression", "SCREEN " + name);
    });
    report(false);
  }

  private void waitText(int id, String value) throws Exception {
    waitFor(
        a -> {
          View v = a.findViewById(id);
          return v instanceof TextView && ((TextView) v).getText().toString().contains(value);
        },
        "Missing text " + value);
  }

  private boolean contains(View v, String value) {
    if (!v.isShown()) return false;
    if (v instanceof TextView && ((TextView) v).getText().toString().contains(value)) return true;
    if (v instanceof ViewGroup) {
      ViewGroup group = (ViewGroup) v;
      for (int i = 0; i < group.getChildCount(); i++)
        if (contains(group.getChildAt(i), value)) return true;
    }
    return false;
  }

  private void waitAny(String value) throws Exception {
    waitFor(a -> contains(a.getWindow().getDecorView(), value), "Missing " + value);
  }

  private ViewAction reveal() {
    return new ViewAction() {
      public Matcher<View> getConstraints() {
        return isAssignableFrom(View.class);
      }

      public String getDescription() {
        return "bring XML control into the scroll viewport";
      }

      public void perform(UiController controller, View view) {
        view.requestRectangleOnScreen(new Rect(0, 0, view.getWidth(), view.getHeight()), true);
      }
    };
  }

  private void tap(int id) {
    onView(withId(id)).perform(reveal(), click());
  }

  private void tapText(String value) throws Exception {
    waitAny(value);
    onView(withText(value)).perform(reveal(), click());
  }

  private void nav(String title) {
    onView(withContentDescription(title)).perform(click());
  }

  private void hideKeyboard() throws Exception {
    scenario.onActivity(a ->
        androidx.core.view.WindowCompat.getInsetsController(
                a.getWindow(), a.getWindow().getDecorView())
            .hide(androidx.core.view.WindowInsetsCompat.Type.ime()));
    waitFor(
        a -> {
          androidx.core.view.WindowInsetsCompat insets =
              androidx.core.view.ViewCompat.getRootWindowInsets(a.findViewById(R.id.main));
          return insets == null
              || !insets.isVisible(androidx.core.view.WindowInsetsCompat.Type.ime());
        },
        "Keyboard hidden");
  }

  private void fill(int id, String value) throws Exception {
    onView(withId(id)).perform(reveal(), replaceText(value));
    hideKeyboard();
  }

  private void choose(int id, String value, String query) throws Exception {
    waitFor(
        a -> {
          View v = a.findViewById(id);
          return v instanceof ChoiceField
              && ((ChoiceField) v).spinner().getAdapter() != null
              && ((ChoiceField) v).spinner().getAdapter().getCount() > 0;
        },
        "Selector not loaded " + id);
    onView(withId(id))
        .perform(
            reveal(),
            new ViewAction() {
              public Matcher<View> getConstraints() {
                return isAssignableFrom(ChoiceField.class);
              }

              public String getDescription() {
                return "open XML inline selector";
              }

              public void perform(UiController controller, View view) {
                ((ChoiceField) view).spinner().performClick();
              }
            });
    waitFor(
        a -> {
          View panel = a.findViewById(R.id.choice_panel);
          android.graphics.Rect visible = new android.graphics.Rect();
          return a.findViewById(R.id.choice_overlay).isShown()
              && com.google.android.material.bottomsheet.BottomSheetBehavior.from(panel).getState()
                  == com.google.android.material.bottomsheet.BottomSheetBehavior.STATE_EXPANDED
              && panel.getGlobalVisibleRect(visible)
              && visible.height() == panel.getHeight();
        },
        "Choice sheet fully expanded");
    if (query != null) {
      onView(withId(R.id.choice_search)).perform(reveal(), click(), replaceText(query));
      hideKeyboard();
    }
    Matcher<View> option =
        allOf(
            withId(R.id.choice_option),
            androidx.test.espresso.matcher.ViewMatchers.hasDescendant(
                withText(ChoiceLabels.primary(value))));
    String metadata = ChoiceLabels.secondary(value);
    if (!metadata.isEmpty())
      option =
          allOf(
              option,
              androidx.test.espresso.matcher.ViewMatchers.hasDescendant(withText(metadata)));
    onView(option).perform(reveal(), click());
  }

  private void login(String username, String password) throws Exception {
    if (scenario != null) scenario.close();
    scenario = ActivityScenario.launch(MainActivity.class);
    screen(R.id.screen_login);
    fill(R.id.login_id, username);
    fill(R.id.login_password, password);
    tap(R.id.login_submit);
  }

  private void shown(int id, boolean expected) {
    scenario.onActivity(a -> {
      View v = a.findViewById(id);
      assertEquals("Visibility " + id, expected, v != null && v.isShown());
    });
  }

  private File resultDir() {
    File dir =
        InstrumentationRegistry.getInstrumentation()
            .getTargetContext()
            .getExternalFilesDir("xml-test");
    if (!dir.exists()) dir.mkdirs();
    return dir;
  }

  private void report(boolean passed) throws Exception {
    JSONObject result =
        new JSONObject().put("passed", passed).put("visited", new JSONArray(visited));
    try (FileOutputStream out =
        new FileOutputStream(new File(resultDir(), "xml-regression-results.json"))) {
      out.write(result.toString(2).getBytes(StandardCharsets.UTF_8));
    }
  }

  private void snapshot(String name) throws Exception {
    Bitmap bitmap = InstrumentationRegistry.getInstrumentation().getUiAutomation().takeScreenshot();
    if (bitmap != null)
      try (FileOutputStream out = new FileOutputStream(new File(resultDir(), name + ".png"))) {
        bitmap.compress(Bitmap.CompressFormat.PNG, 100, out);
      }
  }

  private void studentFlows() throws Exception {
    student = token("sv01", "sv01");
    login("sv01", "sv01");
    screen(R.id.screen_student_home);
    waitText(R.id.summary_credits, "50 / 125");
    waitText(R.id.summary_gpa, "3.18");
    snapshot("HNUE-XML-trang-chu");
    tap(R.id.home_ai);
    screen(R.id.screen_advice);
    fill(R.id.ai_question, "Hoc ky tiep theo");
    tap(R.id.ai_send);
    assertEquals(0, get("/advice", student).length());
    tap(R.id.toolbar_back);
    screen(R.id.screen_student_home);
    tap(R.id.home_results);
    screen(R.id.screen_results);
    choose(R.id.results_term, "HK2 2024–2025", null);
    tapText("Lập trình hướng đối tượng");
    screen(R.id.screen_grade_detail);
    waitAny("Điểm chữ / hệ 4");
    tap(R.id.toolbar_back);
    screen(R.id.screen_results);
    tap(R.id.results_calculation);
    screen(R.id.screen_calculation);
    waitAny("B+");
    waitAny("D+");
    snapshot("HNUE-XML-cach-tinh-diem");
    nav("Học phần");
    screen(R.id.screen_catalog);
    choose(R.id.catalog_status, "Đã đạt", null);
    waitText(R.id.catalog_count, "18 học phần");
    fill(R.id.catalog_search, "co so du lieu");
    tapText("Cơ sở dữ liệu");
    screen(R.id.screen_course_detail);
    tap(R.id.course_add);
    screen(R.id.screen_roadmap_add);
    tap(R.id.toolbar_back);
    screen(R.id.screen_course_detail);
    tap(R.id.toolbar_back);
    screen(R.id.screen_catalog);
    tap(R.id.catalog_curriculum);
    screen(R.id.screen_curriculum);
    waitAny("Thời gian / tín chỉ");
    snapshot("HNUE-XML-chuong-trinh");
    nav("Lộ trình");
    screen(R.id.screen_roadmap_overview);
    waitAny("Lộ trình của tôi");
    // Student SQL-plan UI was retired. Retain backend contract coverage on the isolated fixture.
    JSONObject plan = find(get("/plans", student), "name", "Kế hoạch học kỳ tiếp theo");
    api(
        "/plan/item",
        ApiClient.json(
            "id",
            plan.getInt("id"),
            "version",
            plan.getInt("version"),
            "course_code",
            "COMP306",
            "term",
            5),
        student,
        200);
    plan = find(get("/plans", student), "name", "Kế hoạch học kỳ tiếp theo");
    assertEquals(5, plan.getJSONArray("items").getJSONObject(0).getInt("term"));
    api(
        "/plan/item",
        ApiClient.json(
            "id",
            plan.getInt("id"),
            "version",
            plan.getInt("version"),
            "course_code",
            "COMP306",
            "remove",
            true),
        student,
        200);
    assertEquals(
        0,
        find(get("/plans", student), "name", "Kế hoạch học kỳ tiếp theo")
            .getJSONArray("items")
            .length());
    JSONObject created =
        api("/plans", ApiClient.json("name", "XML Plan", "goal", "Balanced study"), student, 200);
    api(
        "/plan/item",
        ApiClient.json(
            "id",
            created.getInt("id"),
            "version",
            created.getInt("version"),
            "course_code",
            "COMM107",
            "term",
            5),
        student,
        200);
    created = find(get("/plans", student), "name", "XML Plan");
    api(
        "/plan/status",
        ApiClient.json(
            "id",
            created.getInt("id"),
            "version",
            created.getInt("version"),
            "status",
            "Chờ xem xét"),
        student,
        200);
    assertEquals(
        "Chờ xem xét", find(get("/plans", student), "name", "XML Plan").getString("status"));
    assertTrue(getHistory(plan.getInt("id"), student).length() > 0);
    nav("Trang chủ");
    screen(R.id.screen_student_home);
    tap(R.id.home_support);
    screen(R.id.screen_support);
    tap(R.id.request_create);
    screen(R.id.screen_request_create);
    fill(R.id.request_title, "XML Request");
    fill(R.id.request_message, "Please review my plan.");
    tap(R.id.request_save);
    screen(R.id.screen_support);
    tapText("XML Request");
    screen(R.id.screen_request_detail);
    shown(R.id.request_student_actions, false);
    tap(R.id.toolbar_back);
    screen(R.id.screen_support);
    tapText("Xác nhận kế hoạch");
    screen(R.id.screen_request_detail);
    choose(R.id.request_rating, "4 sao", null);
    tap(R.id.request_rate);
    screen(R.id.screen_support);
    assertEquals(4, find(get("/requests", student), "title", "Xác nhận kế hoạch").getInt("rating"));
    nav("Trang chủ");
    screen(R.id.screen_student_home);
    tap(R.id.home_notifications);
    screen(R.id.screen_notifications);
    tapText("Lịch học kỳ mới");
    screen(R.id.screen_notification_detail);
    tap(R.id.toolbar_back);
    screen(R.id.screen_notifications);
    waitAny("Đã đọc");
    assertEquals(
        1, find(get("/notifications", student), "title", "Lịch học kỳ mới").getInt("is_read"));
    nav("Hồ sơ");
    screen(R.id.screen_profile);
    shown(R.id.profile_student_info, true);
    tap(R.id.profile_password);
    screen(R.id.screen_password);
    fill(R.id.password_next, "Invalid-mismatch-2026");
    fill(R.id.password_confirm, "Different-2026");
    tap(R.id.password_save);
    screen(R.id.screen_password);
    tap(R.id.toolbar_back);
    nav("Trang chủ");
    screen(R.id.screen_student_home);
    tap(R.id.toolbar_back);
    screen(R.id.screen_login);
    tap(R.id.login_recover);
    screen(R.id.screen_recover);
    tap(R.id.recover_back);
    screen(R.id.screen_login);
    Log.i("XmlRegression", "PHASE student passed, SQL readbacks matched");
  }

  private void adminFlows() throws Exception {
    login("admin", "admin123");
    screen(R.id.screen_admin_home);
    tap(R.id.admin_users);
    screen(R.id.screen_users);
    tap(R.id.users_create);
    screen(R.id.screen_user_create);
    fill(R.id.user_username, "xmlstudent");
    fill(R.id.user_name, "XML Student");
    choose(R.id.user_role, "Sinh viên", null);
    fill(R.id.user_password, "School-issued-2026");
    tap(R.id.user_save);
    screen(R.id.screen_users);
    JSONObject created = find(get("/admin/users", admin), "username", "xmlstudent");
    assertEquals("student", created.getString("role"));
    assertEquals(1, created.getInt("must_change"));
    String old = token("xmlstudent", "School-issued-2026");
    tapText("XML Student");
    screen(R.id.screen_account_detail);
    tap(R.id.account_toggle);
    tap(android.R.id.button1);
    screen(R.id.screen_users);
    assertEquals(0, find(get("/admin/users", admin), "username", "xmlstudent").getInt("active"));
    api("/me", null, old, 401);
    tapText("XML Student");
    screen(R.id.screen_account_detail);
    tap(R.id.account_toggle);
    tap(android.R.id.button1);
    screen(R.id.screen_users);
    assertEquals(1, find(get("/admin/users", admin), "username", "xmlstudent").getInt("active"));
    tapText("XML Student");
    screen(R.id.screen_account_detail);
    fill(R.id.account_password, "Reset-issued-2026");
    tap(R.id.account_reset);
    screen(R.id.screen_users);
    api(
        "/login",
        ApiClient.json("username", "xmlstudent", "password", "School-issued-2026"),
        null,
        401);
    assertEquals(
        1,
        api(
                "/login",
                ApiClient.json("username", "xmlstudent", "password", "Reset-issued-2026"),
                null,
                200)
            .getJSONObject("user")
            .getInt("must_change"));
    tap(R.id.users_create);
    screen(R.id.screen_user_create);
    fill(R.id.user_username, "xmladmin");
    fill(R.id.user_name, "XML Admin");
    choose(R.id.user_role, "Quản trị viên", null);
    fill(R.id.user_password, "Admin-issued-2026");
    tap(R.id.user_save);
    screen(R.id.screen_users);
    assertEquals(
        "admin", find(get("/admin/users", admin), "username", "xmladmin").getString("role"));
    tapText("Quản trị HNUE");
    screen(R.id.screen_account_detail);
    shown(R.id.account_toggle, false);
    nav("Học phần");
    screen(R.id.screen_catalog);
    shown(R.id.catalog_status, false);
    tap(R.id.catalog_create);
    screen(R.id.screen_course_edit);
    fill(R.id.edit_code, "XMLTEST101");
    fill(R.id.edit_name, "XML Course");
    fill(R.id.edit_credits, "3");
    fill(R.id.edit_description, "Course introduction.");
    tap(R.id.edit_course_save);
    screen(R.id.screen_catalog);
    assertEquals(
        "XML Course", find(get("/courses", admin), "code", "XMLTEST101").getString("name"));
    fill(R.id.catalog_search, "XMLTEST101");
    tapText("XML Course");
    screen(R.id.screen_course_detail);
    tap(R.id.course_edit);
    screen(R.id.screen_course_edit);
    scenario.onActivity(a -> assertFalse(a.findViewById(R.id.edit_code).isEnabled()));
    fill(R.id.edit_name, "XML Course Updated");
    fill(R.id.edit_prior, "COMM107");
    fill(R.id.edit_description, "Updated introduction.");
    tap(R.id.edit_course_save);
    screen(R.id.screen_catalog);
    assertEquals(
        "COMM107", find(get("/courses", admin), "code", "XMLTEST101").getString("prerequisite"));
    nav("Quản trị");
    screen(R.id.screen_admin_home);
    tap(R.id.admin_grades);
    screen(R.id.screen_admin_grades);
    tap(R.id.admin_grade_create);
    screen(R.id.screen_grade_edit);
    choose(R.id.grade_student, "xmlstudent · XML Student", null);
    choose(R.id.grade_course, "XMLTEST101 · XML Course Updated", "XMLTEST101");
    fill(R.id.grade_term, "HK2 2026-2027");
    fill(R.id.grade_attendance_input, "9");
    fill(R.id.grade_midterm_input, "8");
    fill(R.id.grade_final_input, "8");
    waitAny("Tổng kết dự kiến: 8.10");
    tap(R.id.grade_save);
    screen(R.id.screen_admin_grades);
    JSONObject g = find(get("/admin/grades", admin), "course_code", "XMLTEST101");
    assertEquals(created.getInt("id"), g.getInt("student_id"));
    assertEquals(8.1, g.getDouble("score"), 0.001);
    assertEquals("B+", g.getString("letter_grade"));
    assertEquals(3.5, g.getDouble("grade_point"), 0.001);
    tapText("XML Course Updated");
    screen(R.id.screen_grade_edit);
    fill(R.id.grade_attendance_input, "9");
    fill(R.id.grade_midterm_input, "9");
    fill(R.id.grade_final_input, "9");
    tap(R.id.grade_save);
    screen(R.id.screen_admin_grades);
    g = find(get("/admin/grades", admin), "course_code", "XMLTEST101");
    assertEquals(9, g.getDouble("score"), 0.001);
    assertEquals("A", g.getString("letter_grade"));
    snapshot("admin-grades");
    nav("Quản trị");
    screen(R.id.screen_admin_home);
    tap(R.id.admin_plans);
    screen(R.id.screen_plans);
    tapText("XML Plan");
    screen(R.id.screen_plan_detail);
    tap(R.id.plan_approve);
    screen(R.id.screen_plans);
    assertEquals(
        "Đã xem xét", find(get("/admin/plans", admin), "name", "XML Plan").getString("status"));
    tapText("XML Plan");
    screen(R.id.screen_plan_detail);
    tap(R.id.plan_adjust);
    screen(R.id.screen_plans);
    tapText("XML Plan");
    screen(R.id.screen_plan_detail);
    tap(R.id.plan_history);
    screen(R.id.screen_plan_history);
    waitAny("Phiên bản");
    tap(R.id.toolbar_back);
    tap(R.id.toolbar_back);
    assertEquals(
        "Cần điều chỉnh", find(get("/admin/plans", admin), "name", "XML Plan").getString("status"));
    nav("Hỗ trợ");
    screen(R.id.screen_support);
    tapText("XML Request");
    screen(R.id.screen_request_detail);
    fill(R.id.request_response, "Your plan is confirmed.");
    tap(R.id.request_reply);
    screen(R.id.screen_support);
    assertEquals(
        "Your plan is confirmed.",
        find(get("/admin/requests", admin), "title", "XML Request").getString("response"));
    nav("Quản trị");
    screen(R.id.screen_admin_home);
    tap(R.id.admin_notifications);
    screen(R.id.screen_notifications);
    tap(R.id.notification_create);
    screen(R.id.screen_notification_create);
    fill(R.id.notification_title, "XML Notice");
    fill(R.id.notification_body, "Please review the updated study schedule.");
    tap(R.id.notification_save);
    screen(R.id.screen_notifications);
    find(get("/notifications", admin), "title", "XML Notice");
    nav("Quản trị");
    screen(R.id.screen_admin_home);
    tap(R.id.admin_settings);
    screen(R.id.screen_settings);
    fill(R.id.settings_limit, "21");
    tap(R.id.settings_save);
    screen(R.id.screen_admin_home);
    assertEquals(21, api("/settings", null, admin, 200).getInt("credit_limit"));
    tap(R.id.admin_audit);
    screen(R.id.screen_audit);
    waitAny("update-settings");
    snapshot("admin-audit");
    nav("Hồ sơ");
    screen(R.id.screen_profile);
    shown(R.id.profile_student_info, false);
    tap(R.id.profile_password);
    screen(R.id.screen_password);
    tap(R.id.toolbar_back);
    screen(R.id.screen_profile);
    tap(R.id.profile_logout);
    tap(android.R.id.button1);
    screen(R.id.screen_login);
    Log.i("XmlRegression", "PHASE admin passed, SQL readbacks matched");
  }

  private void completionFlows() throws Exception {
    String before = token("xmlstudent", "Reset-issued-2026");
    login("xmlstudent", "Reset-issued-2026");
    screen(R.id.screen_password);
    fill(R.id.password_current, "Reset-issued-2026");
    fill(R.id.password_next, "Student-personal-2026");
    fill(R.id.password_confirm, "Student-personal-2026");
    tap(R.id.password_save);
    screen(R.id.screen_student_home);
    waitAny("3 / 125");
    waitAny("4.00");
    api("/me", null, before, 401);
    api(
        "/login",
        ApiClient.json("username", "xmlstudent", "password", "Reset-issued-2026"),
        null,
        401);
    assertEquals(
        0,
        api(
                "/login",
                ApiClient.json("username", "xmlstudent", "password", "Student-personal-2026"),
                null,
                200)
            .getJSONObject("user")
            .getInt("must_change"));
    nav("Kết quả");
    screen(R.id.screen_results);
    waitAny("9.00");
    waitAny("A · 4.0 / 4");
    login("firstlogin", "Temporary-2026");
    screen(R.id.screen_password);
    fill(R.id.password_current, "Temporary-2026");
    fill(R.id.password_next, "First-personal-2026");
    fill(R.id.password_confirm, "First-personal-2026");
    tap(R.id.password_save);
    screen(R.id.screen_student_home);
    waitAny("0 / 125");
    nav("Kết quả");
    screen(R.id.screen_results);
    waitAny("Chưa có kết quả");
    nav("Lộ trình");
    screen(R.id.screen_roadmap_overview);
    waitAny("Lộ trình của tôi");
    login("sv01", "sv01");
    screen(R.id.screen_student_home);
    student = token("sv01", "sv01");
    tap(R.id.home_support);
    screen(R.id.screen_support);
    tapText("XML Request");
    screen(R.id.screen_request_detail);
    waitAny("Your plan is confirmed.");
    choose(R.id.request_rating, "5 sao", null);
    tap(R.id.request_rate);
    screen(R.id.screen_support);
    assertEquals(5, find(get("/requests", student), "title", "XML Request").getInt("rating"));
    nav("Trang chủ");
    screen(R.id.screen_student_home);
    tap(R.id.home_notifications);
    screen(R.id.screen_notifications);
    tapText("XML Notice");
    screen(R.id.screen_notification_detail);
    tap(R.id.toolbar_back);
    screen(R.id.screen_notifications);
    waitAny("Đã đọc");
    assertEquals(1, find(get("/notifications", student), "title", "XML Notice").getInt("is_read"));
    nav("Lộ trình");
    screen(R.id.screen_roadmap_overview);
    assertEquals(
        "Cần điều chỉnh", find(get("/plans", student), "name", "XML Plan").getString("status"));
    api("/admin/users", null, student, 403);
    String other = token("sv50", "sv50");
    JSONObject plan = find(get("/plans", student), "name", "XML Plan");
    api("/plan/history", ApiClient.json("id", plan.getInt("id")), other, 403);
    snapshot("student-reviewed-plan");
    Log.i("XmlRegression", "PHASE password, empty states and permissions passed");
  }

  @Test
  public void allXmlScreensAndExistingFlows() throws Throwable {
    fixtureGuard();
    boolean passed = false;
    try {
      studentFlows();
      adminFlows();
      completionFlows();
      assertEquals("Every server screen plus frontend entry visited", 32, visited.size());
      passed = true;
    } catch (Throwable error) {
      try {
        snapshot("failure");
      } catch (Exception ignored) {
      }
      throw error;
    } finally {
      report(passed);
      if (scenario != null) scenario.close();
    }
  }

  /** Host creates xml-fail-courses.flag and clears it after error-seen.txt is written. */
  @Test
  public void networkErrorAndRetry() throws Exception {
    fixtureGuard();
    boolean passed = false;
    try {
      scenario = ActivityScenario.launch(MainActivity.class);
      waitFor(a -> a.findViewById(R.id.screen_login) != null, "Login screen");
      fill(R.id.login_id, "sv01");
      fill(R.id.login_password, "sv01");
      tap(R.id.login_submit);
      waitFor(a -> a.findViewById(R.id.screen_student_home) != null, "Home");
      nav("Học phần");
      waitFor(a -> a.findViewById(R.id.error_retry) != null, "503 retry XML");
      waitAny("Máy chủ đang bận");
      snapshot("network-error");
      try (FileOutputStream out = new FileOutputStream(new File(resultDir(), "error-seen.txt"))) {
        out.write("503".getBytes(StandardCharsets.UTF_8));
      }
      String session = token("sv01", "sv01");
      int count = 0;
      for (int i = 0; i < 100; i++) {
        try {
          count = get("/courses", session).length();
          break;
        } catch (AssertionError unavailable) {
          Thread.sleep(100);
        }
      }
      assertTrue("Host recovered fixture API", count > 0);
      tap(R.id.error_retry);
      waitText(R.id.catalog_count, count + " học phần");
      waitFor(a -> a.findViewById(R.id.error_retry) == null, "Error removed after retry");
      snapshot("network-recovered");
      passed = true;
    } finally {
      try (FileOutputStream out =
          new FileOutputStream(new File(resultDir(), "xml-network-results.json"))) {
        out.write(
            new JSONObject()
                .put("passed", passed)
                .put("checks", "HTTP503 visible; retry reloaded catalog; error removed")
                .toString()
                .getBytes(StandardCharsets.UTF_8));
      }
      if (scenario != null) scenario.close();
    }
  }

  @Test
  public void confirmationCancelAndBack() throws Exception {
    fixtureGuard();
    try {
      scenario = ActivityScenario.launch(MainActivity.class);
      waitFor(a -> a.findViewById(R.id.screen_login) != null, "Login");
      fill(R.id.login_id, "sv01");
      fill(R.id.login_password, "sv01");
      tap(R.id.login_submit);
      waitFor(a -> a.findViewById(R.id.screen_student_home) != null, "Home");
      nav("Hồ sơ");
      waitFor(a -> a.findViewById(R.id.screen_profile) != null, "Profile");
      tap(R.id.profile_logout);
      shown(R.id.confirmation_overlay, true);
      snapshot("confirmation");
      tap(android.R.id.button2);
      shown(R.id.confirmation_overlay, false);
      waitFor(a -> a.findViewById(R.id.screen_profile) != null, "Cancel retained profile");
      tap(R.id.profile_logout);
      shown(R.id.confirmation_overlay, true);
      androidx.test.espresso.Espresso.pressBack();
      shown(R.id.confirmation_overlay, false);
      waitFor(a -> a.findViewById(R.id.screen_profile) != null, "Back dismissed only confirmation");
      nav("Trang chủ");
      waitFor(a -> a.findViewById(R.id.screen_student_home) != null, "Session retained");
      try (FileOutputStream out =
          new FileOutputStream(new File(resultDir(), "xml-confirmation-results.json"))) {
        out.write(
            new JSONObject()
                .put("passed", true)
                .put(
                    "checks", "Cancel and system Back dismiss XML confirmation without logging out")
                .toString()
                .getBytes(StandardCharsets.UTF_8));
      }
    } finally {
      if (scenario != null) scenario.close();
    }
  }
}
