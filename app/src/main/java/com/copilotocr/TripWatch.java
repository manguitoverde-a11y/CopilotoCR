package com.copilotocr;

import java.util.List;
import java.util.Locale;

/**
 * "Did you forget to end the trip?" Follows Uber's trip screens by their words. When the in-trip screen
 * (the one with "Finalizar viaje") stays up well past the trip's expected length, it asks for a reminder:
 * at most twice, 5 minutes apart. Never touches Uber. Pure Java.
 */
public final class TripWatch {
    public static final int NONE = 0, TO_PICKUP = 1, AT_PICKUP = 2, IN_TRIP = 3, DONE = 4;
    public static final long MIN = 60_000L;

    /** Which trip screen Uber is showing, from its text (screen nodes or the text reader). */
    public static int state(List<String> texts) {
        StringBuilder b = new StringBuilder();
        for (String t : texts) if (t != null) b.append(' ').append(t.toLowerCase(Locale.ROOT));
        String s = b.toString();
        if (s.contains("finalizar viaje") || s.contains("finalizar el viaje") || s.contains("desliza para finalizar")
                || s.contains("completar viaje") || s.contains("dejar a ")) return IN_TRIP;
        if (s.contains("iniciar viaje") || s.contains("desliza para iniciar") || s.contains("ingresa el pin")
                || s.contains("pin del usuario") || s.contains("esperando a ")) return AT_PICKUP;
        if (s.contains("recoger a ")) return TO_PICKUP;
        if (s.contains("viaje completado") || s.contains("califica a") || s.contains("calificar al")
                || s.contains("buscando viajes") || s.contains("estás conectado") || s.contains("estas conectado")) return DONE;
        return NONE;
    }

    public long inTripSince, remindAt;
    public int reminders;

    /**
     * @param state       what Uber shows now (NONE if unknown or not on screen)
     * @param tripMinutes the accepted offer's trip length, 0 if unknown
     * @return true when a reminder should go out now
     */
    public boolean update(int state, long now, int tripMinutes) {
        if (state == IN_TRIP && inTripSince == 0) {
            inTripSince = now;
            remindAt = now + (Math.max(tripMinutes, 10) + 5) * MIN; // expected length + 5 min of margin
            reminders = 0;
        } else if (state == DONE || state == TO_PICKUP || state == AT_PICKUP) {
            inTripSince = 0;
        }
        if (inTripSince > 0 && now - inTripSince > 3 * 60 * MIN) inTripSince = 0; // stale
        if (inTripSince > 0 && reminders < 2 && now >= remindAt) {
            reminders++;
            remindAt = now + 5 * MIN;
            return true;
        }
        return false;
    }
}
