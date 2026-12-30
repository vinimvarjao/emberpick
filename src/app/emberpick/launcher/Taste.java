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

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Random;

/**
 * Who is watching and what each person likes: a profile for each person at home, and "Juntos"
 * (everyone) once there are two. A rating is Loved it, Liked it or Not for me; what a person likes is
 * worked out from the genres of what they rated, and candidates are ordered by it.
 *
 * Everything is a few kilobytes of JSON in the "taste" preference file, which Backup saves
 * with the rest. The ratings stay on the TV; ForYou asks TMDB about the titles rated, not how.
 *
 * The idea (per-person ratings, a taste per genre, and a "together" view that avoids what
 * either dislikes) follows Pixel-TV's ViewerProfiles (MIT); the scoring here is simpler.
 */
final class Taste {

    static final String VINI = "vini", LENA = "lena", BOTH = "juntos";
    /** The most people one TV keeps. */
    static final int MAX_PEOPLE = 6;
    /** The faces a profile can wear; MakeAvatars draws one of each. */
    static final String[] FACES = { "cat", "poodle", "fox", "panda", "frog", "bear", "bunny", "penguin" };
    /** WATCHED is a title seen but not judged: it leaves the picks and counts for no taste. */
    static final int LOVE = 3, LIKE = 2, NO = 1, WATCHED = 4;

    private static final String FILE = "taste", K_PROFILE = "profile", K_DATA = "data";
    private static final String[] DEFAULT_GENRES = { "Drama", "Comedy", "Action", "Thriller", "Sci-Fi", "Animation" };

    private Taste() { }

    static final class Vote {
        String id, name, type, year;
        String[] genres;
        int rating;
        long at;
    }

    private static JSONObject data;
    private static JSONObject laterData;
    private static boolean changed;

    /** Whether a rating changed since last asked, so the home screen can redraw its row. */
    static synchronized boolean consumeChanged() {
        boolean c = changed;
        changed = false;
        return c;
    }

    private static SharedPreferences sp(Context c) {
        return c.getSharedPreferences(FILE, Context.MODE_PRIVATE);
    }

    private static synchronized JSONObject root(Context c) {
        if (data == null) {
            String raw = sp(c).getString(K_DATA, "{}");
            try { data = new JSONObject(raw); }
            catch (Exception e) {
                // Kept aside before starting again, so a damaged file is not lost by the next save.
                sp(c).edit().putString("data_corrupt", raw).commit();
                data = new JSONObject();
            }
        }
        return data;
    }

    private static JSONObject of(Context c, String profile) {
        JSONObject r = root(c);
        JSONObject p = r.optJSONObject(profile);
        if (p == null) {
            p = new JSONObject();
            try { r.put(profile, p); } catch (Exception ignored) { }
        }
        return p;
    }

    private static void save(Context c) {
        sp(c).edit().putString(K_DATA, root(c).toString()).commit();
    }

    /** Forget what was read, so a restore from backup is picked up. */
    static synchronized void reload() { data = null; laterData = null; people = null; }

    // ------------------------------------------------------------------ who

    static final class Person {
        final String id;
        /** Empty for the first profile of a new install, which is named in the TV's language. */
        String name;
        String face;
        Person(String id, String name, String face) { this.id = id; this.name = name; this.face = face; }
    }

    private static List<Person> people;

    static synchronized List<Person> people(Context c) {
        if (people != null) return people;
        people = new ArrayList<Person>();
        try {
            JSONArray a = new JSONArray(sp(c).getString("people", "[]"));
            for (int i = 0; i < a.length(); i++) {
                JSONObject o = a.getJSONObject(i);
                people.add(new Person(o.getString("id"), o.optString("name"), o.optString("face")));
            }
        } catch (Exception ignored) { }
        if (people.isEmpty()) {
            // Profiles were once fixed: an install from then keeps the two it had, and their ratings.
            if (hadFixedProfiles(c)) {
                people.add(new Person(VINI, "Vini", "cat"));
                people.add(new Person(LENA, "Lena", "poodle"));
            } else {
                people.add(new Person("p1", "", "cat"));
            }
            savePeople(c);
        }
        return people;
    }

