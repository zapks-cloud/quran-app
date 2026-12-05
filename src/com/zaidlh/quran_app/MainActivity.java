package com.zaidlh.quran_app;

import android.app.Activity;
import android.graphics.drawable.GradientDrawable;
import android.content.Intent;
import android.graphics.Color;
import android.graphics.Typeface;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.provider.Settings;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.inputmethod.InputMethodManager;
import android.widget.BaseAdapter;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.ScrollView;
import android.widget.HorizontalScrollView;
import android.widget.LinearLayout;
import android.widget.ListView;
import android.widget.ProgressBar;
import android.widget.TextView;
import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.security.MessageDigest;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import org.json.JSONObject;

public class MainActivity extends Activity {
  static final String UPDATE_URL = "https://raw.githubusercontent.com/zapks-cloud/quran-app/main/update.json";
  final Handler ui = new Handler(Looper.getMainLooper());
  final ExecutorService io = Executors.newFixedThreadPool(3);
  final Api api = new Api();
  Store store;
  int topInset = 0, bottomInset = 0;
  FrameLayout host;
  SurahScreen surah;
  int tab = 0;
  boolean searching;
  String query = "";
  String versionName = "";
  int versionCode = 1;
  boolean updateShowing;
  /** Home filter: 0 all, 1 Meccan, 2 Medinan, 3 juz. */
  int filter = 0;
  /** Open juz (1..30) or 0. */
  int juzOpen = 0;

  @Override protected void onCreate(Bundle b) {
    super.onCreate(b);
    Ui.density = getResources().getDisplayMetrics().density;
    Ui.amiri = Typeface.createFromAsset(getAssets(), "Amiri-400.ttf");
    Ui.amiriBold = Typeface.createFromAsset(getAssets(), "Amiri-700.ttf");
    store = new Store(this);
    Arabic.latin = store.latin();
    Api.tafsirDir = new File(getFilesDir(), "tafsir");
    Api.textDir = new File(getFilesDir(), "text");
    Ui.dark = store.dark();
    try {
      android.content.pm.PackageInfo pi = getPackageManager().getPackageInfo(getPackageName(), 0);
      versionName = pi.versionName == null ? "" : pi.versionName;
      versionCode = pi.versionCode;
    } catch (Exception ignored) { }
    host = new FrameLayout(this);
    host.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
    bars(Ui.barSolid());
    host.setOnApplyWindowInsetsListener((v, ins) -> { bottomInset = Math.max(ins.getSystemWindowInsetBottom(), ins.getStableInsetBottom()); return ins; });
    setContentView(host);
    Notifs.channels(this);
    Notifs.scheduleAll(this);
    UpdateJob.schedule(this);
    if (Reciters.stale(this)) io.execute(() -> Reciters.refresh(this));
    NLog.add(this, "app start v" + versionName + " notifsEnabled=" + notifsOn());
    pendingOpen = getIntent().getStringExtra("open");
    showSplash();
  }

  String pendingOpen;

  @Override protected void onNewIntent(android.content.Intent i) {
    super.onNewIntent(i);
    setIntent(i);
    String o = i.getStringExtra("open");
    if (o == null) return;
    pendingOpen = o;
    if (splashDone && !updateShowing) consumeOpen();
  }

  void consumeOpen() {
    final String o = pendingOpen;
    pendingOpen = null;
    if (o == null) return;
    ui.post(() -> {
      try {
        if (o.equals("wird")) {
          int[] lr = store.lastRead();
          openSurah(lr == null ? 1 : lr[0], lr == null ? 1 : lr[1], false);
        } else if (o.equals("update")) {
          ((android.app.NotificationManager) getSystemService(NOTIFICATION_SERVICE)).cancel(Notifs.UPD_ID);
          if (!updateShowing) io.execute(() -> {
            try {
              JSONObject j = new JSONObject(Api.httpGet(UPDATE_URL));
              if (j.getInt("versionCode") > versionCode && j.getString("apkUrl").startsWith("https://")) ui.post(() -> { if (!updateShowing) showUpdate(j); });
            } catch (Exception ignored) { }
          });
        } else if (o.equals("player")) {
          if (SurahScreen.live == null) { int[] lr = store.lastRead(); openSurah(lr == null ? 1 : lr[0], lr == null ? 1 : lr[1], false); }
        } else if (o.equals("kahf")) {
          openSurah(18, 1, false);
        } else {
          if (surah != null) { surah.destroy(); surah = null; }
          Screens.load(this);
          for (int i = 0; i < Screens.cats.length(); i++) {
            org.json.JSONObject g = Screens.cats.getJSONObject(i);
            if (g.getString("id").equals(o)) { Screens.group = g; Screens.idx = 0; Screens.view = 1; Screens.fromDuas = false; Screens.finished = false; }
          }
          tab = 1;
          showShell(false);
        }
      } catch (Exception ignored) { }
    });
  }

  boolean notifsOn() { return ((android.app.NotificationManager) getSystemService(NOTIFICATION_SERVICE)).areNotificationsEnabled(); }

