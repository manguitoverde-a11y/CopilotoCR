package com.copilotocr;

import static org.junit.Assert.*;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import org.junit.Test;

public class LogicTest {

    private static Profile en(Profile p) { p.lang = I18n.EN; return p; }

    private static Offer sample() { return OfferParser.parse(Samples.escazu()); }

    private static Offer noBoost() {
        Offer o = sample();
        o.boost = 0;
        return o;
    }

    @Test public void parsesCostaRicaCard() {
        Offer o = sample();
        assertNotNull(o);
        assertEquals(1837.53, o.fare, 0.001);
        assertEquals(400, o.boost, 0.001);
        assertEquals(18, o.totalMin);
        assertEquals(5.0, o.totalKm, 0.001);
        assertEquals(12, o.pickupMin);
        assertEquals(3.4, o.pickupKm, 0.001);
        assertEquals(6, o.tripMin);
        assertEquals(1.6, o.tripKm, 0.001);
        assertEquals(4.86, o.rating, 0.001);
        assertEquals(271, o.riderTrips);
        assertTrue(o.verified);
        assertEquals("UberX", o.product);
        assertEquals("TREJOS - SAN RAFAEL - ESCAZU", o.pickupLoc);
        assertEquals("ESCAZU -ESCAZU", o.dropoffLoc);
        assertFalse(o.uberAlertPickup || o.uberAlertDropoff);
    }

    @Test public void parsesAlajuelaCard() {
        for (List<String> lines : Arrays.asList(Samples.alajuela(), Samples.alajuelaSplit())) {
            Offer o = OfferParser.parse(lines);
            assertNotNull(o);
            assertEquals(3294, o.fare, 0.001);
            assertEquals(550, o.boost, 0.001);
            assertEquals(30, o.totalMin);
            assertEquals(13.7, o.totalKm, 0.001);
            assertEquals(3.0, o.pickupKm, 0.001);
            assertEquals(10.7, o.tripKm, 0.001);
            assertEquals(4.88, o.rating, 0.001);
            assertEquals(1248, o.riderTrips);
            assertEquals("Av. 2 Alfaro Ruíz, ALAJUELA - ALAJUELA", o.pickupLoc);
            assertEquals("GUACIMA - ALAJUELA", o.dropoffLoc);
        }
    }

    @Test public void parsesRealOcrLines() {
        // Exactly what on-device text recognition returned on the driver's phone (08/12)
        Offer a = OfferParser.parse(Arrays.asList("Parque Bellavista", "AVENIDA 33", "2 UberX Exclusiva", "X",
                "1.152,64 CRC", "E", "42 15 min • 4.5 km", "* 4,94 (1832)", "Verificado",
                "A4 min (l6 km) de distancia", "C. Alexander Humboldt, PAVAS - SAN JOSE",
                "Viaje: 11 min (2.9 km)", "URUCA- SAN JOSE", "Aceptar"));
        assertNotNull(a);
        assertEquals(1152.64, a.fare, 0.001);
        assertEquals(15, a.totalMin);
        assertEquals(4.5, a.totalKm, 0.001);
        assertEquals(4, a.pickupMin);
        assertEquals(2.9, a.tripKm, 0.001);
        assertEquals("C. Alexander Humboldt, PAVAS - SAN JOSE", a.pickupLoc);
        assertEquals(1832, a.riderTrips);

        Offer b = OfferParser.parse(Arrays.asList("Radar de viajes 2", "2 UberX", "X", "2.396,84 CRC",
                "33 min •11.1 km", "* 4,83 (2304)", "A 12 min (4.2 km) de distancia",
                "Calle 3 La Guápil, SAN FELIPE - ALAJUELITA", "Viaje: 21 min (6.9 km)", "HOSPITTAL - SAN JOSE", "Me interesa"));
        assertNotNull(b);
        assertEquals(2396.84, b.fare, 0.001);
        assertEquals(33, b.totalMin);
        assertEquals(11.1, b.totalKm, 0.001);
        assertEquals(4.2, b.pickupKm, 0.001);
        assertEquals("Calle 3 La Guápil, SAN FELIPE - ALAJUELITA", b.pickupLoc);
    }

    @Test public void numbersMustAddUp() {
        // "(l6 km)" was really 1.6 km: 4.5 total − 2.9 trip proves the lost decimal point
        Offer a = OfferParser.parse(Arrays.asList("2 UberX Exclusiva", "1.152,64 CRC", "15 min • 4.5 km",
                "A4 min (l6 km) de distancia", "C. Alexander Humboldt, PAVAS - SAN JOSE", "Viaje: 11 min (2.9 km)", "URUCA- SAN JOSE"));
        assertTrue(OfferParser.consistent(a));
        assertEquals(1.6, a.pickupKm, 0.001);
        // Real cards from the log and the samples all add up
        for (Offer o : new Offer[]{OfferParser.parse(Samples.escazu()), OfferParser.parse(Samples.alajuela()),
                OfferParser.parse(Samples.alajuelaSplit())}) assertTrue(OfferParser.consistent(o));
        // Minutes that don't add up: don't guess, read again
        Offer b = OfferParser.parse(Arrays.asList("UberX", "2.396,84 CRC", "33 min • 11.1 km",
                "A 42 min (4.2 km) de distancia", "SAN FELIPE - ALAJUELITA", "Viaje: 21 min (6.9 km)", "HOSPITAL - SAN JOSE"));
        assertFalse(OfferParser.consistent(b));
        // km that can't be repaired
        Offer c = OfferParser.parse(Arrays.asList("UberX", "2.396,84 CRC", "33 min • 11.1 km",
                "A 12 min (8.2 km) de distancia", "SAN FELIPE - ALAJUELITA", "Viaje: 21 min (6.9 km)", "HOSPITAL - SAN JOSE"));
        assertFalse(OfferParser.consistent(c));
    }

    @Test public void fareLeadingOneReadAsLetter() {
        // Real OCR 08/12 10:32: "1.768,54 CRC" came back as "L768,54 CRC" and "7.9 km" as "79 km"
        Offer o = OfferParser.parse(Arrays.asList("AVENIDA", "2 UberX", "Exclusiva", "X", "L768,54 CRC", "19 min 79 km",
                "* 4,94 (1448)", "+250,00 CRC incluido", "A4 min (1.3 km) de distancia", "Av. 35, PAVAS - SAN JOSE",
                "Viaje: 15 min (6.6 km)", "MULTIPLAZA ESCAZU -SAN RAFAEL - ESCAZU", "1", "Aceptar"));
        assertNotNull(o);
        assertEquals(1768.54, o.fare, 0.001);
        assertEquals(250, o.boost, 0.001);
        assertTrue(OfferParser.consistent(o));
        assertEquals(7.9, o.totalKm, 0.001);
        // Same card with the "1" simply missing: too cheap for 6.6 km, so it is not trusted
        Offer lost = OfferParser.parse(Arrays.asList("UberX", "768,54 CRC", "19 min • 7.9 km",
                "A 4 min (1.3 km) de distancia", "Av. 35, PAVAS - SAN JOSE", "Viaje: 15 min (6.6 km)", "ESCAZU"));
        assertFalse(OfferParser.consistent(lost));
    }

