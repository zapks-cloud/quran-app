package com.zaidlh.quran_app;

import android.graphics.Color;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

/** Standalone bookmarks screen: grouped by surah, Amiri one-line preview, save date,
    tap to jump, swipe to delete with undo, delete all with confirmation. */
final class Bookmarks {
  private Bookmarks() { }

  interface Jump { void on(int surah, int ayah, int w0, int w1); }

  /** Full-screen view added over the activity host. close removes it; jump fires on a row tap. */
  static View build(final MainActivity a, final Runnable close, final Jump jump) {
    final FrameLayout root = new FrameLayout(a);
    root.setBackgroundColor(Ui.bg());
    root.setClickable(true);
    root.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);

    final LinearLayout col = new LinearLayout(a);
    col.setOrientation(LinearLayout.VERTICAL);

    // header: back, title, delete-all
    LinearLayout h = new LinearLayout(a);
    h.setGravity(Gravity.CENTER_VERTICAL);
    h.setBackgroundColor(Ui.barSolid());
    h.setElevation(Ui.dp(4));
    h.setPadding(Ui.dp(12), Ui.dp(10), Ui.dp(12), Ui.dp(10));
    h.setMinimumHeight(Ui.dp(64));
    FrameLayout b = Ui.barButton(a, R.drawable.ic_back, 44);
    b.getChildAt(0).setScaleX(-1f);
    b.setContentDescription("رجوع");
    b.setOnClickListener(v -> close.run());
    h.addView(b, new LinearLayout.LayoutParams(Ui.dp(44), Ui.dp(44)));
    TextView t = Ui.tv(a, "العلامات المرجعية", 22, Ui.onBar(), true);
    LinearLayout.LayoutParams tl = new LinearLayout.LayoutParams(0, -2, 1f);
    tl.setMarginStart(Ui.dp(12));
    h.addView(t, tl);
    final TextView delAll = Ui.ui(a, "حذف الكل", 14, Ui.ON_GOLD, true);
    delAll.setGravity(Gravity.CENTER);
    delAll.setBackground(Ui.rect(Ui.GOLD, 18, 0, 0));
    delAll.setPadding(Ui.dp(14), 0, Ui.dp(14), 0);
    delAll.setClickable(true);
    Ui.press(delAll);
    h.addView(delAll, new LinearLayout.LayoutParams(-2, Ui.dp(36)));
    col.addView(h);

    // tabs: العلامات | التمييزات
    final int[] tab = {0};
    final TextView[] tabBtns = new TextView[2];
    final LinearLayout seg = new LinearLayout(a);
    seg.setBackground(Ui.rect(Ui.withAlpha(Ui.WHITE, 0.10f), 18, 0, 0));
    LinearLayout.LayoutParams segl = new LinearLayout.LayoutParams(-1, Ui.dp(38));
    segl.setMargins(Ui.dp(16), Ui.dp(10), Ui.dp(16), 0);
    col.addView(seg, segl);
    final Runnable[] paintTabs = new Runnable[1];
    paintTabs[0] = () -> { };

    final LinearLayout list = new LinearLayout(a);
    list.setOrientation(LinearLayout.VERTICAL);
    list.setPadding(Ui.dp(16), Ui.dp(8), Ui.dp(16), Ui.dp(24));
    final ScrollView sv = Ui.quiet(new ScrollView(a));
    sv.addView(list);
    col.addView(sv, new LinearLayout.LayoutParams(-1, 0, 1f));
    root.addView(col, new FrameLayout.LayoutParams(-1, -1));

