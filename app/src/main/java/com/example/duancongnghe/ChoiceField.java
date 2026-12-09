package com.example.duancongnghe;

import android.content.Context;
import android.content.res.TypedArray;
import android.graphics.Rect;
import android.util.AttributeSet;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.view.inputmethod.InputMethodManager;
import android.widget.ArrayAdapter;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;
import androidx.core.view.ViewCompat;
import androidx.core.widget.NestedScrollView;
import com.google.android.material.bottomsheet.BottomSheetBehavior;

/** XML field and in-activity Material sheet; preserves the spinner/index contract. */
public final class ChoiceField extends LinearLayout {
  private final ChoiceSpinner spinner;
  private final TextView caption;
  private String[] labels = new String[0], searchKeys = new String[0];
  private View overlay;
  private ViewGroup underlying;
  private int previousAccessibility;
  private int previousFocusability;
  private BottomSheetBehavior<FrameLayout> behavior;
  private BottomSheetBehavior.BottomSheetCallback callback;

  public ChoiceField(Context context, AttributeSet attrs) {
    super(context, attrs);
    LayoutInflater.from(context).inflate(R.layout.view_choice_field, this, true);
    spinner = findViewById(R.id.choice_spinner);
    caption = findViewById(R.id.choice_label);
    TypedArray values = context.obtainStyledAttributes(attrs, R.styleable.ChoiceField);
    caption.setText(values.getString(R.styleable.ChoiceField_labelText));
    values.recycle();
    spinner.setId(View.generateViewId());
    caption.setLabelFor(spinner.getId());
    spinner.setOpener(this::openOptions);
    if (isInEditMode()) setOptions(new String[] {"Chọn một mục"}, 0);
  }

  public void setOptions(String[] choices, int selected) {
    dismissSheet();
    labels = choices.clone();
    searchKeys = new String[labels.length];
    String[] displayed = new String[labels.length];
    for (int i = 0; i < labels.length; i++) {
      displayed[i] = ChoiceLabels.display(labels[i]);
      searchKeys[i] = ChoiceLabels.searchKey(labels[i]);
    }
    spinner.setAdapter(
        new ArrayAdapter<>(
            getContext(), R.layout.item_choice_selected, android.R.id.text1, displayed));
    spinner.setSelection(
        labels.length == 0 ? 0 : Math.max(0, Math.min(labels.length - 1, selected)));
  }

  static boolean dismissOpen(View root) {
    View shown = root.findViewById(R.id.choice_overlay);
    if (shown != null && shown.getTag() instanceof ChoiceField) {
      ((ChoiceField) shown.getTag()).dismissSheet();
      return true;
    }
    return false;
  }

