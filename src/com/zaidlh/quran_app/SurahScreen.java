package com.zaidlh.quran_app;

import android.app.AlertDialog;
import android.graphics.Color;
import android.media.AudioAttributes;
import android.media.MediaPlayer;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.BaseAdapter;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.ListView;
import android.widget.TextView;

final class SurahScreen {
  final MainActivity a;
  final int n;
  final int startAyah;
  final Api api;
  final LinearLayout root;
  ListView list;
  TextView status, playBtn, wholeBtn, reciterBtn, errorView;
  String[] ayahs;
  String[] urls;
  int cur;
  boolean playing, whole, loadingAudio;
  MediaPlayer mp;
  final boolean basmala;
  BaseAdapter adapter;

  SurahScreen(MainActivity a, int n, int startAyah) {
    this.a = a;
    this.n = n;
    this.startAyah = startAyah;
    this.api = a.api;
    this.basmala = n != 1 && n != 9;
    this.cur = Math.max(0, startAyah - 1);
    this.root = new LinearLayout(a);
    root.setOrientation(LinearLayout.VERTICAL);
    root.setBackgroundColor(Ui.bg());
    root.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
    build();
    load();
  }

  FrameLayout body;
  LinearLayout player, fullBox, miniRow;
  ProgressBar progress, spinner;
  View loader;
  TextView miniStatus, miniPlay;
  boolean collapsed;
  boolean singleOnly;