  void openNotifSettings() {
    android.content.Intent i = android.os.Build.VERSION.SDK_INT >= 26
        ? new android.content.Intent(android.provider.Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(android.provider.Settings.EXTRA_APP_PACKAGE, getPackageName())
        : new android.content.Intent(android.provider.Settings.ACTION_APPLICATION_DETAILS_SETTINGS, android.net.Uri.parse("package:" + getPackageName()));
    try { startActivity(i); } catch (Exception ignored) { }
  }

  /** Asks for the notification permission (Android 13+ shows the system prompt only for the first ask or two); otherwise opens the system notification settings. */
  void askNotifications() {
    if (notifsOn()) return;
    if (android.os.Build.VERSION.SDK_INT >= 33 && checkSelfPermission("android.permission.POST_NOTIFICATIONS") != android.content.pm.PackageManager.PERMISSION_GRANTED && !store.flag("perm_asked")) {
      store.setFlag("perm_asked");
      requestPermissions(new String[] {"android.permission.POST_NOTIFICATIONS"}, 77);
    } else {
      openNotifSettings();
    }
  }

  @Override public void onRequestPermissionsResult(int code, String[] p, int[] r) {
    super.onRequestPermissionsResult(code, p, r);
    if (code != 77 && code != 78) return;
    boolean ok = r.length > 0 && r[0] == android.content.pm.PackageManager.PERMISSION_GRANTED;
    if (ok) { Notifs.channels(this); Notifs.scheduleAll(this); UpdateJob.schedule(this); }
    else if (code == 77) Ui.toast(this, "لم يُسمح بالإشعارات. يمكنك السماح بها من الإعدادات > فتح إعدادات الإشعارات");
    if (tab == 2 && surah == null) showShell(false);
  }

  /** One friendly question at the first start after install/update: turn the reminders on? */
  void maybeAskNotifIntro() {
    if (store.flag("notif_intro") || updateShowing || surah != null) return;
    boolean anyOn = false;
    for (String id : Notifs.IDS) if (store.nOn(id)) anyOn = true;
    store.setFlag("notif_intro");
    if (anyOn && notifsOn()) return;
    int theme = Ui.dark ? android.R.style.Theme_Material_Dialog_Alert : android.R.style.Theme_Material_Light_Dialog_Alert;
    android.app.AlertDialog dlg = new android.app.AlertDialog.Builder(this, theme)
        .setTitle("تفعيل الإشعارات؟")
        .setMessage("يمكن للتطبيق تذكيرك بأذكار الصباح والمساء وبوردك اليومي، وإظهار أزرار التلاوة وإشعار التحديثات. هل تريد تفعيل تذكيرات الصباح والمساء والورد الآن؟ يمكنك تغيير ذلك لاحقاً من الإعدادات.")
        .setPositiveButton("تفعيل", (dd, w) -> {
          store.setNOn("morning", true); store.setNOn("evening", true); store.setNOn("wird", true);
          Notifs.scheduleAll(this);
          askNotifications();
        })
        .setNegativeButton("ليس الآن", null)
        .create();
    dlg.show();
  }

  void bars(int navColor) {
    getWindow().setStatusBarColor(Ui.barSolid());
    getWindow().setNavigationBarColor(navColor);
    host.setBackgroundColor(Ui.bg());
  }

  void set(View v) {
    host.removeAllViews();
    host.addView(v, new FrameLayout.LayoutParams(-1, -1));
  }

  // ---------- splash ----------
  JSONObject pendingUpd;
  boolean splashDone;

  void showSplash() {
    LinearLayout l = new LinearLayout(this);
    l.setOrientation(LinearLayout.VERTICAL);
    l.setGravity(Gravity.CENTER_HORIZONTAL);
    l.setBackground(Ui.artBg(this, Ui.bg(), true, true, Ui.dark ? 0.16f : 0.12f));
    l.addView(new View(this), new LinearLayout.LayoutParams(1, 0, 1f));
    FrameLayout logo = new FrameLayout(this);
    logo.setBackground(Ui.rect(Ui.EMERALD, 28, Ui.withAlpha(Ui.GOLD_LINE, 0.3f), 1));
    android.widget.ImageView lg = new android.widget.ImageView(this);
    lg.setImageResource(R.drawable.ic_launcher_fg);
    logo.addView(lg, new FrameLayout.LayoutParams(-1, -1));
    l.addView(logo, new LinearLayout.LayoutParams(Ui.dp(120), Ui.dp(120)));
    TextView t = Ui.tv(this, "القرآن الكريم", 34, Ui.ayahText(), true);
    t.setGravity(Gravity.CENTER);
    t.setPadding(0, Ui.dp(24), 0, 0);
    l.addView(t);
    TextView s = Ui.ui(this, "اقرأ واستمع", 16, Ui.sub(), false);
    s.setGravity(Gravity.CENTER);
    l.addView(s);
    l.addView(new View(this), new LinearLayout.LayoutParams(1, 0, 1f));
    TextView v = Ui.ui(this, versionName.isEmpty() ? "" : versionName, 12, Ui.sub(), false);
    v.setGravity(Gravity.CENTER);
    v.setPadding(0, 0, 0, Ui.dp(32));
    l.addView(v);
    set(l);
    getWindow().setStatusBarColor(Ui.bg());
    getWindow().setNavigationBarColor(Ui.bg());
    io.execute(() -> {
      JSONObject upd = null;
      try {
        JSONObject j = new JSONObject(Api.httpGet(UPDATE_URL));
        if (j.getInt("versionCode") > versionCode && j.getString("apkUrl").startsWith("https://")) upd = j;
      } catch (Exception ignored) { }
      final JSONObject u = upd;
      if (u != null && store.updOn() && u.optInt("versionCode", 0) > store.updNotified()) { if (Notifs.postUpdate(this, u.optString("versionName", ""))) store.setUpdNotified(u.optInt("versionCode", 0)); }
      ui.post(() -> { pendingUpd = u; if (splashDone && u != null && surah == null && !updateShowing) showUpdate(u); });
    });
    // the splash lasts at most 1.5s, then fades into the app (or the update page)
    ui.postDelayed(() -> {
      splashDone = true;
      crossfade(() -> { if (pendingUpd != null) showUpdate(pendingUpd); else showShell(); });
    }, 1300);
  }

  File apkFile() { File d = new File(getCacheDir(), "updates"); d.mkdirs(); return new File(d, "update.apk"); }

  void showUpdate(JSONObject info) {
    updateShowing = true;
    final boolean force = info.optBoolean("force", false);
    LinearLayout root = new LinearLayout(this);
    root.setOrientation(LinearLayout.VERTICAL);
    root.setBackground(Ui.artBg(this, Ui.bg(), true, true, Ui.dark ? 0.14f : 0.10f));
    ScrollView sv = new ScrollView(this);
    sv.setFillViewport(true);
    LinearLayout l = new LinearLayout(this);
    l.setOrientation(LinearLayout.VERTICAL);
    l.setGravity(Gravity.CENTER_HORIZONTAL);
    l.setPadding(Ui.dp(24), Ui.dp(48), Ui.dp(24), Ui.dp(16));
    FrameLayout mark = new FrameLayout(this);
    mark.setBackground(Ui.oval(Ui.GOLD, 0, 0));
    mark.setElevation(Ui.dp(6));
    mark.addView(Ui.icon(this, R.drawable.ic_download, 56, Ui.ON_GOLD), new FrameLayout.LayoutParams(Ui.dp(56), Ui.dp(56), Gravity.CENTER));
    l.addView(mark, new LinearLayout.LayoutParams(Ui.dp(112), Ui.dp(112)));
    TextView t = Ui.tv(this, "تحديث جديد متاح", 34, Ui.text(), true);
    t.setGravity(Gravity.CENTER);
    t.setPadding(0, Ui.dp(28), 0, Ui.dp(8));
    l.addView(t);
    String vn = info.optString("versionName", "");
    TextView s = Ui.ui(this, vn.isEmpty() ? "يتوفر إصدار أحدث من التطبيق" : "الإصدار " + vn + " متاح" + (versionName.isEmpty() ? "" : " (إصدارك الحالي " + versionName + ")"), 14, Ui.sub(), false);
    s.setGravity(Gravity.CENTER);
    l.addView(s);
    // release notes from update.json: a string (one bullet per line) or an array of strings
    java.util.List<String> bullets = new ArrayList<>();
    org.json.JSONArray na = info.optJSONArray("notes");
    if (na != null) {
      for (int i = 0; i < na.length(); i++) { String x = na.optString(i, "").trim(); if (!x.isEmpty()) bullets.add(x); }
    } else {
      for (String x : info.optString("notes", "").split("\\n")) { x = x.trim(); if (!x.isEmpty()) bullets.add(x); }
    }
    if (!bullets.isEmpty()) {
      LinearLayout card = new LinearLayout(this);
      card.setOrientation(LinearLayout.VERTICAL);
      card.setBackground(Ui.rect(Ui.dark ? 0xFF0E2922 : 0xFFDDEBE3, 16, Ui.withAlpha(Ui.GOLD_LINE, 0.28f), 1));
      card.setPadding(Ui.dp(16), Ui.dp(16), Ui.dp(16), Ui.dp(12));
      LinearLayout hd = new LinearLayout(this);
      hd.setGravity(Gravity.CENTER_VERTICAL);
      hd.addView(Ui.ui(this, "أبرز التحديثات والمميزات الجديدة", 14, Ui.text(), true), new LinearLayout.LayoutParams(0, -2, 1f));
      hd.addView(Ui.icon(this, R.drawable.ic_clock, 20, Ui.GOLD), new LinearLayout.LayoutParams(Ui.dp(20), Ui.dp(20)));
      card.addView(hd);
      View line = new View(this);
      line.setBackgroundColor(Ui.withAlpha(Ui.GOLD_LINE, 0.22f));
      LinearLayout.LayoutParams ll = new LinearLayout.LayoutParams(-1, Ui.dp(1));
      ll.setMargins(0, Ui.dp(12), 0, Ui.dp(6));
      card.addView(line, ll);
      for (String b : bullets) {
        LinearLayout r = new LinearLayout(this);
        r.setPadding(0, Ui.dp(8), 0, Ui.dp(8));
        View dot = new View(this);
        dot.setBackground(Ui.oval(Ui.GOLD, 0, 0));
        LinearLayout.LayoutParams dl = new LinearLayout.LayoutParams(Ui.dp(7), Ui.dp(7));
        dl.topMargin = Ui.dp(8);
        r.addView(dot, dl);
        TextView bt = Ui.ui(this, b, 14, Ui.text(), false);
        bt.setGravity(Gravity.START);
        bt.setLineSpacing(0f, 1.3f);
        LinearLayout.LayoutParams bl = new LinearLayout.LayoutParams(0, -2, 1f);
        bl.setMarginStart(Ui.dp(10));
        r.addView(bt, bl);
        card.addView(r);
      }
      LinearLayout.LayoutParams cl = new LinearLayout.LayoutParams(-1, -2);
      cl.topMargin = Ui.dp(28);
      l.addView(card, cl);
    }
    sv.addView(l);
    root.addView(sv, new LinearLayout.LayoutParams(-1, 0, 1f));
    LinearLayout bot = new LinearLayout(this);
    bot.setOrientation(LinearLayout.VERTICAL);
    bot.setPadding(Ui.dp(24), Ui.dp(8), Ui.dp(24), Ui.dp(20));
    final ProgressBar pb = new ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal);
    pb.setMax(100);
    pb.setProgressTintList(android.content.res.ColorStateList.valueOf(Ui.GOLD));
    pb.setProgressBackgroundTintList(android.content.res.ColorStateList.valueOf(Ui.withAlpha(Ui.PRIMARY, 0.25f)));
    pb.setVisibility(View.GONE);
    bot.addView(pb, new LinearLayout.LayoutParams(-1, Ui.dp(10)));
    final TextView msg = Ui.ui(this, "", 14, Ui.text(), false);
    msg.setGravity(Gravity.CENTER);
    msg.setPadding(0, Ui.dp(8), 0, Ui.dp(8));
    bot.addView(msg);
    final TextView btn = Ui.button(this, "تحديث الآن", 0xFFA0D1BB, 0xFF033828);
    btn.setBackground(Ui.rect(0xFFA0D1BB, 16, 0, 0));
    btn.setTextSize(18);
    android.graphics.drawable.Drawable dd = getDrawable(R.drawable.ic_download).mutate();
    dd.setTint(0xFF033828);
    dd.setBounds(0, 0, Ui.dp(22), Ui.dp(22));
    btn.setCompoundDrawablesRelative(dd, null, null, null);
    btn.setCompoundDrawablePadding(Ui.dp(10));
    btn.setElevation(Ui.dp(4));
    btn.setMinHeight(Ui.dp(56));
    bot.addView(btn, new LinearLayout.LayoutParams(-1, Ui.dp(56)));
    if (!force) {
      TextView later = Ui.ui(this, "لاحقاً", 16, Ui.sub(), true);
      later.setGravity(Gravity.CENTER);
      later.setMinHeight(Ui.dp(48));
      later.setClickable(true);
      later.setPadding(Ui.dp(16), Ui.dp(14), Ui.dp(16), Ui.dp(14));
      later.setOnClickListener(v -> { updateShowing = false; showShell(); });
      Ui.press(later);
      LinearLayout.LayoutParams ql = new LinearLayout.LayoutParams(-1, -2);
      ql.topMargin = Ui.dp(8);
      bot.addView(later, ql);
    }
    root.addView(bot);
    final LinearLayout l2 = root;
    final boolean[] busy = {false};
    final boolean[] downloaded = {false};
    btn.setOnClickListener(v -> {
      if (busy[0]) return;
      if (downloaded[0]) { startInstall(msg, btn); return; }
      busy[0] = true;
      btn.setAlpha(0.5f);
      pb.setProgress(0);
      pb.setVisibility(View.VISIBLE);
      msg.setText("جارٍ التنزيل ٠٪");
      final String url = info.optString("apkUrl");
      final String sha = info.optString("sha256", "").toLowerCase();
      io.execute(() -> {
        try {
          download(url, sha, p -> ui.post(() -> { pb.setProgress(p); msg.setText("جارٍ التنزيل " + Arabic.toAr(p) + "٪"); }));
          ui.post(() -> {
            busy[0] = false;
            downloaded[0] = true;
            btn.setAlpha(1f);
            pb.setProgress(100);
            startInstall(msg, btn);
          });
        } catch (Exception e) {
          ui.post(() -> {
            busy[0] = false;
            btn.setAlpha(1f);
            pb.setVisibility(View.GONE);
            msg.setText("تعذّر تنزيل التحديث، حاول مرة أخرى");
            btn.setText("إعادة المحاولة");
          });
        }
      });
    });
    set(l2);
    getWindow().setStatusBarColor(Ui.bg());
    getWindow().setNavigationBarColor(Ui.bg());
  }

