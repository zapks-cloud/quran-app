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
import android.widget.ListView;
import android.widget.ProgressBar;
import android.widget.TextView;
import android.text.Layout;
import android.text.SpannableStringBuilder;
import android.text.Spanned;
import android.text.method.LinkMovementMethod;
import android.text.style.BackgroundColorSpan;
import android.text.style.ClickableSpan;
import android.text.style.ForegroundColorSpan;
import android.text.style.RelativeSizeSpan;
import android.text.style.ReplacementSpan;
import android.graphics.Canvas;
import android.graphics.Rect;
import android.graphics.Paint;

final class SurahScreen {
  final MainActivity a;
  final int n;
  final int startAyah;
  final boolean autoplay;
  final Api api;
  final LinearLayout root;
  ListView list;
  TextView status, reciterTx, errorView, miniStatus;
  TextView hdrTitle, hdrNo, hdrType, hdrCount, fullTitle;
  FrameLayout repeatB, speedB, sleepB, dlB;
  TextView dlProg;
  LinearLayout reciterBtn;
  String[] ayahs;
  String[] urls;
  int cur;
  /** When >= 0, the ayah card opens on this ayah as soon as the surah finishes loading
      (used when the card's previous/next crosses into the neighboring surah). */
  int openSheetOnLoad = -1;
  boolean playing, whole, loadingAudio;
  MediaPlayer mp;
  final boolean basmala;
  BaseAdapter adapter;
  FrameLayout body;
  LinearLayout player, fullBox, miniRow, info, headBar;
  PagePager pager;
  FrameLayout backFab, zenFab;
  boolean zen;
  int fitVh; // page fit height, fixed once measured so the overlays toggle never reflows the text
  int oldSysUi = -1, lastPad, oldStatusBar = -1, oldNavBar = -1;
  ProgressBar statusSpin;
  View loader, footer, errorBox;
  boolean collapsed, singleOnly, destroyed, tickerOn, mpReady;
  Bar bar;
  FrameLayout playCircle, miniPlayCircle, prevB, nextB;
  android.widget.ImageView playIcon, miniPlayIcon;
  int lastAnim = -1, playingIdx = -1, lastPlay = -1, bottomInset, maxExpandedH = 0, highlight = -1;
  float pendingSeek = -1f;
  // v2.6.0 full-surah mode: one file per surah, ayah follows the playback position
  boolean full, fullFailed;
  int[] tSt, tEn;
  float holdFrac; int holdCur; // bottom player stays as it was while a single ayah plays
  boolean est, refsTried; // est = ayah boundaries are estimated (reciter without timing data)
  java.util.List<int[][]> refsEst;
  boolean noTiming; // full file plays, but this reciter/surah has no usable ayah timing: no ayah highlight
  final Runnable pollRun = new Runnable() { @Override public void run() { pollFull(); } };
  long userScrollAt = 0;
  // v2.2 player extras
  int repeatMode, repeatDone, sleepMin;
  float speed = 1f;
  Runnable sleepRun;
  boolean autoRetried;
  Object netCb;

