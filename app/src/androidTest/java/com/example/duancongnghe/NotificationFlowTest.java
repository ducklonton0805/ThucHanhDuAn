package com.example.duancongnghe;

import static androidx.test.espresso.Espresso.onView;
import static androidx.test.espresso.action.ViewActions.*;
import static androidx.test.espresso.matcher.ViewMatchers.*;
import static org.junit.Assert.*;

import android.graphics.Rect;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;
import androidx.test.core.app.ActivityScenario;
import androidx.test.espresso.UiController;
import androidx.test.espresso.ViewAction;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.platform.app.InstrumentationRegistry;
import java.io.*;
import java.net.*;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.function.Predicate;
import org.hamcrest.Matcher;
import org.json.JSONArray;
import org.json.JSONObject;
import org.junit.Test;
import org.junit.runner.RunWith;

/** Notification writes only run with explicit opt-in and an isolated fixture marker. */
@RunWith(AndroidJUnit4.class)
public class NotificationFlowTest {
  ActivityScenario<MainActivity> scenario;
  String admin, student, other;

  JSONObject call(String path, JSONObject body, String token) throws Exception {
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
    ByteArrayOutputStream bytes = new ByteArrayOutputStream();
    try (InputStream in = status < 400 ? c.getInputStream() : c.getErrorStream()) {
      byte[] b = new byte[4096];
      int n;
      while ((n = in.read(b)) != -1) bytes.write(b, 0, n);
    } finally {
      c.disconnect();
    }
    String data = bytes.toString("UTF-8");
    assertEquals(path + " " + data, 200, status);
    return data.startsWith("[")
        ? new JSONObject().put("rows", new JSONArray(data))
        : new JSONObject(data);
  }

  String token(String name, String pw) throws Exception {
    return call("/login", ApiClient.json("username", name, "password", pw), null)
        .getString("token");
  }

  int unread(String token) throws Exception {
    return call("/notifications/unread-count", null, token).getInt("unread_count");
  }

  JSONArray notices(String token) throws Exception {
    return call("/notifications", null, token).getJSONArray("rows");
  }

  JSONObject notice(String title, String token) throws Exception {
    JSONArray rows = notices(token);
    for (int i = 0; i < rows.length(); i++)
      if (rows.getJSONObject(i).getString("title").equals(title)) return rows.getJSONObject(i);
    throw new AssertionError("Missing notice " + title);
  }

  void guard() throws Exception {
    org.junit.Assume.assumeTrue(
        "Requires isolated XML fixture",
        "true".equals(InstrumentationRegistry.getArguments().getString("xmlFixture")));
    admin = token("admin", "admin123");
    JSONArray users = call("/admin/users", null, admin).getJSONArray("rows");
    boolean marker = false;
    for (int i = 0; i < users.length(); i++)
      marker |= users.getJSONObject(i).getString("username").equals("firstlogin");
    assertTrue("Refusing to write without isolated fixture marker", marker);
    student = token("sv01", "sv01");
    other = token("sv50", "sv50");
  }

  void waitFor(Predicate<MainActivity> condition, String message) throws Exception {
    for (int i = 0; i < 150; i++) {
      AtomicBoolean ok = new AtomicBoolean();
      scenario.onActivity(a -> ok.set(condition.test(a)));
      if (ok.get()) return;
      Thread.sleep(100);
    }
    fail(message);
  }

  ViewAction reveal() {
    return new ViewAction() {
      public Matcher<View> getConstraints() {
        return isAssignableFrom(View.class);
      }

      public String getDescription() {
        return "reveal XML notification control";
      }

      public void perform(UiController c, View v) {
        v.requestRectangleOnScreen(new Rect(0, 0, v.getWidth(), v.getHeight()), true);
        c.loopMainThreadUntilIdle();
      }
    };
  }

  void tap(int id) {
    onView(withId(id)).perform(reveal(), click());
  }

  void fill(int id, String value) {
    onView(withId(id)).perform(reveal(), replaceText(value));
    androidx.test.espresso.Espresso.closeSoftKeyboard();
  }