    @Test public void rainbowIsForYourGoalsTopIsForTheMarket() {
        Profile p = Profile.defaults(Profile.ELECTRIC);
        p.energyPrice = 350; p.maintPerKm = 35; p.targetPerHour = 5000; p.dailyGoal = 30000;
        // The driver's example: ~30 min, ₡4.000, 10 km → keeps ~₡3.100 at ~₡6.200/h: above goal + big chunk = rainbow
        Offer big = offer(4000, 30, 10, 0);
        Evaluation e = Evaluation.of(big, p, null, 10, false);
        assertEquals(Evaluation.EXCELLENT, e.verdict);
        // Short trip at a good rate: green, not rainbow
        Offer small = offer(1500, 10, 4, 0);
        assertEquals(Evaluation.GOOD, Evaluation.of(small, p, null, 10, false).verdict);
        // Surge alone no longer makes a rainbow
        Offer surge = offer(1500, 10, 4, 250);
        assertEquals(Evaluation.GOOD, Evaluation.of(surge, p, null, 10, false).verdict);
        // Top: ₡/km against the market (research bar ₡350/km until 100 offers are learned)
        assertTrue(e.top);                                    // ₡400/km beats the ₡350 research bar
        Evaluation t = Evaluation.of(offer(4000, 30, 10, 0), p, null, 10, false, 350);
        assertTrue(t.top);
        assertFalse(Evaluation.of(offer(1768, 19, 7.9, 0), p, null, 10, false, 350).top);
    }

    @Test public void marketLearnsFromOffers() {
        List<double[]> few = new ArrayList<>();
        for (int i = 0; i < 20; i++) few.add(new double[]{250, 10});
        assertEquals(Market.RESEARCH_TOP_PER_KM, Market.topPerKm(few, 10), 0.01);
        List<double[]> many = new ArrayList<>();
        for (int i = 0; i < 120; i++) many.add(new double[]{200 + i, 10}); // morning offers 200..319 ₡/km
        double bar = Market.topPerKm(many, 10);
        assertTrue(bar > 300 && bar < 320);                    // the best 10%
        List<Double> nph = new ArrayList<>();
        for (int i = 0; i < 60; i++) nph.add(2000.0 + i * 50);  // 2.000 .. 4.950 ₡/h
        Market.GoalAdvice a = Market.advice(nph, 5000);
        assertEquals(0, a.pctReaching);
        assertEquals(4000, a.suggested, 0.01);                 // best 25% reach ~₡4.000/h
        assertNull(Market.advice(nph.subList(0, 10), 5000));
    }

    private static Offer offer(double fare, int min, double km, double boost) {
        Offer o = new Offer();
        o.fare = fare; o.totalMin = min; o.totalKm = km; o.boost = boost;
        o.pickupKm = km * 0.2; o.tripKm = km * 0.8; o.pickupMin = min / 5; o.tripMin = min - min / 5;
        return o;
    }

    @Test public void areasRankWherePaysBest() {
        assertEquals("PAVAS - SAN JOSE", Areas.key("C. Alexander Humboldt, PAVAS - SAN JOSE"));
        assertEquals("SAN RAFAEL - ESCAZU", Areas.key("MULTIPLAZA ESCAZU -SAN RAFAEL - ESCAZU"));
        assertEquals("ALAJUELITA", Areas.key("ALAJUELITA"));
        List<Areas.Row> rows = new ArrayList<>();
        for (int i = 0; i < 4; i++) rows.add(new Areas.Row("Av. 35, PAVAS - SAN JOSE", 1768, 7.9, 10));      // ~224/km
        for (int i = 0; i < 3; i++) rows.add(new Areas.Row("Calle 2, ALAJUELA - ALAJUELA", 4000, 10, 8));    // 400/km
        rows.add(new Areas.Row("SAN FELIPE - ALAJUELITA", 9000, 10, 9));                                       // one lucky offer
        rows.add(new Areas.Row("CENTRO - HEREDIA", 3000, 10, 20));                                             // night
        List<Areas.Area> morning = Areas.aggregate(rows, Areas.MORNING, 350);
        assertEquals("ALAJUELA - ALAJUELA", morning.get(0).key);
        assertEquals(3, morning.get(0).top);
        assertEquals("SAN FELIPE - ALAJUELITA", morning.get(morning.size() - 1).key); // too few to rank: last
        assertEquals(0, Areas.tier(morning.get(morning.size() - 1), 350, 250));
        assertEquals(3, Areas.tier(morning.get(0), 350, 250));
        for (Areas.Area a : morning) assertNotEquals("CENTRO - HEREDIA", a.key);
        assertEquals(4, Areas.aggregate(rows, Areas.ALL, 350).size());
    }

    @Test public void realHourlyIncludesWaiting() {
        Days.Day d = new Days.Day();
        d.uberEarned = 30000; d.costs = 6000; d.onlineMin = 300; // 5 h connected
        assertEquals(4800, d.realPerHour(), 0.01);               // (30.000 − 6.000) ÷ 5 h
        assertEquals(Days.OK, Days.grade(d, 5000));               // within 25% of a ₡5.000 goal
        d.onlineMin = 240;
        assertEquals(Days.GOOD, Days.grade(d, 5000));             // ₡6.000/h
        Days.Day empty = new Days.Day();
        assertEquals(Days.NO_DATA, Days.grade(empty, 5000));
        // Without Uber's counter, accepted fares are the fallback
        Days.Day est = new Days.Day();
        est.fares = 10000; est.costs = 2000; est.onlineMin = 120;
        assertEquals(4000, est.realPerHour(), 0.01);
        assertEquals(Days.BAD, Days.grade(est, 6000));
    }

    @Test public void sessionsFollowUbersStatus() {
        long t0 = Days.dayStart(System.currentTimeMillis()) + 8 * 3600_000L; // 8:00 today
        Days.Sessions s = new Days.Sessions();
        assertNull(s.online(t0));
        assertNull(s.online(t0 + 30 * Days.MIN));
        assertEquals(60, s.openMinutes(Days.dayStart(t0), t0 + 60 * Days.MIN), 0.01);
        s.online(t0 + 70 * Days.MIN);
        long[] done = s.offline(t0 + 90 * Days.MIN);
        assertEquals(90, (done[1] - done[0]) / Days.MIN);
        // Status not seen for over 45 min: the session ends 5 min after it was last seen
        s.online(t0 + 120 * Days.MIN);
        long[] gap = s.online(t0 + 300 * Days.MIN);
        assertEquals(5, (gap[1] - gap[0]) / Days.MIN);
        // Midnight splits a session across two days
        List<double[]> parts = Days.split(Days.dayStart(t0) + 23 * 3600_000L, Days.dayStart(t0) + 25 * 3600_000L);
        assertEquals(2, parts.size());
        assertEquals(60, parts.get(0)[1], 0.01);
        assertEquals(60, parts.get(1)[1], 0.01);
    }

    @Test public void notAnOffer() {
        assertNull(OfferParser.parse(Arrays.asList("₡12.500", "Estás en línea", "Buscando viajes")));
    }

    @Test public void verdictTiers() {
        Profile ev = en(Profile.defaults(Profile.ELECTRIC));
        Profile gas = en(Profile.defaults(Profile.GASOLINE));
        assertEquals(Evaluation.GOOD, Evaluation.of(noBoost(), ev, Collections.emptyList(), 12).verdict);      // ~5.600/h
        assertEquals(Evaluation.MARGINAL, Evaluation.of(noBoost(), gas, Collections.emptyList(), 12).verdict); // ~4.500/h
        // Surge alone doesn't make a rainbow any more (it is already in the fare)
        assertNotEquals(Evaluation.EXCELLENT, Evaluation.of(sample(), en(Profile.defaults(Profile.ELECTRIC)), Collections.emptyList(), 12).verdict);
        // 1.5x the goal without surge = excellent too
        ev.targetPerHour = 3500;
        assertEquals(Evaluation.EXCELLENT, Evaluation.of(noBoost(), ev, Collections.emptyList(), 12).verdict);
    }

