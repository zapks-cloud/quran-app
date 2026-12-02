package com.zaidlh.quran_app;

import android.content.Context;
import java.io.File;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.json.JSONArray;
import org.json.JSONObject;

/** Reciter catalogue: the 5 built-in reciters, plus every reciter/moshaf from the mp3quran.net API (loaded at runtime, cached on disk). */
final class Reciters {
  static final class R {
    String id, name, server;
    int read = -1;      // mp3quran ayat_timing read id, -1 = no timing data
    boolean builtin;
    boolean[] has = new boolean[115]; // has[n] = surah n is available
  }

  static final String LIST_URL = "https://www.mp3quran.net/api/v3/reciters?language=ar";
  static final String READS_URL = "https://www.mp3quran.net/api/v3/ayat_timing/reads";
  private static volatile List<R> all;
  private static volatile long fetchedAt;
  static volatile String status = "";

  private static List<R> builtins() {
    List<R> l = new ArrayList<>();
    for (int i = 0; i < Api.RECITER_IDS.length; i++) {
      R r = new R();
      r.id = Api.RECITER_IDS[i];
      r.name = Api.RECITER_NAMES[i];
      r.server = "https://cdn.mp3quran.net/audio/" + Api.FULL_FOLDER[i] + "/";
      r.read = Api.FULL_READ[i];
      r.builtin = true;
      java.util.Arrays.fill(r.has, 1, 115, true);
      l.add(r);
    }
    return l;
  }

  private static File cacheFile(Context c) { return new File(c.getApplicationContext().getFilesDir(), "mp3quran_reciters.json"); }

  static synchronized List<R> list(Context c) {
    if (all != null) return all;
    List<R> l = builtins();
    try {
      File f = cacheFile(c);
      if (f.isFile()) {
        JSONObject o = new JSONObject(new String(java.nio.file.Files.readAllBytes(f.toPath()), "UTF-8"));
        fetchedAt = o.optLong("t", 0);
        addFromCache(l, o.getJSONArray("v"));
      }
    } catch (Throwable e) { NLog.add(c, "reciters cache unreadable: " + e); }
    all = l;
    return l;
  }

  private static void addFromCache(List<R> l, JSONArray v) throws Exception {
    for (int i = 0; i < v.length(); i++) {
      JSONObject o = v.getJSONObject(i);
      R r = new R();
      r.id = "mq:" + o.getInt("i");
      r.name = o.getString("n");
      r.server = o.getString("s");
      r.read = o.optInt("r", -1);
      for (String p : o.getString("l").split(",")) {
        try { int k = Integer.parseInt(p.trim()); if (k >= 1 && k <= 114) r.has[k] = true; } catch (Exception ignored) { }
      }
      l.add(r);
    }
  }

  /** Number of reciters beyond the built-in 5 (0 = API list not loaded yet). */
  static int extra(Context c) { return list(c).size() - Api.RECITER_IDS.length; }
  static boolean stale(Context c) { list(c); return extra(c) == 0 || System.currentTimeMillis() - fetchedAt > 24L * 3600 * 1000; }

  static R get(Context c, String id) {
    List<R> l = list(c);
    for (R r : l) if (r.id.equals(id)) return r;
    return l.get(0);
  }
  static String name(Context c, String id) { return get(c, id).name; }
  static String fileUrl(R r, int n) { return r.server + String.format(java.util.Locale.US, "%03d", n) + ".mp3"; }
  /** Next surah after n that this reciter has, or -1. dir = +1 / -1. */
  static int nextAvail(R r, int n, int dir) {
    for (int k = n + dir; k >= 1 && k <= 114; k += dir) if (r.has[k]) return k;
    return -1;
  }

  private static String norm(String s) {
    StringBuilder b = new StringBuilder();
    for (int i = 0; i < s.length(); i++) {
      char ch = s.charAt(i);
      if ((ch >= 0x064B && ch <= 0x065F) || ch == 0x0670 || ch == 0x0640) continue;
      if (ch == 'أ' || ch == 'إ' || ch == 'آ' || ch == 'ٱ') ch = 'ا';
      else if (ch == 'ى') ch = 'ي';
      else if (ch == 'ة') ch = 'ه';
      b.append(Character.toLowerCase(ch));
    }
    return b.toString();
  }
  static boolean matches(R r, String q) {
    String nq = norm(q).trim();
    if (nq.isEmpty()) return true;
    String hay = norm(r.name);
    for (String w : nq.split("\\s+")) if (!hay.contains(w)) return false;
    return true;
  }

  /** Downloads the reciter list and the timing-read list (blocking: call off the main thread). Keeps the old list on failure. */
  static synchronized boolean refresh(Context c) {
    try {
      JSONArray rs = new JSONObject(Api.httpGet(LIST_URL)).getJSONArray("reciters");
      Map<String, Integer> reads = new HashMap<>();
      try {
        JSONArray ra = new JSONArray(Api.httpGet(READS_URL));
        for (int i = 0; i < ra.length(); i++) {
          JSONObject o = ra.getJSONObject(i);
          String u = o.optString("folder_url", "");
          if (!u.endsWith("/")) u += "/";
          if (!u.isEmpty()) reads.put(u, o.getInt("id"));
        }
      } catch (Exception e) { NLog.add(c, "reciters: timing reads list failed " + e); }
      List<R> b = builtins();
      java.util.Set<String> bs = new java.util.HashSet<>();
      for (R r : b) bs.add(r.server);
      JSONArray out = new JSONArray();
      for (int i = 0; i < rs.length(); i++) {
        JSONObject o = rs.getJSONObject(i);
        JSONArray ms = o.getJSONArray("moshaf");
        int cnt = 0;
        for (int j = 0; j < ms.length(); j++) if (ms.getJSONObject(j).optString("server", "").startsWith("https://")) cnt++;
        for (int j = 0; j < ms.length(); j++) {
          JSONObject m = ms.getJSONObject(j);
          String sv = m.optString("server", "");
          if (!sv.startsWith("https://")) continue;
          if (!sv.endsWith("/")) sv += "/";
          if (bs.contains(sv)) continue; // already a built-in
          String nm = o.getString("name").trim();
          if (cnt > 1) nm += " - " + m.optString("name", "").trim();
          Integer rd = reads.get(sv);
          out.put(new JSONObject().put("i", m.getInt("id")).put("n", nm).put("s", sv).put("l", m.optString("surah_list", "")).put("r", rd == null ? -1 : rd));
        }
      }
      if (out.length() < 50) throw new Exception("list too short: " + out.length());
      JSONObject root = new JSONObject().put("t", System.currentTimeMillis()).put("v", out);
      java.nio.file.Files.write(cacheFile(c).toPath(), root.toString().getBytes("UTF-8"));
      List<R> l = builtins();
      addFromCache(l, out);
      fetchedAt = System.currentTimeMillis();
      all = l;
      status = "";
      NLog.add(c, "reciters loaded: " + out.length() + " extra moshafs");
      return true;
    } catch (Throwable e) {
      status = "fail";
      NLog.add(c, "reciters refresh FAILED " + e);
      return false;
    }
  }
}
