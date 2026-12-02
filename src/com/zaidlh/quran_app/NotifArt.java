package com.zaidlh.quran_app;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Typeface;
import android.widget.RemoteViews;

/** Self-made artwork for the notification cards: mosque picture and gold calligraphic title. */
final class NotifArt {
  static final int GOLD_LT = 0xFFF3DC8A;
  static Bitmap art, icon;

  /** Tiny (80px) version for the large-icon slot: keeps the notification well under the binder size limit. */
  static Bitmap icon(Context c) {
    if (icon == null) icon = Bitmap.createScaledBitmap(art(c), 80, 80, true);
    return icon;
  }
  static Bitmap appIcon;
  /** The app's launcher icon at 320px: album art for the media session and the large icon (128px copy). */
  static Bitmap appIcon(Context c) {
    if (appIcon == null) { Bitmap b = BitmapFactory.decodeResource(c.getResources(), R.mipmap.ic_launcher); appIcon = Bitmap.createScaledBitmap(b, 320, 320, true); }
    return appIcon;
  }
  static Bitmap appIconSmall;
  static Bitmap appIconSmall(Context c) {
    if (appIconSmall == null) appIconSmall = Bitmap.createScaledBitmap(appIcon(c), 128, 128, true);
    return appIconSmall;
  }
  static Typeface amiri;
  static String titleKey;
  static Bitmap titleBmp;

  static Bitmap art(Context c) {
    if (art == null) { Bitmap b = BitmapFactory.decodeResource(c.getResources(), R.drawable.notif_art); art = Bitmap.createScaledBitmap(b, 176, 176, true); }
    return art;
  }

  /** Gold Amiri title on a transparent bitmap, right-aligned (Arabic). */
  static Bitmap title(Context c, String text) {
    if (text.equals(titleKey) && titleBmp != null) return titleBmp;
    if (amiri == null) { try { amiri = Typeface.createFromAsset(c.getAssets(), "Amiri-700.ttf"); } catch (Exception e) { amiri = Typeface.DEFAULT_BOLD; } }
    Paint p = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.SUBPIXEL_TEXT_FLAG);
    p.setTypeface(amiri);
    p.setColor(GOLD_LT);
    p.setTextSize(88f);
    p.setShadowLayer(4f, 0f, 2f, 0x99000000);
    float w = Math.min(900f, p.measureText(text) + 24f);
    if (p.measureText(text) > 876f) p.setTextSize(88f * 876f / p.measureText(text));
    int h = 130;
    Bitmap b = Bitmap.createBitmap((int) Math.ceil(w), h, Bitmap.Config.ARGB_8888);
    Canvas cv = new Canvas(b);
    p.setTextAlign(Paint.Align.RIGHT);
    cv.drawText(text, w - 8f, 92f, p);
    if (b.getWidth() > 480) b = Bitmap.createScaledBitmap(b, 480, Math.max(1, b.getHeight() * 480 / b.getWidth()), true);
    titleKey = text;
    titleBmp = b;
    return b;
  }

  static void fill(Context c, RemoteViews v, String title) {
    v.setImageViewBitmap(R.id.n_art, art(c));
    v.setImageViewBitmap(R.id.n_titleimg, title(c, title));
  }
}
