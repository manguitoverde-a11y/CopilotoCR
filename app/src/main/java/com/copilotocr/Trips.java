package com.copilotocr;

import java.util.ArrayList;
import java.util.Calendar;
import java.util.List;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Reads Uber's "Historial de ganancias" screen — the real record of trips: what each paid, product, duration,
 * km, start time, and cancellations ("0,00 CRC · El usuario canceló"). Unlike the offer card, Uber does not
 * hide this screen, so it is read from the screen's own text, no screenshot needed. Pure Java.
 */
public final class Trips {
    private Trips() {}

    public static final class Trip {
        public long ts;            // day + start time, local
        public double amount;      // CRC paid
        public String product = "";
        public int seconds;
        public double km;
        public boolean cancelled;
        public String note = "";   // e.g. "El usuario canceló", "Se volvió a calcular"

        public String key() { return ts + "|" + Math.round(amount * 100); }

        /** Incentives and promotions ("Promoción", "Incentivo"): money you earned, but not a trip you drove. */
        public boolean isBonus() {
            String p = product.toLowerCase(java.util.Locale.ROOT);
            return seconds == 0 && km == 0 && amount > 0
                    && (p.contains("promoci") || p.contains("incentiv") || p.contains("bono") || p.contains("ajuste") || p.contains("promotion"));
        }
    }

    private static final Pattern DAY = Pattern.compile("(?i)^(?:[a-zá-ú]{2,4}\\.?,\\s*)?(\\d{1,2})\\s+de\\s+([a-zá-ú]{3,})");
    private static final Pattern TIME = Pattern.compile("^(\\d{1,2}):(\\d{2})$");
    private static final Pattern MONEY = Pattern.compile("^(-?[\\d.,]+)\\s*(?:CRC|₡)$|^₡\\s*(-?[\\d.,]+)$");
    private static final Pattern H = Pattern.compile("(\\d+)\\s*h\\b"), M = Pattern.compile("(\\d+)\\s*min"), S = Pattern.compile("(\\d+)\\s*seg");
    private static final Pattern KM = Pattern.compile("([\\d.,]+)\\s*km");
    private static final String[] MONTHS = {"ene", "feb", "mar", "abr", "may", "jun", "jul", "ago", "sep", "oct", "nov", "dic"};

    /** True if this Uber screen is the earnings history (so it can be read, and needs no screenshot). */
    public static boolean isHistory(List<String> texts) {
        for (String t : texts) if (t != null && t.trim().equalsIgnoreCase("Historial de ganancias")) return true;
        return false;
    }

    /**
     * @param rows {idSuffix, text} in screen order (id may be empty)
     * @param now  current time, to place "8 de dic" in the right year and to read "Hoy"/"Ayer"
     */
    public static List<Trip> parse(List<String[]> rows, long now) {
        List<Trip> out = new ArrayList<>();
        long day = -1;
        Trip cur = null;
        for (String[] r : rows) {
            String id = r[0] == null ? "" : r[0];
            String t = clean(r[1]);
            if (t.isEmpty()) continue;
            String low = t.toLowerCase(Locale.ROOT);
            if (id.endsWith("ub__styled_text") || low.equals("hoy") || low.equals("ayer")) {
                long d = dayOf(t, now);
                if (d > 0) { day = d; continue; }
            }
            if (day < 0) continue;
            if (id.endsWith("icon_link_title") || (id.isEmpty() && MONEY.matcher(t).matches())) {
                Matcher m = MONEY.matcher(t);
                if (m.matches()) {
                    cur = new Trip();
                    cur.ts = day;
                    cur.amount = Text.money(m.group(1) != null ? m.group(1) : m.group(2));
                    out.add(cur);
                }
                continue;
            }
            if (cur == null) continue;
            if (id.endsWith("badge_text_view")) { cur.note = t; continue; }
            if (id.endsWith("icon_link_subtitle") || t.contains("·")) {
                String[] parts = t.split("\\s*·\\s*");
                cur.product = parts[0];
                for (int i = 1; i < parts.length; i++) {
                    String p = parts[i];
                    String pl = p.toLowerCase(Locale.ROOT);
                    if (pl.contains("cancel")) { cur.cancelled = true; cur.note = p; continue; }
                    Matcher km = KM.matcher(p);
                    if (km.find()) { cur.km = Text.num(km.group(1).replace(",", ".")); continue; }
                    int s = seconds(p);
                    if (s > 0) cur.seconds = s;
                }
                if (cur.amount == 0 && cur.seconds == 0 && cur.km == 0) cur.cancelled = true;
                continue;
            }
            Matcher tm = TIME.matcher(t);
            if (tm.matches() && (id.endsWith("tertiary_title") || id.isEmpty())) {
                Calendar c = Calendar.getInstance();
                c.setTimeInMillis(day);
                c.set(Calendar.HOUR_OF_DAY, Integer.parseInt(tm.group(1)));
                c.set(Calendar.MINUTE, Integer.parseInt(tm.group(2)));
                cur.ts = c.getTimeInMillis();
            }
        }
        return out;
    }

    static int seconds(String p) {
        int s = 0;
        Matcher m = H.matcher(p); if (m.find()) s += Integer.parseInt(m.group(1)) * 3600;
        m = M.matcher(p); if (m.find()) s += Integer.parseInt(m.group(1)) * 60;
        m = S.matcher(p); if (m.find()) s += Integer.parseInt(m.group(1));
        return s;
    }

    /** Strips Unicode direction marks Uber wraps values in (⁨ ⁩). */
    static String clean(String s) {
        return s == null ? "" : s.replaceAll("[\\u2066-\\u2069\\u200E\\u200F]", "").trim();
    }

    static long dayOf(String t, long now) {
        String low = t.toLowerCase(Locale.ROOT).trim();
        if (low.equals("hoy") || low.equals("today")) return Days.dayStart(now);
        if (low.equals("ayer") || low.equals("yesterday")) return Days.dayStart(Days.dayStart(now) - 3600_000L);
        Matcher m = DAY.matcher(low);
        if (!m.find()) return -1;
        int dom = Integer.parseInt(m.group(1));
        String mon = m.group(2).substring(0, 3).replace("set", "sep");
        int month = -1;
        for (int i = 0; i < 12; i++) if (MONTHS[i].equals(mon)) month = i;
        if (month < 0) return -1;
        Calendar c = Calendar.getInstance();
        c.setTimeInMillis(now);
        int year = c.get(Calendar.YEAR);
        if (month > c.get(Calendar.MONTH)) year--; // "28 de dic" seen in January = last year
        c.clear();
        c.set(year, month, dom, 0, 0, 0);
        return c.getTimeInMillis();
    }

    /**
     * Was Copiloto's "accepted" offer really driven? Matches an offer to a completed trip that started within
     * 25 minutes after it was offered (the drive to the pickup comes first).
     */
    public static Trip match(long offerTs, List<Trip> trips) {
        Trip best = null;
        long bestGap = Long.MAX_VALUE;
        for (Trip t : trips) {
            long gap = t.ts - offerTs;
            if (gap < -5 * 60_000L || gap > 25 * 60_000L) continue; // history shows minutes only
            if (Math.abs(gap) < bestGap) { bestGap = Math.abs(gap); best = t; }
        }
        return best;
    }
}
