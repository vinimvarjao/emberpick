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
import android.view.View;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Set;

/**
 * The Settings pages. Everything here is the launcher's own behaviour - nothing on these
 * pages touches the system, so none of it needs a privileged permission.
 */
public final class SettingsPanel {

    /** Implemented by HomeGrid so a panel can push another panel or apply changes. */
    public interface Host {
        void rebuildGrid();
        /** Scroll the grid to a row (Prefs.ROW_*), so a change to it can be seen. */
        void showRow(String row);
        void showPanel(View v);
        void closePanel();
        /**
         * Swaps the page on top for another without going back to the one below, which keeps
         * where that one had its focus: a close followed by a show lost it, since the one below
         * has not taken its focus back by the time the new page is shown.
         */
        void replacePanel(View v);
        /** Put the focus where a Home press puts it, once no page is open. */
        void focusStart();
    }

    private SettingsPanel() { }

    /** Set just before the hub is redrawn for a new language, to land back on that row. */
    private static boolean focusLanguage;

    /**
     * The hub: a sheet over the home screen with the two pages of home-screen options, then
     * Simple mode and the system pages. Changes show on the grid behind it straight away.
     */
    public static View build(final Context c, final Host host) {
        final Panel p = new Panel(c, c.getString(R.string.set_title),
                "Emberpick " + UpdateChecker.installedVersionName(c), Panel.SHEET);

        p.addRow(c.getString(R.string.lk_title), "", new Runnable() {
            public void run() { host.showPanel(LookPanel.build(c, host)); }
        }).opens().setHelp(c.getString(R.string.lk_help));
        final Panel.Row home = p.addRow(c.getString(R.string.set_home), homeSummary(c), null).opens();
        home.setValueColor(Theme.SUB);
        home.setHelp(c.getString(R.string.set_home_help));
        final Panel.Row look = p.addRow(c.getString(R.string.set_bg), Backgrounds.label(c), null).opens();
        look.setValueColor(Theme.SUB);
        look.setHelp(c.getString(R.string.set_bg_help));
        // Summaries catch up when a sub-page changes something.
        final Runnable summaries = new Runnable() {
            public void run() {
                home.setValue(homeSummary(c));
                look.setValue(Backgrounds.label(c));
            }
        };
        home.cell.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) { host.showPanel(buildHome(c, host, summaries)); }
        });
        look.cell.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) { host.showPanel(buildLook(c, host, summaries)); }
        });

        p.addRow(c.getString(R.string.snd_title), "", new Runnable() {
            public void run() { host.showPanel(buildSound(c, host)); }
        }).opens().setHelp(c.getString(R.string.snd_help));

        final Panel.Row lang = p.addRow(c.getString(R.string.set_lang), Lang.label(c), null).opens();
        lang.setValueColor(Theme.SUB);
        lang.setHelp(c.getString(R.string.set_lang_help));
        lang.cell.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) { host.showPanel(buildLanguage(c, host)); }
        });
        if (focusLanguage) {
            focusLanguage = false;
            // showPanel focuses the first row once the page is up, so this goes one step after.
            p.root.post(new Runnable() {
                public void run() {
                    p.root.post(new Runnable() { public void run() { lang.cell.requestFocus(); } });
                }
            });
        }

        final Panel.Row simple = p.addRow(c.getString(R.string.set_simple), onOff(Prefs.simpleMode(c)), null).asSwitch();
        simple.cell.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                boolean n = !Prefs.simpleMode(c);
                Prefs.setSimpleMode(c, n);
                simple.setValue(onOff(n));
                host.rebuildGrid();
            }
        });
        p.addNote(c.getString(R.string.set_simple_note));

        p.addHeader(c.getString(R.string.set_system));

        boolean ready = SetupPanel.homeWorks(c);
        final Panel.Row setup = p.addRow(c.getString(R.string.set_setup),
                c.getString(ready ? R.string.set_setup_done
                        : Prefs.homeOffByUser(c) ? R.string.set_setup_off : R.string.set_setup_todo),
                null).opens();
        setup.setValueColor(ready ? Theme.OK : Theme.WARN);
        setup.setHelp(c.getString(R.string.set_setup_help));
        setup.cell.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) { host.showPanel(SetupPanel.build(c, host)); }
        });

        // The fix sits right under the warning.
        if (!ready) addTurnOnRow(c, host, p, setup);

        // The guide a new install starts with, for anyone who skipped it or wants its
        // newer steps. It replaces this page, so finishing it lands on the home screen.
        p.addRow(c.getString(R.string.set_rerun), "", new Runnable() {
            public void run() {
                host.closePanel();
                host.showPanel(OnboardingPanel.build(c, host, true));
            }
        }).opens().setHelp(c.getString(R.string.set_rerun_help));

        SetupPanel.addTurnOffRow(c, p, new Runnable() {
            public void run() {
                setup.setValue(c.getString(R.string.set_setup_off));
                setup.setValueColor(Theme.WARN);
            }
        });
        p.addNote(SetupPanel.turnOffHelp(c));

        p.addRow(c.getString(R.string.dc_title), "", new Runnable() {
            public void run() { host.showPanel(DiscoverPanel.build(c, host)); }
        }).opens().setHelp(c.getString(R.string.dc_sub));
        p.addRow(c.getString(R.string.set_health), c.getString(R.string.set_health_value), new Runnable() {
            public void run() { host.showPanel(HealthPanel.build(c, host)); }
        }).opens().setHelp(c.getString(R.string.set_health_help));

        final Panel.Row close = p.addRow(c.getString(R.string.ac_title), closeLabel(c), null).opens();
        close.setValueColor(Theme.SUB);
        close.setHelp(c.getString(R.string.ac_help));
        close.cell.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) { host.showPanel(buildCloseApps(c, host)); }
        });
        // Changed on the page this row opens; repaint it on the way back.
        close.cell.setOnFocusChangeListener(chain(close.cell.getOnFocusChangeListener(),
                new Runnable() {
                    public void run() { close.setValue(closeLabel(c)); }
                }));

        p.addRow(c.getString(R.string.set_debloat),
                c.getResources().getQuantityString(R.plurals.set_debloat_value,
                        Prefs.disabledByUs(c).size(), Prefs.disabledByUs(c).size()), new Runnable() {
            public void run() { host.showPanel(DebloatPanel.build(c, host)); }
        }).opens().setHelp(c.getString(R.string.set_debloat_help));

        p.addRow(c.getString(R.string.home_sec_settings), "", new Runnable() {
            public void run() { host.showPanel(FireTvSettingsPanel.build(c, host)); }
        }).opens().setHelp(c.getString(R.string.set_firetv_help));

        final Panel.Row updates = p.addRow(c.getString(R.string.set_updates),
                "v" + UpdateChecker.installedVersionName(c), null);
        updates.setValueColor(Theme.SUB);
        updates.cell.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) { UpdatePanel.checkNow(c, host, updates); }
        });

        p.addRow(c.getString(R.string.set_close), "", new Runnable() {
            public void run() { host.closePanel(); }
        });
        return p.root;
    }

    // ---------------------------------------------------------------- sound

    /** What Emberpick shows over other apps when the sound changes. */
    private static View buildSound(final Context c, final Host host) {
        final Panel p = new Panel(c, c.getString(R.string.snd_title), null, Panel.SHEET);
        // All three live in the Home button's service (which Fire OS 6 refuses).
        if (!HomeRedirectService.running()) p.addText(c.getString(R.string.snd_need_home));

        final Panel.Row light = p.addRow(c.getString(R.string.snd_light), onOff(Prefs.volumeLight(c)), null).asSwitch();
        light.cell.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                boolean n = !Prefs.volumeLight(c);
                Prefs.setVolumeLight(c, n);
                light.setValue(onOff(n));
            }
        });
        light.setHelp(c.getString(R.string.snd_light_help));

        final Panel.Row notice = p.addRow(c.getString(R.string.snd_notice), onOff(Prefs.bluetoothNotice(c)), null).asSwitch();
        notice.cell.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                boolean n = !Prefs.bluetoothNotice(c);
                Prefs.setBluetoothNotice(c, n);
                notice.setValue(onOff(n));
            }
        });
        notice.setHelp(c.getString(R.string.snd_notice_help));

        final Panel.Row hold = p.addRow(c.getString(R.string.snd_hold), onOff(Prefs.holdMenu(c)), null).asSwitch();
        final Runnable holdHelp = new Runnable() {
            public void run() {
                boolean waiting = Prefs.holdMenu(c) && HomeRedirectService.running()
                        && !HomeRedirectService.keysArrive();
                hold.setHelp((waiting ? c.getString(R.string.snd_restart) + "\n\n" : "")
                        + c.getString(R.string.snd_hold_help));
            }
        };
        hold.cell.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                boolean n = !Prefs.holdMenu(c);
                Prefs.setHoldMenu(c, n);
                hold.setValue(onOff(n));
                HomeRedirectService.holdMenuChanged();
                holdHelp.run();
            }
        });
        holdHelp.run();

        p.addRow("Bluetooth", "", new Runnable() {
            public void run() { host.showPanel(BluetoothPanel.build(c, host)); }
        }).opens();
        p.addRow(c.getString(R.string.set_back), "", new Runnable() {
            public void run() { host.closePanel(); }
        });
        return p.root;
    }

    // ---------------------------------------------------------------- close apps

    private static String closeLabel(Context c) {
        if (!Prefs.closeApps(c)) return c.getString(R.string.v_off);
        return c.getString(AppCloser.linkReady(c) && HomeRedirectService.running()
                ? R.string.v_on : R.string.ac_needs_setup);
    }

    /** Close apps when you leave: the switch, what is missing for it, and the exceptions. */
    private static View buildCloseApps(final Context c, final Host host) {
        final Panel p = new Panel(c, c.getString(R.string.ac_title), null, Panel.SHEET);
        p.addText(c.getString(R.string.ac_help));

        final List<Panel.Row> apps = new ArrayList<Panel.Row>();
        final Panel.Row on = p.addRow(c.getString(R.string.ac_switch), onOff(Prefs.closeApps(c)), null).asSwitch();
        on.setHelp(c.getString(R.string.ac_switch_help));

        // It works through the connection to the TV itself. Switching it on asks for that
        // straight away; this row says how it stands, and asks again.
        AdbBridge.init(c);
        final Panel.Row link = p.addRow(c.getString(R.string.ac_link), "", null);
        final Runnable paint = new Runnable() {
            public void run() {
                boolean n = Prefs.closeApps(c);
                on.setValue(onOff(n));
                for (int i = 0; i < apps.size(); i++) {
                    apps.get(i).cell.setVisibility(n ? View.VISIBLE : View.GONE);
                }
                boolean ready = AppCloser.linkReady(c), debug = AppCloser.debuggingOn(c);
                link.cell.setVisibility(n ? View.VISIBLE : View.GONE);
                int st = AdbBridge.state();
                link.setValue(ready ? c.getString(R.string.setup_ready)
                        : !debug ? c.getString(R.string.ac_link_debug)
                        : AdbBridge.isBusy() ? AdbBridge.describe(c, st)
                        : AdbBridge.keyRefused() ? c.getString(R.string.adb_denied)
                        : c.getString(R.string.ac_needs_setup));
                link.setValueColor(ready ? Theme.OK : Theme.WARN);
                link.setHelp(ready ? c.getString(R.string.ac_setup_help)
                        : debug ? c.getString(R.string.ac_link_help)
                        : c.getString(R.string.onb_dbg_step2) + "\n\n" + c.getString(R.string.onb_dbg_note));
            }
        };
        final Runnable connect = new Runnable() {
            public void run() {
                if (AppCloser.linkReady(c) || AdbBridge.isBusy()) return;
                // A Fire OS setting only the user can switch on.
                if (!AppCloser.debuggingOn(c)) SetupPanel.openDeviceSettings(c);
                else SetupPanel.startTunnel(c);
            }
        };
        link.cell.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) { connect.run(); }
        });
        on.cell.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                boolean n = !Prefs.closeApps(c);
                Prefs.setCloseApps(c, n);
                if (!n) AppCloser.stop();
                paint.run();
                // With debugging off this row stays put, so its text can be read first.
                if (n && AppCloser.debuggingOn(c)) connect.run();
                else if (n && !AppCloser.linkReady(c)) link.cell.requestFocus();
            }
        });
        // Follows the connection, and what was changed in Fire OS's settings meanwhile.
        final AdbBridge.Listener follow = new AdbBridge.Listener() {
            public void onAdbState(int state, String detail) { paint.run(); }
        };
        final android.view.ViewTreeObserver.OnWindowFocusChangeListener back =
                new android.view.ViewTreeObserver.OnWindowFocusChangeListener() {
            public void onWindowFocusChanged(boolean has) { if (has) paint.run(); }
        };
        p.root.addOnAttachStateChangeListener(new View.OnAttachStateChangeListener() {
            public void onViewAttachedToWindow(View v) {
                AdbBridge.addListener(follow);
                v.getViewTreeObserver().addOnWindowFocusChangeListener(back);
            }
            public void onViewDetachedFromWindow(View v) {
                AdbBridge.removeListener(follow);
                v.getViewTreeObserver().removeOnWindowFocusChangeListener(back);
            }
        });

        // What was opened is known from the Home button's service.
        if (!HomeRedirectService.running()) {
            p.addRow(c.getString(R.string.set_home_on), "", new Runnable() {
                public void run() { host.showPanel(SetupPanel.build(c, host)); }
            }).opens().setHelp(c.getString(R.string.ac_home_help));
        }

        List<AppModel.Item> items = AppCloser.candidates(c);
        for (int i = 0; i < items.size(); i++) {
            final String pkg = AppCloser.root(items.get(i).pkg);
            final Panel.Row r = p.addRow(items.get(i).label, onOff(!Prefs.keepOpen(c).contains(pkg)), null).asSwitch();
            r.setHelp(c.getString(R.string.ac_app_help));
            r.cell.setOnClickListener(new View.OnClickListener() {
                public void onClick(View v) {
                    boolean keep = !Prefs.keepOpen(c).contains(pkg);
                    Prefs.setKeepOpen(c, pkg, keep);
                    r.setValue(onOff(!keep));
                }
            });
            apps.add(r);
        }
        paint.run();

        p.addRow(c.getString(R.string.set_back), "", new Runnable() {
            public void run() { host.closePanel(); }
        });
        return p.root;
    }

    // ---------------------------------------------------------------- amazon launcher off

    /**
     * The actions Amazon's launcher registers that nothing else on the TV answers, found by
     * resolving them with the launcher switched off (TCL 40V5D, Fire OS 14). A list to keep
     * up to date, not a promise about every TV.
     */
    static View buildLauncherOff(final Context c, final Host host) {
        final Panel p = new Panel(c, c.getString(R.string.lo_title), null, Panel.SHEET);

        p.addHeader(c.getString(R.string.lo_only));
        p.addRow(c.getString(R.string.lo_inputs), c.getString(R.string.lo_inputs_v), null)
                .setHelp(c.getString(R.string.lo_inputs_help));
        p.addRow(c.getString(R.string.lo_recents), c.getString(R.string.lo_use_home), null)
                .setHelp(c.getString(R.string.lo_recents_help));
        p.addRow(c.getString(R.string.lo_allapps), c.getString(R.string.lo_use_home), null)
                .setHelp(c.getString(R.string.lo_allapps_help));
        p.addRow(c.getString(R.string.lo_games), c.getString(R.string.lo_nothing), null)
                .setHelp(c.getString(R.string.lo_games_help));
        p.addRow(c.getString(R.string.lo_network), c.getString(R.string.lo_network_v), null)
                .setHelp(c.getString(R.string.lo_network_help));
        p.addRow(c.getString(R.string.lo_lang), c.getString(R.string.lo_lang_v), null)
                .setHelp(c.getString(R.string.lo_lang_help));
        p.addRow(c.getString(R.string.lo_remote), c.getString(R.string.lo_remote_v), null)
                .setHelp(c.getString(R.string.lo_remote_help));

        p.addHeader(c.getString(R.string.lo_still));
        p.addNote(c.getString(R.string.lo_still_note));
        p.addNote(c.getString(R.string.lo_back_on));

        p.addRow(c.getString(R.string.set_back), "", new Runnable() {
            public void run() { host.closePanel(); }
        });
        return p.root;
    }

    // ---------------------------------------------------------------- home screen

    private static View buildHome(final Context c, final Host host, final Runnable changed) {
        final Panel p = new Panel(c, c.getString(R.string.set_home), null, Panel.SHEET);

        final Panel.Row[] orderRow = new Panel.Row[1];

        final Panel.Row hidden = p.addRow(c.getString(R.string.set_hidden),
                String.valueOf(Prefs.hiddenCount(c)), null).opens();
        hidden.cell.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) { host.showPanel(buildHiddenList(c, host)); }
        });
        // The count changes on the page this row opens; repaint it on the way back.
        hidden.cell.setOnFocusChangeListener(chain(hidden.cell.getOnFocusChangeListener(),
                new Runnable() {
                    public void run() { hidden.setValue(String.valueOf(Prefs.hiddenCount(c))); }
                }));

        final Panel.Row pinnedRow = p.addRow(c.getString(R.string.set_pinned),
                String.valueOf(Prefs.pinnedCount(c)), null).opens();
        pinnedRow.cell.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) { host.showPanel(buildPinnedList(c, host)); }
        });
        pinnedRow.cell.setOnFocusChangeListener(chain(pinnedRow.cell.getOnFocusChangeListener(),
                new Runnable() {
                    public void run() { pinnedRow.setValue(String.valueOf(Prefs.pinnedCount(c))); }
                }));

        p.addNote(c.getString(R.string.set_hidden_note));

        final Panel.Row sort = p.addRow(c.getString(R.string.set_sort), sortLabel(c), null);
        sort.cell.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                Prefs.setSort(c, Prefs.sort(c) == Prefs.SORT_LAST_USED
                        ? Prefs.SORT_ALPHA : Prefs.SORT_LAST_USED);
                sort.setValue(sortLabel(c));
                AppModel.resort(c);
                host.rebuildGrid();
            }
        });

        final Panel.Row cols = p.addRow(c.getString(R.string.set_cols), String.valueOf(Prefs.columns(c)), null);
        cols.cell.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                int n = Prefs.columns(c) + 1;
                if (n > 8) n = 4;
                Prefs.setColumns(c, n);
                cols.setValue(String.valueOf(n));
                AppModel.invalidateMetrics();
                AppModel.reload(c);
                host.rebuildGrid();
                changed.run();
            }
        });

        final Panel.Row clock = p.addRow(c.getString(R.string.set_clock), clockLabel(c), null);
        clock.cell.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                int n = Prefs.clockMode(c) + 1;
                if (n > Prefs.CLOCK_OFF) n = Prefs.CLOCK_24H;
                Prefs.setClockMode(c, n);
                clock.setValue(clockLabel(c));
                host.rebuildGrid();
            }
        });

        final Panel.Row date = p.addRow(c.getString(R.string.opt_date), dateLabel(c), null);
        date.cell.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                int n = Prefs.dateFormat(c) + 1;
                if (n > Prefs.DATE_SHORT) n = Prefs.DATE_OFF;
                Prefs.setDateFormat(c, n);
                date.setValue(dateLabel(c));
                host.rebuildGrid();
            }
        });
        date.setHelp(c.getString(R.string.opt_date_help));

        final Panel.Row wide = p.addRow(c.getString(R.string.opt_wide), onOff(Prefs.nonTvWide(c)), null).asSwitch();
        wide.cell.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                boolean n = !Prefs.nonTvWide(c);
                Prefs.setNonTvWide(c, n);
                wide.setValue(onOff(n));
                AppModel.reload(c);
                host.rebuildGrid();
            }
        });
        wide.setHelp(c.getString(R.string.opt_wide_help));
        // One row means wide tiles for the other apps, so that switch steps aside; so does
        // the switch for their row (further down), which the one row replaces.
        final Panel.Row[] secNonRow = new Panel.Row[1];
        final Panel.Row oneRow = p.addRow(c.getString(R.string.set_apps_one), onOff(Prefs.appsOneRow(c)), null).asSwitch();
        oneRow.cell.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                boolean n = !Prefs.appsOneRow(c);
                Prefs.setAppsOneRow(c, n);
                oneRow.setValue(onOff(n));
                wide.cell.setVisibility(n ? View.GONE : View.VISIBLE);
                if (secNonRow[0] != null) secNonRow[0].cell.setVisibility(n ? View.GONE : View.VISIBLE);
                AppModel.reload(c);
                host.rebuildGrid();
            }
        });
        oneRow.setHelp(c.getString(R.string.set_apps_one_help));
        wide.cell.setVisibility(Prefs.appsOneRow(c) ? View.GONE : View.VISIBLE);

        final Panel.Row fire = p.addRow(c.getString(R.string.opt_fire), onOff(Prefs.fireOsIcons(c)), null).asSwitch();
        fire.cell.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                boolean n = !Prefs.fireOsIcons(c);
                Prefs.setFireOsIcons(c, n);
                fire.setValue(onOff(n));
                AppModel.reload(c);
                host.rebuildGrid();
            }
        });
        fire.setHelp(c.getString(R.string.opt_fire_help));

        p.addHeader(c.getString(R.string.set_rows));

        final Panel.Row order = p.addRow(c.getString(R.string.set_row_order), orderSummary(c), null).opens();
        order.cell.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) { host.showPanel(buildRowOrder(c, host)); }
        });
        order.setHelp(c.getString(R.string.set_row_order_help));
        orderRow[0] = order;
        // The order changes on the page this row opens; repaint it on the way back.
        order.cell.setOnFocusChangeListener(chain(order.cell.getOnFocusChangeListener(),
                new Runnable() {
                    public void run() { order.setValue(orderSummary(c)); }
                }));

        // Only offered on a TV that has the Live TV tile.
        if (AppModel.hasLiveTv()) {
            final Panel.Row tvFirst = p.addRow(c.getString(R.string.set_tvfirst), onOff(Prefs.liveTvFirst(c)), null).asSwitch();
            tvFirst.cell.setOnClickListener(new View.OnClickListener() {
                public void onClick(View v) {
                    boolean n = !Prefs.liveTvFirst(c);
                    Prefs.setLiveTvFirst(c, n);
                    tvFirst.setValue(onOff(n));
                    host.rebuildGrid();
                }
            });
            tvFirst.setHelp(c.getString(R.string.set_tvfirst_help));
        }

        final Panel.Row secIn = p.addRow(c.getString(R.string.set_show_section,
                c.getString(R.string.home_sec_inputs)), onOff(Prefs.showInputs(c)), null).asSwitch();
        secIn.cell.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                boolean n = !Prefs.showInputs(c);
                Prefs.setShowInputs(c, n);
                secIn.setValue(onOff(n));
                host.rebuildGrid();
            }
        });

        final Panel.Row secNon = p.addRow(c.getString(R.string.set_show_section,
                c.getString(R.string.home_sec_nontv)), onOff(Prefs.showNonTv(c)), null).asSwitch();
        secNon.cell.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                boolean n = !Prefs.showNonTv(c);
                Prefs.setShowNonTv(c, n);
                secNon.setValue(onOff(n));
                host.rebuildGrid();
            }
        });
        secNon.cell.setVisibility(Prefs.appsOneRow(c) ? View.GONE : View.VISIBLE);
        secNonRow[0] = secNon;

        p.addSectionHelp(c.getString(R.string.set_sections_help, c.getString(R.string.home_sec_inputs)));

        p.addHeader(c.getString(R.string.set_apps));
        p.addRow(c.getString(R.string.set_reload), "", new Runnable() {
            public void run() {
                AppModel.reload(c);
                host.rebuildGrid();
            }
        }).setHelp(c.getString(R.string.set_reload_help));

        p.addRow(c.getString(R.string.set_back), "", new Runnable() {
            public void run() { host.closePanel(); }
        });
        return p.root;
    }

    // ---------------------------------------------------------------- row order

    /**
     * The home screen's rows, top to bottom. OK picks a row up, Up and Down move it, and OK
     * or Back puts it down. The grid behind the sheet follows each move.
     */
    private static View buildRowOrder(final Context c, final Host host) {
        final Panel p = new Panel(c, c.getString(R.string.set_row_order), null, Panel.SHEET);
        final List<String> order = Prefs.rowOrder(c);
        final Panel.Row[] slots = new Panel.Row[order.size()];
        final int[] lifted = { -1 };

        // Shows the order on the rows, and which of them is picked up.
        final Runnable paint = new Runnable() {
            public void run() {
                for (int i = 0; i < slots.length; i++) {
                    String row = order.get(i);
                    boolean up = i == lifted[0];
                    slots[i].setLabel(rowName(c, row));
                    String off = rowOff(c, row);
                    slots[i].setValue(up ? c.getString(R.string.ro_moving) : off);
                    slots[i].setValueColor(up ? Theme.ACCENT : off.length() > 0 ? MUTED : OK);
                    slots[i].setLifted(up);
                    slots[i].setHelp(up ? c.getString(R.string.ro_help_up)
                            : c.getString(R.string.ro_help) + (off.length() > 0 ? " " + c.getString(R.string.ro_help_off) : ""));
                }
            }
        };
        final Runnable drop = new Runnable() {
            public void run() {
                lifted[0] = -1;
                paint.run();
            }
        };

        p.addHeader(c.getString(R.string.ro_top));
        for (int i = 0; i < slots.length; i++) {
            final int at = i;
            slots[i] = p.addRow(rowName(c, order.get(i)), "", null);
            slots[i].cell.setOnClickListener(new View.OnClickListener() {
                public void onClick(View v) {
                    lifted[0] = lifted[0] == at ? -1 : at;
                    paint.run();
                }
            });
            slots[i].cell.setOnKeyListener(new View.OnKeyListener() {
                public boolean onKey(View v, int code, android.view.KeyEvent e) {
                    if (lifted[0] != at) return false;
                    boolean up = code == android.view.KeyEvent.KEYCODE_DPAD_UP;
                    boolean down = code == android.view.KeyEvent.KEYCODE_DPAD_DOWN;
                    if (!up && !down) {
                        // Left and Right would leave the row with it still picked up.
                        return code == android.view.KeyEvent.KEYCODE_DPAD_LEFT
                                || code == android.view.KeyEvent.KEYCODE_DPAD_RIGHT;
                    }
                    int to = at + (up ? -1 : 1);
                    if (e.getAction() != android.view.KeyEvent.ACTION_DOWN
                            || to < 0 || to >= slots.length) {
                        return true;
                    }
                    Collections.swap(order, at, to);
                    Prefs.setRowOrder(c, order);
                    lifted[0] = to;
                    paint.run();
                    slots[to].cell.requestFocus();
                    host.rebuildGrid();
                    host.showRow(order.get(to));
                    return true;
                }
            });
        }
        paint.run();

        p.addRow(c.getString(R.string.ro_reset), "", new Runnable() {
            public void run() {
                order.clear();
                order.addAll(Prefs.usualRowOrder(c));
                Prefs.setRowOrder(c, order);
                drop.run();
                host.rebuildGrid();
                host.showRow(order.get(0));
            }
        }).setHelp(c.getString(R.string.ro_reset_help_dock));
        p.addRow(c.getString(R.string.set_back), "", new Runnable() {
            public void run() { host.closePanel(); }
        });

        // Back puts a picked-up row down first; the next Back closes the page.
        p.root.setTag(new HomeGrid.BackHandler() {
            public boolean onBack() {
                if (lifted[0] < 0) return false;
                drop.run();
                return true;
            }
        });
        return p.root;
    }

    private static final int OK = Theme.OK, MUTED = Theme.MUTE;

    /** A row's name, as its header reads on the home screen. */
    private static String rowName(Context c, String row) {
        if (row.equals(Prefs.ROW_SHORTCUTS)) return c.getString(R.string.home_sec_settings);
        if (row.equals(Prefs.ROW_INPUTS)) return c.getString(R.string.home_sec_inputs);
        if (row.equals(Prefs.ROW_NONTV)) return c.getString(R.string.home_sec_nontv);
        // With Apps in one row, the TV apps' row holds every app and is headed Apps.
        return c.getString(Prefs.appsOneRow(c) ? R.string.home_sec_apps : R.string.home_sec_tv);
    }

    /** Why a row is not on the home screen, or "" when it is. */
    private static String rowOff(Context c, String row) {
        if (row.equals(Prefs.ROW_SHORTCUTS)) {
            int place = Prefs.shortcutsPlace(c);
            return place == Prefs.SHORTCUTS_BAR ? c.getString(R.string.ro_in_bar)
                    : place == Prefs.SHORTCUTS_OFF ? c.getString(R.string.ftv_place_off) : "";
        }
        if (row.equals(Prefs.ROW_INPUTS)) return Prefs.showInputs(c) ? "" : c.getString(R.string.ro_hidden);
        if (row.equals(Prefs.ROW_NONTV)) {
            if (Prefs.appsOneRow(c)) return c.getString(R.string.ro_in_apps);
            return Prefs.showNonTv(c) ? "" : c.getString(R.string.ro_hidden);
        }
        return "";
    }

    /** "TV Applications first": the top row of those shown. */
    private static String orderSummary(Context c) {
        List<String> order = Prefs.rowOrder(c);
        for (int i = 0; i < order.size(); i++) {
            if (rowOff(c, order.get(i)).length() == 0) return c.getString(R.string.ro_first, shortName(c, order.get(i)));
        }
        return "";
    }

    private static String shortName(Context c, String row) {
        if (row.equals(Prefs.ROW_SHORTCUTS)) return c.getString(R.string.ro_s_shortcuts);
        if (row.equals(Prefs.ROW_INPUTS)) return c.getString(R.string.ro_s_inputs);
        if (row.equals(Prefs.ROW_NONTV)) return c.getString(R.string.ro_s_nontv);
        return c.getString(Prefs.appsOneRow(c) ? R.string.home_sec_apps : R.string.ro_s_tv);
    }

    private static String homeSummary(Context c) {
        return c.getString(R.string.set_columns_n, Prefs.columns(c));
    }

    /** Runs extra work after a row's own focus handling, when it gains focus. */
    private static View.OnFocusChangeListener chain(final View.OnFocusChangeListener first,
                                                    final Runnable onGain) {
        return new View.OnFocusChangeListener() {
            public void onFocusChange(View v, boolean has) {
                if (first != null) first.onFocusChange(v, has);
                if (has) onGain.run();
            }
        };
    }

    // ---------------------------------------------------------------- background

    static View buildLook(final Context c, final Host host, final Runnable changed) {
        final Panel p = new Panel(c, c.getString(R.string.set_bg), null, Panel.SHEET);

        // One row per look, the one in use marked. Selecting one applies it at once, and the
        // home screen beside the page shows it.
        p.addSectionHelp(c.getString(R.string.bg_list_help));
        final List<Panel.Row> rows = new ArrayList<Panel.Row>();
        final List<String> ids = new ArrayList<String>();
        final Runnable mark = new Runnable() {
            public void run() {
                String now = Backgrounds.currentId(c);
                boolean noFile = Backgrounds.photoFile(c) == null;
                for (int i = 0; i < rows.size(); i++) {
                    boolean on = ids.get(i).equals(now);
                    String v = "";
                    if (noFile && ids.get(i).equals(Backgrounds.PHOTO_ID)) {
                        v = c.getString(on ? R.string.bg_in_use_no_file : R.string.bg_no_file);
                    }
                    // Bing's row speaks for Bing's own cache, and only while it is the choice.
                    if (on && ids.get(i).equals(Backgrounds.BING_ID)) {
                        if (BingWallpaper.busy()) v = c.getString(R.string.bg_bing_loading);
                        else if (BingWallpaper.file(c) == null || BingWallpaper.stale(c)) {
                            v = c.getString(R.string.bg_bing_failed);
                        }
                    }
                    rows.get(i).setValue(v);
                    rows.get(i).setCurrent(on);
                }
            }
        };
        for (int i = 0; i <= Backgrounds.PRESETS.length; i++) {
            boolean photo = i == Backgrounds.PRESETS.length;
            final Backgrounds.Preset look = photo ? Backgrounds.PHOTO_LOOK : Backgrounds.PRESETS[i];
            final Panel.Row r = p.addRow(Backgrounds.name(c, look), "", null);
            // The decoded picture may be a landscape; the Photo row shows only the photo.
            android.graphics.Bitmap shot = photo && Backgrounds.photoChosen(c) ? Backgrounds.lastPhoto() : null;
            r.setSwatch(shot != null
                    ? new android.graphics.drawable.BitmapDrawable(c.getResources(), shot)
                    : swatch(c, look));
            r.cell.setOnClickListener(new View.OnClickListener() {
                public void onClick(View v) {
                    Backgrounds.choose(c, look.id);
                    mark.run();
                    host.rebuildGrid();
                    changed.run();
                }
            });
            rows.add(r);
            ids.add(look.id);
        }
        rows.get(ids.indexOf("black")).setHelp(c.getString(R.string.bg_black_help));
        rows.get(rows.size() - 1).setHelp(c.getString(R.string.bg_photo_help) + "\n\n"
                + "adb push background.jpg /sdcard/Download/\n"
                + "adb shell \"content write --uri content://" + BackgroundProvider.AUTHORITY
                + "/photo < /sdcard/Download/background.jpg\"");
        mark.run();

        p.addHeader(c.getString(R.string.bg_photo));
        final Panel.Row dim = p.addRow(c.getString(R.string.set_bg_dim), Backgrounds.dimLabel(c), null);
        dim.cell.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                Prefs.setPhotoDim(c, (Prefs.photoDim(c) + 1) % Backgrounds.DIM_NAMES.length);
                dim.setValue(Backgrounds.dimLabel(c));
                host.rebuildGrid();
            }
        });
        dim.setHelp(c.getString(R.string.set_bg_dim_help));

        p.addRow(c.getString(R.string.set_photo_pick), "", new Runnable() {
            public void run() { host.showPanel(PhotoPanel.build(c, host)); }
        }).opens().setHelp(c.getString(R.string.set_photo_pick_help));

        // Landscapes shipped in the app: a look of its own each, no computer needed, and the
        // photo sent before stays where it is.
        String[] scenes = Backgrounds.landscapes(c);
        if (scenes.length > 0) p.addHeader(c.getString(R.string.bg_landscapes));
        for (int i = 0; i < scenes.length; i++) {
            final String file = scenes[i];
            final Panel.Row r = p.addRow(Backgrounds.landscapeName(c, file), "", null);
            android.graphics.Bitmap thumb = Backgrounds.landscapeThumb(c, file);
            if (thumb != null) r.setSwatch(new android.graphics.drawable.BitmapDrawable(c.getResources(), thumb));
            r.setHelp(c.getString(R.string.bg_landscapes_help));
            r.cell.setOnClickListener(new View.OnClickListener() {
                public void onClick(View v) {
                    Backgrounds.choose(c, Backgrounds.landscapeId(file));
                    mark.run();
                    host.rebuildGrid();
                    changed.run();
                }
            });
            rows.add(r);
            ids.add(Backgrounds.landscapeId(file));
        }

        p.addHeader(c.getString(R.string.bg_daily));
        final Panel.Row bing = p.addRow(c.getString(R.string.bg_bing), "", null);
        bing.setHelp(c.getString(R.string.bg_bing_help));
        bing.cell.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                Backgrounds.choose(c, Backgrounds.BING_ID);
                // Selecting the row is asking for the image now, so a failed attempt within
                // the last hour does not hold this one off. The grid asks again as it
                // rebuilds, and repaints itself when the image lands.
                BingWallpaper.refresh(c, true, new Runnable() {
                    public void run() {
                        mark.run();
                        changed.run();
                    }
                });
                mark.run();
                host.rebuildGrid();
                changed.run();
            }
        });
        rows.add(bing);
        ids.add(Backgrounds.BING_ID);
        mark.run();

        final Panel.Row market = p.addRow(c.getString(R.string.bg_bing_market), BingWallpaper.marketLabel(c), null).opens();
        market.setValueColor(Theme.SUB);
        market.setHelp(c.getString(R.string.bg_bing_market_help));
        market.cell.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                host.showPanel(buildBingMarket(c, host, market, mark, changed));
            }
        });

        p.addRow(c.getString(R.string.set_back), "", new Runnable() {
            public void run() { host.closePanel(); }
        });

        // Start on the look in use. showPanel focuses the first row once the page is up,
        // so this goes one step after that.
        final View start = rows.get(Math.max(0, ids.indexOf(Backgrounds.currentId(c)))).cell;
        p.root.post(new Runnable() {
            public void run() {
                p.root.post(new Runnable() { public void run() { start.requestFocus(); } });
            }
        });
        return p.root;
    }

    /** A preset's colours as a small rounded sample, edged so dark ones show on the page. */
    private static android.graphics.drawable.Drawable swatch(Context c, Backgrounds.Preset look) {
        android.graphics.drawable.GradientDrawable d = Backgrounds.drawable(look);
        d.setCornerRadius(AppModel.dp(c, 5));
        d.setStroke(AppModel.dp(c, 1), 0x59FFFFFF);
        return d;
    }

    // ---------------------------------------------------------------- language

    /**
     * The languages Emberpick has, each named in itself, the TV's own first. Selecting one
     * applies it at once and returns to Settings, drawn in that language; the one in use is
     * marked.
     */
    private static View buildLanguage(final Context c, final Host host) {
        final Panel p = new Panel(c, c.getString(R.string.set_lang),
                c.getString(R.string.set_lang_help), Panel.SHEET);
        final String now = Prefs.language(c);
        View start = null;
        for (int i = 0; i < Lang.CODES.length; i++) {
            final String code = Lang.CODES[i];
            final boolean on = code.equals(now);
            final Panel.Row r = p.addRow(Lang.label(c, code), "", null).setCurrent(on);
            if (on) start = r.cell;
            r.cell.setOnClickListener(new View.OnClickListener() {
                public void onClick(View v) {
                    host.closePanel();
                    if (code.equals(Prefs.language(c))) return;
                    Prefs.setLanguage(c, code);
                    HomeRedirectService.languageChanged(c);
                    // Settings was drawn in the old language; draw it again in the new one,
                    // back on the Language row.
                    host.closePanel();
                    focusLanguage = true;
                    host.showPanel(build(c, host));
                }
            });
        }
        p.addRow(c.getString(R.string.set_back), "", new Runnable() {
            public void run() { host.closePanel(); }
        });

        // Start on the language in use, one step after showPanel focuses the first row.
        final View first = start;
        if (first != null) {
            p.root.post(new Runnable() {
                public void run() {
                    p.root.post(new Runnable() { public void run() { first.requestFocus(); } });
                }
            });
        }
        return p.root;
    }

    // ---------------------------------------------------------------- bing region

    /**
     * The regions Bing offers a daily image for, the TV's own first. Selecting one applies it
     * at once and returns to the background page; the one in use is marked.
     */
    private static View buildBingMarket(final Context c, final Host host,
                                        final Panel.Row summary, final Runnable mark,
                                        final Runnable changed) {
        final Panel p = new Panel(c, c.getString(R.string.bg_bing_market),
                c.getString(R.string.bg_bing_market_help), Panel.SHEET);

        final List<Panel.Row> rows = new ArrayList<Panel.Row>();
        final List<String> codes = new ArrayList<String>();
        final Runnable inUse = new Runnable() {
            public void run() {
                String now = BingWallpaper.chosenMarket(c);
                for (int i = 0; i < rows.size(); i++) {
                    boolean on = codes.get(i).equals(now);
                    rows.get(i).setCurrent(on);
                }
            }
        };

        String[] markets = BingWallpaper.markets();
        for (int i = 0; i < markets.length; i++) {
            final String code = markets[i];
            final Panel.Row r = p.addRow(BingWallpaper.marketLabel(c, code), "", null);
            r.cell.setOnClickListener(new View.OnClickListener() {
                public void onClick(View v) {
                    if (!code.equals(BingWallpaper.chosenMarket(c))) {
                        Prefs.setBingMarket(c, code);
                        summary.setValue(BingWallpaper.marketLabel(c));
                        // Nothing on screen changes, and nothing is sent, unless Bing is
                        // the look in use. Then it goes as on the Bing row: ask now, and
                        // the grid repaints itself when the image lands.
                        if (Backgrounds.BING_ID.equals(Backgrounds.currentId(c))) {
                            BingWallpaper.refresh(c, true, new Runnable() {
                                public void run() {
                                    mark.run();
                                    changed.run();
                                }
                            });
                            mark.run();
                            host.rebuildGrid();
                            changed.run();
                        }
                    }
                    host.closePanel();
                }
            });
            rows.add(r);
            codes.add(code);
        }
        inUse.run();

        p.addRow(c.getString(R.string.set_back), "", new Runnable() {
            public void run() { host.closePanel(); }
        });

        // Start on the region in use, one step after showPanel focuses the first row.
        final View start = rows.get(Math.max(0, codes.indexOf(BingWallpaper.chosenMarket(c)))).cell;
        p.root.post(new Runnable() {
            public void run() {
                p.root.post(new Runnable() { public void run() { start.requestFocus(); } });
            }
        });
        return p.root;
    }

    /**
     * One press to get the Home button back. Where this TV cannot do it alone yet, the press
     * opens the setup page, which says what is missing.
     */
    private static void addTurnOnRow(final Context c, final Host host, Panel p, final Panel.Row setup) {
        AdbBridge.init(c);
        final Panel.Row row = p.addRow(c.getString(R.string.set_home_on), "", null);
        final Runnable done = new Runnable() {
            public void run() {
                setup.setValue(c.getString(R.string.set_setup_done));
                setup.setValueColor(Theme.OK);
                row.setValue(c.getString(R.string.v_on));
                row.cell.setEnabled(false);
            }
        };
        row.cell.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                if (HomeWatchService.available(c)) {
                    HomeWatchService.turnOn(c);
                    done.run();
                    return;
                }
                if (!AdbBridge.canRun(c)) {
                    host.showPanel(SetupPanel.build(c, host));
                    return;
                }
                row.setValue(c.getString(R.string.setup_log_working));
                String current = null;
                try {
                    current = android.provider.Settings.Secure.getString(c.getContentResolver(),
                            android.provider.Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES);
                } catch (Throwable ignored) { }
                AdbBridge.run(AdbBridge.selfSetupCommands(c, current), new AdbBridge.Callback() {
                    public void onDone(boolean ok, String out) {
                        HomeRedirectService.startHomeKeyWatch();
                        if (ok && SetupPanel.homeWorks(c)) done.run();
                        else host.showPanel(SetupPanel.build(c, host));
                    }
                });
            }
        });
    }

    // ---------------------------------------------------------------- hidden list

    static View buildHiddenList(final Context c, final Host host) {
        final Panel p = new Panel(c, c.getString(R.string.set_hidden),
                c.getString(R.string.set_hidden_sub), Panel.SHEET);

        Set<String> keys = Prefs.hidden(c);
        if (keys.isEmpty()) {
            p.addNote(c.getString(R.string.set_hidden_none));
        } else {
            // Resolve keys to human labels through the full model, not the visible list.
            List<AppModel.Item> all = AppModel.allItems();
            List<String> rows = new ArrayList<String>();
            final List<String> rowKeys = new ArrayList<String>();
            for (String k : keys) {
                String label = k;
                for (int i = 0; i < all.size(); i++) {
                    if (k.equals(all.get(i).key())) { label = all.get(i).label; break; }
                }
                // Live TV leaves the model when its app is switched off; still name it.
                if (label.equals(AppModel.LIVETV_KEY)) label = c.getString(R.string.home_livetv);
                // Not installed now: its package is the only name there is.
                if (label.startsWith("app:")) label = label.substring(4);
                rows.add(label);
                rowKeys.add(k);
            }
            // Stable, readable order.
            for (int i = 0; i < rows.size(); i++) {
                for (int j = i + 1; j < rows.size(); j++) {
                    if (rows.get(j).compareToIgnoreCase(rows.get(i)) < 0) {
                        Collections.swap(rows, i, j);
                        Collections.swap(rowKeys, i, j);
                    }
                }
            }
            for (int i = 0; i < rows.size(); i++) {
                final String key = rowKeys.get(i);
                final Panel.Row r = p.addRow(rows.get(i), c.getString(R.string.set_hidden_value), null);
                r.cell.setOnClickListener(new View.OnClickListener() {
                    public void onClick(View v) {
                        Prefs.setHidden(c, key, false);
                        r.setValue(c.getString(R.string.set_shown_value));
                        r.cell.setEnabled(false);
                        host.rebuildGrid();
                    }
                });
            }
            p.addRow(c.getString(R.string.set_show_all), "", new Runnable() {
                public void run() {
                    Prefs.clearHidden(c);
                    host.rebuildGrid();
                    host.closePanel();
                }
            });
        }
        p.addRow(c.getString(R.string.set_back), "", new Runnable() {
            public void run() { host.closePanel(); }
        });
        return p.root;
    }

    // ---------------------------------------------------------------- pinned list

    /** The pinned tiles in their order, each unpinned with a press; the grid follows. */
    private static View buildPinnedList(final Context c, final Host host) {
        final Panel p = new Panel(c, c.getString(R.string.set_pinned),
                c.getString(R.string.set_pinned_sub), Panel.SHEET);

        List<String> keys = Prefs.pinned(c);
        if (keys.isEmpty()) {
            p.addNote(c.getString(R.string.set_pinned_none));
        } else {
            List<AppModel.Item> all = AppModel.allItems();
            for (int i = 0; i < keys.size(); i++) {
                final String key = keys.get(i);
                String label = key;
                for (int j = 0; j < all.size(); j++) {
                    if (key.equals(all.get(j).key())) { label = all.get(j).label; break; }
                }
                if (label.equals(AppModel.LIVETV_KEY)) label = c.getString(R.string.home_livetv);
                final Panel.Row r = p.addRow(label, c.getString(R.string.set_pinned_value), null);
                r.cell.setOnClickListener(new View.OnClickListener() {
                    public void onClick(View v) {
                        Prefs.unpin(c, key);
                        r.setValue(c.getString(R.string.set_unpinned_value));
                        r.cell.setEnabled(false);
                        AppModel.resort(c);
                        host.rebuildGrid();
                    }
                });
            }
            p.addRow(c.getString(R.string.set_unpin_all), "", new Runnable() {
                public void run() {
                    Prefs.clearPinned(c);
                    AppModel.resort(c);
                    host.rebuildGrid();
                    host.closePanel();
                }
            });
        }
        p.addRow(c.getString(R.string.set_back), "", new Runnable() {
            public void run() { host.closePanel(); }
        });
        return p.root;
    }

    // ---------------------------------------------------------------- labels

    /** Read by Panel's switches, which draw a toggle instead of showing this text. */
    private static String onOff(boolean b) { return b ? "On" : "Off"; }

    private static String sortLabel(Context c) {
        return c.getString(Prefs.sort(c) == Prefs.SORT_ALPHA ? R.string.set_sort_az : R.string.set_sort_last);
    }

    private static String clockLabel(Context c) {
        switch (Prefs.clockMode(c)) {
            case Prefs.CLOCK_12H: return c.getString(R.string.set_clock_12);
            case Prefs.CLOCK_OFF: return c.getString(R.string.set_off);
            default: return c.getString(R.string.set_clock_24);
        }
    }

    private static String dateLabel(Context c) {
        switch (Prefs.dateFormat(c)) {
            case Prefs.DATE_LONG: return c.getString(R.string.opt_date_long);
            case Prefs.DATE_SHORT: return c.getString(R.string.opt_date_short);
            default: return c.getString(R.string.set_off);
        }
    }
}
