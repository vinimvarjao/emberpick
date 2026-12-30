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
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.media.AudioManager;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.util.Log;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.File;
import java.io.IOException;
import java.text.Normalizer;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.Iterator;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ExecutorService;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * "Continue watching": what each profile is in the middle of, for a row of the home screen.
 *
 * What is being watched is known in two ways. A title opened from Emberpick is known exactly,
 * and counts once its app has been playing for a few minutes. A title started inside an app is
 * known only if the user switched that on: the app's media session, where it says what it plays,
 * is then read (SessionAccess). Window contents and notifications are never read. An app that names no title there is simply not recognised.
 *
 * Kept in a preference file of its own, on the TV only: it is not part of the settings backup,
 * which other apps can read.
 *
 * Main thread only, except where noted.
 */
final class Watching {

    private static final String TAG = "Emberpick", FILE = "watching", K_DATA = "data";
    /** What an item of the row carries in cls, to tell it from the same title in another row. */
    static final String ROW = "watching";

    private static final long TICK_MS = 60000L;
    /** Minutes of playback before a title counts as being watched, not just tried or previewed. */
    private static final int MIN_OPENED = 5, MIN_NAMED = 3;
    /** How much of a film is the film; the rest is credits. */
    private static final float END = 0.88f;
    /** A series has no end we can see, so its opinion is asked once, after this many minutes. */
    private static final int SERIES_ASK_MIN = 150;
    /** A title just opened may take this long to bring its app to the front. */
    private static final long OPEN_MS = 60000L;
    private static final int KEEP = 20, ASK_TIMES = 2;
    private static final long ASK_AGAIN_MS = 12L * 3600L * 1000L, ASK_UNTIL_MS = 14L * 24L * 3600L * 1000L;

    private static final Handler UI = new Handler(Looper.getMainLooper());
    private static final ExecutorService WORK = Net.pool(1);

    private Watching() { }

    // ---------------------------------------------------------------- what is kept

    static final class Entry {
        String id = "", name = "", type = "movie", year = "", pkg = "", link = "";
        String[] genres = new String[0];
        /** Minutes: seen so far, where the player is (0 unknown), and the film's length (0 unknown). */
        int seen, pos, length;
        long at;
        /** Finished: out of the row, and kept only until its opinion was asked. */
        boolean done;
        /** Whether an opinion is wanted, how often it was asked, and when. */
        boolean ask;
        int asked;
        long askedAt;

        boolean series() { return "series".equals(type); }

        /** How far into a film, 0 to 1; 0 when it is not known. */
        float progress() {
            return series() || length <= 0 ? 0f : Math.min(1f, (pos > 0 ? pos : seen) / (float) length);
        }

        Cinemeta.Title title() {
            Cinemeta.Title t = new Cinemeta.Title();
            t.id = id;
            t.name = name;
            t.type = type;
            t.year = year;
            t.genres = genres;
            t.poster = "https://images.metahub.space/poster/small/" + id + "/img";
            return t;
        }

        JSONObject json() throws org.json.JSONException {
            JSONArray g = new JSONArray();
            for (String s : genres) g.put(s);
            return new JSONObject().put("n", name).put("t", type).put("y", year).put("g", g)
                    .put("pkg", pkg).put("url", link).put("seen", seen).put("pos", pos).put("len", length)
                    .put("at", at).put("done", done).put("ask", ask).put("asked", asked).put("askedAt", askedAt);
        }

        static Entry of(String id, JSONObject o) {
            Entry e = new Entry();
            e.id = id;
            e.name = o.optString("n");
            e.type = o.optString("t", "movie");
            e.year = o.optString("y");
            JSONArray g = o.optJSONArray("g");
            e.genres = new String[g == null ? 0 : g.length()];
            for (int i = 0; i < e.genres.length; i++) e.genres[i] = g.optString(i);
            e.pkg = o.optString("pkg");
            e.link = o.optString("url");
            e.seen = o.optInt("seen");
            e.pos = o.optInt("pos");
            e.length = o.optInt("len");
            e.at = o.optLong("at");
            e.done = o.optBoolean("done");
            e.ask = o.optBoolean("ask");
            e.asked = o.optInt("asked");
            e.askedAt = o.optLong("askedAt");
            return e;
        }
    }

