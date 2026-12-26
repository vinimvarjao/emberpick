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

/**
 * Emberpick's one look: near-black and warm, with no boxes around things at rest. What is in
 * focus or in use is lit in the profile's accent (Glow). Every page takes its colours from here.
 */
final class Theme {

    static final int BG = 0xFF141110, SURFACE = 0xFF1D1917, CARD = 0xFF2B2421, EDGE = 0xFF6E625A;
    static final int TEXT = 0xFFF7F2EC, SUB = 0xFFC9BEB4, MUTE = 0xFFA2968C;
    /** What a state is: working or done, needs a look, failed. Always beside words, never alone. */
    static final int OK = 0xFFA7D28F, WARN = 0xFFE8C468, BAD = 0xFFE89A8A;
    /** The ground of a button at rest, and of one in focus: light over whatever is behind. */
    static final int GLASS = 0x1FFFFFFF, GLASS_LIT = 0x3DFFFFFF;
    /** The watching profile's colour. It changes while the app runs: read it, never copy it to a constant. */
    static int ACCENT = HardFocus.ACCENT;
    /** Corner radius, in dp. */
    static final int RADIUS = 8;

    private Theme() { }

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
