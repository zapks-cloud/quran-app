package com.zaidlh.quran_app;

import android.app.AlertDialog;
import android.graphics.Color;
import android.media.AudioAttributes;
import android.media.MediaPlayer;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.BaseAdapter;
import android.widget.LinearLayout;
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

  void build() {
    LinearLayout head = new LinearLayout(a);
    head.setOrientation(LinearLayout.HORIZONTAL);
    head.setGravity(Gravity.CENTER_VERTICAL);
    head.setBackgroundColor(Ui.NAVY);
    head.setPadding(Ui.dp(8), Ui.dp(10) + a.topInset, Ui.dp(8), Ui.dp(10));
    TextView back = Ui.tv(a, "رجوع ›", 16, Ui.ORANGE, true);
    back.setPadding(Ui.dp(12), Ui.dp(8), Ui.dp(12), Ui.dp(8));
    back.setOnClickListener(v -> a.closeSurah());
    head.addView(back);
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
    View sp = new View(a);
    head.addView(sp, new LinearLayout.LayoutParams(Ui.dp(64), 1));
    root.addView(head);

    list = new ListView(a);
    list.setDivider(null);
    list.setBackgroundColor(Ui.bg());
    list.setEmptyView(null);
    root.addView(list, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));

    errorView = Ui.tv(a, "", 16, Ui.text(), false);
    errorView.setGravity(Gravity.CENTER);
    errorView.setVisibility(View.GONE);

    // player bar
    LinearLayout bar = new LinearLayout(a);
    bar.setOrientation(LinearLayout.VERTICAL);
    bar.setBackgroundColor(Ui.NAVY);
    bar.setPadding(Ui.dp(12), Ui.dp(10), Ui.dp(12), Ui.dp(10) + a.bottomInset);
    status = Ui.tv(a, "", 14, Ui.OFFWHITE, false);
    status.setGravity(Gravity.CENTER);
    bar.addView(status);
    LinearLayout row = new LinearLayout(a);
    row.setGravity(Gravity.CENTER);
    TextView next = Ui.button(a, "التالية", Ui.withAlpha(Ui.OFFWHITE, 0.14f), Ui.OFFWHITE);
    TextView prev = Ui.button(a, "السابقة", Ui.withAlpha(Ui.OFFWHITE, 0.14f), Ui.OFFWHITE);
    playBtn = Ui.button(a, "تشغيل", Ui.ORANGE, Ui.NAVY);
    prev.setOnClickListener(v -> step(-1));
    next.setOnClickListener(v -> step(1));
    playBtn.setOnClickListener(v -> toggle());
    LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
    lp.setMargins(Ui.dp(4), Ui.dp(6), Ui.dp(4), Ui.dp(6));
    row.addView(prev, lp);
    row.addView(playBtn, lp);
    row.addView(next, lp);
    bar.addView(row);
    LinearLayout row2 = new LinearLayout(a);
    row2.setGravity(Gravity.CENTER);
    wholeBtn = Ui.button(a, "السورة كاملة", Ui.withAlpha(Ui.OFFWHITE, 0.14f), Ui.OFFWHITE);
    wholeBtn.setTextSize(14);
    wholeBtn.setOnClickListener(v -> { whole = !whole; updateBar(); });
    reciterBtn = Ui.button(a, "", Ui.withAlpha(Ui.OFFWHITE, 0.14f), Ui.OFFWHITE);
    reciterBtn.setTextSize(14);
    reciterBtn.setOnClickListener(v -> pickReciter());
    row2.addView(wholeBtn, lp);
    row2.addView(reciterBtn, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1.6f));
    bar.addView(row2);
    root.addView(bar);
    updateBar();
  }

  void updateBar() {
    playBtn.setText(playing ? "إيقاف مؤقت" : "تشغيل");
    wholeBtn.setBackground(Ui.rect(whole ? Ui.ORANGE : Ui.withAlpha(Ui.OFFWHITE, 0.14f), 14, 0, 0));
    wholeBtn.setTextColor(whole ? Ui.NAVY : Ui.OFFWHITE);
    int idx = Math.max(0, java.util.Arrays.asList(Api.RECITER_IDS).indexOf(a.store.reciter()));
    reciterBtn.setText("القارئ: " + Api.RECITER_NAMES[idx]);
    if (ayahs != null && !loadingAudio && !statusLocked) {
      status.setText("الآية " + Arabic.toAr(cur + 1) + " من " + Arabic.toAr(ayahs.length));
    }
  }

  boolean statusLocked;

  void setStatus(String s) {
    statusLocked = s != null;
    if (s != null) status.setText(s);
    else updateBar();
  }

  void load() {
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
    status.setText("تعذّر تحميل السورة");
    TextView retry = Ui.button(a, "إعادة المحاولة", Ui.ORANGE, Ui.NAVY);
    LinearLayout box = new LinearLayout(a);
    box.setOrientation(LinearLayout.VERTICAL);
    box.setGravity(Gravity.CENTER);
    box.setBackgroundColor(Ui.bg());
    TextView m = Ui.tv(a, "تعذّر تحميل السورة", 18, Ui.text(), true);
    m.setGravity(Gravity.CENTER);
    box.addView(m);
    box.addView(retry);
    retry.setOnClickListener(v -> {
      root.removeView(box);
      root.addView(list, 1, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));
      load();
    });
    root.removeView(list);
    root.addView(box, 1, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));
  }

  void showAyahs(String[] t) {
    ayahs = t;
    if (cur >= t.length) cur = 0;
    adapter = new BaseAdapter() {
      public int getCount() { return ayahs.length + (basmala ? 1 : 0); }
      public Object getItem(int i) { return null; }
      public long getItemId(int i) { return i; }
      public View getView(int i, View c, ViewGroup p) {
        if (basmala && i == 0) {
          TextView b = Ui.tv(a, "بِسْمِ ٱللَّهِ ٱلرَّحْمَٰنِ ٱلرَّحِيمِ", 28, Ui.text(), true);
          b.setTypeface(Ui.amiriBold);
          b.setGravity(Gravity.CENTER);
          b.setPadding(Ui.dp(16), Ui.dp(24), Ui.dp(16), Ui.dp(16));
          return b;
        }
        int k = i - (basmala ? 1 : 0);
        TextView v = Ui.tv(a, ayahs[k] + "  ﴿" + Arabic.toAr(k + 1) + "﴾", 26, Ui.text(), false);
        v.setGravity(Gravity.START);
        v.setLineSpacing(0, 1.7f);
        v.setPadding(Ui.dp(18), Ui.dp(12), Ui.dp(18), Ui.dp(12));
        v.setBackgroundColor(k == cur ? Ui.withAlpha(Ui.ORANGE, 0.16f) : Color.TRANSPARENT);
        final int kk = k;
        v.setOnClickListener(x -> { cur = kk; save(); adapter.notifyDataSetChanged(); updateBar(); });
        return v;
      }
    };
    list.setAdapter(adapter);
    if (startAyah > 1) list.setSelection(cur + (basmala ? 1 : 0));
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
    if (playing) { pause(); } else if (mp != null && !loadingAudio && mpReady) { resume(); } else play();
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
        if (whole && cur + 1 < ayahs.length) {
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
