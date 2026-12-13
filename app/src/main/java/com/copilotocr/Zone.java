package com.copilotocr;

import java.util.ArrayList;
import java.util.List;

/** A risk zone the driver defined, matched by place names Uber prints on the card. Pure Java. */
public class Zone {
    public static final String DANGER = "DANGER", CAUTION = "CAUTION";
    public static final String BOTH = "BOTH", PICKUP = "PICKUP", DROPOFF = "DROPOFF";

    public String label = "";
    /** Comma-separated places as Uber writes them, most precise first, e.g. "PUEBLO NUEVO - ALAJUELA - ALAJUELA". */
    public String terms = "";
    public String level = DANGER;
    public String appliesTo = BOTH;
    /** Active hours [startHour, endHour). -1 = all day. Wraps past midnight (20 -> 5). */
    public int startHour = -1, endHour = -1;
    public String note = "";
    /** Came from Copiloto's researched list (Presets), not typed by the driver. Editable all the same. */
    public boolean suggested;

    public boolean activeAt(int hour) {
        if (startHour < 0 || endHour < 0 || startHour == endHour) return true;
        if (startHour < endHour) return hour >= startHour && hour < endHour;
        return hour >= startHour || hour < endHour;
    }

    public boolean appliesTo(String side) {
        return BOTH.equals(appliesTo) || appliesTo.equals(side);
    }

    public String hoursText() {
        if (startHour < 0 || endHour < 0 || startHour == endHour) return "all day";
        return String.format("%02d:00–%02d:00", startHour, endHour);
    }

    /** Splits Uber's "NEIGHBOURHOOD - DISTRICT - CANTON" text into normalized parts. */
    public static List<String> segments(String location) {
        List<String> out = new ArrayList<>();
        for (String s : Text.norm(location).split("\\s*[-,/·]\\s*")) {
            String t = s.trim();
            if (!t.isEmpty()) out.add(t);
        }
        return out;
    }

    /**
     * Precise match. Each entry in {@link #terms} is a place written like Uber does
     * ("PUEBLO NUEVO - ALAJUELA - ALAJUELA", "SAN RAFAEL - ALAJUELA" or just "ALAJUELITA").
     * It matches only when its parts equal the END of the offer's place, so the canton is always
     * anchored: "SAN RAFAEL - ALAJUELA" never matches "TREJOS - SAN RAFAEL - ESCAZU".
     */
    public boolean matches(String location) {
        return matchesAny(terms, location);
    }

    /**
     * Uber sometimes prints only a neighbourhood with no canton ("PUEBLO NUEVO"). Then the precise match can't
     * work, but a zone that STARTS with that name may well be the place. Used for a yellow "possibly" note only.
     */
    public boolean maybe(String location) {
        List<String> loc = segments(location);
        if (loc.size() != 1 || terms == null) return false;
        for (String entry : terms.split(",")) {
            List<String> want = segments(entry);
            if (!want.isEmpty() && want.get(0).equals(loc.get(0))) return true;
        }
        return false;
    }

    public static boolean matchesAny(String entries, String location) {
        List<String> loc = segments(location);
        if (loc.isEmpty() || entries == null) return false;
        for (String entry : entries.split(",")) {
            List<String> want = segments(entry);
            if (want.isEmpty() || want.size() > loc.size()) continue;
            boolean ok = true;
            for (int i = 1; i <= want.size(); i++) {
                String w = want.get(want.size() - i);
                // "*" = any one segment: a neighbourhood whose district Uber may print either way
                if (!w.equals("*") && !w.equals(loc.get(loc.size() - i))) { ok = false; break; }
            }
            if (ok) return true;
        }
        return false;
    }
}
