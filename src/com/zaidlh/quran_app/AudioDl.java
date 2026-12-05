package com.zaidlh.quran_app;

import android.content.Context;
import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/** Downloaded surah audio: one mp3 per surah per reciter under files/audio/<reciter>/NNN.mp3.
 *  Downloads stream to a .part file first, so a half-written file never plays. */
final class AudioDl {
  interface Cb {
    void progress(long got, long total);
    void done(boolean ok);
  }
  interface AllCb {
    /** One surah finished (or was skipped/failed); runs on a background thread. */
    void one(int n, boolean ok, int doneCount, int totalCount);
    void finished(boolean cancelled);
  }

  private static final Map<String, Cb> active = new HashMap<>();
  private static final Set<String> cancelKeys = new HashSet<>();
  private static volatile boolean allRunning;
  private static volatile boolean allCancel;

  static File dir(Context c, String rid) {
    return new File(c.getApplicationContext().getFilesDir(), "audio/" + rid.replaceAll("[^A-Za-z0-9._-]", "_"));
  }
  static File file(Context c, String rid, int n) {
    return new File(dir(c, rid), String.format(Locale.US, "%03d", n) + ".mp3");
  }
  static boolean has(Context c, String rid, int n) {
    File f = file(c, rid, n);
    return f.isFile() && f.length() > 0;
  }
  static boolean isActive(String rid, int n) {
    synchronized (active) { return active.containsKey(rid + "/" + n); }
  }
  static boolean allRunning() { return allRunning; }

  /** Number of downloaded surahs for a reciter; sizes[0] returns total bytes. */
  static int count(Context c, String rid, long[] sizes) {
    int cnt = 0;
    long tot = 0;
    File d = dir(c, rid);
    File[] fs = d.listFiles();
    if (fs != null) for (File f : fs) if (f.isFile() && f.getName().endsWith(".mp3")) { cnt++; tot += f.length(); }
    if (sizes != null && sizes.length > 0) sizes[0] = tot;
    return cnt;
  }

  static void download(final Context c, final String rid, final int n, final String url, final Cb cb) {
    final String key = rid + "/" + n;
    synchronized (active) {
      if (active.containsKey(key)) return;
      active.put(key, cb);
    }
    new Thread(() -> {
      boolean ok = fetch(c, rid, n, url, key, cb);
      synchronized (active) { active.remove(key); }
      cancelKeys.remove(key);
      cb.done(ok);
    }).start();
  }

  static void cancel(String rid, int n) { cancelKeys.add(rid + "/" + n); }

  /** Blocking download of every surah missing for this reciter, one after another. */
  static void downloadAll(final Context c, final Reciters.R r, final AllCb cb) {
    if (allRunning) return;
    allRunning = true;
    allCancel = false;
    new Thread(() -> {
      int total = 0;
      for (int i = 1; i <= 114; i++) if (!has(c, r.id, i)) total++;
      int done = 0;
      for (int i = 1; i <= 114; i++) {
        if (allCancel) break;
        if (has(c, r.id, i)) continue;
        boolean ok = fetch(c, r.id, i, Reciters.fileUrl(r, i), null, null);
        done++;
        cb.one(i, ok, done, total);
        if (!ok) break; // no point hammering a dead connection
      }
      allRunning = false;
      cb.finished(allCancel);
    }).start();
  }
  static void cancelAll() { allCancel = true; }

  /** Streams one file to .part then renames it into place. key non-null tracks cancellation. */
  private static boolean fetch(Context c, String rid, int n, String url, String key, Cb cb) {
    File out = file(c, rid, n);
    File part = new File(out.getPath() + ".part");
    try {
      dir(c, rid).mkdirs();
      HttpURLConnection cn = (HttpURLConnection) new URL(url).openConnection();
      cn.setConnectTimeout(15000);
      cn.setReadTimeout(30000);
      long total = cn.getContentLengthLong();
      InputStream in = cn.getInputStream();
      FileOutputStream fos = new FileOutputStream(part);
      byte[] buf = new byte[65536];
      long got = 0;
      int r;
      while ((r = in.read(buf)) > 0) {
        if (key != null && cancelKeys.contains(key)) throw new Exception("cancel");
        if (key == null && allCancel) throw new Exception("cancel");
        fos.write(buf, 0, r);
        got += r;
        if (cb != null) cb.progress(got, total);
      }
      fos.close();
      in.close();
      if (out.isFile()) out.delete();
      return part.renameTo(out);
    } catch (Exception e) {
      part.delete();
      return false;
    }
  }

  static boolean delete(Context c, String rid, int n) {
    return file(c, rid, n).delete();
  }
  static void deleteAll(Context c, String rid) { deleteRec(dir(c, rid)); }
  private static void deleteRec(File f) {
    File[] fs = f.listFiles();
    if (fs != null) for (File x : fs) { if (x.isDirectory()) deleteRec(x); else x.delete(); }
    f.delete();
  }

  /** Arabic-digit size like "٤٫٢ م.ب". */
  static String fmt(long bytes) {
    if (bytes < 1024) return Screens.arDigits(bytes + "") + " بايت";
    if (bytes < 1048576) return Screens.arDigits(String.format(Locale.US, "%.1f", bytes / 1024.0)) + " ك.ب";
    if (bytes < 1073741824) return Screens.arDigits(String.format(Locale.US, "%.1f", bytes / 1048576.0)) + " م.ب";
    return Screens.arDigits(String.format(Locale.US, "%.2f", bytes / 1073741824.0)) + " غ.ب";
  }
}
