/*
 * Emberpick - a replacement home screen for Fire TV.
 * Copyright (C) 2026 Homestead contributors
 *
 * This program is free software: you can redistribute it and/or modify it under the terms
 * of the GNU General Public License as published by the Free Software Foundation, either
 * version 3 of the License, or (at your option) any later version. It is distributed in
 * the hope that it will be useful, but WITHOUT ANY WARRANTY; without even the implied
 * warranty of MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE. See the GNU General
 * Public License for more details. You should have received a copy of the GNU General
 * Public License along with this program. If not, see <https://www.gnu.org/licenses/>.
 */
package app.emberpick.launcher;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.ColorFilter;
import android.graphics.LinearGradient;
import android.graphics.Matrix;
import android.graphics.Paint;
import android.graphics.PixelFormat;
import android.graphics.RadialGradient;
import android.graphics.RectF;
import android.graphics.Shader;
import android.graphics.drawable.Drawable;
import android.os.SystemClock;
import android.view.View;

/**
 * The look shared by every page and by what Emberpick shows over other apps: no
 * boxes; the picture darkens softly where there is something to read, and what is selected or
 * in progress is lit, in the profile's accent.
 *
 * Plain gradients only. A blur of what is behind would need Android 12.
 */
final class Glow {

    private Glow() { }

    /** A line of light: a solid core with a soft halo. Make one per view; it keeps its shaders. */
    static final class Bar {
        private final Paint core = new Paint(Paint.ANTI_ALIAS_FLAG), body = new Paint(), tip = new Paint();
        private final RectF r = new RectF();
        final float halo, thick;
        private final int accent;

        Bar(float thick, float halo) {
            this.thick = thick;
            this.halo = halo;
            accent = Theme.ACCENT;
            int clear = accent & 0x00FFFFFF, lit = 0x66000000 | clear;
            // Drawn around 0,0 and moved into place, so they are made only once.
            body.setShader(new LinearGradient(0, -halo, 0, halo, new int[]{ clear, lit, clear }, null, Shader.TileMode.CLAMP));
            tip.setShader(new RadialGradient(0, 0, halo, lit, clear, Shader.TileMode.CLAMP));
        }

        /** Lit from x0 to x1, centred on y. */
        void draw(Canvas cv, float x0, float x1, float y) {
            float h = thick / 2;
            if (x1 - x0 < thick) { float m = (x0 + x1) / 2; x0 = m - h; x1 = m + h; }
            float reach = x1 - x0 - thick;
            cv.save();
            cv.translate(x0 + h, y);
            cv.drawRect(0, -halo, reach, halo, body);
            cv.drawRect(-halo, -halo, 0, halo, tip);
            cv.translate(reach, 0);
            cv.drawRect(0, -halo, halo, halo, tip);
            cv.restore();
            line(cv, x0, x1, y, h, accent);
        }

        void line(Canvas cv, float x0, float x1, float y, float half, int color) {
            core.setColor(color);
            r.set(x0, y - half, x1, y + half);
            cv.drawRoundRect(r, half, half, core);
        }
    }

    private abstract static class Art extends Drawable {
        @Override public void setAlpha(int a) { }
        @Override public void setColorFilter(ColorFilter f) { }
        @Override public int getOpacity() { return PixelFormat.TRANSLUCENT; }
    }

    // ---------------------------------------------------------------- darkening

    /** Dark in the top right corner, gone before the other edges. */
    static Drawable corner() {
        return new Art() {
            private final Paint p = new Paint(Paint.DITHER_FLAG);
            @Override protected void onBoundsChange(android.graphics.Rect b) {
                RadialGradient g = new RadialGradient(0, 0, 1,
                        new int[]{ 0xFA0A0807, 0xF00A0807, 0xB00A0807, 0x3D0A0807, 0x000A0807 },
                        new float[]{ 0f, .45f, .66f, .84f, 1f }, Shader.TileMode.CLAMP);
                Matrix m = new Matrix();
                m.setScale(b.width(), b.height());
                m.postTranslate(b.right, b.top);
                g.setLocalMatrix(m);
                p.setShader(g);
            }
            @Override public void draw(Canvas cv) { cv.drawRect(getBounds(), p); }
        };
    }

