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

import android.bluetooth.BluetoothA2dp;
import android.bluetooth.BluetoothAdapter;
import android.bluetooth.BluetoothClass;
import android.bluetooth.BluetoothDevice;
import android.bluetooth.BluetoothProfile;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.os.Handler;
import android.view.View;
import android.widget.Toast;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Paired Bluetooth devices, with one press to connect or disconnect a speaker or headphones.
 * Pairing stays on Amazon's own screen.
 *
 * Android has no public call to connect an A2DP device, so BluetoothA2dp's hidden connect and
 * disconnect are called by name. Where a TV refuses them the press says it did not work.
 * Seen working on a Fire TV Stick (AFTSSS, Fire OS 7). A Fire TV plays to one audio device at
 * a time, so connecting one first lets go of the other.
 */
final class BluetoothPanel {

    /** How long a speaker that does not answer is waited for. */
    private static final long TIMEOUT_MS = 20000;

    private final Context c;
    private final BluetoothAdapter adapter = BluetoothAdapter.getDefaultAdapter();
    private final Map<BluetoothDevice, Panel.Row> audio = new LinkedHashMap<BluetoothDevice, Panel.Row>();
    private final Handler handler = new Handler();

    private BluetoothA2dp a2dp;
    /** The device being connected, and whether connect has been called for it yet. */
    private BluetoothDevice target;
    private boolean asked;
    private boolean attached;

    private BluetoothPanel(Context c) { this.c = c; }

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
            List<BluetoothDevice> others = new ArrayList<BluetoothDevice>();
            List<BluetoothDevice> speakers = new ArrayList<BluetoothDevice>();
            for (BluetoothDevice d : adapter.getBondedDevices()) {
                BluetoothClass k = d.getBluetoothClass();
                boolean sound = k != null && k.getMajorDeviceClass() == BluetoothClass.Device.Major.AUDIO_VIDEO;
                (sound ? speakers : others).add(d);
            }
            if (!speakers.isEmpty()) {
                p.addHeader(c.getString(R.string.bt_audio));
                for (final BluetoothDevice d : speakers) {
                    Panel.Row row = p.addRow(name(d), "", new Runnable() {
                        public void run() { press(d); }
                    });
                    row.setHelp(c.getString(R.string.bt_audio_help));
                    audio.put(d, row);
                }
            }
            if (!others.isEmpty()) {
                p.addHeader(c.getString(R.string.bt_other));
                // Said, not selectable: there is nothing to press on a remote or a keyboard.
                StringBuilder list = new StringBuilder();
                for (BluetoothDevice d : others) list.append(list.length() == 0 ? "" : "\n").append(name(d));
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
            public void onViewAttachedToWindow(View v) { start(); }
            public void onViewDetachedFromWindow(View v) { stop(); }
        });
        return p.root;
    }

    private static String name(BluetoothDevice d) {
        String n = d.getName();
        return n == null || n.length() == 0 ? d.getAddress() : n;
    }

    // ---------------------------------------------------------------- connection

    private final BluetoothProfile.ServiceListener service = new BluetoothProfile.ServiceListener() {
        public void onServiceConnected(int profile, BluetoothProfile proxy) {
            // The answer can arrive after the page has gone.
            if (!attached) { adapter.closeProfileProxy(profile, proxy); return; }
            a2dp = (BluetoothA2dp) proxy;
            update();
        }
        public void onServiceDisconnected(int profile) { a2dp = null; }
    };

    private final BroadcastReceiver changes = new BroadcastReceiver() {
        public void onReceive(Context context, Intent i) { update(); }
    };

    private final Runnable timeout = new Runnable() {
        public void run() { fail(); }
    };

    private void start() {
        if (adapter == null || audio.isEmpty()) return;
        attached = true;
        c.registerReceiver(changes, new IntentFilter(BluetoothA2dp.ACTION_CONNECTION_STATE_CHANGED));
        adapter.getProfileProxy(c, service, BluetoothProfile.A2DP);
    }

    private void stop() {
        if (!attached) return;
        attached = false;
        handler.removeCallbacks(timeout);
        target = null;
        c.unregisterReceiver(changes);
        if (a2dp != null) adapter.closeProfileProxy(BluetoothProfile.A2DP, a2dp);
        a2dp = null;
    }

    private void press(BluetoothDevice d) {
        if (a2dp == null || target != null) return;
        if (a2dp.getConnectionState(d) == BluetoothProfile.STATE_CONNECTED) {
            if (!call("disconnect", d)) toast(c.getString(R.string.bt_failed, name(d)));
            return;
        }
        target = d;
        asked = false;
        handler.postDelayed(timeout, TIMEOUT_MS);
        for (BluetoothDevice other : audio.keySet()) {
            if (!other.equals(d) && busy(other)) call("disconnect", other);
        }
        update();
    }

    private boolean busy(BluetoothDevice d) {
        return a2dp.getConnectionState(d) != BluetoothProfile.STATE_DISCONNECTED;
    }

    /** Shows each device's state, and moves a pending connection along. */
    private void update() {
        if (a2dp == null) return;
        if (target != null && !asked) {
            boolean free = true;
            for (BluetoothDevice d : audio.keySet()) if (!d.equals(target) && busy(d)) free = false;
            if (free) {
                asked = true;
                if (!call("connect", target)) fail();
            }
        } else if (target != null) {
            int state = a2dp.getConnectionState(target);
            if (state == BluetoothProfile.STATE_CONNECTED) done();
            else if (state == BluetoothProfile.STATE_DISCONNECTED) fail();
        }
        for (Map.Entry<BluetoothDevice, Panel.Row> e : audio.entrySet()) {
            int state = a2dp.getConnectionState(e.getKey());
            int text = state == BluetoothProfile.STATE_CONNECTED ? R.string.bt_connected
                    : state == BluetoothProfile.STATE_CONNECTING || e.getKey().equals(target)
                    ? R.string.bt_connecting : R.string.bt_tap_connect;
            e.getValue().setValue(c.getString(text));
        }
    }

    private void done() {
        handler.removeCallbacks(timeout);
        target = null;
    }

    private void fail() {
        if (target == null) return;
        BluetoothDevice d = target;
        done();
        if (a2dp != null && busy(d)) call("disconnect", d);
        toast(c.getString(R.string.bt_failed, name(d)));
        update();
    }

    private boolean call(String method, BluetoothDevice d) {
        try {
            return Boolean.TRUE.equals(BluetoothA2dp.class
                    .getMethod(method, BluetoothDevice.class).invoke(a2dp, d));
        } catch (Throwable e) {
            return false;
        }
    }

    private void toast(String s) { Toast.makeText(c, s, Toast.LENGTH_LONG).show(); }
}