  private void openOptions() {
    if (!isEnabled() || labels.length == 0 || !isAttachedToWindow()) return;
    if (overlay != null && overlay.getTag() == this) return;
    View root = getRootView();
    dismissOpen(root);
    View previousFocus = root.findFocus();
    if (previousFocus != null) {
      ((InputMethodManager) getContext().getSystemService(Context.INPUT_METHOD_SERVICE))
          .hideSoftInputFromWindow(previousFocus.getWindowToken(), 0);
      previousFocus.clearFocus();
    }
    overlay = root.findViewById(R.id.choice_overlay);
    if (overlay == null) return;
    FrameLayout panel = overlay.findViewById(R.id.choice_panel);
    panel.removeAllViews();
    View content =
        LayoutInflater.from(getContext())
            .inflate(
                labels.length > 8 ? R.layout.sheet_choice_large : R.layout.sheet_choice,
                panel,
                false);
    panel.addView(content);
    ((TextView) content.findViewById(R.id.choice_sheet_title)).setText(caption.getText());
    LinearLayout list = content.findViewById(R.id.choice_list);
    NestedScrollView scroll = content.findViewById(R.id.choice_scroll);
    EditText search = content.findViewById(R.id.choice_search);
    TextView empty = content.findViewById(R.id.choice_empty);
    content
        .findViewById(R.id.choice_search_container)
        .setVisibility(labels.length > 8 ? VISIBLE : GONE);
    int selected = selected();
    View selectedRow = null;
    for (int i = 0; i < labels.length; i++) {
      final int index = i;
      View row =
          LayoutInflater.from(getContext()).inflate(R.layout.item_choice_option, list, false);
      ((TextView) row.findViewById(R.id.choice_option_title))
          .setText(ChoiceLabels.primary(labels[i]));
      TextView detail = row.findViewById(R.id.choice_option_detail);
      String metadata = ChoiceLabels.secondary(labels[i]);
      detail.setText(metadata);
      detail.setVisibility(metadata.isEmpty() ? GONE : VISIBLE);
      row.setSelected(i == selected);
      row.findViewById(R.id.choice_option_check).setVisibility(i == selected ? VISIBLE : INVISIBLE);
      row.setContentDescription(ChoiceLabels.display(labels[i]));
      ViewCompat.setStateDescription(row, i == selected ? "Đang chọn" : null);
      row.setOnClickListener(v -> {
        dismissSheet();
        spinner.setSelection(index);
      });
      list.addView(row);
      if (i == selected) selectedRow = row;
    }
    search.addTextChangedListener(
        new SimpleTextWatcher(() -> {
          String query = AcademicText.searchKey(search.getText().toString());
          int visible = 0;
          for (int i = 0; i < labels.length; i++) {
            boolean matches = searchKeys[i].contains(query);
            list.getChildAt(i).setVisibility(matches ? VISIBLE : GONE);
            if (matches) visible++;
          }
          empty.setVisibility(visible == 0 ? VISIBLE : GONE);
          scroll.post(() -> scroll.scrollTo(0, 0));
        }));
    overlay.setTag(this);
    underlying = root.findViewById(R.id.main_content);
    previousAccessibility = underlying.getImportantForAccessibility();
    previousFocusability = underlying.getDescendantFocusability();
    underlying.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS);
    underlying.setDescendantFocusability(ViewGroup.FOCUS_BLOCK_DESCENDANTS);
    overlay.findViewById(R.id.choice_scrim).setOnClickListener(v -> dismissSheet());
    content.findViewById(R.id.choice_close).setOnClickListener(v -> dismissSheet());
    behavior = BottomSheetBehavior.from(panel);
    callback =
        new BottomSheetBehavior.BottomSheetCallback() {
          @Override
          public void onStateChanged(View sheet, int state) {
            if (state == BottomSheetBehavior.STATE_HIDDEN) dismissSheet();
          }

          @Override
          public void onSlide(View sheet, float offset) {}
        };
    behavior.addBottomSheetCallback(callback);
    overlay.setVisibility(VISIBLE);
    behavior.setState(BottomSheetBehavior.STATE_EXPANDED);
    spinner.setActivated(true);
    content.requestFocus();
    ViewCompat.setAccessibilityPaneTitle(content, caption.getText());
    View target = selectedRow;
    if (target != null)
      scroll.post(() ->
          target.requestRectangleOnScreen(
              new Rect(0, 0, target.getWidth(), target.getHeight()), true));
  }

  private void dismissSheet() {
    if (overlay == null || overlay.getTag() != this) {
      overlay = null;
      return;
    }
    View shown = overlay;
    overlay = null;
    View focus = shown.findFocus();
    if (focus != null) {
      ((InputMethodManager) getContext().getSystemService(Context.INPUT_METHOD_SERVICE))
          .hideSoftInputFromWindow(focus.getWindowToken(), 0);
      focus.clearFocus();
    }
    if (behavior != null && callback != null) behavior.removeBottomSheetCallback(callback);
    callback = null;
    behavior = null;
    shown.setTag(null);
    shown.setVisibility(GONE);
    ((FrameLayout) shown.findViewById(R.id.choice_panel)).removeAllViews();
    if (underlying != null) {
      underlying.setImportantForAccessibility(previousAccessibility);
      underlying.setDescendantFocusability(previousFocusability);
      underlying = null;
    }
    spinner.setActivated(false);
    if (isAttachedToWindow()) spinner.requestFocus();
  }

  public ChoiceSpinner spinner() {
    return spinner;
  }

  public int selected() {
    return spinner.getSelectedItemPosition();
  }

  @Override
  public void setEnabled(boolean enabled) {
    super.setEnabled(enabled);
    if (spinner != null) spinner.setEnabled(enabled);
    if (!enabled) dismissSheet();
  }

  @Override
  protected void onDetachedFromWindow() {
    dismissSheet();
    super.onDetachedFromWindow();
  }
}
