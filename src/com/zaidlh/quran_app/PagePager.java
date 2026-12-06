package com.zaidlh.quran_app;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.drawable.GradientDrawable;
import android.view.MotionEvent;
import android.view.VelocityTracker;
import android.view.View;
import android.view.ViewConfiguration;
import android.view.ViewGroup;
import android.widget.Scroller;

/**
 * Book-style horizontal page flipper for the mushaf page mode. Keeps three page views
 * (previous, current, next), follows the finger while dragging, then settles with a
 * short animation — like turning a page. RTL mushaf order: the next page sits on the
 * left, so dragging right turns forward. Tap handling is left to the page content.
 */
final class PagePager extends ViewGroup {
  interface Host {
    int count();
    /** Builds (or rebuilds) the view for page index; reuse may be ignored. */
    View page(int index, View reuse);
    /** Called when the pager settles on a page, and once after the first layout. */
    void onPage(int index);
    /** Called when the user starts touching/dragging (pauses playback auto-follow). */
    void onUserTouch();
    /** Static page of the neighbouring surah past the first (forward=false) or last (forward=true) page; null at the ends of the book. */
    View edge(boolean forward);
    /** The user turned the page past the end of this surah: continue into the neighbouring one. */
    void cross(boolean forward);
    /** Which surah's info the overlays show while dragging past an end: 0 this surah, +1 next, -1 previous. */
    void peek(int dir);
  }

  private final Host host;
  private final Scroller scroller;
  private final GradientDrawable shadow;
  private final int shadowW;
  private final int slop;
  private final int minFling;

  private int cur;
  private final View[] views = new View[3]; // [0] = next (left), [1] = current, [2] = previous (right)
  private float dragDx;                     // px the whole strip is shifted; >0 while turning forward
  private boolean dragging;
  private boolean settling;
  private int settleDir;                    // +1 forward (next page), -1 back, 0 snap back
  private float downX, downY;
  private boolean maybeTap;
  private VelocityTracker vt;

  PagePager(Context c, Host h) {
    super(c);
    host = h;
    scroller = new Scroller(c);
    slop = ViewConfiguration.get(c).getScaledTouchSlop();
    minFling = ViewConfiguration.get(c).getScaledMinimumFlingVelocity() * 2;
    shadowW = Ui.dp(28);
    shadow = new GradientDrawable(GradientDrawable.Orientation.LEFT_RIGHT, new int[] {0x00000000, 0x3D000000});
    setWillNotDraw(false);
  }

  int page() { return cur; }

  /** The view of the settled page, or null before the first layout. */
  View current() { return views[1]; }

  /** Jumps to (or animates toward) page i and rebuilds the three visible views. */
  void setPage(int i, boolean animate) {
    if (host.count() == 0) return;
    i = Math.max(0, Math.min(host.count() - 1, i));
    cur = i;
    dragDx = 0;
    scroller.abortAnimation();
    settling = false;
    rebuild();
    layoutChildren();
    applyOffset();
  }

  /** Rebuilds the current page view (highlight moved, text changed). */
  void refreshCurrent() {
    if (views[1] == null || host.count() == 0) return;
    View v = host.page(cur, views[1]);
    int i = indexOfChild(views[1]);
    if (i >= 0) removeViewAt(i);
    views[1] = v;
    addView(v, Math.max(0, i));
    layoutChildren();
    applyOffset();
  }

  private void rebuild() {
    removeAllViews();
    for (int k = -1; k <= 1; k++) {
      int idx = cur - k; // position k*w holds page cur-k (RTL: next page on the left)
      if (idx < 0 || idx >= host.count()) {
        View e = host.edge(idx >= host.count());
        views[k + 1] = e;
        if (e != null) addView(e, new LayoutParams(-1, -1));
        continue;
      }
      views[k + 1] = host.page(idx, null);
      addView(views[k + 1], new LayoutParams(-1, -1));
    }
    if (host.count() > 0) host.onPage(cur);
  }

  @Override protected void onMeasure(int widthMeasureSpec, int heightMeasureSpec) {
    int w = MeasureSpec.getSize(widthMeasureSpec);
    int h = MeasureSpec.getSize(heightMeasureSpec);
    int cw = MeasureSpec.makeMeasureSpec(w - getPaddingLeft() - getPaddingRight(), MeasureSpec.EXACTLY);
    int ch = MeasureSpec.makeMeasureSpec(h - getPaddingTop() - getPaddingBottom(), MeasureSpec.EXACTLY);
    for (View v : views) if (v != null) v.measure(cw, ch);
    setMeasuredDimension(w, h);
  }

  @Override protected void onLayout(boolean changed, int l, int t, int r, int b) {
    layoutChildren();
  }

  /** True while a finger is down or a page flip is settling: pages must not be rebuilt now. */
  boolean busy() { return dragging || settling; }

  /** Measures the pages before laying them out, so a freshly built page is fully sized and fitted
   *  (padding clear of the header and player) in the very frame it appears, not one pass later. */
  private void measureNow() {
    int w = getWidth() - getPaddingLeft() - getPaddingRight();
    int h = getHeight() - getPaddingTop() - getPaddingBottom();
    if (w <= 0 || h <= 0) return;
    int cw = MeasureSpec.makeMeasureSpec(w, MeasureSpec.EXACTLY);
    int ch = MeasureSpec.makeMeasureSpec(h, MeasureSpec.EXACTLY);
    for (View v : views) if (v != null) v.measure(cw, ch);
  }

