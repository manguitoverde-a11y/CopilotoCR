package com.copilotocr;

import android.content.ContentValues;
import android.content.Context;
import android.content.SharedPreferences;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import android.database.sqlite.SQLiteOpenHelper;

import org.json.JSONArray;
import org.json.JSONObject;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.Date;
import java.util.List;
import java.util.Locale;

/** Everything stays on the phone: settings and zones in SharedPreferences, offers in SQLite. */
public class Store extends SQLiteOpenHelper {
    private final SharedPreferences prefs;
    /** Fast-changing and growing data live in their own small files, so saving settings stays instant. */
    private final SharedPreferences diagPrefs, geoPrefs;
    private final Context appContext;

    public Store(Context c) {
        super(c.getApplicationContext(), "copiloto.db", null, 4);
        appContext = c.getApplicationContext();
        prefs = c.getApplicationContext().getSharedPreferences("copiloto", Context.MODE_PRIVATE);
        diagPrefs = c.getApplicationContext().getSharedPreferences("copiloto_diag", Context.MODE_PRIVATE);
        geoPrefs = c.getApplicationContext().getSharedPreferences("copiloto_geo", Context.MODE_PRIVATE);
        moveOutOfMainPrefs();
    }

    @Override public void onCreate(SQLiteDatabase db) {
        db.execSQL("CREATE TABLE offers (id INTEGER PRIMARY KEY AUTOINCREMENT, ts INTEGER, product TEXT, fare REAL, boost REAL, "
                + "total_min INTEGER, total_km REAL, pickup_km REAL, trip_km REAL, rating REAL, rider_trips INTEGER, "
                + "pickup_loc TEXT, dropoff_loc TEXT, net REAL, net_per_hour REAL, verdict TEXT, risk TEXT, risk_text TEXT, accepted INTEGER DEFAULT 0)");
        createDays(db);
        createTrips(db);
    }

    /** Real trips, as Uber's "Historial de ganancias" lists them. */
    private static void createTrips(SQLiteDatabase db) {
        db.execSQL("CREATE TABLE IF NOT EXISTS trips (k TEXT PRIMARY KEY, ts INTEGER, amount REAL, product TEXT, "
                + "seconds INTEGER, km REAL, cancelled INTEGER, note TEXT)");
    }

    private static void createDays(SQLiteDatabase db) {
        db.execSQL("CREATE TABLE IF NOT EXISTS days (day INTEGER PRIMARY KEY, uber_earned REAL DEFAULT -1, online_min REAL DEFAULT 0)");
    }

    /** Indexes so lookups by time stay fast as history grows; history older than 90 days is dropped. */
    @Override public void onOpen(SQLiteDatabase db) {
        super.onOpen(db);
        if (db.isReadOnly()) return;
        try {
            db.execSQL("CREATE INDEX IF NOT EXISTS offers_ts ON offers(ts)");
            db.execSQL("CREATE INDEX IF NOT EXISTS trips_ts ON trips(ts)");
        } catch (Exception ignored) {}
        // Frozen day summaries (kept forever, a few numbers per day) so old offers can be deleted
        try { db.execSQL("ALTER TABLE offers ADD COLUMN cash INTEGER DEFAULT 0"); } catch (Exception ignored) {}
        for (String col : new String[]{"saved_trips INTEGER", "saved_fares REAL", "saved_costs REAL", "saved_best REAL", "saved_cash REAL"}) {
            try { db.execSQL("ALTER TABLE days ADD COLUMN " + col); } catch (Exception ignored) {}
        }
    }

    /**
     * Keeps the phone light: offers are only needed in detail for a week. Before deleting them, each finished
     * day is frozen into its summary (trips, money, costs, best trip), so week-to-week history stays forever.
     */
    public void maintain() {
        try {
            long cutoff = Days.dayStart(System.currentTimeMillis()) - 7 * Days.DAY;
            SQLiteDatabase db = getWritableDatabase();
            for (Days.Day d : days(60)) {
                if (d.start >= cutoff) continue;
                if (d.trips == 0 && d.uberEarned < 0 && d.onlineMin == 0) continue;
                db.execSQL("INSERT OR IGNORE INTO days (day) VALUES (?)", new Object[]{d.start});
                double cash = cashSplit(d.start, d.start + Days.DAY)[0];
                db.execSQL("UPDATE days SET saved_trips = ?, saved_fares = ?, saved_costs = ?, saved_best = ?, saved_cash = ? WHERE day = ? AND saved_trips IS NULL",
                        new Object[]{d.trips, d.fares, d.costs, d.bestNet, cash, d.start});
            }
            db.execSQL("DELETE FROM offers WHERE ts < ?", new Object[]{cutoff});
            db.execSQL("DELETE FROM trips WHERE ts < ?", new Object[]{cutoff - 120L * Days.DAY});
        } catch (Exception ignored) {}
    }

