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

import android.content.ComponentName;
import android.content.Context;
import android.media.MediaMetadata;
import android.media.session.MediaController;
import android.media.session.MediaSessionManager;
import android.media.session.PlaybackState;
import android.os.Build;
import android.os.SystemClock;
import android.provider.Settings;
import android.service.notification.NotificationListenerService;

import java.io.FileDescriptor;
import java.io.PrintWriter;
import java.util.ArrayList;
import java.util.List;

/**
 * What lets Emberpick see the media sessions of other apps: Android shows them only to an app
 * with notification access. Nothing here reads a notification; the callbacks that would bring
 * them are left alone. Off until the user switches on "Recognise what plays in the apps".
 */
public final class SessionAccess extends NotificationListenerService {

    /** The names a session may carry, the title first. */
    private static final String[] TEXTS = { MediaMetadata.METADATA_KEY_TITLE, MediaMetadata.METADATA_KEY_DISPLAY_TITLE,
            MediaMetadata.METADATA_KEY_DISPLAY_SUBTITLE, MediaMetadata.METADATA_KEY_ALBUM,
            MediaMetadata.METADATA_KEY_ARTIST };

    /** What an app says it is playing. */
    static final class Play {
        boolean playing;
        /** Milliseconds; the duration is 0 when the app does not say. */
        long position, duration;
        String id = "";
        final List<String> texts = new ArrayList<String>();
    }

    private static ComponentName me(Context c) { return new ComponentName(c, SessionAccess.class); }

    static boolean allowed(Context c) {
        try {
            String s = Settings.Secure.getString(c.getContentResolver(), "enabled_notification_listeners");
            if (s == null) return false;
            for (String one : s.split(":")) if (me(c).equals(ComponentName.unflattenFromString(one))) return true;
        } catch (Throwable ignored) { }
        return false;
    }

    /** The shell command that allows it, leaving every other listener as it is. */
    static String allowCommand(Context c) {
        String name = me(c).flattenToString();
        if (Build.VERSION.SDK_INT >= 27) return "cmd notification allow_listener " + name;
        String now = AdbBridge.cleanServices(
                Settings.Secure.getString(c.getContentResolver(), "enabled_notification_listeners"));
        return "settings put secure enabled_notification_listeners '" + (now.isEmpty() ? "" : now + ":") + name + "'";
    }

    private static List<MediaController> sessions(Context c) {
        try {
            MediaSessionManager m = (MediaSessionManager) c.getSystemService(Context.MEDIA_SESSION_SERVICE);
            return m.getActiveSessions(me(c));
        } catch (Throwable t) { return new ArrayList<MediaController>(); }      // not allowed (any more)
    }

    /** The app's session that is playing, else its first; null when it has none. */
    static Play of(Context c, String root) {
        Play best = null;
        for (MediaController s : sessions(c)) {
            if (!AppCloser.root(s.getPackageName()).equals(root)) continue;
            Play p = read(s);
            if (best == null || p.playing && !best.playing) best = p;
        }
        return best;
    }

    private static Play read(MediaController s) {
        Play p = new Play();
        MediaMetadata m = s.getMetadata();
        if (m != null) {
            p.duration = Math.max(0L, m.getLong(MediaMetadata.METADATA_KEY_DURATION));
            String id = m.getString(MediaMetadata.METADATA_KEY_MEDIA_ID);
            if (id != null) p.id = id;
            for (String key : TEXTS) {
                CharSequence t = m.getText(key);
                String text = t == null ? "" : t.toString().trim();
                if (!text.isEmpty() && !p.texts.contains(text)) p.texts.add(text);
            }
        }
        PlaybackState st = s.getPlaybackState();
        if (st != null) {
            p.playing = st.getState() == PlaybackState.STATE_PLAYING;
            p.position = Math.max(0L, st.getPosition());
            long since = SystemClock.elapsedRealtime() - st.getLastPositionUpdateTime();
            if (p.playing && since > 0) p.position += (long) (since * st.getPlaybackSpeed());
            if (p.duration > 0) p.position = Math.min(p.position, p.duration);
        }
        return p;
    }

    /**
     * For finding out what an app says, from a computer only (Android lets no app call it):
     * adb shell dumpsys activity service app.emberpick.launcher/.SessionAccess
     */
    @Override
    protected void dump(FileDescriptor fd, PrintWriter w, String[] args) {
        for (MediaController s : sessions(this)) {
            w.println("session " + s.getPackageName());
            MediaMetadata m = s.getMetadata();
            if (m == null) continue;
            for (String key : m.keySet()) {
                Object v = null;
                try { v = m.getText(key); } catch (Throwable ignored) { }
                if (v == null) try { v = m.getLong(key); } catch (Throwable ignored) { }
                w.println("  " + key + " = " + v);
            }
            if (s.getExtras() != null) w.println("  extras " + s.getExtras().keySet());
            if (s.getQueue() != null) {
                for (android.media.session.MediaSession.QueueItem q : s.getQueue()) {
                    w.println("  queue " + q.getDescription().getMediaId() + " | " + q.getDescription());
                }
            }
        }
    }
}
