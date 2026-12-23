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

import android.graphics.Canvas;
import android.graphics.ColorFilter;
import android.graphics.Paint;
import android.graphics.PixelFormat;
import android.graphics.RectF;
import android.graphics.drawable.Drawable;
import android.view.View;

/**
 * Emberpick's one look: near-black, flat cards with small corners, and a focus drawn as a light
 * border over a hard shadow in the accent colour. Every page takes its colours from here.
 */
final class Theme {

    static final int BG = 0xFF141110, SURFACE = 0xFF1D1917, CARD = 0xFF2B2421, EDGE = 0xFF6E625A;
    static final int TEXT = 0xFFF7F2EC, SUB = 0xFFC9BEB4, MUTE = 0xFFA2968C;
    static int ACCENT = HardFocus.ACCENT;
    /** Corner radius, in dp. */
    static final int RADIUS = 8;

    private Theme() { }

    /**
     * The focused state of a card-like view. The card keeps the view's size, so what is on it
     * stays centred; the shadow falls outside, so the views around it are told not to clip it,
     * up to the list that scrolls them.
     */
    static Drawable focused(View v, int fill) {
        for (android.view.ViewParent p = v.getParent(); p instanceof android.view.ViewGroup
                && !(p instanceof android.widget.ScrollView)
                && !(p instanceof android.widget.HorizontalScrollView); p = p.getParent()) {
            ((android.view.ViewGroup) p).setClipChildren(false);
        }
        return new Box(v.getResources().getDisplayMetrics().density, fill);
    }

    private static final class Box extends Drawable {
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final float d;
        private final int fill;

        Box(float d, int fill) { this.d = d; this.fill = fill; }

        @Override public void draw(Canvas cv) {
            android.graphics.Rect b = getBounds();
            float s = 4 * d, r = RADIUS * d, stroke = 2 * d;
            paint.setStyle(Paint.Style.FILL);
            paint.setColor(ACCENT);
            cv.drawRoundRect(new RectF(b.left + s, b.top + s, b.right + s, b.bottom + s), r, r, paint);
            RectF card = new RectF(b);
            paint.setColor(fill);
            cv.drawRoundRect(card, r, r, paint);
            paint.setStyle(Paint.Style.STROKE);
            paint.setStrokeWidth(stroke);
            paint.setColor(TEXT);
            card.inset(stroke / 2, stroke / 2);
            cv.drawRoundRect(card, r, r, paint);
        }

        @Override public void setAlpha(int alpha) { }
        @Override public void setColorFilter(ColorFilter filter) { }
        @Override public int getOpacity() { return PixelFormat.TRANSLUCENT; }
    }

    /**
     * A large drawing brought down to its size on screen, halving first. Shrinking it ten times
     * in one step, as an ImageView would, skips most of its pixels and leaves stair steps.
     */
    static android.graphics.Bitmap smooth(android.content.Context c, int res, int px) {
        android.graphics.BitmapFactory.Options o = new android.graphics.BitmapFactory.Options();
        o.inScaled = false;
        android.graphics.Bitmap b = android.graphics.BitmapFactory.decodeResource(c.getResources(), res, o);
        while (b.getWidth() >= 2 * px) {
            b = android.graphics.Bitmap.createScaledBitmap(b, b.getWidth() / 2, b.getHeight() / 2, true);
        }
        b = android.graphics.Bitmap.createScaledBitmap(b, px, px, true);
        // Drawn pixel for pixel: the screen's density must not rescale it.
        b.setDensity(c.getResources().getDisplayMetrics().densityDpi);
        return b;
    }
}
