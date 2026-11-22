package com.xaviourzone.aodfaces;

import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.RadialGradient;
import android.graphics.RectF;
import android.graphics.Shader;
import android.graphics.SweepGradient;

import java.util.Calendar;
import java.util.Locale;

/**
 * Ten original always-on faces for the square 720x720 AMOLED screen.
 * Mostly black backgrounds: black pixels are switched off, which saves battery.
 */
final class Faces {

    static final int ORANGE = 0xFFFF9F0A, TEAL = 0xFF30D5C8, BLUE = 0xFF0A84FF, LIME = 0xFFB4F000,
            PINK = 0xFFFF375F, VIOLET = 0xFFA78BFA, GREY = 0xFF8E8E93, DARK = 0xFF1C1C1E, WHITE = 0xFFFFFFFF;

    private Faces() {}

    static WatchFace[] all() {
        return new WatchFace[]{
                new Meridian(), new Ledger(), new Horizon(), new Stack(), new Words(),
                new Pulse(), new Nebula(), new Radar(), new Matrix(), new DualTime()};
    }

    // ================================================================== 1. Meridian
    /** Analog dial whose minute track follows the square screen edge. */
    static final class Meridian extends WatchFace {
        @Override String name() { return "Meridian"; }

        @Override
        void draw(Canvas c, float W, Data d) {
            float cx = W / 2, cy = W / 2, h = W * 0.455f;
            for (int m = 0; m < 60; m++) {
                double a = Math.toRadians(m * 6);
                float dx = (float) Math.sin(a), dy = (float) -Math.cos(a);
                float k = h / Math.max(Math.abs(dx), Math.abs(dy));
                float x = cx + dx * k, y = cy + dy * k;
                boolean hr = m % 5 == 0;
                float len = W * (hr ? 0.05f : 0.022f);
                line(c, x, y, x - dx * len, y - dy * len,
                        W * (hr ? 0.011f : 0.004f), hr ? WHITE : 0xFF5A5A5E);
            }
            float nr = W * 0.33f;
            String[] nums = {"12", "3", "6", "9"};
            for (int i = 0; i < 4; i++) {
                if (i == 1) continue; // date window lives at 3 o'clock
                double a = Math.toRadians(i * 90);
                text(c, nums[i], cx + (float) Math.sin(a) * nr, cy - (float) Math.cos(a) * nr, W * 0.11f, WHITE, LIGHT);
            }
            // date window
            box(c, cx + nr - W * 0.07f, cy - W * 0.045f, cx + nr + W * 0.07f, cy + W * 0.045f, W * 0.015f, DARK);
            text(c, fmt(d, "d"), cx + nr, cy, W * 0.055f, ORANGE, MEDIUM);
            label(c, fmt(d, "EEE"), cx, cy + W * 0.2f, W * 0.035f, GREY, Paint.Align.CENTER);
            label(c, d.battery + "%", cx, cy - W * 0.2f, W * 0.032f, d.battery <= 20 ? PINK : GREY, Paint.Align.CENTER);
            // hands
            hand(c, cx, cy, hourDeg(d), W * 0.22f, W * 0.03f, W * 0.032f, WHITE);
            hand(c, cx, cy, hourDeg(d), W * 0.17f, 0, W * 0.012f, 0xFF2C2C2E);
            hand(c, cx, cy, minuteDeg(d), W * 0.37f, W * 0.03f, W * 0.022f, WHITE);
            hand(c, cx, cy, minuteDeg(d), W * 0.32f, 0, W * 0.008f, 0xFF2C2C2E);
            disc(c, cx, cy, W * 0.022f, ORANGE);
            disc(c, cx, cy, W * 0.008f, 0xFF000000);
        }
    }

    // ================================================================== 2. Ledger
    /** Big time with a tidy list of data rows underneath. */
    static final class Ledger extends WatchFace {
        @Override String name() { return "Ledger"; }