    private static JSONObject data;

    private static SharedPreferences sp(Context c) {
        return c.getSharedPreferences(FILE, Context.MODE_PRIVATE);
    }

    private static JSONObject root(Context c) {
        if (data == null) {
            try { data = new JSONObject(sp(c).getString(K_DATA, "{}")); }
            catch (Exception e) { data = new JSONObject(); }
        }
        return data;
    }

    private static void save(Context c) {
        sp(c).edit().putString(K_DATA, root(c).toString()).apply();
    }

    private static Entry get(Context c, String profile, String id) {
        JSONObject p = root(c).optJSONObject(profile);
        JSONObject o = p == null ? null : p.optJSONObject(id);
        return o == null ? null : Entry.of(id, o);
    }

    private static void put(Context c, String profile, Entry e) {
        try {
            JSONObject p = root(c).optJSONObject(profile);
            if (p == null) root(c).put(profile, p = new JSONObject());
            p.put(e.id, e.json());
            List<Entry> all = all(c, profile);
            // The one just written stays, even when a moved title is older than all the rest.
            for (int i = all.size() - 1, extra = all.size() - KEEP; i >= 0 && extra > 0; i--) {
                if (!all.get(i).id.equals(e.id)) { p.remove(all.get(i).id); extra--; }
            }
        } catch (Exception ignored) { }
        save(c);
    }

    /** Everything kept for a profile, the last watched first. */
    private static List<Entry> all(Context c, String profile) {
        List<Entry> out = new ArrayList<Entry>();
        JSONObject p = root(c).optJSONObject(profile);
        if (p == null) return out;
        for (Iterator<String> it = p.keys(); it.hasNext(); ) {
            String id = it.next();
            JSONObject o = p.optJSONObject(id);
            if (o != null) out.add(Entry.of(id, o));
        }
        Collections.sort(out, new Comparator<Entry>() {
            public int compare(Entry a, Entry b) { return a.at < b.at ? 1 : a.at > b.at ? -1 : 0; }
        });
        return out;
    }

    /** An entry of the selected profile that is still in the row, or null. */
    static Entry current(Context c, String id) {
        Entry e = get(c, Taste.selected(c), id);
        return e == null || e.done ? null : e;
    }

    static void remove(Context c, String profile, String id) {
        JSONObject p = root(c).optJSONObject(profile);
        if (p == null || p.remove(id) == null) return;
        // Not counted again until it is opened again.
        if (id.equals(curId()) && profile.equals(curProfile)) cur = null;
        save(c);
    }

    /** A profile was removed: what it was watching goes with it. */
    static void drop(Context c, String profile) {
        root(c).remove(profile);
        save(c);
        if (profile.equals(curProfile)) cur = null;
    }

    /** Gives a title to another profile, with where it stands. */
    static void move(Context c, String from, String to, String id) {
        Entry e = get(c, from, id);
        if (e == null || from.equals(to)) return;
        Entry there = get(c, to, id);
        if (there != null && !there.done) {
            e.seen = Math.max(e.seen, there.seen);
            e.pos = Math.max(e.pos, there.pos);
            e.at = Math.max(e.at, there.at);
        }
        remove(c, from, id);
        put(c, to, e);
    }

    /** The user says it is over: it leaves the row, and the opinion is asked by the caller. */
    static void finish(Context c, String profile, String id) {
        Entry e = get(c, profile, id);
        if (e == null) return;
        remove(c, profile, id);
        e.done = true;
        e.ask = true;
        put(c, profile, e);
    }

    // ---------------------------------------------------------------- the opinion

