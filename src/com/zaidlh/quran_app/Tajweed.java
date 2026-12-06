package com.zaidlh.quran_app;

import android.content.Context;
import java.util.HashMap;
import org.json.JSONArray;

/** Tajweed rule coloring. Spans are precomputed offline from the quran-tajweed edition of
    api.alquran.cloud (parsed per the official alquran-tools tajweed documentation) and shipped
    as assets/tajweed/n.json after validating every ayah against the bundled quran-uthmani text
    (ayahs that fail validation ship as null = plain). Coloring is a display layer only:
    the ayah text itself is never touched. */
final class Tajweed {
  private Tajweed() { }

  /** Ident order used in the span triples (from the API markup letters). */
  static final String ID = "hslnpomqcfwiaudbg";

  // color classes per ident, contrast >= 4.5:1 on cream/white (LIGHT) and on #17120E (DARK);
  // gold #E9C349 is reserved for highlights/markers and never used here
  private static final int[] LIGHT = {
    0xFF5F6368, 0xFF5F6368, 0xFF5F6368, // h hamzat wasl, s silent, l lam shamsiyyah
    0xFF1565C0, 0xFF3949AB, 0xFF1A3E9E, 0xFF0D2B6B, // n madda 2, p madda 2/4/6, o madda 4-5, m madda 6
    0xFFC62828, // q qalaqah
    0xFFAD1457, 0xFF8E24AA, // c ikhafa shafawi, f ikhafa
    0xFF556B0F, // w idgham shafawi
    0xFF00696F, // i iqlab
    0xFF1B5E20, 0xFF00695C, // a idgham with ghunnah, u idgham without ghunnah
    0xFF6D4C41, 0xFF6D4C41, // d mutajanisayn, b mutaqaribayn
    0xFFBF360C, // g ghunnah
  };
  private static final int[] DARK = {
    0xFF9AA0A6, 0xFF9AA0A6, 0xFF9AA0A6,
    0xFF82AFFF, 0xFF9FA8DA, 0xFF8FA8F5, 0xFF8B9FF0,
    0xFFEF5350,
    0xFFF48FB1, 0xFFCE93D8,
    0xFFC0CA33,
    0xFF4DD0E1,
    0xFF81C784, 0xFF80CBC4,
    0xFFBCAAA4, 0xFFBCAAA4,
    0xFFFF8A65,
  };
  static final String[] NAMES = {
    "همزة الوصل", "حرف ساكن", "لام شمسية",
    "مد طبيعي", "مد جائز", "مد واجب", "مد لازم",
    "قلقلة",
    "إخفاء شفوي", "إخفاء",
    "إدغام شفوي",
    "إقلاب",
    "إدغام بغنة", "إدغام بغير غنة",
    "إدغام متجانسين", "إدغام متقاربين",
    "غنة",
  };
  static final String[] DESC = {
    "تُسقط ألفها عند الوصل", "حرف لا يُلفظ", "لام ال التعريف عند الحروف الشمسية",
    "حركتان", "٢ أو ٤ أو ٦ حركات", "٤ - ٥ حركات", "٦ حركات",
    "اضطراب الصوت عند سكون حروف قطب جد",
    "إخفاء الميم الساكنة عند الباء", "إخفاء النون الساكنة أو التنوين",
    "إدغام الميم الساكنة في ميم",
    "قلب النون الساكنة أو التنوين ميمًا عند الباء",
    "إدغام مع غنة", "إدغام بدون غنة",
    "حرفان من مخرج واحد", "حرفان متقاربان مخرجًا",
    "غنة النون والميم، حركتان",
  };

  static int color(int identIdx, boolean dark) { return (dark ? DARK : LIGHT)[identIdx]; }

  /** [ayah][span]{start, len, identIdx} over the bundled uthmani text; a null ayah entry
      means that ayah failed validation and shows plain. Parsed once per surah and cached. */
  private static final HashMap<Integer, int[][][]> CACHE = new HashMap<>();
  static synchronized int[][][] surah(Context c, int n) {
    int[][][] hit = CACHE.get(n);
    if (hit != null) return hit;
    int[][][] out = null;
    try {
      java.io.InputStream is = c.getAssets().open("tajweed/" + n + ".json");
      java.io.ByteArrayOutputStream bos = new java.io.ByteArrayOutputStream();
      byte[] buf = new byte[8192];
      int r;
      while ((r = is.read(buf)) > 0) bos.write(buf, 0, r);
      is.close();
      JSONArray arr = new JSONArray(new String(bos.toByteArray(), "UTF-8"));
      out = new int[arr.length()][][];
      for (int i = 0; i < arr.length(); i++) {
        JSONArray ay = arr.optJSONArray(i);
        if (ay == null) continue;
        int[][] spans = new int[ay.length()][];
        for (int j = 0; j < ay.length(); j++) {
          JSONArray sp = ay.getJSONArray(j);
          int idx = ID.indexOf(sp.getString(2).charAt(0));
          spans[j] = idx >= 0 ? new int[] {sp.getInt(0), sp.getInt(1), idx} : null;
        }
        int nn = 0;
        for (int[] s2 : spans) if (s2 != null) nn++;
        if (nn == 0) continue;
        int[][] good = new int[nn][];
        int p = 0;
        for (int[] s2 : spans) if (s2 != null) good[p++] = s2;
        out[i] = good;
      }
    } catch (Exception e) {
      android.util.Log.e("Tajweed", "load " + n, e);
    }
    CACHE.put(n, out);
    return out;
  }

  /** Bundled uthmani text of a surah (small helper so the guide sheet needs no Api instance). */
  private static final HashMap<Integer, String[]> TXT = new HashMap<>();
  static synchronized String[] text(Context c, int n) {
    String[] hit = TXT.get(n);
    if (hit != null) return hit;
    String[] out = null;
    try {
      java.io.InputStream is = c.getAssets().open("quran/" + n + ".json");
      java.io.ByteArrayOutputStream bos = new java.io.ByteArrayOutputStream();
      byte[] buf = new byte[8192];
      int r;
      while ((r = is.read(buf)) > 0) bos.write(buf, 0, r);
      is.close();
      JSONArray arr = new JSONArray(new String(bos.toByteArray(), "UTF-8"));
      out = new String[arr.length()];
      for (int i = 0; i < out.length; i++) out[i] = arr.optString(i, "");
    } catch (Exception e) {
      android.util.Log.e("Tajweed", "text " + n, e);
    }
    TXT.put(n, out);
    return out;
  }

  /** A short real example (the word containing the first span of this rule) for the guide sheet. */
  private static final HashMap<Integer, String> EX = new HashMap<>();
  static synchronized String example(Context c, int identIdx) {
    String hit = EX.get(identIdx);
    if (hit != null) return hit;
    String out = null;
    outer:
    for (int n = 1; n <= 20; n++) {
      int[][][] tg = surah(c, n);
      String[] tx = text(c, n);
      if (tg == null || tx == null) continue;
      for (int k = 0; k < tg.length; k++) {
        if (tg[k] == null || k >= tx.length) continue;
        for (int[] sp : tg[k]) {
          if (sp[2] != identIdx) continue;
          String t = tx[k];
          int s = sp[0], e2 = sp[0] + sp[1];
          if (s < 0 || e2 > t.length()) continue;
          while (s > 0 && t.charAt(s - 1) != ' ') s--;
          while (e2 < t.length() && t.charAt(e2) != ' ') e2++;
          out = t.substring(s, e2).replace("﻿", "");
          if (!out.isEmpty()) break outer;
        }
      }
    }
    EX.put(identIdx, out);
    return out;
  }
}
