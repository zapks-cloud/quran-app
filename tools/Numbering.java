package com.zaidlh.quran_app;

import java.nio.file.*;
import java.util.*;

/**
 * Automated 114-surah numbering test (user spec, Part 1).
 * For every surah n in 1..114 it verifies, through the app's own classes and asset data:
 *  (a) displayed ayah count == Surahs.AYAHS[n-1] == number of entries in assets/quran/n.json
 *      == number of entries in assets/tajweed/n.json; and the Basmalah is not an ayah row
 *      (only Al-Fatiha's first row is the Basmalah; At-Tawbah has none).
 *  (b) on-page number markers run ١..count with no gap (toAr(k) for k=1..count, checked
 *      against an independent digit table).
 *  (c) header page = pageOf(n,1) within 1..604 and header juz = juzOf(n, first ayah on that
 *      page) within 1..30.
 * It also checks the 8 reference surahs against the Madinah mushaf values the user listed.
 * Run from the repo root: java -cp out/test com.zaidlh.quran_app.Numbering
 */
public class Numbering {
  static int bad = 0;
  static void fail(String m) { bad++; System.out.println("FAIL " + m); }

  /** Counts top-level elements of a JSON array file, skipping string contents and escapes. */
  static int jsonArrayLen(String file) throws Exception {
    String s = new String(Files.readAllBytes(Paths.get(file)), "UTF-8").trim();
    if (s.length() < 2 || s.charAt(0) != '[') { fail("not an array: " + file); return -1; }
    int depth = 1, count = 0;
    boolean inStr = false, esc = false, haveVal = false;
    for (int i = 1; i < s.length(); i++) {
      char c = s.charAt(i);
      if (inStr) { if (esc) esc = false; else if (c == '\\') esc = true; else if (c == '"') inStr = false; continue; }
      if (c == '"') { inStr = true; if (depth == 1) haveVal = true; continue; }
      if (c == '[' || c == '{') { depth++; if (depth == 2) haveVal = true; continue; }
      if (c == ']' || c == '}') { depth--; if (depth == 0) { if (haveVal) count++; break; } continue; }
      if (depth == 1) {
        if (c == ',') { count++; haveVal = false; }
        else if (!Character.isWhitespace(c)) haveVal = true; // numbers, null, true, false
      }
    }
    return count;
  }

  static String firstAyahText(String file) throws Exception {
    String s = new String(Files.readAllBytes(Paths.get(file)), "UTF-8").trim();
    int i = s.indexOf('"') + 1;
    StringBuilder b = new StringBuilder();
    while (i < s.length() && s.charAt(i) != '"') { b.append(s.charAt(i)); i++; }
    return b.toString();
  }

  public static void main(String[] x) throws Exception {
    // Independent digit table for (b): the expected Arabic-Indic rendering, built here so a
    // broken app table cannot validate itself.
    final String WANT_DIG = "٠١٢٣٤٥٦٧٨٩";
    // Load the real page-start table into Mushaf, exactly as the app does from assets.
    String t = new String(Files.readAllBytes(Paths.get("assets/pages.json")), "UTF-8")
        .replace("[", "").replace("]", "").replaceAll("\\s", "");
    String[] parts = t.split(",");
    int[] s = new int[604];
    for (int i = 0; i < s.length; i++) s[i] = Integer.parseInt(parts[i]);
    if (s.length != 604) fail("pages.json length " + s.length);
    Mushaf.starts = s;

    // (b) global digit sanity: toAr must render 1..999 with the independent table.
    for (int k = 1; k <= 999; k++) {
      StringBuilder want = new StringBuilder();
      for (char c : String.valueOf(k).toCharArray()) want.append(WANT_DIG.charAt(c - '0'));
      if (!Arabic.toAr(k).contentEquals(want)) { fail("toAr(" + k + ")=" + Arabic.toAr(k) + " want " + want); break; }
    }

    for (int n = 1; n <= 114; n++) {
      int wantCount = Surahs.AYAHS[n - 1];
      // (a) counts agree across header data, displayed text, and coloring data.
      int textLen = jsonArrayLen("assets/quran/" + n + ".json");
      int tajLen = jsonArrayLen("assets/tajweed/" + n + ".json");
      if (textLen != wantCount) fail("surah " + n + " quran.json rows " + textLen + " != AYAHS " + wantCount);
      if (tajLen != wantCount) fail("surah " + n + " tajweed.json rows " + tajLen + " != AYAHS " + wantCount);
      // Basmalah is not an ayah row except in Al-Fatiha.
      String first = Arabic.normalize(firstAyahText("assets/quran/" + n + ".json"));
      boolean isBas = first.startsWith(Arabic.normalize("بسم الله الرحمن"));
      if (n == 1 && !isBas) fail("surah 1 first row is not the Basmalah");
      if (n != 1 && isBas) fail("surah " + n + " has a Basmalah row");
      // (b) markers ١..count, no gaps (rendering uses 1-based index + toAr).
      if (textLen == wantCount) {
        if (!Arabic.toAr(1).equals("١")) fail("surah " + n + " first marker not ١");
        StringBuilder wantLast = new StringBuilder();
        for (char c : String.valueOf(wantCount).toCharArray()) wantLast.append(WANT_DIG.charAt(c - '0'));
        if (!Arabic.toAr(wantCount).contentEquals(wantLast))
          fail("surah " + n + " last marker " + Arabic.toAr(wantCount) + " want " + wantLast);
      }
      // (c) header page and juz in range.
      int pg = Mushaf.pageOf(n, 1);
      if (pg < 1 || pg > 604) fail("surah " + n + " header page " + pg);
      int fo = Mushaf.firstOnPage(n, pg);
      int jz = Mushaf.juzOf(n, Math.max(1, fo));
      if (jz < 1 || jz > 30) fail("surah " + n + " header juz " + jz);
      // every page of the surah maps to a sane juz too
      int lastPg = Mushaf.pageOf(n, wantCount);
      for (int p = pg; p <= lastPg; p++) {
        int f = Mushaf.firstOnPage(n, p);
        int j = Mushaf.juzOf(n, Math.max(1, f));
        if (j < 1 || j > 30) fail("surah " + n + " page " + p + " juz " + j);
      }
    }

    // Manual reference table (Madinah mushaf), as listed by the user:
    // surah, ayahs, first page, juz
    int[][] ref = {
      {1, 7, 1, 1}, {2, 286, 2, 1}, {18, 110, 293, 15}, {67, 30, 562, 29},
      {78, 40, 582, 30}, {111, 5, 603, 30}, {112, 4, 604, 30}, {114, 6, 604, 30},
    };
    System.out.println("\nReference surahs (count/page/juz):");
    for (int[] r : ref) {
      int n = r[0];
      int cnt = Surahs.AYAHS[n - 1];
      int pg = Mushaf.pageOf(n, 1);
      int jz = Mushaf.juzOf(n, Math.max(1, Mushaf.firstOnPage(n, pg)));
      boolean ok = cnt == r[1] && pg == r[2] && jz == r[3];
      if (!ok) fail("ref surah " + n + " got " + cnt + "/" + pg + "/" + jz + " want " + r[1] + "/" + r[2] + "/" + r[3]);
      System.out.println("  surah " + n + ": " + cnt + " ayahs, page " + pg + ", juz " + jz + (ok ? "  OK" : "  MISMATCH"));
    }
    System.out.println("\nNumbering test: " + (bad == 0 ? "ALL 114 SURAHS PASS" : bad + " FAILURES"));
    if (bad != 0) System.exit(1);
  }
}