  SurahScreen(MainActivity a, int n, int startAyah, boolean autoplay) {
    this.a = a;
    this.n = n;
    this.startAyah = startAyah;
    this.autoplay = autoplay;
    this.api = a.api;
    this.basmala = n != 1 && n != 9;
    this.cur = Math.max(0, startAyah - 1);
    this.root = new LinearLayout(a);
    root.setOrientation(LinearLayout.VERTICAL);
    root.setBackgroundColor(Ui.bg());
    // one solid app color across the whole top (incl. the status-bar zone) and the bottom
    android.view.Window win = a.getWindow();
    oldStatusBar = win.getStatusBarColor();
    oldNavBar = win.getNavigationBarColor();
    win.setStatusBarColor(Ui.barSolid());
    win.setNavigationBarColor(Ui.barSolid());
    root.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
    build();
    root.setOnApplyWindowInsetsListener((v, ins) -> {
      bottomInset = Math.max(ins.getSystemWindowInsetBottom(), ins.getStableInsetBottom());
      applyPlayerPad();
      return ins;
    });
    root.addOnLayoutChangeListener((v, l, t, r, b, ol, ot, orr, ob) -> applyPlayerPad());
    root.addOnAttachStateChangeListener(new View.OnAttachStateChangeListener() {
      public void onViewAttachedToWindow(View v) { v.requestApplyInsets(); }
      public void onViewDetachedFromWindow(View v) { }
    });
    if (a.store.keepScreen()) a.getWindow().addFlags(android.view.WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
    watchNetwork();
    load();
  }

  /** Safe area: system inset (or a gesture-bar minimum when the window reaches the screen edge) + 12dp. */
  int safePad() {
    int bi = bottomInset;
    if (bi == 0) {
      int[] loc = new int[2];
      root.getLocationOnScreen(loc);
      int real = a.getResources().getDisplayMetrics().heightPixels;
      if (root.getHeight() > 0 && loc[1] + root.getHeight() >= real - 1 && a.bottomInset > 0) bi = a.bottomInset;
    }
    return bi;
  }

  void applyPlayerPad() {
    if (player == null) return;
    int bi = safePad();
    int want = Ui.dp(8) + bi;
    if (player.getPaddingBottom() != want) player.setPadding(Ui.dp(14), Ui.dp(4), Ui.dp(14), want);
    updateListPad();
  }

  void watchNetwork() {
    try {
      android.net.ConnectivityManager cm = (android.net.ConnectivityManager) a.getSystemService(android.content.Context.CONNECTIVITY_SERVICE);
      android.net.ConnectivityManager.NetworkCallback cb = new android.net.ConnectivityManager.NetworkCallback() {
        @Override public void onAvailable(android.net.Network net) {
          a.ui.post(() -> { if (!destroyed && errorBox != null && !autoRetried) { autoRetried = true; load(); } });
        }
      };
      cm.registerNetworkCallback(new android.net.NetworkRequest.Builder().addCapability(android.net.NetworkCapabilities.NET_CAPABILITY_INTERNET).build(), cb);
      netCb = cb;
    } catch (Exception ignored) { }
  }

  void build() {
    LinearLayout head = new LinearLayout(a);
    headBar = head;
    head.setOrientation(LinearLayout.VERTICAL);
    head.setBackgroundColor(Ui.barSolid());
    head.setElevation(Ui.dp(4));
    head.setPadding(Ui.dp(12), Ui.dp(4), Ui.dp(12), Ui.dp(6));
    LinearLayout hr = new LinearLayout(a);
    hr.setGravity(Gravity.CENTER_VERTICAL);
    FrameLayout back = Ui.roundButton(a, R.drawable.ic_back, Ui.onBar(), Ui.withAlpha(Ui.WHITE, 0.14f), 40, 20);
    back.getChildAt(0).setScaleX(-1f);
    back.setContentDescription("رجوع");
    back.setOnClickListener(v -> a.closeSurah());
    LinearLayout.LayoutParams bkl = new LinearLayout.LayoutParams(Ui.dp(40), Ui.dp(40));
    bkl.setMarginStart(Ui.dp(8));   // back button sits at the far left edge of the bar
    TextView title = Ui.tv(a, "سورة " + Surahs.NAMES[n - 1], 21, Ui.onBar(), true);
    hdrTitle = title;
    title.setGravity(Gravity.CENTER);
    hr.addView(title, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
    FrameLayout bmBtn = Ui.roundButton(a, R.drawable.ic_bookmark, Ui.onBar(), Ui.withAlpha(Ui.WHITE, 0.14f), 40, 20);
    bmBtn.setContentDescription("العلامات المرجعية");
    bmBtn.setOnClickListener(v -> bookmarksDialog());
    LinearLayout.LayoutParams bml = new LinearLayout.LayoutParams(Ui.dp(40), Ui.dp(40));
    bml.setMarginEnd(Ui.dp(8));
    hr.addView(bmBtn, bml);
    TextView jump = Ui.ui(a, "انتقال", 12, Ui.onBar(), true);
    jump.setGravity(Gravity.CENTER);
    jump.setBackground(Ui.rect(Ui.withAlpha(Ui.WHITE, 0.14f), 18, 0, 0));
    jump.setPadding(Ui.dp(10), 0, Ui.dp(10), 0);
    jump.setMinWidth(Ui.dp(60));
    jump.setClickable(true);
    jump.setContentDescription("انتقال إلى آية");
    jump.setOnClickListener(v -> jumpDialog());
    Ui.press(jump);
    hr.addView(jump, new LinearLayout.LayoutParams(-2, Ui.dp(34)));
    hr.addView(back, bkl);
    head.addView(hr);
    info = new LinearLayout(a);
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
    hdrNo = p1; hdrType = p2; hdrCount = p3;
    head.addView(info);
    head.addOnLayoutChangeListener((v, l, t, r, b, ol, ot, orr, ob) -> placeZenFab());
    root.addView(head);

    body = new FrameLayout(a);
    body.setBackgroundColor(Ui.bg());
    root.addView(body, new LinearLayout.LayoutParams(-1, 0, 1f));

    list = Ui.quiet(new ListView(a));
    list.setDivider(null);
    list.setSelector(new android.graphics.drawable.ColorDrawable(Color.TRANSPARENT));
    list.setClipToPadding(false);
    list.setBackgroundColor(Ui.bg());
    list.setVisibility(View.GONE);
    list.setOnScrollListener(new android.widget.AbsListView.OnScrollListener() {
      public void onScrollStateChanged(android.widget.AbsListView v, int st) {
        if (st == SCROLL_STATE_TOUCH_SCROLL) userScrollAt = System.currentTimeMillis();
      }
      public void onScroll(android.widget.AbsListView v, int f, int c, int t) { }
    });
    footer = new View(a);
    footer.setLayoutParams(new android.widget.AbsListView.LayoutParams(-1, Ui.dp(160)));
    list.addFooterView(footer, null, false);
    body.addView(list, new FrameLayout.LayoutParams(-1, -1));

    // book-style page flipper for the mushaf page mode (replaces the list while page mode is on)
    pager = new PagePager(a, new PagePager.Host() {
      public int count() { return Mushaf.starts == null || ayahs == null ? 0 : Mushaf.pageCount(n); }
      public View page(int index, View reuse) {
        return pageRow(Mushaf.firstPage(n) + index);
      }
      public void onPage(int index) { updateBackFab(); }
      public void onUserTouch() { userScrollAt = System.currentTimeMillis(); }
      public View edge(boolean forward) {
        int m = forward ? n + 1 : n - 1;
        return m < 1 || m > 114 ? null : ghostPage(m, !forward);
      }
      public void cross(boolean forward) { crossSurah(forward); }
      public void peek(int dir) { peekInfo(dir); }
    });
    pager.setBackgroundColor(0xFFF6EDDA);
    pager.setVisibility(View.GONE);
    body.addView(pager, new FrameLayout.LayoutParams(-1, -1));

    // loading: spinner (32dp, mint) + text, then 4 skeleton cards with shimmer
    LinearLayout ld = new LinearLayout(a);
    ld.setOrientation(LinearLayout.VERTICAL);
    ld.setGravity(Gravity.CENTER_HORIZONTAL);
    ProgressBar sp = new ProgressBar(a);
    sp.setIndeterminateTintList(android.content.res.ColorStateList.valueOf(Ui.PRIMARY));
    LinearLayout.LayoutParams spl = new LinearLayout.LayoutParams(Ui.dp(32), Ui.dp(32));
    spl.topMargin = Ui.dp(16);
    ld.addView(sp, spl);
    TextView lt = Ui.ui(a, "جارٍ تحميل السورة…", 14, Ui.sub(), false);
    lt.setGravity(Gravity.CENTER);
    lt.setPadding(0, Ui.dp(6), 0, Ui.dp(8));
    ld.addView(lt);
    ld.addView(new Skeleton(a), new LinearLayout.LayoutParams(-1, 0, 1f));
    loader = ld;
    body.addView(loader, new FrameLayout.LayoutParams(-1, -1));

    // player overlay at the bottom of the content area (solid emerald)
    player = new LinearLayout(a);
    player.setOrientation(LinearLayout.VERTICAL);
    float r = Ui.dp(24);
    android.graphics.drawable.GradientDrawable pg = new android.graphics.drawable.GradientDrawable();
    pg.setColor(Ui.barSolid());
    pg.setStroke(Ui.dp(1), Ui.withAlpha(Ui.GOLD_LINE, 0.18f));
    pg.setCornerRadii(new float[] {r, r, r, r, 0, 0, 0, 0});
    player.setBackground(pg);
    player.setElevation(Ui.dp(12));
    player.setPadding(Ui.dp(14), Ui.dp(4), Ui.dp(14), Ui.dp(8));
    body.addView(player, new FrameLayout.LayoutParams(-1, -2, Gravity.BOTTOM));
    player.addOnLayoutChangeListener((v, l, tp, rr, bb, ol, ot, or2, ob) -> updateListPad());

    // small floating button: appears after flipping away from the ayah being played/read, taps back to it
    backFab = new FrameLayout(a);
    backFab.setBackground(Ui.oval(Ui.GOLD, Ui.withAlpha(Ui.GOLD_LINE, 0.5f), 1f));
    backFab.setElevation(Ui.dp(8));
    backFab.addView(Ui.icon(a, R.drawable.ic_bookmark, 22, Ui.ON_GOLD), new FrameLayout.LayoutParams(Ui.dp(22), Ui.dp(22), Gravity.CENTER));
    backFab.setContentDescription("العودة إلى الآية الحالية");
    backFab.setVisibility(View.GONE);
    backFab.setOnClickListener(v -> { if (pager != null) { pager.setPage(curPageIndex(), true); updateBackFab(); } });
    FrameLayout.LayoutParams bfl = new FrameLayout.LayoutParams(Ui.dp(46), Ui.dp(46), Gravity.BOTTOM | Gravity.START);
    bfl.setMarginStart(Ui.dp(14));
    bfl.bottomMargin = Ui.dp(180);
    body.addView(backFab, bfl);

    // small gold button: shows/hides the floating elements (header, player). In page mode it is
    // the only tap that toggles them; tapping the page itself does nothing.
    zenFab = Ui.roundButton(a, R.drawable.ic_eye, Ui.ON_GOLD, Ui.withAlpha(Ui.GOLD, 0.92f), 40, 20);
    zenFab.setContentDescription("إظهار أو إخفاء العناصر");
    zenFab.setVisibility(View.GONE);
    zenFab.setOnClickListener(v -> setZen(!zen));
    FrameLayout.LayoutParams zfl = new FrameLayout.LayoutParams(Ui.dp(40), Ui.dp(40), Gravity.BOTTOM | Gravity.END);
    zfl.setMarginEnd(Ui.dp(14));
    body.addView(zenFab, zfl);
    PageFit.warm(a.store);

    int soft = Ui.withAlpha(Ui.WHITE, 0.14f);
    int bsoft = Ui.withAlpha(Ui.PRIMARY, 0.18f);
    bar = new Bar(a);
    player.addView(bar, new LinearLayout.LayoutParams(-1, BAR_H));
    // collapsed (mini) bar: surah name, round play, tap anywhere to open
    miniRow = new LinearLayout(a);
    miniRow.setGravity(Gravity.CENTER_VERTICAL);
    miniStatus = Ui.tv(a, "سورة " + Surahs.NAMES[n - 1], 15, Ui.onBar(), true);
    miniStatus.setMaxLines(1);
    miniRow.addView(miniStatus, new LinearLayout.LayoutParams(0, -2, 1f));
    miniPlayCircle = Ui.roundButton(a, R.drawable.ic_play, Ui.ON_PRIMARY, Ui.PRIMARY, 40, 20);
    miniPlayCircle.setOnClickListener(v -> toggle());
    miniPlayIcon = (android.widget.ImageView) miniPlayCircle.getChildAt(0);
    android.widget.ImageView expand = Ui.icon(a, R.drawable.ic_up, 20, Ui.onBar());
    LinearLayout.LayoutParams mlp = new LinearLayout.LayoutParams(Ui.dp(40), Ui.dp(40));
    mlp.setMargins(Ui.dp(4), 0, Ui.dp(8), 0);
    miniRow.addView(miniPlayCircle, mlp);
    miniRow.addView(expand, new LinearLayout.LayoutParams(Ui.dp(20), Ui.dp(20)));
    miniRow.setClickable(true);
    miniRow.setContentDescription("توسيع");
    miniRow.setOnClickListener(v -> setCollapsed(false));
    player.addView(miniRow);

    fullBox = new LinearLayout(a);
    fullBox.setOrientation(LinearLayout.VERTICAL);
    LinearLayout top = new LinearLayout(a);
    top.setGravity(Gravity.CENTER_VERTICAL);
    LinearLayout tcol = new LinearLayout(a);
    tcol.setOrientation(LinearLayout.VERTICAL);
    fullTitle = Ui.tv(a, "سورة " + Surahs.NAMES[n - 1], 15, Ui.onBar(), true);
    tcol.addView(fullTitle);
    LinearLayout srow = new LinearLayout(a);
    srow.setGravity(Gravity.CENTER_VERTICAL);
    status = Ui.ui(a, "", 12, Ui.onBarSub(), false);
    status.setMaxLines(1);
    srow.addView(status);
    statusSpin = new ProgressBar(a);
    statusSpin.setIndeterminateTintList(android.content.res.ColorStateList.valueOf(Ui.PRIMARY));
    statusSpin.setVisibility(View.GONE);
    LinearLayout.LayoutParams ssl = new LinearLayout.LayoutParams(Ui.dp(16), Ui.dp(16));
    ssl.setMarginStart(Ui.dp(8));
    srow.addView(statusSpin, ssl);
    tcol.addView(srow);
    top.addView(tcol, new LinearLayout.LayoutParams(0, -2, 1f));
    FrameLayout fold = Ui.roundButton(a, R.drawable.ic_down, Ui.onBar(), soft, 36, 18);
    fold.setContentDescription("طيّ");
    fold.setOnClickListener(v -> setCollapsed(true));
    top.addView(fold, new LinearLayout.LayoutParams(Ui.dp(36), Ui.dp(36)));
    fullBox.addView(top);
    // 1) reciter selector, full width, at the top of the controls
    reciterBtn = new LinearLayout(a);
    reciterBtn.setGravity(Gravity.CENTER);
    reciterBtn.setBackground(Ui.rect(bsoft, 18, 0, 0));
    reciterBtn.setPadding(Ui.dp(10), 0, Ui.dp(10), 0);
    reciterBtn.setClickable(true);
    reciterTx = Ui.ui(a, "", 13, Ui.onBar(), true);
    reciterTx.setMaxLines(1);
    reciterTx.setEllipsize(android.text.TextUtils.TruncateAt.END);
    reciterTx.setGravity(Gravity.CENTER);
    reciterBtn.addView(reciterTx, new LinearLayout.LayoutParams(0, -2, 1f));
    LinearLayout.LayoutParams arl = new LinearLayout.LayoutParams(Ui.dp(16), Ui.dp(16));
    arl.setMarginStart(Ui.dp(4));
    reciterBtn.addView(Ui.icon(a, R.drawable.ic_down, 16, Ui.onBar()), arl);
    reciterBtn.setContentDescription("اختيار القارئ");
    reciterBtn.setOnClickListener(v -> pickReciter());
    Ui.press(reciterBtn);
    LinearLayout.LayoutParams rl0 = new LinearLayout.LayoutParams(-1, Ui.dp(36));
    rl0.topMargin = Ui.dp(6);
    fullBox.addView(reciterBtn, rl0);

    // 2) icon-only extras: repeat, speed, sleep timer
    LinearLayout rowx = new LinearLayout(a);
    rowx.setGravity(Gravity.CENTER);
    repeatB = extraIcon(R.drawable.ic_repeat, "التكرار");
    speedB = extraIcon(R.drawable.ic_speed, "السرعة");
    sleepB = extraIcon(R.drawable.ic_moon, "مؤقت النوم");
    dlB = extraIcon(R.drawable.ic_download, "تحميل السورة للاستماع بلا إنترنت");
    dlB.setOnClickListener(v -> toggleDownload());
    repeatB.setOnClickListener(v -> {
      repeatMode = (repeatMode + 1) % 4;
      repeatDone = 0;
      String[] rtx = {"التكرار: إيقاف", "التكرار: مرة", "التكرار: ٣ مرات", "التكرار: مستمر"};
      Ui.toast(a, rtx[repeatMode]);
      updateBar();
    });
    speedB.setOnClickListener(v -> speedDialog());
    sleepB.setOnClickListener(v -> sleepDialog());
    LinearLayout.LayoutParams xl = new LinearLayout.LayoutParams(Ui.dp(40), Ui.dp(40));
    xl.setMargins(Ui.dp(10), 0, Ui.dp(10), 0);
    rowx.addView(repeatB, xl);
    rowx.addView(speedB, xl);
    rowx.addView(sleepB, xl);
    rowx.addView(dlB, xl);
    LinearLayout.LayoutParams rxl = new LinearLayout.LayoutParams(-1, Ui.dp(40));
    rxl.topMargin = Ui.dp(6);
    fullBox.addView(rowx, rxl);

    // 3) previous / play the whole surah / next
    LinearLayout row = new LinearLayout(a);
    row.setGravity(Gravity.CENTER);
    // media-style order: previous on the left (|<), next on the right (>|), as the icons read
    row.setLayoutDirection(View.LAYOUT_DIRECTION_LTR);
    prevB = Ui.roundButton(a, R.drawable.ic_prev, Ui.onBar(), soft, 42, 22);
    nextB = Ui.roundButton(a, R.drawable.ic_next, Ui.onBar(), soft, 42, 22);
    prevB.setContentDescription("السورة السابقة");
    nextB.setContentDescription("السورة التالية");
    playCircle = Ui.roundButton(a, R.drawable.ic_play, Ui.ON_PRIMARY, Ui.PRIMARY, 54, 28);
    playCircle.setContentDescription("تشغيل السورة كاملة");
    playIcon = (android.widget.ImageView) playCircle.getChildAt(0);
    prevB.setOnClickListener(v -> step(-1));
    nextB.setOnClickListener(v -> step(1));
    playCircle.setOnClickListener(v -> toggle());
    LinearLayout.LayoutParams l48 = new LinearLayout.LayoutParams(Ui.dp(42), Ui.dp(42));
    l48.setMargins(Ui.dp(14), 0, Ui.dp(14), 0);
    row.addView(prevB, l48);
    row.addView(playCircle, new LinearLayout.LayoutParams(Ui.dp(54), Ui.dp(54)));
    row.addView(nextB, l48);
    LinearLayout.LayoutParams rwl = new LinearLayout.LayoutParams(-1, Ui.dp(54));
    rwl.topMargin = Ui.dp(8);
    fullBox.addView(row, rwl);

    player.addView(fullBox);
    renderDl();
    setCollapsed(a.store.playerCollapsed());
  }

  FrameLayout extraIcon(int res, String desc) {
    FrameLayout f = new FrameLayout(a);
    f.addView(Ui.icon(a, res, 20, Ui.onBar()), new FrameLayout.LayoutParams(Ui.dp(20), Ui.dp(20), Gravity.CENTER));
    f.setContentDescription(desc);
    f.setClickable(true);
    Ui.press(f);
    return f;
  }

  /** The download button mirrors the state of this surah's audio for the selected reciter. */
  void renderDl() {
    if (dlB == null) return;
    dlB.removeAllViews();
    Reciters.R rc = Reciters.get(a, a.store.reciter());
    if (AudioDl.isActive(rc.id, n)) {
      dlProg = Ui.tv(a, "…", 11, Ui.ON_PRIMARY, true);
      dlB.addView(dlProg, new FrameLayout.LayoutParams(-2, -2, Gravity.CENTER));
      dlB.setBackground(Ui.oval(Ui.PRIMARY, 0, 0));
    } else if (AudioDl.has(a, rc.id, n)) {
      dlB.addView(Ui.icon(a, R.drawable.ic_download, 20, Ui.GOLD), new FrameLayout.LayoutParams(Ui.dp(20), Ui.dp(20), Gravity.CENTER));
      dlB.setBackground(Ui.oval(Ui.withAlpha(Ui.GOLD, 0.18f), 0, 0));
    } else {
      dlB.addView(Ui.icon(a, R.drawable.ic_download, 20, Ui.onBar()), new FrameLayout.LayoutParams(Ui.dp(20), Ui.dp(20), Gravity.CENTER));
      dlB.setBackground(Ui.oval(Ui.withAlpha(Ui.PRIMARY, 0.18f), 0, 0));
    }
  }

  void toggleDownload() {
    final Reciters.R rc = Reciters.get(a, a.store.reciter());
    if (AudioDl.isActive(rc.id, n)) {
      AudioDl.cancel(rc.id, n);
      Ui.toast(a, "أُلغي التحميل");
      renderDl();
      return;
    }
    if (AudioDl.has(a, rc.id, n)) {
      String sz = AudioDl.fmt(AudioDl.file(a, rc.id, n).length());
      Ui.confirm(a, "حذف التحميل", "يُحذف صوت سورة " + Surahs.NAMES[n - 1] + " (" + sz + ") من الجهاز. يبقى الاستماع عبر الإنترنت متاحاً.", "حذف", () -> {
        AudioDl.delete(a, rc.id, n);
        renderDl();
        Ui.toast(a, "حُذف التحميل");
      });
      return;
    }
    if (!Ui.online(a)) { Ui.noInternet(a); return; }
    renderDl();
    final Ui.Prog pd = Ui.downloadDialog(a, "تحميل سورة " + Surahs.NAMES[n - 1], () -> AudioDl.cancel(rc.id, n));
    final String slab = "سورة " + Surahs.NAMES[n - 1] + " · " + Arabic.toAr(Surahs.AYAHS[n - 1]) + " آية";
    pd.progress(0, slab);
    AudioDl.download(a, rc.id, n, Reciters.fileUrl(rc, n), new AudioDl.Cb() {
      public void progress(final long got, final long total) {
        a.ui.post(() -> {
          if (destroyed) return;
          if (dlProg != null && AudioDl.isActive(rc.id, n)) dlProg.setText(total > 0 ? Arabic.toAr((int) (got * 100 / total)) + "٪" : AudioDl.fmt(got));
          pd.progress(total > 0 ? (int) (got * 100 / total) : 0, slab + (total > 0 ? "" : " · " + AudioDl.fmt(got)));
        });
      }
      public void done(final boolean ok) {
        a.ui.post(() -> {
          if (destroyed) { pd.close(); return; }
          renderDl();
          if (ok) pd.done("اكتمل التحميل، تعمل السورة الآن بلا إنترنت");
          else pd.error("تعذّر التحميل، تحقق من الاتصال", () -> { pd.close(); toggleDownload(); });
        });
      }
    });
  }

  void paintExtra(FrameLayout f, boolean on) {
    f.setBackground(Ui.oval(on ? Ui.PRIMARY : Ui.withAlpha(Ui.PRIMARY, 0.18f), 0, 0));
    ((android.widget.ImageView) f.getChildAt(0)).setColorFilter(on ? Ui.ON_PRIMARY : Ui.onBar());
  }

  final int BAR_H = Ui.dp(16);

  // ---------- skeleton ----------
  final class Skeleton extends View {
    final android.graphics.Paint p = new android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG);
    final android.graphics.Paint cp = new android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG);
    final android.graphics.Matrix m = new android.graphics.Matrix();
    android.graphics.LinearGradient g;
    float phase;
    android.animation.ValueAnimator va;
    Skeleton(android.content.Context c) { super(c); }
    @Override protected void onAttachedToWindow() {
      super.onAttachedToWindow();
      va = android.animation.ValueAnimator.ofFloat(0f, 1f);
      va.setDuration(1300);
      va.setRepeatCount(android.animation.ValueAnimator.INFINITE);
      va.addUpdateListener(x -> { phase = (Float) x.getAnimatedValue(); invalidate(); });
      va.start();
    }
    @Override protected void onDetachedFromWindow() { if (va != null) va.cancel(); super.onDetachedFromWindow(); }
    void bar(android.graphics.Canvas c, float l, float t, float r, float b) { c.drawRoundRect(l, t, r, b, Ui.dp(6), Ui.dp(6), p); }
    @Override protected void onDraw(android.graphics.Canvas c) {
      float w = getWidth();
      int base = Ui.withAlpha(Ui.dark ? Ui.PRIMARY : Ui.EMERALD, 0.10f), hi = Ui.withAlpha(Ui.dark ? Ui.PRIMARY : Ui.EMERALD, 0.30f);
      if (g == null) g = new android.graphics.LinearGradient(0, 0, w * 0.6f, 0, new int[] {base, hi, base}, new float[] {0f, 0.5f, 1f}, android.graphics.Shader.TileMode.CLAMP);
      m.setTranslate(-w * 0.6f + phase * (w * 1.6f), 0);
      g.setLocalMatrix(m);
      p.setShader(g);
      float mx = Ui.dp(14), top = Ui.dp(8), ch = Ui.dp(150), gap = Ui.dp(12);
      cp.setStyle(android.graphics.Paint.Style.FILL);
      for (int i = 0; i < 4; i++) {
        float y = top + i * (ch + gap);
        if (y > getHeight()) break;
        cp.setShader(null);
        cp.setColor(Ui.card());
        c.drawRoundRect(mx, y, w - mx, y + ch, Ui.dp(16), Ui.dp(16), cp);
        float in = Ui.dp(16);
        c.drawOval(w - mx - in - Ui.dp(40), y + in, w - mx - in, y + in + Ui.dp(40), p);
        bar(c, mx + in, y + in + Ui.dp(2), mx + in + Ui.dp(96), y + in + Ui.dp(38));
        bar(c, mx + in + Ui.dp(104), y + in + Ui.dp(2), mx + in + Ui.dp(200), y + in + Ui.dp(38));
        float ty = y + in + Ui.dp(56);
        bar(c, mx + in, ty, w - mx - in, ty + Ui.dp(14));
        bar(c, mx + in + Ui.dp(40), ty + Ui.dp(26), w - mx - in, ty + Ui.dp(40));
        bar(c, mx + in + Ui.dp(120), ty + Ui.dp(52), w - mx - in, ty + Ui.dp(66));
      }
    }
  }

