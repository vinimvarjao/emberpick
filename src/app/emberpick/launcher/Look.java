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

/**
 * The shape of the home screen. Every profile keeps its own: one of four layouts, then size,
 * accent colour, background and rows on top. All four share the same colours, cards and focus.
 */
final class Look {

    /** Apps first, the picks under them. */
    static final int SHELF = 0;
    /** A large featured pick, the picks, then smaller apps. */
    static final int CINEMA = 1;
    /** The background open, with a large clock and the apps along the bottom. */
    static final int BOTTOM = 2;
    /** A few very large tiles and next to nothing else. */
    static final int CALM = 3;

    static final int[] ACCENTS = { 0xFFFFAE45, 0xFFFF7A6B, 0xFF7BD88F, 0xFF6FB7FF, 0xFFC3A6FF };

    /** A layout being tried out from its page, drawn but not saved; -1 when none is. */
    private static int preview = -1;

    private Look() { }

    static int layout(Context c) { return preview >= 0 ? preview : Prefs.layout(c); }

    static void preview(int layout) { preview = layout; }

    static boolean previewing() { return preview >= 0; }

    /** Puts the profile's accent into the colours every page draws with. */
    static void apply(Context c) {
        int i = Math.max(0, Math.min(ACCENTS.length - 1, Prefs.accent(c)));
        HardFocus.ACCENT = ACCENTS[i];
        Theme.ACCENT = ACCENTS[i];
    }
}
