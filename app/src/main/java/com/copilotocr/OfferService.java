package com.copilotocr;

import android.accessibilityservice.AccessibilityService;
import android.graphics.Color;
import android.graphics.PixelFormat;
import android.media.AudioAttributes;
import android.speech.tts.TextToSpeech;
import android.graphics.drawable.GradientDrawable;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.WindowManager;
import android.view.accessibility.AccessibilityEvent;
import android.view.accessibility.AccessibilityNodeInfo;
import android.view.accessibility.AccessibilityWindowInfo;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.util.ArrayList;
import java.util.List;

/**
 * Reads the Uber Driver offer card through Android's accessibility service and shows a
 * verdict card at the top of the screen. It only READS: it never taps, accepts or declines,
 * and the overlay is not touchable, so it can't block Uber's buttons.
 */
public class OfferService extends AccessibilityService {
    static final String UBER_DRIVER = "com.ubercab.driver";
    private static final long MIN_INTERVAL_MS = 250, HIDE_AFTER_MS = 1500;

    private WindowManager wm;
    private LinearLayout card;
    private Store store;
    private final Handler handler = new Handler(Looper.getMainLooper());
    private String lastSignature = "";
    private long lastRun;
    private final Runnable hideRunnable = this::hide;

    @Override protected void onServiceConnected() {
        wm = (WindowManager) getSystemService(WINDOW_SERVICE);
        store = new Store(this);
        KeepAlive.scheduleWatchdog(this);
    }

    @Override public void onAccessibilityEvent(AccessibilityEvent event) {
        if (event != null) maybeShowPill(event);
        long now = SystemClock.uptimeMillis();
        if (now - lastRun < MIN_INTERVAL_MS) return;
        lastRun = now;

        List<String> texts = new ArrayList<>();
        try {
            List<AccessibilityWindowInfo> windows = getWindows();
            if (windows != null) {
                for (AccessibilityWindowInfo w : windows) {
                    AccessibilityNodeInfo root = w.getRoot();
                    if (root != null && root.getPackageName() != null
                            && UBER_DRIVER.contentEquals(root.getPackageName())) collect(root, texts, 0);
                }
            }
            if (texts.isEmpty()) {
                AccessibilityNodeInfo root = getRootInActiveWindow();
                if (root != null && root.getPackageName() != null
                        && UBER_DRIVER.contentEquals(root.getPackageName())) collect(root, texts, 0);
            }
        } catch (Exception ignored) {}

        Offer offer = OfferParser.parse(texts);
        if (offer == null) {
            if (card != null) { handler.removeCallbacks(hideRunnable); handler.postDelayed(hideRunnable, HIDE_AFTER_MS); }
            return;
        }
        handler.removeCallbacks(hideRunnable);
        if (offer.signature().equals(lastSignature) && card != null) return;
        lastSignature = offer.signature();

        Profile profile = store.profile();
        Evaluation e = Evaluation.of(offer, profile, store.zones());
        show(e);
        speak(e.spoken(profile.voiceMode), profile.lang);
        try { store.log(e); } catch (Exception ignored) {}
    }

    // ---------------- optional voice (OFF unless the driver turns it on) ----------------
    private TextToSpeech tts;
    private boolean ttsReady;
    private String pendingSpeech, pendingLang = I18n.ES;

    private String ttsLang = "";

    private static java.util.Locale localeFor(String lang) {
        if (I18n.EN.equals(lang)) return java.util.Locale.US;
        if (I18n.PT.equals(lang)) return new java.util.Locale("pt", "BR");
        return new java.util.Locale("es", "MX"); // widely installed Latin American Spanish voice
    }