    /** A title whose opinion is due from the selected profile, or null. */
    static Entry due(Context c) {
        String prof = Taste.selected(c);
        long now = System.currentTimeMillis();
        for (Entry e : all(c, prof)) {
            if (!e.ask) continue;
            boolean judged = judged(c, prof, e.id);
            if (judged || e.asked >= ASK_TIMES && now - e.askedAt > ASK_AGAIN_MS || now - e.at > ASK_UNTIL_MS) {
                answered(c, prof, e.id);
                continue;
            }
            if (e.asked < ASK_TIMES && now - e.askedAt > ASK_AGAIN_MS) return e;
        }
        return null;
    }

    private static boolean judged(Context c, String profile, String id) {
        int v = Taste.vote(c, profile, id);
        return v == Taste.LOVE || v == Taste.LIKE || v == Taste.NO;
    }

    /** The question is on the screen. */
    static void asked(Context c, String profile, String id) {
        Entry e = get(c, profile, id);
        if (e == null) return;
        e.asked++;
        e.askedAt = System.currentTimeMillis();
        put(c, profile, e);
    }

    /** Answered, or not worth asking: not asked again. A finished title has no more use. */
    static void answered(Context c, String profile, String id) {
        Entry e = get(c, profile, id);
        if (e == null) return;
        if (e.done) { remove(c, profile, id); return; }
        e.ask = false;
        e.asked = ASK_TIMES;
        put(c, profile, e);
    }

    // ---------------------------------------------------------------- the row

    /** The row's tiles, at most max; none while the row is switched off. */
    static List<AppModel.Item> items(final Context c, int w, int h, int max, final Runnable onNew) {
        List<AppModel.Item> out = new ArrayList<AppModel.Item>();
        if (!Prefs.watching(c)) return out;
        Where.load(c);
        List<Cinemeta.Title> missing = new ArrayList<Cinemeta.Title>();
        for (Entry e : all(c, Taste.selected(c))) {
            if (out.size() >= max) break;
            if (e.done) continue;
            File img = Backdrops.file(c, e.id);
            Bitmap tile = null;
            if (img.isFile()) {
                Bitmap src = Recs.decode(img, w);
                if (src != null) tile = Recs.composeFrom(c, src, null, w, h);
            }
            Where.Info info = Where.cachedInfo(e.id);
            if (tile == null || info == null) missing.add(e.title());
            if (tile == null) tile = Recs.plainTile(c, null, w, h);
            if (tile != null && e.progress() > 0f) bar(c, tile, e.progress());
            AppModel.Item it = new AppModel.Item();
            it.type = AppModel.TYPE_TITLE;
            it.pkg = e.id;
            it.cls = ROW;
            it.label = info != null && !info.title.isEmpty() ? info.title : e.name;
            it.banner = tile;
            out.add(it);
        }
        if (!missing.isEmpty()) Lists.complete(c, missing, onNew);
        return out;
    }

    /** How far the film is, as a line along the foot of its picture. */
    private static void bar(Context c, Bitmap tile, float part) {
        Canvas cv = new Canvas(tile);
        int pad = AppModel.dp(c, 10), high = Math.max(2, AppModel.dp(c, 3));
        float top = tile.getHeight() - pad, right = tile.getWidth() - pad;
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        p.setColor(0x99000000);
        cv.drawRoundRect(pad, top, right, top + high, high, high, p);
        p.setColor(Theme.ACCENT);
        cv.drawRoundRect(pad, top, pad + (right - pad) * part, top + high, high, high, p);
    }

    static boolean inRow(AppModel.Item it) {
        return it.type == AppModel.TYPE_TITLE && ROW.equals(it.cls);
    }

    /**
     * Whether a press goes to the app, rather than to the title's page here. Crunchyroll also
     * without a link: the app keeps its own place in a series, and the page might offer another.
     */
    static boolean direct(Context c, String id) {
        Entry e = current(c, id);
        return e != null && (!e.link.isEmpty() || e.pkg.equals("com.crunchyroll.crunchyroid"))
                && Where.installed(c, e.pkg);
    }

