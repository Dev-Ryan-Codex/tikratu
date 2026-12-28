package dev.ryan.tikratu.mods.interaction;

import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.text.style.ReplacementSpan;

/* JADX INFO: loaded from: C:\Audit\equipos\_analisis\tigrik-48.3.3\mod\classes5.dex */
final class ePod extends ReplacementSpan {
    private final RectF box = new RectF();
    private final int ground;
    private final int ink;
    private final float lift;
    private final float pad;
    private final float round;

    ePod(int i, int i2, float f, float f2, float f3) {
        this.ground = i;
        this.ink = i2;
        this.pad = f;
        this.round = f2;
        this.lift = f3;
    }

    ePod copy() {
        return new ePod(this.ground, this.ink, this.pad, this.round, this.lift);
    }

    @Override // android.text.style.ReplacementSpan
    public void draw(Canvas canvas, CharSequence charSequence, int i, int i2, float f, int i3, int i4, int i5, Paint paint) {
        float f2 = i4;
        this.box.set(f, (paint.ascent() + f2) - this.lift, paint.measureText(charSequence, i, i2) + (this.pad * 2.0f) + f, paint.descent() + f2 + this.lift);
        if (this.lift == 0.0f) {
            RectF rectF = this.box;
            rectF.top = Math.max(rectF.top, i3);
            RectF rectF2 = this.box;
            rectF2.bottom = Math.min(rectF2.bottom, i5);
        }
        int color = paint.getColor();
        paint.setColor(this.ground);
        RectF rectF3 = this.box;
        float f3 = this.round;
        canvas.drawRoundRect(rectF3, f3, f3, paint);
        paint.setColor(this.ink);
        canvas.drawText(charSequence, i, i2, f + this.pad, f2, paint);
        paint.setColor(color);
    }

    @Override // android.text.style.ReplacementSpan
    public int getSize(Paint paint, CharSequence charSequence, int i, int i2, Paint.FontMetricsInt fontMetricsInt) {
        if (fontMetricsInt != null) {
            paint.getFontMetricsInt(fontMetricsInt);
        }
        return Math.round(paint.measureText(charSequence, i, i2) + (this.pad * 2.0f));
    }
}
