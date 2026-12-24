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
import android.graphics.Bitmap;
import android.graphics.Outline;
import android.graphics.drawable.GradientDrawable;
import android.os.Handler;
import android.os.Looper;
import android.text.TextUtils;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.ViewOutlineProvider;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.io.File;
import java.util.concurrent.ExecutorService;

/** The featured pick at the top of the Cinema layout: its picture, what it is and why. */
final class Hero {

    private static final ExecutorService WORK = Net.pool(1);
    private static final Handler UI = new Handler(Looper.getMainLooper());

    final FrameLayout view;
    private final Context c;
    private final ImageView art;
    private final TextView title, meta, why;
    private String showing;
    private boolean released;

    Hero(final Context c) {
        this.c = c;
        view = new FrameLayout(c);
        view.setBackgroundColor(Theme.SURFACE);
        view.setOutlineProvider(new ViewOutlineProvider() {
            public void getOutline(View v, Outline o) {
                o.setRoundRect(0, 0, v.getWidth(), v.getHeight(), AppModel.dp(c, Theme.RADIUS));
            }
        });
        view.setClipToOutline(true);
        art = new ImageView(c);
        art.setScaleType(ImageView.ScaleType.CENTER_CROP);
        view.addView(art, new FrameLayout.LayoutParams(AppModel.dp(c, 420),
                ViewGroup.LayoutParams.MATCH_PARENT, Gravity.END));
        // The picture fades into the page where the words are.
        View fade = new View(c);
        fade.setBackground(new GradientDrawable(GradientDrawable.Orientation.LEFT_RIGHT,
                new int[] { Theme.SURFACE, 0x00000000 }));
        FrameLayout.LayoutParams flp = new FrameLayout.LayoutParams(AppModel.dp(c, 220),
                ViewGroup.LayoutParams.MATCH_PARENT, Gravity.END);
        flp.rightMargin = AppModel.dp(c, 200);
        view.addView(fade, flp);
        LinearLayout words = new LinearLayout(c);
        words.setOrientation(LinearLayout.VERTICAL);
        words.setGravity(Gravity.BOTTOM);
        int pad = AppModel.dp(c, 20);
        words.setPadding(pad, pad, 0, pad);
        title = line(words, 28, Theme.TEXT, 2);
        meta = line(words, 14, Theme.SUB, 1);
        why = line(words, 14, Theme.ACCENT, 3);
        view.addView(words, new FrameLayout.LayoutParams(AppModel.dp(c, 420), ViewGroup.LayoutParams.MATCH_PARENT));
    }

    private TextView line(LinearLayout in, int sp, int color, int lines) {
        TextView v = new TextView(c);
        v.setTextSize(TypedValue.COMPLEX_UNIT_SP, sp);
        v.setTextColor(color);
        v.setMaxLines(lines);
        v.setEllipsize(TextUtils.TruncateAt.END);
        v.setPadding(0, AppModel.dp(c, 6), 0, 0);
        in.addView(v);
        return v;
    }

    void show(final String id, String label) {
        if (id == null || id.equals(showing)) return;
        showing = id;
        Cinemeta.Title t = Recs.title(id);
        title.setText(label);
        String m = "";
        if (t != null) {
            m = c.getString(t.series() ? R.string.dc_type_series : R.string.dc_type_movie);
            if (!t.year.isEmpty()) m += "  \u00b7  " + t.year;
            if (t.rating > 0) m += "  \u00b7  \u2605 " + t.rating;
        }
        meta.setText(m);
        why.setText(t == null ? "" : t.why);
        load(id);
    }

    /** Lets the picture go while the grid is off screen; restore() reads it again. */
    void release() {
        released = true;
        art.setImageBitmap(null);
    }

    void restore() {
        if (!released) return;
        released = false;
        if (showing != null) load(showing);
    }

    private void load(final String id) {
        released = false;
        art.setImageBitmap(null);
        WORK.execute(new Runnable() {
            public void run() {
                // Passed by already: the next one is what is wanted.
                if (!id.equals(showing)) return;
                File f = Backdrops.ensure(c, id);
                final Bitmap b = f == null ? null : Recs.decode(f, AppModel.dp(c, 420),
                        Bitmap.Config.RGB_565);
                UI.post(new Runnable() {
                    public void run() { if (!released && id.equals(showing)) art.setImageBitmap(b); }
                });
            }
        });
    }
}