    private static boolean hadFixedProfiles(Context c) {
        if (sp(c).contains(K_DATA) || sp(c).contains(K_PROFILE) || sp(c).contains(K_LATER)) return true;
        try {
            android.content.pm.PackageInfo me = c.getPackageManager().getPackageInfo(c.getPackageName(), 0);
            return me.firstInstallTime != me.lastUpdateTime;
        } catch (Throwable t) { return false; }
    }

    private static void savePeople(Context c) {
        JSONArray a = new JSONArray();
        for (Person p : people) {
            try { a.put(new JSONObject().put("id", p.id).put("name", p.name).put("face", p.face)); }
            catch (Exception ignored) { }
        }
        sp(c).edit().putString("people", a.toString()).commit();
    }

    static synchronized Person person(Context c, String id) {
        for (Person p : people(c)) if (p.id.equals(id)) return p;
        return null;
    }

    /** Who a profile stands for: everyone for "Juntos", otherwise just that person. */
    static synchronized String[] members(Context c, String profile) {
        if (!profile.equals(BOTH)) return new String[] { profile };
        List<Person> all = people(c);
        String[] out = new String[all.size()];
        for (int i = 0; i < out.length; i++) out[i] = all.get(i).id;
        return out;
    }

    /** Every profile that can be chosen. */
    static synchronized List<String> ids(Context c) {
        List<String> out = new ArrayList<String>();
        for (Person p : people(c)) out.add(p.id);
        if (out.size() > 1) out.add(BOTH);
        return out;
    }

    static synchronized String selected(Context c) {
        List<String> all = ids(c);
        String id = sp(c).getString(K_PROFILE, "");
        return all.contains(id) ? id : all.get(0);
    }

    static synchronized void select(Context c, String id) {
        sp(c).edit().putString(K_PROFILE, id).commit();
        changed = true;
        Recs.stale(c);
    }

    /** A new profile wearing the first face nobody has; null once the TV is full. */
    static synchronized Person add(Context c, String name) {
        List<Person> all = people(c);
        if (all.size() >= MAX_PEOPLE) return null;
        String face = FACES[0];
        for (String f : FACES) {
            boolean taken = false;
            for (Person p : all) if (p.face.equals(f)) taken = true;
            if (!taken) { face = f; break; }
        }
        Person p = new Person("p" + System.currentTimeMillis(), name, face);
        all.add(p);
        savePeople(c);
        return p;
    }

    static synchronized void update(Context c, String id, String name, String face) {
        Person p = person(c, id);
        if (p == null) return;
        p.name = name;
        p.face = face;
        savePeople(c);
        changed = true;
        Recs.stale(c);
    }

    /** Removes a profile with everything it rated, saved and hid. The last one stays. */
    static synchronized void remove(Context c, String id) {
        Person p = person(c, id);
        if (p == null || people.size() < 2) return;
        people.remove(p);
        savePeople(c);
        root(c).remove(id);
        save(c);
        Watching.drop(c, id);
        laterRoot(c).remove(id);
        laterRoot(c).remove(HIDDEN + id);
        saveLater(c);
        changed = true;
        Recs.stale(c);
    }

    // ------------------------------------------------------------------ ratings

    /** A rating (LOVE, LIKE, NO) or 0. For "Juntos", a rating only when both agree. */
    static synchronized int vote(Context c, String profile, String imdb) {
        if (profile.equals(BOTH)) {
            String[] all = members(c, profile);
            int first = vote(c, all[0], imdb);
            for (String p : all) if (vote(c, p, imdb) != first) return 0;
            return first;
        }
        JSONObject v = of(c, profile).optJSONObject(imdb);
        return v == null ? 0 : v.optInt("r", 0);
    }

    /** Whether a person has watched a title: marked as watched, or rated after it. */
    static synchronized boolean seen(Context c, String profile, String id) {
        if (profile.equals(BOTH)) {
            for (String p : members(c, profile)) if (!seen(c, p, id)) return false;
            return true;
        }
        JSONObject v = of(c, profile).optJSONObject(id);
        return v != null && (v.optInt("r", 0) == WATCHED || v.optInt("s", 0) == 1);
    }