  void login(String name, String password) throws Exception {
    if (scenario != null) scenario.close();
    scenario = ActivityScenario.launch(MainActivity.class);
    waitFor(a -> a.findViewById(R.id.login_submit) != null, "Login ready");
    fill(R.id.login_id, name);
    fill(R.id.login_password, password);
    tap(R.id.login_submit);
    waitFor(
        a ->
            a.findViewById(R.id.screen_student_home) != null
                || a.findViewById(R.id.screen_admin_home) != null,
        "Signed in");
  }

  void badge(int count) throws Exception {
    waitFor(
        a -> {
          View v = a.findViewById(R.id.toolbar_notification_badge);
          return bellFullyVisible(a)
              && (count == 0
                  ? !v.isShown()
                  : v.isShown()
                      && ((TextView) v)
                          .getText()
                          .toString()
                          .equals(count > 99 ? "99+" : String.valueOf(count)));
        },
        "Badge " + count);
  }

  View row(MainActivity a, String title) {
    ViewGroup list = a.findViewById(R.id.notifications_list);
    if (list == null) return null;
    for (int i = 0; i < list.getChildCount(); i++) {
      View v = list.getChildAt(i);
      TextView name = v.findViewById(R.id.notification_title);
      if (name != null && name.getText().toString().equals(title)) return v;
    }
    return null;
  }

  void rowState(String title, boolean isUnread) throws Exception {
    waitFor(
        a -> {
          View r = row(a, title);
          return r != null
              && r.isActivated() == isUnread
              && r.findViewById(R.id.notification_unread_dot).isShown() == isUnread
              && ((TextView) r.findViewById(R.id.notification_status))
                  .getText()
                  .toString()
                  .equals(isUnread ? "Chưa đọc" : "Đã đọc");
        },
        "Read state " + title);
  }

  void open(String title) throws Exception {
    waitFor(a -> row(a, title) != null, "Notice row ready");
    onView(withText(title)).perform(reveal(), click());
    waitFor(a -> a.findViewById(R.id.screen_notification_detail) != null, "Detail opened");
    scenario.onActivity(a -> {
      int old = a.getResources().getIdentifier("notification_read", "id", a.getPackageName());
      assertNull("Manual mark-read button removed", a.findViewById(old));
    });
  }

  File dir() {
    File d =
        InstrumentationRegistry.getInstrumentation()
            .getTargetContext()
            .getExternalFilesDir("notification-test");
    d.mkdirs();
    return d;
  }

  void snapshot(String name) throws Exception {
    Thread.sleep(250);
    try (FileOutputStream out = new FileOutputStream(new File(dir(), name + ".png"))) {
      InstrumentationRegistry.getInstrumentation()
          .getUiAutomation()
          .takeScreenshot()
          .compress(android.graphics.Bitmap.CompressFormat.PNG, 100, out);
    }
  }

