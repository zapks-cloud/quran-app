package com.zaidlh.quran_app;

import java.io.InputStream;

/**
 * Mushaf page mapping. assets/pages.json is a plain JSON array of 604 ints:
 * element p-1 is the global ayah number (1..6236, uthmani numbering) that starts mushaf page p.
 * Page/ayah mapping follows the standard Madani mushaf pagination.
 */
final class Mushaf {
  static int[] starts; // starts[p-1] = global ayah number that begins page p (1-based page)

  static synchronized void load(MainActivity a) {
    if (starts != null) return;
    try {
      InputStream in = a.getAssets().open("pages.json");
      StringBuilder sb = new StringBuilder();
      byte[] buf = new byte[4096];
      int r;
      while ((r = in.read(buf)) > 0) sb.append(new String(buf, 0, r, "UTF-8"));
      in.close();
      String t = sb.toString().replace("[", "").replace("]", "").replaceAll("\\s", "");
      String[] parts = t.split(",");
      int[] s = new int[604];
      for (int i = 0; i < s.length; i++) s[i] = Integer.parseInt(parts[i]);
      starts = s;
    } catch (Exception e) {
      starts = null;
    }
  }

  /** Global ayah number (1..6236) of surah/ayah, ayah 1-based within the surah. */
  static int globalAyah(int surah, int ayah1) {
    int g = ayah1;
    for (int i = 0; i < surah - 1; i++) g += Surahs.AYAHS[i];
    return g;
  }

  /** Mushaf page (1..604) containing the given 1-based ayah; 0 when unavailable. */
  static int pageOf(int surah, int ayah1) {
    if (starts == null) return 0;
    int g = globalAyah(surah, ayah1);
    int p = 0;
    for (int i = 0; i < starts.length; i++) {
      if (starts[i] <= g) p = i + 1; else break;
    }
    return p;
  }

  static int firstPage(int surah) { return pageOf(surah, 1); }

  /** How many mushaf pages this surah appears on. */
  static int pageCount(int surah) {
    int a = pageOf(surah, 1), b = pageOf(surah, Surahs.AYAHS[surah - 1]);
    return a == 0 ? 0 : b - a + 1;
  }

  /** First (1-based) ayah index within this surah that appears on page p; -1 when absent. */
  static int firstOnPage(int surah, int p) {
    if (starts == null || p < 1 || p > 604) return -1;
    int g0 = globalAyah(surah, 1), g1 = globalAyah(surah, Surahs.AYAHS[surah - 1]);
    int next = p < 604 ? starts[p] : 6237;
    int lo = Math.max(g0, starts[p - 1]), hi = Math.min(g1, next - 1);
    if (lo > hi) return -1;
    return lo - g0 + 1;
  }

  /** Juz (1..30) containing the given 1-based ayah. */
  static int juzOf(int surah, int ayah1) {
    int j = 1;
    for (int i = 0; i < Api.JUZ_SURAH.length; i++) {
      int js = Api.JUZ_SURAH[i], ja = Api.JUZ_AYAH[i];
      if (surah > js || (surah == js && ayah1 >= ja)) j = i + 1; else break;
    }
    return j;
  }
}