    /**
     * Rates a title for a person ("Juntos" rates for both); 0 removes the rating. "Juntos" never
     * overwrites a different rating either one already gave, and clears only what both agree on.
     * "Watched" is kept beside a love, like or dislike rather than replacing it.
     */
    static synchronized void rate(Context c, String profile, Cinemeta.Title t, int rating) {
        if (profile.equals(BOTH)) {
            if (rating == 0) {
                if (vote(c, BOTH, t.id) != 0) for (String p : members(c, BOTH)) rate(c, p, t, 0);
                return;
            }
            for (String p : members(c, BOTH)) {
                int cur = vote(c, p, t.id);
                if (cur == 0 || cur == WATCHED || cur == rating || rating == WATCHED) rate(c, p, t, rating);
            }
            removeLater(c, BOTH, t.id);
            removeLater(c, HIDDEN + BOTH, t.id);
            return;
        }
        if (rating != 0) {
            removeLater(c, profile, t.id);
            removeLater(c, HIDDEN + profile, t.id);
        }
        JSONObject p = of(c, profile);
        try {
            JSONObject old = p.optJSONObject(t.id);
            int cur = old == null ? 0 : old.optInt("r", 0);
            boolean seenBefore = old != null && (cur == WATCHED || old.optInt("s", 0) == 1);
            if (rating == 0) {
                p.remove(t.id);
            } else if (rating == WATCHED && cur != 0 && cur != WATCHED) {
                // Already loved, liked or disliked: only note that it was watched.
                old.put("s", 1);
            } else {
                StringBuilder g = new StringBuilder();
                for (String s : t.genres) g.append(g.length() == 0 ? "" : "|").append(s);
                JSONObject v = new JSONObject().put("n", t.name).put("t", t.type).put("y", t.year)
                        .put("g", g.toString()).put("r", rating).put("at", System.currentTimeMillis());
                if (seenBefore && rating != WATCHED) v.put("s", 1);
                p.put(t.id, v);
            }
        } catch (Exception ignored) { }
        changed = true;
        Recs.stale(c);
        save(c);
    }

    // ------------------------------------------------------------------ watch later

    private static final String K_LATER = "later";
    /** The hidden titles of a profile are kept beside its watch-later list, under this prefix. */
    private static final String HIDDEN = "hidden:";

    private static synchronized JSONObject laterRoot(Context c) {
        if (laterData == null) {
            try { laterData = new JSONObject(sp(c).getString(K_LATER, "{}")); }
            catch (Exception e) { laterData = new JSONObject(); }
        }
        return laterData;
    }

    private static JSONObject laterOf(Context c, String profile) {
        JSONObject r = laterRoot(c);
        JSONObject p = r.optJSONObject(profile);
        if (p == null) {
            p = new JSONObject();
            try { r.put(profile, p); } catch (Exception ignored) { }
        }
        return p;
    }

    private static void saveLater(Context c) {
        sp(c).edit().putString(K_LATER, laterRoot(c).toString()).commit();
    }

    /** The last few searches, newest first. */
    static synchronized List<String> recentSearches(Context c) {
        List<String> out = new ArrayList<String>();
        try {
            JSONArray a = new JSONArray(sp(c).getString("searches", "[]"));
            for (int i = 0; i < a.length(); i++) out.add(a.getString(i));
        } catch (Exception ignored) { }
        return out;
    }

    static synchronized void addSearch(Context c, String q) {
        List<String> all = recentSearches(c);
        all.remove(q);
        all.add(0, q);
        JSONArray a = new JSONArray();
        for (int i = 0; i < all.size() && i < 5; i++) a.put(all.get(i));
        sp(c).edit().putString("searches", a.toString()).apply();
    }

    /** Whether a title is on a profile's watch-later list ("Juntos" has a list of its own). */
    static synchronized boolean isLater(Context c, String profile, String id) {
        return laterOf(c, profile).has(id);
    }

    /** Puts a title on a profile's watch-later list, or takes it off. */
    static synchronized void setLater(Context c, String profile, Cinemeta.Title t, boolean on) {
        JSONObject p = laterOf(c, profile);
        try {
            if (on) removeLater(c, HIDDEN + profile, t.id);
            if (!on) {
                p.remove(t.id);
            } else if (!p.has(t.id)) {
                StringBuilder g = new StringBuilder();
                for (String s : t.genres) g.append(g.length() == 0 ? "" : "|").append(s);
                p.put(t.id, new JSONObject().put("n", t.name).put("t", t.type).put("y", t.year)
                        .put("g", g.toString()).put("at", System.currentTimeMillis()));
            }
        } catch (Exception ignored) { }
        changed = true;
        Recs.stale(c);
        saveLater(c);
    }

