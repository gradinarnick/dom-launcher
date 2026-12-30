package com.kolya.dom;

import android.content.Context;
import android.view.View;
import android.view.ViewGroup;

/** Сетка из клеток: элемент занимает w×h клеток начиная с pos. */
final class Grid extends ViewGroup {
    final int cols, rows;

    Grid(Context c, int cols, int rows) { super(c); this.cols = cols; this.rows = rows; }

    void put(View v, int pos, int w, int h) {
        v.setTag(R.id.cell, new int[]{pos, w, h});
        addView(v);
    }

    int cellAt(float x, float y) {
        int cx = Math.max(0, Math.min(cols - 1, (int) (x / (getWidth() / (float) cols))));
        int cy = Math.max(0, Math.min(rows - 1, (int) (y / (getHeight() / (float) rows))));
        return cy * cols + cx;
    }

    /** Попал ли палец в середину клетки — тогда из двух значков получается папка. */
    boolean centre(float x, float y) {
        float cw = getWidth() / (float) cols, ch = getHeight() / (float) rows;
        return Math.abs(x % cw - cw / 2) < cw * 0.25f && Math.abs(y % ch - ch / 2) < ch * 0.25f;
    }

    @Override protected void onMeasure(int ws, int hs) {
        int w = MeasureSpec.getSize(ws), h = MeasureSpec.getSize(hs);
        setMeasuredDimension(w, h);
        for (int i = 0; i < getChildCount(); i++) {
            View v = getChildAt(i);
            int[] c = (int[]) v.getTag(R.id.cell);
            v.measure(MeasureSpec.makeMeasureSpec(w / cols * c[1], MeasureSpec.EXACTLY),
                    MeasureSpec.makeMeasureSpec(h / rows * c[2], MeasureSpec.EXACTLY));
        }
    }

    @Override protected void onLayout(boolean changed, int l, int t, int r, int b) {
        int cw = (r - l) / cols, ch = (b - t) / rows;
        for (int i = 0; i < getChildCount(); i++) {
            View v = getChildAt(i);
            int[] c = (int[]) v.getTag(R.id.cell);
            int x = c[0] % cols * cw, y = c[0] / cols * ch;
            v.layout(x, y, x + v.getMeasuredWidth(), y + v.getMeasuredHeight());
        }
    }
}
