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

    public static boolean has(String key) { return M.containsKey(key); }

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
        put("marginal", "PIÉNSALO", "THINK IT OVER", "PENSE BEM");
        put("bad", "NO CONVIENE", "NOT WORTH IT", "NÃO COMPENSA");
        put("detail", "Neto {0} · {1}/km · costos {2}", "Net {0} · {1}/km · costs {2}", "Líquido {0} · {1}/km · custos {2}");
        put("pickup_share", "La recogida es {0}% de la distancia", "Pickup is {0}% of the distance", "A busca é {0}% da distância");
        put("boost", "Incluye {0} de bono", "Includes {0} boost", "Inclui {0} de bônus");
        put("needs", "Necesita {0} para llegar a {1}/h", "Needs {0} to reach {1}/h", "Precisa de {0} para chegar a {1}/h");
        put("pickup_limit", "Recogida de {0} km pasa tu límite de {1} km", "Pickup {0} km is over your {1} km limit", "Busca de {0} km passa seu limite de {1} km");
        put("time_limit", "{0} min en total pasa tu límite de {1} min", "{0} min in total is over your {1} min limit", "{0} min no total passa seu limite de {1} min");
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
        put("marginal_n", "piénsalo", "think it over", "pense bem");
        put("bad_n", "malas", "bad", "ruins");
        put("risk_n", "riesgo", "risky", "risco");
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

        // ---------- v2 UI: modules, questions, help sheets ----------
        put("what_is_this", "¿Qué es esto?", "What is this?", "O que é isto?");
        put("got_it", "Entendido", "Got it", "Entendi");
        put("example", "Ejemplo", "Example", "Exemplo");
        put("in_practice", "En la práctica", "In practice", "Na prática");
        put("status_on_sub", "Todo listo. Abre Uber y conéctate.", "All set. Open Uber and go online.", "Tudo pronto. Abra a Uber e fique online.");
        put("status_off_sub", "Toca aquí para activarlo.", "Tap here to turn it on.", "Toque aqui para ativar.");
        put("of_goal", "de {0}", "of {0}", "de {0}");
        put("real_hour", "Real {0}/h", "Real {0}/h", "Real {0}/h");
        put("real_hour_none", "Real: —", "Real: —", "Real: —");
        put("best_trip", "Mejor viaje: {0} · {1}", "Best trip: {0} · {1}", "Melhor viagem: {0} · {1}");
        put("best_trip_week", "Mejor viaje de la semana: {0} · {1}", "Best trip this week: {0} · {1}", "Melhor viagem da semana: {0} · {1}");
        put("week", "Tu semana", "Your week", "Sua semana");
        put("week_best_day", "Mejor día: {0}, {1}/h", "Best day: {0}, {1}/h", "Melhor dia: {0}, {1}/h");
        put("week_avg", "Promedio real de la semana: {0}/h", "Real average this week: {0}/h", "Média real da semana: {0}/h");
        put("week_empty", "Conduce con Copiloto activo y aquí verás tus días buenos y malos.", "Drive with Copiloto on and your good and bad days show up here.", "Dirija com o Copiloto ativo e aqui aparecem seus dias bons e ruins.");
        put("good_day", "Bueno", "Good", "Bom");
        put("ok_day", "Cerca", "Close", "Perto");
        put("bad_day", "Flojo", "Slow", "Fraco");
        put("map_best_now", "Mejor ahora: {0} · {1}/km", "Best now: {0} · {1}/km", "Melhor agora: {0} · {1}/km");
        put("map_open", "Ver mapa completo", "Open full map", "Ver mapa completo");
        put("your_settings", "Tus ajustes", "Your settings", "Seus ajustes");
        put("q_vehicle", "¿Qué manejas?", "What do you drive?", "O que você dirige?");
        put("q_earn", "¿Cuánto quieres ganar?", "How much do you want to earn?", "Quanto quer ganhar?");
        put("q_avoid", "¿Qué evitar?", "What to avoid?", "O que evitar?");
        put("q_home", "¿Dónde vives?", "Where do you live?", "Onde você mora?");
        put("q_earn_sub", "Con esto Copiloto decide si una oferta es buena para ti. Siempre en lo que te queda, ya sin costos.",
                "Copiloto uses this to decide if an offer is good for you. Always what you keep, after costs.",
                "O Copiloto usa isto para decidir se uma oferta é boa para você. Sempre o que sobra, já sem custos.");
        put("q_avoid_sub", "Lo que nunca quieres, o quieres ver con cuidado.", "What you never want, or want to check carefully.", "O que você nunca quer, ou quer ver com cuidado.");
        put("q_home_sub", "Para terminar cerca de casa y no alejarte de más.", "So you finish near home and don't stray too far.", "Para terminar perto de casa e não se afastar demais.");
        put("q_vehicle_sub", "Para calcular cuánto te cuesta cada km.", "To work out what each km costs you.", "Para calcular quanto custa cada km.");
        put("earn_practice", "Un viaje de 30 min debe dejarte {0} o más para salir en verde.", "A 30-min trip must leave you {0} or more to show green.", "Uma viagem de 30 min deve deixar {0} ou mais para sair verde.");
        put("day_goal_line", "Se mide con el contador de ganancias de Uber. Al cumplirla, Rumbo a casa se enciende solo.",
                "Measured with Uber's earnings counter. When you reach it, Heading home turns on by itself.",
                "Medida com o contador de ganhos da Uber. Ao atingir, Rumo a casa liga sozinho.");
        put("big_line", "Con tu meta de {0}: un viaje que te deja {1} o más y supera tu meta por hora sale en arcoíris.",
                "With your {0} goal: a trip that leaves you {1} or more and beats your hourly goal shows rainbow.",
                "Com sua meta de {0}: uma viagem que deixa {1} ou mais e passa da meta por hora sai em arco-íris.");
        put("your_offers_say", "LO QUE DICEN TUS OFERTAS", "WHAT YOUR OFFERS SAY", "O QUE SUAS OFERTAS DIZEM");
        put("advice_wait", "Después de 50 ofertas, aquí verás si tu meta es realista.", "After 50 offers you'll see here whether your goal is realistic.", "Depois de 50 ofertas você verá aqui se sua meta é realista.");
        put("card_guide", "Cómo leer la tarjeta", "How to read the card", "Como ler o cartão");
        put("card_guide_sub", "Aparece encima de la oferta de Uber. Una a la vez. Copiloto nunca acepta ni rechaza por ti.",
                "It appears above Uber's offer. One at a time. Copiloto never accepts or declines for you.",
                "Aparece acima da oferta da Uber. Uma por vez. O Copiloto nunca aceita nem recusa por você.");
        put("guide_amount", "Lo que te queda, ya sin energía ni mantenimiento.", "What you keep, after energy and maintenance.", "O que sobra, já sem energia nem manutenção.");
        put("guide_bar", "La raya blanca es tu meta por hora. Pasar la raya = ganas más que tu meta.", "The white mark is your hourly goal. Past the mark = you earn more than your goal.", "A risca branca é sua meta por hora. Passar a risca = ganha mais que a meta.");
        put("guide_top", "Buen pago por km para Costa Rica, sin importar tus ajustes.", "Good pay per km for Costa Rica, whatever your settings.", "Bom pagamento por km na Costa Rica, independente dos seus ajustes.");
        put("guide_time", "Recogida + viaje, todo incluido.", "Pickup + trip, all included.", "Busca + viagem, tudo incluído.");
        put("colors", "Los colores", "The colours", "As cores");
        put("c_rainbow", "Arcoíris · excelente para tus metas", "Rainbow · excellent for your goals", "Arco-íris · excelente para suas metas");
        put("c_green", "Verde · buena, cumple tu meta", "Green · good, meets your goal", "Verde · boa, cumpre sua meta");
        put("c_amber", "Ámbar · regular, piénsalo", "Amber · so-so, think about it", "Âmbar · regular, pense bem");
        put("c_rose", "Rojo claro · paga poco", "Light red · pays little", "Vermelho claro · paga pouco");
        put("c_red", "Tarjeta roja · efectivo o zona de peligro", "Red card · cash or danger zone", "Cartão vermelho · dinheiro ou zona de perigo");
        put("c_bubble", "Burbuja: verde leyendo, gris Uber desconectado, ámbar no puede leer.", "Bubble: green reading, grey Uber offline, amber can't read.", "Bolha: verde lendo, cinza Uber offline, âmbar não consegue ler.");
        put("more", "Pantalla y voz", "Screen and voice", "Tela e voz");
        put("more_sub", "Burbuja, voz y prueba", "Bubble, voice and test", "Bolha, voz e teste");
        put("edit_home", "Editar inicio", "Edit home", "Editar início");
        put("edit_home_q", "¿Qué mostrar en inicio?", "What to show on home?", "O que mostrar no início?");
        put("zones_row", "Zonas de riesgo", "Risk zones", "Zonas de risco");
        put("home_area_label", "Tu zona (como la escribe Uber)", "Your area (as Uber writes it)", "Sua zona (como a Uber escreve)");
        put("auto_hour", "Rumbo a casa desde la hora", "Heading home from", "Rumo a casa a partir de");
        put("max_pickup_s", "Máx. hasta la recogida", "Max to pickup", "Máx. até a busca");
        put("max_trip_s", "Máx. de viaje", "Max trip", "Máx. de viagem");
        put("no_limit", "0 = sin límite", "0 = no limit", "0 = sem limite");
        put("fixed_s", "Costos fijos", "Fixed costs", "Custos fixos");
        put("fee_s", "Comisión extra", "Extra commission", "Comissão extra");

        // Help sheets: h_<key>_t title, h_<key> text, h_<key>_ex example (optional)
        put("h_status_t", "Estado", "Status", "Status");
        put("h_status", "Verde: Copiloto está leyendo las ofertas de Uber. Rojo: el lector está apagado y no verás tarjetas.",
                "Green: Copiloto is reading Uber's offers. Red: the reader is off and you won't see cards.",
                "Verde: o Copiloto está lendo as ofertas da Uber. Vermelho: o leitor está desligado e você não verá cartões.");
        put("h_today_t", "Hoy", "Today", "Hoje");
        put("h_today", "Lo que llevas ganado hoy, según el contador de Uber, contra tu meta del día. Abajo, cuántas ofertas fueron buenas, regulares o malas.",
                "What you've earned today, from Uber's counter, against your daily goal. Below, how many offers were good, so-so or bad.",
                "Quanto você ganhou hoje, pelo contador da Uber, contra sua meta do dia. Abaixo, quantas ofertas foram boas, regulares ou ruins.");
        put("h_real_t", "Promedio real por hora", "Real hourly average", "Média real por hora");
        put("h_real", "Lo que te quedó (ganancias de Uber menos costos de los viajes) dividido entre las horas conectado, contando las esperas. Es tu ganancia de verdad, no la de una oferta.",
                "What you kept (Uber earnings minus trip costs) divided by hours online, waiting included. Your true earnings, not one offer's.",
                "O que sobrou (ganhos da Uber menos custos das viagens) dividido pelas horas online, contando as esperas. Seu ganho de verdade, não o de uma oferta.");
        put("h_real_ex", "Ganaste ₡30.000, los viajes costaron ₡6.000 y estuviste 5 h conectado: ₡24.000 ÷ 5 = ₡4.800/h.",
                "You earned ₡30,000, trips cost ₡6,000 and you were online 5 h: ₡24,000 ÷ 5 = ₡4,800/h.",
                "Você ganhou ₡30.000, as viagens custaram ₡6.000 e ficou 5 h online: ₡24.000 ÷ 5 = ₡4.800/h.");
        put("h_week_t", "Tu semana", "Your week", "Sua semana");
        put("h_week", "Cada barra es un día, según tu promedio real por hora. Verde: superaste tu meta. Ámbar: estuviste cerca (75% o más). Rojo: día flojo. Gris: sin datos.",
                "Each bar is a day, by your real hourly average. Green: you beat your goal. Amber: close (75% or more). Red: slow day. Grey: no data.",
                "Cada barra é um dia, pela sua média real por hora. Verde: passou da meta. Âmbar: perto (75% ou mais). Vermelho: dia fraco. Cinza: sem dados.");
        put("h_best_t", "Mejor viaje", "Best trip", "Melhor viagem");
        put("h_best", "El viaje aceptado que más te dejó, ya sin costos.", "The accepted trip that left you the most, after costs.", "A viagem aceita que mais rendeu, já sem custos.");
        put("h_heading_t", "Rumbo a casa", "Heading home", "Rumo a casa");
        put("h_heading", "Encendido, solo salen en verde los viajes que terminan en tu zona. La tarjeta dice si te acerca o te aleja de casa.",
                "When on, only trips ending in your area show green. The card says whether it brings you closer or further from home.",
                "Ligado, só saem em verde as viagens que terminam na sua zona. O cartão diz se aproxima ou afasta de casa.");
        put("h_map_t", "Dónde pagan mejor", "Where it pays best", "Onde paga melhor");
        put("h_map", "Dónde empiezan tus ofertas y cuánto pagan por km, según tus últimos 30 días.", "Where your offers start and what they pay per km, from your last 30 days.", "Onde suas ofertas começam e quanto pagam por km, nos seus últimos 30 dias.");
        put("h_hour_t", "Meta por hora", "Hourly goal", "Meta por hora");
        put("h_hour", "Lo mínimo que quieres ganar por hora, ya sin costos. Una oferta que la alcanza sale en verde.",
                "The least you want to earn per hour, after costs. An offer that reaches it shows green.",
                "O mínimo que quer ganhar por hora, já sem custos. Uma oferta que atinge sai em verde.");
        put("h_hour_ex", "Con ₡5.000/h, un viaje de 30 min debe dejarte ₡2.500 o más. ₡5.000 ≈ US$10, el salario mínimo de EE. UU.",
                "With ₡5,000/h, a 30-min trip must leave you ₡2,500 or more. ₡5,000 ≈ US$10, the US minimum wage.",
                "Com ₡5.000/h, uma viagem de 30 min deve deixar ₡2.500 ou mais. ₡5.000 ≈ US$10, o salário mínimo dos EUA.");
        put("h_day_t", "Meta del día", "Daily goal", "Meta do dia");
        put("h_day", "Cuánto quieres ganar en el día. Al cumplirla, Copiloto enciende Rumbo a casa solo.", "How much you want to earn in the day. When reached, Copiloto turns on Heading home by itself.", "Quanto quer ganhar no dia. Ao atingir, o Copiloto liga Rumo a casa sozinho.");
        put("h_big_t", "Viaje grande", "Big trip", "Viagem grande");
        put("h_big", "Un viaje largo que paga bien vale más que uno corto, porque no esperas la siguiente oferta.", "A long trip that pays well beats a short one, because you don't wait for the next offer.", "Uma viagem longa que paga bem vale mais que uma curta, porque você não espera a próxima oferta.");
        put("h_big_ex", "Meta del día ₡30.000 con 10%: un viaje que te deja ₡3.000 o más y supera tu meta por hora sale en arcoíris.",
                "Daily goal ₡30,000 with 10%: a trip that leaves you ₡3,000 or more and beats your hourly goal shows rainbow.",
                "Meta do dia ₡30.000 com 10%: uma viagem que deixa ₡3.000 ou mais e passa da meta por hora sai em arco-íris.");
        put("h_top_t", "TOP", "TOP", "TOP");
        put("h_top", "Un buen pago por km para Costa Rica, sin importar tus ajustes. Empieza en ₡350/km y, tras 100 ofertas, aprende tu mejor 10% por hora del día. Nunca aparece con efectivo, zonas de riesgo ni ninguna otra advertencia.",
                "Good pay per km for Costa Rica, whatever your settings. Starts at ₡350/km and, after 100 offers, learns your best 10% by time of day. Never shown with cash, risk zones or any other warning.",
                "Bom pagamento por km na Costa Rica, independente dos ajustes. Começa em ₡350/km e, após 100 ofertas, aprende seus melhores 10% por horário. Nunca aparece com dinheiro, zonas de risco nem outro aviso.");
        put("h_cash_t", "Evitar efectivo", "Avoid cash", "Evitar dinheiro");
        put("h_cash", "Los viajes en efectivo salen en tarjeta roja, paguen lo que paguen.", "Cash trips show as a red card, whatever they pay.", "Viagens em dinheiro saem em cartão vermelho, paguem o que pagarem.");
        put("h_trips_t", "Pasajero nuevo", "New rider", "Passageiro novo");
        put("h_trips", "Si el pasajero tiene menos viajes que esto, la tarjeta te avisa en ámbar.", "If the rider has fewer trips than this, the card warns you in amber.", "Se o passageiro tiver menos viagens que isto, o cartão avisa em âmbar.");
        put("h_trips_ex", "Con 10: alguien con 3 viajes sale marcado como nuevo.", "With 10: someone with 3 trips is flagged as new.", "Com 10: alguém com 3 viagens sai marcado como novo.");
        put("h_rating_t", "Calificación mínima", "Minimum rating", "Nota mínima");
        put("h_rating", "Si el pasajero tiene menos estrellas que esto, la tarjeta te avisa.", "If the rider's rating is below this, the card warns you.", "Se o passageiro tiver nota abaixo disto, o cartão avisa.");
        put("h_zones_t", "Zonas de riesgo", "Risk zones", "Zonas de risco");
        put("h_zones", "Lugares que marcas tú, exactos como los escribe Uber (barrio - distrito - cantón). Además, Copiloto detecta las Zonas de Alerta de Uber. Las marcadas SUGERIDA vienen de datos del OIJ: edítalas o bórralas si no te sirven.",
                "Places you mark, exactly as Uber writes them (neighbourhood - district - canton). Copiloto also detects Uber's own Alert Zones. Those marked SUGGESTED come from OIJ data: edit or delete them as you like.",
                "Lugares que você marca, exatos como a Uber escreve (bairro - distrito - cantão). O Copiloto também detecta as Zonas de Alerta da Uber. As marcadas SUGERIDA vêm de dados do OIJ: edite ou apague se não servirem.");
        put("h_homeplace_t", "Tu zona", "Your area", "Sua zona");
        put("h_homeplace", "Escríbela como la escribe Uber. Puedes poner varias separadas por comas.", "Write it as Uber does. You can add several, separated by commas.", "Escreva como a Uber escreve. Pode pôr várias separadas por vírgulas.");
        put("h_homeplace_ex", "ALAJUELA - ALAJUELA, SAN JOSE - ALAJUELA", "ALAJUELA - ALAJUELA, SAN JOSE - ALAJUELA", "ALAJUELA - ALAJUELA, SAN JOSE - ALAJUELA");
        put("h_autohour_t", "Rumbo a casa automático", "Automatic heading home", "Rumo a casa automático");
        put("h_autohour", "Desde esta hora, Rumbo a casa se enciende solo. Déjalo vacío para no usarlo.", "From this hour, Heading home turns on by itself. Leave empty to not use it.", "A partir desta hora, Rumo a casa liga sozinho. Deixe vazio para não usar.");
        put("h_autohour_ex", "18 = desde las 6 de la tarde.", "18 = from 6 pm.", "18 = a partir das 6 da tarde.");
        put("h_pickup_t", "Máximo hasta la recogida", "Max to pickup", "Máximo até a busca");
        put("h_pickup", "Si la recogida está más lejos, la tarjeta te avisa. 0 = sin límite.", "If the pickup is further, the card warns you. 0 = no limit.", "Se a busca estiver mais longe, o cartão avisa. 0 = sem limite.");
        put("h_pickup_ex", "Con 3 km: una recogida a 4,2 km sale marcada.", "With 3 km: a pickup 4.2 km away is flagged.", "Com 3 km: uma busca a 4,2 km sai marcada.");
        put("h_triplen_t", "Máximo de viaje", "Max trip", "Máximo de viagem");
        put("h_triplen", "Si el viaje es más largo, la tarjeta te avisa. Útil para no terminar lejos de casa. 0 = sin límite.", "If the trip is longer, the card warns you. Useful to not end far from home. 0 = no limit.", "Se a viagem for mais longa, o cartão avisa. Útil para não terminar longe de casa. 0 = sem limite.");
        put("h_eff_t", "Rendimiento", "Efficiency", "Rendimento");
        put("h_eff", "Cuántos km haces con 1 kWh (eléctrico) o 1 litro. Lo ves en la pantalla del carro.", "How many km you get from 1 kWh (electric) or 1 litre. Your car's screen shows it.", "Quantos km você faz com 1 kWh (elétrico) ou 1 litro. A tela do carro mostra.");
        put("h_eff_ex", "BYD Yuan Pro: unos 6,5 km/kWh en ciudad.", "BYD Yuan Pro: about 6.5 km/kWh in town.", "BYD Yuan Pro: uns 6,5 km/kWh na cidade.");
        put("h_price_t", "Precio de la energía", "Energy price", "Preço da energia");
        put("h_price", "Lo que pagas por kWh o por litro. Si cargas en casa suele ser mucho menos que en un cargador rápido.", "What you pay per kWh or litre. Charging at home is usually much cheaper than a fast charger.", "O que você paga por kWh ou litro. Carregar em casa costuma ser bem mais barato que num carregador rápido.");
        put("h_maint_t", "Mantenimiento", "Maintenance", "Manutenção");
        put("h_maint", "Llantas, frenos, revisiones… repartido por km.", "Tyres, brakes, services… spread per km.", "Pneus, freios, revisões… dividido por km.");
        put("h_maint_ex", "₡300.000 al año en 20.000 km = ₡15/km.", "₡300,000 a year over 20,000 km = ₡15/km.", "₡300.000 por ano em 20.000 km = ₡15/km.");
        put("h_fixed_t", "Costos fijos", "Fixed costs", "Custos fixos");
        put("h_fixed", "Seguro, cuota del carro, plan de celular… por hora manejada. 0 si no quieres contarlos.", "Insurance, car payment, phone plan… per driving hour. 0 to leave them out.", "Seguro, parcela do carro, plano de celular… por hora dirigida. 0 para não contar.");
        put("h_fixed_ex", "₡40.000 al mes en 160 h = ₡250/h.", "₡40,000 a month over 160 h = ₡250/h.", "₡40.000 por mês em 160 h = ₡250/h.");
        put("h_fee_t", "Comisión extra", "Extra commission", "Comissão extra");
        put("h_fee", "Déjalo en 0: el monto de la oferta de Uber ya es tu ganancia. Úsalo solo si alguien más se lleva un %, como el dueño del carro.",
                "Leave it at 0: Uber's offer amount is already your earnings. Use it only if someone else takes a %, like the car's owner.",
                "Deixe em 0: o valor da oferta da Uber já é seu ganho. Use só se outra pessoa leva uma %, como o dono do carro.");
        put("h_bubble_t", "Burbuja", "Bubble", "Bolha");
        put("h_bubble", "Un punto pequeño en el borde mientras Uber está abierto. Verde: leyendo. Gris: Uber desconectado. Ámbar: no puede leer la pantalla.",
                "A small dot at the edge while Uber is open. Green: reading. Grey: Uber offline. Amber: can't read the screen.",
                "Um ponto pequeno na borda enquanto a Uber está aberta. Verde: lendo. Cinza: Uber offline. Âmbar: não consegue ler a tela.");
        put("h_voice_t", "Voz", "Voice", "Voz");
        put("h_voice", "Apagada por defecto. «Avisos» solo habla en peligro o efectivo. «Todo» dice cada veredicto.", "Off by default. “Warnings” only speaks for danger or cash. “All” says every verdict.", "Desligada por padrão. «Avisos» só fala em perigo ou dinheiro. «Tudo» diz cada veredicto.");
        put("suggested", "SUGERIDA", "SUGGESTED", "SUGERIDA");
        put("update_title", "Nueva versión disponible", "New version available", "Nova versão disponível");
        put("update_sub", "v1.0.{0} · se instala encima, sin perder tus ajustes ni tu historial", "v1.0.{0} · installs over this one, keeping your settings and history", "v1.0.{0} · instala por cima, sem perder ajustes nem histórico");
        put("update_btn", "Actualizar", "Update", "Atualizar");
        put("update_downloading", "Descargando… {0}%", "Downloading… {0}%", "Baixando… {0}%");
        put("update_installing", "Abriendo el instalador…", "Opening the installer…", "Abrindo o instalador…");
        put("update_perm", "Android pide permiso una sola vez para que Copiloto instale sus actualizaciones. Activa «Permitir de esta fuente» y vuelve.",
                "Android asks once for permission so Copiloto can install its updates. Turn on “Allow from this source” and come back.",
                "O Android pede permissão uma única vez para o Copiloto instalar atualizações. Ative «Permitir desta fonte» e volte.");
        put("update_perm_btn", "Dar permiso", "Give permission", "Dar permissão");
        put("update_check", "Buscar actualizaciones", "Check for updates", "Procurar atualizações");
        put("update_none", "Ya tienes la última versión", "You have the latest version", "Você já tem a última versão");
        put("update_error", "No se pudo descargar. Revisa tu conexión e inténtalo de nuevo.", "Couldn't download. Check your connection and try again.", "Não foi possível baixar. Verifique a conexão e tente de novo.");
        put("check_dest", "Paga muy por encima de lo normal: verifica el destino", "Pays far above normal: double-check the destination", "Paga muito acima do normal: confira o destino");
        put("guide_route", "Recogida y destino en negrita. En ámbar o rojo, con ⚠, si es zona de riesgo.", "Pickup and destination in bold. Amber or red, with ⚠, if it's a risk zone.", "Busca e destino em negrito. Em âmbar ou vermelho, com ⚠, se for zona de risco.");
        put("history_read", "Copiloto leyó tu historial de viajes", "Copiloto read your trip history", "O Copiloto leu seu histórico de viagens");
        put("remind_end", "Recordar finalizar viaje", "Remind me to end the trip", "Lembrar de finalizar a viagem");
        put("remind_end_q", "¿Ya terminaste el viaje? Desliza para finalizar en Uber.", "Did you finish the trip? Swipe to end it in Uber.", "Já terminou a viagem? Deslize para finalizar na Uber.");
        put("h_remind_t", "Recordar finalizar viaje", "Remind me to end the trip", "Lembrar de finalizar a viagem");
        put("h_remind", "Si la pantalla de «Finalizar viaje» sigue abierta mucho después de lo que debía durar el viaje, Copiloto vibra dos veces y te lo recuerda. Máximo dos avisos, con 5 minutos entre ellos. Nunca toca Uber.",
                "If the “End trip” screen stays up long after the trip should have ended, Copiloto vibrates twice and reminds you. Two reminders at most, 5 minutes apart. It never touches Uber.",
                "Se a tela de «Finalizar viagem» continuar aberta muito depois do que a viagem devia durar, o Copiloto vibra duas vezes e lembra você. No máximo dois avisos, com 5 minutos entre eles. Nunca toca a Uber.");
        put("h_remind_ex", "Viaje de 15 min: si a los 20 min sigue sin finalizar, te avisa; y otra vez a los 25.", "15-min trip: if it isn't ended at 20 min, you get a reminder; again at 25.", "Viagem de 15 min: se aos 20 min não estiver finalizada, avisa; e de novo aos 25.");
        put("max_time_s", "Máx. tiempo total", "Max total time", "Máx. tempo total");
        put("h_maxtime_t", "Máximo tiempo total", "Max total time", "Tempo total máximo");
        put("h_maxtime", "Recogida + viaje, el tiempo completo que te toma la oferta. Si pasa de esto, la tarjeta sale en rojo claro y dice por qué. 0 = sin límite.",
                "Pickup + trip, the whole time the offer takes. Over this, the card shows light red and says why. 0 = no limit.",
                "Busca + viagem, o tempo todo que a oferta leva. Acima disto, o cartão sai em vermelho claro e diz por quê. 0 = sem limite.");
        put("h_maxtime_ex", "Con 40 min: una oferta de 12 min de recogida + 34 de viaje (46 min) sale marcada.", "With 40 min: an offer with 12 min to pickup + 34 min trip (46 min) is flagged.", "Com 40 min: uma oferta de 12 min de busca + 34 de viagem (46 min) sai marcada.");
        put("place_type_hint", "Escribe un barrio, distrito o cantón y elige de la lista: Copiloto lo guarda como lo escribe Uber.",
                "Type a neighbourhood, district or canton and pick from the list: Copiloto saves it the way Uber writes it.",
                "Digite um bairro, distrito ou cantão e escolha da lista: o Copiloto salva como a Uber escreve.");
        put("zone_maybe", "{0} quizás en zona: {1} (Uber no dijo el cantón)", "{0} maybe in zone: {1} (Uber gave no canton)", "{0} talvez em zona: {1} (a Uber não disse o cantão)");
        put("cash_trip", "💵 Viaje en EFECTIVO: aún puedes cancelar antes de recoger", "💵 CASH trip: you can still cancel before pickup", "💵 Viagem em DINHEIRO: ainda dá para cancelar antes de buscar");
        put("s_sub_short", "Lo rojo le gana a todo.", "Red beats everything.", "Vermelho vence tudo.");
        put("s_cash_short", "Te aviso al aceptar", "Alert after you accept", "Aviso ao aceitar");
        put("s_uber_short", "Dirección naranja = rojo", "Orange address = red", "Endereço laranja = vermelho");
        put("s_new", "Pasajero nuevo", "New rider", "Passageiro novo");
        put("s_new_short", "Menos de {0} viajes", "Under {0} trips", "Menos de {0} viagens");
        put("s_unverified", "Sin verificar", "Not verified", "Sem verificação");
        put("s_unverified_short", "Nuevo y sin sello = rojo", "New and no badge = red", "Novo e sem selo = vermelho");
        put("s_rating", "Calificación", "Rating", "Avaliação");
        put("s_rating_short", "Menos de {0} ★", "Under {0} ★", "Menos de {0} ★");
        put("s_zones", "Mis zonas", "My zones", "Minhas zonas");
        put("s_zones_short", "{0} zonas", "{0} zones", "{0} zonas");
        put("s_high_short", "Paga raro: revisa destino", "Odd pay: check destination", "Paga estranho: confira o destino");
        put("s_myzone", "Mi zona", "My area", "Minha zona");
        put("s_by", "Llegar antes de {0}", "Home by {0}", "Chegar antes de {0}");
        put("b_online_short", "conectado", "online", "conectado");
        put("w_none", "Abre Ganancias en Uber y mira la semana: Copiloto la guarda sola.", "Open Earnings in Uber and view the week: Copiloto saves it.", "Abra Ganhos na Uber e veja a semana: o Copiloto salva sozinho.");
        put("w_title", "SEGÚN UBER · {0}", "FROM UBER · {0}", "SEGUNDO A UBER · {0}");
        put("w_total", "Ganaste", "Earned", "Ganhou");
        put("w_split", "{0} de viajes + {1} de incentivos", "{0} from trips + {1} incentives", "{0} de viagens + {1} de incentivos");
        put("w_hour", "Por hora", "Per hour", "Por hora");
        put("w_hour_fares", "Sin incentivos: {0}/h", "Without incentives: {0}/h", "Sem incentivos: {0}/h");
        put("w_kept", "Te queda", "You keep", "Sobra");
        put("w_kept_sub", "Después de electricidad y desgaste (estimado con tus viajes)", "After energy and wear (estimated from your trips)", "Depois de energia e desgaste (estimado com suas viagens)");
        put("w_trips", "{0} viajes", "{0} trips", "{0} viagens");
        put("w_per_trip", "{0} por viaje, en promedio", "{0} per trip on average", "{0} por viagem, em média");
        put("reader_stuck", "El lector no responde.", "The reader isn't responding.", "O leitor não responde.");
        put("fix", "Arreglar", "Fix", "Corrigir");
        put("reader_restarted", "Lector reiniciado", "Reader restarted", "Leitor reiniciado");
        put("paused_line", "⏸ Lectura en pausa: no verás tarjetas.", "⏸ Reading paused: no cards.", "⏸ Leitura pausada: sem cartões.");
        put("resume", "Reanudar", "Resume", "Retomar");
        put("w_history", "TUS SEMANAS", "YOUR WEEKS", "SUAS SEMANAS");
        put("w_this", "Esta", "This", "Esta");
        put("w_history_note", "Ganado ÷ horas conectado. ▲▼ = cambio de ₡/h contra la semana anterior.", "Earned ÷ hours online. ▲▼ = ₡/h change vs the week before.", "Ganho ÷ horas conectado. ▲▼ = mudança de ₡/h contra a semana anterior.");
        put("learn_size", "{0} KB · se guardan 7 días · se envían hoy y ayer", "{0} KB · kept 7 days · sends today and yesterday", "{0} KB · guarda 7 dias · envia hoje e ontem");
        put("rate_q", "¿Qué tal {0}?", "How was {0}?", "Como foi {0}?");
        put("rate_saved", "Guardado: te avisaré en amarillo", "Saved: you'll get a yellow warning", "Salvo: vou avisar em amarelo");
        put("wk_title", "Esta semana", "This week", "Esta semana");
        put("wk_pace", "A este ritmo: {0} el domingo", "At this pace: {0} by Sunday", "Neste ritmo: {0} no domingo");
        put("wk_goal", "Meta semanal {0}", "Weekly goal {0}", "Meta semanal {0}");
        put("wk_cash", "💵 {0} efectivo · 💳 {1} tarjeta", "💵 {0} cash · 💳 {1} card", "💵 {0} dinheiro · 💳 {1} cartão");
        put("bh_title", "TUS MEJORES HORAS", "YOUR BEST HOURS", "SUAS MELHORES HORAS");
        put("bh_note", "Lo que ganas en promedio en cada bloque de 3 horas, de tus viajes reales. Más verde = más plata.", "What you earn on average in each 3-hour block, from your real trips. Greener = more money.", "O que você ganha em média em cada bloco de 3 horas, das suas viagens reais. Mais verde = mais dinheiro.");
        put("bh_none", "Faltan viajes para saber tus mejores horas (mínimo 10).", "Not enough trips yet to know your best hours (10 minimum).", "Faltam viagens para saber suas melhores horas (mínimo 10).");
        put("q_heading", "Rumbo a casa", "Heading home", "Rumo a casa");
        put("q_commute", "Camino a casa", "Way home", "Caminho de casa");
        put("q_commute_nohome", "Camino a casa (guarda tu casa)", "Way home (save your home)", "Caminho de casa (salve sua casa)");
        put("q_cash", "Aviso de efectivo", "Cash alert", "Aviso de dinheiro");
        put("q_pause", "Pausar lectura", "Pause reading", "Pausar leitura");
        put("b_of_goal", "de tu meta", "of your goal", "da sua meta");
        put("b_earned", "Hoy ganaste", "Earned today", "Hoje você ganhou");
        put("b_goal_done", "Meta de {0} cumplida", "{0} goal reached", "Meta de {0} batida");
        put("b_goal_left", "Faltan {0}", "{0} to go", "Faltam {0}");
        put("b_real", "Por hora, de verdad", "Real per hour", "Por hora, de verdade");
        put("b_real_sub", "Lo que ganaste menos costos, ÷ horas conectado", "What you earned minus costs, ÷ hours online", "O que ganhou menos custos, ÷ horas conectado");
        put("b_real_none", "Aún sin datos", "No data yet", "Ainda sem dados");
        put("b_trips", "Viajes", "Trips", "Viagens");
        put("b_online", "{0} h {1} min conectado", "{0} h {1} min online", "{0} h {1} min conectado");
        put("b_online_none", "Aún sin conectar", "Not online yet", "Ainda sem conectar");
        put("b_best", "Mejor viaje", "Best trip", "Melhor viagem");
        put("b_best_none", "Aún ninguno", "None yet", "Nenhuma ainda");
        put("b_risk", "Te cuidó de", "Kept you from", "Te protegeu de");
        put("b_risk_sub", "ofertas con riesgo", "risky offers", "ofertas com risco");
        put("b_offers", "Ofertas de hoy", "Today's offers", "Ofertas de hoje");
        put("kept", "limpio", "kept", "líquido");
        put("health_ok", "Todo listo. Lee tus ofertas, aunque uses Waze.", "All set. Reading your offers, even over Waze.", "Tudo pronto. Lendo suas ofertas, mesmo com o Waze.");
        put("health_fix", "Falta algo para leer tus ofertas. Toca aquí.", "Something's missing to read your offers. Tap here.", "Falta algo para ler suas ofertas. Toque aqui.");
        put("tab_today", "Hoy", "Today", "Hoje");
        put("tab_data", "Datos", "Data", "Dados");
        put("tab_safety", "Seguridad", "Safety", "Segurança");
        put("tab_settings", "Ajustes", "Settings", "Ajustes");
        put("data_sub", "Tus viajes reales, tu semana y dónde pagan mejor.", "Your real trips, your week and where it pays best.", "Suas viagens reais, sua semana e onde paga melhor.");
        put("seg_trips", "Viajes", "Trips", "Viagens");
        put("seg_week", "Semana", "Week", "Semana");
        put("seg_map", "Mapa", "Map", "Mapa");
        put("safety_sub", "Tú decides qué es riesgo. Lo rojo le gana a todo, pague lo que pague.", "You decide what's risky. Red beats everything, whatever it pays.", "Você decide o que é risco. Vermelho vence tudo, pague o que pagar.");
        put("autosave", "Se guarda solo al salir.", "Saves itself when you leave.", "Salva sozinho ao sair.");
        put("always", "SIEMPRE", "ALWAYS", "SEMPRE");
        put("s_money", "DINERO", "MONEY", "DINHEIRO");
        put("s_cash", "Efectivo", "Cash", "Dinheiro em espécie");
        put("s_cash_hint", "Si el pasajero paga en efectivo, la tarjeta sale roja.", "If the rider pays cash, the card turns red.", "Se o passageiro paga em dinheiro, o cartão fica vermelho.");
        put("s_riders", "PASAJEROS", "RIDERS", "PASSAGEIROS");
        put("s_places", "LUGARES", "PLACES", "LUGARES");
        put("s_uber_alert", "Zonas de alerta de Uber", "Uber's alert zones", "Zonas de alerta da Uber");
        put("s_uber_alert_hint", "Si Uber marca la dirección, la tarjeta sale roja.", "If Uber flags the address, the card turns red.", "Se a Uber marca o endereço, o cartão fica vermelho.");
        put("s_high_pay", "Paga demasiado bien", "Pays too well", "Paga bem demais");
        put("s_high_pay_hint", "Avisa cuando paga muy por encima de lo normal: revisa el destino.", "Warns when it pays far above normal: check the destination.", "Avisa quando paga muito acima do normal: confira o destino.");
        put("s_night", "NOCHE", "NIGHT", "NOITE");
        put("s_night_from", "La noche empieza", "Night starts", "A noite começa");
        put("s_night_to", "La noche termina", "Night ends", "A noite termina");
        put("s_night_hint", "De noche, un pasajero nuevo sale rojo. Camino a casa usa la hora real en que oscurece.", "At night a new rider is red. Way home uses the real time it gets dark.", "À noite, passageiro novo fica vermelho. O Caminho de casa usa a hora real em que escurece.");
        put("settings_sub", "Cómo decide Copiloto si una oferta te sirve.", "How Copiloto decides if an offer works for you.", "Como o Copiloto decide se uma oferta serve para você.");
        put("set_goals", "Mis metas", "My goals", "Minhas metas");
        put("set_goals_s", "Quieres {0}/h y {1} al día.", "You want {0}/h and {1} a day.", "Você quer {0}/h e {1} por dia.");
        put("set_home", "Mi zona y camino a casa", "My area and way home", "Minha zona e caminho de casa");
        put("set_home_c", "{0} · en casa antes de {1}", "{0} · home before {1}", "{0} · em casa antes de {1}");
        put("set_more_s", "Burbuja, voz y recordatorios.", "Bubble, voice and reminders.", "Bolha, voz e lembretes.");
        put("set_system", "Sistema", "System", "Sistema");
        put("set_lang", "Idioma", "Language", "Idioma");
        put("c_title", "Camino a casa", "Way home", "Caminho de casa");
        put("c_title_hint", "De lunes a viernes, cada oferta se mide contra tu vuelta a casa.", "Weekdays: every offer is judged against your drive home.", "Seg a sex: cada oferta é medida contra a volta para casa.");
        put("c_from", "Se enciende desde", "Turns on from", "Liga a partir de");
        put("c_by", "Llegar a casa antes de", "Be home before", "Chegar em casa antes de");
        put("c_max", "Máximo tiempo extra", "Most extra time", "Tempo extra máximo");
        put("c_dark_rule", "De noche, solo si te acerca", "After dark, only if it brings you closer", "À noite, só se te aproxima");
        put("c_dark_rule_hint", "Cuando ya oscureció, todo lo que te aleja de casa sale rojo.", "After dark, anything taking you away from home turns red.", "Depois de escurecer, tudo que te afasta de casa fica vermelho.");
        put("c_weekdays", "Solo de lunes a viernes", "Weekdays only", "Só de segunda a sexta");
        put("c_pin", "Estoy en casa: guardar este punto", "I'm home: save this spot", "Estou em casa: salvar este ponto");
        put("c_pinned", "Guardado ✓", "Saved ✓", "Salvo ✓");
        put("c_not_pinned", "Falta", "Missing", "Falta");
        put("c_pinning", "Buscando tu ubicación…", "Finding your location…", "Buscando sua localização…");
        put("c_pinned_ok", "Listo. Tu casa quedó guardada.", "Done. Your home is saved.", "Pronto. Sua casa foi salva.");
        put("c_gps_off", "Activa la ubicación del teléfono e intenta de nuevo.", "Turn on the phone's location and try again.", "Ative a localização do telefone e tente de novo.");
        put("c_allow_always", "Falta permiso: ubicación \"Permitir todo el tiempo\"", "Missing: location \"Allow all the time\"", "Falta: localização \"Permitir o tempo todo\"");
        put("c_gps_note", "Usa el GPS solo mientras Camino a casa está activo. Tu ubicación nunca sale del teléfono. Guarda tu casa estando en casa.", "GPS is used only while Way home is active. Your location never leaves the phone. Save your home while you're there.", "O GPS só é usado enquanto o Caminho de casa está ativo. Sua localização nunca sai do telefone. Salve sua casa estando em casa.");
        put("c_closer", "Te acerca {0} km", "{0} km closer to home", "Te aproxima {0} km");
        put("c_away", "Te aleja {0} km", "{0} km further from home", "Te afasta {0} km");
        put("c_same", "Misma distancia de casa", "Same distance from home", "Mesma distância de casa");
        put("c_no_extra", "sin tiempo extra", "no extra time", "sem tempo extra");
        put("c_arrive", "llegas {0}", "home by {0}", "chega {0}");
        put("c_late", "Llegarías a casa {0}", "You'd get home at {0}", "Chegaria em casa {0}");
        put("c_dark", "Ya está oscuro y te aleja de casa", "It's dark and it takes you away from home", "Já está escuro e te afasta de casa");
        put("c_tag", "CAMINO A CASA", "WAY HOME", "CAMINHO DE CASA");
        put("new_unverified", "Pasajero nuevo y SIN verificar", "New rider and NOT verified", "Passageiro novo e SEM verificação");
        put("unverified_red", "Nuevo sin verificar = rojo", "New and unverified = red", "Novo sem verificação = vermelho");
        put("unverified_red_hint", "Si tiene pocos viajes y no tiene el sello Verificado de Uber, la tarjeta sale roja.", "If the rider has few trips and no Uber Verified badge, the card turns red.", "Se tiver poucas viagens e não tiver o selo Verificado da Uber, o cartão fica vermelho.");
        put("new_rider_night", "Pasajero nuevo de noche", "New rider at night", "Passageiro novo à noite");
        put("amber_s", "Zona ámbar desde", "Amber from", "Zona âmbar a partir de");
        put("amber_line", "Ámbar (piénsalo) entre {0} y {1}/h. Menos que eso: rojo claro.", "Amber (think about it) between {0} and {1}/h. Below that: light red.", "Âmbar (pense bem) entre {0} e {1}/h. Abaixo disso: vermelho claro.");
        put("h_amber_t", "Zona ámbar", "Amber band", "Zona âmbar");
        put("h_amber", "Las ofertas que no llegan a tu meta pero se acercan salen en ámbar: vale la pena pensarlas si llevas rato esperando o te acercan a casa. Por debajo de este %, rojo claro: no vale la pena.",
                "Offers that miss your goal but come close show amber: worth a thought if you've been waiting a while or they head home. Below this %, light red: not worth it.",
                "Ofertas que não atingem a meta mas chegam perto saem em âmbar: vale pensar se você está esperando há tempo ou se aproximam de casa. Abaixo desta %, vermelho claro: não vale a pena.");
        put("h_amber_ex", "Meta ₡5.000/h con 65%: ámbar entre ₡3.250 y ₡5.000/h.", "Goal ₡5,000/h at 65%: amber between ₡3,250 and ₡5,000/h.", "Meta ₡5.000/h com 65%: âmbar entre ₡3.250 e ₡5.000/h.");
        put("shift_mode", "Modo turno", "Shift mode", "Modo turno");
        put("shift_mode_sub", "Lee ofertas aunque uses Waze o WhatsApp", "Reads offers even while you use Waze or WhatsApp", "Lê ofertas mesmo usando Waze ou WhatsApp");
        put("h_shift_t", "Modo turno", "Shift mode", "Modo turno");
        put("h_shift", "Mientras Uber diga que estás conectado, Copiloto lee la pantalla aunque tengas otra app delante (Waze, WhatsApp, música), cada 3 segundos. Solo usa y guarda lo que parece una oferta de Uber: lo demás se descarta al instante. Al desconectarte en Uber, o si no usas Uber por 10 minutos, Copiloto se duerme solo y despierta cuando Uber vuelve.",
                "While Uber says you're connected, Copiloto reads the screen even with another app in front (Waze, WhatsApp, music), every 3 seconds. It only uses and keeps what looks like an Uber offer: everything else is thrown away at once. When you go offline in Uber, or don't use Uber for 10 minutes, Copiloto goes to sleep by itself and wakes when Uber is back.",
                "Enquanto a Uber disser que você está online, o Copiloto lê a tela mesmo com outro app na frente (Waze, WhatsApp, música), a cada 3 segundos. Só usa e guarda o que parece uma oferta da Uber: o resto é descartado na hora. Ao ficar offline na Uber, ou sem usar a Uber por 10 minutos, o Copiloto dorme sozinho e acorda quando a Uber volta.");
        put("notif_title", "Avisos de Uber (más rápido)", "Uber notifications (faster)", "Avisos da Uber (mais rápido)");
        put("notif_off", "Dar permiso", "Give permission", "Dar permissão");
        put("h_notif_t", "Avisos de Uber", "Uber notifications", "Avisos da Uber");
        put("h_notif", "Con este permiso, cuando Uber manda un aviso de viaje nuevo, Copiloto lee la pantalla al instante, aunque estés en otra app. Solo mira los avisos de Uber y solo que llegaron: no guarda nada de ellos. En la lista, activa «Copiloto CR».",
                "With this permission, when Uber sends a new-trip notification, Copiloto reads the screen at once, even in another app. It only looks at Uber's notifications and only that they arrived: it keeps nothing from them. In the list, turn on “Copiloto CR”.",
                "Com esta permissão, quando a Uber manda um aviso de viagem nova, o Copiloto lê a tela na hora, mesmo em outro app. Só olha os avisos da Uber e só que chegaram: não guarda nada deles. Na lista, ative «Copiloto CR».");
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