    static void resume(Context c, String id) {
        Entry e = current(c, id);
        if (e != null) DiscoverPanel.launch(c, e.pkg, appName(c, e.pkg), e.link, e.title());
    }

    static String appName(Context c, String pkg) {
        for (String[] s : Where.SERVICES) if (s[2].equals(pkg)) return s[1];
        if (Where.STREMIO_PKG.equals(pkg)) return "Stremio";
        try {
            PackageManager pm = c.getPackageManager();
            return pm.getApplicationLabel(pm.getApplicationInfo(pkg, 0)).toString();
        } catch (Exception e) { return ""; }
    }

    // ---------------------------------------------------------------- noticing

    /** The title taken to be playing in the app in front, null when nothing is known. */
    private static Cinemeta.Title cur;
    private static String curPkg = "", curLink = "", curProfile = "";
    private static int curMinutes, curLength;
    /** The title came from the app's media session, not from what was opened here. */
    private static boolean curNamed;
    private static long openedAt;
    private static boolean front;
    /** Changes with every app that comes to the front, so a late answer is dropped. */
    private static int visit;
    private static Context app;

    private static String curId() { return cur == null ? "" : cur.id; }

    private static final Runnable TICK = new Runnable() {
        public void run() { tick(); }
    };

    /** A title was opened in an app from one of our pages. A trailer is not one. */
    static void opened(Context c, String pkg, String link, Cinemeta.Title t) {
        if (!Prefs.watching(c) || !video(pkg)) return;
        front = false;
        start(c, pkg);
        cur = t;
        curLink = link == null ? "" : link;
        openedAt = SystemClock.elapsedRealtime();
    }

    private static void start(Context c, String pkg) {
        app = c.getApplicationContext();
        visit++;
        cur = null;
        curNamed = false;
        curLink = "";
        curPkg = AppCloser.root(pkg);
        curProfile = Taste.selected(c);
        curMinutes = curLength = 0;
        openedAt = 0L;
        UI.removeCallbacks(TICK);
    }

    /** An app window came to the front (HomeRedirectService). */
    static void appInFront(Context c, String pkg) {
        if (!AppModel.hasApp(pkg) && !video(pkg)) return;     // a dialog or the keyboard
        String root = AppCloser.root(pkg);
        if (front && root.equals(curPkg)) return;
        boolean awaited = !front && root.equals(curPkg) && openedAt != 0L
                && SystemClock.elapsedRealtime() - openedAt < OPEN_MS;
        if (!awaited) start(c, pkg);
        front = Prefs.watching(c) && video(pkg);
        UI.removeCallbacks(TICK);
        if (front) UI.postDelayed(TICK, TICK_MS);
    }

    /** The home screen is in front (MainActivity.onResume). */
    static void homeInFront() {
        if (!front) return;
        front = false;
        visit++;
        cur = null;
        openedAt = 0L;
        UI.removeCallbacks(TICK);
    }

    /** The apps films and series are watched in; music and YouTube are left alone. */
    private static boolean video(String pkg) {
        String root = AppCloser.root(pkg);
        if (Where.STREMIO_PKG.equals(root)) return true;
        for (String[] s : Where.SERVICES) if (AppCloser.root(s[2]).equals(root)) return true;
        return false;
    }

    private static void tick() {
        final Context c = app;
        if (!front || c == null || !Prefs.watching(c)) return;
        UI.postDelayed(TICK, TICK_MS);
        final boolean sound = sound(c);
        final String pkg = curPkg;
        final int v = visit;
        final Cinemeta.Title known = cur;
        final boolean named = namesOn(c);
        if (!named && known == null) return;
        WORK.execute(new Runnable() {
            public void run() {
                // Asked again: it may have been switched off while this waited.
                final SessionAccess.Play play = named && namesOn(c) ? SessionAccess.of(c, pkg) : null;
                Found f = null;
                if (play != null && play.playing) {
                    try { f = resolve(c, play, pkg, known); }
                    catch (Exception e) { Log.i(TAG, "watching: lookup failed, " + e.getMessage()); }
                }
                int len = 0;
                if (f == null && known != null) len = length(known);
                final Found found = f;
                final int length = len;
                UI.post(new Runnable() {
                    public void run() {
                        if (front && visit == v && Prefs.watching(c) && (!named || namesOn(c))) {
                            heard(c, play, found, sound, length);
                        }
                    }
                });
            }
        });
    }

