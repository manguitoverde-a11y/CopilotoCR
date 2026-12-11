package com.copilotocr;

import java.util.Calendar;

/**
 * "Camino a casa": judges an offer against the drive home the driver is making anyway.
 *
 * Going home costs time no matter what. So an offer is worth what it pays for the EXTRA minutes it adds:
 *   extra = (pickup + trip + drive home from the drop-off) − (drive home from here right now)
 * A trip on the way adds almost nothing, so even a small fare is great. A trip that pulls the driver away
 * costs the trip plus the empty drive back. Arriving after the driver's deadline, or ending a trip away from
 * home after dark, is always red.
 */
public final class Commute {
    private Commute() {}

    /** Roads are not straight lines: GAM driving distance ≈ 1.4 × straight distance. */
    public static final double ROAD = 1.4;
    /** Typical afternoon speed in the GAM when nothing is learned yet. */
    public static final double DEFAULT_KMH = 24;

    public static final String ON_WAY = "on_way", OK = "ok", DETOUR = "detour", AWAY = "away", LATE = "late", DARK = "dark";

    public static final class Result {
        public double closerKm;      // + brings you closer to home
        public int extraMin;         // minutes added to the drive home
        public int arriveMin;        // minute of the day you'd get home
        public int homeNowMin;       // minute of the day you'd get home taking nothing
        public double perExtraHour;  // net ÷ extra hours (what the detour pays)
        public String kind;
        public boolean approx;       // position came from the pickup, not GPS
    }

    /** Is commute mode on right now? Weekdays, from the start time until the arrival deadline. */
    public static boolean active(Profile p, Calendar now) {
        if (!p.commute || p.homeLat == 0) return false;
        int dow = now.get(Calendar.DAY_OF_WEEK);
        if (p.commuteWeekdays && (dow == Calendar.SATURDAY || dow == Calendar.SUNDAY)) return false;
        int m = now.get(Calendar.HOUR_OF_DAY) * 60 + now.get(Calendar.MINUTE);
        return m >= p.commuteStartMin && m < p.arriveByMin;
    }

    /** Straight-line distance in km. */
    public static double km(double[] a, double[] b) {
        double r = 6371, dLat = Math.toRadians(b[0] - a[0]), dLon = Math.toRadians(b[1] - a[1]);
        double h = Math.sin(dLat / 2) * Math.sin(dLat / 2)
                + Math.cos(Math.toRadians(a[0])) * Math.cos(Math.toRadians(b[0])) * Math.sin(dLon / 2) * Math.sin(dLon / 2);
        return 2 * r * Math.asin(Math.sqrt(h));
    }

    public static int driveMin(double[] a, double[] b, double kmh) {
        return (int) Math.round(km(a, b) * ROAD / Math.max(8, kmh) * 60);
    }

    /**
     * @param here    driver's position (GPS), or null to use the pickup point instead
     * @param pickup  pickup point (may be null if here is known)
     * @param drop    drop-off point
     * @param nowMin  minute of the day
     * @param sunsetMin minute of the day when it gets dark
     */
    public static Result of(double[] here, double[] pickup, double[] drop, double[] home, int offerMin, double net,
                            int nowMin, int sunsetMin, Profile p, double kmh) {
        Result r = new Result();
        r.approx = here == null;
        double[] from = here != null ? here : pickup;
        if (from == null || drop == null || home == null) return null;
        int base = driveMin(from, home, kmh);
        int with = offerMin + driveMin(drop, home, kmh);
        r.homeNowMin = nowMin + base;
        r.arriveMin = nowMin + with;
        r.extraMin = Math.max(0, with - base);
        r.closerKm = km(from, home) - km(drop, home);
        r.perExtraHour = net / (Math.max(5, r.extraMin) / 60.0);
        boolean dark = nowMin + offerMin >= sunsetMin;   // the trip ends after dark
        boolean closer = r.closerKm >= 0.5;
        if (r.arriveMin > p.arriveByMin) r.kind = LATE;
        else if (p.strictAfterDark && dark && !closer) r.kind = DARK;
        else if (closer && (r.extraMin <= 10 || r.perExtraHour >= p.targetPerHour)) r.kind = ON_WAY;
        else if (r.perExtraHour >= p.targetPerHour && r.extraMin <= p.maxExtraMin) r.kind = OK;
        else if (r.extraMin <= p.maxExtraMin) r.kind = DETOUR;
        else r.kind = AWAY;
        return r;
    }

