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
import android.content.Intent;
import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.PixelFormat;
import android.graphics.Shader;
import android.media.AudioManager;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.util.Log;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.WindowManager;

/**
 * The volume, as a line of light near the bottom edge, over whatever app is in front. It grows
 * from the centre over a dim track that shows where full is, in the profile's accent. The
 * bottom of the screen darkens behind it: well over the home screen, which is busy there, and
 * barely over another app, where subtitles are.
 *
 * Driven by the system's own volume broadcasts, so it shows only volume the Fire TV itself
 * controls (a Bluetooth speaker, usually). A remote that changes the television's volume by
 * infrared or HDMI does so without telling Android, and nothing is shown.
 *
 * It never takes focus or touches. Main thread only.
 */
final class VolumeLight {

    /** Not public in the SDK, but sent by every Android version Emberpick runs on. */
    static final String VOLUME = "android.media.VOLUME_CHANGED_ACTION";
    static final String MUTE = "android.media.STREAM_MUTE_CHANGED_ACTION";
    private static final String STREAM = "android.media.EXTRA_VOLUME_STREAM_TYPE";
    private static final String VALUE = "android.media.EXTRA_VOLUME_STREAM_VALUE";
    private static final String BEFORE = "android.media.EXTRA_PREV_VOLUME_STREAM_VALUE";

    private static final long HOLD_MS = 1300L;
    /** Switching outputs also changes the volume; nobody pressed anything. */
    private static final long SWITCH_MS = 2000L;

    private final Context c;
    private final WindowManager wm;
    private final AudioManager am;
    private final Handler handler = new Handler(Looper.getMainLooper());
    private Light view;
    /** Whether the one showing was made for the home screen. */
    private boolean overHome;
    private long switchedAt = -SWITCH_MS;

    VolumeLight(Context c, WindowManager wm) {
        this.c = c;
        this.wm = wm;
        am = (AudioManager) c.getSystemService(Context.AUDIO_SERVICE);
    }

    boolean showing() { return view != null; }

    /** Sound is moving to or from a Bluetooth device. */
    void outputSwitched() { switchedAt = SystemClock.elapsedRealtime(); }

    void onBroadcast(Intent i) {
        if (am == null || i.getIntExtra(STREAM, -1) != AudioManager.STREAM_MUSIC) return;
        if (!Prefs.volumeLight(c)) return;
        if (SystemClock.elapsedRealtime() - switchedAt < SWITCH_MS) return;
        if (VOLUME.equals(i.getAction())) {
            int now = i.getIntExtra(VALUE, -1);
            if (now >= 0 && now == i.getIntExtra(BEFORE, -2)) return;
        }
        int max = am.getStreamMaxVolume(AudioManager.STREAM_MUSIC);
        if (max <= 0 || am.isVolumeFixed()) return;
        int volume = am.getStreamVolume(AudioManager.STREAM_MUSIC);
        boolean mute = volume == 0
                || (android.os.Build.VERSION.SDK_INT >= 23 && am.isStreamMute(AudioManager.STREAM_MUSIC));
        show(mute ? 0f : Math.min(1f, volume / (float) max), mute);
    }