    @Test public void compactCardBits() {
        Evaluation e = Evaluation.of(noBoost(), en(Profile.defaults(Profile.ELECTRIC)), Collections.emptyList(), 12);
        assertEquals("far pickup", e.sideNote());
        assertEquals("4.86 · 271 trips · ✓ verified", e.riderLine());
        assertTrue(e.barFraction() > 0.5 && e.barFraction() < 0.6); // just over the goal mark
        assertTrue(e.headline().contains("you keep ₡1.6"));
    }

    @Test public void uberAlertIconIsDetected() {
        List<String> lines = new ArrayList<>(Samples.escazu());
        int pick = lines.indexOf("TREJOS - SAN RAFAEL - ESCAZU");
        lines.add(pick, OfferParser.ICON + "Advertencia");
        Offer o = OfferParser.parse(lines);
        assertTrue(o.uberAlertPickup);
        assertFalse(o.uberAlertDropoff);
        assertEquals("TREJOS - SAN RAFAEL - ESCAZU", o.pickupLoc);
        Evaluation e = Evaluation.of(o, en(Profile.defaults(Profile.ELECTRIC)), Collections.emptyList(), 12);
        assertEquals(Evaluation.RISK_DANGER, e.risk);
        assertNotEquals(Evaluation.EXCELLENT, e.verdict); // danger never gets the rainbow
        assertTrue(e.riskLines.get(0).contains("alert zone"));
    }

    @Test public void zonesArePreciseAndCantonAnchored() {
        Zone z = new Zone();
        z.terms = "SAN RAFAEL - ALAJUELA";
        assertFalse(z.matches("TREJOS - SAN RAFAEL - ESCAZU"));   // San Rafael de Escazú is NOT flagged
        assertTrue(z.matches("LA PAZ - SAN RAFAEL - ALAJUELA"));
        z.terms = "PUEBLO NUEVO - ALAJUELA - ALAJUELA";
        assertTrue(z.matches("Pueblo Nuevo - Alajuela - Alajuela"));
        assertFalse(z.matches("CRISTO REY - ALAJUELA - ALAJUELA"));
        z.terms = "Escazú";                                         // a single name = the whole canton
        assertTrue(z.matches("ESCAZU -ESCAZU"));
        assertFalse(z.matches("ESCAZU - SANTA ANA"));
    }

    @Test public void suggestedZonesArePrecise() {
        List<Zone> g = Presets.gam();
        assertTrue(any(g, "HATILLO 2 - HATILLO - SAN JOSE"));
        assertTrue(any(g, "Calle 10, HATILLO - SAN JOSE"));
        assertTrue(any(g, "SANTA RITA - ALAJUELA - ALAJUELA"));     // "*" = any district, canton fixed
        assertTrue(any(g, "Santa Rita, ALAJUELA"));
        assertFalse(any(g, "SANTA RITA - RIO CUARTO"));             // another canton's Santa Rita
        assertFalse(any(g, "Calle 2, ALAJUELA - ALAJUELA"));        // Alajuela centro is not flagged as a whole
        assertFalse(any(g, "LA PAZ - SAN RAFAEL - ALAJUELA"));
        assertFalse(any(g, "MULTIPLAZA ESCAZU - SAN RAFAEL - ESCAZU"));
        assertTrue(any(g, "SAN FELIPE - ALAJUELITA"));
        for (Zone z : g) assertTrue(z.suggested && !z.note.isEmpty());
        // Hatillo by night is danger, by day caution
        Offer o = offer(3000, 20, 8, 0);
        o.pickupLoc = "PAVAS - SAN JOSE"; o.dropoffLoc = "HATILLO 2 - HATILLO - SAN JOSE";
        Profile p = Profile.defaults(Profile.ELECTRIC);
        assertEquals(Evaluation.RISK_CAUTION, Evaluation.of(o, p, g, 14).risk);
        assertEquals(Evaluation.RISK_DANGER, Evaluation.of(o, p, g, 22).risk);
    }

    private static boolean any(List<Zone> zones, String loc) {
        for (Zone z : zones) if (z.matches(loc)) return true;
        return false;
    }

    @Test public void zoneHours() {
        Zone z = new Zone();
        z.label = "Noche"; z.terms = "ESCAZU"; z.appliesTo = Zone.DROPOFF;
        z.startHour = 20; z.endHour = 5;
        assertTrue(z.activeAt(23));
        assertTrue(z.activeAt(3));
        assertFalse(z.activeAt(12));
        Profile p = en(Profile.defaults(Profile.ELECTRIC));
        assertEquals(Evaluation.RISK_DANGER, Evaluation.of(sample(), p, Collections.singletonList(z), 22).risk);
        assertEquals(Evaluation.RISK_NONE, Evaluation.of(sample(), p, Collections.singletonList(z), 12).risk);
    }

    @Test public void topNeverNextToAWarning() {
        Profile p = Profile.defaults(Profile.ELECTRIC);
        Offer o = offer(4000, 30, 10, 0);                       // ₡400/km: TOP by itself
        o.pickupLoc = "PAVAS - SAN JOSE"; o.dropoffLoc = "HATILLO 2 - HATILLO - SAN JOSE";
        assertTrue(Evaluation.of(o, p, Collections.emptyList(), 10, false, 350).top);
        Zone z = new Zone();
        z.terms = "HATILLO - SAN JOSE"; z.appliesTo = Zone.DROPOFF;
        Evaluation e = Evaluation.of(o, p, Collections.singletonList(z), 10, false, 350);
        assertNotEquals(Evaluation.RISK_NONE, e.risk);
        assertFalse(e.top);
    }

    @Test public void warningsAlwaysBeatTopAndRainbow() {
        Profile p = Profile.defaults(Profile.ELECTRIC);
        p.targetPerHour = 3000;
        Offer great = offer(6000, 20, 10, 0);                 // ₡600/km, way above goal: TOP + rainbow on its own
        great.pickupLoc = "PAVAS - SAN JOSE"; great.dropoffLoc = "SAN RAFAEL - ESCAZU";
        Evaluation clean = Evaluation.of(great, p, Collections.emptyList(), 10, false, 350);
        assertTrue(clean.top);
        assertEquals(Evaluation.EXCELLENT, clean.verdict);
        // Suggested zone by day (caution only): no TOP, no rainbow
        Evaluation zone = Evaluation.of(great, p, Presets.gam(), 10, false, 350);
        assertFalse(zone.top);
        assertNotEquals(Evaluation.EXCELLENT, zone.verdict);
        // New rider: same
        Offer rider = offer(6000, 20, 10, 0);
        rider.riderTrips = 2;
        Evaluation r = Evaluation.of(rider, p, Collections.emptyList(), 10, false, 350);
        assertFalse(r.top);
        assertNotEquals(Evaluation.EXCELLENT, r.verdict);
        // Cash, even with "avoid cash" switched off
        p.avoidCash = false;
        Offer cash = offer(6000, 20, 10, 0);
        cash.cash = true;
        Evaluation c = Evaluation.of(cash, p, Collections.emptyList(), 10, false, 350);
        assertFalse(c.top);
        assertNotEquals(Evaluation.EXCELLENT, c.verdict);
    }

