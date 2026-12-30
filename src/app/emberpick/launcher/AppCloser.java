/*
 * Emberpick - a replacement home screen for Fire TV.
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
import android.content.pm.ApplicationInfo;
import android.content.pm.PackageManager;
import android.media.AudioManager;
import android.os.Build;
import android.os.Handler;
import android.os.Looper;
import android.provider.Settings;
import android.util.Log;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/**
 * "Close apps when you leave": a while after the user is back on the home screen, the TV
 * apps opened since are force-stopped over the ADB link, which gives their memory back. A
 * force-stopped app keeps its data and login, and stays closed until it is opened again:
 * system broadcasts no longer wake it, which a background restriction does not prevent.
 *
 * Runs only with the home screen in front, never over another app: the link brings the
 * on-device VPN up for a moment, and that must not disturb a film.
 *
 * Main thread only, except for the static helpers that take no state.
 */
final class AppCloser {

    private static final String TAG = "Emberpick";

    /** Time on the home screen before anything is closed, in case the user goes back in. */
    private static final long DELAY_MS = 120000L;
    /** The link is in use, or something plays in the background: look again after this. */
    private static final long LINK_BUSY_MS = 30000L;
    private static final long PLAYING_MS = 60000L;
    /** The link did not come up (another VPN, no Wi-Fi): a few more tries, then leave it. */
    private static final long RETRY_MS = 300000L;
    private static final int MAX_TRIES = 3;

    /** Prime Video is two packages that wake each other, so they are closed together. */
    private static final String[] PRIME = { "com.amazon.firebat", "com.amazon.avod" };
    /** Video apps that some TVs ship as system apps, or that carry Amazon's prefix. */
    private static final String NETFLIX = "com.netflix.ninja";
    private static final String YOUTUBE = "com.amazon.firetv.youtube";

    private static final Handler MAIN = new Handler(Looper.getMainLooper());
    /** Apps that came to the front and have not been closed since. */
    private static final Set<String> OPENED = new LinkedHashSet<String>();
    private static Context app;
    private static boolean armed;
    private static int tries;
    /** Changes whenever what was waiting is called off, so a batch already queued stops too. */
    private static volatile int round;

    private static final Runnable DUE = new Runnable() {
        public void run() { armed = false; due(); }
    };

    private AppCloser() { }

    // ---------------------------------------------------------------- what the user does

    /** An app window came to the front (HomeRedirectService). */
    static void appInFront(Context c, String pkg) {
        if (!Prefs.closeApps(c)) return;
        boolean ours = closable(c, pkg);
        if (!ours && !AppModel.hasApp(pkg)) return;      // a dialog or the keyboard
        cancel();
        if (ours) OPENED.add(root(pkg));
    }

    /** The home screen is in front (MainActivity.onResume). */
    static void homeInFront(Context c) {
        app = c.getApplicationContext();
        if (armed || OPENED.isEmpty() || !Prefs.closeApps(c)) return;
        tries = 0;
        arm(DELAY_MS);
    }

    /** The option was switched off: nothing that was waiting is closed any more. */
    static void stop() {
        cancel();
        OPENED.clear();
    }

    private static void arm(long ms) {
        MAIN.removeCallbacks(DUE);
        armed = true;
        MAIN.postDelayed(DUE, ms);
    }

    private static void cancel() {
        MAIN.removeCallbacks(DUE);
        armed = false;
        round++;
    }

    // ---------------------------------------------------------------- closing

