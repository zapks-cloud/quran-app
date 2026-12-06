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
    0xFF026DB3, 0xFF0E7C6B, 0xFF7A3DB8, 0xFFA03A6E, // n,p,o,m madds: four distinct hues (user spec, detailed mode)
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
    0xFF9CC0FF, 0xFF5ED4C0, 0xFFC4A0F0, 0xFFE892BE,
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

  /** Simplified mode: the 17 idents collapse into the user's six color groups. */
  static final int[] SIMP = {
    0, 0, 0,       // h,s,l -> لا يُنطق
    1, 1, 1, 1,    // n,p,o,m -> المدود
    2,             // q -> القلقلة
    3, 3,          // c,f -> الإخفاء والغنة
    4,             // w -> الإدغام
    5,             // i -> الإقلاب
    4, 4,          // a,u -> الإدغام
    4, 4,          // d,b -> الإدغام
    3,             // g -> الإخفاء والغنة
  };
  static final String[] SIMP_NAMES = {"لا يُنطق", "المدود", "القلقلة", "الإخفاء والغنة", "الإدغام", "الإقلاب"};
  static final String[] SIMP_DESC = {
    "حرف يُكتب ولا يُلفظ",
    "إطالة الصوت بحرف المد",
    "صدى خفيف عند نطق الحرف الساكن من حروف (قطب جد)",
    "نطق النون الساكنة أو التنوين بين الإظهار والإدغام مع غنة",
    "دمج النون أو الميم الساكنة في الحرف الذي بعدها",
    "قلب النون الساكنة أو التنوين ميمًا مخفاة قبل الباء",
  };
  // Verified palettes (contrast >= 4.5:1 on cream/white/dark, pairwise CIEDE2000 >= 25,
  // >= 25 from the page text color, deuteranopia/protanopia separable, far from gold and system blue).
  private static final int[] SIMP_LIGHT = {
    0xFF2E756F, 0xFF026DB3, 0xFFA82F3D, 0xFF632F80, 0xFF2B4F01, 0xFF955F00,
  };
  private static final int[] SIMP_DARK = {
    0xFF6DA09C, 0xFF9CC0FF, 0xFFEA5F68, 0xFFBF81CA, 0xFF79DA80, 0xFFE2872C,
  };

  /** Mode-aware color: simplified collapses to the six group colors. */
  static int color(int identIdx, boolean dark, boolean simplified) {
    if (!simplified) return color(identIdx, dark);
    int g = SIMP[identIdx];
    return (dark ? SIMP_DARK : SIMP_LIGHT)[g];
  }

  /** Guide grouping: section titles and the ident indexes under each, in display order. */
  static final String[] GROUP_NAMES = {
    "حروف لا تُنطق", "المدود", "القلقلة", "النون الساكنة والتنوين", "الميم الساكنة", "الغنة",
  };
  static final int[][] GROUPS = {
    {0, 1, 2}, {3, 4, 5, 6}, {7}, {9, 11, 12, 13, 14, 15}, {8, 10}, {16},
  };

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

  /** Up to max real examples (the word containing a span of this rule) as "word|surah|ayah" strings. */
  static synchronized String[] examples(Context c, int identIdx, int max) {
    java.util.ArrayList<String> out = new java.util.ArrayList<>();
    outer:
    for (int n = 1; n <= 30; n++) {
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
          String w = t.substring(s, e2).replace("﻿", "");
          if (!w.isEmpty()) {
            out.add(w + "|" + n + "|" + (k + 1) + "|" + (sp[0] - s) + "|" + sp[1]);
            if (out.size() >= max) break outer;
          }
        }
      }
    }
    return out.toArray(new String[0]);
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
