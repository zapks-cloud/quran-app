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
import android.os.Handler;
import android.os.IBinder;
import android.widget.RemoteViews;

/** Foreground media service: keeps the process alive during playback and shows the media notification. */
public final class PlaybackService extends Service {
  static final int ID = 2001;
  static final String CH = "playback2";
  static PlaybackService inst;
  MediaSession session;
  final Handler h = new Handler();
  final Runnable tick = new Runnable() { @Override public void run() { SurahScreen s = SurahScreen.live; if (s != null && s.playing && inst == PlaybackService.this) { refresh(); h.postDelayed(this, 1000); } } };

  static String fmt(int ms) { int t = Math.max(0, ms / 1000); return Arabic.toAr(t / 60) + ":" + Arabic.toAr(t % 60 / 10) + Arabic.toAr(t % 10); }

  static void ensureChannel(Context c) {
    if (Build.VERSION.SDK_INT < 26) return;
    NotificationManager nm = (NotificationManager) c.getSystemService(Context.NOTIFICATION_SERVICE);
    try { nm.deleteNotificationChannel("playback"); } catch (Throwable ignored) { }
    // default importance (no sound, no vibration): the old LOW channel was filed under "Silent" and could be folded by the OEM
    NotificationChannel ch = new NotificationChannel(CH, "تشغيل القرآن", NotificationManager.IMPORTANCE_DEFAULT);
    ch.setDescription("أزرار التحكم بتلاوة السورة");
    ch.setLockscreenVisibility(Notification.VISIBILITY_PUBLIC);
    ch.setShowBadge(false);
    ch.setSound(null, null);
    ch.enableVibration(false);
    nm.createNotificationChannel(ch);
  }

  /** Called by the surah screen when playback state changed. */
  static void sync(Context c) {
    SurahScreen s = SurahScreen.live;
    boolean want = s != null && s.wantNotification();
    if (inst != null && !inst.dead) { inst.refresh(); return; }
    NLog.add(c, "playback sync: service not running, want=" + want);
    if (!want) return;
    try {
      Intent i = new Intent(c, PlaybackService.class);
      if (Build.VERSION.SDK_INT >= 26) c.startForegroundService(i); else c.startService(i);
      NLog.add(c, "playback startForegroundService called");
    } catch (Throwable t) { NLog.add(c, "playback startForegroundService EXCEPTION " + t); }
  }

  static long keepUntil;
  boolean dead;