    private static void due() {
        final Context c = app;
        if (c == null || OPENED.isEmpty() || !Prefs.closeApps(c)) return;
        // Something else is in front (an input, Fire OS's settings): the next return to the
        // home screen starts the wait again.
        if (!MainActivity.visible) return;
        // Not linkReady: a connection that failed a moment ago is tried again.
        if (!linkSetUp(c)) return;
        // Someone is using the link from one of our pages; do not get in between.
        if (AdbBridge.isBusy() || AdbBridge.isConnected()) { arm(LINK_BUSY_MS); return; }
        // Music carries on under the home screen. Waiting costs nothing, while asking which
        // app it is would bring the link up each time.
        if (playing(c)) { arm(PLAYING_MS); return; }

        List<String> cmds = new ArrayList<String>();
        final List<String> names = new ArrayList<String>();
        final String self = c.getPackageName();
        for (String pkg : new ArrayList<String>(OPENED)) {
            // Asked again: the user may have chosen to keep it open meanwhile.
            if (!closable(c, pkg) || Prefs.keepOpen(c).contains(pkg)) OPENED.remove(pkg);
            else { cmds.add(command(pkg, self)); names.add(pkg); }
        }
        if (cmds.isEmpty()) return;
        final int mine = round;
        AdbBridge.runQuiet(cmds.toArray(new String[cmds.size()]), new AdbBridge.Guard() {
            // Asked on the link's thread right before each app: connecting takes a while.
            public boolean wanted(int i) {
                return mine == round && MainActivity.visible && Prefs.closeApps(c)
                        && !Prefs.keepOpen(c).contains(names.get(i));
            }
        }, new AdbBridge.Callback() {
            public void onDone(boolean ok, String out) { closed(out); }
        });
    }

    private static void closed(String out) {
        if (!AdbBridge.ran(out)) {
            Log.i(TAG, "close apps: no link (" + out + ")");
            // Refused by the TV: only the user can allow it again, from Setup.
            if (!AdbBridge.keyRefused() && ++tries < MAX_TRIES && !armed) arm(RETRY_MS);
            return;
        }
        String[] lines = out.split("\n");
        for (int i = 0; i < lines.length; i++) {
            String l = lines[i].trim();
            if (l.startsWith("EP-CLOSED ")) {
                OPENED.remove(l.substring(10).trim());
                Log.i(TAG, "close apps: closed " + l.substring(10).trim());
            } else if (l.startsWith("EP-KEPT ")) {
                // Still wanted; it stays on the list for the next return to the home screen.
                Log.i(TAG, "close apps: left " + l.substring(8).trim());
            }
        }
    }

    /**
     * Checks and closes one app in a single command, so nothing can change in between: only
     * with the home screen still in focus, and not while the app runs a foreground service,
     * which is how Android apps usually play or download in the background. A check that
     * cannot be made keeps the app open.
     */
    static String command(String root, String self) {
        String[] pkgs = group(root);
        StringBuilder busy = new StringBuilder(), stop = new StringBuilder();
        for (int i = 0; i < pkgs.length; i++) {
            String p = pkgs[i];
            if (i > 0) stop.append(" && ");
            // dumpsys can fail and still exit 0: only an answer with its heading counts.
            busy.append("s=$(dumpsys activity services ").append(p)
                    .append(") && echo \"$s\" | grep -qF 'ACTIVITY MANAGER SERVICES' && S=\"$S$s\" && ");
            stop.append("am force-stop --user current ").append(p);
        }
        // The focus is asked last, right before closing: the other questions take a moment.
        return "S=; if ! { " + busy + "true; }; then echo 'EP-KEPT " + root + " (cannot tell)'"
                + "; elif echo \"$S\" | grep -qF 'isForeground=true'"
                + "; then echo 'EP-KEPT " + root + " (working)'"
                + "; elif ! dumpsys window | grep mCurrentFocus | grep -qF ' " + self + "/'"
                + "; then echo 'EP-KEPT " + root + " (home not in front)'"
                + "; else " + stop + " && echo 'EP-CLOSED " + root + "'; fi";
    }

    private static boolean playing(Context c) {
        try {
            AudioManager am = (AudioManager) c.getSystemService(Context.AUDIO_SERVICE);
            return am != null && am.isMusicActive();
        } catch (Throwable t) { return false; }
    }

    // ---------------------------------------------------------------- which apps

