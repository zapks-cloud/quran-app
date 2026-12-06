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
  TextView hdrTitle, hdrSub, fullTitle;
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
  FrameLayout backFab;
  FrameLayout comfortB, aaB, bmBtn;
  TextView speedBadge, sleepBadge, repeatBadge;
  LinearLayout segBox;
  LinearLayout snack;
  TextView snackTx, snackAct;
  Runnable snackHide, snackActRun;
  boolean zen, headerHidden;
  int fitVh; // page fit height, fixed once measured so the overlays toggle never reflows the text
  int oldSysUi = -1, lastPad, oldStatusBar = -1, oldNavBar = -1;
  ProgressBar statusSpin;
  View loader, footer, errorBox;
  boolean collapsed, singleOnly, destroyed, tickerOn, mpReady;
  Bar bar;
  FrameLayout playCircle, miniPlayCircle, prevB, nextB;
  android.widget.ImageView playIcon, miniPlayIcon;
  int lastAnim = -1, playingIdx = -1, lastPlay = -1, bottomInset, maxExpandedH = 0, highlight = -1;
  int flashS = -1, flashK = -1, flashW0 = -1, flashW1 = -1;
  boolean flashOn;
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
  String lastFoot = "";   // footer text of the settled page, so a same-page refresh does not re-fade it
  // v2.2 player extras
  int repeatMode, repeatDone, sleepMin;
  float speed = 1f;
  Runnable sleepRun, sleepTick;
  long sleepEndAt;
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
    // title column: surah name over one merged sub-line (type, ayah count, surah number)
    LinearLayout tcol = new LinearLayout(a);
    tcol.setOrientation(LinearLayout.VERTICAL);
    tcol.setGravity(Gravity.CENTER);
    hdrTitle = Ui.tv(a, "سورة " + Surahs.NAMES[n - 1], 21, Ui.onBar(), true);
    hdrTitle.setGravity(Gravity.CENTER);
    hdrTitle.setMaxLines(1);
    tcol.addView(hdrTitle);
    hdrSub = Ui.ui(a, subLine(n), 13, Ui.onBarSub(), false);
    hdrSub.setGravity(Gravity.CENTER);
    hdrSub.setMaxLines(1);
    tcol.addView(hdrSub);
    hr.addView(tcol, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
    bmBtn = Ui.roundButton(a, R.drawable.ic_bookmark, Ui.onBar(), Ui.withAlpha(Ui.WHITE, 0.14f), 40, 20);
    bmBtn.setContentDescription("العلامات المرجعية");
    bmBtn.setOnClickListener(v -> a.openBookmarks());
    LinearLayout.LayoutParams bml = new LinearLayout.LayoutParams(Ui.dp(40), Ui.dp(40));
    bml.setMarginEnd(Ui.dp(8));
    hr.addView(bmBtn, bml);
    // go-to: icon + name, opens the tabbed jump sheet
    LinearLayout jump = new LinearLayout(a);
    jump.setGravity(Gravity.CENTER);
    jump.setBackground(Ui.rect(Ui.withAlpha(Ui.WHITE, 0.14f), 18, 0, 0));
    jump.setPadding(Ui.dp(10), 0, Ui.dp(10), 0);
    jump.addView(Ui.icon(a, R.drawable.ic_goto, 14, Ui.onBar()), new LinearLayout.LayoutParams(Ui.dp(14), Ui.dp(14)));
    TextView jumpTx = Ui.ui(a, "اذهب إلى", 12, Ui.onBar(), true);
    jumpTx.setPadding(Ui.dp(5), 0, 0, 0);
    jump.addView(jumpTx);
    jump.setClickable(true);
    jump.setContentDescription("اذهب إلى آية أو صفحة أو جزء");
    jump.setOnClickListener(v -> jumpSheet());
    Ui.press(jump);
    hr.addView(jump, new LinearLayout.LayoutParams(-2, Ui.dp(34)));
    hr.addView(back, bkl);
    head.addView(hr);
    // second row: comfortable-reading and reading-settings icons + the page/ayah segmented switch
    info = new LinearLayout(a);
    info.setGravity(Gravity.CENTER);
    comfortB = Ui.roundButton(a, R.drawable.ic_eye, Ui.onBar(), Ui.withAlpha(Ui.WHITE, 0.12f), 34, 17);
    comfortB.setContentDescription("قراءة مريحة: إخفاء الترويسة والمشغّل");
    comfortB.setOnClickListener(v -> setZen(true));
    LinearLayout.LayoutParams cfl = new LinearLayout.LayoutParams(Ui.dp(34), Ui.dp(34));
    cfl.setMargins(Ui.dp(4), Ui.dp(2), Ui.dp(4), 0);
    info.addView(comfortB, cfl);
    aaB = Ui.roundButton(a, 0, Ui.onBar(), Ui.withAlpha(Ui.WHITE, 0.12f), 34, 17);
    aaB.removeAllViews();
    TextView aaTx = Ui.ui(a, "Aa", 14, Ui.onBar(), true);
    aaTx.setGravity(Gravity.CENTER);
    aaB.addView(aaTx, new FrameLayout.LayoutParams(-2, -2, Gravity.CENTER));
    aaB.setContentDescription("إعدادات القراءة");
    aaB.setOnClickListener(v -> readSheet());
    info.addView(aaB, cfl);
    segBox = new LinearLayout(a);
    segBox.setBackground(Ui.rect(Ui.withAlpha(Ui.WHITE, 0.10f), 17, 0, 0));
    segBox.setPadding(Ui.dp(2), Ui.dp(2), Ui.dp(2), Ui.dp(2));
    LinearLayout.LayoutParams sgl = new LinearLayout.LayoutParams(-2, Ui.dp(34));
    sgl.setMargins(Ui.dp(6), Ui.dp(2), Ui.dp(6), 0);
    info.addView(segBox, sgl);
    head.addView(info);
    body = new FrameLayout(a);
    body.setBackgroundColor(Ui.bg());
    root.addView(body, new LinearLayout.LayoutParams(-1, 0, 1f));
    body.addView(headBar, new FrameLayout.LayoutParams(-1, -2, Gravity.TOP));

    list = Ui.quiet(new ListView(a));
    list.setDivider(null);
    list.setSelector(new android.graphics.drawable.ColorDrawable(Color.TRANSPARENT));
    list.setClipToPadding(false);
    list.setBackgroundColor(Ui.bg());
    list.setVisibility(View.GONE);
    list.setOnScrollListener(new android.widget.AbsListView.OnScrollListener() {
      public void onScrollStateChanged(android.widget.AbsListView v, int st) {
        if (st == SCROLL_STATE_TOUCH_SCROLL) userScrollAt = System.currentTimeMillis();
        if (st != SCROLL_STATE_IDLE) dismissWordMenu();
      }
      public void onScroll(android.widget.AbsListView v, int f, int c, int t) {
        View ch = v.getChildAt(0);
        int top = ch != null ? ch.getTop() : 0;
        if (scrLastF < 0) { scrLastF = f; scrLastTop = top; return; }
        int dy = (f - scrLastF) * Ui.dp(48) + (scrLastTop - top);
        scrLastF = f;
        scrLastTop = top;
        scrollDir(dy);
      }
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
      public void onPage(int index) { updateBackFab(); updateHdrSub(); }
      public void onUserTouch() { userScrollAt = System.currentTimeMillis(); }
      public View edge(boolean forward) {
        int m = forward ? n + 1 : n - 1;
        return m < 1 || m > 114 ? null : ghostPage(m, !forward);
      }
      public void cross(boolean forward) { crossSurah(forward); }
      public void peek(int dir) { peekInfo(dir); }
    });
    pager.setBackgroundColor(pageBgColor());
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
    LinearLayout ptcol = new LinearLayout(a);
    ptcol.setOrientation(LinearLayout.VERTICAL);
    fullTitle = Ui.tv(a, "سورة " + Surahs.NAMES[n - 1], 15, Ui.onBar(), true);
    ptcol.addView(fullTitle);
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
    ptcol.addView(srow);
    top.addView(ptcol, new LinearLayout.LayoutParams(0, -2, 1f));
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

    // 2) extras with an 11sp label under each button and a value badge on the active ones
    LinearLayout rowx = new LinearLayout(a);
    rowx.setGravity(Gravity.CENTER);
    repeatB = extraIcon(R.drawable.ic_repeat, "التكرار");
    speedB = extraIcon(R.drawable.ic_speed, "السرعة");
    sleepB = extraIcon(R.drawable.ic_moon, "مؤقت النوم");
    dlB = extraIcon(R.drawable.ic_download, "تحميل السورة للاستماع بلا إنترنت");
    repeatBadge = badgeOn(repeatB);
    speedBadge = badgeOn(speedB);
    sleepBadge = badgeOn(sleepB);
    dlB.setOnClickListener(v -> toggleDownload());
    repeatB.setOnClickListener(v -> {
      repeatMode = (repeatMode + 1) % 4;
      repeatDone = 0;
      String[] rtx = {"التكرار: إيقاف", "التكرار: مرة", "التكرار: ٣ مرات", "التكرار: مستمر"};
      snack(rtx[repeatMode]);
      updateBar();
    });
    speedB.setOnClickListener(v -> speedSheet());
    sleepB.setOnClickListener(v -> sleepSheet());
    LinearLayout.LayoutParams xl = new LinearLayout.LayoutParams(-2, -2);
    xl.setMargins(Ui.dp(10), 0, Ui.dp(10), 0);
    rowx.addView(extraCol(repeatB, "تكرار"), xl);
    rowx.addView(extraCol(speedB, "السرعة"), xl);
    rowx.addView(extraCol(sleepB, "مؤقت"), xl);
    rowx.addView(extraCol(dlB, "تحميل"), xl);
    LinearLayout.LayoutParams rxl = new LinearLayout.LayoutParams(-1, -2);
    rxl.topMargin = Ui.dp(6);
    fullBox.addView(rowx, rxl);

    // 3) previous / play the whole surah / next (RTL order: previous on the right, next on the left)
    LinearLayout row = new LinearLayout(a);
    row.setGravity(Gravity.CENTER);
    prevB = Ui.roundButton(a, R.drawable.ic_prev, Ui.onBar(), soft, 42, 22);
    nextB = Ui.roundButton(a, R.drawable.ic_next, Ui.onBar(), soft, 42, 22);
    prevB.getChildAt(0).setScaleX(-1f);
    nextB.getChildAt(0).setScaleX(-1f);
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

  /** Small gold value badge pinned to the top corner of an extra button; hidden until the option is active. */
  TextView badgeOn(FrameLayout btn) {
    TextView bd = Ui.ui(a, "", 9, Ui.ON_GOLD, true);
    bd.setBackground(Ui.rect(Ui.GOLD, 8, 0, 0));
    bd.setPadding(Ui.dp(4), 0, Ui.dp(4), 0);
    bd.setMinWidth(Ui.dp(15));
    bd.setGravity(Gravity.CENTER);
    bd.setVisibility(View.GONE);
    btn.addView(bd, new FrameLayout.LayoutParams(-2, Ui.dp(15), Gravity.TOP | Gravity.START));
    return bd;
  }

  /** An extra button with its 11sp caption underneath. */
  LinearLayout extraCol(FrameLayout btn, String label) {
    LinearLayout col = new LinearLayout(a);
    col.setOrientation(LinearLayout.VERTICAL);
    col.setGravity(Gravity.CENTER_HORIZONTAL);
    col.addView(btn, new LinearLayout.LayoutParams(Ui.dp(40), Ui.dp(40)));
    TextView lb = Ui.ui(a, label, 11, Ui.onBarSub(), false);
    lb.setGravity(Gravity.CENTER);
    col.addView(lb);
    return col;
  }

  /** "×١٫٢٥" style speed value, digits per the app setting. */
  String fmtSpeed(float v) {
    return "×" + Screens.arDigits(String.format(java.util.Locale.US, "%g", v));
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
      snack("أُلغي التحميل");
      renderDl();
      return;
    }
    if (AudioDl.has(a, rc.id, n)) {
      String sz = AudioDl.fmt(AudioDl.file(a, rc.id, n).length());
      Ui.confirm(a, "حذف التحميل", "يُحذف صوت سورة " + Surahs.NAMES[n - 1] + " (" + sz + ") من الجهاز. يبقى الاستماع عبر الإنترنت متاحاً.", "حذف", () -> {
        AudioDl.delete(a, rc.id, n);
        renderDl();
        snack("حُذف التحميل");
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
    int tp = pageOn() ? 0 : fixedTop();
    if (list.getPaddingTop() != tp) { list.setPadding(0, tp, 0, 0); list.requestLayout(); }
    if (pageOn() && pager != null && pager.getVisibility() == View.VISIBLE) pager.requestLayout();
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
    hdrSub.setText(subLine(m));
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
    if (!a.store.confirmCross()) { a.openSurahSilent(fm, fay, wasPlaying); return; }
    String nm = Surahs.NAMES[m - 1];
    String msg = wasPlaying
        ? "ستنتقل إلى سورة " + nm + ".\nسيتوقف الصوت الحالي، وتبدأ تلاوة السورة التالية."
        : "ستنتقل إلى سورة " + nm + ".";
    Ui.confirm(a, R.drawable.ic_book, "الانتقال إلى سورة جديدة", msg, "انتقال", "إلغاء",
        () -> a.openSurahSilent(fm, fay, wasPlaying),
        () -> { if (pager != null) pager.snapBack(); });
  }

  /** Small non-blocking banner shown for two seconds after swiping into a new surah, with a light tick. */
  void showEnterBanner() {
    if (destroyed || body == null) return;
    TextView b = Ui.ui(a, "بداية سورة " + Surahs.NAMES[n - 1], 13, Ui.onBar(), true);
    b.setBackground(Ui.rect(Ui.withAlpha(Ui.EMERALD, 0.92f), 18, Ui.withAlpha(Ui.GOLD_LINE, 0.5f), 1f));
    b.setPadding(Ui.dp(16), 0, Ui.dp(16), 0);
    FrameLayout.LayoutParams bl = new FrameLayout.LayoutParams(-2, Ui.dp(36), Gravity.TOP | Gravity.CENTER_HORIZONTAL);
    bl.topMargin = fixedTop() + Ui.dp(6);
    b.setElevation(Ui.dp(10));
    body.addView(b, bl);
    try { root.performHapticFeedback(android.view.HapticFeedbackConstants.CLOCK_TICK); } catch (Exception ignored) { }
    b.setAlpha(0f);
    b.animate().alpha(1f).setDuration(160).start();
    a.ui.postDelayed(() -> b.animate().alpha(0f).setDuration(300).withEndAction(() -> body.removeView(b)).start(), 2000);
  }

  void updateBackFab() {
    if (backFab == null || pager == null) return;
    boolean show = pageOn() && pager.getVisibility() == View.VISIBLE && pager.page() != curPageIndex();
    backFab.setVisibility(show ? View.VISIBLE : View.GONE);
    paintBm();
  }

  /** Bookmark header button: filled gold when the current ayah (list) or any ayah on the visible page (page mode) is bookmarked. */
  void paintBm() {
    if (bmBtn == null) return;
    boolean on = false;
    if (ayahs != null) {
      if (pageOn() && pager != null && Mushaf.starts != null) {
        int pg = Mushaf.firstPage(n) + pager.page();
        int g0 = Mushaf.globalAyah(n, 1);
        int next = pg < 604 ? Mushaf.starts[pg] : 6237;
        int g1 = Mushaf.globalAyah(n, Surahs.AYAHS[n - 1]);
        int lo = Math.max(g0, Mushaf.starts[pg - 1]), hi = Math.min(g1, next - 1);
        for (int[] b : a.store.bookmarks()) {
          if (b[0] == n) {
            int g = Mushaf.globalAyah(b[0], b[1]);
            if (g >= lo && g <= hi) { on = true; break; }
          }
        }
      } else {
        on = a.store.isBookmarked(n, cur + 1);
      }
    }
    bmBtn.removeAllViews();
    bmBtn.addView(Ui.icon(a, on ? R.drawable.ic_bookmark_on : R.drawable.ic_bookmark, 20, on ? Ui.GOLD : Ui.onBar()),
      new FrameLayout.LayoutParams(Ui.dp(20), Ui.dp(20), Gravity.CENTER));
  }

  /** Shows the pager in page mode, the ayah list otherwise. In page mode the header floats
   *  over the page (which fills the whole screen); in list mode it sits back in the column. */
  void applyMode() {
    if (pager == null || list == null) return;
    if (pageOn()) {
      pager.setPadding(0, 0, 0, 0);
      list.setVisibility(View.GONE);
      pager.setVisibility(View.VISIBLE);
      pager.setPage(curPageIndex(), false);
    } else {
      pager.setVisibility(View.GONE);
      list.setVisibility(View.VISIBLE);
    }
    if (headBar != null) headBar.bringToFront();
    updateListPad();
    updateHdrSub();
    updateBackFab();
  }

  /** Header sub-line: in page mode it carries the live page and juz (tapping it opens go-to on the page tab,
   *  so the info stays reachable while the player covers the footer); in ayah mode it adds the current juz. */
  void updateHdrSub() {
    if (hdrSub == null || ayahs == null || Mushaf.starts == null) return;
    if (pageOn() && pager != null && pager.getVisibility() == View.VISIBLE) {
      int pg = Mushaf.firstPage(n) + pager.page();
      int jz = Mushaf.juzOf(n, Math.max(1, Mushaf.firstOnPage(n, pg)));
      hdrSub.setText((Surahs.MAKKI[n - 1] ? "مكية" : "مدنية") + " · " + Arabic.ayahCount(Surahs.AYAHS[n - 1])
          + " · الصفحة " + Arabic.toAr(pg) + " · الجزء " + Arabic.toAr(jz));
      hdrSub.setOnClickListener(v -> jumpSheet(1));
      hdrSub.setClickable(true);
    } else {
      hdrSub.setText(subLine(n) + " · الجزء " + Arabic.toAr(Mushaf.juzOf(n, cur + 1)));
      hdrSub.setOnClickListener(null);
      hdrSub.setClickable(false);
    }
  }

  /** One merged sub-line under the surah name: type, ayah count and surah number. */
  String subLine(int m) {
    return (Surahs.MAKKI[m - 1] ? "مكية" : "مدنية") + " · " + Arabic.ayahCount(Surahs.AYAHS[m - 1]) + " · رقم " + Arabic.toAr(m);
  }

  /** Page color scheme for the page-mode background preference: 0 cream, 1 white, 2 dark. */
  int pageBgColor() { int t = a.store.pageBg(); return t == 1 ? 0xFFFFFFFF : t == 2 ? 0xFF17120E : 0xFFF6EDDA; }
  int pageTextColor() { return a.store.pageBg() == 2 ? 0xFFEDE3D0 : 0xFF2B2118; }
  int pageGold() { return a.store.pageBg() == 2 ? 0xFFD4AF37 : 0xFF8A6D1F; }

  /** The two-option page/ayah segmented switch in the header: active is gold with dark text. */
  void paintSeg() {
    if (segBox == null) return;
    segBox.removeAllViews();
    final String[] opts = {"الصفحة", "الآيات"};
    final boolean on = pageOn();
    for (int i = 0; i < 2; i++) {
      final int k = i;
      boolean sel = (k == 0) == on;
      TextView c = Ui.ui(a, opts[i], 12, sel ? Ui.ON_GOLD : Ui.onBarSub(), sel);
      c.setGravity(Gravity.CENTER);
      c.setSingleLine(true);
      if (sel) c.setBackground(Ui.rect(Ui.GOLD, 15, 0, 0));
      c.setClickable(true);
      c.setContentDescription(opts[i]);
      c.setOnClickListener(v -> {
        boolean want = k == 0;
        if (want == a.store.pageMode()) return;
        a.store.setPageMode(want);
        paintSeg();
        if (adapter != null) adapter.notifyDataSetChanged();
        applyMode();
        (pageOn() && pager != null ? pager : list).post(() -> scrollToCur(false));
      });
      Ui.press(c);
      segBox.addView(c, new LinearLayout.LayoutParams(Ui.dp(58), Ui.dp(30)));
    }
  }

  /** Full-screen reading: a tap on the page hides (or brings back) the header, player and system bars. */
  void setZen(boolean z) {
    if (zen == z) return;
    zen = z;
    headerHidden = false;
    headBar.animate().cancel();
    headBar.setTranslationY(0f);
    headBar.setAlpha(1f);
    headBar.setVisibility(z ? View.GONE : View.VISIBLE);
    player.setVisibility(z ? View.GONE : View.VISIBLE);
    View d = a.getWindow().getDecorView();
    if (z) {
      oldSysUi = d.getSystemUiVisibility();
      d.setSystemUiVisibility(oldSysUi | View.SYSTEM_UI_FLAG_FULLSCREEN | View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY);
    } else if (oldSysUi >= 0) {
      d.setSystemUiVisibility(oldSysUi);
    }
    if (pager != null && pageOn()) {
      pager.requestLayout();
      if (pager.getVisibility() == View.VISIBLE && !pager.busy()) pager.refreshCurrent();
    }
    updateListPad();
    updateBackFab();
  }

  /** Chrome-style header: slides away when the reader scrolls down, returns on scroll up or a tap. */
  void hideHeader() {
    if (headerHidden || zen || sheet != null || headBar == null) return;
    headerHidden = true;
    headBar.animate().cancel();
    headBar.animate().translationY(-headBar.getHeight()).alpha(0f).setDuration(180)
      .withEndAction(() -> { if (headerHidden && !zen && headBar != null) headBar.setVisibility(View.GONE); }).start();
  }

  void showHeader() {
    if (!headerHidden || headBar == null) return;
    headerHidden = false;
    if (zen) return;
    headBar.animate().cancel();
    headBar.setVisibility(View.VISIBLE);
    headBar.animate().translationY(0f).alpha(1f).setDuration(180).start();
  }

  int scrAcc, scrLastF = -1, scrLastTop;

  /** Accumulates scroll deltas; past a threshold in one direction the header hides or returns. */
  void scrollDir(int dy) {
    if (zen || sheet != null || ayahs == null) { scrAcc = 0; return; }
    if (dy > 0 != scrAcc > 0) scrAcc = 0;
    scrAcc += dy;
    if (scrAcc > Ui.dp(56)) { hideHeader(); scrAcc = 0; }
    else if (scrAcc < -Ui.dp(40)) { showHeader(); scrAcc = 0; }
  }

  /** Notifies both the list adapter and the pager that the rows/pages changed (highlight moved, text updated). */
  void rowsChanged() {
    if (adapter != null) adapter.notifyDataSetChanged();
    if (pager != null && pager.getVisibility() == View.VISIBLE) pager.refreshCurrent();
    updateBackFab();
    updateHdrSub();
    ensureCurVisible();
  }

  void setCollapsed(boolean c) {
    collapsed = c;
    a.store.setPlayerCollapsed(c);
    fullBox.setVisibility(c ? View.GONE : View.VISIBLE);
    miniRow.setVisibility(c ? View.VISIBLE : View.GONE);
    updateBar();
    player.post(() -> { updateListPad(); ensureCurVisible(); });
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
    if (speedBadge != null) {
      boolean sp = Math.abs(speed - 1f) > 0.01f;
      speedBadge.setVisibility(sp ? View.VISIBLE : View.GONE);
      if (sp) speedBadge.setText(fmtSpeed(speed));
    }
    if (repeatBadge != null) {
      repeatBadge.setVisibility(repeatMode != 0 ? View.VISIBLE : View.GONE);
      if (repeatMode == 1) repeatBadge.setText("×١");
      else if (repeatMode == 2) repeatBadge.setText("×٣");
      else if (repeatMode == 3) repeatBadge.setText("∞");
    }
    if (sleepBadge != null) {
      sleepBadge.setVisibility(sleepMin != 0 ? View.VISIBLE : View.GONE);
      if (sleepMin > 0) sleepBadge.setText(Arabic.toAr((int) Math.max(1, Math.round((sleepEndAt - System.currentTimeMillis()) / 60000.0))) + " د");
      else if (sleepMin == -1) sleepBadge.setText("نهاية");
    }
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
    if (ayahs != null) {
      status.setText("الآية " + Arabic.toAr(bc + 1) + " من " + Arabic.toAr(ayahs.length) + (est && full ? " · تقريبي" : ""));
      miniStatus.setText("سورة " + Surahs.NAMES[n - 1] + " · الآية " + Arabic.toAr(bc + 1));
    }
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
    bk.setOnClickListener(v -> toggleBm(kk + 1));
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
    final String ayTxt = ayahs[k];
    final android.text.Spannable fl = Ui.fixedLine(ayTxt, Math.round(fsp * 2.0f * a.getResources().getDisplayMetrics().scaledDensity));
    if (a.store.tajweedOn() || a.store.showMyHl()) {
      SpannableStringBuilder sb2 = new SpannableStringBuilder(fl);
      applyWordSpans(sb2, n, ayTxt, k, 0, ayTxt.length(), Ui.dark, false);
      v.setText(sb2, TextView.BufferType.SPANNABLE);
    } else {
      v.setText(fl, TextView.BufferType.SPANNABLE);
    }
    v.setPadding(0, Ui.dp(8), 0, 0);
    c.addView(v);
    // word highlight gestures on the ayah text: long-press selects a word, the drag extends to
    // adjacent words, a tap on a highlighted word reopens the menu; everything else reaches the card
    final int wk = k;
    final android.os.Handler wh = new android.os.Handler(android.os.Looper.getMainLooper());
    final Runnable[] wrun = new Runnable[1];
    final boolean[] wlp = {false};
    final int[] wsel = {-1, -1};
    final float[] wd = new float[2];
    final java.util.List<android.text.style.BackgroundColorSpan> wprev = new java.util.ArrayList<>();
    final Runnable clearWPrev = () -> {
      if (v.getText() instanceof android.text.Spannable) for (android.text.style.BackgroundColorSpan s2 : wprev) ((android.text.Spannable) v.getText()).removeSpan(s2);
      wprev.clear();
    };
    final Runnable paintWSel = () -> {
      clearWPrev.run();
      int[][] ws = Words.of(ayTxt);
      if (ws.length == 0 || wsel[0] < 0 || !(v.getText() instanceof android.text.Spannable)) return;
      int a0 = Math.max(0, Math.min(Math.min(wsel[0], wsel[1]), ws.length - 1));
      int a1 = Math.max(0, Math.min(Math.max(wsel[0], wsel[1]), ws.length - 1));
      android.text.style.BackgroundColorSpan s2 = new android.text.style.BackgroundColorSpan(0x59B0BEC5);
      ((android.text.Spannable) v.getText()).setSpan(s2, ws[a0][0], ws[a1][1], Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
      wprev.add(s2);
    };
    v.setOnTouchListener((vv, e) -> {
      switch (e.getActionMasked()) {
        case android.view.MotionEvent.ACTION_DOWN:
          wlp[0] = false;
          wsel[0] = -1;
          wd[0] = e.getX();
          wd[1] = e.getY();
          wrun[0] = () -> {
            wlp[0] = true;
            c.cancelLongPress();
            int off = v.getOffsetForPosition(wd[0], wd[1]);
            int[][] ws = Words.of(ayTxt);
            int w = ws.length == 0 ? -1 : Words.at(ws, Math.max(0, Math.min(off, ayTxt.length() - 1)));
            if (w >= 0) {
              wsel[0] = w;
              wsel[1] = w;
              paintWSel.run();
            } else wlp[0] = false;
          };
          wh.postDelayed(wrun[0], 450);
          return false;
        case android.view.MotionEvent.ACTION_MOVE:
          if (wlp[0]) {
            int off = v.getOffsetForPosition(e.getX(), e.getY());
            int[][] ws = Words.of(ayTxt);
            int w = ws.length == 0 ? -1 : Words.at(ws, Math.max(0, Math.min(off, ayTxt.length() - 1)));
            if (w >= 0 && w != wsel[1]) {
              wsel[1] = w;
              paintWSel.run();
            }
            return true;
          }
          if (wrun[0] != null && (Math.abs(e.getX() - wd[0]) > Ui.dp(10) || Math.abs(e.getY() - wd[1]) > Ui.dp(10))) {
            wh.removeCallbacks(wrun[0]);
            wrun[0] = null;
          }
          return false;
        case android.view.MotionEvent.ACTION_UP:
          if (wrun[0] != null) { wh.removeCallbacks(wrun[0]); wrun[0] = null; }
          if (wlp[0]) {
            wlp[0] = false;
            int a0 = Math.min(wsel[0], wsel[1]), a1 = Math.max(wsel[0], wsel[1]);
            wsel[0] = -1;
            showWordMenu(e.getRawX(), e.getRawY(), wk, a0, a1, clearWPrev);
            return true;
          }
          {
            int off = v.getOffsetForPosition(e.getX(), e.getY());
            int[][] ws = Words.of(ayTxt);
            int w = ws.length == 0 ? -1 : Words.at(ws, Math.max(0, Math.min(off, ayTxt.length() - 1)));
            if (w >= 0) {
              Highlights.H h = Highlights.at(a.store, n, wk + 1, w);
              if (h != null) {
                showWordMenu(e.getRawX(), e.getRawY(), wk, h.w0, h.w1, null);
                return true;
              }
            }
          }
          return false;
        case android.view.MotionEvent.ACTION_CANCEL:
          if (wrun[0] != null) { wh.removeCallbacks(wrun[0]); wrun[0] = null; }
          if (wlp[0]) {
            wlp[0] = false;
            clearWPrev.run();
            return true;
          }
          return false;
      }
      return false;
    });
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
    c.setOnClickListener(x -> { if (headerHidden) { showHeader(); return; } cur = kk; save(); updateBar(); });
    c.setOnLongClickListener(x -> { menuSheet(kk); return true; });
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
    interface ScrollCb { void onDy(int dy); }
    interface OverFn { int over(); }
    Fit fit;
    ScrollCb cb;
    OverFn overFn;
    PageScroll(android.content.Context c) { super(c); setFillViewport(true); }
    /** Scroll range past the page itself (the elastic overscroll that reveals covered lines). */
    int overMax() { return overFn != null ? overFn.over() : 0; }
    /** Where the page rests: the end of its natural (non-overscroll) range. */
    int restY() {
      View ch = getChildAt(0);
      if (ch == null) return 0;
      return Math.max(0, ch.getMeasuredHeight() - overMax() - (getHeight() - getPaddingTop() - getPaddingBottom()));
    }
    @Override protected void onScrollChanged(int l, int t, int ol, int ot) {
      super.onScrollChanged(l, t, ol, ot);
      if (cb != null) cb.onDy(t - ot);
    }
    @Override public boolean onTouchEvent(android.view.MotionEvent e) {
      if ((e.getAction() == android.view.MotionEvent.ACTION_UP || e.getAction() == android.view.MotionEvent.ACTION_CANCEL)
          && getScrollY() > restY()) {
        // elastic overscroll: the page springs back to its place when the finger lifts
        post(() -> smoothScrollTo(0, restY()));
      }
      return super.onTouchEvent(e);
    }
    @Override protected void onMeasure(int ws, int hs) {
      int vh = MeasureSpec.getMode(hs) == MeasureSpec.EXACTLY ? MeasureSpec.getSize(hs) : 0;
      int vw = MeasureSpec.getSize(ws);
      if (vh > 0 && fit != null) fit.fit(vh, vw);
      super.onMeasure(ws, hs);
      View ch = getChildAt(0);
      if (vh > 0 && ch != null) {
        int cw = MeasureSpec.makeMeasureSpec(vw - getPaddingLeft() - getPaddingRight(), MeasureSpec.EXACTLY);
        ch.measure(cw, MeasureSpec.makeMeasureSpec(0, MeasureSpec.UNSPECIFIED));
        int want = vh + overMax();
        if (ch.getMeasuredHeight() < want)
          ch.measure(cw, MeasureSpec.makeMeasureSpec(want, MeasureSpec.EXACTLY));
      }
    }
  }

  private interface ScaleFn { void apply(float sc); }

  /** Marks the highlighted ayah range; PageText draws it as a soft rounded gold block. */
  static final class RoundHl {
    final int alpha;
    RoundHl(int a2) { alpha = a2; }
  }

  /** Marks a user-highlighted word range; PageText draws it as a soft rounded block (35% alpha). */
  static final class WordHl {
    final int color;
    WordHl(int c2) { color = c2; }
  }

  /** Mushaf page text drawn from a StaticLayout we control exactly: lines can never
      run past the text width, and taps map straight to ayah spans. */
  static final class PageText extends View {
    private final android.text.TextPaint tp;
    private final Paint hlPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private CharSequence text = "";
    private Layout lay;
    private int wantW;
    private float add = 0f, mult = 1.15f;
    private int hlSt = -1, hlEn = -1;
    private long hlT0;
    interface TapCb { void onTap(); }
    TapCb tapCb;
    /** Word-level gestures: tap a highlighted word, long-press to start a word selection, drag to extend. */
    interface WordCb {
      boolean onTapWord(int off, float rawX, float rawY);
      void onSelStart(int off);
      void onSelMove(int off);
      void onSelEnd(float rawX, float rawY);
    }
    WordCb wordCb;
    java.util.List<int[]> selPreview;
    private final android.os.Handler lh = new android.os.Handler(android.os.Looper.getMainLooper());
    private Runnable lpRun;
    private float dwX, dwY;
    private boolean lpOn;
    void setSelPreview(java.util.List<int[]> ranges) { selPreview = ranges; invalidate(); }
    PageText(android.content.Context c, int color) {
      super(c);
      tp = new android.text.TextPaint(Paint.ANTI_ALIAS_FLAG);
      tp.setColor(color);
      tp.setTypeface(Ui.amiri);
      tp.linkColor = color;
    }
    void setWidth(int w) { if (w != wantW && w > 0) { wantW = w; rebuild(); } }
    void setContent(CharSequence t) {
      text = t;
      int ns = -1, ne = -1;
      if (t instanceof Spanned) {
        RoundHl[] hs = ((Spanned) t).getSpans(0, t.length(), RoundHl.class);
        if (hs.length > 0) { ns = ((Spanned) t).getSpanStart(hs[0]); ne = ((Spanned) t).getSpanEnd(hs[0]); }
      }
      if (ns != hlSt || ne != hlEn) {
        hlSt = ns;
        hlEn = ne;
        if (ns >= 0) hlT0 = System.currentTimeMillis();
      }
      rebuild();
    }
    void setTextSizePx(float px) { tp.setTextSize(px); rebuild(); }
    void setSpacing(float a, float m) { add = a; mult = m; rebuild(); }
    void setSpacingAdd(float a2) { add = a2; rebuild(); }
    int lineCount() { return lay != null ? lay.getLineCount() : 0; }
    /** Top and bottom of the highlighted ayah in this view's coordinates, or null when nothing is highlighted. */
    int[] hlY() {
      if (lay == null || hlSt < 0) return null;
      int l0 = lay.getLineForOffset(hlSt);
      int l1 = lay.getLineForOffset(Math.max(hlSt, hlEn - 1));
      return new int[] {lay.getLineTop(l0), lay.getLineBottom(l1)};
    }
    float lineH() { return lay != null && lay.getLineCount() > 0 ? lay.getLineBottom(0) - lay.getLineTop(0) : 0; }
    float maxLineW() { float m = 0; if (lay != null) for (int i = 0; i < lay.getLineCount(); i++) m = Math.max(m, lay.getLineWidth(i)); return m; }
    private void rebuild() {
      if (wantW <= 0 || text.length() == 0) return;
      android.text.StaticLayout.Builder b = android.text.StaticLayout.Builder.obtain(text, 0, text.length(), tp, wantW)
        .setAlignment(Layout.Alignment.ALIGN_NORMAL)
        .setLineSpacing(add, mult)
        .setIncludePad(false);
      lay = b.build();
    }
    @Override protected void onMeasure(int ws, int hs) {
      if (lay != null) setMeasuredDimension(wantW, lay.getHeight()); else super.onMeasure(ws, hs);
    }
    @Override protected void onDraw(Canvas canvas) {
      if (lay == null) return;
      // rounded-rect highlight under the current ayah, fading in over ~200ms when it moves
      if (hlSt >= 0 && text instanceof Spanned) {
        RoundHl[] hs = ((Spanned) text).getSpans(0, text.length(), RoundHl.class);
        if (hs.length > 0) {
          int st = ((Spanned) text).getSpanStart(hs[0]);
          int en = ((Spanned) text).getSpanEnd(hs[0]);
          if (st >= 0 && en > st) {
            float prog = Math.min(1f, (System.currentTimeMillis() - hlT0) / 200f);
            hlPaint.setColor(((int) (hs[0].alpha * prog) << 24) | 0xE9C349);
            int l0 = lay.getLineForOffset(st);
            int l1 = lay.getLineForOffset(Math.max(st, en - 1));
            boolean enWrapped = lay.getLineForOffset(Math.min(en, text.length() - 1)) > l1;
            float pad = Ui.dp(3), rad = Ui.dp(6);
            for (int ln = l0; ln <= l1 && ln < lay.getLineCount(); ln++) {
              // direction-aware edges: for an RTL line the reading run starts at getLineRight and ends at getLineLeft
              boolean rtl = lay.getParagraphDirection(ln) == Layout.DIR_RIGHT_TO_LEFT;
              float ls = ln == l0 ? lay.getPrimaryHorizontal(st) : (rtl ? lay.getLineRight(ln) : lay.getLineLeft(ln));
              float re;
              if (ln == l1 && !enWrapped) re = lay.getPrimaryHorizontal(en);
              else re = rtl ? lay.getLineLeft(ln) : lay.getLineRight(ln);
              canvas.drawRoundRect(Math.min(ls, re) - pad, lay.getLineTop(ln) + Ui.dp(2), Math.max(ls, re) + pad, lay.getLineBottom(ln) - Ui.dp(1), rad, rad, hlPaint);
            }
            if (prog < 1f) postInvalidateOnAnimation();
          }
        }
      }
      // user word highlights (35% alpha) and the in-progress drag selection, under the text
      if (text instanceof Spanned) {
        WordHl[] whs = ((Spanned) text).getSpans(0, text.length(), WordHl.class);
        for (WordHl wh : whs) {
          int st = ((Spanned) text).getSpanStart(wh);
          int en = ((Spanned) text).getSpanEnd(wh);
          if (st >= 0 && en > st) drawWordRect(canvas, st, en, wh.color);
        }
      }
      if (selPreview != null) for (int[] r2 : selPreview) drawWordRect(canvas, r2[0], r2[1], 0x59B0BEC5);
      lay.draw(canvas);
    }
    /** One rounded rect per line over [st,en) - the same geometry as the gold ayah block. */
    private void drawWordRect(Canvas canvas, int st, int en, int color) {
      int l0 = lay.getLineForOffset(st);
      int l1 = lay.getLineForOffset(Math.max(st, en - 1));
      float pad = Ui.dp(1), rad = Ui.dp(5);
      hlPaint.setColor(color);
      for (int ln = l0; ln <= l1 && ln < lay.getLineCount(); ln++) {
        boolean rtl = lay.getParagraphDirection(ln) == Layout.DIR_RIGHT_TO_LEFT;
        float ls = ln == l0 ? lay.getPrimaryHorizontal(st) : (rtl ? lay.getLineRight(ln) : lay.getLineLeft(ln));
        float re;
        if (ln == l1) re = lay.getPrimaryHorizontal(Math.min(en, text.length()));
        else re = rtl ? lay.getLineLeft(ln) : lay.getLineRight(ln);
        canvas.drawRoundRect(Math.min(ls, re) - pad, lay.getLineTop(ln) + Ui.dp(2), Math.max(ls, re) + pad, lay.getLineBottom(ln) - Ui.dp(1), rad, rad, hlPaint);
      }
    }
    @Override public boolean onTouchEvent(android.view.MotionEvent e) {
      final int act = e.getActionMasked();
      if (act == android.view.MotionEvent.ACTION_DOWN) {
        dwX = e.getX();
        dwY = e.getY();
        lpOn = false;
        if (wordCb != null && lay != null) {
          final float fx = e.getX(), fy = e.getY();
          lpRun = () -> {
            lpOn = true;
            int line = lay.getLineForVertical((int) fy);
            int off = lay.getOffsetForHorizontal(line, fx);
            android.view.ViewParent pr = getParent();
            if (pr != null) pr.requestDisallowInterceptTouchEvent(true);
            wordCb.onSelStart(off);
          };
          lh.postDelayed(lpRun, 450);
        }
        return true;
      }
      if (act == android.view.MotionEvent.ACTION_MOVE) {
        if (lpOn) {
          int line = lay.getLineForVertical((int) e.getY());
          int off = lay.getOffsetForHorizontal(line, e.getX());
          wordCb.onSelMove(off);
          return true;
        }
        if (lpRun != null && (Math.abs(e.getX() - dwX) > Ui.dp(10) || Math.abs(e.getY() - dwY) > Ui.dp(10))) {
          lh.removeCallbacks(lpRun);
          lpRun = null;
        }
        return super.onTouchEvent(e);
      }
      if (act == android.view.MotionEvent.ACTION_UP) {
        if (lpRun != null) { lh.removeCallbacks(lpRun); lpRun = null; }
        if (lpOn) {
          lpOn = false;
          wordCb.onSelEnd(e.getRawX(), e.getRawY());
          return true;
        }
        if (lay != null) {
          int line = lay.getLineForVertical((int) e.getY());
          int off = lay.getOffsetForHorizontal(line, e.getX());
          if (wordCb != null && wordCb.onTapWord(off, e.getRawX(), e.getRawY())) return true;
          if (text instanceof Spanned) {
            ClickableSpan[] sp = ((Spanned) text).getSpans(off, off, ClickableSpan.class);
            if (sp.length == 0 && off > 0) sp = ((Spanned) text).getSpans(off - 1, off, ClickableSpan.class);
            if (sp.length > 0) { sp[0].onClick(this); return true; }
          }
        }
        performClick();
        return true;
      }
      if (act == android.view.MotionEvent.ACTION_CANCEL) {
        if (lpRun != null) { lh.removeCallbacks(lpRun); lpRun = null; }
        if (lpOn) { lpOn = false; wordCb.onSelEnd(e.getRawX(), e.getRawY()); }
        return super.onTouchEvent(e);
      }
      return super.onTouchEvent(e);
    }
    @Override public boolean performClick() {
      super.performClick();
      if (tapCb != null) tapCb.onTap();
      return true;
    }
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
    final int PAGE_BG = pageBgColor(), PAGE_TX = pageTextColor(), PAGE_GOLD = pageGold();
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
    final java.util.List<int[]> ayRange = new java.util.ArrayList<>(); // {charStart, charEnd, ayahIndex}
    for (int k = k0; k <= k1; k++) {
      final int kk = k;
      int st = ssb.length();
      ssb.append(ayahs[k]);
      int en = ssb.length();
      if (live) ssb.setSpan(new ClickableSpan() {
        @Override public void onClick(View v) {
          if (cur == kk) { menuSheet(kk); return; }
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
        ssb.setSpan(new RoundHl(a.store.pageBg() == 2 ? 0x38 : 0x47), st, en, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
      }
      ayRange.add(new int[] {st, en, kk});
      applyWordSpans(ssb, n, ayahs[k], k, st, en, a.store.pageBg() == 2, true);
      int ms = ssb.length();
      // the marker sits on a real (non-space) character: a space at a line end is trimmed by the layout and its marker never drew
      ssb.append("\u06DD ");
      ssb.setSpan(new MarkerSpan(Arabic.toAr(k + 1), PAGE_GOLD), ms, ms + 1, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
      // tapping the ayah marker opens the action sheet
      if (live) ssb.setSpan(new ClickableSpan() {
        @Override public void onClick(View v2) { menuSheet(kk); }
        @Override public void updateDrawState(android.text.TextPaint ds) { }
      }, ms, ms + 1, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
    }
    final float fsp = Ui.FONT_SP[a.store.fontLevel()];
    final float basePx = android.util.TypedValue.applyDimension(android.util.TypedValue.COMPLEX_UNIT_SP, fsp, a.getResources().getDisplayMetrics());
    final PageText v = new PageText(a, PAGE_TX);
    v.setContent(ssb);
    v.tapCb = live ? () -> { if (zen) setZen(false); else if (headerHidden) showHeader(); } : null;
    if (live) v.wordCb = new PageText.WordCb() {
      final int[] sel = {-1, 0, 0}; // {ayahIndex, wordFrom, wordTo}
      private int[] wordAt(int off) {
        for (int[] r2 : ayRange) {
          if (off >= r2[0] && off < r2[1]) {
            int[][] ws = Words.of(ayahs[r2[2]]);
            int w = Words.at(ws, off - r2[0]);
            return w >= 0 ? new int[] {r2[2], w} : null;
          }
        }
        return null;
      }
      private void paintSel() {
        if (sel[0] < 0) { v.setSelPreview(null); return; }
        int[][] ws = Words.of(ayahs[sel[0]]);
        if (ws.length == 0) { v.setSelPreview(null); return; }
        int w0 = Math.max(0, Math.min(Math.min(sel[1], sel[2]), ws.length - 1));
        int w1 = Math.max(0, Math.min(Math.max(sel[1], sel[2]), ws.length - 1));
        for (int[] ar : ayRange) {
          if (ar[2] == sel[0]) {
            java.util.List<int[]> r2 = new java.util.ArrayList<>();
            r2.add(new int[] {ar[0] + ws[w0][0], ar[0] + ws[w1][1]});
            v.setSelPreview(r2);
            return;
          }
        }
      }
      public void onSelStart(int off) {
        int[] x = wordAt(off);
        if (x == null) return;
        sel[0] = x[0];
        sel[1] = x[1];
        sel[2] = x[1];
        paintSel();
      }
      public void onSelMove(int off) {
        if (sel[0] < 0) return;
        int[] x = wordAt(off);
        if (x == null || x[0] != sel[0]) return; // the selection stays inside the ayah it started in
        sel[2] = x[1];
        paintSel();
      }
      public void onSelEnd(float rawX, float rawY) {
        if (sel[0] < 0) return;
        final int w0 = Math.min(sel[1], sel[2]), w1 = Math.max(sel[1], sel[2]);
        final int kk2 = sel[0];
        sel[0] = -1;
        showWordMenu(rawX, rawY, kk2, w0, w1, () -> v.setSelPreview(null));
      }
      public boolean onTapWord(int off, float rawX, float rawY) {
        // a short tap on a colored letter shows its rule bubble; anything else keeps prior behavior
        if (a.store.tajweedOn()) {
          int[][][] tg = Tajweed.surah(a, n);
          if (tg != null) {
            for (int[] r2 : ayRange) {
              if (off >= r2[0] && off < r2[1]) {
                int k = r2[2], rel = off - r2[0];
                if (k < tg.length && tg[k] != null) {
                  for (int[] sp : tg[k]) {
                    if (rel >= sp[0] && rel < sp[0] + sp[1]) { ruleBubble(rawX, rawY, sp[2]); return true; }
                  }
                }
                break;
              }
            }
          }
        }
        int[] x = wordAt(off);
        if (x == null) return false;
        Highlights.H h = Highlights.at(a.store, n, x[0] + 1, x[1]);
        if (h == null) return false;
        showWordMenu(rawX, rawY, x[0], h.w0, h.w1, null);
        return true;
      }
    };
    c.addView(v, new LinearLayout.LayoutParams(-1, -2));

    // spacer pushes the page number to the bottom when the card is stretched to full height
    View spacer = new View(a);
    c.addView(spacer, new LinearLayout.LayoutParams(1, 0, 1f));

    // footer: "الصفحة X · الجزء Y" under a thin gold divider, pinned to the bottom of the page itself.
    // It sits below the player layer, so the player covers it; in zen mode it rests above the system area.
    View fdv = new View(a);
    fdv.setBackgroundColor(Ui.withAlpha(Ui.GOLD_LINE, 0.25f));
    LinearLayout.LayoutParams fdl = new LinearLayout.LayoutParams(-1, Ui.dp(1));
    fdl.bottomMargin = Ui.dp(4);
    c.addView(fdv, fdl);
    final String footTxt = "الصفحة " + Arabic.toAr(page) + " · الجزء " + Arabic.toAr(Mushaf.juzOf(n, k0 + 1));
    final int footColor = a.store.pageBg() == 2 ? Ui.withAlpha(Ui.GOLD, 0.85f) : 0xFF8A6D00;
    TextView pg = Ui.ui(a, footTxt, 12, footColor, false);
    pg.setTypeface(android.graphics.Typeface.create("sans-serif-medium", android.graphics.Typeface.NORMAL));
    pg.setGravity(Gravity.CENTER);
    LinearLayout.LayoutParams pgl = new LinearLayout.LayoutParams(-1, -2);
    pgl.bottomMargin = zen ? safePad() : 0;
    c.addView(pg, pgl);
    if (live) {
      pg.setClickable(true);
      pg.setOnClickListener(v2 -> jumpSheet(1));
      // quick fade (150ms) when the footer text changes with the flip, not on a same-page refresh
      if (!footTxt.equals(lastFoot)) {
        lastFoot = footTxt;
        pg.setAlpha(0f);
        fdv.setAlpha(0f);
        pg.animate().alpha(1f).setDuration(150).start();
        fdv.animate().alpha(1f).setDuration(150).start();
      }
    }

    // A real mushaf page: one constant text size on every page (PageFit), markers scale with it,
    // the page never scrolls, and short pages stretch to the full height with extra line spacing.
    final LinearLayout w = new LinearLayout(a);
    w.setOrientation(LinearLayout.VERTICAL);
    w.addView(c, new LinearLayout.LayoutParams(-1, 0));
    final View over = new View(a);
    w.addView(over, new LinearLayout.LayoutParams(-1, 0));
    PageScroll sv = new PageScroll(a);
    sv.addView(w);
    sv.cb = live ? dyy -> { scrollDir(dyy); dismissWordMenu(); } : null;
    if (live) sv.overFn = () -> zen || player == null || player.getVisibility() != View.VISIBLE ? 0 : player.getHeight();
    final int[] fittedSig = {-1};
    final float lsMult = a.store.lineSpace() == 0 ? 1.0f : a.store.lineSpace() == 2 ? 1.35f : 1.15f;
    final ScaleFn applyScale = (scx) -> {
      v.setTextSizePx(basePx * scx);
      v.setSpacing(0f, PageFit.multFor(scx) * lsMult / 1.15f);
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
      // the page fills the whole viewport from under the header to the bottom edge of the screen;
      // the player floats over it as an opaque layer and never reserves space or refits the text
      if (c.getLayoutParams().height != vh) c.getLayoutParams().height = vh;
      int oh = sv.overMax();
      if (over.getLayoutParams().height != oh) over.getLayoutParams().height = oh;
      int sig = vh + PageFit.gen() * 100000;
      if (fittedSig[0] == sig) return;
      int padT = Ui.dp(2), padB = Ui.dp(6);
      // the text is fitted against the base padding only (no player height ob), so the size
      // stays identical whether the player, header or zen mode show or hide; the player
      // padding is applied after the fit and only eats into the line-spacing slack
      if (c.getPaddingTop() != padT || c.getPaddingBottom() != Ui.dp(6)) c.setPadding(Ui.dp(20), padT, Ui.dp(20), Ui.dp(6));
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
      if (c.getPaddingBottom() != padB) c.setPadding(Ui.dp(20), padT, Ui.dp(20), padB);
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
    return ayahs[k] + "\n﴿سورة " + Surahs.NAMES[n - 1] + ": " + Arabic.toAr(k + 1) + "﴾";
  }

  void copyText(String tx) {
    android.content.ClipboardManager cm = (android.content.ClipboardManager) a.getSystemService(android.content.Context.CLIPBOARD_SERVICE);
    cm.setPrimaryClip(android.content.ClipData.newPlainText("ayah", tx));
  }

  /** Action rows for the ayah menu live on the emerald bottom sheet. */

  /** Radio-style option row on the emerald sheet surface. */
  LinearLayout optBarRow(String label, boolean checked, final Runnable pick) {
    LinearLayout r = new LinearLayout(a);
    r.setGravity(Gravity.CENTER_VERTICAL);
    r.setPadding(Ui.dp(18), 0, Ui.dp(18), 0);
    FrameLayout ring = new FrameLayout(a);
    android.graphics.drawable.GradientDrawable g = new android.graphics.drawable.GradientDrawable();
    g.setShape(android.graphics.drawable.GradientDrawable.OVAL);
    g.setColor(checked ? Ui.GOLD : Ui.withAlpha(Ui.WHITE, 0.08f));
    g.setStroke(Ui.dp(1.5f), checked ? Ui.GOLD : Ui.withAlpha(Ui.WHITE, 0.45f));
    ring.setBackground(g);
    LinearLayout.LayoutParams gl = new LinearLayout.LayoutParams(Ui.dp(18), Ui.dp(18));
    gl.setMarginEnd(Ui.dp(14));
    r.addView(ring, gl);
    r.addView(Ui.ui(a, label, 15, Ui.onBar(), false));
    r.setClickable(true);
    Ui.press(r);
    r.setOnClickListener(v -> pick.run());
    return r;
  }

  /** Action row on the emerald sheet surface: icon in an oval + label. */
  LinearLayout actBarRow(int icon, String label, final Runnable pick) {
    LinearLayout r = new LinearLayout(a);
    r.setGravity(Gravity.CENTER_VERTICAL);
    r.setPadding(Ui.dp(14), 0, Ui.dp(18), 0);
    FrameLayout ic = new FrameLayout(a);
    ic.setBackground(Ui.oval(Ui.withAlpha(Ui.WHITE, 0.14f), 0, 0));
    ic.addView(Ui.icon(a, icon, 20, Ui.onBar()), new FrameLayout.LayoutParams(Ui.dp(20), Ui.dp(20), Gravity.CENTER));
    LinearLayout.LayoutParams il = new LinearLayout.LayoutParams(Ui.dp(38), Ui.dp(38));
    il.setMarginEnd(Ui.dp(12));
    r.addView(ic, il);
    r.addView(Ui.ui(a, label, 15, Ui.onBar(), false));
    r.setClickable(true);
    Ui.press(r);
    r.setOnClickListener(v -> pick.run());
    return r;
  }

  /** Sheet title with a thin gold rule under it. */
  void sheetTitle(String t) {
    TextView v = Ui.ui(a, t, 17, Ui.onBar(), true);
    v.setGravity(Gravity.CENTER);
    v.setPadding(0, 0, 0, Ui.dp(6));
    sheet.addView(v, new LinearLayout.LayoutParams(-1, -2));
  }

  /** Label + segmented control row on the emerald sheet surface. */
  void segBarRow(String label, String[] opts, int sel, final java.util.function.IntConsumer pick) {
    TextView lb = Ui.ui(a, label, 14, Ui.onBar(), true);
    lb.setPadding(Ui.dp(20), Ui.dp(10), Ui.dp(20), Ui.dp(6));
    sheet.addView(lb, new LinearLayout.LayoutParams(-1, -2));
    final LinearLayout seg = new LinearLayout(a);
    seg.setBackground(Ui.rect(Ui.withAlpha(Ui.WHITE, 0.10f), 18, 0, 0));
    LinearLayout.LayoutParams sl = new LinearLayout.LayoutParams(-1, Ui.dp(38));
    sl.setMargins(Ui.dp(20), 0, Ui.dp(20), 0);
    sheet.addView(seg, sl);
    final TextView[] btns = new TextView[opts.length];
    final int[] cur = {sel};
    for (int i = 0; i < opts.length; i++) {
      final int x = i;
      TextView b = Ui.ui(a, opts[i], 14, cur[0] == i ? Ui.ON_GOLD : Ui.onBarSub(), cur[0] == i);
      b.setGravity(Gravity.CENTER);
      if (cur[0] == i) b.setBackground(Ui.rect(Ui.GOLD, 18, 0, 0));
      b.setClickable(true);
      b.setOnClickListener(v -> {
        cur[0] = x;
        for (int j = 0; j < btns.length; j++) {
          btns[j].setTextColor(j == x ? Ui.ON_GOLD : Ui.onBarSub());
          btns[j].setTypeface(null, j == x ? android.graphics.Typeface.BOLD : android.graphics.Typeface.NORMAL);
          btns[j].setBackground(j == x ? Ui.rect(Ui.GOLD, 18, 0, 0) : null);
        }
        pick.accept(x);
      });
      LinearLayout.LayoutParams bl = new LinearLayout.LayoutParams(0, -1, 1f);
      bl.setMargins(Ui.dp(3), Ui.dp(3), Ui.dp(3), Ui.dp(3));
      seg.addView(b, bl);
      btns[i] = b;
    }
  }

  /** Playback guard: when the playing ayah is fully hidden behind the player (or the open sheet),
   *  glide the page up (250ms) until the ayah rests 16dp above the cover's top edge. A partially
   *  visible ayah never triggers it, and manual scrolling pauses it for 5s. */
  void ensureCurVisible() {
    if (!pageOn() || pager == null || pager.getVisibility() != View.VISIBLE || ayahs == null) return;
    if (!playing && sheet == null) return;   // the guard protects the playing ayah, or the ayah whose sheet is open
    if (System.currentTimeMillis() - userScrollAt < 5000) return;
    if (pager.page() != curPageIndex() || pager.busy()) return;
    View cur2 = pager.current();
    if (!(cur2 instanceof PageScroll)) return;
    final PageScroll sv = (PageScroll) cur2;
    sv.post(() -> {
      if (destroyed || sv.getHeight() == 0) return;
      View w = sv.getChildAt(0);
      if (!(w instanceof ViewGroup)) return;
      ViewGroup wg = (ViewGroup) w;
      ViewGroup c2 = wg.getChildCount() > 0 && wg.getChildAt(0) instanceof ViewGroup ? (ViewGroup) wg.getChildAt(0) : null;
      if (c2 == null) return;
      PageText pt = null;
      for (int i = 0; i < c2.getChildCount(); i++) if (c2.getChildAt(i) instanceof PageText) { pt = (PageText) c2.getChildAt(i); break; }
      if (pt == null) return;
      int[] hy = pt.hlY();
      if (hy == null) return;
      int top = c2.getTop() + pt.getTop() + hy[0];
      int bot = c2.getTop() + pt.getTop() + hy[1];
      int occ = sheet != null ? sheet.getHeight()
          : (zen || player == null || player.getVisibility() != View.VISIBLE ? 0 : player.getHeight());
      int visBot = sv.getHeight() - occ;
      // only when the ayah is completely covered; partially visible means leave the page alone
      if (bot - sv.getScrollY() <= visBot || top - sv.getScrollY() < visBot) return;
      int target = Math.max(0, bot - visBot + Ui.dp(16));
      if (target == sv.getScrollY()) return;
      android.animation.ObjectAnimator.ofInt(sv, "scrollY", sv.getScrollY(), target).setDuration(250).start();
    });
  }

  /** Applies reading settings to everything visible: page colors, page line, list and pager rebuild. */
  void applyReading() {
    if (pager != null) {
      pager.setBackgroundColor(pageBgColor());
      if (pager.getVisibility() == View.VISIBLE) pager.refreshCurrent();
    }
    if (adapter != null) adapter.notifyDataSetChanged();
    updateHdrSub();
  }

  /** Tajweed rule colors + user word highlights over [st,en) of ayah k (0-based) of surah sn.
      Display layer only: the text itself is never modified. pageMode draws highlights as WordHl
      (PageText renders them), list mode uses a plain BackgroundColorSpan. */
  void applyWordSpans(SpannableStringBuilder ssb, int sn, String ayahText, int k, int st, int en, boolean darkBg, boolean pageMode) {
    if (a.store.tajweedOn()) {
      int[][][] tg = Tajweed.surah(a, sn);
      if (tg != null && k < tg.length && tg[k] != null) {
        for (int[] sp : tg[k]) {
          int x0 = st + sp[0], x1 = st + sp[0] + sp[1];
          if (x0 >= st && x1 <= en && x1 > x0)
            ssb.setSpan(new android.text.style.ForegroundColorSpan(Tajweed.color(sp[2], darkBg, a.store.colorMode() == 0)), x0, x1, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        }
      }
    }
    if (a.store.showMyHl()) {
      int[][] ws = Words.of(ayahText);
      if (ws.length > 0) {
        for (Highlights.H h : Highlights.ofAyah(a.store, sn, k + 1)) {
          int w0 = Math.max(0, Math.min(h.w0, ws.length - 1));
          int w1 = Math.max(0, Math.min(h.w1, ws.length - 1));
          if (w0 > w1) continue;
          int x0 = st + ws[w0][0], x1 = st + ws[w1][1];
          int col = Highlights.bg(h.c, darkBg);
          if (flashOn && sn == flashS && k == flashK && h.w0 == flashW0 && h.w1 == flashW1)
            col = (0xB0 << 24) | (col & 0xFFFFFF);
          if (pageMode) ssb.setSpan(new WordHl(col), x0, x1, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
          else ssb.setSpan(new android.text.style.BackgroundColorSpan(col), x0, x1, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        }
      }
    }
  }

  /** Floating word menu above a word: four highlight colors, an optional note, and remove. */
  void showWordMenu(float rawX, float rawY, final int k, final int w0, final int w1, final Runnable clearSel) {
    final Highlights.H old = Highlights.at(a.store, n, k + 1, w0);
    final LinearLayout row = new LinearLayout(a);
    row.setGravity(Gravity.CENTER_VERTICAL);
    row.setBackground(Ui.rect(Ui.dark ? 0xFF2E2620 : 0xFF3A3229, 22, Ui.withAlpha(Ui.GOLD_LINE, 0.4f), 1f));
    row.setElevation(Ui.dp(10));
    row.setPadding(Ui.dp(10), Ui.dp(6), Ui.dp(10), Ui.dp(6));
    for (int ci = 0; ci < 4; ci++) {
      final int c2 = ci;
      View dot = new View(a);
      dot.setBackground(Ui.oval(Highlights.LIGHT[ci], old != null && old.c == ci ? 0xFFFFFFFF : 0, 2f));
      dot.setContentDescription(Highlights.COLOR_NAMES[ci]);
      dot.setOnClickListener(v2 -> {
        Highlights.H h = old != null ? old : new Highlights.H();
        h.s = n;
        h.a = k + 1;
        h.w0 = w0;
        h.w1 = w1;
        h.c = c2;
        Highlights.put(a.store, h);
        rowsChanged();
        dismissWordMenu();
      });
      LinearLayout.LayoutParams dl = new LinearLayout.LayoutParams(Ui.dp(34), Ui.dp(34));
      dl.setMargins(Ui.dp(3), 0, Ui.dp(3), 0);
      row.addView(dot, dl);
    }
    View dv = new View(a);
    dv.setBackgroundColor(Ui.withAlpha(0xFFFFFFFF, 0.25f));
    LinearLayout.LayoutParams dvl = new LinearLayout.LayoutParams(Ui.dp(1), Ui.dp(24));
    dvl.setMargins(Ui.dp(6), 0, Ui.dp(6), 0);
    row.addView(dv, dvl);
    FrameLayout nt = new FrameLayout(a);
    nt.addView(Ui.icon(a, R.drawable.ic_book, 20, 0xFFE8E2D6), new FrameLayout.LayoutParams(Ui.dp(20), Ui.dp(20), Gravity.CENTER));
    nt.setContentDescription("ملاحظة");
    nt.setOnClickListener(v2 -> {
      dismissWordMenu();
      hlNoteDialog(k, w0, w1);
    });
    row.addView(nt, new LinearLayout.LayoutParams(Ui.dp(36), Ui.dp(36)));
    if (old != null) {
      FrameLayout rm = new FrameLayout(a);
      rm.addView(Ui.icon(a, R.drawable.ic_close, 20, 0xFFFF8A80), new FrameLayout.LayoutParams(Ui.dp(20), Ui.dp(20), Gravity.CENTER));
      rm.setContentDescription("إزالة التمييز");
      rm.setOnClickListener(v2 -> {
        Highlights.remove(a.store, old);
        rowsChanged();
        dismissWordMenu();
      });
      row.addView(rm, new LinearLayout.LayoutParams(Ui.dp(36), Ui.dp(36)));
    }
    dismissWordMenu();
    wordMenu = new android.widget.PopupWindow(row, -2, -2, true);
    wordMenu.setBackgroundDrawable(new android.graphics.drawable.ColorDrawable(android.graphics.Color.TRANSPARENT));
    wordMenu.setOnDismissListener(() -> {
      wordMenu = null;
      if (clearSel != null) clearSel.run();
    });
    row.measure(View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED), View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED));
    int mw = row.getMeasuredWidth(), mh = row.getMeasuredHeight();
    int sw = a.getResources().getDisplayMetrics().widthPixels;
    int x = Math.max(Ui.dp(8), Math.min((int) rawX - mw / 2, sw - mw - Ui.dp(8)));
    int gap = Ui.dp(10);
    // above the word directly; if the space above is too small, below it with an offset
    // that keeps the word itself uncovered (approx one line below the touch point)
    int y = (int) rawY - mh - gap;
    if (y < Ui.dp(8) + statusTop()) {
      float lineH = Math.max(Ui.FONT_SP[a.store.fontLevel()], 22f) * a.getResources().getDisplayMetrics().scaledDensity * 2.0f;
      y = (int) rawY + Math.round(lineH / 2f) + gap;
    }
    wordMenu.showAtLocation(a.getWindow().getDecorView(), Gravity.TOP | Gravity.START, x, y);
  }

  /** Status bar height: the top limit the floating word menu never crosses. */
  int statusTop() {
    int id = a.getResources().getIdentifier("status_bar_height", "dimen", "android");
    return id > 0 ? a.getResources().getDimensionPixelSize(id) : Ui.dp(24);
  }

  private android.widget.PopupWindow wordMenu;
  void dismissWordMenu() {
    if (wordMenu != null) {
      android.widget.PopupWindow pw = wordMenu;
      wordMenu = null;
      pw.setOnDismissListener(null);
      pw.dismiss();
    }
  }

  /** Optional short note attached to one highlight. */
  void hlNoteDialog(final int k, final int w0, final int w1) {
    final Highlights.H h = Highlights.at(a.store, n, k + 1, w0);
    final android.widget.EditText et = new android.widget.EditText(a);
    et.setHint("ملاحظة قصيرة (اختياري)");
    et.setSingleLine(false);
    et.setMinLines(2);
    et.setGravity(Gravity.START);
    et.setText(h != null ? h.note : "");
    et.setTextColor(Ui.text());
    et.setHintTextColor(Ui.sub());
    int pad = Ui.dp(20);
    android.app.AlertDialog dlg = new android.app.AlertDialog.Builder(a)
      .setTitle("ملاحظة التمييز")
      .setPositiveButton("حفظ", (d2, i2) -> {
        Highlights.H hh = Highlights.at(a.store, n, k + 1, w0);
        if (hh != null) {
          hh.note = et.getText().toString().trim();
          Highlights.put(a.store, hh);
          rowsChanged();
        }
      })
      .setNegativeButton("إلغاء", null)
      .create();
    dlg.setView(et, pad, pad / 2, pad, 0);
    dlg.show();
  }

  /** Color guide sheet: rules grouped under section headings, disclaimer pinned at the bottom. */
  /** Simplified group -> representative ident for example lookup. */
  static final int[] SIMP_REP = {0, 3, 7, 9, 12, 11};

  /** An 88x56 example card on the current page background: the example word with only the rule's
   *  letters colored, the rest in the page text color, and "surah - ayah" at 11sp below. Tapping
   *  the card opens that ayah. packed: word|surah|ayah|startInWord|len. */
  View exCard(String packed, int col2, boolean pd) {
    final String[] ps = packed.split("\\|");
    final int sn = Integer.parseInt(ps[1]), ay = Integer.parseInt(ps[2]);
    int s0 = Integer.parseInt(ps[3]), ln = Integer.parseInt(ps[4]);
    LinearLayout card = new LinearLayout(a);
    card.setOrientation(LinearLayout.VERTICAL);
    card.setGravity(Gravity.CENTER_HORIZONTAL);
    TextView wv = Ui.tv(a, "", 16, pageTextColor(), true);
    android.text.SpannableString ss = new android.text.SpannableString(ps[0]);
    if (s0 >= 0 && s0 + ln <= ps[0].length())
      ss.setSpan(new android.text.style.ForegroundColorSpan(col2), s0, s0 + ln, android.text.Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
    wv.setText(ss);
    wv.setGravity(Gravity.CENTER);
    wv.setMaxLines(1);
    wv.setBackground(Ui.rect(pageBgColor(), 10, Ui.withAlpha(Ui.GOLD_LINE, 0.30f), 1f));
    wv.setPadding(Ui.dp(6), 0, Ui.dp(6), 0);
    card.addView(wv, new LinearLayout.LayoutParams(Ui.dp(88), Ui.dp(56)));
    TextView cap = Ui.ui(a, Surahs.NAMES[sn - 1] + " " + Arabic.toAr(ay), 11, Ui.onBarSub(), false);
    cap.setGravity(Gravity.CENTER);
    card.addView(cap, new LinearLayout.LayoutParams(-2, -2));
    card.setOnClickListener(v -> a.openSurah(sn, ay));
    return card;
  }

  void guideSheet() {
    sheetKind = 7;
    ensureSheet();
    sheet.removeAllViews();
    sheet.addView(handleView());
    sheetTitle("دليل ألوان التجويد");
    final boolean simp = a.store.colorMode() == 0;
    final boolean pd = a.store.pageBg() == 2; // the guide follows the page background, not the app mode
    TextView intro = Ui.ui(a, "الألوان تساعدك على معرفة حكم الحرف أثناء القراءة", 13, Ui.onBarSub(), false);
    intro.setPadding(Ui.dp(20), Ui.dp(2), Ui.dp(20), Ui.dp(4));
    sheet.addView(intro, new LinearLayout.LayoutParams(-1, -2));
    segBarRow("نمط التلوين", new String[] {"مبسّط", "مفصّل"}, a.store.colorMode(), i2 -> { a.store.setColorMode(i2); applyReading(); guideSheet(); });
    Ui.MaxHScroll sv = new Ui.MaxHScroll(a);
    sv.maxPx = sheetCap(Ui.dp(28 + 48 + 44 + 96) + bottomInset);
    LinearLayout col = new LinearLayout(a);
    col.setOrientation(LinearLayout.VERTICAL);
    final java.util.HashMap<Integer, View> rowByRule = new java.util.HashMap<>();
    final java.util.HashSet<Integer> expanded = new java.util.HashSet<>();
    // chips: the rules present on the open page only; tapping a chip scrolls to its row
    int pg = pageOn() && pager != null ? Mushaf.firstPage(n) + pager.page() : Mushaf.pageOf(n, cur + 1);
    final java.util.ArrayList<Integer> onPage = new java.util.ArrayList<>();
    if (pg >= 1 && ayahs != null && a.store.tajweedOn()) {
      int[][][] tg = Tajweed.surah(a, n);
      if (tg != null) {
        for (int k = 0; k < ayahs.length && k < tg.length; k++) {
          if (Mushaf.pageOf(n, k + 1) != pg || tg[k] == null) continue;
          for (int[] sp : tg[k]) {
            int key = simp ? Tajweed.SIMP[sp[2]] : sp[2];
            if (!onPage.contains(key)) onPage.add(key);
          }
        }
      }
    }
    if (!onPage.isEmpty()) {
      TextView chl = Ui.ui(a, "في هذه الصفحة", 13, Ui.onBarSub(), true);
      chl.setPadding(Ui.dp(20), Ui.dp(8), Ui.dp(20), Ui.dp(2));
      col.addView(chl, new LinearLayout.LayoutParams(-1, -2));
      android.widget.HorizontalScrollView hsv = new android.widget.HorizontalScrollView(a);
      hsv.setHorizontalScrollBarEnabled(false);
      LinearLayout ch = new LinearLayout(a);
      ch.setPadding(Ui.dp(16), 0, Ui.dp(16), Ui.dp(4));
      for (final int key : onPage) {
        int ident = simp ? SIMP_REP[key] : key;
        String nm = simp ? Tajweed.SIMP_NAMES[key] : Tajweed.NAMES[ident];
        LinearLayout chip = new LinearLayout(a);
        chip.setGravity(Gravity.CENTER_VERTICAL);
        chip.setPadding(Ui.dp(10), Ui.dp(4), Ui.dp(10), Ui.dp(4));
        chip.setBackground(Ui.rect(Ui.withAlpha(Ui.WHITE, 0.08f), 14, 0, 0));
        View dot = new View(a);
        dot.setBackground(Ui.rect(Tajweed.color(ident, pd, simp), 4, 0, 0));
        chip.addView(dot, new LinearLayout.LayoutParams(Ui.dp(12), Ui.dp(12)));
        TextView ct = Ui.ui(a, nm, 12, Ui.onBar(), false);
        ct.setPadding(Ui.dp(6), 0, 0, 0);
        chip.addView(ct, new LinearLayout.LayoutParams(-2, -2));
        chip.setOnClickListener(v -> { View r = rowByRule.get(key); if (r != null) sv.scrollTo(0, r.getTop()); });
        LinearLayout.LayoutParams cl = new LinearLayout.LayoutParams(-2, -2);
        cl.setMargins(Ui.dp(4), 0, Ui.dp(4), 0);
        ch.addView(chip, cl);
      }
      hsv.addView(ch);
      col.addView(hsv, new LinearLayout.LayoutParams(-1, -2));
    }
    // rows: simplified shows the six merged rules under their headings (empty headings skipped);
    // detailed shows every rule under the six fixed headings
    for (int g = 0; g < Tajweed.GROUPS.length; g++) {
      final int[] ruleKeys;
      if (simp) {
        if (g == 0) ruleKeys = new int[] {0};
        else if (g == 1) ruleKeys = new int[] {1};
        else if (g == 2) ruleKeys = new int[] {2};
        else if (g == 3) ruleKeys = new int[] {3, 4, 5};
        else continue; // الميم الساكنة والغنة merge into الإخفاء والغنة / الإدغام in simplified mode
      } else ruleKeys = Tajweed.GROUPS[g];
      TextView gh = Ui.ui(a, Tajweed.GROUP_NAMES[g], 13, Ui.onBarSub(), true);
      gh.setPadding(Ui.dp(20), Ui.dp(g == 0 ? 6 : 12), Ui.dp(20), Ui.dp(2));
      col.addView(gh, new LinearLayout.LayoutParams(-1, -2));
      for (int gi = 0; gi < ruleKeys.length; gi++) {
        final int key = ruleKeys[gi];
        final int ident = simp ? SIMP_REP[key] : key;
        final int col2 = Tajweed.color(ident, pd, simp);
        final String nm = simp ? Tajweed.SIMP_NAMES[key] : Tajweed.NAMES[ident];
        final String dsc = simp ? Tajweed.SIMP_DESC[key] : Tajweed.DESC[ident];
        final LinearLayout r = new LinearLayout(a);
        r.setOrientation(LinearLayout.VERTICAL);
        LinearLayout top = new LinearLayout(a);
        top.setGravity(Gravity.CENTER_VERTICAL);
        top.setPadding(Ui.dp(20), Ui.dp(7), Ui.dp(20), Ui.dp(7));
        View box = new View(a);
        box.setBackground(Ui.rect(col2, 6, 0, 0));
        top.addView(box, new LinearLayout.LayoutParams(Ui.dp(20), Ui.dp(20)));
        LinearLayout tx = new LinearLayout(a);
        tx.setOrientation(LinearLayout.VERTICAL);
        tx.setPadding(Ui.dp(12), 0, Ui.dp(12), 0);
        tx.addView(Ui.ui(a, nm, 16, Ui.onBar(), true));
        tx.addView(Ui.ui(a, dsc, 13, Ui.onBarSub(), false));
        top.addView(tx, new LinearLayout.LayoutParams(0, -2, 1f));
        final String[] exs = Tajweed.examples(a, ident, 2);
        if (exs.length > 0) top.addView(exCard(exs[0], col2, pd), new LinearLayout.LayoutParams(-2, -2));
        r.addView(top, new LinearLayout.LayoutParams(-1, -2));
        final LinearLayout extra = new LinearLayout(a);
        extra.setOrientation(LinearLayout.VERTICAL);
        extra.setPadding(Ui.dp(20), 0, Ui.dp(20), Ui.dp(8));
        extra.setVisibility(View.GONE);
        TextView full = Ui.ui(a, dsc, 13, Ui.onBarSub(), false);
        full.setLineSpacing(0, 1.35f);
        extra.addView(full, new LinearLayout.LayoutParams(-1, -2));
        LinearLayout ex2 = new LinearLayout(a);
        ex2.setPadding(0, Ui.dp(6), 0, 0);
        for (String p2 : exs) {
          LinearLayout.LayoutParams el = new LinearLayout.LayoutParams(-2, -2);
          el.setMargins(Ui.dp(4), 0, Ui.dp(4), 0);
          ex2.addView(exCard(p2, col2, pd), el);
        }
        if (exs.length > 0) extra.addView(ex2, new LinearLayout.LayoutParams(-1, -2));
        r.addView(extra, new LinearLayout.LayoutParams(-1, -2));
        top.setClickable(true);
        top.setOnClickListener(v -> {
          boolean on = !expanded.contains(key + (simp ? 100 : 0));
          int ek = key + (simp ? 100 : 0);
          if (on) expanded.add(ek); else expanded.remove(ek);
          extra.setVisibility(on ? View.VISIBLE : View.GONE);
        });
        rowByRule.put(key, r);
        col.addView(r, new LinearLayout.LayoutParams(-1, -2));
      }
    }
    sv.addView(col);
    sheet.addView(sv, new LinearLayout.LayoutParams(-1, -2));
    View line = new View(a);
    line.setBackgroundColor(Ui.withAlpha(Ui.GOLD_LINE, 0.30f));
    sheet.addView(line, new LinearLayout.LayoutParams(-1, Ui.dp(1)));
    TextView ft = Ui.ui(a, "التلوين وسيلة مساعدة وقد لا يشمل كل المواضع", 12, Ui.onBarSub(), false);
    ft.setGravity(Gravity.CENTER);
    ft.setPadding(Ui.dp(24), Ui.dp(10), Ui.dp(24), Ui.dp(10) + bottomInset);
    sheet.addView(ft, new LinearLayout.LayoutParams(-1, -2));
  }

  /** Small bubble above a tapped colored letter: the rule's color box and name, with a
   *  "دليل الألوان" link that opens the guide. */
  void ruleBubble(float rawX, float rawY, int identIdx) {
    final boolean simp = a.store.colorMode() == 0;
    final boolean pd = a.store.pageBg() == 2;
    int g = Tajweed.SIMP[identIdx];
    String nm = simp ? Tajweed.SIMP_NAMES[g] : Tajweed.NAMES[identIdx];
    int col2 = Tajweed.color(identIdx, pd, simp);
    LinearLayout b = new LinearLayout(a);
    b.setGravity(Gravity.CENTER_VERTICAL);
    b.setPadding(Ui.dp(12), Ui.dp(8), Ui.dp(12), Ui.dp(8));
    b.setBackground(Ui.rect(pd ? 0xFF26201A : 0xFF2B2118, 16, 0, 0));
    View box = new View(a);
    box.setBackground(Ui.rect(col2, 4, 0, 0));
    b.addView(box, new LinearLayout.LayoutParams(Ui.dp(14), Ui.dp(14)));
    TextView tv = Ui.ui(a, nm, 14, 0xFFF4FBF7, true);
    tv.setPadding(Ui.dp(8), 0, Ui.dp(8), 0);
    b.addView(tv, new LinearLayout.LayoutParams(-2, -2));
    TextView link = Ui.ui(a, "دليل الألوان", 13, Ui.GOLD, true);
    b.addView(link, new LinearLayout.LayoutParams(-2, -2));
    final android.widget.PopupWindow pw = new android.widget.PopupWindow(b, -2, -2, true);
    pw.setBackgroundDrawable(new android.graphics.drawable.ColorDrawable(0));
    pw.setElevation(Ui.dp(8));
    link.setOnClickListener(v -> { pw.dismiss(); guideSheet(); });
    b.measure(View.MeasureSpec.UNSPECIFIED, View.MeasureSpec.UNSPECIFIED);
    int bw = b.getMeasuredWidth(), bh = b.getMeasuredHeight();
    int x = (int) rawX - bw / 2;
    int y = (int) rawY - bh - Ui.dp(14);
    if (y < statusTop()) y = (int) rawY + Ui.dp(14);
    pw.showAtLocation(a.getWindow().getDecorView(), Gravity.TOP | Gravity.START, Math.max(Ui.dp(8), x), y);
  }

  /** Reading settings as a bottom sheet (sheetKind 5): font size slider, line spacing, page background, keep screen on. */
  void readSheet() {
    sheetKind = 5;
    ensureSheet();
    sheet.removeAllViews();
    sheet.addView(handleView());
    sheetTitle("إعدادات القراءة");
    // live preview: one ayah line that follows font size, line spacing and page background
    final LinearLayout pvBox = new LinearLayout(a);
    pvBox.setGravity(Gravity.CENTER);
    pvBox.setPadding(Ui.dp(16), Ui.dp(12), Ui.dp(16), Ui.dp(12));
    final TextView pv = Ui.tv(a, "", Ui.FONT_SP[a.store.fontLevel()], pageTextColor(), false);
    pv.setMaxLines(1);
    pv.setEllipsize(android.text.TextUtils.TruncateAt.END);
    pv.setGravity(Gravity.CENTER);
    pvBox.addView(pv, new LinearLayout.LayoutParams(-1, -2));
    final Runnable updPrev = () -> {
      pv.setText(ayahs != null && cur >= 0 && cur < ayahs.length ? ayahs[cur] : "بِسْمِ ٱللَّهِ ٱلرَّحْمَٰنِ ٱلرَّحِيمِ");
      pv.setTextSize(Ui.FONT_SP[a.store.fontLevel()]);
      pv.setTextColor(pageTextColor());
      pv.setLineSpacing(0f, a.store.lineSpace() == 0 ? 1.0f : a.store.lineSpace() == 2 ? 1.35f : 1.15f);
      pvBox.setBackground(Ui.rect(pageBgColor(), 14, Ui.withAlpha(Ui.GOLD_LINE, 0.30f), 1f));
    };
    updPrev.run();
    LinearLayout.LayoutParams pvl = new LinearLayout.LayoutParams(-1, -2);
    pvl.setMargins(Ui.dp(20), 0, Ui.dp(20), Ui.dp(4));
    sheet.addView(pvBox, pvl);
    TextView fl = Ui.ui(a, "حجم الخط", 14, Ui.onBar(), true);
    fl.setPadding(Ui.dp(20), Ui.dp(8), Ui.dp(20), 0);
    sheet.addView(fl, new LinearLayout.LayoutParams(-1, -2));
    android.widget.SeekBar sb = new android.widget.SeekBar(a);
    sb.setMax(Ui.FONT_SP.length - 1);
    sb.setProgress(a.store.fontLevel());
    LinearLayout.LayoutParams sbl = new LinearLayout.LayoutParams(-1, -2);
    sbl.setMargins(Ui.dp(16), 0, Ui.dp(16), 0);
    sheet.addView(sb, sbl);
    LinearLayout fnames = new LinearLayout(a);
    String[] fn = {"صغير", "متوسط", "كبير"};
    int[] fg = {Gravity.START | Gravity.CENTER_VERTICAL, Gravity.CENTER, Gravity.END | Gravity.CENTER_VERTICAL};
    for (int i = 0; i < 3; i++) {
      TextView f = Ui.ui(a, fn[i], 12, Ui.onBarSub(), false);
      f.setGravity(fg[i]);
      fnames.addView(f, new LinearLayout.LayoutParams(0, -2, 1f));
    }
    LinearLayout.LayoutParams fnl = new LinearLayout.LayoutParams(-1, -2);
    fnl.setMargins(Ui.dp(24), Ui.dp(2), Ui.dp(24), 0);
    sheet.addView(fnames, fnl);
    sb.setOnSeekBarChangeListener(new android.widget.SeekBar.OnSeekBarChangeListener() {
      public void onProgressChanged(android.widget.SeekBar b, int p2, boolean fromUser) {
        if (fromUser && p2 != a.store.fontLevel()) { a.store.setFontLevel(p2); applyReading(); updPrev.run(); }
      }
      public void onStartTrackingTouch(android.widget.SeekBar b) { }
      public void onStopTrackingTouch(android.widget.SeekBar b) { }
    });
    segBarRow("تباعد الأسطر", new String[] {"ضيق", "عادي", "واسع"}, a.store.lineSpace(), i2 -> { a.store.setLineSpace(i2); applyReading(); updPrev.run(); });
    segBarRow("خلفية الصفحة", new String[] {"كريمية", "بيضاء", "داكنة"}, a.store.pageBg(), i2 -> { a.store.setPageBg(i2); applyReading(); updPrev.run(); });
    LinearLayout tjr = new LinearLayout(a);
    tjr.setGravity(Gravity.CENTER_VERTICAL);
    tjr.setPadding(Ui.dp(20), 0, Ui.dp(12), 0);
    tjr.addView(Ui.ui(a, "تلوين أحكام التجويد", 15, Ui.onBar(), false), new LinearLayout.LayoutParams(0, -2, 1f));
    Toggle tgtj = Screens.sToggle(a, a.store.tajweedOn(), on -> { a.store.setTajweedOn(on); applyReading(); }, "تلوين أحكام التجويد");
    tjr.addView(tgtj);
    LinearLayout.LayoutParams tjrl = new LinearLayout.LayoutParams(-1, Ui.dp(52));
    tjrl.topMargin = Ui.dp(8);
    sheet.addView(tjr, tjrl);
    segBarRow("نمط التلوين", new String[] {"مبسّط", "مفصّل"}, a.store.colorMode(), i2 -> { a.store.setColorMode(i2); applyReading(); });
    sheet.addView(actBarRow(R.drawable.ic_sparkle, "دليل الألوان", () -> guideSheet()), new LinearLayout.LayoutParams(-1, Ui.dp(52)));
    LinearLayout hlr = new LinearLayout(a);
    hlr.setGravity(Gravity.CENTER_VERTICAL);
    hlr.setPadding(Ui.dp(20), 0, Ui.dp(12), 0);
    hlr.addView(Ui.ui(a, "إظهار تمييزاتي", 15, Ui.onBar(), false), new LinearLayout.LayoutParams(0, -2, 1f));
    Toggle tghl = Screens.sToggle(a, a.store.showMyHl(), on -> { a.store.setShowMyHl(on); applyReading(); }, "إظهار تمييزاتي");
    hlr.addView(tghl);
    sheet.addView(hlr, new LinearLayout.LayoutParams(-1, Ui.dp(52)));
    LinearLayout kr = new LinearLayout(a);
    kr.setGravity(Gravity.CENTER_VERTICAL);
    kr.setPadding(Ui.dp(20), 0, Ui.dp(12), 0);
    kr.addView(Ui.ui(a, "إبقاء الشاشة مضيئة", 15, Ui.onBar(), false), new LinearLayout.LayoutParams(0, -2, 1f));
    Toggle tg = Screens.sToggle(a, a.store.keepScreen(), on -> {
      a.store.setKeepScreen(on);
      if (on) a.getWindow().addFlags(android.view.WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
      else a.getWindow().clearFlags(android.view.WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
    }, "إبقاء الشاشة مضيئة");
    kr.addView(tg);
    LinearLayout.LayoutParams krl = new LinearLayout.LayoutParams(-1, Ui.dp(52));
    krl.topMargin = Ui.dp(8);
    sheet.addView(kr, krl);
    View pad = new View(a);
    sheet.addView(pad, new LinearLayout.LayoutParams(-1, Ui.dp(10)));
  }

  /** The ayah action card as a bottom sheet (sheetKind 2). */
  void menuSheet(final int k) {
    if (ayahs == null || k < 0 || k >= ayahs.length) return;
    sheetKind = 2;
    sheetAyah = k;
    ensureSheet();
    renderMenuSheet();
  }

  void renderMenuSheet() {
    if (sheet == null || sheetAyah < 0) return;
    final int k = sheetAyah;
    sheet.removeAllViews();
    sheet.addView(handleView());
    sheetTitle("الآية " + Arabic.toAr(k + 1) + " · سورة " + Surahs.NAMES[n - 1]);
    TextView ay = Ui.ui(a, ayahs[k], 16, Ui.onBarSub(), false);
    if (a.store.tajweedOn() || a.store.showMyHl()) {
      SpannableStringBuilder ab = new SpannableStringBuilder(ayahs[k]);
      applyWordSpans(ab, n, ayahs[k], k, 0, ayahs[k].length(), Ui.dark, false);
      ay.setText(ab);
    }
    ay.setGravity(Gravity.CENTER);
    ay.setLineSpacing(0, 1.4f);
    ay.setMaxLines(3);
    ay.setEllipsize(android.text.TextUtils.TruncateAt.END);
    ay.setPadding(Ui.dp(20), 0, Ui.dp(20), Ui.dp(8));
    sheet.addView(ay, new LinearLayout.LayoutParams(-1, -2));
    final boolean bm = a.store.isBookmarked(n, k + 1);
    sheet.addView(actBarRow(R.drawable.ic_play, "تشغيل من هذه الآية", () -> {
      closeSheet();
      cur = k;
      whole = true;
      if (singleOnly) endSingle();
      save();
      stop();
      play();
    }), new LinearLayout.LayoutParams(-1, Ui.dp(52)));
    sheet.addView(actBarRow(R.drawable.ic_copy, "نسخ الآية", () -> {
      copyText(ayahShareText(k));
      closeSheet();
      snack("تم نسخ الآية");
    }), new LinearLayout.LayoutParams(-1, Ui.dp(52)));
    sheet.addView(actBarRow(R.drawable.ic_copy, "نسخ الآية مع التفسير", () -> {
      final String base = ayahShareText(k);
      final String ed = a.store.tafsirEd();
      String[] tf = tafsirLocal.get(ed);
      if (tf != null) {
        copyText(tf[k] != null && !tf[k].trim().isEmpty() ? base + "\n\nالتفسير:\n" + tf[k] : base);
        closeSheet();
        snack("تم نسخ الآية مع التفسير");
      } else {
        snack("جارٍ تحميل التفسير...");
        loadTafsir(ed, () -> {
          if (destroyed) return;
          String[] t2 = tafsirLocal.get(ed);
          copyText(t2 != null && t2[k] != null && !t2[k].trim().isEmpty() ? base + "\n\nالتفسير:\n" + t2[k] : base);
          closeSheet();
          snack("تم نسخ الآية مع التفسير");
        });
      }
    }), new LinearLayout.LayoutParams(-1, Ui.dp(52)));
    sheet.addView(actBarRow(R.drawable.ic_share, "مشاركة الآية", () -> {
      closeSheet();
      android.content.Intent i = new android.content.Intent(android.content.Intent.ACTION_SEND);
      i.setType("text/plain");
      i.putExtra(android.content.Intent.EXTRA_TEXT, ayahShareText(k));
      try { a.startActivity(android.content.Intent.createChooser(i, "مشاركة الآية")); } catch (Exception ignored) { }
    }), new LinearLayout.LayoutParams(-1, Ui.dp(52)));
    sheet.addView(actBarRow(R.drawable.ic_book, "عرض التفسير", () -> openSheet(k)), new LinearLayout.LayoutParams(-1, Ui.dp(52)));
    sheet.addView(actBarRow(bm ? R.drawable.ic_bookmark_on : R.drawable.ic_bookmark, bm ? "إزالة العلامة" : "حفظ علامة", () -> {
      toggleBm(k + 1);
      closeSheet();
    }), new LinearLayout.LayoutParams(-1, Ui.dp(52)));
    View pad = new View(a);
    sheet.addView(pad, new LinearLayout.LayoutParams(-1, Ui.dp(10)));
  }

  /** "Go to" sheet: three tabs (ayah / page / juz), a numeric field with live range validation, and a Go button. */
  void jumpSheet() { jumpSheet(0); }

  void jumpSheet(int initialTab) {
    if (ayahs == null) { snack("انتظر تحميل السورة"); return; }
    Mushaf.load(a);
    LinearLayout box = new LinearLayout(a);
    box.setOrientation(LinearLayout.VERTICAL);
    float r = Ui.dp(24);
    android.graphics.drawable.GradientDrawable bg = new android.graphics.drawable.GradientDrawable();
    bg.setColor(Ui.barSolid());
    bg.setCornerRadii(new float[] {r, r, r, r, 0, 0, 0, 0});
    box.setBackground(bg);
    box.setPadding(0, Ui.dp(10), 0, Ui.dp(16));
    box.addView(handleView());
    TextView tt = Ui.ui(a, "اذهب إلى", 17, Ui.onBar(), true);
    tt.setGravity(Gravity.CENTER);
    tt.setPadding(0, Ui.dp(4), 0, Ui.dp(10));
    box.addView(tt, new LinearLayout.LayoutParams(-1, -2));

    final int[] tab = {initialTab};
    final int[] max = {ayahs.length};
    final String[] names = {"آية", "صفحة", "جزء"};
    final int[] maxes = {ayahs.length, 604, 30};
    final TextView[] tabs = new TextView[3];
    final LinearLayout seg = new LinearLayout(a);
    seg.setBackground(Ui.rect(Ui.withAlpha(Ui.WHITE, 0.10f), 18, 0, 0));
    LinearLayout.LayoutParams sl = new LinearLayout.LayoutParams(-1, Ui.dp(38));
    sl.setMargins(Ui.dp(20), 0, Ui.dp(20), Ui.dp(12));
    box.addView(seg, sl);

    final android.widget.EditText ed = new android.widget.EditText(a);
    ed.setInputType(android.text.InputType.TYPE_CLASS_NUMBER);
    ed.setSingleLine();
    ed.setGravity(Gravity.CENTER);
    ed.setTextColor(Ui.onBar());
    ed.setHintTextColor(Ui.onBarSub());
    ed.setTextSize(20);
    ed.setBackground(Ui.rect(Ui.withAlpha(Ui.WHITE, 0.10f), 14, Ui.withAlpha(Ui.GOLD_LINE, 0.35f), 1f));
    LinearLayout.LayoutParams el = new LinearLayout.LayoutParams(-1, Ui.dp(56));
    el.setMargins(Ui.dp(20), 0, Ui.dp(20), 0);
    box.addView(ed, el);

    final TextView hint = Ui.ui(a, "", 12, Ui.onBarSub(), false);
    hint.setGravity(Gravity.CENTER);
    hint.setPadding(0, Ui.dp(6), 0, 0);
    box.addView(hint, new LinearLayout.LayoutParams(-1, -2));

    final TextView go = Ui.button(a, "انتقال", Ui.GOLD, Ui.ON_GOLD);
    LinearLayout.LayoutParams gol = new LinearLayout.LayoutParams(-1, Ui.dp(48));
    gol.setMargins(Ui.dp(20), Ui.dp(12), Ui.dp(20), 0);
    box.addView(go, gol);

    final Runnable[] paintTabsH = new Runnable[1];
    paintTabsH[0] = () -> {
      seg.removeAllViews();
      for (int i = 0; i < 3; i++) {
        final int x = i;
        TextView b = Ui.ui(a, names[i], 14, tab[0] == i ? Ui.ON_GOLD : Ui.onBarSub(), tab[0] == i);
        b.setGravity(Gravity.CENTER);
        if (tab[0] == i) b.setBackground(Ui.rect(Ui.GOLD, 18, 0, 0));
        b.setClickable(true);
        b.setOnClickListener(v -> {
          tab[0] = x;
          max[0] = maxes[x];
          ed.setText("");
          paintTabsH[0].run();
        });
        LinearLayout.LayoutParams bl = new LinearLayout.LayoutParams(0, -1, 1f);
        bl.setMargins(Ui.dp(3), Ui.dp(3), Ui.dp(3), Ui.dp(3));
        seg.addView(b, bl);
        tabs[i] = b;
      }
      max[0] = maxes[tab[0]];
      hint.setText("الحد: ١ - " + Arabic.toAr(max[0]));
      hint.setTextColor(Ui.onBarSub());
    };
    paintTabsH[0].run();

    ed.addTextChangedListener(new android.text.TextWatcher() {
      public void beforeTextChanged(CharSequence c, int i, int j, int k2) { }
      public void onTextChanged(CharSequence c, int i, int j, int k2) { }
      public void afterTextChanged(android.text.Editable e) {
        boolean bad = false;
        try {
          int v = Integer.parseInt(e.toString().trim());
          bad = v < 1 || v > max[0];
        } catch (Exception ex) { bad = e.length() > 0; }
        hint.setText("الحد: ١ - " + Arabic.toAr(max[0]));
        hint.setTextColor(bad ? 0xFFE57373 : Ui.onBarSub());
      }
    });

    go.setOnClickListener(v -> {
      int val;
      try {
        val = Integer.parseInt(ed.getText().toString().trim());
        if (val < 1 || val > max[0]) return;
      } catch (Exception ex) { return; }
      int targetSurah = n, targetAyah;
      if (tab[0] == 0) {
        targetAyah = val;
      } else if (tab[0] == 1) {
        if (Mushaf.starts == null || val > Mushaf.starts.length) { snack("غير متوفر"); return; }
        int g = Mushaf.starts[val - 1], acc = 0;
        targetSurah = 1;
        for (int i2 = 0; i2 < 114; i2++) {
          if (acc + Surahs.AYAHS[i2] >= g) { targetSurah = i2 + 1; break; }
          acc += Surahs.AYAHS[i2];
        }
        targetAyah = g - acc;
      } else {
        targetSurah = Api.JUZ_SURAH[val - 1];
        targetAyah = Api.JUZ_AYAH[val - 1];
      }
      final android.app.Dialog dd = (android.app.Dialog) go.getTag();
      if (dd != null) dd.dismiss();
      if (targetSurah == n) jumpToAyah(targetAyah);
      else a.openSurah(targetSurah, targetAyah);
    });

    final android.app.Dialog d = new android.app.Dialog(a);
    go.setTag(d);
    d.setContentView(box);
    if (d.getWindow() != null) {
      d.getWindow().setBackgroundDrawable(new android.graphics.drawable.ColorDrawable(android.graphics.Color.TRANSPARENT));
      d.getWindow().setLayout(-1, -2);
      d.getWindow().setGravity(Gravity.BOTTOM);
      d.getWindow().setSoftInputMode(android.view.WindowManager.LayoutParams.SOFT_INPUT_STATE_VISIBLE | android.view.WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE);
    }
    d.show();
    ed.requestFocus();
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
      info.addView(p4, 0, pl);
    }
    paintSeg();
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

  /** Internal message bar above the player (replaces system toasts on this screen); auto-hides after 2s. */
  void snack(String msg) { snack(msg, null, null); }

  void snack(String msg, String action, Runnable act) {
    if (destroyed || body == null) return;
    if (snack == null) {
      snack = new LinearLayout(a);
      snack.setGravity(Gravity.CENTER_VERTICAL);
      snack.setBackground(Ui.rect(Ui.withAlpha(Ui.EMERALD, 0.97f), 20, Ui.withAlpha(Ui.GOLD_LINE, 0.35f), 1f));
      snack.setElevation(Ui.dp(14));
      snack.setPadding(Ui.dp(16), 0, Ui.dp(8), 0);
      snackTx = Ui.ui(a, "", 14, Ui.onBar(), false);
      snack.addView(snackTx, new LinearLayout.LayoutParams(0, -2, 1f));
      snackAct = Ui.ui(a, "", 14, Ui.GOLD, true);
      snackAct.setGravity(Gravity.CENTER);
      snackAct.setPadding(Ui.dp(12), 0, Ui.dp(12), 0);
      snackAct.setClickable(true);
      Ui.press(snackAct);
      snackAct.setOnClickListener(v -> {
        if (snackHide != null) a.ui.removeCallbacks(snackHide);
        snack.setVisibility(View.GONE);
        if (snackActRun != null) snackActRun.run();
      });
      snack.addView(snackAct, new LinearLayout.LayoutParams(-2, Ui.dp(44)));
      body.addView(snack, new FrameLayout.LayoutParams(-1, Ui.dp(48), Gravity.BOTTOM));
    }
    FrameLayout.LayoutParams sl = (FrameLayout.LayoutParams) snack.getLayoutParams();
    int ph = player != null && player.getVisibility() == View.VISIBLE && player.getHeight() > 0 ? player.getHeight() : fixedBottom();
    sl.bottomMargin = ph + Ui.dp(8);
    sl.setMargins(Ui.dp(16), 0, Ui.dp(16), 0);
    sl.bottomMargin = ph + Ui.dp(8);
    snack.setLayoutParams(sl);
    snackTx.setText(msg);
    snackActRun = act;
    snackAct.setText(action == null ? "" : action);
    snackAct.setVisibility(action == null ? View.GONE : View.VISIBLE);
    snack.setVisibility(View.VISIBLE);
    snack.setAlpha(0f);
    snack.animate().alpha(1f).setDuration(150).start();
    if (snackHide != null) a.ui.removeCallbacks(snackHide);
    snackHide = () -> snack.animate().alpha(0f).setDuration(180).withEndAction(() -> { if (snack != null) snack.setVisibility(View.GONE); }).start();
    a.ui.postDelayed(snackHide, 2000);
  }

  /** Jumps to a 1-based ayah: moves the position, flashes the highlight and keeps playback going if it was on. */
  void jumpToAyah(int v) {
    boolean was = playing;
    cur = v - 1;
    highlight = cur;
    save();
    if (was) stop();
    updateBar();
    scrollToCur(false);
    if (was) play();
    a.ui.postDelayed(() -> { if (highlight == cur && !destroyed) { highlight = -1; rowsChanged(); } }, 2000);
  }

  /** Briefly highlights the current ayah (used when a bookmark jump opens this screen). */
  void flashCur() {
    highlight = cur;
    a.ui.postDelayed(() -> { if (highlight == cur && !destroyed) { highlight = -1; rowsChanged(); } }, 2500);
  }

  /** Softly blinks one word highlight twice (used when a highlights-screen row jumps here). */
  void flashWord(int sn, int ay1, int w0, int w1) {
    flashS = sn; flashK = ay1 - 1; flashW0 = w0; flashW1 = w1;
    flashOn = true;
    rowsChanged();
    a.ui.postDelayed(() -> { flashOn = false; if (!destroyed) rowsChanged(); }, 420);
    a.ui.postDelayed(() -> { if (flashS >= 0 && !destroyed) { flashOn = true; rowsChanged(); } }, 800);
    a.ui.postDelayed(() -> { flashS = -1; flashK = -1; flashOn = false; if (!destroyed) rowsChanged(); }, 1250);
  }

  void save() { a.store.setLastRead(n, cur + 1); }

  /** Bookmark toggle with an undo snackbar. */
  void toggleBm(final int ay) {
    final boolean on = a.store.toggleBookmark(n, ay);
    rowsChanged();
    if (on) snack("تم حفظ العلامة", "تراجع", () -> { a.store.toggleBookmark(n, ay); rowsChanged(); });
    else snack("تمت إزالة العلامة", "تراجع", () -> { a.store.addBookmark(n, ay, System.currentTimeMillis()); rowsChanged(); });
  }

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
    list.smoothScrollToPositionFromTop(posOfCur(), Math.max(0, body.getHeight() / 3), 300);
  }

  void play() {
    if (ayahs == null) return;
    save();
    rowsChanged();
    final Reciters.R rc = Reciters.get(a, a.store.reciter());
    if (!rc.has[n]) {
      snack("هذه السورة غير متوفرة بصوت هذا القارئ");
      playing = false;
      updateBar();
      return;
    }
    if (singleOnly && !rc.builtin && noTiming && refsEst == null && refsTried) {
      snack("تعذّر تقدير أوقات الآيات لهذا القارئ، شغّل السورة كاملة من الأسفل");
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
          a.ui.post(() -> { loadingAudio = false; snack("تعذّر تشغيل هذه الآية"); updateBar(); });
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
    snack("تعذّر تشغيل هذه الآية");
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
        } else if (whole && !singleOnly && sleepAtEnd()) { }
        else if (whole && !singleOnly && n < 114) {
          final int nx = n + 1;
          snack("الانتقال إلى سورة " + Surahs.NAMES[nx - 1]);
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
    if (tSt == null && refsEst == null && (cur > 0 || singleOnly) && !playing) snack("لا توجد أوقات للآيات لهذا القارئ، تُشغَّل السورة كاملة");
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
        if (whole && !singleOnly && sleepAtEnd()) { }
        else if (whole && !singleOnly && nx > 0) {
          snack("الانتقال إلى سورة " + Surahs.NAMES[nx - 1]);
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
          snack("تعذّر تشغيل السورة لهذا القارئ");
          updateBar();
          return true;
        }
        NLog.add(a, "full-surah player error " + w + "/" + e + ": per-ayah mode");
        mpReady = false;
        fullFailed = true;
        tSt = null;
        releasePlayer();
        a.ui.post(() -> { if (!destroyed && playing) { snack("تعذّر تشغيل السورة كاملة، سيُشغَّل آية آية"); play(); } });
        return true;
      });
      playing = true;
      updateBar();
      mp.prepareAsync();
    } catch (Exception e) {
      NLog.add(a, "full-surah setup failed " + e);
      releasePlayer();
      if (rc.builtin) { fullFailed = true; play(); } else { playing = false; snack("تعذّر تشغيل السورة لهذا القارئ"); updateBar(); }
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
    if (sleepTick != null) a.ui.removeCallbacks(sleepTick);
    if (sleepTick != null) a.ui.removeCallbacks(sleepTick);
    sleepRun = null;
    sleepTick = null;
    sleepEndAt = sleepMin > 0 ? System.currentTimeMillis() + sleepMin * 60000L : 0;
    if (sleepMin > 0) {
      sleepRun = () -> { if (destroyed) return; sleepMin = 0; sleepEndAt = 0; if (playing) pause(); else updateBar(); snack("انتهى مؤقت النوم"); };
      a.ui.postDelayed(sleepRun, sleepMin * 60000L);
      sleepTick = new Runnable() {
        public void run() {
          if (destroyed || sleepMin <= 0) return;
          updateBar();
          a.ui.postDelayed(sleepTick, 20000);
        }
      };
      a.ui.postDelayed(sleepTick, 20000);
    }
    updateBar();
  }

  /** Sleep timer "at the end of the surah": pause instead of advancing when the surah finishes. */
  boolean sleepAtEnd() {
    if (sleepMin != -1) return false;
    sleepMin = 0;
    sleepEndAt = 0;
    if (playing) pause(); else updateBar();
    snack("انتهى مؤقت النوم");
    return true;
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

  /** Playback speed picker as a bottom sheet (sheetKind 3). */
  void speedSheet() {
    sheetKind = 3;
    ensureSheet();
    sheet.removeAllViews();
    sheet.addView(handleView());
    sheetTitle("سرعة التلاوة");
    final String[] names = {"٠٫٧٥", "١", "١٫٢٥", "١٫٥"};
    final float[] vals = {0.75f, 1f, 1.25f, 1.5f};
    for (int i = 0; i < vals.length; i++) {
      final float sv = vals[i];
      sheet.addView(optBarRow(names[i], Math.abs(speed - sv) < 0.01f, () -> {
        speed = sv;
        if (mp != null && mpReady && playing) applySpeed(mp);
        updateBar();
        closeSheet();
      }), new LinearLayout.LayoutParams(-1, Ui.dp(52)));
    }
    View pad = new View(a);
    sheet.addView(pad, new LinearLayout.LayoutParams(-1, Ui.dp(10)));
  }

  /** Sleep timer picker as a bottom sheet (sheetKind 4): off / 15 / 30 / 60 minutes / at the end of the surah. */
  void sleepSheet() {
    sheetKind = 4;
    ensureSheet();
    sheet.removeAllViews();
    sheet.addView(handleView());
    sheetTitle("مؤقت النوم");
    final String[] names = {"إيقاف", "١٥ دقيقة", "٣٠ دقيقة", "٦٠ دقيقة", "عند انتهاء السورة"};
    final int[] vals = {0, 15, 30, 60, -1};
    for (int i = 0; i < vals.length; i++) {
      final int mv = vals[i];
      sheet.addView(optBarRow(names[i], sleepMin == mv, () -> {
        setSleep(mv);
        snack(mv == 0 ? "مؤقت النوم: إيقاف" : mv == -1 ? "مؤقت النوم: عند انتهاء السورة" : "مؤقت النوم: " + Arabic.toAr(mv) + " دقيقة");
        closeSheet();
      }), new LinearLayout.LayoutParams(-1, Ui.dp(52)));
    }
    View pad = new View(a);
    sheet.addView(pad, new LinearLayout.LayoutParams(-1, Ui.dp(10)));
  }

  /** Saved bookmarks now live on their own screen. */
  void bookmarksDialog() { a.openBookmarks(); }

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
    ensureCurVisible();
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
    sheet.post(() -> ensureCurVisible());
    scrim.animate().alpha(1f).setDuration(180).start();
    sheet.setTranslationY(Ui.dp(300));
    sheet.animate().translationY(0f).setDuration(220).start();
  }

  void openSheet(int k) {
    if (ayahs == null || k < 0 || k >= ayahs.length) return;
    sheetKind = 0;
    sheetAyah = k;
    // keep the ayah visible above the sheet: in list mode glide it near the top first
    if (!pageOn() && list != null && list.getAdapter() != null)
      list.smoothScrollToPositionFromTop(k + (basmala ? 1 : 0), Ui.dp(12), 250);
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
    pv.getChildAt(0).setScaleX(-1f);
    nx.getChildAt(0).setScaleX(-1f);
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
    if (a.store.tajweedOn() || a.store.showMyHl()) {
      SpannableStringBuilder ab = new SpannableStringBuilder(ayahs[cur0]);
      applyWordSpans(ab, n, ayahs[cur0], cur0, 0, ayahs[cur0].length(), Ui.dark, false);
      at.setText(ab);
    }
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
      snack("تم نسخ التفسير");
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

  /** Reciter picker: title + count, timing-info button, full-width search, recent and favorite sections. */
  void pickReciter() {
    sheetKind = 1;
    ensureSheet();
    sheet.removeAllViews();
    sheet.addView(handleView());
    // title row: title, count, timing info, expand
    TextView t = Ui.tv(a, "اختر القارئ", 22, Ui.onBar(), true);
    t.setPadding(Ui.dp(20), Ui.dp(4), Ui.dp(10), Ui.dp(4));
    t.measure(View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED), View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED));
    final int hh = Math.max(t.getMeasuredHeight(), Ui.dp(38));
    LinearLayout head = new LinearLayout(a);
    head.setGravity(Gravity.CENTER_VERTICAL);
    head.addView(t, new LinearLayout.LayoutParams(-2, -2));
    final TextView cntTx = Ui.ui(a, "", 12, Ui.GOLD, true);
    cntTx.setMaxLines(1);
    head.addView(cntTx, new LinearLayout.LayoutParams(-2, -2));
    head.addView(new View(a), new LinearLayout.LayoutParams(0, 1, 1f));
    final FrameLayout inf = Ui.roundButton(a, R.drawable.ic_info, Ui.onBarSub(), Ui.withAlpha(Ui.WHITE, 0.10f), 30);
    inf.setContentDescription("أنواع التوقيت");
    inf.setOnClickListener(v -> timingSheet());
    LinearLayout.LayoutParams ilp = new LinearLayout.LayoutParams(Ui.dp(30), Ui.dp(30));
    ilp.setMarginEnd(Ui.dp(8));
    head.addView(inf, ilp);
    final FrameLayout exp = Ui.roundButton(a, R.drawable.ic_up, Ui.onBarSub(), Ui.withAlpha(Ui.WHITE, 0.10f), 30);
    exp.setContentDescription("تكبير القائمة");
    LinearLayout.LayoutParams xlp = new LinearLayout.LayoutParams(Ui.dp(30), Ui.dp(30));
    xlp.setMarginEnd(Ui.dp(20));
    head.addView(exp, xlp);
    sheet.addView(head, new LinearLayout.LayoutParams(-1, hh));
    // full-width search row with an icon and a clear button
    FrameLayout sb = new FrameLayout(a);
    sb.setBackground(Ui.rect(Ui.withAlpha(Ui.WHITE, 0.10f), 14, 0, 0));
    android.widget.ImageView sic = Ui.icon(a, R.drawable.ic_search, 18, Ui.onBarSub());
    FrameLayout.LayoutParams sil = new FrameLayout.LayoutParams(Ui.dp(18), Ui.dp(18), Gravity.CENTER_VERTICAL | Gravity.START);
    sil.setMarginStart(Ui.dp(14));
    sb.addView(sic, sil);
    final android.widget.EditText et = new android.widget.EditText(a);
    et.setHint("ابحث عن قارئ");
    et.setHintTextColor(Ui.onBarSub());
    et.setTextColor(Ui.onBar());
    et.setTextSize(15);
    et.setSingleLine(true);
    et.setIncludeFontPadding(false);
    et.setImeOptions(android.view.inputmethod.EditorInfo.IME_ACTION_SEARCH);
    et.setGravity(Gravity.CENTER_VERTICAL | Gravity.START);
    et.setBackground(null);
    et.setPadding(Ui.dp(42), 0, Ui.dp(42), 0);
    sb.addView(et, new FrameLayout.LayoutParams(-1, Ui.dp(48)));
    final FrameLayout clr = Ui.roundButton(a, R.drawable.ic_close, Ui.onBarSub(), 0, 30);
    clr.setContentDescription("مسح البحث");
    clr.setVisibility(View.GONE);
    FrameLayout.LayoutParams clp = new FrameLayout.LayoutParams(Ui.dp(30), Ui.dp(30), Gravity.CENTER_VERTICAL | Gravity.END);
    clp.setMarginEnd(Ui.dp(9));
    sb.addView(clr, clp);
    clr.setOnClickListener(v -> et.setText(""));
    LinearLayout.LayoutParams sbl = new LinearLayout.LayoutParams(-1, Ui.dp(48));
    sbl.setMargins(Ui.dp(20), 0, Ui.dp(20), Ui.dp(6));
    sheet.addView(sb, sbl);
    // list: fixed to the old 5-row height, so the sheet keeps its size; the rows scroll inside it
    final Ui.MaxHScroll sv = new Ui.MaxHScroll(a);
    final int legH = Ui.dp(58);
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
      clr.setVisibility(searching ? View.VISIBLE : View.GONE);
      cntTx.setText(Arabic.toAr(Reciters.groups(a, q).size()) + " قارئ");
      int extra = Reciters.extra(a);
      if (extra == 0) {
        TextView nt = Ui.ui(a, Reciters.status.isEmpty() ? "جارٍ تحميل بقية القرّاء من mp3quran.net…" : "تعذّر تحميل قائمة القرّاء، تحقق من الاتصال", 13, Ui.onBarSub(), false);
        nt.setPadding(Ui.dp(8), Ui.dp(6), Ui.dp(8), Ui.dp(6));
        col.addView(nt);
      }
      final java.util.Map<String, Reciters.R> byId = new java.util.HashMap<>();
      for (java.util.List<Reciters.R> g : Reciters.groups(a, "")) for (Reciters.R r : g) byId.put(r.id, r);
      if (!searching) {
        // recent picks (up to 3)
        int added = 0;
        boolean hdrAdded = false;
        for (String id : a.store.recentReciters()) {
          if (added >= 3) break;
          final Reciters.R r = byId.get(id);
          if (r == null) continue;
          if (!hdrAdded) { col.addView(secLabel("الأخيرة")); hdrAdded = true; }
          boolean on = r.id.equals(a.store.reciter());
          col.addView(recRow(r.mname.isEmpty() ? r.rname : r.rname + " · " + r.mname, on, r.exact(), on ? 1 : 0, 0, false, r.id, v -> pickRec(r, et)), new LinearLayout.LayoutParams(-1, Ui.dp(52)));
          added++;
        }
        // favorites
        final java.util.Set<String> favs = a.store.favReciters();
        if (!favs.isEmpty()) {
          hdrAdded = false;
          for (java.util.List<Reciters.R> g : Reciters.groups(a, "")) for (final Reciters.R r : g) {
            if (!favs.contains(r.id)) continue;
            if (!hdrAdded) { col.addView(secLabel("المفضلة")); hdrAdded = true; }
            boolean on = r.id.equals(a.store.reciter());
            col.addView(recRow(r.mname.isEmpty() ? r.rname : r.rname + " · " + r.mname, on, r.exact(), on ? 1 : 0, 0, false, r.id, v -> pickRec(r, et)), new LinearLayout.LayoutParams(-1, Ui.dp(52)));
          }
        }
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
          box.addView(recRow(gname, selIn, g.get(0).exact(), selIn ? 1 : 0, 0, false, g.get(0).id, v -> pickRec(g.get(0), et)), new LinearLayout.LayoutParams(-1, Ui.dp(52)));
        } else {
          final boolean isOpen = searching || open.contains(gname);
          boolean anyExact = g.get(0).exact();
          box.addView(recRow(gname, selIn, anyExact, selIn ? 1 : (isOpen ? 3 : 2), 0, false, null, v -> {
            if (!open.remove(gname)) { open.clear(); open.add(gname); }
            final int y = sv.getScrollY();
            fill[0].run();
            sv.post(() -> sv.scrollTo(0, y));
          }), new LinearLayout.LayoutParams(-1, Ui.dp(52)));
          if (isOpen) for (final Reciters.R r : g) {
            boolean on = r.id.equals(a.store.reciter());
            String lbl = r.mname.isEmpty() ? "الرواية الافتراضية" : r.mname;
            box.addView(recRow(lbl, on, r.exact(), on ? 1 : 0, 22, true, r.id, v -> pickRec(r, et)), new LinearLayout.LayoutParams(-1, -2));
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
      public void beforeTextChanged(CharSequence s2, int st, int c, int af) { }
      public void onTextChanged(CharSequence s2, int st, int b, int c) { }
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

  /** Timing types explainer (sheetKind 6). */
  void timingSheet() {
    sheetKind = 6;
    ensureSheet();
    sheet.removeAllViews();
    sheet.addView(handleView());
    sheetTitle("أنواع التوقيت");
    sheet.addView(timingRow(R.drawable.ic_exact, Ui.GOLD, "توقيت دقيق", "مواضع الآيات مسجّلة بدقة لهذا القارئ، فيتبع التحديد والانتقال الصوت بدقة"));
    sheet.addView(timingRow(R.drawable.ic_clock, Ui.onBarSub(), "توقيت تقديري", "لا تتوفر مواضع دقيقة لهذا القارئ، فتُقدَّر الآيات تلقائياً وقد يختلف التتبع قليلاً"));
    View pad = new View(a);
    sheet.addView(pad, new LinearLayout.LayoutParams(-1, Ui.dp(14)));
  }

  LinearLayout timingRow(int icon, int tint, String title, String desc) {
    LinearLayout r = new LinearLayout(a);
    r.setGravity(Gravity.TOP);
    r.setPadding(Ui.dp(20), Ui.dp(10), Ui.dp(20), Ui.dp(2));
    r.addView(Ui.icon(a, icon, 20, tint), new LinearLayout.LayoutParams(Ui.dp(20), Ui.dp(20)));
    LinearLayout tc = new LinearLayout(a);
    tc.setOrientation(LinearLayout.VERTICAL);
    tc.setPadding(Ui.dp(12), 0, 0, 0);
    tc.addView(Ui.ui(a, title, 15, Ui.onBar(), true));
    TextView d = Ui.ui(a, desc, 13, Ui.onBarSub(), false);
    d.setLineSpacing(0, 1.35f);
    tc.addView(d);
    r.addView(tc, new LinearLayout.LayoutParams(0, -2, 1f));
    return r;
  }

  /** Small gold section label inside the reciter list. */
  TextView secLabel(String tx) {
    TextView v = Ui.ui(a, tx, 13, Ui.GOLD, true);
    v.setPadding(Ui.dp(8), Ui.dp(10), Ui.dp(8), Ui.dp(4));
    return v;
  }

  /** Animate the reciter list height between its collapsed and expanded sizes. */
  void animSheetListH(final View sv, int to) {
    android.animation.ValueAnimator va = android.animation.ValueAnimator.ofInt(sv.getLayoutParams().height, to);
    va.setDuration(200);
    va.addUpdateListener(v -> { sv.getLayoutParams().height = (Integer) v.getAnimatedValue(); sv.requestLayout(); });
    va.start();
  }

  /** One row of the reciter sheet. ind: 0 radio, 1 selected (gold radio), 2 chevron down, 3 chevron up.
   *  Estimated reciters carry a clock icon (see the ⓘ explainer); rid != null adds a favorite star. */
  LinearLayout recRow(String label, boolean on, boolean exact, int ind, int indentDp, boolean wrap, final String rid, View.OnClickListener click) {
    LinearLayout r = new LinearLayout(a);
    r.setGravity(Gravity.CENTER_VERTICAL);
    r.setPadding(Ui.dp(16 + indentDp), wrap ? Ui.dp(6) : 0, Ui.dp(14), wrap ? Ui.dp(6) : 0);
    if (wrap) r.setMinimumHeight(Ui.dp(48));
    r.setBackground(Ui.rect(on ? Ui.withAlpha(Ui.WHITE, 0.08f) : Color.TRANSPARENT, 14, on ? Ui.GOLD_LINE : 0, on ? 1 : 0));
    if (ind <= 1) {
      View rd = new View(a);
      android.graphics.drawable.GradientDrawable rg = new android.graphics.drawable.GradientDrawable();
      rg.setShape(android.graphics.drawable.GradientDrawable.OVAL);
      rg.setColor(on ? Ui.GOLD : Color.TRANSPARENT);
      rg.setStroke(Ui.dp(2), on ? Ui.GOLD : Ui.withAlpha(Ui.WHITE, 0.45f));
      rd.setBackground(rg);
      LinearLayout.LayoutParams rl = new LinearLayout.LayoutParams(Ui.dp(18), Ui.dp(18));
      rl.setMarginEnd(Ui.dp(12));
      r.addView(rd, rl);
    }
    TextView nm = Ui.tv(a, label, wrap ? 16 : 18, Ui.onBar(), on);
    if (wrap) nm.setMaxLines(3); else nm.setMaxLines(1);
    nm.setEllipsize(android.text.TextUtils.TruncateAt.END);
    r.addView(nm, new LinearLayout.LayoutParams(0, -2, 1f));
    if (!exact) {
      android.widget.ImageView bd = Ui.icon(a, R.drawable.ic_clock, 16, Ui.onBarSub());
      bd.setContentDescription("توقيت تقديري");
      LinearLayout.LayoutParams bl = new LinearLayout.LayoutParams(Ui.dp(16), Ui.dp(16));
      bl.setMarginStart(Ui.dp(8));
      bl.setMarginEnd(Ui.dp(8));
      r.addView(bd, bl);
    }
    if (rid != null) {
      final FrameLayout star = Ui.roundButton(a, R.drawable.ic_star, a.store.favReciters().contains(rid) ? Ui.GOLD : Ui.withAlpha(Ui.WHITE, 0.35f), 0, 30);
      star.setContentDescription("مفضلة");
      star.setOnClickListener(v -> {
        boolean f = a.store.toggleFavReciter(rid);
        ((android.widget.ImageView) star.getChildAt(0)).setColorFilter(f ? Ui.GOLD : Ui.withAlpha(Ui.WHITE, 0.35f));
      });
      LinearLayout.LayoutParams stl = new LinearLayout.LayoutParams(Ui.dp(30), Ui.dp(30));
      stl.setMarginStart(Ui.dp(4));
      r.addView(star, stl);
    }
    if (ind >= 2) r.addView(Ui.icon(a, ind == 2 ? R.drawable.ic_down : R.drawable.ic_up, 24, Ui.onBarSub()), new LinearLayout.LayoutParams(Ui.dp(24), Ui.dp(24)));
    r.setClickable(true);
    r.setOnClickListener(click);
    Ui.press(r);
    return r;
  }

  void pickRec(Reciters.R rc, View et) {
    a.store.setReciter(rc.id);
    a.store.pushRecentReciter(rc.id);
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
    snack("تم تغيير القارئ إلى " + rc.rname);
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
    if (sleepTick != null) a.ui.removeCallbacks(sleepTick);
    a.getWindow().clearFlags(android.view.WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
    try {
      if (netCb != null) ((android.net.ConnectivityManager) a.getSystemService(android.content.Context.CONNECTIVITY_SERVICE)).unregisterNetworkCallback((android.net.ConnectivityManager.NetworkCallback) netCb);
    } catch (Exception ignored) { }
  }
}