    /** Dark on the right, dissolving to the left. */
    static Drawable side() {
        return new Art() {
            private final Paint p = new Paint(Paint.DITHER_FLAG);
            @Override protected void onBoundsChange(android.graphics.Rect b) {
                p.setShader(new LinearGradient(b.left, 0, b.right, 0,
                        new int[]{ 0x000D0A09, 0x660D0A09, 0xD90D0A09, 0xFC0D0A09, 0xFF0D0A09 },
                        new float[]{ 0f, .15f, .30f, .42f, 1f }, Shader.TileMode.CLAMP));
            }
            @Override public void draw(Canvas cv) { cv.drawRect(getBounds(), p); }
        };
    }

    /**
     * The ground of a sheet on the right edge: dark behind it, dissolving to the left over the
     * page. It reaches past the view's left side by two thirds of its width, so what holds the
     * view must not clip its children.
     */
    static Drawable sheet() {
        final Drawable side = side();
        return new Art() {
            @Override protected void onBoundsChange(android.graphics.Rect b) {
                side.setBounds(b.left - b.width() * 2 / 3, b.top, b.right, b.bottom);
            }
            @Override public void draw(Canvas cv) { side.draw(cv); }
        };
    }

    // ---------------------------------------------------------------- focus

    /** Lets light fall outside a view: nothing around it clips it, up to the list that scrolls it. */
    static void unclip(View v) {
        for (android.view.ViewParent p = v.getParent(); p instanceof android.view.ViewGroup
                && !(p instanceof android.widget.ScrollView)
                && !(p instanceof android.widget.HorizontalScrollView); p = p.getParent()) {
            ((android.view.ViewGroup) p).setClipChildren(false);
            ((android.view.ViewGroup) p).setClipToPadding(false);
        }
    }

    /** A focused button: brighter glass over a line of light. It needs 14 dp free below. */
    static Drawable button(View v) { return button(v, 0); }

    /** @param ring the colour of an edge that marks it as chosen, 0 for none */
    static Drawable button(final View v, final int ring) {
        unclip(v);
        final float d = v.getResources().getDisplayMetrics().density;
        final Under line = new Under(v, 6 * d, 8 * d, !(v.getBackground() instanceof Lit), true);
        return new Lit(d, ring, line);
    }

    private static final class Lit extends Art {
        private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final float d;
        private final int ring;
        private final Under line;

        Lit(float d, int ring, Under line) { this.d = d; this.ring = ring; this.line = line; }

        @Override protected void onBoundsChange(android.graphics.Rect b) { line.setBounds(b); }

        @Override public void draw(Canvas cv) {
            RectF r = new RectF(getBounds());
            float round = Theme.RADIUS * d;
            p.setStyle(Paint.Style.FILL);
            p.setColor(Theme.GLASS_LIT);
            cv.drawRoundRect(r, round, round, p);
            if (ring != 0) {
                p.setStyle(Paint.Style.STROKE);
                p.setStrokeWidth(2 * d);
                p.setColor(ring);
                r.inset(d, d);
                cv.drawRoundRect(r, round, round, p);
            }
            line.draw(cv);
        }
    }

    /** A picture card in or out of focus, as on the home screen: it grows a little over a line of light. */
    static void card(android.widget.FrameLayout v, boolean has) {
        unclip(v);
        float d = v.getResources().getDisplayMetrics().density;
        v.setForeground(has ? new Under(v, 6 * d, 5 * d, true, true) : null);
        float s = has ? 1.05f : 1f;
        v.animate().cancel();
        v.animate().scaleX(s).scaleY(s).setDuration(150).start();
    }