    /** The link can be used without asking the user anything. */
    static boolean linkReady(Context c) {
        return debuggingOn(c) && AdbBridge.isReady(c) && !AdbBridge.keyRefused();
    }

    /** The link was set up and not refused, whatever its last attempt came to. */
    private static boolean linkSetUp(Context c) {
        return debuggingOn(c) && Prefs.adbEnabled(c) && Prefs.tunnelEnabled(c) && AdbCrypto.hasKey(c)
                && !AdbBridge.keyRefused() && !AdbBridge.selfRefused();
    }

    static boolean debuggingOn(Context c) {
        try {
            return Settings.Global.getInt(c.getContentResolver(), Settings.Global.ADB_ENABLED, 0) == 1;
        } catch (Throwable t) { return false; }
    }

    /** The name an app is listed under: its own, or Prime Video's for either half of it. */
    static String root(String pkg) {
        for (int i = 0; i < PRIME.length; i++) if (PRIME[i].equals(pkg)) return PRIME[0];
        return pkg;
    }

    private static String[] group(String root) {
        return PRIME[0].equals(root) ? PRIME : new String[]{ root };
    }

    /**
     * A TV app that loses nothing by being closed. Left out: this app, home screens, system
     * and Amazon apps other than the video ones above, games, and anything the TV may be
     * relying on while it is not on screen (a VPN, a keyboard, an accessibility service).
     */
    static boolean closable(Context c, String pkg) {
        if (pkg == null || !pkg.matches("[A-Za-z0-9_]+(\\.[A-Za-z0-9_]+)+")) return false;
        if (c.getPackageName().equals(pkg) || AppModel.AMAZON_LAUNCHER.equals(pkg)) return false;
        PackageManager pm = c.getPackageManager();
        ApplicationInfo ai;
        try { ai = pm.getApplicationInfo(pkg, 0); } catch (Throwable t) { return false; }
        if (PRIME[0].equals(root(pkg)) || NETFLIX.equals(pkg) || pkg.startsWith(YOUTUBE)) return true;
        if ((ai.flags & ApplicationInfo.FLAG_SYSTEM) != 0 || pkg.startsWith("com.amazon.")) return false;
        if ((ai.flags & ApplicationInfo.FLAG_IS_GAME) != 0) return false;
        if (Build.VERSION.SDK_INT >= 26 && ai.category == ApplicationInfo.CATEGORY_GAME) return false;
        if (pm.resolveActivity(new Intent(Intent.ACTION_MAIN)
                .addCategory(Intent.CATEGORY_LEANBACK_LAUNCHER).setPackage(pkg), 0) == null) return false;
        if (pm.resolveActivity(new Intent(Intent.ACTION_MAIN)
                .addCategory(Intent.CATEGORY_HOME).setPackage(pkg), 0) != null) return false;
        return !offers(pm, pkg, "android.net.VpnService")
                && !offers(pm, pkg, "android.view.InputMethod")
                && !offers(pm, pkg, "android.accessibilityservice.AccessibilityService");
    }

    private static boolean offers(PackageManager pm, String pkg, String action) {
        try {
            List<?> l = pm.queryIntentServices(new Intent(action).setPackage(pkg), 0);
            return l != null && !l.isEmpty();
        } catch (Throwable t) { return true; }     // cannot tell: leave the app alone
    }

    /** The apps the option covers, as home screen items, each once. */
    static List<AppModel.Item> candidates(Context c) {
        List<AppModel.Item> out = new ArrayList<AppModel.Item>();
        Set<String> seen = new LinkedHashSet<String>();
        List<AppModel.Item> all = AppModel.allItems();
        for (int i = 0; i < all.size(); i++) {
            AppModel.Item it = all.get(i);
            if (it.type != AppModel.TYPE_APP || !closable(c, it.pkg)) continue;
            if (seen.add(root(it.pkg))) out.add(it);
        }
        return out;
    }
}
