package com.zaidlh.quran_app;

import android.graphics.Color;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.SeekBar;
import android.widget.Switch;
import android.widget.TextView;
import java.io.InputStream;
import org.json.JSONArray;
import org.json.JSONObject;

/** Settings and Adhkar screens. They live inside the shell, so the bottom nav stays visible. */
final class Screens {
  private Screens() { }

  // ---------- shared ----------
  static LinearLayout page(MainActivity a) {
    LinearLayout col = new LinearLayout(a);
    col.setOrientation(LinearLayout.VERTICAL);
    col.setPadding(Ui.dp(16), Ui.dp(14), Ui.dp(16), Ui.dp(20));
    return col;
  }

  static ScrollView scroll(MainActivity a, View content) {
    ScrollView sv = new ScrollView(a);
    sv.setFillViewport(false);
    sv.setBackgroundColor(Ui.bg());
    sv.setClipToPadding(false);
    sv.addView(content, new ViewGroup.LayoutParams(-1, -2));
    return sv;
  }

  static LinearLayout card(MainActivity a, String title) {
    LinearLayout c = new LinearLayout(a);
    c.setOrientation(LinearLayout.VERTICAL);
    c.setBackground(Ui.rect(Ui.card(), 18, Ui.border(), 1));
    c.setElevation(Ui.dp(Ui.dark ? 0 : 3));
    c.setPadding(Ui.dp(18), Ui.dp(16), Ui.dp(18), Ui.dp(16));
    if (title != null) {
      TextView t = Ui.tv(a, title, 22, Ui.title(), true);
      t.setPadding(0, 0, 0, Ui.dp(8));
      c.addView(t);
    }
    LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
    lp.bottomMargin = Ui.dp(12);
    c.setLayoutParams(lp);
    return c;
  }

  // ---------- settings ----------
  static void settings(final MainActivity a) {
    a.shellContent.addView(a.header("الإعدادات", false));
    LinearLayout col = page(a);

    // mode
    LinearLayout mode = card(a, "الوضع");
    LinearLayout row = new LinearLayout(a);
    row.setGravity(Gravity.CENTER_VERTICAL);
    row.setMinimumHeight(Ui.dp(52));
    TextView lbl = Ui.bodyTv(a, Ui.dark ? "الوضع الليلي" : "الوضع الفاتح", 17, Ui.text(), false);
    row.addView(lbl, new LinearLayout.LayoutParams(0, -2, 1f));
    final Switch sw = new Switch(a);
    sw.setChecked(Ui.dark);
    int thumbOn = Ui.dark ? 0xFF3FBF8F : 0xFFFFFFFF;
    int thumbOff = Ui.dark ? 0xFF5A7A70 : 0xFFFFFFFF;
    int trackOn = Ui.dark ? Ui.withAlpha(0xFF3FBF8F, 0.55f) : Ui.accent();
    int trackOff = Ui.dark ? Ui.withAlpha(0xFF5A7A70, 0.55f) : 0xFFDDF3EC;
    sw.setThumbTintList(new android.content.res.ColorStateList(
        new int[][] {{android.R.attr.state_checked}, {}}, new int[] {thumbOn, thumbOff}));
    sw.setTrackTintList(new android.content.res.ColorStateList(
        new int[][] {{android.R.attr.state_checked}, {}}, new int[] {trackOn, trackOff}));
    if (Ui.dark) {
      // clear border separating the switch from the card background
      android.graphics.drawable.GradientDrawable outline = new android.graphics.drawable.GradientDrawable();
      outline.setColor(Color.TRANSPARENT);
      outline.setCornerRadius(Ui.dp(20));
      outline.setStroke(Ui.dp(1), 0xFF5A7A70);
      sw.setBackground(outline);
      sw.setPadding(Ui.dp(6), 0, Ui.dp(6), 0);
    }
    sw.setMinHeight(Ui.dp(48));
    sw.setMinWidth(Ui.dp(56));
    sw.setContentDescription("الوضع الليلي");
    sw.setOnCheckedChangeListener((b, checked) -> {
      if (checked == Ui.dark) return;
      a.crossfade(() -> { Ui.dark = checked; a.store.setDark(checked); a.showShell(); });
    });
    row.addView(sw);
    TextView hint = Ui.bodyTv(a, "فاتح / ليلي", 13, Ui.sub(), false);
    mode.addView(row);
    mode.addView(hint);
    col.addView(mode);

    // reciter
    LinearLayout rec = card(a, "القارئ الافتراضي");
    String cur = a.store.reciter();
    for (int i = 0; i < Api.RECITER_IDS.length; i++) {
      final int which = i;
      boolean sel = Api.RECITER_IDS[i].equals(cur);
      LinearLayout r = new LinearLayout(a);
      r.setGravity(Gravity.CENTER_VERTICAL);
      r.setPadding(Ui.dp(14), 0, Ui.dp(12), 0);
      r.setBackground(Ui.rect(sel ? Ui.mint() : Color.TRANSPARENT, 14, 0, 0));
      TextView nm = Ui.bodyTv(a, Api.RECITER_NAMES[i], 17, Ui.text(), sel);
      nm.setMaxLines(1);
      nm.setEllipsize(android.text.TextUtils.TruncateAt.END);
      r.addView(nm, new LinearLayout.LayoutParams(0, -2, 1f));
      if (sel) r.addView(Ui.icon(a, R.drawable.ic_check, 24, Ui.accent()));
      r.setClickable(true);
      r.setOnClickListener(v -> { a.store.setReciter(Api.RECITER_IDS[which]); a.showShell(); });
      Ui.press(r);
      LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, Ui.dp(52));
      lp.topMargin = Ui.dp(4);
      rec.addView(r, lp);
    }
    col.addView(rec);

