package com.example.duancongnghe;

import static androidx.test.espresso.Espresso.onView;
import static androidx.test.espresso.action.ViewActions.*;
import static androidx.test.espresso.matcher.ViewMatchers.*;
import static org.junit.Assert.*;

import android.graphics.Rect;
import android.view.View;
import android.widget.TextView;
import androidx.test.core.app.ActivityScenario;
import androidx.test.espresso.UiController;
import androidx.test.espresso.ViewAction;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.platform.app.InstrumentationRegistry;
import java.io.File;
import java.io.FileOutputStream;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.function.Predicate;
import org.hamcrest.Matcher;
import org.junit.Test;
import org.junit.runner.RunWith;

@RunWith(AndroidJUnit4.class)
public class LoginFeedbackTest {
  ActivityScenario<MainActivity> scenario;

  void waitFor(Predicate<MainActivity> test, String message) throws Exception {
    for (int i = 0; i < 100; i++) {
      AtomicBoolean ok = new AtomicBoolean();
      scenario.onActivity(a -> ok.set(test.test(a)));
      if (ok.get()) return;
      Thread.sleep(100);
    }
    fail(message);
  }

  int id(MainActivity a, String name) {
    return a.getResources().getIdentifier(name, "id", a.getPackageName());
  }

  ViewAction reveal() {
    return new ViewAction() {
      public Matcher<View> getConstraints() {
        return isAssignableFrom(View.class);
      }

      public String getDescription() {
        return "reveal XML control";
      }

      public void perform(UiController c, View v) {
        v.requestRectangleOnScreen(new Rect(0, 0, v.getWidth(), v.getHeight()), true);
        c.loopMainThreadUntilIdle();
      }
    };
  }

  void fill(int id, String text) {
    onView(withId(id)).perform(reveal(), replaceText(text));
    androidx.test.espresso.Espresso.closeSoftKeyboard();
  }

  void tap(int id) {
    onView(withId(id)).perform(reveal(), click());
  }

  void screenshot(String name) throws Exception {
    File dir =
        InstrumentationRegistry.getInstrumentation()
            .getTargetContext()
            .getExternalFilesDir("login-test");
    dir.mkdirs();
    try (FileOutputStream out = new FileOutputStream(new File(dir, name + ".png"))) {
      InstrumentationRegistry.getInstrumentation()
          .getUiAutomation()
          .takeScreenshot()
          .compress(android.graphics.Bitmap.CompressFormat.PNG, 100, out);
    }
  }

  @Test
  public void wrongPasswordRequiresOkThenCorrectLoginWorks() throws Exception {
    scenario = ActivityScenario.launch(MainActivity.class);
    try {
      waitFor(a -> a.findViewById(R.id.login_submit) != null, "Login ready");
      fill(R.id.login_id, "sv01");
      fill(R.id.login_password, "Wrong-password-dec08");
      tap(R.id.login_submit);
      waitFor(
          a -> a.findViewById(R.id.confirmation_overlay).isShown(),
          "Wrong password must show centered OK dialog");
      scenario.onActivity(a -> {
        assertEquals(
            "Tài khoản hoặc mật khẩu không đúng. Vui lòng kiểm tra lại.",
            ((TextView) a.findViewById(R.id.dialog_message)).getText().toString());
        assertEquals("OK", ((TextView) a.findViewById(android.R.id.button1)).getText().toString());
        assertFalse(a.findViewById(android.R.id.button2).isShown());
        assertFalse(a.findViewById(id(a, "login_error")).isShown());
        assertTrue(a.findViewById(R.id.login_password).isActivated());
      });
      androidx.test.espresso.Espresso.pressBack();
      scenario.onActivity(
          a -> assertTrue("OK is required", a.findViewById(R.id.confirmation_overlay).isShown()));
      screenshot("wrong-password-dialog");
      tap(android.R.id.button1);
      scenario.onActivity(a -> assertFalse(a.findViewById(R.id.confirmation_overlay).isShown()));
      fill(R.id.login_password, "sv01");
      scenario.onActivity(a -> {
        assertFalse(a.findViewById(R.id.login_password).isActivated());
        assertFalse(a.findViewById(id(a, "login_error")).isShown());
      });
      tap(R.id.login_submit);
      waitFor(a -> a.findViewById(R.id.screen_student_home) != null, "Correct password signs in");
      onView(withContentDescription("Hồ sơ")).perform(click());
      waitFor(a -> a.findViewById(R.id.profile_logout) != null, "Profile");
      tap(R.id.profile_logout);
      scenario.onActivity(a -> {
        assertTrue(a.findViewById(R.id.confirmation_overlay).isShown());
        assertTrue(a.findViewById(android.R.id.button2).isShown());
      });
      androidx.test.espresso.Espresso.pressBack();
      scenario.onActivity(a -> assertFalse(a.findViewById(R.id.confirmation_overlay).isShown()));
      tap(R.id.profile_logout);
      tap(android.R.id.button2);
      scenario.onActivity(a -> assertFalse(a.findViewById(R.id.confirmation_overlay).isShown()));
      onView(withContentDescription("Học phần")).perform(click());
      waitFor(a -> a.findViewById(R.id.catalog_search) != null, "Catalog");
      fill(R.id.catalog_search, "COMP10");
      waitFor(
          a -> {
            TextView v = a.findViewById(R.id.catalog_count);
            return v != null && v.getText().toString().contains("3 học phần");
          },
          "3 distinct COMP103/106/107 courses");
      screenshot("split-courses");
      onView(withText("Tiếng Việt thực hành")).perform(reveal(), click());
      waitFor(a -> a.findViewById(R.id.screen_course_detail) != null, "Vietnamese detail");
      screenshot("vietnamese-detail");
    } finally {
      if (scenario != null) scenario.close();
    }
  }

