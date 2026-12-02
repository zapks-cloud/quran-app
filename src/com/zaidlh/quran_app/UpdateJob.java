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
    armAlarm(c, 6L * 60 * 60 * 1000);
    try {
      JobScheduler js = (JobScheduler) c.getSystemService(Context.JOB_SCHEDULER_SERVICE);
      js.cancel(7001);
      if (!new Store(c).updOn()) { js.cancel(JOB_ID); return; }
      if (js.getPendingJob(JOB_ID) != null) return;
      js.schedule(new JobInfo.Builder(JOB_ID, new ComponentName(c, UpdateJob.class))
          .setPeriodic(6L * 60 * 60 * 1000)
          .setRequiredNetworkType(JobInfo.NETWORK_TYPE_ANY)
          .setPersisted(true).build());
    } catch (Exception ignored) { }
  }

  static final String A_CHECK = "com.zaidlh.quran_app.UPD_CHECK";

  /** Fetches update.json and posts the notification once per new version. Call off the main thread. */
  static void check(Context c) {
    try {
      Store s = new Store(c);
      if (!s.updOn()) { NLog.add(c, "update check skipped: toggle off"); return; }
      JSONObject j = new JSONObject(Api.httpGet(MainActivity.UPDATE_URL));
      int vc = j.getInt("versionCode");
      NLog.add(c, "update check: remote vc=" + vc + " installed=" + installedCode(c) + " notified=" + s.updNotified());
      if (vc > installedCode(c) && vc > s.updNotified() && j.getString("apkUrl").startsWith("https://")) {
        if (Notifs.postUpdate(c, j.optString("versionName", ""))) s.setUpdNotified(vc);
      }
    } catch (Exception e) { NLog.add(c, "update check FAILED " + e); }
  }

  /** Second, independent path: an inexact alarm about every 6h (some OEMs delay JobScheduler). */
  static void armAlarm(Context c, long delayMs) {
    try {
      android.app.AlarmManager am = (android.app.AlarmManager) c.getSystemService(Context.ALARM_SERVICE);
      android.app.PendingIntent pi = android.app.PendingIntent.getBroadcast(c, 79, new android.content.Intent(A_CHECK).setComponent(new ComponentName(c, NotifReceiver.class)).putExtra("id", "update"), android.app.PendingIntent.FLAG_UPDATE_CURRENT | android.app.PendingIntent.FLAG_IMMUTABLE);
      if (!new Store(c).updOn()) { am.cancel(pi); return; }
      am.setAndAllowWhileIdle(android.app.AlarmManager.RTC_WAKEUP, System.currentTimeMillis() + delayMs, pi);
    } catch (Exception ignored) { }
  }

  static int installedCode(Context c) {
    try { return c.getPackageManager().getPackageInfo(c.getPackageName(), 0).versionCode; } catch (Exception e) { return Integer.MAX_VALUE; }
  }

  @Override public boolean onStartJob(final JobParameters p) {
    NLog.add(this, "update job started");
    new Thread(() -> {
      check(this);
      jobFinished(p, false);
    }).start();
    return true;
  }

  @Override public boolean onStopJob(JobParameters p) { return true; }
}