    /** One minute of the app in front: counts it for the title playing, if there is one. */
    private static void heard(Context c, SessionAccess.Play play, Found found, boolean sound, int length) {
        // The session knows better than the sound whether the film is paused.
        if (play != null ? !play.playing : !sound) return;
        if (found != null && !found.title.id.equals(curId())) {
            cur = found.title;
            curNamed = true;
            curLink = found.link;
            curMinutes = 0;
            curLength = found.length;
        } else if (found != null) {
            curNamed = true;
            if (curLength == 0) curLength = found.length;
            if (curLink.isEmpty()) curLink = found.link;
        }
        if (play != null && play.duration > 0) curLength = (int) (play.duration / 60000L);
        if (curLength == 0) curLength = length;
        // A link to one episode of a series would open the wrong one, and Crunchyroll ignores the
        // episode id its session names. With no link, the tile opens the title's page here.
        if (cur != null && cur.series() && curLink.startsWith("crunchyroll://watch/")) curLink = "";
        if (cur == null || !Taste.ids(c).contains(curProfile)) return;
        curMinutes++;
        Entry e = get(c, curProfile, cur.id);
        boolean fresh = e == null || e.done;
        if (curMinutes < (curNamed ? MIN_NAMED : MIN_OPENED)) return;
        boolean first = curMinutes == (curNamed ? MIN_NAMED : MIN_OPENED);
        if (fresh) {
            // Out of the row, or done, while it plays on: only a new start brings it back.
            if (!first) return;
            e = new Entry();
            e.id = cur.id;
        }
        int shown = (int) (e.progress() * 20);
        e.name = cur.name;
        e.type = cur.type;
        e.year = cur.year;
        e.genres = cur.genres;
        e.pkg = playerPkg(curPkg);
        if (!curLink.isEmpty() || first) e.link = curLink;
        e.seen += first ? curMinutes : 1;
        e.pos = !e.series() && curNamed && play != null ? (int) (play.position / 60000L) : 0;
        e.length = curLength > 0 ? curLength : e.length;
        e.at = System.currentTimeMillis();
        if (!e.series() && e.progress() >= END) {
            e.done = true;
            e.ask = !judged(c, curProfile, e.id);
        } else if (e.series() && e.seen >= SERIES_ASK_MIN && e.asked == 0) {
            e.ask = !judged(c, curProfile, e.id);
        }
        put(c, curProfile, e);
        // Nothing left to ask: a finished title has no more use.
        if (e.done && !e.ask) remove(c, curProfile, e.id);
        if (first || e.done) Log.i(TAG, "watching: " + (e.done ? "finished " : "noted ") + e.id);
        // Drawn again when the home screen next comes up, if the row would look any different.
        if (first || e.done || (int) (e.progress() * 20) != shown) HomeGrid.outOfDate();
    }

    /** The package a link opens with, for either half of Prime Video. */
    private static String playerPkg(String root) {
        for (String[] s : Where.SERVICES) if (AppCloser.root(s[2]).equals(root)) return s[2];
        return root;
    }

    private static boolean sound(Context c) {
        try {
            AudioManager am = (AudioManager) c.getSystemService(Context.AUDIO_SERVICE);
            return am != null && am.isMusicActive();
        } catch (Throwable t) { return false; }
    }


    /** Whether titles started inside the apps are recognised: asked for, and allowed. */
    static boolean namesOn(Context c) { return Prefs.watchingNames(c) && SessionAccess.allowed(c); }

    // ---------------------------------------------------------------- from a name to a title