    /** One-time: diagnostics and the place cache used to share the settings file, which made every save slower. */
    private void moveOutOfMainPrefs() {
        if (prefs.getBoolean("splitPrefsV1", false)) return;
        SharedPreferences.Editor main = prefs.edit(), d = diagPrefs.edit(), g = geoPrefs.edit();
        for (java.util.Map.Entry<String, ?> e : prefs.getAll().entrySet()) {
            String k = e.getKey();
            if (!(e.getValue() instanceof String)) continue;
            if (k.startsWith("diag:")) { d.putString(k, (String) e.getValue()); main.remove(k); }
            else if (k.startsWith("geo:")) { g.putString(k, (String) e.getValue()); main.remove(k); }
        }
        d.apply(); g.apply();
        main.putBoolean("splitPrefsV1", true).apply();
    }

    @Override public void onUpgrade(SQLiteDatabase db, int o, int n) {
        if (o < 2) db.execSQL("ALTER TABLE offers ADD COLUMN accepted INTEGER DEFAULT 0");
        if (o < 3) createDays(db);
        if (o < 4) createTrips(db);
    }

    // ---------- Profile ----------
    public Profile profile() {
        Profile p = Profile.defaults(prefs.getString("type", Profile.GASOLINE));
        p.efficiency = d("efficiency", p.efficiency);
        p.energyPrice = d("energyPrice", p.energyPrice);
        p.maintPerKm = d("maintPerKm", p.maintPerKm);
        p.fixedPerHour = d("fixedPerHour", p.fixedPerHour);
        p.feePercent = d("feePercent", p.feePercent);
        p.targetPerHour = d("targetPerHour", p.targetPerHour);
        p.minRiderTrips = prefs.getInt("minRiderTrips", p.minRiderTrips);
        p.minRating = d("minRating", p.minRating);
        p.avoidCash = prefs.getBoolean("avoidCash", true);
        p.unverifiedNewRed = prefs.getBoolean("unverifiedNewRed", true);
        p.nightFromMin = prefs.getInt("nightFromMin", p.nightFromMin);
        p.nightToMin = prefs.getInt("nightToMin", p.nightToMin);
        p.checkHighPay = prefs.getBoolean("checkHighPay", true);
        p.cashWarn = prefs.getBoolean("cashWarn", true);
        p.weeklyGoal = prefs.getFloat("weeklyGoal", 0);
        p.commute = prefs.getBoolean("commute", false);
        p.commuteWeekdays = prefs.getBoolean("commuteWeekdays", true);
        p.commuteStartMin = prefs.getInt("commuteStartMin", p.commuteStartMin);
        p.arriveByMin = prefs.getInt("arriveByMin", p.arriveByMin);
        p.maxExtraMin = prefs.getInt("maxExtraMin", p.maxExtraMin);
        p.strictAfterDark = prefs.getBoolean("strictAfterDark", true);
        p.homeLat = Double.longBitsToDouble(prefs.getLong("homeLat", Double.doubleToLongBits(0)));
        p.homeLng = Double.longBitsToDouble(prefs.getLong("homeLng", Double.doubleToLongBits(0)));
        p.homeTerms = prefs.getString("homeTerms", "");
        p.maxPickupKm = d("maxPickupKm", 0);
        p.maxTripKm = d("maxTripKm", 0);
        p.maxTotalMin = prefs.getInt("maxTotalMin", 0);
        p.headingHomeAfter = prefs.getInt("headingHomeAfter", -1);
        p.headingHomeNow = prefs.getBoolean("headingHomeNow", false);
        p.voiceMode = prefs.getInt("voiceMode", Profile.VOICE_OFF);
        p.lang = lang();
        p.dailyGoal = d("dailyGoal", p.dailyGoal);
        p.learningMode = prefs.getBoolean("learningMode", false);
        p.remindEnd = prefs.getBoolean("remindEnd", true);
        p.shiftMode = prefs.getBoolean("shiftMode", true);
        p.showBubble = prefs.getBoolean("showBubble", true);
        p.chunkFraction = d("chunkFraction", p.chunkFraction);
        p.marginalFraction = d("marginalFraction", p.marginalFraction);
        return p;
    }

    public void saveProfile(Profile p) {
        prefs.edit().putString("type", p.type)
                .putFloat("efficiency", (float) p.efficiency).putFloat("energyPrice", (float) p.energyPrice)
                .putFloat("maintPerKm", (float) p.maintPerKm).putFloat("fixedPerHour", (float) p.fixedPerHour)
                .putFloat("feePercent", (float) p.feePercent).putFloat("targetPerHour", (float) p.targetPerHour)
                .putInt("minRiderTrips", p.minRiderTrips).putFloat("minRating", (float) p.minRating)
                .putBoolean("avoidCash", p.avoidCash).putBoolean("unverifiedNewRed", p.unverifiedNewRed)
                .putInt("nightFromMin", p.nightFromMin).putInt("nightToMin", p.nightToMin).putBoolean("checkHighPay", p.checkHighPay).putBoolean("cashWarn", p.cashWarn).putFloat("weeklyGoal", (float) p.weeklyGoal)
                .putBoolean("commute", p.commute).putBoolean("commuteWeekdays", p.commuteWeekdays)
                .putInt("commuteStartMin", p.commuteStartMin).putInt("arriveByMin", p.arriveByMin).putInt("maxExtraMin", p.maxExtraMin)
                .putBoolean("strictAfterDark", p.strictAfterDark)
                .putLong("homeLat", Double.doubleToLongBits(p.homeLat)).putLong("homeLng", Double.doubleToLongBits(p.homeLng)).putString("homeTerms", p.homeTerms)
                .putFloat("maxPickupKm", (float) p.maxPickupKm).putFloat("maxTripKm", (float) p.maxTripKm)
                .putInt("maxTotalMin", p.maxTotalMin)
                .putInt("headingHomeAfter", p.headingHomeAfter).putInt("voiceMode", p.voiceMode)
                .putFloat("dailyGoal", (float) p.dailyGoal).putBoolean("learningMode", p.learningMode).putBoolean("remindEnd", p.remindEnd).putBoolean("shiftMode", p.shiftMode)
                .putBoolean("showBubble", p.showBubble).putFloat("chunkFraction", (float) p.chunkFraction)
                .putFloat("marginalFraction", (float) p.marginalFraction)
                .putBoolean("configured", true).apply();
    }

