package com.copilotocr;

import android.accessibilityservice.AccessibilityService;
import android.graphics.Bitmap;
import android.graphics.Color;
import android.graphics.PixelFormat;
import android.graphics.Rect;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.hardware.HardwareBuffer;
import android.media.AudioAttributes;
import android.os.Build;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.os.VibrationEffect;
import android.os.Vibrator;
import android.content.res.ColorStateList;
import android.speech.tts.TextToSpeech;
import android.util.TypedValue;
import android.view.Display;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.WindowManager;
import android.view.accessibility.AccessibilityEvent;
import android.view.accessibility.AccessibilityNodeInfo;
import android.view.accessibility.AccessibilityWindowInfo;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.regex.Pattern;

/**
 * Reads the Uber Driver offer card through Android's accessibility service and shows a compact
 * verdict card at the top of the screen. It only READS: it never taps, accepts or declines, and the
 * card can't be touched, so it can't block Uber's buttons.
 */
public class OfferService extends AccessibilityService {
    static final String UBER_DRIVER = "com.ubercab.driver";
    private static final long MIN_INTERVAL_MS = 250, HIDE_AFTER_MS = 1500, ACCEPT_WINDOW_MS = 90_000;
    /** Words Uber shows once a trip has been accepted (heading to the pickup, starting the trip). */
    private static final Pattern ACCEPTED = Pattern.compile(
            "recoger a|recogiendo|llegaste|iniciar viaje|deslizar para iniciar|confirmar recogida|"
                    + "pick up |picking up|arrived|start trip|swipe to start|buscar|embarque|iniciar corrida", Pattern.CASE_INSENSITIVE);

    // Palette (matches the app)
    // Semáforo vivo (card palette): green, yellow, brown, red; lilac TOP; rainbow for excellent.
    private static final int TXT = 0xFFF4F6FA, SUB = 0xFFAEB6C4, MINT = 0xFF22C55E, AMBER = 0xFFFACC15,
            ROSE = 0xFFFF3B30, RED = 0xFFFF3B30, BROWN = 0xFFB07A4A, LILAC = 0xFFB57CFF,
            TRACK = 0xFF242830, GLASS = 0xF70B0C10, DANGER_BG = 0xF2FF3B30, SUN = 0xFFFACC15;
    private static final int[] RAINBOW = {0xFFFF5F6D, 0xFFFFC371, 0xFF47E891, 0xFF38BDF8, 0xFFA78BFA};

    private WindowManager wm;
    private Store store;
    private final Handler handler = new Handler(Looper.getMainLooper());
    private View card;
    private String lastSignature = "";
    private long lastRun;
    private Evaluation current;
    private long currentRowId = -1, offerGoneAt = 0, pendingRowId = -1;
    /** The last offer written to history, to merge a second reading of it instead of adding a duplicate. */
    private Offer lastLogged;
    private long lastLoggedId = -1, lastLoggedAt;
    private final Runnable hideRunnable = this::hide;

    /** One visible node: its text (icons are prefixed with OfferParser.ICON) and where it is on screen. */
    private static final class Item {
        final String text; final Rect bounds; final String cls; final String id;
        Item(String text, Rect bounds, String cls, String id) { this.text = text; this.bounds = bounds; this.cls = cls; this.id = id; }
    }

    @Override protected void onServiceConnected() {
        wm = (WindowManager) getSystemService(WINDOW_SERVICE);
        store = new Store(this);
        new Thread(() -> { try { store.maintain(); } catch (Throwable ignored) {} }).start();
        // If Copiloto ever crashes, keep the reason for Diagnóstico before Android restarts it
        final Thread.UncaughtExceptionHandler prev = Thread.getDefaultUncaughtExceptionHandler();
        Thread.setDefaultUncaughtExceptionHandler((th, ex) -> {
            try {
                java.io.StringWriter sw = new java.io.StringWriter();
                ex.printStackTrace(new java.io.PrintWriter(sw));
                String st = sw.toString();
                store.setDiagNow("crash", stamp() + " " + st.substring(0, Math.min(1500, st.length())));
            } catch (Throwable ignored) {}
            if (prev != null) prev.uncaughtException(th, ex);
        });
        KeepAlive.scheduleWatchdog(this);
        store.setDiag("connected", stamp());
        instance = this;
        wake();
    }

    /**
     * Uber's offer card is invisible to accessibility, so it sends no events of its own. While Uber is on
     * screen we read the screen on a steady beat instead of waiting for events, so no offer is missed.
     */
    private final Runnable ocrTick = new Runnable() {
        @Override public void run() {
            long now = SystemClock.uptimeMillis();
            lastTickAt = now;
            try {
                android.os.PowerManager pm = (android.os.PowerManager) getSystemService(POWER_SERVICE);
                boolean awake = pm == null || pm.isInteractive();
                boolean onUber = awake && uberOnScreen();
                updateBubble(onUber);
                boolean onHistory = now - lastHistoryAt < 3000;
                Profile p = store.profile();
                if (store.paused()) { handler.postDelayed(this, 2000); return; }   // paused from the bubble
                locationWatch(p);
                if (onUber && !uberOffline && !onHistory) {
                    shiftReading = false;
                    requestOcr(now);
                } else if (awake && p.shiftMode && statusKnown && !uberOffline && !onHistory) {
                    // Modo turno: connected in Uber but another app in front (Waze, WhatsApp…): read the whole
                    // screen every 3 s. Only Uber offers are kept; everything else is thrown away.
                    if (now - lastOcrAt >= 3000) { shiftReading = true; uberOverlay = true; requestOcr(now); }
                } else {
                    traceOcr(!awake ? "paused: screen off" : uberOffline ? "paused: Uber says offline"
                            : onHistory ? "paused: trip history" : "paused: Uber not on screen");
                }
                watchTrip(TripWatch.NONE, null, "tick");
            } catch (Throwable ignored) {}
            // Copiloto sleeps when Uber isn't in use: offline, or nothing from Uber for 10 minutes.
            // The next thing Uber does (opening, going online, a notification) wakes it again.
            boolean inTrip = tripWatch.inTripSince > 0; // keep watching so the end-of-trip reminder can fire
            boolean idle = !inTrip && ((statusKnown && uberOffline) || now - lastUberEvent > 10 * 60_000L);
            if (idle) { tickRunning = false; stopLocation(); updateBubble(false); traceOcr("asleep: Uber not in use"); }
            else handler.postDelayed(this, 1500);
        }
    };

    private boolean tickRunning, shiftReading;
    /** Heartbeat: when the reading loop last ran. A loop that "runs" but hasn't ticked in 10 s is stuck. */
    volatile long lastTickAt = SystemClock.uptimeMillis();

    /** Throws away any stuck state and starts reading again (Hoy's "Reiniciar lector", or the self-check). */
    void restart() {
        handler.removeCallbacks(ocrTick);
        handler.removeCallbacks(settleShow);
        tickRunning = false;
        ocrBusy = false;
        lastOcrLooksLikeOffer = false;
        try { closeQuickPanel(); } catch (Throwable ignored) {}
        store.setDiag("error", stamp() + " lector reiniciado");
        wake();
    }

    /** True when the reader is alive: either sleeping on purpose, or ticking. */
    boolean healthy() {
        return !tickRunning || SystemClock.uptimeMillis() - lastTickAt < 10_000;
    }
    private long lastUberEvent = SystemClock.uptimeMillis();

    /** Wakes the reader (Uber did something). */
    void wake() {
        lastUberEvent = SystemClock.uptimeMillis();
        if (!tickRunning) {
            tickRunning = true;
            handler.removeCallbacks(ocrTick);
            handler.postDelayed(ocrTick, 300);
        }
    }

    /** Uber posted a notification (a new trip request while another app is in front): read right away. */
    void onUberNotification() {
        lastUberWindowEvent = SystemClock.uptimeMillis();
        wake();
    }

    static OfferService instance;

    /** Last time Uber opened or changed a window (not just redrew its map): offers arrive this way. */
    private long lastUberWindowEvent;

    /** Uber is only a pop-up over another app (e.g. while texting): read the whole screen, not just the bottom. */
    private boolean uberOverlay;

    private boolean uberOnScreen() {
        List<AccessibilityWindowInfo> windows = getWindows();
        if (windows == null) return false;
        boolean any = false, inFront = false;
        for (AccessibilityWindowInfo w : windows) {
            if (w.getType() == AccessibilityWindowInfo.TYPE_ACCESSIBILITY_OVERLAY) continue; // our own card/bubble
            AccessibilityNodeInfo root = w.getRoot();
            boolean uber;
            if (root != null && root.getPackageName() != null) uber = UBER_DRIVER.contentEquals(root.getPackageName());
            else {
                // With Waze or WhatsApp in front, Android may hide whose window it is; Uber's still carries its title
                CharSequence title = w.getTitle();
                uber = title != null && title.toString().toLowerCase(Locale.ROOT).contains("uber");
            }
            if (!uber) continue;
            any = true;
            if (w.getType() == AccessibilityWindowInfo.TYPE_APPLICATION && w.isActive()) inFront = true;
        }
        // Uber just opened a window (an offer popping up over another app): read for a while even if unnamed
        if (!any && SystemClock.uptimeMillis() - lastUberWindowEvent < 20_000) any = true;
        uberOverlay = any && !inFront;
        return any;
    }

