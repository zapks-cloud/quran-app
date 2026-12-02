package com.zaidlh.quran_app;

import android.app.job.JobInfo;
import android.app.job.JobParameters;
import android.app.job.JobScheduler;
import android.app.job.JobService;
import android.content.ComponentName;
import android.content.Context;
import org.json.JSONObject;

/** Once-a-day background check of update.json. Notifies once per new version. */
public final class UpdateJob extends JobService {
  static final int JOB_ID = 7001;

  /** Arms (or cancels, when the setting is off) the daily check. Keeps an already pending job so its timer is not reset. */
  static void schedule(Context c) {
    try {
      JobScheduler js = (JobScheduler) c.getSystemService(Context.JOB_SCHEDULER_SERVICE);
      if (!new Store(c).updOn()) { js.cancel(JOB_ID); return; }
      if (js.getPendingJob(JOB_ID) != null) return;
      js.schedule(new JobInfo.Builder(JOB_ID, new ComponentName(c, UpdateJob.class))
          .setPeriodic(24L * 60 * 60 * 1000)
          .setRequiredNetworkType(JobInfo.NETWORK_TYPE_ANY)
          .setPersisted(true).build());
    } catch (Exception ignored) { }
  }

  static int installedCode(Context c) {
    try { return c.getPackageManager().getPackageInfo(c.getPackageName(), 0).versionCode; } catch (Exception e) { return Integer.MAX_VALUE; }
  }

  @Override public boolean onStartJob(final JobParameters p) {
    new Thread(() -> {
      try {
        Store s = new Store(this);
        if (s.updOn()) {
          JSONObject j = new JSONObject(Api.httpGet(MainActivity.UPDATE_URL));
          int vc = j.getInt("versionCode");
          if (vc > installedCode(this) && vc > s.updNotified() && j.getString("apkUrl").startsWith("https://")) {
            if (Notifs.postUpdate(this, j.optString("versionName", ""))) s.setUpdNotified(vc);
          }
        }
      } catch (Exception ignored) { }
      jobFinished(p, false);
    }).start();
    return true;
  }

  @Override public boolean onStopJob(JobParameters p) { return true; }
}