    private static final class Found {
        Cinemeta.Title title;
        String link = "";
        int length;
    }

    /** What each text was found to be; a null value is a text that names no title. Worker only. */
    private static final Map<String, Found> KNOWN = new HashMap<String, Found>();

    /** "Name - S1 E2", "Name: Temporada 1", "Name T1:E2": what follows the name of a series. */
    private static final Pattern EPISODE = Pattern.compile("[\\s\\-–—:|,(]*\\b(?:[st]\\d{1,2}\\s*[:.,]?\\s*(?:e|ep)\\.?\\s*\\d+"
            + "|(?:season|temporada|temp\\.?|staffel|saison|episode|epis[oó]dio|folge|ep\\.?)\\s*\\d+).*$",
            Pattern.CASE_INSENSITIVE);

    static String norm(String s) {
        return Normalizer.normalize(s, Normalizer.Form.NFD).replaceAll("\\p{M}+", "")
                .toLowerCase(Locale.ROOT).replaceAll("[^\\p{L}\\p{N}]+", " ").trim();
    }

    /** The names worth looking up, without season and episode. */
    static List<String> names(List<String> texts) {
        Set<String> out = new LinkedHashSet<String>();
        for (String s : texts) {
            String name = EPISODE.matcher(s).replaceFirst("").trim();
            if (name.length() >= 2 && name.length() <= 90) out.add(name);
        }
        return new ArrayList<String>(out);
    }

    /** Worker only. Throws when the services could not be asked, so it is tried again. */
    private static Found resolve(Context c, SessionAccess.Play play, String root, Cinemeta.Title known) throws IOException {
        if (play.texts.isEmpty()) return null;
        String key = root + "|" + play.texts;
        if (KNOWN.containsKey(key)) return KNOWN.get(key);
        List<String> names = names(play.texts);
        Cinemeta.Title hit = null;
        String app = norm(appName(c, playerPkg(root)));
        // What was opened here is the likeliest, and needs nobody to be asked.
        if (known != null) {
            Where.Info i = Where.cachedInfo(known.id);
            for (String n : names) {
                if (norm(n).equals(norm(known.name)) || i != null && norm(n).equals(norm(i.title))) hit = known;
            }
        }
        for (int i = 0; hit == null || !hit.series() && hit != known; i++) {
            if (i >= names.size()) break;
            if (norm(names.get(i)).isEmpty() || norm(names.get(i)).equals(app)) continue;
            Cinemeta.Title t = byName(names.get(i));
            // An episode's name can be a film's too: a series among the names comes first.
            if (t != null && (hit == null || t.series())) hit = t;
        }
        Found f = null;
        if (hit != null) {
            f = new Found();
            // A search answers without genres or length, and a rating with no genres teaches nothing.
            if (hit.genres.length == 0 || !hit.series() && hit.runtime.isEmpty()) hit = Cinemeta.meta(hit.type, hit.id);
            f.title = hit;
            f.length = length(hit);
            if (root.equals(Where.STREMIO_PKG)) {
                f.link = Where.stremioLink(hit);
            } else {
                boolean has = false;
                for (Where.Offer o : Where.lookup(c, hit.id, hit.name).offers) {
                    if (AppCloser.root(o.pkg).equals(root)) { f.link = o.url; has = true; break; }
                }
                // Some apps name the episode, which can also be the name of a film: a title the
                // app does not have is not what it is playing.
                if (!has && hit != known) f = null;
            }
        }
        if (KNOWN.size() > 60) KNOWN.clear();
        KNOWN.put(key, f);
        return f;
    }

    /** The title with exactly this name, in English or in the language the services answer in. */
    private static Cinemeta.Title byName(String name) throws IOException {
        String want = norm(name);
        for (Cinemeta.Title t : Cinemeta.search(name)) if (norm(t.name).equals(want)) return t;
        if (Where.justWatchOff()) return null;
        String[] id = Where.idOf(name);
        return id == null ? null : Cinemeta.meta(id[1], id[0]);
    }

