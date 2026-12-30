package com.kolya.dom;

import android.content.Context;
import android.view.MotionEvent;
import android.view.VelocityTracker;
import android.view.View;
import android.view.ViewConfiguration;
import android.view.ViewGroup;
import android.widget.OverScroller;

/** Горизонтальные страницы и свайп вниз для поиска. */
final class Pager extends ViewGroup {
    private final OverScroller scroller;
    private final int slop;
    private float downX, downY, lastX;
    private boolean horizontal, vertical;
    private VelocityTracker tracker;
    int page;
    Runnable onSwipeDown;
    java.util.function.IntConsumer onPage;

    Pager(Context c) {
        super(c);
        scroller = new OverScroller(c);
        slop = ViewConfiguration.get(c).getScaledTouchSlop();
    }

    @Override protected void onMeasure(int w, int h) {
        super.onMeasure(w, h);
        for (int i = 0; i < getChildCount(); i++) getChildAt(i).measure(w, h);
    }

    @Override protected void onLayout(boolean changed, int l, int t, int r, int b) {
        int w = r - l;
        for (int i = 0; i < getChildCount(); i++) getChildAt(i).layout(i * w, 0, (i + 1) * w, b - t);
        if (scroller.isFinished()) scrollTo(page * w, 0);
    }

    void go(int p, boolean smooth) {
        page = Math.max(0, Math.min(p, getChildCount() - 1));
        if (smooth) { scroller.startScroll(getScrollX(), 0, page * getWidth() - getScrollX(), 0, 280); invalidate(); }
        else { scroller.forceFinished(true); scrollTo(page * getWidth(), 0); requestLayout(); }
        if (onPage != null) onPage.accept(page);
    }

    @Override public void computeScroll() {
        if (scroller.computeScrollOffset()) { scrollTo(scroller.getCurrX(), 0); postInvalidateOnAnimation(); }
    }

    @Override public boolean onInterceptTouchEvent(MotionEvent e) {
        if (e.getActionMasked() == MotionEvent.ACTION_DOWN) {
            downX = lastX = e.getX(); downY = e.getY();
            horizontal = vertical = false;
        } else if (e.getActionMasked() == MotionEvent.ACTION_MOVE) {
            float dx = e.getX() - downX, dy = e.getY() - downY;
            if (Math.abs(dx) > slop && Math.abs(dx) > Math.abs(dy)) { horizontal = true; lastX = e.getX(); return true; }
            // Свайп вниз перехватываем только на страницах стола: в списках нужна прокрутка.
            if (dy > slop * 4 && Math.abs(dy) > Math.abs(dx) * 2 && page > 0 && page < getChildCount() - 1) { vertical = true; return true; }
        }
        return false;
    }

    @Override public boolean onTouchEvent(MotionEvent e) {
        if (tracker == null) tracker = VelocityTracker.obtain();
        tracker.addMovement(e);
        switch (e.getActionMasked()) {
            case MotionEvent.ACTION_DOWN:
                downX = lastX = e.getX(); downY = e.getY();
                return true;
            case MotionEvent.ACTION_MOVE:
                if (!horizontal && !vertical) {
                    float dx = e.getX() - downX, dy = e.getY() - downY;
                    if (Math.abs(dx) > slop && Math.abs(dx) > Math.abs(dy)) horizontal = true;
                    else if (dy > slop * 4 && page > 0) vertical = true;
                }
                if (horizontal) {
                    int max = (getChildCount() - 1) * getWidth();
                    scrollTo(Math.max(0, Math.min(max, getScrollX() + (int) (lastX - e.getX()))), 0);
                }
                lastX = e.getX();
                return true;
            default:
                if (horizontal) {
                    tracker.computeCurrentVelocity(1000);
                    float v = tracker.getXVelocity();
                    int target = Math.round(getScrollX() / (float) Math.max(1, getWidth()));
                    if (v < -700) target = page + 1;
                    else if (v > 700) target = page - 1;
                    go(target, true);
                } else if (vertical && onSwipeDown != null && e.getActionMasked() == MotionEvent.ACTION_UP) onSwipeDown.run();
                tracker.recycle(); tracker = null;
                horizontal = vertical = false;
                return true;
        }
    }
}
