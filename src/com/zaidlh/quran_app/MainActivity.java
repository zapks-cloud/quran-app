package com.zaidlh.quran_app;

import android.app.Activity;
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
    Api.tafsirDir = new File(getFilesDir(), "tafsir");
    Ui.dark = store.dark();
    try {
      android.content.pm.PackageInfo pi = getPackageManager().getPackageInfo(getPackageName(), 0);
      versionName = pi.versionName == null ? "" : pi.versionName;
      versionCode = pi.versionCode;
    } catch (Exception ignored) { }
    host = new FrameLayout(this);
    host.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
    bars(Ui.barSolid());
    setContentView(host);
    showSplash();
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
  void showSplash() {
    LinearLayout l = new LinearLayout(this);
    l.setOrientation(LinearLayout.VERTICAL);
    l.setGravity(Gravity.CENTER);
    l.setBackgroundColor(Ui.brandBg());
    TextView mark = Ui.tv(this, "القرآن", 28, Ui.ON_GOLD, true);
    mark.setGravity(Gravity.CENTER);
    mark.setBackground(Ui.oval(Ui.GOLD, 0, 0));
    l.addView(mark, new LinearLayout.LayoutParams(Ui.dp(120), Ui.dp(120)));
    TextView t = Ui.tv(this, "القرآن الكريم", 34, Ui.onBar(), true);
    t.setGravity(Gravity.CENTER);
    t.setPadding(0, Ui.dp(24), 0, 0);
    l.addView(t);
    TextView s = Ui.ui(this, "اقرأ واستمع", 16, Ui.onBarSub(), false);
    s.setGravity(Gravity.CENTER);
    l.addView(s);
    TextView v = Ui.ui(this, versionName.isEmpty() ? "" : "الإصدار " + versionName, 14, Ui.onBarSub(), false);
    v.setGravity(Gravity.CENTER);
    v.setPadding(0, Ui.dp(40), 0, 0);
    l.addView(v);
    set(l);
    getWindow().setStatusBarColor(Ui.brandBg());
    getWindow().setNavigationBarColor(Ui.brandBg());
    final long start = System.currentTimeMillis();
    io.execute(() -> {
      JSONObject upd = null;
      try {
        JSONObject j = new JSONObject(Api.httpGet(UPDATE_URL));
        if (j.getInt("versionCode") > versionCode && j.getString("apkUrl").startsWith("https://")) upd = j;
      } catch (Exception ignored) { }
      final JSONObject u = upd;
      long wait = Math.max(0, 1600 - (System.currentTimeMillis() - start));
      ui.postDelayed(() -> { if (u != null) showUpdate(u); else showShell(); }, wait);
    });
  }

  File apkFile() { File d = new File(getCacheDir(), "updates"); d.mkdirs(); return new File(d, "update.apk"); }

  void showUpdate(JSONObject info) {
    updateShowing = true;
    final boolean force = info.optBoolean("force", false);
    LinearLayout root = new LinearLayout(this);
    root.setOrientation(LinearLayout.VERTICAL);
    android.graphics.drawable.GradientDrawable gbg = new android.graphics.drawable.GradientDrawable(
        android.graphics.drawable.GradientDrawable.Orientation.TOP_BOTTOM, new int[] {Ui.EMERALD, 0xFF0A261D, 0xFF051711});
    root.setBackground(gbg);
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
    TextView t = Ui.tv(this, "تحديث جديد متاح", 34, Ui.onBar(), true);
    t.setGravity(Gravity.CENTER);
    t.setPadding(0, Ui.dp(28), 0, Ui.dp(8));
    l.addView(t);
    String vn = info.optString("versionName", "");
    TextView s = Ui.ui(this, vn.isEmpty() ? "يتوفر إصدار أحدث من التطبيق" : "الإصدار " + vn + " متاح" + (versionName.isEmpty() ? "" : " (إصدارك الحالي " + versionName + ")"), 14, Ui.onBarSub(), false);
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
      card.setBackground(Ui.rect(Ui.withAlpha(Ui.EMERALD, 0.55f), 16, Ui.withAlpha(Ui.GOLD_LINE, 0.28f), 1));
      card.setPadding(Ui.dp(16), Ui.dp(16), Ui.dp(16), Ui.dp(12));
      LinearLayout hd = new LinearLayout(this);
      hd.setGravity(Gravity.CENTER_VERTICAL);
      hd.addView(Ui.ui(this, "أبرز التحديثات والمميزات الجديدة", 14, Ui.onBar(), true), new LinearLayout.LayoutParams(0, -2, 1f));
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
        TextView bt = Ui.ui(this, b, 14, Ui.onBar(), false);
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
    final TextView msg = Ui.ui(this, "", 14, Ui.onBar(), false);
    msg.setGravity(Gravity.CENTER);
    msg.setPadding(0, Ui.dp(8), 0, Ui.dp(8));
    bot.addView(msg);
    final TextView btn = Ui.button(this, "تحديث الآن", 0xFFD9F0E4, 0xFF033828);
    btn.setBackground(Ui.rect(0xFFD9F0E4, 16, 0, 0));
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
      TextView later = Ui.ui(this, "لاحقاً", 16, Ui.onBarSub(), true);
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
    getWindow().setStatusBarColor(Ui.EMERALD);
    getWindow().setNavigationBarColor(0xFF051711);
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
    h.setBackgroundColor(Ui.bar());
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
      android.widget.FrameLayout th = Ui.barButton(this, Ui.dark ? R.drawable.ic_sun : R.drawable.ic_moon, 48);
      th.setContentDescription(Ui.dark ? "الوضع الفاتح" : "الوضع الداكن");
      th.setOnClickListener(v -> crossfade(() -> { Ui.dark = !Ui.dark; store.setDark(Ui.dark); refresh(); }));
      h.addView(th);
      android.widget.FrameLayout se = Ui.barButton(this, R.drawable.ic_search, 48);
      se.setContentDescription("بحث");
      LinearLayout.LayoutParams sl = new LinearLayout.LayoutParams(Ui.dp(48), Ui.dp(48));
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
    h.setBackgroundColor(Ui.bar());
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
  void buildHome() {
    if (juzOpen > 0) { buildJuzDetail(); return; }
    shellContent.addView(header("القرآن الكريم", true));
    LinearLayout body = new LinearLayout(this);
    body.setOrientation(LinearLayout.VERTICAL);
    body.setBackgroundColor(Ui.bg());
    if (!searching) body.addView(continueCard());
    body.addView(chipsRow());
    listView = newList();
    listView.setAdapter(new BaseAdapter() {
      public int getCount() { return rows.size(); }
      public Object getItem(int i) { return null; }
      public long getItemId(int i) { return i; }
      public View getView(int i, View c, ViewGroup p) {
        Object o = rows.get(i);
        return o instanceof Integer ? surahRow((Integer) o) : juzRow((int[]) o);
      }
    });
    FrameLayout lf = new FrameLayout(this);
    lf.addView(listView, new FrameLayout.LayoutParams(-1, -1));
    noResultsView = Ui.ui(this, "لا توجد نتائج", 18, Ui.sub(), true);
    noResultsView.setGravity(Gravity.CENTER);
    noResultsView.setVisibility(View.GONE);
    lf.addView(noResultsView, new FrameLayout.LayoutParams(-1, -1));
    body.addView(lf, new LinearLayout.LayoutParams(-1, 0, 1f));
    shellContent.addView(body, new LinearLayout.LayoutParams(-1, 0, 1f));
    refreshList();
  }

  ListView newList() {
    ListView lv = new ListView(this);
    lv.setDivider(null);
    lv.setSelector(new android.graphics.drawable.ColorDrawable(Color.TRANSPARENT));
    lv.setClipToPadding(false);
    lv.setPadding(0, Ui.dp(8), 0, Ui.dp(16));
    lv.setBackgroundColor(Ui.bg());
    return lv;
  }

  View chipsRow() {
    HorizontalScrollView sv = new HorizontalScrollView(this);
    sv.setHorizontalScrollBarEnabled(false);
    sv.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
    LinearLayout row = new LinearLayout(this);
    row.setGravity(Gravity.CENTER_VERTICAL);
    row.setPadding(Ui.dp(16), Ui.dp(4), Ui.dp(16), Ui.dp(4));
    String[] names = {"جميع السور", "مكية", "مدنية", "الأجزاء"};
    for (int i = 0; i < names.length; i++) {
      final int k = i;
      boolean on = filter == i;
      TextView c = Ui.ui(this, names[i], 14, on ? Ui.ON_GOLD : Ui.sub(), true);
      c.setGravity(Gravity.CENTER);
      c.setBackground(Ui.rect(on ? Ui.GOLD : Ui.chip(), 20, on ? 0 : Ui.cardBorder(), 1));
      c.setPadding(Ui.dp(18), 0, Ui.dp(18), 0);
      c.setClickable(true);
      c.setOnClickListener(v -> { filter = k; refresh(); });
      Ui.press(c);
      LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-2, Ui.dp(44));
      lp.setMarginEnd(Ui.dp(8));
      row.addView(c, lp);
    }
    sv.addView(row);
    return sv;
  }

  void refreshList() {
    rows.clear();
    String q = Arabic.normalize(query);
    if (filter == 3) {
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
    noResultsView.setVisibility(rows.isEmpty() ? View.VISIBLE : View.GONE);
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
    top.addView(col, new LinearLayout.LayoutParams(0, -2, 1f));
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
    top.addView(go, new LinearLayout.LayoutParams(-2, Ui.dp(48)));
    c.addView(top);
    if (lr != null) {
      final float[] fr = {lr[1] / (float) Surahs.AYAHS[lr[0] - 1]};
      View pbv = Ui.progressBar(this, fr, Ui.GOLD, Ui.withAlpha(Ui.PRIMARY, 0.20f));
      LinearLayout.LayoutParams pl = new LinearLayout.LayoutParams(-1, Ui.dp(4));
      pl.topMargin = Ui.dp(14);
      c.addView(pbv, pl);
    }
    FrameLayout w = new FrameLayout(this);
    w.setPadding(Ui.dp(16), Ui.dp(12), Ui.dp(16), Ui.dp(4));
    w.addView(c);
    return w;
  }

  View surahRow(final int n) {
    LinearLayout r = new LinearLayout(this);
    r.setGravity(Gravity.CENTER_VERTICAL);
    r.setBackground(Ui.cardBg());
    r.setElevation(Ui.dp(Ui.dark ? 2 : 0));
    r.setMinimumHeight(Ui.dp(76));
    r.setPadding(Ui.dp(14), Ui.dp(12), Ui.dp(14), Ui.dp(12));
    TextView num = Ui.ui(this, Arabic.toAr(n), 16, Ui.goldText(), true);
    num.setGravity(Gravity.CENTER);
    num.setIncludeFontPadding(false);
    num.setBackground(Ui.oval(Ui.medallion(), Ui.GOLD_LINE, 1.5f));
    r.addView(num, new LinearLayout.LayoutParams(Ui.dp(46), Ui.dp(46)));
    LinearLayout col = new LinearLayout(this);
    col.setOrientation(LinearLayout.VERTICAL);
    col.setGravity(Gravity.CENTER_VERTICAL);
    col.addView(Ui.tv(this, "سورة " + Surahs.NAMES[n - 1], 22, Ui.text(), true));
    col.addView(Ui.ui(this, Arabic.ayahCount(Surahs.AYAHS[n - 1]), 14, Ui.sub(), false));
    LinearLayout.LayoutParams cl = new LinearLayout.LayoutParams(0, -2, 1f);
    cl.setMarginStart(Ui.dp(14));
    r.addView(col, cl);
    r.addView(Ui.pill(this, Surahs.MAKKI[n - 1] ? "مكية" : "مدنية", Ui.goldText(), Ui.withAlpha(Ui.GOLD, 0.16f)));
    LinearLayout.LayoutParams il = new LinearLayout.LayoutParams(Ui.dp(24), Ui.dp(24));
    il.setMarginStart(Ui.dp(10));
    r.addView(Ui.icon(this, R.drawable.ic_chevron, 24, Ui.sub()), il);
    r.setClickable(true);
    r.setOnClickListener(v -> {
      hideKeyboard();
      int[] lr = store.lastRead();
      openSurah(n, (lr != null && lr[0] == n) ? lr[1] : 1);
    });
    Ui.press(r);
    FrameLayout w = new FrameLayout(this);
    w.setPadding(Ui.dp(16), Ui.dp(8), Ui.dp(16), Ui.dp(8));
    w.addView(r);
    return w;
  }

  View juzRow(final int[] j) {
    LinearLayout r = new LinearLayout(this);
    r.setGravity(Gravity.CENTER_VERTICAL);
    r.setBackground(Ui.cardBg());
    r.setElevation(Ui.dp(Ui.dark ? 2 : 0));
    r.setMinimumHeight(Ui.dp(76));
    r.setPadding(Ui.dp(14), Ui.dp(12), Ui.dp(14), Ui.dp(12));
    TextView num = Ui.ui(this, Arabic.toAr(j[0]), 16, Ui.goldText(), true);
    num.setGravity(Gravity.CENTER);
    num.setIncludeFontPadding(false);
    num.setBackground(Ui.oval(Ui.medallion(), Ui.GOLD_LINE, 1.5f));
    r.addView(num, new LinearLayout.LayoutParams(Ui.dp(46), Ui.dp(46)));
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
    r.addView(Ui.icon(this, R.drawable.ic_chevron, 24, Ui.sub()), il);
    r.setClickable(true);
    r.setOnClickListener(v -> { hideKeyboard(); juzOpen = j[0]; juzState = 0; juzData = null; refresh(); });
    Ui.press(r);
    FrameLayout w = new FrameLayout(this);
    w.setPadding(Ui.dp(16), Ui.dp(8), Ui.dp(16), Ui.dp(8));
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
      TextView m = Ui.ui(this, "تعذّر تحميل الجزء", 18, Ui.text(), true);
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
    ProgressBar sp = new ProgressBar(this);
    sp.setIndeterminateTintList(android.content.res.ColorStateList.valueOf(Ui.progress()));
    f.addView(sp, new FrameLayout.LayoutParams(Ui.dp(48), Ui.dp(48), Gravity.CENTER));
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
    r.addView(Ui.pill(this, Surahs.MAKKI[sn - 1] ? "مكية" : "مدنية", Ui.goldText(), Ui.withAlpha(Ui.GOLD, 0.16f)));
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

  void openSurah(int n, int ayah) {
    surah = new SurahScreen(this, n, ayah);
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

  @Override protected void onDestroy() {
    if (surah != null) surah.destroy();
    super.onDestroy();
  }
}