  static void stopIfIdle() {
    if (System.currentTimeMillis() < keepUntil) return; // a surah skip is in progress: keep the service and session alive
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
      @Override public void onSkipToNext() { SurahScreen s = SurahScreen.live; skipSurah(1); }
      @Override public void onSkipToPrevious() { SurahScreen s = SurahScreen.live; skipSurah(-1); }
      @Override public void onSeekTo(long pos) { SurahScreen s = SurahScreen.live; if (s != null && s.mp != null && s.mpReady) { try { s.mp.seekTo((int) pos); } catch (Exception ignored) { } refresh(); } }
      @Override public void onStop() { SurahScreen s = SurahScreen.live; if (s != null && s.playing) s.toggle(); }
    });
    session.setActive(true);
    UpdateJob.fgSvc(this, true);
  }

  @Override public int onStartCommand(Intent i, int flags, int id) {
    NLog.add(this, "playback onStartCommand action=" + (i == null ? null : i.getAction()));
    String act = i == null ? null : i.getAction();
    SurahScreen s = SurahScreen.live;
    if (act != null && s != null) {
      if (act.equals("PP")) s.toggle();
      else if (act.equals("NEXT")) { skipSurah(1); return START_NOT_STICKY; }
      else if (act.equals("PREV")) { skipSurah(-1); return START_NOT_STICKY; }
    }
    refresh();
    return START_NOT_STICKY;
  }

  /** Next/previous buttons jump a whole surah and start it from ayah 1; wraps 114 -> 1 and 1 -> 114. */
  void skipSurah(final int d) {
    final SurahScreen s = SurahScreen.live;
    if (s == null) return;
    Reciters.R rc = Reciters.get(s.a, s.a.store.reciter());
    int nx0 = s.n;
    for (int k = 0; k < 114; k++) { nx0 = d > 0 ? (nx0 >= 114 ? 1 : nx0 + 1) : (nx0 <= 1 ? 114 : nx0 - 1); if (rc.has[nx0]) break; }
    final int nx = nx0;
    keepUntil = System.currentTimeMillis() + 4000;
    NLog.add(this, "playback skip surah " + s.n + " -> " + nx);
    s.a.ui.post(() -> s.a.openSurah(nx, 1, true));
  }

  PendingIntent act(String a, int code) {
    Intent i = new Intent(this, PlaybackService.class).setAction(a);
    return PendingIntent.getService(this, code, i, PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
  }

  void refresh() {
    try { refresh0(); } catch (Throwable t) {
      { StackTraceElement[] st = t.getStackTrace(); logOnce("playback refresh EXCEPTION " + t + (st.length > 0 ? " at " + st[0] : "") + (st.length > 1 ? " < " + st[1] : "")); }
      if (dead || session == null) return;
      try {
        SurahScreen s = SurahScreen.live;
        String title = s == null ? "القرآن الكريم" : "سورة " + Surahs.NAMES[s.n - 1];
        Intent oi = new Intent(this, MainActivity.class).setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP | Intent.FLAG_ACTIVITY_SINGLE_TOP);
        post(plain(title, "تلاوة القرآن", PendingIntent.getActivity(this, 5, oi, PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE)), s != null && s.playing);
      } catch (Throwable t2) { logOnce("playback plain fallback EXCEPTION " + t2); }
    }
  }

  void refresh0() {
    if (session == null || dead) throw new IllegalStateException("service/session already stopped");
    SurahScreen s = SurahScreen.live;
    if (s == null || !s.wantNotification()) { if (System.currentTimeMillis() < keepUntil) return; shutdown(); return; }
    Arabic.latin = s.a.store.latin();
    boolean playing = s.playing;
    String title = "سورة " + Surahs.NAMES[s.n - 1];
    String sub = s.ayahs == null ? "" : "الآية " + Arabic.toAr(s.cur + 1) + " من " + Arabic.toAr(s.ayahs.length);
    if (s.full && s.tSt == null) sub = "السورة كاملة";
    else if (s.full && s.est) sub += " · تقريبي";
    String reciter = Reciters.name(this, s.a.store.reciter());
    int pos = 0, dur = 0;
    try { if (s.mp != null && s.mpReady) { pos = s.mp.getCurrentPosition(); dur = s.mp.getDuration(); } } catch (Exception ignored) { }
    int total = s.ayahs == null ? 0 : s.ayahs.length;
    float within = dur > 0 ? Math.min(1f, (float) pos / dur) : 0f;
    int prog = total > 0 ? (int) (1000f * (s.cur + within) / total) : 0;
    if (s.full && dur > 0) prog = (int) (1000f * pos / dur);
    try {
    int durMeta = dur;
    if (durMeta <= 0 && s.full && s.tEn != null && s.tEn.length > 0) durMeta = s.tEn[s.tEn.length - 1]; // estimate until the player is prepared, so the tile has a duration from the first state
    lastDurMeta = durMeta; lastPos = pos; lastPlayingState = playing;
    String mkey = title + "|" + sub + "|" + reciter + "|" + durMeta;
    if (!mkey.equals(lastMeta)) { lastMeta = mkey;
    session.setMetadata(new MediaMetadata.Builder()
        .putLong(MediaMetadata.METADATA_KEY_DURATION, durMeta > 0 ? durMeta : -1)
        .putBitmap(MediaMetadata.METADATA_KEY_ALBUM_ART, NotifArt.appIcon(this))
        .putBitmap(MediaMetadata.METADATA_KEY_ART, NotifArt.appIcon(this))
        .putBitmap(MediaMetadata.METADATA_KEY_DISPLAY_ICON, NotifArt.appIconSmall(this))
        .putString(MediaMetadata.METADATA_KEY_TITLE, title + " · " + sub)
        .putString(MediaMetadata.METADATA_KEY_ARTIST, reciter)
        .putString(MediaMetadata.METADATA_KEY_ALBUM, "القرآن الكريم").build()); }
    session.setPlaybackState(new PlaybackState.Builder()
        .setActions(PlaybackState.ACTION_PLAY | PlaybackState.ACTION_PAUSE | PlaybackState.ACTION_PLAY_PAUSE | PlaybackState.ACTION_SKIP_TO_NEXT | PlaybackState.ACTION_SKIP_TO_PREVIOUS | PlaybackState.ACTION_STOP | PlaybackState.ACTION_SEEK_TO)
        .setState(playing ? PlaybackState.STATE_PLAYING : PlaybackState.STATE_PAUSED, pos, playing ? Math.max(0.1f, s.speed) : 0f, android.os.SystemClock.elapsedRealtime()).build());
    } catch (Throwable t) { logOnce("playback session metadata/state EXCEPTION " + t); }
    Intent oi = new Intent(this, MainActivity.class).setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP | Intent.FLAG_ACTIVITY_SINGLE_TOP);
    PendingIntent open = PendingIntent.getActivity(this, 5, oi, PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
    Notification.Builder b = Build.VERSION.SDK_INT >= 26 ? new Notification.Builder(this, CH) : new Notification.Builder(this);
    Intent mi = new Intent(this, MainActivity.class).putExtra("open", "player").setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP | Intent.FLAG_ACTIVITY_SINGLE_TOP);
    b.setSmallIcon(R.drawable.ic_notif)
        .setContentTitle(title)
        .setContentText("القارئ: " + reciter + " · " + sub)
        .setColor(0xFF114232)
        .setLargeIcon(NotifArt.appIconSmall(this))
        .setVisibility(Notification.VISIBILITY_PUBLIC)
        .setCategory(Notification.CATEGORY_TRANSPORT)
        .setOnlyAlertOnce(true)
        .setShowWhen(false)
        .setOngoing(playing)
        .setContentIntent(open)
        .addAction(new Notification.Action.Builder(Icon.createWithResource(this, R.drawable.ic_n_prev), "السورة السابقة", act("PREV", 1)).build())
        .addAction(new Notification.Action.Builder(Icon.createWithResource(this, playing ? R.drawable.ic_n_pause : R.drawable.ic_n_play), playing ? "إيقاف مؤقت" : "تشغيل", act("PP", 2)).build())
        .addAction(new Notification.Action.Builder(Icon.createWithResource(this, R.drawable.ic_n_next), "السورة التالية", act("NEXT", 3)).build())
        .addAction(new Notification.Action.Builder(Icon.createWithResource(this, R.drawable.ic_book), "المصحف", PendingIntent.getActivity(this, 6, mi, PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE)).build())
        .setStyle(new Notification.MediaStyle().setMediaSession(session.getSessionToken()).setShowActionsInCompactView(0, 1, 2));
    if (Build.VERSION.SDK_INT < 26) b.setPriority(Notification.PRIORITY_LOW);
    h.removeCallbacks(tick);
    if (playing) h.postDelayed(tick, 1000);
    curProg = prog; curPlaying = playing;
    Notification n = null;
    int stepUsed = -1;
    try { if (minStep == 0) { n = b.build(); if (post(n, playing)) stepUsed = 0; else logOnce("playback MediaStyle post returned false"); } } catch (Throwable t) { logOnce("playback MediaStyle EXCEPTION " + t); }
    if (stepUsed < 0 && post(plain(title, "القارئ: " + reciter + " · " + sub, open), playing)) stepUsed = 2;
    if (stepUsed < 0) { logOnce("playback ALL steps failed"); shutdown(); return; }
    final int su = stepUsed;
    if (su != lastStep || playing != lastPlaying) {
      lastStep = su; lastPlaying = playing;
      final android.content.Context ac = getApplicationContext();
      logOnce("playback posted via step " + su + " (0=MediaStyle,2=standard fallback) playing=" + playing);
      h.postDelayed(() -> {
        boolean act = Notifs.isActive((NotificationManager) ac.getSystemService(Context.NOTIFICATION_SERVICE), ID);
        NLog.add(ac, "playback active in shade = " + act);
        if (!act && su == 0) { logOnce("playback MediaStyle not in shade, falling back to standard"); minStep = 2; lastStep = -2; refresh(); }
      }, 1500);
    }
  }

  int minStep = 0; // MediaStyle first (user request), standard notification as automatic fallback
  int curProg;
  boolean curPlaying;
  int lastStep = -2;
  boolean lastPlaying;
  String lastMsg = "";
  String lastMeta = "";
  static int lastDurMeta, lastPos;
  static boolean lastPlayingState;

  void logOnce(String m) { if (!m.equals(lastMsg)) { lastMsg = m; NLog.add(this, m); } }

  Notification plain(String title, String text, PendingIntent open) {
    Notification.Builder f = Build.VERSION.SDK_INT >= 26 ? new Notification.Builder(this, CH) : new Notification.Builder(this);
    f.setSmallIcon(R.drawable.ic_notif).setLargeIcon(NotifArt.appIconSmall(this)).setContentTitle(title).setContentText(text).setColor(0xFF114232)
        .setOnlyAlertOnce(true).setShowWhen(false).setContentIntent(open).setOngoing(curPlaying)
        .setVisibility(Notification.VISIBILITY_PUBLIC).setCategory(Notification.CATEGORY_SERVICE)
        .addAction(new Notification.Action.Builder(Icon.createWithResource(this, R.drawable.ic_n_prev), "السورة السابقة", act("PREV", 1)).build())
        .addAction(new Notification.Action.Builder(Icon.createWithResource(this, curPlaying ? R.drawable.ic_n_pause : R.drawable.ic_n_play), curPlaying ? "إيقاف مؤقت" : "تشغيل", act("PP", 2)).build())
        .addAction(new Notification.Action.Builder(Icon.createWithResource(this, R.drawable.ic_n_next), "السورة التالية", act("NEXT", 3)).build());
    if (curProg > 0) f.setProgress(1000, curProg, false);
    if (Build.VERSION.SDK_INT < 26) f.setPriority(Notification.PRIORITY_LOW);
    return f.build();
  }

  boolean post(Notification n, boolean playing) {
    try {
      if (playing) {
        if (Build.VERSION.SDK_INT >= 29) startForeground(ID, n, android.content.pm.ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK);
        else startForeground(ID, n);
      } else {
        stopForeground(false);
        ((NotificationManager) getSystemService(Context.NOTIFICATION_SERVICE)).notify(ID, n);
      }
      return true;
    } catch (Throwable e) {
      return false;
    }
  }

  void shutdown() {
    dead = true;
    h.removeCallbacks(tick);
    try { stopForeground(true); } catch (Exception ignored) { }
    ((NotificationManager) getSystemService(Context.NOTIFICATION_SERVICE)).cancel(ID);
    stopSelf();
  }

  @Override public void onDestroy() {
    dead = true;
    if (inst == this) inst = null;
    UpdateJob.fgSvc(this, false);
    if (session != null) { session.setActive(false); session.release(); session = null; }
    super.onDestroy();
  }

  @Override public IBinder onBind(Intent i) { return null; }
}
