package com.zaidlh.quran_app;

import android.content.Context;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.view.Gravity;
import android.view.View;
import android.widget.TextView;

/** Design system: emerald / gold / mint, dark first (see docs/DESIGN.md). */
final class Ui {
  static final int WHITE = 0xFFFFFFFF;
  static final int PRIMARY = 0xFFA0D1BB, ON_PRIMARY = 0xFF033828;
  static final int GOLD = 0xFFE9C349, ON_GOLD = 0xFF3C2F00, GOLD_LINE = 0xFFD4AF37;
  static final int MINT = 0xFF74DB9D;
  static final int EMERALD = 0xFF114232;
  static boolean dark = true;
  static Typeface amiri, amiriBold;
  static float density = 1f;
  /** Font sizes (sp) for the 3 font levels of the ayah text. */
  static final float[] FONT_SP = {22f, 25f, 28f};

  // ---- surfaces ----
  static int bg() { return dark ? 0xFF051711 : 0xFFF7FAF7; }
  static int card() { return dark ? 0xFF0E2922 : 0xFFF7FAF7; }
  static int cardBorder() { return dark ? withAlpha(GOLD_LINE, 0.12f) : 0xFFE2EBE5; }
  /** Header, player and nav bar: emerald at 94% opacity. */
  static int bar() { return withAlpha(EMERALD, 0.94f); }
  static int barSolid() { return EMERALD; }
  static int onBar() { return 0xFFF4FBF7; }
  static int onBarSub() { return 0xFFC0C8C3; }
  static int chip() { return dark ? withAlpha(EMERALD, 0.70f) : 0xFFDDEBE3; }
  static int medallion() { return dark ? EMERALD : 0xFFDDEBE3; }
  static int activeBg() { return dark ? 0xFF13382D : 0xFFE4F1EA; }
  /** Brand background of the splash and update screens. */
  static int brandBg() { return dark ? 0xFF051711 : EMERALD; }

  // ---- text ----
  static int text() { return dark ? 0xFFD2E7DD : 0xFF1A2E26; }
  static int sub() { return dark ? 0xFFC0C8C3 : 0xFF44584F; }
  static int ayahText() { return dark ? 0xFFF4FBF7 : 0xFF1A2E26; }
  /** Gold text on surfaces: the bright gold on dark, a deeper gold on light. */
  static int goldText() { return dark ? GOLD : 0xFF6E5500; }
  static int accent() { return dark ? PRIMARY : 0xFF1F6B52; }
  static int progress() { return dark ? MINT : 0xFF1F7A4A; }
  static int track() { return dark ? withAlpha(PRIMARY, 0.18f) : 0xFFD4E2DA; }

  static int withAlpha(int c, float a) { return (c & 0x00FFFFFF) | ((int) (a * 255) << 24); }
  static int dp(float v) { return Math.round(v * density); }

  // ---- text views ----
  /** Amiri: ayahs and large titles. */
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

  /** Plain system sans for labels, numbers and body text. */
  static TextView ui(Context c, String s, float sp, int color, boolean bold) {
    TextView t = new TextView(c);
    t.setText(s);
    t.setTextSize(Math.max(12f, sp));
    t.setTextColor(color);
    t.setTypeface(bold ? Typeface.DEFAULT_BOLD : Typeface.DEFAULT);
    t.setTextDirection(View.TEXT_DIRECTION_RTL);
    t.setGravity(Gravity.START | Gravity.CENTER_VERTICAL);
    return t;
  }

  static GradientDrawable rect(int fill, float radiusDp, int strokeColor, float strokeDp) {
    GradientDrawable g = new GradientDrawable();
    g.setColor(fill);
    g.setCornerRadius(dp(radiusDp));
    if (strokeDp > 0) g.setStroke(Math.max(1, dp(strokeDp)), strokeColor);
    return g;
  }

  static GradientDrawable oval(int fill, int strokeColor, float strokeDp) {
    GradientDrawable g = new GradientDrawable();
    g.setShape(GradientDrawable.OVAL);
    g.setColor(fill);
    if (strokeDp > 0) g.setStroke(Math.max(1, dp(strokeDp)), strokeColor);
    return g;
  }

