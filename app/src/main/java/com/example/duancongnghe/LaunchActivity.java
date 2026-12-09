package com.example.duancongnghe;

import android.app.Activity;
import android.content.Intent;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import androidx.core.view.WindowCompat;

/** Hiển thị nhận diện trường trong thời gian ngắn khi mở app. */
public class LaunchActivity extends Activity {
  private static final long BRAND_DISPLAY_MS = 400L;
  private final Handler handler = new Handler(Looper.getMainLooper());
  private final Runnable openLogin =
      () -> {
        startActivity(new Intent(this, MainActivity.class));
        finish();
      };

  @Override
  protected void onCreate(Bundle state) {
    super.onCreate(state);
    setContentView(R.layout.activity_launch);
    WindowCompat.setDecorFitsSystemWindows(getWindow(), false);
    WindowCompat.getInsetsController(getWindow(), getWindow().getDecorView())
        .setAppearanceLightStatusBars(true);
  }

  @Override
  protected void onResume() {
    super.onResume();
    handler.postDelayed(openLogin, BRAND_DISPLAY_MS);
  }

  @Override
  protected void onPause() {
    handler.removeCallbacks(openLogin);
    super.onPause();
  }

  @Override
  protected void onDestroy() {
    handler.removeCallbacks(openLogin);
    super.onDestroy();
  }
}
