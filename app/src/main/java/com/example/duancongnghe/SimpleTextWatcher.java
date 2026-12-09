package com.example.duancongnghe;

import android.text.Editable;
import android.text.TextWatcher;

final class SimpleTextWatcher implements TextWatcher {
  private final Runnable action;

  SimpleTextWatcher(Runnable action) {
    this.action = action;
  }

  public void beforeTextChanged(CharSequence text, int start, int count, int after) {}

  public void onTextChanged(CharSequence text, int start, int before, int count) {
    action.run();
  }

  public void afterTextChanged(Editable text) {}
}
