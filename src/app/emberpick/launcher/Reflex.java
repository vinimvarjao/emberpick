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

import android.animation.ValueAnimator;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.ColorFilter;
import android.graphics.Paint;
import android.graphics.PixelFormat;
import android.graphics.drawable.Drawable;

/**
 * The background that takes its colours from the title in focus: that tile's picture reduced
 * to a few dozen colours, mixed into the app's near-black and stretched over the screen.
 * An app's tile is a logo, and the average of a logo is grey: for an app it is the glow below
 * in the logo's own strongest colour, quieter than a title's. With neither, or a logo with no
 * colour in it, a warm glow in the accent colour.
 *
 * The whole picture is one tiny opaque bitmap, a few KB, drawn in a single pass.
 */
final class Reflex extends Drawable {

    private static final int W = 48, H = 27;
    /** The grid the tile is read in, and the points read per cell each way. */
    private static final int GW = 8, GH = 5, SAMPLES = 4;
    private static final long FADE_MS = 700L;

    private final Bitmap bitmap = Bitmap.createBitmap(W, H, Bitmap.Config.ARGB_8888);
    private final Paint paint = new Paint(Paint.FILTER_BITMAP_FLAG | Paint.DITHER_FLAG);
    private final int[] shown = new int[W * H];
    private ValueAnimator fading;
    /** What is painted or being faded to, so the same title is not read twice. */
    private Object source;

    Reflex() { glow(); }

    /** Fades to the colours of this tile. */
    void show(Bitmap tile) {
        if (tile == null || tile == source || tile.isRecycled()) return;
        source = tile;
        fadeTo(colours(tile));
    }

    /** Fades to a glow in this app's own colour, or the accent's if its logo has none. */
    void showApp(Bitmap tile) {
        int brand = tile == null || tile.isRecycled() ? 0 : brand(tile);
        if (brand == 0) glow(); else glow(brand, 0.8f);
    }

    /** Back to the accent glow, when there is no title to take colours from. */
    void glow() { glow(Theme.ACCENT, 1f); }

    private void glow(int colour, float strength) {
        Integer key = Integer.valueOf(colour);
        if (key.equals(source)) return;
        boolean first = source == null;
        source = key;
        int[] to = new int[W * H];
        for (int y = 0; y < H; y++) {
            for (int x = 0; x < W; x++) {
                int c = Theme.BG;
                // Top right in a deepened colour, bottom left in a fainter one; the accent's
                // turns redder there, a brand's keeps its own hue.
                c = mix(c, mix(colour, 0xFF000000, 0.45f), strength * 0.75f * reach(x, y, W, 0, 35, 23));
                c = mix(c, mix(colour, colour == Theme.ACCENT ? 0xFF7A1010 : 0xFF000000, 0.65f), strength * 0.45f * reach(x, y, 0, H, 32, 20));
                to[y * W + x] = c;
            }
        }
        if (first) paintNow(to); else fadeTo(to);
    }

    private static final int HUES = 24;

    /**
     * The colour a logo is known by: the hue with the most vivid area, leaving out white,
     * black and grey. 0 when there is too little of any to call it the logo's colour.
     */
    private static int brand(Bitmap tile) {
        float[] weight = new float[HUES], hsv = new float[3];
        float[][] sum = new float[HUES][3];
        int seen = 0, nx = 40, ny = 24;
        for (int i = 0; i < nx * ny; i++) {
            int p = tile.getPixel((int) ((i % nx + 0.5f) * tile.getWidth() / nx),
                    (int) ((i / nx + 0.5f) * tile.getHeight() / ny));
            if (Color.alpha(p) < 128) continue;
            seen++;
            Color.colorToHSV(p, hsv);
            if (hsv[1] < 0.35f || hsv[2] < 0.25f) continue;
            float w = hsv[1] * hsv[2];
            int h = Math.min(HUES - 1, (int) (hsv[0] * HUES / 360f));
            weight[h] += w;
            sum[h][0] += w * Color.red(p);
            sum[h][1] += w * Color.green(p);
            sum[h][2] += w * Color.blue(p);
        }
        // A colour can straddle two bins, so each is judged with its neighbours.
        int best = -1;
        float most = 0;
        for (int h = 0; h < HUES; h++) {
            float w = weight[h] + weight[(h + 1) % HUES] + weight[(h + HUES - 1) % HUES];
            if (w > most) { most = w; best = h; }
        }
        if (best < 0 || most < seen * 0.03f) return 0;
        float r = 0, g = 0, b = 0;
        for (int k = -1; k <= 1; k++) {
            float[] s = sum[(best + k + HUES) % HUES];
            r += s[0]; g += s[1]; b += s[2];
        }
        Color.RGBToHSV((int) (r / most), (int) (g / most), (int) (b / most), hsv);
        // Dark logos are brought up to where they show; the glow deepens every colour alike.
        hsv[2] = Math.max(hsv[2], 0.75f);
        return Color.HSVToColor(hsv);
    }

