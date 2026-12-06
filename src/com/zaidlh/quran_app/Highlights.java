package com.zaidlh.quran_app;

import java.util.ArrayList;
import java.util.List;
import org.json.JSONArray;
import org.json.JSONObject;

/** User word highlights: (surah, ayah, word range, color, optional note), persisted as JSON
    in prefs. Rendered as a 35%-alpha background behind the word, never as a text change, so
    it composes with tajweed coloring. */
final class Highlights {
  private Highlights() { }

  // yellow, green, blue, pink - light-mode set and slightly deeper dark-mode set, both keep
  // the text at >= 4.5:1 contrast on every page background at 35% alpha
  static final int[] LIGHT = {0xFFFDD835, 0xFF66BB6A, 0xFF42A5F5, 0xFFF06292};
  static final int[] DARK = {0xFFF9A825, 0xFF43A047, 0xFF1E88E5, 0xFFEC407A};
  static final int ALPHA = 0x59; // 35%
  static final String[] COLOR_NAMES = {"أصفر", "أخضر", "أزرق", "وردي"};

  static int bg(int colorIdx, boolean dark) {
    int c = (dark ? DARK : LIGHT)[colorIdx & 3];
    return (ALPHA << 24) | (c & 0xFFFFFF);
  }

  static final class H {
    int s, a, w0, w1, c;
    String note = "";
    long ts;
  }

  static List<H> all(Store st) {
    List<H> out = new ArrayList<>();
    try {
      JSONArray arr = new JSONArray(st.highlightsJson());
      for (int i = 0; i < arr.length(); i++) {
        JSONObject o = arr.optJSONObject(i);
        if (o == null) continue;
        H h = new H();
        h.s = o.optInt("s");
        h.a = o.optInt("a");
        h.w0 = o.optInt("w0");
        h.w1 = o.optInt("w1", h.w0);
        h.c = o.optInt("c");
        h.note = o.optString("n", "");
        h.ts = o.optLong("t");
        if (h.s >= 1 && h.s <= 114 && h.a >= 1) out.add(h);
      }
    } catch (Exception ignored) { }
    return out;
  }

  static void save(Store st, List<H> l) {
    l.sort((x, y) -> x.s != y.s ? Integer.compare(x.s, y.s)
        : x.a != y.a ? Integer.compare(x.a, y.a) : Integer.compare(x.w0, y.w0));
    JSONArray arr = new JSONArray();
    try {
      for (H h : l) {
        JSONObject o = new JSONObject();
        o.put("s", h.s);
        o.put("a", h.a);
        o.put("w0", h.w0);
        o.put("w1", h.w1);
        o.put("c", h.c);
        if (!h.note.isEmpty()) o.put("n", h.note);
        o.put("t", h.ts);
        arr.put(o);
      }
    } catch (Exception ignored) { }
    st.setHighlightsJson(arr.toString());
  }

  static List<H> ofAyah(Store st, int s, int a) {
    List<H> out = new ArrayList<>();
    for (H h : all(st)) if (h.s == s && h.a == a) out.add(h);
    return out;
  }

  /** The highlight whose word range contains word w of ayah (s,a), or null. */
  static H at(Store st, int s, int a, int w) {
    for (H h : all(st)) if (h.s == s && h.a == a && w >= h.w0 && w <= h.w1) return h;
    return null;
  }

  /** Adds or replaces the highlight for the exact range (s,a,w0,w1). */
  static void put(Store st, H h) {
    List<H> l = all(st);
    for (int i = l.size() - 1; i >= 0; i--) {
      H x = l.get(i);
      if (x.s == h.s && x.a == h.a && x.w0 == h.w0 && x.w1 == h.w1) l.remove(i);
    }
    if (h.ts == 0) h.ts = System.currentTimeMillis();
    l.add(h);
    save(st, l);
  }

  static void remove(Store st, H h) {
    List<H> l = all(st);
    for (int i = l.size() - 1; i >= 0; i--) {
      H x = l.get(i);
      if (x.s == h.s && x.a == h.a && x.w0 == h.w0 && x.w1 == h.w1) l.remove(i);
    }
    save(st, l);
  }
}
