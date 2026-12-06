package com.zaidlh.quran_app;

import android.content.Context;
import android.content.SharedPreferences;

final class Store {
  private final SharedPreferences p;
  Store(Context c) { p = c.getSharedPreferences("quran", Context.MODE_PRIVATE); }
  boolean dark() { return p.getBoolean("dark", true); }
  void setDark(boolean v) { p.edit().putBoolean("dark", v).apply(); }
  String reciter() { return p.getString("reciter", "ar.alafasy"); }
  void setReciter(String r) { p.edit().putString("reciter", r).apply(); }
  int fontLevel() { return Math.max(0, Math.min(2, p.getInt("font", 1))); }
  void setFontLevel(int v) { p.edit().putInt("font", v).apply(); }
  float pageFitScale() { return p.getFloat("pagefit_scale", -1f); }
  String pageFitSig() { return p.getString("pagefit_sig", ""); }
  void setPageFit(String sig, float scale) { p.edit().putString("pagefit_sig", sig).putFloat("pagefit_scale", scale).apply(); }
  /** {surah, ayah} or null */
  int[] lastRead() {
    int s = p.getInt("lr_surah", 0), a = p.getInt("lr_ayah", 0);
    if (s < 1 || s > 114 || a < 1) return null;
    return new int[] {s, a};
  }
  void setLastRead(int s, int a) { p.edit().putInt("lr_surah", s).putInt("lr_ayah", a).apply(); }

  boolean vibrate() { return p.getBoolean("vibrate", true); }
  void setVibrate(boolean v) { p.edit().putBoolean("vibrate", v).apply(); }
  boolean showTafsir() { return p.getBoolean("show_tafsir", false); }
  void setShowTafsir(boolean v) { p.edit().putBoolean("show_tafsir", v).apply(); }
  String tafsirEd() { String e = p.getString("tafsir_ed", "ar.muyassar"); return e.equals("ar.jalalayn") ? e : "ar.muyassar"; }
  void setTafsirEd(String e) { p.edit().putString("tafsir_ed", e).apply(); }
  int tasbihGoal() { return p.getInt("tasbih_goal", 33); }
  void setTasbihGoal(int g) { p.edit().putInt("tasbih_goal", g).apply(); }
  int tasbihCount() { return p.getInt("tasbih_count", 0); }
  void setTasbihCount(int c) { p.edit().putInt("tasbih_count", c).apply(); }
  int tasbihPhrase() { return p.getInt("tasbih_phrase", 0); }
  void setTasbihPhrase(int c) { p.edit().putInt("tasbih_phrase", c).apply(); }
  private String day() { return new java.text.SimpleDateFormat("yyyyMMdd", java.util.Locale.US).format(new java.util.Date()); }
  /** Repetition count of one dhikr today (resets every day). */
  int dhikr(String group, int idx) { return p.getInt("d_" + day() + "_" + group + "_" + idx, 0); }
  void setDhikr(String group, int idx, int v) { p.edit().putInt("d_" + day() + "_" + group + "_" + idx, v).apply(); }
  void resetGroup(String group, int n) {
    SharedPreferences.Editor e = p.edit();
    for (int i = 0; i < n; i++) e.remove("d_" + day() + "_" + group + "_" + i);
    e.apply();
  }

  // ---- v2.2 ----
  boolean autoAdvance() { return p.getBoolean("auto_adv", false); }
  void setAutoAdvance(boolean v) { p.edit().putBoolean("auto_adv", v).apply(); }
  boolean keepScreen() { return p.getBoolean("keep_screen", false); }
  boolean pageMode() { return p.getBoolean("page_mode", false); }
  void setPageMode(boolean v) { p.edit().putBoolean("page_mode", v).apply(); }
  void setKeepScreen(boolean v) { p.edit().putBoolean("keep_screen", v).apply(); }
  boolean playerCollapsed() { return p.getBoolean("player_collapsed", false); }
  void setPlayerCollapsed(boolean v) { p.edit().putBoolean("player_collapsed", v).apply(); }
  boolean flag(String k) { return p.getBoolean("flag_" + k, false); }
  void setFlag(String k) { p.edit().putBoolean("flag_" + k, true).apply(); }

