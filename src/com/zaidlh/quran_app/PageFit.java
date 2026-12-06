package com.zaidlh.quran_app;

import android.graphics.Paint;
import android.text.Layout;
import android.text.SpannableStringBuilder;
import android.text.Spanned;
import android.text.StaticLayout;
import android.text.TextPaint;

/**
 * One constant text scale for every mushaf page. Computed once per viewport and font
 * level from the bundled Quran text: the smallest scale at which any of the 604 pages
 * still fits its screen without scrolling, so every page shows the same text size.
 * The result is cached in Store; a change of font level or screen size recomputes it.
 */
final class PageFit {
  private static float scale = -1f;   // < 0: not computed yet
  private static String sig = "";
  private static int gen;
  private static boolean busy;

  /** Seeds the in-memory scale from the cached value of a previous run. */
  static synchronized void warm(Store st) {
    if (scale < 0 && st.pageFitScale() > 0) { scale = st.pageFitScale(); sig = st.pageFitSig(); gen++; }
  }

  /** Inputs the constant scale depends on. */
  static String sig(float basePx, int textW, int avail, int padV) {
    return Math.round(basePx) + ":" + textW + ":" + avail + ":" + padV;
  }

  /** The constant scale when it is valid for this signature, -1 otherwise. */
  static synchronized float get(String s) { return sig.equals(s) ? scale : -1f; }

  /** Bumped each time a new scale is stored, so fitted pages know to refit. */
  static synchronized int gen() { return gen; }

  /** Starts a background computation for this signature unless it is current or running. */
  static void request(final MainActivity a, final String s, final float basePx, final int textW,
                      final int avail, final int padV, final Runnable done) {
    synchronized (PageFit.class) {
      if (sig.equals(s)) {
        if (!busy && scale > 0 && done != null) done.run();
        return;
      }
      if (busy) return;
      busy = true;
      sig = s;
    }
    a.io.execute(() -> {
      final float r = compute(a, basePx, textW, avail, padV);
      synchronized (PageFit.class) { scale = r; busy = false; gen++; }
      a.store.setPageFit(s, r);
      if (done != null) a.ui.post(done);
    });
  }

  private static float sp(float v) { return v * Ui.density; }

  /** Approximate height of one TextView line (includeFontPadding) at this pixel size. */
  private static float lineH(float px, boolean bold) {
    TextPaint p = new TextPaint(Paint.ANTI_ALIAS_FLAG);
    p.setTypeface(bold ? Ui.amiriBold : Ui.amiri);
    p.setTextSize(px);
    Paint.FontMetricsInt fm = p.getFontMetricsInt();
    return fm.bottom - fm.top;
  }

  private static StaticLayout layout(CharSequence t, TextPaint tp, int w, float mult) {
    StaticLayout.Builder b = StaticLayout.Builder.obtain(t, 0, t.length(), tp, w)
      .setAlignment(Layout.Alignment.ALIGN_NORMAL)
      .setLineSpacing(0f, mult)
      .setIncludePad(false);
    if (android.os.Build.VERSION.SDK_INT >= 26) b.setJustificationMode(Layout.JUSTIFICATION_MODE_INTER_WORD);
    return b.build();
  }

  /** Same line-spacing rule as the page view: tighter when the text shrinks (floor 0.92). */
  static float multFor(float sc) { return sc >= 1f ? 1.15f : Math.max(0.92f, 1.15f - 0.42f * (1f - sc)); }

  /** Largest scale at which this page content (plus its basmala line) fits availForText. */
  private static float fitScale(CharSequence content, float basePx, int textW, float avail, boolean bsm) {
    TextPaint tp = new TextPaint(Paint.ANTI_ALIAS_FLAG);
    tp.setTypeface(Ui.amiri);
    float bsmH = bsm ? lineH(sp(26), true) + Ui.dp(8) : 0f;
    tp.setTextSize(basePx);
    float h1 = layout(content, tp, textW, multFor(1f)).getHeight() + bsmH;
    if (h1 <= avail) return 1f;
    // binary search: height shrinks as the scale shrinks, lo always fits and hi never does
    float lo = 0.3f, hi = 1f;
    tp.setTextSize(basePx * lo);
    if (layout(content, tp, textW, multFor(lo)).getHeight() + bsmH * lo > avail) return lo;
    for (int i = 0; i < 12; i++) {
      float mid = (lo + hi) / 2f;
      tp.setTextSize(basePx * mid);
      float h = layout(content, tp, textW, multFor(mid)).getHeight() + bsmH * mid;
      if (h <= avail) lo = mid; else hi = mid;
    }
    return lo;
  }

  /** The smallest fit scale across every surah page, exactly as pageRow renders it. */
  private static float compute(MainActivity a, float basePx, int textW, int avail, int padV) {
    Mushaf.load(a);
    if (Mushaf.starts == null) return 1f;
    // fixed chrome of the page card: sura/juz row + gold divider + page number + safety
    float chrome = padV + lineH(sp(17), true) + Ui.dp(11) + lineH(sp(13), false) + Ui.dp(4) + Ui.dp(6);
    float min = 1f;
    for (int s = 1; s <= 114; s++) {
      String[] ay;
      try { ay = a.api.surahText(s); } catch (Exception e) { continue; }
      if (ay == null || ay.length == 0) continue;
      int fp = Mushaf.firstPage(s), lp = Mushaf.pageOf(s, ay.length);
      if (fp == 0 || lp == 0) continue;
      int g0 = Mushaf.globalAyah(s, 1), g1 = Mushaf.globalAyah(s, ay.length);
      for (int p = fp; p <= lp; p++) {
        int next = p < 604 ? Mushaf.starts[p] : 6237;
        int k0 = Math.max(g0, Mushaf.starts[p - 1]) - g0;
        int k1 = Math.min(g1, next - 1) - g0;
        SpannableStringBuilder ssb = new SpannableStringBuilder();
        for (int k = k0; k <= k1 && k < ay.length; k++) {
          if (ay[k] != null) ssb.append(ay[k]);
          int ms = ssb.length();
          ssb.append("  ");
          ssb.setSpan(new SurahScreen.MarkerSpan("٠", 0), ms, ms + 1, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        }
        boolean bsm = s != 1 && s != 9 && p == fp;
        float sc = fitScale(ssb, basePx, textW, avail - chrome, bsm);
        if (sc < min) min = sc;
      }
    }
    return min;
  }
}