  // ---------- progress bar ----------
  /** Progress bar: ayah number / total (full on the last ayah). Draggable and tappable. */
  final class Bar extends View {
    float shown, target, hDp = 3f, hTarget = 3f;
    boolean dragging;
    final android.graphics.Paint p = new android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG);
    Bar(android.content.Context c) { super(c); }
    void setTarget(float t) { target = Math.max(0f, Math.min(1f, t)); }
    boolean tick() {
      boolean moving = false;
      float d = target - shown;
      if (Math.abs(d) > 0.0004f) { shown += d * (dragging ? 0.6f : 0.18f); moving = true; } else shown = target;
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
      float fw = Math.max(h, w * shown);
      if (shown > 0.001f) c.drawRoundRect(w - fw, y, w, y + h, h / 2, h / 2, p);
    }
    float fracAt(android.view.MotionEvent e) { return 1f - Math.max(0f, Math.min(1f, e.getX() / Math.max(1, getWidth()))); }
    @Override public boolean onTouchEvent(android.view.MotionEvent e) {
      if (ayahs == null) return true;
      getParent().requestDisallowInterceptTouchEvent(true);
      switch (e.getActionMasked()) {
        case android.view.MotionEvent.ACTION_DOWN: dragging = true; hTarget = 6f; setTarget(fracAt(e)); kick(); break;
        case android.view.MotionEvent.ACTION_MOVE: setTarget(fracAt(e)); kick(); break;
        case android.view.MotionEvent.ACTION_UP: dragging = false; hTarget = 3f; seekOverall(fracAt(e)); kick(); break;
        case android.view.MotionEvent.ACTION_CANCEL: dragging = false; hTarget = 3f; kick(); break;
      }
      return true;
    }
  }

  final Runnable ticker = new Runnable() {
    public void run() {
      if (bar == null) return;
      if (ayahs != null && !bar.dragging) bar.setTarget(overallFrac());
      boolean moving = bar.tick();
      if (!destroyed && (moving || bar.dragging)) a.ui.postDelayed(this, 16);
      else tickerOn = false;
    }
  };
  void kick() { if (!tickerOn && !destroyed) { tickerOn = true; a.ui.post(ticker); } }

  /** Current ayah number / total, so the bar is full on the last ayah. */
  float overallFrac() {
    if (ayahs == null || ayahs.length == 0) return 0f;
    if (singleOnly) return holdFrac;
    if (full && mp != null && mpReady) {
      try { int d = mp.getDuration(); if (d > 0) return Math.max(0f, Math.min(1f, mp.getCurrentPosition() / (float) d)); } catch (Exception ignored) { }
    }
    return (cur + 1) / (float) ayahs.length;
  }

  void seekOverall(float f) {
    if (ayahs == null) return;
    endSingle();
    if (full && mp != null && mpReady) {
      try {
        int d = mp.getDuration();
        if (d > 0) {
          int p = (int) (Math.max(0f, Math.min(1f, f)) * d);
          mp.seekTo(p);
          if (tSt != null) {
            int idx = 0;
            for (int i = 0; i < tSt.length; i++) { if (tSt[i] <= p + 60) idx = i; else break; }
            if (idx != cur) { cur = idx; repeatDone = 0; playingIdx = cur; save(); if (adapter != null) rowsChanged(); scrollToCur(false); }
          }
          updateBar();
          PlaybackService.sync(a);
          return;
        }
      } catch (Exception ignored) { }
    }
    int k = Math.max(0, Math.min(ayahs.length - 1, (int) Math.ceil(f * ayahs.length) - 1));
    if (k == cur) return;
    if (fullJump(k)) return;
    boolean was = playing;
    cur = k;
    save();
    if (adapter != null) rowsChanged();
    scrollToCur(false);
    stop();
    if (was) play(); else updateBar();
  }

  /** Bottom padding under the content = the height the player actually occupies right now. */
  void updateListPad() {
    if (footer == null || fullBox == null || player == null) return;
    int w = body.getWidth() > 0 ? body.getWidth() : a.getResources().getDisplayMetrics().widthPixels;
    fullBox.measure(View.MeasureSpec.makeMeasureSpec(w - Ui.dp(32), View.MeasureSpec.EXACTLY), View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED));
    int expanded = fullBox.getMeasuredHeight() + BAR_H + Ui.dp(4) + Ui.dp(8) + safePad();
    if (!collapsed && player.getHeight() > maxExpandedH) maxExpandedH = player.getHeight();
    // reserve only what the player actually occupies: the mini bar when collapsed, the full panel when expanded
    int h = collapsed ? (player.getHeight() > 0 ? player.getHeight() : BAR_H + Ui.dp(24) + safePad())
        : Math.max(Math.max(expanded, maxExpandedH), player.getHeight());
    int pad = h + Ui.dp(24);
    ViewGroup.LayoutParams lp = footer.getLayoutParams();
    if (lp.height != pad) { lp.height = pad; footer.setLayoutParams(lp); list.requestLayout(); }
    lastPad = pad;
    placeZenFab();
    if (backFab != null) {
      FrameLayout.LayoutParams fl = (FrameLayout.LayoutParams) backFab.getLayoutParams();
      int bm = zen ? Ui.dp(24) : pad;
      if (fl.bottomMargin != bm) { fl.bottomMargin = bm; backFab.setLayoutParams(fl); }
    }
  }

  /** Page-mode helpers: immersive full-screen reading, the back-to-ayah button, and the page holding cur. */
  int curPageIndex() {
    if (Mushaf.starts == null || ayahs == null) return 0;
    return Math.max(0, Math.min(Mushaf.pageCount(n) - 1, Mushaf.pageOf(n, cur + 1) - Mushaf.firstPage(n)));
  }

  /** Swiping past the first or last page of the surah continues into the neighbouring surah, like turning the page of a printed mushaf. */
  /** While dragging past the end of the surah, once the neighbouring page is the one mostly shown the header and
   *  player show that surah's info; dir 0 restores this surah. */
  void peekInfo(int dir) {
    int m = dir == 0 ? n : (dir > 0 ? n + 1 : n - 1);
    if (m < 1 || m > 114) return;
    String nm = "سورة " + Surahs.NAMES[m - 1];
    hdrTitle.setText(nm);
    hdrNo.setText("سورة رقم " + Arabic.toAr(m));
    hdrType.setText(Surahs.MAKKI[m - 1] ? "مكية" : "مدنية");
    hdrCount.setText(Arabic.ayahCount(Surahs.AYAHS[m - 1]));
    miniStatus.setText(nm);
    fullTitle.setText(nm);
  }

  void crossSurah(boolean forward) {
    int m = forward ? n + 1 : n - 1;
    if (m < 1 || m > 114) return;
    int ay = 1;
    if (!forward) {
      int lp = Mushaf.firstPage(m) + Mushaf.pageCount(m) - 1;
      ay = Math.max(1, Mushaf.firstOnPage(m, lp));
    }
    final int fm = m, fay = ay;
    final boolean wasPlaying = playing;
    String nm = Surahs.NAMES[m - 1];
    String msg = wasPlaying
        ? "ستنتقل إلى سورة " + nm + ".\nسيتوقف الصوت الحالي، وتبدأ تلاوة السورة التالية."
        : "ستنتقل إلى سورة " + nm + ".";
    Ui.confirm(a, R.drawable.ic_book, "الانتقال إلى سورة جديدة", msg, "انتقال", "إلغاء",
        () -> a.openSurahSilent(fm, fay, wasPlaying),
        () -> { if (pager != null) pager.snapBack(); });
  }

  void updateBackFab() {
    if (backFab == null || pager == null) return;
    boolean show = pageOn() && pager.getVisibility() == View.VISIBLE && pager.page() != curPageIndex();
    backFab.setVisibility(show ? View.VISIBLE : View.GONE);
  }

  /** Shows the pager in page mode, the ayah list otherwise. In page mode the header floats
   *  over the page (which fills the whole screen); in list mode it sits back in the column. */
  void applyMode() {
    if (pager == null || list == null) return;
    if (pageOn()) {
      if (headBar != null && headBar.getParent() == root) {
        root.removeView(headBar);
        body.addView(headBar, new FrameLayout.LayoutParams(-1, -2, Gravity.TOP));
        headBar.setBackgroundColor(Ui.barSolid());
      }
      pager.setPadding(0, 0, 0, 0);
      list.setVisibility(View.GONE);
      pager.setVisibility(View.VISIBLE);
      pager.setPage(curPageIndex(), false);
    } else {
      if (headBar != null && headBar.getParent() == body) {
        body.removeView(headBar);
        root.addView(headBar, 0);
        headBar.setBackgroundColor(Ui.barSolid());
      }
      pager.setVisibility(View.GONE);
      list.setVisibility(View.VISIBLE);
    }
    placeZenFab();
    updateBackFab();
  }

  /** Positions and shows the show/hide button: bottom-left, just above the collapsed player when
   *  the overlays are on, near the bottom edge when they are hidden; only in page mode. */
  void placeZenFab() {
    if (zenFab == null) return;
    boolean show = pageOn() && pager != null && pager.getVisibility() == View.VISIBLE && sheet == null;
    zenFab.setVisibility(show ? View.VISIBLE : View.GONE);
    FrameLayout.LayoutParams fl = (FrameLayout.LayoutParams) zenFab.getLayoutParams();
    fl.gravity = Gravity.BOTTOM | Gravity.END;
    // sits above the player at its real height (collapsed or expanded), never behind it
    int ph = player != null && player.getHeight() > 0 ? player.getHeight() : fixedBottom();
    int bm = zen ? Ui.dp(24) : ph + Ui.dp(8);
    if (fl.bottomMargin != bm) { fl.bottomMargin = bm; zenFab.setLayoutParams(fl); }
    zenFab.setElevation(Ui.dp(16));
    ((android.widget.ImageView) zenFab.getChildAt(0)).setImageResource(zen ? R.drawable.ic_eye_off : R.drawable.ic_eye);
  }

  /** Full-screen reading: a tap on the page hides (or brings back) the header, player and system bars. */
  void setZen(boolean z) {
    if (zen == z) return;
    zen = z;
    headBar.setVisibility(z ? View.GONE : View.VISIBLE);
    player.setVisibility(z ? View.GONE : View.VISIBLE);
    View d = a.getWindow().getDecorView();
    if (z) {
      oldSysUi = d.getSystemUiVisibility();
      d.setSystemUiVisibility(oldSysUi | View.SYSTEM_UI_FLAG_FULLSCREEN | View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY);
    } else if (oldSysUi >= 0) {
      d.setSystemUiVisibility(oldSysUi);
    }
    if (pager != null && pageOn()) pager.requestLayout();
    updateListPad();
    updateBackFab();
    placeZenFab();
  }

  /** Notifies both the list adapter and the pager that the rows/pages changed (highlight moved, text updated). */
  void rowsChanged() {
    if (adapter != null) adapter.notifyDataSetChanged();
    if (pager != null && pager.getVisibility() == View.VISIBLE) pager.refreshCurrent();
    updateBackFab();
  }

  void setCollapsed(boolean c) {
    collapsed = c;
    a.store.setPlayerCollapsed(c);
    fullBox.setVisibility(c ? View.GONE : View.VISIBLE);
    miniRow.setVisibility(c ? View.VISIBLE : View.GONE);
    updateBar();
    player.post(this::updateListPad);
  }

  boolean busyAudio() { return loadingAudio || (playing && !mpReady); }

  void updateBar() {
    int ic = (playing && !singleOnly) ? R.drawable.ic_pause : R.drawable.ic_play;
    playIcon.setImageResource(ic);
    miniPlayIcon.setImageResource(ic);
    reciterTx.setText(Reciters.name(a, a.store.reciter()));
    paintExtra(repeatB, repeatMode != 0);
    paintExtra(speedB, Math.abs(speed - 1f) > 0.01f);
    paintExtra(sleepB, sleepMin != 0);
    boolean busy = busyAudio() && !singleOnly;
    final int bc = singleOnly ? holdCur : cur;
    statusSpin.setVisibility(busy ? View.VISIBLE : View.GONE);
    // previous/next move between surahs (wrapping), so they never depend on the ayah position
    boolean pOff = false, nOff = false;
    prevB.setEnabled(!pOff);
    prevB.setAlpha(pOff ? 0.4f : 1f);
    nextB.setEnabled(!nOff);
    nextB.setAlpha(nOff ? 0.4f : 1f);
    kick();
    if (ayahs != null) status.setText("الآية " + Arabic.toAr(bc + 1) + " من " + Arabic.toAr(ayahs.length) + (est && full ? " · تقريبي" : ""));
    if (adapter != null) rowsChanged();
    int pi = playing ? playingIdx : -1;
    if (pi != lastPlay) {
      lastPlay = pi;
      if (sheet != null && sheetKind == 0 && pi >= 0) openSheet(pi);
    }
    syncMedia();
  }

  static SurahScreen live;
  Runnable syncRun;

  /** The media notification shows while audio is playing or paused mid-surah. */
  /** A single ayah played from its card: no media notification, and the bottom player (icon, bar, counter) is left alone. */
  void beginSingle(int k) {
    if (!singleOnly) { holdFrac = overallFrac(); holdCur = cur; }
    cur = k;
    singleOnly = true;
  }
  void endSingle() {
    if (singleOnly) { cur = holdCur; singleOnly = false; }
  }

  boolean wantNotification() { return !destroyed && !singleOnly && (playing || (mp != null && mpReady) || loadingAudio); }

  void syncMedia() {
    if (destroyed) return;
    if (playing || loadingAudio) live = this;
    if (live != this) return;
    if (syncRun == null) syncRun = () -> { if (!destroyed) PlaybackService.sync(a); };
    a.ui.removeCallbacks(syncRun);
    a.ui.postDelayed(syncRun, 250);
  }

  // ---------- loading ----------
  void load() {
    if (errorBox != null) { body.removeView(errorBox); errorBox = null; }
    list.setVisibility(View.GONE);
    loader.setVisibility(View.VISIBLE);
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
    if (destroyed) return;
    loader.setVisibility(View.GONE);
    LinearLayout box = new LinearLayout(a);
    box.setOrientation(LinearLayout.VERTICAL);
    box.setGravity(Gravity.CENTER);
    box.setPadding(Ui.dp(32), 0, Ui.dp(32), Ui.dp(80));
    box.setBackgroundColor(Ui.bg());
    box.addView(Ui.icon(a, R.drawable.ic_error, 48, Ui.goldText()), new LinearLayout.LayoutParams(Ui.dp(48), Ui.dp(48)));
    TextView m = Ui.tv(a, "تعذّر تحميل السورة، تحقق من اتصالك بالإنترنت", 20, Ui.text(), true);
    m.setGravity(Gravity.CENTER);
    m.setPadding(0, Ui.dp(14), 0, 0);
    box.addView(m);
    TextView retry = Ui.button(a, "إعادة المحاولة", Ui.PRIMARY, Ui.ON_PRIMARY);
    LinearLayout.LayoutParams rl = new LinearLayout.LayoutParams(-2, -2);
    rl.topMargin = Ui.dp(16);
    box.addView(retry, rl);
    retry.setOnClickListener(v -> load());
    TextView hint = Ui.ui(a, "يمكنك الرجوع وفتح سورة أخرى", 14, Ui.sub(), false);
    hint.setGravity(Gravity.CENTER);
    hint.setPadding(0, Ui.dp(14), 0, 0);
    box.addView(hint);
    errorBox = box;
    body.addView(box, 1, new FrameLayout.LayoutParams(-1, -1));
    updateBar();
  }

  // ---------- ayah cards ----------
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
    w.setLayoutParams(new LinearLayout.LayoutParams(-2, Ui.dp(44)));
    return w;
  }

  View card(int k) {
    final boolean nowPlaying = playing && k == playingIdx;
    final boolean hl = k == highlight;
    final boolean sel = k == cur;
    LinearLayout c = new LinearLayout(a);
    c.setOrientation(LinearLayout.VERTICAL);
    if (nowPlaying || hl) {
      c.setBackground(Ui.rect(Ui.activeBg(), 16, Ui.GOLD_LINE, 1.5f));
      c.setElevation(Ui.dp(6));
      if (android.os.Build.VERSION.SDK_INT >= 28) { c.setOutlineAmbientShadowColor(Ui.MINT); c.setOutlineSpotShadowColor(Ui.MINT); }
    } else if (sel) {
      c.setBackground(Ui.rect(Ui.activeBg(), 16, Ui.withAlpha(Ui.GOLD_LINE, 0.40f), 1.5f));
    } else {
      c.setBackground(Ui.cardBg());
    }
    c.setPadding(Ui.dp(16), Ui.dp(16), Ui.dp(16), Ui.dp(16));
    LinearLayout top = new LinearLayout(a);
    top.setGravity(Gravity.CENTER_VERTICAL);
    TextView num = Ui.ui(a, Arabic.toAr(k + 1), 15, Ui.goldText(), true);
    num.setGravity(Gravity.CENTER);
    num.setIncludeFontPadding(false);
    num.setBackground(Ui.oval(Ui.medallion(), Ui.GOLD_LINE, 1f));
    top.addView(num, new LinearLayout.LayoutParams(Ui.dp(40), Ui.dp(40)));
    final int kk = k;
    // bookmark
    final boolean bm = a.store.isBookmarked(n, k + 1);
    FrameLayout bk = new FrameLayout(a);
    bk.addView(Ui.icon(a, bm ? R.drawable.ic_bookmark_on : R.drawable.ic_bookmark, 22, bm ? Ui.GOLD : Ui.sub()), new FrameLayout.LayoutParams(Ui.dp(22), Ui.dp(22), Gravity.CENTER));
    bk.setClickable(true);
    bk.setContentDescription(bm ? "إزالة العلامة" : "حفظ علامة");
    bk.setOnClickListener(v -> { boolean on = a.store.toggleBookmark(n, kk + 1); Ui.toast(a, on ? "تم حفظ العلامة" : "تمت إزالة العلامة"); rowsChanged(); });
    Ui.press(bk);
    LinearLayout.LayoutParams bkl = new LinearLayout.LayoutParams(Ui.dp(44), Ui.dp(44));
    bkl.setMarginStart(Ui.dp(4));
    top.addView(bk, bkl);
    top.addView(new View(a), new LinearLayout.LayoutParams(0, 1, 1f));
    final int tk = k;
    boolean dk = Ui.dark;
    top.addView(actionBtn(R.drawable.ic_book, "تفسير", dk ? Ui.withAlpha(Ui.EMERALD, 0.85f) : Ui.withAlpha(Ui.EMERALD, 0.14f),
        dk ? Ui.onBar() : Ui.text(), dk ? Ui.GOLD : 0xFF7A5C00,
        Ui.withAlpha(Ui.GOLD_LINE, 0.30f), "تفسير الآية " + (k + 1), () -> openSheet(tk)));
    top.addView(actionBtn(nowPlaying ? R.drawable.ic_pause : R.drawable.ic_play, nowPlaying ? "إيقاف" : "تشغيل",
        nowPlaying ? Ui.PRIMARY : Ui.chip(), nowPlaying ? Ui.ON_PRIMARY : Ui.text(), nowPlaying ? Ui.ON_PRIMARY : Ui.text(),
        nowPlaying ? 0 : Ui.cardBorder(), null, () -> {
          if (playing && playingIdx == kk) { pause(); return; }
          beginSingle(kk);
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
    v.setText(Ui.fixedLine(ayahs[k], Math.round(fsp * 2.0f * a.getResources().getDisplayMetrics().scaledDensity)));
    v.setPadding(0, Ui.dp(8), 0, 0);
    c.addView(v);
    if (a.store.showTafsir()) {
      String[] tf = tafsirLocal.get(a.store.tafsirEd());
      TextView it = Ui.ui(a, tf == null ? "" : (k < tf.length && !tf[k].trim().isEmpty() ? tf[k] : "لا يتوفر تفسير لهذه الآية"), Ui.TAFSIR_SP[a.store.fontLevel()], Ui.sub(), false);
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
    c.setOnLongClickListener(x -> { ayahMenu(kk); return true; });
    if (sel && lastAnim != k) {
      lastAnim = k;
      c.setScaleX(0.96f);
      c.setScaleY(0.96f);
      c.animate().scaleX(1f).scaleY(1f).setDuration(220).start();
    }
    FrameLayout w = new FrameLayout(a);
    w.setPadding(Ui.dp(14), Ui.dp(6), Ui.dp(14), Ui.dp(6));
    w.setClipChildren(false);
    w.setClipToPadding(false);
    w.addView(c);
    return w;
  }

  /**
   * End-of-ayah marker drawn by hand: Amiri's ornament with the ayah number centered inside.
   * Font ligatures (digit+\u06DD) shape differently across devices, so this draws both glyphs directly.
   */
  static final class MarkerSpan extends ReplacementSpan {
    private final String num;
    private final int color;
    MarkerSpan(String num, int color) { this.num = num; this.color = color; }
    @Override public int getSize(Paint paint, CharSequence text, int start, int end, Paint.FontMetricsInt fm) {
      return Math.round(paint.getTextSize() * 1.45f);
    }
    @Override public void draw(Canvas canvas, CharSequence text, int start, int end, float x, int top, int y, int bottom, Paint paint) {
      float base = paint.getTextSize();
      int oldColor = paint.getColor();
      float w = base * 1.45f, cx = x + w / 2f;
      Rect ro = new Rect(), rn = new Rect();
      paint.setColor(color);
      paint.setTextSize(base * 1.3f);
      paint.getTextBounds("\u06DD", 0, 1, ro);
      canvas.drawText("\u06DD", cx - ro.exactCenterX(), y, paint);
      paint.setTextSize(base * 0.6f);
      paint.getTextBounds(num, 0, num.length(), rn);
      canvas.drawText(num, cx - rn.exactCenterX(), y + ro.exactCenterY() - rn.exactCenterY(), paint);
      paint.setTextSize(base);
      paint.setColor(oldColor);
    }
  }

  /** One mushaf page of this surah: cream block, continuous text, round ayah markers, gold highlight on the current ayah. */
  /** ScrollView hosting one mushaf page: knows the real viewport height and asks the page to fit it. */
  static final class PageScroll extends android.widget.ScrollView {
    interface Fit { void fit(int vh, int vw); }
    Fit fit;
    PageScroll(android.content.Context c) { super(c); setFillViewport(true); }
    @Override protected void onMeasure(int ws, int hs) {
      int vh = MeasureSpec.getMode(hs) == MeasureSpec.EXACTLY ? MeasureSpec.getSize(hs) : 0;
      int vw = MeasureSpec.getSize(ws);
      if (vh > 0 && fit != null) fit.fit(vh, vw);
      super.onMeasure(ws, hs);
      View ch = getChildAt(0);
      if (vh > 0 && ch != null) {
        int cw = MeasureSpec.makeMeasureSpec(vw - getPaddingLeft() - getPaddingRight(), MeasureSpec.EXACTLY);
        ch.measure(cw, MeasureSpec.makeMeasureSpec(0, MeasureSpec.UNSPECIFIED));
        if (ch.getMeasuredHeight() < vh)
          ch.measure(cw, MeasureSpec.makeMeasureSpec(vh, MeasureSpec.EXACTLY));
      }
    }
  }

  private interface ScaleFn { void apply(float sc); }

  /** Mushaf page text drawn from a StaticLayout we control exactly: lines can never
      run past the text width, and taps map straight to ayah spans. */
  static final class PageText extends View {
    private final android.text.TextPaint tp;
    private CharSequence text = "";
    private Layout lay;
    private int wantW;
    private float add = 0f, mult = 1.15f;
    PageText(android.content.Context c, int color) {
      super(c);
      tp = new android.text.TextPaint(Paint.ANTI_ALIAS_FLAG);
      tp.setColor(color);
      tp.setTypeface(Ui.amiri);
      tp.linkColor = color;
    }
    void setWidth(int w) { if (w != wantW && w > 0) { wantW = w; rebuild(); } }
    void setContent(CharSequence t) { text = t; rebuild(); }
    void setTextSizePx(float px) { tp.setTextSize(px); rebuild(); }
    void setSpacing(float a, float m) { add = a; mult = m; rebuild(); }
    void setSpacingAdd(float a2) { add = a2; rebuild(); }
    int lineCount() { return lay != null ? lay.getLineCount() : 0; }
    float lineH() { return lay != null && lay.getLineCount() > 0 ? lay.getLineBottom(0) - lay.getLineTop(0) : 0; }
    float maxLineW() { float m = 0; if (lay != null) for (int i = 0; i < lay.getLineCount(); i++) m = Math.max(m, lay.getLineWidth(i)); return m; }
    private void rebuild() {
      if (wantW <= 0 || text.length() == 0) return;
      android.text.StaticLayout.Builder b = android.text.StaticLayout.Builder.obtain(text, 0, text.length(), tp, wantW)
        .setAlignment(Layout.Alignment.ALIGN_NORMAL)
        .setLineSpacing(add, mult)
        .setIncludePad(false);
      if (android.os.Build.VERSION.SDK_INT >= 26) b.setJustificationMode(Layout.JUSTIFICATION_MODE_INTER_WORD);
      lay = b.build();
    }
    @Override protected void onMeasure(int ws, int hs) {
      if (lay != null) setMeasuredDimension(wantW, lay.getHeight()); else super.onMeasure(ws, hs);
    }
    @Override protected void onDraw(Canvas canvas) { if (lay != null) lay.draw(canvas); }
    @Override public boolean onTouchEvent(android.view.MotionEvent e) {
      if (e.getAction() == android.view.MotionEvent.ACTION_UP && lay != null) {
        int line = lay.getLineForVertical((int) e.getY());
        int off = lay.getOffsetForHorizontal(line, e.getX());
        if (text instanceof Spanned) {
          ClickableSpan[] sp = ((Spanned) text).getSpans(off, off, ClickableSpan.class);
          if (sp.length == 0 && off > 0) sp = ((Spanned) text).getSpans(off - 1, off, ClickableSpan.class);
          if (sp.length > 0) { sp[0].onClick(this); return true; }
        }
        performClick();
        return true;
      }
      return e.getAction() == android.view.MotionEvent.ACTION_DOWN || super.onTouchEvent(e);
    }
    @Override public boolean performClick() { super.performClick(); return true; }
  }

  View pageRow(final int page) { return pageRowFor(n, ayahs, basmala, true, page); }

  /** Static (non-interactive) page of another surah, read from the bundled text: the neighbour shown while
   *  dragging past the first or last page, so the mushaf reads as one continuous book. */
  View ghostPage(int surah, boolean last) {
    try {
      String[] t = a.api.surahText(surah);
      int p = last ? Mushaf.firstPage(surah) + Mushaf.pageCount(surah) - 1 : Mushaf.firstPage(surah);
      return pageRowFor(surah, t, surah != 1 && surah != 9, false, p);
    } catch (Exception e) { return null; }
  }

  View pageRowFor(final int n, final String[] ayahs, final boolean basmala, final boolean live, final int page) {
    final int PAGE_BG = 0xFFF6EDDA, PAGE_TX = 0xFF2B2118, PAGE_GOLD = 0xFF8A6D1F;
    final int g0 = Mushaf.globalAyah(n, 1);
    final int g1 = Mushaf.globalAyah(n, Surahs.AYAHS[n - 1]);
    final int next = page < 604 ? Mushaf.starts[page] : 6237;
    final int k0 = Math.max(g0, Mushaf.starts[page - 1]) - g0; // 0-based first ayah of this surah on this page
    final int k1 = Math.min(g1, next - 1) - g0;

    LinearLayout c = new LinearLayout(a);
    c.setOrientation(LinearLayout.VERTICAL);
    c.setBackground(Ui.rect(PAGE_BG, 0, Ui.withAlpha(Ui.GOLD_LINE, 0.55f), 1f));
    c.setPadding(Ui.dp(18), Ui.dp(14), Ui.dp(18), Ui.dp(14));

    // header: surah name right, juz left, gold divider
    LinearLayout hdr = new LinearLayout(a);
    hdr.setGravity(Gravity.CENTER_VERTICAL);
    TextView name = Ui.tv(a, "سورة " + Surahs.NAMES[n - 1], 17, PAGE_GOLD, true);
    hdr.addView(name, new LinearLayout.LayoutParams(-2, -2));
    hdr.addView(new View(a), new LinearLayout.LayoutParams(0, 1, 1f));
    TextView juz = Ui.ui(a, "الجزء " + Arabic.toAr(Mushaf.juzOf(n, k0 + 1)), 13, PAGE_GOLD, true);
    hdr.addView(juz, new LinearLayout.LayoutParams(-2, -2));
    c.addView(hdr);
    View dv = new View(a);
    dv.setBackgroundColor(Ui.withAlpha(Ui.GOLD_LINE, 0.7f));
    LinearLayout.LayoutParams dl = new LinearLayout.LayoutParams(-1, Ui.dp(1));
    dl.topMargin = Ui.dp(4);
    dl.bottomMargin = Ui.dp(6);
    c.addView(dv, dl);

    // on short pages the text block centers vertically between the header and the page number
    View topSpacer = new View(a);
    c.addView(topSpacer, new LinearLayout.LayoutParams(1, 0, 1f));

    // basmala line inside the first page of the surah (surah 1 already has it as ayah 1; surah 9 has none)
    final TextView[] bsm = new TextView[1];
    if (basmala && page == Mushaf.firstPage(n)) {
      bsm[0] = Ui.tv(a, "بِسْمِ ٱللَّهِ ٱلرَّحْمَٰنِ ٱلرَّحِيمِ", 26, PAGE_GOLD, true);
      bsm[0].setTypeface(Ui.amiriBold);
      bsm[0].setGravity(Gravity.CENTER);
      bsm[0].setPadding(0, 0, 0, Ui.dp(8));
      c.addView(bsm[0]);
    }

    // continuous text with ayah-end markers
    SpannableStringBuilder ssb = new SpannableStringBuilder();
    for (int k = k0; k <= k1; k++) {
      final int kk = k;
      int st = ssb.length();
      ssb.append(ayahs[k]);
      int en = ssb.length();
      if (live) ssb.setSpan(new ClickableSpan() {
        @Override public void onClick(View v) {
          if (cur == kk) { ayahMenu(kk); return; }
          cur = kk;
          save();
          updateBar();
          rowsChanged();
        }
        @Override public void updateDrawState(android.text.TextPaint ds) {
          ds.setUnderlineText(false);
          ds.setColor(PAGE_TX);
          ds.setTypeface(Ui.amiri);
        }
      }, st, en, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
      if (live && k == cur) {
        boolean np = playing && playingIdx == k;
        ssb.setSpan(new BackgroundColorSpan(np ? 0x73E9C349 : 0x4DE9C349), st, en, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
      }
      int ms = ssb.length();
      // the marker sits on a real (non-space) character: a space at a line end is trimmed by the layout and its marker never drew
      ssb.append("\u06DD ");
      ssb.setSpan(new MarkerSpan(Arabic.toAr(k + 1), PAGE_GOLD), ms, ms + 1, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
    }
    final float fsp = Ui.FONT_SP[a.store.fontLevel()];
    final float basePx = android.util.TypedValue.applyDimension(android.util.TypedValue.COMPLEX_UNIT_SP, fsp, a.getResources().getDisplayMetrics());
    final PageText v = new PageText(a, PAGE_TX);
    v.setContent(ssb);
    c.addView(v, new LinearLayout.LayoutParams(-1, -2));

    // spacer pushes the page number to the bottom when the card is stretched to full height
    View spacer = new View(a);
    c.addView(spacer, new LinearLayout.LayoutParams(1, 0, 1f));

    // footer: page number
    TextView pg = Ui.tv(a, Arabic.toAr(page), 13, PAGE_GOLD, true);
    pg.setGravity(Gravity.CENTER);
    pg.setPadding(0, Ui.dp(4), 0, 0);
    c.addView(pg);

    // A real mushaf page: one constant text size on every page (PageFit), markers scale with it,
    // the page never scrolls, and short pages stretch to the full height with extra line spacing.
    final FrameLayout w = new FrameLayout(a);
    w.setPadding(0, 0, 0, 0);
    w.addView(c);
    PageScroll sv = new PageScroll(a);
    sv.addView(w);
    final int[] fittedSig = {-1};
    final ScaleFn applyScale = (scx) -> {
      v.setTextSizePx(basePx * scx);
      v.setSpacing(0f, PageFit.multFor(scx));
      if (bsm[0] != null) bsm[0].setTextSize(26f * scx);
    };
    sv.fit = (vh, vw) -> {
      // the card spans the full screen; the floating header and player stay clear of the text.
      // the text size is ONE constant scale for every page (PageFit), so a dense page and a
      // normal page show identical glyphs; short pages still fill the screen by spreading the
      // extra height as line spacing. small surahs (one mushaf page) are exempt and scale up to
      // fill. when the overlays are hidden (zen) the page fills the whole screen edge to edge
      // and refits against it; the eye button floats over the page itself.
      // the layout never depends on the overlays: no padding for them (they float over the text)
      // and the height is locked to the first one measured, so hiding or showing the header, player
      // and system bars never changes the text size or its line breaks
      if (fitVh == 0) fitVh = vh;
      vh = fitVh;
      int ot = 0, ob = 0;
      int sig = vh + PageFit.gen() * 100000;
      if (fittedSig[0] == sig) return;
      int padT = Ui.dp(2) + ot, padB = Ui.dp(6) + ob;
      if (c.getPaddingTop() != padT || c.getPaddingBottom() != padB) c.setPadding(Ui.dp(20), padT, Ui.dp(20), padB);
      int cw = View.MeasureSpec.makeMeasureSpec(vw - w.getPaddingLeft() - w.getPaddingRight(), View.MeasureSpec.EXACTLY);
      int textW = vw - w.getPaddingLeft() - w.getPaddingRight() - c.getPaddingLeft() - c.getPaddingRight();
      v.setWidth(textW);
      int avail = vh - w.getPaddingTop() - w.getPaddingBottom();
      float sc;
      // every page is fitted on its own to fill the screen (no uniform size across pages), computed
      // once against the locked fit height so showing or hiding the overlays never reflows it
      if (true) {
        // small surah (fits on one mushaf page, like al-Fatiha and the short closing surahs):
        // exempt from the constant size, its text scales to fill the page as before
        float lo = 0.3f, hi = 2.5f;
        for (int i = 0; i < 14; i++) {
          float mid = (lo + hi) / 2f;
          applyScale.apply(mid);
          c.measure(cw, View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED));
          if (c.getMeasuredHeight() <= avail) lo = mid; else hi = mid;
        }
        sc = lo;
      } else {
        String fsig = PageFit.sig(basePx, textW, avail, padT + padB);
        sc = PageFit.get(fsig);
        if (sc <= 0) {
          PageFit.request(a, fsig, basePx, textW, avail, padT + padB, new Runnable() {
            public void run() {
              if (destroyed || pager == null || !pageOn() || pager.getVisibility() != View.VISIBLE) return;
              // never rebuild pages under the user's finger or mid flip (it blanked the page and snapped it back)
              if (pager.busy()) { a.ui.postDelayed(this, 250); return; }
              pager.setPage(pager.page(), false);
            }
          });
          sc = 1f;
        }
      }
      applyScale.apply(sc);
      for (int i = 0; i < 4 && v.maxLineW() > textW + 1; i++) { sc *= 0.97f; applyScale.apply(sc); }
      c.measure(cw, View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED));
      int slack = avail - c.getMeasuredHeight();
      if (slack > 0 && v.lineCount() > 1) {
        float add = slack / (float) (v.lineCount() + 1);
        // spread the leftover height between the lines so the page fills the screen;
        // back off gradually when the full spread would overflow instead of dropping it
        for (float f = 1f; add * f > 0.5f; f *= 0.5f) {
          v.setSpacingAdd(add * f);
          c.measure(cw, View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED));
          if (c.getMeasuredHeight() <= avail) break;
          if (add * f * 0.5f <= 0.5f) v.setSpacingAdd(0f);
        }
      }
      fittedSig[0] = sig;
    };
    return sv;
  }

  String ayahShareText(int k) {
    return ayahs[k] + "\n[سورة " + Surahs.NAMES[n - 1] + " : " + Arabic.toAr(k + 1) + "]";
  }

  /** The ayah card: branded dialog with the ayah number in a gold ring, an Amiri excerpt, and icon actions. */
  void ayahMenu(final int k) {
    final boolean bm = a.store.isBookmarked(n, k + 1);
    LinearLayout box = Ui.dlgCard(a);
    box.setGravity(Gravity.CENTER_HORIZONTAL);

    // ayah number inside a gold double ring, like the page markers
    FrameLayout ring = new FrameLayout(a);
    android.graphics.drawable.GradientDrawable rg = new android.graphics.drawable.GradientDrawable();
    rg.setShape(android.graphics.drawable.GradientDrawable.OVAL);
    rg.setColor(Ui.withAlpha(Ui.GOLD, 0.10f));
    rg.setStroke(Ui.dp(1.4f), Ui.withAlpha(Ui.GOLD_LINE, 0.9f));
    ring.setBackground(rg);
    TextView num = Ui.tv(a, Arabic.toAr(k + 1), 24, Ui.GOLD, true);
    ring.addView(num, new FrameLayout.LayoutParams(-2, -2, Gravity.CENTER));
    box.addView(ring, new LinearLayout.LayoutParams(Ui.dp(64), Ui.dp(64)));

    TextView st = Ui.tv(a, "الآية " + Arabic.toAr(k + 1) + " · سورة " + Surahs.NAMES[n - 1], 15, Ui.goldText(), true);
    st.setGravity(Gravity.CENTER);
    st.setPadding(0, Ui.dp(10), 0, Ui.dp(4));
    box.addView(st);
    box.addView(Ui.ornament(a));

    // the ayah itself in Amiri, as a quiet quote card
    TextView ay = Ui.tv(a, ayahs[k], 17, Ui.text(), false);
    ay.setGravity(Gravity.CENTER);
    ay.setLineSpacing(0, 1.4f);
    ay.setMaxLines(4);
    ay.setEllipsize(android.text.TextUtils.TruncateAt.END);
    ay.setBackground(Ui.rect(Ui.withAlpha(Ui.PRIMARY, 0.10f), 14, 0, 0));
    ay.setPadding(Ui.dp(14), Ui.dp(12), Ui.dp(14), Ui.dp(12));
    LinearLayout.LayoutParams ayl = new LinearLayout.LayoutParams(-1, -2);
    ayl.topMargin = Ui.dp(12);
    box.addView(ay, ayl);

    final android.app.Dialog d = Ui.dlg(a, box, 310);
    String[] labels = {"نسخ الآية", "مشاركة الآية", "عرض التفسير", bm ? "إزالة العلامة" : "حفظ علامة"};
    int[] icons = {R.drawable.ic_copy, R.drawable.ic_share, R.drawable.ic_book, bm ? R.drawable.ic_bookmark_on : R.drawable.ic_bookmark};
    Runnable[] acts = {
      () -> {
        android.content.ClipboardManager cm = (android.content.ClipboardManager) a.getSystemService(android.content.Context.CLIPBOARD_SERVICE);
        cm.setPrimaryClip(android.content.ClipData.newPlainText("ayah", ayahShareText(k)));
        Ui.toast(a, "تم نسخ الآية");
      },
      () -> {
        android.content.Intent i = new android.content.Intent(android.content.Intent.ACTION_SEND);
        i.setType("text/plain");
        i.putExtra(android.content.Intent.EXTRA_TEXT, ayahShareText(k));
        try { a.startActivity(android.content.Intent.createChooser(i, "مشاركة الآية")); } catch (Exception ignored) { }
      },
      () -> openSheet(k),
      () -> { boolean on = a.store.toggleBookmark(n, k + 1); Ui.toast(a, on ? "تم حفظ العلامة" : "تمت إزالة العلامة"); rowsChanged(); }
    };
    for (int i = 0; i < labels.length; i++) {
      final int x = i;
      LinearLayout r = new LinearLayout(a);
      r.setGravity(Gravity.CENTER_VERTICAL);
      FrameLayout ic = new FrameLayout(a);
      ic.setBackground(Ui.oval(Ui.withAlpha(Ui.PRIMARY, 0.15f), 0, 0));
      ic.addView(Ui.icon(a, icons[x], 20, Ui.goldText()), new FrameLayout.LayoutParams(Ui.dp(20), Ui.dp(20), Gravity.CENTER));
      LinearLayout.LayoutParams il = new LinearLayout.LayoutParams(Ui.dp(40), Ui.dp(40));
      il.setMarginEnd(Ui.dp(12));
      r.addView(ic, il);
      r.addView(Ui.ui(a, labels[x], 16, Ui.text(), false));
      r.setPadding(Ui.dp(6), 0, Ui.dp(6), 0);
      r.setClickable(true);
      Ui.press(r);
      r.setOnClickListener(vv -> { d.dismiss(); acts[x].run(); });
      LinearLayout.LayoutParams rl = new LinearLayout.LayoutParams(-1, Ui.dp(52));
      if (x == 0) rl.topMargin = Ui.dp(10);
      box.addView(r, rl);
    }
    d.show();
  }

  void jumpDialog() {
    if (ayahs == null) { Ui.toast(a, "انتظر تحميل السورة"); return; }
    Ui.numberDialog(a, "الانتقال إلى آية", "رقم الآية (١ - " + Arabic.toAr(ayahs.length) + ")", ayahs.length, "انتقال", v -> {
      boolean was = playing;
      cur = v - 1;
      highlight = cur;
      save();
      if (was) { stop(); }
      updateBar();
      scrollToCur(false);
      if (was) play();
      a.ui.postDelayed(() -> { if (highlight == cur) { highlight = -1; if (adapter != null && !destroyed) rowsChanged(); } }, 2000);
    });
  }

  void showAyahs(String[] t) {
    if (destroyed) return;
    Mushaf.load(a);
    ayahs = t;
    if (cur >= t.length) cur = 0;
    loader.setVisibility(View.GONE);
    list.setVisibility(View.VISIBLE);
    if (api.offline.contains(n)) {
      TextView p4 = Ui.pill(a, "محفوظة على الجهاز", Ui.onBar(), Ui.withAlpha(Ui.WHITE, 0.12f));
      LinearLayout.LayoutParams pl = new LinearLayout.LayoutParams(-2, -2);
      pl.setMargins(Ui.dp(4), 0, Ui.dp(4), 0);
      info.addView(p4, pl);
    }
    if (Mushaf.starts != null) {
      final TextView pm = Ui.pill(a, a.store.pageMode() ? "عرض الآيات" : "عرض الصفحة", Ui.ON_GOLD, Ui.GOLD);
      pm.setClickable(true);
      pm.setContentDescription("تبديل طريقة العرض");
      // reads as a real button: larger, icon, stronger gold fill with a ring and a soft lift
      pm.setTextSize(13);
      pm.setSingleLine(true);
      pm.setMinHeight(Ui.dp(32));
      pm.setPadding(Ui.dp(12), Ui.dp(5), Ui.dp(12), Ui.dp(5));
      pm.setBackground(Ui.rect(Ui.GOLD, 20, Ui.GOLD_LINE, 1));
      pm.setElevation(Ui.dp(3));
      pm.setCompoundDrawablePadding(Ui.dp(5));
      pm.setCompoundDrawablesRelative(modeIcon(a.store.pageMode()), null, null, null);
      pm.setOnClickListener(v -> {
        a.store.setPageMode(!a.store.pageMode());
        pm.setText(a.store.pageMode() ? "عرض الآيات" : "عرض الصفحة");
        if (pm.getCompoundDrawablesRelative()[0] != null) pm.setCompoundDrawablesRelative(modeIcon(a.store.pageMode()), null, null, null);
        if (adapter != null) adapter.notifyDataSetChanged();
        applyMode();
        list.post(() -> scrollToCur(false));
      });
      Ui.press(pm);
      LinearLayout.LayoutParams pl = new LinearLayout.LayoutParams(-2, -2);
      pl.setMargins(Ui.dp(4), 0, Ui.dp(4), 0);
      info.addView(pm, pl);
      // the chip row must never overlap: measure it, drop the optional on-device chip, then the icon, if it is too wide
      final int maxW = a.getResources().getDisplayMetrics().widthPixels - Ui.dp(16);
      info.measure(View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED), View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED));
      if (info.getMeasuredWidth() > maxW && info.getChildCount() > 4) {
        info.removeViewAt(3);
        info.measure(View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED), View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED));
      }
      if (info.getMeasuredWidth() > maxW) pm.setCompoundDrawablesRelative(null, null, null, null);
    }
    adapter = new BaseAdapter() {
      public int getCount() { return (pageOn() ? Mushaf.pageCount(n) : ayahs.length) + (basmala ? 1 : 0); }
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
        int k = i - (basmala ? 1 : 0);
        if (pageOn()) return pageRow(Mushaf.firstPage(n) + k);
        return card(k);
      }
    };
    list.setAdapter(adapter);
    applyMode();
    list.post(this::updateListPad);
    final int pos = posOfCur();
    if (cur > 0) {
      // jump close to the saved ayah, then glide to it
      list.setSelection(Math.max(0, pos - 3));
      list.postDelayed(() -> { if (!destroyed) list.smoothScrollToPositionFromTop(pos, Math.max(0, body.getHeight() / 10), 300); }, 120);
    }
    updateBar();
    if (a.store.showTafsir()) loadTafsir(a.store.tafsirEd(), null);
    if (autoplay) { whole = true; singleOnly = false; updateBar(); play(); }
    if (openSheetOnLoad >= 0) {
      int k = Math.min(openSheetOnLoad, t.length - 1);
      openSheetOnLoad = -1;
      openSheet(k);
    }
  }

  void save() { a.store.setLastRead(n, cur + 1); }

  // ---------- playback ----------
  void toggle() {
    if (ayahs == null) return;
    if (playing) { pause(); return; }
    whole = true;
    if (singleOnly) { endSingle(); releasePlayer(); }
    if (mp != null && !loadingAudio && mpReady) resume();
    else {
      askMediaNotifications();
      play();
    }
  }

  void askMediaNotifications() {
    if (android.os.Build.VERSION.SDK_INT >= 33 && !a.store.flag("media_perm")
        && a.checkSelfPermission("android.permission.POST_NOTIFICATIONS") != android.content.pm.PackageManager.PERMISSION_GRANTED) {
      a.store.setFlag("media_perm");
      a.requestPermissions(new String[] {"android.permission.POST_NOTIFICATIONS"}, 78);
    }
  }

  void pause() {
    if (mp != null && mpReady) mp.pause();
    playing = false;
    updateBar();
  }

  void resume() {
    mp.start();
    applySpeed(mp);
    playing = true;
    updateBar();
    if (full) { a.ui.removeCallbacks(pollRun); a.ui.postDelayed(pollRun, 80); }
  }

  /** Player next/previous: move between surahs (wraps around), like the notification's skip buttons. */
  void step(int d) {
    pendingSeek = -1f;
    endSingle();
    Reciters.R rc = Reciters.get(a, a.store.reciter());
    int nx = n;
    for (int k = 0; k < 114; k++) { nx = d > 0 ? (nx >= 114 ? 1 : nx + 1) : (nx <= 1 ? 114 : nx - 1); if (rc.has[nx]) break; }
    if (nx == n) return;
    PlaybackService.keepUntil = System.currentTimeMillis() + 4000;
    a.openSurah(nx, 1, playing);
  }

  /** Page-style mushaf view (continuous text per mushaf page) vs one card per ayah. */
  boolean pageOn() { return a.store.pageMode() && Mushaf.starts != null && ayahs != null; }

  /** Fixed safe margins for page mode: where the header and the collapsed player sit. The page
   *  layout never changes when overlays show, hide or expand; these reserve enough room that no
   *  text is permanently hidden behind them. */
  int fixedTop() {
    int h = headBar != null ? headBar.getHeight() : 0;
    return h > 0 ? h : Ui.dp(108);
  }
  int fixedBottom() {
    int h = collapsed && player != null && player.getHeight() > 0 ? player.getHeight() : BAR_H + Ui.dp(24) + safePad();
    return h + Ui.dp(4);
  }

  /** Adapter position of the row holding cur, in whichever view mode is active. */
  int posOfCur() {
    if (pageOn()) {
      int fp = Mushaf.firstPage(n);
      int pg = Mushaf.pageOf(n, cur + 1);
      return Math.max(0, pg - fp) + (basmala ? 1 : 0);
    }
    return cur + (basmala ? 1 : 0);
  }

  /** Smooth scroll (300ms) so the ayah sits in the upper third. While the user scrolls by hand, playback follow pauses 5s. */
  void scrollToCur(boolean auto) {
    if (auto && System.currentTimeMillis() - userScrollAt < 5000) return;
    if (pageOn() && pager != null && pager.getVisibility() == View.VISIBLE) {
      pager.setPage(curPageIndex(), true);
      updateBackFab();
      return;
    }
    if (list == null || list.getAdapter() == null) return;
    list.smoothScrollToPositionFromTop(posOfCur(), Math.max(0, body.getHeight() / 10), 300);
  }

  void play() {
    if (ayahs == null) return;
    save();
    rowsChanged();
    final Reciters.R rc = Reciters.get(a, a.store.reciter());
    if (!rc.has[n]) {
      Ui.toast(a, "هذه السورة غير متوفرة بصوت هذا القارئ");
      playing = false;
      updateBar();
      return;
    }
    if (singleOnly && !rc.builtin && noTiming && refsEst == null && refsTried) {
      Ui.toast(a, "تعذّر تقدير أوقات الآيات لهذا القارئ، شغّل السورة كاملة من الأسفل");
      playing = false;
      updateBar();
      return;
    }
    if (!rc.builtin || (a.store.fullAudio() && !fullFailed)) {
      if (tSt != null || noTiming) { playFull(); return; }
      if (rc.read < 0) { NLog.add(a, "no ayah timing for " + rc.id + ": estimated highlight"); startEstimated(); return; }
      loadingAudio = true;
      updateBar();
      final int cnt = ayahs.length;
      a.io.execute(() -> {
        try {
          final int[][] t = api.timingRead(n, rc.read, cnt);
          a.ui.post(() -> { loadingAudio = false; tSt = t[0]; tEn = t[1]; if (!destroyed) playFull(); });
        } catch (Exception e) {
          NLog.add(a, "full-surah timing failed (" + e + ")" + (rc.builtin ? ": per-ayah mode" : ": estimated highlight"));
          a.ui.post(() -> { loadingAudio = false; if (rc.builtin) { fullFailed = true; if (!destroyed) play(); } else { if (!destroyed) startEstimated(); } });
        }
      });
      return;
    }
    full = false;
    if (urls == null) {
      loadingAudio = true;
      updateBar();
      final String rec = a.store.reciter();
      a.io.execute(() -> {
        try {
          String[] u = api.surahAudio(n, rec);
          a.ui.post(() -> { loadingAudio = false; urls = u; playCur(); });
        } catch (Exception e) {
          a.ui.post(() -> { loadingAudio = false; Ui.toast(a, "تعذّر تشغيل هذه الآية"); updateBar(); });
        }
      });
    } else playCur();
  }

  /** Reciter without (usable) timing: fetch the 5 built-in reciters' real timings of this surah as references, then play; the estimate itself is made once the real file duration is known. */
  void startEstimated() {
    noTiming = true;
    if (refsEst != null || refsTried) { playFull(); return; }
    loadingAudio = true;
    updateBar();
    final int cnt = ayahs.length;
    a.io.execute(() -> {
      final java.util.List<int[][]> l = new java.util.ArrayList<>();
      for (int i = 0; i < Api.FULL_READ.length; i++) {
        try { l.add(api.timingRead(n, Api.FULL_READ[i], cnt)); } catch (Exception ignored) { }
      }
      a.ui.post(() -> {
        loadingAudio = false;
        refsTried = true;
        if (!l.isEmpty()) refsEst = l; else NLog.add(a, "estimate: no reference timings, plain full surah");
        if (!destroyed) play();
      });
    });
  }

  /** The current ayah cannot play: say so, and in continuous play go on to the next one. */
  void ayahFailed() {
    Ui.toast(a, "تعذّر تشغيل هذه الآية");
    releasePlayer();
    if (whole && !singleOnly && ayahs != null && cur + 1 < ayahs.length) {
      cur++;
      save();
      rowsChanged();
      scrollToCur(true);
      playCur();
    } else {
      playing = false;
      updateBar();
    }
  }

  void applySpeed(MediaPlayer m) {
    if (android.os.Build.VERSION.SDK_INT >= 23 && Math.abs(speed - 1f) > 0.01f) {
      try { m.setPlaybackParams(new android.media.PlaybackParams().setSpeed(speed)); } catch (Exception ignored) { }
    } else if (android.os.Build.VERSION.SDK_INT >= 23) {
      try { if (playing) m.setPlaybackParams(new android.media.PlaybackParams().setSpeed(1f)); } catch (Exception ignored) { }
    }
  }

  void playCur() {
    if (urls == null || cur >= urls.length || urls[cur] == null) { ayahFailed(); return; }
    releasePlayer();
    playingIdx = cur;
    repeatDone = 0;
    mp = new MediaPlayer();
    mpReady = false;
    try {
      mp.setAudioAttributes(new AudioAttributes.Builder().setContentType(AudioAttributes.CONTENT_TYPE_MUSIC).setUsage(AudioAttributes.USAGE_MEDIA).build());
      mp.setDataSource(urls[cur]);
      mp.setOnPreparedListener(m -> {
        mpReady = true;
        if (pendingSeek > 0f) { try { m.seekTo((int) (m.getDuration() * pendingSeek)); } catch (Exception ignored) { } }
        pendingSeek = -1f;
        m.start();
        applySpeed(m);
        updateBar();
        syncMedia();
      });
      mp.setOnCompletionListener(m -> {
        if (repeatMode > 0 && (repeatMode == 3 || repeatDone < (repeatMode == 1 ? 1 : 3))) {
          repeatDone++;
          try { m.seekTo(0); m.start(); applySpeed(m); } catch (Exception ignored) { }
          return;
        }
        if (whole && !singleOnly && cur + 1 < ayahs.length) {
          cur++;
          save();
          rowsChanged();
          scrollToCur(true);
          playCur();
        } else if (whole && !singleOnly && n < 114) {
          final int nx = n + 1;
          Ui.toast(a, "الانتقال إلى سورة " + Surahs.NAMES[nx - 1]);
          PlaybackService.keepUntil = System.currentTimeMillis() + 20000; // keep the media service alive while the next surah loads
          a.ui.post(() -> { if (!destroyed) a.openSurah(nx, 1, true); });
        } else {
          playing = false;
          updateBar();
        }
      });
      mp.setOnErrorListener((m, w, e) -> { mpReady = false; ayahFailed(); return true; });
      playing = true;
      updateBar();
      mp.prepareAsync();
    } catch (Exception e) {
      ayahFailed();
    }
  }

  /** Full-surah file: start at the current ayah (from 0 when playing the whole surah from ayah 1, so the opening is heard). */
  void playFull() {
    final Reciters.R rc = Reciters.get(a, a.store.reciter());
    if (tSt != null && cur >= tSt.length) { tSt = null; tEn = null; noTiming = true; }
    if (tSt == null && rc.builtin && !noTiming) { fullFailed = true; play(); return; }
    releasePlayer();
    full = true;
    playingIdx = tSt == null ? -1 : cur;
    if (tSt == null && refsEst == null && (cur > 0 || singleOnly) && !playing) Ui.toast(a, "لا توجد أوقات للآيات لهذا القارئ، تُشغَّل السورة كاملة");
    repeatDone = 0;
    pendingSeek = -1f;
    final int start0 = tSt == null ? 0 : ((!singleOnly && cur == 0) ? 0 : tSt[cur]);
    mp = new MediaPlayer();
    mpReady = false;
    try {
      mp.setAudioAttributes(new AudioAttributes.Builder().setContentType(AudioAttributes.CONTENT_TYPE_MUSIC).setUsage(AudioAttributes.USAGE_MEDIA).build());
      try { mp.setWakeMode(a, android.os.PowerManager.PARTIAL_WAKE_LOCK); } catch (Throwable ignored) { }
      java.io.File dlf = AudioDl.file(a, rc.id, n);
      boolean haveDl = dlf.isFile() && dlf.length() > 0;
      if (!haveDl && !Ui.online(a)) {
        releasePlayer();
        full = false;
        playing = false;
        updateBar();
        Ui.noInternet(a);
        return;
      }
      if (haveDl) mp.setDataSource(dlf.getAbsolutePath());
      else mp.setDataSource(Reciters.fileUrl(rc, n));
      mp.setOnPreparedListener(m -> {
        mpReady = true;
        int s0 = start0;
        try {
          int dur = m.getDuration();
          if (tSt != null && dur > 0 && tEn[tEn.length - 1] > dur + 8000) { // timings do not belong to this file: drop them rather than highlight wrongly
            NLog.add(a, "timing ends at " + tEn[tEn.length - 1] + "ms but file is " + dur + "ms: highlight off");
            tSt = null; tEn = null; noTiming = true; playingIdx = -1; s0 = 0;
            rowsChanged();
          }
        } catch (Exception ignored) { }
        if (tSt == null && noTiming && refsEst != null) {
          try {
            int dur = m.getDuration();
            int[][] e = dur > 0 ? Est.estimate(refsEst, ayahs.length, dur) : null;
            if (e != null) {
              tSt = e[0]; tEn = e[1]; est = true; playingIdx = cur;
              s0 = (!singleOnly && cur == 0) ? 0 : tSt[cur];
              NLog.add(a, "estimated ayah timing for " + rc.id + " surah " + n + " from " + refsEst.size() + " refs, duration " + dur + "ms");
              rowsChanged();
            }
          } catch (Exception ex) { NLog.add(a, "estimate failed " + ex); }
        }
        try { if (s0 > 0) m.seekTo(s0); } catch (Exception ignored) { }
        m.start();
        applySpeed(m);
        updateBar();
        syncMedia();
        a.ui.removeCallbacks(pollRun);
        a.ui.postDelayed(pollRun, 80);
      });
      mp.setOnCompletionListener(m -> {
        if (destroyed) return;
        final int nx = Reciters.nextAvail(rc, n, 1);
        if (whole && !singleOnly && nx > 0) {
          Ui.toast(a, "الانتقال إلى سورة " + Surahs.NAMES[nx - 1]);
          PlaybackService.keepUntil = System.currentTimeMillis() + 20000; // keep the media service alive while the next surah loads
          a.ui.post(() -> { if (!destroyed) a.openSurah(nx, 1, true); });
        } else {
          playing = false;
          updateBar();
        }
      });
      mp.setOnErrorListener((m, w, e) -> {
        if (!rc.builtin) {
          NLog.add(a, "full-surah player error " + w + "/" + e + " (" + rc.id + ")");
          mpReady = false;
          releasePlayer();
          playing = false;
          Ui.toast(a, "تعذّر تشغيل السورة لهذا القارئ");
          updateBar();
          return true;
        }
        NLog.add(a, "full-surah player error " + w + "/" + e + ": per-ayah mode");
        mpReady = false;
        fullFailed = true;
        tSt = null;
        releasePlayer();
        a.ui.post(() -> { if (!destroyed && playing) { Ui.toast(a, "تعذّر تشغيل السورة كاملة، سيُشغَّل آية آية"); play(); } });
        return true;
      });
      playing = true;
      updateBar();
      mp.prepareAsync();
    } catch (Exception e) {
      NLog.add(a, "full-surah setup failed " + e);
      releasePlayer();
      if (rc.builtin) { fullFailed = true; play(); } else { playing = false; Ui.toast(a, "تعذّر تشغيل السورة لهذا القارئ"); updateBar(); }
    }
  }

  /** Follows the playback position: moves the highlighted ayah, honours repeat and single-ayah play. */
  void pollFull() {
    if (destroyed || !full || mp == null || !mpReady || !playing) return;
    int pos;
    try { pos = mp.getCurrentPosition(); } catch (Exception e) { return; }
    kick(); // surah-level progress bar follows the position
    if (tSt == null) { a.ui.postDelayed(pollRun, 250); return; }
    int idx = 0;
    for (int i = 0; i < tSt.length; i++) { if (tSt[i] <= pos + 60) idx = i; else break; }
    boolean atEnd = cur < tEn.length && pos >= tEn[cur] - 40 && pos < tEn[cur] + 1500;
    if (atEnd) {
      boolean rep = repeatMode > 0 && (repeatMode == 3 || repeatDone < (repeatMode == 1 ? 1 : 3));
      if (rep) {
        repeatDone++;
        try { mp.seekTo(tSt[cur]); } catch (Exception ignored) { }
        a.ui.postDelayed(pollRun, 120);
        return;
      }
      if (singleOnly) {
        try { mp.pause(); } catch (Exception ignored) { }
        playing = false;
        updateBar();
        return;
      }
    }
    if (idx != cur && !(atEnd && idx < cur)) {
      cur = idx;
      repeatDone = 0;
      playingIdx = cur;
      save();
      rowsChanged();
      scrollToCur(true);
      updateBar();
    }
    a.ui.postDelayed(pollRun, 80);
  }

  /** Jumps inside the already loaded full-surah file; false when there is nothing loaded to seek in. */
  boolean fullJump(int k) {
    if (!full || mp == null || !mpReady || tSt == null || k < 0 || k >= tSt.length) return false;
    cur = k;
    repeatDone = 0;
    playingIdx = k;
    save();
    if (adapter != null) rowsChanged();
    scrollToCur(false);
    try { mp.seekTo(tSt[k]); } catch (Exception ignored) { }
    updateBar();
    return true;
  }

  void stop() {
    releasePlayer();
    playing = false;
    updateBar();
  }

  void releasePlayer() {
    if (mp != null) {
      try { mp.release(); } catch (Exception ignored) { }
      mp = null;
    }
    mpReady = false;
  }

  void cycleSleep() {
    int[] opts = {0, 15, 30, 60};
    int i = 0;
    for (int k = 0; k < opts.length; k++) if (opts[k] == sleepMin) i = k;
    setSleep(opts[(i + 1) % opts.length]);
  }

  void setSleep(int m) {
    sleepMin = m;
    if (sleepRun != null) a.ui.removeCallbacks(sleepRun);
    sleepRun = null;
    if (sleepMin > 0) {
      sleepRun = () -> { if (destroyed) return; sleepMin = 0; if (playing) pause(); else updateBar(); Ui.toast(a, "انتهى مؤقت النوم"); };
      a.ui.postDelayed(sleepRun, sleepMin * 60000L);
    }
    updateBar();
  }

  /** One branded option row: gold radio dot (checked = current) + label, full-row tap. */
  LinearLayout optRow(String label, boolean checked, final Runnable pick) {
    LinearLayout r = new LinearLayout(a);
    r.setGravity(Gravity.CENTER_VERTICAL);
    r.setPadding(Ui.dp(4), Ui.dp(10), Ui.dp(4), Ui.dp(10));
    FrameLayout dot = new FrameLayout(a);
    android.graphics.drawable.GradientDrawable dg = new android.graphics.drawable.GradientDrawable();
    dg.setShape(android.graphics.drawable.GradientDrawable.OVAL);
    dg.setColor(checked ? Ui.withAlpha(Ui.GOLD, 0.16f) : Color.TRANSPARENT);
    dg.setStroke(Ui.dp(1.4f), checked ? Ui.GOLD : Ui.withAlpha(Ui.GOLD_LINE, 0.45f));
    dot.setBackground(dg);
    if (checked) dot.addView(Ui.icon(a, R.drawable.ic_check, 14, Ui.GOLD), new FrameLayout.LayoutParams(Ui.dp(14), Ui.dp(14), Gravity.CENTER));
    r.addView(dot, new LinearLayout.LayoutParams(Ui.dp(24), Ui.dp(24)));
    TextView t = Ui.tv(a, label, 16, checked ? Ui.goldText() : Ui.text(), checked);
    LinearLayout.LayoutParams tl = new LinearLayout.LayoutParams(0, -2, 1f);
    tl.setMarginStart(Ui.dp(12));
    r.addView(t, tl);
    r.setClickable(true);
    r.setOnClickListener(v -> pick.run());
    Ui.press(r);
    return r;
  }

  /** Branded dialog frame: emblem, title, ornament; returns the card the caller fills. */
  LinearLayout dlgFrame(android.app.Dialog[] out, int iconRes, String title) {
    LinearLayout box = Ui.dlgCard(a);
    box.setGravity(Gravity.CENTER_HORIZONTAL);
    box.addView(Ui.emblem(a, iconRes), new LinearLayout.LayoutParams(Ui.dp(64), Ui.dp(64)));
    TextView t = Ui.tv(a, title, 20, Ui.text(), true);
    t.setGravity(Gravity.CENTER);
    t.setPadding(0, Ui.dp(12), 0, Ui.dp(4));
    box.addView(t);
    box.addView(Ui.ornament(a), new LinearLayout.LayoutParams(-2, -2));
    out[0] = Ui.dlg(a, box, 300);
    return box;
  }

  /** Playback speed picker: the three speeds as a branded radio list. */
  void speedDialog() {
    final android.app.Dialog[] d = new android.app.Dialog[1];
    LinearLayout box = dlgFrame(d, R.drawable.ic_speed, "سرعة التلاوة");
    final String[] names = {"٠٫٨", "١", "١٫٢٥"};
    final float[] vals = {0.8f, 1f, 1.25f};
    for (int i = 0; i < vals.length; i++) {
      final float sv = vals[i];
      box.addView(optRow(names[i], Math.abs(speed - sv) < 0.01f, () -> {
        speed = sv;
        if (mp != null && mpReady && playing) applySpeed(mp);
        updateBar();
        d[0].dismiss();
      }));
    }
    d[0].show();
  }

  /** Sleep timer picker: off / 15 / 30 / 60 minutes as a branded radio list. */
  void sleepDialog() {
    final android.app.Dialog[] d = new android.app.Dialog[1];
    LinearLayout box = dlgFrame(d, R.drawable.ic_clock, "مؤقت النوم");
    final String[] names = {"إيقاف", "١٥ دقيقة", "٣٠ دقيقة", "٦٠ دقيقة"};
    final int[] vals = {0, 15, 30, 60};
    for (int i = 0; i < vals.length; i++) {
      final int mv = vals[i];
      box.addView(optRow(names[i], sleepMin == mv, () -> {
        setSleep(mv);
        Ui.toast(a, mv == 0 ? "مؤقت النوم: إيقاف" : "مؤقت النوم: " + Arabic.toAr(mv) + " دقيقة");
        d[0].dismiss();
      }));
    }
    d[0].show();
  }

  /** Saved bookmarks: jump to one, or remove it. */
  void bookmarksDialog() {
    final android.app.Dialog[] d = new android.app.Dialog[1];
    LinearLayout box = dlgFrame(d, R.drawable.ic_bookmark_on, "العلامات المرجعية");
    final LinearLayout rows = new LinearLayout(a);
    rows.setOrientation(LinearLayout.VERTICAL);
    final java.util.List<int[]> bms = a.store.bookmarks();
    if (bms.size() > 5) {
      android.widget.ScrollView sv = new android.widget.ScrollView(a);
      sv.addView(rows);
      box.addView(sv, new LinearLayout.LayoutParams(-1, Ui.dp(300)));
    } else {
      box.addView(rows);
    }
    if (bms.isEmpty()) {
      TextView m = Ui.ui(a, "لا توجد علامات بعد. احفظ علامة من بطاقة الآية أثناء القراءة.", 14, Ui.sub(), false);
      m.setGravity(Gravity.CENTER);
      m.setLineSpacing(0, 1.3f);
      m.setPadding(0, Ui.dp(10), 0, 0);
      rows.addView(m);
    } else {
      for (final int[] b : bms) {
        final LinearLayout r = new LinearLayout(a);
        r.setGravity(Gravity.CENTER_VERTICAL);
        r.setPadding(Ui.dp(4), Ui.dp(10), Ui.dp(4), Ui.dp(10));
        r.addView(Ui.icon(a, R.drawable.ic_bookmark_on, 20, Ui.goldText()), new LinearLayout.LayoutParams(Ui.dp(20), Ui.dp(20)));
        TextView t = Ui.tv(a, "سورة " + Surahs.NAMES[b[0] - 1] + " · الآية " + Arabic.toAr(b[1]), 15, Ui.text(), false);
        LinearLayout.LayoutParams tl = new LinearLayout.LayoutParams(0, -2, 1f);
        tl.setMarginStart(Ui.dp(12));
        r.addView(t, tl);
        FrameLayout del = Ui.roundButton(a, R.drawable.ic_close, Ui.sub(), Ui.withAlpha(Ui.PRIMARY, 0.10f), 34, 16);
        del.setContentDescription("إزالة العلامة");
        del.setOnClickListener(v -> {
          a.store.toggleBookmark(b[0], b[1]);
          rows.removeView(r);
          if (adapter != null) adapter.notifyDataSetChanged();
          if (pager != null && pager.getVisibility() == View.VISIBLE) pager.refreshCurrent();
        });
        r.addView(del, new LinearLayout.LayoutParams(Ui.dp(34), Ui.dp(34)));
        r.setClickable(true);
        r.setOnClickListener(v -> {
          d[0].dismiss();
          if (b[0] == n) {
            boolean was = playing;
            cur = b[1] - 1;
            save();
            if (was) stop();
            updateBar();
            scrollToCur(false);
            if (was) play(); else rowsChanged();
          } else {
            a.openSurah(b[0], b[1], false);
          }
        });
        Ui.press(r);
        rows.addView(r);
      }
    }
    d[0].show();
  }

  // ---------- sheets (tafsir and reciter) ----------
  final java.util.Map<String, String[]> tafsirLocal = new java.util.HashMap<>();
  final java.util.Set<String> tafsirBusy = new java.util.HashSet<>();
  LinearLayout sheet;
  View scrim;
  int sheetAyah = -1, sheetKind;
  String sheetText = "";
  /** Optional drag-up-to-stretch hook for the reciter sheet; null on the tafsir sheet. */
  interface SheetStretch { void by(float dy); void end(); }
  SheetStretch sheetStretch;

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
        if (res != null && adapter != null && a.store.showTafsir() && ed.equals(a.store.tafsirEd())) rowsChanged();
        if (sheet != null && sheetKind == 0) renderSheet();
        if (done != null) done.run();
      });
    });
  }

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
            float dy = e.getRawY() - y0;
            if (dy < 0 && sheetStretch != null) { sheetStretch.by(dy); y0 = e.getRawY(); return true; }
            sheet.setTranslationY(Math.max(0f, dy)); return true;
          case android.view.MotionEvent.ACTION_UP:
          case android.view.MotionEvent.ACTION_CANCEL:
            if (sheetStretch != null) sheetStretch.end();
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
    sheetStretch = null;
    placeZenFab();
    sh.animate().translationY(sh.getHeight()).setDuration(180).withEndAction(() -> body.removeView(sh)).start();
    sc.animate().alpha(0f).setDuration(180).withEndAction(() -> body.removeView(sc)).start();
    return true;
  }

  android.graphics.drawable.Drawable modeIcon(boolean pageMode) {
    android.graphics.drawable.Drawable d = a.getResources().getDrawable(pageMode ? R.drawable.ic_list : R.drawable.ic_book, null).mutate();
    d.setBounds(0, 0, Ui.dp(14), Ui.dp(14));
    d.setTint(Ui.ON_GOLD);
    return d;
  }

  void ensureSheet() {
    if (sheet != null) return;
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
    body.addView(sheet, body.indexOfChild(player), new FrameLayout.LayoutParams(-1, -2, Gravity.BOTTOM));
    player.setVisibility(View.GONE);
    placeZenFab();
    scrim.animate().alpha(1f).setDuration(180).start();
    sheet.setTranslationY(Ui.dp(300));
    sheet.animate().translationY(0f).setDuration(220).start();
  }

  void openSheet(int k) {
    if (ayahs == null || k < 0 || k >= ayahs.length) return;
    sheetKind = 0;
    sheetAyah = k;
    ensureSheet();
    final String ed = a.store.tafsirEd();
    if (!tafsirLocal.containsKey(ed)) loadTafsir(ed, null);
    renderSheet();
  }

  int sheetCap(int fixed) {
    return Math.max(Ui.dp(120), Math.round(body.getHeight() * 0.75f) - fixed);
  }

  void renderSheet() {
    if (sheet == null || sheetAyah < 0 || sheetKind != 0) return;
    sheetStretch = null;
    final String ed = a.store.tafsirEd();
    final String[] tf = tafsirLocal.get(ed);
    sheet.removeAllViews();
    sheet.addView(handleView());
    // header: previous / ayah number / next, and a small play button
    LinearLayout hd = new LinearLayout(a);
    hd.setGravity(Gravity.CENTER_VERTICAL);
    hd.setPadding(Ui.dp(12), 0, Ui.dp(12), 0);
    final int cur0 = sheetAyah;
    FrameLayout pv = Ui.roundButton(a, R.drawable.ic_prev, Ui.onBar(), Ui.withAlpha(Ui.WHITE, 0.14f), 44);
    FrameLayout nx = Ui.roundButton(a, R.drawable.ic_next, Ui.onBar(), Ui.withAlpha(Ui.WHITE, 0.14f), 44);
    pv.setContentDescription("الآية السابقة");
    nx.setContentDescription("الآية التالية");
    // no coupling between the ayah position and previous/next: at the first ayah the previous
    // button continues into the previous surah (its last ayah), at the last ayah the next button
    // continues into the next surah (its first ayah), wrapping around like the player buttons
    pv.setOnClickListener(v -> {
      if (cur0 > 0) openSheet(cur0 - 1);
      else { int pr = n <= 1 ? 114 : n - 1; a.openSurahSheet(pr, Surahs.AYAHS[pr - 1], Surahs.AYAHS[pr - 1] - 1); }
    });
    nx.setOnClickListener(v -> {
      if (cur0 < ayahs.length - 1) openSheet(cur0 + 1);
      else { int nxt = n >= 114 ? 1 : n + 1; a.openSurahSheet(nxt, 1, 0); }
    });
    hd.addView(pv, new LinearLayout.LayoutParams(Ui.dp(44), Ui.dp(44)));
    TextView lb = Ui.tv(a, "الآية " + Arabic.toAr(cur0 + 1), 20, Ui.GOLD, true);
    lb.setGravity(Gravity.CENTER);
    hd.addView(lb, new LinearLayout.LayoutParams(0, -2, 1f));
    hd.addView(nx, new LinearLayout.LayoutParams(Ui.dp(44), Ui.dp(44)));
    final boolean thisPlaying = playing && playingIdx == cur0;
    TextView pb2 = Ui.ui(a, thisPlaying ? "إيقاف" : "تشغيل", 13, thisPlaying ? Ui.ON_PRIMARY : Ui.onBar(), true);
    pb2.setGravity(Gravity.CENTER);
    pb2.setBackground(Ui.rect(thisPlaying ? Ui.PRIMARY : Ui.withAlpha(Ui.WHITE, 0.14f), 20, 0, 0));
    pb2.setPadding(Ui.dp(14), 0, Ui.dp(14), 0);
    pb2.setClickable(true);
    pb2.setOnClickListener(v -> {
      if (playing && playingIdx == cur0) { pause(); renderSheet(); return; }
      beginSingle(cur0);
      save();
      stop();
      play();
      renderSheet();
    });
    Ui.press(pb2);
    LinearLayout.LayoutParams pbl = new LinearLayout.LayoutParams(-2, Ui.dp(36));
    pbl.setMarginStart(Ui.dp(8));
    hd.addView(pb2, pbl);
    sheet.addView(hd, new LinearLayout.LayoutParams(-1, Ui.dp(48)));

    Ui.MaxHScroll sv = new Ui.MaxHScroll(a);
    sv.maxPx = sheetCap(Ui.dp(28 + 48 + 8 + 48 + 16) + bottomInset);
    LinearLayout col = new LinearLayout(a);
    col.setOrientation(LinearLayout.VERTICAL);
    col.setPadding(Ui.dp(20), Ui.dp(8), Ui.dp(20), Ui.dp(8));
    TextView at = Ui.tv(a, ayahs[cur0], 20, Ui.onBar(), false);
    at.setGravity(Gravity.START);
    col.addView(at);
    View line = new View(a);
    line.setBackgroundColor(Ui.GOLD_LINE);
    LinearLayout.LayoutParams ll = new LinearLayout.LayoutParams(-1, Ui.dp(1));
    ll.setMargins(0, Ui.dp(14), 0, Ui.dp(14));
    col.addView(line, ll);
    String msgText = null;
    boolean showRetry = false;
    if (tf != null) {
      String x = cur0 < tf.length ? tf[cur0].trim() : "";
      if (x.isEmpty()) msgText = "لا يتوفر تفسير لهذه الآية";
      else sheetText = x;
    } else if (tafsirBusy.contains(ed)) {
      ProgressBar sp = new ProgressBar(a);
      sp.setIndeterminateTintList(android.content.res.ColorStateList.valueOf(Ui.PRIMARY));
      LinearLayout.LayoutParams spl = new LinearLayout.LayoutParams(Ui.dp(32), Ui.dp(32));
      spl.gravity = Gravity.CENTER_HORIZONTAL;
      spl.setMargins(0, Ui.dp(16), 0, Ui.dp(4));
      col.addView(sp, spl);
      TextView lt = Ui.ui(a, "جارٍ تحميل التفسير…", 14, Ui.onBarSub(), false);
      lt.setGravity(Gravity.CENTER);
      lt.setPadding(0, 0, 0, Ui.dp(12));
      col.addView(lt);
    } else {
      msgText = "تعذّر تحميل التفسير، تحقق من اتصالك بالإنترنت";
      showRetry = true;
    }
    if (tf != null && msgText == null) {
      TextView tt = Ui.ui(a, sheetText, Ui.TAFSIR_SP[a.store.fontLevel()], Ui.onBar(), false);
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
    LinearLayout bot = new LinearLayout(a);
    bot.setGravity(Gravity.CENTER_VERTICAL);
    bot.setPadding(Ui.dp(20), Ui.dp(8), Ui.dp(20), Ui.dp(16) + bottomInset);
    final boolean hasText = tf != null && msgText == null;
    final String copyText = sheetText;
    final TextView cp = Ui.button(a, "نسخ التفسير", Ui.withAlpha(Ui.PRIMARY, 0.18f), Ui.onBar());
    cp.setTextSize(15);
    cp.setAlpha(hasText ? 1f : 0.4f);
    cp.setOnClickListener(v -> {
      if (!hasText) return;
      android.content.ClipboardManager cm = (android.content.ClipboardManager) a.getSystemService(android.content.Context.CLIPBOARD_SERVICE);
      cm.setPrimaryClip(android.content.ClipData.newPlainText("tafsir", copyText));
      Ui.toast(a, "تم نسخ التفسير");
      cp.setText("تم النسخ");
      android.graphics.drawable.Drawable ck = a.getDrawable(R.drawable.ic_check).mutate();
      ck.setTint(Ui.onBar());
      ck.setBounds(0, 0, Ui.dp(20), Ui.dp(20));
      cp.setCompoundDrawablesRelative(ck, null, null, null);
      cp.setCompoundDrawablePadding(Ui.dp(6));
      cp.postDelayed(() -> { cp.setText("نسخ التفسير"); cp.setCompoundDrawablesRelative(null, null, null, null); }, 2000);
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
  }

  /** Reciter picker as a bottom sheet with the tafsir sheet's design. */
  void pickReciter() {
    sheetKind = 1;
    ensureSheet();
    sheet.removeAllViews();
    sheet.addView(handleView());
    // header: same height as the old title row; a compact search field sits beside the title inside it
    TextView t = Ui.tv(a, "اختر القارئ", 22, Ui.onBar(), true);
    t.setPadding(Ui.dp(20), Ui.dp(4), Ui.dp(20), Ui.dp(8));
    t.measure(View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED), View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED));
    final int hh = t.getMeasuredHeight();
    t.setPadding(Ui.dp(20), Ui.dp(4), Ui.dp(10), Ui.dp(8));
    LinearLayout head = new LinearLayout(a);
    head.setGravity(Gravity.CENTER_VERTICAL);
    head.setClipChildren(true);
    head.addView(t, new LinearLayout.LayoutParams(-2, -1));
    final TextView cntTx = Ui.ui(a, "", 12, Ui.GOLD, true);
    cntTx.setMaxLines(1);
    cntTx.setPadding(0, 0, Ui.dp(10), 0);
    head.addView(cntTx, new LinearLayout.LayoutParams(-2, -2));
    final android.widget.EditText et = new android.widget.EditText(a);
    et.setHint("ابحث عن قارئ");
    et.setHintTextColor(Ui.onBarSub());
    et.setTextColor(Ui.onBar());
    et.setTextSize(14);
    et.setTypeface(t.getTypeface());
    et.setSingleLine(true);
    et.setMinHeight(0);
    et.setMinimumHeight(0);
    et.setMinWidth(0);
    et.setMinimumWidth(0);
    et.setIncludeFontPadding(false);
    et.setImeOptions(android.view.inputmethod.EditorInfo.IME_ACTION_SEARCH);
    et.setGravity(Gravity.CENTER_VERTICAL | Gravity.START);
    et.setPadding(Ui.dp(12), 0, Ui.dp(12), 0);
    et.setBackground(Ui.rect(Ui.withAlpha(Ui.WHITE, 0.10f), 14, 0, 0));
    int eh = Math.min(Ui.dp(32), Math.max(Ui.dp(24), hh - Ui.dp(12)));
    LinearLayout.LayoutParams elp = new LinearLayout.LayoutParams(0, eh, 1f);
    elp.setMarginEnd(Ui.dp(8));
    head.addView(et, elp);
    final FrameLayout exp = Ui.roundButton(a, R.drawable.ic_up, Ui.onBarSub(), Ui.withAlpha(Ui.WHITE, 0.10f), 30);
    exp.setContentDescription("تكبير القائمة");
    LinearLayout.LayoutParams xlp = new LinearLayout.LayoutParams(Ui.dp(30), Ui.dp(30));
    xlp.setMarginEnd(Ui.dp(20));
    head.addView(exp, xlp);
    sheet.addView(head, new LinearLayout.LayoutParams(-1, hh));
    // pinned legend strip: what the two timing icons mean, always visible
    LinearLayout lg = new LinearLayout(a);
    lg.setGravity(Gravity.CENTER_VERTICAL);
    lg.setPadding(Ui.dp(12), 0, Ui.dp(12), 0);
    lg.setBackground(Ui.rect(Ui.withAlpha(Ui.WHITE, 0.10f), 12, 0, 0));
    lg.addView(Ui.icon(a, R.drawable.ic_exact, 16, Ui.GOLD), new LinearLayout.LayoutParams(Ui.dp(16), Ui.dp(16)));
    TextView l1 = Ui.ui(a, "توقيت دقيق للآيات", 13, Ui.onBar(), false);
    l1.setPadding(Ui.dp(6), 0, Ui.dp(16), 0);
    lg.addView(l1);
    lg.addView(Ui.icon(a, R.drawable.ic_clock, 16, Ui.onBarSub()), new LinearLayout.LayoutParams(Ui.dp(16), Ui.dp(16)));
    TextView l2 = Ui.ui(a, "توقيت تقديري", 13, Ui.onBar(), false);
    l2.setPadding(Ui.dp(6), 0, 0, 0);
    lg.addView(l2);
    LinearLayout.LayoutParams lgp = new LinearLayout.LayoutParams(-1, Ui.dp(32));
    lgp.setMargins(Ui.dp(20), Ui.dp(2), Ui.dp(20), Ui.dp(6));
    sheet.addView(lg, lgp);
    // list: fixed to the old 5-row height, so the sheet keeps its size; the rows scroll inside it
    final Ui.MaxHScroll sv = new Ui.MaxHScroll(a);
    final int legH = Ui.dp(40);
    final int collH = Math.min(Ui.dp(5 * 54 + 16) + bottomInset - legH, sheetCap(Ui.dp(28 + 48 + 16) + legH + bottomInset));
    final int expH = Math.max(collH, Math.round(body.getHeight() * 0.92f) - Ui.dp(28) - hh - legH);
    sv.maxPx = expH;
    final LinearLayout col = new LinearLayout(a);
    col.setOrientation(LinearLayout.VERTICAL);
    col.setPadding(Ui.dp(16), 0, Ui.dp(16), Ui.dp(16) + bottomInset);
    sv.addView(col);
    final int[] listH = {collH};
    final boolean[] big = {false};
    sheet.addView(sv, new LinearLayout.LayoutParams(-1, collH));
    final Runnable syncExpIcon = () -> ((android.widget.ImageView) exp.getChildAt(0)).setImageResource(big[0] ? R.drawable.ic_down : R.drawable.ic_up);
    exp.setOnClickListener(v -> {
      big[0] = !big[0];
      syncExpIcon.run();
      animSheetListH(sv, big[0] ? expH : collH);
      listH[0] = big[0] ? expH : collH;
    });
    sheetStretch = new SheetStretch() {
      public void by(float dy) {
        listH[0] = Math.max(collH, Math.min(expH, Math.round(listH[0] - dy)));
        sv.getLayoutParams().height = listH[0];
        sv.requestLayout();
      }
      public void end() {
        if (listH[0] == collH || listH[0] == expH) return;
        big[0] = listH[0] - collH > (expH - collH) / 2;
        syncExpIcon.run();
        animSheetListH(sv, big[0] ? expH : collH);
        listH[0] = big[0] ? expH : collH;
      }
    };
    final boolean[] first = {true};
    final Runnable[] fill = new Runnable[1];
    final java.util.Set<String> open = new java.util.HashSet<>();
    final String cur0 = a.store.reciter();
    for (java.util.List<Reciters.R> g : Reciters.groups(a, "")) for (Reciters.R r : g) if (r.id.equals(cur0) && g.size() > 1) open.add(r.rname);
    fill[0] = () -> {
      col.removeAllViews();
      String q = et.getText().toString();
      boolean searching = !q.trim().isEmpty();
      cntTx.setText(Arabic.toAr(Reciters.groups(a, q).size()) + " قارئ");
      int extra = Reciters.extra(a);
      if (extra == 0) {
        TextView nt = Ui.ui(a, Reciters.status.isEmpty() ? "جارٍ تحميل بقية القرّاء من mp3quran.net…" : "تعذّر تحميل قائمة القرّاء، تحقق من الاتصال", 13, Ui.onBarSub(), false);
        nt.setPadding(Ui.dp(8), Ui.dp(6), Ui.dp(8), Ui.dp(6));
        col.addView(nt);
      }
      View selView = null;
      int shown = 0;
      for (final java.util.List<Reciters.R> g : Reciters.groups(a, q)) {
        shown++;
        final String gname = g.get(0).rname;
        boolean selIn = false;
        for (Reciters.R r : g) if (r.id.equals(a.store.reciter())) selIn = true;
        LinearLayout box = new LinearLayout(a);
        box.setOrientation(LinearLayout.VERTICAL);
        if (g.size() == 1) {
          box.addView(recRow(gname, selIn, g.get(0).exact(), selIn ? 1 : 0, 0, false, v -> pickRec(g.get(0), et)), new LinearLayout.LayoutParams(-1, Ui.dp(52)));
        } else {
          final boolean isOpen = searching || open.contains(gname);
          boolean anyExact = g.get(0).exact();
          box.addView(recRow(gname, selIn, anyExact, selIn ? 1 : (isOpen ? 3 : 2), 0, false, v -> {
            if (!open.remove(gname)) { open.clear(); open.add(gname); }
            final int y = sv.getScrollY();
            fill[0].run();
            sv.post(() -> sv.scrollTo(0, y));
          }), new LinearLayout.LayoutParams(-1, Ui.dp(52)));
          if (isOpen) for (final Reciters.R r : g) {
            boolean on = r.id.equals(a.store.reciter());
            String lbl = r.mname.isEmpty() ? "الرواية الافتراضية" : r.mname;
            box.addView(recRow(lbl, on, r.exact(), on ? 1 : 0, 22, true, v -> pickRec(r, et)), new LinearLayout.LayoutParams(-1, -2));
          }
        }
        LinearLayout.LayoutParams bp = new LinearLayout.LayoutParams(-1, -2);
        bp.topMargin = Ui.dp(2);
        col.addView(box, bp);
        if (selIn && selView == null) selView = box;
      }
      if (shown == 0 && extra > 0) {
        TextView nt = Ui.ui(a, "لا نتائج", 14, Ui.onBarSub(), false);
        nt.setGravity(Gravity.CENTER);
        nt.setPadding(0, Ui.dp(16), 0, 0);
        col.addView(nt);
      }
      if (first[0] && selView != null) {
        final View sw = selView;
        sv.post(() -> sv.scrollTo(0, Math.max(0, sw.getTop() - Ui.dp(2))));
      }
      first[0] = false;
    };
    fill[0].run();
    et.addTextChangedListener(new android.text.TextWatcher() {
      public void beforeTextChanged(CharSequence s, int st, int c, int af) { }
      public void onTextChanged(CharSequence s, int st, int b, int c) { }
      public void afterTextChanged(android.text.Editable e) { sv.scrollTo(0, 0); fill[0].run(); }
    });
    et.setOnEditorActionListener((v, id, ev) -> { hideKb(et); return true; });
    if (Reciters.stale(a)) {
      a.io.execute(() -> {
        Reciters.refresh(a);
        a.ui.post(() -> { if (!destroyed && sheetKind == 1 && col.isAttachedToWindow()) fill[0].run(); });
      });
    }
  }

  /** Animate the reciter list height between its collapsed and expanded sizes. */
  void animSheetListH(final View sv, int to) {
    android.animation.ValueAnimator va = android.animation.ValueAnimator.ofInt(sv.getLayoutParams().height, to);
    va.setDuration(200);
    va.addUpdateListener(v -> { sv.getLayoutParams().height = (Integer) v.getAnimatedValue(); sv.requestLayout(); });
    va.start();
  }

  /** One row of the reciter sheet, same look as before. ind: 0 radio, 1 check, 2 chevron down, 3 chevron up. */
  LinearLayout recRow(String label, boolean on, boolean exact, int ind, int indentDp, boolean wrap, View.OnClickListener click) {
    LinearLayout r = new LinearLayout(a);
    r.setGravity(Gravity.CENTER_VERTICAL);
    r.setPadding(Ui.dp(16 + indentDp), wrap ? Ui.dp(6) : 0, Ui.dp(14), wrap ? Ui.dp(6) : 0);
    if (wrap) r.setMinimumHeight(Ui.dp(48));
    r.setBackground(Ui.rect(on ? Ui.withAlpha(Ui.WHITE, 0.08f) : Color.TRANSPARENT, 14, on ? Ui.GOLD_LINE : 0, on ? 1 : 0));
    TextView nm = Ui.tv(a, label, wrap ? 16 : 18, Ui.onBar(), on);
    if (wrap) nm.setMaxLines(3); else nm.setMaxLines(1);
    nm.setEllipsize(android.text.TextUtils.TruncateAt.END);
    r.addView(nm, new LinearLayout.LayoutParams(0, -2, 1f));
    LinearLayout.LayoutParams bl = new LinearLayout.LayoutParams(Ui.dp(16), Ui.dp(16));
    bl.setMarginStart(Ui.dp(8));
    bl.setMarginEnd(Ui.dp(8));
    android.widget.ImageView bd = Ui.icon(a, exact ? R.drawable.ic_exact : R.drawable.ic_clock, 16, exact ? Ui.GOLD : Ui.onBarSub());
    bd.setContentDescription(exact ? "توقيت دقيق" : "توقيت تقريبي");
    r.addView(bd, bl);
    if (ind == 1) r.addView(Ui.icon(a, R.drawable.ic_check, 24, Ui.GOLD), new LinearLayout.LayoutParams(Ui.dp(24), Ui.dp(24)));
    else if (ind >= 2) r.addView(Ui.icon(a, ind == 2 ? R.drawable.ic_down : R.drawable.ic_up, 24, Ui.onBarSub()), new LinearLayout.LayoutParams(Ui.dp(24), Ui.dp(24)));
    else {
      View rd = new View(a);
      rd.setBackground(Ui.oval(Color.TRANSPARENT, Ui.onBarSub(), 2f));
      r.addView(rd, new LinearLayout.LayoutParams(Ui.dp(22), Ui.dp(22)));
    }
    r.setClickable(true);
    r.setOnClickListener(click);
    Ui.press(r);
    return r;
  }

  void pickRec(Reciters.R rc, View et) {
    a.store.setReciter(rc.id);
    renderDl();
    urls = null;
    tSt = null;
    tEn = null;
    noTiming = false;
    est = false;
    fullFailed = false;
    boolean was = playing;
    stop();
    hideKb(et);
    closeSheet();
    updateBar();
    if (was) play();
  }

  void hideKb(View v) {
    try { ((android.view.inputmethod.InputMethodManager) a.getSystemService(android.content.Context.INPUT_METHOD_SERVICE)).hideSoftInputFromWindow(v.getWindowToken(), 0); } catch (Exception ignored) { }
  }

  void destroy() {
    if (oldStatusBar != -1) a.getWindow().setStatusBarColor(oldStatusBar);
    if (oldNavBar != -1) a.getWindow().setNavigationBarColor(oldNavBar);
    if (zen) setZen(false);
    destroyed = true;
    a.ui.removeCallbacks(pollRun);
    releasePlayer();
    if (live == this) live = null;
    a.ui.postDelayed(PlaybackService::stopIfIdle, 800);
    if (sleepRun != null) a.ui.removeCallbacks(sleepRun);
    a.getWindow().clearFlags(android.view.WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
    try {
      if (netCb != null) ((android.net.ConnectivityManager) a.getSystemService(android.content.Context.CONNECTIVITY_SERVICE)).unregisterNetworkCallback((android.net.ConnectivityManager.NetworkCallback) netCb);
    } catch (Exception ignored) { }
  }
}
