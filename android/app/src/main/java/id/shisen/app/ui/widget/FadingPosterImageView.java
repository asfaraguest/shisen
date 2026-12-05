package id.shisen.app.ui.widget;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.PorterDuff;
import android.graphics.PorterDuffXfermode;
import android.graphics.Shader;
import android.util.AttributeSet;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.widget.AppCompatImageView;

/**
 * ImageView dengan opsi gradasi alpha mulus ke bawah (DST_IN) agar cover art menyatu
 * ke permukaan kaca transparan pada tema Tensura dan Liquid Glass tanpa garis potong kaku.
 */
public class FadingPosterImageView extends AppCompatImageView {

    private boolean bottomFadeEnabled = false;
    private float fadeStartFraction = 0.45f;
    private final Paint fadePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private int lastW = -1;
    private int lastH = -1;
    private float lastStart = -1f;

    public FadingPosterImageView(@NonNull Context context) {
        super(context);
        init();
    }

    public FadingPosterImageView(@NonNull Context context, @Nullable AttributeSet attrs) {
        super(context, attrs);
        init();
    }

    public FadingPosterImageView(@NonNull Context context, @Nullable AttributeSet attrs, int defStyleAttr) {
        super(context, attrs, defStyleAttr);
        init();
    }

    private void init() {
        fadePaint.setXfermode(new PorterDuffXfermode(PorterDuff.Mode.DST_IN));
    }

    public void setBottomFadeEnabled(boolean enabled, float fadeStartFraction) {
        float clamped = Math.max(0.1f, Math.min(0.95f, fadeStartFraction));
        if (this.bottomFadeEnabled == enabled && Math.abs(this.fadeStartFraction - clamped) < 0.01f) {
            return;
        }
        this.bottomFadeEnabled = enabled;
        this.fadeStartFraction = clamped;
        this.lastW = -1;
        invalidate();
    }

    @Override
    protected void onDraw(Canvas canvas) {
        if (!bottomFadeEnabled) {
            super.onDraw(canvas);
            return;
        }
        int w = getWidth();
        int h = getHeight();
        if (w <= 0 || h <= 0) {
            super.onDraw(canvas);
            return;
        }
        if (w != lastW || h != lastH || Math.abs(lastStart - fadeStartFraction) > 0.01f) {
            lastW = w;
            lastH = h;
            lastStart = fadeStartFraction;
            float mid = fadeStartFraction + (1f - fadeStartFraction) * 0.55f;
            fadePaint.setShader(new LinearGradient(
                    0f, 0f, 0f, h,
                    new int[]{0xFFFFFFFF, 0xFFFFFFFF, 0x70FFFFFF, 0x00FFFFFF},
                    new float[]{0f, fadeStartFraction, mid, 1f},
                    Shader.TileMode.CLAMP));
        }
        int save = canvas.saveLayer(0f, 0f, w, h, null);
        super.onDraw(canvas);
        canvas.drawRect(0f, 0f, w, h, fadePaint);
        canvas.restoreToCount(save);
    }
}