    @Test public void realGuarariOfferIsWarned() {
        // Real card 09/12 16:38: TOP + rainbow shown for a drop-off in Guararí (a suggested zone)
        Offer o = OfferParser.parse(Arrays.asList("UberX", "5.514 CRC", "* 4,93 (1175)", "+1.450,00 CRC incluido",
                "A 3 min (1.6 km) de distancia", "Carr. Interamericana, ULLOA - HEREDIA", "Viaje: 34 min (9.0 km)",
                "GUARARI - SAN FRANCISCO - HEREDIA", "Viaje largo (35+ min)", "Me interesa"));
        assertNotNull(o);
        assertTrue(OfferParser.consistent(o));
        Profile p = Profile.defaults(Profile.ELECTRIC);
        p.energyPrice = 350; p.maintPerKm = 35;
        Evaluation e = Evaluation.of(o, p, Presets.gam(), 16, false, 350);
        assertEquals(4572, e.net, 2);
        assertEquals(4.93, o.rating, 0.001);
        assertEquals(1175, o.riderTrips);
        assertFalse(e.riderLine().isEmpty());
        assertNotEquals(Evaluation.RISK_NONE, e.risk);
        assertFalse(e.top);
        assertNotEquals(Evaluation.EXCELLENT, e.verdict);
    }

    @Test public void ratingNextToSurgeOnOneLine() {
        for (String line : new String[]{"* 4,93 (1175) +1.450,00 CRC incluido", "+1.450,00 CRC incluido * 4,93 (1175)"}) {
            Offer o = OfferParser.parse(Arrays.asList("UberX", "5.514 CRC", line, "A 3 min (1.6 km) de distancia",
                    "Carr. Interamericana, ULLOA - HEREDIA", "Viaje: 34 min (9.0 km)", "GUARARI - SAN FRANCISCO - HEREDIA"));
            assertEquals(1450, o.boost, 0.01);
            assertEquals(4.93, o.rating, 0.001);
            assertEquals(1175, o.riderTrips);
        }
        // A brand-new rider next to a surge must still be flagged
        Offer n = OfferParser.parse(Arrays.asList("UberX", "5.514 CRC", "* 5,00 (2) +1.450,00 CRC incluido", "A 3 min (1.6 km) de distancia",
                "ULLOA - HEREDIA", "Viaje: 34 min (9.0 km)", "SAN PABLO - HEREDIA"));
        assertEquals(2, n.riderTrips);
        assertNotEquals(Evaluation.RISK_NONE, Evaluation.of(n, Profile.defaults(Profile.ELECTRIC), Collections.emptyList(), 12).risk);
    }

    @Test public void routeLinesOnTheCard() {
        assertEquals("Ulloa, Heredia", Evaluation.place("Carr. Interamericana, ULLOA - HEREDIA"));
        assertEquals("Guarari, San Francisco, Heredia", Evaluation.place("GUARARI - SAN FRANCISCO - HEREDIA"));
        assertEquals("Pavas, San Jose", Evaluation.place("Av. 35, PAVAS - SAN JOSE"));
        assertEquals("Pavas, San Jose", Evaluation.place("C. Alexander Humboldt, PAVAS - SAN JOSE"));
        assertEquals("Multiplaza Escazu, San Rafael, Escazu", Evaluation.place("MULTIPLAZA ESCAZU - SAN RAFAEL - ESCAZU"));
        assertEquals("Escazu", Evaluation.place("ESCAZU -ESCAZU"));
        assertEquals("León XIII, Tibás", Evaluation.place("LEÓN XIII - TIBÁS"));
        assertEquals("San Felipe, Alajuelita", Evaluation.place("SAN FELIPE - ALAJUELITA"));
        // Each end gets its own colour
        Offer o = OfferParser.parse(Arrays.asList("UberX", "5.514 CRC", "* 4,93 (1175) +1.450,00 CRC incluido",
                "A 3 min (1.6 km) de distancia", "Carr. Interamericana, ULLOA - HEREDIA", "Viaje: 34 min (9.0 km)",
                "GUARARI - SAN FRANCISCO - HEREDIA"));
        Evaluation e = Evaluation.of(o, Profile.defaults(Profile.ELECTRIC), Presets.gam(), 16, false, 350);
        assertEquals(Evaluation.RISK_NONE, e.pickupLevel);
        assertEquals(Evaluation.RISK_CAUTION, e.dropoffLevel);
        assertFalse(e.checkDestination);                         // it already has a warning
        // Same pay to an unflagged place: "verifica el destino"
        o.dropoffLoc = "SAN PABLO - HEREDIA";
        Evaluation c = Evaluation.of(o, Profile.defaults(Profile.ELECTRIC), Presets.gam(), 16, false, 350);
        assertTrue(c.checkDestination);                           // ₡520/km vs ₡455 threshold
        assertFalse(Evaluation.of(offer(2400, 20, 8, 0), Profile.defaults(Profile.ELECTRIC), null, 16, false, 350).checkDestination);
    }

    @Test public void readsUbersEarningsHistory() {
        // Real "Historial de ganancias" screen from the log, 09/12
        String T = "com.ubercab.driver:id/ub__styled_icon_link_title", S = "com.ubercab.driver:id/ub__styled_icon_link_subtitle",
                H = "com.ubercab.driver:id/ub__styled_icon_link_tertiary_title", D = "com.ubercab.driver:id/ub__styled_text",
                B = "com.ubercab.driver:id/ub_badge_text_view";
        List<String[]> rows = Arrays.asList(
                new String[]{"", "Historial de ganancias"},
                new String[]{"com.ubercab.driver:id/pill_button", "Viajes"},
                new String[]{D, "mar, 8 de dic"},
                new String[]{T, "2.605,42 CRC"}, new String[]{B, "Se volvió a calcular"},
                new String[]{S, "\u2068Tarifa de prioridad de Uber\u2069 · \u206823 min 6 seg\u2069 · \u20688.77 km\u2069"},
                new String[]{H, "17:46"},
                new String[]{T, "1.680,58 CRC"}, new String[]{S, "\u2068Uber X\u2069 · \u20686 min 15 seg\u2069 · \u20681.49 km\u2069"}, new String[]{H, "17:27"},
                new String[]{D, "lun, 7 de dic"},
                new String[]{T, "0,00 CRC"}, new String[]{S, "\u2068Uber X\u2069 · \u2068El usuario canceló\u2069"}, new String[]{H, "18:11"},
                new String[]{T, "5.836,47 CRC"}, new String[]{S, "\u2068Uber X\u2069 · \u206847 min 53 seg\u2069 · \u206814.93 km\u2069"}, new String[]{H, "16:46"});
        assertTrue(Trips.isHistory(Arrays.asList("Historial de ganancias")));
        java.util.Calendar now = java.util.Calendar.getInstance();
        now.set(2026, java.util.Calendar.DECEMBER, 9, 22, 38, 0);
        List<Trips.Trip> t = Trips.parse(rows, now.getTimeInMillis());
        assertEquals(4, t.size());
        Trips.Trip a = t.get(0);
        assertEquals(2605.42, a.amount, 0.001);
        assertEquals("Tarifa de prioridad de Uber", a.product);
        assertEquals(23 * 60 + 6, a.seconds);
        assertEquals(8.77, a.km, 0.001);
        assertEquals("Se volvió a calcular", a.note);
        java.util.Calendar c = java.util.Calendar.getInstance();
        c.setTimeInMillis(a.ts);
        assertEquals(8, c.get(java.util.Calendar.DAY_OF_MONTH));
        assertEquals(java.util.Calendar.DECEMBER, c.get(java.util.Calendar.MONTH));
        assertEquals(17, c.get(java.util.Calendar.HOUR_OF_DAY));
        assertEquals(46, c.get(java.util.Calendar.MINUTE));
        assertTrue(t.get(2).cancelled);
        assertEquals("El usuario canceló", t.get(2).note);
        assertFalse(t.get(3).cancelled);
        assertEquals(14.93, t.get(3).km, 0.001);
        // An offer accepted at 17:20 was really driven (trip started 17:27); one at 18:05 was cancelled (18:11)
        assertNotNull(Trips.match(t.get(1).ts - 7 * 60_000L, t));
        Trips.Trip m = Trips.match(t.get(2).ts - 6 * 60_000L, t);
        assertTrue(m.cancelled);
        // Nothing within 25 min: never driven
        assertNull(Trips.match(t.get(0).ts + 3 * 3600_000L, t));
    }