    private static String stamp() {
        return new java.text.SimpleDateFormat("dd/MM HH:mm:ss", Locale.US).format(new java.util.Date());
    }

    private long lastSeenDiag, lastScreenDump;
    private final StringBuilder windowInfo = new StringBuilder();
    private int lastDumpHash;

    @Override public void onAccessibilityEvent(AccessibilityEvent event) {
        try {
            // Self-check: the loop says it's running but hasn't ticked in 10 s → it's stuck. Start it again.
            if (!healthy()) restart();
            if (event != null && event.getPackageName() != null && UBER_DRIVER.contentEquals(event.getPackageName())) {
                if (event.getEventType() == AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED) lastUberWindowEvent = SystemClock.uptimeMillis();
                wake();
            }
            handle(event);
        } catch (Throwable t) {
            try {
                java.io.StringWriter sw = new java.io.StringWriter();
                t.printStackTrace(new java.io.PrintWriter(sw));
                String trace = sw.toString();
                store.setDiag("error", stamp() + " " + trace.substring(0, Math.min(600, trace.length())));
            } catch (Throwable ignored) {}
        }
    }

    private void handle(AccessibilityEvent event) {
        if (event != null) maybeShowPill(event);
        long now = SystemClock.uptimeMillis();
        if (now - lastRun < MIN_INTERVAL_MS) return;
        lastRun = now;

        List<Item> items = new ArrayList<>();
        StringBuilder windowInfo = this.windowInfo;
        try {
            List<AccessibilityWindowInfo> windows = getWindows();
            windowInfo.setLength(0);
            if (windows != null) {
                for (AccessibilityWindowInfo w : windows) {
                    AccessibilityNodeInfo root = w.getRoot();
                    CharSequence pkg = root == null ? null : root.getPackageName();
                    windowInfo.append("window type=").append(w.getType()).append(" pkg=").append(pkg)
                            .append(" title=").append(w.getTitle()).append(" children=")
                            .append(root == null ? -1 : root.getChildCount()).append('\n');
                    if (root != null && pkg != null && UBER_DRIVER.contentEquals(pkg)) collect(root, items, 0);
                }
            }
            // The offer may arrive as a separate pop-up window: also read the window that sent this event
            if (event != null && event.getSource() != null && items.size() < 40) {
                AccessibilityNodeInfo src = event.getSource();
                AccessibilityNodeInfo top = src;
                for (int k = 0; k < 60 && top.getParent() != null; k++) top = top.getParent();
                List<Item> extra = new ArrayList<>();
                collect(top, extra, 0);
                if (extra.size() > items.size()) items = extra;
            }
            if (items.isEmpty()) {
                AccessibilityNodeInfo root = getRootInActiveWindow();
                if (root != null && root.getPackageName() != null
                        && UBER_DRIVER.contentEquals(root.getPackageName())) collect(root, items, 0);
            }
        } catch (Exception ignored) {}
        if (items.isEmpty()) return;
        if (now - lastSeenDiag > 2000) {
            lastSeenDiag = now;
            store.setDiag("seen", stamp() + " · " + items.size());
        }
        if (now - lastScreenDump > 5000 && store.profile().learningMode) {
            // Map labels and icons change constantly and say nothing about offers: keep them out of the log
            StringBuilder all = new StringBuilder();
            for (Item it : items) if (!noise(it)) all.append(it.text).append('|');
            int h = all.toString().hashCode();
            if (h != lastDumpHash) {
                lastDumpHash = h;
                lastScreenDump = now;
                StringBuilder sb = new StringBuilder("SCREEN ").append(stamp()).append(" event=")
                        .append(event == null ? "-" : AccessibilityEvent.eventTypeToString(event.getEventType())).append('\n')
                        .append(windowInfo);
                for (Item it : items) {
                    if (noise(it)) continue;
                    sb.append(it.cls.replace("android.widget.", "")).append(" | ").append(it.id).append(" | ")
                            .append(it.bounds.toShortString()).append(" | ").append(it.text.replace('\n', ' ')).append('\n');
                }
                store.appendLearning(sb.toString());
            }
        }

        readUberStatus(items);

        List<String> texts = new ArrayList<>();
        for (Item it : items) texts.add(it.text);
        watchTrip(TripWatch.state(texts), texts, "nodes");

        // Uber's weekly summary: exact hours online, trips, and incentives apart from fares
        if (Weekly.isWeekly(texts)) {
            Weekly.Week w = Weekly.read(texts);
            if (w != null) { store.saveWeek(w); store.setDiag("week", stamp() + " " + w.label + " · " + Text.crc(w.total)); }
        }

        // Uber's earnings history is readable as normal text: the real record of trips and cancellations
        if (Trips.isHistory(texts)) {
            lastHistoryAt = now;
            readHistory(items, now);
            return; // no screenshot needed on this screen
        }
        Offer offer = OfferParser.parse(texts);

        if (offer == null) {
            // Uber may hide the offer card from accessibility: fall back to reading the screen (OCR).
            requestOcr(now);
            if (card != null && now - lastOcrOfferAt > 2500) {
                handler.removeCallbacks(hideRunnable);
                handler.postDelayed(hideRunnable, HIDE_AFTER_MS);
            }
            checkAccepted(texts, now);
            logUnreadScreen(items, texts, now);
            return;
        }
        onOffer(offer, items, "nodes");
    }

    /** Common path once an offer was read, from the screen's text nodes or from OCR. */
    private boolean onOffer(Offer offer, List<Item> items, String source) {
        lastOfferTripMin = offer.tripMin;
        lastOfferDrop = offer.dropoffLoc;
        if (!OfferParser.consistent(offer)) {
            // Numbers don't add up: show nothing and read again rather than guess
            store.setDiag("offer", stamp() + " · lectura dudosa, releyendo · " + source);
            if (store.profile().learningMode) store.appendLearning("INCONSISTENT via " + source + "\n" + dump(items, offer));
            return false;
        }
        if (store.paused()) return false;   // paused from the bubble: no cards, no history
        handler.removeCallbacks(hideRunnable);
        long nowMs = System.currentTimeMillis();
        // Second reading of an offer we already have: complete it (a missing pickup or destination also
        // means a missed zone check), update the same history row, and never count it twice.
        boolean again = lastLogged != null && nowMs - lastLoggedAt < 120_000 && OfferParser.sameOffer(lastLogged, offer);
        if (again) {
            boolean filled = OfferParser.mergeInto(lastLogged, offer);
            offer = lastLogged;
            lastOfferDrop = offer.dropoffLoc;
            if (!filled && card != null) return true;
        }
        if (!again && offer.signature().equals(lastSignature) && card != null) return true;
        lastSignature = offer.signature();
        store.setDiag("offer", stamp() + " · " + Text.crc(offer.fare) + " · " + offer.totalMin + " min · " + source);

        Profile profile = store.profile();
        boolean goal = store.goalReachedToday(profile);
        // The market bar barely moves: recompute it every 10 minutes, not on every offer
        if (SystemClock.uptimeMillis() - topBarAt > 10 * 60_000L || topBarAt == 0) {
            try { topBar = Market.topPerKm(store.marketHistory(), hourNow()); } catch (Exception ex) { topBar = Market.RESEARCH_TOP_PER_KM; }
            topBarAt = SystemClock.uptimeMillis();
        }
        Evaluation e = Evaluation.of(offer, profile, store.zones(), hourNow(), goal, topBar);
        current = e;
        anchorTop = uberCardTop(items, offer);
        // Settle first: Uber's card slides in and its orange alert colour / bottom lines can arrive a moment
        // later. A first look that isn't red waits ~1.5 s for a second look, so a card never flips rainbow → red.
        handler.removeCallbacks(settleShow);
        if (!again) cashWarned = false;   // a new offer: the next trip's cash warning may fire again
        boolean redNow = Evaluation.RISK_DANGER.equals(e.risk);
        if (redNow || again || card != null) showAndSpeak(e, profile);
        else {
            settleShow = () -> { if (current == e) showAndSpeak(e, profile); };
            handler.postDelayed(settleShow, 1000);
        }
        if (again && lastLoggedId > 0) {
            try { store.updateLog(lastLoggedId, e); } catch (Exception ignored) {}
            currentRowId = lastLoggedId;
            if (pendingRowId == lastLoggedId) { pendingRowId = -1; offerGoneAt = 0; }
        } else {
            try { currentRowId = store.log(e); } catch (Exception ex) { currentRowId = -1; }
            lastLogged = offer;
            lastLoggedId = currentRowId;
            lastLoggedAt = nowMs;
        }

        if (profile.learningMode) store.appendLearning("OFFER via " + source + "\n" + dump(items, offer));
        if (!"ocr".equals(source)) checkAlertColour(items, offer, profile, goal);
        if (Commute.active(profile, java.util.Calendar.getInstance())) computeCommute(e, profile);
        else if (e.headingHome) computeHomeDelta(e, profile);
        return true;
    }

    /** ₡/km for a "top" offer right now (research value until enough offers are learned). */
    private double topBar = Market.RESEARCH_TOP_PER_KM;
    private long topBarAt;