        @Override
        void draw(Canvas c, float W, Data d) {
            float l = W * 0.08f, r = W * 0.92f;
            label(c, fmt(d, "EEEE d MMM"), l, W * 0.1f, W * 0.038f, ORANGE, Paint.Align.LEFT);
            text(c, hhmm(d), l - W * 0.012f, W * 0.29f, W * 0.27f, WHITE, MEDIUM, Paint.Align.LEFT);
            if (!d.h24) label(c, fmt(d, "a"), r, W * 0.1f, W * 0.035f, GREY, Paint.Align.RIGHT);
            String[][] rows = {
                    {"Steps", String.format(Locale.getDefault(), "%,d", d.steps)},
                    {"Battery", (d.charging ? "⚡" : "") + d.battery + "%"},
                    {"Alarm", d.alarm == null ? "Off" : d.alarm}};
            int[] cols = {LIME, d.battery <= 20 ? PINK : TEAL, ORANGE};
            float[] fr = {Math.min(1f, d.steps / (float) d.stepGoal), d.battery / 100f, d.alarm == null ? 0f : 1f};
            for (int i = 0; i < 3; i++) {
                float y = W * (0.55f + i * 0.14f);
                box(c, l, y - W * 0.055f, r, y + W * 0.055f, W * 0.035f, 0xFF121214);
                disc(c, l + W * 0.06f, y, W * 0.018f, cols[i]);
                label(c, rows[i][0], l + W * 0.11f, y, W * 0.036f, GREY, Paint.Align.LEFT);
                text(c, rows[i][1], r - W * 0.04f, y, W * 0.055f, WHITE, MEDIUM, Paint.Align.RIGHT);
                if (i < 2) {
                    float bx = l + W * 0.11f, bw = W * 0.3f;
                    box(c, bx, y + W * 0.03f, bx + bw, y + W * 0.038f, W * 0.004f, withAlpha(cols[i], 60));
                    box(c, bx, y + W * 0.03f, bx + bw * Math.max(0.03f, fr[i]), y + W * 0.038f, W * 0.004f, cols[i]);
                }
            }
        }
    }

    // ================================================================== 3. Horizon
    /** Half-dial "sunrise" gauge: the hour sweeps across an arc, minutes as big digits. */
    static final class Horizon extends WatchFace {
        @Override String name() { return "Horizon"; }

        @Override
        void draw(Canvas c, float W, Data d) {
            float cx = W / 2, cy = W * 0.66f, r = W * 0.40f;
            // 24h day arc from left (00:00) over the top to right (24:00)
            RectF o = new RectF(cx - r, cy - r, cx + r, cy + r);
            clean();
            p.setStyle(Paint.Style.STROKE);
            p.setStrokeWidth(W * 0.012f);
            p.setStrokeCap(Paint.Cap.ROUND);
            p.setColor(0xFF2C2C2E);
            c.drawArc(o, 180, 180, false, p);
            float frac = dayFraction(d.now);
            p.setShader(new LinearGradient(cx - r, cy, cx + r, cy, BLUE, ORANGE, Shader.TileMode.CLAMP));
            c.drawArc(o, 180, 180 * frac, false, p);
            p.setShader(null);
            for (int h = 0; h <= 24; h += 3) {
                double a = Math.toRadians(180 + h * 7.5);
                float x1 = cx + (float) Math.cos(a) * (r - W * 0.035f), y1 = cy + (float) Math.sin(a) * (r - W * 0.035f);
                float x2 = cx + (float) Math.cos(a) * (r - W * 0.06f), y2 = cy + (float) Math.sin(a) * (r - W * 0.06f);
                line(c, x1, y1, x2, y2, W * 0.006f, h % 6 == 0 ? WHITE : 0xFF5A5A5E);
            }
            double a = Math.toRadians(180 + frac * 180);
            float sx = cx + (float) Math.cos(a) * r, sy = cy + (float) Math.sin(a) * r;
            clean();
            p.setShader(new RadialGradient(sx, sy, W * 0.07f, withAlpha(ORANGE, 150), withAlpha(ORANGE, 0), Shader.TileMode.CLAMP));
            c.drawCircle(sx, sy, W * 0.07f, p);
            disc(c, sx, sy, W * 0.026f, 0xFFFFD60A);
            text(c, hhmm(d), cx, cy - W * 0.115f, W * 0.17f, WHITE, LIGHT);
            line(c, W * 0.08f, cy, W * 0.92f, cy, W * 0.003f, 0xFF3A3A3C);
            label(c, fmt(d, "EEE d MMM"), cx, cy + W * 0.09f, W * 0.04f, ORANGE, Paint.Align.CENTER);
            label(c, (d.charging ? "⚡ " : "") + d.battery + "%   •   " + d.steps + " steps",
                    cx, cy + W * 0.18f, W * 0.032f, GREY, Paint.Align.CENTER);
        }
    }

