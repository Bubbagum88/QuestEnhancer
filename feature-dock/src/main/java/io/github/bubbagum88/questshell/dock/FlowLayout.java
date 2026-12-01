package io.github.bubbagum88.questshell.dock;

import android.content.Context;
import android.view.View;
import android.view.ViewGroup;

/** Lays children left to right and starts a new line when one doesn't fit. */
final class FlowLayout extends ViewGroup {
    FlowLayout(Context context) { super(context); }

    @Override
    protected void onMeasure(int widthSpec, int heightSpec) {
        int maxWidth = MeasureSpec.getSize(widthSpec);
        boolean unbounded = MeasureSpec.getMode(widthSpec) == MeasureSpec.UNSPECIFIED;
        int x = 0, y = 0, lineHeight = 0, widest = 0;
        for (int i = 0; i < getChildCount(); i++) {
            View child = getChildAt(i);
            if (child.getVisibility() == GONE) continue;
            measureChild(child, MeasureSpec.makeMeasureSpec(0, MeasureSpec.UNSPECIFIED), heightSpec);
            int w = child.getMeasuredWidth(), h = child.getMeasuredHeight();
            if (!unbounded && x > 0 && x + w > maxWidth) {
                x = 0;
                y += lineHeight;
                lineHeight = 0;
            }
            x += w;
            widest = Math.max(widest, x);
            lineHeight = Math.max(lineHeight, h);
        }
        int width = unbounded ? widest : maxWidth;
        setMeasuredDimension(resolveSize(width, widthSpec), resolveSize(y + lineHeight, heightSpec));
    }

    @Override
    protected void onLayout(boolean changed, int l, int t, int r, int b) {
        int maxWidth = r - l;
        int x = 0, y = 0, lineHeight = 0;
        for (int i = 0; i < getChildCount(); i++) {
            View child = getChildAt(i);
            if (child.getVisibility() == GONE) continue;
            int w = child.getMeasuredWidth(), h = child.getMeasuredHeight();
            if (x > 0 && x + w > maxWidth) {
                x = 0;
                y += lineHeight;
                lineHeight = 0;
            }
            child.layout(x, y, x + w, y + h);
            x += w;
            lineHeight = Math.max(lineHeight, h);
        }
    }
}