  /** Date (yyyyMMdd) of the last daily reset of today's wird; saved when the day changes. */
  void touchDay() {
    String d = day();
    if (!d.equals(p.getString("last_reset", ""))) p.edit().putString("last_reset", d).apply();
  }

  // bookmarks: "s:a:ts,s:a:ts" (ts = save time in ms; old two-part entries read as ts 0)
  java.util.List<int[]> bookmarks() {
    java.util.List<int[]> out = new java.util.ArrayList<>();
    for (long[] b : bookmarksFull()) out.add(new int[] {(int) b[0], (int) b[1]});
    return out;
  }
  /** {surah, ayah, savedAtMs}; savedAtMs is 0 for bookmarks saved before dates were recorded. */
  java.util.List<long[]> bookmarksFull() {
    java.util.List<long[]> out = new java.util.ArrayList<>();
    for (String x : p.getString("bookmarks", "").split(",")) {
      String[] q = x.split(":");
      if (q.length >= 2) {
        try {
          out.add(new long[] {Long.parseLong(q[0]), Long.parseLong(q[1]), q.length >= 3 ? Long.parseLong(q[2]) : 0L});
        } catch (Exception ignored) { }
      }
    }
    return out;
  }
  boolean isBookmarked(int s, int a) { for (int[] b : bookmarks()) if (b[0] == s && b[1] == a) return true; return false; }
  private void writeBookmarks(java.util.List<long[]> l) {
    java.util.Collections.sort(l, (x, y) -> x[0] != y[0] ? Long.compare(x[0], y[0]) : Long.compare(x[1], y[1]));
    StringBuilder b = new StringBuilder();
    for (long[] x : l) { if (b.length() > 0) b.append(','); b.append(x[0]).append(':').append(x[1]).append(':').append(x[2]); }
    p.edit().putString("bookmarks", b.toString()).apply();
  }
  boolean toggleBookmark(int s, int a) {
    java.util.List<long[]> l = bookmarksFull();
    boolean had = false;
    for (int i = 0; i < l.size(); i++) if (l.get(i)[0] == s && l.get(i)[1] == a) { l.remove(i); had = true; break; }
    if (!had) l.add(new long[] {s, a, System.currentTimeMillis()});
    writeBookmarks(l);
    return !had;
  }
  /** Re-adds a removed bookmark keeping its original date (undo). */
  void addBookmark(int s, int a, long ts) {
    if (isBookmarked(s, a)) return;
    java.util.List<long[]> l = bookmarksFull();
    l.add(new long[] {s, a, ts});
    writeBookmarks(l);
  }

  // tasbih: per dhikr counter and goal, plus today's total
  int tGoal(int i) { return p.getInt("tg_" + i, 33); }
  void setTGoal(int i, int g) { p.edit().putInt("tg_" + i, g).apply(); }
  int tCount(int i) { return p.getInt("tc_" + i, 0); }
  void setTCount(int i, int c) { p.edit().putInt("tc_" + i, c).apply(); }
  int tToday() { return p.getInt("tt_" + day(), 0); }
  void addTToday(int d) { p.edit().putInt("tt_" + day(), Math.max(0, tToday() + d)).apply(); }

  // ---- v2.5 update notification ----
  boolean updOn() { return p.getBoolean("upd_notif_on", true); }
  void setUpdOn(boolean v) { p.edit().putBoolean("upd_notif_on", v).apply(); }
  boolean keepSvc() { return p.getBoolean("keep_svc", false); }
  void setKeepSvc(boolean v) { p.edit().putBoolean("keep_svc", v).apply(); }
  boolean fullAudio() { return p.getBoolean("full_audio", true); }
  void setFullAudio(boolean v) { p.edit().putBoolean("full_audio", v).apply(); }

  // ---- v2.8 surah-page redesign ----
  /** Ask before swiping across a surah boundary in page mode (default off: swipe crosses directly). */
  boolean confirmCross() { return p.getBoolean("confirm_cross", false); }
  void setConfirmCross(boolean v) { p.edit().putBoolean("confirm_cross", v).apply(); }
  /** Page-mode line spacing: 0 tight, 1 normal, 2 wide. */
  int lineSpace() { return Math.max(0, Math.min(2, p.getInt("line_space", 1))); }
  void setLineSpace(int v) { p.edit().putInt("line_space", v).apply(); }
  /** Page-mode page background: 0 cream, 1 white, 2 dark. */
  int pageBg() { return Math.max(0, Math.min(2, p.getInt("page_bg", 0))); }
  void setPageBg(int v) { p.edit().putInt("page_bg", v).apply(); }
  /** Tajweed coloring mode: 0 simplified (six colors, default), 1 detailed (per-rule). */
  int colorMode() { return p.getInt("color_mode", 0); }
  void setColorMode(int v) { p.edit().putInt("color_mode", v).apply(); }

