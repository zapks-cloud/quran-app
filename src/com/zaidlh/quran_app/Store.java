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
}