    public String lang() { return prefs.getString("lang", I18n.ES); }

    public void setLang(String l) { prefs.edit().putString("lang", l).apply(); }

    // ---------- Diagnostics (what the reader last saw) ----------
    public void setDiag(String key, String value) { diagPrefs.edit().putString("diag:" + key, value).apply(); }

    /** Written immediately: used when the app is about to crash. */
    public void setDiagNow(String key, String value) { diagPrefs.edit().putString("diag:" + key, value).commit(); }

    public String diag(String key) { return diagPrefs.getString("diag:" + key, ""); }

    /** Uber's weekly summaries, newest first (kept by their "7 dic - 14 dic" label). */
    public void saveWeek(Weekly.Week w) {
        java.util.List<String> keep = new java.util.ArrayList<>();
        keep.add(w.serialize());
        for (String s : prefs.getString("weeks", "").split("\n")) {
            Weekly.Week o = Weekly.Week.parse(s);
            if (o != null && !o.label.equals(w.label) && keep.size() < 12) keep.add(s);
        }
        prefs.edit().putString("weeks", String.join("\n", keep)).apply();
    }

    public java.util.List<Weekly.Week> weeks() {
        java.util.List<Weekly.Week> out = new java.util.ArrayList<>();
        for (String s : prefs.getString("weeks", "").split("\n")) { Weekly.Week w = Weekly.Week.parse(s); if (w != null) out.add(w); }
        return out;
    }

    /** Share of the fare you keep after costs, from your own offers of the last 30 days (default 80%). */
    public double keepRatio() {
        try (Cursor c = getReadableDatabase().rawQuery(
                "SELECT COALESCE(SUM(net),0), COALESCE(SUM(fare),0) FROM offers WHERE ts >= ? AND fare > 0",
                new String[]{String.valueOf(System.currentTimeMillis() - 7L * 86_400_000L)})) {
            if (c.moveToFirst() && c.getDouble(1) > 0) return Math.max(0.3, Math.min(1, c.getDouble(0) / c.getDouble(1)));
        } catch (Exception ignored) {}
        return 0.8;
    }

    /** Paused from the bubble. Never forgotten on: it switches itself off after 90 minutes. */
    public boolean paused() {
        if (!prefs.getBoolean("paused", false)) return false;
        if (System.currentTimeMillis() - prefs.getLong("pausedAt", 0) > 90 * 60_000L) { setPaused(false); return false; }
        return true;
    }
    public void setPaused(boolean on) { prefs.edit().putBoolean("paused", on).putLong("pausedAt", System.currentTimeMillis()).apply(); }

    public boolean headingHomeNow() { return prefs.getBoolean("headingHomeNow", false); }

    public void setHeadingHomeNow(boolean on) { prefs.edit().putBoolean("headingHomeNow", on).apply(); }

    public boolean configured() { return prefs.getBoolean("configured", false); }

    private double d(String k, double def) { return prefs.contains(k) ? prefs.getFloat(k, (float) def) : def; }

    // ---------- Zones ----------
    public List<Zone> zones() {
        if (!prefs.getBoolean("presetsV1", false)) seedPresets();
        return readZones();
    }

    /** Loads the researched GAM list once; zones the driver already has (same label) are kept as they are. */
    private void seedPresets() {
        List<Zone> mine = readZones();
        java.util.Set<String> have = new java.util.HashSet<>();
        for (Zone z : mine) have.add(Text.norm(z.label));
        for (Zone p : Presets.gam()) if (!have.contains(Text.norm(p.label))) mine.add(p);
        saveZones(mine);
        prefs.edit().putBoolean("presetsV1", true).apply();
    }

    private List<Zone> readZones() {
        List<Zone> out = new ArrayList<>();
        try {
            JSONArray a = new JSONArray(prefs.getString("zones", "[]"));
            for (int i = 0; i < a.length(); i++) {
                JSONObject j = a.getJSONObject(i);
                Zone z = new Zone();
                z.label = j.optString("label");
                z.terms = j.optString("terms");
                z.level = j.optString("level", Zone.DANGER);
                z.appliesTo = j.optString("appliesTo", Zone.BOTH);
                z.startHour = j.optInt("start", -1);
                z.endHour = j.optInt("end", -1);
                z.note = j.optString("note");
                z.suggested = j.optBoolean("suggested", false);
                out.add(z);
            }
        } catch (Exception ignored) {}
        return out;
    }