    @Test public void remindsToEndTheTrip() {
        assertEquals(TripWatch.IN_TRIP, TripWatch.state(Arrays.asList("Dejar a Ana", "DESLIZA PARA FINALIZAR")));
        assertEquals(TripWatch.AT_PICKUP, TripWatch.state(Arrays.asList("Ingresa el PIN del usuario")));
        assertEquals(TripWatch.TO_PICKUP, TripWatch.state(Arrays.asList("Recoger a Ana")));
        assertEquals(TripWatch.DONE, TripWatch.state(Arrays.asList("Buscando viajes")));
        assertEquals(TripWatch.NONE, TripWatch.state(Arrays.asList("+2.000 CRC", "Aeropuerto de San José")));
        long t0 = 1_000_000_000L, m = TripWatch.MIN;
        TripWatch w = new TripWatch();
        assertFalse(w.update(TripWatch.IN_TRIP, t0, 15));
        assertFalse(w.update(TripWatch.NONE, t0 + 19 * m, 15));   // 15 min trip + 5 margin
        assertTrue(w.update(TripWatch.NONE, t0 + 20 * m, 15));    // first reminder
        assertFalse(w.update(TripWatch.IN_TRIP, t0 + 22 * m, 15));
        assertTrue(w.update(TripWatch.NONE, t0 + 25 * m, 15));    // second, 5 min later
        assertFalse(w.update(TripWatch.NONE, t0 + 40 * m, 15));   // never a third
        // Ending the trip stops it
        TripWatch e = new TripWatch();
        e.update(TripWatch.IN_TRIP, t0, 15);
        e.update(TripWatch.DONE, t0 + 14 * m, 15);
        assertFalse(e.update(TripWatch.NONE, t0 + 30 * m, 15));
        // Unknown trip length: 10 min minimum + 5
        TripWatch u = new TripWatch();
        u.update(TripWatch.IN_TRIP, t0, 0);
        assertTrue(u.update(TripWatch.NONE, t0 + 15 * m, 0));
    }

    @Test public void maxTotalTime() {
        Profile p = Profile.defaults(Profile.ELECTRIC);
        p.targetPerHour = 3000;
        Offer o = offer(6000, 46, 12, 0);                       // great pay, 46 min in total
        assertEquals(Evaluation.EXCELLENT, Evaluation.of(o, p, null, 10).verdict);
        p.maxTotalMin = 40;
        Evaluation e = Evaluation.of(o, p, null, 10, false, 350);
        assertEquals(Evaluation.BAD, e.verdict);
        assertFalse(e.top);
        assertTrue(e.detail().contains("46") || e.summary().contains("46"));
        p.maxTotalMin = 50;
        assertEquals(Evaluation.EXCELLENT, Evaluation.of(o, p, null, 10).verdict);
    }

    @Test public void placesNormalizeToUbersForm() {
        List<String> uber = Arrays.asList("Calle 5, CANOAS - ALAJUELA - ALAJUELA", "Av. 35, PAVAS - SAN JOSE");
        assertEquals("ALAJUELA, CANOAS - * - ALAJUELA", Places.normalize("ALAJUELA, CANOAS", uber));
        assertEquals("HATILLO - SAN JOSE", Places.normalize("hatillo", uber));       // district unique in the GAM
        assertEquals("SAN RAFAEL", Places.normalize("San Rafael", uber));           // a canton (Heredia) stays
        assertEquals("ULLOA - HEREDIA", Places.normalize("Ulloa", null));
        assertEquals("LEON XIII - TIBAS", Places.normalize("León XIII", null));
        assertEquals("PAVAS - SAN JOSE", Places.normalize("pavas - san jose", null));
        // What the zone would then match
        assertTrue(Zone.matchesAny(Places.normalize("ALAJUELA, CANOAS", uber), "CANOAS - ALAJUELA - ALAJUELA"));
        // Suggestions: Uber's own first, then official
        List<Places.Suggestion> g = Places.suggest("cano", uber, 5);
        assertEquals("CANOAS - ALAJUELA - ALAJUELA", g.get(0).entry);
        List<Places.Suggestion> sr = Places.suggest("san raf", null, 10);
        boolean alajuela = false;
        for (Places.Suggestion x : sr) alajuela |= x.entry.equals("SAN RAFAEL - ALAJUELA");
        assertTrue(alajuela);
    }

    @Test public void newRiderAtNightIsRed() {
        Profile p = Profile.defaults(Profile.ELECTRIC);
        Offer o = offer(3000, 20, 8, 0);
        o.riderTrips = 2; o.verified = true;   // verified: amber by day, red at night
        o.pickupLoc = "SAN PABLO - HEREDIA"; o.dropoffLoc = "SANTO DOMINGO - HEREDIA";
        assertEquals(Evaluation.RISK_CAUTION, Evaluation.of(o, p, Collections.emptyList(), 14).risk);
        assertEquals(Evaluation.RISK_DANGER, Evaluation.of(o, p, Collections.emptyList(), 22).risk);
        assertEquals(Evaluation.RISK_DANGER, Evaluation.of(o, p, Collections.emptyList(), 3).risk);
        o.riderTrips = 500;
        assertEquals(Evaluation.RISK_NONE, Evaluation.of(o, p, Collections.emptyList(), 22).risk);
    }

    @Test public void amberBandIsWider() {
        Profile p = Profile.defaults(Profile.ELECTRIC);
        p.energyPrice = 350; p.maintPerKm = 35;
        // The real Pavas → Multiplaza offer: ~₡3.360/h net. Was light red at 80%, now amber at 65%.
        Offer o = OfferParser.parse(Arrays.asList("UberX", "1.768,54 CRC", "19 min • 7.9 km", "A 4 min (1.3 km) de distancia",
                "Av. 35, PAVAS - SAN JOSE", "Viaje: 15 min (6.6 km)", "MULTIPLAZA ESCAZU - SAN RAFAEL - ESCAZU"));
        assertEquals(Evaluation.MARGINAL, Evaluation.of(o, p, null, 10).verdict);
        p.marginalFraction = 0.8;
        assertEquals(Evaluation.BAD, Evaluation.of(o, p, null, 10).verdict);
    }

