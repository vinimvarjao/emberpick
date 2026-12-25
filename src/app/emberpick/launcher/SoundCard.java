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
import android.bluetooth.BluetoothClass;
import android.bluetooth.BluetoothDevice;
import android.bluetooth.BluetoothProfile;
import android.content.Context;
import android.graphics.PixelFormat;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.Build;
import android.os.Handler;
import android.os.Looper;
import android.os.PowerManager;
import android.os.SystemClock;
import android.text.TextUtils;
import android.util.Log;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.View;
import android.view.ViewGroup;
import android.view.WindowManager;
import android.view.animation.DecelerateInterpolator;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * What Emberpick says about sound over whatever app is in front, in the Glow look. One of two:
 *
 * - a notice at the top right that a Bluetooth speaker or headphones dropped, where OK
 *   reconnects;
 * - the list of sound outputs down the right side, opened by holding Menu.
 *
 * With the "hold Menu" option on, HomeRedirectService passes every key through onKey. The
 * notice then leaves the window focus with the app and takes only OK and Back. With the option
 * off no key is seen, so the notice has to take the focus while it shows. The list always has
 * the focus: the user opened it to press something.
 *
 * Nothing here reconnects by itself: that would fight the computer or phone that took the
 * speaker. Main thread only.
 */
final class SoundCard implements BluetoothAudio.Listener {

    private static final String TAG = "Emberpick";

    private static final int NONE = 0, NOTICE = 1, LIST = 2;
    /** What the notice says, and so what OK does. */
    private static final int LOST = 0, CONNECTING = 1, CONNECTED = 2, FAILED = 3;

    private static final long HOLD_MS = 700L;
    /** A speaker that drops and comes straight back is not reported. */
    private static final long SETTLE_MS = 2000L;
    private static final long NOTICE_MS = 8000L;
    /** OK this soon after the notice appears was meant for the app. */
    private static final long GUARD_MS = 1000L;
    private static final long LIST_IDLE_MS = 15000L;
    private static final long CONNECTED_MS = 1200L;

    private final Context c;
    private final WindowManager wm;
    private final Handler handler = new Handler(Looper.getMainLooper());

    private int kind = NONE;
    private FrameLayout root;
    private WindowManager.LayoutParams lp;
    private BluetoothAudio audio;

    private int notice;
    private long shownAt;
    private TextView title, detail, ok;
    private Glow.Progress progress;
    /** What slides; the darkening behind it only fades. */
    private View content;
    /** The device the notice is about; the list starts on it. */
    private BluetoothDevice lost;

    private final Map<BluetoothDevice, TextView> states = new LinkedHashMap<BluetoothDevice, TextView>();
    private TextView tvState;
    /** The list is waiting for a device picked on it. */
    private BluetoothDevice picked;
    /** The pick connected and the list is on its way out: a key does not keep it up. */
    private boolean leaving;

    /** A key whose press was kept from the app, so its release is too; 0 when none. */
    private int taken;

    SoundCard(Context c, WindowManager wm) {
        this.c = c;
        this.wm = wm;
    }

    boolean showing() { return kind != NONE; }

    // ---------------------------------------------------------------- a speaker dropped

    /** Every A2DP state change, from the service. */
    void onDevice(final BluetoothDevice d, int before, int now) {
        if (d == null) return;
        if (now == BluetoothProfile.STATE_CONNECTED) {
            // It came back, or another one took over, without the card's help.
            if (kind == NOTICE && (notice == LOST || notice == FAILED)) close();
            return;
        }
        boolean dropped = now == BluetoothProfile.STATE_DISCONNECTED
                && (before == BluetoothProfile.STATE_CONNECTED || before == BluetoothProfile.STATE_DISCONNECTING);
        if (!dropped || !Prefs.bluetoothNotice(c) || BluetoothAudio.letGoByUs(d)) return;
        handler.postDelayed(new Runnable() {
            public void run() {
                BluetoothAdapter a = BluetoothAdapter.getDefaultAdapter();
                if (kind != NONE || a == null || a.getState() != BluetoothAdapter.STATE_ON) return;
                // Unpaired on purpose, or sound is already going somewhere else.
                if (d.getBondState() != BluetoothDevice.BOND_BONDED) return;
                if (a.getProfileConnectionState(BluetoothProfile.A2DP) != BluetoothProfile.STATE_DISCONNECTED) return;
                PowerManager pm = (PowerManager) c.getSystemService(Context.POWER_SERVICE);
                if (pm != null && !pm.isInteractive()) return;
                showNotice(d);
            }
        }, SETTLE_MS);
    }

