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
import android.os.Looper;
import android.os.SystemClock;

import java.util.ArrayList;
import java.util.List;

/**
 * Connects and disconnects the paired speakers and headphones, for the Bluetooth page and for
 * SoundCard. Main thread only.
 *
 * Android has no public call to connect an A2DP device, so BluetoothA2dp's hidden connect and
 * disconnect are called by name. Where a TV refuses them the press says it did not work.
 * Seen working on a Fire TV Stick (AFTSSS, Fire OS 7). A Fire TV plays to one audio device at
 * a time, so connecting one first lets go of the other.
 */
final class BluetoothAudio {

    interface Listener {
        /** A device's state may have changed. */
        void changed();
        void failed(BluetoothDevice d);
    }

    /** How long a speaker that does not answer is waited for. */
    private static final long TIMEOUT_MS = 20000;
    /** How long after asking for a disconnect it still counts as ours. */
    private static final long OURS_MS = 10000;

    private static String letGo;
    private static long letGoAt;

    final List<BluetoothDevice> devices;

    private final Context c;
    private final Listener listener;
    private final BluetoothAdapter adapter = BluetoothAdapter.getDefaultAdapter();
    private final Handler handler = new Handler(Looper.getMainLooper());

    private BluetoothA2dp a2dp;
    /** The device being connected, and how far that has come. */
    private BluetoothDevice target;
    private boolean released, asked;
    private boolean started;

    BluetoothAudio(Context c, Listener listener) {
        this.c = c;
        this.listener = listener;
        devices = paired();
    }

    /** Paired devices that play sound. */
    static List<BluetoothDevice> paired() {
        List<BluetoothDevice> out = new ArrayList<BluetoothDevice>();
        BluetoothAdapter a = BluetoothAdapter.getDefaultAdapter();
        if (a == null || a.getBondedDevices() == null) return out;
        for (BluetoothDevice d : a.getBondedDevices()) if (isAudio(d)) out.add(d);
        return out;
    }

    static boolean isAudio(BluetoothDevice d) {
        BluetoothClass k = d.getBluetoothClass();
        return k != null && k.getMajorDeviceClass() == BluetoothClass.Device.Major.AUDIO_VIDEO;
    }

    static String name(BluetoothDevice d) {
        String n = d.getName();
        return n == null || n.length() == 0 ? d.getAddress() : n;
    }

    /** True if Emberpick itself just disconnected this device. */
    static boolean letGoByUs(BluetoothDevice d) {
        return d.getAddress().equals(letGo) && SystemClock.elapsedRealtime() - letGoAt < OURS_MS;
    }

    // ---------------------------------------------------------------- lifecycle

    private final BluetoothProfile.ServiceListener service = new BluetoothProfile.ServiceListener() {
        public void onServiceConnected(int profile, BluetoothProfile proxy) {
            // The answer can arrive after the page has gone.
            if (!started) { adapter.closeProfileProxy(profile, proxy); return; }
            a2dp = (BluetoothA2dp) proxy;
            step();
        }
        public void onServiceDisconnected(int profile) { a2dp = null; }
    };

    private final BroadcastReceiver changes = new BroadcastReceiver() {
        public void onReceive(Context context, Intent i) { step(); }
    };

    private final Runnable timeout = new Runnable() {
        public void run() { fail(); }
    };

    void start() {
        if (started || adapter == null || devices.isEmpty()) return;
        started = true;
        c.registerReceiver(changes, new IntentFilter(BluetoothA2dp.ACTION_CONNECTION_STATE_CHANGED));
        adapter.getProfileProxy(c, service, BluetoothProfile.A2DP);
    }

    void stop() {
        if (!started) return;
        started = false;
        handler.removeCallbacks(timeout);
        target = null;
        c.unregisterReceiver(changes);
        if (a2dp != null) adapter.closeProfileProxy(BluetoothProfile.A2DP, a2dp);
        a2dp = null;
    }

    // ---------------------------------------------------------------- state

    /** False until the system has answered; states are not known before that. */
    boolean ready() { return a2dp != null; }

    boolean busy() { return target != null; }

    boolean connected(BluetoothDevice d) {
        return a2dp != null && a2dp.getConnectionState(d) == BluetoothProfile.STATE_CONNECTED;
    }

    boolean connecting(BluetoothDevice d) {
        return d.equals(target) || (a2dp != null
                && a2dp.getConnectionState(d) == BluetoothProfile.STATE_CONNECTING);
    }

    private boolean inUse(BluetoothDevice d) {
        return a2dp.getConnectionState(d) != BluetoothProfile.STATE_DISCONNECTED;
    }

    // ---------------------------------------------------------------- actions

    /** Connects d, letting go of any other first. Waits if the system has not answered yet. */
    void connect(BluetoothDevice d) {
        if (!started || target != null) return;
        target = d;
        released = asked = false;
        handler.postDelayed(timeout, TIMEOUT_MS);
        step();
    }

    /** @return false if the TV refused. */
    boolean disconnect(BluetoothDevice d) {
        letGo = d.getAddress();
        letGoAt = SystemClock.elapsedRealtime();
        return call("disconnect", d);
    }

    /** Sound back to the TV. @return false if the TV refused. */
    boolean disconnectAll() {
        if (a2dp == null || target != null) return false;
        boolean ok = true;
        for (BluetoothDevice d : devices) if (inUse(d)) ok &= disconnect(d);
        return ok;
    }

    /** Moves a pending connection along, then reports. */
    private void step() {
        if (a2dp == null) { listener.changed(); return; }
        if (target != null && !released) {
            released = true;
            for (BluetoothDevice d : devices) if (!d.equals(target) && inUse(d)) disconnect(d);
        }
        if (target != null && !asked) {
            boolean free = true;
            for (BluetoothDevice d : devices) if (!d.equals(target) && inUse(d)) free = false;
            if (free) {
                asked = true;
                if (!connected(target) && !call("connect", target)) { fail(); return; }
                if (connected(target)) done();
            }
        } else if (target != null) {
            int state = a2dp.getConnectionState(target);
            if (state == BluetoothProfile.STATE_CONNECTED) done();
            else if (state == BluetoothProfile.STATE_DISCONNECTED) { fail(); return; }
        }
        listener.changed();
    }

    private void done() {
        handler.removeCallbacks(timeout);
        target = null;
    }

    private void fail() {
        if (target == null) return;
        BluetoothDevice d = target;
        done();
        if (a2dp != null && inUse(d)) disconnect(d);
        listener.failed(d);
        listener.changed();
    }

    private boolean call(String method, BluetoothDevice d) {
        try {
            return Boolean.TRUE.equals(BluetoothA2dp.class
                    .getMethod(method, BluetoothDevice.class).invoke(a2dp, d));
        } catch (Throwable e) {
            return false;
        }
    }
}
