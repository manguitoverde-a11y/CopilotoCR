package com.copilotocr;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * "Top" offers: good deals by market standards, whatever the driver's own settings.
 * Starts from research (Costa Rican drivers are paid about ₡160–500 per km, ₡500 at peak; IDB/Ipsos/Uber
 * put the average at about ₡4.100 per connected hour), then learns from the offers this phone has seen:
 * the best 10% of them, by time of day. Pure Java.
 */
public final class Market {
    private Market() {}

    /** Near the top of the ₡160–500/km range reported by Costa Rica's platform-driver association. */
    public static final double RESEARCH_TOP_PER_KM = 350;
    /** Learned bar never drops below this: "top" must still be a decent deal. */
    public static final double FLOOR_PER_KM = 220;
    public static final int LEARN_AFTER = 100, BAND_MIN = 30;

    /** Time-of-day bands: early (5–9), morning (9–12), midday (12–15), afternoon (15–18), evening (18–21), night. */
    public static int band(int hour) {
        if (hour >= 5 && hour < 9) return 0;
        if (hour >= 9 && hour < 12) return 1;
        if (hour >= 12 && hour < 15) return 2;
        if (hour >= 15 && hour < 18) return 3;
        if (hour >= 18 && hour < 21) return 4;
        return 5;
    }

    /** What an offer pays per km, pickup included. */
    public static double perKm(Offer o) { return o.totalKm > 0 ? o.fare / o.totalKm : 0; }

    /**
     * @param history {farePerKm, hourOfDay} of past offers
     * @return the ₡/km an offer must reach to be "top" at this hour
     */
    public static double topPerKm(List<double[]> history, int hour) {
        if (history == null || history.size() < LEARN_AFTER) return RESEARCH_TOP_PER_KM;
        List<Double> inBand = new ArrayList<>(), all = new ArrayList<>();
        int b = band(hour);
        for (double[] r : history) {
            if (r[0] <= 0) continue;
            all.add(r[0]);
            if (band((int) r[1]) == b) inBand.add(r[0]);
        }
        List<Double> use = inBand.size() >= BAND_MIN ? inBand : all;
        if (use.size() < BAND_MIN) return RESEARCH_TOP_PER_KM;
        return Math.max(FLOOR_PER_KM, percentile(use, 0.9));
    }

    public static boolean learned(List<double[]> history) { return history != null && history.size() >= LEARN_AFTER; }

    public static double percentile(List<Double> values, double q) {
        List<Double> s = new ArrayList<>(values);
        Collections.sort(s);
        if (s.isEmpty()) return 0;
        int i = (int) Math.floor(q * (s.size() - 1));
        return s.get(Math.max(0, Math.min(s.size() - 1, i)));
    }

    /** Settings advice from the driver's own offers. */
    public static final class GoalAdvice {
        public int offers;          // how many offers it is based on
        public int pctReaching;     // % of offers that reach the hourly goal
        public double median;       // half of the offers pay at least this net/h
        public double suggested;    // a reachable goal (0 = the current goal is fine)
    }

    public static final int ADVICE_AFTER = 50;

    /** @param netPerHour net ₡/h of past offers; null when there are too few to say anything. */
    public static GoalAdvice advice(List<Double> netPerHour, double goal) {
        if (netPerHour == null || netPerHour.size() < ADVICE_AFTER) return null;
        GoalAdvice a = new GoalAdvice();
        a.offers = netPerHour.size();
        int reach = 0;
        for (double v : netPerHour) if (v >= goal) reach++;
        a.pctReaching = Math.round(100f * reach / a.offers);
        a.median = percentile(netPerHour, 0.5);
        // If fewer than 1 in 5 offers reach the goal, suggest the level the best 25% reach, in ₡500 steps
        if (a.pctReaching < 20) a.suggested = Math.max(1000, Math.floor(percentile(netPerHour, 0.75) / 500) * 500);
        return a;
    }
}
