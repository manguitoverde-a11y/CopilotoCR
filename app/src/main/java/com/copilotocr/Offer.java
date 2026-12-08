package com.copilotocr;

/** One ride offer as read from the Uber Driver screen. Pure Java. */
public class Offer {
    public String product = "";
    public double fare;          // what the card shows (driver earnings), CRC
    public double boost;         // "+400,00 CRC incluido"
    public int totalMin;
    public double totalKm;
    public int pickupMin;
    public double pickupKm;
    public int tripMin;
    public double tripKm;
    public double rating;        // rider rating, 0 = not shown
    public int riderTrips = -1;  // rider completed trips, -1 = not shown
    public boolean verified;
    public boolean cash;         // Uber marks the trip as cash ("Efectivo")
    /** Uber's own "Zona de alerta" (warning icon / brown address) on the pickup or drop-off. */
    public boolean uberAlertPickup, uberAlertDropoff;
    public String pickupLoc = "";
    public String dropoffLoc = "";

    /** Used to avoid evaluating/logging the same offer twice. */
    public String signature() {
        return Math.round(fare) + "|" + totalMin + "|" + totalKm + "|" + pickupLoc + "|" + dropoffLoc;
    }
}