    private void applyLang(String lang) {
        if (!ttsReady || lang.equals(ttsLang)) return;
        int r = tts.setLanguage(localeFor(lang));
        if (r == TextToSpeech.LANG_MISSING_DATA || r == TextToSpeech.LANG_NOT_SUPPORTED) {
            if (I18n.ES.equals(lang)) tts.setLanguage(new java.util.Locale("es"));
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

    private void collect(AccessibilityNodeInfo node, List<String> out, int depth) {
        if (node == null || depth > 40 || out.size() > 400) return;
        CharSequence t = node.getText();
        if (t != null && t.length() > 0) out.add(t.toString());
        else {
            CharSequence d = node.getContentDescription();
            if (d != null && d.length() > 0) out.add(d.toString());
        }
        for (int i = 0; i < node.getChildCount(); i++) collect(node.getChild(i), out, depth + 1);
    }

    // ---------------- overlay ----------------
    private int dp(float v) {
        return Math.round(TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, v, getResources().getDisplayMetrics()));
    }

    private static final int TXT = 0xFFF2F3F5, SUB = 0xFFB4BAC2, MINT = 0xFF3DDC97, AMBER = 0xFFF5B84B,
            ROSE = 0xFFFF6B6B, GREY = 0xFF9AA3AD;

    private TextView line(String s, float sp, int color, String family) {
        TextView tv = new TextView(this);
        tv.setText(s);
        tv.setTextColor(color);
        tv.setTextSize(TypedValue.COMPLEX_UNIT_SP, sp);
        tv.setTypeface(android.graphics.Typeface.create(family, android.graphics.Typeface.NORMAL));
        return tv;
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

    /** Minimal card: dark glass, a thin colour bar, one big number. Danger turns the whole card red. */
    private void show(Evaluation e) {
        removeCard();
        boolean danger = Evaluation.RISK_DANGER.equals(e.risk);
        int accent = Evaluation.GOOD.equals(e.verdict) ? MINT : Evaluation.MARGINAL.equals(e.verdict) ? AMBER : GREY;
        if (danger) accent = TXT;

        card = new LinearLayout(this);
        card.setOrientation(LinearLayout.HORIZONTAL);
        GradientDrawable shape = new GradientDrawable();
        shape.setColor(danger ? 0xF2B3261E : 0xEB141618);
        shape.setCornerRadius(dp(22));
        if (Evaluation.RISK_CAUTION.equals(e.risk)) shape.setStroke(dp(2), AMBER);
        card.setBackground(shape);
        card.setPadding(dp(14), dp(14), dp(18), dp(14));

        View bar = new View(this);
        GradientDrawable barShape = new GradientDrawable();
        barShape.setColor(accent);
        barShape.setCornerRadius(dp(3));
        bar.setBackground(barShape);
        LinearLayout.LayoutParams bp = new LinearLayout.LayoutParams(dp(5), ViewGroup.LayoutParams.MATCH_PARENT);
        bp.rightMargin = dp(14);
        card.addView(bar, bp);

        LinearLayout col = new LinearLayout(this);
        col.setOrientation(LinearLayout.VERTICAL);
        card.addView(col, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));

        for (String r : e.riskLines) col.addView(line(r, 16, TXT, "sans-serif-medium"));
        TextView verdict = line(e.verdictWord(), 12, danger ? TXT : accent, "sans-serif-medium");
        verdict.setLetterSpacing(0.15f);
        if (!e.riskLines.isEmpty()) verdict.setPadding(0, dp(8), 0, 0);
        col.addView(verdict);
        col.addView(line(Text.crc(e.netPerHour) + " /h", 34, TXT, "sans-serif-light"));
        col.addView(line(e.detail(), 13, danger ? TXT : SUB, "sans-serif"));
        for (String n : e.notes) col.addView(line(n, 13, danger ? TXT : SUB, "sans-serif"));

        try { wm.addView(card, overlayParams()); } catch (Exception ex) { card = null; }
    }

    // ---------------- "Copiloto on" pill when Uber Driver opens ----------------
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
        if (!fresh || pill != null || wm == null) return;
        TextView tv = line("●  " + I18n.t(store.lang(), "pill"), 14, TXT, "sans-serif-medium");
        GradientDrawable g = new GradientDrawable();
        g.setColor(0xEB141618);
        g.setCornerRadius(dp(20));
        g.setStroke(dp(1), MINT);
        tv.setBackground(g);
        tv.setPadding(dp(16), dp(8), dp(16), dp(8));
        android.text.SpannableString sp = new android.text.SpannableString(tv.getText());
        sp.setSpan(new android.text.style.ForegroundColorSpan(MINT), 0, 1, 0);
        tv.setText(sp);
        WindowManager.LayoutParams lp = overlayParams();
        lp.width = WindowManager.LayoutParams.WRAP_CONTENT;
        lp.horizontalMargin = 0;
        lp.gravity = Gravity.TOP | Gravity.CENTER_HORIZONTAL;
        try { wm.addView(tv, lp); pill = tv; handler.postDelayed(hidePill, 2500); } catch (Exception ignored) {}
    }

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
    }

    @Override public void onInterrupt() { hide(); }

    @Override public void onDestroy() {
        hide();
        hidePill.run();
        if (tts != null) tts.shutdown();
        super.onDestroy();
    }
}
