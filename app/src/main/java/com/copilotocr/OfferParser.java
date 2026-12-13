package com.copilotocr;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Turns the text on the Uber Driver offer card into an {@link Offer}.
 * Built from the Costa Rica card layout (Spanish), with English/Portuguese fallbacks:
 *
 *   UberX
 *   1.837,53 CRC
 *   18 min • 5.0 km
 *   4,86 (271)   Verificado
 *   +400,00 CRC incluido
 *   A 12 min (3.4 km) de distancia
 *   TREJOS - SAN RAFAEL - ESCAZU
 *   Viaje: 6 min (1.6 km)
 *   ESCAZU -ESCAZU
 *   Me interesa
 */
public final class OfferParser {
    private OfferParser() {}

    private static final int CI = Pattern.CASE_INSENSITIVE | Pattern.UNICODE_CASE;
    private static final String N = "(\\d[\\d.,]*)";
    private static final String DUR = "(?:(\\d+)\\s*h(?:r|rs|ora|oras)?\\s*)?(\\d+)\\s*min";

    private static final Pattern FARE_CRC = Pattern.compile(N + "\\s*CRC", CI);
    private static final Pattern FARE_SYM = Pattern.compile("₡\\s*" + N);
    private static final Pattern BOOST = Pattern.compile("\\+\\s*₡?\\s*" + N + "\\s*(?:CRC)?\\s*(?:incluido|included|incluído)", CI);
    private static final Pattern TOTAL = Pattern.compile("(?:^|\\s)" + DUR + "\\s*[•·\\-]\\s*" + N + "\\s*km", CI);
    private static final Pattern PICKUP = Pattern.compile(DUR + "\\s*\\(" + N + "\\s*km\\)\\s*(?:de distancia|away|de dist)", CI);
    private static final Pattern TRIP = Pattern.compile("(?:Viaje|Trip|Viagem)\\s*:?\\s*" + DUR + "\\s*\\(" + N + "\\s*km\\)", CI);
    /** "Verificado" / "Verified", allowing small OCR slips (verifcado, verificada). */
    private static final Pattern VERIFIED = Pattern.compile("ver[il1]f[il1]?c?ad[oa]|verified");
    private static final Pattern RATING = Pattern.compile("(\\d[.,]\\d{1,2})\\s*\\((\\d[\\d.,]*)\\)");
    private static final Pattern PRODUCT = Pattern.compile("^(Uber\\s?[A-Za-z]+|Comfort|Flash|Moto[A-Za-z]*|Black|XL)$", CI);
    /** Prefix the reader puts on icon descriptions (contentDescription of nodes without text). */
    public static final String ICON = "@@icon:";
    private static final Pattern ALERT = Pattern.compile("alerta|advert|warning|alert|peligro|precauc|cuidado|seguridad", CI);
    private static final Pattern CASH = Pattern.compile("\\b(efectivo|cash|dinheiro)\\b", CI);
    private static final Pattern HAS_DUR =Pattern.compile("\\d+\\s*min", CI);

    private static int minutes(Matcher m, int hGroup, int mGroup) {
        int h = m.group(hGroup) != null ? Integer.parseInt(m.group(hGroup)) : 0;
        return h * 60 + Integer.parseInt(m.group(mGroup));
    }

    private static boolean looksLikeLocation(String s) {
        String l = s.toLowerCase(Locale.ROOT);
        return !s.startsWith(ICON) && s.length() >= 3
                && !HAS_DUR.matcher(s).find()
                && !l.contains("crc") && !s.contains("₡")
                && !l.contains("me interesa") && !l.contains("aceptar") && !l.contains("accept")
                && s.matches(".*[A-Za-zÁÉÍÓÚÑáéíóúñ].*");
    }

    private static final Pattern PAREN = Pattern.compile("\\(([^)]*?)\\s*(km|min)\\)", CI);

