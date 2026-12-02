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
  static final String BASE = "https://api.alquran.cloud/v1";
  static final String[] RECITER_IDS = {"ar.alafasy", "ar.husary", "ar.minshawi", "ar.abdulbasitmurattal", "ar.abdurrahmaansudais"};
  static final String[] RECITER_NAMES = {"مشاري العفاسي", "محمود خليل الحصري", "محمد صديق المنشاوي", "عبد الباسط عبد الصمد (مرتل)", "عبد الرحمن السديس"};

  private final Map<Integer, String[]> text = new HashMap<>();
  private final Map<String, String[]> audio = new HashMap<>();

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

  /** index 0 = ayah 1 */
  synchronized String[] surahText(int n) throws Exception {
    String[] c = text.get(n);
    if (c != null) return c;
    JSONArray a = ayahList("/surah/" + n + "/quran-uthmani");
    String[] out = new String[a.length()];
    for (int i = 0; i < out.length; i++) {
      String t = a.getJSONObject(i).optString("text", "");
      if (i == 0) t = Arabic.stripBasmala(t, n);
      out[i] = t;
    }
    text.put(n, out);
    return out;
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
}
