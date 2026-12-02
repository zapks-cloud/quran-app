package com.zaidlh.quran_app;

import android.app.AlarmManager;
import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.os.Build;
import android.widget.RemoteViews;
import java.io.InputStream;
import java.util.Calendar;
import org.json.JSONArray;
import org.json.JSONObject;

/** Daily reminders: scheduling, channels and notification content. */
final class Notifs {
  static final String[] IDS = {"morning", "evening", "wird", "kahf"};
  static final String A_FIRE = "com.zaidlh.quran_app.FIRE";
  static final String A_REPOST = "com.zaidlh.quran_app.REPOST";
  static final String A_SNOOZE = "com.zaidlh.quran_app.SNOOZE";
  static final String A_LATER = "com.zaidlh.quran_app.UPD_LATER";
  static final String A_DONE = "com.zaidlh.quran_app.DONE";

  static int index(String id) { for (int i = 0; i < IDS.length; i++) if (IDS[i].equals(id)) return i; return 0; }
  static int defHour(String id) { return id.equals("morning") ? 6 : id.equals("evening") ? 17 : id.equals("wird") ? 21 : 10; }
  static int defMin(String id) { return id.equals("evening") ? 30 : 0; }
  static int snoozeMinutes(String id) { return id.equals("wird") ? 30 : id.equals("kahf") ? 60 : 10; }
  static String channelOf(String id) { return id.equals("wird") ? "wird" : id.equals("kahf") ? "kahf" : "adhkar"; }
  static String label(String id) {
    return id.equals("morning") ? "تذكير أذكار الصباح" : id.equals("evening") ? "تذكير أذكار المساء" : id.equals("wird") ? "تذكير الورد اليومي" : "تذكير سورة الكهف";
  }
  static String sub(String id) {
    return id.equals("morning") ? "كل يوم" : id.equals("evening") ? "كل يوم" : id.equals("wird") ? "كل يوم، مع متابعة آخر ما قرأت" : "كل يوم جمعة";
  }

  static void channels(Context c) {
    if (Build.VERSION.SDK_INT < 26) return;
    NotificationManager nm = (NotificationManager) c.getSystemService(Context.NOTIFICATION_SERVICE);
    nm.createNotificationChannel(new NotificationChannel("adhkar", "أذكار الصباح والمساء", NotificationManager.IMPORTANCE_DEFAULT));
    nm.createNotificationChannel(new NotificationChannel("wird", "الورد اليومي", NotificationManager.IMPORTANCE_DEFAULT));
    nm.createNotificationChannel(new NotificationChannel("updates", "تحديثات التطبيق", NotificationManager.IMPORTANCE_DEFAULT));
    nm.createNotificationChannel(new NotificationChannel("kahf", "سورة الكهف يوم الجمعة", NotificationManager.IMPORTANCE_DEFAULT));
  }

  static PendingIntent bc(Context c, String action, String id, int kind) {
    Intent i = new Intent(action).setComponent(new ComponentName(c, NotifReceiver.class)).putExtra("id", id);
    return PendingIntent.getBroadcast(c, index(id) * 10 + kind, i, PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
  }

  static PendingIntent open(Context c, String id) {
    Intent i = new Intent(c, MainActivity.class).putExtra("open", id).setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP | Intent.FLAG_ACTIVITY_SINGLE_TOP);
    return PendingIntent.getActivity(c, index(id) * 10 + 2, i, PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
  }

  static long nextTime(Store s, String id) {
    Calendar c = Calendar.getInstance();
    c.set(Calendar.HOUR_OF_DAY, s.nHour(id, defHour(id)));
    c.set(Calendar.MINUTE, s.nMin(id, defMin(id)));
    c.set(Calendar.SECOND, 0);
    c.set(Calendar.MILLISECOND, 0);
    boolean kahf = id.equals("kahf");
    if (kahf) c.set(Calendar.DAY_OF_WEEK, Calendar.FRIDAY);
    long min = System.currentTimeMillis() + 60000;
    while (c.getTimeInMillis() < min) c.add(Calendar.DAY_OF_YEAR, kahf ? 7 : 1);
    return c.getTimeInMillis();
  }

  static void alarm(Context c, long at, PendingIntent pi) {
    AlarmManager am = (AlarmManager) c.getSystemService(Context.ALARM_SERVICE);
    // inexact on purpose: no exact-alarm permission needed (the system may shift it a few minutes in Doze)
    am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, pi);
  }