    // ================================================================== 4. Stack
    /** Huge stacked hour and minute digits with a warm gradient. */
    static final class Stack extends WatchFace {
        @Override String name() { return "Stack"; }

        @Override
        void draw(Canvas c, float W, Data d) {
            float cx = W * 0.44f;
            clean();
            p.setTypeface(BLACK);
            p.setTextSize(W * 0.42f);
            p.setTextAlign(Paint.Align.CENTER);
            p.setShader(new LinearGradient(0, W * 0.05f, 0, W * 0.48f, 0xFFFFD60A, ORANGE, Shader.TileMode.CLAMP));
            Paint.FontMetrics fm = p.getFontMetrics();
            c.drawText(hour(d), cx, W * 0.27f - (fm.ascent + fm.descent) / 2f, p);
            p.setShader(null);
            p.setStyle(Paint.Style.STROKE);
            p.setStrokeWidth(W * 0.009f);
            p.setColor(WHITE);
            c.drawText(minute(d), cx, W * 0.72f - (fm.ascent + fm.descent) / 2f, p);
            // side column
            float x = W * 0.9f;
            label(c, fmt(d, "EEE"), x, W * 0.2f, W * 0.04f, ORANGE, Paint.Align.CENTER);
            text(c, fmt(d, "d"), x, W * 0.28f, W * 0.07f, WHITE, MEDIUM);
            line(c, x - W * 0.04f, W * 0.37f, x + W * 0.04f, W * 0.37f, W * 0.004f, 0xFF3A3A3C);
            progress(c, x, W * 0.5f, W * 0.05f, W * 0.012f, d.battery / 100f, d.battery <= 20 ? PINK : LIME);
            label(c, String.valueOf(d.battery), x, W * 0.5f, W * 0.028f, WHITE, Paint.Align.CENTER);
            progress(c, x, W * 0.67f, W * 0.05f, W * 0.012f, Math.min(1f, d.steps / (float) d.stepGoal), TEAL);
            label(c, d.steps >= 1000 ? (d.steps / 1000) + "k" : String.valueOf(d.steps), x, W * 0.67f, W * 0.028f, WHITE, Paint.Align.CENTER);
            if (!d.h24) label(c, fmt(d, "a"), x, W * 0.84f, W * 0.035f, GREY, Paint.Align.CENTER);
        }
    }

    // ================================================================== 5. Words
    /** The time written out in words, current hour in colour. */
    static final class Words extends WatchFace {
        @Override String name() { return "Words"; }

        static final String[] NUM = {"twelve", "one", "two", "three", "four", "five", "six", "seven",
                "eight", "nine", "ten", "eleven", "twelve"};

        @Override
        void draw(Canvas c, float W, Data d) {
            int h = d.now.get(Calendar.HOUR), m = d.now.get(Calendar.MINUTE);
            int five = Math.round(m / 5f) * 5;
            String[] lines;
            int hourLine;
            if (five == 0 || five == 60) {
                int hh = five == 60 ? (h + 1) % 12 : h;
                lines = new String[]{"it's", NUM[hh], "o'clock"};
                hourLine = 1;
            } else {
                String[] past = {"", "five", "ten", "quarter", "twenty", "twenty-five", "half"};
                if (five <= 30) {
                    lines = new String[]{"it's " + past[five / 5], "past", NUM[h]};
                } else {
                    lines = new String[]{"it's " + past[(60 - five) / 5], "to", NUM[(h + 1) % 12]};
                }
                hourLine = 2;
            }
            float l = W * 0.08f;
            float size = W * 0.13f;
            for (int i = 0; i < lines.length; i++) {
                boolean hl = i == hourLine;
                String s = lines[i];
                // shrink long lines to fit the width
                clean();
                p.setTypeface(hl ? BOLD : LIGHT);
                p.setTextSize(size);
                float tw = p.measureText(s);
                float sz = tw > W * 0.84f ? size * W * 0.84f / tw : size;
                text(c, s, l, W * (0.2f + i * 0.18f), sz, hl ? ORANGE : WHITE, hl ? BOLD : LIGHT, Paint.Align.LEFT);
            }
            line(c, l, W * 0.76f, W * 0.92f, W * 0.76f, W * 0.003f, 0xFF3A3A3C);
            label(c, hhmm(d) + "  •  " + fmt(d, "EEE d MMM"), l, W * 0.84f, W * 0.036f, GREY, Paint.Align.LEFT);
            label(c, d.battery + "%", W * 0.92f, W * 0.84f, W * 0.036f, d.battery <= 20 ? PINK : GREY, Paint.Align.RIGHT);
        }
    }

