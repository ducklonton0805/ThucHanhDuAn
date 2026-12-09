package com.example.duancongnghe;

import android.app.Activity;
import java.io.*;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import org.json.JSONObject;
import org.json.JSONTokener;

/** Kết nối máy chủ trên máy tính thông qua adb reverse tcp:8765 tcp:8765. */
final class ApiClient {
  static final String BASE_URL = "http://127.0.0.1:8765/api";
  volatile String token = "";
  private final Activity activity;
  private final ExecutorService worker = Executors.newSingleThreadExecutor();

  interface Callback {
    void complete(Object value, String error);
  }

  ApiClient(Activity activity) {
    this.activity = activity;
  }

  void request(String path, JSONObject body, Callback callback) {
    String session = token;
    worker.execute(() -> {
      Object value = null;
      String error = null;
      HttpURLConnection connection = null;
      try {
        connection = (HttpURLConnection) new URL(BASE_URL + path).openConnection();
        connection.setConnectTimeout(8000);
        connection.setReadTimeout(12000);
        connection.setRequestMethod(body == null ? "GET" : "POST");
        if (!session.isEmpty()) connection.setRequestProperty("Authorization", "Bearer " + session);
        if (body != null) {
          connection.setDoOutput(true);
          connection.setRequestProperty("Content-Type", "application/json; charset=utf-8");
          try (OutputStream out = connection.getOutputStream()) {
            out.write(body.toString().getBytes(StandardCharsets.UTF_8));
          }
        }
        int status = connection.getResponseCode();
        InputStream stream =
            status < 400 ? connection.getInputStream() : connection.getErrorStream();
        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        try (InputStream in = stream) {
          byte[] buffer = new byte[4096];
          int count;
          while ((count = in.read(buffer)) != -1) bytes.write(buffer, 0, count);
        }
        value = new JSONTokener(bytes.toString("UTF-8")).nextValue();
        if (status >= 400) {
          ((JSONObject) value).put("_http_status", status);
          error = ((JSONObject) value).optString("error", "Yêu cầu thất bại.");
        }
      } catch (Exception failure) {
        error = "Chưa kết nối được máy chủ. Kiểm tra server và adb reverse cổng 8765.";
      } finally {
        if (connection != null) connection.disconnect();
      }
      Object result = value;
      String message = error;
      activity.runOnUiThread(() -> {
        if (!activity.isDestroyed() && !activity.isFinishing() && session.equals(token))
          callback.complete(result, message);
      });
    });
  }

  void close() {
    worker.shutdownNow();
  }

  static JSONObject json(Object... pairs) {
    JSONObject object = new JSONObject();
    try {
      for (int i = 0; i < pairs.length; i += 2) object.put((String) pairs[i], pairs[i + 1]);
    } catch (org.json.JSONException error) {
      throw new IllegalArgumentException(error);
    }
    return object;
  }
}
