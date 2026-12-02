package com.zaidlh.quran_app;

import java.util.regex.Pattern;

final class Arabic {
  private static final Pattern MARKS = Pattern.compile("[\\u0610-\\u061A\\u064B-\\u065F\\u0670\\u06D6-\\u06ED\\u0640\\u200C-\\u200F\\uFEFF]");
  private static final String DIG = "٠١٢٣٤٥٦٧٨٩";

  /** Digit style for all app text: false = Arabic-Indic (default), true = Latin. */
  static boolean latin = false;

  /** In Latin mode, turns Arabic-Indic digits (and the Arabic decimal and percent signs) into Latin ones. */
  static String d(String s) {
    if (!latin || s == null) return s;
    boolean any = false;
    for (int i = 0; i < s.length(); i++) { char c = s.charAt(i); if ((c >= '\u0660' && c <= '\u0669') || c == '\u066B' || c == '\u066A') { any = true; break; } }
    if (!any) return s;
    StringBuilder b = new StringBuilder(s.length());
    for (int i = 0; i < s.length(); i++) {
      char c = s.charAt(i);
      if (c >= '\u0660' && c <= '\u0669') b.append((char) ('0' + (c - '\u0660')));
      else if (c == '\u066B') b.append('.');
      else if (c == '\u066A') b.append('%');
      else b.append(c);
    }
    return b.toString();
  }

  static String toAr(int n) {
    if (latin) return String.valueOf(n);
    StringBuilder b = new StringBuilder();
    for (char c : String.valueOf(n).toCharArray()) b.append(DIG.charAt(c - '0'));
    return b.toString();
  }

  static String normalize(String s) {
    String o = MARKS.matcher(s).replaceAll("");
    o = o.replaceAll("[أإآٱ]", "ا").replace('ى', 'ي').replace('ة', 'ه');
    StringBuilder b = new StringBuilder();
    for (char c : o.toCharArray()) {
      int i = DIG.indexOf(c);
      b.append(i >= 0 ? (char) ('0' + i) : c);
    }
    return b.toString().replaceAll("\\s+", " ").trim();
  }

  static String stripBasmala(String text, int surah) {
    if (surah == 1 || surah == 9) return text;
    String target = "بسماللهالرحمنالرحيم";
    int ti = 0, i = 0;
    while (i < text.length() && ti < target.length()) {
      char ch = text.charAt(i);
      if (MARKS.matcher(String.valueOf(ch)).matches() || ch == ' ') { i++; continue; }
      char c = "ٱأإآ".indexOf(ch) >= 0 ? 'ا' : ch;
      if (c != target.charAt(ti)) return text;
      ti++; i++;
    }
    if (ti < target.length()) return text;
    while (i < text.length() && (MARKS.matcher(String.valueOf(text.charAt(i))).matches() || text.charAt(i) == ' ')) i++;
    String rest = text.substring(i).trim();
    return rest.isEmpty() ? text : rest;
  }

  static String ayahCount(int n) {
    if (n == 1) return "آية واحدة";
    if (n == 2) return "آيتان";
    if (n <= 10) return toAr(n) + " آيات";
    return toAr(n) + " آية";
  }
}
