package com.copilotocr;

import java.util.ArrayList;
import java.util.List;
import java.util.regex.Pattern;

/** A risk zone the driver defined, matched by place names Uber prints on the card. Pure Java. */
public class Zone {
    public static final String DANGER = "DANGER", CAUTION = "CAUTION";
    public static final String BOTH = "BOTH", PICKUP = "PICKUP", DROPOFF = "DROPOFF";

    public String label = "";
    /** Comma-separated place names, e.g. "PAVAS, LEON XIII". Accents/case don't matter. */
    public String terms = "";
    public String level = DANGER;
    public String appliesTo = BOTH;
    /** Active hours [startHour, endHour). -1 = all day. Wraps past midnight (20 -> 5). */
    public int startHour = -1, endHour = -1;
    public String note = "";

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

    /** True if Uber's location text ("TREJOS - SAN RAFAEL - ESCAZU") falls in this zone. */
    public boolean matches(String location) {
        String loc = Text.norm(location);
        if (loc.isEmpty()) return false;
        List<String> segments = new ArrayList<>();
        for (String s : loc.split("[-,/]")) { String t = s.trim(); if (!t.isEmpty()) segments.add(t); }
        for (String raw : terms.split(",")) {
            String term = Text.norm(raw);
            if (term.isEmpty()) continue;
            for (String seg : segments) if (seg.equals(term)) return true;
            if (term.length() >= 4 && Pattern.compile("\\b" + Pattern.quote(term) + "\\b").matcher(loc).find()) return true;
        }
        return false;
    }
}
