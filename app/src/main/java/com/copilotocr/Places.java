package com.copilotocr;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Turns what the driver types into what Uber prints. Uber's addresses end "… - DISTRICT - CANTON", so a zone
 * or home entry must be written that way to match. Sources, best first: places Uber has actually shown this
 * phone, then the official cantons and districts of the GAM. Neighbourhoods (barrios) are not official
 * divisions, so they become "BARRIO - * - CANTON" once their canton is known. Pure Java.
 */
public final class Places {
    private Places() {}

    /** Canton → its districts (official names; Uber drops the accents). GAM: San José, Alajuela, Heredia, Cartago. */
    private static final String DATA =
            "SAN JOSE:CARMEN|MERCED|HOSPITAL|CATEDRAL|ZAPOTE|SAN FRANCISCO DE DOS RIOS|URUCA|MATA REDONDA|PAVAS|HATILLO|SAN SEBASTIAN;"
            + "ESCAZU:ESCAZU|SAN ANTONIO|SAN RAFAEL;"
            + "DESAMPARADOS:DESAMPARADOS|SAN MIGUEL|SAN JUAN DE DIOS|SAN RAFAEL ARRIBA|SAN ANTONIO|FRAILES|PATARRA|SAN CRISTOBAL|ROSARIO|DAMAS|SAN RAFAEL ABAJO|GRAVILIAS|LOS GUIDO;"
            + "ASERRI:ASERRI|TARBACA|VUELTA DE JORCO|SAN GABRIEL|LEGUA|MONTERREY|SALITRILLOS;"
            + "MORA:COLON|GUAYABO|TABARCIA|PIEDRAS NEGRAS|PICAGRES|JARIS|QUITIRRISI;"
            + "GOICOECHEA:GUADALUPE|SAN FRANCISCO|CALLE BLANCOS|MATA DE PLATANO|IPIS|RANCHO REDONDO|PURRAL;"
            + "SANTA ANA:SANTA ANA|SALITRAL|POZOS|URUCA|PIEDADES|BRASIL;"
            + "ALAJUELITA:ALAJUELITA|SAN JOSECITO|SAN ANTONIO|CONCEPCION|SAN FELIPE;"
            + "VAZQUEZ DE CORONADO:SAN ISIDRO|SAN RAFAEL|DULCE NOMBRE DE JESUS|PATALILLO|CASCAJAL;"
            + "TIBAS:SAN JUAN|CINCO ESQUINAS|ANSELMO LLORENTE|LEON XIII|COLIMA;"
            + "MORAVIA:SAN VICENTE|SAN JERONIMO|LA TRINIDAD;"
            + "MONTES DE OCA:SAN PEDRO|SABANILLA|MERCEDES|SAN RAFAEL;"
            + "CURRIDABAT:CURRIDABAT|GRANADILLA|SANCHEZ|TIRRASES;"
            + "ALAJUELA:ALAJUELA|SAN JOSE|CARRIZAL|SAN ANTONIO|GUACIMA|SAN ISIDRO|SABANILLA|SAN RAFAEL|RIO SEGUNDO|DESAMPARADOS|TURRUCARES|TAMBOR|GARITA|SARAPIQUI;"
            + "HEREDIA:HEREDIA|MERCEDES|SAN FRANCISCO|ULLOA|VARABLANCA;"
            + "BARVA:BARVA|SAN PEDRO|SAN PABLO|SAN ROQUE|SANTA LUCIA|SAN JOSE DE LA MONTANA;"
            + "SANTO DOMINGO:SANTO DOMINGO|SAN VICENTE|SAN MIGUEL|PARACITO|SANTO TOMAS|SANTA ROSA|TURES|PARA;"
            + "SANTA BARBARA:SANTA BARBARA|SAN PEDRO|SAN JUAN|JESUS|SANTO DOMINGO|PURABA;"
            + "SAN RAFAEL:SAN RAFAEL|SAN JOSECITO|SANTIAGO|ANGELES|CONCEPCION;"
            + "SAN ISIDRO:SAN ISIDRO|SAN JOSE|CONCEPCION|SAN FRANCISCO;"
            + "BELEN:SAN ANTONIO|LA RIBERA|LA ASUNCION;"
            + "FLORES:SAN JOAQUIN|BARRANTES|LLORENTE;"
            + "SAN PABLO:SAN PABLO|RINCON DE SABANILLA;"
            + "CARTAGO:ORIENTAL|OCCIDENTAL|CARMEN|SAN NICOLAS|AGUACALIENTE|GUADALUPE|CORRALILLO|TIERRA BLANCA|DULCE NOMBRE|LLANO GRANDE|QUEBRADILLA;"
            + "LA UNION:TRES RIOS|SAN DIEGO|SAN JUAN|SAN RAFAEL|CONCEPCION|DULCE NOMBRE|SAN RAMON|RIO AZUL;"
            + "PARAISO:PARAISO|SANTIAGO|OROSI|CACHI|LLANOS DE SANTA LUCIA;"
            + "OREAMUNO:SAN RAFAEL|COT|POTRERO CERRADO|CIPRESES|SANTA ROSA;"
            + "EL GUARCO:EL TEJAR|SAN ISIDRO|TOBOSI|PATIO DE AGUA";