    public void saveZones(List<Zone> zones) {
        JSONArray a = new JSONArray();
        try {
            for (Zone z : zones) {
                a.put(new JSONObject().put("label", z.label).put("terms", z.terms).put("level", z.level)
                        .put("appliesTo", z.appliesTo).put("start", z.startHour).put("end", z.endHour).put("note", z.note)
                        .put("suggested", z.suggested));
            }
        } catch (Exception ignored) {}
        prefs.edit().putString("zones", a.toString()).apply();
    }

    // ---------- History ----------
    /** Stores the offer; returns its row id. */
    public long log(Evaluation e) {
        Offer o = e.offer;
        ContentValues v = new ContentValues();
        v.put("ts", System.currentTimeMillis());
        v.put("product", o.product); v.put("fare", o.fare); v.put("boost", o.boost);
        v.put("total_min", o.totalMin); v.put("total_km", o.totalKm);
        v.put("pickup_km", o.pickupKm); v.put("trip_km", o.tripKm);
        v.put("rating", o.rating); v.put("rider_trips", o.riderTrips);
        v.put("pickup_loc", o.pickupLoc); v.put("dropoff_loc", o.dropoffLoc);
        v.put("net", e.net); v.put("net_per_hour", e.netPerHour);
        v.put("verdict", e.verdict); v.put("risk", e.risk); v.put("risk_text", String.join("; ", e.riskLines));
        return getWritableDatabase().insert("offers", null, v);
    }

    /** Rewrites a history row after a second reading completed the same offer. */
    public void updateLog(long id, Evaluation e) {
        Offer o = e.offer;
        ContentValues v = new ContentValues();
        v.put("rating", o.rating); v.put("rider_trips", o.riderTrips);
        v.put("pickup_loc", o.pickupLoc); v.put("dropoff_loc", o.dropoffLoc);
        v.put("boost", o.boost); v.put("product", o.product);
        v.put("net", e.net); v.put("net_per_hour", e.netPerHour);
        v.put("verdict", e.verdict); v.put("risk", e.risk); v.put("risk_text", String.join("; ", e.riskLines));
        getWritableDatabase().update("offers", v, "id = ?", new String[]{String.valueOf(id)});
    }

    /** {farePerKm, hourOfDay} of the last offers, for the market "top" bar. */
    public List<double[]> marketHistory() {
        List<double[]> out = new ArrayList<>();
        try (Cursor c = getReadableDatabase().rawQuery(
                "SELECT fare, total_km, ts FROM offers WHERE total_km > 0 ORDER BY ts DESC LIMIT 600", null)) {
            Calendar cal = Calendar.getInstance();
            while (c.moveToNext()) {
                cal.setTimeInMillis(c.getLong(2));
                out.add(new double[]{c.getDouble(0) / c.getDouble(1), cal.get(Calendar.HOUR_OF_DAY)});
            }
        }
        return out;
    }

    /** Pickup area, fare, km and hour of the last 30 days of offers, for the "where it pays" map. */
    public List<Areas.Row> areaRows() {
        List<Areas.Row> out = new ArrayList<>();
        long since = System.currentTimeMillis() - 30L * 24 * 3600 * 1000;
        try (Cursor c = getReadableDatabase().rawQuery(
                "SELECT pickup_loc, fare, total_km, ts FROM offers WHERE ts >= ? ORDER BY ts DESC LIMIT 2000",
                new String[]{String.valueOf(since)})) {
            Calendar cal = Calendar.getInstance();
            while (c.moveToNext()) {
                cal.setTimeInMillis(c.getLong(3));
                out.add(new Areas.Row(c.getString(0), c.getDouble(1), c.getDouble(2), cal.get(Calendar.HOUR_OF_DAY)));
            }
        }
        return out;
    }

    /** Net ₡/h of the last offers seen, for settings advice. */
    public List<Double> recentNetPerHour() {
        List<Double> out = new ArrayList<>();
        try (Cursor c = getReadableDatabase().rawQuery(
                "SELECT net_per_hour FROM offers ORDER BY ts DESC LIMIT 300", null)) {
            while (c.moveToNext()) out.add(c.getDouble(0));
        }
        return out;
    }

    /** The driver took this offer (detected when Uber moves on to the trip screens). */
    /** The trip screen said the rider pays cash: remember it on that offer. */
    public void markCash(long id) {
        if (id <= 0) return;
        try { getWritableDatabase().execSQL("UPDATE offers SET cash = 1 WHERE id = ?", new Object[]{id}); } catch (Exception ignored) {}
    }