    private static final Map<String, Integer> LENGTHS = new HashMap<String, Integer>();

    /** A film's length in minutes, 0 when nobody says or for a series. Worker only. */
    private static int length(Cinemeta.Title t) {
        if (t.series()) return 0;
        Integer had = LENGTHS.get(t.id);
        if (had != null) return had;
        int min = minutes(t.runtime);
        if (min == 0) {
            try { min = minutes(Cinemeta.meta(t.type, t.id).runtime); } catch (Exception e) { return 0; }
        }
        LENGTHS.put(t.id, min);
        return min;
    }

    /** "142 min" or "2h 22min" in minutes. */
    static int minutes(String s) {
        Matcher m = Pattern.compile("(?:(\\d+)\\s*h)?\\s*(?:(\\d+)\\s*(?:m|$))?").matcher(s.trim());
        if (!m.lookingAt()) return 0;
        int h = m.group(1) == null ? 0 : Integer.parseInt(m.group(1));
        int n = m.group(2) == null ? 0 : Integer.parseInt(m.group(2));
        return Math.min(600, h * 60 + n);
    }

    // ---------------------------------------------------------------- pages

    /** Menu on a tile of the row. */
    static void showMenu(final Context c, final SettingsPanel.Host host, final Entry e) {
        final String prof = Taste.selected(c);
        final Cinemeta.Title t = e.title();
        Panel p = new Panel(c, DiscoverPanel.shownName(t), DiscoverPanel.name(c, prof), Panel.SHEET);
        p.addRow(c.getString(R.string.cw_page), "", new Runnable() {
            public void run() { host.closePanel(); DiscoverPanel.showTitle(c, host, t); }
        }).opens();
        if (Taste.ids(c).size() > 1) {
            p.addRow(c.getString(R.string.cw_move), "", new Runnable() {
                public void run() { host.showPanel(movePanel(c, host, prof, t).root); }
            }).opens().setHelp(c.getString(R.string.cw_move_help));
        }
        p.addRow(c.getString(R.string.cw_finished), "", new Runnable() {
            public void run() {
                finish(c, prof, t.id);
                host.closePanel();
                host.rebuildGrid();
                Entry now = get(c, prof, t.id);
                if (now != null && !judged(c, prof, t.id)) showAsk(c, host, now);
                else answered(c, prof, t.id);
            }
        }).setHelp(c.getString(R.string.cw_finished_help));
        p.addRow(c.getString(R.string.cw_remove), "", new Runnable() {
            public void run() {
                remove(c, prof, t.id);
                host.closePanel();
                host.rebuildGrid();
            }
        }).setHelp(c.getString(R.string.cw_remove_help));
        p.addRow(c.getString(R.string.set_close), "", new Runnable() {
            public void run() { host.closePanel(); }
        });
        host.showPanel(p.root);
    }

    private static Panel movePanel(final Context c, final SettingsPanel.Host host, final String from,
                                   final Cinemeta.Title t) {
        Panel p = new Panel(c, c.getString(R.string.cw_move), DiscoverPanel.shownName(t), Panel.SHEET);
        for (final String to : Taste.ids(c)) {
            if (to.equals(from)) continue;
            p.addRow(DiscoverPanel.name(c, to), "", new Runnable() {
                public void run() {
                    move(c, from, to, t.id);
                    host.closePanel();
                    host.closePanel();
                    host.rebuildGrid();
                    Notice.show(c, c.getString(R.string.cw_moved, DiscoverPanel.shownName(t),
                            DiscoverPanel.name(c, to)), false);
                }
            });
        }
        p.addRow(c.getString(R.string.set_back), "", new Runnable() {
            public void run() { host.closePanel(); }
        });
        return p;
    }

