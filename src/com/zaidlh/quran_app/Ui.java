package com.zaidlh.quran_app;

import android.content.Context;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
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
  /** Tafsir text sizes (sp) for the same 3 font levels. */
  static final float[] TAFSIR_SP = {15f, 17f, 20f};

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

  /** Faint mosque skyline + crescent behind a screen: base color plus vector art (no bitmaps, no extra layout). */
  static android.graphics.drawable.Drawable artBg(Context c, int base, boolean skyline, boolean moon, float alpha) {
    java.util.ArrayList<android.graphics.drawable.Drawable> ds = new java.util.ArrayList<>();
    ds.add(new android.graphics.drawable.ColorDrawable(base));
    int tint = dark ? GOLD : 0xFF1F6B52;
    int a = Math.round(255 * alpha);
    int[] gr = new int[2]; int k = 0;
    if (skyline) { android.graphics.drawable.Drawable d = c.getDrawable(R.drawable.art_skyline).mutate(); d.setTint(tint); d.setAlpha(a); ds.add(d); gr[k++] = Gravity.BOTTOM | Gravity.FILL_HORIZONTAL; }
    if (moon) { android.graphics.drawable.Drawable d = c.getDrawable(R.drawable.art_moon).mutate(); d.setTint(tint); d.setAlpha(a); ds.add(d); gr[k++] = Gravity.TOP | Gravity.END; }
    android.graphics.drawable.LayerDrawable ld = new android.graphics.drawable.LayerDrawable(ds.toArray(new android.graphics.drawable.Drawable[0]));
    for (int i = 0; i < k; i++) { ld.setLayerGravity(i + 1, gr[i]); ld.setLayerInset(i + 1, 0, i == 1 || (!skyline) ? dp(48) : 0, dp(24), 0); }
    return ld;
  }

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
    TextView t = new DTextView(c);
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
    TextView t = new DTextView(c);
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

  /** Press feedback: scale 0.97 and 8% dim while touched. Does not consume the touch. */
  static <T extends View> T press(T v) {
    final float[] base = {1f};
    v.setOnTouchListener((x, e) -> {
      int a = e.getActionMasked();
      if (a == android.view.MotionEvent.ACTION_DOWN) { base[0] = x.getAlpha(); x.animate().scaleX(0.97f).scaleY(0.97f).alpha(base[0] * 0.92f).setDuration(90).start(); }
      else if (a == android.view.MotionEvent.ACTION_UP || a == android.view.MotionEvent.ACTION_CANCEL) x.animate().scaleX(1f).scaleY(1f).alpha(base[0]).setDuration(100).start();
      return false;
    });
    return v;
  }

  /** Hide the scroll bars of a scrolling view. */
  static <T extends View> T quiet(T v) {
    v.setVerticalScrollBarEnabled(false);
    v.setHorizontalScrollBarEnabled(false);
    v.setOverScrollMode(View.OVER_SCROLL_NEVER);
    return v;
  }

  /** Weight 600 sans. */
  static Typeface w600() {
    if (android.os.Build.VERSION.SDK_INT >= 28) return Typeface.create(Typeface.DEFAULT, 600, false);
    return Typeface.create("sans-serif-medium", Typeface.NORMAL);
  }

  /** Meccan / Medinan badge: 12sp, weight 600, gold 18% fill. Lighter gold text in dark mode. */
  static TextView badge(Context c, String s) {
    TextView t = pill(c, s, dark ? 0xFFF2D570 : 0xFF6E5500, withAlpha(GOLD, 0.18f));
    t.setTypeface(w600());
    return t;
  }

  /** Scroll view with a height cap. */
  static class MaxHScroll extends android.widget.ScrollView {
    int maxPx = Integer.MAX_VALUE;
    MaxHScroll(Context c) { super(c); quiet(this); }
    @Override protected void onMeasure(int w, int h) {
      int cap = View.MeasureSpec.makeMeasureSpec(Math.max(0, maxPx), View.MeasureSpec.AT_MOST);
      int mode = View.MeasureSpec.getMode(h);
      if (mode == View.MeasureSpec.UNSPECIFIED || View.MeasureSpec.getSize(h) > maxPx) super.onMeasure(w, cap);
      else super.onMeasure(w, h);
    }
  }

  /** Small rounded dialog with a title and a list of actions. */
  /** Wraps a content view in a branded dialog: transparent window, centered, fixed width. */
  static android.app.Dialog dlg(android.app.Activity a, View box, int wDp) {
    final android.app.Dialog d = new android.app.Dialog(a);
    d.requestWindowFeature(android.view.Window.FEATURE_NO_TITLE);
    box.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
    box.setMinimumWidth(dp(wDp));
    d.setContentView(box);
    if (d.getWindow() != null) {
      d.getWindow().setBackgroundDrawable(new android.graphics.drawable.ColorDrawable(Color.TRANSPARENT));
      d.getWindow().setLayout(dp(wDp), ViewGroup.LayoutParams.WRAP_CONTENT);
    }
    return d;
  }

  /** The dialog card itself: dark green, gold-flecked border, 24dp corners. */
  static LinearLayout dlgCard(android.app.Activity a) {
    LinearLayout box = new LinearLayout(a);
    box.setOrientation(LinearLayout.VERTICAL);
    box.setBackground(rect(card(), 24, withAlpha(GOLD_LINE, 0.30f), 1));
    box.setPadding(dp(20), dp(18), dp(20), dp(16));
    return box;
  }

  /** Gold-ringed emblem shown at the top of branded dialogs. */
  static FrameLayout emblem(android.content.Context c, int iconRes) {
    FrameLayout f = new FrameLayout(c);
    f.setBackground(oval(withAlpha(GOLD, 0.14f), withAlpha(GOLD_LINE, 0.8f), 1.2f));
    f.addView(icon(c, iconRes, 26, GOLD), new FrameLayout.LayoutParams(dp(26), dp(26), Gravity.CENTER));
    return f;
  }

  /** Thin gold ornament divider: line, diamond, line. */
  static View ornament(android.content.Context c) {
    LinearLayout o = new LinearLayout(c);
    o.setGravity(Gravity.CENTER);
    View l1 = new View(c); l1.setBackgroundColor(withAlpha(GOLD_LINE, 0.45f));
    View l2 = new View(c); l2.setBackgroundColor(withAlpha(GOLD_LINE, 0.45f));
    View dia = new View(c);
    dia.setBackground(rect(GOLD, 2, 0, 0));
    dia.setRotation(45f);
    o.addView(l1, new LinearLayout.LayoutParams(dp(40), dp(1)));
    LinearLayout.LayoutParams dl = new LinearLayout.LayoutParams(dp(7), dp(7));
    dl.setMargins(dp(8), 0, dp(8), 0);
    o.addView(dia, dl);
    o.addView(l2, new LinearLayout.LayoutParams(dp(40), dp(1)));
    return o;
  }

  /** Is there a working internet connection right now? */
  static boolean online(android.content.Context c) {
    try {
      android.net.ConnectivityManager cm = (android.net.ConnectivityManager) c.getSystemService(android.content.Context.CONNECTIVITY_SERVICE);
      android.net.NetworkInfo ni = cm.getActiveNetworkInfo();
      return ni != null && ni.isConnected();
    } catch (Exception e) { return true; }
  }

  /** Branded "no internet" dialog: reading works offline, streaming and downloads do not. */
  static void noInternet(final android.app.Activity a) {
    LinearLayout box = dlgCard(a);
    box.setGravity(Gravity.CENTER_HORIZONTAL);
    box.addView(emblem(a, R.drawable.ic_error), new LinearLayout.LayoutParams(dp(64), dp(64)));
    TextView t = tv(a, "لا يوجد اتصال بالإنترنت", 20, text(), true);
    t.setGravity(Gravity.CENTER);
    t.setPadding(0, dp(12), 0, dp(4));
    box.addView(t);
    box.addView(ornament(a), new LinearLayout.LayoutParams(-2, -2));
    TextView m = ui(a, "القراءة والتفسير يعملان بلا إنترنت، أما الاستماع وتحميل السور فيحتاجان إلى اتصال.", 14, sub(), false);
    m.setGravity(Gravity.CENTER);
    m.setLineSpacing(0, 1.3f);
    m.setPadding(0, dp(10), 0, 0);
    box.addView(m);
    TextView ok = button(a, "حسناً", PRIMARY, ON_PRIMARY);
    LinearLayout.LayoutParams bl = new LinearLayout.LayoutParams(-1, dp(48));
    bl.topMargin = dp(16);
    box.addView(ok, bl);
    final android.app.Dialog d = dlg(a, box, 300);
    ok.setOnClickListener(x -> d.dismiss());
    d.show();
  }

  /** Branded download dialog: progress with percent and label, completion, failure with retry, cancel. */
  static final class Prog {
    android.app.Dialog d;
    FrameLayout emb;
    TextView title, pct, label;
    ProgressBar pb;
    LinearLayout btns;
    TextView okB, retryB, cancelB, stop;

    void state(String lab) { label.setText(lab); }
    void progress(int p, String lab) {
      pb.setVisibility(View.VISIBLE);
      pb.setProgress(p);
      pct.setVisibility(View.VISIBLE);
      pct.setText(Arabic.toAr(p) + "٪");
      label.setText(lab);
    }
    /** Success state: gold check, message, single done button. */
    void done(String msg) {
      emb.removeAllViews();
      emb.addView(icon(d.getContext(), R.drawable.ic_check, 30, GOLD), new FrameLayout.LayoutParams(dp(30), dp(30), Gravity.CENTER));
      pb.setVisibility(View.GONE);
      pct.setVisibility(View.GONE);
      label.setText(msg);
      btns.setVisibility(View.VISIBLE);
      retryB.setVisibility(View.GONE);
      cancelB.setVisibility(View.GONE);
      okB.setVisibility(View.VISIBLE);
      if (stop != null) stop.setVisibility(View.GONE);
    }
    /** Failure state: error emblem, message, retry + cancel. */
    void error(String msg, final Runnable retry) {
      emb.removeAllViews();
      emb.addView(icon(d.getContext(), R.drawable.ic_error, 30, GOLD), new FrameLayout.LayoutParams(dp(30), dp(30), Gravity.CENTER));
      pb.setVisibility(View.GONE);
      pct.setVisibility(View.GONE);
      label.setText(msg);
      btns.setVisibility(View.VISIBLE);
      okB.setVisibility(View.GONE);
      retryB.setVisibility(View.VISIBLE);
      cancelB.setVisibility(View.VISIBLE);
      if (stop != null) stop.setVisibility(View.GONE);
      if (retry != null) retryB.setOnClickListener(x -> { btns.setVisibility(View.GONE); pb.setVisibility(View.VISIBLE); if (stop != null) stop.setVisibility(View.VISIBLE); label.setText("…"); retry.run(); });
    }
    void close() { try { d.dismiss(); } catch (Exception ignored) { } }
  }

  static Prog downloadDialog(final android.app.Activity a, String ttl, final Runnable onCancel) {
    final Prog p = new Prog();
    LinearLayout box = dlgCard(a);
    box.setGravity(Gravity.CENTER_HORIZONTAL);
    p.emb = emblem(a, R.drawable.ic_download);
    box.addView(p.emb, new LinearLayout.LayoutParams(dp(64), dp(64)));
    p.title = tv(a, ttl, 19, text(), true);
    p.title.setGravity(Gravity.CENTER);
    p.title.setPadding(0, dp(12), 0, dp(4));
    box.addView(p.title);
    box.addView(ornament(a));
    p.pct = tv(a, "٠٪", 22, GOLD, true);
    p.pct.setGravity(Gravity.CENTER);
    p.pct.setPadding(0, dp(10), 0, dp(2));
    box.addView(p.pct);
    p.pb = new ProgressBar(a, null, android.R.attr.progressBarStyleHorizontal);
    p.pb.setMax(100);
    p.pb.setProgressTintList(android.content.res.ColorStateList.valueOf(GOLD));
    p.pb.setProgressBackgroundTintList(android.content.res.ColorStateList.valueOf(withAlpha(PRIMARY, 0.25f)));
    LinearLayout.LayoutParams pl = new LinearLayout.LayoutParams(-1, dp(8));
    pl.topMargin = dp(8);
    box.addView(p.pb, pl);
    p.label = ui(a, "", 13, sub(), false);
    p.label.setGravity(Gravity.CENTER);
    p.label.setPadding(0, dp(10), 0, 0);
    box.addView(p.label);
    // cancel while downloading; retry/cancel/done states swap these
    p.btns = new LinearLayout(a);
    p.okB = button(a, "تم", PRIMARY, ON_PRIMARY);
    p.retryB = button(a, "إعادة المحاولة", PRIMARY, ON_PRIMARY);
    p.cancelB = button(a, "إلغاء", chip(), text());
    LinearLayout.LayoutParams bl = new LinearLayout.LayoutParams(0, dp(46), 1f);
    bl.setMargins(dp(4), dp(14), dp(4), 0);
    p.btns.addView(p.okB, bl);
    p.btns.addView(p.retryB, bl);
    p.btns.addView(p.cancelB, bl);
    p.okB.setVisibility(View.GONE);
    p.retryB.setVisibility(View.GONE);
    p.btns.setVisibility(View.GONE);
    box.addView(p.btns);
    p.d = dlg(a, box, 300);
    p.okB.setOnClickListener(x -> p.d.dismiss());
    p.cancelB.setOnClickListener(x -> { p.d.dismiss(); if (onCancel != null) onCancel.run(); });
    // a visible cancel row while the download runs
    p.stop = ui(a, "إلغاء التحميل", 14, goldText(), true);
    p.stop.setGravity(Gravity.CENTER);
    p.stop.setPadding(0, dp(12), 0, 0);
    p.stop.setClickable(true);
    press(p.stop);
    p.stop.setOnClickListener(x -> { p.d.dismiss(); if (onCancel != null) onCancel.run(); });
    box.addView(p.stop);
    p.d.show();
    return p;
  }

  static void menu(final android.app.Activity a, String title, String[] items, final Runnable[] acts) {
    menu(a, title, null, items, acts);
  }

  /** Branded action list: gold ornament under the title, optional gold-tinted icon per row. */
  static void menu(final android.app.Activity a, String title, int[] icons, String[] items, final Runnable[] acts) {
    LinearLayout box = new LinearLayout(a);
    box.setOrientation(LinearLayout.VERTICAL);
    box.setBackground(rect(card(), 24, withAlpha(GOLD_LINE, 0.30f), 1));
    box.setPadding(dp(10), dp(14), dp(10), dp(10));
    if (title != null) {
      TextView t = tv(a, title, 20, text(), true);
      t.setGravity(Gravity.CENTER);
      t.setPadding(dp(14), 0, dp(14), dp(4));
      box.addView(t);
      box.addView(ornament(a), new LinearLayout.LayoutParams(-2, -2, Gravity.CENTER_HORIZONTAL));
      View gap = new View(a);
      box.addView(gap, new LinearLayout.LayoutParams(1, dp(8)));
    }
    for (int i = 0; i < items.length; i++) {
      final int k = i;
      LinearLayout r = new LinearLayout(a);
      r.setGravity(Gravity.CENTER_VERTICAL);
      if (icons != null && icons.length > k && icons[k] != 0) {
        FrameLayout ic = new FrameLayout(a);
        ic.setBackground(oval(withAlpha(PRIMARY, 0.15f), 0, 0));
        ic.addView(icon(a, icons[k], 20, goldText()), new FrameLayout.LayoutParams(dp(20), dp(20), Gravity.CENTER));
        LinearLayout.LayoutParams il = new LinearLayout.LayoutParams(dp(38), dp(38));
        il.setMarginEnd(dp(12));
        r.addView(ic, il);
      }
      r.addView(ui(a, items[k], 16, text(), false));
      r.setPadding(dp(10), 0, dp(10), 0);
      r.setClickable(true);
      press(r);
      box.addView(r, new LinearLayout.LayoutParams(-1, dp(52)));
    }
    final android.app.Dialog d = dlg(a, box, 300);
    for (int i = 0; i < items.length; i++) {
      View r = box.getChildAt(box.getChildCount() - items.length + i);
      final int k = i;
      r.setOnClickListener(x -> { d.dismiss(); acts[k].run(); });
    }
    d.show();
  }

  interface IntCb { void on(int v); }

  /** Dialog with a number field. */
  static void numberDialog(final android.app.Activity a, String title, String hint, final int max, String okLabel, final IntCb cb) {
    final android.app.Dialog d = new android.app.Dialog(a);
    d.requestWindowFeature(android.view.Window.FEATURE_NO_TITLE);
    LinearLayout box = new LinearLayout(a);
    box.setOrientation(LinearLayout.VERTICAL);
    box.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
    box.setBackground(rect(card(), 20, cardBorder(), 1));
    box.setPadding(dp(18), dp(18), dp(18), dp(14));
    box.addView(tv(a, title, 20, text(), true));
    final android.widget.EditText e = new android.widget.EditText(a);
    e.setInputType(android.text.InputType.TYPE_CLASS_NUMBER);
    e.setHint(hint);
    e.setHintTextColor(sub());
    e.setTextColor(text());
    e.setTextSize(20);
    e.setSingleLine();
    e.setGravity(Gravity.CENTER);
    e.setBackground(rect(withAlpha(PRIMARY, 0.12f), 14, cardBorder(), 1));
    e.setPadding(dp(14), dp(10), dp(14), dp(10));
    LinearLayout.LayoutParams el = new LinearLayout.LayoutParams(-1, dp(52));
    el.topMargin = dp(12);
    box.addView(e, el);
    LinearLayout row = new LinearLayout(a);
    TextView ok = button(a, okLabel, PRIMARY, ON_PRIMARY);
    TextView no = button(a, "إلغاء", chip(), text());
    LinearLayout.LayoutParams bl = new LinearLayout.LayoutParams(0, dp(48), 1f);
    bl.setMargins(dp(4), dp(14), dp(4), 0);
    row.addView(ok, bl);
    row.addView(no, bl);
    box.addView(row);
    ok.setOnClickListener(x -> {
      try {
        String sx = e.getText().toString().trim();
        int v = Integer.parseInt(sx);
        if (v < 1 || v > max) { android.widget.Toast.makeText(a, Arabic.d("أدخل رقماً من ١ إلى " + Arabic.toAr(max)), android.widget.Toast.LENGTH_SHORT).show(); return; }
        d.dismiss();
        cb.on(v);
      } catch (Exception ex) { android.widget.Toast.makeText(a, "أدخل رقماً صحيحاً", android.widget.Toast.LENGTH_SHORT).show(); }
    });
    no.setOnClickListener(x -> d.dismiss());
    d.setContentView(box);
    if (d.getWindow() != null) {
      d.getWindow().setBackgroundDrawable(new android.graphics.drawable.ColorDrawable(Color.TRANSPARENT));
      d.getWindow().setLayout(dp(300), ViewGroup.LayoutParams.WRAP_CONTENT);
      d.getWindow().setSoftInputMode(android.view.WindowManager.LayoutParams.SOFT_INPUT_STATE_VISIBLE);
    }
    d.show();
  }

  /** Confirm dialog: message, OK and cancel. */
  static void confirm(final android.app.Activity a, String title, String msg, String okLabel, final Runnable ok) {
    confirm(a, 0, title, msg, okLabel, "إلغاء", ok);
  }

  /** Branded confirm: optional gold emblem, ornament divider, OK and cancel. */
  static void confirm(final android.app.Activity a, int iconRes, final String title, String msg, String okLabel, String cancelLabel, final Runnable ok) {
    confirm(a, iconRes, title, msg, okLabel, cancelLabel, ok, null);
  }

  static void confirm(final android.app.Activity a, int iconRes, final String title, String msg, String okLabel, String cancelLabel, final Runnable ok, final Runnable onCancel) {
    LinearLayout box = dlgCard(a);
    box.setGravity(Gravity.CENTER_HORIZONTAL);
    if (iconRes != 0) box.addView(emblem(a, iconRes), new LinearLayout.LayoutParams(dp(60), dp(60)));
    TextView t = tv(a, title, 20, text(), true);
    t.setGravity(Gravity.CENTER);
    t.setPadding(0, iconRes != 0 ? dp(10) : 0, 0, dp(4));
    box.addView(t);
    box.addView(ornament(a));
    TextView m = ui(a, msg, 15, sub(), false);
    m.setGravity(Gravity.CENTER);
    m.setLineSpacing(0, 1.3f);
    m.setPadding(0, dp(10), 0, 0);
    box.addView(m);
    LinearLayout row = new LinearLayout(a);
    TextView y = button(a, okLabel, PRIMARY, ON_PRIMARY);
    TextView no = button(a, cancelLabel, chip(), text());
    LinearLayout.LayoutParams bl = new LinearLayout.LayoutParams(0, dp(48), 1f);
    bl.setMargins(dp(4), dp(16), dp(4), 0);
    row.addView(y, bl);
    row.addView(no, bl);
    box.addView(row);
    final android.app.Dialog d = dlg(a, box, 300);
    final boolean[] done = {false};
    y.setOnClickListener(x -> { done[0] = true; d.dismiss(); ok.run(); });
    no.setOnClickListener(x -> d.dismiss());
    d.setOnDismissListener(x -> { if (!done[0] && onCancel != null) onCancel.run(); });
    d.show();
  }

  /** Radio circle (empty ring). */
  static View radio(Context c) {
    View v = new View(c);
    v.setBackground(oval(Color.TRANSPARENT, sub(), 2f));
    v.setLayoutParams(new LinearLayout.LayoutParams(dp(22), dp(22)));
    return v;
  }

  static void toast(Context c, String s) { android.widget.Toast.makeText(c, Arabic.d(s), android.widget.Toast.LENGTH_SHORT).show(); }

  /** Round icon button. */
  static android.widget.FrameLayout roundButton(Context c, int res, int iconColor, int fill, int sizeDp) {
    return roundButton(c, res, iconColor, fill, sizeDp, sizeDp >= 56 ? 32 : 24);
  }

  /** Round icon button with an explicit icon size. */
  static android.widget.FrameLayout roundButton(Context c, int res, int iconColor, int fill, int sizeDp, int iconDp) {
    android.widget.FrameLayout f = new android.widget.FrameLayout(c);
    f.setBackground(oval(fill, 0, 0));
    android.widget.ImageView i = icon(c, res, iconDp, iconColor);
    int ic = iconDp;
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
  static View progressBar(Context c, final float[] frac, final int fill, final int trackColor) { return progressBar(c, frac, fill, trackColor, false); }

  /** With animate = true the fill grows from 0 over 400ms when the bar is first shown. */
  static View progressBar(Context c, final float[] frac, final int fill, final int trackColor, final boolean animate) {
    return new View(c) {
      final android.graphics.Paint p = new android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG);
      float k = animate ? 0f : 1f;
      @Override protected void onAttachedToWindow() {
        super.onAttachedToWindow();
        if (animate && k < 1f) {
          android.animation.ValueAnimator va = android.animation.ValueAnimator.ofFloat(0f, 1f);
          va.setDuration(400);
          va.setInterpolator(new android.view.animation.DecelerateInterpolator());
          va.addUpdateListener(x -> { k = (Float) x.getAnimatedValue(); invalidate(); });
          va.start();
        }
      }
      @Override protected void onDraw(android.graphics.Canvas cv) {
        float h = getHeight(), w = getWidth();
        p.setColor(trackColor);
        cv.drawRoundRect(0, 0, w, h, h / 2, h / 2, p);
        p.setColor(fill);
        float f = Math.max(0f, Math.min(1f, frac[0])) * k;
        if (f > 0.001f) cv.drawRoundRect(w - Math.max(h, w * f), 0, w, h, h / 2, h / 2, p);
      }
    };
  }
}
