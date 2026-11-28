package com.brouken.player;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Shader;
import android.util.AttributeSet;
import android.view.View;

/**
 * Затемнение только сверху и снизу с плавной растушёвкой к центру.
 * Центральная часть кадра остаётся нетронутой.
 */
public class EdgeDimView extends View {

    private static final float BAND_FRACTION = 0.28f;
    private static final int EDGE_COLOR = 0x99000000;

    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);

    public EdgeDimView(Context context) {
        super(context);
    }

    public EdgeDimView(Context context, AttributeSet attrs) {
        super(context, attrs);
    }

    public EdgeDimView(Context context, AttributeSet attrs, int defStyleAttr) {
        super(context, attrs, defStyleAttr);
    }

    @Override
    protected void onDraw(Canvas canvas) {
        final int width = getWidth();
        final int height = getHeight();
        if (width <= 0 || height <= 0) {
            return;
        }
        final int band = Math.max(1, (int) (height * BAND_FRACTION));

        paint.setShader(new LinearGradient(0, 0, 0, band,
                EDGE_COLOR, 0x00000000, Shader.TileMode.CLAMP));
        canvas.drawRect(0, 0, width, band, paint);

        paint.setShader(new LinearGradient(0, height - band, 0, height,
                0x00000000, EDGE_COLOR, Shader.TileMode.CLAMP));
        canvas.drawRect(0, height - band, width, height, paint);
    }
}