    private void show(float level, boolean mute) {
        boolean home = MainActivity.visible || HomeRedirectService.isOverlayUp();
        float from = view == null ? level : view.level();
        boolean swap = view != null && home != overHome;
        if (swap) hide();
        if (view == null) {
            overHome = home;
            Light v = new Light(c, from, home);
            WindowManager.LayoutParams lp = new WindowManager.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, dp(home ? 180 : 90), 0,
                    WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE
                            | WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE
                            | WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
                    PixelFormat.TRANSLUCENT);
            lp.gravity = Gravity.BOTTOM;
            lp.setTitle("Emberpick volume");
            if (!SoundCard.add(wm, v, lp)) return;
            view = v;
            v.setAlpha(swap ? 1f : 0f);
        }
        view.set(level, mute);
        view.animate().cancel();
        view.animate().alpha(1f).setDuration(100).start();
        handler.removeCallbacks(fade);
        handler.removeCallbacks(remove);
        handler.postDelayed(fade, HOLD_MS);
    }

    private final Runnable fade = new Runnable() {
        public void run() {
            if (view == null) return;
            view.animate().alpha(0f).setDuration(250).start();
            handler.postDelayed(remove, 280);
        }
    };

    private final Runnable remove = new Runnable() {
        public void run() { hide(); }
    };

    /** Takes it down at once. */
    void hide() {
        handler.removeCallbacks(fade);
        handler.removeCallbacks(remove);
        if (view == null) return;
        try { wm.removeView(view); } catch (Throwable t) { Log.w("Emberpick", "volume light: " + t); }
        view = null;
    }

    private int dp(int v) { return AppModel.dp(c, v); }

    // ---------------------------------------------------------------- drawing

    private static final class Light extends View {
        private static final long MOVE_MS = 120L;

        /** How much of the screen the full line takes. */
        private static final float WIDTH = 0.75f;

        private final Glow.Bar bar;
        private final Paint shade = new Paint(Paint.DITHER_FLAG);
        private final boolean home;
        private final Paint icon = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Path speaker = new Path();
        private final float d;
        private float from, to;
        private long movedAt;
        private boolean mute;

        Light(Context c, float level, boolean home) {
            super(c);
            this.home = home;
            d = c.getResources().getDisplayMetrics().density;
            bar = new Glow.Bar(5 * d, 9 * d);
            from = to = level;
            icon.setStyle(Paint.Style.STROKE);
            icon.setStrokeWidth(1.6f * d);
            icon.setStrokeCap(Paint.Cap.ROUND);
            icon.setStrokeJoin(Paint.Join.ROUND);
            // A speaker about 14 dp wide, centred on 0,0, and the stroke through it.
            speaker.moveTo(-6 * d, -2 * d);
            speaker.lineTo(-3 * d, -2 * d);
            speaker.lineTo(1 * d, -5.5f * d);
            speaker.lineTo(1 * d, 5.5f * d);
            speaker.lineTo(-3 * d, 2 * d);
            speaker.lineTo(-6 * d, 2 * d);
            speaker.close();
            speaker.moveTo(4 * d, -2.5f * d);
            speaker.lineTo(9 * d, 2.5f * d);
            speaker.moveTo(9 * d, -2.5f * d);
            speaker.lineTo(4 * d, 2.5f * d);
        }

        void set(float level, boolean mute) {
            from = level();
            to = level;
            movedAt = SystemClock.uptimeMillis();
            this.mute = mute;
            invalidate();
        }

        private float level() {
            float t = Math.min(1f, (SystemClock.uptimeMillis() - movedAt) / (float) MOVE_MS);
            return from + (to - from) * (1f - (1f - t) * (1f - t));
        }

        @Override protected void onSizeChanged(int w, int h, int ow, int oh) {
            shade.setShader(home
                    ? new LinearGradient(0, h, 0, 0, new int[]{ 0xF5080605, 0xE0080605, 0x99080605, 0x00080605 },
                            new float[]{ 0f, .28f, .58f, 1f }, Shader.TileMode.CLAMP)
                    : new LinearGradient(0, h, 0, 0, new int[]{ 0x80080605, 0x4D080605, 0x00080605 },
                            new float[]{ 0f, .45f, 1f }, Shader.TileMode.CLAMP));
        }

        @Override protected void onDraw(Canvas cv) {
            float level = level();
            float cx = getWidth() / 2f, y = getHeight() - 17 * d;
            float full = getWidth() * WIDTH / 2, half = full * level, r = bar.thick / 2;

            cv.drawRect(0, 0, getWidth(), getHeight(), shade);
            // A dark edge under the track, so both show over a white scene.
            bar.line(cv, cx - full - d, cx + full + d, y, r + d, 0x80000000);
            bar.line(cv, cx - full, cx + full, y, r, 0x4DFFFFFF);
            if (half > 0f) bar.draw(cv, cx - half, cx + half, y);
            if (mute) {
                cv.save();
                cv.translate(cx - 1.5f * d, y - 16 * d);
                icon.setStrokeWidth(3.6f * d);
                icon.setColor(0x99000000);
                cv.drawPath(speaker, icon);
                icon.setStrokeWidth(1.6f * d);
                icon.setColor(Theme.TEXT);
                cv.drawPath(speaker, icon);
                cv.restore();
            }
            if (SystemClock.uptimeMillis() - movedAt < MOVE_MS) postInvalidateOnAnimation();
        }
    }
}