  @Test
  public void emptyFieldsHaveSpecificInlineErrors() throws Exception {
    scenario = ActivityScenario.launch(MainActivity.class);
    try {
      waitFor(a -> a.findViewById(R.id.login_submit) != null, "Login ready");
      tap(R.id.login_submit);
      scenario.onActivity(a -> {
        assertTrue(a.findViewById(R.id.login_id).isActivated());
        assertTrue(
            ((TextView) a.findViewById(id(a, "login_error")))
                .getText()
                .toString()
                .contains("mã sinh viên"));
      });
      fill(R.id.login_id, "sv01");
      tap(R.id.login_submit);
      scenario.onActivity(a -> {
        assertFalse(a.findViewById(R.id.login_id).isActivated());
        assertTrue(a.findViewById(R.id.login_password).isActivated());
        assertTrue(
            ((TextView) a.findViewById(id(a, "login_error")))
                .getText()
                .toString()
                .contains("mật khẩu"));
      });
    } finally {
      if (scenario != null) scenario.close();
    }
  }

  @Test
  public void unavailableServerDoesNotMarkPasswordWrong() throws Exception {
    org.junit.Assume.assumeTrue(
        "Requires adb reverse to a closed local port",
        "true".equals(InstrumentationRegistry.getArguments().getString("offlineLogin")));
    scenario = ActivityScenario.launch(MainActivity.class);
    try {
      waitFor(a -> a.findViewById(R.id.login_submit) != null, "Login ready");
      fill(R.id.login_id, "sv01");
      fill(R.id.login_password, "sv01");
      tap(R.id.login_submit);
      waitFor(
          a -> {
            View v = a.findViewById(id(a, "login_error"));
            return v instanceof TextView
                && v.isShown()
                && ((TextView) v).getText().toString().contains("Chưa kết nối");
          },
          "Network error shown inline");
      scenario.onActivity(a -> {
        assertFalse(a.findViewById(R.id.login_password).isActivated());
        assertTrue(a.findViewById(R.id.login_submit).isEnabled());
      });
      screenshot("connection-error");
    } finally {
      if (scenario != null) scenario.close();
    }
  }

