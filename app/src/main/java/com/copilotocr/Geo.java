package com.copilotocr;

import android.content.Context;
import android.location.Address;
import android.location.Geocoder;

import java.util.List;
import java.util.Locale;

/**
 * Turns Uber's place text ("PUEBLO NUEVO - ALAJUELA - ALAJUELA") into an approximate point, so the app
 * can tell whether a trip brings the driver closer to home. Neighbourhood level only (≈1 km).
 * Results are cached; call off the main thread.
 */
public final class Geo {
    private Geo() {}

    public static double[] point(Context c, Store store, String place) {
        if (place == null || place.trim().isEmpty()) return null;
        String key = Text.norm(place);
        double[] cached = store.cachedPoint(key);
        if (cached != null) return cached.length == 2 ? cached : null;
        double[] p = null;
        try {
            if (Geocoder.isPresent()) {
                String query = place.replace(" - ", ", ").replace("-", ", ") + ", Costa Rica";
                @SuppressWarnings("deprecation")
                List<Address> list = new Geocoder(c, new Locale("es", "CR")).getFromLocationName(query, 1);
                if (list != null && !list.isEmpty() && list.get(0).hasLatitude()) {
                    p = new double[]{list.get(0).getLatitude(), list.get(0).getLongitude()};
                }
            }
        } catch (Exception ignored) {}
        store.cachePoint(key, p);
        return p;
    }

    /** Straight-line distance in km. */
    public static double km(double[] a, double[] b) {
        double r = 6371, dLat = Math.toRadians(b[0] - a[0]), dLon = Math.toRadians(b[1] - a[1]);
        double h = Math.sin(dLat / 2) * Math.sin(dLat / 2)
                + Math.cos(Math.toRadians(a[0])) * Math.cos(Math.toRadians(b[0])) * Math.sin(dLon / 2) * Math.sin(dLon / 2);
        return 2 * r * Math.asin(Math.sqrt(h));
    }

    /** First place of the home area, used as the home point. */
    public static String homePlace(Profile p) {
        if (p.homeTerms == null) return null;
        String first = p.homeTerms.split(",")[0].trim();
        return first.isEmpty() ? null : first;
    }
}
