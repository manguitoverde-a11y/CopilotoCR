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
    }

    @Override public void onAccessibilityEvent(AccessibilityEvent event) {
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

    private TextView line(String s, float sp, boolean bold) {
        TextView tv = new TextView(this);
        tv.setText(s);
        tv.setTextColor(Color.WHITE);
        tv.setTextSize(TypedValue.COMPLEX_UNIT_SP, sp);
        if (bold) tv.setTypeface(tv.getTypeface(), android.graphics.Typeface.BOLD);
        return tv;
    }

    private void show(Evaluation e) {
        removeCard();
        int bg;
        if (Evaluation.RISK_DANGER.equals(e.risk)) bg = 0xF0B00020;            // deep red
        else if (Evaluation.GOOD.equals(e.verdict)) bg = 0xF01B7F3B;          // green
        else if (Evaluation.MARGINAL.equals(e.verdict)) bg = 0xF0B86E00;      // amber
        else bg = 0xF0606060;                                                 // grey for bad money

        card = new LinearLayout(this);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setPadding(dp(14), dp(10), dp(14), dp(10));
        GradientDrawable shape = new GradientDrawable();
        shape.setColor(bg);
        shape.setCornerRadius(dp(16));
        if (Evaluation.RISK_CAUTION.equals(e.risk)) shape.setStroke(dp(4), 0xFFFFC107);
        if (Evaluation.RISK_DANGER.equals(e.risk)) shape.setStroke(dp(4), Color.WHITE);
        card.setBackground(shape);

        for (String r : e.riskLines) card.addView(line("⛔ " + r, 17, true));
        card.addView(line(e.headline(), 24, true));
        card.addView(line(e.detail(), 14, false));
        for (String n : e.notes) card.addView(line("• " + n, 13, false));

        WindowManager.LayoutParams lp = new WindowManager.LayoutParams(
                WindowManager.LayoutParams.MATCH_PARENT, WindowManager.LayoutParams.WRAP_CONTENT,
                WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE | WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE
                        | WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
                PixelFormat.TRANSLUCENT);
        lp.gravity = Gravity.TOP;
        lp.y = dp(36);
        lp.horizontalMargin = 0.03f;
        try { wm.addView(card, lp); } catch (Exception ex) { card = null; }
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
        if (tts != null) tts.shutdown();
        super.onDestroy();
    }
}