  interface Prog { void on(int pct); }

  void download(String url, String sha, Prog prog) throws Exception {
    HttpURLConnection c = (HttpURLConnection) new URL(url).openConnection();
    c.setConnectTimeout(15000);
    c.setReadTimeout(30000);
    c.setInstanceFollowRedirects(true);
    if (c.getResponseCode() != 200) throw new Exception("HTTP " + c.getResponseCode());
    long total = c.getContentLengthLong();
    File f = apkFile();
    MessageDigest md = MessageDigest.getInstance("SHA-256");
    InputStream in = c.getInputStream();
    FileOutputStream out = new FileOutputStream(f);
    byte[] b = new byte[16384];
    long got = 0;
    int last = -1, n;
    while ((n = in.read(b)) > 0) {
      out.write(b, 0, n);
      md.update(b, 0, n);
      got += n;
      if (total > 0) {
        int p = (int) (got * 100 / total);
        if (p != last) { last = p; prog.on(p); }
      }
    }
    out.close();
    in.close();
    if (!sha.isEmpty()) {
      StringBuilder h = new StringBuilder();
      for (byte x : md.digest()) h.append(String.format("%02x", x));
      if (!h.toString().equals(sha)) { f.delete(); throw new Exception("checksum"); }
    }
  }

  void startInstall(TextView msg, TextView btn) {
    if (Build.VERSION.SDK_INT >= 26 && !getPackageManager().canRequestPackageInstalls()) {
      msg.setText("اسمح للتطبيق بتثبيت التطبيقات من الإعدادات التي فُتحت، ثم ارجع واضغط «متابعة التثبيت».");
      btn.setText("متابعة التثبيت");
      try {
        startActivity(new Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, Uri.parse("package:" + getPackageName())));
      } catch (Exception ignored) { }
      return;
    }
    try {
      Intent i = new Intent(Intent.ACTION_VIEW);
      i.setDataAndType(Uri.parse("content://com.zaidlh.quran_app.apk/update.apk"), "application/vnd.android.package-archive");
      i.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION | Intent.FLAG_ACTIVITY_NEW_TASK);
      startActivity(i);
      msg.setText("جارٍ فتح المثبّت…");
      btn.setText("تثبيت");
    } catch (Exception e) {
      msg.setText("تعذّر فتح المثبّت، حاول مرة أخرى");
      btn.setText("إعادة المحاولة");
    }
  }

  // ---------- shell ----------
  LinearLayout shellContent;
  LinearLayout navRow;
  ListView listView;
  List<Object> rows = new ArrayList<>();
  TextView noResultsView;

  /** Fade out, rebuild, fade in (theme toggle, search open). */
  void crossfade(Runnable rebuild) {
    host.animate().alpha(0f).setDuration(110).withEndAction(() -> {
      rebuild.run();
      host.setAlpha(0f);
      host.animate().alpha(1f).setDuration(200).start();
    }).start();
  }

  void showShell() { showShell(true); }

  void refresh() { showShell(false); }

  void showShell(boolean animate) {
    updateShowing = false;
    LinearLayout root = new LinearLayout(this);
    root.setOrientation(LinearLayout.VERTICAL);
    root.setBackgroundColor(Ui.bg());
    shellContent = new LinearLayout(this);
    shellContent.setOrientation(LinearLayout.VERTICAL);
    root.addView(shellContent, new LinearLayout.LayoutParams(-1, 0, 1f));
    navRow = buildNav(tab);
    root.addView(navRow);
    set(root);
    bars(Ui.barSolid());
    if (tab != 1) Screens.reset();
    if (tab == 0) buildHome(); else if (tab == 1) Screens.adhkar(this); else Screens.settings(this);
    if (pendingOpen != null) consumeOpen(); else ui.postDelayed(this::maybeAskNotifIntro, 600);
    if (animate) {
      shellContent.setAlpha(0f);
      shellContent.setTranslationY(Ui.dp(10));
      shellContent.animate().alpha(1f).translationY(0f).setDuration(200).start();
    }
  }

  LinearLayout buildNav(int selected) {
    LinearLayout nav = new LinearLayout(this);
    nav.setBackgroundColor(Ui.bar());
    nav.setElevation(Ui.dp(8));
    String[] labels = {"القرآن", "الأذكار", "الإعدادات"};
    int[] icons = {R.drawable.ic_book, R.drawable.ic_sparkle, R.drawable.ic_settings};
    for (int i = 0; i < 3; i++) {
      final int k = i;
      boolean on = i == selected;
      int col = on ? Ui.GOLD : Ui.onBarSub();
      LinearLayout t = new LinearLayout(this);
      t.setOrientation(LinearLayout.VERTICAL);
      t.setGravity(Gravity.CENTER_HORIZONTAL);
      t.setMinimumHeight(Ui.dp(64));
      View ind = new View(this);
      ind.setBackground(Ui.rect(on ? Ui.GOLD : Color.TRANSPARENT, 2, 0, 0));
      t.addView(ind, new LinearLayout.LayoutParams(Ui.dp(32), Ui.dp(3)));
      android.widget.ImageView ic = Ui.icon(this, icons[i], 24, col);
      LinearLayout.LayoutParams icl = new LinearLayout.LayoutParams(Ui.dp(24), Ui.dp(24));
      icl.topMargin = Ui.dp(9);
      t.addView(ic, icl);
      TextView tx = Ui.ui(this, labels[i], 12, col, on);
      tx.setGravity(Gravity.CENTER);
      LinearLayout.LayoutParams tl = new LinearLayout.LayoutParams(-2, -2);
      tl.topMargin = Ui.dp(3);
      t.addView(tx, tl);
      t.setClickable(true);
      t.setOnClickListener(v -> {
        if (tab == k) return;
        tab = k;
        hideKeyboard();
        showShell();
      });
      Ui.press(t);
      nav.addView(t, new LinearLayout.LayoutParams(0, Ui.dp(64), 1f));
    }
    return nav;
  }

  void hideKeyboard() {
    InputMethodManager imm = (InputMethodManager) getSystemService(INPUT_METHOD_SERVICE);
    imm.hideSoftInputFromWindow(host.getWindowToken(), 0);
  }

  /** Emerald top bar with a title in Amiri and optional round buttons. */
  LinearLayout header(String title, boolean home) {
    LinearLayout h = new LinearLayout(this);
    h.setGravity(Gravity.CENTER_VERTICAL);
    h.setBackground(Ui.topBarBg());
    h.setElevation(Ui.dp(4));
    h.setPadding(Ui.dp(16), Ui.dp(10), Ui.dp(16), Ui.dp(10));
    h.setMinimumHeight(Ui.dp(64));
    if (home && searching) {
      final EditText e = new EditText(this);
      e.setHint("ابحث باسم السورة أو رقمها");
      e.setHintTextColor(Ui.onBarSub());
      e.setTextColor(Ui.onBar());
      e.setTypeface(Typeface.DEFAULT);
      e.setTextSize(16);
      e.setSingleLine();
      e.setTextDirection(View.TEXT_DIRECTION_RTL);
      e.setGravity(Gravity.START | Gravity.CENTER_VERTICAL);
      e.setText(query);
      e.setBackground(Ui.rect(Ui.withAlpha(Ui.WHITE, 0.12f), 24, 0, 0));
      e.setPadding(Ui.dp(18), Ui.dp(10), Ui.dp(18), Ui.dp(10));
      e.setMinHeight(Ui.dp(48));
      e.addTextChangedListener(new TextWatcher() {
        public void beforeTextChanged(CharSequence s, int a, int b, int c) { }
        public void onTextChanged(CharSequence s, int a, int b, int c) { }
        public void afterTextChanged(Editable s) { query = s.toString(); refreshList(); }
      });
      h.addView(e, new LinearLayout.LayoutParams(0, -2, 1f));
      TextView x = Ui.button(this, "إلغاء", Ui.PRIMARY, Ui.ON_PRIMARY);
      x.setPadding(Ui.dp(20), Ui.dp(8), Ui.dp(20), Ui.dp(8));
      LinearLayout.LayoutParams xl = new LinearLayout.LayoutParams(-2, Ui.dp(48));
      xl.setMarginStart(Ui.dp(10));
      x.setOnClickListener(v -> { hideKeyboard(); searching = false; query = ""; crossfade(this::refresh); });
      h.addView(x, xl);
      e.setSelection(e.getText().length());
      e.requestFocus();
      e.postDelayed(() -> {
        InputMethodManager imm = (InputMethodManager) getSystemService(INPUT_METHOD_SERVICE);
        imm.showSoftInput(e, InputMethodManager.SHOW_IMPLICIT);
      }, 300);
      return h;
    }
    TextView t = Ui.tv(this, title, 26, Ui.onBar(), true);
    h.addView(t, new LinearLayout.LayoutParams(0, -2, 1f));
    if (home) {
      android.widget.FrameLayout th = Ui.barButton(this, Ui.dark ? R.drawable.ic_sun : R.drawable.ic_moon, 44);
      th.setOnLongClickListener(v -> { Ui.toast(this, Ui.dark ? "الوضع الفاتح" : "الوضع الداكن"); return true; });
      th.setContentDescription(Ui.dark ? "الوضع الفاتح" : "الوضع الداكن");
      th.setOnClickListener(v -> crossfade(() -> { Ui.dark = !Ui.dark; store.setDark(Ui.dark); refresh(); }));
      h.addView(th);
      android.widget.FrameLayout se = Ui.barButton(this, R.drawable.ic_search, 44);
      se.setOnLongClickListener(v -> { Ui.toast(this, "بحث"); return true; });
      se.setContentDescription("بحث");
      LinearLayout.LayoutParams sl = new LinearLayout.LayoutParams(Ui.dp(44), Ui.dp(44));
      sl.setMarginStart(Ui.dp(8));
      se.setOnClickListener(v -> crossfade(() -> { searching = true; refresh(); }));
      h.addView(se, sl);
    }
    return h;
  }

  /** Header with a back button on the start side. */
  LinearLayout backHeader(String title, Runnable back) {
    LinearLayout h = new LinearLayout(this);
    h.setGravity(Gravity.CENTER_VERTICAL);
    h.setBackground(Ui.topBarBg());
    h.setElevation(Ui.dp(4));
    h.setPadding(Ui.dp(16), Ui.dp(10), Ui.dp(16), Ui.dp(10));
    h.setMinimumHeight(Ui.dp(64));
    FrameLayout b = Ui.barButton(this, R.drawable.ic_back, 48);
    b.getChildAt(0).setScaleX(-1f);
    b.setContentDescription("رجوع");
    b.setOnClickListener(v -> back.run());
    h.addView(b, new LinearLayout.LayoutParams(Ui.dp(48), Ui.dp(48)));
    TextView t = Ui.tv(this, title, 24, Ui.onBar(), true);
    LinearLayout.LayoutParams tl = new LinearLayout.LayoutParams(0, -2, 1f);
    tl.setMarginStart(Ui.dp(12));
    h.addView(t, tl);
    return h;
  }

  // ---------- home ----------
  final List<TextView> chipViews = new ArrayList<>();
  HorizontalScrollView chipScroll;
  boolean verseSearch;
  List<String[]> verseResults = new ArrayList<>();
  int verseState; // 0 idle, 1 loading, 2 error, 3 done
  String verseFor = "";
  Runnable verseDebounce;
  LinearLayout emptyBox;
  TextView emptyMsg, emptyBtn;

  void buildHome() {
    if (juzOpen > 0) { buildJuzDetail(); return; }
    LinearLayout body = new LinearLayout(this);
    body.setOrientation(LinearLayout.VERTICAL);
    body.setBackgroundColor(Ui.bg());
    if (searching) {
      shellContent.addView(header("القرآن الكريم", true));
      body.addView(searchOptions());
    } else {
      shellContent.addView(homeTop());
      body.addView(sectionTiles());
    }
    body.addView(chipsRow());
    listView = newList();
    listView.setAdapter(new BaseAdapter() {
      public int getCount() { return rows.size(); }
      public Object getItem(int i) { return null; }
      public long getItemId(int i) { return i; }
      public View getView(int i, View c, ViewGroup p) {
        Object o = rows.get(i);
        if (o instanceof Integer) return surahRow((Integer) o);
        if (o instanceof String[]) return verseRow((String[]) o);
        int[] x = (int[]) o;
        return x.length == 2 ? bookmarkRow(x) : juzRow(x);
      }
    });
    FrameLayout lf = new FrameLayout(this);
    lf.addView(listView, new FrameLayout.LayoutParams(-1, -1));
    emptyBox = new LinearLayout(this);
    emptyBox.setOrientation(LinearLayout.VERTICAL);
    emptyBox.setGravity(Gravity.CENTER);
    emptyBox.setVisibility(View.GONE);
    emptyBox.addView(Ui.icon(this, R.drawable.ic_search, 64, Ui.sub()), new LinearLayout.LayoutParams(Ui.dp(64), Ui.dp(64)));
    emptyMsg = Ui.ui(this, "لا توجد نتائج", 18, Ui.sub(), true);
    emptyMsg.setGravity(Gravity.CENTER);
    emptyMsg.setPadding(Ui.dp(24), Ui.dp(12), Ui.dp(24), 0);
    emptyBox.addView(emptyMsg);
    emptyBtn = Ui.button(this, "مسح البحث", Ui.PRIMARY, Ui.ON_PRIMARY);
    emptyBtn.setOnClickListener(v -> {
      if (!query.isEmpty()) query = ""; else filter = 0;
      verseSearch = false;
      refresh();
    });
    LinearLayout.LayoutParams ebl = new LinearLayout.LayoutParams(-2, Ui.dp(48));
    ebl.topMargin = Ui.dp(16);
    emptyBox.addView(emptyBtn, ebl);
    lf.addView(emptyBox, new FrameLayout.LayoutParams(-1, -1));
    body.addView(lf, new LinearLayout.LayoutParams(-1, 0, 1f));
    shellContent.addView(body, new LinearLayout.LayoutParams(-1, 0, 1f));
    refreshList();
  }

  ListView newList() {
    ListView lv = Ui.quiet(new ListView(this));
    lv.setDivider(null);
    lv.setSelector(new android.graphics.drawable.ColorDrawable(Color.TRANSPARENT));
    lv.setClipToPadding(false);
    lv.setPadding(0, Ui.dp(8), 0, Ui.dp(24));
    lv.setBackgroundColor(Ui.bg());
    return lv;
  }

  View searchOptions() {
    LinearLayout r = new LinearLayout(this);
    r.setPadding(Ui.dp(16), Ui.dp(8), Ui.dp(16), 0);
    final TextView t = Ui.ui(this, "بحث في الآيات", 14, verseSearch ? Ui.ON_GOLD : Ui.text(), true);
    t.setGravity(Gravity.CENTER);
    t.setBackground(Ui.rect(verseSearch ? Ui.GOLD : Ui.chip(), 20, verseSearch ? 0 : Ui.cardBorder(), 1));
    t.setPadding(Ui.dp(18), 0, Ui.dp(18), 0);
    t.setClickable(true);
    t.setOnClickListener(v -> { verseSearch = !verseSearch; verseState = 0; refresh(); });
    Ui.press(t);
    r.addView(t, new LinearLayout.LayoutParams(-2, Ui.dp(40)));
    return r;
  }

  String[] chipNames() { return new String[] {"جميع السور", "مكية", "مدنية", "الأجزاء", "العلامات"}; }

  int[] chipCounts() {
    int mk = 0;
    for (int i = 0; i < 114; i++) if (Surahs.MAKKI[i]) mk++;
    return new int[] {114, mk, 114 - mk, 30, store.bookmarks().size()};
  }

  void styleChips() {
    String[] nm = chipNames();
    int[] ct = chipCounts();
    for (int i = 0; i < chipViews.size(); i++) {
      TextView c = chipViews.get(i);
      boolean on = filter == i;
      c.setText(nm[i] + " (" + Arabic.toAr(ct[i]) + ")");
      c.setTextColor(on ? Ui.ON_GOLD : Ui.text());
      c.setBackground(Ui.rect(on ? Ui.GOLD : Ui.chip(), 20, on ? 0 : Ui.cardBorder(), 1));
    }
  }

  void showActiveChip() {
    if (chipScroll == null || chipViews.isEmpty()) return;
    final TextView c = chipViews.get(filter);
    chipScroll.post(() -> {
      if (filter == 0) chipScroll.fullScroll(View.FOCUS_RIGHT);
      else c.requestRectangleOnScreen(new android.graphics.Rect(0, 0, c.getWidth(), c.getHeight()), false);
    });
  }

  void setFilter(int k) {
    filter = k;
    styleChips();
    showActiveChip();
    listView.animate().alpha(0f).setDuration(75).withEndAction(() -> {
      refreshList();
      listView.setSelection(0);
      listView.animate().alpha(1f).setDuration(75).start();
    }).start();
  }

  View chipsRow() {
    chipViews.clear();
    HorizontalScrollView sv = Screens.chipScroller(this);
    chipScroll = sv;
    LinearLayout row = new LinearLayout(this);
    row.setGravity(Gravity.CENTER_VERTICAL);
    row.setPadding(Ui.dp(16), Ui.dp(4), Ui.dp(16), Ui.dp(4));
    for (int i = 0; i < 5; i++) {
      final int k = i;
      TextView c = Ui.ui(this, "", 14, Ui.text(), true);
      c.setGravity(Gravity.CENTER);
      c.setPadding(Ui.dp(18), 0, Ui.dp(18), 0);
      c.setClickable(true);
      c.setOnClickListener(v -> { if (filter != k) setFilter(k); });
      Ui.press(c);
      chipViews.add(c);
      LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-2, Ui.dp(44));
      lp.setMarginEnd(Ui.dp(8));
      row.addView(c, lp);
    }
    styleChips();
    sv.addView(row);
    showActiveChip();
    return sv;
  }

  void runVerseSearch(final String q) {
    verseFor = q;
    verseState = 1;
    io.execute(() -> {
      try {
        final List<String[]> r = api.search(q);
        ui.post(() -> { if (q.equals(verseFor) && verseSearch) { verseResults = r; verseState = 3; refreshList(); } });
      } catch (Exception e) {
        ui.post(() -> { if (q.equals(verseFor) && verseSearch) { verseState = 2; refreshList(); } });
      }
    });
  }

  void refreshList() {
    rows.clear();
    String q = Arabic.normalize(query);
    String msg = "لا توجد نتائج";
    boolean btn = true;
    if (searching && verseSearch) {
      String raw = query.trim();
      if (raw.length() < 2) { verseState = 0; verseResults = new ArrayList<>(); msg = "اكتب كلمتين على الأقل للبحث في نص الآيات"; btn = false; }
      else if (!raw.equals(verseFor) || verseState == 0) {
        verseResults = new ArrayList<>();
        if (verseDebounce != null) ui.removeCallbacks(verseDebounce);
        final String fq = raw;
        verseState = 1;
        verseFor = "";
        verseDebounce = () -> runVerseSearch(fq);
        ui.postDelayed(verseDebounce, 450);
        msg = "جارٍ البحث…"; btn = false;
      } else if (verseState == 1) { msg = "جارٍ البحث…"; btn = false; }
      else if (verseState == 2) { msg = "تعذّر البحث، تحقق من اتصالك بالإنترنت"; btn = false; }
      else rows.addAll(verseResults);
    } else if (filter == 4) {
      rows.addAll(store.bookmarks());
      if (rows.isEmpty()) { msg = "لا توجد علامات بعد. اضغط على أيقونة العلامة في بطاقة أي آية."; btn = false; }
    } else if (filter == 3) {
      for (int j = 1; j <= 30; j++) {
        int sn = Api.JUZ_SURAH[j - 1];
        String nm = Surahs.NAMES[sn - 1];
        if (q.isEmpty() || Arabic.normalize("الجزء " + j).contains(q) || String.valueOf(j).equals(q) || Arabic.normalize(nm).contains(q)) rows.add(new int[] {j, sn, Api.JUZ_AYAH[j - 1]});
      }
    } else {
      for (int i = 1; i <= 114; i++) {
        if (filter == 1 && !Surahs.MAKKI[i - 1]) continue;
        if (filter == 2 && Surahs.MAKKI[i - 1]) continue;
        if (q.isEmpty() || Arabic.normalize("سورة " + Surahs.NAMES[i - 1]).contains(q) || Arabic.normalize(Surahs.NAMES[i - 1]).contains(q) || String.valueOf(i).equals(q)) rows.add(i);
      }
    }
    ((BaseAdapter) listView.getAdapter()).notifyDataSetChanged();
    emptyMsg.setText(msg);
    emptyBtn.setVisibility(btn ? View.VISIBLE : View.GONE);
    emptyBox.setVisibility(rows.isEmpty() ? View.VISIBLE : View.GONE);
  }

  View continueCard() {
    final int[] lr = store.lastRead();
    LinearLayout c = new LinearLayout(this);
    c.setOrientation(LinearLayout.VERTICAL);
    c.setBackground(Ui.heroBg());
    c.setElevation(Ui.dp(4));
    c.setPadding(Ui.dp(18), Ui.dp(16), Ui.dp(18), Ui.dp(16));
    LinearLayout top = new LinearLayout(this);
    top.setGravity(Gravity.CENTER_VERTICAL);
    LinearLayout col = new LinearLayout(this);
    col.setOrientation(LinearLayout.VERTICAL);
    col.addView(Ui.ui(this, "متابعة القراءة", 14, Ui.GOLD, true));
    TextView b = Ui.tv(this, lr == null ? "ابدأ قراءتك من سورة الفاتحة" : "سورة " + Surahs.NAMES[lr[0] - 1], lr == null ? 20 : 28, Ui.onBar(), true);
    col.addView(b);
    if (lr != null) col.addView(Ui.ui(this, "الآية " + Arabic.toAr(lr[1]) + " من " + Arabic.toAr(Surahs.AYAHS[lr[0] - 1]), 14, Ui.onBarSub(), false));
    LinearLayout.LayoutParams colLp = new LinearLayout.LayoutParams(0, -2, 1f);
    top.addView(col, colLp);
    LinearLayout go = new LinearLayout(this);
    go.setGravity(Gravity.CENTER);
    go.setBackground(Ui.rect(Ui.PRIMARY, 24, 0, 0));
    go.setPadding(Ui.dp(18), 0, Ui.dp(18), 0);
    go.addView(Ui.icon(this, R.drawable.ic_play, 22, Ui.ON_PRIMARY));
    TextView gt = Ui.ui(this, "متابعة", 16, Ui.ON_PRIMARY, true);
    gt.setGravity(Gravity.CENTER);
    gt.setPadding(Ui.dp(6), 0, 0, 0);
    go.addView(gt);
    go.setClickable(true);
    go.setOnClickListener(v -> { if (lr == null) openSurah(1, 1); else openSurah(lr[0], lr[1]); });
    Ui.press(go);
    LinearLayout.LayoutParams gol = new LinearLayout.LayoutParams(-2, Ui.dp(44));
    gol.topMargin = Ui.dp(12);
    col.addView(go, gol);
    android.widget.ImageView art = new android.widget.ImageView(this);
    art.setImageResource(R.drawable.art_quran_hero);
    top.addView(art, new LinearLayout.LayoutParams(Ui.dp(112), Ui.dp(97)));
    c.addView(top);
    if (lr != null) {
      final float[] fr = {lr[1] / (float) Surahs.AYAHS[lr[0] - 1]};
      LinearLayout pr = new LinearLayout(this);
      pr.setGravity(Gravity.CENTER_VERTICAL);
      pr.addView(Ui.progressBar(this, fr, Ui.GOLD, Ui.withAlpha(Ui.PRIMARY, 0.20f), true), new LinearLayout.LayoutParams(0, Ui.dp(4), 1f));
      TextView pt = Ui.ui(this, Arabic.toAr(lr[1]) + " من " + Arabic.toAr(Surahs.AYAHS[lr[0] - 1]), 12, Ui.onBarSub(), false);
      LinearLayout.LayoutParams ptl = new LinearLayout.LayoutParams(-2, -2);
      ptl.setMarginStart(Ui.dp(10));
      pr.addView(pt, ptl);
      LinearLayout.LayoutParams pl = new LinearLayout.LayoutParams(-1, -2);
      pl.topMargin = Ui.dp(14);
      c.addView(pr, pl);
    }
    FrameLayout w = new FrameLayout(this);
    w.setPadding(Ui.dp(16), Ui.dp(12), Ui.dp(16), Ui.dp(4));
    w.addView(c);
    return w;
  }

  /** Rounded emerald top area: greeting, theme/search buttons and the last-read card. */
  View homeTop() {
    LinearLayout t = new LinearLayout(this);
    t.setOrientation(LinearLayout.VERTICAL);
    GradientDrawable g = new GradientDrawable(GradientDrawable.Orientation.TL_BR, new int[] {Ui.EMERALD, Ui.dark ? 0xFF0A2A20 : 0xFF1B5A44});
    float r = Ui.dp(28);
    g.setCornerRadii(new float[] {0, 0, 0, 0, r, r, r, r});
    t.setBackground(g);
    t.setElevation(Ui.dp(4));
    LinearLayout h = new LinearLayout(this);
    h.setGravity(Gravity.CENTER_VERTICAL);
    h.setPadding(Ui.dp(20), Ui.dp(14), Ui.dp(16), 0);
    LinearLayout gc = new LinearLayout(this);
    gc.setOrientation(LinearLayout.VERTICAL);
    gc.addView(Ui.ui(this, "السلام عليكم", 14, Ui.GOLD, true));
    gc.addView(Ui.tv(this, "القرآن الكريم", 28, Ui.onBar(), true));
    h.addView(gc, new LinearLayout.LayoutParams(0, -2, 1f));
    android.widget.FrameLayout th = Ui.barButton(this, Ui.dark ? R.drawable.ic_sun : R.drawable.ic_moon, 44);
    th.setContentDescription(Ui.dark ? "الوضع الفاتح" : "الوضع الداكن");
    th.setOnClickListener(v -> crossfade(() -> { Ui.dark = !Ui.dark; store.setDark(Ui.dark); refresh(); }));
    h.addView(th);
    android.widget.FrameLayout se = Ui.barButton(this, R.drawable.ic_search, 44);
    se.setContentDescription("بحث");
    LinearLayout.LayoutParams sl = new LinearLayout.LayoutParams(Ui.dp(44), Ui.dp(44));
    sl.setMarginStart(Ui.dp(8));
    se.setOnClickListener(v -> crossfade(() -> { searching = true; refresh(); }));
    h.addView(se, sl);
    t.addView(h);
    View cc = continueCard();
    cc.setPadding(Ui.dp(16), Ui.dp(14), Ui.dp(16), Ui.dp(20));
    t.addView(cc);
    return t;
  }

  /** Four soft-tinted quick sections, like the "Popular" grid in the reference design. */
  View sectionTiles() {
    LinearLayout w = new LinearLayout(this);
    w.setOrientation(LinearLayout.VERTICAL);
    w.setPadding(Ui.dp(16), Ui.dp(16), Ui.dp(16), Ui.dp(4));
    w.addView(Ui.ui(this, "الأقسام", 16, Ui.text(), true));
    LinearLayout row = new LinearLayout(this);
    LinearLayout.LayoutParams rl = new LinearLayout.LayoutParams(-1, -2);
    rl.topMargin = Ui.dp(10);
    w.addView(row, rl);
    String[] names = {"السور", "الأجزاء", "العلامات", "الأذكار"};
    int[] icons = {R.drawable.ic_book, R.drawable.ic_list, R.drawable.ic_bookmark, R.drawable.ic_sparkle};
    int[] tintL = {0xFFD8EFE2, 0xFFFBE7DC, 0xFFFFF1C9, 0xFFE3E0F7};
    int[] tintD = {0xFF123A2D, 0xFF3A2A22, 0xFF3A3318, 0xFF26233F};
    int[] ink = {0xFF1F6B52, 0xFFB5562B, 0xFF8A6A00, 0xFF5A4FB0};
    int[] inkD = {0xFF74DB9D, 0xFFF0A27A, 0xFFE9C349, 0xFFB7AEF5};
    for (int i = 0; i < 4; i++) {
      final int k = i;
      LinearLayout tl = new LinearLayout(this);
      tl.setOrientation(LinearLayout.VERTICAL);
      tl.setGravity(Gravity.CENTER);
      tl.setBackground(Ui.rect(Ui.dark ? tintD[i] : tintL[i], 18, 0, 0));
      int col = Ui.dark ? inkD[i] : ink[i];
      tl.addView(Ui.icon(this, icons[i], 26, col), new LinearLayout.LayoutParams(Ui.dp(26), Ui.dp(26)));
      TextView tx = Ui.ui(this, names[i], 13, Ui.dark ? Ui.text() : 0xFF1A2E26, true);
      tx.setGravity(Gravity.CENTER);
      LinearLayout.LayoutParams txl = new LinearLayout.LayoutParams(-2, -2);
      txl.topMargin = Ui.dp(8);
      tl.addView(tx, txl);
      tl.setClickable(true);
      tl.setOnClickListener(v -> {
        if (k == 3) { tab = 1; showShell(); }
        else { int[] f = {0, 3, 4}; if (filter != f[k]) setFilter(f[k]); }
      });
      Ui.press(tl);
      LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, Ui.dp(84), 1f);
      if (i > 0) lp.setMarginStart(Ui.dp(10));
      row.addView(tl, lp);
    }
    return w;
  }

  /** Row card: press scale/dim and a 4dp nudge of the arrow. */
  View rowCard(LinearLayout r, final View arrow) {
    final float[] base = {1f};
    r.setOnTouchListener((x, e) -> {
      int ac = e.getActionMasked();
      if (ac == android.view.MotionEvent.ACTION_DOWN) { base[0] = x.getAlpha(); x.animate().scaleX(0.97f).scaleY(0.97f).alpha(base[0] * 0.92f).setDuration(90).start(); arrow.animate().translationX(-Ui.dp(4)).setDuration(100).start(); }
      else if (ac == android.view.MotionEvent.ACTION_UP || ac == android.view.MotionEvent.ACTION_CANCEL) { x.animate().scaleX(1f).scaleY(1f).alpha(base[0]).setDuration(100).start(); arrow.animate().translationX(0f).setDuration(100).start(); }
      return false;
    });
    FrameLayout w = new FrameLayout(this);
    w.setPadding(Ui.dp(16), Ui.dp(6), Ui.dp(16), Ui.dp(6));
    w.addView(r, new FrameLayout.LayoutParams(-1, Ui.dp(76)));
    return w;
  }

  View medal(String s, int sizeDp) {
    TextView num = Ui.ui(this, s, 16, Ui.goldText(), true);
    num.setTypeface(Ui.w600());
    num.setGravity(Gravity.CENTER);
    num.setIncludeFontPadding(false);
    num.setBackground(Ui.rect(Ui.medallion(), sizeDp * 0.32f, Ui.withAlpha(Ui.GOLD_LINE, 0.55f), 1));
    num.setLayoutParams(new LinearLayout.LayoutParams(Ui.dp(sizeDp), Ui.dp(sizeDp)));
    return num;
  }

  View surahRow(final int n) {
    LinearLayout r = new LinearLayout(this);
    r.setGravity(Gravity.CENTER_VERTICAL);
    r.setBackground(Ui.cardBg());
    r.setElevation(Ui.dp(Ui.dark ? 2 : 0));
    r.setPadding(Ui.dp(14), Ui.dp(12), Ui.dp(14), Ui.dp(12));
    r.addView(medal(Arabic.toAr(n), 46));
    LinearLayout col = new LinearLayout(this);
    col.setOrientation(LinearLayout.VERTICAL);
    col.setGravity(Gravity.CENTER_VERTICAL);
    col.addView(Ui.tv(this, "سورة " + Surahs.NAMES[n - 1], 22, Ui.text(), true));
    col.addView(Ui.ui(this, Arabic.ayahCount(Surahs.AYAHS[n - 1]), 14, Ui.sub(), false));
    LinearLayout.LayoutParams cl = new LinearLayout.LayoutParams(0, -2, 1f);
    cl.setMarginStart(Ui.dp(14));
    r.addView(col, cl);
    r.addView(Ui.badge(this, Surahs.MAKKI[n - 1] ? "مكية" : "مدنية"));
    LinearLayout.LayoutParams il = new LinearLayout.LayoutParams(Ui.dp(24), Ui.dp(24));
    il.setMarginStart(Ui.dp(10));
    View chev = Ui.icon(this, R.drawable.ic_chevron, 24, Ui.sub());
    r.addView(chev, il);
    r.setClickable(true);
    r.setOnClickListener(v -> {
      hideKeyboard();
      int[] lr = store.lastRead();
      openSurah(n, (lr != null && lr[0] == n) ? lr[1] : 1);
    });
    return rowCard(r, chev);
  }

  View juzRow(final int[] j) {
    LinearLayout r = new LinearLayout(this);
    r.setGravity(Gravity.CENTER_VERTICAL);
    r.setBackground(Ui.cardBg());
    r.setElevation(Ui.dp(Ui.dark ? 2 : 0));
    r.setPadding(Ui.dp(14), Ui.dp(12), Ui.dp(14), Ui.dp(12));
    r.addView(medal(Arabic.toAr(j[0]), 46));
    LinearLayout col = new LinearLayout(this);
    col.setOrientation(LinearLayout.VERTICAL);
    col.setGravity(Gravity.CENTER_VERTICAL);
    col.addView(Ui.tv(this, "الجزء " + Arabic.toAr(j[0]), 22, Ui.text(), true));
    col.addView(Ui.ui(this, "يبدأ من سورة " + Surahs.NAMES[j[1] - 1] + " · الآية " + Arabic.toAr(j[2]), 14, Ui.sub(), false));
    LinearLayout.LayoutParams cl = new LinearLayout.LayoutParams(0, -2, 1f);
    cl.setMarginStart(Ui.dp(14));
    r.addView(col, cl);
    LinearLayout.LayoutParams il = new LinearLayout.LayoutParams(Ui.dp(24), Ui.dp(24));
    il.setMarginStart(Ui.dp(10));
    View chev = Ui.icon(this, R.drawable.ic_chevron, 24, Ui.sub());
    r.addView(chev, il);
    r.setClickable(true);
    r.setOnClickListener(v -> { hideKeyboard(); juzOpen = j[0]; juzState = 0; juzData = null; refresh(); });
    return rowCard(r, chev);
  }

  View bookmarkRow(final int[] b) {
    LinearLayout r = new LinearLayout(this);
    r.setGravity(Gravity.CENTER_VERTICAL);
    r.setBackground(Ui.cardBg());
    r.setPadding(Ui.dp(14), Ui.dp(12), Ui.dp(14), Ui.dp(12));
    r.addView(medal(Arabic.toAr(b[1]), 46));
    LinearLayout col = new LinearLayout(this);
    col.setOrientation(LinearLayout.VERTICAL);
    col.setGravity(Gravity.CENTER_VERTICAL);
    col.addView(Ui.tv(this, "سورة " + Surahs.NAMES[b[0] - 1], 22, Ui.text(), true));
    col.addView(Ui.ui(this, "الآية " + Arabic.toAr(b[1]) + " من " + Arabic.toAr(Surahs.AYAHS[b[0] - 1]), 14, Ui.sub(), false));
    LinearLayout.LayoutParams cl = new LinearLayout.LayoutParams(0, -2, 1f);
    cl.setMarginStart(Ui.dp(14));
    r.addView(col, cl);
    r.addView(Ui.icon(this, R.drawable.ic_bookmark_on, 22, Ui.GOLD), new LinearLayout.LayoutParams(Ui.dp(22), Ui.dp(22)));
    LinearLayout.LayoutParams il = new LinearLayout.LayoutParams(Ui.dp(24), Ui.dp(24));
    il.setMarginStart(Ui.dp(10));
    View chev = Ui.icon(this, R.drawable.ic_chevron, 24, Ui.sub());
    r.addView(chev, il);
    r.setClickable(true);
    r.setOnClickListener(v -> openSurah(b[0], b[1]));
    return rowCard(r, chev);
  }

  /** Verse search result: the ayah text, then surah name and ayah number. */
  View verseRow(final String[] v) {
    final int sn = Integer.parseInt(v[0]), an = Integer.parseInt(v[1]);
    LinearLayout r = new LinearLayout(this);
    r.setOrientation(LinearLayout.VERTICAL);
    r.setBackground(Ui.cardBg());
    r.setPadding(Ui.dp(16), Ui.dp(12), Ui.dp(16), Ui.dp(12));
    TextView t = Ui.tv(this, v[2], 20, Ui.ayahText(), false);
    t.setGravity(Gravity.START);
    t.setMaxLines(3);
    t.setEllipsize(android.text.TextUtils.TruncateAt.END);
    r.addView(t);
    TextView s = Ui.ui(this, "سورة " + Surahs.NAMES[sn - 1] + " · الآية " + Arabic.toAr(an), 14, Ui.goldText(), true);
    s.setPadding(0, Ui.dp(6), 0, 0);
    r.addView(s);
    r.setClickable(true);
    r.setOnClickListener(x -> { hideKeyboard(); openSurah(sn, an); });
    Ui.press(r);
    FrameLayout w = new FrameLayout(this);
    w.setPadding(Ui.dp(16), Ui.dp(6), Ui.dp(16), Ui.dp(6));
    w.addView(r);
    return w;
  }

  // ---------- juz detail ----------
  /** 0 loading, 1 ready, 2 error. */
  int juzState;
  List<String[]> juzData;

  void buildJuzDetail() {
    final int n = juzOpen;
    shellContent.addView(backHeader("الجزء " + Arabic.toAr(n), () -> { juzOpen = 0; showShell(); }));
    FrameLayout f = new FrameLayout(this);
    f.setBackgroundColor(Ui.bg());
    shellContent.addView(f, new LinearLayout.LayoutParams(-1, 0, 1f));
    if (juzState == 1 && juzData != null) {
      final List<Object> items = new ArrayList<>();
      int last = -1;
      for (String[] a : juzData) {
        int sn = Integer.parseInt(a[0]);
        if (sn != last) { items.add(Integer.valueOf(sn)); last = sn; }
        items.add(a);
      }
      ListView lv = newList();
      lv.setAdapter(new BaseAdapter() {
        public int getCount() { return items.size(); }
        public Object getItem(int i) { return null; }
        public long getItemId(int i) { return i; }
        public View getView(int i, View c, ViewGroup p) {
          Object o = items.get(i);
          return o instanceof Integer ? juzSurahHeader((Integer) o) : juzAyahRow((String[]) o);
        }
      });
      f.addView(lv, new FrameLayout.LayoutParams(-1, -1));
      return;
    }
    if (juzState == 2) {
      LinearLayout box = new LinearLayout(this);
      box.setOrientation(LinearLayout.VERTICAL);
      box.setGravity(Gravity.CENTER);
      TextView m = Ui.ui(this, "تعذّر تحميل الجزء، تحقق من اتصالك بالإنترنت", 18, Ui.text(), true);
      m.setGravity(Gravity.CENTER);
      box.addView(m);
      TextView retry = Ui.button(this, "إعادة المحاولة", Ui.PRIMARY, Ui.ON_PRIMARY);
      LinearLayout.LayoutParams rl = new LinearLayout.LayoutParams(-2, Ui.dp(52));
      rl.topMargin = Ui.dp(16);
      box.addView(retry, rl);
      retry.setOnClickListener(v -> { juzState = 0; refresh(); });
      f.addView(box, new FrameLayout.LayoutParams(-1, -1));
      return;
    }
    LinearLayout lbox = new LinearLayout(this);
    lbox.setOrientation(LinearLayout.VERTICAL);
    lbox.setGravity(Gravity.CENTER);
    ProgressBar sp = new ProgressBar(this);
    sp.setIndeterminateTintList(android.content.res.ColorStateList.valueOf(Ui.PRIMARY));
    lbox.addView(sp, new LinearLayout.LayoutParams(Ui.dp(32), Ui.dp(32)));
    TextView lt = Ui.ui(this, "جارٍ تحميل الجزء…", 14, Ui.sub(), false);
    lt.setGravity(Gravity.CENTER);
    lt.setPadding(0, Ui.dp(8), 0, 0);
    lbox.addView(lt);
    f.addView(lbox, new FrameLayout.LayoutParams(-1, -1));
    io.execute(() -> {
      try {
        final List<String[]> d = api.juz(n);
        ui.post(() -> { if (juzOpen == n && tab == 0 && surah == null) { juzData = d; juzState = 1; refresh(); } });
      } catch (Exception e) {
        ui.post(() -> { if (juzOpen == n && tab == 0 && surah == null) { juzState = 2; refresh(); } });
      }
    });
  }

  View juzSurahHeader(int sn) {
    LinearLayout r = new LinearLayout(this);
    r.setGravity(Gravity.CENTER_VERTICAL);
    r.setPadding(Ui.dp(20), Ui.dp(14), Ui.dp(20), Ui.dp(6));
    r.addView(Ui.tv(this, "سورة " + Surahs.NAMES[sn - 1], 22, Ui.goldText(), true), new LinearLayout.LayoutParams(0, -2, 1f));
    r.addView(Ui.badge(this, Surahs.MAKKI[sn - 1] ? "مكية" : "مدنية"));
    return r;
  }

  View juzAyahRow(final String[] a) {
    final int sn = Integer.parseInt(a[0]), an = Integer.parseInt(a[1]);
    LinearLayout r = new LinearLayout(this);
    r.setGravity(Gravity.CENTER_VERTICAL);
    r.setBackground(Ui.cardBg());
    r.setMinimumHeight(Ui.dp(64));
    r.setPadding(Ui.dp(12), Ui.dp(10), Ui.dp(14), Ui.dp(10));
    TextView num = Ui.ui(this, Arabic.toAr(an), 14, Ui.goldText(), true);
    num.setGravity(Gravity.CENTER);
    num.setIncludeFontPadding(false);
    num.setBackground(Ui.oval(Ui.medallion(), Ui.GOLD_LINE, 1f));
    r.addView(num, new LinearLayout.LayoutParams(Ui.dp(40), Ui.dp(40)));
    TextView t = Ui.tv(this, a[2], 20, Ui.ayahText(), false);
    t.setMaxLines(1);
    t.setEllipsize(android.text.TextUtils.TruncateAt.END);
    LinearLayout.LayoutParams tl = new LinearLayout.LayoutParams(0, -2, 1f);
    tl.setMarginStart(Ui.dp(12));
    r.addView(t, tl);
    LinearLayout.LayoutParams il = new LinearLayout.LayoutParams(Ui.dp(24), Ui.dp(24));
    il.setMarginStart(Ui.dp(8));
    r.addView(Ui.icon(this, R.drawable.ic_chevron, 24, Ui.sub()), il);
    r.setClickable(true);
    r.setOnClickListener(v -> openSurah(sn, an));
    Ui.press(r);
    FrameLayout w = new FrameLayout(this);
    w.setPadding(Ui.dp(16), Ui.dp(4), Ui.dp(16), Ui.dp(4));
    w.addView(r);
    return w;
  }

  void openSurah(int n, int ayah) { openSurah(n, ayah, false); }

  void openSurah(int n, int ayah, boolean autoplay) {
    if (surah != null) { surah.destroy(); surah = null; }
    surah = new SurahScreen(this, n, ayah, autoplay);
    set(surah.root);
    bars(Ui.barSolid());
    surah.root.setAlpha(0f);
    surah.root.setTranslationY(Ui.dp(24));
    surah.root.animate().alpha(1f).translationY(0f).setDuration(240).start();
  }

  void closeSurah() {
    if (surah != null) { surah.destroy(); surah = null; }
    showShell();
  }

  @Override public void onBackPressed() {
    if (surah != null) { if (!surah.closeSheet()) closeSurah(); }
    else if (tab == 1 && Screens.back(this)) { }
    else if (tab == 0 && juzOpen > 0) { juzOpen = 0; showShell(); }
    else if (searching) { hideKeyboard(); searching = false; query = ""; showShell(); }
    else super.onBackPressed();
  }

  @Override protected void onResume() { super.onResume(); UpdateJob.fgApp(this, true); }
  @Override protected void onPause() { UpdateJob.fgApp(this, false); super.onPause(); }

  @Override protected void onDestroy() {
    if (surah != null) surah.destroy();
    super.onDestroy();
  }
}
