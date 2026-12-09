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
public class RoadmapFrontendTest {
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
            .getExternalFilesDir("roadmap-test");
    dir.mkdirs();
    try (FileOutputStream out = new FileOutputStream(new File(dir, name + ".png"))) {
      InstrumentationRegistry.getInstrumentation()
          .getUiAutomation()
          .takeScreenshot()
          .compress(android.graphics.Bitmap.CompressFormat.PNG, 100, out);
    }
  }

  void login(String username, String pw) throws Exception {
    if (scenario != null) scenario.close();
    scenario = ActivityScenario.launch(MainActivity.class);
    waitFor(a -> a.findViewById(R.id.login_submit) != null, "Login");
    fill(R.id.login_id, username);
    fill(R.id.login_password, pw);
    tap(R.id.login_submit);
    waitFor(
        a ->
            a.findViewById(R.id.screen_student_home) != null
                || a.findViewById(R.id.screen_admin_home) != null,
        "Signed in");
  }

  void openChoice(int field) throws Exception {
    waitFor(
        a -> {
          ChoiceField c = a.findViewById(field);
          return c != null
              && c.spinner().getAdapter() != null
              && c.spinner().getAdapter().getCount() > 0;
        },
        "Choice loaded");
    onView(withId(field))
        .perform(
            reveal(),
            new ViewAction() {
              public Matcher<View> getConstraints() {
                return isAssignableFrom(ChoiceField.class);
              }

              public String getDescription() {
                return "open shared choice sheet";
              }

              public void perform(UiController c, View v) {
                ((ChoiceField) v).spinner().performClick();
                c.loopMainThreadUntilIdle();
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
    onView(withId(R.id.choice_sheet))
        .check(androidx.test.espresso.assertion.ViewAssertions.matches(isDisplayed()));
  }

  Matcher<View> option(String raw) {
    Matcher<View> result =
        org.hamcrest.Matchers.allOf(
            withId(R.id.choice_option), hasDescendant(withText(ChoiceLabels.primary(raw))));
    String metadata = ChoiceLabels.secondary(raw);
    return metadata.isEmpty()
        ? result
        : org.hamcrest.Matchers.allOf(result, hasDescendant(withText(metadata)));
  }

  void pick(String value) {
    onView(option(value)).perform(reveal(), click());
  }

  void shot(String value) throws Exception {
    Thread.sleep(250);
    screenshot(value);
  }

  boolean hasOldEntry(View v) {
    if (v instanceof TextView
        && ((TextView) v).getText().toString().contains("Lộ trình đã lưu trên hệ thống"))
      return true;
    if (v instanceof android.view.ViewGroup) {
      android.view.ViewGroup g = (android.view.ViewGroup) v;
      for (int i = 0; i < g.getChildCount(); i++) if (hasOldEntry(g.getChildAt(i))) return true;
    }
    return false;
  }

  @Test
  public void frontendRoadmapCreateEditCoursesAndDelete() throws Exception {
    try {
      login("sv01", "sv01");
      onView(withContentDescription("Lộ trình")).perform(click());
      waitFor(a -> a.findViewById(R.id.screen_roadmap_overview) != null, "Overview");
      shot("01-overview");
      tap(R.id.rp_start);
      tap(R.id.rp_generate);
      scenario.onActivity(
          a -> assertNotNull(((android.widget.EditText) a.findViewById(R.id.rp_goal)).getError()));
      fill(R.id.rp_goal, "Củng cố Java và chuẩn bị thực tập");
      shot("02-preferences");
      tap(R.id.rp_generate);
      shot("03-suggestions");
      scenario.onActivity(a ->
          ((android.view.ViewGroup) a.findViewById(R.id.rp_suggestions))
              .getChildAt(0)
              .findViewById(R.id.rp_use)
              .performClick());
      waitFor(a -> a.findViewById(R.id.screen_roadmap_detail) != null, "Detail");
      shot("04-detail");
      tap(R.id.rp_edit);
      fill(R.id.rp_name, "Kế hoạch thực tập năm 3");
      tap(R.id.rp_save);
      scenario.onActivity(a ->
          assertEquals(
              "Kế hoạch thực tập năm 3",
              ((TextView) a.findViewById(R.id.rp_detail_name)).getText().toString()));
      // The first example course is moved, then removed and added back.
      scenario.onActivity(a ->
          ((android.view.ViewGroup)
                  ((android.view.ViewGroup) a.findViewById(R.id.rp_terms))
                      .getChildAt(0)
                      .findViewById(R.id.rp_term_courses))
              .getChildAt(0)
              .findViewById(R.id.rp_course_edit)
              .performClick());
      scenario.onActivity(
          a -> ((ChoiceField) a.findViewById(R.id.rp_course_term)).spinner().setSelection(6));
      shot("05-placement");
      tap(R.id.rp_course_save);
      scenario.onActivity(a -> {
        android.view.ViewGroup terms = a.findViewById(R.id.rp_terms);
        assertEquals(3, terms.getChildCount());
      });
      scenario.onActivity(a -> {
        android.view.ViewGroup terms = a.findViewById(R.id.rp_terms);
        android.view.ViewGroup courses = terms.getChildAt(2).findViewById(R.id.rp_term_courses);
        courses.getChildAt(0).findViewById(R.id.rp_course_edit).performClick();
      });
      tap(R.id.rp_course_remove);
      tap(android.R.id.button2);
      onView(withId(R.id.screen_roadmap_course))
          .check(androidx.test.espresso.assertion.ViewAssertions.matches(isDisplayed()));
      tap(R.id.rp_course_remove);
      tap(android.R.id.button1);
      scenario.onActivity(a ->
          assertTrue(
              ((TextView) a.findViewById(R.id.rp_summary))
                  .getText()
                  .toString()
                  .startsWith("15 tín chỉ")));
      tap(R.id.rp_add_course);
      tap(R.id.rp_course_save);
      scenario.onActivity(a ->
          assertTrue(
              ((TextView) a.findViewById(R.id.rp_summary))
                  .getText()
                  .toString()
                  .startsWith("18 tín chỉ")));
      tap(R.id.rp_add_course);
      scenario.onActivity(a -> assertFalse(a.findViewById(R.id.rp_course_save).isEnabled()));
      androidx.test.espresso.Espresso.pressBack();
      tap(R.id.rp_delete);
      shot("06-confirm-delete");
      tap(android.R.id.button2);
      tap(R.id.rp_delete);
      tap(android.R.id.button1);
      // Delete both seeded examples to exercise the empty state.
      for (int i = 0; i < 2; i++) {
        scenario.onActivity(a ->
            ((android.view.ViewGroup) a.findViewById(R.id.rp_plans))
                .getChildAt(0)
                .findViewById(R.id.rp_card_open)
                .performClick());
        tap(R.id.rp_delete);
        tap(android.R.id.button1);
      }
      scenario.onActivity(a -> assertTrue(a.findViewById(R.id.rp_empty).isShown()));
      shot("07-empty");
      tap(R.id.rp_manual);
      tap(R.id.rp_save);
      scenario.onActivity(
          a -> assertNotNull(((android.widget.EditText) a.findViewById(R.id.rp_name)).getError()));
      fill(R.id.rp_name, "Lộ trình tự chọn");
      fill(R.id.rp_edit_goal, "Hoàn thành các học phần nền tảng");
      shot("08-manual");
      tap(R.id.rp_save);
      scenario.onActivity(a ->
          assertEquals(
              1, ((android.view.ViewGroup) a.findViewById(R.id.rp_plans)).getChildCount()));
      // The retired SQL-plan entry must not appear anywhere in the student overview.
      scenario.onActivity(a -> {
        android.view.View root = a.findViewById(R.id.screen_roadmap_overview);
        assertFalse(hasOldEntry(root));
      });
      scenario.onActivity(MainActivity::logout);
      fill(R.id.login_id, "sv01");
      fill(R.id.login_password, "sv01");
      tap(R.id.login_submit);
      waitFor(a -> a.findViewById(R.id.screen_student_home) != null, "Relogin");
      onView(withContentDescription("Lộ trình")).perform(click());
      scenario.onActivity(a ->
          assertEquals(
              2, ((android.view.ViewGroup) a.findViewById(R.id.rp_plans)).getChildCount()));
    } finally {
      if (scenario != null) scenario.close();
    }
  }

  @Test
  public void catalogCourseUsesOnlyFrontendPlans() throws Exception {
    try {
      login("sv01", "sv01");
      onView(withContentDescription("Học phần")).perform(click());
      waitFor(a -> a.findViewById(R.id.catalog_search) != null, "Catalog");
      fill(R.id.catalog_search, "COMM107");
      waitFor(
          a -> {
            android.view.ViewGroup list = a.findViewById(R.id.catalog_list);
            return list != null && list.getChildCount() == 1;
          },
          "Filtered course");
      onView(withText("Nghệ thuật đại cương")).perform(reveal(), click());
      tap(R.id.course_add);
      waitFor(a -> a.findViewById(R.id.screen_roadmap_add) != null, "New frontend picker");
      shot("09-catalog-add");
      tap(R.id.rp_catalog_save);
      waitFor(a -> a.findViewById(R.id.screen_roadmap_detail) != null, "Frontend detail");
      scenario.onActivity(a ->
          assertTrue(
              ((TextView) a.findViewById(R.id.rp_summary))
                  .getText()
                  .toString()
                  .startsWith("20 tín chỉ")));
      scenario.onActivity(a -> {
        android.view.ViewGroup terms = a.findViewById(R.id.rp_terms);
        android.view.ViewGroup courses = terms.getChildAt(0).findViewById(R.id.rp_term_courses);
        courses
            .getChildAt(courses.getChildCount() - 1)
            .findViewById(R.id.rp_course_edit)
            .performClick();
      });
      scenario.onActivity(a -> {
        ChoiceField c = a.findViewById(R.id.rp_course);
        assertTrue(c.spinner().getSelectedItem().toString().contains("COMM107"));
        ((ChoiceField) a.findViewById(R.id.rp_course_term)).spinner().setSelection(11);
      });
      tap(R.id.rp_course_save);
      scenario.onActivity(a -> {
        android.view.ViewGroup terms = a.findViewById(R.id.rp_terms);
        assertTrue(
            ((TextView)
                    terms.getChildAt(terms.getChildCount() - 1).findViewById(R.id.rp_term_title))
                .getText()
                .toString()
                .startsWith("Học kỳ 12"));
      });
    } finally {
      if (scenario != null) scenario.close();
    }
  }
}