    /**
     * Fixes typical text-recognition slips in numbers: "(l6 km)" → "(1.6 km)" is not guessable, but
     * letters that look like digits are: l/I/| → 1, O/o → 0, S → 5 inside "(… km)" and before "min".
     */
    static List<String> ocrClean(List<String> in) {
        List<String> out = new ArrayList<>();
        for (String line : in) {
            if (line.startsWith(ICON)) { out.add(line); continue; }
            String l = line.replace('·', '•').replace("•", " • ").replaceAll("\\s+", " ").trim();
            Matcher m = PAREN.matcher(l);
            StringBuffer sb = new StringBuffer();
            while (m.find()) {
                String num = m.group(1).replaceAll("[lI|]", "1").replaceAll("[Oo]", "0").replace('S', '5').replace(" ", "");
                m.appendReplacement(sb, Matcher.quoteReplacement("(" + num + " " + m.group(2) + ")"));
            }
            m.appendTail(sb);
            String fixed = sb.toString().replaceAll("^A(\\d)", "A $1"); // "A4 min" → "A 4 min"
            // A fare's leading "1." read as a letter: "L768,54 CRC" / "l.768,54 CRC" → "1.768,54 CRC"
            fixed = fixed.replaceAll("^[LlI|!]\\.?(\\d{3}[.,]\\d{2}\\s*CRC)", "1.$1");
            out.add(fixed);
        }
        return out;
    }

    private static final Pattern UNIT = Pattern.compile("^(CRC|₡|km|min|[•·]|\\(\\d[\\d.,]*\\))$", CI);
    private static final Pattern BARE_NUMBER = Pattern.compile("^\\d[\\d.,]*$");

    /**
     * Uber may draw a value and its unit as separate pieces ("3.294" + "CRC", "30 min" + "•" + "13.7 km",
     * "4,88" + "(1248)"). Glue those pieces back into the lines the parser expects.
     */
    static List<String> mergeFragments(List<String> in) {
        List<String> out = new ArrayList<>();
        for (int i = 0; i < in.size(); i++) {
            String cur = in.get(i);
            if (cur.startsWith(ICON)) { out.add(cur); continue; }
            while (i + 1 < in.size() && !in.get(i + 1).startsWith(ICON)) {
                String next = in.get(i + 1);
                boolean glue = (BARE_NUMBER.matcher(cur).matches() && UNIT.matcher(next).matches())
                        || cur.endsWith("•") || cur.endsWith("·")
                        || next.equals("•") || next.equals("·")
                        || ((next.startsWith("•") || next.startsWith("·")) && cur.matches("(?i).*\\d\\s*min$"))
                        || (next.equalsIgnoreCase("CRC") && cur.matches(".*\\d$"))
                        || (next.matches("^\\(\\d[\\d.,]*\\)$") && cur.matches("^\\d[.,]\\d{1,2}$"));
                if (!glue) break;
                cur = cur + " " + next;
                i++;
            }
            out.add(cur);
        }
        return out;
    }

    /**
     * The address after a pickup or trip line, joined across a wrap: Uber breaks long addresses over two
     * lines ("AEROPUERTO JUAN SANTAMARIA - RIO" / "SEGUNDO - ALAJUELA"); without the second line the canton is
     * lost and zones can't match. Joins only an all-caps continuation with a dash, or after a trailing dash.
     */
    private static String location(List<String> lines, int i) {
        int k = i + 1;
        while (k < lines.size() && k <= i + 3 && lines.get(k).startsWith(ICON)) k++;
        if (k >= lines.size() || k > i + 3) return null;
        String first = lines.get(k);
        if (!looksLikeLocation(first)) return null;
        int j = k + 1;
        while (j < lines.size() && j <= k + 2 && lines.get(j).startsWith(ICON)) j++;
        if (j < lines.size()) {
            String next = lines.get(j).trim();
            boolean caps = next.length() >= 4 && next.equals(next.toUpperCase(Locale.ROOT)) && next.matches(".*[A-ZÁÉÍÓÚÑ]{3,}.*");
            boolean notData = !next.matches("(?i).*(viaje|distancia|crc|₡|\\d\\s*min|\\d\\s*km).*");
            if (notData && caps && (first.trim().endsWith("-") || next.contains("-"))) {
                return (first.trim() + " " + next).replaceAll("\\s*-\\s*$", "").replaceAll("\\s+", " ").trim();
            }
        }
        return first;
    }

    private static String nextText(List<String> lines, int i) {
        for (int k = i + 1; k < lines.size() && k <= i + 3; k++) if (!lines.get(k).startsWith(ICON)) return lines.get(k);
        return null;
    }

    /**
     * Same offer read twice? Uber's card slides in, and a screenshot taken mid-animation can miss the top
     * (pickup) or bottom (destination) lines. Same fare, same pickup/trip minutes and nearly the same trip km
     * means it's the same offer, not a new one.
     */
    public static boolean sameOffer(Offer a, Offer b) {
        if (a == null || b == null) return false;
        return Math.abs(a.fare - b.fare) < 1 && a.tripMin == b.tripMin && Math.abs(a.pickupMin - b.pickupMin) <= 1
                && Math.abs(a.tripKm - b.tripKm) < 0.25;
    }