  static void schedule(Context c, String id) {
    Store s = new Store(c);
    PendingIntent pi = bc(c, A_FIRE, id, 0);
    if (!s.nOn(id)) { ((AlarmManager) c.getSystemService(Context.ALARM_SERVICE)).cancel(pi); return; }
    alarm(c, nextTime(s, id), pi);
  }

  static void scheduleAll(Context c) { for (String id : IDS) schedule(c, id); }

  static void snooze(Context c, String id) {
    cancelShown(c, id);
    alarm(c, System.currentTimeMillis() + snoozeMinutes(id) * 60000L, bc(c, A_REPOST, id, 1));
  }

  static void cancelShown(Context c, String id) {
    ((NotificationManager) c.getSystemService(Context.NOTIFICATION_SERVICE)).cancel(1000 + index(id));
  }

  static JSONObject category(Context c, String id) {
    try {
      InputStream in = c.getAssets().open("adhkar.json");
      byte[] b = new byte[in.available()];
      int n = 0;
      while (n < b.length) { int r = in.read(b, n, b.length - n); if (r < 0) break; n += r; }
      in.close();
      JSONArray cats = new JSONObject(new String(b, 0, n, "UTF-8")).getJSONArray("categories");
      for (int i = 0; i < cats.length(); i++) if (cats.getJSONObject(i).getString("id").equals(id)) return cats.getJSONObject(i);
    } catch (Exception ignored) { }
    return null;
  }

  /** Posts the reminder. force = a manual test (ignores the on/off and done flags). */
  static void post(Context c, String id, boolean force) {
    Store s = new Store(c);
    Arabic.latin = s.latin();
    if (!force && (!s.nOn(id) || s.nDone(id))) return;
    NotificationManager nm = (NotificationManager) c.getSystemService(Context.NOTIFICATION_SERVICE);
    if (!nm.areNotificationsEnabled()) { NLog.add(c, "reminder:" + id + " skipped: notifications disabled in system"); return; }
    NLog.add(c, "reminder:" + id + " posting (force=" + force + ")");
    String title, text, openLabel;
    int pTotal = 0, pDone = 0;
    if (id.equals("morning") || id.equals("evening")) {
      boolean m = id.equals("morning");
      title = m ? "أذكار الصباح" : "أذكار المساء";
      openLabel = "ابدأ الأذكار";
      JSONObject g = category(c, id);
      int total = 0, done = 0;
      try {
        JSONArray it = g.getJSONArray("items");
        total = it.length();
        for (int i = 0; i < total; i++) if (s.dhikr(id, i) >= it.getJSONObject(i).getInt("count")) done++;
      } catch (Exception ignored) { }
      pTotal = total; pDone = done;
      if (!force && total > 0 && done >= total) return; // already finished today
      String lead = m ? "ابدأ يومك بذكر الله" : "اختم يومك بذكر الله";
      text = done == 0 ? lead + " · " + Screens.arDigits(total + "") + " ذكراً بانتظارك"
          : "أنجزت " + Screens.arDigits(done + "") + " من " + Screens.arDigits(total + "") + " · أكمل أذكارك";
    } else if (id.equals("wird")) {
      title = "وردك اليومي";
      openLabel = "تابع القراءة";
      int[] lr = s.lastRead();
      text = lr == null ? "ابدأ قراءتك اليوم من سورة " + Surahs.NAMES[0]
          : "تابع من سورة " + Surahs.NAMES[lr[0] - 1] + " · الآية " + Screens.arDigits(lr[1] + "");
    } else {
      title = "يوم الجمعة";
      openLabel = "افتح سورة الكهف";
      text = "حان وقت قراءة سورة الكهف";
    }
    RemoteViews big = new RemoteViews(c.getPackageName(), R.layout.notif_big);
    NotifArt.fill(c, big, title);
    big.setTextViewText(R.id.n_sub, text.replace(" · ", "\n"));
    big.setViewVisibility(R.id.n_ctl, android.view.View.GONE);
    if (pTotal > 0) {
      big.setProgressBar(R.id.n_bar, pTotal, pDone, false);
      big.setTextViewText(R.id.n_t1, Screens.arDigits(pDone + "") + " / " + Screens.arDigits(pTotal + ""));
      big.setViewVisibility(R.id.n_t2, android.view.View.GONE);
    } else {
      big.setViewVisibility(R.id.n_bar, android.view.View.GONE);
      big.setViewVisibility(R.id.n_times, android.view.View.GONE);
    }
    RemoteViews small = new RemoteViews(c.getPackageName(), R.layout.notif_small);
    small.setImageViewBitmap(R.id.n_art, NotifArt.art(c));
    small.setTextViewText(R.id.n_title, title);
    small.setTextViewText(R.id.n_sub, text);
    small.setViewVisibility(R.id.n_play, android.view.View.GONE);
    Notification.Builder b = Build.VERSION.SDK_INT >= 26 ? new Notification.Builder(c, channelOf(id)) : new Notification.Builder(c);
    b.setSmallIcon(R.drawable.ic_notif)
        .setContentTitle(title)
        .setContentText(text)
        .setStyle(new Notification.DecoratedCustomViewStyle())
        .setCustomContentView(small)
        .setCustomBigContentView(big)
        .setLargeIcon(NotifArt.icon(c))
        .setColor(0xFF114232)
        .setCategory(Notification.CATEGORY_REMINDER)
        .setAutoCancel(true)
        .setContentIntent(open(c, id))
        .addAction(0, openLabel, open(c, id))
        .addAction(0, "بعد " + Screens.arDigits(snoozeMinutes(id) + "") + " د", bc(c, A_SNOOZE, id, 4))
        .addAction(0, "تم", bc(c, A_DONE, id, 3));
    if (Build.VERSION.SDK_INT < 26) b.setPriority(Notification.PRIORITY_DEFAULT);
    safeNotify(c, nm, 1000 + index(id), b, channelOf(id), title, text, open(c, id), "reminder:" + id);
  }

