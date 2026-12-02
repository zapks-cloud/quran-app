package com.zaidlh.quran_app;
public class Check {
  public static void main(String[] x) throws Exception {
    Api api = new Api();
    int bad = 0, audioOk = 0;
    for (int n = 1; n <= 114; n++) {
      try {
        String[] t = api.surahText(n);
        if (t.length != Surahs.AYAHS[n-1]) { bad++; System.out.println("COUNT MISMATCH " + n + " " + t.length); }
        if (n != 1 && n != 9 && Arabic.normalize(t[0]).startsWith("بسم الله الرحمن")) { bad++; System.out.println("BASMALA LEFT " + n); }
        for (String r : Api.RECITER_IDS) {
          String[] u = api.surahAudio(n, r);
          int miss = 0; for (String s : u) if (s == null) miss++;
          if (u.length != t.length || miss > 0) { bad++; System.out.println("AUDIO " + n + " " + r + " len " + u.length + " miss " + miss); } else audioOk++;
        }
      } catch (Exception e) { bad++; System.out.println("FAIL " + n + " " + e); }
    }
    System.out.println("surah105 ayahs=" + api.surahText(105).length + " first=" + api.surahText(105)[0]);
    System.out.println("normalize 'سورة البقرة' contains 'بقره': " + Arabic.normalize("سورة البَقَرة").contains(Arabic.normalize("بقرة")));
    System.out.println("bad=" + bad + " audioSetsOk=" + audioOk);
  }
}
