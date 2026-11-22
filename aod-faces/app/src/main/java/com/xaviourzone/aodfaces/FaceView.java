package com.xaviourzone.aodfaces;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.os.Build;
import android.view.View;

import java.util.Calendar;

/** Draws the current face full screen, plus the brightness bar and page dots overlays. */
class FaceView extends View {

    WatchFace face;
    final WatchFace.Data data = new WatchFace.Data();
    float shiftX, shiftY;

    // overlays
    boolean showBrightness;
    float brightness = 0.2f;
    boolean showPager;
    int page, pages = 10;
    String pageName = "";

    private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);

    FaceView(Context c) {
        super(c);
        if (Build.VERSION.SDK_INT < 28) setLayerType(LAYER_TYPE_SOFTWARE, null);
    }

    @Override
    protected void onDraw(Canvas canvas) {
        float w = getWidth(), h = getHeight();
        float W = Math.min(w, h);
        canvas.drawColor(0xFF000000);
        if (face != null) {
            data.now = Calendar.getInstance();
            canvas.save();
            canvas.translate((w - W) / 2 + shiftX, (h - W) / 2 + shiftY);
            face.draw(canvas, W, data);
            canvas.restore();
        }
        if (showBrightness) drawBrightness(canvas, w, h);
        if (showPager) drawPager(canvas, w, h);
    }

    private void drawBrightness(Canvas c, float w, float h) {
        float bw = w * 0.07f, bh = h * 0.56f, x = w - bw - w * 0.05f, y = (h - bh) / 2;
        p.reset();
        p.setAntiAlias(true);
        p.setColor(0xCC1C1C1E);
        c.drawRoundRect(new RectF(x, y, x + bw, y + bh), bw / 2, bw / 2, p);
        float fill = bh * Math.max(0.03f, brightness);
        p.setColor(0xFFFFFFFF);
        c.drawRoundRect(new RectF(x, y + bh - fill, x + bw, y + bh), bw / 2, bw / 2, p);
        p.setColor(0xFF000000);
        p.setTextSize(bw * 0.42f);
        p.setTextAlign(Paint.Align.CENTER);
        p.setFakeBoldText(true);
        c.drawText("☀", x + bw / 2, y + bh - bw * 0.35f, p);
        p.setColor(0xFFFFFFFF);
        p.setFakeBoldText(false);
        p.setTextSize(w * 0.035f);
        c.drawText(Math.round(brightness * 100) + "%", x + bw / 2, y - w * 0.02f, p);
    }

    private void drawPager(Canvas c, float w, float h) {
        p.reset();
        p.setAntiAlias(true);
        float r = w * 0.008f, gap = w * 0.03f;
        float total = gap * (pages - 1);
        float y = h - h * 0.05f;
        for (int i = 0; i < pages; i++) {
            p.setColor(i == page ? 0xFFFFFFFF : 0x66FFFFFF);
            c.drawCircle(w / 2 - total / 2 + i * gap, y, i == page ? r * 1.4f : r, p);
        }
        p.setColor(0xCC1C1C1E);
        p.setTextSize(w * 0.04f);
        float tw = p.measureText(pageName);
        RectF pill = new RectF(w / 2 - tw / 2 - w * 0.04f, y - h * 0.09f, w / 2 + tw / 2 + w * 0.04f, y - h * 0.035f);
        c.drawRoundRect(pill, pill.height() / 2, pill.height() / 2, p);
        p.setColor(0xFFFFFFFF);
        p.setTextAlign(Paint.Align.CENTER);
        Paint.FontMetrics fm = p.getFontMetrics();
        c.drawText(pageName, w / 2, pill.centerY() - (fm.ascent + fm.descent) / 2, p);
    }
}
