package com.example.duancongnghe;

import android.content.Context;
import android.util.AttributeSet;
import android.widget.Spinner;

/** XML spinner that opens the shared XML Material selection sheet. */
public final class ChoiceSpinner extends Spinner {
  private Runnable opener;

  public ChoiceSpinner(Context context, AttributeSet attrs) {
    super(context, attrs, android.R.attr.spinnerStyle, MODE_DIALOG);
  }

  void setOpener(Runnable action) {
    opener = action;
  }

  @Override
  public boolean performClick() {
    if (!isEnabled() || opener == null) return false;
    opener.run();
    return true;
  }

  @Override
  public CharSequence getAccessibilityClassName() {
    return Spinner.class.getName();
  }
}