    /** How strongly a glow centred at (cx, cy) reaches this point, 0 to 1. */
    private static float reach(int x, int y, int cx, int cy, int rx, int ry) {
        float dx = (x - cx) / (float) rx, dy = (y - cy) / (float) ry;
        float d = 1f - (float) Math.sqrt(dx * dx + dy * dy);
        return d <= 0 ? 0 : d * (float) Math.sqrt(d);
    }

    private static int[] colours(Bitmap tile) {
        int[] grid = new int[GW * GH];
        for (int gy = 0; gy < GH; gy++) {
            for (int gx = 0; gx < GW; gx++) {
                int r = 0, g = 0, b = 0, n = 0;
                for (int i = 0; i < SAMPLES * SAMPLES; i++) {
                    int x = (int) ((gx + (i % SAMPLES + 0.5f) / SAMPLES) * tile.getWidth() / GW);
                    int y = (int) ((gy + (i / SAMPLES + 0.5f) / SAMPLES) * tile.getHeight() / GH);
                    int p = tile.getPixel(x, y);
                    // The rounded corners are clear.
                    if (Color.alpha(p) < 128) continue;
                    r += Color.red(p); g += Color.green(p); b += Color.blue(p); n++;
                }
                grid[gy * GW + gx] = n == 0 ? Theme.BG : Color.rgb(r / n, g / n, b / n);
            }
        }
        int[] out = new int[W * H];
        for (int y = 0; y < H; y++) {
            float fy = y * (GH - 1) / (float) (H - 1);
            int y0 = Math.min((int) fy, GH - 2);
            // Strongest at the top, nearly gone at the foot, where the rows carry on.
            float fade = 0.85f * y / (H - 1);
            for (int x = 0; x < W; x++) {
                float fx = x * (GW - 1) / (float) (W - 1);
                int x0 = Math.min((int) fx, GW - 2);
                int top = mix(grid[y0 * GW + x0], grid[y0 * GW + x0 + 1], fx - x0);
                int low = mix(grid[(y0 + 1) * GW + x0], grid[(y0 + 1) * GW + x0 + 1], fx - x0);
                // Held well below the text's brightness, whatever the picture.
                int c = mix(Theme.BG, mix(top, low, fy - y0), 0.45f);
                out[y * W + x] = mix(c, Theme.BG, fade);
            }
        }
        return out;
    }

    private static int mix(int a, int b, float t) {
        return Color.rgb(
                (int) (Color.red(a) + (Color.red(b) - Color.red(a)) * t + 0.5f),
                (int) (Color.green(a) + (Color.green(b) - Color.green(a)) * t + 0.5f),
                (int) (Color.blue(a) + (Color.blue(b) - Color.blue(a)) * t + 0.5f));
    }

    private void paintNow(int[] px) {
        System.arraycopy(px, 0, shown, 0, shown.length);
        bitmap.setPixels(shown, 0, W, 0, 0, W, H);
        invalidateSelf();
    }

    private void fadeTo(final int[] to) {
        if (fading != null) fading.cancel();
        // Off screen there is nothing to watch.
        if (getCallback() == null || !isVisible()) { paintNow(to); return; }
        final int[] from = shown.clone();
        fading = ValueAnimator.ofFloat(0f, 1f);
        fading.setDuration(FADE_MS);
        // Quick to answer, slow to settle; a change on the way carries on from what is shown.
        fading.setInterpolator(new android.view.animation.DecelerateInterpolator(1.5f));
        fading.addUpdateListener(new ValueAnimator.AnimatorUpdateListener() {
            public void onAnimationUpdate(ValueAnimator a) {
                float t = (Float) a.getAnimatedValue();
                for (int i = 0; i < shown.length; i++) shown[i] = mix(from[i], to[i], t);
                bitmap.setPixels(shown, 0, W, 0, 0, W, H);
                invalidateSelf();
            }
        });
        fading.start();
    }

    @Override public void draw(Canvas cv) { cv.drawBitmap(bitmap, null, getBounds(), paint); }
    @Override public void setAlpha(int alpha) { }
    @Override public void setColorFilter(ColorFilter filter) { }
    @Override public int getOpacity() { return PixelFormat.OPAQUE; }
}
