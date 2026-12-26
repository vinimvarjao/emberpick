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
import android.view.Gravity;
import android.view.View;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.LinearLayout;

/** Who is watching, and the pages to add, rename, give a face to and remove profiles. */
final class ProfilesPanel {

    private ProfilesPanel() { }

    private static void face(Context c, Panel.Row row, String profile) {
        ImageView av = row.setThumb(36, 36);
        av.setBackground(null);
        av.setScaleType(ImageView.ScaleType.FIT_CENTER);
        av.setImageBitmap(Theme.smooth(c, DiscoverPanel.avatar(c, profile), AppModel.dp(c, 36)));
    }

    static View pick(final Context c, final SettingsPanel.Host host) {
        Panel p = new Panel(c, c.getString(R.string.dc_profile), null, Panel.SHEET);
        String now = Taste.selected(c);
        for (final String id : Taste.ids(c)) {
            Panel.Row r = p.addRow(DiscoverPanel.name(c, id), "", new Runnable() {
                public void run() {
                    Taste.select(c, id);
                    host.closePanel();
                    host.rebuildGrid();
                }
            });
            r.setCurrent(id.equals(now));
            face(c, r, id);
        }
        p.addRow(c.getString(R.string.pf_manage), "", new Runnable() {
            public void run() { host.replacePanel(manage(c, host)); }
        }).opens();
        p.addRow(c.getString(R.string.set_back), "", new Runnable() {
            public void run() { host.closePanel(); }
        });
        return p.root;
    }

    private static View manage(final Context c, final SettingsPanel.Host host) {
        final Panel p = new Panel(c, c.getString(R.string.pf_title), null, Panel.SHEET);
        for (final Taste.Person person : Taste.people(c)) {
            final Panel.Row r = p.addRow(DiscoverPanel.name(c, person.id), "", null).opens();
            final ImageView av = r.setThumb(36, 36);
            av.setBackground(null);
            av.setScaleType(ImageView.ScaleType.FIT_CENTER);
            final Runnable paint = new Runnable() {
                public void run() {
                    r.setLabel(DiscoverPanel.name(c, person.id));
                    av.setImageBitmap(Theme.smooth(c, DiscoverPanel.avatar(c, person.id), AppModel.dp(c, 36)));
                }
            };
            paint.run();
            r.cell.setOnClickListener(new View.OnClickListener() {
                public void onClick(View v) { host.showPanel(edit(c, host, person.id, paint)); }
            });
        }
        if (Taste.people(c).size() < Taste.MAX_PEOPLE) {
            p.addRow(c.getString(R.string.pf_add), "", new Runnable() {
                public void run() {
                    Taste.Person added = Taste.add(c, c.getString(R.string.pf_person, Taste.people(c).size() + 1));
                    if (added == null) return;
                    host.rebuildGrid();
                    host.replacePanel(manage(c, host));
                    host.showPanel(edit(c, host, added.id, null));
                }
            });
        }
        p.addRow(c.getString(R.string.set_back), "", new Runnable() {
            public void run() { host.closePanel(); }
        });
        return p.root;
    }

    /** One profile: its name, its face and the way out. changed repaints the row it came from. */
    private static View edit(final Context c, final SettingsPanel.Host host, final String id, final Runnable changed) {
        final Taste.Person person = Taste.person(c, id);
        final Panel p = new Panel(c, c.getString(R.string.pf_edit), null, Panel.SHEET);
        final EditText field = p.addField(DiscoverPanel.name(c, id), c.getString(R.string.pf_name_hint));
        // A new profile is added after the list behind was drawn, so that list is drawn again.
        final Runnable done = new Runnable() {
            public void run() {
                host.rebuildGrid();
                host.closePanel();
                if (changed != null) changed.run(); else host.replacePanel(manage(c, host));
            }
        };
        p.addRow(c.getString(R.string.pf_save), "", new Runnable() {
            public void run() {
                String name = field.getText().toString().trim();
                if (name.length() > 16) name = name.substring(0, 16).trim();
                // Left as it was shown, the first profile keeps following the TV's language.
                if (name.isEmpty() || name.equals(DiscoverPanel.name(c, id))) name = person.name;
                Taste.update(c, id, name, person.face);
                done.run();
            }
        });

        p.addHeader(c.getString(R.string.pf_icon));
        final ImageView[] choices = new ImageView[Taste.FACES.length];
        final Runnable paint = new Runnable() {
            public void run() {
                for (int i = 0; i < choices.length; i++) {
                    android.graphics.drawable.GradientDrawable g = new android.graphics.drawable.GradientDrawable();
                    g.setColor(0);
                    g.setCornerRadius(AppModel.dp(c, Theme.RADIUS));
                    boolean on = Taste.FACES[i].equals(person.face), has = choices[i].isFocused();
                    if (on) g.setStroke(AppModel.dp(c, 2), Theme.ACCENT);
                    choices[i].setBackground(has ? Glow.button(choices[i], on ? Theme.ACCENT : 0) : g);
                    choices[i].setSelected(on);
                }
            }
        };
        LinearLayout line = null;
        for (int i = 0; i < choices.length; i++) {
            if (i % 4 == 0) {
                line = new LinearLayout(c);
                line.setGravity(Gravity.CENTER_HORIZONTAL);
                line.setClipChildren(false);
                p.addCustom(line, 0, 14);
            }
            final String f = Taste.FACES[i];
            ImageView v = new ImageView(c);
            choices[i] = v;
            v.setImageBitmap(Theme.smooth(c, DiscoverPanel.face(f), AppModel.dp(c, 48)));
            v.setScaleType(ImageView.ScaleType.FIT_CENTER);
            int pad = AppModel.dp(c, 8);
            v.setPadding(pad, pad, pad, pad);
            v.setFocusable(true);
            v.setFocusableInTouchMode(true);
            v.setContentDescription(c.getString(R.string.pf_icon_n, i + 1));
            v.setOnFocusChangeListener(new View.OnFocusChangeListener() {
                public void onFocusChange(View x, boolean has) { paint.run(); }
            });
            v.setOnClickListener(new View.OnClickListener() {
                public void onClick(View x) {
                    Taste.update(c, id, person.name, f);
                    paint.run();
                    host.rebuildGrid();
                    if (changed != null) changed.run();
                }
            });
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(AppModel.dp(c, 64), AppModel.dp(c, 64));
            lp.leftMargin = lp.rightMargin = AppModel.dp(c, 6);
            line.addView(v, lp);
        }
        paint.run();

        if (Taste.people(c).size() > 1) {
            final boolean[] armed = { false };
            final Panel.Row del = p.addRow(c.getString(R.string.pf_delete), "", null);
            del.setHelp(c.getString(R.string.pf_delete_help));
            del.cell.setOnClickListener(new View.OnClickListener() {
                public void onClick(View v) {
                    if (!armed[0]) {
                        armed[0] = true;
                        del.setValue(c.getString(R.string.setup_press_again));
                        return;
                    }
                    Taste.remove(c, id);
                    host.rebuildGrid();
                    host.closePanel();
                    host.replacePanel(manage(c, host));
                }
            });
        }
        p.addRow(c.getString(R.string.set_back), "", new Runnable() {
            public void run() {
                if (changed != null) { host.closePanel(); return; }
                done.run();
            }
        });
        return p.root;
    }
}
