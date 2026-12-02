package com.zaidlh.quran_app;

import android.graphics.Color;
import android.media.AudioAttributes;
import android.media.MediaPlayer;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.BaseAdapter;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;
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
  TextView status, wholeBtn, reciterBtn, errorView;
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
    root.setOnApplyWindowInsetsListener((v, ins) -> {
      int bi = ins.getSystemWindowInsetBottom();
      bottomInset = bi;
      player.setPadding(Ui.dp(16), Ui.dp(6), Ui.dp(16), Ui.dp(10) + Ui.dp(8) + bi);
      updateListPad();
      return ins;
    });
    root.addOnAttachStateChangeListener(new View.OnAttachStateChangeListener() {
      public void onViewAttachedToWindow(View v) { v.requestApplyInsets(); }
      public void onViewDetachedFromWindow(View v) { }
    });
    load();
  }

  FrameLayout body;
  LinearLayout player, fullBox, miniRow;
  ProgressBar spinner;
  View loader;
  TextView miniStatus;
  boolean collapsed;
  boolean singleOnly;

  void build() {
    // pinned header (outside the list, so it never scrolls away)
    LinearLayout head = new LinearLayout(a);
    head.setOrientation(LinearLayout.VERTICAL);
    head.setBackgroundColor(Ui.bar());
    head.setElevation(Ui.dp(4));
    head.setPadding(Ui.dp(16), Ui.dp(8), Ui.dp(16), Ui.dp(10));
    LinearLayout hr = new LinearLayout(a);
    hr.setGravity(Gravity.CENTER_VERTICAL);
    android.widget.FrameLayout back = Ui.barButton(a, R.drawable.ic_back, 48);
    back.getChildAt(0).setScaleX(-1f);
    back.setContentDescription("رجوع");
    back.setOnClickListener(v -> a.closeSurah());
    hr.addView(back, new LinearLayout.LayoutParams(Ui.dp(48), Ui.dp(48)));
    TextView title = Ui.tv(a, "سورة " + Surahs.NAMES[n - 1], 26, Ui.onBar(), true);
    title.setGravity(Gravity.CENTER);
    hr.addView(title, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
    hr.addView(new View(a), new LinearLayout.LayoutParams(Ui.dp(48), 1));
    head.addView(hr);
    LinearLayout info = new LinearLayout(a);
    info.setGravity(Gravity.CENTER);
    int pf = Ui.withAlpha(Ui.WHITE, 0.12f);
    TextView p1 = Ui.pill(a, "سورة رقم " + Arabic.toAr(n), Ui.onBar(), pf);
    TextView p2 = Ui.pill(a, Surahs.MAKKI[n - 1] ? "مكية" : "مدنية", Ui.ON_GOLD, Ui.GOLD);
    TextView p3 = Ui.pill(a, Arabic.ayahCount(Surahs.AYAHS[n - 1]), Ui.onBar(), pf);
    LinearLayout.LayoutParams pl = new LinearLayout.LayoutParams(-2, -2);
    pl.setMargins(Ui.dp(4), 0, Ui.dp(4), 0);
    info.addView(p1, pl);
    info.addView(p2, pl);
    info.addView(p3, pl);
    head.addView(info);
    root.addView(head);

    body = new FrameLayout(a);
    body.setBackgroundColor(Ui.bg());
    root.addView(body, new LinearLayout.LayoutParams(-1, 0, 1f));

    list = new ListView(a);
    list.setDivider(null);
    list.setSelector(new android.graphics.drawable.ColorDrawable(Color.TRANSPARENT));
    list.setClipToPadding(false);
    list.setBackgroundColor(Ui.bg());
    list.setVisibility(View.GONE);
    footer = new View(a);
    footer.setLayoutParams(new android.widget.AbsListView.LayoutParams(-1, Ui.dp(160)));
    list.addFooterView(footer, null, false);
    body.addView(list, new FrameLayout.LayoutParams(-1, -1));

    LinearLayout ld = new LinearLayout(a);
    ld.setOrientation(Ui.dark ? LinearLayout.HORIZONTAL : LinearLayout.VERTICAL);
    ld.setGravity(Gravity.CENTER);
    spinner = new ProgressBar(a);
    spinner.setIndeterminateTintList(android.content.res.ColorStateList.valueOf(Ui.progress()));
    ld.addView(spinner, new LinearLayout.LayoutParams(Ui.dp(Ui.dark ? 22 : 48), Ui.dp(Ui.dark ? 22 : 48)));
    TextView lt = Ui.tv(a, "جارٍ التحميل…", 16, Ui.dark ? Ui.progress() : Ui.sub(), false);
    lt.setGravity(Gravity.CENTER);
    lt.setPadding(Ui.dark ? Ui.dp(10) : 0, Ui.dark ? 0 : Ui.dp(10), 0, 0);
    ld.addView(lt);
    loader = ld;
    body.addView(loader, new FrameLayout.LayoutParams(-1, -1));

    // player overlay at the bottom of the content area
    player = new LinearLayout(a);
    player.setOrientation(LinearLayout.VERTICAL);
    float r = Ui.dp(24);
    android.graphics.drawable.GradientDrawable pg = new android.graphics.drawable.GradientDrawable();
    pg.setColor(Ui.bar());
    pg.setStroke(Ui.dp(1), Ui.withAlpha(Ui.GOLD_LINE, 0.18f));
    pg.setCornerRadii(new float[] {r, r, r, r, 0, 0, 0, 0});
    player.setBackground(pg);
    player.setElevation(Ui.dp(12));
    player.setPadding(Ui.dp(16), Ui.dp(6), Ui.dp(16), Ui.dp(10) + Ui.dp(8));
    FrameLayout.LayoutParams plp = new FrameLayout.LayoutParams(-1, -2, Gravity.BOTTOM);
    body.addView(player, plp);
    player.addOnLayoutChangeListener((v, l, tp, rr, bb, ol, ot, or2, ob) -> {
      updateListPad();
    });

    int soft = Ui.withAlpha(Ui.WHITE, 0.14f);
    int bsoft = Ui.withAlpha(Ui.PRIMARY, 0.18f);
    // gold progress bar (draggable)
    bar = new Bar(a);
    player.addView(bar, new LinearLayout.LayoutParams(-1, BAR_H));
    // collapsed (mini) row
    miniRow = new LinearLayout(a);
    miniRow.setGravity(Gravity.CENTER_VERTICAL);
    miniStatus = Ui.ui(a, "", 14, Ui.onBar(), false);
    miniStatus.setMaxLines(1);
    miniStatus.setEllipsize(android.text.TextUtils.TruncateAt.END);
    miniRow.addView(miniStatus, new LinearLayout.LayoutParams(0, -2, 1f));
    miniPlayCircle = Ui.roundButton(a, R.drawable.ic_play, Ui.ON_PRIMARY, Ui.PRIMARY, 48);
    miniPlayCircle.setOnClickListener(v -> toggle());
    miniPlayIcon = (android.widget.ImageView) miniPlayCircle.getChildAt(0);
    android.widget.FrameLayout expand = Ui.roundButton(a, R.drawable.ic_up, Ui.onBar(), soft, 44);
    expand.setContentDescription("توسيع");
    expand.setOnClickListener(v -> setCollapsed(false));
    LinearLayout.LayoutParams mlp = new LinearLayout.LayoutParams(Ui.dp(48), Ui.dp(48));
    mlp.setMargins(Ui.dp(6), 0, Ui.dp(6), 0);
    miniRow.addView(miniPlayCircle, mlp);
    miniRow.addView(expand, new LinearLayout.LayoutParams(Ui.dp(44), Ui.dp(44)));
    player.addView(miniRow);

    // full box: row 1 info + fold, row 2 transport, row 3 whole surah + reciter
    fullBox = new LinearLayout(a);
    fullBox.setOrientation(LinearLayout.VERTICAL);
    LinearLayout top = new LinearLayout(a);
    top.setGravity(Gravity.CENTER_VERTICAL);
    LinearLayout tcol = new LinearLayout(a);
    tcol.setOrientation(LinearLayout.VERTICAL);
    tcol.addView(Ui.tv(a, "سورة " + Surahs.NAMES[n - 1], 18, Ui.onBar(), true));
    status = Ui.ui(a, "", 14, Ui.onBarSub(), false);
    status.setMaxLines(1);
    status.setEllipsize(android.text.TextUtils.TruncateAt.END);
    tcol.addView(status);
    top.addView(tcol, new LinearLayout.LayoutParams(0, -2, 1f));
    android.widget.FrameLayout fold = Ui.roundButton(a, R.drawable.ic_down, Ui.onBar(), soft, 44);
    fold.setContentDescription("طيّ");
    fold.setOnClickListener(v -> setCollapsed(true));
    top.addView(fold, new LinearLayout.LayoutParams(Ui.dp(44), Ui.dp(44)));
    fullBox.addView(top);
    LinearLayout row = new LinearLayout(a);
    row.setGravity(Gravity.CENTER);
    android.widget.FrameLayout prev = Ui.roundButton(a, R.drawable.ic_prev, Ui.onBar(), soft, 48);
    android.widget.FrameLayout next = Ui.roundButton(a, R.drawable.ic_next, Ui.onBar(), soft, 48);
    prev.setContentDescription("السابقة");
    next.setContentDescription("التالية");
    playCircle = Ui.roundButton(a, R.drawable.ic_play, Ui.ON_PRIMARY, Ui.PRIMARY, 64);
    playIcon = (android.widget.ImageView) playCircle.getChildAt(0);
    prev.setOnClickListener(v -> step(-1));
    next.setOnClickListener(v -> step(1));
    playCircle.setOnClickListener(v -> toggle());
    LinearLayout.LayoutParams l48 = new LinearLayout.LayoutParams(Ui.dp(48), Ui.dp(48));
    l48.setMargins(Ui.dp(18), 0, Ui.dp(18), 0);
    row.addView(prev, l48);
    row.addView(playCircle, new LinearLayout.LayoutParams(Ui.dp(64), Ui.dp(64)));
    row.addView(next, l48);
    fullBox.addView(row);
    LinearLayout row2 = new LinearLayout(a);
    row2.setGravity(Gravity.CENTER);
    wholeBtn = Ui.button(a, "تشغيل السورة كاملة", bsoft, Ui.onBar());
    wholeBtn.setTextSize(14);
    wholeBtn.setMaxLines(1);
    wholeBtn.setPadding(Ui.dp(8), 0, Ui.dp(8), 0);
    wholeBtn.setOnClickListener(v -> { whole = !whole; updateBar(); });
    reciterBtn = Ui.button(a, "", bsoft, Ui.onBar());
    reciterBtn.setTextSize(14);
    reciterBtn.setMaxLines(1);
    reciterBtn.setEllipsize(android.text.TextUtils.TruncateAt.END);
    reciterBtn.setPadding(Ui.dp(8), 0, Ui.dp(8), 0);
    reciterBtn.setOnClickListener(v -> pickReciter());
    LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, Ui.dp(48), 1f);
    lp.setMargins(Ui.dp(4), Ui.dp(10), Ui.dp(4), 0);
    row2.addView(wholeBtn, lp);
    row2.addView(reciterBtn, lp);
    fullBox.addView(row2);
    player.addView(fullBox);
    setCollapsed(false);
  }

  final int BAR_H = Ui.dp(24);

  /** Progress bar: continuous position, smooth, draggable and tappable. 4dp, 6dp while touched. */
  final class Bar extends View {
    float shown;        // 0..1, smoothed
    float target;       // 0..1
    float hDp = 3f, hTarget = 3f;
    boolean dragging;
    final android.graphics.Paint p = new android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG);
    Bar(android.content.Context c) { super(c); }
    void setTarget(float t) { target = Math.max(0f, Math.min(1f, t)); }
    boolean tick() {
      boolean moving = false;
      float goal = dragging ? target : target;
      float d = goal - shown;
      if (Math.abs(d) > 0.0004f) { shown += d * (dragging ? 0.6f : 0.18f); moving = true; } else shown = goal;
      float dh = hTarget - hDp;
      if (Math.abs(dh) > 0.05f) { hDp += dh * 0.3f; moving = true; } else hDp = hTarget;
      if (moving) invalidate();
      return moving;
    }
    @Override protected void onDraw(android.graphics.Canvas c) {
      float h = Ui.dp(hDp), y = (getHeight() - h) / 2f, w = getWidth();
      p.setColor(Ui.withAlpha(Ui.WHITE, 0.20f));
      c.drawRoundRect(0, y, w, y + h, h / 2, h / 2, p);
      p.setColor(Ui.GOLD);
      // RTL: fill grows from the right
      c.drawRoundRect(w - w * shown, y, w, y + h, h / 2, h / 2, p);
    }
    float fracAt(android.view.MotionEvent e) {
      return 1f - Math.max(0f, Math.min(1f, e.getX() / Math.max(1, getWidth())));
    }
    @Override public boolean onTouchEvent(android.view.MotionEvent e) {
      if (ayahs == null) return true;
      getParent().requestDisallowInterceptTouchEvent(true);
      switch (e.getActionMasked()) {
        case android.view.MotionEvent.ACTION_DOWN:
          dragging = true; hTarget = 6f; setTarget(fracAt(e)); kick(); break;
        case android.view.MotionEvent.ACTION_MOVE:
          setTarget(fracAt(e)); kick(); break;
        case android.view.MotionEvent.ACTION_UP:
          dragging = false; hTarget = 3f; setTarget(fracAt(e)); seekOverall(target); kick(); break;
        case android.view.MotionEvent.ACTION_CANCEL:
          dragging = false; hTarget = 3f; kick(); break;
      }
      return true;
    }
  }

  // ---- continuous progress ----
  final Runnable ticker = new Runnable() {
    public void run() {
      if (bar == null) return;
      if (ayahs != null && !bar.dragging) bar.setTarget(overallFrac());
      boolean moving = bar.tick();
      if (!destroyed && (playing || moving || bar.dragging)) a.ui.postDelayed(this, 16);
      else tickerOn = false;
    }
  };
  boolean tickerOn, destroyed;
  void kick() { if (!tickerOn && !destroyed) { tickerOn = true; a.ui.post(ticker); } }

  float overallFrac() {
    if (ayahs == null || ayahs.length == 0) return 0f;
    float in = 0f;
    if (mp != null && mpReady) {
      try { int d = mp.getDuration(); if (d > 0) in = Math.max(0f, Math.min(1f, mp.getCurrentPosition() / (float) d)); } catch (Exception ignored) { }
    }
    return (cur + in) / ayahs.length;
  }

  float pendingSeek = -1f;

  /** Jump to a position in the whole surah (0..1, 0 = first ayah start). */
  void seekOverall(float f) {
    if (ayahs == null) return;
    float x = f * ayahs.length;
    int k = Math.min(ayahs.length - 1, (int) x);
    float in = Math.max(0f, Math.min(0.999f, x - k));
    if (k == cur && mp != null && mpReady) {
      try { mp.seekTo((int) (mp.getDuration() * in)); } catch (Exception ignored) { }
      kick();
      return;
    }
    boolean was = playing;
    cur = k;
    save();
    if (adapter != null) adapter.notifyDataSetChanged();
    scrollToCur();
    stop();
    if (was) { pendingSeek = in; play(); } else updateBar();
  }

  int bottomInset;

  /** List bottom padding = height of the fully expanded player, even while it is collapsed. */
  View footer;
  int maxExpandedH = 0;

  void updateListPad() {
    if (footer == null || fullBox == null || player == null) return;
    int w = body.getWidth() > 0 ? body.getWidth() : a.getResources().getDisplayMetrics().widthPixels;
    fullBox.measure(View.MeasureSpec.makeMeasureSpec(w - Ui.dp(32), View.MeasureSpec.EXACTLY), View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED));
    int expanded = fullBox.getMeasuredHeight() + BAR_H + Ui.dp(6) + Ui.dp(18) + bottomInset;
    if (!collapsed && player.getHeight() > maxExpandedH) maxExpandedH = player.getHeight();
    int h = Math.max(Math.max(expanded, maxExpandedH), player.getHeight());
    int pad = h + Ui.dp(24);
    android.view.ViewGroup.LayoutParams lp = footer.getLayoutParams();
    if (lp.height != pad) {
      lp.height = pad;
      footer.setLayoutParams(lp);
      list.requestLayout();
    }
  }

  int playingIdx = -1;

  Bar bar;
  android.widget.FrameLayout playCircle, miniPlayCircle;
  android.widget.ImageView playIcon, miniPlayIcon;
  int lastAnim = -1;

  void setCollapsed(boolean c) {
    collapsed = c;
    fullBox.setVisibility(c ? View.GONE : View.VISIBLE);
    miniRow.setVisibility(c ? View.VISIBLE : View.GONE);
    updateBar();
    player.post(this::updateListPad);
  }

  void updateBar() {
    int ic = playing ? R.drawable.ic_pause : R.drawable.ic_play;
    playIcon.setImageResource(ic);
    miniPlayIcon.setImageResource(ic);
    wholeBtn.setBackground(Ui.rect(whole ? Ui.PRIMARY : Ui.withAlpha(Ui.PRIMARY, 0.18f), 24, 0, 0));
    wholeBtn.setTextColor(whole ? Ui.ON_PRIMARY : Ui.onBar());
    int idx = Math.max(0, java.util.Arrays.asList(Api.RECITER_IDS).indexOf(a.store.reciter()));
    reciterBtn.setText(Api.RECITER_NAMES[idx]);
    kick();
    if (ayahs != null && !loadingAudio && !statusLocked) {
      String s = "الآية " + Arabic.toAr(cur + 1) + " من " + Arabic.toAr(ayahs.length);
      status.setText(s);
      miniStatus.setText(s);
    }
    if (adapter != null) adapter.notifyDataSetChanged();
    int pi = playing ? playingIdx : -1;
    if (pi != lastPlay) {
      lastPlay = pi;
      if (sheet != null && pi >= 0) openSheet(pi);
    }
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
    TextView retry = Ui.button(a, "إعادة المحاولة", Ui.PRIMARY, Ui.ON_PRIMARY);
    LinearLayout.LayoutParams rl = new LinearLayout.LayoutParams(-2, -2);
    rl.topMargin = Ui.dp(16);
    box.addView(retry, rl);
    retry.setOnClickListener(v -> load());
    errorBox = box;
    body.addView(box, 1, new FrameLayout.LayoutParams(-1, -1));
  }

  /** 36dp-high button with a 44dp touch area (transparent margin), icon 16dp + 6dp gap + 13sp medium text. */
  View actionBtn(int icon, String label, int fill, int fg, int iconColor, int stroke, String desc, final Runnable click) {
    LinearLayout in = new LinearLayout(a);
    in.setGravity(Gravity.CENTER);
    in.setBackground(Ui.rect(fill, 18, stroke, stroke == 0 ? 0 : 1));
    in.setPadding(Ui.dp(12), 0, Ui.dp(12), 0);
    in.setMinimumWidth(Ui.dp(96));
    in.addView(Ui.icon(a, icon, 16, iconColor), new LinearLayout.LayoutParams(Ui.dp(16), Ui.dp(16)));
    TextView tx = Ui.ui(a, label, 13, fg, false);
    tx.setTypeface(android.graphics.Typeface.create("sans-serif-medium", android.graphics.Typeface.NORMAL));
    tx.setIncludeFontPadding(false);
    tx.setPadding(Ui.dp(6), 0, 0, 0);
    in.addView(tx);
    FrameLayout w = new FrameLayout(a);
    w.addView(in, new FrameLayout.LayoutParams(-2, Ui.dp(36), Gravity.CENTER));
    w.setPadding(Ui.dp(4), Ui.dp(4), Ui.dp(4), Ui.dp(4));
    w.setMinimumHeight(Ui.dp(44));
    w.setClickable(true);
    if (desc != null) w.setContentDescription(desc);
    w.setOnClickListener(v -> click.run());
    Ui.press(w);
    LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-2, Ui.dp(44));
    return wrapParams(w, lp);
  }

  static View wrapParams(View v, LinearLayout.LayoutParams lp) { v.setLayoutParams(lp); return v; }

  View card(int k) {
    final boolean sel = k == cur;
    final boolean nowPlaying = playing && k == playingIdx;
    LinearLayout c = new LinearLayout(a);
    c.setOrientation(LinearLayout.VERTICAL);
    if (sel) {
      android.graphics.drawable.GradientDrawable g = Ui.rect(Ui.activeBg(), 16, Ui.GOLD_LINE, 1.5f);
      c.setBackground(g);
      c.setElevation(Ui.dp(6));
      if (android.os.Build.VERSION.SDK_INT >= 28) { c.setOutlineAmbientShadowColor(Ui.MINT); c.setOutlineSpotShadowColor(Ui.MINT); }
    } else {
      c.setBackground(Ui.cardBg());
    }
    c.setPadding(Ui.dp(16), Ui.dp(14), Ui.dp(16), Ui.dp(16));
    LinearLayout top = new LinearLayout(a);
    top.setGravity(Gravity.CENTER_VERTICAL);
    TextView num = Ui.ui(a, Arabic.toAr(k + 1), 15, Ui.goldText(), true);
    num.setGravity(Gravity.CENTER);
    num.setIncludeFontPadding(false);
    num.setBackground(Ui.oval(Ui.medallion(), Ui.GOLD_LINE, 1f));
    top.addView(num, new LinearLayout.LayoutParams(Ui.dp(40), Ui.dp(40)));
    top.addView(new View(a), new LinearLayout.LayoutParams(0, 1, 1f));
    final int tk = k;
    final int kk = k;
    // Tafsir button (emerald, translucent) and play button, 36dp visible, 44dp touch, 8dp apart
    top.addView(actionBtn(R.drawable.ic_book, "تفسير", Ui.withAlpha(Ui.EMERALD, 0.85f), Ui.onBar(), Ui.GOLD,
        Ui.withAlpha(Ui.GOLD_LINE, 0.30f), "تفسير الآية " + (k + 1), () -> openSheet(tk)));
    top.addView(actionBtn(nowPlaying ? R.drawable.ic_pause : R.drawable.ic_play, nowPlaying ? "إيقاف" : "تشغيل",
        nowPlaying ? Ui.withAlpha(Ui.GOLD, 0.85f) : Ui.chip(), nowPlaying ? Ui.ON_GOLD : Ui.text(), nowPlaying ? Ui.ON_GOLD : Ui.text(),
        nowPlaying ? 0 : Ui.cardBorder(), null, () -> {
          if (playing && playingIdx == kk) { pause(); return; }
          cur = kk;
          singleOnly = true;
          save();
          stop();
          play();
        }));
    c.addView(top);
    TextView v = Ui.tv(a, ayahs[k], Ui.FONT_SP[a.store.fontLevel()], Ui.ayahText(), false);
    v.setGravity(Gravity.START);
    v.setIncludeFontPadding(false);
    v.setLineSpacing(0f, 1f);
    final float fsp = Ui.FONT_SP[a.store.fontLevel()];
    final int lh = Math.round(fsp * 1.9f * a.getResources().getDisplayMetrics().scaledDensity);
    android.text.SpannableString sp = new android.text.SpannableString(ayahs[k]);
    sp.setSpan(new android.text.style.LineHeightSpan() {
      public void chooseHeight(CharSequence t, int st, int en, int sv, int lv, android.graphics.Paint.FontMetricsInt fm) {
        int extra = lh - (fm.descent - fm.ascent);
        fm.ascent -= extra / 2;
        fm.descent += extra - extra / 2;
        fm.top = fm.ascent;
        fm.bottom = fm.descent;
      }
    }, 0, sp.length(), android.text.Spanned.SPAN_INCLUSIVE_INCLUSIVE);
    v.setText(sp);
    v.setPadding(0, Ui.dp(8), 0, 0);
    c.addView(v);
    if (a.store.showTafsir()) {
      String[] tf = tafsirData(a.store.tafsirEd());
      TextView it = Ui.ui(a, tf == null ? "" : (k < tf.length && !tf[k].trim().isEmpty() ? tf[k] : "لا يتوفر تفسير لهذه الآية"), 15, Ui.sub(), false);
      it.setGravity(Gravity.START);
      it.setLineSpacing(0f, 1.5f);
      it.setPadding(0, Ui.dp(12), 0, 0);
      if (tf != null) {
        View dv = new View(a);
        dv.setBackgroundColor(Ui.withAlpha(Ui.GOLD_LINE, 0.25f));
        LinearLayout.LayoutParams dl = new LinearLayout.LayoutParams(-1, Ui.dp(1));
        dl.topMargin = Ui.dp(12);
        c.addView(dv, dl);
        c.addView(it);
      }
    }
    c.setOnClickListener(x -> { cur = kk; save(); updateBar(); });
    if (sel && lastAnim != k) {
      lastAnim = k;
      c.setScaleX(0.96f);
      c.setScaleY(0.96f);
      c.animate().scaleX(1f).scaleY(1f).setDuration(220).start();
    }
    FrameLayout w = new FrameLayout(a);
    w.setPadding(Ui.dp(14), Ui.dp(4), Ui.dp(14), Ui.dp(4));
    w.setClipChildren(false);
    w.setClipToPadding(false);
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
          TextView b = Ui.tv(a, "بِسْمِ ٱللَّهِ ٱلرَّحْمَٰنِ ٱلرَّحِيمِ", 28, Ui.goldText(), true);
          b.setTypeface(Ui.amiriBold);
          b.setGravity(Gravity.CENTER);
          b.setPadding(Ui.dp(16), Ui.dp(20), Ui.dp(16), Ui.dp(10));
          return b;
        }
        return card(i - (basmala ? 1 : 0));
      }
    };
    list.setAdapter(adapter);
    list.post(this::updateListPad);
    final int pos = cur + (basmala ? 1 : 0);
    if (cur > 0) {
      list.setSelection(pos);
      list.post(() -> list.setSelection(pos));
    }
    status.setText("");
    updateBar();
    if (a.store.showTafsir()) loadTafsir(a.store.tafsirEd(), null);
  }

  void save() { a.store.setLastRead(n, cur + 1); }

  void pickReciter() {
    final android.app.Dialog d = new android.app.Dialog(a);
    d.requestWindowFeature(android.view.Window.FEATURE_NO_TITLE);
    LinearLayout box = new LinearLayout(a);
    box.setOrientation(LinearLayout.VERTICAL);
    box.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
    box.setBackground(Ui.rect(Ui.card(), 24, 0, 0));
    box.setPadding(Ui.dp(18), Ui.dp(18), Ui.dp(18), Ui.dp(12));
    TextView t = Ui.tv(a, "اختر القارئ", 22, Ui.text(), true);
    t.setPadding(0, 0, 0, Ui.dp(8));
    box.addView(t);
    String cur0 = a.store.reciter();
    for (int i = 0; i < Api.RECITER_IDS.length; i++) {
      final int which = i;
      boolean on = Api.RECITER_IDS[i].equals(cur0);
      LinearLayout r = new LinearLayout(a);
      r.setGravity(Gravity.CENTER_VERTICAL);
      r.setPadding(Ui.dp(14), 0, Ui.dp(12), 0);
      r.setBackground(Ui.rect(on ? Ui.activeBg() : Color.TRANSPARENT, 14, 0, 0));
      TextView nm = Ui.tv(a, Api.RECITER_NAMES[i], 18, Ui.text(), on);
      nm.setMaxLines(1);
      nm.setEllipsize(android.text.TextUtils.TruncateAt.END);
      r.addView(nm, new LinearLayout.LayoutParams(0, -2, 1f));
      if (on) r.addView(Ui.icon(a, R.drawable.ic_check, 24, Ui.goldText()));
      r.setClickable(true);
      r.setOnClickListener(x -> {
        a.store.setReciter(Api.RECITER_IDS[which]);
        urls = null;
        boolean was = playing;
        stop();
        d.dismiss();
        updateBar();
        if (was) play();
      });
      Ui.press(r);
      box.addView(r, new LinearLayout.LayoutParams(-1, Ui.dp(52)));
    }
    d.setContentView(box);
    if (d.getWindow() != null) {
      d.getWindow().setBackgroundDrawable(new android.graphics.drawable.ColorDrawable(Color.TRANSPARENT));
      d.getWindow().setLayout(Ui.dp(320), ViewGroup.LayoutParams.WRAP_CONTENT);
    }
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
    pendingSeek = -1f;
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
    playingIdx = cur;
    mp = new MediaPlayer();
    mpReady = false;
    try {
      mp.setAudioAttributes(new AudioAttributes.Builder().setContentType(AudioAttributes.CONTENT_TYPE_MUSIC).setUsage(AudioAttributes.USAGE_MEDIA).build());
      mp.setDataSource(urls[cur]);
      mp.setOnPreparedListener(m -> { mpReady = true; setStatus(null); if (pendingSeek > 0f) { try { m.seekTo((int) (m.getDuration() * pendingSeek)); } catch (Exception ignored) { } } pendingSeek = -1f; m.start(); kick(); });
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

  // ---------- tafsir ----------
  final java.util.Map<String, String[]> tafsirLocal = new java.util.HashMap<>();
  final java.util.Set<String> tafsirBusy = new java.util.HashSet<>();
  int lastPlay = -1;
  LinearLayout sheet;
  View scrim;
  int sheetAyah = -1;
  int sheetState; // 0 loading, 1 ready, 2 error
  String sheetText = "";
  LinearLayout sheetBody;

  String[] tafsirData(String ed) {
    return tafsirLocal.get(ed);
  }

  /** One fetch per surah and edition (the Api class keeps session + disk copies). */
  void loadTafsir(final String ed, final Runnable done) {
    if (tafsirLocal.containsKey(ed)) { if (done != null) done.run(); return; }
    if (!tafsirBusy.add(ed)) return;
    a.io.execute(() -> {
      String[] r = null;
      try { r = a.api.tafsir(n, ed); } catch (Exception e) { }
      final String[] res = r;
      a.ui.post(() -> {
        tafsirBusy.remove(ed);
        if (destroyed) return;
        if (res != null) tafsirLocal.put(ed, res);
        if (res != null && adapter != null && a.store.showTafsir() && ed.equals(a.store.tafsirEd())) adapter.notifyDataSetChanged();
        if (sheet != null) renderSheet();
        if (done != null) done.run();
      });
    });
  }

  /** Small grab bar (40x4dp) at the top; dragging it down closes the sheet. */
  View handleView() {
    FrameLayout h = new FrameLayout(a);
    View bar = new View(a);
    bar.setBackground(Ui.rect(Ui.withAlpha(Ui.WHITE, 0.40f), 2, 0, 0));
    h.addView(bar, new FrameLayout.LayoutParams(Ui.dp(40), Ui.dp(4), Gravity.CENTER));
    h.setLayoutParams(new LinearLayout.LayoutParams(-1, Ui.dp(28)));
    h.setOnTouchListener(new View.OnTouchListener() {
      float y0;
      public boolean onTouch(View v, android.view.MotionEvent e) {
        if (sheet == null) return false;
        switch (e.getActionMasked()) {
          case android.view.MotionEvent.ACTION_DOWN: y0 = e.getRawY(); return true;
          case android.view.MotionEvent.ACTION_MOVE:
            sheet.setTranslationY(Math.max(0f, e.getRawY() - y0));
            return true;
          case android.view.MotionEvent.ACTION_UP:
          case android.view.MotionEvent.ACTION_CANCEL:
            if (sheet.getTranslationY() > Ui.dp(100)) closeSheet();
            else sheet.animate().translationY(0f).setDuration(160).start();
            return true;
        }
        return false;
      }
    });
    return h;
  }

  boolean closeSheet() {
    if (sheet == null) return false;
    final View sh = sheet, sc = scrim;
    if (player != null) player.setVisibility(View.VISIBLE);
    sheet = null;
    scrim = null;
    sheetAyah = -1;
    sh.animate().translationY(sh.getHeight()).setDuration(180).withEndAction(() -> body.removeView(sh)).start();
    sc.animate().alpha(0f).setDuration(180).withEndAction(() -> body.removeView(sc)).start();
    return true;
  }

  void openSheet(int k) {
    if (ayahs == null || k < 0 || k >= ayahs.length) return;
    sheetAyah = k;
    if (sheet == null) {
      scrim = new View(a);
      scrim.setBackgroundColor(0x80000000);
      scrim.setClickable(true);
      scrim.setOnClickListener(v -> closeSheet());
      scrim.setAlpha(0f);
      sheet = new LinearLayout(a);
      sheet.setOrientation(LinearLayout.VERTICAL);
      float r = Ui.dp(24);
      android.graphics.drawable.GradientDrawable g = new android.graphics.drawable.GradientDrawable();
      g.setColor(Ui.barSolid());
      g.setCornerRadii(new float[] {r, r, r, r, 0, 0, 0, 0});
      sheet.setBackground(g);
      sheet.setElevation(Ui.dp(8));
      sheet.setClickable(true);
      int idx = body.indexOfChild(player);
      body.addView(scrim, idx < 0 ? body.getChildCount() : idx, new FrameLayout.LayoutParams(-1, -1));
      FrameLayout.LayoutParams sp = new FrameLayout.LayoutParams(-1, -2, Gravity.BOTTOM);
      body.addView(sheet, body.indexOfChild(player), sp);
      player.setVisibility(View.GONE);
      scrim.animate().alpha(1f).setDuration(180).start();
      sheet.setTranslationY(Ui.dp(300));
      sheet.animate().translationY(0f).setDuration(220).start();
    }
    final String ed = a.store.tafsirEd();
    if (!tafsirLocal.containsKey(ed)) loadTafsir(ed, null);
    renderSheet();
  }

  void renderSheet() {
    if (sheet == null || sheetAyah < 0) return;
    final String ed = a.store.tafsirEd();
    final String[] tf = tafsirLocal.get(ed);
    sheet.removeAllViews();
    sheet.addView(handleView());
    sheet.setPadding(0, 0, 0, 0);
    int maxH = Math.round(body.getHeight() * 0.72f);
    // header: ayah number + Uthmani text + gold divider + tafsir, one scroll area
    ScrollView sv = new ScrollView(a);
    LinearLayout col = new LinearLayout(a);
    col.setOrientation(LinearLayout.VERTICAL);
    col.setPadding(Ui.dp(20), Ui.dp(20), Ui.dp(20), Ui.dp(8));
    LinearLayout hr = new LinearLayout(a);
    hr.setGravity(Gravity.CENTER_VERTICAL);
    TextView num = Ui.ui(a, Arabic.toAr(sheetAyah + 1), 15, Ui.GOLD, true);
    num.setGravity(Gravity.CENTER);
    num.setIncludeFontPadding(false);
    num.setBackground(Ui.oval(Ui.withAlpha(Ui.WHITE, 0.08f), Ui.GOLD_LINE, 1f));
    hr.addView(num, new LinearLayout.LayoutParams(Ui.dp(40), Ui.dp(40)));
    TextView at = Ui.tv(a, ayahs[sheetAyah], 20, Ui.onBar(), false);
    at.setGravity(Gravity.START);
    LinearLayout.LayoutParams al = new LinearLayout.LayoutParams(0, -2, 1f);
    al.setMarginStart(Ui.dp(12));
    hr.addView(at, al);
    col.addView(hr);
    View line = new View(a);
    line.setBackgroundColor(Ui.GOLD_LINE);
    LinearLayout.LayoutParams ll = new LinearLayout.LayoutParams(-1, Ui.dp(1));
    ll.setMargins(0, Ui.dp(14), 0, Ui.dp(14));
    col.addView(line, ll);
    String msgText = null;
    boolean showRetry = false;
    if (tf != null) {
      String x = sheetAyah < tf.length ? tf[sheetAyah].trim() : "";
      if (x.isEmpty()) msgText = "لا يتوفر تفسير لهذه الآية";
      else sheetText = x;
    } else if (tafsirBusy.contains(ed)) {
      ProgressBar sp = new ProgressBar(a);
      sp.setIndeterminateTintList(android.content.res.ColorStateList.valueOf(Ui.MINT));
      LinearLayout.LayoutParams spl = new LinearLayout.LayoutParams(Ui.dp(40), Ui.dp(40));
      spl.gravity = Gravity.CENTER_HORIZONTAL;
      spl.setMargins(0, Ui.dp(16), 0, Ui.dp(16));
      col.addView(sp, spl);
    } else {
      msgText = "تعذّر تحميل التفسير";
      showRetry = true;
    }
    if (tf != null && msgText == null) {
      TextView tt = Ui.ui(a, sheetText, 17, Ui.onBar(), false);
      tt.setGravity(Gravity.START);
      tt.setLineSpacing(0f, 1.6f);
      tt.setTextIsSelectable(true);
      col.addView(tt);
      TextView src = Ui.ui(a, Api.tafsirName(ed), 12, Ui.onBarSub(), false);
      src.setPadding(0, Ui.dp(14), 0, 0);
      col.addView(src);
    } else if (msgText != null) {
      TextView m = Ui.ui(a, msgText, 17, Ui.onBar(), true);
      m.setGravity(Gravity.CENTER);
      m.setPadding(0, Ui.dp(16), 0, Ui.dp(8));
      col.addView(m);
      if (showRetry) {
        TextView rb = Ui.button(a, "إعادة المحاولة", Ui.PRIMARY, Ui.ON_PRIMARY);
        rb.setOnClickListener(v -> { loadTafsir(ed, null); renderSheet(); });
        LinearLayout.LayoutParams rl = new LinearLayout.LayoutParams(-2, Ui.dp(48));
        rl.gravity = Gravity.CENTER_HORIZONTAL;
        col.addView(rb, rl);
      }
    }
    sv.addView(col);
    sheet.addView(sv, new LinearLayout.LayoutParams(-1, -2));
    // bottom row: copy on the right, close on the left (RTL: first child is on the right)
    LinearLayout bot = new LinearLayout(a);
    bot.setGravity(Gravity.CENTER_VERTICAL);
    bot.setPadding(Ui.dp(20), Ui.dp(8), Ui.dp(20), Ui.dp(16) + bottomInset);
    final boolean hasText = tf != null && msgText == null;
    final String copyText = sheetText;
    TextView cp = Ui.button(a, "نسخ التفسير", Ui.withAlpha(Ui.PRIMARY, 0.18f), Ui.onBar());
    cp.setTextSize(15);
    cp.setAlpha(hasText ? 1f : 0.4f);
    cp.setOnClickListener(v -> {
      if (!hasText) return;
      android.content.ClipboardManager cm = (android.content.ClipboardManager) a.getSystemService(android.content.Context.CLIPBOARD_SERVICE);
      cm.setPrimaryClip(android.content.ClipData.newPlainText("tafsir", copyText));
      android.widget.Toast.makeText(a, "تم نسخ التفسير", android.widget.Toast.LENGTH_SHORT).show();
    });
    LinearLayout.LayoutParams cl = new LinearLayout.LayoutParams(0, Ui.dp(48), 1f);
    cl.setMarginEnd(Ui.dp(12));
    bot.addView(cp, cl);
    TextView cx = Ui.button(a, "إغلاق", Ui.PRIMARY, Ui.ON_PRIMARY);
    cx.setTextSize(15);
    cx.setContentDescription("إغلاق");
    cx.setOnClickListener(v -> closeSheet());
    bot.addView(cx, new LinearLayout.LayoutParams(0, Ui.dp(48), 1f));
    sheet.addView(bot);
    // cap the scroll area so the sheet never exceeds ~72% of the screen
    final int cap = maxH;
    sv.getViewTreeObserver().addOnPreDrawListener(new android.view.ViewTreeObserver.OnPreDrawListener() {
      public boolean onPreDraw() {
        sv.getViewTreeObserver().removeOnPreDrawListener(this);
        if (cap > 0 && sv.getChildAt(0).getHeight() > cap - Ui.dp(100) - bottomInset) {
          sv.getLayoutParams().height = cap - Ui.dp(100) - bottomInset;
          sv.requestLayout();
        }
        return true;
      }
    });
  }


  void destroy() { destroyed = true; releasePlayer(); }
}