    /** A focused row: a wash of light, and a lit bar at its start. */
    static Drawable row(Context c) {
        final float d = c.getResources().getDisplayMetrics().density;
        return new Art() {
            private final Paint wash = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.DITHER_FLAG);
            private final Bar bar = new Bar(3.5f * d, 8 * d);
            @Override protected void onBoundsChange(android.graphics.Rect b) {
                wash.setShader(new LinearGradient(b.left, 0, b.right, 0, 0x3DFFFFFF, 0x17FFFFFF, Shader.TileMode.CLAMP));
            }
            @Override public void draw(Canvas cv) {
                RectF r = new RectF(getBounds());
                cv.drawRoundRect(r, 8 * d, 8 * d, wash);
                float reach = r.height() / 2 - 11 * d;
                cv.save();
                cv.rotate(90, r.left + bar.thick / 2, r.centerY());
                float x = r.left + bar.thick / 2;
                bar.draw(cv, x - reach, x + reach, r.centerY());
                cv.restore();
            }
        };
    }

    /**
     * A focused tile or button: a line of light that opens from the centre
     * under it. Drawn as the view's foreground, which stays the size it was.
     */
    static final class Under extends Art {
        private static final long OPEN_MS = 180L;
        private final View v;
        private final Bar bar;
        private final float y, inset;
        private final boolean fromBottom;
        private final long at;

        /** @param y the line's middle, from the view's top; @param inset from its sides */
        Under(View v, float y, float inset, boolean animate) { this(v, y, inset, animate, false); }

        /** @param fromBottom y counts from the view's bottom, for one not measured yet */
        Under(View v, float y, float inset, boolean animate, boolean fromBottom) {
            this.fromBottom = fromBottom;
            float d = v.getResources().getDisplayMetrics().density;
            this.v = v;
            this.y = y;
            this.inset = inset;
            bar = new Bar(3.5f * d, 8 * d);
            at = animate ? SystemClock.uptimeMillis() : 0L;
        }

        @Override public void draw(Canvas cv) {
            float t = Math.min(1f, (SystemClock.uptimeMillis() - at) / (float) OPEN_MS);
            float half = (getBounds().width() / 2f - inset) * (1f - (1f - t) * (1f - t) * (1f - t));
            float cx = getBounds().exactCenterX();
            bar.draw(cv, cx - half, cx + half, fromBottom ? getBounds().bottom + y : y);
            // The parent, since the light reaches past this view's own edges.
            if (t < 1f && v.getParent() instanceof View) {
                v.postInvalidateOnAnimation();
                ((View) v.getParent()).postInvalidateOnAnimation();
            }
        }
    }

    // ---------------------------------------------------------------- small pieces

    /** A lit dot: "this one is in use". */
    static Drawable dot(Context c) {
        final float d = c.getResources().getDisplayMetrics().density;
        return new Art() {
            private final Bar bar = new Bar(7 * d, 9 * d);
            @Override public int getIntrinsicWidth() { return (int) (18 * d); }
            @Override public int getIntrinsicHeight() { return (int) (18 * d); }
            @Override public void draw(Canvas cv) {
                float x = getBounds().exactCenterX();
                bar.draw(cv, x, x, getBounds().exactCenterY());
            }
        };
    }

    /** A thin line that shows time running out, work going on, or done. */
    static final class Progress extends View {
        private static final int EMPTYING = 0, WORKING = 1, FULL = 2;
        private static final long BEAT_MS = 1400L;
        private final Bar bar;
        private int mode = FULL;
        private long at, span;

        Progress(Context c) {
            super(c);
            float d = c.getResources().getDisplayMetrics().density;
            bar = new Bar(2.5f * d, 7 * d);
        }

        /** Height to give it: the halo needs the room. */
        int height() { return (int) (2 * bar.halo); }

        void empty(long ms) { set(EMPTYING, ms); }
        void work() { set(WORKING, 0); }
        void full() { set(FULL, 0); }

        private void set(int m, long ms) {
            mode = m;
            span = ms;
            at = SystemClock.uptimeMillis();
            invalidate();
        }

        @Override protected void onDraw(Canvas cv) {
            float x0 = bar.halo, w = getWidth() - 2 * bar.halo, y = getHeight() / 2f;
            long t = SystemClock.uptimeMillis() - at;
            bar.line(cv, x0, x0 + w, y, bar.thick / 2, 0x33FFFFFF);
            if (mode == EMPTYING) {
                float left = Math.max(0f, 1f - t / (float) span);
                if (left > 0f) {
                    bar.draw(cv, x0, x0 + w * left, y);
                    // Slow enough that fifteen steps a second look smooth, over a video.
                    postInvalidateDelayed(66);
                }
            } else if (mode == WORKING) {
                float s = .5f - .5f * (float) Math.cos(2 * Math.PI * (t % BEAT_MS) / BEAT_MS);
                float half = w * (.12f + .28f * s);
                bar.draw(cv, x0 + w / 2 - half, x0 + w / 2 + half, y);
                postInvalidateDelayed(33);
            } else {
                bar.draw(cv, x0, x0 + w, y);
            }
        }
    }
}