    // ================================================================== 6. Pulse
    /** Sporty: bold italic time and segmented step / battery bars. */
    static final class Pulse extends WatchFace {
        @Override String name() { return "Pulse"; }

        @Override
        void draw(Canvas c, float W, Data d) {
            float l = W * 0.08f, r = W * 0.92f;
            label(c, fmt(d, "EEE d MMM"), l, W * 0.1f, W * 0.04f, LIME, Paint.Align.LEFT);
            label(c, (d.charging ? "⚡" : "") + d.battery + "%", r, W * 0.1f, W * 0.04f, GREY, Paint.Align.RIGHT);
            clean();
            p.setTypeface(CONDENSED);
            p.setTextSize(W * 0.33f);
            p.setTextSkewX(-0.18f);
            p.setColor(WHITE);
            p.setTextAlign(Paint.Align.LEFT);
            Paint.FontMetrics fm = p.getFontMetrics();
            c.drawText(hhmm(d), l - W * 0.01f, W * 0.34f - (fm.ascent + fm.descent) / 2f, p);
            p.setTextSkewX(0f);
            bars(c, W, l, r, W * 0.6f, "Steps", String.format(Locale.getDefault(), "%,d", d.steps),
                    Math.min(1f, d.steps / (float) d.stepGoal), LIME);
            bars(c, W, l, r, W * 0.8f, "Battery", d.battery + "%", d.battery / 100f, d.battery <= 20 ? PINK : ORANGE);
        }

        private void bars(Canvas c, float W, float l, float r, float y, String name, String value, float frac, int color) {
            label(c, name, l, y - W * 0.045f, W * 0.032f, GREY, Paint.Align.LEFT);
            text(c, value, r, y - W * 0.05f, W * 0.05f, WHITE, MEDIUM, Paint.Align.RIGHT);
            int segs = 12;
            float gap = W * 0.012f, sw = (r - l - gap * (segs - 1)) / segs;
            int lit = Math.round(frac * segs);
            for (int i = 0; i < segs; i++) {
                float x = l + i * (sw + gap);
                box(c, x, y, x + sw, y + W * 0.05f, W * 0.01f, i < lit ? color : withAlpha(color, 45));
            }
        }
    }

    // ================================================================== 7. Nebula
    /** Soft colour clouds behind a thin time. */
    static final class Nebula extends WatchFace {
        @Override String name() { return "Nebula"; }

        @Override
        void draw(Canvas c, float W, Data d) {
            clean();
            p.setShader(new RadialGradient(W * 0.25f, W * 0.3f, W * 0.55f, withAlpha(VIOLET, 90), 0x00000000, Shader.TileMode.CLAMP));
            c.drawRect(0, 0, W, W, p);
            p.setShader(new RadialGradient(W * 0.8f, W * 0.75f, W * 0.55f, withAlpha(BLUE, 80), 0x00000000, Shader.TileMode.CLAMP));
            c.drawRect(0, 0, W, W, p);
            p.setShader(new RadialGradient(W * 0.75f, W * 0.15f, W * 0.35f, withAlpha(PINK, 50), 0x00000000, Shader.TileMode.CLAMP));
            c.drawRect(0, 0, W, W, p);
            p.setShader(null);
            text(c, hhmm(d), W / 2, W * 0.46f, W * 0.27f, WHITE, THIN);
            label(c, fmt(d, "EEEE  d  MMMM"), W / 2, W * 0.66f, W * 0.036f, 0xFFDCD6FF, Paint.Align.CENTER);
            disc(c, W * 0.44f, W * 0.8f, W * 0.01f, d.battery <= 20 ? PINK : 0xFFDCD6FF);
            label(c, d.battery + "%", W * 0.47f, W * 0.8f, W * 0.032f, 0xFFB8B0E0, Paint.Align.LEFT);
        }
    }

