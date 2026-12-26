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
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.drawable.GradientDrawable;
import android.view.View;
import android.widget.ImageView;

/**
 * "My screen": the four layouts, each tried on the real home screen while its row has the
 * focus, and four adjustments that are the same for all of them.
 */
final class LookPanel {

    private static final int[] NAMES = { R.string.lk_shelf, R.string.lk_cinema, R.string.lk_bottom, R.string.lk_calm };
    private static final int[] ABOUT = { R.string.lk_shelf_d, R.string.lk_cinema_d, R.string.lk_bottom_d, R.string.lk_calm_d };
    private static final int[] SIZES = { 6, 5, 4 };
    private static final int[] SIZE_NAMES = { R.string.lk_small, R.string.lk_medium, R.string.lk_large };
    private static final int[] COLORS = { R.string.lk_amber, R.string.lk_coral, R.string.lk_green, R.string.lk_blue, R.string.lk_lilac };

    private LookPanel() { }

    static View build(final Context c, final SettingsPanel.Host host) {
        final Panel p = new Panel(c, c.getString(R.string.lk_title), DiscoverPanel.name(c, Taste.selected(c)), Panel.SHEET);
        final Panel.Row[] looks = new Panel.Row[NAMES.length];
        final Panel.Row[] size = new Panel.Row[1];

        final Runnable leave = new Runnable() {
            public void run() {
                if (!Look.previewing()) return;
                Look.preview(-1);
                host.rebuildGrid();
            }
        };
        final Runnable mark = new Runnable() {
            public void run() {
                for (int i = 0; i < looks.length; i++) looks[i].setCurrent(i == Prefs.layout(c));
                if (size[0] != null) size[0].cell.setVisibility(Prefs.layout(c) == Look.CALM ? View.GONE : View.VISIBLE);
            }
        };
        for (int i = 0; i < NAMES.length; i++) {
            final int layout = i;
            looks[i] = p.addRow(c.getString(NAMES[i]), "", new Runnable() {
                public void run() {
                    Look.preview(-1);
                    Prefs.setLayout(c, layout);
                    host.rebuildGrid();
                    mark.run();
                }
            });
            ImageView thumb = looks[i].setThumb(64, 36);
            thumb.setImageBitmap(thumbnail(c, i));
            looks[i].setHelp(c.getString(ABOUT[i]));
            looks[i].setOnFocus(new Runnable() {
                public void run() {
                    if (Look.layout(c) == layout) return;
                    Look.preview(layout == Prefs.layout(c) ? -1 : layout);
                    host.rebuildGrid();
                }
            });
        }

        p.addHeader(c.getString(R.string.lk_adjust));
        size[0] = p.addRow(c.getString(R.string.lk_size), sizeName(c), null);
        size[0].setOnFocus(leave);
        size[0].cell.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                Prefs.setColumns(c, SIZES[(sizeIndex(c) + 1) % SIZES.length]);
                size[0].setValue(sizeName(c));
                host.rebuildGrid();
            }
        });
        final Panel.Row color = p.addRow(c.getString(R.string.lk_color), c.getString(COLORS[Prefs.accent(c)]), null);
        final ImageView dot = color.setThumb(24, 24);
        final Runnable paint = new Runnable() {
            public void run() {
                GradientDrawable d = new GradientDrawable();
                d.setShape(GradientDrawable.OVAL);
                d.setColor(Look.ACCENTS[Prefs.accent(c)]);
                dot.setBackground(d);
                color.setValue(c.getString(COLORS[Prefs.accent(c)]));
            }
        };
        paint.run();
        color.setOnFocus(leave);
        color.cell.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                Prefs.setAccent(c, (Prefs.accent(c) + 1) % Look.ACCENTS.length);
                host.rebuildGrid();
                paint.run();
                p.repaint();
            }
        });
        final Panel.Row back = p.addRow(c.getString(R.string.set_bg), Backgrounds.label(c), null).opens();
        back.setOnFocus(new Runnable() {
            public void run() {
                leave.run();
                back.setValue(Backgrounds.label(c));
            }
        });
        back.cell.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                host.showPanel(SettingsPanel.buildLook(c, host, new Runnable() {
                    public void run() { back.setValue(Backgrounds.label(c)); }
                }));
            }
        });
        final Panel.Row picks = p.addRow(c.getString(R.string.lk_picks), onOff(Prefs.homePicks(c)), null).asSwitch();
        picks.setOnFocus(leave);
        picks.cell.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                Prefs.setHomePicks(c, !Prefs.homePicks(c));
                picks.setValue(onOff(Prefs.homePicks(c)));
                host.rebuildGrid();
            }
        });
        final Panel.Row extras = p.addRow(c.getString(R.string.lk_extras), onOff(Prefs.showInputs(c)), null).asSwitch();
        extras.setOnFocus(leave);
        extras.cell.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                Prefs.setShowInputs(c, !Prefs.showInputs(c));
                extras.setValue(onOff(Prefs.showInputs(c)));
                host.rebuildGrid();
            }
        });
        p.addRow(c.getString(R.string.set_back), "", new Runnable() {
            public void run() { host.closePanel(); }
        }).setOnFocus(leave);
        mark.run();

        // Left with Back while trying one on: the screen goes back to the one that was chosen.
        p.root.addOnAttachStateChangeListener(new View.OnAttachStateChangeListener() {
            public void onViewAttachedToWindow(View v) { }
            public void onViewDetachedFromWindow(View v) { v.post(leave); leave.run(); }
        });
        return p.root;
    }

    private static String onOff(boolean on) { return on ? "on" : "off"; }

    private static int sizeIndex(Context c) {
        int cols = Prefs.columns(c);
        return cols >= 6 ? 0 : cols == 5 ? 1 : 2;
    }

    private static String sizeName(Context c) { return c.getString(SIZE_NAMES[sizeIndex(c)]); }

    /** A small drawing of a layout: the bar, the large things and the rows of tiles. */
    private static Bitmap thumbnail(Context c, int layout) {
        int w = AppModel.dp(c, 64), h = AppModel.dp(c, 36);
        Bitmap b = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
        Canvas cv = new Canvas(b);
        cv.drawColor(Theme.BG);
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        float u = w / 32f;
        if (layout == Look.SHELF) {
            row(cv, p, u, 3, 4, 4, Theme.EDGE);
            row(cv, p, u, 8, 4, 4, Theme.MUTE);
            row(cv, p, u, 13, 4, 4, Theme.EDGE);
        } else if (layout == Look.CINEMA) {
            row(cv, p, u, 2, 8, 1, Theme.MUTE);
            row(cv, p, u, 11, 3, 4, Theme.EDGE);
            row(cv, p, u, 15, 2, 6, Theme.EDGE);
        } else if (layout == Look.BOTTOM) {
            p.setColor(Theme.SUB);
            cv.drawRect(2 * u, 7 * u, 11 * u, 10 * u, p);
            row(cv, p, u, 12, 4, 5, Theme.EDGE);
        } else {
            row(cv, p, u, 2, 7, 2, Theme.EDGE);
            row(cv, p, u, 10, 7, 2, Theme.EDGE);
        }
        return b;
    }

    private static void row(Canvas cv, Paint p, float u, int top, int height, int n, int color) {
        p.setColor(color);
        float gap = u, width = (28 * u - (n - 1) * gap) / n;
        for (int i = 0; i < n; i++) {
            float x = 2 * u + i * (width + gap);
            cv.drawRect(x, top * u, x + width, (top + height) * u, p);
        }
    }
}