    // in-screen snackbar with an undo action
    final LinearLayout snack = new LinearLayout(a);
    snack.setGravity(Gravity.CENTER_VERTICAL);
    snack.setBackground(Ui.rect(Ui.dark ? 0xFF1E3A30 : 0xFF114232, 20, 0, 0));
    snack.setElevation(Ui.dp(8));
    snack.setPadding(Ui.dp(16), 0, Ui.dp(8), 0);
    final TextView snackTx = Ui.ui(a, "", 14, Ui.onBar(), false);
    snack.addView(snackTx, new LinearLayout.LayoutParams(0, -2, 1f));
    final TextView snackAct = Ui.ui(a, "تراجع", 14, Ui.GOLD, true);
    snackAct.setGravity(Gravity.CENTER);
    snackAct.setPadding(Ui.dp(12), 0, Ui.dp(12), 0);
    snackAct.setClickable(true);
    Ui.press(snackAct);
    snack.addView(snackAct, new LinearLayout.LayoutParams(-2, Ui.dp(44)));
    snack.setVisibility(View.GONE);
    FrameLayout.LayoutParams sl = new FrameLayout.LayoutParams(-1, Ui.dp(48), Gravity.BOTTOM);
    sl.setMargins(Ui.dp(16), 0, Ui.dp(16), Ui.dp(16) + a.bottomInset);
    root.addView(snack, sl);
    final Runnable[] snackHide = new Runnable[1];
    final Runnable[] undoRun = new Runnable[1];
    final class Snack implements SnackHost {
      public void show(String msg, Runnable undo) {
        snackTx.setText(msg);
        undoRun[0] = undo;
        snackAct.setVisibility(undo != null ? View.VISIBLE : View.GONE);
        snack.setVisibility(View.VISIBLE);
        snack.setAlpha(0f);
        snack.animate().alpha(1f).setDuration(150).start();
        if (snackHide[0] != null) a.ui.removeCallbacks(snackHide[0]);
        snackHide[0] = () -> snack.animate().alpha(0f).setDuration(180).withEndAction(() -> snack.setVisibility(View.GONE)).start();
        a.ui.postDelayed(snackHide[0], 2600);
      }
    }
    final Snack snackbar = new Snack();
    snackAct.setOnClickListener(v -> {
      if (snackHide[0] != null) a.ui.removeCallbacks(snackHide[0]);
      snack.setVisibility(View.GONE);
      if (undoRun[0] != null) undoRun[0].run();
    });

    final java.util.Map<Integer, String[]> texts = new java.util.HashMap<>();
    final java.util.Map<String, TextView> previews = new java.util.HashMap<>();