  void build() {
    // pinned header (outside the list, so it never scrolls away)
    LinearLayout head = new LinearLayout(a);
    head.setOrientation(LinearLayout.HORIZONTAL);
    head.setGravity(Gravity.CENTER_VERTICAL);
    head.setBackgroundColor(Ui.NAVY);
    head.setPadding(Ui.dp(10), Ui.dp(8), Ui.dp(10), Ui.dp(8));
    TextView back = Ui.tv(a, "\u2192", 22, Ui.ORANGE, true);
    back.setGravity(Gravity.CENTER);
    back.setBackground(Ui.rect(Ui.NAVY_CARD, 24, Ui.ORANGE, 1));
    back.setContentDescription("رجوع");
    back.setOnClickListener(v -> a.closeSurah());
    head.addView(back, new LinearLayout.LayoutParams(Ui.dp(48), Ui.dp(48)));
    LinearLayout t = new LinearLayout(a);
    t.setOrientation(LinearLayout.VERTICAL);
    t.setGravity(Gravity.CENTER);
    TextView title = Ui.tv(a, "سورة " + Surahs.NAMES[n - 1], 22, Ui.OFFWHITE, true);
    title.setGravity(Gravity.CENTER);
    TextView sub = Ui.tv(a, Arabic.ayahCount(Surahs.AYAHS[n - 1]) + " · " + (Surahs.MAKKI[n - 1] ? "مكية" : "مدنية"), 13, Ui.withAlpha(Ui.OFFWHITE, 0.75f), false);
    sub.setGravity(Gravity.CENTER);
    t.addView(title);
    t.addView(sub);
    head.addView(t, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
    head.addView(new View(a), new LinearLayout.LayoutParams(Ui.dp(48), 1));
    root.addView(head);

    body = new FrameLayout(a);
    body.setBackgroundColor(Ui.bg());
    root.addView(body, new LinearLayout.LayoutParams(-1, 0, 1f));
    root.addView(a.buildNav(0, true));

    list = new ListView(a);
    list.setDivider(null);
    list.setSelector(new android.graphics.drawable.ColorDrawable(Color.TRANSPARENT));
    list.setClipToPadding(false);
    list.setBackgroundColor(Ui.bg());
    list.setVisibility(View.GONE);
    body.addView(list, new FrameLayout.LayoutParams(-1, -1));

    LinearLayout ld = new LinearLayout(a);
    ld.setOrientation(LinearLayout.VERTICAL);
    ld.setGravity(Gravity.CENTER);
    spinner = new ProgressBar(a);
    spinner.setIndeterminateTintList(android.content.res.ColorStateList.valueOf(Ui.ORANGE));
    ld.addView(spinner, new LinearLayout.LayoutParams(Ui.dp(48), Ui.dp(48)));
    TextView lt = Ui.tv(a, "جارٍ التحميل…", 16, Ui.sub(), false);
    lt.setGravity(Gravity.CENTER);
    lt.setPadding(0, Ui.dp(10), 0, 0);
    ld.addView(lt);
    loader = ld;
    body.addView(loader, new FrameLayout.LayoutParams(-1, -1));

    // player overlay at the bottom of the content area, directly above the nav bar
    player = new LinearLayout(a);
    player.setOrientation(LinearLayout.VERTICAL);
    player.setBackgroundColor(Ui.NAVY);
    player.setPadding(Ui.dp(12), Ui.dp(6), Ui.dp(12), Ui.dp(8));
    FrameLayout.LayoutParams plp = new FrameLayout.LayoutParams(-1, -2, Gravity.BOTTOM);
    body.addView(player, plp);
    player.addOnLayoutChangeListener((v, l, tp, r, b, ol, ot, or2, ob) -> {
      int h = b - tp;
      if (list.getPaddingBottom() != h + Ui.dp(8)) list.setPadding(0, 0, 0, h + Ui.dp(8));
    });

    int soft = Ui.withAlpha(Ui.OFFWHITE, 0.14f);
    // collapsed (mini) row
    miniRow = new LinearLayout(a);
    miniRow.setGravity(Gravity.CENTER_VERTICAL);
    miniStatus = Ui.tv(a, "", 14, Ui.OFFWHITE, false);
    miniRow.addView(miniStatus, new LinearLayout.LayoutParams(0, -2, 1f));
    miniPlay = Ui.button(a, "تشغيل", Ui.ORANGE, Ui.NAVY);
    miniPlay.setTextSize(14);
    miniPlay.setPadding(Ui.dp(14), Ui.dp(6), Ui.dp(14), Ui.dp(6));
    miniPlay.setOnClickListener(v -> toggle());
    TextView expand = Ui.button(a, "توسيع", soft, Ui.OFFWHITE);
    expand.setTextSize(14);
    expand.setPadding(Ui.dp(14), Ui.dp(6), Ui.dp(14), Ui.dp(6));
    expand.setOnClickListener(v -> setCollapsed(false));
    LinearLayout.LayoutParams mlp = new LinearLayout.LayoutParams(-2, -2);
    mlp.setMargins(Ui.dp(4), 0, Ui.dp(4), 0);
    miniRow.addView(miniPlay, mlp);
    miniRow.addView(expand, mlp);
    player.addView(miniRow);

    // full box
    fullBox = new LinearLayout(a);
    fullBox.setOrientation(LinearLayout.VERTICAL);
    progress = new ProgressBar(a, null, android.R.attr.progressBarStyleHorizontal);
    progress.setProgressTintList(android.content.res.ColorStateList.valueOf(Ui.ORANGE));
    progress.setProgressBackgroundTintList(android.content.res.ColorStateList.valueOf(Ui.withAlpha(Ui.OFFWHITE, 0.2f)));
    progress.setMax(100);
    LinearLayout.LayoutParams pgl = new LinearLayout.LayoutParams(-1, Ui.dp(6));
    pgl.setMargins(0, Ui.dp(2), 0, Ui.dp(2));
    fullBox.addView(progress, pgl);
    LinearLayout top = new LinearLayout(a);
    top.setGravity(Gravity.CENTER_VERTICAL);
    status = Ui.tv(a, "", 14, Ui.OFFWHITE, false);
    top.addView(status, new LinearLayout.LayoutParams(0, -2, 1f));
    TextView fold = Ui.button(a, "طيّ", soft, Ui.OFFWHITE);
    fold.setTextSize(13);
    fold.setPadding(Ui.dp(14), Ui.dp(4), Ui.dp(14), Ui.dp(4));
    fold.setOnClickListener(v -> setCollapsed(true));
    top.addView(fold);
    fullBox.addView(top);
    LinearLayout row = new LinearLayout(a);
    row.setGravity(Gravity.CENTER);
    TextView next = Ui.button(a, "التالية", soft, Ui.OFFWHITE);
    TextView prev = Ui.button(a, "السابقة", soft, Ui.OFFWHITE);
    playBtn = Ui.button(a, "تشغيل", Ui.ORANGE, Ui.NAVY);
    for (TextView b : new TextView[] {next, prev, playBtn}) { b.setTextSize(15); b.setPadding(Ui.dp(10), Ui.dp(9), Ui.dp(10), Ui.dp(9)); }
    prev.setOnClickListener(v -> step(-1));
    next.setOnClickListener(v -> step(1));
    playBtn.setOnClickListener(v -> toggle());
    LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
    lp.setMargins(Ui.dp(4), Ui.dp(4), Ui.dp(4), Ui.dp(4));
    row.addView(prev, lp);
    row.addView(playBtn, lp);
    row.addView(next, lp);
    fullBox.addView(row);
    LinearLayout row2 = new LinearLayout(a);
    row2.setGravity(Gravity.CENTER);
    wholeBtn = Ui.button(a, "تشغيل السورة كاملة", soft, Ui.OFFWHITE);
    wholeBtn.setTextSize(14);
    wholeBtn.setPadding(Ui.dp(8), Ui.dp(8), Ui.dp(8), Ui.dp(8));
    wholeBtn.setOnClickListener(v -> { whole = !whole; updateBar(); });
    reciterBtn = Ui.button(a, "", soft, Ui.OFFWHITE);
    reciterBtn.setTextSize(14);
    reciterBtn.setPadding(Ui.dp(8), Ui.dp(8), Ui.dp(8), Ui.dp(8));
    reciterBtn.setOnClickListener(v -> pickReciter());
    row2.addView(wholeBtn, lp);
    row2.addView(reciterBtn, lp);
    fullBox.addView(row2);
    player.addView(fullBox);
    setCollapsed(false);
  }

  void setCollapsed(boolean c) {
    collapsed = c;
    fullBox.setVisibility(c ? View.GONE : View.VISIBLE);
    miniRow.setVisibility(c ? View.VISIBLE : View.GONE);
    updateBar();
  }

  void updateBar() {
    playBtn.setText(playing ? "إيقاف مؤقت" : "تشغيل");
    miniPlay.setText(playing ? "إيقاف" : "تشغيل");
    int soft = Ui.withAlpha(Ui.OFFWHITE, 0.14f);
    wholeBtn.setBackground(Ui.rect(whole ? Ui.ORANGE : soft, 14, 0, 0));
    wholeBtn.setTextColor(whole ? Ui.NAVY : Ui.OFFWHITE);
    int idx = Math.max(0, java.util.Arrays.asList(Api.RECITER_IDS).indexOf(a.store.reciter()));
    reciterBtn.setText("القارئ: " + Api.RECITER_NAMES[idx]);
    if (ayahs != null) progress.setProgress((cur + 1) * 100 / ayahs.length);
    if (ayahs != null && !loadingAudio && !statusLocked) {
      String s = "الآية " + Arabic.toAr(cur + 1) + " من " + Arabic.toAr(ayahs.length);
      status.setText(s);
      miniStatus.setText("سورة " + Surahs.NAMES[n - 1] + " · " + s);
    }
    if (adapter != null) adapter.notifyDataSetChanged();
  }

  boolean statusLocked;

  void setStatus(String s) {
    statusLocked = s != null;
    if (s != null) { status.setText(s); miniStatus.setText(s); }
    else updateBar();
  }

  View errorBox;

  void load() {
    if (errorBox != null) { body.removeView(errorBox); errorBox = null; }
    list.setVisibility(View.GONE);
    loader.setVisibility(View.VISIBLE);
    status.setText("جارٍ التحميل…");
    a.io.execute(() -> {
      try {
        String[] t = api.surahText(n);
        a.ui.post(() -> showAyahs(t));
      } catch (Exception e) {
        a.ui.post(this::showError);
      }
    });
  }

  void showError() {
    loader.setVisibility(View.GONE);
    status.setText("تعذّر تحميل السورة");
    miniStatus.setText("تعذّر تحميل السورة");
    LinearLayout box = new LinearLayout(a);
    box.setOrientation(LinearLayout.VERTICAL);
    box.setGravity(Gravity.CENTER);
    box.setBackgroundColor(Ui.bg());
    TextView m = Ui.tv(a, "تعذّر تحميل السورة", 20, Ui.text(), true);
    m.setGravity(Gravity.CENTER);
    box.addView(m);
    TextView retry = Ui.button(a, "إعادة المحاولة", Ui.ORANGE, Ui.NAVY);
    LinearLayout.LayoutParams rl = new LinearLayout.LayoutParams(-2, -2);
    rl.topMargin = Ui.dp(16);
    box.addView(retry, rl);
    retry.setOnClickListener(v -> load());
    errorBox = box;
    body.addView(box, 1, new FrameLayout.LayoutParams(-1, -1));
  }

  View card(int k) {
    final boolean sel = k == cur;
    LinearLayout c = new LinearLayout(a);
    c.setOrientation(LinearLayout.VERTICAL);
    c.setBackground(Ui.rect(Ui.card(), 16, sel ? Ui.ORANGE : Ui.border(), sel ? 3 : 1));
    c.setPadding(Ui.dp(16), Ui.dp(10), Ui.dp(16), Ui.dp(12));
    LinearLayout top = new LinearLayout(a);
    top.setGravity(Gravity.CENTER_VERTICAL);
    TextView num = Ui.tv(a, Arabic.toAr(k + 1), 15, sel ? Ui.NAVY : Ui.text(), true);
    num.setGravity(Gravity.CENTER);
    num.setBackground(Ui.rect(sel ? Ui.ORANGE : Color.TRANSPARENT, 18, sel ? Ui.ORANGE : Ui.border(), 2));
    top.addView(num, new LinearLayout.LayoutParams(Ui.dp(36), Ui.dp(36)));
    top.addView(new View(a), new LinearLayout.LayoutParams(0, 1, 1f));
    boolean nowPlaying = playing && sel;
    TextView pb = Ui.button(a, nowPlaying ? "إيقاف" : "تشغيل", sel ? Ui.ORANGE : Ui.withAlpha(Ui.text(), 0.10f), sel ? Ui.NAVY : Ui.text());
    pb.setTextSize(14);
    pb.setPadding(Ui.dp(16), Ui.dp(6), Ui.dp(16), Ui.dp(6));
    final int kk = k;
    pb.setOnClickListener(x -> {
      if (playing && cur == kk) { pause(); return; }
      cur = kk;
      singleOnly = true;
      save();
      stop();
      play();
    });
    top.addView(pb);
    c.addView(top);
    TextView v = Ui.tv(a, ayahs[k], 26, Ui.text(), false);
    v.setGravity(Gravity.START);
    v.setLineSpacing(0, 1.7f);
    v.setPadding(0, Ui.dp(8), 0, 0);
    c.addView(v);
    c.setOnClickListener(x -> { cur = kk; save(); setCollapsed(false); });
    FrameLayout w = new FrameLayout(a);
    w.setPadding(Ui.dp(14), Ui.dp(6), Ui.dp(14), Ui.dp(6));
    w.addView(c);
    return w;
  }

  void showAyahs(String[] t) {
    ayahs = t;
    if (cur >= t.length) cur = 0;
    loader.setVisibility(View.GONE);
    list.setVisibility(View.VISIBLE);
    adapter = new BaseAdapter() {
      public int getCount() { return ayahs.length + (basmala ? 1 : 0); }
      public Object getItem(int i) { return null; }
      public long getItemId(int i) { return i; }
      public View getView(int i, View c, ViewGroup p) {
        if (basmala && i == 0) {
          TextView b = Ui.tv(a, "بِسْمِ ٱللَّهِ ٱلرَّحْمَٰنِ ٱلرَّحِيمِ", 28, Ui.text(), true);
          b.setTypeface(Ui.amiriBold);
          b.setGravity(Gravity.CENTER);
          b.setPadding(Ui.dp(16), Ui.dp(20), Ui.dp(16), Ui.dp(10));
          return b;
        }
        return card(i - (basmala ? 1 : 0));
      }
    };
    list.setAdapter(adapter);
    final int pos = cur + (basmala ? 1 : 0);
    if (cur > 0) {
      list.setSelection(pos);
      list.post(() -> list.setSelection(pos));
    }
    status.setText("");
    updateBar();
  }

  void save() { a.store.setLastRead(n, cur + 1); }

  void pickReciter() {
    int idx = Math.max(0, java.util.Arrays.asList(Api.RECITER_IDS).indexOf(a.store.reciter()));
    AlertDialog d = new AlertDialog.Builder(a)
        .setTitle("القارئ")
        .setSingleChoiceItems(Api.RECITER_NAMES, idx, (dlg, which) -> {
          a.store.setReciter(Api.RECITER_IDS[which]);
          urls = null;
          boolean was = playing;
          stop();
          dlg.dismiss();
          updateBar();
          if (was) play();
        }).create();
    d.show();
  }

  void toggle() {
    if (ayahs == null) return;
    if (playing) { pause(); } else if (mp != null && !loadingAudio && mpReady) { resume(); } else { singleOnly = false; play(); }
  }

  boolean mpReady;

  void pause() {
    if (mp != null && mpReady) mp.pause();
    playing = false;
    updateBar();
  }

  void resume() {
    mp.start();
    playing = true;
    updateBar();
  }

  void step(int d) {
    if (ayahs == null) return;
    int k = cur + d;
    if (k < 0 || k >= ayahs.length) return;
    boolean was = playing;
    cur = k;
    save();
    adapter.notifyDataSetChanged();
    scrollToCur();
    if (was) { stop(); play(); } else { stop(); updateBar(); }
  }

  void scrollToCur() { list.smoothScrollToPosition(cur + (basmala ? 1 : 0)); }

  void play() {
    if (ayahs == null) return;
    save();
    adapter.notifyDataSetChanged();
    if (urls == null) {
      loadingAudio = true;
      setStatus("جارٍ تحميل الصوت…");
      final String rec = a.store.reciter();
      a.io.execute(() -> {
        try {
          String[] u = api.surahAudio(n, rec);
          a.ui.post(() -> { loadingAudio = false; urls = u; setStatus(null); playCur(); });
        } catch (Exception e) {
          a.ui.post(() -> { loadingAudio = false; setStatus("تعذّر تحميل الصوت"); });
        }
      });
    } else playCur();
  }

  void playCur() {
    if (urls == null || cur >= urls.length || urls[cur] == null) {
      setStatus("لا يوجد صوت لهذه الآية");
      playing = false;
      updateBar();
      return;
    }
    releasePlayer();
    mp = new MediaPlayer();
    mpReady = false;
    try {
      mp.setAudioAttributes(new AudioAttributes.Builder().setContentType(AudioAttributes.CONTENT_TYPE_MUSIC).setUsage(AudioAttributes.USAGE_MEDIA).build());
      mp.setDataSource(urls[cur]);
      mp.setOnPreparedListener(m -> { mpReady = true; setStatus(null); m.start(); });
      mp.setOnCompletionListener(m -> {
        if (whole && !singleOnly && cur + 1 < ayahs.length) {
          cur++;
          save();
          adapter.notifyDataSetChanged();
          scrollToCur();
          playCur();
        } else {
          playing = false;
          updateBar();
        }
      });
      mp.setOnErrorListener((m, w, e) -> { playing = false; mpReady = false; setStatus("تعذّر تشغيل الصوت"); updateBar(); return true; });
      playing = true;
      setStatus("جارٍ التحميل…");
      updateBar();
      mp.prepareAsync();
    } catch (Exception e) {
      playing = false;
      setStatus("تعذّر تشغيل الصوت");
      updateBar();
    }
  }

  void stop() {
    releasePlayer();
    playing = false;
    setStatus(null);
  }

  void releasePlayer() {
    if (mp != null) {
      try { mp.release(); } catch (Exception ignored) { }
      mp = null;
    }
    mpReady = false;
  }

  void destroy() { releasePlayer(); }
}
