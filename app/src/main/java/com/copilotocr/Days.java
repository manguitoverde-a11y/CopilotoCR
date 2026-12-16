package com.copilotocr;

import java.util.Calendar;

/**
 * Real earnings per day: what Uber paid, minus the cost of the trips, divided by the hours connected —
 * waiting time included. That is the honest ₡/h, unlike a single offer's ₡/h. Pure Java.
 */
public final class Days {
    private Days() {}

    public static final long MIN = 60_000L, DAY = 24 * 60 * MIN;
    /** At least this much online time before a day's ₡/h means anything. */
    public static final double MIN_ONLINE = 15;

    public static final class Day {
        public long start;
        public double uberEarned = -1;   // Uber's own counter for that day; -1 = never seen
        public double fares;             // sum of accepted fares (fallback when Uber's counter wasn't seen)
        public double costs;             // energy + maintenance + fixed of accepted trips
        public double onlineMin;
        public int trips;
        public double bestNet;

        public double earned() { return uberEarned >= 0 ? uberEarned : fares; }
        public double net() { return Math.max(0, earned() - costs); }
        public boolean hasData() { return onlineMin >= MIN_ONLINE && earned() > 0; }
        /** Net ₡ per connected hour, waiting included; -1 = not enough data. */
        public double realPerHour() { return hasData() ? net() / (onlineMin / 60.0) : -1; }
    }

    /** A work week (Monday → Sunday, like Uber's), added up from its days. */
    public static final class WeekSum {
        public long start;               // Monday 00:00
        public double earned, net, onlineMin;
        public int trips, daysWorked;
        public double perHour() { return onlineMin >= 30 ? earned / (onlineMin / 60.0) : -1; }
        public double netPerHour() { return onlineMin >= 30 ? net / (onlineMin / 60.0) : -1; }
    }

    /** Groups days into Monday-to-Sunday weeks, newest first. Weeks with no work are left out. */
    public static java.util.List<WeekSum> weeks(java.util.List<Day> days) {
        java.util.LinkedHashMap<Long, WeekSum> map = new java.util.LinkedHashMap<>();
        for (Day d : days) {
            java.util.Calendar c = java.util.Calendar.getInstance();
            c.setTimeInMillis(d.start + 3 * 3600_000L);
            int back = (c.get(java.util.Calendar.DAY_OF_WEEK) + 5) % 7;   // Monday = 0
            long monday = dayStart(d.start - back * DAY + 3 * 3600_000L);
            WeekSum w = map.get(monday);
            if (w == null) { w = new WeekSum(); w.start = monday; map.put(monday, w); }
            if (d.earned() <= 0 && d.onlineMin <= 0) continue;
            w.earned += Math.max(0, d.earned());
            w.net += d.net();
            w.onlineMin += d.onlineMin;
            w.trips += d.trips;
            w.daysWorked++;
        }
        java.util.List<WeekSum> out = new java.util.ArrayList<>();
        for (WeekSum w : map.values()) if (w.daysWorked > 0) out.add(0, w);
        return out;
    }

    /** Projected week total if you keep today's pace: earned so far ÷ days elapsed (Mon = 1) × 7. */
    public static double weekPace(double earnedSoFar, int dayOfWeekMon1) {
        return dayOfWeekMon1 <= 0 ? earnedSoFar : earnedSoFar / dayOfWeekMon1 * 7;
    }

    /**
     * Best hours: average ₡ earned per worked day in each weekday × 3-hour block (6–9 … 21–24).
     * [weekday Mon=0..6][block 0..5]; -1 where you never worked.
     */
    public static double[][] bestHours(java.util.List<Trips.Trip> trips) {
        double[][] sum = new double[7][6];
        java.util.Set<String>[][] days = new java.util.HashSet[7][6];
        for (Trips.Trip t : trips) {
            if (t.amount <= 0) continue;
            java.util.Calendar c = java.util.Calendar.getInstance();
            c.setTimeInMillis(t.ts);
            int h = c.get(java.util.Calendar.HOUR_OF_DAY);
            if (h < 6) continue;
            int wd = (c.get(java.util.Calendar.DAY_OF_WEEK) + 5) % 7, b = Math.min(5, (h - 6) / 3);
            sum[wd][b] += t.amount;
            if (days[wd][b] == null) days[wd][b] = new java.util.HashSet<>();
            days[wd][b].add(c.get(java.util.Calendar.YEAR) + "-" + c.get(java.util.Calendar.DAY_OF_YEAR));
        }
        double[][] out = new double[7][6];
        for (int d = 0; d < 7; d++) for (int b = 0; b < 6; b++)
            out[d][b] = days[d][b] == null ? -1 : sum[d][b] / days[d][b].size();
        return out;
    }

    public static final int NO_DATA = 0, BAD = 1, OK = 2, GOOD = 3;

    /** Good day = real ₡/h at or above the hourly goal; OK = within 25% of it; else bad. */
    public static int grade(Day d, double target) {
        double r = d.realPerHour();
        if (r < 0) return NO_DATA;
        if (r >= target) return GOOD;
        if (r >= 0.75 * target) return OK;
        return BAD;
    }

    public static long dayStart(long ts) {
        Calendar c = Calendar.getInstance();
        c.setTimeInMillis(ts);
        c.set(Calendar.HOUR_OF_DAY, 0);
        c.set(Calendar.MINUTE, 0);
        c.set(Calendar.SECOND, 0);
        c.set(Calendar.MILLISECOND, 0);
        return c.getTimeInMillis();
    }

    /** Splits [start, end) at midnights: {dayStart, minutes} pairs. */
    public static java.util.List<double[]> split(long start, long end) {
        java.util.List<double[]> out = new java.util.ArrayList<>();
        long s = start;
        while (s < end) {
            long d = dayStart(s);
            long next = dayStart(d + DAY + 3 * 3600_000L); // DST-safe next midnight
            long e = Math.min(end, next);
            out.add(new double[]{d, (e - s) / (double) MIN});
            s = e;
        }
        return out;
    }

    /**
     * Online sessions from Uber's own status ("Estás conectado" / "Estás desconectado"). The status is only
     * seen while Uber is on screen (a trip with Waze open can hide it a while), so a long silence closes the session shortly after it was last seen.
     */
    public static final class Sessions {
        public static final long GAP = 45 * MIN, TAIL = 5 * MIN, MAX = 14 * 60 * MIN;
        public long since, lastSeen;

        /** Uber says online. Returns a finished session to record, or null. */
        public long[] online(long now) {
            long[] closed = null;
            if (since > 0 && now - lastSeen > GAP) {
                closed = span(since, lastSeen + TAIL);
                since = 0;
            }
            if (since == 0) since = now;
            lastSeen = now;
            return closed;
        }

        /** Uber says offline. Returns the session to record, or null. */
        public long[] offline(long now) {
            if (since == 0) return null;
            long end = now - lastSeen > GAP ? lastSeen + TAIL : now;
            long[] s = span(since, end);
            since = 0;
            return s;
        }

        /** Minutes of the open session that fall on or after dayStart. */
        public double openMinutes(long dayStart, long now) {
            if (since == 0) return 0;
            long end = Math.min(now, lastSeen + (now - lastSeen > GAP ? TAIL : GAP));
            end = Math.min(end, since + MAX);
            long s = Math.max(since, dayStart);
            return end > s ? (end - s) / (double) MIN : 0;
        }

        private static long[] span(long s, long e) {
            e = Math.min(e, s + MAX);
            return e > s ? new long[]{s, e} : null;
        }
    }
}