    /** {cash, card} fares of accepted trips in [from, to), including days already frozen. */
    public double[] cashSplit(long from, long to) {
        double cash = 0, card = 0;
        SQLiteDatabase db = getReadableDatabase();
        try (Cursor c = db.rawQuery("SELECT COALESCE(SUM(CASE WHEN cash = 1 THEN fare ELSE 0 END),0), COALESCE(SUM(CASE WHEN cash = 1 THEN 0 ELSE fare END),0) "
                + "FROM offers WHERE accepted = 1 AND ts >= ? AND ts < ?", new String[]{String.valueOf(from), String.valueOf(to)})) {
            if (c.moveToFirst()) { cash = c.getDouble(0); card = c.getDouble(1); }
        } catch (Exception ignored) {}
        try (Cursor c = db.rawQuery("SELECT COALESCE(SUM(saved_cash),0), COALESCE(SUM(saved_fares),0) FROM days WHERE day >= ? AND day < ? AND saved_trips IS NOT NULL",
                new String[]{String.valueOf(from), String.valueOf(to)})) {
            if (c.moveToFirst()) { cash += c.getDouble(0); card += Math.max(0, c.getDouble(1) - c.getDouble(0)); }
        } catch (Exception ignored) {}
        return new double[]{cash, card};
    }

    /** Adds a drop-off you marked 👎 as your own yellow zone (once). */
    public void addThumbsDownZone(String dropoffLoc) {
        if (dropoffLoc == null || dropoffLoc.trim().isEmpty()) return;
        List<Zone> zs = zones();
        String terms = dropoffLoc.trim().toUpperCase(java.util.Locale.ROOT);
        for (Zone z : zs) if (terms.equalsIgnoreCase(z.terms)) return;
        Zone z = new Zone();
        z.terms = terms;
        z.label = Evaluation.place(dropoffLoc) + " 👎";
        z.level = Zone.CAUTION;
        z.appliesTo = Zone.BOTH;
        z.note = "Marcado por ti";
        zs.add(z);
        saveZones(zs);
    }

    public void markAccepted(long id, boolean accepted) {
        ContentValues v = new ContentValues();
        v.put("accepted", accepted ? 1 : 0);
        getWritableDatabase().update("offers", v, "id = ?", new String[]{String.valueOf(id)});
    }

    /** Today's earnings exactly as Uber shows them on its home screen. */
    public void setUberEarnedToday(double crc) {
        // Uber's daily total only grows during the day. The same spot can briefly show a smaller amount
        // (a single trip, another view after a tap): never let that replace the day's total.
        if (hasUberEarnedToday() && crc <= prefs.getFloat("uberEarned", 0) + 0.5) return;   // same or smaller: nothing to write
        prefs.edit().putLong("uberEarnedDay", startOfToday()).putFloat("uberEarned", (float) crc).apply();
        try {
            SQLiteDatabase db = getWritableDatabase();
            db.execSQL("INSERT OR IGNORE INTO days (day) VALUES (?)", new Object[]{startOfToday()});
            db.execSQL("UPDATE days SET uber_earned = MAX(uber_earned, ?) WHERE day = ?", new Object[]{crc, startOfToday()});
        } catch (Exception ignored) {}
    }

    // ---------- Online time & real ₡/h ----------
    private Days.Sessions sessions;

    private Days.Sessions sessions() {
        if (sessions == null) {
            sessions = new Days.Sessions();
            sessions.since = prefs.getLong("sessSince", 0);
            sessions.lastSeen = prefs.getLong("sessSeen", 0);
        }
        return sessions;
    }

    private void saveSessions() {
        prefs.edit().putLong("sessSince", sessions.since).putLong("sessSeen", sessions.lastSeen).apply();
    }

    /** Uber's status says online (call at most every ~30 s). */
    public synchronized void sessionOnline(long now) {
        long[] done = sessions().online(now);
        if (done != null) addOnline(done[0], done[1]);
        saveSessions();
    }

    /** Uber's status says offline. */
    public synchronized void sessionOffline(long now) {
        long[] done = sessions().offline(now);
        if (done != null) addOnline(done[0], done[1]);
        saveSessions();
    }

    private void addOnline(long start, long end) {
        SQLiteDatabase db = getWritableDatabase();
        for (double[] part : Days.split(start, end)) {
            db.execSQL("INSERT OR IGNORE INTO days (day) VALUES (?)", new Object[]{(long) part[0]});
            db.execSQL("UPDATE days SET online_min = online_min + ? WHERE day = ?", new Object[]{part[1], (long) part[0]});
        }
    }

    /** Saves trips read from Uber's earnings history and fixes "accepted" offers that were never driven. */
    public synchronized int saveTrips(List<Trips.Trip> seen) {
        if (seen.isEmpty()) return 0;
        SQLiteDatabase db = getWritableDatabase();
        long min = Long.MAX_VALUE, max = 0;
        for (Trips.Trip t : seen) {
            db.execSQL("INSERT OR REPLACE INTO trips (k, ts, amount, product, seconds, km, cancelled, note) VALUES (?,?,?,?,?,?,?,?)",
                    new Object[]{t.key(), t.ts, t.amount, t.product, t.seconds, t.km, t.cancelled ? 1 : 0, t.note});
            min = Math.min(min, t.ts);
            max = Math.max(max, t.ts);
        }
        // Only offers inside the stretch of history that was on screen can be judged
        List<Trips.Trip> known = trips(min - 30 * 60_000L, max + 30 * 60_000L);
        int fixed = 0;
        try (Cursor c = db.rawQuery("SELECT id, ts FROM offers WHERE accepted = 1 AND ts >= ? AND ts <= ?",
                new String[]{String.valueOf(min - 5 * 60_000L), String.valueOf(max)})) {
            while (c.moveToNext()) {
                Trips.Trip m = Trips.match(c.getLong(1), known);
                if (m == null || m.cancelled) { markAccepted(c.getLong(0), false); fixed++; }
            }
        }
        return fixed;
    }

