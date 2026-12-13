package com.copilotocr;

import java.util.ArrayList;
import java.util.Calendar;
import java.util.List;
import java.util.Locale;

/** Result of judging one offer: money verdict + risk flags, in the driver's language. Pure Java. */
public class Evaluation {
    public static final String EXCELLENT = "EXCELLENT", GOOD = "GOOD", MARGINAL = "MARGINAL", BAD = "BAD";
    public static final String RISK_NONE = "NONE", RISK_CAUTION = "CAUTION", RISK_DANGER = "DANGER";

    public Offer offer;
    public String lang = I18n.ES;
    public double target = 5000;
    public double energyCost, maintCost, fixedCost, feeCost, totalCost;
    public double net, netPerHour, netPerKm, pickupShare;
    public String verdict = BAD;
    public String risk = RISK_NONE;
    public boolean headingHome;
    /** Good deal by market standards (₡ per km), whatever the driver's settings. */
    public boolean top;
    /** Risk of each end of the trip, for colouring the pickup and destination lines on the card. */
    public String pickupLevel = RISK_NONE, dropoffLevel = RISK_NONE;
    /** Pays far above normal to a place with no warning: worth a second look at the destination. */
    public boolean checkDestination;
    public double farePerKm, topPerKm = Market.RESEARCH_TOP_PER_KM;
    /** Km closer to home (+) or further (−) after this trip; null = unknown. Filled in later by geocoding. */
    public Double homeDeltaKm;
    public final List<String> riskLines = new ArrayList<>();
    public final List<String> notes = new ArrayList<>();
    /** Short phrases for the optional voice warnings. */
    public final List<String> warnings = new ArrayList<>();
    /** The single most useful note for the compact card. */
    public String keyNote = "";

    private String t(String key, Object... args) { return I18n.t(lang, key, args); }

    public static Evaluation of(Offer o, Profile p, List<Zone> zones) {
        return of(o, p, zones, Calendar.getInstance().get(Calendar.HOUR_OF_DAY), false);
    }

    public static Evaluation of(Offer o, Profile p, List<Zone> zones, int hour) {
        return of(o, p, zones, hour, false);
    }

    public static Evaluation of(Offer o, Profile p, List<Zone> zones, int hour, boolean goalReached) {
        return of(o, p, zones, hour, goalReached, Market.RESEARCH_TOP_PER_KM);
    }

