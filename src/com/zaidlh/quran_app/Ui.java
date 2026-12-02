package com.zaidlh.quran_app;

import android.content.Context;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.view.Gravity;
import android.view.View;
import android.widget.TextView;

final class Ui {
  static final int WHITE = 0xFFFFFFFF, DEEP = 0xFF0B4D3B, CHIP = 0xFFDDF3EC, GOLD = 0xFFF2C14E;
  static boolean dark = false;
  static Typeface amiri, amiriBold;
  static float density = 1f;

  static int bg() { return dark ? 0xFF0D1A17 : 0xFFF6F9F8; }
  static int card() { return dark ? 0xFF15251F : WHITE; }
  static int text() { return dark ? 0xFFEAF5F0 : DEEP; }
  static int sub() { return withAlpha(text(), dark ? 0.70f : 0.76f); }
  static int border() { return dark ? withAlpha(0xFF3FBF8F, 0.25f) : 0xFFE3EFEA; }
  static int primary() { return dark ? 0xFF135C48 : 0xFF0E6B55; }
  static int playerBg() { return dark ? 0xFF0F4A3B : 0xFF0E6B55; }
  static int soft() { return withAlpha(WHITE, dark ? 0.25f : 0.16f); }
  static int btnSoft() { return dark ? withAlpha(0xFF3FBF8F, 0.20f) : withAlpha(WHITE, 0.16f); }
  static int accent() { return dark ? 0xFF3FBF8F : 0xFF0F8A62; }
  static int onAccent() { return dark ? 0xFF0D1A17 : WHITE; }
  static int mint() { return dark ? 0xFF1F3A31 : CHIP; }
  static int mintStrong() { return dark ? 0xFF2B5A49 : 0xFFBFE8D9; }

  /** Header / hero gradient: primary green, slightly lighter at the end. */
  static GradientDrawable headerBg(float radiusDp) {
    GradientDrawable g = new GradientDrawable(GradientDrawable.Orientation.LEFT_RIGHT,
        new int[] {primary(), dark ? 0xFF187058 : 0xFF14866A});
    g.setCornerRadius(dp(radiusDp));
    return g;
  }

  /** Header background: gradient, plus a thin light-green bottom line in dark mode. */
  static android.graphics.drawable.Drawable headerBar() {
    GradientDrawable g = headerBg(0);
    if (!dark) return g;
    GradientDrawable line = new GradientDrawable();
    line.setColor(withAlpha(0xFF3FBF8F, 0.20f));
    android.graphics.drawable.LayerDrawable l = new android.graphics.drawable.LayerDrawable(new android.graphics.drawable.Drawable[] {g, line});
    l.setLayerGravity(1, Gravity.BOTTOM);
    l.setLayerHeight(1, dp(1));
    return l;
  }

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

  static Typeface body = Typeface.DEFAULT;
  static final float[] FONT_SP = {22f, 26f, 30f};

  /** Title colour on cards: primary green in light mode, light green in dark mode. */
  static int title() { return dark ? accent() : 0xFF0E6B55; }

  /** Body text in the plain system font (UI labels). */
  static TextView bodyTv(Context c, String s, float sp, int color, boolean bold) {
    TextView t = new TextView(c);
    t.setText(s);
    t.setTextSize(sp);
    t.setTextColor(color);
    t.setTypeface(bold ? Typeface.DEFAULT_BOLD : Typeface.DEFAULT);
    t.setTextDirection(View.TEXT_DIRECTION_RTL);
    t.setGravity(Gravity.START | Gravity.CENTER_VERTICAL);
    return t;
  }

  /** Text with a fixed line height in px, the same for every line of every text. */
  static android.text.SpannableString fixedLine(String text, final int lhPx) {
    android.text.SpannableString sp = new android.text.SpannableString(text);
    sp.setSpan(new android.text.style.LineHeightSpan() {
      public void chooseHeight(CharSequence t, int st, int en, int sv, int lv, android.graphics.Paint.FontMetricsInt fm) {
        int extra = lhPx - (fm.descent - fm.ascent);
        fm.ascent -= extra / 2;
        fm.descent += extra - extra / 2;
        fm.top = fm.ascent;
        fm.bottom = fm.descent;
      }
    }, 0, sp.length(), android.text.Spanned.SPAN_INCLUSIVE_INCLUSIVE);
    return sp;
  }
}
