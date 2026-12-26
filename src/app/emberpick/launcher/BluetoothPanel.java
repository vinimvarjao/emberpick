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

import android.bluetooth.BluetoothAdapter;
import android.bluetooth.BluetoothDevice;
import android.content.Context;
import android.view.View;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Paired Bluetooth devices, with one press to connect or disconnect a speaker or headphones
 * (BluetoothAudio does the work). Pairing stays on Amazon's own screen.
 */
final class BluetoothPanel implements BluetoothAudio.Listener {

    private final Context c;
    private final BluetoothAdapter adapter = BluetoothAdapter.getDefaultAdapter();
    private final Map<BluetoothDevice, Panel.Row> rows = new LinkedHashMap<BluetoothDevice, Panel.Row>();
    private final BluetoothAudio audio;

    private BluetoothPanel(Context c) {
        this.c = c;
        audio = new BluetoothAudio(c, this);
    }

    static View build(final Context c, final SettingsPanel.Host host) {
        return new BluetoothPanel(c).page(host);
    }

    private View page(final SettingsPanel.Host host) {
        final Panel p = new Panel(c, "Bluetooth", null, Panel.SHEET);

        if (adapter != null && !adapter.isEnabled()) {
            p.addRow(c.getString(R.string.bt_turn_on), "", new Runnable() {
                public void run() {
                    adapter.enable();
                    host.closePanel();
                }
            });
        } else if (adapter != null) {
            if (!audio.devices.isEmpty()) {
                p.addHeader(c.getString(R.string.bt_audio));
                for (final BluetoothDevice d : audio.devices) {
                    Panel.Row row = p.addRow(BluetoothAudio.name(d), "", new Runnable() {
                        public void run() { press(d); }
                    });
                    row.setHelp(c.getString(R.string.bt_audio_help));
                    rows.put(d, row);
                }
            }
            // Said, not selectable: there is nothing to press on a remote or a keyboard.
            StringBuilder list = new StringBuilder();
            for (BluetoothDevice d : adapter.getBondedDevices()) {
                if (BluetoothAudio.isAudio(d)) continue;
                list.append(list.length() == 0 ? "" : "\n").append(BluetoothAudio.name(d));
            }
            if (list.length() > 0) {
                p.addHeader(c.getString(R.string.bt_other));
                p.addText(list + "\n" + c.getString(R.string.bt_other_help));
            }
        }

        p.addRow(c.getString(R.string.bt_pair), "", new Runnable() {
            public void run() {
                SetupPanel.start(c, FireTvSettingsPanel.intentFor(FireTvSettingsPanel.CONTROLLERS));
            }
        }).opens().setHelp(c.getString(R.string.bt_pair_help));
        p.addRow(c.getString(R.string.set_back), "", new Runnable() {
            public void run() { host.closePanel(); }
        });

        p.root.addOnAttachStateChangeListener(new View.OnAttachStateChangeListener() {
            public void onViewAttachedToWindow(View v) { audio.start(); }
            public void onViewDetachedFromWindow(View v) { audio.stop(); }
        });
        return p.root;
    }

    private void press(BluetoothDevice d) {
        if (!audio.ready() || audio.busy()) return;
        if (!audio.connected(d)) audio.connect(d);
        else if (!audio.disconnect(d)) failed(d);
    }

    @Override public void changed() {
        if (!audio.ready()) return;
        for (Map.Entry<BluetoothDevice, Panel.Row> e : rows.entrySet()) {
            boolean on = audio.connected(e.getKey());
            int text = on ? R.string.bt_connected
                    : audio.connecting(e.getKey()) ? R.string.bt_connecting : R.string.bt_tap_connect;
            e.getValue().setValue(c.getString(text));
            e.getValue().setCurrent(on);
        }
    }

    @Override public void failed(BluetoothDevice d) {
        Notice.show(c, c.getString(R.string.bt_failed, BluetoothAudio.name(d)), true);
    }
}