  @Test
  public void unreadCountAutomaticReadFastBackPersistenceAndAdminPublish() throws Exception {
    guard();
    call(
        "/admin/notification",
        ApiClient.json(
            "title",
            "Lịch đăng ký học phần",
            "body",
            "Sinh viên kiểm tra kế hoạch và lịch đăng ký học kỳ mới."),
        admin);
    assertEquals(2, unread(student));
    try {
      login("sv01", "sv01");
      badge(2);
      snapshot("home-unread-2");
      tap(R.id.toolbar_notifications);
      rowState("Lịch đăng ký học phần", true);
      rowState("Lịch học kỳ mới", true);
      snapshot("list-unread");
      open("Lịch đăng ký học phần");
      badge(1);
      assertEquals(1, notice("Lịch đăng ký học phần", student).getInt("is_read"));
      assertEquals(0, notice("Lịch đăng ký học phần", other).getInt("is_read"));
      snapshot("detail-auto-read");
      tap(R.id.toolbar_back);
      rowState("Lịch đăng ký học phần", false);
      rowState("Lịch học kỳ mới", true);
      badge(1);
      snapshot("list-after-read");
      // Fixture deliberately delays mark-read to prove leaving before completion still works.
      open("Lịch học kỳ mới");
      tap(R.id.toolbar_back);
      rowState("Lịch học kỳ mới", false);
      badge(0);
      assertEquals(0, unread(student));
      assertEquals(2, unread(other));
      tap(R.id.toolbar_back);
      waitFor(a -> a.findViewById(R.id.screen_student_home) != null, "Back home");
      badge(0);
      snapshot("home-all-read");
      login("sv01", "sv01");
      badge(0);
      login("sv50", "sv50");
      badge(2);
      tap(R.id.toolbar_notifications);
      rowState("Lịch đăng ký học phần", true);
      login("admin", "admin123");
      badge(2);
      tap(R.id.toolbar_notifications);
      waitFor(a -> a.findViewById(R.id.notification_create) != null, "Admin list");
      tap(R.id.notification_create);
      waitFor(
          a -> a.findViewById(R.id.screen_notification_create) != null, "Create remains available");
      fill(R.id.notification_title, "Thông báo học vụ mới");
      fill(R.id.notification_body, "Sinh viên kiểm tra thông tin học vụ trên hệ thống.");
      tap(R.id.notification_save);
      waitFor(a -> a.findViewById(R.id.screen_notifications) != null, "Published");
      badge(3);
      assertEquals(1, unread(student));
      login("sv01", "sv01");
      badge(1);
      snapshot("home-new-notice");
      scenario.onActivity(a -> a.setNotificationCount(120));
      badge(120);
      scenario.onActivity(a ->
          assertTrue(
              a.findViewById(R.id.toolbar_notifications)
                  .getContentDescription()
                  .toString()
                  .contains("120")));
      scenario.onActivity(a -> a.setNotificationCount(1));
    } finally {
      if (scenario != null) scenario.close();
    }
  }

  @Test
  public void readFailureKeepsUnreadAndRetryPersists() throws Exception {
    guard();
    String title = null;
    JSONArray all = notices(student);
    for (int i = 0; i < all.length(); i++)
      if (all.getJSONObject(i).getInt("is_read") == 0) {
        title = all.getJSONObject(i).getString("title");
        break;
      }
    assertNotNull("Requires one unread fixture notice", title);
    int before = unread(student);
    File recovered = new File(dir(), "read-recovered.txt");
    recovered.delete();
    try {
      login("sv01", "sv01");
      badge(before);
      tap(R.id.toolbar_notifications);
      open(title);
      waitFor(a -> a.findViewById(R.id.error_retry) != null, "Read error retry visible");
      badge(before);
      assertEquals(0, notice(title, student).getInt("is_read"));
      snapshot("read-failure");
      try (FileOutputStream out = new FileOutputStream(new File(dir(), "read-error-seen.txt"))) {
        out.write(1);
      }
      for (int i = 0; i < 150 && !recovered.exists(); i++) Thread.sleep(100);
      assertTrue("Host recovered fixture API", recovered.exists());
      tap(R.id.error_retry);
      badge(before - 1);
      assertEquals(1, notice(title, student).getInt("is_read"));
      waitFor(a -> a.findViewById(R.id.error_retry) == null, "Retry message removed");
      tap(R.id.toolbar_back);
      rowState(title, false);
      snapshot("read-recovered");
    } finally {
      if (scenario != null) scenario.close();
    }
  }

  boolean bellFullyVisible(MainActivity a) {
    View bell = a.findViewById(R.id.toolbar_notifications);
    Rect r = new Rect();
    return bell.isShown()
        && bell.getGlobalVisibleRect(r)
        && r.width() == bell.getWidth()
        && r.height() == bell.getHeight()
        && r.width() > 0;
  }

  @Test
  public void bellStaysVisibleWithLongToolbarTitle() throws Exception {
    guard();
    try {
      login("sv01", "sv01");
      badge(unread(student));
      tap(R.id.toolbar_notifications);
      JSONArray all = notices(student);
      String title = all.getJSONObject(0).getString("title");
      open(title);
      snapshot("long-title-before-check");
      waitFor(
          this::bellFullyVisible,
          "Bell must remain fully inside viewport with a long toolbar title");
      snapshot("detail-bell-visible");
    } finally {
      if (scenario != null) scenario.close();
    }
  }
}
