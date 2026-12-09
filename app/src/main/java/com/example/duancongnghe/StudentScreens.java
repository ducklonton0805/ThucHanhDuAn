package com.example.duancongnghe;

import android.view.View;
import android.widget.EditText;
import android.widget.TextView;

/** Unauthenticated XML screens. Authenticated routes are handled by ServerScreens. */
final class StudentScreens {
  private final MainActivity activity;
  private final Ui ui;

  StudentScreens(MainActivity activity) {
    this.activity = activity;
    ui = activity.ui;
  }

  void login() {
    View screen = ui.screen(R.layout.screen_login);
    EditText id = screen.findViewById(R.id.login_id);
    EditText password = screen.findViewById(R.id.login_password);
    android.widget.ImageButton toggle = screen.findViewById(R.id.login_password_toggle);
    toggle.setOnClickListener(v -> {
      int start = password.getSelectionStart(), end = password.getSelectionEnd();
      boolean visible = password.getTransformationMethod() != null;
      password.setTransformationMethod(
          visible ? null : android.text.method.PasswordTransformationMethod.getInstance());
      int length = password.length();
      password.setSelection(
          Math.max(0, Math.min(start, length)), Math.max(0, Math.min(end, length)));
      toggle.setSelected(visible);
      toggle.setImageResource(visible ? R.drawable.ic_visibility_off : R.drawable.ic_visibility);
      toggle.setContentDescription(
          activity.getString(visible ? R.string.hide_password : R.string.show_password));
    });
    TextView error = screen.findViewById(R.id.login_error);
    View submit = screen.findViewById(R.id.login_submit);
    Runnable clear =
        () -> {
          id.setActivated(false);
          password.setActivated(false);
          error.setText("");
          error.setVisibility(View.GONE);
        };
    id.addTextChangedListener(new SimpleTextWatcher(clear));
    password.addTextChangedListener(new SimpleTextWatcher(clear));
    submit.setOnClickListener(v -> {
      clear.run();
      EditText missing =
          Ui.value(id).isEmpty() ? id : password.getText().length() == 0 ? password : null;
      if (missing != null) {
        missing.setActivated(true);
        error.setText(missing == id ? "Vui lòng nhập mã sinh viên." : "Vui lòng nhập mật khẩu.");
        error.setVisibility(View.VISIBLE);
        missing.requestFocus();
        return;
      }
      activity.server.login(
          Ui.value(id),
          password.getText().toString(),
          submit,
          (message, invalid) -> {
            if (!screen.isAttachedToWindow()) return;
            password.setActivated(invalid);
            if (invalid) {
              ui.acknowledge(activity.getString(R.string.login_error_title), message);
            } else {
              error.setText(message);
              error.setVisibility(View.VISIBLE);
            }
          });
    });
    password.setOnEditorActionListener((view, action, event) -> {
      if (action != android.view.inputmethod.EditorInfo.IME_ACTION_DONE) return false;
      if (submit.isEnabled()) submit.performClick();
      return true;
    });
    Ui.click(screen, R.id.login_recover, () -> activity.open("Khôi phục mật khẩu", this::recover));
  }

  private void recover() {
    View screen = ui.screen(R.layout.screen_recover);
    Ui.click(screen, R.id.recover_back, activity::back);
  }
}
