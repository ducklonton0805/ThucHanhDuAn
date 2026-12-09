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
public class ChoiceInteractionTest {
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
            .getExternalFilesDir("choice-test");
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

  @Test
  public void semesterStatusSelectionAndCancelKeepResultsCorrect() throws Exception {
    try {
      login("sv01", "sv01");
      onView(withContentDescription("Kết quả")).perform(click());
      openChoice(R.id.results_term);
      onView(option("Tất cả học kỳ"))
          .check(androidx.test.espresso.assertion.ViewAssertions.matches(isSelected()));
      shot("semester-options");
      pick("HK2 2024–2025");
      waitFor(
          a -> {
            android.view.ViewGroup rows = a.findViewById(R.id.results_list);
            return rows != null && rows.getChildCount() > 0 && rows.getChildCount() < 18;
          },
          "Semester filter applied");
      scenario.onActivity(a -> {
        ChoiceField c = a.findViewById(R.id.results_term);
        assertEquals(2, c.selected());
        assertEquals("Học kỳ 2 · 2024–2025", c.spinner().getSelectedItem().toString());
        android.view.ViewGroup rows = a.findViewById(R.id.results_list);
        for (int i = 0; i < rows.getChildCount(); i++)
          assertTrue(
              ((TextView) rows.getChildAt(i).findViewById(R.id.grade_state))
                  .getText()
                  .toString()
                  .startsWith("HK2 2024–2025"));
      });
      openChoice(R.id.results_term);
      onView(option("HK2 2024–2025"))
          .check(androidx.test.espresso.assertion.ViewAssertions.matches(isSelected()));
      androidx.test.espresso.Espresso.pressBack();
      scenario.onActivity(
          a -> assertEquals(2, ((ChoiceField) a.findViewById(R.id.results_term)).selected()));
      onView(withContentDescription("Học phần")).perform(click());
      openChoice(R.id.catalog_status);
      shot("status-options");
      pick("Đã đạt");
      waitFor(
          a ->
              ((TextView) a.findViewById(R.id.catalog_count))
                  .getText()
                  .toString()
                  .startsWith("18 "),
          "Status filter applied");
      openChoice(R.id.catalog_status);
      onView(option("Đã đạt"))
          .check(androidx.test.espresso.assertion.ViewAssertions.matches(isSelected()));
      shot("status-selected");
      onView(withId(R.id.choice_close)).perform(click());
      scenario.onActivity(a -> {
        ChoiceField c = a.findViewById(R.id.catalog_status);
        assertEquals(1, c.selected());
        c.setEnabled(false);
        assertFalse(c.spinner().performClick());
        assertEquals(1, c.selected());
        c.setEnabled(true);
      });
      shot("catalog-filtered");
    } finally {
      if (scenario != null) scenario.close();
    }
  }

  @Test
  public void searchableCourseListSupportsVietnameseEmptyStateClearAndLastItem() throws Exception {
    try {
      login("admin", "admin123");
      tap(R.id.admin_grades);
      waitFor(a -> a.findViewById(R.id.admin_grade_create) != null, "Grades");
      tap(R.id.admin_grade_create);
      openChoice(R.id.grade_course);
      onView(withId(R.id.choice_search)).perform(reveal(), click(), replaceText("co so du lieu"));
      androidx.test.espresso.Espresso.closeSoftKeyboard();
      onView(option("COMP211 · Cơ sở dữ liệu"))
          .check(androidx.test.espresso.assertion.ViewAssertions.matches(isDisplayed()));
      shot("course-search");
      pick("COMP211 · Cơ sở dữ liệu");
      scenario.onActivity(a ->
          assertEquals(
              "COMP211 · Cơ sở dữ liệu",
              ((ChoiceField) a.findViewById(R.id.grade_course))
                  .spinner()
                  .getSelectedItem()
                  .toString()));
      openChoice(R.id.grade_course);
      onView(withId(R.id.choice_search))
          .perform(reveal(), click(), replaceText("zzzz-no-course-match"));
      androidx.test.espresso.Espresso.closeSoftKeyboard();
      onView(withId(R.id.choice_empty))
          .check(androidx.test.espresso.assertion.ViewAssertions.matches(isDisplayed()));
      shot("no-search-results");
      onView(withContentDescription("Xóa từ khóa")).perform(click());
      androidx.test.espresso.Espresso.closeSoftKeyboard();
      String[] last = {""};
      int[] expected = {-1};
      scenario.onActivity(a -> {
        ChoiceField c = a.findViewById(R.id.grade_course);
        expected[0] = c.spinner().getAdapter().getCount() - 1;
        last[0] = c.spinner().getAdapter().getItem(expected[0]).toString();
      });
      pick(last[0]);
      scenario.onActivity(a ->
          assertEquals(expected[0], ((ChoiceField) a.findViewById(R.id.grade_course)).selected()));
      openChoice(R.id.grade_course);
      onView(option(last[0]))
          .check(androidx.test.espresso.assertion.ViewAssertions.matches(isDisplayed()));
      shot("selected-course-in-long-list");
      androidx.test.espresso.Espresso.pressBack();
      scenario.onActivity(a ->
          assertEquals(expected[0], ((ChoiceField) a.findViewById(R.id.grade_course)).selected()));
      onView(withId(R.id.grade_term)).perform(reveal(), click());
      openChoice(R.id.grade_course);
      waitFor(
          a ->
              !androidx.core.view.ViewCompat.getRootWindowInsets(a.findViewById(R.id.main))
                  .isVisible(androidx.core.view.WindowInsetsCompat.Type.ime()),
          "Opening sheet hides previous editor keyboard");
      tap(R.id.choice_close);
    } finally {
      if (scenario != null) scenario.close();
    }
  }
}
