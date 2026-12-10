package com.xaviourzone.aodfaces;

import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.graphics.Typeface;

import java.text.SimpleDateFormat;
import java.util.Calendar;
import java.util.Locale;

/** Base for every face: shared data + drawing helpers. Faces draw into a W x W square. */
abstract class WatchFace {

    /** Everything a face can show. */
    static final class Data {
        Calendar now = Calendar.getInstance();
        int battery = 76;
        boolean charging;
        int steps = 6420;
        int stepGoal = 8000;
        /** Next alarm, e.g. "7:00", or null. */
        String alarm;
        boolean h24 = true;
        String zoneName = "UTC";
        java.util.TimeZone zone = java.util.TimeZone.getTimeZone("UTC");
    }

    static final Typeface THIN = Typeface.create("sans-serif-thin", Typeface.NORMAL);
    static final Typeface LIGHT = Typeface.create("sans-serif-light", Typeface.NORMAL);
    static final Typeface REGULAR = Typeface.create("sans-serif", Typeface.NORMAL);
    static final Typeface MEDIUM = Typeface.create("sans-serif-medium", Typeface.NORMAL);
    static final Typeface BOLD = Typeface.create("sans-serif", Typeface.BOLD);
    static final Typeface BLACK = Typeface.create("sans-serif-black", Typeface.NORMAL);
    static final Typeface CONDENSED = Typeface.create("sans-serif-condensed", Typeface.BOLD);
    static final Typeface MONO = Typeface.create("monospace", Typeface.NORMAL);

    final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);

    abstract String name();

    abstract void draw(Canvas c, float W, Data d);

    // ------------------------------------------------------------------ helpers

    void clean() {
        p.reset();
        p.setAntiAlias(true);
    }

    String fmt(Data d, String pattern) {
        SimpleDateFormat f = new SimpleDateFormat(pattern, Locale.getDefault());
        f.setTimeZone(d.now.getTimeZone());
        return f.format(d.now.getTime());
    }

    String hhmm(Data d) { return fmt(d, d.h24 ? "HH:mm" : "h:mm"); }
    String hour(Data d) { return fmt(d, d.h24 ? "HH" : "h"); }
    String minute(Data d) { return fmt(d, "mm"); }

    /** Text centred on (x, y) vertically; align = CENTER / LEFT / RIGHT. */
    float text(Canvas c, String s, float x, float y, float size, int color, Typeface tf, Paint.Align align) {
        clean();
        p.setColor(color);
        p.setTextSize(size);
        p.setTypeface(tf);
        p.setTextAlign(align);
        Paint.FontMetrics fm = p.getFontMetrics();
        c.drawText(s, x, y - (fm.ascent + fm.descent) / 2f, p);
        return p.measureText(s);
    }

    float text(Canvas c, String s, float x, float y, float size, int color, Typeface tf) {
        return text(c, s, x, y, size, color, tf, Paint.Align.CENTER);
    }

    /** Letter-spaced small caps label. */
    void label(Canvas c, String s, float x, float y, float size, int color, Paint.Align align) {
        clean();
        p.setColor(color);
        p.setTextSize(size);
        p.setTypeface(MEDIUM);
        p.setTextAlign(align);
        p.setLetterSpacing(0.14f);
        Paint.FontMetrics fm = p.getFontMetrics();
        c.drawText(s.toUpperCase(Locale.getDefault()), x, y - (fm.ascent + fm.descent) / 2f, p);
        p.setLetterSpacing(0f);
    }

    void line(Canvas c, float x1, float y1, float x2, float y2, float w, int color) {
        clean();
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeCap(Paint.Cap.ROUND);
        p.setStrokeWidth(w);
        p.setColor(color);
        c.drawLine(x1, y1, x2, y2, p);
    }

    void disc(Canvas c, float x, float y, float r, int color) {
        clean();
        p.setColor(color);
        c.drawCircle(x, y, r, p);
    }

    void ring(Canvas c, float x, float y, float r, float w, int color) {
        clean();
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeWidth(w);
        p.setColor(color);
        c.drawCircle(x, y, r, p);
    }

    /** Progress arc from 12 o'clock, with a dim full track. */
    void progress(Canvas c, float x, float y, float r, float w, float frac, int color) {
        RectF o = new RectF(x - r, y - r, x + r, y + r);
        clean();
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeWidth(w);
        p.setStrokeCap(Paint.Cap.ROUND);
        p.setColor(color);
        p.setAlpha(60);
        c.drawArc(o, 0, 360, false, p);
        p.setAlpha(255);
        if (frac > 0.005f) c.drawArc(o, -90, 360 * Math.min(1f, frac), false, p);
    }

    void box(Canvas c, float l, float t, float r, float b, float radius, int color) {
        clean();
        p.setColor(color);
        c.drawRoundRect(new RectF(l, t, r, b), radius, radius, p);
    }

    /** Rounded hand from the centre at angle (degrees from 12 o'clock). */
    void hand(Canvas c, float cx, float cy, float deg, float len, float tail, float w, int color) {
        double a = Math.toRadians(deg);
        float sx = (float) Math.sin(a), sy = (float) -Math.cos(a);
        line(c, cx - sx * tail, cy - sy * tail, cx + sx * len, cy + sy * len, w, color);
    }

    static float hourDeg(Data d) {
        return (d.now.get(Calendar.HOUR) + d.now.get(Calendar.MINUTE) / 60f) * 30f;
    }

    static float minuteDeg(Data d) {
        return d.now.get(Calendar.MINUTE) * 6f;
    }

    static int withAlpha(int color, int a) {
        return (color & 0x00FFFFFF) | (a << 24);
    }

    static float dayFraction(Calendar c) {
        return (c.get(Calendar.HOUR_OF_DAY) * 60 + c.get(Calendar.MINUTE)) / 1440f;
    }
}