    /** Where Uber's offer card starts on screen (top of its product/fare line), or -1 if unknown. */
    private int anchorTop = -1;

    private int uberCardTop(List<Item> items, Offer o) {
        int fareTop = -1;
        for (Item it : items) {
            if (it.bounds.isEmpty() || it.text.startsWith(OfferParser.ICON)) continue;
            String t = it.text;
            if ((t.contains("CRC") || t.contains("₡")) && !t.startsWith("+") && Math.abs(Text.money(t) - o.fare) < 1) {
                fareTop = it.bounds.top;
                break;
            }
        }
        if (fareTop < 0) return -1;
        // Above the fare Uber puts a row of chips ("UberX", "Exclusiva") and the card's own padding:
        // never less than ~60dp, more if the chips are seen higher up
        int top = fareTop - dp(60);
        for (Item it : items) {
            if (it.bounds.isEmpty() || it.bounds.top >= fareTop || fareTop - it.bounds.top > dp(110)) continue;
            String t = it.text.toLowerCase(Locale.ROOT);
            if (t.contains("uber") || t.contains("exclusiva") || t.contains("comfort") || t.contains("flash")
                    || (!o.product.isEmpty() && it.text.equals(o.product))) top = Math.min(top, it.bounds.top - dp(16));
        }
        return top;
    }

    // ---------------- OCR fallback (screenshot + on-device text recognition) ----------------
    private long lastOcrAt, lastOcrOfferAt;
    private boolean ocrBusy;
    private com.google.mlkit.vision.text.TextRecognizer recognizer;

    private long ocrBusySince;

