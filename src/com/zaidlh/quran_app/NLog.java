package com.zaidlh.quran_app;

import android.content.Context;
import android.content.SharedPreferences;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;

/** Small persisted log (last 30 lines) of every notification attempt, shown in Settings > تشخيص الإشعارات. */
final class NLog {
  static synchronized void add(Context c, String s) {
    try {
      SharedPreferences p = c.getSharedPreferences("nlog", Context.MODE_PRIVATE);
      String old = p.getString("log", "");
      String line = new SimpleDateFormat("MM-dd HH:mm:ss", Locale.US).format(new Date()) + " " + s.replace('\n', ' ');
      String[] a = old.isEmpty() ? new String[0] : old.split("\n");
      StringBuilder sb = new StringBuilder();
      int from = Math.max(0, a.length - 119);
      for (int i = from; i < a.length; i++) sb.append(a[i]).append('\n');
      sb.append(line);
      p.edit().putString("log", sb.toString()).apply();
    } catch (Throwable ignored) { }
  }

  static String all(Context c) {
    String s = c.getSharedPreferences("nlog", Context.MODE_PRIVATE).getString("log", "");
    return s.isEmpty() ? "(empty)" : s;
  }
}

final class BgRuns {
  static final String[] SRC = {"job", "alarm", "boot", "service", "app"};
  static synchronized void mark(Context c, String src) {
    SharedPreferences p = c.getSharedPreferences("bgruns", Context.MODE_PRIVATE);
    p.edit().putLong("t_" + src, System.currentTimeMillis()).putInt("n_" + src, p.getInt("n_" + src, 0) + 1).apply();
  }
  static String report(Context c) {
    SharedPreferences p = c.getSharedPreferences("bgruns", Context.MODE_PRIVATE);
    SimpleDateFormat f = new SimpleDateFormat("MM-dd HH:mm:ss", Locale.US);
    StringBuilder sb = new StringBuilder();
    for (String s : SRC) {
      long t = p.getLong("t_" + s, 0);
      sb.append("  ").append(s).append(": ").append(t == 0 ? "never" : f.format(new Date(t)) + "  (x" + p.getInt("n_" + s, 0) + ")").append("\n");
    }
    return sb.toString();
  }
}
