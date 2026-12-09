package com.example.duancongnghe;

import android.content.Context;
import android.content.SharedPreferences;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import org.json.JSONArray;
import org.json.JSONException;

/**
 * App-private, device-local history scoped to server + authenticated account, never token/password.
 */
final class SearchHistoryStore {
  static final String FILE = "course_search_history";
  final SearchHistory history = new SearchHistory();
  private final SharedPreferences prefs;
  private final String key;

  SearchHistoryStore(Context context, String owner) {
    prefs = context.getSharedPreferences(FILE, Context.MODE_PRIVATE);
    key = ownerKey(owner);
    try {
      JSONArray rows = new JSONArray(prefs.getString(key, "[]"));
      for (int i = Math.min(rows.length(), 8) - 1; i >= 0; i--) history.remember(rows.optString(i));
    } catch (JSONException ignored) {
      /* Invalid local cache starts empty; no server data is affected. */
    }
  }

  private static String ownerKey(String owner) {
    try {
      byte[] hash =
          MessageDigest.getInstance("SHA-256")
              .digest((ApiClient.BASE_URL + "|" + owner).getBytes(StandardCharsets.UTF_8));
      StringBuilder result = new StringBuilder("account_");
      for (byte b : hash) result.append(String.format(java.util.Locale.ROOT, "%02x", b & 255));
      return result.toString();
    } catch (NoSuchAlgorithmException e) {
      throw new IllegalStateException(e);
    }
  }

  void remember(String value) {
    history.remember(value);
    persist();
  }

  void remove(String value) {
    history.remove(value);
    persist();
  }

  private void persist() {
    prefs.edit().putString(key, new JSONArray(history.items()).toString()).apply();
  }
}
