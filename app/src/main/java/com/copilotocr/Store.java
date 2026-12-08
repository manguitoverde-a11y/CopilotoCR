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

    public Store(Context c) {
        super(c.getApplicationContext(), "copiloto.db", null, 1);
        prefs = c.getApplicationContext().getSharedPreferences("copiloto", Context.MODE_PRIVATE);
    }

    @Override public void onCreate(SQLiteDatabase db) {
        db.execSQL("CREATE TABLE offers (id INTEGER PRIMARY KEY AUTOINCREMENT, ts INTEGER, product TEXT, fare REAL, boost REAL, "
                + "total_min INTEGER, total_km REAL, pickup_km REAL, trip_km REAL, rating REAL, rider_trips INTEGER, "
                + "pickup_loc TEXT, dropoff_loc TEXT, net REAL, net_per_hour REAL, verdict TEXT, risk TEXT, risk_text TEXT)");
    }

    @Override public void onUpgrade(SQLiteDatabase db, int o, int n) {}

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
        p.homeTerms = prefs.getString("homeTerms", "");
        p.maxPickupKm = d("maxPickupKm", 0);
        p.maxTripKm = d("maxTripKm", 0);
        p.headingHomeAfter = prefs.getInt("headingHomeAfter", -1);
        p.headingHomeNow = prefs.getBoolean("headingHomeNow", false);
        p.voiceMode = prefs.getInt("voiceMode", Profile.VOICE_OFF);
        return p;
    }

    public void saveProfile(Profile p) {
        prefs.edit().putString("type", p.type)
                .putFloat("efficiency", (float) p.efficiency).putFloat("energyPrice", (float) p.energyPrice)
                .putFloat("maintPerKm", (float) p.maintPerKm).putFloat("fixedPerHour", (float) p.fixedPerHour)
                .putFloat("feePercent", (float) p.feePercent).putFloat("targetPerHour", (float) p.targetPerHour)
                .putInt("minRiderTrips", p.minRiderTrips).putFloat("minRating", (float) p.minRating)
                .putBoolean("avoidCash", p.avoidCash).putString("homeTerms", p.homeTerms)
                .putFloat("maxPickupKm", (float) p.maxPickupKm).putFloat("maxTripKm", (float) p.maxTripKm)
                .putInt("headingHomeAfter", p.headingHomeAfter).putInt("voiceMode", p.voiceMode)
                .putBoolean("configured", true).apply();
    }

    public boolean headingHomeNow() { return prefs.getBoolean("headingHomeNow", false); }

    public void setHeadingHomeNow(boolean on) { prefs.edit().putBoolean("headingHomeNow", on).apply(); }

    public boolean configured() { return prefs.getBoolean("configured", false); }

    private double d(String k, double def) { return prefs.contains(k) ? prefs.getFloat(k, (float) def) : def; }

    // ---------- Zones ----------
    public List<Zone> zones() {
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
                        .put("appliesTo", z.appliesTo).put("start", z.startHour).put("end", z.endHour).put("note", z.note));
            }
        } catch (Exception ignored) {}
        prefs.edit().putString("zones", a.toString()).apply();
    }

    // ---------- History ----------
    public void log(Evaluation e) {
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
        getWritableDatabase().insert("offers", null, v);
    }

    public void clearHistory() { getWritableDatabase().delete("offers", null, null); }

    private static long startOfToday() {
        Calendar c = Calendar.getInstance();
        c.set(Calendar.HOUR_OF_DAY, 0); c.set(Calendar.MINUTE, 0); c.set(Calendar.SECOND, 0); c.set(Calendar.MILLISECOND, 0);
        return c.getTimeInMillis();
    }

    /** Today's offers: count, good, marginal, bad, risky, average and best net/hour. */
    public String todaySummary() {
        try (Cursor c = getReadableDatabase().rawQuery(
                "SELECT COUNT(*), SUM(verdict='GOOD'), SUM(verdict='MARGINAL'), SUM(verdict='BAD'), SUM(risk!='NONE'), "
                        + "AVG(net_per_hour), MAX(net_per_hour) FROM offers WHERE ts >= ?",
                new String[]{String.valueOf(startOfToday())})) {
            if (!c.moveToFirst() || c.getInt(0) == 0) return "No offers seen yet today.";
            return c.getInt(0) + " offers seen today\n"
                    + "✅ " + c.getInt(1) + " good   ⚠️ " + c.getInt(2) + " marginal   ❌ " + c.getInt(3) + " bad\n"
                    + "⛔ " + c.getInt(4) + " with risk flags\n"
                    + "Average " + Text.crc(c.getDouble(5)) + "/h · best " + Text.crc(c.getDouble(6)) + "/h";
        }
    }

    /** Best and worst places to end a trip, by average net/hour over the history. */
    public String placeStats() {
        StringBuilder sb = new StringBuilder();
        try (Cursor c = getReadableDatabase().rawQuery(
                "SELECT dropoff_loc, COUNT(*) n, AVG(net_per_hour) a FROM offers WHERE dropoff_loc != '' "
                        + "GROUP BY dropoff_loc HAVING n >= 3 ORDER BY a DESC LIMIT 5", null)) {
            while (c.moveToNext()) sb.append(Text.crc(c.getDouble(2))).append("/h  ").append(c.getString(0))
                    .append(" (").append(c.getInt(1)).append(")\n");
        }
        return sb.length() == 0 ? "Needs at least 3 offers to the same place." : sb.toString().trim();
    }

    public String recent(int limit) {
        SimpleDateFormat f = new SimpleDateFormat("dd/MM HH:mm", Locale.US);
        StringBuilder sb = new StringBuilder();
        try (Cursor c = getReadableDatabase().rawQuery(
                "SELECT ts, fare, total_km, total_min, net_per_hour, verdict, dropoff_loc, risk FROM offers ORDER BY ts DESC LIMIT " + limit, null)) {
            while (c.moveToNext()) {
                String icon = "GOOD".equals(c.getString(5)) ? "✅" : "MARGINAL".equals(c.getString(5)) ? "⚠️" : "❌";
                sb.append(icon).append("NONE".equals(c.getString(7)) ? "" : "⛔")
                        .append(' ').append(f.format(new Date(c.getLong(0))))
                        .append("  ").append(Text.crc(c.getDouble(1)))
                        .append(" · ").append(Text.km(c.getDouble(2))).append(" · ").append(c.getInt(3)).append(" min")
                        .append(" → ").append(Text.crc(c.getDouble(4))).append("/h")
                        .append("\n    ").append(c.getString(6)).append('\n');
            }
        }
        return sb.length() == 0 ? "No offers recorded yet." : sb.toString();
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