    public List<Trips.Trip> trips(long from, long to) {
        List<Trips.Trip> out = new ArrayList<>();
        try (Cursor c = getReadableDatabase().rawQuery("SELECT ts, amount, product, seconds, km, cancelled, note FROM trips "
                + "WHERE ts >= ? AND ts < ? ORDER BY ts", new String[]{String.valueOf(from), String.valueOf(to)})) {
            while (c.moveToNext()) {
                Trips.Trip t = new Trips.Trip();
                t.ts = c.getLong(0); t.amount = c.getDouble(1); t.product = c.getString(2);
                t.seconds = c.getInt(3); t.km = c.getDouble(4); t.cancelled = c.getInt(5) == 1; t.note = c.getString(6);
                out.add(t);
            }
        }
        return out;
    }

    /** The last n days, oldest first, today last (open session included). */
    public List<Days.Day> days(int n) {
        List<Days.Day> out = new ArrayList<>();
        long today = Days.dayStart(System.currentTimeMillis());
        SQLiteDatabase db = getReadableDatabase();
        for (int i = n - 1; i >= 0; i--) {
            long start = Days.dayStart(today - i * Days.DAY + 3 * 3600_000L);
            long end = Days.dayStart(start + Days.DAY + 3 * 3600_000L);
            Days.Day d = new Days.Day();
            d.start = start;
            boolean frozen = false;
            try (Cursor c = db.rawQuery("SELECT uber_earned, online_min, saved_trips, saved_fares, saved_costs, saved_best FROM days WHERE day = ?", new String[]{String.valueOf(start)})) {
                if (c.moveToFirst()) {
                    d.uberEarned = c.getDouble(0); d.onlineMin = c.getDouble(1);
                    if (!c.isNull(2)) { frozen = true; d.trips = c.getInt(2); d.fares = c.getDouble(3); d.costs = c.getDouble(4); d.bestNet = c.getDouble(5); }
                }
            } catch (Exception ignored) {}
            if (frozen) { out.add(d); continue; }
            try (Cursor c = db.rawQuery("SELECT COUNT(*), COALESCE(SUM(fare),0), COALESCE(SUM(fare - net),0), COALESCE(MAX(net),0) "
                    + "FROM offers WHERE accepted = 1 AND ts >= ? AND ts < ?", new String[]{String.valueOf(start), String.valueOf(end)})) {
                if (c.moveToFirst()) { d.trips = c.getInt(0); d.fares = c.getDouble(1); d.costs = c.getDouble(2); d.bestNet = c.getDouble(3); }
            }
            // Uber's own trip list wins over what Copiloto guessed from offers
            List<Trips.Trip> real = trips(start, end);
            int done = 0;
            double paid = 0, costs = 0, best = 0;
            Profile pr = profile();
            double cpk = pr.energyCostPerKm() + pr.maintPerKm;
            for (Trips.Trip t : real) {
                if (t.cancelled || t.isBonus()) { paid += t.amount; continue; } // cancellation fees and incentives count, no driving cost, not a trip
                done++;
                paid += t.amount;
                double cost = -1;
                try (Cursor c = db.rawQuery("SELECT fare - net FROM offers WHERE accepted = 1 AND ts >= ? AND ts <= ? ORDER BY ts DESC LIMIT 1",
                        new String[]{String.valueOf(t.ts - 25 * 60_000L), String.valueOf(t.ts + 5 * 60_000L)})) {
                    if (c.moveToFirst()) cost = c.getDouble(0); // the offer knew the pickup km too
                }
                if (cost < 0) cost = t.km * cpk + t.seconds / 3600.0 * pr.fixedPerHour;
                costs += cost;
                best = Math.max(best, t.amount - cost);
            }
            if (!real.isEmpty()) {
                d.trips = done;
                d.fares = paid;
                d.costs = costs;
                d.bestNet = Math.max(d.bestNet, best);
            }
            if (i == 0) d.onlineMin += sessions().openMinutes(start, System.currentTimeMillis());
            out.add(d);
        }
        return out;
    }

    /** Best accepted trip since a time: {net, netPerHour, totalMin, ts} plus places; null if none. */
    public static final class Best { public double net, perHour; public int min; public long ts; public String from = "", to = ""; }

    public Best bestTrip(long since) {
        try (Cursor c = getReadableDatabase().rawQuery("SELECT net, net_per_hour, total_min, ts, pickup_loc, dropoff_loc FROM offers "
                + "WHERE accepted = 1 AND ts >= ? ORDER BY net DESC LIMIT 1", new String[]{String.valueOf(since)})) {
            if (!c.moveToFirst()) return null;
            Best b = new Best();
            b.net = c.getDouble(0); b.perHour = c.getDouble(1); b.min = c.getInt(2); b.ts = c.getLong(3);
            b.from = Areas.key(c.getString(4)); b.to = Areas.key(c.getString(5));
            return b;
        }
    }

    public long startOfTodayPublic() { return startOfToday(); }

