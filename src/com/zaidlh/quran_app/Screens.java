package com.zaidlh.quran_app;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.RectF;
import android.os.Vibrator;
import android.view.Gravity;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.HorizontalScrollView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.SeekBar;
import android.widget.Switch;
import android.widget.TextView;
import java.io.InputStream;
import org.json.JSONArray;
import org.json.JSONObject;

/** Settings and Adhkar tabs. */
final class Screens {
  private Screens() { }

  static LinearLayout page(MainActivity a) {
    LinearLayout c = new LinearLayout(a);
    c.setOrientation(LinearLayout.VERTICAL);
    c.setPadding(Ui.dp(16), Ui.dp(16), Ui.dp(16), Ui.dp(24));
    return c;
  }

  static ScrollView scroll(MainActivity a, View content) {
    ScrollView sv = new ScrollView(a);
    sv.setBackgroundColor(Ui.bg());
    sv.setFillViewport(true);
    sv.addView(content);
    return sv;
  }

  static void shellAdd(MainActivity a, View v) {
    a.shellContent.addView(v, new LinearLayout.LayoutParams(-1, 0, 1f));
  }

  static LinearLayout card(MainActivity a, String title) {
    LinearLayout c = new LinearLayout(a);
    c.setOrientation(LinearLayout.VERTICAL);
    c.setBackground(Ui.cardBg());
    c.setPadding(Ui.dp(16), Ui.dp(16), Ui.dp(16), Ui.dp(16));
    if (title != null) {
      TextView t = Ui.tv(a, title, 22, Ui.goldText(), true);
      t.setPadding(0, 0, 0, Ui.dp(8));
      c.addView(t);
    }
    LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
    lp.bottomMargin = Ui.dp(16);
    c.setLayoutParams(lp);
    return c;
  }

  static Switch sw(MainActivity a, boolean on) {
    Switch s = new Switch(a);
    s.setChecked(on);
    int onC = Ui.dark ? Ui.GOLD : 0xFF6E5500;
    s.setThumbTintList(new android.content.res.ColorStateList(
        new int[][] {{android.R.attr.state_checked}, {}}, new int[] {onC, Ui.dark ? 0xFFC0C8C3 : 0xFFFFFFFF}));
    s.setTrackTintList(new android.content.res.ColorStateList(
        new int[][] {{android.R.attr.state_checked}, {}}, new int[] {Ui.withAlpha(onC, 0.45f), Ui.dark ? 0xFF2A4A3F : 0xFF9FB3A9}));
    s.setMinHeight(Ui.dp(48));
    s.setMinWidth(Ui.dp(56));
    return s;
  }

  // ---------- settings ----------
  static void settings(final MainActivity a) {
    a.shellContent.addView(a.header("الإعدادات", false));
    LinearLayout col = page(a);

    LinearLayout mode = card(a, "المظهر");
    LinearLayout row = new LinearLayout(a);
    row.setGravity(Gravity.CENTER_VERTICAL);
    row.setMinimumHeight(Ui.dp(56));
    LinearLayout lc = new LinearLayout(a);
    lc.setOrientation(LinearLayout.VERTICAL);
    lc.addView(Ui.ui(a, Ui.dark ? "الوضع الداكن" : "الوضع الفاتح", 16, Ui.text(), true));
    lc.addView(Ui.ui(a, "يُحفظ اختيارك", 12, Ui.sub(), false));
    row.addView(lc, new LinearLayout.LayoutParams(0, -2, 1f));
    final Switch s = sw(a, Ui.dark);
    s.setContentDescription("الوضع الداكن");
    s.setOnCheckedChangeListener((b, checked) -> {
      if (checked == Ui.dark) return;
      a.crossfade(() -> { Ui.dark = checked; a.store.setDark(checked); a.showShell(false); });
    });
    row.addView(s);
    mode.addView(row);
    col.addView(mode);

    LinearLayout rec = card(a, "القارئ الافتراضي");
    String cur = a.store.reciter();
    for (int i = 0; i < Api.RECITER_IDS.length; i++) {
      final int which = i;
      boolean sel = Api.RECITER_IDS[i].equals(cur);
      LinearLayout r = new LinearLayout(a);
      r.setGravity(Gravity.CENTER_VERTICAL);
      r.setPadding(Ui.dp(14), 0, Ui.dp(12), 0);
      r.setBackground(Ui.rect(sel ? Ui.activeBg() : Color.TRANSPARENT, 12, sel ? Ui.GOLD_LINE : 0, sel ? 1 : 0));
      TextView nm = Ui.tv(a, Api.RECITER_NAMES[i], 18, Ui.text(), sel);
      nm.setMaxLines(1);
      nm.setEllipsize(android.text.TextUtils.TruncateAt.END);
      r.addView(nm, new LinearLayout.LayoutParams(0, -2, 1f));
      if (sel) r.addView(Ui.icon(a, R.drawable.ic_check, 24, Ui.goldText()));
      r.setClickable(true);
      r.setOnClickListener(v -> { a.store.setReciter(Api.RECITER_IDS[which]); a.showShell(false); });
      Ui.press(r);
      LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, Ui.dp(52));
      lp.topMargin = Ui.dp(4);
      rec.addView(r, lp);
    }
    col.addView(rec);