  /** Card surface: 16dp radius, 1dp gold-tinted (dark) or neutral (light) border. */
  static GradientDrawable cardBg() { return rect(card(), 16, cardBorder(), 1); }

  /** Emerald hero card (continue reading, daily wird) with a soft gradient. */
  static GradientDrawable heroBg() {
    GradientDrawable g = new GradientDrawable(GradientDrawable.Orientation.TL_BR,
        new int[] {EMERALD, dark ? 0xFF0E2922 : 0xFF1B5A44});
    g.setCornerRadius(dp(16));
    g.setStroke(dp(1), withAlpha(GOLD_LINE, dark ? 0.18f : 0.30f));
    return g;
  }

  /** Primary button: mint-green fill, dark green text. */
  static TextView button(Context c, String s, int fill, int fg) {
    TextView t = ui(c, s, 16, fg, true);
    t.setGravity(Gravity.CENTER);
    t.setBackground(rect(fill, 24, 0, 0));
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

  /** Press feedback: scale 0.97 while touched. Does not consume the touch. */
  static <T extends View> T press(T v) {
    v.setOnTouchListener((x, e) -> {
      int a = e.getActionMasked();
      if (a == android.view.MotionEvent.ACTION_DOWN) x.animate().scaleX(0.97f).scaleY(0.97f).setDuration(90).start();
      else if (a == android.view.MotionEvent.ACTION_UP || a == android.view.MotionEvent.ACTION_CANCEL) x.animate().scaleX(1f).scaleY(1f).setDuration(120).start();
      return false;
    });
    return v;
  }

  /** Round icon button. */
  static android.widget.FrameLayout roundButton(Context c, int res, int iconColor, int fill, int sizeDp) {
    android.widget.FrameLayout f = new android.widget.FrameLayout(c);
    f.setBackground(oval(fill, 0, 0));
    android.widget.ImageView i = icon(c, res, sizeDp >= 56 ? 32 : 24, iconColor);
    int ic = sizeDp >= 56 ? 32 : 24;
    android.widget.FrameLayout.LayoutParams lp = new android.widget.FrameLayout.LayoutParams(dp(ic), dp(ic), Gravity.CENTER);
    f.addView(i, lp);
    f.setClickable(true);
    f.setLayoutParams(new android.view.ViewGroup.LayoutParams(dp(sizeDp), dp(sizeDp)));
    return press(f);
  }

  /** Round button on the emerald bar. */
  static android.widget.FrameLayout barButton(Context c, int res, int sizeDp) {
    return roundButton(c, res, onBar(), withAlpha(WHITE, 0.14f), sizeDp);
  }

  static void elevate(View v, float dp) { v.setElevation(dp(dp)); }

  /** Pill badge (Meccan / Medinan, status). */
  static TextView pill(Context c, String s, int fg, int fill) {
    TextView t = ui(c, s, 12, fg, true);
    t.setGravity(Gravity.CENTER);
    t.setBackground(rect(fill, 20, 0, 0));
    t.setPadding(dp(10), dp(3), dp(10), dp(3));
    t.setIncludeFontPadding(false);
    return t;
  }

  /** Text with a fixed line height in px, the same for every line. */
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

  static int lineHeight(Context c, float sp, float factor) {
    return Math.round(sp * factor * c.getResources().getDisplayMetrics().scaledDensity);
  }

  /** Thin progress bar (RTL: fills from the right). */
  static View progressBar(Context c, final float[] frac, final int fill, final int trackColor) {
    return new View(c) {
      final android.graphics.Paint p = new android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG);
      @Override protected void onDraw(android.graphics.Canvas cv) {
        float h = getHeight(), w = getWidth();
        p.setColor(trackColor);
        cv.drawRoundRect(0, 0, w, h, h / 2, h / 2, p);
        p.setColor(fill);
        float f = Math.max(0f, Math.min(1f, frac[0]));
        if (f > 0f) cv.drawRoundRect(w - Math.max(h, w * f), 0, w, h, h / 2, h / 2, p);
      }
    };
  }
}
