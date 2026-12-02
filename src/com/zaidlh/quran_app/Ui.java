package com.zaidlh.quran_app;

import android.content.Context;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.view.Gravity;
import android.view.View;
import android.widget.TextView;

final class Ui {
  static final int OFFWHITE = 0xFFF5F2EA, NAVY = 0xFF1E2A44, ORANGE = 0xFFFF6B1A, NAVY_CARD = 0xFF2A3859;
  static boolean dark = false;
  static Typeface amiri, amiriBold;
  static float density = 1f;

  static int bg() { return dark ? NAVY : OFFWHITE; }
  static int card() { return dark ? NAVY_CARD : OFFWHITE; }
  static int text() { return dark ? OFFWHITE : NAVY; }
  static int sub() { return withAlpha(text(), 0.74f); }
  static int border() { return withAlpha(text(), 0.14f); }
  static int hero() { return dark ? NAVY_CARD : NAVY; }

  static int withAlpha(int c, float a) { return (c & 0x00FFFFFF) | ((int) (a * 255) << 24); }
  static int dp(float v) { return Math.round(v * density); }

  static TextView tv(Context c, String s, float sp, int color, boolean bold) {
    TextView t = new TextView(c);
    t.setText(s);
    t.setTextSize(sp);
    t.setTextColor(color);
    t.setTypeface(bold ? amiriBold : amiri);
    t.setTextDirection(View.TEXT_DIRECTION_RTL);
    t.setGravity(Gravity.START | Gravity.CENTER_VERTICAL);
    t.setIncludeFontPadding(true);
    return t;
  }

  static GradientDrawable rect(int fill, float radiusDp, int strokeColor, int strokeDp) {
    GradientDrawable g = new GradientDrawable();
    g.setColor(fill);
    g.setCornerRadius(dp(radiusDp));
    if (strokeDp > 0) g.setStroke(dp(strokeDp), strokeColor);
    return g;
  }

  static TextView button(Context c, String s, int fill, int fg) {
    TextView t = tv(c, s, 17, fg, true);
    t.setGravity(Gravity.CENTER);
    t.setBackground(rect(fill, 14, 0, 0));
    t.setPadding(dp(20), dp(12), dp(20), dp(12));
    t.setClickable(true);
    t.setMinHeight(dp(48));
    return press(t);
  }

  /** Vector icon tinted with a colour. */
  static android.widget.ImageView icon(Context c, int res, int sizeDp, int color) {
    android.widget.ImageView v = new android.widget.ImageView(c);
    v.setImageResource(res);
    v.setColorFilter(color);
    v.setScaleType(android.widget.ImageView.ScaleType.FIT_CENTER);
    v.setLayoutParams(new android.view.ViewGroup.LayoutParams(dp(sizeDp), dp(sizeDp)));
    return v;
  }

  /** Light press feedback: slight scale down while touched. Does not consume the touch. */
  static <T extends View> T press(T v) {
    v.setOnTouchListener((x, e) -> {
      int a = e.getActionMasked();
      if (a == android.view.MotionEvent.ACTION_DOWN) x.animate().scaleX(0.96f).scaleY(0.96f).setDuration(90).start();
      else if (a == android.view.MotionEvent.ACTION_UP || a == android.view.MotionEvent.ACTION_CANCEL) x.animate().scaleX(1f).scaleY(1f).setDuration(120).start();
      return false;
    });
    return v;
  }

  /** Round icon button, 48dp touch target. */
  static android.widget.FrameLayout roundButton(Context c, int res, int iconColor, int fill, int sizeDp) {
    android.widget.FrameLayout f = new android.widget.FrameLayout(c);
    f.setBackground(rect(fill, sizeDp / 2f, 0, 0));
    android.widget.ImageView i = icon(c, res, 24, iconColor);
    android.widget.FrameLayout.LayoutParams lp = new android.widget.FrameLayout.LayoutParams(dp(24), dp(24), Gravity.CENTER);
    f.addView(i, lp);
    f.setClickable(true);
    f.setLayoutParams(new android.view.ViewGroup.LayoutParams(dp(sizeDp), dp(sizeDp)));
    return press(f);
  }

  static void elevate(View v, float dp) {
    v.setElevation(dp(dp));
  }
}