    private static final Map<String, String[]> CANTONS = new LinkedHashMap<>();
    static {
        for (String c : DATA.split(";")) {
            String[] kv = c.split(":");
            CANTONS.put(kv[0], kv[1].split("\\|"));
        }
    }

    public static final class Suggestion {
        public final String entry, label;
        Suggestion(String entry, String label) { this.entry = entry; this.label = label; }
        @Override public String toString() { return entry + " (" + label + ")"; }
    }

    private static String title(String s) {
        StringBuilder b = new StringBuilder();
        for (String w : s.toLowerCase(Locale.ROOT).split(" ")) {
            if (w.isEmpty()) continue;
            if (b.length() > 0) b.append(' ');
            b.append(w.matches("[ivx]+") ? w.toUpperCase(Locale.ROOT) : Character.toUpperCase(w.charAt(0)) + w.substring(1));
        }
        return b.toString();
    }

    private static boolean hit(String name, String q) {
        return name.startsWith(q) || name.contains(" " + q);
    }

    /**
     * @param typed      what the driver is typing (one entry)
     * @param uberPlaces addresses Uber has shown on this phone, newest first
     */
    public static List<Suggestion> suggest(String typed, List<String> uberPlaces, int limit) {
        List<Suggestion> out = new ArrayList<>();
        String q = Text.norm(typed == null ? "" : typed).trim();
        if (q.length() < 2) return out;
        java.util.Set<String> seen = new java.util.HashSet<>();
        // 1. Exactly as Uber wrote it on this phone
        if (uberPlaces != null) for (String loc : uberPlaces) {
            List<String> seg = Zone.segments(loc);
            List<String> kept = new ArrayList<>();
            for (String s : seg) if (!s.matches(".*\\d.*") && !s.matches("^(CALLE|C\\.|AV\\.?|AVENIDA|CARR\\.?|CARRETERA|RUTA|AUTOPISTA)( .*)?$")) kept.add(s);
            if (kept.size() < 2) continue;
            for (int i = 0; i < kept.size() - 1; i++) {
                if (!hit(kept.get(i), q)) continue;
                String entry = String.join(" - ", kept.subList(i, kept.size()));
                if (seen.add(entry)) out.add(new Suggestion(entry, "visto en Uber"));
            }
        }
        // 2. Official cantons and districts
        for (Map.Entry<String, String[]> c : CANTONS.entrySet()) {
            if (hit(c.getKey(), q) && seen.add(c.getKey())) out.add(new Suggestion(c.getKey(), "cantón completo"));
            for (String d : c.getValue()) {
                String entry = d + " - " + c.getKey();
                if (hit(d, q) && seen.add(entry)) out.add(new Suggestion(entry, "distrito de " + title(c.getKey())));
            }
        }
        return out.size() > limit ? new ArrayList<>(out.subList(0, limit)) : out;
    }

    /**
     * Rewrites a comma list into forms that match Uber's addresses: a canton stays; a district gets its
     * canton (only when the name is unique); a neighbourhood Uber has printed becomes "BARRIO - * - CANTON".
     * Anything it can't place is kept as typed.
     */
    public static String normalize(String csv, List<String> uberPlaces) {
        if (csv == null) return "";
        List<String> out = new ArrayList<>();
        for (String raw : csv.split(",")) {
            String t = raw.trim();
            if (t.isEmpty()) continue;
            String n = Text.norm(t).replaceAll("\\s*-\\s*", " - ").trim();
            if (n.contains(" - ") || CANTONS.containsKey(n)) { out.add(n); continue; }
            String fixed = null;
            // A district name that exists in only one canton
            String only = null;
            int count = 0;
            for (Map.Entry<String, String[]> c : CANTONS.entrySet())
                for (String d : c.getValue()) if (d.equals(n)) { count++; only = d + " - " + c.getKey(); }
            if (count == 1) fixed = only;
            // A neighbourhood Uber has printed: anchor it on that canton
            if (fixed == null && uberPlaces != null) for (String loc : uberPlaces) {
                List<String> seg = Zone.segments(loc);
                int i = seg.indexOf(n);
                if (i >= 0 && i < seg.size() - 1) {
                    String canton = seg.get(seg.size() - 1);
                    fixed = i == seg.size() - 2 ? n + " - " + canton : n + " - * - " + canton;
                    break;
                }
            }
            out.add(fixed != null ? fixed : n);
        }
        return String.join(", ", out);
    }
}
