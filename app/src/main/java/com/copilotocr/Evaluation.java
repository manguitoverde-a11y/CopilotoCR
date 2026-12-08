package com.copilotocr;

import java.util.ArrayList;
import java.util.Calendar;
import java.util.List;
import java.util.Locale;

/** Result of judging one offer: money verdict + risk flags, in the driver's language. Pure Java. */
public class Evaluation {
    public static final String GOOD = "GOOD", MARGINAL = "MARGINAL", BAD = "BAD";
    public static final String RISK_NONE = "NONE", RISK_CAUTION = "CAUTION", RISK_DANGER = "DANGER";

    public Offer offer;
    public String lang = I18n.ES;
    public double energyCost, maintCost, fixedCost, feeCost, totalCost;
    public double net, netPerHour, netPerKm, pickupShare;
    public String verdict = BAD;
    public String risk = RISK_NONE;
    public final List<String> riskLines = new ArrayList<>();
    public final List<String> notes = new ArrayList<>();
    /** Short phrases for the optional voice warnings. */
    public final List<String> warnings = new ArrayList<>();

    private String t(String key, Object... args) { return I18n.t(lang, key, args); }

    public static Evaluation of(Offer o, Profile p, List<Zone> zones) {
        return of(o, p, zones, Calendar.getInstance().get(Calendar.HOUR_OF_DAY));
    }

    public static Evaluation of(Offer o, Profile p, List<Zone> zones, int hour) {
        Evaluation e = new Evaluation();
        e.offer = o;
        e.lang = p.lang;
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

        if (e.pickupShare >= 0.5 && o.pickupKm >= 2)
            e.notes.add(e.t("pickup_share", Math.round(e.pickupShare * 100)));
        if (o.boost > 0) e.notes.add(e.t("boost", Text.crc(o.boost)));
        if (!GOOD.equals(e.verdict)) {
            double needed = p.targetPerHour * hours + e.totalCost;
            e.notes.add(e.t("needs", Text.crc(needed), Text.crc(p.targetPerHour)));
        }

        // Personal distance limits
        if (p.maxPickupKm > 0 && o.pickupKm > p.maxPickupKm) {
            e.verdict = BAD;
            e.notes.add(e.t("pickup_limit", fmt1(o.pickupKm), fmt1(p.maxPickupKm)));
        }
        if (p.maxTripKm > 0 && o.tripKm > p.maxTripKm) {
            e.verdict = BAD;
            e.notes.add(e.t("trip_limit", fmt1(o.tripKm), fmt1(p.maxTripKm)));
        }

        // Home area / heading home
        if (p.homeTerms != null && !p.homeTerms.trim().isEmpty() && !o.dropoffLoc.isEmpty()) {
            Zone home = new Zone();
            home.terms = p.homeTerms;
            boolean inHome = home.matches(o.dropoffLoc);
            if (p.headingHomeAt(hour)) {
                if (inHome) e.notes.add(e.t("home_in_heading"));
                else {
                    e.verdict = BAD;
                    e.notes.add(e.t("home_out_heading"));
                    e.warnings.add(e.t("v_out_home"));
                }
            } else if (!inHome) {
                e.notes.add(e.t("home_out"));
            }
        }

        // Risk: zones on either end
        if (zones != null) {
            for (Zone z : zones) {
                if (!z.activeAt(hour)) continue;
                if (z.appliesTo(Zone.PICKUP) && z.matches(o.pickupLoc)) e.addZone(z, e.t("side_pickup"));
                if (z.appliesTo(Zone.DROPOFF) && z.matches(o.dropoffLoc)) e.addZone(z, e.t("side_dropoff"));
            }
        }
        // Risk: rider signals
        boolean fewTrips = o.riderTrips >= 0 && o.riderTrips < p.minRiderTrips;
        if (fewTrips) {
            e.riskLines.add(o.riderTrips == 0 ? e.t("new_rider") : e.t("few_trips", o.riderTrips));
            e.warnings.add(e.t("v_few"));
            if (!RISK_NONE.equals(e.risk)) e.risk = RISK_DANGER; // new rider + risk zone = strongest warning
            else e.risk = RISK_CAUTION;
        }
        if (o.rating > 0 && o.rating < p.minRating) {
            e.riskLines.add(e.t("low_rating", String.format(Locale.US, "%.2f", o.rating)));
            if (RISK_NONE.equals(e.risk)) e.risk = RISK_CAUTION;
            e.warnings.add(e.t("v_low"));
        }

        // Cash: hard stop when the driver avoids cash
        if (o.cash && p.avoidCash) {
            e.riskLines.add(0, e.t("cash"));
            e.warnings.add(0, e.t("v_cash"));
            e.risk = RISK_DANGER;
            e.verdict = BAD;
        } else if (o.cash) {
            e.notes.add(e.t("cash_note"));
        }
        return e;
    }

    private static String fmt1(double v) { return String.format(Locale.US, "%.1f", v); }

    /** What to say out loud, or null to stay silent. Silent by default (voice OFF). */
    public String spoken(int voiceMode) {
        if (voiceMode == Profile.VOICE_OFF) return null;
        String warn = String.join(". ", warnings);
        if (voiceMode == Profile.VOICE_WARNINGS) return warn.isEmpty() ? null : warn;
        String word = t(GOOD.equals(verdict) ? "v_good" : MARGINAL.equals(verdict) ? "v_marginal" : "v_bad");
        String money = t("v_money", word, Math.round(netPerHour / 100.0) * 100);
        return warn.isEmpty() ? money : warn + ". " + money;
    }

    private void addZone(Zone z, String side) {
        boolean danger = Zone.DANGER.equals(z.level);
        String line = t(danger ? "zone_risk" : "zone_caution", side, z.label);
        if (!z.note.isEmpty()) line += " (" + z.note + ")";
        riskLines.add(line);
        warnings.add(t(danger ? "v_risk" : "v_caution", z.label));
        if (danger) risk = RISK_DANGER;
        else if (!RISK_DANGER.equals(risk)) risk = RISK_CAUTION;
    }

    public String verdictWord() {
        return t(GOOD.equals(verdict) ? "good" : MARGINAL.equals(verdict) ? "marginal" : "bad");
    }

    public String icon() {
        return GOOD.equals(verdict) ? "✅" : MARGINAL.equals(verdict) ? "⚠️" : "❌";
    }

    public String headline() {
        return icon() + " " + verdictWord() + "  " + Text.crc(netPerHour) + "/h";
    }

    public String detail() {
        return t("detail", Text.crc(net), Text.crc(netPerKm), Text.crc(totalCost));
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
        if (o.rating > 0) sb.append('\n').append(t("rider")).append(String.format(Locale.US, " %.2f★ (%d ", o.rating, o.riderTrips))
                .append(t("trips")).append(')').append(o.verified ? " · " + t("verified") : "");
        return sb.toString();
    }
}