  // ---- tajweed coloring + user word highlights ----
  boolean tajweedOn() { return p.getBoolean("tajweed_on", false); }
  void setTajweedOn(boolean v) { p.edit().putBoolean("tajweed_on", v).apply(); }
  boolean showMyHl() { return p.getBoolean("show_my_hl", true); }
  void setShowMyHl(boolean v) { p.edit().putBoolean("show_my_hl", v).apply(); }
  String highlightsJson() { return p.getString("highlights", "[]"); }
  void setHighlightsJson(String j) { p.edit().putString("highlights", j).apply(); }

  // favorite reciters: "id,id"
  java.util.Set<String> favReciters() {
    java.util.Set<String> out = new java.util.LinkedHashSet<>();
    for (String x : p.getString("fav_reciters", "").split(",")) if (!x.isEmpty()) out.add(x);
    return out;
  }
  boolean toggleFavReciter(String id) {
    java.util.Set<String> s = favReciters();
    boolean on = !s.remove(id);
    if (on) s.add(id);
    StringBuilder b = new StringBuilder();
    for (String x : s) { if (b.length() > 0) b.append(','); b.append(x); }
    p.edit().putString("fav_reciters", b.toString()).apply();
    return on;
  }
  /** Last used reciters, most recent first, at most 3. */
  java.util.List<String> recentReciters() {
    java.util.List<String> out = new java.util.ArrayList<>();
    for (String x : p.getString("recent_reciters", "").split(",")) if (!x.isEmpty()) out.add(x);
    return out;
  }
  void pushRecentReciter(String id) {
    java.util.List<String> l = recentReciters();
    l.remove(id);
    l.add(0, id);
    while (l.size() > 3) l.remove(l.size() - 1);
    StringBuilder b = new StringBuilder();
    for (String x : l) { if (b.length() > 0) b.append(','); b.append(x); }
    p.edit().putString("recent_reciters", b.toString()).apply();
  }
  int updMin() { return p.getInt("upd_every_min", 360); }
  void setUpdMin(int m) { p.edit().putInt("upd_every_min", m).apply(); }
  int updNotified() { return p.getInt("upd_notified_vc", 0); }
  void setUpdNotified(int vc) { p.edit().putInt("upd_notified_vc", vc).apply(); }

  // ---- v2.3 reminders ----
  String today() { return day(); }
  boolean nOn(String id) { return p.getBoolean("n_" + id + "_on", false); }
  void setNOn(String id, boolean v) { p.edit().putBoolean("n_" + id + "_on", v).apply(); }
  int nHour(String id, int def) { return p.getInt("n_" + id + "_h", def); }
  int nMin(String id, int def) { return p.getInt("n_" + id + "_m", def); }
  void setNTime(String id, int h, int m) { p.edit().putInt("n_" + id + "_h", h).putInt("n_" + id + "_m", m).apply(); }
  boolean nDone(String id) { return p.getBoolean("n_" + id + "_done_" + day(), false); }
  void setNDone(String id) { p.edit().putBoolean("n_" + id + "_done_" + day(), true).apply(); }

  /** Clears every setting back to its default; keeps bookmarks, last-read position and adhkar/tasbih counters. */
  void resetSettings() {
    java.util.Set<String> keep = new java.util.HashSet<>(java.util.Arrays.asList("lr_surah", "lr_ayah", "bookmarks", "last_reset"));
    SharedPreferences.Editor e = p.edit();
    for (String k : p.getAll().keySet()) {
      if (keep.contains(k) || k.startsWith("tg_") || k.startsWith("tc_") || k.startsWith("tt_") || k.startsWith("d_")) continue;
      e.remove(k);
    }
    e.apply();
  }

  // ---- v2.4.1 ----
  boolean latin() { return p.getBoolean("latin_digits", false); }
  void setLatin(boolean v) { p.edit().putBoolean("latin_digits", v).apply(); }
}
