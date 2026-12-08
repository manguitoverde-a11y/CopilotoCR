package com.copilotocr;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Where good offers start: groups past offers by pickup area (Uber's "DISTRICT - CANTON") and time of day,
 * and scores each area by what it pays per km. Feeds the "Dónde pagan mejor" map. Pure Java.
 */
public final class Areas {
    private Areas() {}

    public static final int ALL = -1, MORNING = 0, AFTERNOON = 1, NIGHT = 2;
    /** Fewer offers than this: shown, but not ranked (one lucky offer proves nothing). */
    public static final int MIN_TO_RANK = 3;

    /** 5–12 morning, 12–18 afternoon, 18–5 night. */
    public static int period(int hour) {
        if (hour >= 5 && hour < 12) return MORNING;
        if (hour >= 12 && hour < 18) return AFTERNOON;
        return NIGHT;
    }

    /** One past offer. */
    public static final class Row {
        public final String pickup; public final double fare, km; public final int hour;
        public Row(String pickup, double fare, double km, int hour) { this.pickup = pickup; this.fare = fare; this.km = km; this.hour = hour; }
    }

    public static final class Area {
        public String key;          // "PAVAS - SAN JOSE"
        public int offers, top;
        public double fare, km;     // sums
        public double perKm() { return km > 0 ? fare / km : 0; }
        public boolean ranked() { return offers >= MIN_TO_RANK; }
    }

    /** "C. Alexander Humboldt, PAVAS - SAN JOSE" → "PAVAS - SAN JOSE" (district and canton). */
    public static String key(String pickup) {
        if (pickup == null) return "";
        List<String> seg = Zone.segments(pickup);
        if (seg.isEmpty()) return "";
        if (seg.size() == 1) return seg.get(0);
        return seg.get(seg.size() - 2) + " - " + seg.get(seg.size() - 1);
    }

    /** Areas for one period (or ALL), best paying first; areas with too few offers go last. */
    public static List<Area> aggregate(List<Row> rows, int period, double topPerKm) {
        Map<String, Area> m = new LinkedHashMap<>();
        for (Row r : rows) {
            if (r.km <= 0 || r.fare <= 0) continue;
            if (period != ALL && period(r.hour) != period) continue;
            String k = key(r.pickup);
            if (k.isEmpty()) continue;
            Area a = m.get(k);
            if (a == null) { a = new Area(); a.key = k; m.put(k, a); }
            a.offers++;
            a.fare += r.fare;
            a.km += r.km;
            if (r.fare / r.km >= topPerKm) a.top++;
        }
        List<Area> out = new ArrayList<>(m.values());
        out.sort((x, y) -> {
            if (x.ranked() != y.ranked()) return x.ranked() ? -1 : 1;
            return Double.compare(y.perKm(), x.perKm());
        });
        return out;
    }

    /** Colour tier for the map: 3 = at the TOP bar, 2 = above the typical offer, 1 = below, 0 = too few offers. */
    public static int tier(Area a, double topPerKm, double typicalPerKm) {
        if (!a.ranked()) return 0;
        if (a.perKm() >= topPerKm) return 3;
        if (a.perKm() >= typicalPerKm) return 2;
        return 1;
    }

    /** What a typical offer pays per km across all rows of a period (median). */
    public static double typicalPerKm(List<Row> rows, int period) {
        List<Double> v = new ArrayList<>();
        for (Row r : rows) if (r.km > 0 && (period == ALL || period(r.hour) == period)) v.add(r.fare / r.km);
        return Market.percentile(v, 0.5);
    }
}
