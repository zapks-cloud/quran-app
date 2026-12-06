package com.zaidlh.quran_app;

import java.util.WeakHashMap;

/** Word segmentation of an ayah: words are the space-separated runs. The split depends only
    on the text itself (never on settings), so a stored word index always points at the same word. */
final class Words {
  private Words() { }

  private static final WeakHashMap<String, int[][]> CACHE = new WeakHashMap<>();

  /** [word]{start, endExclusive} within the ayah text. */
  static synchronized int[][] of(String t) {
    int[][] hit = CACHE.get(t);
    if (hit != null) return hit;
    java.util.List<int[]> tmp = new java.util.ArrayList<>();
    int i = 0, n = t.length();
    while (i < n) {
      while (i < n && t.charAt(i) == ' ') i++;
      if (i >= n) break;
      int s = i;
      while (i < n && t.charAt(i) != ' ') i++;
      tmp.add(new int[] {s, i});
    }
    int[][] out = tmp.toArray(new int[0][]);
    CACHE.put(t, out);
    return out;
  }

  /** Index of the word covering char offset o; offsets on a space snap to the nearest word. */
  static int at(int[][] ws, int o) {
    if (ws.length == 0) return -1;
    for (int i = 0; i < ws.length; i++) {
      if (o < ws[i][0]) return i; // gap before this word
      if (o < ws[i][1]) return i;
    }
    return ws.length - 1;
  }
}
