package com.copilotocr;

import java.util.Arrays;
import java.util.List;

/** A real Costa Rica offer card (Dec 2026) used by the in-app test button and unit tests. */
public final class Samples {
    private Samples() {}

    public static List<String> escazu() {
        return Arrays.asList(
                "₡12.500",                      // decoy: daily earnings pill, must be ignored
                "UberX",
                "1.837,53 CRC",
                "18 min • 5.0 km",
                "4,86 (271)",
                "Verificado",
                "+400,00 CRC incluido",
                "A 12 min (3.4 km) de distancia",
                "TREJOS - SAN RAFAEL - ESCAZU",
                "Viaje: 6 min (1.6 km)",
                "ESCAZU -ESCAZU",
                "Me interesa");
    }

    /** Real Alajuela offer (Dec 2026): whole-number fare, street address pickup, "Exclusiva" tag. */
    public static List<String> alajuela() {
        return Arrays.asList(
                "UberX", "Exclusiva",
                "3.294 CRC",
                "30 min • 13.7 km",
                "4,88 (1248)",
                "+550,00 CRC incluido",
                "A 9 min (3.0 km) de distancia",
                "Av. 2 Alfaro Ruíz, ALAJUELA - ALAJUELA",
                "Viaje: 21 min (10.7 km)",
                "GUACIMA - ALAJUELA",
                "Aceptar");
    }

    /** Same offer as the reader may see it if Uber splits numbers and units into separate pieces. */
    public static List<String> alajuelaSplit() {
        return Arrays.asList(
                "UberX", "Exclusiva",
                "3.294", "CRC",
                "30 min", "•", "13.7 km",
                "4,88", "(1248)",
                "+550,00 CRC incluido",
                "A 9 min (3.0 km) de distancia",
                "Av. 2 Alfaro Ruíz, ALAJUELA - ALAJUELA",
                "Viaje: 21 min (10.7 km)",
                "GUACIMA - ALAJUELA",
                "Aceptar");
    }
}