    private static void removeLater(Context c, String profile, String id) {
        JSONObject p = laterOf(c, profile);
        if (p.has(id)) {
            p.remove(id);
            changed = true;
            saveLater(c);
        }
    }

    /** Whether a profile is not interested in a title: it leaves the picks and says nothing of taste. */
    static synchronized boolean isHidden(Context c, String profile, String id) {
        return isLater(c, HIDDEN + profile, id);
    }

    static synchronized void setHidden(Context c, String profile, Cinemeta.Title t, boolean on) {
        if (on) removeLater(c, profile, t.id);
        setLater(c, HIDDEN + profile, t, on);
    }

    static synchronized List<Vote> hidden(Context c, String profile) {
        return later(c, HIDDEN + profile);
    }

    /** Whether a title is no pick for a profile: rated (by either, for "Juntos") or hidden. */
    static synchronized boolean settled(Context c, String profile, String id) {
        if (isHidden(c, profile, id)) return true;
        for (String p : members(c, profile)) if (vote(c, p, id) != 0) return true;
        return false;
    }

    /** What a profile marked to watch later, newest first. */
    static synchronized List<Vote> later(Context c, String profile) {
        return readVotes(laterOf(c, profile), false);
    }

    // ------------------------------------------------------------------ rewatching

    private static boolean liked(Vote v) { return v.rating == LOVE || v.rating == LIKE; }

    /**
     * What a profile loved or liked, to watch again: loved first, and the longest ago first.
     * For "Juntos", only what both of them loved or liked, as rated by the lower of the two.
     */
    static synchronized List<Vote> rewatch(Context c, String profile) {
        List<Vote> out = new ArrayList<Vote>();
        if (profile.equals(BOTH)) {
            String[] all = members(c, profile);
            List<Vote> common = new ArrayList<Vote>();
            for (Vote v : votes(c, all[0])) if (liked(v)) common.add(v);
            for (int m = 1; m < all.length; m++) {
                Map<String, Vote> theirs = new HashMap<String, Vote>();
                for (Vote v : votes(c, all[m])) if (liked(v)) theirs.put(v.id, v);
                for (Iterator<Vote> it = common.iterator(); it.hasNext(); ) {
                    Vote v = it.next(), other = theirs.get(v.id);
                    if (other == null) { it.remove(); continue; }
                    v.rating = Math.min(v.rating, other.rating);
                    v.at = Math.max(v.at, other.at);
                }
            }
            out.addAll(common);
        } else {
            for (Vote v : votes(c, profile)) if (liked(v)) out.add(v);
        }
        Collections.sort(out, new Comparator<Vote>() {
            public int compare(Vote a, Vote b) {
                if (a.rating != b.rating) return a.rating > b.rating ? -1 : 1;
                return a.at < b.at ? -1 : a.at > b.at ? 1 : 0;
            }
        });
        return out;
    }

    /** What was loved at least minAgeMs ago, the longest ago first: worth suggesting again. */
    static synchronized List<Vote> rewatchDue(Context c, String profile, long minAgeMs) {
        long now = System.currentTimeMillis();
        List<Vote> out = new ArrayList<Vote>();
        for (Vote v : rewatch(c, profile)) if (v.rating == LOVE && now - v.at >= minAgeMs) out.add(v);
        return out;
    }

    /** Everything a person rated, newest first. */
    static synchronized List<Vote> votes(Context c, String profile) {
        return readVotes(of(c, profile), true);
    }

    private static List<Vote> readVotes(JSONObject p, boolean rated) {
        List<Vote> out = new ArrayList<Vote>();
        Iterator<String> it = p.keys();
        while (it.hasNext()) {
            String id = it.next();
            JSONObject o = p.optJSONObject(id);
            if (o == null) continue;
            Vote v = new Vote();
            v.id = id;
            v.name = o.optString("n");
            v.type = o.optString("t", "movie");
            v.year = o.optString("y");
            String g = o.optString("g");
            v.genres = g.isEmpty() ? new String[0] : g.split("\\|");
            v.rating = rated ? o.optInt("r") : 0;
            v.at = o.optLong("at");
            out.add(v);
        }
        Collections.sort(out, new Comparator<Vote>() {
            public int compare(Vote a, Vote b) { return a.at < b.at ? 1 : a.at > b.at ? -1 : 0; }
        });
        return out;
    }