  static final int UPD_ID = 3001;

  static boolean isActive(NotificationManager nm, int id) {
    try {
      for (android.service.notification.StatusBarNotification sbn : nm.getActiveNotifications()) if (sbn.getId() == id) return true;
    } catch (Throwable ignored) { }
    return false;
  }

  /** Fallback chain: 0 = custom card + decorated style, 1 = custom card without a style, 2 = standard notification. Every step is logged. */
  static void safeNotify(Context c, NotificationManager nm, int id, Notification.Builder b, String channel, String title, String text, PendingIntent tap, String tag) {
    chain(c.getApplicationContext(), nm, id, b, channel, title, text, tap, tag, 0);
  }

  static void chain(Context c, NotificationManager nm, int id, Notification.Builder b, String channel, String title, String text, PendingIntent tap, String tag, int step) {
    String[] names = {"custom+decorated", "custom plain", "standard"};
    try {
      Notification n;
      if (step == 0) n = b.build();
      else if (step == 1) { b.setStyle(null); n = b.build(); }
      else {
        Notification.Builder f = Build.VERSION.SDK_INT >= 26 ? new Notification.Builder(c, channel) : new Notification.Builder(c);
        f.setSmallIcon(R.drawable.ic_notif).setContentTitle(title).setContentText(text)
            .setStyle(new Notification.BigTextStyle().bigText(text)).setColor(0xFF114232).setAutoCancel(true).setContentIntent(tap);
        n = f.build();
      }
      nm.notify(id, n);
      NLog.add(c, tag + " [" + names[step] + "] notify returned ok");
    } catch (Throwable t) {
      NLog.add(c, tag + " [" + names[step] + "] EXCEPTION " + t);
      if (step < 2) chain(c, nm, id, b, channel, title, text, tap, tag, step + 1);
      return;
    }
    final int st = step;
    new android.os.Handler(android.os.Looper.getMainLooper()).postDelayed(() -> {
      boolean act = isActive(nm, id);
      NLog.add(c, tag + " [" + names[st] + "] active in shade = " + act);
      if (!act && st < 2) chain(c, nm, id, b, channel, title, text, tap, tag, st + 1);
    }, 1500);
  }

