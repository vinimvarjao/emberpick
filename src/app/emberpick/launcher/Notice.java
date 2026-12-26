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
import android.graphics.drawable.GradientDrawable;
import android.view.Gravity;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.TextView;
import android.widget.Toast;

/**
 * A short message at the foot (or head) of the screen, in the Glow look: a lit dot and the words
 * over a band of dark that fades out both ways, with no box. It is a system toast underneath, so it shows over other apps too
 * and a screen reader reads it out. Main thread only.
 */
final class Notice {

    /** The one showing, taken down by the next so they do not queue up. */
    private static Toast last;

    private Notice() { }

    static void show(Context c, int text, boolean longer) { show(c, c.getString(text), longer); }

    static void show(Context c, CharSequence text, boolean longer) { show(c, text, longer, false); }

    static void show(Context c, CharSequence text, boolean longer, boolean top) {
        TextView t = new TextView(c);
        t.setText(text);
        t.setTextColor(Theme.TEXT);
        t.setTextSize(17);
        t.setMaxWidth(AppModel.dp(c, 640));
        t.setCompoundDrawablesWithIntrinsicBounds(Glow.dot(c), null, null, null);
        t.setCompoundDrawablePadding(AppModel.dp(c, 10));

        FrameLayout ground = new FrameLayout(c);
        ground.setBackground(new GradientDrawable(GradientDrawable.Orientation.BOTTOM_TOP,
                new int[] { 0x00080605, 0xE6080605, 0xF2080605, 0xE6080605, 0x00080605 }));
        ground.setPadding(AppModel.dp(c, 48), AppModel.dp(c, 44), AppModel.dp(c, 48), AppModel.dp(c, 44));
        ground.addView(t, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT,
                ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.CENTER_HORIZONTAL | Gravity.BOTTOM));

        if (last != null) last.cancel();
        last = new Toast(c.getApplicationContext());
        last.setView(ground);
        last.setGravity((top ? Gravity.TOP : Gravity.BOTTOM) | Gravity.FILL_HORIZONTAL, 0, 0);
        last.setDuration(longer ? Toast.LENGTH_LONG : Toast.LENGTH_SHORT);
        last.show();
    }
}