  private void layoutChildren() {
    measureNow();
    int w = getWidth() - getPaddingLeft() - getPaddingRight();
    int h = getHeight() - getPaddingTop() - getPaddingBottom();
    if (w <= 0 || h <= 0) return;
    for (int k = -1; k <= 1; k++) {
      View v = views[k + 1];
      if (v != null) v.layout(getPaddingLeft() + k * w, getPaddingTop(), getPaddingLeft() + k * w + w, getPaddingTop() + h);
    }
  }

  private boolean held;   // the neighbouring surah's page is fully shown while the confirm dialog is open
  /** The user declined the crossing: slide back to this surah's page. */
  void snapBack() {
    held = false;
    scroller.startScroll(Math.round(dragDx), 0, -Math.round(dragDx), 0, 220);
    settling = true;
    settleDir = 0;
    postInvalidateOnAnimation();
  }
  private int peeked;
  private void applyOffset() {
    int want = 0;
    if (getWidth() > 0 && Math.abs(dragDx) > getWidth() / 2f) {
      if (dragDx > 0 && cur + 1 >= host.count()) want = 1;
      else if (dragDx < 0 && cur - 1 < 0) want = -1;
    }
    if (want != peeked) { peeked = want; host.peek(want); }
    for (View v : views) if (v != null) v.setTranslationX(dragDx);
    invalidate();
  }

  @Override public boolean onInterceptTouchEvent(MotionEvent e) {
    if (held) return true;
    if (host.count() == 0) return false;
    switch (e.getActionMasked()) {
      case MotionEvent.ACTION_DOWN:
        downX = e.getX();
        downY = e.getY();
        maybeTap = true;
        dragging = false;
        host.onUserTouch();
        return false;
      case MotionEvent.ACTION_MOVE:
        float dx = e.getX() - downX, dy = e.getY() - downY;
        if (Math.abs(dx) > slop && Math.abs(dx) > Math.abs(dy) * 1.2f) {
          // only start a horizontal drag when a page exists in that direction
          if ((dx > 0 && views[0] != null) || (dx < 0 && views[2] != null)) {
            dragging = true;
            maybeTap = false;
            return true;
          }
        }
        if (Math.abs(dy) > slop) maybeTap = false;
        return false;
      default:
        return false;
    }
  }

  @Override public boolean onTouchEvent(MotionEvent e) {
    if (held) return true;
    if (vt == null) vt = VelocityTracker.obtain();
    vt.addMovement(e);
    int w = getWidth();
    switch (e.getActionMasked()) {
      case MotionEvent.ACTION_DOWN:
        downX = e.getX();
        downY = e.getY();
        dragging = true;
        scroller.abortAnimation();
        settling = false;
        host.onUserTouch();
        return true;
      case MotionEvent.ACTION_MOVE:
        if (!dragging) break;
        dragDx = e.getX() - downX;
        if (dragDx > 0 && views[0] == null) dragDx = 0;
        if (dragDx < 0 && views[2] == null) dragDx = 0;
        applyOffset();
        return true;
      case MotionEvent.ACTION_UP:
      case MotionEvent.ACTION_CANCEL:
        if (!dragging) return false;
        dragging = false;
        vt.computeCurrentVelocity(1000);
        float vx = vt.getXVelocity();
        vt.recycle();
        vt = null;
        settleDir = 0;
        if (e.getActionMasked() == MotionEvent.ACTION_UP) {
          if ((vx < -minFling || dragDx < -w * 0.38f) && views[2] != null) settleDir = -1;
          else if ((vx > minFling || dragDx > w * 0.38f) && views[0] != null) settleDir = 1;
        }
        int target = settleDir * w;
        scroller.startScroll(Math.round(dragDx), 0, Math.round(target - dragDx), 0, 220);
        settling = true;
        postInvalidateOnAnimation();
        return true;
    }
    return dragging;
  }

  @Override public void computeScroll() {
    if (scroller.computeScrollOffset()) {
      dragDx = scroller.getCurrX();
      applyOffset();
      postInvalidateOnAnimation();
    } else if (settling) {
      settling = false;
      dragDx = 0;
      if (settleDir != 0) {
        int dir = settleDir;
        settleDir = 0;
        if (cur + dir < 0 || cur + dir >= host.count()) {
          dragDx = dir * getWidth();
          applyOffset();
          held = true;
          host.cross(dir > 0);
          return;
        }
        cur += dir;
        rebuild();
        layoutChildren();
        applyOffset();
      }
    }
  }

  @Override protected void dispatchDraw(Canvas canvas) {
    super.dispatchDraw(canvas);
    if (dragDx == 0) return;
    int w = getWidth(), h = getHeight();
    if (dragDx > 0) {
      // turning forward: the next page slides in from the left; shadow just right of its edge
      shadow.setColors(new int[] {0x00000000, 0x3D000000});
      shadow.setBounds(Math.round(dragDx), 0, Math.round(dragDx) + shadowW, h);
    } else {
      shadow.setColors(new int[] {0x3D000000, 0x00000000});
      shadow.setBounds(w + Math.round(dragDx) - shadowW, 0, w + Math.round(dragDx), h);
    }
    shadow.draw(canvas);
  }
}
