package com.zaidlh.quran_app;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.app.Service;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.graphics.drawable.Icon;
import android.media.MediaMetadata;
import android.media.session.MediaSession;
import android.media.session.PlaybackState;
import android.os.Build;
import android.os.IBinder;

/** Foreground media service: keeps the process alive during playback and shows the media notification. */
public final class PlaybackService extends Service {
  static final int ID = 2001;
  static final String CH = "playback";
  static PlaybackService inst;
  MediaSession session;

  static void ensureChannel(Context c) {
    if (Build.VERSION.SDK_INT < 26) return;
    NotificationChannel ch = new NotificationChannel(CH, "تشغيل القرآن", NotificationManager.IMPORTANCE_LOW);
    ch.setDescription("أزرار التحكم بتلاوة السورة");
    ch.setLockscreenVisibility(Notification.VISIBILITY_PUBLIC);
    ch.setShowBadge(false);
    ((NotificationManager) c.getSystemService(Context.NOTIFICATION_SERVICE)).createNotificationChannel(ch);
  }

  /** Called by the surah screen when playback state changed. */
  static void sync(Context c) {
    SurahScreen s = SurahScreen.live;
    boolean want = s != null && s.wantNotification();
    if (inst != null) { inst.refresh(); return; }
    if (!want) return;
    try {
      Intent i = new Intent(c, PlaybackService.class);
      if (Build.VERSION.SDK_INT >= 26) c.startForegroundService(i); else c.startService(i);
    } catch (Exception ignored) { }
  }

  static void stopIfIdle() {
    if (inst != null && SurahScreen.live == null) inst.shutdown();
  }

  @Override public void onCreate() {
    super.onCreate();
    inst = this;
    ensureChannel(this);
    session = new MediaSession(this, "quran");
    session.setCallback(new MediaSession.Callback() {
      @Override public void onPlay() { SurahScreen s = SurahScreen.live; if (s != null && !s.playing) s.toggle(); }
      @Override public void onPause() { SurahScreen s = SurahScreen.live; if (s != null && s.playing) s.toggle(); }
      @Override public void onSkipToNext() { SurahScreen s = SurahScreen.live; if (s != null) s.step(1); }
      @Override public void onSkipToPrevious() { SurahScreen s = SurahScreen.live; if (s != null) s.step(-1); }
      @Override public void onStop() { SurahScreen s = SurahScreen.live; if (s != null && s.playing) s.toggle(); }
    });
    session.setActive(true);
  }

  @Override public int onStartCommand(Intent i, int flags, int id) {
    String act = i == null ? null : i.getAction();
    SurahScreen s = SurahScreen.live;
    if (act != null && s != null) {
      if (act.equals("PP")) s.toggle();
      else if (act.equals("NEXT")) s.step(1);
      else if (act.equals("PREV")) s.step(-1);
    }
    refresh();
    return START_NOT_STICKY;
  }

  PendingIntent act(String a, int code) {
    Intent i = new Intent(this, PlaybackService.class).setAction(a);
    return PendingIntent.getService(this, code, i, PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
  }

  void refresh() {
    SurahScreen s = SurahScreen.live;
    if (s == null || !s.wantNotification()) { shutdown(); return; }
    Arabic.latin = s.a.store.latin();
    boolean playing = s.playing;
    String title = "سورة " + Surahs.NAMES[s.n - 1];
    String sub = s.ayahs == null ? "" : "الآية " + Arabic.toAr(s.cur + 1) + " من " + Arabic.toAr(s.ayahs.length);
    int ri = Math.max(0, java.util.Arrays.asList(Api.RECITER_IDS).indexOf(s.a.store.reciter()));
    String reciter = Api.RECITER_NAMES[ri];
    session.setMetadata(new MediaMetadata.Builder()
        .putString(MediaMetadata.METADATA_KEY_TITLE, title + " · " + sub)
        .putString(MediaMetadata.METADATA_KEY_ARTIST, reciter)
        .putString(MediaMetadata.METADATA_KEY_ALBUM, "القرآن الكريم").build());
    session.setPlaybackState(new PlaybackState.Builder()
        .setActions(PlaybackState.ACTION_PLAY | PlaybackState.ACTION_PAUSE | PlaybackState.ACTION_PLAY_PAUSE | PlaybackState.ACTION_SKIP_TO_NEXT | PlaybackState.ACTION_SKIP_TO_PREVIOUS | PlaybackState.ACTION_STOP)
        .setState(playing ? PlaybackState.STATE_PLAYING : PlaybackState.STATE_PAUSED, PlaybackState.PLAYBACK_POSITION_UNKNOWN, 1f).build());
    Intent oi = new Intent(this, MainActivity.class).setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP | Intent.FLAG_ACTIVITY_SINGLE_TOP);
    PendingIntent open = PendingIntent.getActivity(this, 5, oi, PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
    Notification.Builder b = Build.VERSION.SDK_INT >= 26 ? new Notification.Builder(this, CH) : new Notification.Builder(this);
    b.setSmallIcon(R.drawable.ic_notif)
        .setContentTitle(title)
        .setContentText(sub + " · " + reciter)
        .setColor(0xFF114232)
        .setVisibility(Notification.VISIBILITY_PUBLIC)
        .setCategory(Notification.CATEGORY_TRANSPORT)
        .setOnlyAlertOnce(true)
        .setShowWhen(false)
        .setOngoing(playing)
        .setContentIntent(open)
        .addAction(new Notification.Action.Builder(Icon.createWithResource(this, R.drawable.ic_n_prev), "السابقة", act("PREV", 1)).build())
        .addAction(new Notification.Action.Builder(Icon.createWithResource(this, playing ? R.drawable.ic_n_pause : R.drawable.ic_n_play), playing ? "إيقاف مؤقت" : "تشغيل", act("PP", 2)).build())
        .addAction(new Notification.Action.Builder(Icon.createWithResource(this, R.drawable.ic_n_next), "التالية", act("NEXT", 3)).build())
        .setStyle(new Notification.MediaStyle().setMediaSession(session.getSessionToken()).setShowActionsInCompactView(0, 1, 2));
    if (Build.VERSION.SDK_INT < 26) b.setPriority(Notification.PRIORITY_LOW);
    Notification n = b.build();
    try {
      if (playing) {
        if (Build.VERSION.SDK_INT >= 29) startForeground(ID, n, android.content.pm.ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK);
        else startForeground(ID, n);
      } else {
        stopForeground(false);
        ((NotificationManager) getSystemService(Context.NOTIFICATION_SERVICE)).notify(ID, n);
      }
    } catch (Exception e) {
      shutdown();
    }
  }

  void shutdown() {
    try { stopForeground(true); } catch (Exception ignored) { }
    ((NotificationManager) getSystemService(Context.NOTIFICATION_SERVICE)).cancel(ID);
    stopSelf();
  }

  @Override public void onDestroy() {
    inst = null;
    if (session != null) { session.setActive(false); session.release(); session = null; }
    super.onDestroy();
  }

  @Override public IBinder onBind(Intent i) { return null; }
}