  @Test
  public void passwordVisibilityKeepsValueSelectionAndAccessibleLabel() throws Exception {
    scenario = ActivityScenario.launch(MainActivity.class);
    try {
      waitFor(a -> a.findViewById(R.id.login_password) != null, "Login");
      scenario.onActivity(a -> {
        assertEquals(
            "Đăng nhập", ((TextView) a.findViewById(id(a, "login_title"))).getText().toString());
        android.widget.EditText user = a.findViewById(R.id.login_id),
            pw = a.findViewById(R.id.login_password);
        assertNotNull(user.getCompoundDrawablesRelative()[0]);
        assertNotNull(pw.getCompoundDrawablesRelative()[0]);
        pw.setText("Abc!123");
        pw.setSelection(2, 5);
        assertTrue(
            pw.getTransformationMethod()
                instanceof android.text.method.PasswordTransformationMethod);
      });
      int[] toggle = {0};
      scenario.onActivity(a -> toggle[0] = id(a, "login_password_toggle"));
      onView(withId(toggle[0])).perform(reveal(), click());
      scenario.onActivity(a -> {
        android.widget.EditText pw = a.findViewById(R.id.login_password);
        assertNull(pw.getTransformationMethod());
        assertEquals("Abc!123", pw.getText().toString());
        assertEquals(2, pw.getSelectionStart());
        assertEquals(5, pw.getSelectionEnd());
        assertEquals("Ẩn mật khẩu", a.findViewById(toggle[0]).getContentDescription().toString());
      });
      onView(withId(toggle[0])).perform(click());
      scenario.onActivity(a -> {
        android.widget.EditText pw = a.findViewById(R.id.login_password);
        assertTrue(
            pw.getTransformationMethod()
                instanceof android.text.method.PasswordTransformationMethod);
        assertEquals("Abc!123", pw.getText().toString());
        assertEquals(2, pw.getSelectionStart());
        assertEquals(5, pw.getSelectionEnd());
        assertEquals("Hiện mật khẩu", a.findViewById(toggle[0]).getContentDescription().toString());
      });
      fill(R.id.login_password, "");
      screenshot("login-icons-and-title");
    } finally {
      if (scenario != null) scenario.close();
    }
  }

  @Test
  public void profileCardShowsStudentCodeCohortAndAdminRole() throws Exception {
    scenario = ActivityScenario.launch(MainActivity.class);
    try {
      waitFor(a -> a.findViewById(R.id.login_submit) != null, "Login");
      fill(R.id.login_id, "sv01");
      fill(R.id.login_password, "sv01");
      tap(R.id.login_submit);
      waitFor(a -> a.findViewById(R.id.screen_student_home) != null, "Student home");
      onView(withContentDescription("Hồ sơ")).perform(click());
      waitFor(a -> a.findViewById(R.id.screen_profile) != null, "Student profile");
      scenario.onActivity(a -> {
        assertEquals(
            "Trần Quốc Huy", ((TextView) a.findViewById(R.id.profile_name)).getText().toString());
        assertEquals(
            "MSV: sv01 · Khóa K73",
            ((TextView) a.findViewById(R.id.profile_role)).getText().toString());
        assertEquals(
            "SV", ((TextView) a.findViewById(id(a, "profile_avatar"))).getText().toString());
        assertFalse(a.findViewById(R.id.profile_account).isShown());
        assertTrue(a.findViewById(R.id.profile_student_info).isShown());
      });
      onView(withText("Đại học chính quy"))
          .check(androidx.test.espresso.assertion.ViewAssertions.doesNotExist());
      screenshot("student-profile-card");
      tap(R.id.profile_password);
      waitFor(a -> a.findViewById(R.id.screen_password) != null, "Password remains accessible");
      tap(R.id.toolbar_back);
      scenario.close();
      scenario = ActivityScenario.launch(MainActivity.class);
      waitFor(a -> a.findViewById(R.id.login_submit) != null, "Admin login");
      fill(R.id.login_id, "admin");
      fill(R.id.login_password, "admin123");
      tap(R.id.login_submit);
      waitFor(a -> a.findViewById(R.id.screen_admin_home) != null, "Admin home");
      onView(withContentDescription("Hồ sơ")).perform(click());
      waitFor(a -> a.findViewById(R.id.screen_profile) != null, "Admin profile");
      scenario.onActivity(a -> {
        assertEquals(
            "QT", ((TextView) a.findViewById(id(a, "profile_avatar"))).getText().toString());
        assertEquals(
            "Quản trị viên · admin",
            ((TextView) a.findViewById(R.id.profile_role)).getText().toString());
        assertTrue(a.findViewById(R.id.profile_account).isShown());
        assertFalse(a.findViewById(R.id.profile_student_info).isShown());
      });
      screenshot("admin-profile-card");
    } finally {
      if (scenario != null) scenario.close();
    }
  }
}
