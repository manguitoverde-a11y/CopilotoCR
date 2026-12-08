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
}
