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
    String id, name, rname, mname, server; // name = full display name; rname = reciter; mname = recitation (riwaya) name
    int read = -1;      // mp3quran ayat_timing read id, -1 = no timing data
    boolean builtin;
    boolean exact() { return read >= 0; }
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
      r.name = r.rname = Api.RECITER_NAMES[i];
      r.mname = "";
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
        fetchedAt = o.optInt("ver", 1) >= 2 ? o.optLong("t", 0) : 0; // an old-format cache is shown but refreshed at once
        JSONArray bi = o.optJSONArray("b");
        if (bi != null) for (int i = 0; i < bi.length(); i++) {
          JSONObject b = bi.getJSONObject(i);
          for (R r : l) if (r.id.equals(b.optString("id"))) { r.rname = b.optString("n", r.rname); r.mname = b.optString("m", ""); }
        }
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
      r.rname = o.getString("n");
      r.mname = o.optString("m", "");
      r.server = o.getString("s");
      r.read = o.optInt("r", -1);
      if (r.read < 0) continue; // only reciters with accurate per-ayah timing
      for (String p : o.getString("l").split(",")) {
        try { int k = Integer.parseInt(p.trim()); if (k >= 1 && k <= 114) r.has[k] = true; } catch (Exception ignored) { }
      }
      l.add(r);
    }
    finalizeNames(l);
  }

  private static void finalizeNames(List<R> l) {
    Map<String, Integer> cnt = new HashMap<>();
    for (R r : l) { String k = norm(r.rname); cnt.put(k, cnt.containsKey(k) ? cnt.get(k) + 1 : 1); }
    for (R r : l) r.name = (cnt.get(norm(r.rname)) > 1 && !r.mname.isEmpty()) ? r.rname + " - " + r.mname : r.rname;
  }

  /** Reciters grouped by name (a group with several recitations is an accordion in the sheet). Exact-timing reciters first. q filters by reciter or recitation name. */
  static List<List<R>> groups(Context c, String q) {
    java.util.LinkedHashMap<String, List<R>> m = new java.util.LinkedHashMap<>();
    for (R r : list(c)) {
      if (!matches(r, q)) continue;
      String k = norm(r.rname);
      List<R> g = m.get(k);
      if (g == null) { g = new ArrayList<>(); m.put(k, g); }
      g.add(r);
    }
    List<List<R>> ex = new ArrayList<>(), es = new ArrayList<>();
    for (List<R> g : m.values()) {
      List<R> a = new ArrayList<>(), b = new ArrayList<>();
      for (R r : g) (r.exact() ? a : b).add(r);
      a.addAll(b);
      (a.get(0).exact() ? ex : es).add(a);
    }
    ex.addAll(es);
    return ex;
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
    String hay = norm(r.rname + " " + r.mname);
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
      JSONArray binfo = new JSONArray();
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
          if (bs.contains(sv)) { // already a built-in: keep the API's names for it
            for (R br : b) if (br.server.equals(sv)) binfo.put(new JSONObject().put("id", br.id).put("n", o.getString("name").trim()).put("m", m.optString("name", "").trim()));
            continue;
          }
          String nm = o.getString("name").trim();
          Integer rd = reads.get(sv);
          out.put(new JSONObject().put("i", m.getInt("id")).put("n", nm).put("m", m.optString("name", "").trim()).put("s", sv).put("l", m.optString("surah_list", "")).put("r", rd == null ? -1 : rd));
        }
      }
      if (out.length() < 50) throw new Exception("list too short: " + out.length());
      JSONObject root = new JSONObject().put("t", System.currentTimeMillis()).put("ver", 2).put("v", out).put("b", binfo);
      java.nio.file.Files.write(cacheFile(c).toPath(), root.toString().getBytes("UTF-8"));
      List<R> l = builtins();
      for (int i = 0; i < binfo.length(); i++) {
        JSONObject bj = binfo.getJSONObject(i);
        for (R r : l) if (r.id.equals(bj.getString("id"))) { r.rname = bj.getString("n"); r.mname = bj.getString("m"); }
      }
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
