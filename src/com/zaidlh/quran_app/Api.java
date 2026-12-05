package com.zaidlh.quran_app;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.util.HashMap;
import java.util.Map;
import org.json.JSONArray;
import org.json.JSONObject;

final class Api {
  static String BASE = "https://api.alquran.cloud/v1";
  static final String[] RECITER_IDS = {"ar.alafasy", "ar.husary", "ar.minshawi", "ar.abdulbasitmurattal", "ar.abdurrahmaansudais"};
  static final String[] RECITER_NAMES = {"مشاري العفاسي", "محمود خليل الحصري", "محمد صديق المنشاوي", "عبد الباسط عبد الصمد (مرتل)", "عبد الرحمن السديس"};

  private final Map<Integer, String[]> text = new HashMap<>();
  private final Map<String, String[]> audio = new HashMap<>();

  // ---- v2.6.0: full-surah recitations (one file per surah) from mp3quran.net, same order as RECITER_IDS ----
  static final String[] FULL_FOLDER = {"mishary-alafasy/r1", "mahmoud-husary/r1", "muhammad-minshawi/r1", "abdulbasit-abdulsamad/r3", "abdulrahman-sudais/r1"};
  static final int[] FULL_READ = {123, 118, 112, 53, 54};
  static String fullUrl(int ri, int n) { return "https://cdn.mp3quran.net/audio/" + FULL_FOLDER[ri] + "/" + String.format(java.util.Locale.US, "%03d", n) + ".mp3"; }
  private final Map<String, int[][]> timings = new HashMap<>();

  /** Ayah start/end in ms inside the full-surah file: {starts[], ends[]}, index 0 = ayah 1. Throws unless every ayah has a valid, increasing time. */
  synchronized int[][] timing(int n, int ri, int count) throws Exception { return timingRead(n, FULL_READ[ri], count); }

  synchronized int[][] timingRead(int n, int read, int count) throws Exception {
    String key = n + "/" + read;
    int[][] c = timings.get(key);
    if (c != null) return c;
    JSONArray a = new JSONArray(httpGet("https://www.mp3quran.net/api/v3/ayat_timing?surah=" + n + "&read=" + read));
    int[] st = new int[count], en = new int[count];
    java.util.Arrays.fill(st, -1);
    for (int i = 0; i < a.length(); i++) {
      JSONObject o = a.getJSONObject(i);
      int k = o.getInt("ayah");
      if (k >= 1 && k <= count) { st[k - 1] = o.getInt("start_time"); en[k - 1] = o.getInt("end_time"); }
    }
    for (int i = 0; i < count; i++) {
      if (st[i] < 0 || en[i] <= st[i] || (i > 0 && st[i] < st[i - 1])) throw new Exception("bad timing for ayah " + (i + 1));
    }
    c = new int[][] {st, en};
    timings.put(key, c);
    return c;
  }
  private final Map<Integer, java.util.List<String[]>> juzCache = new HashMap<>();
  /** First surah and ayah of each juz, taken from api.alquran.cloud/v1/juz/{n}/quran-uthmani. */
  static final int[] JUZ_SURAH = {1,2,2,3,4,4,5,6,7,8,9,11,12,15,17,18,21,23,25,27,29,33,36,39,41,46,51,58,67,78};
  static final int[] JUZ_AYAH = {1,142,253,93,24,148,82,111,88,41,93,6,53,1,1,75,1,1,21,56,46,31,28,32,47,1,31,1,1,1};

  static final String[] TAFSIR_IDS = {"ar.muyassar", "ar.jalalayn"};
  static final String[] TAFSIR_NAMES = {"التفسير الميسر", "تفسير الجلالين"};
  /** Set by the app: folder for saved tafsir (works offline for surahs fetched before). */
  static java.io.File tafsirDir;
  private final Map<String, String[]> tafsirCache = new HashMap<>();

  static String tafsirName(String ed) {
    for (int i = 0; i < TAFSIR_IDS.length; i++) if (TAFSIR_IDS[i].equals(ed)) return TAFSIR_NAMES[i];
    return ed;
  }

  /** Whole-surah tafsir, index 0 = ayah 1. Session cache, then disk, then one network fetch per surah. */
  synchronized String[] tafsir(int n, String ed) throws Exception {
    String key = ed + "_" + n;
    String[] c = tafsirCache.get(key);
    if (c != null) return c;
    java.io.File f = tafsirDir == null ? null : new java.io.File(tafsirDir, key + ".json");
    if (f != null && f.isFile()) {
      try {
        JSONArray a = new JSONArray(new String(java.nio.file.Files.readAllBytes(f.toPath()), "UTF-8"));
        String[] out = new String[a.length()];
        for (int i = 0; i < out.length; i++) out[i] = a.optString(i, "");
        if (out.length == Surahs.AYAHS[n - 1]) { tafsirCache.put(key, out); return out; }
      } catch (Exception ignored) { }
    }
    // bundled in the APK: both tafsir editions, always available without internet
    String[] b = readAsset("tafsir/" + ed + "_" + n + ".json", n);
    if (b != null) { tafsirCache.put(key, b); return b; }
    JSONArray a = ayahList("/surah/" + n + "/" + ed);
    String[] out = new String[a.length()];
    JSONArray save = new JSONArray();
    for (int i = 0; i < out.length; i++) { out[i] = a.getJSONObject(i).optString("text", ""); save.put(out[i]); }
    if (f != null && out.length == Surahs.AYAHS[n - 1]) {
      try {
        tafsirDir.mkdirs();
        java.io.File tmp = new java.io.File(tafsirDir, key + ".tmp");
        java.nio.file.Files.write(tmp.toPath(), save.toString().getBytes("UTF-8"));
        tmp.renameTo(f);
      } catch (Exception ignored) { }
    }
    tafsirCache.put(key, out);
    return out;
  }

