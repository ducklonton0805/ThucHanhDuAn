package com.example.duancongnghe;

import android.content.Context;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.view.inputmethod.InputMethodManager;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import androidx.activity.OnBackPressedCallback;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowCompat;
import androidx.core.view.WindowInsetsCompat;
import java.util.ArrayDeque;

public class MainActivity extends AppCompatActivity {
  private static final String[] TABS = {"Trang chủ", "Học phần", "Lộ trình", "Kết quả", "Hồ sơ"};
  private static final int[] TAB_ICONS = {
    R.drawable.ic_home,
    R.drawable.ic_book,
    R.drawable.ic_route,
    R.drawable.ic_chart,
    R.drawable.ic_person
  };

  private final ArrayDeque<Destination> history = new ArrayDeque<>();
  private final ArrayDeque<Integer> tabHistory = new ArrayDeque<>();
  private Destination current;
  private LinearLayout topBar;
  private LinearLayout bottomBar;
  private ScrollView scroll;
  Ui ui;
  StudentScreens student;
  ServerScreens server;
  private boolean authenticatedSession;
  private int selectedTab;

  private static class Destination {
    final String title;
    final Runnable draw;
    int scrollY;

    Destination(String title, Runnable draw) {
      this.title = title;
      this.draw = draw;
    }
  }

  @Override
  protected void onCreate(Bundle state) {
    super.onCreate(state);
    setContentView(R.layout.activity_main);
    WindowCompat.setDecorFitsSystemWindows(getWindow(), false);
    WindowCompat.getInsetsController(getWindow(), getWindow().getDecorView())
        .setAppearanceLightStatusBars(true);
    WindowCompat.getInsetsController(getWindow(), getWindow().getDecorView())
        .setAppearanceLightNavigationBars(true);
    ViewCompat.setOnApplyWindowInsetsListener(
        findViewById(R.id.main),
        (view, insets) -> {
          Insets system =
              insets.getInsets(
                  WindowInsetsCompat.Type.systemBars() | WindowInsetsCompat.Type.displayCutout());
          Insets ime = insets.getInsets(WindowInsetsCompat.Type.ime());
          boolean editing = getCurrentFocus() instanceof android.widget.EditText;
          boolean keyboardVisible = editing && insets.isVisible(WindowInsetsCompat.Type.ime());
          int bottom = keyboardVisible ? Math.max(system.bottom, ime.bottom) : system.bottom;
          boolean coloredHeader = authenticatedSession || !history.isEmpty();
          android.graphics.drawable.LayerDrawable background =
              new android.graphics.drawable.LayerDrawable(
                  new android.graphics.drawable.Drawable[] {
                    new android.graphics.drawable.ColorDrawable(getColor(R.color.canvas)),
                    new android.graphics.drawable.ColorDrawable(
                        getColor(coloredHeader ? R.color.primary : R.color.canvas))
                  });
          background.setLayerGravity(1, Gravity.TOP);
          background.setLayerHeight(1, system.top);
          view.setBackground(background);
          view.setPadding(system.left, system.top, system.right, bottom);
          if (bottomBar != null) {
            bottomBar.setVisibility(
                authenticatedSession && !keyboardVisible ? View.VISIBLE : View.GONE);
          }
          return WindowInsetsCompat.CONSUMED;
        });
    topBar = findViewById(R.id.top_bar);
    bottomBar = findViewById(R.id.bottom_bar);
    scroll = findViewById(R.id.page_scroll);
    ui = new Ui(this, findViewById(R.id.page));
    student = new StudentScreens(this);
    server = new ServerScreens(this);

    getOnBackPressedDispatcher()
        .addCallback(
            this,
            new OnBackPressedCallback(true) {
              @Override
              public void handleOnBackPressed() {
                back();
              }
            });
    logout();
  }

  @Override
  public void onWindowFocusChanged(boolean hasFocus) {
    super.onWindowFocusChanged(hasFocus);
    if (hasFocus && !(getCurrentFocus() instanceof android.widget.EditText)) {
      WindowCompat.getInsetsController(getWindow(), getWindow().getDecorView())
          .hide(WindowInsetsCompat.Type.ime());
      ViewCompat.requestApplyInsets(findViewById(R.id.main));
    }
  }

  @Override
  protected void onDestroy() {
    if (server != null) server.api.close();
    super.onDestroy();
  }

  @Override
  protected void onSaveInstanceState(Bundle out) {
    super.onSaveInstanceState(out);
    out.putBoolean("authenticated", authenticatedSession);
    out.putInt("tab", selectedTab);
  }

  void enterSession() {
    authenticatedSession = true;
    tabHistory.clear();
    showTab(0);
  }

  void logout() {
    if (server != null) server.logout();
    authenticatedSession = false;
    history.clear();
    tabHistory.clear();
    current = new Destination("Học Trình", student::login);
    WindowCompat.getInsetsController(getWindow(), getWindow().getDecorView())
        .hide(WindowInsetsCompat.Type.ime());
    refresh();
  }

  void tab(int index) {
    if (authenticatedSession && index != selectedTab) tabHistory.push(selectedTab);
    showTab(index);
  }

