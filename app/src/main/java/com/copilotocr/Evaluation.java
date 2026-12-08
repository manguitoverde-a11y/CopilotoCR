package com.copilotocr;

import java.util.ArrayList;
import java.util.Calendar;
import java.util.List;
import java.util.Locale;

/** Result of judging one offer: money verdict + risk flags. Pure Java. */
public class Evaluation {
    public static final String GOOD = "GOOD", MARGINAL = "MARGINAL", BAD = "BAD";
    public static final String RISK_NONE = "NONE", RISK_CAUTION = "CAUTION", RISK_DANGER = "DANGER";

    public Offer offer;
    public double energyCost, maintCost, fixedCost, feeCost, totalCost;
    public double net, netPerHour, netPerKm, pickupShare;
    public String verdict = BAD;
    public String risk = RISK_NONE;
    public final List<String> riskLines = new ArrayList<>();
    public final List<String> notes = new ArrayList<>();
    /** Short phrases for the optional voice warnings. */
    public final List<String> warnings = new ArrayList<>();

    public static Evaluation of(Offer o, Profile p, List<Zone> zones) {
        return of(o, p, zones, Calendar.getInstance().get(Calendar.HOUR_OF_DAY));
    }

    public static Evaluation of(Offer o, Profile p, List<Zone> zones, int hour) {
        Evaluation e = new Evaluation();
        e.offer = o;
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
            e.notes.add(String.format(Locale.US, "Pickup is %.0f%% of the distance", e.pickupShare * 100));
        if (o.boost > 0) e.notes.add("Includes " + Text.crc(o.boost) + " boost");
        if (e.verdict != GOOD) {
            double needed = p.targetPerHour * hours + e.totalCost;
            e.notes.add("Needs " + Text.crc(needed) + " to reach " + Text.crc(p.targetPerHour) + "/h");
        }

        // Personal distance limits
        if (p.maxPickupKm > 0 && o.pickupKm > p.maxPickupKm) {
            e.verdict = BAD;
            e.notes.add(String.format(Locale.US, "Pickup %.1f km is over your %.1f km limit", o.pickupKm, p.maxPickupKm));
        }
        if (p.maxTripKm > 0 && o.tripKm > p.maxTripKm) {
            e.verdict = BAD;
            e.notes.add(String.format(Locale.US, "Trip %.1f km is over your %.1f km limit", o.tripKm, p.maxTripKm));
        }

        // Home area / heading home
        if (p.homeTerms != null && !p.homeTerms.trim().isEmpty() && !o.dropoffLoc.isEmpty()) {
            Zone home = new Zone();
            home.terms = p.homeTerms;
            boolean inHome = home.matches(o.dropoffLoc);
            if (p.headingHomeAt(hour)) {
                if (inHome) e.notes.add("🏠 Heading home: ends in your home area");
                else {
                    e.verdict = BAD;
                    e.notes.add("🏠 Heading home: ends OUTSIDE your home area");
                    e.warnings.add("Outside home area");
                }
            } else if (!inHome) {
                e.notes.add("🏠 Ends outside your home area");
            }
        }

        // Risk: zones on either end
        if (zones != null) {
            for (Zone z : zones) {
                if (!z.activeAt(hour)) continue;
                if (z.appliesTo(Zone.PICKUP) && z.matches(o.pickupLoc)) e.addZone(z, "PICKUP");
                if (z.appliesTo(Zone.DROPOFF) && z.matches(o.dropoffLoc)) e.addZone(z, "DROP-OFF");
            }
        }
        // Risk: rider signals
        boolean fewTrips = o.riderTrips >= 0 && o.riderTrips < p.minRiderTrips;
        if (fewTrips) {
            e.riskLines.add(o.riderTrips == 0 ? "New rider (no trip history)" : "Rider has only " + o.riderTrips + " trips");
            e.warnings.add("Rider with few trips");
            if (!RISK_NONE.equals(e.risk)) e.risk = RISK_DANGER; // new rider + risk zone = strongest warning
            else e.risk = RISK_CAUTION;
        }
        if (o.rating > 0 && o.rating < p.minRating) {
            e.riskLines.add(String.format(Locale.US, "Low rider rating %.2f", o.rating));
            if (RISK_NONE.equals(e.risk)) e.risk = RISK_CAUTION;
            e.warnings.add("Low rider rating");
        }

        // Cash: hard stop when the driver avoids cash
        if (o.cash && p.avoidCash) {
            e.riskLines.add(0, "💵 CASH TRIP — AVOID");
            e.warnings.add(0, "Cash trip, avoid");
            e.risk = RISK_DANGER;
            e.verdict = BAD;
        } else if (o.cash) {
            e.notes.add("💵 Cash trip");
        }
        return e;
    }

    /** What to say out loud, or null to stay silent. Silent by default (voice OFF). */
    public String spoken(int voiceMode) {
        if (voiceMode == Profile.VOICE_OFF) return null;
        String warn = String.join(". ", warnings);
        if (voiceMode == Profile.VOICE_WARNINGS) return warn.isEmpty() ? null : warn;
        String word = GOOD.equals(verdict) ? "Good" : MARGINAL.equals(verdict) ? "Marginal" : "Bad";
        String money = word + ", " + Math.round(netPerHour / 100.0) * 100 + " per hour";
        return warn.isEmpty() ? money : warn + ". " + money;
    }

    private void addZone(Zone z, String side) {
        String line = side + " IN " + (Zone.DANGER.equals(z.level) ? "RISK" : "CAUTION") + " ZONE: " + z.label;
        if (!z.note.isEmpty()) line += " (" + z.note + ")";
        riskLines.add(line);
        warnings.add((Zone.DANGER.equals(z.level) ? "Risk zone, " : "Caution zone, ") + z.label);
        if (Zone.DANGER.equals(z.level)) risk = RISK_DANGER;
        else if (!RISK_DANGER.equals(risk)) risk = RISK_CAUTION;
    }

    public String headline() {
        String icon = GOOD.equals(verdict) ? "✅ GOOD" : MARGINAL.equals(verdict) ? "⚠️ MARGINAL" : "❌ BAD";
        return icon + "  " + Text.crc(netPerHour) + "/h";
    }

    public String detail() {
        return "Net " + Text.crc(net) + " · " + Text.crc(netPerKm) + "/km · costs " + Text.crc(totalCost);
    }

    /** Multi-line plain text summary (used by the test button and history). */
    public String summary() {
        StringBuilder sb = new StringBuilder();
        for (String r : riskLines) sb.append("⛔ ").append(r).append('\n');
        sb.append(headline()).append('\n').append(detail()).append('\n');
        for (String n : notes) sb.append("• ").append(n).append('\n');
        Offer o = offer;
        sb.append('\n').append("Fare ").append(Text.crc(o.fare)).append(" · ").append(o.totalMin).append(" min · ").append(Text.km(o.totalKm));
        sb.append("\nPickup ").append(o.pickupMin).append(" min / ").append(Text.km(o.pickupKm)).append(" — ").append(o.pickupLoc);
        sb.append("\nTrip ").append(o.tripMin).append(" min / ").append(Text.km(o.tripKm)).append(" — ").append(o.dropoffLoc);
        if (o.rating > 0) sb.append(String.format(Locale.US, "\nRider %.2f★ (%d trips)%s", o.rating, o.riderTrips, o.verified ? " · verified" : ""));
        return sb.toString();
    }
}