    /**
     * @param goalReached today's earnings goal is met: heading-home mode switches on by itself.
     * @param topPerKm    ₡/km that makes an offer "top" (research value, or learned from past offers)
     */
    public static Evaluation of(Offer o, Profile p, List<Zone> zones, int hour, boolean goalReached, double topPerKm) {
        Evaluation e = new Evaluation();
        e.offer = o;
        e.lang = p.lang;
        e.target = p.targetPerHour;
        double hours = o.totalMin / 60.0;
        e.energyCost = o.totalKm * p.energyCostPerKm();
        e.maintCost = o.totalKm * p.maintPerKm;
        e.fixedCost = hours * p.fixedPerHour;
        e.feeCost = o.fare * p.feePercent / 100.0;
        e.totalCost = e.energyCost + e.maintCost + e.fixedCost + e.feeCost;
        e.net = o.fare - e.totalCost;
        e.netPerHour = hours > 0 ? e.net / hours : 0;
        e.netPerKm = o.totalKm > 0 ? e.net / o.totalKm : 0;
        e.pickupShare = o.totalKm > 0 ? o.pickupKm / o.totalKm : 0;

        if (e.netPerHour >= p.targetPerHour) e.verdict = GOOD;
        else if (e.netPerHour >= p.targetPerHour * p.marginalFraction) e.verdict = MARGINAL;
        else e.verdict = BAD;
        // Rainbow = great for YOUR goals: well above the hourly goal, or above it while keeping a big chunk
        // of the day's goal (a long trip that pays well beats a short one plus the wait for the next).
        // Surge alone doesn't count: it is already inside the fare.
        // Rainbow for a "big chunk" of the day needs real money too, not just 10% of a small goal
        boolean bigChunk = p.dailyGoal > 0 && e.net >= Math.max(p.chunkFraction * p.dailyGoal, 2500);
        if (e.netPerHour >= p.targetPerHour * p.excellentFactor || (GOOD.equals(e.verdict) && bigChunk))
            e.verdict = EXCELLENT;
        // Top = great by market standards, whatever the settings
        e.farePerKm = Market.perKm(o);
        e.topPerKm = topPerKm;
        e.top = e.farePerKm >= topPerKm;

        if (o.boost > 0) e.note(e.t("boost_short", Text.crc(o.boost)));
        if (e.pickupShare >= 0.5 && o.pickupKm >= 2) e.note(e.t("pickup_far"));
        if (!e.isGoodOrBetter()) {
            double needed = p.targetPerHour * hours + e.totalCost;
            e.notes.add(e.t("needs", Text.crc(needed), Text.crc(p.targetPerHour)));
        }

        // Personal distance limits
        if (p.maxPickupKm > 0 && o.pickupKm > p.maxPickupKm) {
            e.verdict = BAD;
            e.note(e.t("pickup_limit", fmt1(o.pickupKm), fmt1(p.maxPickupKm)));
        }
        if (p.maxTripKm > 0 && o.tripKm > p.maxTripKm) {
            e.verdict = BAD;
            e.note(e.t("trip_limit", fmt1(o.tripKm), fmt1(p.maxTripKm)));
        }
        // Personal time limit: pickup + trip, the whole time the offer takes
        if (p.maxTotalMin > 0 && o.totalMin > p.maxTotalMin) {
            e.verdict = BAD;
            e.note(e.t("time_limit", o.totalMin, p.maxTotalMin));
        }
        // Over one of your own limits: not a deal for you, so no TOP either
        if (BAD.equals(e.verdict) && ((p.maxPickupKm > 0 && o.pickupKm > p.maxPickupKm)
                || (p.maxTripKm > 0 && o.tripKm > p.maxTripKm) || (p.maxTotalMin > 0 && o.totalMin > p.maxTotalMin))) e.top = false;

        // Heading home: manual switch, automatic hour, or daily goal reached
        e.headingHome = p.headingHomeAt(hour) || goalReached;
        if (p.homeTerms != null && !p.homeTerms.trim().isEmpty() && !o.dropoffLoc.isEmpty()) {
            boolean inHome = Zone.matchesAny(p.homeTerms, o.dropoffLoc);
            if (e.headingHome) {
                if (inHome) e.note(e.t("home_in_heading"));
                else {
                    if (e.isGoodOrBetter()) e.verdict = MARGINAL;
                    e.note(e.t("home_out_heading"));
                    e.warnings.add(e.t("v_out_home"));
                }
            } else if (!inHome) {
                e.notes.add(e.t("home_out"));
            }
        }

        // Uber's own alert zones (most precise signal)
        if (o.uberAlertPickup) { e.uberAlert(e.t("side_pickup")); e.pickupLevel = RISK_DANGER; }
        if (o.uberAlertDropoff) { e.uberAlert(e.t("side_dropoff")); e.dropoffLevel = RISK_DANGER; }

        // The driver's own zones
        if (zones != null) {
            for (Zone z : zones) {
                if (!z.activeAt(hour)) continue;
                String lvl = Zone.DANGER.equals(z.level) ? RISK_DANGER : RISK_CAUTION;
                if (z.appliesTo(Zone.PICKUP) && z.matches(o.pickupLoc)) { e.addZone(z, e.t("side_pickup")); e.pickupLevel = worse(e.pickupLevel, lvl); }
                if (z.appliesTo(Zone.DROPOFF) && z.matches(o.dropoffLoc)) { e.addZone(z, e.t("side_dropoff")); e.dropoffLevel = worse(e.dropoffLevel, lvl); }
                // Uber printed only "PUEBLO NUEVO" (no canton): maybe your zone, so at least yellow
                if (z.appliesTo(Zone.PICKUP) && z.maybe(o.pickupLoc)) { e.maybeZone(z, e.t("side_pickup")); e.pickupLevel = worse(e.pickupLevel, RISK_CAUTION); }
                if (z.appliesTo(Zone.DROPOFF) && z.maybe(o.dropoffLoc)) { e.maybeZone(z, e.t("side_dropoff")); e.dropoffLevel = worse(e.dropoffLevel, RISK_CAUTION); }
            }
        }
        // Rider signals
        boolean fewTrips = o.riderTrips >= 0 && o.riderTrips < p.minRiderTrips;
        if (fewTrips) {
            e.riskLines.add(o.riderTrips == 0 ? e.t("new_rider") : e.t("few_trips", o.riderTrips));
            e.warnings.add(e.t("v_few"));
            boolean night = p.isNight(hour);
            // New rider + risk zone, or new rider at night = strongest warning
            if (!RISK_NONE.equals(e.risk) || night) e.risk = RISK_DANGER;
            else e.risk = RISK_CAUTION;
            if (night && RISK_NONE.equals(e.pickupLevel)) e.riskLines.add(e.t("new_rider_night"));
            // New AND not verified by Uber = red, day or night.
            if (!o.verified && p.unverifiedNewRed) {
                e.risk = RISK_DANGER;
                e.riskLines.add(e.t("new_unverified"));
            }
        }
        if (o.rating > 0 && o.rating < p.minRating) {
            e.riskLines.add(e.t("low_rating", String.format(Locale.US, "%.2f", o.rating)));
            if (RISK_NONE.equals(e.risk)) e.risk = RISK_CAUTION;
            e.warnings.add(e.t("v_low"));
        }

        // Cash is always red (decided Dec 2026): the "avoid cash" switch no longer softens it.
        if (o.cash) {
            e.riskLines.add(0, e.t("cash"));
            e.warnings.add(0, e.t("v_cash"));
            e.risk = RISK_DANGER;
            e.verdict = BAD;
        }
        // Rule with no exceptions: a warning always wins. Any risk (your zones, Uber's alert zones, new rider,
        // low rating) or any cash trip — even with "avoid cash" off — means no TOP and no rainbow, whatever it pays.
        boolean warned = !RISK_NONE.equals(e.risk) || o.cash;
        if (warned) {
            e.top = false;
            if (EXCELLENT.equals(e.verdict)) e.verdict = GOOD;
        }
        // Unusually high pay often means other drivers keep declining that destination
        // Short trips always look expensive per km (Uber's minimum fare), so only judge trips of 5 km or more
        e.checkDestination = p.checkHighPay && !warned && o.tripKm >= 5 && e.farePerKm >= topPerKm * 1.3;
        return e;
    }