    // ================================================================== 8. Radar
    /** Analog: the minutes fill as a sweeping glow, the hour rides an outer ring. */
    static final class Radar extends WatchFace {
        @Override String name() { return "Radar"; }

        @Override
        void draw(Canvas c, float W, Data d) {
            float cx = W / 2, cy = W / 2, r = W * 0.4f;
            float md = minuteDeg(d);
            // sweep: transparent at 12, bright at the minute hand
            clean();
            float[] pos = {0f, Math.max(0.001f, md / 360f), Math.min(1f, md / 360f + 0.001f), 1f};
            int[] cols = {withAlpha(TEAL, 0), withAlpha(TEAL, 140), 0x00000000, 0x00000000};
            SweepGradient sg = new SweepGradient(cx, cy, cols, pos);
            android.graphics.Matrix mx = new android.graphics.Matrix();
            mx.setRotate(-90, cx, cy);
            sg.setLocalMatrix(mx);
            p.setShader(sg);
            c.drawCircle(cx, cy, r * 0.86f, p);
            p.setShader(null);
            for (int i = 1; i <= 3; i++) ring(c, cx, cy, r * 0.86f * i / 3f, W * 0.002f, 0xFF203A38);
            for (int i = 0; i < 60; i++) {
                double a = Math.toRadians(i * 6);
                float x = cx + (float) Math.sin(a) * r, y = cy - (float) Math.cos(a) * r;
                disc(c, x, y, W * (i % 5 == 0 ? 0.008f : 0.0035f), i % 5 == 0 ? WHITE : 0xFF4A4A4E);
            }
            hand(c, cx, cy, md, r * 0.86f, 0, W * 0.008f, TEAL);
            // hour marker on the outer ring
            double ha = Math.toRadians(hourDeg(d));
            float hr = r + W * 0.045f;
            float hx = cx + (float) Math.sin(ha) * hr, hy = cy - (float) Math.cos(ha) * hr;
            ring(c, cx, cy, hr, W * 0.003f, 0xFF2C2C2E);
            disc(c, hx, hy, W * 0.026f, ORANGE);
            text(c, fmt(d, d.h24 ? "H" : "h"), hx, hy, W * 0.026f, 0xFF000000, BOLD);
            disc(c, cx, cy, W * 0.012f, TEAL);
            label(c, fmt(d, "EEE d"), cx, cy + r * 0.42f, W * 0.034f, GREY, Paint.Align.CENTER);
            label(c, d.battery + "%", cx, cy - r * 0.42f, W * 0.03f, GREY, Paint.Align.CENTER);
        }
    }

    // ================================================================== 9. Matrix
    /** Retro dot-matrix LED digits. */
    static final class Matrix extends WatchFace {
        @Override String name() { return "Dot Matrix"; }

        // 5x7 glyphs for 0-9 and ':' (each string is 7 rows of 5 bits)
        static final String[] GLYPHS = {
                "01110100011000110001100011000101110", "00100011000010000100001000010001110",
                "01110100010000100010001000100011111", "11111000100010000010000011000101110",
                "00010001100101010010111110001000010", "11111100001111000001000011000101110",
                "00110010001000011110100011000101110", "11111000010001000100010000100001000",
                "01110100011000101110100011000101110", "01110100011000101111000010001001100",
                "00000001000010000000001000010000000"};

