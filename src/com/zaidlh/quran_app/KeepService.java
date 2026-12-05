package com.zaidlh.quran_app;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.app.Service;
import android.content.Context;
import android.content.Intent;
import android.os.Build;
import android.os.Handler;
import android.os.IBinder;
import android.os.Looper;

/** Optional last-resort service (settings toggle, off by default): a silent minimum-importance notification keeps the process alive and checks update.json every chosen interval. */
public final class KeepService extends Service {
  static final int ID = 7003;
  static volatile boolean running;
  final Handler h = new Handler(Looper.getMainLooper());
  final Runnable tick = new Runnable() { @Override public void run() {
    final Context c = getApplicationContext();
    new Thread(() -> UpdateJob.run(c, "service")).start();
    h.postDelayed(this, Math.max(1, new Store(c).updMin()) * 60000L);
  } };

  static void start(Context c) {
    try {
      Intent i = new Intent(c, KeepService.class);
      if (Build.VERSION.SDK_INT >= 26) c.startForegroundService(i); else c.startService(i);
    } catch (Throwable t) { NLog.add(c, "keep service start FAILED " + t); }
  }
  static void stop(Context c) { try { c.stopService(new Intent(c, KeepService.class)); } catch (Throwable ignored) { } }
  /** Starts or stops it to match the setting. */
  static void sync(Context c) {
    Store s = new Store(c);
    if (s.keepSvc() && s.updOn() && s.updMin() > 0) { if (!running) start(c); } else stop(c);
  }

  @Override public void onCreate() {
    super.onCreate();
    NotificationManager nm = (NotificationManager) getSystemService(Context.NOTIFICATION_SERVICE);
    if (Build.VERSION.SDK_INT >= 26) {
      NotificationChannel ch = new NotificationChannel("keep", "فحص التحديثات في الخلفية", NotificationManager.IMPORTANCE_MIN);
      ch.setShowBadge(false);
      nm.createNotificationChannel(ch);
    }
    Intent oi = new Intent(this, MainActivity.class).setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_SINGLE_TOP);
    PendingIntent open = PendingIntent.getActivity(this, 8, oi, PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
    Notification.Builder b = Build.VERSION.SDK_INT >= 26 ? new Notification.Builder(this, "keep") : new Notification.Builder(this);
    b.setSmallIcon(R.drawable.ic_notif).setContentTitle("فحص التحديثات يعمل في الخلفية").setContentText("يمكنك إيقافه من الإعدادات")
        .setOngoing(true).setShowWhen(false).setContentIntent(open);
    if (Build.VERSION.SDK_INT < 26) b.setPriority(Notification.PRIORITY_MIN);
    try {
      if (Build.VERSION.SDK_INT >= 34) startForeground(ID, b.build(), 0x40000000); // FOREGROUND_SERVICE_TYPE_SPECIAL_USE
      else startForeground(ID, b.build());
      running = true;
      NLog.add(this, "keep service started");
    } catch (Throwable t) { NLog.add(this, "keep service startForeground FAILED " + t); stopSelf(); }
  }

  @Override public int onStartCommand(Intent i, int f, int id) {
    h.removeCallbacks(tick);
    h.postDelayed(tick, 3000);
    return START_STICKY;
  }

  @Override public void onDestroy() {
    running = false;
    h.removeCallbacks(tick);
    NLog.add(this, "keep service stopped");
    super.onDestroy();
  }

  @Override public IBinder onBind(Intent i) { return null; }
}