    private void requestOcr(long now) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.R || now - lastOcrAt < 1500) return;
        // A reading that never finished must not silence Copiloto: give up on it after 8 s
        if (ocrBusy && now - ocrBusySince < 8000) return;
        if (ocrBusy) store.setDiag("error", stamp() + " lectura atascada, reiniciada");
        ocrBusy = true;
        ocrBusySince = now;
        lastOcrAt = now;
        try {
            takeScreenshot(Display.DEFAULT_DISPLAY, getMainExecutor(), new TakeScreenshotCallback() {
                @Override public void onSuccess(ScreenshotResult result) {
                    HardwareBuffer hb = result.getHardwareBuffer();
                    Bitmap bmp = null;
                    try {
                        Bitmap hw = Bitmap.wrapHardwareBuffer(hb, result.getColorSpace());
                        if (hw != null) bmp = hw.copy(Bitmap.Config.ARGB_8888, true);
                    } catch (Exception ignored) {
                    } finally {
                        hb.close();
                    }
                    if (bmp == null) { ocrBusy = false; return; }
                    try {
                        runOcr(bmp);
                    } catch (Throwable t) {
                        ocrBusy = false;
                        store.setDiag("error", stamp() + " runOcr " + t);
                        try { bmp.recycle(); } catch (Throwable ignored) {}
                    }
                }

                @Override public void onFailure(int errorCode) {
                    ocrBusy = false;
                    lastReadTroubleAt = SystemClock.uptimeMillis();
                    store.setDiag("ocr", stamp() + " screenshot error " + errorCode);
                }
            });
        } catch (Throwable ex) {
            ocrBusy = false;
            store.setDiag("error", stamp() + " screenshot " + ex);
        }
    }

    private int[] lastPrint;
    private boolean lastOcrLooksLikeOffer;
    private int skipped;

    /** Tiny 24×16 brightness grid of the lower screen: costs almost nothing, tells if anything changed. */
    private static int[] fingerprint(Bitmap b, int top) {
        int[] f = new int[24 * 16];
        int h = b.getHeight() - top;
        for (int y = 0; y < 16; y++) {
            for (int x = 0; x < 24; x++) {
                int c = b.getPixel(Math.min(b.getWidth() - 1, x * b.getWidth() / 24 + 2), Math.min(b.getHeight() - 1, top + y * h / 16 + 2));
                f[y * 24 + x] = ((c >> 16 & 255) + (c >> 8 & 255) + (c & 255)) / 48; // 16 brightness levels
            }
        }
        return f;
    }

    private static int changed(int[] a, int[] b) {
        int n = 0;
        for (int i = 0; i < a.length; i++) if (Math.abs(a[i] - b[i]) > 1) n++;
        return n;
    }

    /** Paints over Copiloto's own card, pill and bubble so the reader never reads its own text. */
    private void maskOwnViews(Bitmap b) {
        android.graphics.Canvas c = new android.graphics.Canvas(b);
        android.graphics.Paint black = new android.graphics.Paint();
        black.setColor(Color.BLACK);
        int[] loc = new int[2];
        for (View v : new View[]{card, pill, bubble}) {
            if (v == null || !v.isAttachedToWindow() || v.getWidth() == 0) continue;
            v.getLocationOnScreen(loc);
            c.drawRect(loc[0] - 4, loc[1] - 4, loc[0] + v.getWidth() + 4, loc[1] + v.getHeight() + 4, black);
        }
    }

    private void runOcr(Bitmap full) {
        try { maskOwnViews(full); } catch (Throwable ignored) {}
        // Skip the expensive text recognition when the lower screen looks the same as last time
        int topFp = uberOverlay ? 0 : Math.round(full.getHeight() * 0.38f);
        int[] fp = fingerprint(full, topFp);
        boolean same = lastPrint != null && changed(fp, lastPrint) < 8;
        lastPrint = fp;
        // Never skip while an offer-like screen could not be read yet: retry until it is read or gone.
        if (same && skipped < 6 && (card != null || !lastOcrLooksLikeOffer)) {
            skipped++;
            if (card != null) lastOcrOfferAt = SystemClock.uptimeMillis(); // offer still on screen
            ocrBusy = false;
            full.recycle();
            return;
        }
        skipped = 0;
        // Only the lower part of the screen: Uber's offer card (our own views are masked above).
        int top = uberOverlay ? 0 : Math.round(full.getHeight() * 0.38f);
        final Bitmap crop = Bitmap.createBitmap(full, 0, top, full.getWidth(), full.getHeight() - top);
        final int offsetY = top;
        if (recognizer == null) {
            recognizer = com.google.mlkit.vision.text.TextRecognition.getClient(
                    com.google.mlkit.vision.text.latin.TextRecognizerOptions.DEFAULT_OPTIONS);
        }
        recognizer.process(com.google.mlkit.vision.common.InputImage.fromBitmap(crop, 0))
                .addOnSuccessListener(text -> {
                    try {
                        List<Item> items = new ArrayList<>();
                        for (com.google.mlkit.vision.text.Text.TextBlock b : text.getTextBlocks()) {
                            for (com.google.mlkit.vision.text.Text.Line l : b.getLines()) {
                                Rect r = l.getBoundingBox() == null ? new Rect() : new Rect(l.getBoundingBox());
                                r.offset(0, offsetY);
                                items.add(new Item(l.getText(), r, "ocr", ""));
                            }
                        }
                        // Read top to bottom, left to right, like the card
                        items.sort((a, b) -> Math.abs(a.bounds.top - b.bounds.top) > 12
                                ? Integer.compare(a.bounds.top, b.bounds.top) : Integer.compare(a.bounds.left, b.bounds.left));
                        List<String> texts = new ArrayList<>();
                        for (Item it : items) texts.add(it.text);
                        // Reading another app's screen (Modo turno): only an Uber offer may be used or kept
                        if (!shiftReading) watchTrip(TripWatch.state(texts), texts, "ocr");
                        Offer offer = OfferParser.parse(texts);
                        String joined = String.join(" ", texts);
                        // Map bubbles ("+250 CRC") are not an offer: needs the card's own words
                        boolean offerLike = joined.contains("distancia") || joined.contains("Viaje:") || joined.matches("(?s).*\\d\\s*min\\s*[•·].*km.*");
                        // Another app's screen (a chat…) must look unmistakably like an Uber offer before any of it is kept
                        if (shiftReading) offerLike = joined.contains("de distancia") && joined.contains("Viaje");
                        if (offerLike) store.setDiag("raw", stamp() + "\n" + String.join("\n", texts));
                        lastOcrLooksLikeOffer = offer == null && offerLike;
                        if (lastOcrLooksLikeOffer && store.profile().learningMode) {
                            store.appendLearning("OCR NOT READ " + stamp() + "\n" + String.join("\n", texts));
                        }
                        store.setDiag("ocr", stamp() + " · " + items.size() + " lines · " + (offer == null ? "no offer" : "offer"));
                        traceOcr((uberOverlay ? "overlay " : "") + (offerLike ? "offer-like " : "") + (offer == null ? "no offer" : "offer ₡" + Math.round(offer.fare)));
                        lastReadTroubleAt = 0;
                        if (offer != null) {
                            lastOcrOfferAt = SystemClock.uptimeMillis();
                            // Uber's alert zones: brown address check on the same screenshot
                            for (Item it : items) {
                                if (it.text.equals(offer.pickupLoc) && brownish(full, it.bounds)) offer.uberAlertPickup = true;
                                if (it.text.equals(offer.dropoffLoc) && brownish(full, it.bounds)) offer.uberAlertDropoff = true;
                            }
                            if (!onOffer(offer, items, "ocr")) lastOcrLooksLikeOffer = true; // read again next beat
                        } else if (card != null && SystemClock.uptimeMillis() - lastOcrOfferAt > 2500) {
                            handler.removeCallbacks(hideRunnable);
                            handler.postDelayed(hideRunnable, 600);
                        }
                    } catch (Throwable t) {
                        store.setDiag("error", stamp() + " ocr " + t);
                    } finally {
                        ocrBusy = false;
                        crop.recycle();
                        full.recycle();
                    }
                })
                .addOnFailureListener(err -> {
                    ocrBusy = false;
                    lastReadTroubleAt = SystemClock.uptimeMillis();
                    store.setDiag("ocr", stamp() + " failed " + err);
                });
    }

    /** Uber shows today's real earnings ("9.507,47CRC · HOY") and whether you are online: both readable. */
    private boolean uberOffline;

    private void readUberStatus(List<Item> items) {
        for (Item it : items) {
            if (it.id.endsWith("ub__earnings_tracker_counter_content_status") && it.text.matches(".*\\d.*") && it.text.contains("CRC")) {
                store.setUberEarnedToday(Text.money(it.text));
            }
            if (it.id.endsWith("status_label_leading")) {
                String t = it.text.toLowerCase(Locale.ROOT);
                if (t.contains("desconectado") || t.contains("offline")) { uberOffline = true; statusKnown = true; }
                else if (t.contains("conectado") || t.contains("buscando") || t.contains("online")) { uberOffline = false; statusKnown = true; }
            }
            if (it.id.endsWith("go_online_button")) { uberOffline = true; statusKnown = true; }
        }
        // Count time only once Uber has actually told us its status (during a trip it keeps the last one)
        if (statusKnown) trackSession();
    }

    /** Online time for the real ₡/h: Uber's own online/offline status, saved at most every 30 s. */
    private boolean statusKnown;
    private long lastSessionMark;
    private boolean lastSessionOffline = true;

    private void trackSession() {
        long now = System.currentTimeMillis();
        if (uberOffline != lastSessionOffline || now - lastSessionMark > 30_000) {
            lastSessionMark = now;
            lastSessionOffline = uberOffline;
            try {
                if (uberOffline) store.sessionOffline(now); else store.sessionOnline(now);
            } catch (Exception ignored) {}
        }
    }

    private long lastUnreadLog;
    private int lastUnreadHash;

    /** Learning mode: also save Uber screens that look like an offer but could not be read, to fix the reader. */
    private long lastHistoryAt, lastHistoryRead;
    private int historyPillDay = -1;

    private void readHistory(List<Item> items, long now) {
        if (now - lastHistoryRead < 1500) return;
        lastHistoryRead = now;
        List<String[]> rows = new ArrayList<>();
        for (Item it : items) rows.add(new String[]{it.id, it.text});
        List<Trips.Trip> trips = Trips.parse(rows, System.currentTimeMillis());
        if (trips.isEmpty()) return;
        int fixed = store.saveTrips(trips);
        int done = 0, cancelled = 0;
        for (Trips.Trip t : trips) if (t.cancelled) cancelled++; else done++;
        store.setDiag("history", stamp() + " · " + done + " viajes, " + cancelled + " cancelados · " + fixed + " corregidos");
        int today = java.util.Calendar.getInstance().get(java.util.Calendar.DAY_OF_YEAR);
        if (historyPillDay != today) {
            historyPillDay = today;
            showPill(I18n.t(store.lang(), "history_read"), false);
        }
    }

    private static boolean noise(Item it) {
        return it.id.endsWith("map_marker_title") || it.text.startsWith(OfferParser.ICON) || it.text.matches("\\+[\\d.,]+ CRC");
    }

    /** Learning mode: one short line per screen reading, so a missed offer shows whether it was read at all. */
    private String lastOcrTrace = "";

    private final java.util.HashMap<String, Long> traceSeen = new java.util.HashMap<>();

    private void traceOcr(String what) {
        if (!store.profile().learningMode || what.equals(lastOcrTrace)) return;
        lastOcrTrace = what;
        // Asleep/offline states repeat every second while Uber is offline: write each one at most once a minute
        long now = System.currentTimeMillis();
        Long seen = traceSeen.get(what);
        if (seen != null && now - seen < 60_000) return;
        traceSeen.put(what, now);
        if (traceSeen.size() > 40) traceSeen.clear();
        store.appendLearning("READ " + stamp() + " " + what);
    }

    private void logUnreadScreen(List<Item> items, List<String> texts, long now) {
        if (now - lastUnreadLog < 4000) return;
        String all = String.join(" ", texts);
        // Map surge bubbles ("+2.000 CRC") are not offers: need the card's own words
        boolean looksLikeOffer = all.contains("de distancia") || all.contains("Viaje:");
        if (!looksLikeOffer) return;
        int h = all.hashCode();
        if (h == lastUnreadHash) return;
        Profile p = store.profile();
        if (!p.learningMode) return;
        lastUnreadLog = now;
        lastUnreadHash = h;
        StringBuilder sb = new StringBuilder("NOT READ (looks like an offer)\n");
        for (Item it : items) {
            sb.append(it.cls.replace("android.widget.", "")).append(" | ").append(it.id).append(" | ")
                    .append(it.bounds.toShortString()).append(" | ").append(it.text.replace('\n', ' ')).append('\n');
        }
        store.appendLearning(sb.toString());
    }

    private static int hourNow() { return java.util.Calendar.getInstance().get(java.util.Calendar.HOUR_OF_DAY); }

    private void collect(AccessibilityNodeInfo node, List<Item> out, int depth) {
        if (node == null || depth > 150 || out.size() > 1200) return;
        CharSequence t = node.getText();
        CharSequence d = node.getContentDescription();
        String text = null;
        if (t != null && t.length() > 0) text = t.toString();
        else if (d != null && d.length() > 0) text = (node.getChildCount() == 0 ? OfferParser.ICON : "") + d;
        if (text != null) {
            Rect r = new Rect();
            node.getBoundsInScreen(r);
            out.add(new Item(text, r, node.getClassName() == null ? "" : node.getClassName().toString(),
                    node.getViewIdResourceName() == null ? "" : node.getViewIdResourceName()));
        }
        for (int i = 0; i < node.getChildCount(); i++) collect(node.getChild(i), out, depth + 1);
    }

    // ---------------- accepted trips & daily goal ----------------
    private void checkAccepted(List<String> texts, long now) {
        if (currentRowId > 0 && offerGoneAt == 0) { offerGoneAt = now; pendingRowId = currentRowId; currentRowId = -1; }
        if (pendingRowId <= 0) return;
        if (now - offerGoneAt > ACCEPT_WINDOW_MS) { pendingRowId = -1; offerGoneAt = 0; return; }
        for (String s : texts) {
            if (ACCEPTED.matcher(s).find()) {
                store.markAccepted(pendingRowId, true);
                acceptedRowId = pendingRowId;
                acceptedTripMin = lastOfferTripMin;
                acceptedDrop = lastOfferDrop;
                rateDrop = lastOfferDrop;
                pendingRowId = -1; offerGoneAt = 0;
                Profile p = store.profile();
                if (store.goalReachedToday(p) && !store.goalNoticeShownToday()) {
                    store.setGoalNoticeShownToday();
                    vibrate(250);
                    showPill(I18n.t(p.lang, "goal_notice"), true);
                }
                return;
            }
        }
    }

    // ---------------- "¿Ya terminaste el viaje?" ----------------
    private final TripWatch tripWatch = new TripWatch();
    private int lastOfferTripMin, acceptedTripMin, lastTripState = -1;
    private String lastOfferDrop, acceptedDrop, rateDrop;
    private long acceptedRowId = -1;
    private long lastTripLog;

    private Runnable settleShow = () -> {};
    private Evaluation spokenFor;

    private void showAndSpeak(Evaluation e, Profile profile) {
        show(e);
        if (spokenFor == null || !OfferParser.sameOffer(spokenFor.offer, e.offer)) {
            spokenFor = e;
            speak(e.spoken(profile.voiceMode), profile.lang);
        }
    }

    private boolean cashWarned;

    private void watchTrip(int state, List<String> texts, String source) {
        long now = System.currentTimeMillis();
        Profile p = store.profile();
        // Learning mode keeps the text of each trip screen, so the wording can be tuned from real trips
        if (texts != null && p.learningMode && state != TripWatch.NONE && (state != lastTripState || now - lastTripLog > 60_000)) {
            lastTripLog = now;
            store.appendLearning("TRIP " + state + " via " + source + " " + stamp() + "\n" + String.join("\n", texts));
        }
        // Trip just ended: one tap to rate the drop-off. 👎 makes it your own yellow zone.
        if (state == TripWatch.DONE && lastTripState == TripWatch.IN_TRIP && rateDrop != null && !rateDrop.isEmpty()) {
            showRatePill(rateDrop, p.lang);
            rateDrop = null;
        }
        // Camino a casa learns where places really are: at the end of a trip, the GPS point is the drop-off.
        if (state == TripWatch.DONE && lastTripState == TripWatch.IN_TRIP && acceptedDrop != null && !acceptedDrop.isEmpty()
                && here != null && now - hereAt < 2 * 60_000L) {
            store.cachePoint(Text.norm(acceptedDrop), here.clone());
            store.setDiag("geo", stamp() + " aprendido: " + acceptedDrop);
            acceptedDrop = null;
        }
        // Uber's offer card no longer says "Efectivo"; the trip screen does, right after you accept.
        // Warn once per trip, while there's still time to cancel before the pickup.
        if (!cashWarned && texts != null && p.cashWarn) {
            for (String t : texts) {
                String l = t.toLowerCase(java.util.Locale.ROOT);
                if (l.contains("en efectivo") || l.contains("pays in cash") || l.contains("pagará en efectivo")) {
                    cashWarned = true;
                    try {
                        Vibrator v = (Vibrator) getSystemService(VIBRATOR_SERVICE);
                        if (v != null) v.vibrate(VibrationEffect.createWaveform(new long[]{0, 300, 150, 300}, -1));
                    } catch (Exception ignored) {}
                    showPill(I18n.t(p.lang, "cash_trip"), true);
                    store.markCash(acceptedRowId);
                    store.setDiag("cash", stamp() + " viaje en efectivo avisado");
                    break;
                }
            }
        }
        if (state != TripWatch.NONE) lastTripState = state;
        if (tripWatch.update(state, now, acceptedTripMin) && p.remindEnd) {
            try {
                Vibrator v = (Vibrator) getSystemService(VIBRATOR_SERVICE);
                if (v != null) v.vibrate(VibrationEffect.createWaveform(new long[]{0, 120, 120, 120}, -1));
            } catch (Exception ignored) {}
            showPill(I18n.t(p.lang, "remind_end_q"), true);
            store.setDiag("remind", stamp() + " recordatorio de finalizar viaje");
        }
    }

    private void vibrate(long ms) {
        try {
            Vibrator v = (Vibrator) getSystemService(VIBRATOR_SERVICE);
            if (v != null) v.vibrate(VibrationEffect.createOneShot(ms, VibrationEffect.DEFAULT_AMPLITUDE));
        } catch (Exception ignored) {}
    }

    // ---------------- Uber's alert zones: the brown address check ----------------
    /** Second, independent check: Uber paints alert-zone addresses brown/orange. Android 11+ only. */
    private void checkAlertColour(List<Item> items, Offer offer, Profile profile, boolean goal) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.R) return;
        Rect pick = null, drop = null;
        for (Item it : items) {
            if (pick == null && it.text.equals(offer.pickupLoc)) pick = it.bounds;
            else if (drop == null && it.text.equals(offer.dropoffLoc)) drop = it.bounds;
        }
        if (pick == null && drop == null) return;
        final Rect fp = pick, fd = drop;
        final String sig = offer.signature();
        try {
            takeScreenshot(Display.DEFAULT_DISPLAY, getMainExecutor(), new TakeScreenshotCallback() {
                @Override public void onSuccess(ScreenshotResult result) {
                    HardwareBuffer hb = result.getHardwareBuffer();
                    try {
                        Bitmap hw = Bitmap.wrapHardwareBuffer(hb, result.getColorSpace());
                        if (hw == null) return;
                        Bitmap bmp = hw.copy(Bitmap.Config.ARGB_8888, false);
                        boolean ap = fp != null && brownish(bmp, fp);
                        boolean ad = fd != null && brownish(bmp, fd);
                        bmp.recycle();
                        if (profile.learningMode) store.appendLearning("colour check: pickup=" + ap + " dropoff=" + ad);
                        if ((ap && !offer.uberAlertPickup) || (ad && !offer.uberAlertDropoff)) {
                            offer.uberAlertPickup |= ap;
                            offer.uberAlertDropoff |= ad;
                            if (sig.equals(lastSignature) && card != null) {
                                Evaluation e = Evaluation.of(offer, profile, store.zones(), hourNow(), goal, topBar);
                                current = e;
                                show(e);
                                speak(e.spoken(profile.voiceMode), profile.lang);
                            }
                        }
                    } catch (Exception ignored) {
                    } finally {
                        hb.close();
                    }
                }

                @Override public void onFailure(int errorCode) {}
            });
        } catch (Exception ignored) {}
    }

    /** Counts saturated brown/orange pixels inside the address box. Normal text is grey/black/white. */
    private static boolean brownish(Bitmap bmp, Rect r) {
        int x0 = Math.max(0, r.left), y0 = Math.max(0, r.top);
        int x1 = Math.min(bmp.getWidth(), r.right), y1 = Math.min(bmp.getHeight(), r.bottom);
        if (x1 <= x0 || y1 <= y0) return false;
        float[] hsv = new float[3];
        int hits = 0;
        for (int y = y0; y < y1; y += 2) {
            for (int x = x0; x < x1; x += 2) {
                Color.colorToHSV(bmp.getPixel(x, y), hsv);
                if (hsv[0] >= 15 && hsv[0] <= 50 && hsv[1] >= 0.35f && hsv[2] >= 0.25f && hsv[2] <= 0.9f) hits++;
            }
        }
        return hits >= 12;
    }

    private static String dump(List<Item> items, Offer o) {
        StringBuilder sb = new StringBuilder();
        sb.append(new java.text.SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.US).format(new java.util.Date()))
                .append(" alertPickup=").append(o.uberAlertPickup).append(" alertDropoff=").append(o.uberAlertDropoff).append('\n');
        for (Item it : items) {
            sb.append(it.cls.replace("android.widget.", "")).append(" | ").append(it.id).append(" | ")
                    .append(it.bounds.toShortString()).append(" | ").append(it.text.replace('\n', ' ')).append('\n');
        }
        return sb.toString();
    }

    // ---------------- Camino a casa: GPS only while commute mode is on ----------------
    private android.location.LocationManager lm;
    private android.location.LocationListener locListener;
    private volatile double[] here;
    private volatile long hereAt;

    private boolean hasLocationPermission() {
        return checkSelfPermission(android.Manifest.permission.ACCESS_FINE_LOCATION) == android.content.pm.PackageManager.PERMISSION_GRANTED
                || checkSelfPermission(android.Manifest.permission.ACCESS_COARSE_LOCATION) == android.content.pm.PackageManager.PERMISSION_GRANTED;
    }

    private void locationWatch(Profile p) {
        boolean want = Commute.active(p, java.util.Calendar.getInstance()) && hasLocationPermission();
        if (want && locListener == null) startLocation();
        else if (!want && locListener != null) stopLocation();
    }

    @SuppressWarnings("MissingPermission")
    private void startLocation() {
        try {
            if (lm == null) lm = (android.location.LocationManager) getSystemService(LOCATION_SERVICE);
            if (lm == null) return;
            locListener = loc -> { here = new double[]{loc.getLatitude(), loc.getLongitude()}; hereAt = System.currentTimeMillis(); };
            for (String prov : new String[]{android.location.LocationManager.GPS_PROVIDER, android.location.LocationManager.NETWORK_PROVIDER}) {
                if (!lm.isProviderEnabled(prov)) continue;
                lm.requestLocationUpdates(prov, 20_000L, 50f, locListener, Looper.getMainLooper());
                android.location.Location last = lm.getLastKnownLocation(prov);
                if (last != null && System.currentTimeMillis() - last.getTime() < 3 * 60_000L && (here == null || last.getTime() > hereAt)) {
                    here = new double[]{last.getLatitude(), last.getLongitude()}; hereAt = last.getTime();
                }
            }
            store.setDiag("gps", stamp() + " encendido (camino a casa)");
        } catch (Exception ex) { locListener = null; store.setDiag("gps", stamp() + " error: " + ex.getMessage()); }
    }

    private void stopLocation() {
        if (lm != null && locListener != null) {
            try { lm.removeUpdates(locListener); } catch (Exception ignored) {}
            store.setDiag("gps", stamp() + " apagado");
        }
        locListener = null;
    }

    private void computeCommute(Evaluation e, Profile p) {
        if (e.offer.dropoffLoc.isEmpty()) return;
        final String sig = e.offer.signature();
        final double[] pos = here != null && System.currentTimeMillis() - hereAt < 3 * 60_000L ? here.clone() : null;
        new Thread(() -> {
            try {
                double[] home = {p.homeLat, p.homeLng};
                double[] pick = pos == null ? Geo.point(this, store, e.offer.pickupLoc) : null;
                double[] drop = Geo.point(this, store, e.offer.dropoffLoc);
                java.util.Calendar cal = java.util.Calendar.getInstance();
                int now = cal.get(java.util.Calendar.HOUR_OF_DAY) * 60 + cal.get(java.util.Calendar.MINUTE);
                Commute.Result r = Commute.of(pos, pick, drop, home, e.offer.totalMin, e.net, now,
                        Commute.sunsetMin(cal, p.homeLat, p.homeLng), p, store.commuteKmh());
                if (r == null) return;
                handler.post(() -> {
                    if (current == e && sig.equals(lastSignature) && card != null) {
                        e.applyCommute(r);
                        show(e);
                        store.setDiag("commute", stamp() + " " + r.kind + " +" + r.extraMin + " min · llega " + Commute.clock(r.arriveMin)
                                + (r.approx ? " (sin GPS)" : ""));
                    }
                });
            } catch (Exception ignored) {}
        }).start();
    }

    // ---------------- closer to / further from home ----------------
    private void computeHomeDelta(Evaluation e, Profile p) {
        String home = Geo.homePlace(p);
        if (home == null || e.offer.pickupLoc.isEmpty() || e.offer.dropoffLoc.isEmpty()) return;
        final String sig = e.offer.signature();
        new Thread(() -> {
            double[] h = Geo.point(this, store, home);
            double[] a = Geo.point(this, store, e.offer.pickupLoc);
            double[] b = Geo.point(this, store, e.offer.dropoffLoc);
            if (h == null || a == null || b == null) return;
            double delta = Geo.km(a, h) - Geo.km(b, h);
            handler.post(() -> {
                if (current == e && sig.equals(lastSignature) && card != null) {
                    e.setHomeDelta(delta);
                    show(e);
                }
            });
        }).start();
    }

    // ---------------- compact card ----------------
    private int dp(float v) {
        return Math.round(TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, v, getResources().getDisplayMetrics()));
    }

    private TextView text(String s, float sp, int color, boolean bold) {
        TextView tv = new TextView(this);
        tv.setText(s);
        tv.setTextColor(color);
        tv.setTextSize(TypedValue.COMPLEX_UNIT_SP, sp);
        tv.setTypeface(Typeface.create(bold ? "sans-serif-medium" : "sans-serif", Typeface.NORMAL));
        return tv;
    }

    private ImageView icon(int res, int color, int sizeDp) {
        ImageView iv = new ImageView(this);
        iv.setImageResource(res);
        iv.setImageTintList(ColorStateList.valueOf(color));
        iv.setLayoutParams(new LinearLayout.LayoutParams(dp(sizeDp), dp(sizeDp)));
        return iv;
    }

    private GradientDrawable shape(int color, float radius) {
        GradientDrawable g = new GradientDrawable();
        g.setColor(color);
        g.setCornerRadius(dp(radius));
        return g;
    }

    private WindowManager.LayoutParams overlayParams() {
        WindowManager.LayoutParams lp = new WindowManager.LayoutParams(
                WindowManager.LayoutParams.MATCH_PARENT, WindowManager.LayoutParams.WRAP_CONTENT,
                WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE | WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE
                        | WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
                PixelFormat.TRANSLUCENT);
        lp.gravity = Gravity.TOP;
        lp.y = dp(36);
        lp.horizontalMargin = 0.03f;
        return lp;
    }

    private void show(Evaluation e) {
        removeCard();
        boolean danger = Evaluation.RISK_DANGER.equals(e.risk);
        boolean excellent = Evaluation.EXCELLENT.equals(e.verdict) && !danger;
        boolean homeMode = e.headingHome && e.homeDeltaKm != null && e.homeDeltaKm >= 0.5 && e.isGoodOrBetter();
        // Semáforo vivo: one colour family per verdict. Red is only for what you shouldn't take.
        int accent = danger ? RED : excellent ? MINT : Evaluation.GOOD.equals(e.verdict) ? MINT
                : Evaluation.MARGINAL.equals(e.verdict) ? AMBER : BROWN;
        Offer o = e.offer;

        LinearLayout inner = new LinearLayout(this);
        inner.setOrientation(LinearLayout.VERTICAL);
        GradientDrawable bg = shape(GLASS, excellent ? 18 : 20);
        if (!excellent) bg.setStroke(dp(2), Evaluation.RISK_CAUTION.equals(e.risk) && !danger ? AMBER : accent);
        inner.setBackground(bg);

        // ---- header: verdict word (or the red reason), TOP pill, what you keep ----
        LinearLayout head = new LinearLayout(this);
        head.setGravity(Gravity.CENTER_VERTICAL);
        head.setPadding(dp(14), dp(10), dp(14), danger ? dp(10) : dp(2));
        if (danger) {
            GradientDrawable hb = new GradientDrawable();
            hb.setColor(RED);
            float r = dp(18);
            hb.setCornerRadii(new float[]{r, r, r, r, 0, 0, 0, 0});
            head.setBackground(hb);
            boolean cash = o.cash && !e.riskLines.isEmpty() && e.riskLines.get(0).contains("💵");
            head.addView(icon(e.commuteRed() ? R.drawable.ic_moon : cash ? R.drawable.ic_cash_off : R.drawable.ic_alert, Color.WHITE, 20));
        }
        String word = danger ? (e.riskLines.isEmpty() ? e.verdictWord() : e.riskLines.get(0).replace("💵 ", ""))
                : homeMode ? I18n.t(e.lang, "heading_off").toUpperCase(Locale.ROOT) : e.verdictWord();
        TextView w = text(word, danger ? 15 : 14, danger ? Color.WHITE : accent, true);
        w.setLetterSpacing(danger ? 0f : 0.04f);
        w.setMaxLines(2);
        w.setPadding(danger ? dp(8) : 0, 0, dp(6), 0);
        if (excellent) {
            w.getPaint().setShader(new android.graphics.LinearGradient(0, 0, dp(110), 0, RAINBOW, null, android.graphics.Shader.TileMode.CLAMP));
        }
        LinearLayout wordBox = new LinearLayout(this);
        wordBox.setGravity(Gravity.CENTER_VERTICAL);
        wordBox.addView(w);
        if (e.top && !danger) wordBox.addView(topPill(e.lang));
        head.addView(wordBox, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
        inner.addView(head);

        LinearLayout body = new LinearLayout(this);
        body.setOrientation(LinearLayout.VERTICAL);
        body.setPadding(dp(14), dp(danger ? 10 : 4), dp(14), dp(14));
        inner.addView(body);

        if (danger) {
            for (int i = 1; i < e.riskLines.size() && i < 3; i++) body.addView(text("⚠ " + e.riskLines.get(i), 13, RED, true));
        }
        // ---- big number: real money you keep from THIS trip (₡/h only decides the colour) ----
        LinearLayout row = new LinearLayout(this);
        row.setGravity(Gravity.BOTTOM);
        // Rounded DOWN to the hundred: easy to read at a glance, and never promises more than you get
        double shown = e.net >= 0 ? Math.floor(e.net / 100) * 100 : -Math.ceil(-e.net / 100) * 100;
        TextView big = text(Text.crc(shown), 30, TXT, true);
        row.addView(big);
        TextView ph = text(" " + I18n.t(e.lang, "kept"), 30, TXT, true);
        ph.setSingleLine(true);
        row.addView(ph);
        body.addView(row);
        // Time and distance on their own line, so the big amount always fits
        body.addView(text(o.totalMin + " min · " + Math.round(o.totalKm) + " km", 16, SUB, false));
        String side = e.sideNote();
        // Only a reason worth reading while driving (a limit you set, closer/further from home), never surge info
        boolean bad = Evaluation.BAD.equals(e.verdict) || Evaluation.MARGINAL.equals(e.verdict);
        if (side != null && !side.isEmpty() && e.commuteLine == null && (bad || e.homeDeltaKm != null) && !side.contains("surge") && !side.contains("dinámica") && !side.contains("dinâmica")) {
            int c = homeMode ? MINT : (e.homeDeltaKm != null && e.homeDeltaKm <= -0.5) ? AMBER : SUB;
            TextView sn = text(side, 13, c, false);
            sn.setPadding(0, dp(2), 0, 0);
            body.addView(sn);
        }

        if (e.commuteLine != null) {
            String k = e.commute.kind;
            int cc = danger ? RED : Commute.ON_WAY.equals(k) || Commute.OK.equals(k) ? MINT : Commute.DETOUR.equals(k) ? AMBER : BROWN;
            LinearLayout cr = new LinearLayout(this);
            cr.setGravity(Gravity.CENTER_VERTICAL);
            cr.setPadding(dp(8), dp(5), dp(10), dp(5));
            cr.setBackground(shape((cc & 0x00FFFFFF) | 0x24000000, 9));
            cr.addView(icon(R.drawable.ic_house, cc, 14));
            TextView ct = text(e.commuteLine, 13, cc, true);
            ct.setPadding(dp(6), 0, 0, 0);
            cr.addView(ct);
            LinearLayout.LayoutParams clp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            clp.topMargin = dp(8);
            body.addView(cr, clp);
        }
        routeBlock(body, e, false);
        if (e.checkDestination && !danger) {
            LinearLayout cd = new LinearLayout(this);
            cd.setGravity(Gravity.CENTER_VERTICAL);
            cd.setPadding(0, dp(8), 0, 0);
            cd.addView(icon(R.drawable.ic_info, AMBER, 14));
            TextView ct = text(I18n.t(e.lang, "check_dest"), 13, AMBER, true);
            ct.setPadding(dp(6), 0, 0, 0);
            cd.addView(ct);
            body.addView(cd);
        }
        // Rider line
        boolean riderFlag = Evaluation.RISK_CAUTION.equals(e.risk);
        LinearLayout rider = new LinearLayout(this);
        rider.setGravity(Gravity.CENTER_VERTICAL);
        rider.setPadding(0, dp(8), 0, 0);
        rider.addView(icon(R.drawable.ic_star, riderFlag ? AMBER : SUB, 13));
        TextView rt = text(riderFlag && !e.riskLines.isEmpty() ? e.riskLines.get(0) : e.riderLine(), 12, riderFlag ? AMBER : SUB, false);
        rt.setPadding(dp(6), 0, 0, 0);
        rider.addView(rt);
        body.addView(rider);

        View root = inner;
        if (excellent) {
            FrameLayout frame = new FrameLayout(this);
            GradientDrawable rainbow = new GradientDrawable(GradientDrawable.Orientation.TL_BR, RAINBOW);
            rainbow.setCornerRadius(dp(20));
            frame.setBackground(rainbow);
            frame.setPadding(dp(2), dp(2), dp(2), dp(2));
            frame.addView(inner);
            root = frame;
        }
        card = root;
        WindowManager.LayoutParams lp = overlayParams();
        int docked = dockedY(root);
        if (docked >= 0) lp.y = docked;
        try { wm.addView(card, lp); } catch (Exception ex) { card = null; }
        updateBubble(bubble != null);
    }

    /** Sits the card just above Uber's own offer card, so the eyes stay in one place. -1 = keep at the top. */
    private int dockedY(View v) {
        if (anchorTop <= 0) return -1;
        int screenW = getResources().getDisplayMetrics().widthPixels;
        v.measure(View.MeasureSpec.makeMeasureSpec(Math.round(screenW * 0.94f), View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED));
        int y = anchorTop - v.getMeasuredHeight() - dp(10); // small gap above Uber's card
        return y < dp(36) ? -1 : y;
    }

    // ---------------- status bubble: shows Copiloto is reading while Uber is open ----------------
    private View bubble;
    private ImageView bubbleIcon;
    private int bubbleColor;
    private long lastReadTroubleAt;

    private void updateBubble(boolean uberVisible) {
        if (wm == null) return;
        boolean want = uberVisible && card == null && store.profile().showBubble;
        if (!want) {
            if (bubble != null) { try { wm.removeView(bubble); } catch (Exception ignored) {} bubble = null; }
            return;
        }
        boolean trouble = lastReadTroubleAt > 0 && SystemClock.uptimeMillis() - lastReadTroubleAt < 10000;
        int color = store.paused() || uberOffline ? SUB : trouble ? AMBER : MINT;
        if (bubble != null) {
            if (color != bubbleColor) {
                bubbleColor = color;
                bubbleIcon.setColorFilter(color);
                ((GradientDrawable) bubble.getBackground()).setStroke(dp(1.5f), (color & 0x00FFFFFF) | 0x99000000);
            }
            return;
        }
        FrameLayout box = new FrameLayout(this);
        GradientDrawable g = shape(GLASS, 17);
        g.setStroke(dp(1.5f), (color & 0x00FFFFFF) | 0x99000000);
        box.setBackground(g);
        ImageView iv = new ImageView(this);
        iv.setImageResource(R.drawable.ic_shield);
        iv.setColorFilter(color);
        box.addView(iv, new FrameLayout.LayoutParams(dp(18), dp(18), Gravity.CENTER));
        box.setAlpha(0.9f);
        WindowManager.LayoutParams lp = overlayParams();
        lp.width = dp(34);
        lp.height = dp(34);
        lp.horizontalMargin = 0;
        lp.gravity = Gravity.TOP | Gravity.END;
        lp.x = dp(6);
        lp.y = Math.round(getResources().getDisplayMetrics().heightPixels * 0.24f);
        // The bubble is the one touchable thing Copiloto puts on screen: small, at the edge, never over Uber's buttons
        lp.flags &= ~WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE;
        lp.width = dp(42); lp.height = dp(42);
        box.setOnClickListener(v -> toggleQuickPanel());
        try { wm.addView(box, lp); bubble = box; bubbleIcon = iv; bubbleColor = color; } catch (Exception ignored) {}
    }

    // ---------------- Quick panel: tap the bubble for one-tap switches ----------------
    private View quickPanel;
    private final Runnable closeQuick = this::closeQuickPanel;

    private void closeQuickPanel() {
        if (quickPanel != null && wm != null) { try { wm.removeView(quickPanel); } catch (Exception ignored) {} }
        quickPanel = null;
    }

    private void toggleQuickPanel() {
        if (quickPanel != null) { closeQuickPanel(); return; }
        Profile p = store.profile();
        String lang = p.lang;
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(dp(12), dp(10), dp(12), dp(10));
        GradientDrawable g = shape(0xF70F1626, 18);
        g.setStroke(dp(1), 0xFF27365A);
        box.setBackground(g);
        quickRow(box, R.drawable.ic_house, I18n.t(lang, "q_heading"), store.headingHomeNow(),
                on -> store.setHeadingHomeNow(on));
        quickRow(box, R.drawable.ic_moon, I18n.t(lang, p.homeLat != 0 ? "q_commute" : "q_commute_nohome"), p.commute && p.homeLat != 0,
                on -> { Profile q = store.profile(); if (q.homeLat == 0) return; q.commute = on; store.saveProfile(q); });
        quickRow(box, R.drawable.ic_cash_off, I18n.t(lang, "q_cash"), p.cashWarn,
                on -> { Profile q = store.profile(); q.cashWarn = on; store.saveProfile(q); });
        quickRow(box, R.drawable.ic_alert, I18n.t(lang, "q_pause"), store.paused(),
                on -> { store.setPaused(on); if (on) removeCard(); updateBubble(true); });
        WindowManager.LayoutParams lp = overlayParams();
        lp.flags &= ~WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE;
        lp.flags |= WindowManager.LayoutParams.FLAG_WATCH_OUTSIDE_TOUCH;
        lp.width = dp(250);
        lp.horizontalMargin = 0;
        lp.gravity = Gravity.TOP | Gravity.END;
        lp.x = dp(52);
        lp.y = Math.round(getResources().getDisplayMetrics().heightPixels * 0.24f) - dp(8);
        box.setOnTouchListener((v, ev) -> {
            if (ev.getAction() == android.view.MotionEvent.ACTION_OUTSIDE) { closeQuickPanel(); return true; }
            return false;
        });
        try { wm.addView(box, lp); quickPanel = box; } catch (Exception ignored) {}
        handler.removeCallbacks(closeQuick);
        handler.postDelayed(closeQuick, 8000);
    }

    private void quickRow(LinearLayout box, int res, String label, boolean on, java.util.function.Consumer<Boolean> set) {
        LinearLayout r = new LinearLayout(this);
        r.setGravity(Gravity.CENTER_VERTICAL);
        r.setPadding(0, dp(7), 0, dp(7));
        r.addView(icon(res, on ? MINT : SUB, 18));
        TextView tv = text(label, 14, TXT, true);
        tv.setPadding(dp(10), 0, dp(8), 0);
        r.addView(tv, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
        TextView st = text(on ? "ON" : "OFF", 12, on ? 0xFF0B0C10 : SUB, true);
        st.setPadding(dp(10), dp(4), dp(10), dp(4));
        st.setBackground(shape(on ? MINT : 0xFF1C2740, 999));
        r.addView(st);
        r.setOnClickListener(v -> {
            boolean now = !"ON".contentEquals(st.getText());
            set.accept(now);
            st.setText(now ? "ON" : "OFF");
            st.setTextColor(now ? 0xFF0B0C10 : SUB);
            st.setBackground(shape(now ? MINT : 0xFF1C2740, 999));
            ((ImageView) r.getChildAt(0)).setColorFilter(now ? MINT : SUB);
            handler.removeCallbacks(closeQuick);
            handler.postDelayed(closeQuick, 6000);
        });
        box.addView(r);
    }

    /**
     * Where the trip starts and ends, in bold so it reads at a glance. A flagged end is amber (caution) or red
     * (danger) with an alert icon; on the red card everything is white.
     */
    private void routeBlock(LinearLayout inner, Evaluation e, boolean onRed) {
        Offer o = e.offer;
        String from = Evaluation.place(o.pickupLoc), to = Evaluation.place(o.dropoffLoc);
        if (from.isEmpty() && to.isEmpty()) return;
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(0, dp(12), 0, 0);
        if (!from.isEmpty()) box.addView(routeLine(from, o.pickupMin > 0 ? o.pickupMin + " min" : "", e.pickupLevel, false, onRed));
        if (!to.isEmpty()) box.addView(routeLine(to, o.tripMin > 0 ? o.tripMin + " min" : "", e.dropoffLevel, true, onRed));
        inner.addView(box);
    }

    private View routeLine(String place, String time, String level, boolean dropoff, boolean onRed) {
        boolean flagged = !Evaluation.RISK_NONE.equals(level);
        int color = onRed ? Color.WHITE : Evaluation.RISK_DANGER.equals(level) ? ROSE : flagged ? AMBER : TXT;
        LinearLayout r = new LinearLayout(this);
        r.setGravity(Gravity.CENTER_VERTICAL);
        r.setPadding(0, dp(3), 0, dp(3));
        if (flagged) {
            r.addView(icon(R.drawable.ic_alert, color, 16));
        } else {
            // Pickup: hollow dot. Destination: solid square, like Uber's own route line
            View mark = new View(this);
            GradientDrawable g = new GradientDrawable();
            if (dropoff) { g.setColor(SUB); g.setCornerRadius(dp(2)); }
            else { g.setColor(0x00000000); g.setStroke(dp(2), SUB); g.setCornerRadius(dp(5)); }
            mark.setBackground(g);
            LinearLayout.LayoutParams mp = new LinearLayout.LayoutParams(dp(10), dp(10));
            mp.leftMargin = dp(3);
            mp.rightMargin = dp(3);
            r.addView(mark, mp);
        }
        TextView t = text((dropoff ? "→ " : "") + place, 15, color, true);
        t.setPadding(dp(8), 0, dp(8), 0);
        t.setMaxLines(1);
        t.setEllipsize(android.text.TextUtils.TruncateAt.END);
        r.addView(t, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
        if (!time.isEmpty()) {
            TextView tm = text(time, 12, onRed ? Color.WHITE : SUB, false);
            if (onRed) tm.setAlpha(0.8f);
            r.addView(tm);
        }
        return r;
    }

    /** Gold "TOP" tag: a good deal by market standards, whatever the driver's settings. */
    private View topPill(String lang) {
        TextView tv = text("★ " + I18n.t(lang, "top"), 9, Color.WHITE, true);
        tv.setLetterSpacing(0.06f);
        tv.setSingleLine(true);
        tv.setPadding(dp(6), dp(2), dp(6), dp(2));
        tv.setBackground(shape(LILAC, 999));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.leftMargin = dp(4);
        tv.setLayoutParams(lp);
        return tv;
    }

    /** Progress bar: the white mark is the hourly goal (at 50%); a full bar is twice the goal. */
    private View goalBar(Evaluation e, boolean excellent, int color) {
        FrameLayout box = new FrameLayout(this);
        LinearLayout.LayoutParams bp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(14));
        bp.topMargin = dp(9);
        box.setLayoutParams(bp);

        LinearLayout track = new LinearLayout(this);
        track.setBackground(shape(TRACK, 4));
        FrameLayout.LayoutParams tp = new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(8), Gravity.CENTER_VERTICAL);
        box.addView(track, tp);
        float f = (float) e.barFraction();
        View fill = new View(this);
        GradientDrawable g = excellent ? new GradientDrawable(GradientDrawable.Orientation.LEFT_RIGHT, RAINBOW) : new GradientDrawable();
        if (!excellent) g.setColor(color);
        g.setCornerRadius(dp(4));
        fill.setBackground(g);
        track.addView(fill, new LinearLayout.LayoutParams(0, dp(8), f));
        track.addView(new View(this), new LinearLayout.LayoutParams(0, dp(8), 1f - f));

        View mark = new View(this);
        mark.setBackground(shape(TXT, 1));
        box.addView(mark, new FrameLayout.LayoutParams(dp(2), dp(14), Gravity.CENTER));
        return box;
    }

    // ---------------- "Copiloto on" pill / notices ----------------
    private long lastUberSeen;
    private View pill;
    private final Runnable hidePill = () -> {
        if (pill != null) { try { wm.removeView(pill); } catch (Exception ignored) {} pill = null; }
    };

    private void maybeShowPill(AccessibilityEvent event) {
        CharSequence pkg = event.getPackageName();
        if (pkg == null || !UBER_DRIVER.contentEquals(pkg)) return;
        long now = SystemClock.uptimeMillis();
        boolean fresh = lastUberSeen == 0 || now - lastUberSeen > 5 * 60 * 1000L;
        lastUberSeen = now;
        if (fresh) showPill(I18n.t(store.lang(), "pill"), false);
    }

    private View ratePill;

    private void showRatePill(String drop, String lang) {
        if (wm == null) return;
        if (ratePill != null) { try { wm.removeView(ratePill); } catch (Exception ignored) {} ratePill = null; }
        LinearLayout box = new LinearLayout(this);
        box.setGravity(Gravity.CENTER_VERTICAL);
        box.setPadding(dp(14), dp(10), dp(10), dp(10));
        GradientDrawable g = shape(0xF70F1626, 18);
        g.setStroke(dp(1), 0xFF27365A);
        box.setBackground(g);
        TextView q = text(I18n.t(lang, "rate_q", Evaluation.place(drop)), 14, TXT, true);
        q.setMaxLines(2);
        box.addView(q, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
        Runnable close = () -> { if (ratePill != null) { try { wm.removeView(ratePill); } catch (Exception ignored) {} ratePill = null; } };
        for (String face : new String[]{"👍", "👎"}) {
            TextView b = text(face, 22, TXT, false);
            b.setPadding(dp(12), dp(4), dp(12), dp(4));
            b.setBackground(shape(0xFF1C2740, 12));
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            lp.leftMargin = dp(8);
            box.addView(b, lp);
            b.setOnClickListener(v -> {
                if ("👎".equals(face)) { store.addThumbsDownZone(drop); showPill(I18n.t(lang, "rate_saved"), false); }
                close.run();
            });
        }
        WindowManager.LayoutParams lp = overlayParams();
        lp.flags &= ~WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE;
        lp.gravity = Gravity.TOP | Gravity.CENTER_HORIZONTAL;
        lp.y = dp(70);
        try { wm.addView(box, lp); ratePill = box; } catch (Exception ignored) {}
        handler.postDelayed(close, 15_000);
    }

    private void showPill(String message, boolean longer) {
        if (wm == null) return;
        hidePill.run();
        handler.removeCallbacks(hidePill);
        LinearLayout box = new LinearLayout(this);
        box.setGravity(Gravity.CENTER_VERTICAL);
        box.setPadding(dp(16), dp(8), dp(16), dp(8));
        GradientDrawable g = shape(GLASS, 20);
        g.setStroke(dp(1), 0x992BD4A4);
        box.setBackground(g);
        View dot = new View(this);
        dot.setBackground(shape(MINT, 4));
        box.addView(dot, new LinearLayout.LayoutParams(dp(8), dp(8)));
        TextView tv = text(message, 14, TXT, true);
        tv.setPadding(dp(8), 0, 0, 0);
        box.addView(tv);
        WindowManager.LayoutParams lp = overlayParams();
        lp.width = WindowManager.LayoutParams.WRAP_CONTENT;
        lp.horizontalMargin = 0;
        lp.gravity = Gravity.TOP | Gravity.CENTER_HORIZONTAL;
        try { wm.addView(box, lp); pill = box; handler.postDelayed(hidePill, longer ? 4000 : 2500); } catch (Exception ignored) {}
    }

    // ---------------- optional voice (OFF unless the driver turns it on) ----------------
    private TextToSpeech tts;
    private boolean ttsReady;
    private String pendingSpeech, pendingLang = I18n.ES, ttsLang = "";

    private static Locale localeFor(String lang) {
        if (I18n.EN.equals(lang)) return Locale.US;
        if (I18n.PT.equals(lang)) return new Locale("pt", "BR");
        return new Locale("es", "MX");
    }

    private void applyLang(String lang) {
        if (!ttsReady || lang.equals(ttsLang)) return;
        int r = tts.setLanguage(localeFor(lang));
        if ((r == TextToSpeech.LANG_MISSING_DATA || r == TextToSpeech.LANG_NOT_SUPPORTED) && I18n.ES.equals(lang)) {
            tts.setLanguage(new Locale("es"));
        }
        ttsLang = lang;
    }

    private void speak(String text, String lang) {
        if (text == null || text.isEmpty()) return;
        if (tts == null) {
            pendingSpeech = text;
            pendingLang = lang;
            tts = new TextToSpeech(this, status -> {
                ttsReady = status == TextToSpeech.SUCCESS;
                if (ttsReady) {
                    tts.setAudioAttributes(new AudioAttributes.Builder()
                            .setUsage(AudioAttributes.USAGE_ASSISTANCE_NAVIGATION_GUIDANCE)
                            .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH).build());
                    applyLang(pendingLang);
                    if (pendingSpeech != null) tts.speak(pendingSpeech, TextToSpeech.QUEUE_FLUSH, null, "offer");
                    pendingSpeech = null;
                }
            });
            return;
        }
        if (ttsReady) {
            applyLang(lang);
            tts.speak(text, TextToSpeech.QUEUE_FLUSH, null, "offer");
        }
    }

    // ---------------- lifecycle ----------------
    private void removeCard() {
        if (card != null) {
            try { wm.removeView(card); } catch (Exception ignored) {}
            card = null;
        }
    }

    /** Offer left the screen: remove the card and forget it, so a new offer is evaluated fresh. */
    private void hide() {
        removeCard();
        lastSignature = "";
        current = null;
        anchorTop = -1;
        try { updateBubble(uberOnScreen()); } catch (Throwable ignored) {}
    }

    @Override public void onInterrupt() { hide(); }

    @Override public void onDestroy() {
        stopLocation();
        handler.removeCallbacks(ocrTick);
        instance = null;
        hide();
        hidePill.run();
        if (bubble != null) { try { wm.removeView(bubble); } catch (Exception ignored) {} bubble = null; }
        if (tts != null) tts.shutdown();
        if (recognizer != null) recognizer.close();
        super.onDestroy();
    }
}