    private static String worse(String a, String b) {
        if (RISK_DANGER.equals(a) || RISK_DANGER.equals(b)) return RISK_DANGER;
        if (RISK_CAUTION.equals(a) || RISK_CAUTION.equals(b)) return RISK_CAUTION;
        return RISK_NONE;
    }

    private static final java.util.regex.Pattern STREET = java.util.regex.Pattern.compile(
            "(?i)^(calle|c\\.|av\\.?|avenida|carr\\.?|carretera|ruta|autopista|diagonal|paseo|bulevar|blvd|boulevard)(\\s|$).*|.*\\d.*");
    private static final java.util.Set<String> SMALL = new java.util.HashSet<>(java.util.Arrays.asList("de", "del", "la", "las", "los", "el", "y"));

    /** "Carr. Interamericana, ULLOA - HEREDIA" → "Ulloa, Heredia"; "GUARARI - SAN FRANCISCO - HEREDIA" → "Guarari, San Francisco, Heredia". */
    public static String place(String loc) {
        if (loc == null || loc.trim().isEmpty()) return "";
        List<String> seg = new java.util.ArrayList<>();
        loc = loc.trim().replaceFirst("^[O0o°]\\s+(?=\\S)", "");   // Uber's pickup pin read as a letter: "O A vei 1, COPAN"
        for (String s : loc.split("\\s*[-,/·]\\s*")) {
            s = s.trim();
            if (!s.isEmpty()) seg.add(s);
        }
        // Street names say little at a glance; keep district/canton (but never drop everything)
        List<String> kept = new java.util.ArrayList<>();
        for (String s : seg) if (!STREET.matcher(s).matches()) kept.add(s);
        if (kept.isEmpty()) kept = seg;
        List<String> out = new java.util.ArrayList<>();
        for (String s : kept) {
            String tc = title(s);
            if (out.isEmpty() || !out.get(out.size() - 1).equalsIgnoreCase(tc)) out.add(tc); // "Escazu, Escazu" → once
        }
        while (out.size() > 3) out.remove(0);
        return String.join(", ", out);
    }

