package com.zaidlh.quran_app;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;

/** Re-arms the reminders after a reboot, an app update or a clock/timezone change. */
public final class BootReceiver extends BroadcastReceiver {
  @Override public void onReceive(Context c, Intent i) { Notifs.channels(c); Notifs.scheduleAll(c); UpdateJob.schedule(c); if (i.getAction() != null && (i.getAction().equals(Intent.ACTION_BOOT_COMPLETED) || i.getAction().equals(Intent.ACTION_MY_PACKAGE_REPLACED))) { final android.content.BroadcastReceiver.PendingResult pr = goAsync(); new Thread(() -> { NLog.add(c, "boot: update check"); UpdateJob.check(c); pr.finish(); }).start(); } }
}