    @Test public void wrappedAddressesAreJoined() {
        // Real OCR 10/12 17:25: pickup wrapped after "CITY MALL -"
        Offer a = OfferParser.parse(Arrays.asList("2 UberX Exclusiva", "5.490,13 CRC", "4,92 (724)", "O Verificado",
                "4) +1.250,00 CRC incluido", "A8 min (0.9 km) de distancia", "Radial FranciscoJ. Orlich, CITY MALL -",
                "ALAJUELA - ALAJUELA", "Viaje: 24 min (9.4 km)", "LA ASUNCION - BELEN", "Aceptar"));
        assertEquals("Radial FranciscoJ. Orlich, CITY MALL - ALAJUELA - ALAJUELA", a.pickupLoc);
        assertEquals("LA ASUNCION - BELEN", a.dropoffLoc);
        assertEquals(4.92, a.rating, 0.001);
        assertEquals(724, a.riderTrips);
        assertEquals(1250, a.boost, 0.01);
        // Screenshot 10/12 17:17: airport pickup wrapped in the middle of "RIO SEGUNDO"
        Offer b = OfferParser.parse(Arrays.asList("UberX", "6.231,95 CRC", "4,91 (335)", "Verificado", "+1.250,00 CRC incluido",
                "A 5 min (1.9 km) de distancia", "AEROPUERTO JUAN SANTAMARIA - RIO", "SEGUNDO - ALAJUELA",
                "Viaje: 34 min (10.4 km)", "TAMBOR - ALAJUELA", "Me interesa"));
        assertEquals("AEROPUERTO JUAN SANTAMARIA - RIO SEGUNDO - ALAJUELA", b.pickupLoc);
        assertEquals("TAMBOR - ALAJUELA", b.dropoffLoc);
        assertTrue(OfferParser.consistent(b));
        assertTrue(Zone.matchesAny("RIO SEGUNDO - ALAJUELA", b.pickupLoc));
        // Not wrapped: nothing joined
        Offer c = OfferParser.parse(Arrays.asList("UberX", "6.608,75 CRC", "4,91 (354)", "Verificado", "+1.250,00 CRC incluido",
                "A 2 min (0.5 km) de distancia", "RIO SEGUNDO - ALAJUELA", "Viaje: 37 min (13.5 km)", "CARRILLOS - POAS", "Aceptar"));
        assertEquals("RIO SEGUNDO - ALAJUELA", c.pickupLoc);
        assertEquals("CARRILLOS - POAS", c.dropoffLoc);
        assertEquals(14.0, c.totalKm, 0.01);
        assertEquals(39, c.totalMin);
    }

    @Test public void newRiderFlag() {
        Offer o = sample();
        o.riderTrips = 2;
        Evaluation e = Evaluation.of(o, en(Profile.defaults(Profile.ELECTRIC)), Collections.emptyList(), 12);
        assertEquals(Evaluation.RISK_CAUTION, e.risk);
    }

    @Test public void cashIsHardRed() {
        List<String> lines = new ArrayList<>(Samples.escazu());
        lines.add(5, "Efectivo");
        Offer o = OfferParser.parse(lines);
        assertTrue(o.cash);
        Profile p = en(Profile.defaults(Profile.ELECTRIC));
        Evaluation e = Evaluation.of(o, p, Collections.emptyList(), 12);
        assertEquals(Evaluation.BAD, e.verdict);
        assertEquals(Evaluation.RISK_DANGER, e.risk);
        assertTrue(e.riskLines.get(0).contains("CASH"));
        p.avoidCash = false;   // cash is always red now, whatever the switch says
        assertEquals(Evaluation.RISK_DANGER, Evaluation.of(o, p, Collections.emptyList(), 12).risk);
        assertFalse(sample().cash);
    }

    @Test public void dailyGoalTurnsOnHeadingHome() {
        Profile p = en(Profile.defaults(Profile.ELECTRIC));
        p.homeTerms = "SANTA ANA";
        Evaluation before = Evaluation.of(noBoost(), p, Collections.emptyList(), 12, false);
        assertEquals(Evaluation.GOOD, before.verdict);
        Evaluation after = Evaluation.of(noBoost(), p, Collections.emptyList(), 12, true);
        assertTrue(after.headingHome);
        assertEquals(Evaluation.MARGINAL, after.verdict);           // takes you away from home
        p.homeTerms = "Escazú, Santa Ana";
        assertEquals(Evaluation.GOOD, Evaluation.of(noBoost(), p, Collections.emptyList(), 12, true).verdict);
    }

    @Test public void homeDistanceNote() {
        Profile p = en(Profile.defaults(Profile.ELECTRIC));
        Evaluation e = Evaluation.of(noBoost(), p, Collections.emptyList(), 12, true);
        e.setHomeDelta(4.6);
        assertEquals("5 km closer to home", e.sideNote());
        e.setHomeDelta(-3.2);
        assertEquals("3 km further from home", e.sideNote());
        assertEquals(Evaluation.MARGINAL, e.verdict);
    }

    @Test public void distanceLimits() {
        Profile p = en(Profile.defaults(Profile.ELECTRIC));
        p.maxPickupKm = 3;
        assertEquals(Evaluation.BAD, Evaluation.of(noBoost(), p, Collections.emptyList(), 12).verdict);
        p.maxPickupKm = 4;
        assertEquals(Evaluation.GOOD, Evaluation.of(noBoost(), p, Collections.emptyList(), 12).verdict);
    }

    @Test public void voiceIsSilentByDefault() {
        Profile p = en(Profile.defaults(Profile.ELECTRIC));
        Evaluation e = Evaluation.of(noBoost(), p, Collections.emptyList(), 12);
        assertNull(e.spoken(p.voiceMode));
        assertNull(e.spoken(Profile.VOICE_WARNINGS));
        assertEquals("You keep 1670, Good", e.spoken(Profile.VOICE_ALL));
        Offer o = noBoost();
        o.cash = true;
        assertEquals("Cash trip, avoid", Evaluation.of(o, p, Collections.emptyList(), 12).spoken(Profile.VOICE_WARNINGS));
    }

    @Test public void spanishIsDefaultAndPortugueseWorks() {
        Profile p = Profile.defaults(Profile.ELECTRIC);
        Evaluation es = Evaluation.of(noBoost(), p, Collections.emptyList(), 12);
        assertTrue(es.headline().startsWith("BUENO"));
        assertEquals("recogida lejos", es.sideNote());
        p.lang = I18n.PT;
        p.targetPerHour = 3000;
        assertTrue(Evaluation.of(sample(), p, Collections.emptyList(), 12).headline().startsWith("EXCELENTE"));
        Offer o = noBoost();
        o.cash = true;
        assertEquals("💵 DINHEIRO — EVITAR", Evaluation.of(o, p, Collections.emptyList(), 12).riskLines.get(0));
    }

    @Test public void moneyFormats() {
        assertEquals(1837.53, Text.money("1.837,53"), 0.001);
        assertEquals(1837.53, Text.money("1,837.53"), 0.001);
        assertEquals(12500, Text.money("12.500"), 0.001);
        assertEquals("₡1.677", Text.crc(1677.4));
    }

    @Test public void verifiedBadge() {
        Profile p = en(Profile.defaults(Profile.ELECTRIC));
        Offer o = noBoost(); o.riderTrips = 3; o.verified = false;
        Evaluation e = Evaluation.of(o, p, Collections.emptyList(), 12);
        assertEquals(Evaluation.RISK_DANGER, e.risk);          // new + unverified = red, even by day
        assertFalse(e.top);
        o.verified = true;
        assertEquals(Evaluation.RISK_CAUTION, Evaluation.of(o, p, Collections.emptyList(), 12).risk); // verified: amber only
        o.verified = false; p.unverifiedNewRed = false;
        assertEquals(Evaluation.RISK_CAUTION, Evaluation.of(o, p, Collections.emptyList(), 12).risk); // switch off
        // Badge read even when OCR merges it with the surge chip, or misspells it
        Offer m = OfferParser.parse(java.util.Arrays.asList("UberX", "1.837,53 CRC", "18 min • 5.0 km",
                "4,86 (8) Verifcado +400,00 CRC incluido", "A 12 min (3.4 km) de distancia", "TREJOS - SAN RAFAEL - ESCAZU",
                "Viaje: 6 min (1.6 km)", "ESCAZU -ESCAZU"));
        assertNotNull(m);
        assertEquals(8, m.riderTrips);
        assertTrue(m.verified);
        assertTrue(sample().verified);
    }

