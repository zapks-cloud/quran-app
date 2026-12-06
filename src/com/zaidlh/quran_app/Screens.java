package com.zaidlh.quran_app;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.RectF;
import android.os.Vibrator;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.HorizontalScrollView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.SeekBar;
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
    ScrollView sv = Ui.quiet(new ScrollView(a));
    sv.setBackgroundColor(Ui.bg());
    sv.setFillViewport(true);
    sv.addView(content);
    return sv;
  }

  static void shellAdd(MainActivity a, View v) {
    a.shellContent.addView(v, new LinearLayout.LayoutParams(-1, 0, 1f));
  }

  /** Settings card title: 18sp gold (E9C349 dark, 7A5C00 light). */
  static int cardTitle() { return Ui.dark ? Ui.GOLD : 0xFF7A5C00; }

  static LinearLayout card(MainActivity a, String title) {
    LinearLayout c = new LinearLayout(a);
    c.setOrientation(LinearLayout.VERTICAL);
    c.setBackground(Ui.cardBg());
    c.setPadding(Ui.dp(16), Ui.dp(16), Ui.dp(16), Ui.dp(16));
    if (title != null) {
      TextView t = Ui.tv(a, title, 18, cardTitle(), true);
      t.setPadding(0, 0, 0, Ui.dp(8));
      c.addView(t);
    }
    LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
    lp.bottomMargin = Ui.dp(16);
    c.setLayoutParams(lp);
    return c;
  }

  static String arDigits(String s) {
    if (Arabic.latin) return s;
    StringBuilder b = new StringBuilder();
    for (char ch : s.toCharArray()) b.append(ch >= '0' && ch <= '9' ? "٠١٢٣٤٥٦٧٨٩".charAt(ch - '0') : ch == '.' ? '٫' : ch);
    return b.toString();
  }

  static LinearLayout toggleRow(MainActivity a, String title, String sub, boolean on, Toggle.OnChange cb, String desc) {
    LinearLayout row = new LinearLayout(a);
    row.setGravity(Gravity.CENTER_VERTICAL);
    row.setMinimumHeight(Ui.dp(56));
    LinearLayout lc = new LinearLayout(a);
    lc.setOrientation(LinearLayout.VERTICAL);
    lc.addView(Ui.ui(a, title, 16, Ui.text(), true));
    lc.addView(Ui.ui(a, sub, 12, Ui.sub(), false));
    row.addView(lc, new LinearLayout.LayoutParams(0, -2, 1f));
    Toggle t = new Toggle(a, on);
    t.setContentDescription(desc);
    t.setOnChange(cb);
    row.addView(t, new LinearLayout.LayoutParams(Ui.dp(56), Ui.dp(48)));
    return row;
  }

  /** 48dp choice row: name, then a radio ring (or a gold check + gold border when chosen) on the left. */
  static void choiceRows(final MainActivity a, LinearLayout card, String[] names, int selected, final java.util.function.IntConsumer pick) {
    for (int i = 0; i < names.length; i++) {
      final int which = i;
      boolean sel = i == selected;
      LinearLayout r = new LinearLayout(a);
      r.setGravity(Gravity.CENTER_VERTICAL);
      r.setPadding(Ui.dp(14), 0, Ui.dp(14), 0);
      r.setBackground(Ui.rect(sel ? Ui.activeBg() : Color.TRANSPARENT, 12, sel ? Ui.GOLD_LINE : 0, sel ? 1 : 0));
      TextView nm = Ui.tv(a, names[i], 18, Ui.text(), sel);
      nm.setMaxLines(1);
      nm.setEllipsize(android.text.TextUtils.TruncateAt.END);
      r.addView(nm, new LinearLayout.LayoutParams(0, -2, 1f));
      if (sel) r.addView(Ui.icon(a, R.drawable.ic_check, 22, Ui.goldText()), new LinearLayout.LayoutParams(Ui.dp(22), Ui.dp(22)));
      else r.addView(Ui.radio(a));
      r.setClickable(true);
      r.setOnClickListener(v -> pick.accept(which));
      Ui.press(r);
      card.addView(r, new LinearLayout.LayoutParams(-1, Ui.dp(48)));
      if (i < names.length - 1) {
        View dv = new View(a);
        dv.setBackgroundColor(Ui.withAlpha(Ui.sub(), 0.20f));
        card.addView(dv, new LinearLayout.LayoutParams(-1, Math.max(1, Ui.dp(1) / 2)));
      }
    }
  }

  // ---------- settings ----------
  // ---------- settings ----------
  /** 0 main, 1 reminders, 2 advanced, 3 about. */
  static int settingsView = 0;

  static boolean settingsBack(final MainActivity a) {
    if (settingsView == 0) return false;
    settingsView = 0;
    a.crossfade(() -> a.showShell(false));
    return true;
  }

  static void goSub(final MainActivity a, int v) {
    settingsView = v;
    a.crossfade(() -> a.showShell(false));
  }

  static void settings(final MainActivity a) {
    if (settingsView == 1) { remindersScreen(a); return; }
    if (settingsView == 2) { advancedScreen(a); return; }
    if (settingsView == 3) { aboutScreen(a); return; }
    mainSettings(a);
  }

  // ---- shared building blocks ----

  /** One settings row: 36dp circular icon on the right, 16sp title with a one-line 13sp summary, control on the left. */
  static LinearLayout sRow(final MainActivity a, int iconRes, String title, String summary, String info, View control, Runnable onClick) {
    LinearLayout row = new LinearLayout(a);
    row.setGravity(Gravity.CENTER_VERTICAL);
    row.setMinimumHeight(Ui.dp(60));
    row.setPadding(Ui.dp(12), Ui.dp(6), Ui.dp(12), Ui.dp(6));
    FrameLayout ic = new FrameLayout(a);
    ic.setBackground(Ui.oval(Ui.withAlpha(Ui.PRIMARY, 0.15f), 0, 0));
    ic.addView(Ui.icon(a, iconRes, 20, Ui.dark ? Ui.PRIMARY : 0xFF1F6B52), new FrameLayout.LayoutParams(Ui.dp(20), Ui.dp(20), Gravity.CENTER));
    row.addView(ic, new LinearLayout.LayoutParams(Ui.dp(36), Ui.dp(36)));
    LinearLayout lc = new LinearLayout(a);
    lc.setOrientation(LinearLayout.VERTICAL);
    lc.setGravity(Gravity.CENTER_VERTICAL);
    LinearLayout tr = new LinearLayout(a);
    tr.setGravity(Gravity.CENTER_VERTICAL);
    tr.addView(Ui.ui(a, title, 16, Ui.text(), true));
    if (info != null) {
      FrameLayout inf = new FrameLayout(a);
      inf.addView(Ui.icon(a, R.drawable.ic_info, 16, Ui.sub()), new FrameLayout.LayoutParams(Ui.dp(16), Ui.dp(16), Gravity.CENTER));
      LinearLayout.LayoutParams il = new LinearLayout.LayoutParams(Ui.dp(28), Ui.dp(28));
      il.setMarginStart(Ui.dp(4));
      tr.addView(inf, il);
      inf.setClickable(true);
      final String it = title, ix = info;
      inf.setOnClickListener(v -> infoSheet(a, it, ix));
      inf.setContentDescription("معلومات");
      Ui.press(inf);
    }
    lc.addView(tr);
    if (summary != null && !summary.isEmpty()) {
      TextView s = Ui.ui(a, summary, 13, Ui.sub(), false);
      s.setMaxLines(1);
      s.setEllipsize(android.text.TextUtils.TruncateAt.END);
      lc.addView(s);
    }
    LinearLayout.LayoutParams lcl = new LinearLayout.LayoutParams(0, -2, 1f);
    lcl.setMarginStart(Ui.dp(12));
    row.addView(lc, lcl);
    if (control != null) row.addView(control);
    if (onClick != null) {
      row.setClickable(true);
      row.setOnClickListener(v -> onClick.run());
      Ui.press(row);
    }
    return row;
  }

  static LinearLayout sRow(MainActivity a, int iconRes, String title, String summary, View control, Runnable onClick) {
    return sRow(a, iconRes, title, summary, null, control, onClick);
  }

  /** Thin divider between rows, aligned past the icon. */
  static void sDiv(MainActivity a, LinearLayout c) {
    View d = new View(a);
    d.setBackgroundColor(Ui.withAlpha(Ui.sub(), 0.18f));
    LinearLayout.LayoutParams l = new LinearLayout.LayoutParams(-1, Math.max(1, Ui.dp(1) / 2));
    l.setMarginStart(Ui.dp(60));
    c.addView(d, l);
  }

  /** Small 13sp gold group title above one card holding the group's rows. */
  static LinearLayout sGroup(MainActivity a, LinearLayout col, String title) {
    TextView t = Ui.ui(a, title, 13, cardTitle(), true);
    t.setPadding(Ui.dp(8), 0, Ui.dp(8), Ui.dp(6));
    col.addView(t);
    LinearLayout c = new LinearLayout(a);
    c.setOrientation(LinearLayout.VERTICAL);
    c.setBackground(Ui.cardBg());
    c.setPadding(Ui.dp(4), Ui.dp(4), Ui.dp(4), Ui.dp(4));
    LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
    lp.bottomMargin = Ui.dp(18);
    c.setLayoutParams(lp);
    col.addView(c);
    return c;
  }

  static Toggle sToggle(MainActivity a, boolean on, Toggle.OnChange cb, String desc) {
    Toggle t = new Toggle(a, on);
    t.setContentDescription(desc);
    t.setOnChange(cb);
    t.setLayoutParams(new LinearLayout.LayoutParams(Ui.dp(56), Ui.dp(48)));
    return t;
  }

  /** Chevron for rows that navigate. */
  static View sChevron(MainActivity a) {
    return Ui.icon(a, R.drawable.ic_chevron, 20, Ui.sub());
  }

  /** Value + chevron control for rows opening a sheet or a screen. */
  static LinearLayout sValue(MainActivity a, String value) {
    LinearLayout b = new LinearLayout(a);
    b.setGravity(Gravity.CENTER_VERTICAL);
    TextView v = Ui.ui(a, value, 13, Ui.sub(), false);
    v.setMaxLines(1);
    b.addView(v);
    LinearLayout.LayoutParams cl = new LinearLayout.LayoutParams(Ui.dp(20), Ui.dp(20));
    cl.setMarginStart(Ui.dp(4));
    b.addView(Ui.icon(a, R.drawable.ic_chevron, 20, Ui.sub()), cl);
    return b;
  }

  /** Two/three-option segmented control (digits style, tafsir edition). */
  static LinearLayout segmented(final MainActivity a, String[] opts, int sel, final java.util.function.IntConsumer pick) {
    final LinearLayout box = new LinearLayout(a);
    box.setMinimumWidth(Ui.dp(180));
    box.setBackground(Ui.rect(Ui.dark ? Ui.withAlpha(Ui.PRIMARY, 0.12f) : 0xFFDDEBE3, 18, 0, 0));
    box.setPadding(Ui.dp(2), Ui.dp(2), Ui.dp(2), Ui.dp(2));
    for (int i = 0; i < opts.length; i++) {
      final int k = i;
      boolean on = i == sel;
      TextView c = Ui.ui(a, opts[i], 12, on ? Ui.ON_GOLD : Ui.sub(), on);
      c.setGravity(Gravity.CENTER);
      c.setSingleLine(true);
      if (on) c.setBackground(Ui.rect(Ui.GOLD, 16, 0, 0));
      c.setClickable(true);
      c.setOnClickListener(v -> pick.accept(k));
      Ui.press(c);
      box.addView(c, new LinearLayout.LayoutParams(0, Ui.dp(34), 1f));
    }
    return box;
  }

  // ---- bottom sheets (same design as the tafsir sheet: drag handle, 24dp top corners, dim behind) ----

  static android.app.Dialog sheet(final MainActivity a, String title, View content) {
    final android.app.Dialog d = new android.app.Dialog(a);
    d.requestWindowFeature(android.view.Window.FEATURE_NO_TITLE);
    LinearLayout box = new LinearLayout(a);
    box.setOrientation(LinearLayout.VERTICAL);
    box.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
    float r = Ui.dp(24);
    android.graphics.drawable.GradientDrawable g = new android.graphics.drawable.GradientDrawable();
    g.setColor(Ui.barSolid());
    g.setCornerRadii(new float[] {r, r, r, r, 0, 0, 0, 0});
    box.setBackground(g);
    box.setPadding(Ui.dp(16), Ui.dp(4), Ui.dp(16), Ui.dp(20));
    FrameLayout h = new FrameLayout(a);
    View bar = new View(a);
    bar.setBackground(Ui.rect(Ui.withAlpha(Ui.WHITE, 0.40f), 2, 0, 0));
    h.addView(bar, new FrameLayout.LayoutParams(Ui.dp(40), Ui.dp(4), Gravity.CENTER));
    box.addView(h, new LinearLayout.LayoutParams(-1, Ui.dp(24)));
    if (title != null) {
      TextView t = Ui.tv(a, title, 18, Ui.onBar(), true);
      t.setGravity(Gravity.CENTER);
      t.setPadding(0, 0, 0, Ui.dp(10));
      box.addView(t);
    }
    box.addView(content);
    d.setContentView(box);
    if (d.getWindow() != null) {
      d.getWindow().setBackgroundDrawable(new android.graphics.drawable.ColorDrawable(Color.TRANSPARENT));
      d.getWindow().setLayout(-1, -2);
      d.getWindow().setGravity(Gravity.BOTTOM);
    }
    d.show();
    return d;
  }

  static android.app.Dialog infoSheet(MainActivity a, String title, String body) {
    TextView t = Ui.ui(a, body, 14, Ui.onBar(), false);
    t.setLineSpacing(0f, 1.4f);
    t.setPadding(Ui.dp(4), 0, Ui.dp(4), Ui.dp(8));
    return sheet(a, title, t);
  }

  /** Font-size sheet: live basmala preview + slider. */
  static android.app.Dialog fontSheet(final MainActivity a) {
    LinearLayout c = new LinearLayout(a);
    c.setOrientation(LinearLayout.VERTICAL);
    final TextView preview = Ui.tv(a, "بِسْمِ ٱللَّهِ ٱلرَّحْمَٰنِ ٱلرَّحِيمِ", Ui.FONT_SP[a.store.fontLevel()], Ui.onBar(), false);
    preview.setGravity(Gravity.CENTER);
    preview.setPadding(0, Ui.dp(8), 0, Ui.dp(8));
    c.addView(preview);
    final TextView cur = Ui.ui(a, new String[] {"صغير", "متوسط", "كبير"}[a.store.fontLevel()], 13, Ui.onBarSub(), false);
    cur.setGravity(Gravity.CENTER);
    SeekBar sb = new SeekBar(a);
    sb.setMax(2);
    sb.setProgress(a.store.fontLevel());
    sb.setProgressTintList(android.content.res.ColorStateList.valueOf(Ui.GOLD));
    sb.setThumbTintList(android.content.res.ColorStateList.valueOf(Ui.GOLD));
    sb.setProgressBackgroundTintList(android.content.res.ColorStateList.valueOf(Ui.withAlpha(Ui.WHITE, 0.25f)));
    sb.setPadding(Ui.dp(8), 0, Ui.dp(8), 0);
    c.addView(sb, new LinearLayout.LayoutParams(-1, Ui.dp(44)));
    c.addView(cur);
    sb.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
      public void onProgressChanged(SeekBar x, int p, boolean user) {
        a.store.setFontLevel(p);
        preview.setTextSize(Ui.FONT_SP[p]);
        cur.setText(new String[] {"صغير", "متوسط", "كبير"}[p]);
      }
      public void onStartTrackingTouch(SeekBar x) { }
      public void onStopTrackingTouch(SeekBar x) { }
    });
    TextView note = Ui.ui(a, "يُطبَّق الحجم على نص الآيات ونص التفسير", 12, Ui.onBarSub(), false);
    note.setGravity(Gravity.CENTER);
    note.setPadding(0, Ui.dp(8), 0, Ui.dp(4));
    c.addView(note);
    return sheet(a, "حجم الخط", c);
  }

  /** Default-reciter sheet: radio beside each name, gold check + border for the chosen one. */
  static android.app.Dialog reciterSheet(final MainActivity a) {
    LinearLayout c = new LinearLayout(a);
    c.setOrientation(LinearLayout.VERTICAL);
    int curR = java.util.Arrays.asList(Api.RECITER_IDS).indexOf(a.store.reciter());
    String[] rn = Api.RECITER_NAMES;
    if (curR < 0) {
      rn = java.util.Arrays.copyOf(Api.RECITER_NAMES, Api.RECITER_NAMES.length + 1);
      rn[rn.length - 1] = Reciters.name(a, a.store.reciter());
      curR = rn.length - 1;
    }
    for (int i = 0; i < rn.length; i++) {
      final int k = i;
      boolean sel = i == curR;
      LinearLayout r = new LinearLayout(a);
      r.setGravity(Gravity.CENTER_VERTICAL);
      r.setPadding(Ui.dp(14), 0, Ui.dp(14), 0);
      r.setBackground(Ui.rect(sel ? Ui.withAlpha(Ui.WHITE, 0.10f) : Color.TRANSPARENT, 12, sel ? Ui.GOLD_LINE : 0, sel ? 1 : 0));
      TextView nm = Ui.tv(a, rn[i], 17, Ui.onBar(), sel);
      nm.setMaxLines(1);
      nm.setEllipsize(android.text.TextUtils.TruncateAt.END);
      r.addView(nm, new LinearLayout.LayoutParams(0, -2, 1f));
      if (sel) r.addView(Ui.icon(a, R.drawable.ic_check, 22, Ui.GOLD), new LinearLayout.LayoutParams(Ui.dp(22), Ui.dp(22)));
      else {
        View ring = new View(a);
        ring.setBackground(Ui.oval(Color.TRANSPARENT, Ui.withAlpha(Ui.WHITE, 0.5f), 1.5f));
        r.addView(ring, new LinearLayout.LayoutParams(Ui.dp(18), Ui.dp(18)));
      }
      r.setClickable(true);
      r.setOnClickListener(v -> {
        if (k < Api.RECITER_IDS.length) a.store.setReciter(Api.RECITER_IDS[k]);
        a.showShell(false);
      });
      Ui.press(r);
      c.addView(r, new LinearLayout.LayoutParams(-1, Ui.dp(48)));
      if (i < rn.length - 1) {
        View dv = new View(a);
        dv.setBackgroundColor(Ui.withAlpha(Ui.WHITE, 0.14f));
        LinearLayout.LayoutParams dl = new LinearLayout.LayoutParams(-1, Math.max(1, Ui.dp(1) / 2));
        dl.setMargins(Ui.dp(14), 0, Ui.dp(14), 0);
        c.addView(dv, dl);
      }
    }
    TextView more = Ui.ui(a, "لاختيار قارئ آخر من أكثر من ٢٤٠ قارئاً، افتح أي سورة واضغط اسم القارئ ثم ابحث.", 12, Ui.onBarSub(), false);
    more.setPadding(0, Ui.dp(10), 0, Ui.dp(2));
    c.addView(more);
    return sheet(a, "القارئ الافتراضي", c);
  }

  /** Update-check frequency sheet; the 1-minute choice lives under developer options with a battery warning. */
  static android.app.Dialog freqSheet(final MainActivity a) {
    final int[] mins = {60, 360, 720, 1440, 0};
    final String[] lab = {"كل ساعة", "كل ٦ ساعات", "كل ١٢ ساعة", "يومياً", "يدوياً فقط"};
    LinearLayout c = new LinearLayout(a);
    c.setOrientation(LinearLayout.VERTICAL);
    int cur = a.store.updMin();
    for (int i = 0; i < mins.length; i++) {
      final int m = mins[i];
      boolean sel = cur == m;
      LinearLayout r = new LinearLayout(a);
      r.setGravity(Gravity.CENTER_VERTICAL);
      r.setPadding(Ui.dp(14), 0, Ui.dp(14), 0);
      TextView nm = Ui.ui(a, lab[i], 16, Ui.onBar(), sel);
      r.addView(nm, new LinearLayout.LayoutParams(0, -2, 1f));
      if (sel) r.addView(Ui.icon(a, R.drawable.ic_check, 22, Ui.GOLD), new LinearLayout.LayoutParams(Ui.dp(22), Ui.dp(22)));
      r.setClickable(true);
      r.setOnClickListener(v -> { a.store.setUpdMin(m); UpdateJob.schedule(a); a.showShell(false); });
      Ui.press(r);
      c.addView(r, new LinearLayout.LayoutParams(-1, Ui.dp(46)));
    }
    TextView dev = Ui.ui(a, "خيارات المطوّر", 13, Ui.GOLD, true);
    dev.setPadding(0, Ui.dp(12), 0, Ui.dp(4));
    c.addView(dev);
    LinearLayout r = new LinearLayout(a);
    r.setGravity(Gravity.CENTER_VERTICAL);
    r.setPadding(Ui.dp(14), 0, Ui.dp(14), 0);
    r.addView(Ui.ui(a, "كل دقيقة", 16, Ui.onBar(), cur == 1), new LinearLayout.LayoutParams(0, -2, 1f));
    if (cur == 1) r.addView(Ui.icon(a, R.drawable.ic_check, 22, Ui.GOLD), new LinearLayout.LayoutParams(Ui.dp(22), Ui.dp(22)));
    r.setClickable(true);
    r.setOnClickListener(v -> { a.store.setUpdMin(1); UpdateJob.schedule(a); a.showShell(false); });
    Ui.press(r);
    c.addView(r, new LinearLayout.LayoutParams(-1, Ui.dp(46)));
    TextView warn = Ui.ui(a, "الفحص المتكرر يستهلك البطارية، والفحص كل دقيقة يعمل فقط أثناء فتح التطبيق أو تشغيل التلاوة؛ في الخلفية يحدّده أندرويد بحد أدنى ١٥ دقيقة.", 12, Ui.onBarSub(), false);
    warn.setPadding(0, Ui.dp(6), 0, Ui.dp(2));
    c.addView(warn);
    return sheet(a, "تكرار فحص التحديث", c);
  }

  static String freqLabel(int m) {
    if (m == 0) return "يدوياً فقط";
    if (m == 1) return "كل دقيقة";
    if (m == 15) return "كل ١٥ دقيقة";
    if (m == 60) return "كل ساعة";
    if (m == 360) return "كل ٦ ساعات";
    if (m == 720) return "كل ١٢ ساعة";
    if (m == 1440) return "يومياً";
    return "كل " + arDigits(m + "") + " دقيقة";
  }

  /** Pinned sub-screen header: 44dp back button + title. */
  static LinearLayout subHeader(final MainActivity a, String title) {
    LinearLayout h = new LinearLayout(a);
    h.setGravity(Gravity.CENTER_VERTICAL);
    h.setBackgroundColor(Ui.barSolid());
    h.setElevation(Ui.dp(4));
    h.setMinimumHeight(Ui.dp(56));
    h.setPadding(Ui.dp(8), 0, Ui.dp(12), 0);
    FrameLayout back = Ui.roundButton(a, R.drawable.ic_back, Ui.onBar(), Ui.withAlpha(Ui.WHITE, 0.14f), 44);
    back.setContentDescription("رجوع");
    back.setOnClickListener(v -> settingsBack(a));
    h.addView(back, new LinearLayout.LayoutParams(Ui.dp(44), Ui.dp(44)));
    TextView t = Ui.tv(a, title, 20, Ui.onBar(), true);
    LinearLayout.LayoutParams tl = new LinearLayout.LayoutParams(-2, -2);
    tl.setMarginStart(Ui.dp(12));
    h.addView(t, tl);
    return h;
  }

  // ---- main settings screen (collapsing title + grouped rows) ----

  static void mainSettings(final MainActivity a) {
    FrameLayout f = new FrameLayout(a);
    f.setBackgroundColor(Ui.bg());
    LinearLayout col = page(a);
    final TextView big = Ui.tv(a, "الإعدادات", 28, Ui.text(), true);
    big.setPadding(Ui.dp(6), Ui.dp(6), Ui.dp(6), Ui.dp(14));
    col.addView(big);

    // 1. appearance
    LinearLayout g1 = sGroup(a, col, "المظهر");
    g1.addView(sRow(a, R.drawable.ic_moon, "الوضع الداكن", "يُحفظ اختيارك",
        sToggle(a, Ui.dark, checked -> {
          if (checked == Ui.dark) return;
          a.crossfade(() -> { Ui.dark = checked; a.store.setDark(checked); a.showShell(false); });
        }, "الوضع الداكن"), null));
    sDiv(a, g1);
    g1.addView(sRow(a, R.drawable.ic_list, "نوع الأرقام", null,
        segmented(a, new String[] {"عربية ٠١٢٣", "لاتينية \u20660123\u2069"}, Arabic.latin ? 1 : 0, i -> {
          Arabic.latin = i == 1;
          a.store.setLatin(i == 1);
          a.showShell(false);
        }), null));
    sDiv(a, g1);
    g1.addView(sRow(a, R.drawable.ic_book, "حجم الخط", new String[] {"صغير", "متوسط", "كبير"}[a.store.fontLevel()],
        sValue(a, ""), () -> fontSheet(a)));

    // 2. recitation
    LinearLayout g2 = sGroup(a, col, "التلاوة");
    g2.addView(sRow(a, R.drawable.ic_play, "القارئ الافتراضي", Reciters.name(a, a.store.reciter()),
        sValue(a, ""), () -> reciterSheet(a)));
    sDiv(a, g2);
    g2.addView(sRow(a, R.drawable.ic_repeat, "تلاوة السورة كاملة", "تلاوة متصلة بدون فواصل بين الآيات",
        sToggle(a, a.store.fullAudio(), c -> a.store.setFullAudio(c), "تلاوة السورة كاملة"), null));
    sDiv(a, g2);
    g2.addView(sRow(a, R.drawable.ic_sun, "إبقاء الشاشة مضيئة", "أثناء القراءة والتلاوة",
        sToggle(a, a.store.keepScreen(), c -> a.store.setKeepScreen(c), "إبقاء الشاشة مضيئة"), null));
    sDiv(a, g2);
    g2.addView(sRow(a, R.drawable.ic_book, "تأكيد الانتقال بين السور", "اسأل قبل تجاوز حدود السورة في وضع الصفحات",
        sToggle(a, a.store.confirmCross(), c -> a.store.setConfirmCross(c), "تأكيد الانتقال بين السور"), null));

    // 3. tafsir
    LinearLayout g3 = sGroup(a, col, "التفسير");
    g3.addView(sRow(a, R.drawable.ic_book, "عرض التفسير تحت كل آية", "يبقى زر التفسير في البطاقة في الحالتين",
        sToggle(a, a.store.showTafsir(), c -> a.store.setShowTafsir(c), "عرض التفسير"), null));
    sDiv(a, g3);
    g3.addView(sRow(a, R.drawable.ic_bookmark_on, "التفسير الافتراضي", null,
        segmented(a, new String[] {"الميسر", "الجلالين"}, a.store.tafsirEd().equals("ar.jalalayn") ? 1 : 0, i -> {
          a.store.setTafsirEd(Api.TAFSIR_IDS[i]);
          a.showShell(false);
        }), null));
    sDiv(a, g3);
    long bytes = Api.tafsirBytes();
    String size = bytes < 1024 ? arDigits(bytes + "") + " بايت" : bytes < 1048576 ? arDigits(String.format(java.util.Locale.US, "%.1f", bytes / 1024.0)) + " ك.ب" : arDigits(String.format(java.util.Locale.US, "%.1f", bytes / 1048576.0)) + " م.ب";
    TextView clr = Ui.tv(a, "مسح", 13, Ui.goldText(), true);
    clr.setBackground(Ui.rect(Color.TRANSPARENT, 14, Ui.withAlpha(Ui.GOLD_LINE, 0.55f), 1f));
    clr.setPadding(Ui.dp(14), Ui.dp(6), Ui.dp(14), Ui.dp(6));
    clr.setClickable(true);
    final String sizeF = size;
    clr.setOnClickListener(v -> Ui.confirm(a, "مسح بيانات التفسير", "سيُحذف التفسير المحفوظ على الجهاز (" + sizeF + ")، ويُحمَّل من جديد عند الحاجة وتوفر الإنترنت.", "مسح", () -> {
      a.api.clearTafsir();
      Ui.toast(a, "تم مسح بيانات التفسير");
      a.showShell(false);
    }));
    Ui.press(clr);
    g3.addView(sRow(a, R.drawable.ic_download, "بيانات التفسير المحفوظة", size, clr, null));

    // 3b. offline audio
    LinearLayout gA = sGroup(a, col, "التلاوات بلا إنترنت");
    final String ridA = a.store.reciter();
    final String rnameA = Reciters.name(a, ridA);
    long[] szA = new long[1];
    int dcnt = AudioDl.count(a, ridA, szA);
    String cntS = dcnt == 1 ? "سورة واحدة" : dcnt == 2 ? "سورتان" : dcnt <= 10 ? arDigits(dcnt + "") + " سور" : arDigits(dcnt + "") + " سورة";
    final TextView allB = Ui.tv(a, AudioDl.allRunning() ? "إيقاف" : "تحميل الكل", 13, Ui.goldText(), true);
    allB.setBackground(Ui.rect(Color.TRANSPARENT, 14, Ui.withAlpha(Ui.GOLD_LINE, 0.55f), 1f));
    allB.setPadding(Ui.dp(14), Ui.dp(6), Ui.dp(14), Ui.dp(6));
    allB.setClickable(true);
    allB.setOnClickListener(v -> {
      if (AudioDl.allRunning()) {
        AudioDl.cancelAll();
        Ui.toast(a, "يُلغى التحميل بعد السورة الحالية");
        a.showShell(false);
        return;
      }
      if (!Ui.online(a)) { Ui.noInternet(a); return; }
      Ui.confirm(a, R.drawable.ic_download, "تحميل كل السور", "يُحمَّل صوت القرآن كاملاً بصوت " + rnameA + " للاستماع بلا إنترنت. قد يتجاوز الحجم ٥٠٠ م.ب حسب القارئ، فالأفضل شبكة واي فاي.", "تحميل", "إلغاء", () -> {
        final Reciters.R rcA = Reciters.get(a, ridA);
        final Ui.Prog pd = Ui.downloadDialog(a, "تحميل كل السور", () -> AudioDl.cancelAll());
        pd.progress(0, "بصوت " + rnameA);
        AudioDl.downloadAll(a, rcA, new AudioDl.AllCb() {
          public void one(final int nn, final boolean ok, final int done, final int total) {
            a.ui.post(() -> {
              pd.progress(total > 0 ? done * 100 / total : 0, "سورة " + Surahs.NAMES[nn - 1] + " · " + Arabic.toAr(done) + " من " + Arabic.toAr(total));
              a.showShell(false);
            });
          }
          public void finished(final boolean cancelled) {
            a.ui.post(() -> {
              if (cancelled) pd.close();
              else pd.done("اكتمل تحميل كل السور، تعمل كلها الآن بلا إنترنت");
              a.showShell(false);
            });
          }
        });
        a.showShell(false);
      });
    });
    Ui.press(allB);
    String sumAll = AudioDl.allRunning() ? "جارٍ التحميل في الخلفية… المحمّل حتى الآن: " + cntS : "بصوت " + rnameA;
    gA.addView(sRow(a, R.drawable.ic_download, "تحميل كل السور", sumAll, allB, null));
    if (dcnt == 0) {
      sDiv(a, gA);
      gA.addView(sRow(a, R.drawable.ic_info, "لا توجد سور محمّلة بعد", "حمّل السورة من زرّ التحميل داخل شاشة السورة، أو حمّل الكل دفعة واحدة", null, null));
    } else {
      sDiv(a, gA);
      TextView clrA = Ui.tv(a, "مسح", 13, Ui.goldText(), true);
      clrA.setBackground(Ui.rect(Color.TRANSPARENT, 14, Ui.withAlpha(Ui.GOLD_LINE, 0.55f), 1f));
      clrA.setPadding(Ui.dp(14), Ui.dp(6), Ui.dp(14), Ui.dp(6));
      clrA.setClickable(true);
      final String allSz = AudioDl.fmt(szA[0]);
      clrA.setOnClickListener(v -> Ui.confirm(a, "مسح كل التحميلات", "تُحذف كل السور المحمّلة لهذا القارئ (" + allSz + ") من الجهاز.", "مسح", () -> {
        AudioDl.deleteAll(a, ridA);
        Ui.toast(a, "مُسحت كل التحميلات");
        a.showShell(false);
      }));
      Ui.press(clrA);
      gA.addView(sRow(a, R.drawable.ic_bookmark_on, "السور المحمّلة", cntS + " · " + allSz, clrA, null));
      for (int i = 1; i <= 114; i++) if (AudioDl.has(a, ridA, i)) {
        sDiv(a, gA);
        TextView del = Ui.tv(a, "مسح", 13, Ui.goldText(), true);
        del.setPadding(Ui.dp(10), Ui.dp(4), Ui.dp(10), Ui.dp(4));
        del.setClickable(true);
        final int sn = i;
        del.setOnClickListener(v -> Ui.confirm(a, "حذف التحميل", "يُحذف صوت سورة " + Surahs.NAMES[sn - 1] + " (" + AudioDl.fmt(AudioDl.file(a, ridA, sn).length()) + ") من الجهاز.", "حذف", () -> {
          AudioDl.delete(a, ridA, sn);
          Ui.toast(a, "حُذف التحميل");
          a.showShell(false);
        }));
        Ui.press(del);
        gA.addView(sRow(a, R.drawable.ic_download, "سورة " + Surahs.NAMES[i - 1], AudioDl.fmt(AudioDl.file(a, ridA, i).length()), del, null));
      }
    }

    // 4. adhkar and tasbih
    LinearLayout g4 = sGroup(a, col, "الأذكار والمسبحة");
    g4.addView(sRow(a, R.drawable.ic_sparkle, "اهتزاز عند كل تسبيحة", "اهتزاز خفيف عند الضغط",
        sToggle(a, a.store.vibrate(), c -> a.store.setVibrate(c), "اهتزاز المسبحة"), null));
    sDiv(a, g4);
    g4.addView(sRow(a, R.drawable.ic_next, "الانتقال التلقائي للذكر التالي", "بعد ثانية من اكتمال العدد",
        sToggle(a, a.store.autoAdvance(), c -> a.store.setAutoAdvance(c), "الانتقال التلقائي"), null));

    // 5. notifications
    int nOn = 0;
    for (String id : Notifs.IDS) if (a.store.nOn(id)) nOn++;
    String remSummary = nOn == 0 ? "لا تذكيرات مفعّلة" : nOn == 1 ? "تذكير واحد مفعّل" : nOn == 2 ? "تذكيران مفعّلان" : arDigits(nOn + "") + " تذكيرات مفعّلة";
    LinearLayout g5 = sGroup(a, col, "الإشعارات");
    g5.addView(sRow(a, R.drawable.ic_clock, "التذكيرات", remSummary, sChevron(a), () -> goSub(a, 1)));
    sDiv(a, g5);
    g5.addView(sRow(a, R.drawable.ic_settings, "متقدم", "التحديثات، البطارية، التشخيص", sChevron(a), () -> goSub(a, 2)));

    // 6. about
    LinearLayout g6 = sGroup(a, col, "عن التطبيق");
    LinearLayout ab = new LinearLayout(a);
    ab.setGravity(Gravity.CENTER_VERTICAL);
    ab.setMinimumHeight(Ui.dp(60));
    ab.setPadding(Ui.dp(12), Ui.dp(6), Ui.dp(12), Ui.dp(6));
    android.widget.ImageView logo = new android.widget.ImageView(a);
    logo.setImageResource(R.drawable.ic_launcher_fg);
    logo.setBackground(Ui.rect(Ui.EMERALD, 12, 0, 0));
    logo.setScaleType(android.widget.ImageView.ScaleType.FIT_CENTER);
    ab.addView(logo, new LinearLayout.LayoutParams(Ui.dp(44), Ui.dp(44)));
    LinearLayout at = new LinearLayout(a);
    at.setOrientation(LinearLayout.VERTICAL);
    at.addView(Ui.tv(a, "تطبيق القرآن الكريم", 16, Ui.text(), true));
    at.addView(Ui.ui(a, "الإصدار " + a.versionName, 13, Ui.sub(), false));
    LinearLayout.LayoutParams atl = new LinearLayout.LayoutParams(0, -2, 1f);
    atl.setMarginStart(Ui.dp(12));
    ab.addView(at, atl);
    ab.addView(sChevron(a));
    ab.setClickable(true);
    ab.setOnClickListener(v -> goSub(a, 3));
    Ui.press(ab);
    g6.addView(ab);

    final ScrollView sv = scroll(a, col);
    // collapsing title: a pinned bar fades in as the big title scrolls away
    final LinearLayout bar = new LinearLayout(a);
    bar.setGravity(Gravity.CENTER_VERTICAL);
    bar.setBackgroundColor(Ui.barSolid());
    bar.setElevation(Ui.dp(4));
    bar.setPadding(Ui.dp(16), 0, Ui.dp(16), 0);
    bar.addView(Ui.tv(a, "الإعدادات", 18, Ui.onBar(), true));
    bar.setAlpha(0f);
    f.addView(sv, new FrameLayout.LayoutParams(-1, -1));
    f.addView(bar, new FrameLayout.LayoutParams(-1, Ui.dp(52)));
    sv.setOnScrollChangeListener((v, x, y, ox, oy) -> {
      float t = Math.min(1f, y / (float) Ui.dp(64));
      bar.setAlpha(t);
      big.setAlpha(1f - t);
      big.setTranslationY(-y * 0.35f);
    });
    shellAdd(a, f);
  }

  // ---- reminders sub-screen ----

  static void remindersScreen(final MainActivity a) {
    a.shellContent.addView(subHeader(a, "التذكيرات"));
    LinearLayout col = page(a);

    // permission status card
    boolean enabled = a.notifsOn();
    LinearLayout pc = new LinearLayout(a);
    pc.setOrientation(LinearLayout.VERTICAL);
    pc.setPadding(Ui.dp(14), Ui.dp(12), Ui.dp(14), Ui.dp(12));
    LinearLayout.LayoutParams pcl = new LinearLayout.LayoutParams(-1, -2);
    pcl.bottomMargin = Ui.dp(18);
    pc.setLayoutParams(pcl);
    if (enabled) {
      pc.setBackground(Ui.rect(Ui.withAlpha(Ui.PRIMARY, 0.14f), 14, Ui.withAlpha(Ui.PRIMARY, 0.4f), 1f));
      LinearLayout b = new LinearLayout(a);
      b.setGravity(Gravity.CENTER_VERTICAL);
      b.addView(Ui.icon(a, R.drawable.ic_check, 20, Ui.dark ? Ui.PRIMARY : 0xFF1F6B52), new LinearLayout.LayoutParams(Ui.dp(20), Ui.dp(20)));
      TextView t = Ui.ui(a, "الإشعارات مفعّلة", 15, Ui.dark ? Ui.PRIMARY : 0xFF1F6B52, true);
      LinearLayout.LayoutParams tl = new LinearLayout.LayoutParams(-2, -2);
      tl.setMarginStart(Ui.dp(8));
      b.addView(t, tl);
      pc.addView(b);
    } else {
      pc.setBackground(Ui.rect(Ui.withAlpha(Ui.GOLD, 0.12f), 14, Ui.withAlpha(Ui.GOLD_LINE, 0.5f), 1f));
      pc.addView(Ui.ui(a, "الإشعارات غير مفعّلة للتطبيق في النظام، لذلك لن يظهر أي إشعار", 14, Ui.goldText(), true));
      TextView allow = Ui.button(a, "السماح بالإشعارات", Ui.GOLD, Ui.ON_GOLD);
      allow.setTextSize(14);
      allow.setOnClickListener(v -> a.askNotifications());
      LinearLayout.LayoutParams al = new LinearLayout.LayoutParams(-1, -2);
      al.topMargin = Ui.dp(10);
      pc.addView(allow, al);
    }
    col.addView(pc);

    // one row per reminder: title + repeat summary, time chip and toggle on the left
    int[] ric = {R.drawable.ic_sun, R.drawable.ic_moon, R.drawable.ic_book, R.drawable.ic_mosque};
    LinearLayout g = sGroup(a, col, "التذكيرات");
    for (int i = 0; i < Notifs.IDS.length; i++) {
      final String id = Notifs.IDS[i];
      final boolean on = a.store.nOn(id);
      final int h = a.store.nHour(id, Notifs.defHour(id)), m = a.store.nMin(id, Notifs.defMin(id));
      LinearLayout ctl = new LinearLayout(a);
      ctl.setGravity(Gravity.CENTER_VERTICAL);
      final TextView chipT = Ui.tv(a, fmtTime(h, m), 13, on ? Ui.goldText() : Ui.sub(), true);
      chipT.setBackground(Ui.rect(Ui.withAlpha(Ui.GOLD, on ? 0.16f : 0.06f), 16, 0, 0));
      chipT.setPadding(Ui.dp(12), Ui.dp(6), Ui.dp(12), Ui.dp(6));
      chipT.setAlpha(on ? 1f : 0.45f);
      chipT.setClickable(on);
      chipT.setContentDescription("وقت التذكير");
      chipT.setOnClickListener(v -> {
        if (!a.store.nOn(id)) return;
        int theme = Ui.dark ? android.R.style.Theme_Material_Dialog_Alert : android.R.style.Theme_Material_Light_Dialog_Alert;
        new android.app.TimePickerDialog(a, theme, (tp, hh, mm) -> {
          a.store.setNTime(id, hh, mm);
          a.store.nDone(id);
          Notifs.schedule(a, id);
          a.showShell(false);
        }, h, m, false).show();
      });
      ctl.addView(chipT);
      LinearLayout.LayoutParams tl = new LinearLayout.LayoutParams(Ui.dp(56), Ui.dp(48));
      tl.setMarginStart(Ui.dp(4));
      Toggle tg = new Toggle(a, on);
      tg.setContentDescription(Notifs.label(id));
      tg.setOnChange(c -> {
        a.store.setNOn(id, c);
        if (c) a.askNotifications();
        Notifs.schedule(a, id);
        a.ui.postDelayed(() -> a.showShell(false), 220);
      });
      ctl.addView(tg, tl);
      g.addView(sRow(a, ric[i], Notifs.label(id), Notifs.sub(id), ctl, null));
      if (i < Notifs.IDS.length - 1) sDiv(a, g);
    }

    TextView test = Ui.tv(a, "جرّب إشعاراً الآن", 14, Ui.goldText(), true);
    test.setGravity(Gravity.CENTER);
    test.setBackground(Ui.rect(Color.TRANSPARENT, 14, Ui.withAlpha(Ui.GOLD_LINE, 0.55f), 1f));
    test.setPadding(0, Ui.dp(12), 0, Ui.dp(12));
    test.setClickable(true);
    test.setOnClickListener(v -> {
      if (a.notifsOn()) {
        Notifs.post(a, "morning", true);
        a.ui.postDelayed(() -> Notifs.postPlainTest(a), 3000);
        Ui.toast(a, "أُرسل إشعار تذكير تجريبي، وبعد ٣ ثوانٍ إشعار اختبار");
      } else {
        Ui.toast(a, "الإشعارات غير مفعّلة، فعّلها أولاً");
        a.askNotifications();
      }
    });
    Ui.press(test);
    col.addView(test);
    TextView note = Ui.ui(a, "تعمل التذكيرات في أوقات ثابتة تختارها، وقد يتأخر النظام بضع دقائق لتوفير البطارية.", 12, Ui.sub(), false);
    note.setGravity(Gravity.CENTER);
    note.setPadding(0, Ui.dp(10), 0, 0);
    col.addView(note);
    shellAdd(a, scroll(a, col));
  }

  // ---- advanced sub-screen ----

  static void advancedScreen(final MainActivity a) {
    a.shellContent.addView(subHeader(a, "متقدم"));
    LinearLayout col = page(a);

    // 1. updates
    LinearLayout g1 = sGroup(a, col, "التحديثات");
    g1.addView(sRow(a, R.drawable.ic_download, "إشعار التحديثات", "إشعار واحد لكل إصدار جديد",
        sToggle(a, a.store.updOn(), on -> {
          a.store.setUpdOn(on);
          if (on) a.askNotifications();
          UpdateJob.schedule(a);
        }, "إشعار التحديثات"), null));
    sDiv(a, g1);
    g1.addView(sRow(a, R.drawable.ic_clock, "تكرار فحص التحديث", null, sValue(a, freqLabel(a.store.updMin())), () -> freqSheet(a)));
    sDiv(a, g1);
    g1.addView(sRow(a, R.drawable.ic_repeat, "الفحص المستمر في الخلفية", "خدمة بإشعار صامت صغير كحل أخير",
        "الأنظمة تحدّ من التشغيل في الخلفية: الحد الأدنى للفحص في الخلفية ١٥ دقيقة مهما كان التكرار المختار. هذه الخدمة تُبقي الفحص يعمل إن أوقف النظام الجدولة، وتظهر إشعاراً صامتاً صغيراً يمكنك إيقافه بإطفاء هذا المفتاح.",
        sToggle(a, a.store.keepSvc(), on -> {
          a.store.setKeepSvc(on);
          UpdateJob.schedule(a);
        }, "الفحص المستمر في الخلفية"), null));

    // 2. battery and running
    LinearLayout g2 = sGroup(a, col, "البطارية والتشغيل");
    final boolean ign = batteryIgnored(a);
    g2.addView(sRow(a, R.drawable.ic_sun, "استثناء التطبيق من توفير البطارية", ign ? "التطبيق مُستثنى ✓" : "غير مُستثنى بعد",
        sChevron(a), () -> {
          if (batteryIgnored(a)) { Ui.toast(a, "التطبيق مُستثنى بالفعل"); return; }
          try { a.startActivity(new android.content.Intent(android.provider.Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS, android.net.Uri.parse("package:" + a.getPackageName()))); }
          catch (Exception e) { try { a.startActivity(new android.content.Intent(android.provider.Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS)); } catch (Exception e2) { openAppInfo(a); } }
        }));
    sDiv(a, g2);
    g2.addView(sRow(a, R.drawable.ic_up, "التشغيل التلقائي ومعلومات التطبيق", "يفتح إعدادات النظام",
        sChevron(a), () -> openAutoStart(a)));
    col.addView(troubleCard(a));

    // 3. diagnostics
    LinearLayout g3 = sGroup(a, col, "التشخيص");
    g3.addView(sRow(a, R.drawable.ic_check, "تشخيص الإشعارات", "حالة كل شرط بعلامة صح أو تنبيه",
        sChevron(a), () -> showNotifDiagnostics(a)));

    // 4. reset
    TextView reset = Ui.tv(a, "إعادة ضبط الإعدادات", 14, Ui.goldText(), true);
    reset.setGravity(Gravity.CENTER);
    reset.setBackground(Ui.rect(Ui.withAlpha(Ui.GOLD, 0.07f), 14, Ui.withAlpha(Ui.GOLD_LINE, 0.4f), 1f));
    reset.setPadding(0, Ui.dp(13), 0, Ui.dp(13));
    reset.setClickable(true);
    reset.setOnClickListener(v -> Ui.confirm(a, "إعادة ضبط الإعدادات", "تعود كل الإعدادات إلى الوضع الافتراضي. تبقى العلامات وموضع القراءة وعدّادات الأذكار كما هي.", "إعادة ضبط", () -> {
      a.store.resetSettings();
      Ui.dark = a.store.dark();
      Arabic.latin = a.store.latin();
      UpdateJob.schedule(a);
      Notifs.scheduleAll(a);
      Ui.toast(a, "تمت إعادة ضبط الإعدادات");
      a.showShell(false);
    }));
    Ui.press(reset);
    LinearLayout.LayoutParams rl = new LinearLayout.LayoutParams(-1, -2);
    rl.topMargin = Ui.dp(6);
    col.addView(reset, rl);
    shellAdd(a, scroll(a, col));
  }

  /** Collapsible "if reminders don't arrive" card: auto-expanded on Oppo/Realme/Xiaomi/Samsung, collapsed elsewhere. */
  static LinearLayout troubleCard(final MainActivity a) {
    String man = android.os.Build.MANUFACTURER.toLowerCase(java.util.Locale.US);
    boolean oem = man.contains("oppo") || man.contains("realme") || man.contains("xiaomi") || man.contains("redmi") || man.contains("samsung");
    final LinearLayout c = new LinearLayout(a);
    c.setOrientation(LinearLayout.VERTICAL);
    c.setBackground(Ui.cardBg());
    c.setPadding(Ui.dp(12), Ui.dp(6), Ui.dp(12), Ui.dp(6));
    LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
    lp.bottomMargin = Ui.dp(18);
    c.setLayoutParams(lp);
    final LinearLayout steps = new LinearLayout(a);
    steps.setOrientation(LinearLayout.VERTICAL);
    steps.setVisibility(oem ? View.VISIBLE : View.GONE);
    LinearLayout hd = new LinearLayout(a);
    hd.setGravity(Gravity.CENTER_VERTICAL);
    hd.setMinimumHeight(Ui.dp(48));
    FrameLayout ic = new FrameLayout(a);
    ic.setBackground(Ui.oval(Ui.withAlpha(Ui.GOLD, 0.16f), 0, 0));
    ic.addView(Ui.icon(a, R.drawable.ic_error, 20, Ui.goldText()), new FrameLayout.LayoutParams(Ui.dp(20), Ui.dp(20), Gravity.CENTER));
    hd.addView(ic, new LinearLayout.LayoutParams(Ui.dp(36), Ui.dp(36)));
    TextView t = Ui.ui(a, "إذا لم تصلك التذكيرات", 15, Ui.text(), true);
    LinearLayout.LayoutParams tl = new LinearLayout.LayoutParams(0, -2, 1f);
    tl.setMarginStart(Ui.dp(12));
    hd.addView(t, tl);
    final android.widget.ImageView ch = Ui.icon(a, R.drawable.ic_down, 20, Ui.sub());
    ch.setRotation(oem ? 180f : 0f);
    hd.addView(ch, new LinearLayout.LayoutParams(Ui.dp(20), Ui.dp(20)));
    hd.setClickable(true);
    hd.setOnClickListener(v -> {
      boolean show = steps.getVisibility() != View.VISIBLE;
      steps.setVisibility(show ? View.VISIBLE : View.GONE);
      ch.animate().rotation(show ? 180f : 0f).setDuration(160).start();
    });
    Ui.press(hd);
    c.addView(hd);
    String[] pts = {
        "التشغيل التلقائي ← تفعيل",
        "استخدام البطارية ← السماح بالنشاط في الخلفية",
        "قفل التطبيق في قائمة التطبيقات الأخيرة",
        "قد تختلف التسميات حسب إصدار النظام"};
    for (String pt : pts) {
      LinearLayout r = new LinearLayout(a);
      r.setPadding(Ui.dp(6), Ui.dp(4), Ui.dp(6), Ui.dp(4));
      View dot = new View(a);
      dot.setBackground(Ui.oval(Ui.GOLD, 0, 0));
      LinearLayout.LayoutParams dl = new LinearLayout.LayoutParams(Ui.dp(6), Ui.dp(6));
      dl.topMargin = Ui.dp(7);
      r.addView(dot, dl);
      TextView bt = Ui.ui(a, pt, 13, Ui.sub(), false);
      LinearLayout.LayoutParams bl = new LinearLayout.LayoutParams(0, -2, 1f);
      bl.setMarginStart(Ui.dp(10));
      r.addView(bt, bl);
      steps.addView(r);
    }
    c.addView(steps);
    return c;
  }

  // ---- about sub-screen ----

  static void aboutScreen(final MainActivity a) {
    a.shellContent.addView(subHeader(a, "عن التطبيق"));
    LinearLayout col = page(a);
    col.setGravity(Gravity.CENTER_HORIZONTAL);

    android.widget.ImageView logo = new android.widget.ImageView(a);
    logo.setImageResource(R.drawable.ic_launcher_fg);
    logo.setBackground(Ui.rect(Ui.EMERALD, 20, 0, 0));
    logo.setScaleType(android.widget.ImageView.ScaleType.FIT_CENTER);
    LinearLayout.LayoutParams ll = new LinearLayout.LayoutParams(Ui.dp(88), Ui.dp(88));
    ll.topMargin = Ui.dp(18);
    col.addView(logo, ll);
    TextView nm = Ui.tv(a, "تطبيق القرآن الكريم", 22, Ui.text(), true);
    nm.setPadding(0, Ui.dp(14), 0, 0);
    col.addView(nm);
    col.addView(Ui.ui(a, "الإصدار " + a.versionName, 14, Ui.text(), true));
    TextView dev = Ui.ui(a, "تطوير: \u2066ZA ID LH\u2069", 14, Ui.sub(), false);
    col.addView(dev);

    LinearLayout g1 = sGroup(a, col, "المصادر");
    TextView src = Ui.ui(a, "نص القرآن وبيانات الآيات والتفسير من Al Quran Cloud (alquran.cloud)، والتلاوات الكاملة وقائمة القرّاء من mp3quran.net، وتلاوات الآية بآية من cdn.islamic.network. حقوق التلاوات لأصحابها، وتُبثّ عبر الإنترنت، ولا تُحفظ في التطبيق إلا السور التي تحمّلها بنفسك.", 13, Ui.sub(), false);
    src.setLineSpacing(0f, 1.35f);
    src.setPadding(Ui.dp(10), Ui.dp(8), Ui.dp(10), Ui.dp(10));
    g1.addView(src);

    TextView updBtn = Ui.button(a, "التحقق من وجود تحديث", Ui.chip(), Ui.text());
    updBtn.setTextSize(14);
    updBtn.setOnClickListener(v -> {
      updBtn.setEnabled(false);
      updBtn.setText("جارٍ التحقق…");
      a.io.execute(() -> {
        JSONObject found = null;
        try {
          JSONObject j = new JSONObject(Api.httpGet(MainActivity.updateUrl()));
          if (j.getInt("versionCode") > a.versionCode && j.getString("apkUrl").startsWith("https://")) found = j;
        } catch (Exception ignored) { }
        final JSONObject u = found;
        a.ui.post(() -> {
          updBtn.setEnabled(true);
          updBtn.setText("التحقق من وجود تحديث");
          if (u != null) a.showUpdate(u);
          else Ui.toast(a, "لا يوجد تحديث جديد، أنت على أحدث إصدار");
        });
      });
    });
    LinearLayout.LayoutParams ul = new LinearLayout.LayoutParams(-1, -2);
    ul.topMargin = Ui.dp(6);
    col.addView(updBtn, ul);
    shellAdd(a, scroll(a, col));
  }

  static boolean batteryIgnored(Context a) {
    try { return android.os.Build.VERSION.SDK_INT >= 23 && ((android.os.PowerManager) a.getSystemService(Context.POWER_SERVICE)).isIgnoringBatteryOptimizations(a.getPackageName()); } catch (Throwable e) { return false; }
  }

  static void openAppInfo(MainActivity a) {
    try { a.startActivity(new android.content.Intent(android.provider.Settings.ACTION_APPLICATION_DETAILS_SETTINGS, android.net.Uri.parse("package:" + a.getPackageName()))); } catch (Exception ignored) { }
  }

  /** Opens the OEM auto-start list when this phone has one (Oppo/Realme/ColorOS names, untested), otherwise the app info page. */
  static void openAutoStart(MainActivity a) {
    String[][] cands = {
        {"com.coloros.safecenter", "com.coloros.safecenter.permission.startup.StartupAppListActivity"},
        {"com.coloros.safecenter", "com.coloros.safecenter.startupapp.StartupAppListActivity"},
        {"com.oppo.safe", "com.oppo.safe.permission.startup.StartupAppListActivity"},
        {"com.coloros.oppoguardelf", "com.coloros.powermanager.fuelgaue.PowerUsageModelActivity"}};
    for (String[] cn : cands) {
      try {
        android.content.Intent i = new android.content.Intent().setComponent(new android.content.ComponentName(cn[0], cn[1])).addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK);
        if (a.getPackageManager().resolveActivity(i, 0) != null) { a.startActivity(i); return; }
      } catch (Exception ignored) { }
    }
    openAppInfo(a);
  }

  static String fmtTime(int h, int m) {
    int h12 = h % 12 == 0 ? 12 : h % 12;
    return arDigits(h12 + ":" + (m < 10 ? "0" : "") + m) + (h < 12 ? " ص" : " م");
  }

  static void showNotifDiagnostics(final MainActivity a) {
    StringBuilder sb = new StringBuilder();
    android.app.NotificationManager nm = (android.app.NotificationManager) a.getSystemService(Context.NOTIFICATION_SERVICE);
    sb.append("app: ").append(a.versionName).append(" (").append(a.versionCode).append(")\n");
    sb.append("android: ").append(android.os.Build.VERSION.SDK_INT).append("  ").append(android.os.Build.MANUFACTURER).append(" ").append(android.os.Build.MODEL).append("\n");
    sb.append("areNotificationsEnabled: ").append(nm.areNotificationsEnabled()).append("\n");
    if (android.os.Build.VERSION.SDK_INT >= 33) sb.append("POST_NOTIFICATIONS granted: ").append(a.checkSelfPermission("android.permission.POST_NOTIFICATIONS") == android.content.pm.PackageManager.PERMISSION_GRANTED).append("\n");
    if (android.os.Build.VERSION.SDK_INT >= 26) {
      sb.append("channels:\n");
      for (android.app.NotificationChannel ch : nm.getNotificationChannels()) sb.append("  ").append(ch.getId()).append(" importance=").append(ch.getImportance()).append("\n");
    }
    sb.append("playback service running: ").append(PlaybackService.inst != null).append("   live surah: ").append(SurahScreen.live != null).append("\n");
    sb.append("update toggle: ").append(a.store.updOn()).append("  last notified vc: ").append(a.store.updNotified()).append("\n");
    sb.append("\n--- background update checks (last run) ---\n").append(BgRuns.report(a));
    android.content.SharedPreferences bp = a.getSharedPreferences("bgruns", Context.MODE_PRIVATE);
    java.text.SimpleDateFormat tf = new java.text.SimpleDateFormat("MM-dd HH:mm:ss", java.util.Locale.US);
    sb.append("now: ").append(tf.format(new java.util.Date())).append("  interval: ").append(a.store.updMin()).append(" min\n");
    long aat = bp.getLong("alarm_at", 0);
    sb.append("alarm armed: ").append(bp.getString("alarm_kind", "never")).append(aat == 0 ? "" : ", next at " + tf.format(new java.util.Date(aat))).append("\n");
    try { if (android.os.Build.VERSION.SDK_INT >= 31) sb.append("canScheduleExactAlarms: ").append(((android.app.AlarmManager) a.getSystemService(Context.ALARM_SERVICE)).canScheduleExactAlarms()).append("\n"); } catch (Throwable t) { sb.append("exact alarm check error ").append(t).append("\n"); }
    try {
      android.app.job.JobScheduler js = (android.app.job.JobScheduler) a.getSystemService(Context.JOB_SCHEDULER_SERVICE);
      android.app.job.JobInfo pj = js.getPendingJob(UpdateJob.JOB_ID);
      sb.append("job pending: ").append(pj != null).append(pj == null ? "" : " every " + pj.getIntervalMillis() / 60000 + " min, persisted=" + pj.isPersisted()).append("\n");
    } catch (Throwable t) { sb.append("job check error ").append(t).append("\n"); }
    sb.append("battery optimisation ignored: ").append(batteryIgnored(a)).append("\n");
    try { if (android.os.Build.VERSION.SDK_INT >= 28) sb.append("standby bucket: ").append(((android.app.usage.UsageStatsManager) a.getSystemService(Context.USAGE_STATS_SERVICE)).getAppStandbyBucket()).append(" (10 active, 20 working, 30 frequent, 40 rare, 45 restricted)\n"); } catch (Throwable t) { sb.append("bucket error ").append(t).append("\n"); }
    sb.append("keep-checking service: setting=").append(a.store.keepSvc()).append(" running=").append(KeepService.running).append("\n");
    sb.append("media tile: last duration=").append(PlaybackService.lastDurMeta).append("ms position=").append(PlaybackService.lastPos).append("ms playing=").append(PlaybackService.lastPlayingState).append("\n");
    sb.append("reciters in list: ").append(Reciters.list(a).size()).append("\n");
    sb.append("reminders on: ");
    for (String id : Notifs.IDS) sb.append(id).append("=").append(a.store.nOn(id)).append(" ");
    sb.append("\nactive in shade (ids): ");
    try { for (android.service.notification.StatusBarNotification s : nm.getActiveNotifications()) sb.append(s.getId()).append(" "); } catch (Throwable t) { sb.append("error ").append(t); }
    sb.append("\n\n--- log (last 120) ---\n").append(NLog.all(a));
    android.widget.ScrollView sv = new android.widget.ScrollView(a);
    TextView t = new TextView(a);
    t.setText(sb.toString());
    t.setTextSize(11);
    t.setTypeface(android.graphics.Typeface.MONOSPACE);
    t.setTextDirection(View.TEXT_DIRECTION_LTR);
    t.setGravity(android.view.Gravity.START);
    t.setPadding(Ui.dp(14), Ui.dp(10), Ui.dp(14), Ui.dp(10));
    t.setTextColor(Ui.dark ? 0xFFD2E7DD : 0xFF1A2E26);
    sv.addView(t);
    LinearLayout dbox = Ui.dlgCard(a);
    TextView dti = Ui.tv(a, "تشخيص الإشعارات", 20, Ui.text(), true);
    dti.setGravity(Gravity.CENTER);
    dbox.addView(dti);
    dbox.addView(Ui.ornament(a), new LinearLayout.LayoutParams(-2, -2, Gravity.CENTER_HORIZONTAL));
    LinearLayout.LayoutParams svl = new LinearLayout.LayoutParams(-1, Ui.dp(320));
    svl.topMargin = Ui.dp(10);
    dbox.addView(sv, svl);
    LinearLayout drow = new LinearLayout(a);
    TextView dref = Ui.button(a, "تحديث", Ui.PRIMARY, Ui.ON_PRIMARY);
    TextView dclose = Ui.button(a, "إغلاق", Ui.chip(), Ui.text());
    LinearLayout.LayoutParams dbl = new LinearLayout.LayoutParams(0, Ui.dp(46), 1f);
    dbl.setMargins(Ui.dp(4), Ui.dp(12), Ui.dp(4), 0);
    drow.addView(dref, dbl);
    drow.addView(dclose, dbl);
    dbox.addView(drow);
    final android.app.Dialog ddia = Ui.dlg(a, dbox, 320);
    dref.setOnClickListener(x -> { ddia.dismiss(); showNotifDiagnostics(a); });
    dclose.setOnClickListener(x -> ddia.dismiss());
    ddia.show();
  }

  // ---------- data ----------
  static JSONArray cats, duas;
  /** 0 home, 1 viewer, 2 tasbih, 3 duas list. */
  static int view = 0;
  static boolean fromDuas, finished;
  static int chip = 0;
  static JSONObject group;
  static int idx;
  static final java.util.Set<Integer> continued = new java.util.HashSet<>();

  static void reset() { view = 0; group = null; fromDuas = false; finished = false; }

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
    finished = false;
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

  static String times(int n) {
    if (n == 1) return "مرة واحدة";
    if (n == 2) return "مرتان";
    if (n <= 10) return Arabic.toAr(n) + " مرات";
    return Arabic.toAr(n) + " مرة";
  }

  // ---------- ring ----------
  /** Counter ring. Digits are drawn with Amiri so Arabic-Indic numerals (including zero) look right. */
  static final class Ring extends View {
    float frac;
    String big = "", small = "";
    boolean done;
    float bigDp = 0, smallDp = 14;
    final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
    final RectF rf = new RectF();
    Ring(Context c) { super(c); }
    @Override protected void onDraw(Canvas cv) {
      float w = getWidth(), h = getHeight(), s = Math.min(w, h), sw = Ui.dp(8);
      float cx = w / 2, cy = h / 2, r = s / 2 - sw;
      if (s < Ui.dp(100)) sw = Ui.dp(6);
      r = s / 2 - sw;
      int gold = Ui.dark ? Ui.GOLD : 0xFF6E5500;
      p.setStyle(Paint.Style.FILL);
      p.setColor(done ? gold : Ui.card());
      cv.drawCircle(cx, cy, r, p);
      p.setStyle(Paint.Style.STROKE);
      p.setStrokeWidth(sw);
      p.setStrokeCap(Paint.Cap.ROUND);
      p.setColor(done ? gold : Ui.track());
      cv.drawCircle(cx, cy, r, p);
      p.setColor(gold);
      rf.set(cx - r, cy - r, cx + r, cy + r);
      float f = Math.max(0f, Math.min(1f, frac));
      if (f > 0f) cv.drawArc(rf, -90, -360f * f, false, p);   // counter-clockwise, matches RTL
      p.setStyle(Paint.Style.FILL);
      p.setTextAlign(Paint.Align.CENTER);
      if (done) {
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeWidth(Ui.dp(s < Ui.dp(100) ? 3 : 6));
        p.setStrokeJoin(Paint.Join.ROUND);
        p.setColor(Ui.dark ? Ui.ON_GOLD : 0xFFF7FAF7);
        android.graphics.Path pt = new android.graphics.Path();
        float u = r * 0.45f;
        pt.moveTo(cx - u * 0.9f, cy);
        pt.lineTo(cx - u * 0.2f, cy + u * 0.7f);
        pt.lineTo(cx + u, cy - u * 0.7f);
        cv.drawPath(pt, p);
        return;
      }
      float bp = bigDp > 0 ? Ui.dp(bigDp) : r * 0.62f;
      boolean hasSmall = small != null && !small.isEmpty();
      p.setTypeface(Ui.amiriBold);
      p.setColor(Ui.text());
      p.setTextSize(bp);
      cv.drawText(Arabic.d(big), cx, cy + bp * 0.30f - (hasSmall ? r * 0.15f : 0f), p);
      if (hasSmall) {
        p.setTypeface(Ui.amiri);
        p.setColor(Ui.sub());
        p.setTextSize(Ui.dp(smallDp));
        cv.drawText(Arabic.d(small), cx, cy + r * 0.60f, p);
      }
    }
  }

  /** Horizontal chip row that starts at the right edge, fades at both edges and keeps the picked chip in view. */
  static HorizontalScrollView chipScroller(MainActivity a) {
    HorizontalScrollView hs = Ui.quiet(new HorizontalScrollView(a));
    hs.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
    hs.setHorizontalFadingEdgeEnabled(true);
    hs.setFadingEdgeLength(Ui.dp(24));
    return hs;
  }

  // ---------- adhkar home ----------
  static void adhkar(final MainActivity a) {
    load(a);
    a.store.touchDay();
    if (view == 1 && group != null) { viewer(a); return; }
    if (view == 2) { tasbih(a); return; }
    if (view == 3) { duasList(a); return; }
    a.shellContent.addView(a.header("الأذكار", false));
    LinearLayout col = page(a);

    final HorizontalScrollView hs = chipScroller(a);
    LinearLayout cr = new LinearLayout(a);
    cr.setPadding(Ui.dp(4), 0, Ui.dp(4), 0);
    String[] names = {"الكل", "الصباح والمساء", "النوم", "الصلاة", "الأدعية"};
    TextView picked = null;
    for (int i = 0; i < names.length; i++) {
      final int k = i;
      boolean on = chip == i;
      TextView c = Ui.ui(a, names[i], 14, on ? Ui.ON_GOLD : Ui.text(), true);
      c.setGravity(Gravity.CENTER);
      c.setBackground(Ui.rect(on ? Ui.GOLD : Ui.chip(), 20, on ? 0 : Ui.cardBorder(), 1));
      c.setPadding(Ui.dp(18), 0, Ui.dp(18), 0);
      c.setClickable(true);
      c.setOnClickListener(v -> { chip = k; a.showShell(false); });
      Ui.press(c);
      LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-2, Ui.dp(44));
      lp.setMarginEnd(Ui.dp(8));
      cr.addView(c, lp);
      if (on) picked = c;
    }
    hs.addView(cr);
    final TextView pk = picked;
    hs.post(() -> {
      if (chip == 0) hs.fullScroll(View.FOCUS_RIGHT);
      else if (pk != null) pk.requestRectangleOnScreen(new android.graphics.Rect(0, 0, pk.getWidth(), pk.getHeight()), false);
    });
    LinearLayout.LayoutParams hl = new LinearLayout.LayoutParams(-1, -2);
    hl.bottomMargin = Ui.dp(16);
    col.addView(hs, hl);

    try {
      if (chip == 4) {
        for (int i = 0; i < duas.length(); i++) col.addView(groupCard(a, duas.getJSONObject(i), R.drawable.ic_book, true));
      } else {
        int dc = 0, tc = 0;
        for (int i = 0; i < cats.length(); i++) {
          int[] p = progress(a, cats.getJSONObject(i));
          dc += p[2];
          tc += p[3];
        }
        col.addView(wird(a, tc == 0 ? 0f : dc / (float) tc));
        int shown = 0;
        for (int i = 0; i < cats.length(); i++) {
          JSONObject g = cats.getJSONObject(i);
          String id = g.getString("id");
          boolean show = chip == 0 || (chip == 1 && (id.equals("morning") || id.equals("evening")))
              || (chip == 2 && id.equals("sleep")) || (chip == 3 && id.equals("after_prayer"));
          if (!show) continue;
          shown++;
          int ic = id.equals("morning") ? R.drawable.ic_sun : id.equals("evening") ? R.drawable.ic_moon : id.equals("sleep") ? R.drawable.ic_moon : R.drawable.ic_mosque;
          int[] p = progress(a, g);
          if (p[3] > 0 && p[2] >= p[3]) ic = R.drawable.ic_check;
          col.addView(groupCard(a, g, ic, false));
        }
        if (shown == 0) {
          TextView e = Ui.ui(a, "لا توجد أذكار في هذا القسم", 16, Ui.sub(), true);
          e.setGravity(Gravity.CENTER);
          e.setPadding(0, Ui.dp(32), 0, Ui.dp(32));
          col.addView(e);
        }
        if (chip == 0) {
          TextView sec = Ui.tv(a, "أدوات وأدعية", 18, cardTitle(), true);
          sec.setPadding(Ui.dp(4), Ui.dp(4), 0, Ui.dp(10));
          col.addView(sec);
          col.addView(linkCard(a, "المسبحة الإلكترونية", "عدّاد للتسبيح مع هدف قابل للتغيير", R.drawable.ic_sparkle, () -> { view = 2; a.showShell(false); }));
          col.addView(linkCard(a, "أدعية نبوية مأثورة", "أدعية من حصن المسلم", R.drawable.ic_book, () -> { view = 3; a.showShell(false); }));
        }
      }
    } catch (Exception e) { }
    shellAdd(a, scroll(a, col));
  }

  static View wird(final MainActivity a, float f) {
    LinearLayout c = new LinearLayout(a);
    c.setGravity(Gravity.CENTER_VERTICAL);
    c.setBackground(Ui.heroBg());
    c.setPadding(Ui.dp(18), Ui.dp(16), Ui.dp(18), Ui.dp(16));
    LinearLayout t = new LinearLayout(a);
    t.setOrientation(LinearLayout.VERTICAL);
    t.addView(Ui.ui(a, "ورد اليوم", 14, Ui.GOLD, true));
    t.addView(Ui.tv(a, Arabic.toAr(Math.round(f * 100)) + "٪ مكتمل", 24, Ui.onBar(), true));
    t.addView(Ui.ui(a, "أذكار الصباح والمساء والنوم وبعد الصلاة", 12, Ui.onBarSub(), false));
    LinearLayout hint = new LinearLayout(a);
    hint.setGravity(Gravity.CENTER_VERTICAL);
    hint.setPadding(0, Ui.dp(6), 0, 0);
    hint.addView(Ui.ui(a, "اضغط للتفاصيل", 12, Ui.GOLD, true));
    hint.addView(Ui.icon(a, R.drawable.ic_chevron, 16, Ui.GOLD), new LinearLayout.LayoutParams(Ui.dp(16), Ui.dp(16)));
    t.addView(hint);
    c.addView(t, new LinearLayout.LayoutParams(0, -2, 1f));
    Ring r = new Ring(a);
    r.frac = f;
    r.big = Arabic.toAr(Math.round(f * 100));
    r.done = f >= 0.999f;
    c.addView(r, new LinearLayout.LayoutParams(Ui.dp(72), Ui.dp(72)));
    LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
    lp.bottomMargin = Ui.dp(16);
    c.setLayoutParams(lp);
    c.setClickable(true);
    c.setContentDescription("تفاصيل ورد اليوم");
    c.setOnClickListener(v -> {
      try {
        String[] items = new String[cats.length()];
        Runnable[] acts = new Runnable[cats.length()];
        for (int i = 0; i < cats.length(); i++) {
          JSONObject g = cats.getJSONObject(i);
          int[] p = progress(a, g);
          items[i] = g.getString("title") + " · " + Arabic.toAr(p[0]) + " من " + Arabic.toAr(p[1]);
          acts[i] = () -> { };
        }
        Ui.menu(a, "ورد اليوم: المكتمل من كل مجموعة", items, acts);
      } catch (Exception e) { }
    });
    Ui.press(c);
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
    boolean complete = p[3] > 0 && p[2] >= p[3];
    LinearLayout c = new LinearLayout(a);
    c.setOrientation(LinearLayout.VERTICAL);
    c.setBackground(Ui.cardBg());
    c.setPadding(Ui.dp(16), Ui.dp(14), Ui.dp(16), Ui.dp(14));
    LinearLayout top = new LinearLayout(a);
    top.setGravity(Gravity.CENTER_VERTICAL);
    top.addView(iconSquare(a, icon));
    LinearLayout col = new LinearLayout(a);
    col.setOrientation(LinearLayout.VERTICAL);
    LinearLayout tr = new LinearLayout(a);
    tr.setGravity(Gravity.CENTER_VERTICAL);
    tr.addView(Ui.tv(a, g.getString("title"), 20, Ui.text(), true));
    if (complete) {
      TextView bd = Ui.pill(a, "مكتمل", Ui.dark ? 0xFFF2D570 : 0xFF6E5500, Ui.withAlpha(Ui.GOLD, 0.18f));
      LinearLayout.LayoutParams bl = new LinearLayout.LayoutParams(-2, -2);
      bl.setMarginStart(Ui.dp(8));
      tr.addView(bd, bl);
    }
    col.addView(tr);
    col.addView(Ui.ui(a, Arabic.toAr(p[1]) + " ذكر · أُنجز " + Arabic.toAr(p[0]) + " من " + Arabic.toAr(p[1]), 14, Ui.sub(), false));
    LinearLayout.LayoutParams cl = new LinearLayout.LayoutParams(0, -2, 1f);
    cl.setMarginStart(Ui.dp(14));
    top.addView(col, cl);
    top.addView(Ui.icon(a, R.drawable.ic_chevron, 24, Ui.sub()), new LinearLayout.LayoutParams(Ui.dp(24), Ui.dp(24)));
    c.addView(top);
    final float[] fr = {p[3] == 0 ? 0f : p[2] / (float) p[3]};
    View pb = Ui.progressBar(a, fr, Ui.goldText(), Ui.track());
    LinearLayout.LayoutParams pl = new LinearLayout.LayoutParams(-1, Ui.dp(4));
    pl.topMargin = Ui.dp(12);
    c.addView(pb, pl);
    c.setClickable(true);
    c.setOnClickListener(v -> { group = g; idx = 0; fromDuas = isDua; view = 1; finished = false; a.showShell(false); });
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
    col.addView(Ui.tv(a, title, 20, Ui.text(), true));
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

  /** Feeds horizontal swipes to a detector without taking touches from its children. */
  static final class SwipeLayout extends LinearLayout {
    final android.view.GestureDetector gd;
    SwipeLayout(Context c, final Runnable next, final Runnable prev) {
      super(c);
      gd = new android.view.GestureDetector(c, new android.view.GestureDetector.SimpleOnGestureListener() {
        @Override public boolean onFling(android.view.MotionEvent e1, android.view.MotionEvent e2, float vx, float vy) {
          if (e1 == null || e2 == null) return false;
          float dx = e2.getX() - e1.getX(), dy = e2.getY() - e1.getY();
          if (Math.abs(dx) < Ui.dp(60) || Math.abs(dx) < Math.abs(dy) * 2 || Math.abs(vx) < 600) return false;
          if (dx > 0) next.run(); else prev.run();   // RTL: the next item comes in from the left
          return true;
        }
      });
    }
    @Override public boolean dispatchTouchEvent(android.view.MotionEvent e) {
      gd.onTouchEvent(e);
      return super.dispatchTouchEvent(e);
    }
  }

  // ---------- dhikr viewer ----------
  static void viewer(final MainActivity a) {
    try {
      final JSONArray items = group.getJSONArray("items");
      final String gid = group.getString("id");
      final String gtitle = group.getString("title");
      final int total = items.length();
      if (idx >= total) idx = total - 1;
      if (idx < 0) idx = 0;
      a.shellContent.addView(a.backHeader(gtitle, () -> back(a)));
      if (finished) {
        LinearLayout fin = new LinearLayout(a);
        fin.setOrientation(LinearLayout.VERTICAL);
        fin.setGravity(Gravity.CENTER);
        fin.setBackgroundColor(Ui.bg());
        fin.setPadding(Ui.dp(24), 0, Ui.dp(24), Ui.dp(24));
        FrameLayout mk = new FrameLayout(a);
        mk.setBackground(Ui.oval(Ui.GOLD, 0, 0));
        mk.addView(Ui.icon(a, R.drawable.ic_check, 56, Ui.ON_GOLD), new FrameLayout.LayoutParams(Ui.dp(56), Ui.dp(56), Gravity.CENTER));
        fin.addView(mk, new LinearLayout.LayoutParams(Ui.dp(112), Ui.dp(112)));
        TextView ft = Ui.tv(a, "أتممت " + gtitle + "، بارك الله فيك", 26, Ui.text(), true);
        ft.setGravity(Gravity.CENTER);
        ft.setPadding(0, Ui.dp(24), 0, Ui.dp(24));
        fin.addView(ft);
        TextView rb = Ui.button(a, "رجوع للأذكار", Ui.PRIMARY, Ui.ON_PRIMARY);
        rb.setOnClickListener(v -> { finished = false; view = fromDuas ? 3 : 0; a.showShell(false); });
        fin.addView(rb, new LinearLayout.LayoutParams(Ui.dp(220), Ui.dp(56)));
        shellAdd(a, fin);
        return;
      }
      final JSONObject it = items.getJSONObject(idx);
      final int need = it.getInt("count");
      final boolean last = idx >= total - 1;
      final Runnable goNext = () -> { if (idx < total - 1) { idx++; a.showShell(false); } };
      final Runnable goPrev = () -> { if (idx > 0) { idx--; a.showShell(false); } };
      final SwipeLayout root = new SwipeLayout(a, goNext, goPrev);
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
      card.setPadding(Ui.dp(18), Ui.dp(14), Ui.dp(18), Ui.dp(18));
      // top row: number + count badge, copy and share
      LinearLayout tr = new LinearLayout(a);
      tr.setGravity(Gravity.CENTER_VERTICAL);
      TextView bd = Ui.pill(a, "الذكر " + Arabic.toAr(idx + 1) + " · " + times(need), Ui.dark ? 0xFFF2D570 : 0xFF6E5500, Ui.withAlpha(Ui.GOLD, 0.18f));
      tr.addView(bd);
      tr.addView(new View(a), new LinearLayout.LayoutParams(0, 1, 1f));
      final String shareText = it.getString("text") + (it.optString("ref", "").isEmpty() ? "" : "\n" + it.optString("ref", ""));
      FrameLayout cpy = new FrameLayout(a);
      cpy.addView(Ui.icon(a, R.drawable.ic_copy, 20, Ui.sub()), new FrameLayout.LayoutParams(Ui.dp(20), Ui.dp(20), Gravity.CENTER));
      cpy.setClickable(true);
      cpy.setContentDescription("نسخ الذكر");
      cpy.setOnClickListener(v -> {
        android.content.ClipboardManager cm = (android.content.ClipboardManager) a.getSystemService(Context.CLIPBOARD_SERVICE);
        cm.setPrimaryClip(android.content.ClipData.newPlainText("dhikr", shareText));
        Ui.toast(a, "تم نسخ الذكر");
      });
      Ui.press(cpy);
      tr.addView(cpy, new LinearLayout.LayoutParams(Ui.dp(44), Ui.dp(44)));
      FrameLayout shr = new FrameLayout(a);
      TextView shl = Ui.ui(a, "مشاركة", 12, Ui.sub(), true);
      shl.setGravity(Gravity.CENTER);
      shr.addView(shl, new FrameLayout.LayoutParams(-2, -1, Gravity.CENTER));
      shr.setClickable(true);
      shr.setContentDescription("مشاركة الذكر");
      shr.setOnClickListener(v -> {
        android.content.Intent i = new android.content.Intent(android.content.Intent.ACTION_SEND);
        i.setType("text/plain");
        i.putExtra(android.content.Intent.EXTRA_TEXT, shareText);
        try { a.startActivity(android.content.Intent.createChooser(i, "مشاركة الذكر")); } catch (Exception ignored) { }
      });
      Ui.press(shr);
      tr.addView(shr, new LinearLayout.LayoutParams(Ui.dp(56), Ui.dp(44)));
      card.addView(tr);
      TextView tx = Ui.tv(a, it.getString("text"), 28, Ui.ayahText(), false);
      tx.setGravity(Gravity.CENTER);
      tx.setText(Ui.fixedLine(it.getString("text"), Ui.lineHeight(a, 28, 1.8f)));
      tx.setPadding(0, Ui.dp(8), 0, 0);
      card.addView(tx);
      String ref = it.optString("ref", "");
      if (!ref.isEmpty()) {
        Ui.MaxHScroll rs = new Ui.MaxHScroll(a);
        rs.maxPx = Math.round(a.getResources().getDisplayMetrics().heightPixels * 0.30f);
        TextView rt = Ui.ui(a, ref, 14, Ui.text(), false);
        rt.setGravity(Gravity.START);
        rt.setLineSpacing(0f, 1.3f);
        rt.setPadding(Ui.dp(12), Ui.dp(10), Ui.dp(12), Ui.dp(10));
        rs.addView(rt);
        rs.setBackground(Ui.rect(Ui.medallion(), 12, 0, 0));
        LinearLayout.LayoutParams rl = new LinearLayout.LayoutParams(-1, -2);
        rl.topMargin = Ui.dp(16);
        card.addView(rs, rl);
      }
      ScrollView sv = Ui.quiet(new ScrollView(a));
      sv.setFillViewport(true);
      LinearLayout wrap = new LinearLayout(a);
      wrap.setGravity(Gravity.CENTER_VERTICAL);
      wrap.setPadding(Ui.dp(16), Ui.dp(8), Ui.dp(16), Ui.dp(8));
      wrap.addView(card, new LinearLayout.LayoutParams(-1, -2));
      sv.addView(wrap, new FrameLayout.LayoutParams(-1, -1));
      root.addView(sv, new LinearLayout.LayoutParams(-1, 0, 1f));

      final Ring ring = new Ring(a);
      ring.bigDp = 48;
      ring.smallDp = 14;
      final TextView ctl = Ui.ui(a, "اضغط على البطاقة للتسبيح", 13, Ui.sub(), false);
      ctl.setGravity(Gravity.CENTER);
      ctl.setVisibility(a.store.flag("dhikr_hint") ? View.GONE : View.VISIBLE);
      final Runnable upd = () -> {
        int d = Math.min(need, a.store.dhikr(gid, idx));
        ring.frac = d / (float) need;
        ring.done = d >= need;
        ring.big = Arabic.toAr(d);
        ring.small = "من " + Arabic.toAr(need);
        ring.invalidate();
      };
      upd.run();
      final int myIdx = idx;
      final JSONObject myGroup = group;
      View.OnClickListener tap = v -> {
        int d = a.store.dhikr(gid, idx);
        if (d >= need) return;
        a.store.setDhikr(gid, idx, d + 1);
        buzz(a, d + 1 >= need);
        a.store.setFlag("dhikr_hint");
        ctl.setVisibility(View.GONE);
        upd.run();
        if (d + 1 >= need && a.store.autoAdvance()) {
          a.ui.postDelayed(() -> {
            if (view == 1 && group == myGroup && idx == myIdx && !finished && a.tab == 1) {
              if (myIdx < total - 1) { idx++; a.showShell(false); } else { finished = true; a.showShell(false); }
            }
          }, 1000);
        }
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
      bottom.setPadding(Ui.dp(16), Ui.dp(4), Ui.dp(16), Ui.dp(16));
      bottom.addView(ring, new LinearLayout.LayoutParams(Ui.dp(168), Ui.dp(168)));
      bottom.addView(ctl);
      LinearLayout nav = new LinearLayout(a);
      nav.setGravity(Gravity.CENTER);
      TextView prev = Ui.button(a, "السابق", Ui.chip(), Ui.text());
      TextView rst = Ui.button(a, "إعادة", Ui.chip(), Ui.text());
      TextView next = Ui.button(a, last ? "إنهاء" : "التالي", Ui.PRIMARY, Ui.ON_PRIMARY);
      for (TextView b : new TextView[] {prev, rst, next}) { b.setTextSize(16); b.setMaxLines(1); b.setPadding(Ui.dp(8), 0, Ui.dp(8), 0); }
      prev.setEnabled(idx > 0);
      prev.setAlpha(idx > 0 ? 1f : 0.4f);
      prev.setOnClickListener(v -> goPrev.run());
      next.setOnClickListener(v -> { if (last) { finished = true; a.showShell(false); } else goNext.run(); });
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
  static final String[] PHRASES = {"سبحان الله", "الحمد لله", "الله أكبر", "لا إله إلا الله", "أستغفر الله"};

  static void tasbih(final MainActivity a) {
    a.shellContent.addView(a.backHeader("المسبحة الإلكترونية", () -> back(a)));
    final LinearLayout root = new LinearLayout(a);
    root.setOrientation(LinearLayout.VERTICAL);
    root.setGravity(Gravity.CENTER_HORIZONTAL);
    root.setBackgroundColor(Ui.bg());
    root.setPadding(Ui.dp(16), Ui.dp(16), Ui.dp(16), Ui.dp(24));
    final int ph = Math.max(0, Math.min(PHRASES.length - 1, a.store.tasbihPhrase()));
    // phrase chips (scrolling row, starts at the right)
    final HorizontalScrollView hs = chipScroller(a);
    LinearLayout pr = new LinearLayout(a);
    pr.setPadding(Ui.dp(4), 0, Ui.dp(4), 0);
    TextView picked = null;
    for (int i = 0; i < PHRASES.length; i++) {
      final int k = i;
      boolean on = ph == i;
      TextView c = Ui.tv(a, PHRASES[i], 16, on ? Ui.ON_GOLD : Ui.text(), true);
      c.setGravity(Gravity.CENTER);
      c.setBackground(Ui.rect(on ? Ui.GOLD : Ui.chip(), 20, on ? 0 : Ui.cardBorder(), 1));
      c.setPadding(Ui.dp(16), 0, Ui.dp(16), 0);
      c.setClickable(true);
      c.setOnClickListener(v -> { a.store.setTasbihPhrase(k); a.showShell(false); });
      Ui.press(c);
      LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-2, Ui.dp(44));
      lp.setMarginEnd(Ui.dp(8));
      pr.addView(c, lp);
      if (on) picked = c;
    }
    hs.addView(pr);
    final TextView pk = picked;
    hs.post(() -> {
      if (ph == 0) hs.fullScroll(View.FOCUS_RIGHT);
      else if (pk != null) pk.requestRectangleOnScreen(new android.graphics.Rect(0, 0, pk.getWidth(), pk.getHeight()), false);
    });
    root.addView(hs, new LinearLayout.LayoutParams(-1, -2));
    TextView cur = Ui.tv(a, PHRASES[ph], 36, Ui.ayahText(), true);
    cur.setGravity(Gravity.CENTER);
    LinearLayout.LayoutParams cl = new LinearLayout.LayoutParams(-1, -2);
    cl.topMargin = Ui.dp(16);
    root.addView(cur, cl);
    // goal: 33, 100, custom (saved per dhikr)
    LinearLayout gr = new LinearLayout(a);
    gr.setGravity(Gravity.CENTER);
    gr.addView(Ui.ui(a, "الهدف", 14, Ui.sub(), true));
    final int goal = a.store.tGoal(ph);
    boolean custom = goal != 33 && goal != 100;
    for (final int g : new int[] {33, 100, 0}) {
      boolean on = g == 0 ? custom : goal == g;
      String lbl = g == 0 ? (custom ? "مخصص " + Arabic.toAr(goal) : "مخصص") : Arabic.toAr(g);
      TextView b = Ui.ui(a, lbl, 16, on ? Ui.ON_GOLD : Ui.text(), true);
      b.setGravity(Gravity.CENTER);
      b.setBackground(Ui.rect(on ? Ui.GOLD : Ui.chip(), 20, on ? 0 : Ui.cardBorder(), 1));
      b.setPadding(Ui.dp(14), 0, Ui.dp(14), 0);
      b.setClickable(true);
      if (g == 0) b.setOnClickListener(v -> Ui.numberDialog(a, "هدف مخصص", "من ١ إلى ١٠٠٠٠", 10000, "حفظ", val -> { a.store.setTGoal(ph, val); continued.remove(ph); a.showShell(false); }));
      else b.setOnClickListener(v -> { a.store.setTGoal(ph, g); continued.remove(ph); a.showShell(false); });
      Ui.press(b);
      LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-2, Ui.dp(44));
      lp.setMarginStart(Ui.dp(10));
      lp.width = g == 0 ? -2 : Ui.dp(64);
      gr.addView(b, lp);
    }
    LinearLayout.LayoutParams gl = new LinearLayout.LayoutParams(-1, -2);
    gl.topMargin = Ui.dp(12);
    root.addView(gr, gl);

    final Ring ring = new Ring(a);
    ring.bigDp = 64;
    ring.smallDp = 16;
    final LinearLayout doneBox = new LinearLayout(a);
    final TextView hint = Ui.ui(a, "اضغط للتسبيح", 13, Ui.sub(), false);
    final TextView totalTv = Ui.ui(a, "", 14, Ui.sub(), true);
    final Runnable upd = () -> {
      int c = a.store.tCount(ph);
      boolean fin = c >= goal && !continued.contains(ph);
      ring.frac = Math.min(1f, c / (float) goal);
      ring.done = fin;
      ring.big = Arabic.toAr(c);
      ring.small = "من " + Arabic.toAr(goal);
      ring.invalidate();
      doneBox.setVisibility(fin ? View.VISIBLE : View.GONE);
      hint.setVisibility(fin || a.store.flag("tasbih_hint") ? View.GONE : View.VISIBLE);
      totalTv.setText("إجمالي اليوم: " + Arabic.toAr(a.store.tToday()));
    };
    ring.setContentDescription("اضغط للتسبيح");
    ring.setOnClickListener(v -> {
      int c = a.store.tCount(ph);
      if (c >= goal && !continued.contains(ph)) return;
      c++;
      a.store.setTCount(ph, c);
      a.store.addTToday(1);
      a.store.setFlag("tasbih_hint");
      buzz(a, c == goal);
      upd.run();
    });
    Ui.press(ring);
    LinearLayout.LayoutParams rl = new LinearLayout.LayoutParams(Ui.dp(220), Ui.dp(220));
    rl.topMargin = Ui.dp(16);
    root.addView(ring, rl);
    hint.setGravity(Gravity.CENTER);
    root.addView(hint);
    totalTv.setGravity(Gravity.CENTER);
    totalTv.setPadding(0, Ui.dp(8), 0, Ui.dp(4));
    root.addView(totalTv);
    // goal reached: message + redo / keep counting
    doneBox.setOrientation(LinearLayout.VERTICAL);
    doneBox.setGravity(Gravity.CENTER_HORIZONTAL);
    TextView dm = Ui.tv(a, "أحسنت، أتممت " + Arabic.toAr(goal), 22, Ui.text(), true);
    dm.setGravity(Gravity.CENTER);
    doneBox.addView(dm);
    LinearLayout db = new LinearLayout(a);
    TextView again = Ui.button(a, "إعادة", Ui.chip(), Ui.text());
    TextView more = Ui.button(a, "متابعة العد", Ui.PRIMARY, Ui.ON_PRIMARY);
    LinearLayout.LayoutParams bl = new LinearLayout.LayoutParams(0, Ui.dp(48), 1f);
    bl.setMargins(Ui.dp(4), Ui.dp(10), Ui.dp(4), 0);
    db.addView(more, bl);
    db.addView(again, bl);
    doneBox.addView(db, new LinearLayout.LayoutParams(-1, -2));
    again.setOnClickListener(v -> { a.store.setTCount(ph, 0); continued.remove(ph); upd.run(); });
    more.setOnClickListener(v -> { continued.add(ph); upd.run(); });
    root.addView(doneBox, new LinearLayout.LayoutParams(-1, -2));
    // reset: 48dp high, wide, asks first when the counter is above 100
    TextView rst = Ui.button(a, "إعادة", Ui.chip(), Ui.text());
    rst.setOnClickListener(v -> {
      Runnable doIt = () -> { a.store.setTCount(ph, 0); continued.remove(ph); upd.run(); };
      if (a.store.tCount(ph) > 100) Ui.confirm(a, "إعادة العداد", "سيعود العداد إلى الصفر. هل تريد المتابعة؟", "إعادة", doIt);
      else doIt.run();
    });
    LinearLayout.LayoutParams rbl = new LinearLayout.LayoutParams(Ui.dp(200), Ui.dp(48));
    rbl.topMargin = Ui.dp(12);
    root.addView(rst, rbl);
    upd.run();
    shellAdd(a, scroll(a, root));
  }
}
