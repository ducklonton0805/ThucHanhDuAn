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
public class SearchHistoryUiTest {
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
            .getExternalFilesDir("search-history-test");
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

  void openCatalog() throws Exception {
    onView(withContentDescription("Học phần")).perform(click());
    waitFor(
        a ->
            a.findViewById(R.id.catalog_search) != null
                && a.findViewById(R.id.loading_label) == null,
        "Catalog loaded");
  }

  void submit(String query) {
    fill(R.id.catalog_search, query);
    onView(withId(R.id.catalog_search)).perform(pressImeActionButton());
  }

  int chipCount(MainActivity a) {
    return ((android.view.ViewGroup) a.findViewById(R.id.search_history_chips)).getChildCount();
  }

  void chip(String text) {
    onView(
            org.hamcrest.Matchers.allOf(
                isAssignableFrom(com.google.android.material.chip.Chip.class), withText(text)))
        .perform(reveal(), click());
  }

  void assertQuery(String text) {
    scenario.onActivity(a ->
        assertEquals(
            text,
            ((android.widget.EditText) a.findViewById(R.id.catalog_search)).getText().toString()));
  }

  android.content.SharedPreferences prefs() {
    return InstrumentationRegistry.getInstrumentation()
        .getTargetContext()
        .getSharedPreferences(SearchHistoryStore.FILE, android.content.Context.MODE_PRIVATE);
  }

  @Test
  public void recentSearchChipsEditPersistAndStayPrivate() throws Exception {
    java.util.Map<String, ?> before = new java.util.HashMap<>(prefs().getAll());
    prefs().edit().clear().commit();
    try {
      login("sv01", "sv01");
      openCatalog();
      fill(R.id.catalog_search, "co so du lieu");
      scenario.onActivity(a -> assertEquals(0, chipCount(a)));
      onView(withId(R.id.catalog_search)).perform(pressImeActionButton());
      submit("COMP267");
      submit("Java");
      scenario.onActivity(a -> assertEquals(3, chipCount(a)));
      shot("01-recent");
      chip("co so du lieu");
      assertQuery("co so du lieu");
      scenario.onActivity(a -> {
        android.view.ViewGroup rows = a.findViewById(R.id.catalog_list);
        assertTrue(rows.getChildCount() > 0);
        boolean exact = false;
        for (int i = 0; i < rows.getChildCount(); i++) {
          View row = rows.getChildAt(i);
          String name = ((TextView) row.findViewById(R.id.item_title)).getText().toString();
          String meta = ((TextView) row.findViewById(R.id.item_subtitle)).getText().toString();
          assertTrue(AcademicText.searchKey(meta + " " + name).contains("cosodulieu"));
          if (name.equals("Cơ sở dữ liệu")) exact = true;
        }
        assertTrue(exact);
      });
      tap(R.id.search_history_edit);
      scenario.onActivity(a -> {
        assertEquals(
            "Xong", ((TextView) a.findViewById(R.id.search_history_edit)).getText().toString());
        com.google.android.material.chip.Chip c =
            (com.google.android.material.chip.Chip)
                ((android.view.ViewGroup) a.findViewById(R.id.search_history_chips)).getChildAt(0);
        assertTrue(c.isCloseIconVisible());
      });
      shot("02-edit");
      chip("Java");
      assertQuery("co so du lieu");
      scenario.onActivity(a -> {
        assertEquals(2, chipCount(a));
        android.view.ViewGroup g = a.findViewById(R.id.search_history_chips);
        ((com.google.android.material.chip.Chip) g.getChildAt(1)).performCloseIconClick();
      });
      chip("co so du lieu");
      scenario.onActivity(a -> {
        assertEquals(0, chipCount(a));
        assertTrue(a.findViewById(R.id.search_history_edit).isShown());
      });
      tap(R.id.search_history_edit);
      scenario.onActivity(a -> assertFalse(a.findViewById(R.id.search_history_edit).isShown()));
      submit("co so du lieu");
      fill(R.id.catalog_search, "COMP267");
      onView(withText("Lập trình hướng đối tượng")).perform(reveal(), click());
      waitFor(a -> a.findViewById(R.id.screen_course_detail) != null, "Course detail");
      androidx.test.espresso.Espresso.pressBack();
      waitFor(a -> a.findViewById(R.id.screen_catalog) != null, "Back catalog");
      scenario.onActivity(a -> assertEquals(2, chipCount(a)));
      login("sv50", "sv50");
      openCatalog();
      scenario.onActivity(a -> assertEquals(0, chipCount(a)));
      submit("COMP107");
      login("sv01", "sv01");
      openCatalog();
      scenario.onActivity(a -> {
        assertEquals(2, chipCount(a));
        android.view.ViewGroup g = a.findViewById(R.id.search_history_chips);
        for (int i = 0; i < g.getChildCount(); i++)
          assertNotEquals("COMP107", ((TextView) g.getChildAt(i)).getText().toString());
      });
      shot("03-restored-account");
      // New Activity + login must reload the saved history, not static memory.
      login("sv01", "sv01");
      openCatalog();
      scenario.onActivity(a -> assertEquals(2, chipCount(a)));
    } finally {
      if (scenario != null) scenario.close();
      android.content.SharedPreferences.Editor e = prefs().edit().clear();
      for (java.util.Map.Entry<String, ?> entry : before.entrySet())
        e.putString(entry.getKey(), (String) entry.getValue());
      e.commit();
    }
  }

  @Test
  public void editLabelStillOpensSemesterAndDeleteControls() throws Exception {
    try {
      login("sv01", "sv01");
      onView(withContentDescription("Lộ trình")).perform(click());
      waitFor(a -> a.findViewById(R.id.screen_roadmap_overview) != null, "Roadmap overview");
      scenario.onActivity(a ->
          ((android.view.ViewGroup) a.findViewById(R.id.rp_plans))
              .getChildAt(0)
              .findViewById(R.id.rp_card_open)
              .performClick());
      scenario.onActivity(a -> {
        android.view.ViewGroup terms = a.findViewById(R.id.rp_terms);
        android.view.ViewGroup rows = terms.getChildAt(0).findViewById(R.id.rp_term_courses);
        assertEquals(
            "Chỉnh sửa",
            ((TextView) rows.getChildAt(0).findViewById(R.id.rp_course_edit)).getText().toString());
      });
      shot("04-edit-label");
      scenario.onActivity(a -> {
        android.view.ViewGroup terms = a.findViewById(R.id.rp_terms);
        android.view.ViewGroup rows = terms.getChildAt(0).findViewById(R.id.rp_term_courses);
        rows.getChildAt(0).findViewById(R.id.rp_course_edit).performClick();
      });
      waitFor(a -> a.findViewById(R.id.screen_roadmap_course) != null, "Editing screen");
      onView(withId(R.id.rp_course_term))
          .check(androidx.test.espresso.assertion.ViewAssertions.matches(isDisplayed()));
      onView(withId(R.id.rp_course_remove))
          .check(androidx.test.espresso.assertion.ViewAssertions.matches(isDisplayed()));
    } finally {
      if (scenario != null) scenario.close();
    }
  }
}
