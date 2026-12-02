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

  @Override protected void onCreate(Bundle b) {
    super.onCreate(b);
    Ui.density = getResources().getDisplayMetrics().density;
    Ui.amiri = Typeface.createFromAsset(getAssets(), "Amiri-400.ttf");
    Ui.amiriBold = Typeface.createFromAsset(getAssets(), "Amiri-700.ttf");
    store = new Store(this);
    Ui.dark = store.dark();
    try {
      android.content.pm.PackageInfo pi = getPackageManager().getPackageInfo(getPackageName(), 0);
      versionName = pi.versionName == null ? "" : pi.versionName;
      versionCode = pi.versionCode;
    } catch (Exception ignored) { }
    host = new FrameLayout(this);
    host.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
    bars(Ui.primary());
    setContentView(host);
    showSplash();
  }

  void bars(int navColor) {
    getWindow().setStatusBarColor(Ui.primary());
    getWindow().setNavigationBarColor(navColor);
    host.setBackgroundColor(Ui.primary());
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
    l.setBackgroundColor(Ui.primary());
    TextView mark = Ui.tv(this, "القرآن", 26, Ui.DEEP, true);
    mark.setGravity(Gravity.CENTER);
    mark.setBackground(Ui.rect(Ui.GOLD, 28, 0, 0));
    l.addView(mark, new LinearLayout.LayoutParams(Ui.dp(120), Ui.dp(120)));
    TextView t = Ui.tv(this, "القرآن الكريم", 34, Ui.WHITE, true);
    t.setGravity(Gravity.CENTER);
    t.setPadding(0, Ui.dp(24), 0, 0);
    l.addView(t);
    TextView s = Ui.tv(this, "اقرأ واستمع", 17, Ui.withAlpha(Ui.WHITE, 0.92f), false);
    s.setGravity(Gravity.CENTER);
    l.addView(s);
    TextView v = Ui.tv(this, versionName.isEmpty() ? "" : "الإصدار " + versionName, 13, Ui.withAlpha(Ui.WHITE, 0.8f), false);
    v.setGravity(Gravity.CENTER);
    v.setPadding(0, Ui.dp(40), 0, 0);
    l.addView(v);
    set(l);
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

  // ---------- update page ----------
  File apkFile() { File d = new File(getCacheDir(), "updates"); d.mkdirs(); return new File(d, "update.apk"); }

  void showUpdate(JSONObject info) {
    updateShowing = true;
    final boolean force = info.optBoolean("force", false);
    LinearLayout l = new LinearLayout(this);
    l.setOrientation(LinearLayout.VERTICAL);
    l.setGravity(Gravity.CENTER);
    l.setBackgroundColor(Ui.dark ? 0xFF0D1A17 : Ui.primary());
    l.setPadding(Ui.dp(28), Ui.dp(28), Ui.dp(28), Ui.dp(28));
    TextView mark = Ui.tv(this, "↓", 52, Ui.dark ? 0xFF0D1A17 : Ui.DEEP, true);
    mark.setGravity(Gravity.CENTER);
    mark.setBackground(Ui.rect(Ui.dark ? 0xFF3FBF8F : Ui.GOLD, 60, 0, 0));
    l.addView(mark, new LinearLayout.LayoutParams(Ui.dp(110), Ui.dp(110)));
    TextView t = Ui.tv(this, "تحديث جديد متاح", 28, Ui.dark ? 0xFFEAF5F0 : Ui.WHITE, true);
    t.setGravity(Gravity.CENTER);
    t.setPadding(0, Ui.dp(24), 0, Ui.dp(6));
    l.addView(t);
    String vn = info.optString("versionName", "");
    TextView s = Ui.tv(this, vn.isEmpty() ? "يتوفر إصدار أحدث من التطبيق" : "الإصدار " + vn + " متاح" + (versionName.isEmpty() ? "" : " (إصدارك الحالي " + versionName + ")"), 16, Ui.dark ? 0xFF3FBF8F : Ui.withAlpha(Ui.WHITE, 0.92f), false);
    s.setGravity(Gravity.CENTER);
    l.addView(s);
    String notes = info.optString("notes", "");
    if (!notes.isEmpty()) {
      TextView n = Ui.tv(this, notes, 15, Ui.dark ? Ui.withAlpha(Ui.WHITE, 0.80f) : Ui.WHITE, false);
      n.setGravity(Gravity.START);
      n.setBackground(Ui.dark ? Ui.rect(0xFF15251F, 14, Ui.withAlpha(0xFF3FBF8F, 0.20f), 1) : Ui.rect(Ui.withAlpha(Ui.WHITE, 0.14f), 14, 0, 0));
      n.setPadding(Ui.dp(16), Ui.dp(12), Ui.dp(16), Ui.dp(12));
      LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
      lp.topMargin = Ui.dp(20);
      l.addView(n, lp);
    }
    final ProgressBar pb = new ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal);
    pb.setMax(100);
    pb.setProgressTintList(android.content.res.ColorStateList.valueOf(Ui.dark ? 0xFF3FBF8F : Ui.CHIP));
    pb.setProgressBackgroundTintList(android.content.res.ColorStateList.valueOf(Ui.withAlpha(Ui.WHITE, 0.25f)));
    pb.setVisibility(View.GONE);
    LinearLayout.LayoutParams plp = new LinearLayout.LayoutParams(-1, Ui.dp(10));
    plp.topMargin = Ui.dp(24);
    l.addView(pb, plp);
    final TextView msg = Ui.tv(this, "", 15, Ui.dark ? 0xFFEAF5F0 : Ui.WHITE, false);
    msg.setGravity(Gravity.CENTER);
    msg.setPadding(0, Ui.dp(10), 0, 0);
    l.addView(msg);
    final TextView btn = Ui.dark ? Ui.button(this, "تحديث الآن", 0xFF3FBF8F, 0xFF0D1A17) : Ui.button(this, "تحديث الآن", Ui.CHIP, Ui.DEEP);
    LinearLayout.LayoutParams blp = new LinearLayout.LayoutParams(-1, -2);
    blp.topMargin = Ui.dp(24);
    l.addView(btn, blp);
    if (!force) {
      TextView later = Ui.tv(this, "لاحقاً", 16, Ui.dark ? 0xFF3FBF8F : Ui.withAlpha(Ui.WHITE, 0.92f), true);
      later.setMinHeight(Ui.dp(48));
      later.setClickable(true);
      later.setGravity(Gravity.CENTER);
      later.setPadding(Ui.dp(16), Ui.dp(14), Ui.dp(16), Ui.dp(14));
      later.setOnClickListener(v -> { updateShowing = false; showShell(); });
      l.addView(later);
    }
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
    set(l);
    if (Ui.dark) { getWindow().setStatusBarColor(0xFF0D1A17); getWindow().setNavigationBarColor(0xFF0D1A17); host.setBackgroundColor(0xFF0D1A17); }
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
  List<Integer> shown = new ArrayList<>();
  TextView noResultsView;

  /** Fade out, rebuild, fade in (theme toggle, search open). */
  void crossfade(Runnable rebuild) {
    host.animate().alpha(0f).setDuration(110).withEndAction(() -> {
      rebuild.run();
      host.setAlpha(0f);
      host.animate().alpha(1f).setDuration(200).start();
    }).start();
  }

  void showShell() {
    updateShowing = false;
    LinearLayout root = new LinearLayout(this);
    root.setOrientation(LinearLayout.VERTICAL);
    root.setBackgroundColor(Ui.bg());
    shellContent = new LinearLayout(this);
    shellContent.setOrientation(LinearLayout.VERTICAL);
    root.addView(shellContent, new LinearLayout.LayoutParams(-1, 0, 1f));
    navRow = buildNav(tab, false);
    root.addView(navRow);
    set(root);
    bars(Ui.card());
    if (tab != 1) Screens.openCat = -1;
    if (tab == 0) buildHome(); else if (tab == 1) Screens.adhkar(this); else Screens.settings(this);
  }

  LinearLayout buildNav(int selected, boolean fromSurah) {
    LinearLayout nav = new LinearLayout(this);
    nav.setBackgroundColor(Ui.card());
    nav.setElevation(Ui.dp(8));
    String[] labels = {"القرآن", "الأذكار", "الإعدادات"};
    int[] icons = {R.drawable.ic_book, R.drawable.ic_sparkle, R.drawable.ic_settings};
    for (int i = 0; i < 3; i++) {
      final int k = i;
      boolean on = i == selected;
      int col = Ui.dark ? (on ? Ui.accent() : Ui.withAlpha(Ui.WHITE, 0.70f)) : (on ? Ui.text() : Ui.withAlpha(Ui.text(), 0.62f));
      LinearLayout t = new LinearLayout(this);
      t.setOrientation(LinearLayout.VERTICAL);
      t.setGravity(Gravity.CENTER_HORIZONTAL);
      t.setMinimumHeight(Ui.dp(64));
      View ind = new View(this);
      ind.setBackground(Ui.rect(on ? Ui.accent() : Color.TRANSPARENT, 2, 0, 0));
      LinearLayout.LayoutParams il = new LinearLayout.LayoutParams(Ui.dp(Ui.dark ? 40 : 32), Ui.dp(Ui.dark ? 4 : 3));
      t.addView(ind, il);
      android.widget.ImageView ic = Ui.icon(this, icons[i], 24, col);
      LinearLayout.LayoutParams icl = new LinearLayout.LayoutParams(Ui.dp(24), Ui.dp(24));
      icl.topMargin = Ui.dp(8);
      t.addView(ic, icl);
      TextView tx = Ui.tv(this, labels[i], 12, col, !Ui.dark || on);
      tx.setGravity(Gravity.CENTER);
      LinearLayout.LayoutParams tl = new LinearLayout.LayoutParams(-2, -2);
      tl.topMargin = Ui.dp(2);
      t.addView(tx, tl);
      t.setClickable(true);
      t.setOnClickListener(v -> {
        tab = k;
        if (fromSurah && surah != null) { surah.destroy(); surah = null; }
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

  void buildPlaceholder(String title) {
    shellContent.addView(header(title, false));
    LinearLayout c = new LinearLayout(this);
    c.setGravity(Gravity.CENTER);
    c.setOrientation(LinearLayout.VERTICAL);
    TextView t = Ui.tv(this, "قريباً", 26, Ui.text(), true);
    t.setGravity(Gravity.CENTER);
    TextView s = Ui.tv(this, "هذا القسم قيد التطوير", 16, Ui.sub(), false);
    s.setGravity(Gravity.CENTER);
    c.addView(t);
    c.addView(s);
    shellContent.addView(c, new LinearLayout.LayoutParams(-1, 0, 1f));
  }

  LinearLayout header(String title, boolean home) {
    LinearLayout h = new LinearLayout(this);
    h.setGravity(Gravity.CENTER_VERTICAL);
    h.setBackground(Ui.headerBar());
    h.setElevation(Ui.dp(4));
    h.setPadding(Ui.dp(16), Ui.dp(10), Ui.dp(16), Ui.dp(10));
    int soft = Ui.soft();
    if (home && searching) {
      final EditText e = new EditText(this);
      e.setHint("ابحث باسم السورة أو رقمها");
      e.setHintTextColor(Ui.withAlpha(Ui.WHITE, 0.8f));
      e.setTextColor(Ui.WHITE);
      e.setTypeface(Ui.amiri);
      e.setTextSize(18);
      e.setSingleLine();
      e.setTextDirection(View.TEXT_DIRECTION_RTL);
      e.setGravity(Gravity.START | Gravity.CENTER_VERTICAL);
      e.setText(query);
      e.setBackground(Ui.rect(soft, 24, 0, 0));
      e.setPadding(Ui.dp(18), Ui.dp(10), Ui.dp(18), Ui.dp(10));
      e.setMinHeight(Ui.dp(48));
      e.addTextChangedListener(new TextWatcher() {
        public void beforeTextChanged(CharSequence s, int a, int b, int c) { }
        public void onTextChanged(CharSequence s, int a, int b, int c) { }
        public void afterTextChanged(Editable s) { query = s.toString(); refreshList(); }
      });
      h.addView(e, new LinearLayout.LayoutParams(0, -2, 1f));
      TextView x = Ui.button(this, "إلغاء", Ui.CHIP, Ui.DEEP);
      x.setTextSize(16);
      x.setPadding(Ui.dp(20), Ui.dp(8), Ui.dp(20), Ui.dp(8));
      LinearLayout.LayoutParams xl = new LinearLayout.LayoutParams(-2, Ui.dp(48));
      xl.setMarginStart(Ui.dp(10));
      x.setOnClickListener(v -> { hideKeyboard(); searching = false; query = ""; crossfade(this::showShell); });
      h.addView(x, xl);
      e.setSelection(e.getText().length());
      e.requestFocus();
      e.postDelayed(() -> {
        InputMethodManager imm = (InputMethodManager) getSystemService(INPUT_METHOD_SERVICE);
        imm.showSoftInput(e, InputMethodManager.SHOW_IMPLICIT);
      }, 300);
      return h;
    }
    TextView t = Ui.tv(this, title, 26, Ui.WHITE, true);
    h.addView(t, new LinearLayout.LayoutParams(0, -2, 1f));
    if (home) {
      android.widget.FrameLayout th = Ui.roundButton(this, Ui.dark ? R.drawable.ic_sun : R.drawable.ic_moon, Ui.WHITE, soft, 48);
      th.setContentDescription(Ui.dark ? "الوضع الفاتح" : "الوضع الليلي");
      th.setOnClickListener(v -> crossfade(() -> { Ui.dark = !Ui.dark; store.setDark(Ui.dark); showShell(); }));
      h.addView(th);
      android.widget.FrameLayout se = Ui.roundButton(this, R.drawable.ic_search, Ui.WHITE, soft, 48);
      se.setContentDescription("بحث");
      LinearLayout.LayoutParams sl = new LinearLayout.LayoutParams(Ui.dp(48), Ui.dp(48));
      sl.setMarginStart(Ui.dp(8));
      se.setOnClickListener(v -> crossfade(() -> { searching = true; showShell(); }));
      h.addView(se, sl);
    }
    return h;
  }

  // ---------- home ----------
  void buildHome() {
    shellContent.addView(header("القرآن الكريم", true));
    if (!searching) shellContent.addView(continueCard());
    listView = new ListView(this);
    listView.setDivider(null);
    listView.setSelector(new android.graphics.drawable.ColorDrawable(Color.TRANSPARENT));
    listView.setClipToPadding(false);
    listView.setPadding(0, Ui.dp(6), 0, Ui.dp(10));
    listView.setBackgroundColor(Ui.bg());
    listView.setAdapter(new BaseAdapter() {
      public int getCount() { return shown.size(); }
      public Object getItem(int i) { return null; }
      public long getItemId(int i) { return i; }
      public View getView(int i, View c, ViewGroup p) { return row(shown.get(i)); }
    });
    FrameLayout lf = new FrameLayout(this);
    lf.addView(listView, new FrameLayout.LayoutParams(-1, -1));
    noResultsView = Ui.tv(this, "لا توجد نتائج", 20, Ui.sub(), true);
    noResultsView.setGravity(Gravity.CENTER);
    noResultsView.setVisibility(View.GONE);
    lf.addView(noResultsView, new FrameLayout.LayoutParams(-1, -1));
    shellContent.addView(lf, new LinearLayout.LayoutParams(-1, 0, 1f));
    refreshList();
  }

  void refreshList() {
    shown.clear();
    String q = Arabic.normalize(query);
    for (int i = 1; i <= 114; i++) {
      if (q.isEmpty() || Arabic.normalize("سورة " + Surahs.NAMES[i - 1]).contains(q) || Arabic.normalize(Surahs.NAMES[i - 1]).contains(q) || String.valueOf(i).equals(q)) shown.add(i);
    }
    ((BaseAdapter) listView.getAdapter()).notifyDataSetChanged();
    noResultsView.setVisibility(shown.isEmpty() ? View.VISIBLE : View.GONE);
  }

  View continueCard() {
    int[] lr = store.lastRead();
    LinearLayout c = new LinearLayout(this);
    c.setGravity(Gravity.CENTER_VERTICAL);
    c.setBackground(Ui.headerBg(22));
    c.setElevation(Ui.dp(4));
    c.setPadding(Ui.dp(20), Ui.dp(18), Ui.dp(18), Ui.dp(18));
    LinearLayout col = new LinearLayout(this);
    col.setOrientation(LinearLayout.VERTICAL);
    col.addView(Ui.tv(this, "متابعة القراءة", 14, Ui.dark ? Ui.CHIP : Ui.GOLD, true));
    TextView b = Ui.tv(this, lr == null ? "سورة الفاتحة" : "سورة " + Surahs.NAMES[lr[0] - 1], 26, Ui.WHITE, true);
    col.addView(b);
    col.addView(Ui.tv(this, "الآية " + Arabic.toAr(lr == null ? 1 : lr[1]), 15, Ui.withAlpha(Ui.WHITE, 0.92f), false));
    c.addView(col, new LinearLayout.LayoutParams(0, -2, 1f));
    LinearLayout go = new LinearLayout(this);
    go.setGravity(Gravity.CENTER);
    go.setBackground(Ui.rect(Ui.CHIP, 20, 0, 0));
    go.setPadding(Ui.dp(18), 0, Ui.dp(18), 0);
    go.addView(Ui.icon(this, R.drawable.ic_play, 20, Ui.DEEP));
    TextView gt = Ui.tv(this, "متابعة", 17, Ui.DEEP, true);
    gt.setGravity(Gravity.CENTER);
    gt.setPadding(Ui.dp(6), 0, 0, 0);
    go.addView(gt);
    go.setClickable(true);
    go.setOnClickListener(v -> { if (lr == null) openSurah(1, 1); else openSurah(lr[0], lr[1]); });
    Ui.press(go);
    c.addView(go, new LinearLayout.LayoutParams(-2, Ui.dp(48)));
    FrameLayout w = new FrameLayout(this);
    w.setPadding(Ui.dp(16), Ui.dp(14), Ui.dp(16), Ui.dp(8));
    w.addView(c);
    return w;
  }

  View row(int n) {
    LinearLayout r = new LinearLayout(this);
    r.setGravity(Gravity.CENTER_VERTICAL);
    r.setBackground(Ui.rect(Ui.card(), 18, Ui.border(), 1));
    r.setElevation(Ui.dp(Ui.dark ? 0 : 3));
    r.setMinimumHeight(Ui.dp(76));
    r.setPadding(Ui.dp(16), Ui.dp(12), Ui.dp(14), Ui.dp(12));
    TextView num = Ui.tv(this, Arabic.toAr(n), 17, Ui.dark ? Ui.WHITE : Ui.text(), true);
    num.setGravity(Gravity.CENTER);
    num.setIncludeFontPadding(false);
    num.setBackground(Ui.dark ? Ui.rect(Ui.mint(), 24, Ui.accent(), 2) : Ui.rect(Ui.mint(), 24, 0, 0));
    r.addView(num, new LinearLayout.LayoutParams(Ui.dp(46), Ui.dp(46)));
    LinearLayout col = new LinearLayout(this);
    col.setOrientation(LinearLayout.VERTICAL);
    col.setGravity(Gravity.CENTER_VERTICAL);
    col.addView(Ui.tv(this, "سورة " + Surahs.NAMES[n - 1], 23, Ui.text(), true));
    col.addView(Ui.tv(this, Arabic.ayahCount(Surahs.AYAHS[n - 1]) + " · " + (Surahs.MAKKI[n - 1] ? "مكية" : "مدنية"), 14, Ui.dark ? Ui.accent() : Ui.sub(), false));
    LinearLayout.LayoutParams cl = new LinearLayout.LayoutParams(0, -2, 1f);
    cl.setMarginStart(Ui.dp(16));
    r.addView(col, cl);
    r.addView(Ui.icon(this, R.drawable.ic_chevron, 24, Ui.accent()));
    r.setClickable(true);
    r.setOnClickListener(v -> {
      hideKeyboard();
      int[] lr = store.lastRead();
      openSurah(n, (lr != null && lr[0] == n) ? lr[1] : 1);
    });
    Ui.press(r);
    FrameLayout w = new FrameLayout(this);
    w.setPadding(Ui.dp(16), Ui.dp(6), Ui.dp(16), Ui.dp(6));
    w.addView(r);
    return w;
  }

  void openSurah(int n, int ayah) {
    surah = new SurahScreen(this, n, ayah);
    set(surah.root);
    bars(Ui.primary());
    surah.root.setAlpha(0f);
    surah.root.setTranslationY(Ui.dp(24));
    surah.root.animate().alpha(1f).translationY(0f).setDuration(240).start();
  }

  void closeSurah() {
    if (surah != null) { surah.destroy(); surah = null; }
    showShell();
  }

  @Override public void onBackPressed() {
    if (surah != null) closeSurah();
    else if (tab == 1 && Screens.openCat >= 0) { Screens.openCat = -1; crossfade(this::showShell); }
    else if (searching) { hideKeyboard(); searching = false; query = ""; showShell(); }
    else super.onBackPressed();
  }

  @Override protected void onDestroy() {
    if (surah != null) surah.destroy();
    super.onDestroy();
  }
}