    // ---------- Camino a casa ----------
    private static final double[] HOME = {10.000, -84.220}, HERE = {9.990, -84.130}, ON_ROUTE = {9.995, -84.190}, FAR = {9.920, -84.140};

    private static Profile commuter() {
        Profile p = Profile.defaults(Profile.ELECTRIC);
        p.commute = true; p.homeLat = HOME[0]; p.homeLng = HOME[1];
        p.targetPerHour = 5000; p.arriveByMin = 18 * 60 + 30; p.maxExtraMin = 30;
        return p;
    }

    @Test public void commuteOnTheWayIsGreenEvenIfSmall() {
        Commute.Result r = Commute.of(HERE, null, ON_ROUTE, HOME, 15, 1500, 15 * 60 + 30, 17 * 60 + 25, commuter(), 24);
        assertTrue(r.closerKm > 5);
        assertEquals(Commute.ON_WAY, r.kind);
        assertTrue(r.extraMin <= 10);
        assertFalse(r.approx);
    }

    @Test public void commuteLateIsRed() {
        Commute.Result r = Commute.of(HERE, null, FAR, HOME, 30, 6000, 17 * 60 + 50, 17 * 60 + 25, commuter(), 24);
        assertEquals(Commute.LATE, r.kind);
        Evaluation e = Evaluation.of(offer(6000, 30, 13, 0), commuter(), Collections.emptyList(), 17);
        e.applyCommute(r);
        assertEquals(Evaluation.RISK_DANGER, e.risk);
        assertEquals(Evaluation.BAD, e.verdict);
        assertFalse(e.top);
        assertTrue(e.commuteRed());
    }

    @Test public void commuteAfterDarkAwayIsRedButOnTheWayIsNot() {
        Profile p = commuter();
        int sunset = 17 * 60 + 25;
        Commute.Result away = Commute.of(HERE, null, FAR, HOME, 12, 3000, 17 * 60 + 20, sunset, p, 24);
        assertEquals(Commute.DARK, away.kind);
        Commute.Result way = Commute.of(HERE, null, ON_ROUTE, HOME, 12, 1500, 17 * 60 + 20, sunset, p, 24);
        assertEquals(Commute.ON_WAY, way.kind);
        p.strictAfterDark = false;
        assertNotEquals(Commute.DARK, Commute.of(HERE, null, FAR, HOME, 12, 3000, 17 * 60 + 20, sunset, p, 24).kind);
    }

    @Test public void commuteAwayCheapIsBad() {
        Commute.Result r = Commute.of(HERE, null, FAR, HOME, 25, 1200, 15 * 60, 17 * 60 + 25, commuter(), 24);
        assertEquals(Commute.AWAY, r.kind);
        assertTrue(r.closerKm < 0);
    }

    @Test public void commuteNeverHidesZoneDanger() {
        Evaluation e = Evaluation.of(offer(3000, 20, 8, 0), commuter(), Collections.emptyList(), 15);
        e.risk = Evaluation.RISK_DANGER; e.verdict = Evaluation.BAD;
        e.applyCommute(Commute.of(HERE, null, ON_ROUTE, HOME, 15, 1500, 15 * 60, 17 * 60 + 25, commuter(), 24));
        assertEquals(Evaluation.BAD, e.verdict);
        assertNotNull(e.commuteLine);
    }

    @Test public void commuteUsesPickupWhenNoGps() {
        Commute.Result r = Commute.of(null, HERE, ON_ROUTE, HOME, 15, 1500, 15 * 60, 17 * 60 + 25, commuter(), 24);
        assertTrue(r.approx);
        assertNull(Commute.of(null, null, ON_ROUTE, HOME, 15, 1500, 15 * 60, 17 * 60 + 25, commuter(), 24));
    }

    @Test public void commuteWindowAndClock() {
        Profile p = commuter(); p.commuteStartMin = 15 * 60;
        java.util.Calendar c = java.util.Calendar.getInstance();
        c.set(2026, java.util.Calendar.DECEMBER, 10, 16, 0);   // Thursday
        assertTrue(Commute.active(p, c));
        c.set(java.util.Calendar.HOUR_OF_DAY, 19);
        assertFalse(Commute.active(p, c));
        c.set(2026, java.util.Calendar.DECEMBER, 12, 16, 0);   // Saturday
        assertFalse(Commute.active(p, c));
        p.homeLat = 0;
        c.set(2026, java.util.Calendar.DECEMBER, 10, 16, 0);
        assertFalse(Commute.active(p, c));
        assertEquals(18 * 60 + 30, Commute.parseClock("6:30 pm"));
        assertEquals(15 * 60, Commute.parseClock("15"));
        assertEquals(15 * 60 + 5, Commute.parseClock("15:05"));
        assertEquals(-1, Commute.parseClock("25:00"));
        assertEquals("6:30 pm", Commute.clock(18 * 60 + 30));
        assertEquals("18:30", Commute.clock24(18 * 60 + 30));
    }

    @Test public void sunsetInAlajuelaInDecember() {
        java.util.Calendar c = java.util.Calendar.getInstance(java.util.TimeZone.getTimeZone("America/Costa_Rica"));
        c.set(2026, java.util.Calendar.DECEMBER, 10, 12, 0);
        int s = Commute.sunsetMin(c, 10.00, -84.22);
        assertTrue("sunset " + Commute.clock(s), s >= 17 * 60 + 10 && s <= 17 * 60 + 35);
    }

    @Test public void learnedSpeed() {
        List<double[]> few = new ArrayList<>();
        few.add(new double[]{10, 1800});
        assertEquals(Commute.DEFAULT_KMH, Commute.learnedKmh(few), 0.01);
        List<double[]> many = new ArrayList<>();
        for (int i = 0; i < 6; i++) many.add(new double[]{10, 2400});   // 15 km/h
        assertEquals(15, Commute.learnedKmh(many), 0.01);
    }

    // ---------- Dec 11 log: same offer read mid-animation ----------
    @Test public void secondReadingCompletesTheSameOffer() {
        Offer first = OfferParser.parse(java.util.Arrays.asList("UberX", "2.454 CRC", "4,94 (287) Verificado", "+300,00 CRC incluido",
                "A Menos de 1 min (0.1 km) de distancia", "Viaje: 9 min (2.7 km)", "ALAJUELA - ALAJUELA"));
        Offer second = OfferParser.parse(java.util.Arrays.asList("UberX", "2.454 CRC", "4,94 (287) Verificado", "+300,00 CRC incluido",
                "A 1 min (0.1 km) de distancia", "RIO SEGUNDO - ALAJUELA", "Viaje: 9 min (2.7 km)", "ALAJUELA - ALAJUELA"));
        assertNotNull(first); assertNotNull(second);
        assertTrue(OfferParser.sameOffer(first, second));
        first.pickupLoc = "";
        assertTrue(OfferParser.mergeInto(first, second));
        assertEquals("RIO SEGUNDO - ALAJUELA", first.pickupLoc);
        assertFalse(OfferParser.mergeInto(first, second));       // nothing new the second time
        // A garbled destination is replaced by the clean one
        first.dropoffLoc = "ALAJUELA ALAEA Viajes";
        assertTrue(OfferParser.mergeInto(first, second));
        assertEquals("ALAJUELA - ALAJUELA", first.dropoffLoc);
        // Two different offers that happen to pay the same are NOT merged (17:23 vs 17:24, both ₡2.454)
        Offer other = OfferParser.parse(java.util.Arrays.asList("Uber Priority", "2.454 CRC", "4,98 (176)", "+500,00 CRC incluido",
                "A 2 min (0.5 km) de distancia", "RIO SEGUNDO - ALAJUELA", "Viaje: 13 min (4.3 km)", "A vei 12, LA RIBERA - BELEN"));
        assertNotNull(other);
        assertFalse(OfferParser.sameOffer(second, other));
    }

