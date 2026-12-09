package com.copilotocr;

import java.util.ArrayList;
import java.util.List;

/**
 * Suggested risk zones for the GAM, loaded once and editable like any other zone. Precise on purpose:
 * whole districts only where OIJ figures single out the district; elsewhere named neighbourhoods,
 * anchored on their canton ("*" = whichever district Uber prints). Sources in each note (OIJ via
 * La Nación, Teletica, CRHoy, Observador, Diario Extra, 2025–2026). Pure Java.
 */
public final class Presets {
    private Presets() {}

    private static Zone z(String label, String terms, String level, int start, int end, String note) {
        Zone z = new Zone();
        z.label = label;
        z.terms = terms;
        z.level = level;
        z.startHour = start;
        z.endHour = end;
        z.note = note;
        z.suggested = true;
        return z;
    }

    private static final String C = Zone.CAUTION, D = Zone.DANGER;

    public static List<Zone> gam() {
        List<Zone> l = new ArrayList<>();
        // San José: the districts OIJ names year after year
        l.add(z("Hatillo", "HATILLO - SAN JOSE", C, -1, -1,
                "OIJ: de los distritos con más homicidios en 2025 y 2026; asaltos a choferes de plataforma."));
        l.add(z("Hatillo (noche)", "HATILLO - SAN JOSE", D, 20, 5, "De noche sube a peligro."));
        l.add(z("Pavas", "PAVAS - SAN JOSE", C, -1, -1,
                "OIJ: de los distritos con más homicidios; el distrito con más incidentes contra choferes de plataforma."));
        l.add(z("Pavas (noche)", "PAVAS - SAN JOSE", D, 20, 5, "De noche sube a peligro."));
        l.add(z("San Felipe de Alajuelita", "SAN FELIPE - ALAJUELITA", C, -1, -1,
                "OIJ 2026: segundo distrito del país con más homicidios."));
        l.add(z("San Felipe (noche)", "SAN FELIPE - ALAJUELITA", D, 20, 5, "De noche sube a peligro."));
        l.add(z("Concepción de Alajuelita", "CONCEPCION - ALAJUELITA", C, -1, -1,
                "Pandillas y asaltos callejeros señalados por Seguridad Pública."));
        l.add(z("León XIII", "LEON XIII - TIBAS", C, -1, -1,
                "Asaltos frecuentes según Seguridad Pública; taxistas evitan entrar."));
        l.add(z("La Carpio", "LA CARPIO - URUCA - SAN JOSE, LA CARPIO - SAN JOSE", C, -1, -1,
                "Asaltos callejeros y operativos del OIJ."));
        l.add(z("Sagrada Familia", "SAGRADA FAMILIA - * - SAN JOSE, SAGRADA FAMILIA - SAN JOSE", C, -1, -1,
                "Barrios del sur: disputas entre bandas (OIJ)."));
        l.add(z("Los Guido", "LOS GUIDO - * - DESAMPARADOS, LOS GUIDO - DESAMPARADOS", C, -1, -1,
                "Pandillas y asaltos señalados por Seguridad Pública."));
        l.add(z("Los Cuadros (Purral)", "LOS CUADROS - * - GOICOECHEA, LOS CUADROS - GOICOECHEA", C, -1, -1,
                "Hasta cinco asaltos por día según Seguridad Pública."));
        l.add(z("Purral (noche)", "PURRAL - GOICOECHEA", C, 20, 5, "Choferes lo citan como destino de riesgo de noche."));
        l.add(z("Tirrases", "TIRRASES - CURRIDABAT", C, -1, -1, "Operativos del OIJ por disputas entre bandas."));
        // Alajuela: the neighbourhoods OIJ and the municipality name, not the whole centre
        l.add(z("Santa Rita (Infiernillo)", "SANTA RITA - * - ALAJUELA, SANTA RITA - ALAJUELA, INFIERNILLO - * - ALAJUELA, INFIERNILLO - ALAJUELA", C, -1, -1,
                "De los sectores más conflictivos de Alajuela (OIJ, 2025)."));
        l.add(z("El Erizo", "EL ERIZO - * - ALAJUELA, EL ERIZO - ALAJUELA", C, -1, -1, "Asentamiento conflictivo de Alajuela (OIJ, 2025)."));
        l.add(z("Los Huevitos", "LOS HUEVITOS - * - ALAJUELA, LOS HUEVITOS - ALAJUELA", C, -1, -1, "Asentamiento conflictivo de Alajuela (OIJ, 2025)."));
        l.add(z("Las Gradas", "LAS GRADAS - * - ALAJUELA, LAS GRADAS - ALAJUELA", C, -1, -1, "Asentamiento conflictivo de Alajuela (OIJ, 2025)."));
        l.add(z("Copán", "COPAN - * - ALAJUELA, COPAN - ALAJUELA", C, -1, -1, "Balaceras frecuentes (OIJ, 2025)."));
        // Heredia and Cartago
        l.add(z("Guararí", "GUARARI - * - HEREDIA, GUARARI - HEREDIA", C, -1, -1,
                "En San Francisco de Heredia, entre los 20 distritos más violentos de 2025."));
        l.add(z("Los Diques", "LOS DIQUES - * - CARTAGO, LOS DIQUES - CARTAGO", C, -1, -1,
                "«Uno de los puntos más calientes» de Cartago, según su alcalde."));
        return l;
    }
}