        @Override
        void draw(Canvas c, float W, Data d) {
            String t = hhmm(d);
            float dot = W * 0.025f, pitch = W * 0.031f;
            float glyphW = pitch * 5, gap = pitch * 1.2f;
            float total = 0;
            for (int i = 0; i < t.length(); i++) total += (t.charAt(i) == ':' ? pitch * 3 : glyphW) + (i < t.length() - 1 ? gap : 0);
            float x = (W - total) / 2, y0 = W * 0.42f - pitch * 3.5f;
            for (int i = 0; i < t.length(); i++) {
                char ch = t.charAt(i);
                String g = ch == ':' ? GLYPHS[10] : GLYPHS[ch - '0'];
                int cols = ch == ':' ? 3 : 5;
                int colOffset = ch == ':' ? 1 : 0;
                for (int r = 0; r < 7; r++) for (int col = 0; col < cols; col++) {
                    boolean on = g.charAt(r * 5 + col + colOffset) == '1';
                    disc(c, x + col * pitch + pitch / 2, y0 + r * pitch + pitch / 2, on ? dot / 2 : dot / 3.2f, on ? ORANGE : 0xFF1A1006);
                }
                x += (ch == ':' ? pitch * 3 : glyphW) + gap;
            }
            text(c, fmt(d, "EEE dd.MM").toUpperCase(Locale.getDefault()), W / 2, W * 0.7f, W * 0.065f, 0xFFFFB340, MONO);
            text(c, "BAT " + d.battery + "%  STP " + d.steps, W / 2, W * 0.82f, W * 0.04f, 0xFF8A6020, MONO);
        }
    }

    // ================================================================== 10. Dual Time
    /** Home time on top, a second time zone below, day progress in between. */
    static final class DualTime extends WatchFace {
        @Override String name() { return "Dual Time"; }

        @Override
        void draw(Canvas c, float W, Data d) {
            float l = W * 0.08f, r = W * 0.92f;
            label(c, "Local • " + fmt(d, "EEE d MMM"), l, W * 0.1f, W * 0.035f, BLUE, Paint.Align.LEFT);
            label(c, d.battery + "%", r, W * 0.1f, W * 0.035f, GREY, Paint.Align.RIGHT);
            text(c, hhmm(d), l - W * 0.01f, W * 0.27f, W * 0.24f, WHITE, LIGHT, Paint.Align.LEFT);

            // day progress line with a dot for now
            float y = W * 0.47f;
            line(c, l, y, r, y, W * 0.006f, 0xFF2C2C2E);
            float fx = l + (r - l) * dayFraction(d.now);
            line(c, l, y, fx, y, W * 0.006f, BLUE);
            disc(c, fx, y, W * 0.016f, WHITE);

            Calendar other = Calendar.getInstance(d.zone);
            other.setTimeInMillis(d.now.getTimeInMillis());
            java.text.SimpleDateFormat f = new java.text.SimpleDateFormat(d.h24 ? "HH:mm" : "h:mm a", Locale.getDefault());
            f.setTimeZone(d.zone);
            int diffMin = (d.zone.getOffset(d.now.getTimeInMillis()) - d.now.getTimeZone().getOffset(d.now.getTimeInMillis())) / 60000;
            String diff = (diffMin >= 0 ? "+" : "−") + Math.abs(diffMin) / 60 + (Math.abs(diffMin) % 60 != 0 ? ":" + String.format(Locale.US, "%02d", Math.abs(diffMin) % 60) : "") + "h";
            label(c, d.zoneName + "  " + diff, l, W * 0.6f, W * 0.035f, ORANGE, Paint.Align.LEFT);
            text(c, f.format(other.getTime()), l - W * 0.005f, W * 0.73f, W * 0.15f, 0xFFD1D1D6, LIGHT, Paint.Align.LEFT);
            int oh = other.get(Calendar.HOUR_OF_DAY);
            boolean dayTime = oh >= 6 && oh < 18;
            disc(c, r - W * 0.05f, W * 0.73f, W * 0.04f, dayTime ? 0xFFFFD60A : 0xFF5E5CE6);
            if (!dayTime) disc(c, r - W * 0.035f, W * 0.715f, W * 0.035f, 0xFF000000);
            String dayRel = other.get(Calendar.DAY_OF_YEAR) == d.now.get(Calendar.DAY_OF_YEAR) ? "Today"
                    : other.after(d.now) ? "Tomorrow" : "Yesterday";
            label(c, dayRel, l, W * 0.86f, W * 0.032f, GREY, Paint.Align.LEFT);
        }
    }
}