    LinearLayout fs = card(a, "حجم الخط");
    final TextView preview = Ui.tv(a, "بِسْمِ ٱللَّهِ ٱلرَّحْمَٰنِ ٱلرَّحِيمِ", Ui.FONT_SP[a.store.fontLevel()], Ui.ayahText(), false);
    preview.setGravity(Gravity.CENTER);
    preview.setPadding(0, Ui.dp(8), 0, Ui.dp(8));
    fs.addView(preview);
    SeekBar sb = new SeekBar(a);
    sb.setMax(2);
    sb.setProgress(a.store.fontLevel());
    int gc = Ui.goldText();
    sb.setProgressTintList(android.content.res.ColorStateList.valueOf(gc));
    sb.setThumbTintList(android.content.res.ColorStateList.valueOf(gc));
    sb.setProgressBackgroundTintList(android.content.res.ColorStateList.valueOf(Ui.track()));
    sb.setPadding(Ui.dp(16), 0, Ui.dp(16), 0);
    sb.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
      public void onProgressChanged(SeekBar x, int p, boolean user) {
        a.store.setFontLevel(p);
        preview.setTextSize(Ui.FONT_SP[p]);
      }
      public void onStartTrackingTouch(SeekBar x) { }
      public void onStopTrackingTouch(SeekBar x) { }
    });
    fs.addView(sb, new LinearLayout.LayoutParams(-1, Ui.dp(48)));
    LinearLayout labels = new LinearLayout(a);
    String[] ln = {"صغير", "متوسط", "كبير"};
    for (int i = 0; i < 3; i++) {
      TextView t = Ui.ui(a, ln[i], 14, Ui.sub(), false);
      t.setGravity(i == 0 ? Gravity.START : i == 1 ? Gravity.CENTER_HORIZONTAL : Gravity.END);
      labels.addView(t, new LinearLayout.LayoutParams(0, -2, 1f));
    }
    fs.addView(labels);
    col.addView(fs);

    LinearLayout tv = card(a, "عرض التفسير");
    LinearLayout trow = new LinearLayout(a);
    trow.setGravity(Gravity.CENTER_VERTICAL);
    trow.setMinimumHeight(Ui.dp(56));
    LinearLayout tc = new LinearLayout(a);
    tc.setOrientation(LinearLayout.VERTICAL);
    tc.addView(Ui.ui(a, "إظهار التفسير تحت كل آية", 16, Ui.text(), true));
    tc.addView(Ui.ui(a, "يبقى زر التفسير في البطاقة في الحالتين", 12, Ui.sub(), false));
    trow.addView(tc, new LinearLayout.LayoutParams(0, -2, 1f));
    Switch ts = sw(a, a.store.showTafsir());
    ts.setContentDescription("عرض التفسير");
    ts.setOnCheckedChangeListener((b, c) -> a.store.setShowTafsir(c));
    trow.addView(ts);
    tv.addView(trow);
    col.addView(tv);

    LinearLayout td = card(a, "التفسير الافتراضي");
    String curT = a.store.tafsirEd();
    for (int i = 0; i < Api.TAFSIR_IDS.length; i++) {
      final int which = i;
      boolean sel = Api.TAFSIR_IDS[i].equals(curT);
      LinearLayout r = new LinearLayout(a);
      r.setGravity(Gravity.CENTER_VERTICAL);
      r.setPadding(Ui.dp(14), 0, Ui.dp(12), 0);
      r.setBackground(Ui.rect(sel ? Ui.activeBg() : Color.TRANSPARENT, 12, sel ? Ui.GOLD_LINE : 0, sel ? 1 : 0));
      TextView nm = Ui.tv(a, Api.TAFSIR_NAMES[i], 18, Ui.text(), sel);
      r.addView(nm, new LinearLayout.LayoutParams(0, -2, 1f));
      if (sel) r.addView(Ui.icon(a, R.drawable.ic_check, 24, Ui.goldText()));
      r.setClickable(true);
      r.setOnClickListener(v -> { a.store.setTafsirEd(Api.TAFSIR_IDS[which]); a.showShell(false); });
      Ui.press(r);
      LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, Ui.dp(52));
      lp.topMargin = Ui.dp(4);
      td.addView(r, lp);
    }
    col.addView(td);

    LinearLayout vb = card(a, "المسبحة");
    LinearLayout vr = new LinearLayout(a);
    vr.setGravity(Gravity.CENTER_VERTICAL);
    vr.setMinimumHeight(Ui.dp(56));
    LinearLayout vc = new LinearLayout(a);
    vc.setOrientation(LinearLayout.VERTICAL);
    vc.addView(Ui.ui(a, "اهتزاز عند كل تسبيحة", 16, Ui.text(), true));
    vc.addView(Ui.ui(a, "اهتزاز خفيف عند الضغط", 12, Ui.sub(), false));
    vr.addView(vc, new LinearLayout.LayoutParams(0, -2, 1f));
    Switch vs = sw(a, a.store.vibrate());
    vs.setContentDescription("اهتزاز المسبحة");
    vs.setOnCheckedChangeListener((b, c) -> a.store.setVibrate(c));
    vr.addView(vs);
    vb.addView(vr);
    col.addView(vb);

    LinearLayout ab = card(a, "عن التطبيق");
    ab.addView(Ui.tv(a, "القرآن الكريم", 22, Ui.text(), true));
    ab.addView(Ui.ui(a, "الإصدار " + a.versionName, 14, Ui.sub(), false));
    ab.addView(Ui.ui(a, "ZA ID LH", 14, Ui.sub(), false));
    col.addView(ab);

    shellAdd(a, scroll(a, col));
  }

  // ---------- data ----------
  static JSONArray cats, duas;
  /** 0 home, 1 viewer, 2 tasbih, 3 duas list. */
  static int view = 0;
  static boolean fromDuas;
  static int chip = 0;
  static JSONObject group;
  static int idx;

  static void reset() { view = 0; group = null; fromDuas = false; }

  static void load(MainActivity a) {
    if (cats != null) return;
    try {
      InputStream in = a.getAssets().open("adhkar.json");
      byte[] b = new byte[in.available()];
      int n = 0;
      while (n < b.length) { int r = in.read(b, n, b.length - n); if (r < 0) break; n += r; }
      in.close();
      JSONObject o = new JSONObject(new String(b, 0, n, "UTF-8"));
      cats = o.getJSONArray("categories");
      duas = o.getJSONArray("duas");
    } catch (Exception e) {
      cats = new JSONArray();
      duas = new JSONArray();
    }
  }

  static boolean back(MainActivity a) {
    if (view == 0) return false;
    if (view == 1 && fromDuas) view = 3; else view = 0;
    a.showShell(false);
    return true;
  }

  static int[] progress(MainActivity a, JSONObject g) {
    // returns {done items, items, done counts, total counts}
    int di = 0, dc = 0, tc = 0, n = 0;
    try {
      JSONArray it = g.getJSONArray("items");
      n = it.length();
      String id = g.getString("id");
      for (int i = 0; i < n; i++) {
        int c = it.getJSONObject(i).getInt("count");
        int d = Math.min(c, a.store.dhikr(id, i));
        tc += c;
        dc += d;
        if (d >= c) di++;
      }
    } catch (Exception e) { }
    return new int[] {di, n, dc, tc};
  }

  static void buzz(MainActivity a, boolean strong) {
    if (!a.store.vibrate()) return;
    try {
      Vibrator v = (Vibrator) a.getSystemService(Context.VIBRATOR_SERVICE);
      if (v == null) return;
      if (android.os.Build.VERSION.SDK_INT >= 26) {
        v.vibrate(android.os.VibrationEffect.createOneShot(strong ? 40 : 12, strong ? 200 : 60));
      } else {
        v.vibrate(strong ? 40 : 12);
      }
    } catch (Exception e) { }
  }

  // ---------- ring ----------
  static final class Ring extends View {
    float frac;
    String big = "", small = "";
    boolean done;
    final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
    final RectF rf = new RectF();
    Ring(Context c) { super(c); }
    @Override protected void onDraw(Canvas cv) {
      float w = getWidth(), h = getHeight(), s = Math.min(w, h), sw = Ui.dp(8);
      float cx = w / 2, cy = h / 2, r = s / 2 - sw;
      p.setStyle(Paint.Style.FILL);
      p.setColor(Ui.card());
      cv.drawCircle(cx, cy, r, p);
      p.setStyle(Paint.Style.STROKE);
      p.setStrokeWidth(sw);
      p.setStrokeCap(Paint.Cap.ROUND);
      p.setColor(Ui.track());
      cv.drawCircle(cx, cy, r, p);
      p.setColor(Ui.dark ? Ui.GOLD : 0xFF6E5500);
      rf.set(cx - r, cy - r, cx + r, cy + r);
      float f = Math.max(0f, Math.min(1f, frac));
      if (f > 0f) cv.drawArc(rf, -90, -360f * f, false, p);   // counter-clockwise, matches RTL
      p.setStyle(Paint.Style.FILL);
      p.setTextAlign(Paint.Align.CENTER);
      if (done) {
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeWidth(Ui.dp(5));
        p.setStrokeJoin(Paint.Join.ROUND);
        android.graphics.Path pt = new android.graphics.Path();
        float u = r * 0.45f;
        pt.moveTo(cx - u * 0.9f, cy);
        pt.lineTo(cx - u * 0.2f, cy + u * 0.7f);
        pt.lineTo(cx + u, cy - u * 0.7f);
        cv.drawPath(pt, p);
        return;
      }
      p.setTypeface(Typeface_DEFAULT_BOLD());
      p.setColor(Ui.text());
      p.setTextSize(r * 0.62f);
      cv.drawText(big, cx, cy + r * 0.12f, p);
      p.setTypeface(android.graphics.Typeface.DEFAULT);
      p.setColor(Ui.sub());
      p.setTextSize(Ui.dp(14));
      cv.drawText(small, cx, cy + r * 0.55f, p);
    }
    static android.graphics.Typeface Typeface_DEFAULT_BOLD() { return android.graphics.Typeface.DEFAULT_BOLD; }
  }

  // ---------- adhkar home ----------
  static void adhkar(final MainActivity a) {
    load(a);
    if (view == 1 && group != null) { viewer(a); return; }
    if (view == 2) { tasbih(a); return; }
    if (view == 3) { duasList(a); return; }
    a.shellContent.addView(a.header("الأذكار", false));
    LinearLayout col = page(a);

    HorizontalScrollView hs = new HorizontalScrollView(a);
    hs.setHorizontalScrollBarEnabled(false);
    hs.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
    LinearLayout cr = new LinearLayout(a);
    String[] names = {"الكل", "الصباح والمساء", "النوم", "الصلاة", "الأدعية"};
    for (int i = 0; i < names.length; i++) {
      final int k = i;
      boolean on = chip == i;
      TextView c = Ui.ui(a, names[i], 14, on ? Ui.ON_GOLD : Ui.sub(), true);
      c.setGravity(Gravity.CENTER);
      c.setBackground(Ui.rect(on ? Ui.GOLD : Ui.chip(), 20, on ? 0 : Ui.cardBorder(), 1));
      c.setPadding(Ui.dp(18), 0, Ui.dp(18), 0);
      c.setClickable(true);
      c.setOnClickListener(v -> { chip = k; a.showShell(false); });
      Ui.press(c);
      LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-2, Ui.dp(44));
      lp.setMarginEnd(Ui.dp(8));
      cr.addView(c, lp);
    }
    hs.addView(cr);
    LinearLayout.LayoutParams hl = new LinearLayout.LayoutParams(-1, -2);
    hl.bottomMargin = Ui.dp(16);
    col.addView(hs, hl);

    try {
      if (chip == 4) {
        for (int i = 0; i < duas.length(); i++) col.addView(groupCard(a, duas.getJSONObject(i), R.drawable.ic_book, true));
      } else {
        // daily wird
        int dc = 0, tc = 0;
        for (int i = 0; i < cats.length(); i++) {
          int[] p = progress(a, cats.getJSONObject(i));
          dc += p[2];
          tc += p[3];
        }
        col.addView(wird(a, tc == 0 ? 0f : dc / (float) tc));
        for (int i = 0; i < cats.length(); i++) {
          JSONObject g = cats.getJSONObject(i);
          String id = g.getString("id");
          boolean show = chip == 0 || (chip == 1 && (id.equals("morning") || id.equals("evening")))
              || (chip == 2 && id.equals("sleep")) || (chip == 3 && id.equals("after_prayer"));
          if (!show) continue;
          int ic = id.equals("morning") ? R.drawable.ic_sun : id.equals("evening") ? R.drawable.ic_moon : id.equals("sleep") ? R.drawable.ic_moon : R.drawable.ic_check;
          col.addView(groupCard(a, g, ic, false));
        }
        if (chip == 0) {
          col.addView(linkCard(a, "المسبحة الإلكترونية", "عدّاد للتسبيح مع هدف قابل للتغيير", R.drawable.ic_sparkle, () -> { view = 2; a.showShell(false); }));
          col.addView(linkCard(a, "أدعية نبوية مأثورة", "أدعية من حصن المسلم", R.drawable.ic_book, () -> { view = 3; a.showShell(false); }));
        }
      }
    } catch (Exception e) { }
    shellAdd(a, scroll(a, col));
  }

  static View wird(MainActivity a, float f) {
    LinearLayout c = new LinearLayout(a);
    c.setGravity(Gravity.CENTER_VERTICAL);
    c.setBackground(Ui.heroBg());
    c.setPadding(Ui.dp(18), Ui.dp(16), Ui.dp(18), Ui.dp(16));
    LinearLayout t = new LinearLayout(a);
    t.setOrientation(LinearLayout.VERTICAL);
    t.addView(Ui.ui(a, "ورد اليوم", 14, Ui.GOLD, true));
    t.addView(Ui.tv(a, Arabic.toAr(Math.round(f * 100)) + "٪ مكتمل", 24, Ui.onBar(), true));
    t.addView(Ui.ui(a, "أذكار الصباح والمساء والنوم وبعد الصلاة", 12, Ui.onBarSub(), false));
    c.addView(t, new LinearLayout.LayoutParams(0, -2, 1f));
    Ring r = new Ring(a);
    r.frac = f;
    r.big = String.valueOf(Math.round(f * 100));
    r.done = f >= 0.999f;
    c.addView(r, new LinearLayout.LayoutParams(Ui.dp(72), Ui.dp(72)));
    LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
    lp.bottomMargin = Ui.dp(16);
    c.setLayoutParams(lp);
    return c;
  }

  static View iconSquare(MainActivity a, int res) {
    FrameLayout f = new FrameLayout(a);
    f.setBackground(Ui.rect(Ui.medallion(), 14, Ui.GOLD_LINE, 1));
    FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams(Ui.dp(26), Ui.dp(26), Gravity.CENTER);
    f.addView(Ui.icon(a, res, 26, Ui.goldText()), lp);
    f.setLayoutParams(new LinearLayout.LayoutParams(Ui.dp(52), Ui.dp(52)));
    return f;
  }

  static View groupCard(final MainActivity a, final JSONObject g, int icon, final boolean isDua) throws Exception {
    int[] p = progress(a, g);
    LinearLayout c = new LinearLayout(a);
    c.setOrientation(LinearLayout.VERTICAL);
    c.setBackground(Ui.cardBg());
    c.setPadding(Ui.dp(16), Ui.dp(14), Ui.dp(16), Ui.dp(14));
    LinearLayout top = new LinearLayout(a);
    top.setGravity(Gravity.CENTER_VERTICAL);
    top.addView(iconSquare(a, icon));
    LinearLayout col = new LinearLayout(a);
    col.setOrientation(LinearLayout.VERTICAL);
    TextView t = Ui.tv(a, g.getString("title"), 20, Ui.text(), true);
    col.addView(t);
    col.addView(Ui.ui(a, Arabic.toAr(p[1]) + " ذكر · أُنجز " + Arabic.toAr(p[0]) + " من " + Arabic.toAr(p[1]), 14, Ui.sub(), false));
    LinearLayout.LayoutParams cl = new LinearLayout.LayoutParams(0, -2, 1f);
    cl.setMarginStart(Ui.dp(14));
    top.addView(col, cl);
    LinearLayout.LayoutParams il = new LinearLayout.LayoutParams(Ui.dp(24), Ui.dp(24));
    top.addView(Ui.icon(a, R.drawable.ic_chevron, 24, Ui.sub()), il);
    c.addView(top);
    final float[] fr = {p[3] == 0 ? 0f : p[2] / (float) p[3]};
    View pb = Ui.progressBar(a, fr, Ui.goldText(), Ui.track());
    LinearLayout.LayoutParams pl = new LinearLayout.LayoutParams(-1, Ui.dp(4));
    pl.topMargin = Ui.dp(12);
    c.addView(pb, pl);
    c.setClickable(true);
    c.setOnClickListener(v -> { group = g; idx = 0; fromDuas = isDua; view = 1; a.showShell(false); });
    Ui.press(c);
    LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
    lp.bottomMargin = Ui.dp(16);
    c.setLayoutParams(lp);
    return c;
  }

  static View linkCard(MainActivity a, String title, String sub, int icon, Runnable go) {
    LinearLayout c = new LinearLayout(a);
    c.setGravity(Gravity.CENTER_VERTICAL);
    c.setBackground(Ui.cardBg());
    c.setPadding(Ui.dp(16), Ui.dp(14), Ui.dp(16), Ui.dp(14));
    c.addView(iconSquare(a, icon));
    LinearLayout col = new LinearLayout(a);
    col.setOrientation(LinearLayout.VERTICAL);
    col.addView(Ui.tv(a, title, 20, Ui.goldText(), true));
    col.addView(Ui.ui(a, sub, 14, Ui.sub(), false));
    LinearLayout.LayoutParams cl = new LinearLayout.LayoutParams(0, -2, 1f);
    cl.setMarginStart(Ui.dp(14));
    c.addView(col, cl);
    c.addView(Ui.icon(a, R.drawable.ic_chevron, 24, Ui.sub()), new LinearLayout.LayoutParams(Ui.dp(24), Ui.dp(24)));
    c.setClickable(true);
    c.setOnClickListener(v -> go.run());
    Ui.press(c);
    LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
    lp.bottomMargin = Ui.dp(16);
    c.setLayoutParams(lp);
    return c;
  }

  static void duasList(final MainActivity a) {
    a.shellContent.addView(a.backHeader("أدعية نبوية مأثورة", () -> { view = 0; a.showShell(false); }));
    LinearLayout col = page(a);
    try {
      for (int i = 0; i < duas.length(); i++) col.addView(groupCard(a, duas.getJSONObject(i), R.drawable.ic_book, true));
    } catch (Exception e) { }
    shellAdd(a, scroll(a, col));
  }

  // ---------- dhikr viewer ----------
  static void viewer(final MainActivity a) {
    try {
      final JSONArray items = group.getJSONArray("items");
      final String gid = group.getString("id");
      final int total = items.length();
      if (idx >= total) idx = total - 1;
      if (idx < 0) idx = 0;
      final JSONObject it = items.getJSONObject(idx);
      final int need = it.getInt("count");
      a.shellContent.addView(a.backHeader(group.getString("title"), () -> back(a)));
      LinearLayout root = new LinearLayout(a);
      root.setOrientation(LinearLayout.VERTICAL);
      root.setBackgroundColor(Ui.bg());
      LinearLayout top = new LinearLayout(a);
      top.setOrientation(LinearLayout.VERTICAL);
      top.setPadding(Ui.dp(16), Ui.dp(12), Ui.dp(16), Ui.dp(4));
      top.addView(Ui.ui(a, "الذكر " + Arabic.toAr(idx + 1) + " من " + Arabic.toAr(total), 14, Ui.sub(), true));
      final float[] fr = {(idx + 1) / (float) total};
      LinearLayout.LayoutParams pl = new LinearLayout.LayoutParams(-1, Ui.dp(4));
      pl.topMargin = Ui.dp(8);
      top.addView(Ui.progressBar(a, fr, Ui.goldText(), Ui.track()), pl);
      root.addView(top);

      final LinearLayout card = new LinearLayout(a);
      card.setOrientation(LinearLayout.VERTICAL);
      card.setBackground(Ui.cardBg());
      card.setPadding(Ui.dp(18), Ui.dp(18), Ui.dp(18), Ui.dp(18));
      TextView tx = Ui.tv(a, it.getString("text"), 28, Ui.ayahText(), false);
      tx.setGravity(Gravity.CENTER);
      tx.setText(Ui.fixedLine(it.getString("text"), Ui.lineHeight(a, 28, 1.8f)));
      card.addView(tx);
      String ref = it.optString("ref", "");
      if (!ref.isEmpty()) {
        TextView rt = Ui.tv(a, ref, 16, Ui.sub(), false);
        rt.setGravity(Gravity.START);
        rt.setBackground(Ui.rect(Ui.medallion(), 12, 0, 0));
        rt.setPadding(Ui.dp(12), Ui.dp(10), Ui.dp(12), Ui.dp(10));
        LinearLayout.LayoutParams rl = new LinearLayout.LayoutParams(-1, -2);
        rl.topMargin = Ui.dp(16);
        card.addView(rt, rl);
      }
      ScrollView sv = new ScrollView(a);
      LinearLayout wrap = new LinearLayout(a);
      wrap.setPadding(Ui.dp(16), Ui.dp(8), Ui.dp(16), Ui.dp(8));
      wrap.addView(card, new LinearLayout.LayoutParams(-1, -2));
      sv.addView(wrap);
      root.addView(sv, new LinearLayout.LayoutParams(-1, 0, 1f));

      final Ring ring = new Ring(a);
      final TextView ctl = Ui.ui(a, "اضغط على البطاقة للتسبيح", 12, Ui.sub(), false);
      ctl.setGravity(Gravity.CENTER);
      final Runnable upd = () -> {
        int d = Math.min(need, a.store.dhikr(gid, idx));
        ring.frac = d / (float) need;
        ring.done = d >= need;
        ring.big = Arabic.toAr(d);
        ring.small = "من " + Arabic.toAr(need);
        ring.invalidate();
      };
      upd.run();
      View.OnClickListener tap = v -> {
        int d = a.store.dhikr(gid, idx);
        if (d >= need) return;
        a.store.setDhikr(gid, idx, d + 1);
        buzz(a, d + 1 >= need);
        upd.run();
      };
      card.setClickable(true);
      card.setOnClickListener(tap);
      Ui.press(card);
      ring.setOnClickListener(tap);
      Ui.press(ring);
      LinearLayout bottom = new LinearLayout(a);
      bottom.setOrientation(LinearLayout.VERTICAL);
      bottom.setGravity(Gravity.CENTER_HORIZONTAL);
      bottom.setBackgroundColor(Ui.bg());
      bottom.setPadding(Ui.dp(16), Ui.dp(4), Ui.dp(16), Ui.dp(12));
      bottom.addView(ring, new LinearLayout.LayoutParams(Ui.dp(132), Ui.dp(132)));
      bottom.addView(ctl);
      LinearLayout nav = new LinearLayout(a);
      nav.setGravity(Gravity.CENTER);
      TextView prev = Ui.button(a, "السابق", Ui.chip(), Ui.text());
      TextView rst = Ui.button(a, "إعادة", Ui.chip(), Ui.text());
      TextView next = Ui.button(a, "التالي", Ui.PRIMARY, Ui.ON_PRIMARY);
      for (TextView b : new TextView[] {prev, rst, next}) { b.setTextSize(16); b.setMaxLines(1); b.setPadding(Ui.dp(8), 0, Ui.dp(8), 0); }
      prev.setEnabled(idx > 0);
      prev.setAlpha(idx > 0 ? 1f : 0.45f);
      next.setEnabled(idx < total - 1);
      next.setAlpha(idx < total - 1 ? 1f : 0.45f);
      prev.setOnClickListener(v -> { idx--; a.showShell(false); });
      next.setOnClickListener(v -> { idx++; a.showShell(false); });
      rst.setOnClickListener(v -> { a.store.setDhikr(gid, idx, 0); upd.run(); });
      LinearLayout.LayoutParams bl = new LinearLayout.LayoutParams(0, Ui.dp(56), 1f);
      bl.setMargins(Ui.dp(4), Ui.dp(10), Ui.dp(4), 0);
      nav.addView(prev, bl);
      nav.addView(rst, bl);
      nav.addView(next, bl);
      bottom.addView(nav, new LinearLayout.LayoutParams(-1, -2));
      root.addView(bottom);
      shellAdd(a, root);
    } catch (Exception e) {
      view = 0;
      group = null;
      a.shellContent.addView(a.header("الأذكار", false));
    }
  }

  // ---------- tasbih ----------
  static void tasbih(final MainActivity a) {
    a.shellContent.addView(a.backHeader("المسبحة الإلكترونية", () -> back(a)));
    final LinearLayout root = new LinearLayout(a);
    root.setOrientation(LinearLayout.VERTICAL);
    root.setGravity(Gravity.CENTER_HORIZONTAL);
    root.setBackgroundColor(Ui.bg());
    root.setPadding(Ui.dp(16), Ui.dp(16), Ui.dp(16), Ui.dp(16));
    final String[] phrases = new String[3];
    try {
      JSONArray it = cats.getJSONObject(2).getJSONArray("items");
      for (int i = 0; i < 3; i++) phrases[i] = it.getJSONObject(7 + i).getString("text");
    } catch (Exception e) {
      phrases[0] = phrases[1] = phrases[2] = "";
    }
    // phrase chips
    LinearLayout pr = new LinearLayout(a);
    pr.setGravity(Gravity.CENTER);
    for (int i = 0; i < 3; i++) {
      final int k = i;
      boolean on = a.store.tasbihPhrase() == i;
      TextView c = Ui.tv(a, phrases[i], 16, on ? Ui.ON_GOLD : Ui.text(), true);
      c.setGravity(Gravity.CENTER);
      c.setBackground(Ui.rect(on ? Ui.GOLD : Ui.chip(), 20, on ? 0 : Ui.cardBorder(), 1));
      c.setPadding(Ui.dp(12), 0, Ui.dp(12), 0);
      c.setClickable(true);
      c.setOnClickListener(v -> { a.store.setTasbihPhrase(k); a.store.setTasbihCount(0); a.showShell(false); });
      Ui.press(c);
      LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, Ui.dp(44), 1f);
      lp.setMargins(Ui.dp(4), 0, Ui.dp(4), 0);
      pr.addView(c, lp);
    }
    root.addView(pr, new LinearLayout.LayoutParams(-1, -2));
    TextView cur = Ui.tv(a, phrases[a.store.tasbihPhrase()], 36, Ui.ayahText(), true);
    cur.setGravity(Gravity.CENTER);
    LinearLayout.LayoutParams cl = new LinearLayout.LayoutParams(-1, -2);
    cl.topMargin = Ui.dp(20);
    root.addView(cur, cl);
    // goal badge
    LinearLayout gr = new LinearLayout(a);
    gr.setGravity(Gravity.CENTER);
    gr.addView(Ui.ui(a, "الهدف", 14, Ui.sub(), true));
    for (final int g : new int[] {33, 100}) {
      boolean on = a.store.tasbihGoal() == g;
      TextView b = Ui.ui(a, Arabic.toAr(g), 16, on ? Ui.ON_GOLD : Ui.text(), true);
      b.setGravity(Gravity.CENTER);
      b.setBackground(Ui.rect(on ? Ui.GOLD : Ui.chip(), 20, on ? 0 : Ui.cardBorder(), 1));
      b.setClickable(true);
      b.setOnClickListener(v -> { a.store.setTasbihGoal(g); a.showShell(false); });
      Ui.press(b);
      LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(Ui.dp(64), Ui.dp(44));
      lp.setMarginStart(Ui.dp(10));
      gr.addView(b, lp);
    }
    LinearLayout.LayoutParams gl = new LinearLayout.LayoutParams(-1, -2);
    gl.topMargin = Ui.dp(12);
    root.addView(gr, gl);
    final Ring ring = new Ring(a);
    final int goal = a.store.tasbihGoal();
    final Runnable upd = () -> {
      int c = a.store.tasbihCount();
      ring.frac = Math.min(1f, c / (float) goal);
      ring.done = c >= goal;
      ring.big = Arabic.toAr(c);
      ring.small = "من " + Arabic.toAr(goal);
      ring.invalidate();
    };
    upd.run();
    ring.setContentDescription("اضغط للتسبيح");
    ring.setOnClickListener(v -> {
      int c = a.store.tasbihCount() + 1;
      a.store.setTasbihCount(c);
      buzz(a, c == goal);
      upd.run();
    });
    Ui.press(ring);
    LinearLayout.LayoutParams rl = new LinearLayout.LayoutParams(Ui.dp(240), Ui.dp(240));
    rl.topMargin = Ui.dp(20);
    root.addView(ring, rl);
    TextView rst = Ui.button(a, "إعادة", Ui.chip(), Ui.text());
    rst.setOnClickListener(v -> { a.store.setTasbihCount(0); upd.run(); });
    LinearLayout.LayoutParams bl = new LinearLayout.LayoutParams(Ui.dp(160), Ui.dp(56));
    bl.topMargin = Ui.dp(20);
    root.addView(rst, bl);
    shellAdd(a, scroll(a, root));
  }
}
