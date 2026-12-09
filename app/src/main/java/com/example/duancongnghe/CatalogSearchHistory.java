package com.example.duancongnghe;

import android.content.Context;
import android.view.KeyEvent;
import android.view.View;
import android.view.inputmethod.EditorInfo;
import android.view.inputmethod.InputMethodManager;
import android.widget.EditText;
import android.widget.TextView;
import com.google.android.material.chip.Chip;
import com.google.android.material.chip.ChipGroup;

/** Binds XML recent-query chips. Editing deletes; normal mode searches. */
final class CatalogSearchHistory {
  private final MainActivity a;
  private final View root;
  private final EditText search;
  private final SearchHistoryStore store;
  private boolean editing;

  CatalogSearchHistory(MainActivity a, View root, String owner) {
    this.a = a;
    this.root = root;
    search = root.findViewById(R.id.catalog_search);
    store = new SearchHistoryStore(a, owner);
    Ui.click(
        root,
        R.id.search_history_edit,
        () -> {
          editing = !editing;
          render();
        });
    search.setOnEditorActionListener((v, action, event) -> {
      boolean enter =
          event != null
              && event.getKeyCode() == KeyEvent.KEYCODE_ENTER
              && event.getAction() == KeyEvent.ACTION_UP;
      if (action != EditorInfo.IME_ACTION_SEARCH && !enter) return false;
      remember();
      hideKeyboard();
      return true;
    });
    render();
  }

  void remember() {
    store.remember(Ui.value(search));
    render();
  }

  private void hideKeyboard() {
    ((InputMethodManager) a.getSystemService(Context.INPUT_METHOD_SERVICE))
        .hideSoftInputFromWindow(search.getWindowToken(), 0);
    search.clearFocus();
  }

  private void remove(String query) {
    store.remove(query);
    render();
  }

  private void render() {
    ChipGroup group = root.findViewById(R.id.search_history_chips);
    group.removeAllViews();
    boolean empty = store.history.items().isEmpty();
    Ui.show(root.findViewById(R.id.search_history_empty), empty);
    Ui.show(group, !empty);
    Ui.show(root.findViewById(R.id.search_history_edit), !empty || editing);
    TextView edit = root.findViewById(R.id.search_history_edit);
    edit.setText(editing ? "Xong" : "Sửa");
    edit.setContentDescription(
        editing ? "Xong, kết thúc sửa lịch sử tìm kiếm" : "Sửa lịch sử tìm kiếm");
    for (String query : store.history.items()) {
      Chip chip = (Chip) a.getLayoutInflater().inflate(R.layout.item_search_history, group, false);
      chip.setText(query);
      chip.setCloseIconVisible(editing);
      chip.setContentDescription((editing ? "Xóa tìm kiếm: " : "Tìm lại: ") + query);
      chip.setCloseIconContentDescription("Xóa tìm kiếm: " + query);
      chip.setOnCloseIconClickListener(v -> remove(query));
      chip.setOnClickListener(v -> {
        if (editing) {
          remove(query);
          return;
        }
        search.setText(query);
        search.setSelection(search.length());
        remember();
        hideKeyboard();
      });
      group.addView(chip);
    }
  }
}
