package com.copilotocr;

import java.util.HashMap;
import java.util.Map;

/** All app text in Spanish (default), English and Portuguese. Pure Java. */
public final class I18n {
    private I18n() {}

    public static final String ES = "es", EN = "en", PT = "pt";
    public static final String[] LANGS = {ES, EN, PT};

    private static final Map<String, String[]> M = new HashMap<>();

    private static void put(String key, String es, String en, String pt) { M.put(key, new String[]{es, en, pt}); }

    /** Translate key; "{0}", "{1}"... are replaced by args. Unknown language falls back to Spanish. */
    public static String t(String lang, String key, Object... args) {
        String[] v = M.get(key);
        if (v == null) return key;
        int i = EN.equals(lang) ? 1 : PT.equals(lang) ? 2 : 0;
        String s = v[i];
        for (int a = 0; a < args.length; a++) s = s.replace("{" + a + "}", String.valueOf(args[a]));
        return s;
    }

    static {
        // ---------- offer card ----------
        put("good", "BUENO", "GOOD", "BOM");
        put("marginal", "REGULAR", "MARGINAL", "REGULAR");
        put("bad", "MALO", "BAD", "RUIM");
        put("detail", "Neto {0} · {1}/km · costos {2}", "Net {0} · {1}/km · costs {2}", "Líquido {0} · {1}/km · custos {2}");
        put("pickup_share", "La recogida es {0}% de la distancia", "Pickup is {0}% of the distance", "A busca é {0}% da distância");
        put("boost", "Incluye {0} de bono", "Includes {0} boost", "Inclui {0} de bônus");
        put("needs", "Necesita {0} para llegar a {1}/h", "Needs {0} to reach {1}/h", "Precisa de {0} para chegar a {1}/h");
        put("pickup_limit", "Recogida de {0} km pasa tu límite de {1} km", "Pickup {0} km is over your {1} km limit", "Busca de {0} km passa seu limite de {1} km");
        put("trip_limit", "Viaje de {0} km pasa tu límite de {1} km", "Trip {0} km is over your {1} km limit", "Viagem de {0} km passa seu limite de {1} km");
        put("home_in_heading", "🏠 Rumbo a casa: termina en tu zona", "🏠 Heading home: ends in your home area", "🏠 Indo pra casa: termina na sua área");
        put("home_out_heading", "🏠 Rumbo a casa: termina FUERA de tu zona", "🏠 Heading home: ends OUTSIDE your home area", "🏠 Indo pra casa: termina FORA da sua área");
        put("home_out", "🏠 Termina fuera de tu zona de casa", "🏠 Ends outside your home area", "🏠 Termina fora da sua área de casa");
        put("side_pickup", "RECOGIDA", "PICKUP", "BUSCA");
        put("side_dropoff", "DESTINO", "DROP-OFF", "DESTINO");
        put("zone_risk", "{0} EN ZONA DE RIESGO: {1}", "{0} IN RISK ZONE: {1}", "{0} EM ZONA DE RISCO: {1}");
        put("zone_caution", "{0} EN ZONA DE PRECAUCIÓN: {1}", "{0} IN CAUTION ZONE: {1}", "{0} EM ZONA DE ATENÇÃO: {1}");
        put("new_rider", "Usuario nuevo (sin viajes)", "New rider (no trip history)", "Passageiro novo (sem viagens)");
        put("few_trips", "Usuario con solo {0} viajes", "Rider has only {0} trips", "Passageiro com só {0} viagens");
        put("low_rating", "Calificación baja {0}", "Low rider rating {0}", "Nota baixa {0}");
        put("cash", "💵 EFECTIVO — EVITAR", "💵 CASH TRIP — AVOID", "💵 DINHEIRO — EVITAR");
        put("cash_note", "💵 Viaje en efectivo", "💵 Cash trip", "💵 Viagem em dinheiro");
        put("fare", "Tarifa", "Fare", "Tarifa");
        put("pickup", "Recogida", "Pickup", "Busca");
        put("trip", "Viaje", "Trip", "Viagem");
        put("rider", "Usuario", "Rider", "Passageiro");
        put("trips", "viajes", "trips", "viagens");
        put("verified", "verificado", "verified", "verificado");

        // ---------- voice ----------
        put("v_good", "Bueno", "Good", "Bom");
        put("v_marginal", "Regular", "Marginal", "Regular");
        put("v_bad", "Malo", "Bad", "Ruim");
        put("v_money", "{0}, {1} por hora", "{0}, {1} per hour", "{0}, {1} por hora");
        put("v_cash", "Viaje en efectivo, evitar", "Cash trip, avoid", "Viagem em dinheiro, evitar");
        put("v_risk", "Zona de riesgo, {0}", "Risk zone, {0}", "Zona de risco, {0}");
        put("v_caution", "Zona de precaución, {0}", "Caution zone, {0}", "Zona de atenção, {0}");
        put("v_few", "Usuario con pocos viajes", "Rider with few trips", "Passageiro com poucas viagens");
        put("v_low", "Calificación baja", "Low rider rating", "Nota baixa");
        put("v_out_home", "Fuera de tu zona", "Outside home area", "Fora da sua área");

        // ---------- home screen ----------
        put("tagline", "Te dice si una oferta vale la pena. Nunca toca nada por ti.",
                "Tells you if an offer is worth it. Never taps anything for you.",
                "Diz se uma oferta vale a pena. Nunca toca em nada por você.");
        put("reader_on", "Lector activo", "Reader on", "Leitor ativo");
        put("reader_off", "Lector apagado · toca para activar", "Reader off · tap to turn on", "Leitor desligado · toque para ativar");
        put("restricted", "¿Interruptor gris? Ajustes → Apps → Copiloto CR → ⋮ → Permitir ajustes restringidos",
                "Switch greyed out? Settings → Apps → Copiloto CR → ⋮ → Allow restricted settings",
                "Botão cinza? Configurações → Apps → Copiloto CR → ⋮ → Permitir configurações restritas");
        put("today", "HOY", "TODAY", "HOJE");
        put("avg_hour", "promedio por hora", "average per hour", "média por hora");
        put("no_offers", "Aún no hay ofertas hoy", "No offers yet today", "Nenhuma oferta hoje ainda");
        put("offers", "ofertas", "offers", "ofertas");
        put("heading_on", "Rumbo a casa", "Heading home", "Indo pra casa");
        put("heading_off", "Rumbo a casa", "Heading home", "Indo pra casa");
        put("tile_vehicle", "Vehículo", "Vehicle", "Veículo");
        put("tile_zones", "Zonas", "Zones", "Zonas");
        put("tile_rules", "Reglas", "Rules", "Regras");
        put("tile_history", "Historial", "History", "Histórico");
        put("test", "Probar con un ejemplo", "Test with a sample", "Testar com um exemplo");
        put("sample_title", "Ejemplo: oferta real en Escazú", "Sample: real Escazú offer", "Exemplo: oferta real em Escazú");
        put("back", "‹  Atrás", "‹  Back", "‹  Voltar");
        put("save", "Guardar", "Save", "Salvar");
        put("saved", "Guardado ✓", "Saved ✓", "Salvo ✓");
        put("ok", "OK", "OK", "OK");
        put("cancel", "Cancelar", "Cancel", "Cancelar");

        // ---------- vehicle ----------
        put("Electric", "Eléctrico", "Electric", "Elétrico");
        put("Gasoline", "Gasolina", "Gasoline", "Gasolina");
        put("Diesel", "Diésel", "Diesel", "Diesel");
        put("Hybrid", "Híbrido", "Hybrid", "Híbrido");
        put("Motorcycle", "Moto", "Motorcycle", "Moto");
        put("km_kwh", "km por kWh", "km per kWh", "km por kWh");
        put("km_l", "km por litro", "km per liter", "km por litro");
        put("price_kwh", "₡ por kWh", "₡ per kWh", "₡ por kWh");
        put("price_l", "₡ por litro", "₡ per liter", "₡ por litro");
        put("maint", "Mantenimiento y llantas, ₡ por km", "Maintenance & tires, ₡ per km", "Manutenção e pneus, ₡ por km");
        put("fixed", "Costos fijos por hora, ₡ (seguro, alquiler…)", "Fixed costs per hour, ₡ (insurance, rental…)", "Custos fixos por hora, ₡ (seguro, aluguel…)");
        put("fee", "Comisión extra % (0 si Uber ya muestra tu ganancia)", "Extra commission % (0 if Uber already shows your earnings)", "Comissão extra % (0 se a Uber já mostra seu ganho)");
        put("target", "Meta neta por hora, ₡ (5000 ≈ US$10)", "Net target per hour, ₡ (5000 ≈ US$10)", "Meta líquida por hora, ₡ (5000 ≈ US$10)");
        put("estimates", "Valores iniciales aproximados: pon tus datos reales.", "Starting values are rough: enter your real numbers.", "Valores iniciais aproximados: coloque seus dados reais.");

        // ---------- rules ----------
        put("avoid_cash", "Evitar efectivo", "Avoid cash", "Evitar dinheiro");
        put("avoid_cash_hint", "Tarjeta roja aunque pague bien", "Red card even if it pays well", "Cartão vermelho mesmo pagando bem");
        put("home_area", "Zona de casa", "Home area", "Área de casa");
        put("home_area_hint", "Como los escribe Uber, separados por coma. Ej: ESCAZU, SANTA ANA",
                "As Uber writes them, comma-separated. E.g. ESCAZU, SANTA ANA",
                "Como a Uber escreve, separados por vírgula. Ex: ESCAZU, SANTA ANA");
        put("home_after", "Rumbo a casa automático desde la hora (0-23, vacío = nunca)",
                "Heading home automatically from hour (0-23, empty = never)",
                "Indo pra casa automático a partir da hora (0-23, vazio = nunca)");
        put("limits", "Distancias", "Distances", "Distâncias");
        put("max_pickup", "Máx. km hasta la recogida (0 = sin límite)", "Max km to pickup (0 = no limit)", "Máx. km até a busca (0 = sem limite)");
        put("max_trip", "Máx. km del viaje (0 = sin límite)", "Max trip km (0 = no limit)", "Máx. km da viagem (0 = sem limite)");
        put("voice", "Voz", "Voice", "Voz");
        put("voice_off", "Apagada", "Off", "Desligada");
        put("voice_warn", "Alertas", "Warnings", "Alertas");
        put("voice_all", "Todo", "All", "Tudo");
        put("rider_rules", "Usuario", "Rider", "Passageiro");
        put("min_trips", "Alertar si tiene menos viajes que", "Warn if fewer trips than", "Alertar se tiver menos viagens que");
        put("min_rating", "Alertar si la calificación es menor a", "Warn if rating below", "Alertar se a nota for menor que");

        // ---------- zones ----------
        put("zones_hint", "Uber muestra BARRIO - DISTRITO - CANTÓN. Agrega los lugares que quieres evitar.",
                "Uber shows NEIGHBOURHOOD - DISTRICT - CANTON. Add the places you want to avoid.",
                "A Uber mostra BAIRRO - DISTRITO - CANTÃO. Adicione os lugares que quer evitar.");
        put("add_zone", "Agregar zona", "Add zone", "Adicionar zona");
        put("no_zones", "Sin zonas todavía", "No zones yet", "Nenhuma zona ainda");
        put("zone_new", "Nueva zona", "New zone", "Nova zona");
        put("zone_edit", "Editar zona", "Edit zone", "Editar zona");
        put("zone_name", "Nombre", "Name", "Nome");
        put("zone_terms", "Lugares como los escribe Uber, separados por coma", "Places as Uber writes them, comma-separated", "Lugares como a Uber escreve, separados por vírgula");
        put("level_danger", "Peligro", "Danger", "Perigo");
        put("level_caution", "Precaución", "Caution", "Atenção");
        put("side_both", "Recogida o destino", "Pickup or drop-off", "Busca ou destino");
        put("side_pickup_only", "Solo recogida", "Pickup only", "Só busca");
        put("side_dropoff_only", "Solo destino", "Drop-off only", "Só destino");
        put("hours_from", "Desde la hora (vacío = todo el día)", "From hour (empty = all day)", "A partir da hora (vazio = o dia todo)");
        put("hours_to", "Hasta la hora (ej. 20 → 5 de noche)", "Until hour (e.g. 20 → 5 at night)", "Até a hora (ex. 20 → 5 à noite)");
        put("note", "Nota (opcional)", "Note (optional)", "Nota (opcional)");
        put("all_day", "todo el día", "all day", "o dia todo");
        put("delete", "Eliminar", "Delete", "Excluir");
        put("need_terms", "Agrega al menos un lugar", "Add at least one place", "Adicione pelo menos um lugar");


        // ---------- minimal UI ----------
        put("good_n", "buenas", "good", "boas");
        put("marginal_n", "regulares", "marginal", "regulares");
        put("bad_n", "malas", "bad", "ruins");
        put("risk_n", "alertas", "alerts", "alertas");
        put("on", "Activo", "On", "Ativo");
        put("off", "Apagado", "Off", "Desligado");
        put("settings", "AJUSTES", "SETTINGS", "AJUSTES");

        // ---------- keep alive ----------
        put("keep_alive", "Mantener activo", "Stay on", "Manter ativo");
        put("keep_alive_hint", "Evita que el teléfono apague el lector al bloquear la pantalla.",
                "Stops the phone from switching the reader off when the screen locks.",
                "Evita que o celular desligue o leitor ao bloquear a tela.");
        put("needs_attention", "Revisar", "Check", "Verificar");
        put("battery", "Batería sin restricciones", "Unrestricted battery", "Bateria sem restrições");
        put("battery_hint", "Toca y elige Permitir", "Tap and choose Allow", "Toque e escolha Permitir");
        put("autostart", "Inicio automático", "Autostart", "Início automático");
        put("autostart_hint", "Actívalo para Copiloto CR (Xiaomi, Oppo, Vivo, Huawei…)",
                "Turn it on for Copiloto CR (Xiaomi, Oppo, Vivo, Huawei…)",
                "Ative para o Copiloto CR (Xiaomi, Oppo, Vivo, Huawei…)");
        put("lock_recents", "Fijar en recientes", "Lock in recents", "Fixar nos recentes");
        put("lock_recents_hint", "Abre apps recientes, mantén presionado Copiloto CR y toca el candado.",
                "Open recent apps, long-press Copiloto CR and tap the lock.",
                "Abra os apps recentes, segure o Copiloto CR e toque no cadeado.");
        put("selfheal", "Auto-reparación", "Self-repair", "Auto-reparo");
        put("selfheal_on", "Activa: el lector se vuelve a encender solo.", "On: the reader turns itself back on.", "Ativo: o leitor volta a ligar sozinho.");
        put("selfheal_hint", "Opcional, una sola vez desde una computadora con ADB:",
                "Optional, one time from a computer with ADB:",
                "Opcional, uma única vez de um computador com ADB:");
        put("copy", "Copiar comando", "Copy command", "Copiar comando");
        put("copied", "Copiado", "Copied", "Copiado");
        put("ready", "Listo", "Done", "Pronto");
        put("top", "TOP", "TOP", "TOP");
        put("chunk", "Viaje grande", "Big trip", "Viagem grande");
        put("chunk_hint", "Arcoíris también si supera tu meta por hora y te deja este % de la meta diaria.",
                "Rainbow too if it beats your hourly goal and keeps this % of your daily goal.",
                "Arco-íris também se passar da meta por hora e render esta % da meta diária.");
        put("advice", "De tus últimas {0} ofertas, {1}% alcanzan esta meta. La mitad paga {2}/h o más.",
                "Of your last {0} offers, {1}% reach this goal. Half pay {2}/h or more.",
                "Das suas últimas {0} ofertas, {1}% atingem esta meta. Metade paga {2}/h ou mais.");
        put("advice_suggest", "Casi ninguna llega: una meta de {0}/h sería alcanzable.",
                "Almost none get there: a goal of {0}/h would be reachable.",
                "Quase nenhuma chega lá: uma meta de {0}/h seria alcançável.");
        put("top_hint_research", "TOP = paga {0}/km o más (alto en Costa Rica). Se ajusta solo tras 100 ofertas.",
                "TOP = pays {0}/km or more (high for Costa Rica). Adjusts itself after 100 offers.",
                "TOP = paga {0}/km ou mais (alto na Costa Rica). Ajusta sozinho após 100 ofertas.");
        put("top_hint_learned", "TOP = el mejor 10% de tus ofertas a esta hora: {0}/km o más.",
                "TOP = the best 10% of your offers at this time of day: {0}/km or more.",
                "TOP = os melhores 10% das suas ofertas neste horário: {0}/km ou mais.");
        put("map_title", "Dónde pagan mejor", "Where it pays best", "Onde paga melhor");
        put("map_sub", "Dónde empiezan tus ofertas y cuánto pagan por km.", "Where your offers start and what they pay per km.", "Onde suas ofertas começam e quanto pagam por km.");
        put("map_empty", "Aún no hay ofertas. Conduce con Copiloto activo y este mapa se llena solo.",
                "No offers yet. Drive with Copiloto on and this map fills itself.",
                "Ainda não há ofertas. Dirija com o Copiloto ativo e este mapa se preenche sozinho.");
        put("p_all", "Todo", "All", "Tudo");
        put("p_morning", "Mañana", "Morning", "Manhã");
        put("p_afternoon", "Tarde", "Afternoon", "Tarde");
        put("p_night", "Noche", "Night", "Noite");
        put("legend_top", "TOP", "TOP", "TOP");
        put("legend_above", "Sobre lo normal", "Above typical", "Acima do normal");
        put("legend_below", "Bajo lo normal", "Below typical", "Abaixo do normal");
        put("legend_few", "Pocas ofertas", "Few offers", "Poucas ofertas");
        put("map_based", "{0} ofertas · últimos 30 días · normal: {1}/km", "{0} offers · last 30 days · typical: {1}/km", "{0} ofertas · últimos 30 dias · normal: {1}/km");
        put("area_line", "{0}/km · {1} ofertas", "{0}/km · {1} offers", "{0}/km · {1} ofertas");
        put("area_top", " · {0} TOP", " · {0} TOP", " · {0} TOP");
        put("best_areas", "Mejores zonas", "Best areas", "Melhores zonas");
        put("map_locating", "Ubicando zonas…", "Placing areas…", "Localizando zonas…");
        put("display", "Pantalla", "Screen", "Tela");
        put("bubble", "Burbuja de estado", "Status bubble", "Bolha de status");
        put("bubble_hint", "Un punto pequeño en el borde mientras Uber está abierto. Verde: leyendo. Gris: Uber desconectado. Ámbar: no puede leer la pantalla.",
                "A small dot at the edge while Uber is open. Green: reading. Grey: Uber offline. Amber: can't read the screen.",
                "Um ponto pequeno na borda enquanto a Uber está aberta. Verde: lendo. Cinza: Uber desconectada. Âmbar: não consegue ler a tela.");
        put("pill", "Copiloto activo", "Copiloto on", "Copiloto ativo");


        // ---------- v6: compact card, daily goal, alerts ----------
        put("excellent", "EXCELENTE", "EXCELLENT", "EXCELENTE");
        put("v_excellent", "Excelente", "Excellent", "Excelente");
        put("you_keep", "te quedan {0}", "you keep {0}", "sobram {0}");
        put("v_keep", "Te quedan {0}", "You keep {0}", "Sobram {0}");
        put("per_hour_line", "≈ {0} por hora · meta {1}", "≈ {0} per hour · goal {1}", "≈ {0} por hora · meta {1}");
        put("boost_short", "+{0} dinámica", "+{0} surge", "+{0} dinâmica");
        put("pickup_far", "recogida lejos", "far pickup", "busca longe");
        put("uber_alert", "Uber marca la {0} como zona de alerta", "Uber flags the {0} as an alert zone", "A Uber marca a {0} como zona de alerta");
        put("v_uber_alert", "Zona de alerta de Uber", "Uber alert zone", "Zona de alerta da Uber");
        put("home_closer", "te acerca {0} km a casa", "{0} km closer to home", "te aproxima {0} km de casa");
        put("home_further", "te aleja {0} km de casa", "{0} km further from home", "te afasta {0} km de casa");
        put("rider_new", "Usuario nuevo · sin viajes", "New rider · no trips", "Passageiro novo · sem viagens");
        put("daily_goal", "Meta del día, ₡", "Daily goal, ₡", "Meta do dia, ₡");
        put("goal_progress", "{0} de {1} hoy", "{0} of {1} today", "{0} de {1} hoje");
        put("goal_left", "faltan {0}", "{0} to go", "faltam {0}");
        put("goal_done", "meta cumplida", "goal reached", "meta cumprida");
        put("goal_notice", "Meta cumplida. Rumbo a casa activado.", "Goal reached. Heading home is on.", "Meta cumprida. Indo pra casa ativado.");
        put("heading_auto", "Se activa solo al cumplir la meta del día", "Turns on by itself when you reach your daily goal", "Ativa sozinho ao cumprir a meta do dia");
        put("per_hour_today", "por hora", "per hour", "por hora");
        put("uber_ready", "Uber Driver listo", "Uber Driver ready", "Uber Driver pronto");
        put("all_ready", "Todo listo", "All set", "Tudo pronto");
        put("tile_vehicle_sub_e", "Eléctrico · {0} km/kWh", "Electric · {0} km/kWh", "Elétrico · {0} km/kWh");
        put("tile_vehicle_sub", "{0} · {1} km/l", "{0} · {1} km/l", "{0} · {1} km/l");
        put("tile_zones_sub", "{0} zonas", "{0} zones", "{0} zonas");
        put("tile_rules_sub_cash", "Sin efectivo", "No cash", "Sem dinheiro");
        put("tile_rules_sub", "Metas y alertas", "Goals and alerts", "Metas e alertas");
        put("tile_history_sub", "Mejores destinos", "Best places", "Melhores destinos");
        put("setup_title", "Deja todo listo\nen 2 minutos", "Get set up\nin 2 minutes", "Deixe tudo pronto\nem 2 minutos");
        put("setup_sub", "Toca cada paso. Copiloto te lleva a la pantalla correcta.", "Tap each step. Copiloto takes you to the right screen.", "Toque cada passo. O Copiloto leva você à tela certa.");
        put("step", "Paso {0} de {1}", "Step {0} of {1}", "Passo {0} de {1}");
        put("step_reader", "Activar el lector", "Turn on the reader", "Ativar o leitor");
        put("step_reader_sub", "Lee las ofertas de Uber", "Reads Uber offers", "Lê as ofertas da Uber");
        put("step_battery_sub", "Evita que se apague al bloquear", "Keeps it on when the screen locks", "Evita que desligue ao bloquear");
        put("step_vehicle", "Tu vehículo", "Your vehicle", "Seu veículo");
        put("step_vehicle_sub", "Para calcular tu ganancia real", "To work out your real earnings", "Para calcular seu ganho real");
        put("step_home", "Zona de casa", "Home area", "Área de casa");
        put("step_home_sub", "Para el modo Rumbo a casa", "For heading-home mode", "Para o modo Indo pra casa");
        put("optional", "opcional", "optional", "opcional");
        put("later", "Hacerlo después", "Do it later", "Fazer depois");
        put("privacy", "Copiloto solo lee la oferta. Nunca acepta, rechaza ni toca nada por ti, y tus datos no salen del teléfono.",
                "Copiloto only reads the offer. It never accepts, declines or taps anything for you, and your data stays on this phone.",
                "O Copiloto só lê a oferta. Nunca aceita, recusa nem toca em nada por você, e seus dados não saem do celular.");
        put("open_step", "Abrir", "Open", "Abrir");
        put("vehicle_q", "¿Con qué manejas?", "What do you drive?", "Com o que você dirige?");
        put("efficiency", "Rendimiento", "Efficiency", "Rendimento");
        put("energy_price", "Precio de la energía", "Energy price", "Preço da energia");
        put("maintenance", "Mantenimiento", "Maintenance", "Manutenção");
        put("goal_hour", "Meta por hora", "Hourly goal", "Meta por hora");
        put("usd_hint", "5.000 ≈ US$10 por hora", "5,000 ≈ US$10 per hour", "5.000 ≈ US$10 por hora");
        put("zones_sub", "Te avisamos cuando una recogida o un destino cae en una de tus zonas. Las alertas de Uber se detectan solas.",
                "We warn you when a pickup or drop-off is in one of your zones. Uber's own alerts are detected automatically.",
                "Avisamos quando uma busca ou destino cai em uma das suas zonas. Os alertas da Uber são detectados sozinhos.");
        put("quick_add", "Agregar rápido", "Quick add", "Adicionar rápido");
        put("quick_add_hint", "Lugares de tus últimas ofertas. Toca uno para marcarlo.", "Places from your recent offers. Tap one to mark it.", "Lugares das suas últimas ofertas. Toque em um para marcar.");
        put("mark_how", "¿Qué tan preciso?", "How precise?", "Quão preciso?");
        put("mark_exact", "Solo este barrio", "This neighbourhood only", "Só este bairro");
        put("mark_district", "Todo el distrito", "Whole district", "Todo o distrito");
        put("mark_canton", "Todo el cantón", "Whole canton", "Todo o cantão");
        put("zone_place", "Lugar exacto, como lo escribe Uber (BARRIO - DISTRITO - CANTÓN)", "Exact place, as Uber writes it (NEIGHBOURHOOD - DISTRICT - CANTON)", "Lugar exato, como a Uber escreve (BAIRRO - DISTRITO - CANTÃO)");
        put("learning", "Modo aprendizaje", "Learning mode", "Modo aprendizado");
        put("learning_hint", "Guarda cómo Uber arma cada oferta para afinar la detección de alertas. Exporta el registro y envíalo.",
                "Saves how Uber builds each offer to tune alert detection. Export the log and send it.",
                "Salva como a Uber monta cada oferta para ajustar a detecção de alertas. Exporte o registro e envie.");
        put("export_log", "Exportar registro", "Export log", "Exportar registro");
        put("home_place", "Tu zona de casa: lugares como los escribe Uber, separados por coma", "Your home area: places as Uber writes them, comma-separated", "Sua área de casa: lugares como a Uber escreve, separados por vírgula");
        put("home_example", "Ej: ALAJUELA - ALAJUELA, SAN RAFAEL - ALAJUELA", "E.g. ALAJUELA - ALAJUELA, SAN RAFAEL - ALAJUELA", "Ex: ALAJUELA - ALAJUELA, SAN RAFAEL - ALAJUELA");
        put("goals", "Metas", "Goals", "Metas");
        put("safety", "Seguridad", "Safety", "Segurança");

        // ---------- history ----------
        put("best_places", "Mejores destinos", "Best drop-off places", "Melhores destinos");
        put("best_empty", "Se necesitan 3 ofertas o más al mismo lugar", "Needs 3+ offers to the same place", "Precisa de 3+ ofertas para o mesmo lugar");
        put("recent", "Últimas ofertas", "Recent offers", "Últimas ofertas");
        put("no_history", "Sin ofertas registradas", "No offers recorded yet", "Nenhuma oferta registrada");
        put("export", "Exportar", "Export", "Exportar");
        put("clear", "Borrar", "Clear", "Apagar");
        put("clear_confirm", "¿Borrar todas las ofertas?", "Delete all recorded offers?", "Apagar todas as ofertas?");
    }
}