  static String httpGet(String url) throws Exception {
    Exception last = null;
    for (int attempt = 0; attempt < 3; attempt++) {
      try {
        HttpURLConnection c = (HttpURLConnection) new URL(url).openConnection();
        c.setConnectTimeout(15000);
        c.setReadTimeout(20000);
        int code = c.getResponseCode();
        if (code == 200) {
          InputStream in = c.getInputStream();
          ByteArrayOutputStream o = new ByteArrayOutputStream();
          byte[] b = new byte[8192];
          int n;
          while ((n = in.read(b)) > 0) o.write(b, 0, n);
          in.close();
          return o.toString("UTF-8");
        }
        last = new Exception("HTTP " + code);
        if (code != 429 && code < 500) break;
      } catch (Exception e) {
        last = e;
      }
      Thread.sleep(700L * (attempt + 1));
    }
    throw last;
  }

  private JSONArray ayahList(String path) throws Exception {
    JSONObject j = new JSONObject(httpGet(BASE + path));
    JSONArray a = j.getJSONObject("data").getJSONArray("ayahs");
    if (a.length() == 0) throw new Exception("empty");
    return a;
  }

  /** App context, set by MainActivity: reads the Quran text and tafsir bundled in the APK. */
  static android.content.Context ctx;
  /** Folder for saved surah text (works offline for surahs read before). */
  static java.io.File textDir;
  /** Surahs served from the saved copy because the network failed. */
  final java.util.Set<Integer> offline = new java.util.HashSet<>();

  /** A bundled per-surah JSON array (Quran text or tafsir), or null when missing/unreadable. */
  private static String[] readAsset(String name, int n) {
    if (ctx == null) return null;
    try {
      java.io.InputStream in = ctx.getAssets().open(name);
      java.io.ByteArrayOutputStream bos = new java.io.ByteArrayOutputStream();
      byte[] buf = new byte[8192];
      int r;
      while ((r = in.read(buf)) > 0) bos.write(buf, 0, r);
      in.close();
      JSONArray a = new JSONArray(new String(bos.toByteArray(), "UTF-8"));
      if (a.length() != Surahs.AYAHS[n - 1]) return null;
      String[] out = new String[a.length()];
      for (int i = 0; i < out.length; i++) out[i] = a.optString(i, "");
      return out;
    } catch (Exception e) {
      return null;
    }
  }

  /** index 0 = ayah 1 */
  synchronized String[] surahText(int n) throws Exception {
    String[] c = text.get(n);
    if (c != null) return c;
    // disk copy from a previous session
    java.io.File f0 = textDir == null ? null : new java.io.File(textDir, n + ".json");
    if (f0 != null && f0.isFile()) {
      try {
        JSONArray a = new JSONArray(new String(java.nio.file.Files.readAllBytes(f0.toPath()), "UTF-8"));
        if (a.length() == Surahs.AYAHS[n - 1]) {
          String[] sv = new String[a.length()];
          for (int i = 0; i < sv.length; i++) sv[i] = a.optString(i, "");
          text.put(n, sv);
          return sv;
        }
      } catch (Exception ignored) { }
    }
    // bundled in the APK: the whole Quran, always available without internet
    String[] b = readAsset("quran/" + n + ".json", n);
    if (b != null) {
      text.put(n, b);
      return b;
    }
    String[] out;
    try {
      JSONArray a = ayahList("/surah/" + n + "/quran-uthmani");
      out = new String[a.length()];
      JSONArray save = new JSONArray();
      for (int i = 0; i < out.length; i++) {
        String t = a.getJSONObject(i).optString("text", "");
        if (i == 0) t = Arabic.stripBasmala(t, n);
        out[i] = t;
        save.put(t);
      }
      if (textDir != null && out.length == Surahs.AYAHS[n - 1]) {
        try {
          textDir.mkdirs();
          java.io.File tmp = new java.io.File(textDir, n + ".tmp");
          java.nio.file.Files.write(tmp.toPath(), save.toString().getBytes("UTF-8"));
          tmp.renameTo(new java.io.File(textDir, n + ".json"));
        } catch (Exception ignored) { }
      }
      offline.remove(n);
      text.put(n, out);
      return out;
    } catch (Exception e) {
      java.io.File f = textDir == null ? null : new java.io.File(textDir, n + ".json");
      if (f != null && f.isFile()) {
        try {
          JSONArray a = new JSONArray(new String(java.nio.file.Files.readAllBytes(f.toPath()), "UTF-8"));
          if (a.length() == Surahs.AYAHS[n - 1]) {
            out = new String[a.length()];
            for (int i = 0; i < out.length; i++) out[i] = a.optString(i, "");
            offline.add(n);
            return out;
          }
        } catch (Exception ignored) { }
      }
      throw e;
    }
  }

