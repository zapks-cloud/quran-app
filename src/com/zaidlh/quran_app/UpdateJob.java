package com.zaidlh.quran_app;

import android.app.job.JobInfo;
import android.app.job.JobParameters;
import android.app.job.JobScheduler;
import android.app.job.JobService;
import android.content.ComponentName;
import android.content.Context;
import org.json.JSONObject;

/** Every-6-hours background check of update.json. Notifies once per new version. */
public final class UpdateJob extends JobService {
  static final int JOB_ID = 7002;

  /** Arms (or cancels, when the setting is off) the daily check. Keeps an already pending job so its timer is not reset. */
  static void schedule(Context c) {
    armAlarm(c, bgMs(c));
    fgRestart(c);
    KeepService.sync(c);
    try {
      JobScheduler js = (JobScheduler) c.getSystemService(Context.JOB_SCHEDULER_SERVICE);
      js.cancel(7001);
      Store st = new Store(c);
      if (!st.updOn() || st.updMin() <= 0) { js.cancel(JOB_ID); return; }
      JobInfo pend = js.getPendingJob(JOB_ID);
      if (pend != null && pend.getIntervalMillis() == bgMs(c)) return;
      if (pend != null) js.cancel(JOB_ID);
      int rc = js.schedule(new JobInfo.Builder(JOB_ID, new ComponentName(c, UpdateJob.class))
          .setPeriodic(bgMs(c))
          .setRequiredNetworkType(JobInfo.NETWORK_TYPE_ANY)
          .setPersisted(true).build());
      NLog.add(c, "update job scheduled every " + bgMs(c) / 60000 + " min, result=" + (rc == JobScheduler.RESULT_SUCCESS ? "SUCCESS" : "FAILURE"));
    } catch (Exception e) { NLog.add(c, "update job schedule EXCEPTION " + e); }
  }

  /** Background interval: Android's JobScheduler floor is 15 min, so the "1 min" choice runs every 15 min in the background. */
  static long bgMs(Context c) { return Math.max(15, new Store(c).updMin()) * 60L * 1000; }

  // ---- foreground checks: every chosen interval (1 min possible) while the app is open or playback runs ----
  static boolean fgApp, fgSvc;
  static final android.os.Handler FG = new android.os.Handler(android.os.Looper.getMainLooper());
  static Runnable fgTick;
  static void fgApp(Context c, boolean on) { fgApp = on; fgRestart(c); }
  static void fgSvc(Context c, boolean on) { fgSvc = on; fgRestart(c); }
  static void fgRestart(final Context c0) {
    final Context c = c0.getApplicationContext();
    if (fgTick != null) FG.removeCallbacks(fgTick);
    fgTick = null;
    if (!(fgApp || fgSvc) || !new Store(c).updOn() || new Store(c).updMin() <= 0) return;
    final long every = new Store(c).updMin() * 60L * 1000;
    fgTick = new Runnable() { @Override public void run() {
      if (!(fgApp || fgSvc)) return;
      new Thread(() -> { BgRuns.mark(c, "app"); check(c, true); }).start();
      FG.postDelayed(this, every);
    } };
    FG.postDelayed(fgTick, 5000);
  }

  static final String A_CHECK = "com.zaidlh.quran_app.UPD_CHECK";

  /** Fetches update.json and posts the notification once per new version. Call off the main thread. */
  static void check(Context c) { check(c, false); }

  /** One background check, with its source (job / alarm / boot / service / app) recorded for the diagnostics screen. */
  static void run(Context c, String src) {
    BgRuns.mark(c, src);
    NLog.add(c, "bg check run: " + src);
    check(c, false);
  }

  static void check(Context c, boolean quiet) {
    try {
      Store s = new Store(c);
      if (!s.updOn()) { if (!quiet) NLog.add(c, "update check skipped: toggle off"); return; }
      JSONObject j = new JSONObject(Api.httpGet(MainActivity.updateUrl()));
      int vc = j.getInt("versionCode");
      if (!quiet || vc > installedCode(c)) NLog.add(c, "update check: remote vc=" + vc + " installed=" + installedCode(c) + " notified=" + s.updNotified());
      if (vc > installedCode(c) && vc > s.updNotified() && j.getString("apkUrl").startsWith("https://")) {
        if (Notifs.postUpdate(c, j.optString("versionName", ""))) s.setUpdNotified(vc);
      }
    } catch (Exception e) { if (!quiet) NLog.add(c, "update check FAILED " + e); }
  }

  /** Second, independent path: an inexact alarm about every 6h (some OEMs delay JobScheduler). */
  static void armAlarm(Context c, long delayMs) {
    try {
      android.app.AlarmManager am = (android.app.AlarmManager) c.getSystemService(Context.ALARM_SERVICE);
      android.app.PendingIntent pi = android.app.PendingIntent.getBroadcast(c, 79, new android.content.Intent(A_CHECK).setComponent(new ComponentName(c, NotifReceiver.class)).putExtra("id", "update"), android.app.PendingIntent.FLAG_UPDATE_CURRENT | android.app.PendingIntent.FLAG_IMMUTABLE);
      if (!new Store(c).updOn() || new Store(c).updMin() <= 0) { am.cancel(pi); return; }
      long at = System.currentTimeMillis() + delayMs;
      String kind = "inexact";
      try {
        if (android.os.Build.VERSION.SDK_INT < 31 || am.canScheduleExactAlarms()) { am.setExactAndAllowWhileIdle(android.app.AlarmManager.RTC_WAKEUP, at, pi); kind = "exact"; }
        else am.setAndAllowWhileIdle(android.app.AlarmManager.RTC_WAKEUP, at, pi);
      } catch (SecurityException se) { am.setAndAllowWhileIdle(android.app.AlarmManager.RTC_WAKEUP, at, pi); }
      c.getSharedPreferences("bgruns", Context.MODE_PRIVATE).edit().putString("alarm_kind", kind).putLong("alarm_at", at).apply();
    } catch (Exception e) { NLog.add(c, "update alarm arm EXCEPTION " + e); }
  }

  static int installedCode(Context c) {
    try { return c.getPackageManager().getPackageInfo(c.getPackageName(), 0).versionCode; } catch (Exception e) { return Integer.MAX_VALUE; }
  }

  @Override public boolean onStartJob(final JobParameters p) {
    new Thread(() -> {
      run(this, "job");
      jobFinished(p, false);
    }).start();
    return true;
  }

  @Override public boolean onStopJob(JobParameters p) { return true; }
}
