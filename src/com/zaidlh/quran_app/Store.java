package com.zaidlh.quran_app;

import android.content.Context;
import android.content.SharedPreferences;

final class Store {
  private final SharedPreferences p;
  Store(Context c) { p = c.getSharedPreferences("quran", Context.MODE_PRIVATE); }
  boolean dark() { return p.getBoolean("dark", false); }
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
}