    /** A place as Uber prints it: "DISTRICT - CANTON" (or with a street first). */
    private static boolean wellFormedPlace(String s) {
        return s != null && s.matches(".*[A-ZÁÉÍÓÚÑ]{3,}\\s*-\\s*[A-ZÁÉÍÓÚÑ]{3,}.*");
    }

    /** Fills what {@code keep} is missing from a second reading of the same offer. @return true if anything changed. */
    public static boolean mergeInto(Offer keep, Offer more) {
        boolean ch = false;
        if (keep.pickupLoc.isEmpty() && !more.pickupLoc.isEmpty()
                || !wellFormedPlace(keep.pickupLoc) && wellFormedPlace(more.pickupLoc)) { keep.pickupLoc = more.pickupLoc; ch = true; }
        if (keep.dropoffLoc.isEmpty() && !more.dropoffLoc.isEmpty()
                || !wellFormedPlace(keep.dropoffLoc) && wellFormedPlace(more.dropoffLoc)) { keep.dropoffLoc = more.dropoffLoc; ch = true; }
        if (keep.rating == 0 && more.rating > 0) { keep.rating = more.rating; keep.riderTrips = more.riderTrips; ch = true; }
        if (!keep.verified && more.verified) { keep.verified = true; ch = true; }
        if (!keep.cash && more.cash) { keep.cash = true; ch = true; }
        if (!keep.uberAlertPickup && more.uberAlertPickup) { keep.uberAlertPickup = true; ch = true; }
        if (!keep.uberAlertDropoff && more.uberAlertDropoff) { keep.uberAlertDropoff = true; ch = true; }
        if (keep.boost == 0 && more.boost > 0) { keep.boost = more.boost; ch = true; }
        if (keep.product.isEmpty() && !more.product.isEmpty()) { keep.product = more.product; ch = true; }
        return ch;
    }

    /** @return the parsed offer, or null if this screen is not an offer card. */
    public static Offer parse(List<String> raw) {
        List<String> lines = new ArrayList<>();
        for (String r : raw) {
            if (r == null) continue;
            for (String p : r.split("\\n")) {
                String t = p.trim();
                if (!t.isEmpty()) lines.add(t);
            }
        }

        lines = mergeFragments(ocrClean(lines));
        Offer o = new Offer();
        List<double[]> fareCandidates = new ArrayList<>(); // {lineIndex, value}
        int totalIdx = -1, pickupIdx = -1, tripIdx = -1;

        for (int i = 0; i < lines.size(); i++) {
            String line = lines.get(i);
            String low = line.toLowerCase(Locale.ROOT);
            if (line.startsWith(ICON)) {
                if (ALERT.matcher(line).find() && pickupIdx >= 0) {
                    if (tripIdx < 0) o.uberAlertPickup = true; else o.uberAlertDropoff = true;
                }
                continue;
            }

            Matcher m = BOOST.matcher(line);
            if (m.find()) {
                o.boost = Text.money(m.group(1));
                // Uber puts the rating chip and the surge chip side by side: the reader may return them as one
                // line ("* 4,93 (1175) +1.450,00 CRC incluido"). Keep reading what's left for the rating.
                line = (line.substring(0, m.start()) + " " + line.substring(m.end())).trim();
                low = line.toLowerCase(Locale.ROOT);
                if (line.isEmpty() || line.startsWith("+")) continue;
                m = RATING.matcher(line);
                if (o.rating == 0 && m.find()) {
                    o.rating = Text.num(m.group(1));
                    o.riderTrips = (int) Text.money(m.group(2));
                }
                if (VERIFIED.matcher(low).find()) o.verified = true;
                if (CASH.matcher(line).find()) o.cash = true;
                continue;
            }

            if (!line.startsWith("+")) {
                m = FARE_CRC.matcher(line);
                if (m.find()) fareCandidates.add(new double[]{i, Text.money(m.group(1))});
                else {
                    m = FARE_SYM.matcher(line);
                    if (m.find() && !HAS_DUR.matcher(line).find()) fareCandidates.add(new double[]{i, Text.money(m.group(1))});
                }
            }

            m = TOTAL.matcher(line);
            if (totalIdx < 0 && !line.contains("(") && m.find()) { o.totalMin = minutes(m, 1, 2); o.totalKm = Text.num(m.group(3)); totalIdx = i; continue; }

            m = TRIP.matcher(line);
            if (tripIdx < 0 && m.find()) {
                o.tripMin = minutes(m, 1, 2); o.tripKm = Text.num(m.group(3)); tripIdx = i;
                String next = location(lines, i);
                if (next != null) o.dropoffLoc = next;
                continue;
            }

            m = PICKUP.matcher(line);
            if (pickupIdx < 0 && m.find()) {
                o.pickupMin = minutes(m, 1, 2); o.pickupKm = Text.num(m.group(3)); pickupIdx = i;
                String next = location(lines, i);
                if (next != null) o.pickupLoc = next;
                continue;
            }

            m = RATING.matcher(line);
            if (o.rating == 0 && m.find()) {
                o.rating = Text.num(m.group(1));
                o.riderTrips = (int) Text.money(m.group(2));
            }
            if (low.contains("nuevo usuario") || low.equals("nuevo") || low.contains("new rider")) o.riderTrips = 0;
            if (VERIFIED.matcher(low).find()) o.verified = true;
            if (CASH.matcher(line).find()) o.cash = true;
            if (o.product.isEmpty() && PRODUCT.matcher(line).matches()) o.product = line;
        }

        if (tripIdx < 0 && totalIdx < 0) return null;

        // The fare is the CRC amount closest above the "18 min • 5.0 km" line
        // (avoids grabbing the daily-earnings pill elsewhere on the screen).
        int anchor = totalIdx >= 0 ? totalIdx : (pickupIdx >= 0 ? pickupIdx : tripIdx);
        for (double[] c : fareCandidates) if (c[0] < anchor) o.fare = c[1];
        if (o.fare == 0 && !fareCandidates.isEmpty()) o.fare = fareCandidates.get(0)[1];
        if (o.fare <= 0) return null;

        if (o.totalKm == 0) { o.totalKm = o.pickupKm + o.tripKm; o.totalMin = o.pickupMin + o.tripMin; }
        if (o.pickupKm == 0 && o.tripKm > 0 && o.totalKm > o.tripKm) {
            o.pickupKm = Math.round((o.totalKm - o.tripKm) * 10) / 10.0;
            o.pickupMin = Math.max(0, o.totalMin - o.tripMin);
        }
        if (o.tripKm == 0) { o.tripKm = Math.max(0, o.totalKm - o.pickupKm); o.tripMin = Math.max(0, o.totalMin - o.pickupMin); }
        if (o.totalMin <= 0 || o.totalKm <= 0) return null;
        return o;
    }