    // font size
    LinearLayout fs = card(a, "حجم الخط");
    final TextView preview = Ui.tv(a, "بِسْمِ ٱللَّهِ ٱلرَّحْمَٰنِ ٱلرَّحِيمِ", Ui.FONT_SP[a.store.fontLevel()], Ui.text(), false);
    preview.setGravity(Gravity.CENTER);
    preview.setPadding(0, Ui.dp(8), 0, Ui.dp(8));
    fs.addView(preview);
    SeekBar sb = new SeekBar(a);
    sb.setMax(2);
    sb.setProgress(a.store.fontLevel());
    sb.setProgressTintList(android.content.res.ColorStateList.valueOf(Ui.accent()));
    sb.setThumbTintList(android.content.res.ColorStateList.valueOf(Ui.accent()));
    sb.setProgressBackgroundTintList(android.content.res.ColorStateList.valueOf(Ui.mintStrong()));
    sb.setPadding(Ui.dp(16), 0, Ui.dp(16), 0);
    sb.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
      public void onProgressChanged(SeekBar s, int p, boolean user) {
        a.store.setFontLevel(p);
        preview.setTextSize(Ui.FONT_SP[p]);
      }
      public void onStartTrackingTouch(SeekBar s) { }
      public void onStopTrackingTouch(SeekBar s) { }
    });
    fs.addView(sb, new LinearLayout.LayoutParams(-1, Ui.dp(48)));
    LinearLayout labels = new LinearLayout(a);
    String[] ln = {"صغير", "متوسط", "كبير"};
    for (int i = 0; i < 3; i++) {
      TextView t = Ui.bodyTv(a, ln[i], 14, Ui.sub(), false);
      t.setGravity(i == 0 ? Gravity.START : i == 1 ? Gravity.CENTER_HORIZONTAL : Gravity.END);
      labels.addView(t, new LinearLayout.LayoutParams(0, -2, 1f));
    }
    fs.addView(labels);
    col.addView(fs);

    // about
    LinearLayout ab = card(a, "عن التطبيق");
    ab.addView(Ui.tv(a, "القرآن الكريم", 22, Ui.text(), true));
    ab.addView(Ui.bodyTv(a, "الإصدار " + a.versionName, 15, Ui.sub(), false));
    ab.addView(Ui.bodyTv(a, "ZA ID LH", 15, Ui.sub(), false));
    col.addView(ab);

    shellAdd(a, scroll(a, col));
  }

  static void shellAdd(MainActivity a, View v) {
    a.shellContent.addView(v, new LinearLayout.LayoutParams(-1, 0, 1f));
  }

  // ---------- adhkar ----------
  static JSONArray cats;
  static int[][] counters;      // per category, per item
  static int openCat = -1, openItem = 0;

  static void load(MainActivity a) {
    if (cats != null) return;
    try {
      InputStream in = a.getAssets().open("adhkar.json");
      byte[] b = new byte[in.available()];
      int n = 0;
      while (n < b.length) { int r = in.read(b, n, b.length - n); if (r < 0) break; n += r; }
      in.close();
      cats = new JSONObject(new String(b, 0, n, "UTF-8")).getJSONArray("categories");
      counters = new int[cats.length()][];
      for (int i = 0; i < cats.length(); i++) counters[i] = new int[cats.getJSONObject(i).getJSONArray("items").length()];
    } catch (Exception e) {
      cats = new JSONArray();
      counters = new int[0][];
    }
  }

  static void adhkar(final MainActivity a) {
    load(a);
    if (openCat >= 0 && openCat < cats.length()) { adhkarDetail(a); return; }
    openCat = -1;
    a.shellContent.addView(a.header("الأذكار", false));
    LinearLayout col = page(a);
    try {
      for (int i = 0; i < cats.length(); i++) {
        final int ci = i;
        JSONObject c = cats.getJSONObject(i);
        JSONArray items = c.getJSONArray("items");
        int total = 0;
        for (int k = 0; k < items.length(); k++) total += items.getJSONObject(k).optInt("count", 1);
        LinearLayout card = card(a, null);
        card.setGravity(Gravity.CENTER_VERTICAL);
        card.setOrientation(LinearLayout.HORIZONTAL);
        card.setMinimumHeight(Ui.dp(84));
        LinearLayout txt = new LinearLayout(a);
        txt.setOrientation(LinearLayout.VERTICAL);
        txt.addView(Ui.tv(a, c.getString("title"), 24, Ui.text(), true));
        txt.addView(Ui.bodyTv(a, Arabic.toAr(items.length()) + " ذكر · " + Arabic.toAr(total) + " تكرار", 14, Ui.sub(), false));
        card.addView(txt, new LinearLayout.LayoutParams(0, -2, 1f));
        card.addView(Ui.icon(a, R.drawable.ic_chevron, 24, Ui.accent()));
        card.setClickable(true);
        card.setOnClickListener(v -> { openCat = ci; openItem = 0; a.crossfade(a::showShell); });
        Ui.press(card);
        col.addView(card);
      }
    } catch (Exception ignored) { }
    shellAdd(a, scroll(a, col));
  }

  static void adhkarDetail(final MainActivity a) {
    try {
      final JSONObject c = cats.getJSONObject(openCat);
      final JSONArray items = c.getJSONArray("items");
      final int n = items.length();
      if (openItem >= n) openItem = n - 1;
      if (openItem < 0) openItem = 0;
      final JSONObject it = items.getJSONObject(openItem);
      final int target = Math.max(1, it.optInt("count", 1));
      final int[] cnt = counters[openCat];

      LinearLayout head = a.header(c.getString("title"), false);
      android.widget.FrameLayout back = Ui.roundButton(a, R.drawable.ic_back, Ui.WHITE, Ui.soft(), 44);
      back.setContentDescription("رجوع");
      back.setOnClickListener(v -> { openCat = -1; a.crossfade(a::showShell); });
      head.addView(back, 0, new LinearLayout.LayoutParams(Ui.dp(44), Ui.dp(44)));
      ((LinearLayout.LayoutParams) head.getChildAt(1).getLayoutParams()).setMarginStart(Ui.dp(12));
      a.shellContent.addView(head);

      LinearLayout col = new LinearLayout(a);
      col.setOrientation(LinearLayout.VERTICAL);
      col.setPadding(Ui.dp(16), Ui.dp(12), Ui.dp(16), Ui.dp(12));
      col.setBackgroundColor(Ui.bg());

      TextView pos = Ui.bodyTv(a, "الذكر " + Arabic.toAr(openItem + 1) + " من " + Arabic.toAr(n), 15, Ui.sub(), false);
      col.addView(pos);

      // text card: tap anywhere on it to count
      final LinearLayout card = new LinearLayout(a);
      card.setOrientation(LinearLayout.VERTICAL);
      card.setBackground(Ui.rect(Ui.card(), 20, Ui.border(), 1));
      card.setElevation(Ui.dp(Ui.dark ? 0 : 3));
      card.setPadding(Ui.dp(18), Ui.dp(16), Ui.dp(18), Ui.dp(16));
      ScrollView ts = new ScrollView(a);
      LinearLayout inner = new LinearLayout(a);
      inner.setOrientation(LinearLayout.VERTICAL);
      TextView t = Ui.tv(a, "", 24, Ui.text(), false);
      t.setGravity(Gravity.START);
      t.setIncludeFontPadding(false);
      t.setText(Ui.fixedLine(it.getString("text"), Math.round(24f * 1.8f * a.getResources().getDisplayMetrics().scaledDensity)));
      inner.addView(t);
      String ref = it.optString("ref", "");
      if (!ref.isEmpty()) {
        TextView rf = Ui.bodyTv(a, "المصدر: " + ref, 13, Ui.sub(), false);
        rf.setPadding(0, Ui.dp(12), 0, 0);
        inner.addView(rf);
      }
      ts.addView(inner);
      card.addView(ts, new LinearLayout.LayoutParams(-1, 0, 1f));

      // counter
      final TextView counter = Ui.tv(a, "", 28, Ui.dark ? 0xFF0D1A17 : Color.WHITE, true);
      counter.setGravity(Gravity.CENTER);
      counter.setIncludeFontPadding(false);
      counter.setPadding(Ui.dp(16), Ui.dp(10), Ui.dp(16), Ui.dp(10));
      counter.setMinHeight(Ui.dp(72));
      counter.setBackground(Ui.rect((Ui.dark ? 0xFF3FBF8F : 0xFF0E6B55), 28, 0, 0));
      counter.setText((cnt[openItem] >= target ? "✓ " : "") + Arabic.toAr(cnt[openItem]) + " / " + Arabic.toAr(target));
      LinearLayout.LayoutParams cl = new LinearLayout.LayoutParams(-1, Ui.dp(76));
      cl.topMargin = Ui.dp(12);
      card.addView(counter, cl);
      card.setClickable(true);
      card.setOnClickListener(v -> {
        if (cnt[openItem] < target) cnt[openItem]++;
        counter.setText((cnt[openItem] >= target ? "✓ " : "") + Arabic.toAr(cnt[openItem]) + " / " + Arabic.toAr(target));
        counter.setBackground(Ui.rect((Ui.dark ? 0xFF3FBF8F : 0xFF0E6B55), 28, 0, 0));
        v.performHapticFeedback(android.view.HapticFeedbackConstants.VIRTUAL_KEY);
      });
      Ui.press(card);
      LinearLayout.LayoutParams cardLp = new LinearLayout.LayoutParams(-1, 0, 1f);
      cardLp.topMargin = Ui.dp(8);
      col.addView(card, cardLp);

      TextView tip = Ui.bodyTv(a, "اضغط على الذكر للعدّ", 13, Ui.sub(), false);
      tip.setGravity(Gravity.CENTER);
      tip.setPadding(0, Ui.dp(6), 0, Ui.dp(6));
      col.addView(tip, new LinearLayout.LayoutParams(-1, -2));

      LinearLayout row = new LinearLayout(a);
      row.setGravity(Gravity.CENTER);
      int bf = Ui.dark ? 0xFF3FBF8F : 0xFF0E6B55;
      int bt = Ui.dark ? 0xFF0D1A17 : Color.WHITE;
      TextView prev = Ui.button(a, "السابق", bf, bt);
      TextView reset = Ui.button(a, "إعادة الضبط", bf, bt);
      TextView next = Ui.button(a, "التالي", bf, bt);
      for (TextView b : new TextView[] {prev, reset, next}) {
        b.setIncludeFontPadding(false);
        b.setSingleLine(true);
        b.setTextSize(16);
        b.setPadding(Ui.dp(8), Ui.dp(14), Ui.dp(8), Ui.dp(14));
        b.setMinHeight(Ui.dp(56));
      }
      prev.setAlpha(openItem == 0 ? 0.5f : 1f);
      next.setAlpha(openItem == n - 1 ? 0.5f : 1f);
      prev.setOnClickListener(v -> { if (openItem > 0) { openItem--; a.showShell(); } });
      next.setOnClickListener(v -> { if (openItem < n - 1) { openItem++; a.showShell(); } });
      reset.setOnClickListener(v -> {
        cnt[openItem] = 0;
        counter.setText(Arabic.toAr(0) + " / " + Arabic.toAr(target));
        counter.setBackground(Ui.rect((Ui.dark ? 0xFF3FBF8F : 0xFF0E6B55), 28, 0, 0));
      });
      LinearLayout.LayoutParams bl = new LinearLayout.LayoutParams(0, Ui.dp(60), 1f);
      bl.setMargins(Ui.dp(4), 0, Ui.dp(4), 0);
      row.addView(prev, bl);
      row.addView(reset, bl);
      row.addView(next, bl);
      LinearLayout.LayoutParams rowLp = new LinearLayout.LayoutParams(-1, -2);
      rowLp.bottomMargin = Ui.dp(8);
      col.addView(row, rowLp);

      a.shellContent.addView(col, new LinearLayout.LayoutParams(-1, 0, 1f));
    } catch (Exception e) {
      openCat = -1;
      a.shellContent.addView(Ui.tv(a, "تعذّر تحميل الأذكار", 20, Ui.text(), true));
    }
  }
}
