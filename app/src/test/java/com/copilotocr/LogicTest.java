package com.copilotocr;

import static org.junit.Assert.*;

import java.util.Arrays;
import java.util.Collections;
import org.junit.Test;

public class LogicTest {

    private static Profile en(Profile p) { p.lang = I18n.EN; return p; }

    @Test public void spanishIsDefaultAndPortugueseWorks() {
        Offer o = OfferParser.parse(Samples.escazu());
        Profile p = Profile.defaults(Profile.ELECTRIC);
        Evaluation es = Evaluation.of(o, p, Collections.emptyList(), 12);
        assertTrue(es.headline().contains("BUENO"));
        assertEquals("Bueno, 5600 por hora", es.spoken(Profile.VOICE_ALL));
        assertTrue(es.notes.get(0).startsWith("La recogida es 68%"));
        p.lang = I18n.PT;
        assertTrue(Evaluation.of(o, p, Collections.emptyList(), 12).headline().contains("BOM"));
        o.cash = true;
        assertEquals("💵 DINHEIRO — EVITAR", Evaluation.of(o, p, Collections.emptyList(), 12).riskLines.get(0));
    }

    @Test public void parsesCostaRicaCard() {
        Offer o = OfferParser.parse(Samples.escazu());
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
    }

    @Test public void notAnOffer() {
        assertNull(OfferParser.parse(Arrays.asList("₡12.500", "Estás en línea", "Buscando viajes")));
    }

    @Test public void electricVsGasoline() {
        Offer o = OfferParser.parse(Samples.escazu());
        Evaluation ev = Evaluation.of(o, en(Profile.defaults(Profile.ELECTRIC)), Collections.emptyList(), 12);
        Evaluation gas = Evaluation.of(o, en(Profile.defaults(Profile.GASOLINE)), Collections.emptyList(), 12);
        assertEquals(Evaluation.GOOD, ev.verdict);      // ~5.600/h
        assertEquals(Evaluation.MARGINAL, gas.verdict); // ~4.500/h
        assertTrue(ev.notes.get(0).startsWith("Pickup is 68%"));
    }

    @Test public void zoneMatchingAndHours() {
        Zone z = new Zone();
        z.label = "Escazú centro"; z.terms = "Escazú"; z.appliesTo = Zone.DROPOFF;
        z.startHour = 20; z.endHour = 5;
        assertTrue(z.matches("ESCAZU -ESCAZU"));
        assertFalse(z.matches("PAVAS - SAN JOSE"));
        assertTrue(z.activeAt(23));
        assertTrue(z.activeAt(3));
        assertFalse(z.activeAt(12));

        Offer o = OfferParser.parse(Samples.escazu());
        Profile p = en(Profile.defaults(Profile.ELECTRIC));
        assertEquals(Evaluation.RISK_DANGER, Evaluation.of(o, p, Collections.singletonList(z), 22).risk);
        assertEquals(Evaluation.RISK_NONE, Evaluation.of(o, p, Collections.singletonList(z), 12).risk);
    }

    @Test public void newRiderFlag() {
        Offer o = OfferParser.parse(Samples.escazu());
        o.riderTrips = 2;
        Evaluation e = Evaluation.of(o, en(Profile.defaults(Profile.ELECTRIC)), Collections.emptyList(), 12);
        assertEquals(Evaluation.RISK_CAUTION, e.risk);
    }

    @Test public void cashIsHardRed() {
        java.util.List<String> lines = new java.util.ArrayList<>(Samples.escazu());
        lines.add(5, "Efectivo");
        Offer o = OfferParser.parse(lines);
        assertTrue(o.cash);
        Profile p = en(Profile.defaults(Profile.ELECTRIC));
        Evaluation e = Evaluation.of(o, p, Collections.emptyList(), 12);
        assertEquals(Evaluation.BAD, e.verdict);
        assertEquals(Evaluation.RISK_DANGER, e.risk);
        assertTrue(e.riskLines.get(0).contains("CASH"));
        p.avoidCash = false;
        assertEquals(Evaluation.GOOD, Evaluation.of(o, p, Collections.emptyList(), 12).verdict);
        assertFalse(OfferParser.parse(Samples.escazu()).cash);
    }

    @Test public void homeAreaAndHeadingHome() {
        Offer o = OfferParser.parse(Samples.escazu());
        Profile p = en(Profile.defaults(Profile.ELECTRIC));
        p.homeTerms = "SANTA ANA";
        assertTrue(Evaluation.of(o, p, Collections.emptyList(), 12).notes.contains("🏠 Ends outside your home area"));
        assertEquals(Evaluation.GOOD, Evaluation.of(o, p, Collections.emptyList(), 12).verdict);
        p.headingHomeAfter = 21;
        assertEquals(Evaluation.BAD, Evaluation.of(o, p, Collections.emptyList(), 22).verdict);
        assertEquals(Evaluation.BAD, Evaluation.of(o, p, Collections.emptyList(), 2).verdict);
        p.homeTerms = "Escazú, Santa Ana";
        assertEquals(Evaluation.GOOD, Evaluation.of(o, p, Collections.emptyList(), 22).verdict);
    }

    @Test public void distanceLimits() {
        Offer o = OfferParser.parse(Samples.escazu());
        Profile p = en(Profile.defaults(Profile.ELECTRIC));
        p.maxPickupKm = 3;
        assertEquals(Evaluation.BAD, Evaluation.of(o, p, Collections.emptyList(), 12).verdict);
        p.maxPickupKm = 4;
        assertEquals(Evaluation.GOOD, Evaluation.of(o, p, Collections.emptyList(), 12).verdict);
    }

    @Test public void voiceIsSilentByDefault() {
        Offer o = OfferParser.parse(Samples.escazu());
        Profile p = en(Profile.defaults(Profile.ELECTRIC));
        Evaluation e = Evaluation.of(o, p, Collections.emptyList(), 12);
        assertNull(e.spoken(p.voiceMode));
        assertNull(e.spoken(Profile.VOICE_WARNINGS));      // nothing wrong -> no sound
        assertEquals("Good, 5600 per hour", e.spoken(Profile.VOICE_ALL));
        o.cash = true;
        assertEquals("Cash trip, avoid", Evaluation.of(o, p, Collections.emptyList(), 12).spoken(Profile.VOICE_WARNINGS));
    }

    @Test public void moneyFormats() {
        assertEquals(1837.53, Text.money("1.837,53"), 0.001);
        assertEquals(1837.53, Text.money("1,837.53"), 0.001);
        assertEquals(12500, Text.money("12.500"), 0.001);
        assertEquals("₡1.677", Text.crc(1677.4));
    }
}