    private static String title(String s) {
        StringBuilder b = new StringBuilder();
        for (String w : s.toLowerCase(Locale.ROOT).split("\\s+")) {
            if (w.isEmpty()) continue;
            if (b.length() > 0) b.append(' ');
            if (b.length() > 0 && SMALL.contains(w)) b.append(w);
            else if (w.matches("[ivx]+")) b.append(w.toUpperCase(Locale.ROOT)); // León XIII
            else b.append(Character.toUpperCase(w.charAt(0))).append(w.substring(1));
        }
        return b.toString();
    }

    private void note(String n) {
        notes.add(n);
        keyNote = n; // the latest, most specific note wins the compact card's one line
    }

    public boolean isGoodOrBetter() { return GOOD.equals(verdict) || EXCELLENT.equals(verdict); }

    private static String fmt1(double v) { return String.format(Locale.US, "%.1f", v); }

    private void uberAlert(String side) {
        riskLines.add(0, t("uber_alert", side));
        warnings.add(0, t("v_uber_alert"));
        risk = RISK_DANGER;
    }

    private final java.util.HashMap<String, Integer> zoneLineAt = new java.util.HashMap<>();

    private void maybeZone(Zone z, String side) {
        if (zoneLineAt.containsKey(side)) return;
        zoneLineAt.put(side, riskLines.size());
        riskLines.add(t("zone_maybe", side, z.label));
        warnings.add(t("v_caution", z.label));
        if (!RISK_DANGER.equals(risk)) risk = RISK_CAUTION;
    }

    private void addZone(Zone z, String side) {
        boolean danger = Zone.DANGER.equals(z.level);
        String line = t(danger ? "zone_risk" : "zone_caution", side, z.label);
        // One line per side: a suggested zone and your own zone for the same place (Copán) shouldn't say it twice.
        // A danger zone replaces a caution line for the same side.
        Integer at = zoneLineAt.get(side);
        if (at == null) { zoneLineAt.put(side, riskLines.size()); riskLines.add(line); }
        else if (danger && at < riskLines.size()) riskLines.set(at, line);
        warnings.add(t(danger ? "v_risk" : "v_caution", z.label));
        if (danger) risk = RISK_DANGER;
        else if (!RISK_DANGER.equals(risk)) risk = RISK_CAUTION;
    }

    /** Camino a casa result, once places are located (null otherwise). */
    public Commute.Result commute;
    public String commuteLine;

    /**
     * Re-judge the offer against the drive home. Danger from zones, riders or cash always stays. Getting home
     * after the deadline, or ending away from home after dark, turns the card red.
     */
    public void applyCommute(Commute.Result r) {
        commute = r;
        long km = Math.round(Math.abs(r.closerKm));
        String when = Commute.clock(r.arriveMin);
        String tilde = r.approx ? "~" : "";
        commuteLine = (r.closerKm >= 0.5 ? t("c_closer", km) : r.closerKm <= -0.5 ? t("c_away", km) : t("c_same"))
                + " · " + (r.extraMin <= 2 ? t("c_no_extra") : "+" + r.extraMin + " min") + " · " + t("c_arrive", tilde + when);
        boolean late = Commute.LATE.equals(r.kind), dark = Commute.DARK.equals(r.kind);
        if (late || dark) {
            riskLines.add(0, late ? t("c_late", tilde + when) : t("c_dark"));
            warnings.add(0, late ? t("c_late", when) : t("c_dark"));
            risk = RISK_DANGER;
            verdict = BAD;
            top = false;
            return;
        }
        if (RISK_DANGER.equals(risk)) return;
        switch (r.kind) {
            case Commute.ON_WAY:
            case Commute.OK:
                if (!EXCELLENT.equals(verdict)) verdict = GOOD;
                break;
            case Commute.DETOUR:
                verdict = MARGINAL; top = false;
                break;
            default:
                verdict = BAD; top = false;
        }
        if (!RISK_NONE.equals(risk) && EXCELLENT.equals(verdict)) verdict = GOOD;
    }