    final java.util.Map<String, int[]> hspans = new java.util.HashMap<>(); // "s:a:w0:w1" -> {w0, w1, colorIdx}
    final java.util.Set<Integer> loading = new java.util.HashSet<>();
    final java.util.function.IntConsumer loadSurah = (sn) -> {
      if (texts.containsKey(sn) || loading.contains(sn)) return;
      loading.add(sn);
      a.io.execute(() -> {
        String[] tx = null;
        try { tx = a.api.surahText(sn); } catch (Exception ignored) { }
        texts.put(sn, tx);
        a.ui.post(() -> {
          String[] tt = texts.get(sn);
          for (java.util.Map.Entry<String, TextView> e : previews.entrySet()) {
            String[] k = e.getKey().split(":");
            if (Integer.parseInt(k[0]) != sn) continue;
            int k2 = Integer.parseInt(k[1]);
            String t2 = tt != null && k2 >= 1 && k2 <= tt.length ? tt[k2 - 1] : "";
            int[] hs = hspans.get(e.getKey());
            if (hs != null && !t2.isEmpty()) {
              android.text.SpannableStringBuilder bb = new android.text.SpannableStringBuilder(t2);
              int[][] ws = Words.of(t2);
              if (ws.length > 0) {
                int a0 = Math.max(0, Math.min(hs[0], ws.length - 1));
                int a1 = Math.max(0, Math.min(hs[1], ws.length - 1));
                bb.setSpan(new android.text.style.BackgroundColorSpan(Highlights.bg(hs[2], Ui.dark)), ws[a0][0], ws[a1][1], android.text.Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
              }
              e.getValue().setText(bb);
            } else {
              e.getValue().setText(t2);
            }
          }
        });
      });
    };

    final Runnable[] fill = new Runnable[1];
    paintTabs[0] = () -> {
      seg.removeAllViews();
      String[] names = {"العلامات", "التمييزات"};
      for (int i = 0; i < 2; i++) {
        final int x = i;
        TextView tb = Ui.ui(a, names[i], 14, tab[0] == i ? Ui.ON_GOLD : Ui.sub(), tab[0] == i);
        tb.setGravity(Gravity.CENTER);
        if (tab[0] == i) tb.setBackground(Ui.rect(Ui.GOLD, 18, 0, 0));
        tb.setClickable(true);
        tb.setOnClickListener(v -> {
          tab[0] = x;
          paintTabs[0].run();
          fill[0].run();
        });
        LinearLayout.LayoutParams bl = new LinearLayout.LayoutParams(0, -1, 1f);
        bl.setMargins(Ui.dp(3), Ui.dp(3), Ui.dp(3), Ui.dp(3));
        seg.addView(tb, bl);
        tabBtns[i] = tb;
      }
      t.setText(tab[0] == 0 ? "العلامات المرجعية" : "التمييزات");
    };
    fill[0] = () -> {
      list.removeAllViews();
      previews.clear();
      hspans.clear();
      if (tab[0] == 1) {
        java.util.List<Highlights.H> hls = Highlights.all(a.store);
        delAll.setVisibility(hls.isEmpty() ? View.GONE : View.VISIBLE);
        if (hls.isEmpty()) {
          TextView m = Ui.ui(a, "لا توجد تمييزات بعد. اضغط مطوّلاً على أي كلمة لتمييزها", 15, Ui.sub(), false);
          m.setGravity(Gravity.CENTER);
          m.setLineSpacing(0, 1.4f);
          m.setPadding(Ui.dp(24), Ui.dp(48), Ui.dp(24), 0);
          list.addView(m);
          return;
        }
        int lastS = -1;
        for (final Highlights.H hl : hls) {
          if (hl.s != lastS) {
            lastS = hl.s;
            int cnt = 0;
            for (Highlights.H x : hls) if (x.s == hl.s) cnt++;
            TextView sh = Ui.tv(a, "سورة " + Surahs.NAMES[hl.s - 1] + " (" + Arabic.toAr(cnt) + ")", 17, Ui.goldText(), true);
            sh.setPadding(Ui.dp(4), Ui.dp(14), Ui.dp(4), Ui.dp(6));
            list.addView(sh);
            loadSurah.accept(hl.s);
          }
          list.addView(hlRow(a, hl, texts.get(hl.s), previews, hspans, fill[0], snackbar, jump));
        }
        return;
      }
      java.util.List<long[]> bms = a.store.bookmarksFull();
      delAll.setVisibility(bms.isEmpty() ? View.GONE : View.VISIBLE);
      if (bms.isEmpty()) {
        TextView m = Ui.ui(a, "لا توجد علامات بعد. احفظ علامة من بطاقة أي آية أثناء القراءة.", 15, Ui.sub(), false);
        m.setGravity(Gravity.CENTER);
        m.setLineSpacing(0, 1.4f);
        m.setPadding(Ui.dp(24), Ui.dp(48), Ui.dp(24), 0);
        list.addView(m);
        return;
      }
      int lastSurah = -1;
      for (final long[] bm : bms) {
        final int s = (int) bm[0], ay = (int) bm[1];
        if (s != lastSurah) {
          lastSurah = s;
          int cnt = 0;
          for (long[] x : bms) if (x[0] == s) cnt++;
          TextView sh = Ui.tv(a, "سورة " + Surahs.NAMES[s - 1] + " (" + Arabic.toAr(cnt) + ")", 17, Ui.goldText(), true);
          sh.setPadding(Ui.dp(4), Ui.dp(14), Ui.dp(4), Ui.dp(6));
          list.addView(sh);
          // load this surah's text once for the previews
          loadSurah.accept(s);
        }
        list.addView(row(a, bm, texts.get(s), previews, fill[0], snackbar, jump));
      }
    };

    delAll.setOnClickListener(v -> {
      if (tab[0] == 1) {
        Ui.confirm(a, R.drawable.ic_sparkle, "حذف كل التمييزات",
            "تُحذف كل تمييزات الكلمات المحفوظة.", "حذف الكل", "إلغاء", () -> {
              java.util.List<Highlights.H> old = Highlights.all(a.store);
              for (Highlights.H hh : old) Highlights.remove(a.store, hh);
              fill[0].run();
              snackbar.show("حُذفت كل التمييزات", () -> {
                for (Highlights.H hh : old) Highlights.put(a.store, hh);
                fill[0].run();
              });
            });
        return;
      }
      Ui.confirm(a, R.drawable.ic_bookmark_on, "حذف كل العلامات",
          "تُحذف كل العلامات المرجعية المحفوظة.", "حذف الكل", "إلغاء", () -> {
            java.util.List<long[]> old = a.store.bookmarksFull();
            for (long[] x : old) a.store.toggleBookmark((int) x[0], (int) x[1]);
            fill[0].run();
            snackbar.show("حُذفت كل العلامات", () -> {
              for (long[] x : old) a.store.addBookmark((int) x[0], (int) x[1], x[2]);
              fill[0].run();
            });
          });
    });

    paintTabs[0].run();
    fill[0].run();
    return root;
  }