  /** Verse search (api.alquran.cloud, quran-simple). Rows: {surah, ayah, text}. */
  java.util.List<String[]> search(String kw) throws Exception {
    java.util.List<String[]> out = new java.util.ArrayList<>();
    try {
      String q = java.net.URLEncoder.encode(kw, "UTF-8").replace("+", "%20");
      JSONObject j = new JSONObject(httpGet(BASE + "/search/" + q + "/all/quran-simple"));
      JSONArray m = j.getJSONObject("data").getJSONArray("matches");
      for (int i = 0; i < m.length() && out.size() < 100; i++) {
        JSONObject o = m.getJSONObject(i);
        out.add(new String[] {String.valueOf(o.getJSONObject("surah").getInt("number")), String.valueOf(o.getInt("numberInSurah")), o.optString("text", "")});
      }
    } catch (Exception e) {
      if (e.getMessage() != null && e.getMessage().startsWith("HTTP 404")) return out;
      throw e;
    }
    return out;
  }

  /** Size in bytes of the saved tafsir. */
  static long tafsirBytes() {
    long t = 0;
    if (tafsirDir != null && tafsirDir.isDirectory()) for (java.io.File f : tafsirDir.listFiles()) t += f.length();
    return t;
  }

  synchronized void clearTafsir() {
    tafsirCache.clear();
    if (tafsirDir != null && tafsirDir.isDirectory()) for (java.io.File f : tafsirDir.listFiles()) f.delete();
  }

  /** index 0 = ayah 1; null entries when no audio */
  synchronized String[] surahAudio(int n, String reciter) throws Exception {
    String key = n + "/" + reciter;
    String[] c = audio.get(key);
    if (c != null) return c;
    JSONArray a = ayahList("/surah/" + n + "/" + reciter);
    String[] out = new String[a.length()];
    for (int i = 0; i < out.length; i++) {
      JSONObject o = a.getJSONObject(i);
      String u = o.optString("audio", "");
      if (u.isEmpty()) {
        JSONArray s = o.optJSONArray("audioSecondary");
        if (s != null && s.length() > 0) u = s.optString(0, "");
      }
      out[i] = u.isEmpty() ? null : u;
    }
    audio.put(key, out);
    return out;
  }

  /** Ayahs of one juz: {surah, numberInSurah, text}. Cached for the session. */
  synchronized java.util.List<String[]> juz(int n) throws Exception {
    java.util.List<String[]> c = juzCache.get(n);
    if (c != null) return c;
    JSONObject j;
    try {
      j = new JSONObject(httpGet(BASE + "/juz/" + n + "/quran-uthmani"));
    } catch (Exception net) {
      java.util.List<String[]> o = juzOffline(n);
      juzCache.put(n, o);
      return o;
    }
    JSONArray a = j.getJSONObject("data").getJSONArray("ayahs");
    if (a.length() == 0) throw new Exception("empty");
    java.util.List<String[]> out = new java.util.ArrayList<>();
    for (int i = 0; i < a.length(); i++) {
      JSONObject o = a.getJSONObject(i);
      int sn = o.getJSONObject("surah").getInt("number");
      int in = o.getInt("numberInSurah");
      String t = o.optString("text", "");
      if (in == 1) t = Arabic.stripBasmala(t, sn);
      out.add(new String[] {String.valueOf(sn), String.valueOf(in), t});
    }
    juzCache.put(n, out);
    return out;
  }

  /** Offline juz listing: same rows, built from the bundled surah text when the network is down. */
  private java.util.List<String[]> juzOffline(int n) throws Exception {
    java.util.List<String[]> out = new java.util.ArrayList<>();
    for (int sn = 1; sn <= 114; sn++) {
      int cnt = Surahs.AYAHS[sn - 1];
      int lo = -1, hi = -1;
      for (int ay = 1; ay <= cnt; ay++) if (Mushaf.juzOf(sn, ay) == n) { if (lo < 0) lo = ay; hi = ay; }
      if (lo < 0) continue;
      String[] t = surahText(sn);
      for (int ay = lo; ay <= hi; ay++) out.add(new String[] {String.valueOf(sn), String.valueOf(ay), t[ay - 1]});
    }
    if (out.isEmpty()) throw new Exception("empty");
    return out;
  }
}
