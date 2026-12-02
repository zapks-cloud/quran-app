package com.zaidlh.quran_app;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;

/** Estimated ayah boundaries for a recitation that has no timing data: take the built-in reciters' real timings of the same surah, keep the 3 whose surah length is closest to this file, average their normalised boundaries, scale to the real duration. */
final class Est {
  /** refs: each {starts[], ends[]} in ms (all ayahs). Returns {starts[], ends[]} for a file of durMs, or null. */
  static int[][] estimate(List<int[][]> refs, int count, int durMs) {
    if (refs == null || refs.isEmpty() || durMs <= 0 || count <= 0) return null;
    final int d = durMs;
    List<int[][]> c = new ArrayList<>(refs);
    Collections.sort(c, new Comparator<int[][]>() {
      @Override public int compare(int[][] x, int[][] y) { return Integer.compare(Math.abs(x[1][x[1].length - 1] - d), Math.abs(y[1][y[1].length - 1] - d)); }
    });
    int m = Math.min(3, c.size());
    double[] f = new double[count];
    double lead = 0;
    for (int j = 0; j < m; j++) {
      int[] st = c.get(j)[0], en = c.get(j)[1];
      double a = st[0], e = en[en.length - 1];
      lead += a / e;
      for (int i = 0; i < count; i++) f[i] += (st[i] - a) / (e - a);
    }
    lead /= m;
    double L = lead * d;
    int[] ns = new int[count], ne = new int[count];
    for (int i = 0; i < count; i++) {
      ns[i] = (int) Math.round(L + (f[i] / m) * (d - L));
      if (i > 0 && ns[i] <= ns[i - 1]) ns[i] = ns[i - 1] + 1;
    }
    for (int i = 0; i < count; i++) ne[i] = i + 1 < count ? ns[i + 1] : d;
    if (ne[count - 1] <= ns[count - 1]) return null;
    return new int[][] {ns, ne};
  }
}