  /** One highlight row: the ayah line with the word in its color, note when present, reference;
      tap jumps, swipe deletes with undo. */
  static View hlRow(final MainActivity a, final Highlights.H hl, String[] surahText, final java.util.Map<String, TextView> previews,
      final java.util.Map<String, int[]> hspans, final Runnable refresh, final SnackHost snackbar, final Jump jump) {
    final int s = hl.s, ay = hl.a;
    final String key = s + ":" + ay + ":" + hl.w0 + ":" + hl.w1;
    final FrameLayout wrap = new FrameLayout(a);
    LinearLayout back = new LinearLayout(a);
    back.setGravity(Gravity.CENTER);
    back.setBackground(Ui.rect(0xFFB3261E, 16, 0, 0));
    TextView delTx = Ui.ui(a, "حذف", 14, 0xFFFFFFFF, true);
    back.addView(delTx);
    wrap.addView(back, new FrameLayout.LayoutParams(-1, -1));

    final LinearLayout r = new LinearLayout(a);
    r.setOrientation(LinearLayout.VERTICAL);
    r.setBackground(Ui.cardBg());
    r.setPadding(Ui.dp(14), Ui.dp(10), Ui.dp(14), Ui.dp(10));
    TextView pv = Ui.tv(a, surahText != null && ay <= surahText.length ? surahText[ay - 1] : "…", 17, Ui.ayahText(), false);
    pv.setMaxLines(1);
    pv.setEllipsize(android.text.TextUtils.TruncateAt.END);
    previews.put(key, pv);
    hspans.put(key, new int[] {hl.w0, hl.w1, hl.c});
    if (surahText != null && ay <= surahText.length) {
      android.text.SpannableStringBuilder bb = new android.text.SpannableStringBuilder(surahText[ay - 1]);
      int[][] ws = Words.of(surahText[ay - 1]);
      if (ws.length > 0) {
        int a0 = Math.max(0, Math.min(hl.w0, ws.length - 1));
        int a1 = Math.max(0, Math.min(hl.w1, ws.length - 1));
        bb.setSpan(new android.text.style.BackgroundColorSpan(Highlights.bg(hl.c, Ui.dark)), ws[a0][0], ws[a1][1], android.text.Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
      }
      pv.setText(bb);
    }
    r.addView(pv);
    LinearLayout sub = new LinearLayout(a);
    sub.setGravity(Gravity.CENTER_VERTICAL);
    sub.setPadding(0, Ui.dp(4), 0, 0);
    View dot = new View(a);
    dot.setBackground(Ui.oval(Highlights.LIGHT[hl.c & 3], 0, 0));
    sub.addView(dot, new LinearLayout.LayoutParams(Ui.dp(14), Ui.dp(14)));
    TextView ref = Ui.ui(a, "سورة " + Surahs.NAMES[s - 1] + " · الآية " + Arabic.toAr(ay), 13, Ui.sub(), false);
    ref.setPadding(Ui.dp(6), 0, 0, 0);
    sub.addView(ref);
    if (hl.ts > 0) {
      String ds = new java.text.SimpleDateFormat("yyyy/MM/dd", java.util.Locale.US).format(new java.util.Date(hl.ts));
      TextView dt = Ui.ui(a, Screens.arDigits(ds), 12, Ui.sub(), false);
      dt.setPadding(Ui.dp(10), 0, 0, 0);
      sub.addView(dt);
    }
    r.addView(sub);
    if (!hl.note.isEmpty()) {
      TextView nt = Ui.ui(a, "ملاحظة: " + hl.note, 13, Ui.sub(), false);
      nt.setPadding(0, Ui.dp(4), 0, 0);
      nt.setMaxLines(2);
      nt.setEllipsize(android.text.TextUtils.TruncateAt.END);
      r.addView(nt);
    }
    wrap.addView(r, new FrameLayout.LayoutParams(-1, -2));
    FrameLayout outer = new FrameLayout(a);
    outer.setPadding(0, Ui.dp(4), 0, Ui.dp(4));
    outer.addView(wrap);

    final float[] dx0 = new float[1];
    final boolean[] swiping = new boolean[1];
    r.setOnTouchListener((v, e) -> {
      switch (e.getActionMasked()) {
        case MotionEvent.ACTION_DOWN:
          dx0[0] = e.getRawX();
          swiping[0] = false;
          return false;
        case MotionEvent.ACTION_MOVE:
          float dx = e.getRawX() - dx0[0];
          if (!swiping[0] && Math.abs(dx) > Ui.dp(12)) { swiping[0] = true; wrap.requestDisallowInterceptTouchEvent(true); }
          if (swiping[0]) { r.setTranslationX(dx * 0.6f); return true; }
          return false;
        case MotionEvent.ACTION_UP:
          if (swiping[0]) {
            swiping[0] = false;
            if (Math.abs(r.getTranslationX()) > Ui.dp(90)) {
              r.animate().translationX(r.getTranslationX() > 0 ? r.getWidth() : -r.getWidth()).alpha(0f).setDuration(160)
                  .withEndAction(() -> {
                    Highlights.remove(a.store, hl);
                    refresh.run();
                    snackbar.show("حُذف التمييز", () -> { Highlights.put(a.store, hl); refresh.run(); });
                  }).start();
            } else {
              r.animate().translationX(0f).setDuration(140).start();
            }
            return true;
          }
          return false;
        case MotionEvent.ACTION_CANCEL:
          if (swiping[0]) { swiping[0] = false; r.animate().translationX(0f).setDuration(140).start(); return true; }
          return false;
      }
      return false;
    });
    r.setClickable(true);
    r.setOnClickListener(v -> jump.on(s, ay, hl.w0, hl.w1));
    Ui.press(r);
    return outer;
  }

  /** One bookmark row: Amiri preview, reference, date; tap jumps, swipe deletes with undo. */
  static View row(final MainActivity a, final long[] bm, String[] surahText, final java.util.Map<String, TextView> previews,
      final Runnable refresh, final SnackHost snackbar, final Jump jump) {
    final int s = (int) bm[0], ay = (int) bm[1];
    final FrameLayout wrap = new FrameLayout(a);
    // delete backdrop revealed while swiping
    LinearLayout back = new LinearLayout(a);
    back.setGravity(Gravity.CENTER);
    back.setBackground(Ui.rect(0xFFB3261E, 16, 0, 0));
    TextView delTx = Ui.ui(a, "حذف", 14, 0xFFFFFFFF, true);
    back.addView(delTx);
    wrap.addView(back, new FrameLayout.LayoutParams(-1, -1));

    final LinearLayout r = new LinearLayout(a);
    r.setOrientation(LinearLayout.VERTICAL);
    r.setBackground(Ui.cardBg());
    r.setPadding(Ui.dp(14), Ui.dp(10), Ui.dp(14), Ui.dp(10));
    TextView pv = Ui.tv(a, surahText != null && ay <= surahText.length ? surahText[ay - 1] : "…", 17, Ui.ayahText(), false);
    pv.setMaxLines(1);
    pv.setEllipsize(android.text.TextUtils.TruncateAt.END);
    previews.put(s + ":" + ay, pv);
    r.addView(pv);
    LinearLayout sub = new LinearLayout(a);
    sub.setGravity(Gravity.CENTER_VERTICAL);
    sub.setPadding(0, Ui.dp(4), 0, 0);
    sub.addView(Ui.icon(a, R.drawable.ic_bookmark_on, 14, Ui.GOLD), new LinearLayout.LayoutParams(Ui.dp(14), Ui.dp(14)));
    TextView ref = Ui.ui(a, "سورة " + Surahs.NAMES[s - 1] + " · الآية " + Arabic.toAr(ay), 13, Ui.sub(), false);
    ref.setPadding(Ui.dp(6), 0, 0, 0);
    sub.addView(ref);
    if (bm[2] > 0) {
      String ds = new java.text.SimpleDateFormat("yyyy/MM/dd", java.util.Locale.US).format(new java.util.Date(bm[2]));
      TextView dt = Ui.ui(a, Screens.arDigits(ds), 12, Ui.sub(), false);
      dt.setPadding(Ui.dp(10), 0, 0, 0);
      sub.addView(dt);
    }
    r.addView(sub);
    wrap.addView(r, new FrameLayout.LayoutParams(-1, -2));
    FrameLayout outer = new FrameLayout(a);
    outer.setPadding(0, Ui.dp(4), 0, Ui.dp(4));
    outer.addView(wrap);

    final float[] dx0 = new float[1];
    final boolean[] swiping = new boolean[1];
    r.setOnTouchListener((v, e) -> {
      switch (e.getActionMasked()) {
        case MotionEvent.ACTION_DOWN:
          dx0[0] = e.getRawX();
          swiping[0] = false;
          return false; // let the click handler have plain taps
        case MotionEvent.ACTION_MOVE:
          float dx = e.getRawX() - dx0[0];
          if (!swiping[0] && Math.abs(dx) > Ui.dp(12)) { swiping[0] = true; wrap.requestDisallowInterceptTouchEvent(true); }
          if (swiping[0]) { r.setTranslationX(dx * 0.6f); return true; }
          return false;
        case MotionEvent.ACTION_UP:
          if (swiping[0]) {
            swiping[0] = false;
            if (Math.abs(r.getTranslationX()) > Ui.dp(90)) {
              r.animate().translationX(r.getTranslationX() > 0 ? r.getWidth() : -r.getWidth()).alpha(0f).setDuration(160)
                  .withEndAction(() -> {
                    a.store.toggleBookmark(s, ay);
                    refresh.run();
                    snackbar.show("حُذفت العلامة", () -> { a.store.addBookmark(s, ay, bm[2]); refresh.run(); });
                  }).start();
            } else {
              r.animate().translationX(0f).setDuration(140).start();
            }
            return true;
          }
          return false;
        case MotionEvent.ACTION_CANCEL:
          if (swiping[0]) { swiping[0] = false; r.animate().translationX(0f).setDuration(140).start(); return true; }
          return false;
      }
      return false;
    });
    r.setClickable(true);
    r.setOnClickListener(v -> jump.on(s, ay, -1, -1));
    Ui.press(r);
    return outer;
  }

  /** Tiny interface so the row can fire the snackbar without exposing the inner class. */
  interface SnackHost { void show(String msg, Runnable undo); }
}