    private void showNotice(BluetoothDevice d) {
        audio = new BluetoothAudio(c, this);
        if (!audio.devices.contains(d)) { audio = null; return; }
        lost = d;

        LinearLayout box = new LinearLayout(c);
        box.setOrientation(LinearLayout.VERTICAL);
        LinearLayout line = new LinearLayout(c);
        line.setGravity(Gravity.CENTER_VERTICAL);
        line.addView(icon(iconOf(d), 30));
        LinearLayout words = new LinearLayout(c);
        words.setOrientation(LinearLayout.VERTICAL);
        words.setPadding(dp(12), 0, 0, 0);
        title = text(17, Theme.TEXT, true);
        title.setMaxLines(2);
        title.setEllipsize(TextUtils.TruncateAt.END);
        words.addView(title);
        LinearLayout hint = new LinearLayout(c);
        hint.setGravity(Gravity.CENTER_VERTICAL);
        ok = text(11, Theme.BG, true);
        ok.setText("OK");
        ok.setPadding(dp(8), dp(1), dp(8), dp(1));
        GradientDrawable pill = new GradientDrawable();
        pill.setColor(Theme.TEXT);
        pill.setCornerRadius(dp(10));
        ok.setBackground(pill);
        LinearLayout.LayoutParams olp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        olp.rightMargin = dp(7);
        hint.addView(ok, olp);
        detail = text(14, Theme.SUB, false);
        hint.addView(detail);
        words.addView(hint, top(3));
        line.addView(words, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        box.addView(line);
        progress = new Glow.Progress(c);
        LinearLayout.LayoutParams plp = top(6);
        plp.height = progress.height();
        box.addView(progress, plp);
        setNotice(LOST);
        shownAt = SystemClock.uptimeMillis();
        if (!open(box, NOTICE, !HomeRedirectService.keysArrive())) return;
        audio.start();
        closeIn(NOTICE_MS);
        // Once the window is up: before that there is nothing to say it from.
        root.post(new Runnable() {
            public void run() { announce(); }
        });
    }

    /** Read out by a screen reader, since the notice never takes its focus. */
    private void announce() {
        if (root == null || kind != NOTICE) return;
        root.announceForAccessibility(title.getText() + ". "
                + (ok.getVisibility() == View.VISIBLE ? "OK: " : "") + detail.getText());
    }

    private void setNotice(int state) {
        notice = state;
        String name = BluetoothAudio.name(lost);
        title.setText(state == LOST ? c.getString(R.string.snd_lost, name)
                : state == FAILED ? c.getString(R.string.snd_no_answer, name) : name);
        detail.setText(state == LOST ? R.string.snd_lost_ok : state == FAILED ? R.string.snd_failed_ok
                : state == CONNECTING ? R.string.bt_connecting : R.string.bt_connected);
        ok.setVisibility(state == LOST || state == FAILED ? View.VISIBLE : View.GONE);
        if (state == CONNECTING) progress.work();
        else if (state == CONNECTED) progress.full();
        else progress.empty(NOTICE_MS);
        announce();
    }

    private void noticeOk() {
        if (notice == LOST) {
            handler.removeCallbacks(closer);
            setNotice(CONNECTING);
            audio.connect(lost);
        } else if (notice == FAILED) {
            showList();
        }
    }

    // ---------------------------------------------------------------- the list

    void showList() {
        BluetoothDevice first = lost;
        close();
        audio = new BluetoothAudio(c, this);

        LinearLayout box = new LinearLayout(c);
        box.setOrientation(LinearLayout.VERTICAL);
        TextView head = text(22, Theme.TEXT, true);
        head.setText(R.string.snd_output);
        head.setPadding(dp(17), 0, 0, dp(8));
        box.addView(head);
        LinearLayout list = new LinearLayout(c);
        list.setOrientation(LinearLayout.VERTICAL);
        // Room for the light at a row's start.
        list.setPadding(dp(10), 0, 0, 0);
        list.setClipToPadding(false);

        View focus = null;
        BluetoothAdapter adapter = BluetoothAdapter.getDefaultAdapter();
        if (adapter != null && adapter.getState() != BluetoothAdapter.STATE_ON) {
            focus = row(list, R.drawable.ic_out_speaker, c.getString(R.string.bt_turn_on), new Runnable() {
                public void run() {
                    BluetoothAdapter.getDefaultAdapter().enable();
                    close();
                }
            });
        } else {
            tvState = null;
            focus = row(list, R.drawable.ic_out_tv, c.getString(R.string.snd_tv), new Runnable() {
                public void run() {
                    if (audio.busy()) return;
                    if (audio.devices.isEmpty() || audio.disconnectAll()) close();
                }
            });
            tvState = (TextView) ((ViewGroup) focus).getChildAt(2);
            for (final BluetoothDevice d : audio.devices) {
                View r = row(list, iconOf(d), BluetoothAudio.name(d), new Runnable() {
                    public void run() { pick(d); }
                });
                states.put(d, (TextView) ((ViewGroup) r).getChildAt(2));
                if (d.equals(first)) focus = r;
            }
        }
        ScrollView scroll = new ScrollView(c);
        scroll.setVerticalScrollBarEnabled(false);
        scroll.addView(list);
        LinearLayout.LayoutParams slp = top(0);
        slp.leftMargin = -dp(10);
        slp.weight = 1f;
        slp.height = ViewGroup.LayoutParams.WRAP_CONTENT;
        box.addView(scroll, slp);

        detail = text(14, Theme.SUB, false);
        detail.setPadding(dp(17), 0, dp(17), 0);
        // Its room is kept, so the rows do not move when it has something to say.
        detail.setMinLines(2);
        detail.setVisibility(View.INVISIBLE);
        if (audio.devices.isEmpty() && tvState != null) say(c.getString(R.string.snd_none));
        box.addView(detail, top(14));

        if (!open(box, LIST, true)) return;
        focus.requestFocus();
        audio.start();
        changed();
        closeIn(LIST_IDLE_MS);
    }

    private void pick(BluetoothDevice d) {
        if (audio.busy()) return;
        if (audio.connected(d)) { close(); return; }
        picked = d;
        detail.setVisibility(View.INVISIBLE);
        handler.removeCallbacks(closer);
        audio.connect(d);
    }

    private View row(LinearLayout list, int icon, String label, final Runnable press) {
        final LinearLayout r = new LinearLayout(c);
        r.setGravity(Gravity.CENTER_VERTICAL);
        r.setPadding(dp(17), 0, dp(15), 0);
        r.addView(icon(icon, 21));
        final TextView name = text(16, Theme.SUB, false);
        name.setText(label);
        name.setPadding(dp(13), 0, 0, 0);
        name.setSingleLine(true);
        name.setEllipsize(TextUtils.TruncateAt.END);
        r.addView(name, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        TextView state = text(13, Theme.SUB, false);
        state.setPadding(dp(10), 0, 0, 0);
        r.addView(state);
        r.setFocusable(true);
        r.setOnFocusChangeListener(new View.OnFocusChangeListener() {
            public void onFocusChange(View v, boolean has) {
                r.setBackground(has ? Glow.row(c) : null);
                name.setTextColor(has ? Theme.TEXT : Theme.SUB);
                name.setTypeface(Typeface.create(has ? "sans-serif-medium" : "sans-serif", Typeface.NORMAL));
            }
        });
        r.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) { press.run(); }
        });
        LinearLayout.LayoutParams p = top(2);
        p.height = dp(50);
        list.addView(r, p);
        return r;
    }

    /** Marks a row as the one in use, connecting, or neither. */
    private void mark(TextView state, boolean on, boolean connecting) {
        state.setText(connecting ? c.getString(R.string.bt_connecting) : "");
        state.setCompoundDrawablesWithIntrinsicBounds(null, null, on ? Glow.dot(c) : null, null);
        // Said to a screen reader, which cannot see the dot.
        state.setContentDescription(on ? c.getString(R.string.snd_current) : null);
    }

    private static int iconOf(BluetoothDevice d) {
        BluetoothClass k = d.getBluetoothClass();
        int is = k == null ? 0 : k.getDeviceClass();
        return is == BluetoothClass.Device.AUDIO_VIDEO_HEADPHONES
                || is == BluetoothClass.Device.AUDIO_VIDEO_WEARABLE_HEADSET
                || is == BluetoothClass.Device.AUDIO_VIDEO_HANDSFREE
                ? R.drawable.ic_out_phones : R.drawable.ic_out_speaker;
    }

    private View icon(int res, int sizeDp) {
        ImageView i = new ImageView(c);
        i.setImageResource(res);
        i.setLayoutParams(new LinearLayout.LayoutParams(dp(sizeDp), dp(sizeDp)));
        return i;
    }

    private void say(String s) {
        detail.setText(s);
        detail.setVisibility(View.VISIBLE);
    }

    // ---------------------------------------------------------------- connection

    @Override public void changed() {
        if (kind == NOTICE) {
            if (notice == CONNECTING && audio.connected(lost)) {
                setNotice(CONNECTED);
                closeIn(CONNECTED_MS);
            }
        } else if (kind == LIST) {
            boolean any = false;
            for (Map.Entry<BluetoothDevice, TextView> e : states.entrySet()) {
                boolean on = audio.connected(e.getKey());
                any |= on;
                mark(e.getValue(), on, !on && audio.connecting(e.getKey()));
            }
            boolean known = audio.ready() || states.isEmpty();
            if (tvState != null) {
                mark(tvState, known && !any && !audio.busy(), false);
            }
            if (picked != null && audio.connected(picked)) {
                picked = null;
                leaving = true;
                closeIn(CONNECTED_MS);
            }
        }
    }

    @Override public void failed(BluetoothDevice d) {
        if (kind == NOTICE) {
            setNotice(FAILED);
            closeIn(NOTICE_MS);
        } else if (kind == LIST) {
            picked = null;
            say(c.getString(R.string.bt_failed, BluetoothAudio.name(d)));
            closeIn(LIST_IDLE_MS);
        }
    }

    // ---------------------------------------------------------------- keys

    private final Runnable hold = new Runnable() {
        public void run() {
            // The app saw the press; the list takes the focus, which cancels it there. The
            // release is kept from both.
            taken = KeyEvent.KEYCODE_MENU;
            showList();
        }
    };

    private static boolean isOk(int code) {
        return code == KeyEvent.KEYCODE_DPAD_CENTER || code == KeyEvent.KEYCODE_ENTER
                || code == KeyEvent.KEYCODE_NUMPAD_ENTER;
    }

    private static boolean isArrow(int code) {
        return code >= KeyEvent.KEYCODE_DPAD_UP && code <= KeyEvent.KEYCODE_DPAD_RIGHT;
    }

    /**
     * Every key on the TV, before the app in front gets it, while "hold Menu" is on. Looks at
     * Menu, and at OK and Back while the notice shows; keeps no record of any key.
     * @return true to keep the key from the app
     */
    boolean onKey(KeyEvent e) {
        int code = e.getKeyCode();
        boolean down = e.getAction() == KeyEvent.ACTION_DOWN;
        boolean fresh = down && e.getRepeatCount() == 0;

        if (fresh || !down) handler.removeCallbacks(hold);
        if (taken != 0 && code == taken && !fresh) {
            if (!down) taken = 0;
            return true;
        }
        if (!fresh) return false;
        taken = 0;

        if (code == KeyEvent.KEYCODE_MENU) {
            if (kind != LIST) handler.postDelayed(hold, HOLD_MS);
            return false;
        }
        if (kind != NOTICE || takesFocus()) return false;
        if (code == KeyEvent.KEYCODE_BACK) {
            taken = code;
            close();
            return true;
        }
        if (isOk(code) && SystemClock.uptimeMillis() - shownAt >= GUARD_MS) {
            taken = code;
            noticeOk();
            return true;
        }
        return false;
    }

    /** "Hold Menu" was switched: forget a hold in progress. */
    void resetKeys() {
        handler.removeCallbacks(hold);
        taken = 0;
    }

    private boolean takesFocus() {
        return lp != null && (lp.flags & WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE) == 0;
    }

    /**
     * The card's window. When it has the focus it acts on releases, so the release of a key
     * that closed it does not land on the app; and only on ones pressed while it was up.
     */
    private final class Root extends FrameLayout {
        private int pressed;
        private boolean early;

        Root(Context c) { super(c); }

        @Override public boolean dispatchKeyEvent(KeyEvent e) {
            int code = e.getKeyCode();
            // Already closing: the focus is on its way back to the app.
            if (this != root) return true;
            boolean mine = code == KeyEvent.KEYCODE_BACK
                    || (kind == NOTICE && (isOk(code) || isArrow(code)));
            if (kind == LIST && !leaving && !audio.busy() && picked == null
                    && e.getAction() == KeyEvent.ACTION_DOWN) closeIn(LIST_IDLE_MS);
            if (!mine) return super.dispatchKeyEvent(e);
            if (e.getAction() == KeyEvent.ACTION_DOWN) {
                if (e.getRepeatCount() == 0) {
                    pressed = code;
                    early = SystemClock.uptimeMillis() - shownAt < GUARD_MS;
                }
            } else if (e.getAction() == KeyEvent.ACTION_UP && pressed == code) {
                pressed = 0;
                if (e.isCanceled()) return true;
                if (!isOk(code)) close();
                else if (!early) noticeOk();
            }
            return true;
        }
    }

    // ---------------------------------------------------------------- window

    private boolean open(View box, int what, boolean focusable) {
        boolean list = what == LIST;
        root = new Root(c);
        root.setBackground(list ? Glow.side() : Glow.corner());
        FrameLayout.LayoutParams at = new FrameLayout.LayoutParams(dp(list ? 298 : 264),
                ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.RIGHT | (list ? Gravity.CENTER_VERTICAL : Gravity.TOP));
        at.rightMargin = dp(list ? 38 : 48);
        at.topMargin = dp(list ? 27 : 34);
        at.bottomMargin = dp(27);
        root.addView(box, at);
        content = box;
        lp = new WindowManager.LayoutParams(dp(list ? 516 : 600),
                list ? ViewGroup.LayoutParams.MATCH_PARENT : dp(258), 0,
                WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL
                        | WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN
                        | (focusable ? 0 : WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE),
                PixelFormat.TRANSLUCENT);
        lp.gravity = Gravity.TOP | Gravity.RIGHT;
        lp.setTitle("Emberpick sound");
        if (!add(wm, root, lp)) {
            root = null;
            lp = null;
            audio = null;
            states.clear();
            return false;
        }
        kind = what;
        root.setAlpha(0f);
        root.animate().alpha(1f).setDuration(180).start();
        box.setTranslationX(dp(list ? 28 : 14));
        box.animate().translationX(0f).setDuration(240)
                .setInterpolator(new DecelerateInterpolator(2f)).start();
        return true;
    }

    /** Adds a window over other apps, as the Home overlay does. */
    static boolean add(WindowManager wm, View v, WindowManager.LayoutParams lp) {
        int[] types = { WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
                Build.VERSION.SDK_INT >= 26 ? WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
                        : WindowManager.LayoutParams.TYPE_SYSTEM_ALERT };
        for (int type : types) {
            try {
                lp.type = type;
                wm.addView(v, lp);
                return true;
            } catch (Throwable t) {
                Log.w(TAG, "small window refused (" + type + "): " + t);
                try { wm.removeViewImmediate(v); } catch (Throwable ignored) { }
            }
        }
        return false;
    }

    private final Runnable closer = new Runnable() {
        public void run() { close(); }
    };

    private void closeIn(long ms) {
        handler.removeCallbacks(closer);
        handler.postDelayed(closer, ms);
    }

    void close() { close(true); }

    private void close(boolean fade) {
        handler.removeCallbacks(closer);
        if (kind == NONE) return;
        kind = NONE;
        if (audio != null) audio.stop();
        audio = null;
        leave(root, lp, content, fade);
        root = null;
        content = null;
        lp = null;
        lost = picked = null;
        leaving = false;
        title = detail = ok = tvState = null;
        progress = null;
        states.clear();
    }

    /** Gives the focus back at once, then fades the window out. */
    private void leave(final View w, WindowManager.LayoutParams p, View box, boolean fade) {
        final Runnable gone = new Runnable() {
            public void run() {
                try { wm.removeView(w); } catch (Throwable t) { Log.w(TAG, "sound card: " + t); }
            }
        };
        if (!fade) { gone.run(); return; }
        try {
            p.flags |= WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE;
            wm.updateViewLayout(w, p);
        } catch (Throwable t) {
            gone.run();
            return;
        }
        box.animate().translationX(dp(14)).setDuration(160).start();
        w.animate().alpha(0f).setDuration(160).start();
        // Not tied to the animation, which never ends if the TV has animations off.
        w.postDelayed(gone, 180);
    }

    /**
     * Home was pressed. A window with the focus would keep the service from hearing what came
     * to the front, so it goes at once; a notice without the focus is in nobody's way.
     */
    void homePressed() {
        if (kind == LIST || (kind == NOTICE && takesFocus())) close(false);
    }

    /**
     * The home screen was just put up as an overlay, over this card. The list was for the app
     * that was in front, so it goes, and so does a notice holding the remote; one that does not
     * still holds, so it is brought back on top.
     */
    void homeShown() {
        homePressed();
        if (kind != NOTICE) return;
        try {
            wm.removeViewImmediate(root);
            wm.addView(root, lp);
        } catch (Throwable t) {
            close();
        }
    }

    void destroy() {
        handler.removeCallbacksAndMessages(null);
        close(false);
    }

    // ---------------------------------------------------------------- pieces

    private TextView text(int sp, int color, boolean medium) {
        TextView t = new TextView(c);
        t.setTextSize(sp);
        t.setTextColor(color);
        if (medium) t.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        return t;
    }

    private LinearLayout.LayoutParams top(int marginDp) {
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        p.topMargin = dp(marginDp);
        return p;
    }

    private int dp(int v) { return AppModel.dp(c, v); }
}