    // ------------------------------------------------------------------ taste

    private static double weight(int r) { return r == LOVE ? 1.0 : r == LIKE ? 0.5 : r == WATCHED ? 0.0 : -1.0; }

    /** Per genre: the sum of what was rated, held back by how few ratings there are. */
    private static Map<String, Double> genreScores(Context c, String profile) {
        Map<String, double[]> acc = new HashMap<String, double[]>();
        for (Vote v : votes(c, profile)) {
            if (v.rating == WATCHED) continue;
            for (String g : v.genres) {
                double[] a = acc.get(g);
                if (a == null) { a = new double[2]; acc.put(g, a); }
                a[0] += weight(v.rating);
                a[1] += 1;
            }
        }
        Map<String, Double> out = new HashMap<String, Double>();
        for (Map.Entry<String, double[]> e : acc.entrySet()) out.put(e.getKey(), e.getValue()[0] / (e.getValue()[1] + 2));
        return out;
    }

    private static double score(Cinemeta.Title t, Map<String, Double> genres) {
        double sum = 0;
        int n = 0;
        for (String g : t.genres) {
            Double s = genres.get(g);
            if (s != null) { sum += s; n++; }
        }
        double base = n == 0 ? 0 : sum / n;
        double imdb = t.rating <= 0 ? 0 : Math.max(-1, Math.min(1, (t.rating - 6.5) / 3.5));
        return base + 0.15 * imdb;
    }

    /** The genres to draw candidates from: the ones liked most, filled up with the usual ones. */
    static synchronized List<String> topGenres(Context c, String profile, int n) {
        List<String> out = new ArrayList<String>();
        final Map<String, Double> scores = new HashMap<String, Double>();
        if (profile.equals(BOTH)) {
            String[] all = members(c, profile);
            scores.putAll(genreScores(c, all[0]));
            for (int m = 1; m < all.length; m++) {
                Map<String, Double> other = genreScores(c, all[m]);
                scores.keySet().retainAll(other.keySet());
                for (Map.Entry<String, Double> e : scores.entrySet()) e.setValue(Math.min(e.getValue(), other.get(e.getKey())));
            }
        } else {
            scores.putAll(genreScores(c, profile));
        }
        List<String> liked = new ArrayList<String>();
        for (Map.Entry<String, Double> e : scores.entrySet()) if (e.getValue() > 0) liked.add(e.getKey());
        Collections.sort(liked, new Comparator<String>() {
            public int compare(String a, String b) { return Double.compare(scores.get(b), scores.get(a)); }
        });
        for (String g : liked) if (out.size() < n) out.add(g);
        for (String g : DEFAULT_GENRES) if (out.size() < n && !out.contains(g)) out.add(g);
        return out;
    }

    /**
     * Orders candidates for a profile, leaving out what was already rated. "Juntos" takes the
     * mean of both tastes pulled well toward the lower one, so nothing either of them would
     * dislike comes first. Ties are broken with a daily shuffle, so the list does not stay put.
     */
    static synchronized List<Cinemeta.Title> rank(Context c, String profile, List<Cinemeta.Title> pool) {
        final List<Map<String, Double>> tastes = new ArrayList<Map<String, Double>>();
        for (String p : members(c, profile)) tastes.add(genreScores(c, p));
        final Random rnd = new Random((System.currentTimeMillis() / 86400000L) * 31 + profile.hashCode());
        final Map<String, Double> scored = new HashMap<String, Double>();
        List<Cinemeta.Title> out = new ArrayList<Cinemeta.Title>();
        for (Cinemeta.Title t : pool) {
            if (scored.containsKey(t.id)) continue;
            if (settled(c, profile, t.id) || isLater(c, profile, t.id)) continue;
            double[] each = new double[tastes.size()];
            for (int m = 0; m < each.length; m++) each[m] = score(t, tastes.get(m));
            double s = each.length == 1 ? each[0] : ForYou.blend(each);
            scored.put(t.id, s + (rnd.nextDouble() - 0.5) * 0.08);
            out.add(t);
        }
        Collections.sort(out, new Comparator<Cinemeta.Title>() {
            public int compare(Cinemeta.Title x, Cinemeta.Title y) {
                return Double.compare(scored.get(y.id), scored.get(x.id));
            }
        });
        return out;
    }
}