    public String getStr(String k, String def) { return prefs.getString(k, def); }
    public void putStr(String k, String v) { prefs.edit().putString(k, v).apply(); }

    public boolean hasUberEarnedToday() { return prefs.getLong("uberEarnedDay", 0) == startOfToday(); }

    /** Today's earnings: Uber's own number when we have it, otherwise our estimate from accepted trips. */
    public double todayEarned() {
        if (hasUberEarnedToday()) return prefs.getFloat("uberEarned", 0);
        return estimatedEarned();
    }

    /** Net earned today from trips the driver accepted (estimate). */
    public double estimatedEarned() {
        try (Cursor c = getReadableDatabase().rawQuery(
                "SELECT COALESCE(SUM(net),0) FROM offers WHERE accepted = 1 AND ts >= ?",
                new String[]{String.valueOf(startOfToday())})) {
            return c.moveToFirst() ? c.getDouble(0) : 0;
        }
    }

    public boolean goalReachedToday(Profile p) { return p.dailyGoal > 0 && todayEarned() >= p.dailyGoal; }

    /** Remembers that today's "goal reached" notice was shown. */
    public boolean goalNoticeShownToday() {
        return prefs.getLong("goalNoticeDay", 0) == startOfToday();
    }

    public void setGoalNoticeShownToday() { prefs.edit().putLong("goalNoticeDay", startOfToday()).apply(); }

    /** Distinct places from recent offers (pickups and drop-offs), newest first. */
    public List<String> recentPlaces(int limit) {
        java.util.LinkedHashSet<String> set = new java.util.LinkedHashSet<>();
        try (Cursor c = getReadableDatabase().rawQuery(
                "SELECT pickup_loc, dropoff_loc FROM offers ORDER BY ts DESC LIMIT 60", null)) {
            while (c.moveToNext() && set.size() < limit) {
                for (int i = 0; i < 2; i++) {
                    String s = c.getString(i);
                    if (s != null && !s.trim().isEmpty()) set.add(s.trim());
                }
            }
        }
        List<String> out = new ArrayList<>(set);
        return out.size() > limit ? out.subList(0, limit) : out;
    }

    // ---------- Learning log (how Uber builds each card) ----------
    // ---------- Learning log: one file per day, the last 7 days only ----------
    private java.io.File learningDir() {
        java.io.File d = new java.io.File(appContext.getFilesDir(), "learning");
        if (!d.exists()) d.mkdirs();
        return d;
    }

    private static String dayKey(long ts) {
        return new java.text.SimpleDateFormat("yyyyMMdd", java.util.Locale.US).format(new java.util.Date(ts));
    }

    private long lastLearningCleanup;

    public void appendLearning(String block) {
        long now = System.currentTimeMillis();
        java.io.File f = new java.io.File(learningDir(), dayKey(now) + ".txt");
        try (java.io.FileWriter w = new java.io.FileWriter(f, true)) {
            w.write(block);
            w.write("\n----\n");
        } catch (Exception ignored) {}
        if (f.length() > 1_500_000) { // a very busy day: keep its newest half
            try {
                String all = new String(java.nio.file.Files.readAllBytes(f.toPath()), "UTF-8");
                java.nio.file.Files.write(f.toPath(), all.substring(all.length() / 2).getBytes("UTF-8"));
            } catch (Exception ignored) {}
        }
        if (now - lastLearningCleanup > 3600_000L) {
            lastLearningCleanup = now;
            String oldest = dayKey(now - 6 * 86_400_000L);
            java.io.File[] files = learningDir().listFiles();
            if (files != null) for (java.io.File x : files) if (x.getName().compareTo(oldest) < 0) x.delete();
            new java.io.File(appContext.getFilesDir(), "learning.txt").delete();   // old single-file log
        }
    }

    /** The log of the last {@code days} days (1 = today), oldest first, with a header per day. */
    public String learningLog(int days) {
        StringBuilder sb = new StringBuilder();
        long now = System.currentTimeMillis();
        for (int i = days - 1; i >= 0; i--) {
            String k = dayKey(now - i * 86_400_000L);
            java.io.File f = new java.io.File(learningDir(), k + ".txt");
            if (!f.exists()) continue;
            try {
                sb.append("===== ").append(k, 0, 4).append('-').append(k, 4, 6).append('-').append(k, 6, 8).append(" =====\n");
                sb.append(new String(java.nio.file.Files.readAllBytes(f.toPath()), "UTF-8")).append('\n');
            } catch (Exception ignored) {}
        }
        return sb.toString();
    }

    public String learningLog() { return learningLog(2); }

    /** Size on disk of the whole week of logs, in KB (without reading them). */
    public long learningKb() {
        long b = 0;
        java.io.File[] files = learningDir().listFiles();
        if (files != null) for (java.io.File x : files) b += x.length();
        return b / 1024;
    }

    /** Average speed of the driver's own trips in the last 30 days (Uber history), for drive-home times. */
    public double commuteKmh() {
        List<double[]> ks = new ArrayList<>();
        try {
            for (Trips.Trip t : trips(System.currentTimeMillis() - 30L * 86_400_000L, System.currentTimeMillis()))
                if (!t.cancelled) ks.add(new double[]{t.km, t.seconds});
        } catch (Exception ignored) {}
        return Commute.learnedKmh(ks);
    }

