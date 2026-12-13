package com.copilotocr;

import java.util.List;
import java.util.Locale;

/**
 * Uber's weekly earnings summary ("7 dic - 14 dic · 71.749,03 CRC · Conectado 13 h 32 m · Viajes 32 ·
 * Tarifa neta · Incentivos · Ganancias totales"). It is plain readable text, and it is Uber's own record:
 * exact hours online, trips, and incentives kept apart from fares. Pure Java.
 */
public final class Weekly {
    private Weekly() {}

    public static final class Week {
        public String label = "";      // "7 dic - 14 dic"
        public double total, fares, incentives;
        public double onlineMin;
        public int trips;

        /** ₡ per hour online, everything included. */
        public double perHour() { return onlineMin > 0 ? total / (onlineMin / 60.0) : -1; }
        /** ₡ per hour from fares only: what driving pays without bonuses. */
        public double faresPerHour() { return onlineMin > 0 ? fares / (onlineMin / 60.0) : -1; }
        public double perTrip() { return trips > 0 ? fares / trips : -1; }

        public String serialize() {
            return String.format(Locale.US, "%s|%.2f|%.2f|%.2f|%.1f|%d", label, total, fares, incentives, onlineMin, trips);
        }

        public static Week parse(String s) {
            try {
                String[] p = s.split("\\|");
                Week w = new Week();
                w.label = p[0]; w.total = Double.parseDouble(p[1]); w.fares = Double.parseDouble(p[2]);
                w.incentives = Double.parseDouble(p[3]); w.onlineMin = Double.parseDouble(p[4]); w.trips = Integer.parseInt(p[5]);
                return w;
            } catch (Exception e) { return null; }
        }
    }

    public static boolean isWeekly(List<String> texts) {
        boolean total = false, online = false;
        for (String t : texts) {
            String l = t.trim().toLowerCase(Locale.ROOT);
            if (l.equals("ganancias totales") || l.equals("total earnings")) total = true;
            if (l.equals("conectado") || l.equals("online")) online = true;
        }
        return total && online;
    }

    /** @return the week, or null when the screen isn't complete enough (hours and total are required). */
    public static Week read(List<String> texts) {
        Week w = new Week();
        for (int i = 0; i < texts.size(); i++) {
            String l = texts.get(i).trim().toLowerCase(Locale.ROOT);
            String next = i + 1 < texts.size() ? texts.get(i + 1).trim() : "";
            if (w.label.isEmpty() && l.matches("\\d{1,2} [a-záéíóú.]{3,5} ?- ?\\d{1,2} [a-záéíóú.]{3,5}")) w.label = texts.get(i).trim();
            else if (l.equals("conectado") || l.equals("online")) w.onlineMin = minutes(next);
            else if (l.equals("viajes") || l.equals("trips")) { try { w.trips = Integer.parseInt(next.replaceAll("[^0-9]", "")); } catch (Exception ignored) {} }
            else if (l.startsWith("tarifa neta") || l.startsWith("net fare")) w.fares = Text.money(next);
            else if (l.startsWith("incentivo") || l.startsWith("promoci") || l.startsWith("incentive")) w.incentives += Text.money(next);
            else if (l.startsWith("ganancias totales") || l.startsWith("total earnings")) {
                double inline = Text.money(texts.get(i));
                w.total = inline > 0 ? inline : Text.money(next);
            }
        }
        if (w.total <= 0 || w.onlineMin <= 0) return null;
        if (w.fares <= 0) w.fares = Math.max(0, w.total - w.incentives);
        return w;
    }

    /** "13 h 32 m" / "13 h" / "45 m" → minutes. */
    static double minutes(String s) {
        java.util.regex.Matcher h = java.util.regex.Pattern.compile("(\\d+)\\s*h").matcher(s);
        java.util.regex.Matcher m = java.util.regex.Pattern.compile("(\\d+)\\s*m").matcher(s);
        double out = 0;
        if (h.find()) out += Integer.parseInt(h.group(1)) * 60;
        if (m.find()) out += Integer.parseInt(m.group(1));
        return out;
    }
}
