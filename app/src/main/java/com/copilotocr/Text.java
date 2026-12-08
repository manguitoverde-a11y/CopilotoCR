package com.copilotocr;

import java.text.Normalizer;
import java.util.Locale;

/** Small text/number helpers. Pure Java (no Android imports) so it can be unit tested. */
public final class Text {
    private Text() {}

    /** Uppercase, strip accents, collapse spaces: "Escazú  centro" -> "ESCAZU CENTRO". */
    public static String norm(String s) {
        if (s == null) return "";
        String n = Normalizer.normalize(s, Normalizer.Form.NFD).replaceAll("\\p{M}", "");
        return n.toUpperCase(Locale.ROOT).replaceAll("\\s+", " ").trim();
    }

    /**
     * Parses money in either format: "1.837,53" (Costa Rica) or "1,837.53" (US) or "1837".
     * A separator followed by exactly 1-2 digits at the end is the decimal separator.
     */
    public static double money(String s) {
        if (s == null) return 0;
        s = s.replaceAll("[^0-9.,]", "");
        if (s.isEmpty()) return 0;
        int last = Math.max(s.lastIndexOf('.'), s.lastIndexOf(','));
        if (last >= 0 && s.length() - last - 1 <= 2) {
            String whole = s.substring(0, last).replaceAll("[.,]", "");
            String dec = s.substring(last + 1);
            return parse(whole + "." + dec);
        }
        return parse(s.replaceAll("[.,]", ""));
    }

    /** Parses a distance like "5.0" or "5,0". */
    public static double num(String s) {
        if (s == null) return 0;
        return parse(s.replace(',', '.').replaceAll("[^0-9.]", ""));
    }

    private static double parse(String s) {
        try { return s.isEmpty() ? 0 : Double.parseDouble(s); } catch (NumberFormatException e) { return 0; }
    }

    /** 1677.4 -> "₡1.677" */
    public static String crc(double v) {
        return "₡" + String.format(Locale.GERMANY, "%,.0f", v);
    }

    public static String km(double v) {
        return String.format(Locale.US, "%.1f km", v);
    }
}