    /** Learned speed from the driver's own trips (km, seconds); default until 5 usable trips. */
    public static double learnedKmh(java.util.List<double[]> kmSeconds) {
        double km = 0, h = 0;
        int n = 0;
        for (double[] t : kmSeconds) {
            if (t[0] < 1 || t[1] < 120) continue;
            double v = t[0] / (t[1] / 3600.0);
            if (v < 8 || v > 70) continue;
            km += t[0]; h += t[1] / 3600.0; n++;
        }
        if (n < 5 || h <= 0) return DEFAULT_KMH;
        return Math.max(12, Math.min(45, km / h));
    }

    /** Minute of the day the sun sets (local time) at a latitude/longitude. NOAA approximation, ±2 min. */
    public static int sunsetMin(Calendar day, double lat, double lng) {
        int n = day.get(Calendar.DAY_OF_YEAR);
        double tzHours = day.getTimeZone().getOffset(day.getTimeInMillis()) / 3600000.0;
        double g = 2 * Math.PI / 365 * (n - 1);
        double eqTime = 229.18 * (0.000075 + 0.001868 * Math.cos(g) - 0.032077 * Math.sin(g)
                - 0.014615 * Math.cos(2 * g) - 0.040849 * Math.sin(2 * g));
        double decl = 0.006918 - 0.399912 * Math.cos(g) + 0.070257 * Math.sin(g) - 0.006758 * Math.cos(2 * g)
                + 0.000907 * Math.sin(2 * g) - 0.002697 * Math.cos(3 * g) + 0.00148 * Math.sin(3 * g);
        double latR = Math.toRadians(lat);
        double cosH = (Math.cos(Math.toRadians(90.833)) / (Math.cos(latR) * Math.cos(decl))) - Math.tan(latR) * Math.tan(decl);
        double ha = Math.toDegrees(Math.acos(Math.max(-1, Math.min(1, cosH))));
        double utcMin = 720 - 4 * (lng - ha) - eqTime;
        return (int) Math.round(utcMin + tzHours * 60);
    }

    public static String clock24(int minOfDay) {
        int m = ((minOfDay % 1440) + 1440) % 1440;
        return String.format(java.util.Locale.US, "%d:%02d", m / 60, m % 60);
    }

    /** "15:00", "15", "3:30 pm", "6:30pm" → minute of the day, or -1. */
    public static int parseClock(String s) {
        if (s == null) return -1;
        String t = s.trim().toLowerCase(java.util.Locale.ROOT).replace(".", "").replace(" ", "");
        boolean pm = t.endsWith("pm"), am = t.endsWith("am");
        if (pm || am) t = t.substring(0, t.length() - 2);
        try {
            String[] p = t.split("[:h]");
            int h = Integer.parseInt(p[0]);
            int m = p.length > 1 && !p[1].isEmpty() ? Integer.parseInt(p[1]) : 0;
            if (pm && h < 12) h += 12;
            if (am && h == 12) h = 0;
            if (h < 0 || h > 23 || m < 0 || m > 59) return -1;
            return h * 60 + m;
        } catch (Exception e) { return -1; }
    }

    public static String clock(int minOfDay) {
        int m = ((minOfDay % 1440) + 1440) % 1440;
        int h = m / 60, mm = m % 60;
        int h12 = h % 12 == 0 ? 12 : h % 12;
        return h12 + ":" + (mm < 10 ? "0" : "") + mm + (h < 12 ? " am" : " pm");
    }
}