    public boolean commuteRed() {
        return commute != null && (Commute.LATE.equals(commute.kind) || Commute.DARK.equals(commute.kind));
    }

    /** Called once the home distance is known (geocoding runs in the background). */
    public void setHomeDelta(double km) {
        homeDeltaKm = km;
        if (headingHome && km < -0.5 && isGoodOrBetter()) verdict = MARGINAL;
    }

    /** Fill of the goal bar: the goal mark sits at 50%, a full bar is 2× the goal. */
    public double barFraction() {
        return Math.max(0.03, Math.min(1.0, netPerHour / (2 * Math.max(1, target))));
    }

    /** Right-hand second line on the compact card. */
    public String sideNote() {
        if (homeDeltaKm != null && headingHome) {
            long k = Math.round(Math.abs(homeDeltaKm));
            if (homeDeltaKm >= 0.5) return t("home_closer", k);
            if (homeDeltaKm <= -0.5) return t("home_further", k);
        }
        return keyNote;
    }

    public String riderLine() {
        Offer o = offer;
        if (o.riderTrips == 0) return t("rider_new") + (o.verified ? " · ✓ " + t("verified") : "");
        StringBuilder sb = new StringBuilder();
        if (o.rating > 0) sb.append(String.format(Locale.US, "%.2f", o.rating).replace('.', I18n.EN.equals(lang) ? '.' : ','));
        if (o.riderTrips > 0) sb.append(sb.length() > 0 ? " · " : "").append(String.format(Locale.GERMANY, "%,d", o.riderTrips)).append(' ').append(t("trips"));
        if (o.verified) sb.append(" · ✓ ").append(t("verified"));
        return sb.toString();
    }

    /** What to say out loud, or null to stay silent. Silent by default (voice OFF). */
    public String spoken(int voiceMode) {
        if (voiceMode == Profile.VOICE_OFF) return null;
        String warn = String.join(". ", warnings);
        if (voiceMode == Profile.VOICE_WARNINGS) return warn.isEmpty() ? null : warn;
        String money = t("v_keep", Math.round(net / 10.0) * 10) + ", " + verdictWordSpoken();
        return warn.isEmpty() ? money : warn + ". " + money;
    }

    private String verdictWordSpoken() {
        return t(EXCELLENT.equals(verdict) ? "v_excellent" : GOOD.equals(verdict) ? "v_good"
                : MARGINAL.equals(verdict) ? "v_marginal" : "v_bad");
    }

    public String verdictWord() {
        return t(EXCELLENT.equals(verdict) ? "excellent" : GOOD.equals(verdict) ? "good"
                : MARGINAL.equals(verdict) ? "marginal" : "bad");
    }

    public String headline() {
        return verdictWord() + " · " + t("you_keep", Text.crc(net));
    }

    public String detail() {
        return t("per_hour_line", Text.crc(netPerHour), Text.crc(target));
    }

    /** Multi-line plain text summary (used by the test button). */
    public String summary() {
        StringBuilder sb = new StringBuilder();
        for (String r : riskLines) sb.append("⛔ ").append(r).append('\n');
        sb.append(headline()).append('\n').append(detail()).append('\n');
        for (String n : notes) sb.append("• ").append(n).append('\n');
        Offer o = offer;
        sb.append('\n').append(t("fare")).append(' ').append(Text.crc(o.fare)).append(" · ").append(o.totalMin).append(" min · ").append(Text.km(o.totalKm));
        sb.append('\n').append(t("pickup")).append(' ').append(o.pickupMin).append(" min / ").append(Text.km(o.pickupKm)).append(" — ").append(o.pickupLoc);
        sb.append('\n').append(t("trip")).append(' ').append(o.tripMin).append(" min / ").append(Text.km(o.tripKm)).append(" — ").append(o.dropoffLoc);
        sb.append('\n').append(t("rider")).append(": ").append(riderLine());
        return sb.toString();
    }
}