  private void showTab(int index) {
    history.clear();
    selectedTab = index;
    if (!server.loggedIn()) {
      logout();
      return;
    }
    String[] labels =
        server.loggedIn() && server.admin()
            ? new String[] {"Quản trị", "Tài khoản", "Học phần", "Hỗ trợ", "Hồ sơ"}
            : TABS;
    Runnable draw = () -> server.tab(index);
    current = new Destination(labels[index], draw);
    refresh();
  }

  void open(String title, Runnable draw) {
    if (current != null) {
      current.scrollY = scroll.getScrollY();
      history.push(current);
    }
    current = new Destination(title, draw);
    refresh();
  }

  void back() {
    if (ChoiceField.dismissOpen(findViewById(R.id.main))) return;
    if (ui.consumeConfirmationBack()) return;
    if (!history.isEmpty()) {
      current = history.pop();
      refresh();
    } else if (authenticatedSession && selectedTab == 0) {
      logout();
    } else if (authenticatedSession && !tabHistory.isEmpty()) {
      showTab(tabHistory.pop());
    } else if (authenticatedSession) {
      showTab(0);
    } else {
      finish();
    }
  }

  void redraw() {
    current.scrollY = scroll.getScrollY();
    refresh();
  }

  private void refresh() {
    ChoiceField.dismissOpen(findViewById(R.id.main));
    ui.dismissConfirmation();
    View focus = getCurrentFocus();
    if (focus != null) {
      ((InputMethodManager) getSystemService(Context.INPUT_METHOD_SERVICE))
          .hideSoftInputFromWindow(focus.getWindowToken(), 0);
      focus.clearFocus();
    }
    if (server != null) server.page();
    ui.page.removeAllViews();
    ui.page.setFocusableInTouchMode(true);
    ui.page.requestFocus();
    drawTopBar();
    drawBottomBar();
    current.draw.run();
    if (authenticatedSession) server.refreshNotificationBadge();
    int target = current.scrollY;
    scroll.post(() -> scroll.scrollTo(0, target));
    ViewCompat.requestApplyInsets(findViewById(R.id.main));
  }

  private void drawTopBar() {
    boolean loginPage = !authenticatedSession && history.isEmpty();
    topBar.setVisibility(loginPage ? View.GONE : View.VISIBLE);
    WindowCompat.getInsetsController(getWindow(), getWindow().getDecorView())
        .setAppearanceLightStatusBars(loginPage);
    findViewById(R.id.toolbar_back).setOnClickListener(v -> back());
    ((TextView) findViewById(R.id.toolbar_title)).setText(current.title);
    boolean notificationsAvailable =
        authenticatedSession && server.loggedIn() && server.user.optInt("must_change") == 0;
    findViewById(R.id.toolbar_notifications)
        .setVisibility(notificationsAvailable ? View.VISIBLE : View.GONE);
    findViewById(R.id.toolbar_brand)
        .setVisibility(notificationsAvailable ? View.GONE : View.VISIBLE);
    findViewById(R.id.toolbar_notifications).setOnClickListener(v -> server.openNotifications());
    setNotificationCount(server.notificationUnreadCount());
  }

  void setNotificationCount(int count) {
    TextView badge = findViewById(R.id.toolbar_notification_badge);
    badge.setText(count > 99 ? "99+" : String.valueOf(Math.max(0, count)));
    badge.setVisibility(count > 0 ? View.VISIBLE : View.GONE);
    String description =
        count < 0
            ? "Thông báo"
            : count == 0
                ? getString(R.string.notifications_accessibility_read)
                : getString(R.string.notifications_accessibility_unread, count);
    findViewById(R.id.toolbar_notifications).setContentDescription(description);
  }

  private void drawBottomBar() {
    bottomBar.setVisibility(authenticatedSession ? View.VISIBLE : View.GONE);
    if (!authenticatedSession) return;
    boolean admin = server.loggedIn() && server.admin();
    String[] labels =
        admin ? new String[] {"Quản trị", "Tài khoản", "Học phần", "Hỗ trợ", "Hồ sơ"} : TABS;
    int[] ids = {R.id.nav_0, R.id.nav_1, R.id.nav_2, R.id.nav_3, R.id.nav_4};
    int[] adminIcons = {
      R.drawable.ic_home,
      R.drawable.ic_person,
      R.drawable.ic_book,
      R.drawable.ic_chat,
      R.drawable.ic_person
    };
    for (int i = 0; i < 5; i++) {
      final int target = i;
      View item = findViewById(ids[i]);
      ImageView icon = item.findViewById(R.id.nav_icon);
      TextView label = item.findViewById(R.id.nav_label);
      icon.setImageResource(admin ? adminIcons[i] : TAB_ICONS[i]);
      label.setText(labels[i]);
      icon.setSelected(i == selectedTab);
      label.setSelected(i == selectedTab);
      item.setSelected(i == selectedTab);
      item.setContentDescription(labels[i]);
      item.setOnClickListener(v -> tab(target));
    }
  }
}
