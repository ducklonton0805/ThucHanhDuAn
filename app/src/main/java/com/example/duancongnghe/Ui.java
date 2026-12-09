package com.example.duancongnghe;

import android.view.View;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

/** XML inflation and data/state binding only. All widget geometry/styles live in res/. */
final class Ui {
  final MainActivity activity;
  final LinearLayout page;
  private boolean acknowledgement;

  Ui(MainActivity activity, LinearLayout page) {
    this.activity = activity;
    this.page = page;
  }

  View inflate(int layout, ViewGroup parent) {
    View view = activity.getLayoutInflater().inflate(layout, parent, false);
    parent.addView(view);
    return view;
  }

  View screen(int layout) {
    return inflate(layout, page);
  }

  static void text(View root, int id, String value) {
    ((TextView) root.findViewById(id)).setText(value);
  }

  static void show(View view, boolean visible) {
    view.setVisibility(visible ? View.VISIBLE : View.GONE);
  }

  static void click(View root, int id, Runnable action) {
    root.findViewById(id).setOnClickListener(v -> action.run());
  }

  void fact(View card, String value) {
    text(card, R.id.fact_value, value);
  }

  void fact(LinearLayout parent, String label, String value) {
    View card = inflate(R.layout.view_fact, parent);
    text(card, R.id.fact_label, label);
    fact(card, value);
  }

  void section(LinearLayout parent, String value) {
    View row = inflate(R.layout.item_section_title, parent);
    ((TextView) ((ViewGroup) row).getChildAt(0)).setText(value);
  }

  void notice(LinearLayout parent, String title, String body, boolean warning) {
    bindNotice(inflate(R.layout.view_notice, parent), title, body, warning);
  }

  void bindNotice(View root, String title, String body, boolean warning) {
    View card = root.findViewById(R.id.notice_card);
    (card == null ? root : card).setActivated(warning);
    text(root, R.id.notice_title, title);
    text(root, R.id.notice_body, body);
  }

  void item(LinearLayout parent, String title, String detail, int icon, Runnable action) {
    View row = inflate(R.layout.item_navigation, parent);
    text(row, R.id.item_title, title);
    text(row, R.id.item_subtitle, detail);
    ((ImageView) row.findViewById(R.id.item_icon)).setImageResource(icon);
    row.setOnClickListener(v -> action.run());
  }

  void statusBadge(TextView badge, String label, boolean passed, boolean failed) {
    badge.setText(label);
    badge.setSelected(passed);
    badge.setActivated(failed);
  }

  boolean consumeConfirmationBack() {
    if (activity.findViewById(R.id.confirmation_overlay).getVisibility() != View.VISIBLE)
      return false;
    if (!acknowledgement) dismissConfirmation();
    return true;
  }

  void acknowledge(String title, String message) {
    confirm(title, message, "OK", "", () -> {});
    acknowledgement = true;
  }

  boolean dismissConfirmation() {
    View overlay = activity.findViewById(R.id.confirmation_overlay);
    if (overlay.getVisibility() != View.VISIBLE) return false;
    overlay.setVisibility(View.GONE);
    acknowledgement = false;
    activity
        .findViewById(R.id.main_content)
        .setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_AUTO);
    return true;
  }

  void confirm(String title, String message, String positive, String negative, Runnable action) {
    acknowledgement = false;
    View focus = activity.getCurrentFocus();
    if (focus != null) {
      ((android.view.inputmethod.InputMethodManager)
              activity.getSystemService(android.content.Context.INPUT_METHOD_SERVICE))
          .hideSoftInputFromWindow(focus.getWindowToken(), 0);
      focus.clearFocus();
    }
    androidx.core.view.WindowCompat.getInsetsController(
            activity.getWindow(), activity.getWindow().getDecorView())
        .hide(androidx.core.view.WindowInsetsCompat.Type.ime());
    View overlay = activity.findViewById(R.id.confirmation_overlay);
    View content = activity.findViewById(R.id.confirmation_content);
    text(content, R.id.dialog_title, title);
    text(content, R.id.dialog_message, message);
    show(content.findViewById(R.id.dialog_message), !message.isEmpty());
    text(content, android.R.id.button1, positive);
    text(content, android.R.id.button2, negative);
    show(content.findViewById(android.R.id.button2), !negative.isEmpty());
    click(content, android.R.id.button2, () -> dismissConfirmation());
    click(
        content,
        android.R.id.button1,
        () -> {
          dismissConfirmation();
          action.run();
        });
    activity
        .findViewById(R.id.main_content)
        .setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS);
    androidx.core.view.ViewCompat.setAccessibilityPaneTitle(content, title);
    overlay.setVisibility(View.VISIBLE);
    content
        .findViewById(negative.isEmpty() ? android.R.id.button1 : android.R.id.button2)
        .requestFocus();
  }

  void toast(String value) {
    Toast.makeText(activity, value, Toast.LENGTH_SHORT).show();
  }

  static String value(EditText field) {
    return field.getText().toString().trim();
  }

  static boolean required(EditText field, String message) {
    if (!value(field).isEmpty()) return true;
    field.setError(message);
    field.requestFocus();
    return false;
  }
}
