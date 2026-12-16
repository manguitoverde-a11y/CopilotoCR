package com.copilotocr;

/**
 * Vehicle + earnings settings. Works for any vehicle: you set how far it goes per unit of
 * energy (km per kWh or km per liter) and what that unit costs. Pure Java.
 */
public class Profile {
    public static final String ELECTRIC = "Electric", GASOLINE = "Gasoline", DIESEL = "Diesel",
            HYBRID = "Hybrid", MOTORCYCLE = "Motorcycle";
    public static final String[] TYPES = {ELECTRIC, GASOLINE, DIESEL, HYBRID, MOTORCYCLE};

    public String type = GASOLINE;
    /** App language: "es" (default), "en" or "pt". */
    public String lang = I18n.ES;
    public double efficiency;      // km per kWh (electric) or km per liter (others)
    public double energyPrice;     // CRC per kWh or per liter
    public double maintPerKm;      // tires, oil, brakes, wear — CRC per km
    public double fixedPerHour;    // insurance, rental, phone plan... spread per driving hour
    public double feePercent;      // extra commission to subtract, if the card shows gross fare
    /** Net earnings per hour considered "good". 5000 CRC ≈ US$10/h (US minimum-wage benchmark). */
    public double targetPerHour = 5000;
    /** Net per hour at or above target × this = "excellent" (rainbow card). */
    public double excellentFactor = 1.5;
    /** Also rainbow: a trip above the hourly goal that keeps at least this share of the daily goal. */
    public double chunkFraction = 0.10;
    /** Daily earnings goal; when reached, heading-home mode switches on by itself. */
    public double dailyGoal = 30000;
    /** Saves how Uber builds each offer card, to tune detection. Off by default. */
    public boolean learningMode = false;
    /** Small bubble at the screen edge while Uber is open, showing Copiloto is reading. On by default. */
    public boolean showBubble = true;
    /** Reminder when the in-trip screen stays up long after the trip should have ended. On by default. */
    public boolean remindEnd = true;
    /** Modo turno: while connected in Uber, read the screen whatever app is in front. On by default. */
    public boolean shiftMode = true;
    /** Below target but at least this fraction of it = "marginal". */
    /** Amber ("think about it") starts at this share of the hourly goal; below it, light red. */
    public double marginalFraction = 0.65;
    public int minRiderTrips = 10;
    public double minRating = 4.7;
    /** A new rider WITHOUT Uber's "Verificado" badge = red card. */
    public boolean unverifiedNewRed = true;

    /** "Night" for rider rules: new rider at night = red. Minutes of the day, default 20:00 → 5:00. */
    public int nightFromMin = 20 * 60, nightToMin = 5 * 60;
    /** Warn when an offer pays far above normal (others may be declining that destination). */
    public boolean checkHighPay = true;
    /** Vibrate + red banner when the trip screen says the rider pays cash (Uber no longer shows it on the offer). */
    public boolean cashWarn = true;
    /** Weekly money goal (₡). 0 = six times the daily goal. */
    public double weeklyGoal = 0;

    public double weekGoal() { return weeklyGoal > 0 ? weeklyGoal : dailyGoal * 6; }

    public boolean isNight(int hour) {
        int m = hour * 60;
        return nightFromMin > nightToMin ? (m >= nightFromMin || m < nightToMin) : (m >= nightFromMin && m < nightToMin);
    }

    // ---- Camino a casa ----
    public boolean commute = false;
    /** Weekdays only. */
    public boolean commuteWeekdays = true;
    /** Turns on from this minute of the day (15:00) until arriveByMin. */
    public int commuteStartMin = 15 * 60;
    /** Want to be home by this minute of the day (18:30). */
    public int arriveByMin = 18 * 60 + 30;
    /** Most extra minutes a trip may add to the drive home before it's café/red. */
    public int maxExtraMin = 30;
    /** After dark, only trips that bring you closer stay green. */
    public boolean strictAfterDark = true;
    /** Exact home point, pinned with "Estoy en casa". 0 = not set. */
    public double homeLat = 0, homeLng = 0;

    /** Cash trips: red card and "avoid" whatever they pay. */
    public boolean avoidCash = true;
    /** Place names (as Uber writes them) that count as near home, e.g. "ESCAZU, SANTA ANA". */
    public String homeTerms = "";
    /** 0 = no limit. */
    public double maxPickupKm = 0, maxTripKm = 0;
    /** Longest offer you'll take, pickup + trip, in minutes. 0 = no limit. */
    public int maxTotalMin = 0;
    /** Heading-home mode: on now, or automatically from this hour (-1 = never automatic). */
    public boolean headingHomeNow = false;
    public int headingHomeAfter = -1;

    public static final int VOICE_OFF = 0, VOICE_WARNINGS = 1, VOICE_ALL = 2;
    /** Off by default: no sound unless the driver turns it on. */
    public int voiceMode = VOICE_OFF;

    public boolean headingHomeAt(int hour) {
        if (headingHomeNow) return true;
        if (headingHomeAfter < 0) return false;
        // "after 21" stays on past midnight until 05:00
        return hour >= headingHomeAfter || (headingHomeAfter > 5 && hour < 5);
    }

    public boolean isElectric() { return ELECTRIC.equals(type); }
    public String unit() { return isElectric() ? "kWh" : "liter"; }

    /** Starting estimates per vehicle type. The driver should replace them with real numbers. */
    public static Profile defaults(String type) {
        Profile p = new Profile();
        p.type = type;
        switch (type) {
            case ELECTRIC:   p.efficiency = 6.5;  p.energyPrice = 120; p.maintPerKm = 15; break;
            case DIESEL:     p.efficiency = 14;   p.energyPrice = 700; p.maintPerKm = 30; break;
            case HYBRID:     p.efficiency = 20;   p.energyPrice = 780; p.maintPerKm = 25; break;
            case MOTORCYCLE: p.efficiency = 30;   p.energyPrice = 780; p.maintPerKm = 12; break;
            default:         p.efficiency = 12;   p.energyPrice = 780; p.maintPerKm = 30; break;
        }
        return p;
    }

    public double energyCostPerKm() {
        return efficiency > 0 ? energyPrice / efficiency : 0;
    }
}