    /**
     * "What did you think of it?", for the profile that watched. The first row changes nothing,
     * so an OK pressed as the question comes up rates nothing.
     */
    static void showAsk(final Context c, final SettingsPanel.Host host, final Entry e) {
        final String prof = Taste.selected(c);
        final Cinemeta.Title t = e.title();
        asked(c, prof, e.id);
        Panel p = new Panel(c, c.getString(e.done ? R.string.cw_ask : R.string.cw_ask_series, DiscoverPanel.shownName(t)),
                c.getString(R.string.cw_ask_sub, DiscoverPanel.name(c, prof)), Panel.SHEET);
        p.addRow(c.getString(R.string.cw_ask_later), "", new Runnable() {
            public void run() { host.closePanel(); }
        });
        int[] marks = e.done ? new int[] { Taste.LOVE, Taste.LIKE, Taste.NO, Taste.WATCHED }
                : new int[] { Taste.LOVE, Taste.LIKE, Taste.NO };
        for (final int mark : marks) {
            p.addRow(DiscoverPanel.ratingLabel(c, mark), "", new Runnable() {
                public void run() {
                    Taste.rate(c, prof, t, mark);
                    answered(c, prof, t.id);
                    host.closePanel();
                }
            });
        }
        p.addRow(c.getString(R.string.cw_ask_never), "", new Runnable() {
            public void run() { answered(c, prof, t.id); host.closePanel(); }
        });
        host.showPanel(p.root);
    }

    // ---------------------------------------------------------------- settings

    static String namesLabel(Context c) {
        return c.getString(!Prefs.watchingNames(c) ? R.string.dc_off : SessionAccess.allowed(c) ? R.string.dc_on : R.string.ac_needs_setup);
    }

    /** The permission was asked for and the answer has not come. */
    private static boolean granting;
    /** Spaces the tries out, or a link that keeps failing would raise the VPN on every visit. */
    private static final long LEFTOVER_MS = 5 * 60_000L;
    private static long leftoverAt;

    /**
     * Takes back a permission that outlived the switch: the revocation waits in a queue that
     * later work on the link empties.
     */
    static void revokeLeftover(final Context c) {
        if (Prefs.watchingNames(c) || !SessionAccess.allowed(c)) return;
        long now = SystemClock.elapsedRealtime();
        if (leftoverAt != 0L && now - leftoverAt < LEFTOVER_MS) return;
        AdbBridge.init(c);
        if (!AppCloser.linkReady(c)) return;
        leftoverAt = now;
        AdbBridge.runQuiet(new String[] { SessionAccess.disallowCommand(c) }, new AdbBridge.Guard() {
            public boolean wanted(int i) { return !Prefs.watchingNames(c); }
        }, null);
    }

    /** Switches recognition off and gives the permission back, when the link can do that. */
    static void stopNames(Context c) {
        Prefs.setWatchingNames(c, false);
        leftoverAt = 0L;
        if (!SessionAccess.allowed(c)) return;
        AdbBridge.init(c);
        if (AppCloser.linkReady(c)) AdbBridge.runRetry(new String[] { SessionAccess.disallowCommand(c) }, null);
    }

    /** Switches recognition inside the apps on or off; the first time, asks the TV for the permission. */
    static void toggleNames(final Context c, final Runnable after) {
        // A second OK while the grant waits takes the first one back.
        boolean on = !namesOn(c) && !(granting && Prefs.watchingNames(c));
        if (!on) { stopNames(c); after.run(); return; }
        Prefs.setWatchingNames(c, true);
        after.run();
        if (SessionAccess.allowed(c)) return;
        AdbBridge.init(c);
        if (!AppCloser.linkReady(c)) { Notice.show(c, R.string.cw_names_link, true); return; }
        granting = true;
        AdbBridge.runRetry(new String[] { SessionAccess.allowCommand(c) }, new AdbBridge.Callback() {
            public void onDone(boolean ok, String out) {
                granting = false;
                // Switched off while this waited: what was just granted goes back.
                if (!Prefs.watchingNames(c)) stopNames(c);
                else if (!SessionAccess.allowed(c)) Notice.show(c, R.string.cw_names_link, true);
                after.run();
            }
        });
    }
}
