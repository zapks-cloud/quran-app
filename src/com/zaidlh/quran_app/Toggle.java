package com.zaidlh.quran_app;

import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.view.View;

/** Switch: 52x32 track, 24dp thumb, 150ms slide, 48dp touch area. On = thumb on the left (RTL). */
final class Toggle extends View {
  interface OnChange { void on(boolean checked); }
  private boolean checked;
  private float pos;
  private OnChange cb;
  private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
  private final RectF r = new RectF();

  Toggle(Context c, boolean on) {
    super(c);
    checked = on;
    pos = on ? 1f : 0f;
    setClickable(true);
    setFocusable(true);
    setOnClickListener(v -> {
      set(!checked, true);
      if (cb != null) cb.on(checked);
    });
  }

  void setOnChange(OnChange c) { cb = c; }
  boolean isChecked() { return checked; }

  void set(boolean on, boolean animate) {
    checked = on;
    float to = on ? 1f : 0f;
    if (!animate) { pos = to; invalidate(); return; }
    ValueAnimator va = ValueAnimator.ofFloat(pos, to);
    va.setDuration(150);
    va.addUpdateListener(x -> { pos = (Float) x.getAnimatedValue(); invalidate(); });
    va.start();
  }

  @Override protected void onMeasure(int w, int h) { setMeasuredDimension(Ui.dp(56), Ui.dp(48)); }

  private static int mix(int a, int b, float t) {
    int al = (int) (((a >>> 24) & 255) * (1 - t) + ((b >>> 24) & 255) * t);
    int rr = (int) (((a >> 16) & 255) * (1 - t) + ((b >> 16) & 255) * t);
    int gg = (int) (((a >> 8) & 255) * (1 - t) + ((b >> 8) & 255) * t);
    int bb = (int) ((a & 255) * (1 - t) + (b & 255) * t);
    return (al << 24) | (rr << 16) | (gg << 8) | bb;
  }

  @Override protected void onDraw(Canvas c) {
    boolean d = Ui.dark;
    int trackOn = d ? 0xFFA0D1BB : 0xFF114232, thumbOn = d ? 0xFF033828 : 0xFFF7FAF7;
    int trackOff = d ? 0xFF263832 : 0xFFDCE6E0, thumbOff = d ? 0xFFC0C8C3 : 0xFFFFFFFF;
    float tw = Ui.dp(52), th = Ui.dp(32);
    float l = (getWidth() - tw) / 2f, t = (getHeight() - th) / 2f;
    r.set(l, t, l + tw, t + th);
    p.setStyle(Paint.Style.FILL);
    p.setColor(mix(trackOff, trackOn, pos));
    c.drawRoundRect(r, th / 2, th / 2, p);
    if (pos < 1f) {
      p.setStyle(Paint.Style.STROKE);
      p.setStrokeWidth(Math.max(1, Ui.dp(1)));
      p.setColor((0xFF8A938D & 0x00FFFFFF) | ((int) (255 * (1 - pos)) << 24));
      float in = p.getStrokeWidth() / 2;
      r.set(l + in, t + in, l + tw - in, t + th - in);
      c.drawRoundRect(r, th / 2, th / 2, p);
    }
    p.setStyle(Paint.Style.FILL);
    p.setColor(mix(thumbOff, thumbOn, pos));
    float rad = Ui.dp(12), m = Ui.dp(4);
    float xOff = l + tw - m - rad, xOn = l + m + rad;
    c.drawCircle(xOff + (xOn - xOff) * pos, t + th / 2, rad, p);
  }
}