    @Test public void promotionIsMoneyNotATrip() {
        Trips.Trip t = new Trips.Trip();
        t.amount = 10000; t.product = "Promoción";
        assertTrue(t.isBonus());
        t.product = "Uber X"; t.km = 2.6; t.seconds = 1043;
        assertFalse(t.isBonus());
    }

    @Test public void shortTripsDontTriggerPaysTooWell() {
        Profile p = en(Profile.defaults(Profile.ELECTRIC));
        Offer shortTrip = offer(2454, 9, 3, 0);
        shortTrip.tripKm = 2.7;
        assertFalse(Evaluation.of(shortTrip, p, Collections.emptyList(), 17, false, 350).checkDestination);
    }

    // ---------- Dec 12 screenshots ----------
    @Test public void oneZoneLinePerSide() {
        Profile p = en(Profile.defaults(Profile.ELECTRIC));
        Offer o = noBoost();
        o.pickupLoc = "O A vei 1, COPAN - ALAJUELA - ALAJUELA";
        List<Zone> zones = new ArrayList<>();
        Zone a = new Zone(); a.terms = "COPAN - ALAJUELA"; a.label = "Copán"; a.level = Zone.CAUTION; zones.add(a);
        Zone b = new Zone(); b.terms = "COPAN - ALAJUELA - ALAJUELA"; b.label = "COPAN - ALAJUELA - ALAJUELA"; b.level = Zone.CAUTION; zones.add(b);
        Evaluation e = Evaluation.of(o, p, zones, 9);
        long pickupLines = e.riskLines.stream().filter(l -> l.toUpperCase().contains("PICKUP")).count();
        assertEquals(1, pickupLines);
        assertEquals("Copan, Alajuela", Evaluation.place(o.pickupLoc));   // pin letter and street dropped
    }

    @Test public void smallTripIsNotRainbowJustForTheDailyChunk() {
        Profile p = en(Profile.defaults(Profile.ELECTRIC));
        p.targetPerHour = 5000; p.dailyGoal = 10000;
        Offer o = offer(1650, 13, 5.3, 0);   // keeps ~₡1.400 in 13 min: good, but not rainbow
        Evaluation e = Evaluation.of(o, p, Collections.emptyList(), 8);
        assertNotEquals(Evaluation.EXCELLENT, e.verdict);
    }

    // ---------- Dec 13 ----------
    @Test public void fareThatLostItsDecimalIsRepaired() {
        Offer o = OfferParser.parse(java.util.Arrays.asList("Uber Priority Exclusiva", "221755 CRC", "4,87 (2056)",
                "A 7 min (1.9 km) de distancia", "Calle Los Morera, SAN ANTONIO - ALAJUELA", "Viaje: 10 min (2.7 km)",
                "CITY MALL - ALAJUELA - ALAJUELA", "Aceptar"));
        assertNotNull(o);
        assertTrue(OfferParser.consistent(o));
        assertEquals(2217.55, o.fare, 0.01);
    }

    @Test public void placeWithoutCantonMayBeAZone() {
        Profile p = en(Profile.defaults(Profile.ELECTRIC));
        Offer o = noBoost();
        o.dropoffLoc = "PUEBLO NUEVO";
        List<Zone> zones = new ArrayList<>();
        Zone z = new Zone(); z.terms = "PUEBLO NUEVO - ALAJUELA - ALAJUELA"; z.label = "Pueblo Nuevo"; z.level = Zone.DANGER; zones.add(z);
        Evaluation e = Evaluation.of(o, p, zones, 12);
        assertEquals(Evaluation.RISK_CAUTION, e.risk);
        assertTrue(e.riskLines.get(0).contains("maybe"));
        assertFalse(e.top);
        o.dropoffLoc = "PUEBLO NUEVO - ALAJUELA - ALAJUELA";
        assertEquals(Evaluation.RISK_DANGER, Evaluation.of(o, p, zones, 12).risk);
    }

    @Test public void uberWeeklySummary() {
        List<String> t = java.util.Arrays.asList("7 dic - 14 dic", "71.749,03 CRC", "20.626,25 CRC", "Estadísticas", "Conectado", "13 h 32 m",
                "Viajes", "32", "Puntos", "209", "Desglose", "Tarifa neta", "61.749,03 CRC", "Incentivos", "10.000,00 CRC",
                "Ganancias totales", "71.749,03 CRC");
        assertTrue(Weekly.isWeekly(t));
        Weekly.Week w = Weekly.read(t);
        assertNotNull(w);
        assertEquals("7 dic - 14 dic", w.label);
        assertEquals(812, w.onlineMin, 0.1);
        assertEquals(32, w.trips);
        assertEquals(61749.03, w.fares, 0.01);
        assertEquals(10000, w.incentives, 0.01);
        assertEquals(71749.03, w.total, 0.01);
        assertEquals(5301, w.perHour(), 2);
        assertEquals(4563, w.faresPerHour(), 2);
        Weekly.Week back = Weekly.Week.parse(w.serialize());
        assertEquals(w.trips, back.trips);
        assertEquals(w.label, back.label);
    }

    @Test public void daysGroupIntoMondayWeeks() {
        java.util.Calendar c = java.util.Calendar.getInstance();
        c.set(2026, java.util.Calendar.DECEMBER, 7, 12, 0);   // Monday
        long mon = Days.dayStart(c.getTimeInMillis());
        List<Days.Day> days = new ArrayList<>();
        for (int i = 0; i < 9; i++) {                          // Mon 7 → Tue 15
            Days.Day d = new Days.Day();
            d.start = Days.dayStart(mon + i * Days.DAY + 3 * 3600_000L);
            d.uberEarned = 10000; d.onlineMin = 120; d.trips = 4;
            days.add(d);
        }
        List<Days.WeekSum> w = Days.weeks(days);
        assertEquals(2, w.size());
        assertEquals(2, w.get(0).daysWorked);                // newest first: Mon 14 + Tue 15
        assertEquals(7, w.get(1).daysWorked);
        assertEquals(70000, w.get(1).earned, 0.1);
        assertEquals(28, w.get(1).trips);
        assertEquals(5000, w.get(1).perHour(), 0.1);
    }

    @Test public void bestHoursAndWeekPace() {
        java.util.Calendar c = java.util.Calendar.getInstance();
        c.set(2026, java.util.Calendar.DECEMBER, 8, 16, 30);   // Tuesday 16:30 → block 15–18
        List<Trips.Trip> ts = new ArrayList<>();
        for (int i = 0; i < 2; i++) { Trips.Trip t = new Trips.Trip(); t.ts = c.getTimeInMillis() + i * 600_000L; t.amount = 3000; ts.add(t); }
        c.add(java.util.Calendar.DAY_OF_YEAR, 7);                // next Tuesday, same block
        Trips.Trip t = new Trips.Trip(); t.ts = c.getTimeInMillis(); t.amount = 2000; ts.add(t);
        double[][] g = Days.bestHours(ts);
        assertEquals(4000, g[1][3], 0.1);                        // (3000+3000+2000) over 2 Tuesdays
        assertEquals(-1, g[0][0], 0.1);
        assertEquals(70000, Days.weekPace(20000, 2), 0.1);       // ₡20.000 by Tuesday → ₡70.000 by Sunday
    }
}