    // ---------- Geocoding cache ----------
    public double[] cachedPoint(String key) {
        String v = geoPrefs.getString("geo:" + key, null);
        if (v == null) return null;
        if (v.isEmpty()) return new double[0];
        String[] p = v.split(",");
        return new double[]{Double.parseDouble(p[0]), Double.parseDouble(p[1])};
    }

    public void cachePoint(String key, double[] point) {
        geoPrefs.edit().putString("geo:" + key, point == null || point.length < 2 ? "" : point[0] + "," + point[1]).apply();
    }

    public void clearHistory() { getWritableDatabase().delete("offers", null, null); }

    private static long startOfToday() {
        Calendar c = Calendar.getInstance();
        c.set(Calendar.HOUR_OF_DAY, 0); c.set(Calendar.MINUTE, 0); c.set(Calendar.SECOND, 0); c.set(Calendar.MILLISECOND, 0);
        return c.getTimeInMillis();
    }

    /** Today's offers: {count, good, marginal, bad, with risk flags}. */
    public int[] todayCounts() {
        try (Cursor c = getReadableDatabase().rawQuery(
                "SELECT COUNT(*), SUM(verdict IN ('GOOD','EXCELLENT')), SUM(verdict='MARGINAL'), SUM(verdict='BAD'), SUM(risk!='NONE') FROM offers WHERE ts >= ?",
                new String[]{String.valueOf(startOfToday())})) {
            if (!c.moveToFirst()) return new int[5];
            return new int[]{c.getInt(0), c.getInt(1), c.getInt(2), c.getInt(3), c.getInt(4)};
        }
    }

    /** Today's average and best net per hour. */
    public double[] todayRates() {
        try (Cursor c = getReadableDatabase().rawQuery(
                "SELECT AVG(net_per_hour), MAX(net_per_hour) FROM offers WHERE ts >= ?",
                new String[]{String.valueOf(startOfToday())})) {
            if (!c.moveToFirst()) return new double[2];
            return new double[]{c.getDouble(0), c.getDouble(1)};
        }
    }

    /** Best places to end a trip, by average net/hour ("₡6.200/h  ESCAZU - ESCAZU (4)" lines). Empty if not enough data. */
    public List<String> bestPlaces() {
        List<String> out = new ArrayList<>();
        try (Cursor c = getReadableDatabase().rawQuery(
                "SELECT dropoff_loc, COUNT(*) n, AVG(net_per_hour) a FROM offers WHERE dropoff_loc != '' "
                        + "GROUP BY dropoff_loc HAVING n >= 3 ORDER BY a DESC LIMIT 5", null)) {
            while (c.moveToNext()) out.add(Text.crc(c.getDouble(2)) + "/h  ·  " + c.getString(0) + "  (" + c.getInt(1) + ")");
        }
        return out;
    }

    public static class Row {
        public long id, ts;
        public boolean accepted;
        public double fare, km, netPerHour;
        public int min;
        public String verdict, dropoff, risk;
    }

    public List<Row> recent(int limit) {
        List<Row> out = new ArrayList<>();
        try (Cursor c = getReadableDatabase().rawQuery(
                "SELECT ts, fare, total_km, total_min, net_per_hour, verdict, dropoff_loc, risk, id, accepted FROM offers ORDER BY ts DESC LIMIT " + limit, null)) {
            while (c.moveToNext()) {
                Row r = new Row();
                r.ts = c.getLong(0); r.fare = c.getDouble(1); r.km = c.getDouble(2); r.min = c.getInt(3);
                r.netPerHour = c.getDouble(4); r.verdict = c.getString(5); r.dropoff = c.getString(6); r.risk = c.getString(7);
                r.id = c.getLong(8); r.accepted = c.getInt(9) == 1;
                out.add(r);
            }
        }
        return out;
    }

    public String csv() {
        StringBuilder sb = new StringBuilder("date,product,fare_crc,boost_crc,total_min,total_km,pickup_km,trip_km,rider_rating,rider_trips,pickup,dropoff,net_crc,net_per_hour_crc,verdict,risk,risk_detail\n");
        SimpleDateFormat f = new SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.US);
        try (Cursor c = getReadableDatabase().rawQuery(
                "SELECT ts, product, fare, boost, total_min, total_km, pickup_km, trip_km, rating, rider_trips, pickup_loc, dropoff_loc, net, net_per_hour, verdict, risk, risk_text FROM offers ORDER BY ts", null)) {
            while (c.moveToNext()) {
                sb.append(f.format(new Date(c.getLong(0)))).append(',').append(q(c.getString(1)));
                for (int i = 2; i <= 9; i++) sb.append(',').append(c.getString(i));
                sb.append(',').append(q(c.getString(10))).append(',').append(q(c.getString(11)))
                        .append(',').append(Math.round(c.getDouble(12))).append(',').append(Math.round(c.getDouble(13)))
                        .append(',').append(c.getString(14)).append(',').append(c.getString(15)).append(',').append(q(c.getString(16))).append('\n');
            }
        }
        return sb.toString();
    }

    private static String q(String s) { return "\"" + (s == null ? "" : s.replace("\"", "'")) + "\""; }
}
