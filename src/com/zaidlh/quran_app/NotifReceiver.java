package com.zaidlh.quran_app;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;

final class NotifReceiver extends BroadcastReceiver {
  @Override public void onReceive(Context c, Intent i) {
    String a = i.getAction(), id = i.getStringExtra("id");
    if (a == null || id == null) return;
    if (a.equals(UpdateJob.A_CHECK)) { NLog.add(c, "update alarm fired"); final android.content.BroadcastReceiver.PendingResult pr = goAsync(); new Thread(() -> { UpdateJob.check(c); UpdateJob.armAlarm(c, 24L * 60 * 60 * 1000); pr.finish(); }).start(); return; }
    if (a.equals(Notifs.A_LATER)) { ((android.app.NotificationManager) c.getSystemService(Context.NOTIFICATION_SERVICE)).cancel(Notifs.UPD_ID); return; }
    if (a.equals(Notifs.A_FIRE)) { Notifs.post(c, id, false); Notifs.schedule(c, id); }
    else if (a.equals(Notifs.A_REPOST)) Notifs.post(c, id, false);
    else if (a.equals(Notifs.A_SNOOZE)) Notifs.snooze(c, id);
    else if (a.equals(Notifs.A_DONE)) { new Store(c).setNDone(id); Notifs.cancelShown(c, id); }
  }
}
