package com.brouken.player;

import android.content.Context;
import android.graphics.Rect;
import android.util.AttributeSet;
import android.view.MotionEvent;

import androidx.annotation.Nullable;
import androidx.media3.ui.DefaultTimeBar;

import java.lang.reflect.Field;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;

class CustomDefaultTimeBar extends DefaultTimeBar {

    Rect scrubberBar;
    /**
     * Bounds of the line drawn by {@link DefaultTimeBar}, in this view's coordinates. Unlike the
     * view's padding it also accounts for the internal scrubber padding and bar gravity, so the
     * custom play-head marker can be placed exactly on the line.
     */
    private Rect progressBar;
    private boolean scrubbing;
    private int scrubbingStartX;
    private boolean pendingTap;
    private int pendingTapX;

    /** Touch screens: a plain tap on the bar seeks to the tapped position. */
    interface OnTapSeekListener {
        void onTapSeek(float fraction);
    }

    private OnTapSeekListener tapSeekListener;

    void setOnTapSeekListener(@Nullable OnTapSeekListener listener) {
        this.tapSeekListener = listener;
    }

    public CustomDefaultTimeBar(Context context) {
        this(context, null);
    }

    public CustomDefaultTimeBar(Context context, @Nullable AttributeSet attrs) {
        this(context, attrs, 0);
    }

    public CustomDefaultTimeBar(Context context, @Nullable AttributeSet attrs, int defStyleAttr) {
        this(context, attrs, defStyleAttr, attrs);
    }

    public CustomDefaultTimeBar(Context context, @Nullable AttributeSet attrs, int defStyleAttr, @Nullable AttributeSet timebarAttrs) {
        this(context, attrs, defStyleAttr, timebarAttrs, 0);
    }

    public CustomDefaultTimeBar(Context context, @Nullable AttributeSet attrs, int defStyleAttr, @Nullable AttributeSet timebarAttrs, int defStyleRes) {
        super(context, attrs, defStyleAttr, timebarAttrs, defStyleRes);
        scrubberBar = getRectField("scrubberBar");
        progressBar = getRectField("progressBar");
    }

    private Rect getRectField(String name) {
        try {
            Field field = DefaultTimeBar.class.getDeclaredField(name);
            field.setAccessible(true);
            return (Rect) field.get(this);
        } catch (NoSuchFieldException | IllegalAccessException e) {
            e.printStackTrace();
            return null;
        }
    }

    /**
     * Copies the bounds of the drawn time bar into {@code out}, in this view's coordinates. Falls
     * back to the padded content area if the internal field is unavailable.
     */
    void getBarBounds(Rect out) {
        if (progressBar != null) {
            out.set(progressBar);
        } else {
            out.set(getPaddingLeft(), getPaddingTop(),
                    getWidth() - getPaddingRight(), getHeight() - getPaddingBottom());
        }
    }

    private float fractionForX(float x) {
        final Rect bar = progressBar;
        if (bar == null || bar.width() <= 0) {
            return 0f;
        }
        return Math.max(0f, Math.min(1f, (x - bar.left) / (float) bar.width()));
    }

    @Override
    public boolean onTouchEvent(MotionEvent event) {
        if (event.getAction() == MotionEvent.ACTION_DOWN) {
            pendingTap = false;
            scrubbing = false;
            scrubbingStartX = (int) event.getX();
            if (scrubberBar != null) {
                final int distanceFromScrubber = Math.abs(scrubberBar.right - scrubbingStartX);
                if (distanceFromScrubber > Utils.dpToPx(24)) {
                    // Not on the scrubber: remember it as a candidate tap, so that a simple tap
                    // can seek and a drag can still start scrubbing.
                    pendingTap = tapSeekListener != null;
                    pendingTapX = scrubbingStartX;
                    return true;
                }
                scrubbing = true;
            }
        }
        if (!scrubbing && event.getAction() == MotionEvent.ACTION_MOVE && scrubberBar != null) {
            final int distanceFromStart = Math.abs(((int) event.getX()) - scrubbingStartX);
            if (distanceFromStart > Utils.dpToPx(6)) {
                pendingTap = false;
                scrubbing = true;
                try {
                    final Method method = DefaultTimeBar.class.getDeclaredMethod("startScrubbing", long.class);
                    method.setAccessible(true);
                    method.invoke(this, (long) 0);
                } catch (NoSuchMethodException | SecurityException | IllegalAccessException | IllegalArgumentException | InvocationTargetException e) {
                    e.printStackTrace();
                }
            } else {
                return true;
            }
        }
        if (event.getAction() == MotionEvent.ACTION_UP && pendingTap) {
            pendingTap = false;
            if (tapSeekListener != null) {
                tapSeekListener.onTapSeek(fractionForX(event.getX() > 0 ? event.getX() : pendingTapX));
            }
            return true;
        }
        if (event.getAction() == MotionEvent.ACTION_CANCEL) {
            pendingTap = false;
        }
        return super.onTouchEvent(event);
    }
}