  /** Test: a plain standard notification (no custom views at all). */
  static void postPlainTest(Context c) {
    NotificationManager nm = (NotificationManager) c.getSystemService(Context.NOTIFICATION_SERVICE);
    channels(c);
    String title = "اختبار: إشعار عادي", text = "إذا ظهر هذا الإشعار فالإشعارات تعمل في الجهاز";
    Notification.Builder f = Build.VERSION.SDK_INT >= 26 ? new Notification.Builder(c, "adhkar") : new Notification.Builder(c);
    f.setSmallIcon(R.drawable.ic_notif).setContentTitle(title).setContentText(text).setColor(0xFF114232).setAutoCancel(true);
    try {
      nm.notify(3999, f.build());
      NLog.add(c, "test plain [standard] notify returned ok");
    } catch (Throwable t) { NLog.add(c, "test plain [standard] EXCEPTION " + t); return; }
    final Context ac = c.getApplicationContext();
    new android.os.Handler(android.os.Looper.getMainLooper()).postDelayed(() -> NLog.add(ac, "test plain active in shade = " + isActive(nm, 3999)), 1500);
  }

  /** "A new version is available" card. Returns true when it was posted. */
  static boolean postUpdate(Context c, String vn) {
    NotificationManager nm = (NotificationManager) c.getSystemService(Context.NOTIFICATION_SERVICE);
    if (!nm.areNotificationsEnabled()) { NLog.add(c, "update: skipped, notifications disabled"); return false; }
    channels(c);
    Arabic.latin = new Store(c).latin();
    String title = "تحديث جديد متاح";
    String text = vn.isEmpty() ? "يتوفر إصدار أحدث من القرآن الكريم" : "الإصدار " + Screens.arDigits(vn) + " متاح للتحميل";
    Intent oi = new Intent(c, MainActivity.class).putExtra("open", "update").setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP | Intent.FLAG_ACTIVITY_SINGLE_TOP);
    PendingIntent open = PendingIntent.getActivity(c, 77, oi, PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
    Intent li = new Intent(A_LATER).setComponent(new ComponentName(c, NotifReceiver.class)).putExtra("id", "update");
    PendingIntent later = PendingIntent.getBroadcast(c, 78, li, PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
    RemoteViews big = new RemoteViews(c.getPackageName(), R.layout.notif_big);
    NotifArt.fill(c, big, title);
    big.setTextViewText(R.id.n_sub, text);
    big.setViewVisibility(R.id.n_ctl, android.view.View.GONE);
    big.setViewVisibility(R.id.n_bar, android.view.View.GONE);
    big.setViewVisibility(R.id.n_times, android.view.View.GONE);
    RemoteViews small = new RemoteViews(c.getPackageName(), R.layout.notif_small);
    small.setImageViewBitmap(R.id.n_art, NotifArt.art(c));
    small.setTextViewText(R.id.n_title, title);
    small.setTextViewText(R.id.n_sub, text);
    small.setViewVisibility(R.id.n_play, android.view.View.GONE);
    Notification.Builder b = Build.VERSION.SDK_INT >= 26 ? new Notification.Builder(c, "updates") : new Notification.Builder(c);
    b.setSmallIcon(R.drawable.ic_notif).setContentTitle(title).setContentText(text)
        .setStyle(new Notification.DecoratedCustomViewStyle())
        .setCustomContentView(small).setCustomBigContentView(big)
        .setLargeIcon(NotifArt.icon(c)).setColor(0xFF114232)
        .setCategory(Notification.CATEGORY_RECOMMENDATION)
        .setAutoCancel(true).setContentIntent(open)
        .addAction(0, "تحديث الآن", open)
        .addAction(0, "لاحقاً", later);
    if (Build.VERSION.SDK_INT < 26) b.setPriority(Notification.PRIORITY_DEFAULT);
    safeNotify(c, nm, UPD_ID, b, "updates", title, text, open, "update");
    return true;
  }
}