    private static boolean kmOk(double sum, double total) { return Math.abs(sum - total) <= 0.3 + 0.03 * total; }

    private static double r1(double v) { return Math.round(v * 10) / 10.0; }

    /**
     * Don't guess: Uber's own numbers must add up (pickup + trip = total, in km and minutes) and the fare
     * must be plausible. A lost decimal point ("16 km" read for "1.6 km") is repaired when the other two
     * numbers prove it; anything else that doesn't add up is rejected so the screen is read again.
     */
    public static boolean consistent(Offer o) {
        if (o.fare < 300 || o.fare > 300000) return false;
        // A fare that lost its decimal comma ("2.217,55" read as 221755) is far above anything Uber pays per km
        double km = o.tripKm > 0 ? o.tripKm : o.totalKm;
        if (km > 0 && o.fare > 4000 + 3000 * km) {
            if (o.fare / 100 <= 4000 + 3000 * km && o.fare / 100 >= 140 * km) o.fare = Math.round(o.fare) / 100.0;
            else return false;
        }
        if (o.pickupKm > 0 && o.tripKm > 0 && !kmOk(o.pickupKm + o.tripKm, o.totalKm)) {
            if (kmOk(o.pickupKm / 10 + o.tripKm, o.totalKm)) o.pickupKm = r1(o.pickupKm / 10);
            else if (kmOk(o.pickupKm + o.tripKm / 10, o.totalKm)) o.tripKm = r1(o.tripKm / 10);
            else if (kmOk(o.pickupKm + o.tripKm, o.totalKm / 10)) o.totalKm = r1(o.totalKm / 10);
            else return false;
        }
        if (o.pickupMin > 0 && o.tripMin > 0 && Math.abs(o.pickupMin + o.tripMin - o.totalMin) > 2) return false;
        // Uber pays well over ₡140 per km of the trip itself (₡260–400 seen): a lower fare lost a digit
        if (o.tripKm > 0 && o.fare < 140 * o.tripKm) return false;
        // A trip can't average much over 100 km/h in the city: catches a total that lost its decimal point
        return o.totalKm <= Math.max(3, o.totalMin * 1.8);
    }
}
