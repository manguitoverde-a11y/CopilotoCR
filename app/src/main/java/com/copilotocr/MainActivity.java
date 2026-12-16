package com.copilotocr;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.content.Intent;
import android.content.res.ColorStateList;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.provider.Settings;
import android.text.InputType;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.SeekBar;
import android.widget.Switch;
import android.widget.TextView;
import android.widget.Toast;

import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.List;
import java.util.Locale;
import java.util.function.IntConsumer;

/**
 * The app, built from the approved v2 mockup: navy, silver and lavender. Lavender is only for what you tap
 * or what is switched on; green, amber, red, gold and rainbow keep one meaning each: how good an offer is.
 */
public class MainActivity extends Activity {
    private static final int BG = 0xFF070B14, SURFACE = 0xFF0F1626, SURFACE2 = 0xFF0B111F, FIELD = 0xFF0B111F,
            LINE = 0xFF1C2740, LINE2 = 0xFF27365A, SHEET = 0xFF111A2E, TXT = 0xFFF2F5FA, SUB = 0xFF9AA6BD,
            MINT = 0xFF22C55E, AMBER = 0xFFFACC15, ROSE = 0xFFFF3B30, MUTED = 0xFF6E7A92,
            ACCENT = 0xFF4D8DFF, ACCENT_SOFT = 0x1F4D8DFF, GLOW = 0xFF22D3EE, ON_ACCENT = 0xFFFFFFFF;
    private static final Typeface LIGHT = Typeface.create("sans-serif-light", Typeface.NORMAL),
            REG = Typeface.create("sans-serif", Typeface.NORMAL),
            MED = Typeface.create("sans-serif-medium", Typeface.NORMAL);
    private static final String HOME = "home", SETUP = "setup", VEHICLE = "vehicle", ZONES = "zones",
            HISTORY = "history", MAP = "map", EARN = "earn", AVOID = "avoid", HOME_AREA = "home_area",
            MORE = "more", GUIDE = "guide", DATA = "data", SAFETY = "safety", SETTINGS = "settings";
    private String dataTab = "trips";
    private boolean embedded;
    /** Settings pages save themselves when you leave them. */
    private Runnable onLeave;
    private LinearLayout tabBar;
    private org.osmdroid.views.MapView mapView;
    private int mapPeriod = Areas.ALL;
    private static final int NUM = InputType.TYPE_CLASS_NUMBER, DEC = InputType.TYPE_CLASS_NUMBER | InputType.TYPE_NUMBER_FLAG_DECIMAL,
            CAPS = InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_CAP_CHARACTERS, PLAIN = InputType.TYPE_CLASS_TEXT;

    private Store store;
    private ScrollView scroll;
    private LinearLayout content;
    private String page = HOME;
    private Profile draft;

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        store = new Store(this);
        getWindow().setStatusBarColor(BG);
        getWindow().setNavigationBarColor(BG);
        getWindow().getDecorView().setBackgroundColor(BG);
        scroll = new ScrollView(this);
        scroll.setBackgroundColor(BG);
        content = new LinearLayout(this);
        content.setOrientation(LinearLayout.VERTICAL);
        content.setPadding(dp(20), dp(20), dp(20), dp(32));
        scroll.addView(content);
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(BG);
        root.addView(scroll, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1));
        tabBar = new LinearLayout(this);
        tabBar.setBackgroundColor(SURFACE);
        root.addView(tabBar, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        setContentView(root);
        // Android 15 draws apps edge to edge: keep content clear of the status and navigation bars.
        root.setOnApplyWindowInsetsListener((v, insets) -> {
            int top, bottom;
            if (android.os.Build.VERSION.SDK_INT >= 30) {
                android.graphics.Insets bars = insets.getInsets(android.view.WindowInsets.Type.systemBars()
                        | android.view.WindowInsets.Type.displayCutout());
                top = bars.top; bottom = bars.bottom;
            } else {
                top = insets.getSystemWindowInsetTop(); bottom = insets.getSystemWindowInsetBottom();
            }
            v.setPadding(0, top, 0, 0);
            content.setPadding(dp(20), dp(16), dp(20), dp(32));
            tabBar.setPadding(0, dp(8), 0, bottom + dp(10));
            return insets;
        });
        if (!store.configured()) page = SETUP;
    }

    @Override protected void onPause() {
        super.onPause();
        if (onLeave != null) { try { onLeave.run(); } catch (Exception ignored) {} }
    }

    @Override protected void onResume() {
        super.onResume();
        KeepAlive.repair(this);
        KeepAlive.scheduleWatchdog(this);
        if (OfferService.instance != null) { try { OfferService.instance.wake(); } catch (Throwable ignored) {} }
        if (updateState != null && updateState.equals(t("update_installing"))) updateState = null; // prompt was cancelled
        show(page);
        // Look for a new build at most every 6 hours (only reads the public release page)
        long last = 0;
        try { last = Long.parseLong(store.getStr("updCheckedAt", "0")); } catch (Exception ignored) {}
        if (System.currentTimeMillis() - last > 6 * 3600_000L) checkUpdates(false);
    }

    // ===================== UPDATES =====================
    private String updateState; // null, or a progress line while downloading

    private int latestBuild() {
        try { return Integer.parseInt(store.getStr("updBuild", "0")); } catch (Exception e) { return 0; }
    }

    private void checkUpdates(boolean manual) {
        store.putStr("updCheckedAt", String.valueOf(System.currentTimeMillis()));
        if (manual) toast(t("update_check") + "…");
        new Thread(() -> {
            try {
                Updater.Release r = Updater.latest();
                if (r != null) {
                    store.putStr("updBuild", String.valueOf(r.build));
                    store.putStr("updUrl", r.apkUrl);
                    store.putStr("updSize", String.valueOf(r.size));
                }
                runOnUiThread(() -> {
                    if (r != null && r.build > Updater.currentBuild(this)) { if (HOME.equals(page)) show(HOME); }
                    else if (manual) toast(t("update_none"));
                });
            } catch (Exception e) {
                if (manual) runOnUiThread(() -> toast(t("update_error")));
            }
        }).start();
    }

    private void startUpdate() {
        if (!Updater.canInstall(this)) {
            dialog().setMessage(t("update_perm"))
                    .setPositiveButton(t("update_perm_btn"), (d, w) -> {
                        try { startActivity(Updater.installPermissionIntent(this)); } catch (Exception ignored) {}
                    }).show();
            return;
        }
        if (updateState != null) return;
        Updater.Release r = new Updater.Release();
        r.build = latestBuild();
        r.apkUrl = store.getStr("updUrl", "");
        try { r.size = Long.parseLong(store.getStr("updSize", "-1")); } catch (Exception e) { r.size = -1; }
        updateState = t("update_downloading", 0);
        show(HOME);
        new Thread(() -> {
            try {
                Updater.install(this, r, pct -> runOnUiThread(() -> {
                    updateState = pct >= 0 ? t("update_downloading", pct) : t("update_downloading", "…");
                    if (updateLine != null) updateLine.setText(updateState);
                }));
                runOnUiThread(() -> { updateState = t("update_installing"); if (updateLine != null) updateLine.setText(updateState); });
            } catch (Exception e) {
                runOnUiThread(() -> { updateState = null; toast(t("update_error")); show(HOME); });
            }
        }).start();
    }

    private TextView updateLine;

    /** Lavender banner at the top of home when GitHub has a newer build. */
    private void updateBanner() {
        updateLine = null;
        if (latestBuild() <= Updater.currentBuild(this)) { updateState = null; return; }
        LinearLayout u = card(content, 0x144D8DFF, 0x664D8DFF);
        LinearLayout h = hrow(u);
        icon(h, R.drawable.ic_check_circle, ACCENT, 20);
        TextView tt = text(h, t("update_title"), 15, TXT, MED);
        tt.setPadding(dp(10), 0, 0, 0);
        updateLine = text(u, updateState != null ? updateState : t("update_sub", latestBuild()), 13, SUB, REG);
        updateLine.setPadding(0, dp(6), 0, 0);
        if (updateState == null) primary(u, t("update_btn"), v -> startUpdate());
    }

    @Override public void onBackPressed() {
        String parent = parentTab(page);
        if (!parent.equals(page)) show(parent);
        else if (!HOME.equals(page)) show(HOME);
        else super.onBackPressed();
    }

    private String t(String key, Object... args) { return I18n.t(store.lang(), key, args); }

    private void navigate(String p) {
        if (onLeave != null) { Runnable r = onLeave; onLeave = null; try { r.run(); } catch (Exception ignored) {} }
        draft = store.profile();
        show(p);
    }

    private void show(String p) {
        if (onLeave != null) { Runnable r = onLeave; onLeave = null; try { r.run(); } catch (Exception ignored) {} }
        page = p;
        embedded = false;
        if (mapView != null) { try { mapView.onDetach(); } catch (Exception ignored) {} mapView = null; }
        if (draft == null) draft = store.profile();
        content.removeAllViews();
        switch (p) {
            case SETUP: setup(); break;
            case VEHICLE: vehicle(); break;
            case ZONES: zones(); break;
            case EARN: earn(); break;
            case AVOID: avoid(); break;
            case HOME_AREA: homeArea(); break;
            case MORE: more(); break;
            case GUIDE: guide(); break;
            case HISTORY: history(); break;
            case MAP: mapPage(); break;
            case DATA: dataTab(); break;
            case SAFETY: safetyTab(); break;
            case SETTINGS: settingsTab(); break;
            default: home(); break;
        }
        drawTabs();
        scroll.scrollTo(0, 0);
    }

    // ===================== building blocks =====================
    private int dp(float v) {
        return Math.round(TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, v, getResources().getDisplayMetrics()));
    }

    private GradientDrawable shape(int fill, float radius, int stroke) {
        GradientDrawable g = new GradientDrawable();
        g.setColor(fill);
        g.setCornerRadius(dp(radius));
        if (stroke != 0) g.setStroke(Math.max(1, dp(1)), stroke);
        return g;
    }

    private TextView text(ViewGroup parent, String s, float sp, int color, Typeface tf) {
        TextView tv = new TextView(this);
        tv.setText(s);
        tv.setTextSize(TypedValue.COMPLEX_UNIT_SP, sp);
        tv.setTextColor(color);
        tv.setTypeface(tf);
        if (parent != null) parent.addView(tv);
        return tv;
    }

    private ImageView icon(ViewGroup parent, int res, int color, int size) {
        ImageView iv = new ImageView(this);
        iv.setImageResource(res);
        iv.setImageTintList(ColorStateList.valueOf(color));
        if (parent != null) parent.addView(iv, new LinearLayout.LayoutParams(dp(size), dp(size)));
        return iv;
    }

    /** Rounded square holding an icon. */
    private LinearLayout iconBox(ViewGroup parent, int res, int iconColor, int fill, int size, int radius) {
        LinearLayout box = new LinearLayout(this);
        box.setGravity(Gravity.CENTER);
        box.setBackground(shape(fill, radius, 0));
        icon(box, res, iconColor, Math.round(size * 0.52f));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(dp(size), dp(size));
        if (parent != null) parent.addView(box, lp);
        return box;
    }

    private LinearLayout card(ViewGroup parent, int fill, int stroke) {
        LinearLayout c = new LinearLayout(this);
        c.setOrientation(LinearLayout.VERTICAL);
        c.setPadding(dp(16), dp(14), dp(16), dp(14));
        c.setBackground(shape(fill, 20, stroke));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.topMargin = dp(12);
        parent.addView(c, lp);
        return c;
    }

    private LinearLayout hrow(ViewGroup parent) {
        LinearLayout r = new LinearLayout(this);
        r.setOrientation(LinearLayout.HORIZONTAL);
        r.setGravity(Gravity.CENTER_VERTICAL);
        parent.addView(r);
        return r;
    }

    private void divider(ViewGroup parent, int indent) {
        View d = new View(this);
        d.setBackgroundColor(LINE);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, Math.max(1, dp(0.7f)));
        lp.leftMargin = dp(indent);
        parent.addView(d, lp);
    }

    private TextView caps(ViewGroup parent, String s) {
        TextView tv = text(parent, s.toUpperCase(Locale.ROOT), 12, SUB, MED);
        tv.setLetterSpacing(0.12f);
        return tv;
    }

    private TextView primary(ViewGroup parent, String s, View.OnClickListener l) {
        TextView b = text(null, s, 16, ON_ACCENT, MED);
        b.setGravity(Gravity.CENTER);
        b.setBackground(shape(ACCENT, 16, 0));
        glow(b);
        b.setOnClickListener(l);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(56));
        lp.topMargin = dp(18);
        parent.addView(b, lp);
        return b;
    }

    private TextView ghost(ViewGroup parent, String s, int color, View.OnClickListener l) {
        TextView b = text(null, s, 15, color, MED);
        b.setGravity(Gravity.CENTER);
        b.setBackground(shape(0x00000000, 16, LINE));
        b.setOnClickListener(l);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(50));
        lp.topMargin = dp(12);
        parent.addView(b, lp);
        return b;
    }

    /** Segmented control; the chosen segment turns mint. */
    private void segmented(ViewGroup parent, String[] labels, int selected, IntConsumer onPick) {
        LinearLayout box = new LinearLayout(this);
        box.setPadding(dp(4), dp(4), dp(4), dp(4));
        box.setBackground(shape(FIELD, 14, 0));
        LinearLayout.LayoutParams bp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        bp.topMargin = dp(10);
        parent.addView(box, bp);
        TextView[] segs = new TextView[labels.length];
        for (int i = 0; i < labels.length; i++) {
            final int idx = i;
            TextView s = text(null, labels[i], 14, SUB, MED);
            s.setGravity(Gravity.CENTER);
            s.setPadding(dp(4), dp(11), dp(4), dp(11));
            seg(s, i == selected);
            s.setOnClickListener(v -> {
                for (int k = 0; k < segs.length; k++) seg(segs[k], k == idx);
                onPick.accept(idx);
            });
            box.addView(s, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
            segs[i] = s;
        }
    }

    private void seg(TextView s, boolean on) {
        s.setBackground(on ? shape(ACCENT, 11, 0) : null);
        s.setTextColor(on ? ON_ACCENT : SUB);
    }

    private EditText input(String value, int type) {
        EditText e = new EditText(this);
        e.setInputType(type);
        e.setSingleLine(true);
        e.setText(value);
        e.setTextColor(TXT);
        e.setHintTextColor(MUTED);
        e.setTypeface(MED);
        e.setTextSize(TypedValue.COMPLEX_UNIT_SP, 16);
        e.setPadding(dp(12), dp(10), dp(12), dp(10));
        e.setBackground(shape(FIELD, 10, 0));
        return e;
    }

    /** Label above a full-width input. */
    private EditText field(ViewGroup parent, String label, String value, int type) {
        TextView l = text(parent, label, 13, SUB, REG);
        l.setPadding(0, dp(12), 0, dp(6));
        EditText e = input(value, type);
        parent.addView(e, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(48)));
        return e;
    }

    /** "Label ........ [value] unit" row, like the mockup's vehicle list. */
    private EditText unitRow(ViewGroup parent, String label, String value, String unit, boolean divider) {
        if (divider) divider(parent, 0);
        LinearLayout r = hrow(parent);
        r.setPadding(0, dp(10), 0, dp(10));
        TextView l = text(r, label, 15, TXT, REG);
        l.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
        EditText e = input(value, DEC);
        e.setGravity(Gravity.CENTER);
        r.addView(e, new LinearLayout.LayoutParams(dp(76), dp(44)));
        TextView u = text(r, unit, 13, SUB, REG);
        u.setPadding(dp(8), 0, 0, 0);
        u.setLayoutParams(new LinearLayout.LayoutParams(dp(64), ViewGroup.LayoutParams.WRAP_CONTENT));
        return e;
    }

    private Switch styledSwitch(boolean on) {
        Switch sw = new Switch(this);
        sw.setChecked(on);
        int[][] states = {{android.R.attr.state_checked}, {}};
        sw.setThumbTintList(new ColorStateList(states, new int[]{ACCENT, 0xFF5B6B82}));
        sw.setTrackTintList(new ColorStateList(states, new int[]{0x804D8DFF, 0xFF1C2740}));
        return sw;
    }

    private void backHeader(String title, String subtitle) {
        if (embedded) return;
        if (isTab(page)) { tabTitle(title, subtitle); return; }
        LinearLayout back = hrow(content);
        back.setMinimumHeight(dp(44));
        icon(back, R.drawable.ic_back, SUB, 18);
        TextView bt = text(back, t("back").replace("‹", "").trim(), 14, SUB, REG);
        bt.setPadding(dp(4), 0, dp(24), 0);
        back.setOnClickListener(v -> show(parentTab(page)));
        TextView tt = text(content, title, 28, TXT, MED);
        tt.setPadding(0, dp(4), 0, 0);
        if (subtitle != null) {
            TextView st = text(content, subtitle, 14, SUB, REG);
            st.setLineSpacing(0, 1.3f);
            st.setPadding(0, dp(6), 0, 0);
        }
    }

    private String versionName() {
        try { return getPackageManager().getPackageInfo(getPackageName(), 0).versionName; }
        catch (Exception e) { return "?"; }
    }

    /** Saves the learning log + diagnostics as a file in Downloads and opens the share sheet with it. */
    private void exportLog() {
        String body = "Copiloto CR v" + versionName() + "\n"
                + "connected: " + store.diag("connected") + "\nseen: " + store.diag("seen")
                + "\noffer: " + store.diag("offer") + "\nocr: " + store.diag("ocr") + "\nraw: " + store.diag("raw") + "\nerror: " + store.diag("error") + "\ncrash: " + store.diag("crash")
                + "\ngps: " + store.diag("gps") + "\ncommute: " + store.diag("commute") + "\ngeo: " + store.diag("geo")
                + "\ncamino a casa: " + (store.profile().commute ? "on" : "off") + (store.profile().homeLat != 0 ? " · casa guardada" : " · casa SIN guardar")
                + "\n\n" + store.learningLog();
        String name = "copiloto-log-" + new SimpleDateFormat("MMdd-HHmm", Locale.US).format(new Date()) + ".txt";
        try {
            android.content.ContentValues cv = new android.content.ContentValues();
            cv.put(android.provider.MediaStore.MediaColumns.DISPLAY_NAME, name);
            cv.put(android.provider.MediaStore.MediaColumns.MIME_TYPE, "text/plain");
            cv.put(android.provider.MediaStore.MediaColumns.RELATIVE_PATH, android.os.Environment.DIRECTORY_DOWNLOADS);
            android.net.Uri uri = getContentResolver().insert(android.provider.MediaStore.Downloads.EXTERNAL_CONTENT_URI, cv);
            if (uri == null) throw new IllegalStateException("no uri");
            try (java.io.OutputStream os = getContentResolver().openOutputStream(uri)) {
                os.write(body.getBytes("UTF-8"));
            }
            toast("Descargas/" + name);
            Intent i = new Intent(Intent.ACTION_SEND);
            i.setType("text/plain");
            i.putExtra(Intent.EXTRA_STREAM, uri);
            i.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
            startActivity(Intent.createChooser(i, t("export_log")));
        } catch (Exception e) {
            toast("Error: " + e.getMessage());
        }
    }

    private void toast(String s) { Toast.makeText(this, s, Toast.LENGTH_SHORT).show(); }

    private static String fmt(double v) {
        return v == Math.rint(v) ? String.valueOf((long) v) : String.format(Locale.US, "%.1f", v).replace('.', ',');
    }

    private static double val(EditText e, double def) {
        String s = e.getText().toString().trim().replace(" ", "");
        if (s.contains(",")) s = s.replace(".", "").replace(',', '.');      // 30.000,50 or 6,5
        else if (s.matches("\\d{1,3}(\\.\\d{3})+")) s = s.replace(".", "");  // 30.000
        try { return Double.parseDouble(s); } catch (Exception x) { return def; }
    }

    private AlertDialog.Builder dialog() {
        return new AlertDialog.Builder(this, android.R.style.Theme_Material_Dialog_Alert);
    }

    private boolean keepAliveOk() {
        return KeepAlive.readerEnabled(this) && (KeepAlive.canSelfRepair(this) || KeepAlive.batteryUnrestricted(this));
    }

    // ===================== v2 building blocks =====================
    /** Soft lavender glow under what you can tap (buttons, the active switch). */
    private void glow(View v) {
        v.setElevation(dp(8));
        if (android.os.Build.VERSION.SDK_INT >= 28) {
            v.setOutlineAmbientShadowColor(GLOW);
            v.setOutlineSpotShadowColor(GLOW);
        }
    }

    /** Small "?" (44dp touch target) that opens a plain-language help sheet. */
    private View helpButton(ViewGroup parent, String key) {
        android.widget.FrameLayout hit = new android.widget.FrameLayout(this);
        TextView q = text(null, "?", 13, SUB, MED);
        q.setGravity(Gravity.CENTER);
        q.setBackground(shape(0x00000000, 14, LINE2));
        hit.addView(q, new android.widget.FrameLayout.LayoutParams(dp(28), dp(28), Gravity.CENTER));
        hit.setContentDescription(t("what_is_this"));
        hit.setOnClickListener(v -> helpSheet(key));
        parent.addView(hit, new LinearLayout.LayoutParams(dp(44), dp(44)));
        return hit;
    }

    /** Bottom sheet: title, plain explanation, an example in colones, "Got it". */
    private void helpSheet(String key) {
        android.app.Dialog d = new android.app.Dialog(this);
        d.requestWindowFeature(android.view.Window.FEATURE_NO_TITLE);
        LinearLayout sheet = new LinearLayout(this);
        sheet.setOrientation(LinearLayout.VERTICAL);
        sheet.setPadding(dp(20), dp(12), dp(20), dp(24));
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(SHEET);
        float r = dp(24);
        bg.setCornerRadii(new float[]{r, r, r, r, 0, 0, 0, 0});
        bg.setStroke(Math.max(1, dp(1)), LINE2);
        sheet.setBackground(bg);
        View handle = new View(this);
        handle.setBackground(shape(LINE2, 2, 0));
        LinearLayout.LayoutParams hp = new LinearLayout.LayoutParams(dp(40), dp(4));
        hp.gravity = Gravity.CENTER_HORIZONTAL;
        hp.bottomMargin = dp(14);
        sheet.addView(handle, hp);
        text(sheet, t("h_" + key + "_t"), 19, TXT, MED);
        TextView body = text(sheet, t("h_" + key), 15, SUB, REG);
        body.setLineSpacing(0, 1.35f);
        body.setPadding(0, dp(8), 0, 0);
        if (I18n.has("h_" + key + "_ex")) {
            LinearLayout ex = new LinearLayout(this);
            ex.setOrientation(LinearLayout.VERTICAL);
            ex.setPadding(dp(14), dp(12), dp(14), dp(12));
            ex.setBackground(shape(SURFACE2, 14, 0));
            LinearLayout.LayoutParams ep = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            ep.topMargin = dp(14);
            sheet.addView(ex, ep);
            text(ex, t("example"), 13, ACCENT, MED);
            TextView et = text(ex, t("h_" + key + "_ex"), 15, TXT, REG);
            et.setLineSpacing(0, 1.3f);
            et.setPadding(0, dp(4), 0, 0);
        }
        primary(sheet, t("got_it"), v -> d.dismiss());
        d.setContentView(sheet);
        android.view.Window w = d.getWindow();
        if (w != null) {
            w.setBackgroundDrawable(new android.graphics.drawable.ColorDrawable(0x00000000));
            w.setGravity(Gravity.BOTTOM);
            w.setLayout(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            w.setDimAmount(0.6f);
        }
        d.show();
    }

    /** A home module: rounded panel with a small caps title and its own "?". */
    private LinearLayout module(String title, String helpKey) {
        LinearLayout m = card(content, SURFACE, LINE);
        m.setPadding(dp(16), dp(6), dp(8), dp(16));
        LinearLayout h = hrow(m);
        TextView tt = caps(h, title);
        tt.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
        if (helpKey != null) helpButton(h, helpKey);
        return m;
    }

    /** Icon box + title/subtitle + switch, with an optional "?". */
    private Switch switchRow(ViewGroup parent, int res, int iconColor, String title, String sub, boolean on, String helpKey) {
        LinearLayout r = hrow(parent);
        r.setPadding(0, dp(10), 0, dp(10));
        iconBox(r, res, iconColor, (iconColor & 0x00FFFFFF) | 0x1F000000, 40, 12);
        LinearLayout col = new LinearLayout(this);
        col.setOrientation(LinearLayout.VERTICAL);
        col.setPadding(dp(14), 0, dp(4), 0);
        r.addView(col, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
        text(col, title, 15, TXT, MED);
        if (sub != null) text(col, sub, 12, SUB, REG).setPadding(0, dp(2), 0, 0);
        if (helpKey != null) helpButton(r, helpKey);
        Switch sw = styledSwitch(on);
        r.addView(sw);
        return sw;
    }

    /** unitRow with a "?" next to the label. */
    private EditText unitRowH(ViewGroup parent, String label, String value, String unit, boolean divider, String helpKey) {
        if (divider) divider(parent, 0);
        LinearLayout r = hrow(parent);
        r.setPadding(0, dp(6), 0, dp(6));
        TextView l = text(r, label, 15, TXT, REG);
        l.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
        if (helpKey != null) helpButton(r, helpKey);
        EditText e = input(value, DEC);
        e.setGravity(Gravity.CENTER);
        r.addView(e, new LinearLayout.LayoutParams(dp(84), dp(44)));
        TextView u = text(r, unit, 13, SUB, REG);
        u.setPadding(dp(8), 0, 0, 0);
        u.setLayoutParams(new LinearLayout.LayoutParams(dp(52), ViewGroup.LayoutParams.WRAP_CONTENT));
        return e;
    }

    /** A line of explanation under a setting. */
    private TextView note(ViewGroup parent, String s) {
        TextView tv = text(parent, s, 13, SUB, REG);
        tv.setLineSpacing(0, 1.3f);
        tv.setPadding(0, dp(2), dp(8), dp(4));
        return tv;
    }

    private View topPill(ViewGroup parent) {
        TextView tv = text(null, t("top"), 10, 0xFF1A1405, MED);
        tv.setLetterSpacing(0.12f);
        tv.setPadding(dp(7), dp(2), dp(7), dp(2));
        GradientDrawable g = new GradientDrawable(GradientDrawable.Orientation.LEFT_RIGHT, new int[]{0xFFFDE68A, 0xFFF59E0B});
        g.setCornerRadius(dp(6));
        tv.setBackground(g);
        if (parent != null) parent.addView(tv);
        return tv;
    }

    private boolean notificationsAllowed() {
        String flat = android.provider.Settings.Secure.getString(getContentResolver(), "enabled_notification_listeners");
        return flat != null && flat.contains(getPackageName());
    }

    private boolean moduleShown(String key) { return !("," + store.getStr("hiddenModules", "") + ",").contains("," + key + ","); }

    private static final String[] MODULES = {"today", "week", "heading", "map", "keep"};

    private void editHome() {
        String[] names = {t("today"), t("week"), t("heading_off"), t("map_title"), t("keep_alive")};
        boolean[] on = new boolean[MODULES.length];
        for (int i = 0; i < MODULES.length; i++) on[i] = moduleShown(MODULES[i]);
        dialog().setTitle(t("edit_home_q"))
                .setMultiChoiceItems(names, on, (dlg, i, checked) -> on[i] = checked)
                .setPositiveButton(t("save"), (dlg, w) -> {
                    StringBuilder hidden = new StringBuilder();
                    for (int i = 0; i < MODULES.length; i++) if (!on[i]) hidden.append(hidden.length() > 0 ? "," : "").append(MODULES[i]);
                    store.putStr("hiddenModules", hidden.toString());
                    show(HOME);
                }).show();
    }

    private LinearLayout linkRow(int res, String title, String right, View.OnClickListener l) {
        LinearLayout r = hrow(content);
        r.setPadding(dp(16), dp(14), dp(14), dp(14));
        r.setBackground(shape(0x00000000, 18, LINE2));
        r.setMinimumHeight(dp(52));
        ((LinearLayout.LayoutParams) r.getLayoutParams()).topMargin = dp(12);
        icon(r, res, ACCENT, 20);
        TextView tt = text(r, title, 15, TXT, MED);
        tt.setPadding(dp(12), 0, 0, 0);
        tt.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
        if (right != null) text(r, right, 13, SUB, REG).setPadding(0, 0, dp(8), 0);
        icon(r, R.drawable.ic_chevron, SUB, 16);
        r.setOnClickListener(l);
        return r;
    }

    // ===================== HOME (modules) =====================
    private void home() {
        // Header: logo, name, language, "?" → card guide
        LinearLayout header = hrow(content);
        header.setMinimumHeight(dp(44));
        LinearLayout logo = iconBox(header, R.drawable.ic_shield, ON_ACCENT, ACCENT, 34, 10);
        glow(logo);
        TextView name = text(header, "Copiloto", 22, TXT, MED);
        name.setPadding(dp(10), 0, 0, 0);
        name.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
        View sp = new View(this);
        header.addView(sp, new LinearLayout.LayoutParams(dp(4), 1));
        TextView q = text(header, "?", 15, ACCENT, MED);
        q.setGravity(Gravity.CENTER);
        q.setBackground(shape(SURFACE, 18, LINE));
        q.setLayoutParams(new LinearLayout.LayoutParams(dp(36), dp(36)));
        q.setContentDescription(t("card_guide"));
        q.setOnClickListener(v -> show(GUIDE));

        healthLine();
        updateBanner();

        // ===== Bento Hoy: one ring for the goal, then small squares. Short words; detail only for money. =====
        List<Days.Day> week = store.days(7);
        Days.Day today = week.get(week.size() - 1);
        if (moduleShown("today")) {
            double earned = store.todayEarned();
            double goal = Math.max(1, draft.dailyGoal);
            boolean done = earned >= goal;
            // Ring tile
            LinearLayout rt = bentoTile(content, SURFACE, LINE);
            rt.setOrientation(LinearLayout.HORIZONTAL);
            rt.setGravity(Gravity.CENTER_VERTICAL);
            rt.addView(new Ring(this, (float) (earned / goal), done ? MINT : ACCENT, Math.round(earned / goal * 100) + "%", t("b_of_goal")),
                    new LinearLayout.LayoutParams(dp(112), dp(112)));
            LinearLayout rc = new LinearLayout(this);
            rc.setOrientation(LinearLayout.VERTICAL);
            rc.setPadding(dp(14), 0, 0, 0);
            rt.addView(rc, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
            text(rc, t("b_earned"), 12, SUB, REG);
            text(rc, Text.crc(earned), 30, TXT, MED);
            TextView pill = text(rc, done ? "✓ " + t("b_goal_done", Text.crc(goal)) : t("b_goal_left", Text.crc(goal - earned)), 12, done ? MINT : SUB, MED);
            pill.setPadding(dp(10), dp(4), dp(10), dp(4));
            pill.setBackground(shape(done ? 0x2622C55E : SURFACE2, 999, 0));
            ((LinearLayout.LayoutParams) pill.getLayoutParams()).topMargin = dp(6);
            ((LinearLayout.LayoutParams) pill.getLayoutParams()).width = ViewGroup.LayoutParams.WRAP_CONTENT;
            rt.setOnClickListener(v -> navigate(EARN));

            // Money per hour (detailed: it's money) + trips
            LinearLayout r1 = bentoRow();
            double real = today.realPerHour();
            LinearLayout ph = bentoSquare(r1, R.drawable.ic_clock, ACCENT, t("b_real"),
                    real >= 0 ? Text.crc(real) : "—", TXT,
                    real >= 0 ? t("b_real_sub") : t("b_real_none"), real >= draft.targetPerHour ? MINT : SUB);
            ph.setOnClickListener(v -> helpSheet("real"));
            int mins = (int) Math.round(today.onlineMin);
            bentoSquare(r1, R.drawable.ic_car, ACCENT, t("b_trips"), String.valueOf(today.trips), TXT,
                    mins > 0 ? t("b_online", mins / 60, mins % 60) : t("b_online_none"), SUB)
                    .setOnClickListener(v -> { dataTab = "trips"; navigate(DATA); });

            // Best trip + risks avoided
            int[] c = store.todayCounts();
            LinearLayout r2 = bentoRow();
            Store.Best best = store.bestTrip(store.startOfTodayPublic());
            bentoSquare(r2, R.drawable.ic_star, AMBER, t("b_best"), best != null ? Text.crc(best.net) : "—", TXT,
                    best != null ? route(best) : t("b_best_none"), SUB)
                    .setOnClickListener(v -> { dataTab = "trips"; navigate(DATA); });
            LinearLayout rk = bentoSquare(r2, R.drawable.ic_alert, ROSE, t("b_risk"), String.valueOf(c[4]), ROSE, t("b_risk_sub"), SUB);
            rk.setBackground(shape(0x12FF3B30, 20, 0x4DFF3B30));
            rk.setOnClickListener(v -> navigate(SAFETY));

            // Today's offers as one coloured bar
            LinearLayout ob = bentoTile(content, SURFACE, LINE);
            LinearLayout oh = hrow(ob);
            icon(oh, R.drawable.ic_clock, ACCENT, 16);
            text(oh, "  " + t("b_offers"), 12, SUB, REG);
            if (c[0] > 0) {
                LinearLayout bar = new LinearLayout(this);
                LinearLayout.LayoutParams blp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(12));
                blp.topMargin = dp(10); blp.bottomMargin = dp(8);
                ob.addView(bar, blp);
                GradientDrawable clip = shape(SURFACE2, 6, 0);
                bar.setBackground(clip);
                bar.setClipToOutline(true);
                int[] cols = {MINT, AMBER, 0xFFB07A4A, ROSE};
                int[] vals = {c[1], c[2], c[3], c[4]};
                for (int i = 0; i < 4; i++) {
                    if (vals[i] <= 0) continue;
                    View seg = new View(this);
                    seg.setBackgroundColor(cols[i]);
                    bar.addView(seg, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, vals[i]));
                }
                LinearLayout lg = hrow(ob);
                String[] names = {t("good_n"), t("marginal_n"), t("bad_n"), t("risk_n")};
                for (int i = 0; i < 4; i++) {
                    TextView l = text(lg, vals[i] + " " + names[i], 12, SUB, REG);
                    l.setPadding(0, 0, dp(12), 0);
                }
            } else {
                text(ob, t("no_offers"), 13, SUB, REG).setPadding(0, dp(8), 0, 0);
            }

            // This week: money so far, where you'll land at this pace, and cash vs card
            Days.WeekSum wk = Days.weeks(store.days(7)).isEmpty() ? null : Days.weeks(store.days(7)).get(0);
            java.util.Calendar cal = java.util.Calendar.getInstance();
            int dow = (cal.get(java.util.Calendar.DAY_OF_WEEK) + 5) % 7 + 1;   // Mon = 1
            long monday = Days.dayStart(System.currentTimeMillis() - (dow - 1) * Days.DAY + 3 * 3600_000L);
            double wEarned = wk != null && wk.start == monday ? wk.earned : 0;
            double wGoal = draft.weekGoal();
            LinearLayout wt = bentoTile(content, SURFACE, LINE);
            LinearLayout wh = hrow(wt);
            icon(wh, R.drawable.ic_clock, ACCENT, 16);
            TextView wl = text(wh, "  " + t("wk_title"), 12, SUB, REG);
            wl.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
            text(wh, t("wk_goal", Text.crc(wGoal)), 12, SUB, REG);
            text(wt, Text.crc(wEarned), 24, TXT, MED).setPadding(0, dp(6), 0, 0);
            View track = new View(this);
            LinearLayout bar = new LinearLayout(this);
            bar.setBackground(shape(SURFACE2, 4, 0));
            LinearLayout.LayoutParams blp2 = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(8));
            blp2.topMargin = dp(8); blp2.bottomMargin = dp(8);
            wt.addView(bar, blp2);
            float frac = (float) Math.min(1, wEarned / Math.max(1, wGoal));
            View fill = new View(this);
            fill.setBackground(shape(wEarned >= wGoal ? MINT : ACCENT, 4, 0));
            bar.addView(fill, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, Math.max(0.001f, frac)));
            bar.addView(track, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, Math.max(0.001f, 1 - frac)));
            double pace = Days.weekPace(wEarned, dow);
            text(wt, t("wk_pace", Text.crc(Math.floor(pace / 100) * 100)), 13, pace >= wGoal ? MINT : AMBER, MED);
            double[] cc = store.cashSplit(monday, System.currentTimeMillis() + 1);
            if (cc[0] + cc[1] > 0) text(wt, t("wk_cash", Text.crc(cc[0]), Text.crc(cc[1])), 12, SUB, REG).setPadding(0, dp(4), 0, 0);
            wt.setOnClickListener(v -> { dataTab = "week"; navigate(DATA); });
        }

        // Your week: good and bad days by real ₡/h
        if (moduleShown("week")) weekModule(week);

        // Heading home
        if (moduleShown("heading")) {
            LinearLayout hh = card(content, SURFACE, LINE);
            hh.setPadding(dp(16), dp(6), dp(16), dp(6));
            boolean auto = store.goalReachedToday(draft);
            Switch sw = switchRow(hh, R.drawable.ic_house, ACCENT, t("heading_off"), auto ? t("goal_notice") : t("heading_auto"),
                    store.headingHomeNow() || auto, "heading");
            sw.setOnCheckedChangeListener((b, checked) -> store.setHeadingHomeNow(checked));
        }

        // Where it pays best
        if (moduleShown("map")) {
            LinearLayout m = module(t("map_title"), "map");
            List<Areas.Row> rows = store.areaRows();
            int hour = java.util.Calendar.getInstance().get(java.util.Calendar.HOUR_OF_DAY);
            int period = Areas.period(hour);
            double top = Market.topPerKm(store.marketHistory(), hour);
            List<Areas.Area> areas = Areas.aggregate(rows, period, top);
            if (!areas.isEmpty() && areas.get(0).ranked()) {
                Areas.Area a = areas.get(0);
                LinearLayout ar = hrow(m);
                ar.setPadding(0, dp(4), dp(8), 0);
                if (Areas.tier(a, top, Areas.typicalPerKm(rows, period)) == 3) {
                    topPill(ar);
                    ar.addView(new View(this), new LinearLayout.LayoutParams(dp(8), 1));
                }
                TextView at = text(ar, t("map_best_now", a.key, Text.crc(a.perKm())), 14, TXT, MED);
                at.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
            } else {
                text(m, t("map_sub"), 13, SUB, REG);
            }
            TextView open = text(m, t("map_open") + " →", 14, ACCENT, MED);
            open.setPadding(0, dp(12), 0, 0);
            open.setOnClickListener(v -> navigate(MAP));
        }


        LinearLayout foot = hrow(content);
        foot.setPadding(dp(4), dp(18), dp(4), 0);
        TextView uc = text(foot, t("update_check"), 14, ACCENT, MED);
        uc.setMinHeight(dp(44));
        uc.setGravity(Gravity.CENTER_VERTICAL);
        uc.setPadding(0, 0, dp(16), 0);
        uc.setOnClickListener(v -> checkUpdates(true));
        TextView eh = text(foot, t("edit_home"), 14, ACCENT, MED);
        eh.setMinHeight(dp(44));
        eh.setGravity(Gravity.CENTER_VERTICAL);
        eh.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
        eh.setOnClickListener(v -> editHome());
        text(foot, "Copiloto CR · v" + versionName(), 12, MUTED, REG);
    }

    /** One line that says whether Copiloto is ready. Tap it to fix what's missing. */
    private void healthLine() {
        if (store.paused()) {
            LinearLayout r = hrow(content);
            r.setPadding(dp(14), dp(12), dp(14), dp(12));
            r.setBackground(shape(0x26FACC15, 14, 0x99FACC15));
            ((LinearLayout.LayoutParams) r.getLayoutParams()).topMargin = dp(12);
            TextView tv = text(r, t("paused_line"), 14, TXT, MED);
            tv.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
            TextView go = text(r, t("resume"), 14, AMBER, MED);
            r.setOnClickListener(v -> { store.setPaused(false); show(HOME); });
            return;
        }
        // Switched on in Android but not actually running (killed, or stuck): say so and offer the fix
        if (KeepAlive.readerEnabled(this) && (OfferService.instance == null || !OfferService.instance.healthy())) {
            LinearLayout r = hrow(content);
            r.setPadding(dp(14), dp(12), dp(14), dp(12));
            r.setBackground(shape(0x26FF3B30, 14, 0x99FF3B30));
            ((LinearLayout.LayoutParams) r.getLayoutParams()).topMargin = dp(12);
            TextView tv = text(r, t("reader_stuck"), 14, TXT, MED);
            tv.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
            text(r, t("fix"), 14, ROSE, MED);
            r.setOnClickListener(v -> {
                if (OfferService.instance != null) { OfferService.instance.restart(); toast(t("reader_restarted")); show(HOME); }
                else startActivity(new Intent(android.provider.Settings.ACTION_ACCESSIBILITY_SETTINGS));
            });
            return;
        }
        boolean ok = keepAliveOk();
        LinearLayout r = hrow(content);
        r.setPadding(dp(14), dp(12), dp(14), dp(12));
        r.setBackground(shape(ok ? 0x1422C55E : 0x14FACC15, 14, ok ? 0x4022C55E : 0x66FACC15));
        ((LinearLayout.LayoutParams) r.getLayoutParams()).topMargin = dp(12);
        View dot = new View(this);
        dot.setBackground(shape(ok ? MINT : AMBER, 5, 0));
        r.addView(dot, new LinearLayout.LayoutParams(dp(10), dp(10)));
        TextView tv = text(r, ok ? t("health_ok") : t("health_fix"), 14, TXT, MED);
        tv.setPadding(dp(10), 0, 0, 0);
        tv.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
        if (!ok) { icon(r, R.drawable.ic_chevron, SUB, 16); r.setOnClickListener(v -> navigate(SETUP)); }
    }

    // ---- Bento helpers ----
    private LinearLayout bentoTile(ViewGroup parent, int bg, int line) {
        LinearLayout t = new LinearLayout(this);
        t.setOrientation(LinearLayout.VERTICAL);
        t.setPadding(dp(14), dp(14), dp(14), dp(14));
        t.setBackground(shape(bg, 20, line));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.topMargin = dp(10);
        parent.addView(t, lp);
        return t;
    }

    private LinearLayout bentoRow() {
        LinearLayout r = new LinearLayout(this);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.topMargin = dp(10);
        content.addView(r, lp);
        return r;
    }

    private LinearLayout bentoSquare(LinearLayout row, int res, int col, String label, String big, int bigCol, String sub, int subCol) {
        LinearLayout t = new LinearLayout(this);
        t.setOrientation(LinearLayout.VERTICAL);
        t.setPadding(dp(14), dp(14), dp(14), dp(14));
        t.setBackground(shape(SURFACE, 20, LINE));
        t.setMinimumHeight(dp(118));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, 1);
        if (row.getChildCount() > 0) lp.leftMargin = dp(10);
        row.addView(t, lp);
        LinearLayout h = hrow(t);
        icon(h, res, col, 16);
        TextView l = text(h, "  " + label, 12, SUB, REG);
        l.setSingleLine(true);
        TextView b = text(t, big, 24, bigCol, MED);
        b.setPadding(0, dp(8), 0, 0);
        b.setSingleLine(true);
        TextView s = text(t, sub, 12, subCol, REG);
        s.setMaxLines(2);
        return t;
    }

    /** Goal ring: a thick arc on a dark track, with the percentage in the middle. */
    private final class Ring extends View {
        private final float pct; private final int col; private final String big, small;
        private final android.graphics.Paint p = new android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG);
        Ring(android.content.Context c, float pct, int col, String big, String small) {
            super(c); this.pct = Math.max(0, pct); this.col = col; this.big = big; this.small = small;
        }
        @Override protected void onDraw(android.graphics.Canvas cv) {
            float w = getWidth(), h = getHeight(), sw = dp(11), r = Math.min(w, h) / 2f - sw;
            android.graphics.RectF box = new android.graphics.RectF(w / 2 - r, h / 2 - r, w / 2 + r, h / 2 + r);
            p.setStyle(android.graphics.Paint.Style.STROKE); p.setStrokeWidth(sw); p.setStrokeCap(android.graphics.Paint.Cap.ROUND);
            p.setColor(LINE); cv.drawArc(box, 0, 360, false, p);
            p.setColor(col); cv.drawArc(box, -90, 360 * Math.min(1f, pct), false, p);
            p.setStyle(android.graphics.Paint.Style.FILL); p.setTextAlign(android.graphics.Paint.Align.CENTER);
            p.setColor(TXT); p.setTextSize(dp(20)); p.setFakeBoldText(true);
            cv.drawText(big, w / 2, h / 2 + dp(4), p);
            p.setFakeBoldText(false); p.setColor(SUB); p.setTextSize(dp(10));
            cv.drawText(small, w / 2, h / 2 + dp(19), p);
        }
    }

    // ===================== TABS: Hoy · Datos · Seguridad · Ajustes =====================
    private static boolean isTab(String p) {
        return HOME.equals(p) || DATA.equals(p) || SAFETY.equals(p) || SETTINGS.equals(p);
    }

    private static String parentTab(String p) {
        switch (p) {
            case HISTORY: case MAP: return DATA;
            case ZONES: case AVOID: return SAFETY;
            case VEHICLE: case EARN: case HOME_AREA: case MORE: case GUIDE: case SETUP: return SETTINGS;
            default: return isTab(p) ? p : HOME;
        }
    }

    private void tabTitle(String title, String subtitle) {
        TextView tt = text(content, title, 28, TXT, MED);
        tt.setPadding(0, dp(8), 0, 0);
        if (subtitle != null) {
            TextView st = text(content, subtitle, 14, SUB, REG);
            st.setLineSpacing(0, 1.3f);
            st.setPadding(0, dp(6), 0, 0);
        }
    }

    private void drawTabs() {
        tabBar.removeAllViews();
        if (SETUP.equals(page) && !store.configured()) { tabBar.setVisibility(View.GONE); return; }
        tabBar.setVisibility(View.VISIBLE);
        String cur = parentTab(page);
        String[][] tabs = {{HOME, t("tab_today")}, {DATA, t("tab_data")}, {SAFETY, t("tab_safety")}, {SETTINGS, t("tab_settings")}};
        int[] icons = {R.drawable.ic_house, R.drawable.ic_clock, R.drawable.ic_shield, R.drawable.ic_sliders};
        for (int i = 0; i < tabs.length; i++) {
            final String key = tabs[i][0];
            boolean on = key.equals(cur);
            LinearLayout b = new LinearLayout(this);
            b.setOrientation(LinearLayout.VERTICAL);
            b.setGravity(Gravity.CENTER_HORIZONTAL);
            b.setMinimumHeight(dp(52));
            View bar = new View(this);
            if (on) {
                GradientDrawable g = new GradientDrawable(GradientDrawable.Orientation.LEFT_RIGHT, new int[]{ACCENT, GLOW});
                g.setCornerRadius(dp(2));
                bar.setBackground(g);
            }
            LinearLayout.LayoutParams blp = new LinearLayout.LayoutParams(dp(22), dp(3));
            blp.bottomMargin = dp(6);
            b.addView(bar, blp);
            icon(b, icons[i], on ? ACCENT : SUB, 20);
            TextView l = text(b, tabs[i][1], 11, on ? ACCENT : SUB, on ? MED : REG);
            l.setPadding(0, dp(3), 0, 0);
            l.setGravity(Gravity.CENTER);
            l.setLayoutParams(new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
            b.setOnClickListener(v -> { if (!key.equals(page)) navigate(key); });
            tabBar.addView(b, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
        }
    }

    private void segment(String[][] items, String current, java.util.function.Consumer<String> pick) {
        LinearLayout seg = hrow(content);
        seg.setPadding(dp(4), dp(4), dp(4), dp(4));
        seg.setBackground(shape(SURFACE, 14, LINE));
        ((LinearLayout.LayoutParams) seg.getLayoutParams()).topMargin = dp(14);
        for (String[] it : items) {
            boolean on = it[0].equals(current);
            TextView b = text(seg, it[1], 14, on ? ON_ACCENT : SUB, on ? MED : REG);
            b.setGravity(Gravity.CENTER);
            b.setMinHeight(dp(40));
            if (on) b.setBackground(shape(ACCENT, 11, 0));
            b.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
            b.setOnClickListener(v -> pick.accept(it[0]));
        }
    }

    // ---- Datos: Viajes · Semana · Mapa ----
    private void dataTab() {
        tabTitle(t("tab_data"), t("data_sub"));
        segment(new String[][]{{"trips", t("seg_trips")}, {"week", t("seg_week")}, {"map", t("seg_map")}}, dataTab, k -> { dataTab = k; show(DATA); });
        if ("trips".equals(dataTab)) {
            Days.Day d = store.days(1).get(0);
            int mins = (int) Math.round(d.onlineMin);
            LinearLayout r = bentoRow();
            miniTile(r, String.valueOf(d.trips), t("b_trips"));
            miniTile(r, Text.crc(store.todayEarned()), t("b_earned"));
            miniTile(r, mins / 60 + " h " + mins % 60, t("b_online_short"));
        }
        embedded = true;
        try {
            if ("week".equals(dataTab)) { embedded = false; uberWeek(); weekHistory(); bestHours(); embedded = true; weekModule(store.days(7)); }
            else if ("map".equals(dataTab)) mapPage();
            else history();
        } finally { embedded = false; }
    }

    // ---- Seguridad: you decide the risks ----
    private LinearLayout ruleRow(ViewGroup parent, int res, String title, String hint, String tag) {
        LinearLayout r = hrow(parent);
        r.setMinimumHeight(dp(56));
        icon(r, res, ROSE, 20);
        LinearLayout c = new LinearLayout(this);
        c.setOrientation(LinearLayout.VERTICAL);
        c.setPadding(dp(12), dp(8), dp(8), dp(8));
        r.addView(c, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
        text(c, title, 15, TXT, MED);
        text(c, hint, 13, SUB, REG).setPadding(0, dp(2), 0, 0);
        TextView tg = text(r, tag, 10, ROSE, MED);
        tg.setLetterSpacing(0.1f);
        tg.setPadding(dp(8), dp(3), dp(8), dp(3));
        tg.setBackground(shape(0x1FFF3B30, 6, 0));
        return r;
    }

    // ---- Seguridad (Bento): one square per rule. Tap a switch to flip it, tap a number to change it. ----
    private void safetyTab() {
        tabTitle(t("tab_safety"), t("s_sub_short"));
        int zc = store.zones().size();
        LinearLayout r1 = bentoRow();
        ruleSquare(r1, R.drawable.ic_cash_off, ROSE, t("s_cash"), t("s_cash_short"), draft.cashWarn, v -> { draft.cashWarn = !draft.cashWarn; saveSafety(); });
        ruleSquare(r1, R.drawable.ic_alert, ROSE, t("s_uber_alert"), t("s_uber_short"), null, null);
        LinearLayout r2 = bentoRow();
        ruleSquare(r2, R.drawable.ic_shield, AMBER, t("s_new"), t("s_new_short", draft.minRiderTrips), null,
                v -> askNumber(t("min_trips"), String.valueOf(draft.minRiderTrips), s -> draft.minRiderTrips = (int) Math.max(0, Math.round(parse(s, 10)))));
        ruleSquare(r2, R.drawable.ic_shield, ROSE, t("s_unverified"), t("s_unverified_short"), draft.unverifiedNewRed, v -> { draft.unverifiedNewRed = !draft.unverifiedNewRed; saveSafety(); });
        LinearLayout r3 = bentoRow();
        ruleSquare(r3, R.drawable.ic_star, AMBER, t("s_rating"), t("s_rating_short", fmt(draft.minRating)), null,
                v -> askNumber(t("min_rating"), fmt(draft.minRating), s -> draft.minRating = parse(s, 4.7)));
        ruleSquare(r3, R.drawable.ic_pin, ROSE, t("s_zones"), zc > 0 ? t("s_zones_short", zc) : t("no_zones"), null, v -> navigate(ZONES));
        LinearLayout r4 = bentoRow();
        ruleSquare(r4, R.drawable.ic_moon, 0xFFB57CFF, t("s_night"), Commute.clock(draft.nightFromMin) + " – " + Commute.clock(draft.nightToMin), null,
                v -> askNumber(t("s_night_from") + " / " + t("s_night_to"), Commute.clock24(draft.nightFromMin) + " - " + Commute.clock24(draft.nightToMin), s -> {
                    String[] parts = s.split("[-–]");
                    if (parts.length == 2) {
                        int f = Commute.parseClock(parts[0]), to = Commute.parseClock(parts[1]);
                        if (f >= 0) draft.nightFromMin = f;
                        if (to >= 0) draft.nightToMin = to;
                    }
                }));
        ruleSquare(r4, R.drawable.ic_info, AMBER, t("s_high_pay"), t("s_high_short"), draft.checkHighPay, v -> { draft.checkHighPay = !draft.checkHighPay; saveSafety(); });
    }

    private void miniTile(LinearLayout row, String big, String label) {
        LinearLayout t = new LinearLayout(this);
        t.setOrientation(LinearLayout.VERTICAL);
        t.setPadding(dp(12), dp(12), dp(12), dp(12));
        t.setBackground(shape(SURFACE, 16, LINE));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1);
        if (row.getChildCount() > 0) lp.leftMargin = dp(8);
        row.addView(t, lp);
        TextView b = text(t, big, 18, TXT, MED);
        b.setSingleLine(true);
        text(t, label, 11, SUB, REG);
    }

    /** Uber's own weekly summary, with the money split out (detail is fine here: it's money). */
    private void uberWeek() {
        List<Weekly.Week> ws = store.weeks();
        if (ws.isEmpty()) {
            LinearLayout t = bentoTile(content, SURFACE, LINE);
            text(t, t("w_none"), 14, SUB, REG);
            return;
        }
        Weekly.Week w = ws.get(0);
        caps(content, t("w_title", w.label)).setPadding(dp(4), dp(18), 0, 0);
        LinearLayout r1 = bentoRow();
        bentoSquare(r1, R.drawable.ic_star, MINT, t("w_total"), Text.crc(w.total), TXT,
                t("w_split", Text.crc(w.fares), Text.crc(w.incentives)), SUB);
        double ph = w.perHour(), fph = w.faresPerHour();
        bentoSquare(r1, R.drawable.ic_clock, ACCENT, t("w_hour"), Text.crc(ph), ph >= draft.targetPerHour ? MINT : TXT,
                t("w_hour_fares", Text.crc(fph)), fph >= draft.targetPerHour ? MINT : AMBER);
        LinearLayout r2 = bentoRow();
        double kept = w.total - w.fares * (1 - store.keepRatio());
        bentoSquare(r2, R.drawable.ic_bolt, GLOW, t("w_kept"), "≈ " + Text.crc(Math.floor(kept / 100) * 100), TXT, t("w_kept_sub"), SUB);
        int m = (int) Math.round(w.onlineMin);
        bentoSquare(r2, R.drawable.ic_car, ACCENT, t("w_trips", w.trips), m / 60 + " h " + m % 60, TXT,
                w.perTrip() > 0 ? t("w_per_trip", Text.crc(w.perTrip())) : "", SUB);
    }

    /** Previous work weeks, newest first: money, hours, trips and ₡/h, with ▲▼ against the week before. */
    private void weekHistory() {
        List<Days.WeekSum> ws = Days.weeks(store.days(70));
        if (ws.size() < 1) return;
        caps(content, t("w_history")).setPadding(dp(4), dp(18), 0, 0);
        LinearLayout box = bentoTile(content, SURFACE, LINE);
        box.setPadding(dp(14), dp(4), dp(14), dp(4));
        java.text.SimpleDateFormat f = new java.text.SimpleDateFormat("d MMM", new Locale(store.lang()));
        for (int i = 0; i < ws.size() && i < 10; i++) {
            Days.WeekSum w = ws.get(i);
            Days.WeekSum prev = i + 1 < ws.size() ? ws.get(i + 1) : null;
            LinearLayout r = new LinearLayout(this);
            r.setOrientation(LinearLayout.VERTICAL);
            r.setPadding(0, dp(10), 0, dp(10));
            if (i > 0) { View sep = new View(this); sep.setBackgroundColor(LINE); box.addView(sep, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 1)); }
            box.addView(r);
            LinearLayout top = hrow(r);
            TextView lbl = text(top, (i == 0 ? t("w_this") + " · " : "") + f.format(new java.util.Date(w.start)) + " – " + f.format(new java.util.Date(w.start + 6 * Days.DAY)), 13, SUB, REG);
            lbl.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
            text(top, Text.crc(w.earned), 16, TXT, MED);
            int m = (int) Math.round(w.onlineMin);
            double ph = w.perHour();
            String arrow = "";
            int col = SUB;
            if (prev != null && ph > 0 && prev.perHour() > 0) {
                double diff = ph - prev.perHour();
                arrow = (diff >= 0 ? "  ▲ " : "  ▼ ") + Text.crc(Math.abs(diff)) + "/h";
                col = diff >= 0 ? MINT : AMBER;
            }
            LinearLayout bot = hrow(r);
            text(bot, m / 60 + " h " + m % 60 + " · " + t("w_trips", w.trips) + " · " + (ph > 0 ? Text.crc(ph) + "/h" : "—"), 12, SUB, REG);
            if (!arrow.isEmpty()) text(bot, arrow, 12, col, MED);
        }
        note(content, t("w_history_note")).setPadding(dp(4), dp(6), 0, 0);
    }

    /** Weekday × 3-hour grid of what you earn on average, greener = more. */
    private void bestHours() {
        List<Trips.Trip> ts = store.trips(System.currentTimeMillis() - 56L * Days.DAY, System.currentTimeMillis());
        caps(content, t("bh_title")).setPadding(dp(4), dp(18), 0, 0);
        LinearLayout box = bentoTile(content, SURFACE, LINE);
        if (ts.size() < 10) { text(box, t("bh_none"), 13, SUB, REG); return; }
        double[][] g = Days.bestHours(ts);
        double max = 1;
        for (double[] r : g) for (double v : r) max = Math.max(max, v);
        String[] days = "es".equals(store.lang()) ? new String[]{"L", "M", "M", "J", "V", "S", "D"} : new String[]{"M", "T", "W", "T", "F", "S", "S"};
        String[] blocks = {"6", "9", "12", "15", "18", "21"};
        LinearLayout head = hrow(box);
        head.addView(new View(this), new LinearLayout.LayoutParams(dp(26), 1));
        for (String d : days) { TextView tv = text(head, d, 11, SUB, MED); tv.setGravity(Gravity.CENTER); tv.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1)); }
        for (int b = 0; b < 6; b++) {
            LinearLayout row = hrow(box);
            ((LinearLayout.LayoutParams) row.getLayoutParams()).topMargin = dp(4);
            TextView hl = text(row, blocks[b], 11, SUB, REG);
            hl.setLayoutParams(new LinearLayout.LayoutParams(dp(26), ViewGroup.LayoutParams.WRAP_CONTENT));
            for (int d = 0; d < 7; d++) {
                double v = g[d][b];
                TextView cell = text(row, v < 0 ? "" : (v >= 1000 ? Math.round(v / 1000) + "k" : String.valueOf(Math.round(v))), 10, TXT, MED);
                cell.setGravity(Gravity.CENTER);
                cell.setMinHeight(dp(26));
                int alpha = v < 0 ? 0 : (int) (40 + 215 * Math.min(1, v / max));
                cell.setBackground(shape(v < 0 ? SURFACE2 : ((alpha << 24) | (MINT & 0x00FFFFFF)), 6, 0));
                LinearLayout.LayoutParams clp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1);
                clp.leftMargin = dp(2); clp.rightMargin = dp(2);
                cell.setLayoutParams(clp);
            }
        }
        note(content, t("bh_note")).setPadding(dp(4), dp(6), 0, 0);
    }

    private void saveSafety() { store.saveProfile(draft); show(SAFETY); }

    private double parse(String s, double def) {
        try { return Double.parseDouble(s.trim().replace(',', '.')); } catch (Exception e) { return def; }
    }

    private void askNumber(String title, String value, java.util.function.Consumer<String> apply) {
        EditText in = new EditText(this);
        in.setText(value);
        in.setTextColor(TXT);
        in.setSelectAllOnFocus(true);
        in.setPadding(dp(16), dp(12), dp(16), dp(12));
        new android.app.AlertDialog.Builder(this, android.R.style.Theme_DeviceDefault_Dialog_Alert)
                .setTitle(title).setView(in)
                .setPositiveButton(t("save"), (d, w) -> { apply.accept(in.getText().toString()); saveSafety(); })
                .setNegativeButton(t("cancel"), null).show();
    }

    private void ruleSquare(LinearLayout row, int res, int col, String title, String state, Boolean on, View.OnClickListener click) {
        LinearLayout t = new LinearLayout(this);
        t.setOrientation(LinearLayout.VERTICAL);
        t.setPadding(dp(14), dp(14), dp(14), dp(14));
        t.setBackground(shape(SURFACE, 20, LINE));
        t.setMinimumHeight(dp(124));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, 1);
        if (row.getChildCount() > 0) lp.leftMargin = dp(10);
        row.addView(t, lp);
        LinearLayout top = hrow(t);
        LinearLayout ib = iconBox(top, res, col, (col & 0x00FFFFFF) | 0x26000000, 38, 12);
        top.addView(new View(this), new LinearLayout.LayoutParams(0, 1, 1));
        TextView tag = text(top, on == null ? (click == null ? t("always") : "›") : on ? "ON" : "OFF", on == null && click != null ? 18 : 11,
                on == null ? (click == null ? ROSE : SUB) : on ? 0xFF0B0C10 : SUB, MED);
        if (on != null) { tag.setPadding(dp(10), dp(4), dp(10), dp(4)); tag.setBackground(shape(on ? MINT : LINE, 999, 0)); }
        else if (click == null) { tag.setPadding(dp(8), dp(3), dp(8), dp(3)); tag.setBackground(shape(0x26FF3B30, 6, 0)); }
        TextView tt = text(t, title, 14, TXT, MED);
        tt.setPadding(0, dp(10), 0, 0);
        TextView s = text(t, state, 12, SUB, REG);
        s.setMaxLines(2);
        if (click != null) t.setOnClickListener(click);
    }

    // ---- Ajustes (Bento): six squares, each with what it's set to ----
    private void settingsTab() {
        tabTitle(t("tab_settings"), null);
        String veh = draft.isElectric() ? t("tile_vehicle_sub_e", fmt(draft.efficiency)) : t("tile_vehicle_sub", t(draft.type), fmt(draft.efficiency));
        String home = draft.homeTerms.isEmpty() ? "—" : Evaluation.place(draft.homeTerms.split(",")[0].trim());
        LinearLayout r1 = bentoRow();
        ruleSquare(r1, draft.isElectric() ? R.drawable.ic_bolt : R.drawable.ic_car, GLOW, t("q_vehicle"), veh, null, v -> navigate(VEHICLE));
        ruleSquare(r1, R.drawable.ic_star, AMBER, t("set_goals"), Text.crc(draft.targetPerHour) + "/h · " + Text.crc(draft.dailyGoal), null, v -> navigate(EARN));
        LinearLayout r2 = bentoRow();
        ruleSquare(r2, R.drawable.ic_house, ACCENT, t("s_myzone"), home, null, v -> navigate(HOME_AREA));
        ruleSquare(r2, R.drawable.ic_moon, 0xFFB57CFF, t("q_commute"), draft.commute ? t("s_by", Commute.clock(draft.arriveByMin)) : "OFF", null, v -> navigate(HOME_AREA));
        LinearLayout r3 = bentoRow();
        ruleSquare(r3, R.drawable.ic_voice, ACCENT, t("more"), t("set_more_s"), null, v -> navigate(MORE));
        ruleSquare(r3, R.drawable.ic_shield, keepAliveOk() ? MINT : AMBER, t("set_system"), keepAliveOk() ? t("all_ready") : t("needs_attention"), null, v -> navigate(SETUP));
        LinearLayout lr = linkRow(R.drawable.ic_globe, t("set_lang"), store.lang().toUpperCase(Locale.ROOT), v -> {
            String cur = store.lang();
            store.setLang(I18n.ES.equals(cur) ? I18n.EN : I18n.EN.equals(cur) ? I18n.PT : I18n.ES);
            draft = store.profile();
            show(SETTINGS);
        });
        ((LinearLayout.LayoutParams) lr.getLayoutParams()).topMargin = dp(10);
        linkRow(R.drawable.ic_info, t("card_guide"), "", v -> navigate(GUIDE));
        text(content, "Copiloto CR · v" + versionName(), 12, MUTED, REG).setPadding(dp(4), dp(18), 0, 0);
    }

    private void sentenceCard(int res, String title, String sentence, String target) {
        LinearLayout c = card(content, SURFACE, LINE);
        LinearLayout r = hrow(c);
        iconBox(r, res, ACCENT, ACCENT_SOFT, 42, 12);
        LinearLayout col = new LinearLayout(this);
        col.setOrientation(LinearLayout.VERTICAL);
        col.setPadding(dp(12), 0, dp(8), 0);
        r.addView(col, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
        text(col, title, 16, TXT, MED);
        TextView s = text(col, sentence, 13, SUB, REG);
        s.setPadding(0, dp(2), 0, 0);
        icon(r, R.drawable.ic_chevron, SUB, 16);
        c.setOnClickListener(v -> navigate(target));
    }

    private static String pretty(String area) {
        if (area == null || area.isEmpty()) return "—";
        String first = area.split(" - ")[0].toLowerCase(Locale.ROOT);
        StringBuilder b = new StringBuilder();
        for (String w : first.split(" ")) if (!w.isEmpty()) b.append(b.length() > 0 ? " " : "").append(Character.toUpperCase(w.charAt(0))).append(w.substring(1));
        return b.toString();
    }

    private static String route(Store.Best b) { return pretty(b.from) + " → " + pretty(b.to); }

    /** Seven bars, one per day, height by real ₡/h, colour by grade against the hourly goal. */
    private void weekModule(List<Days.Day> week) {
        LinearLayout m = module(t("week"), "week");
        double max = draft.targetPerHour * 1.3;
        boolean any = false;
        for (Days.Day d : week) { max = Math.max(max, d.realPerHour()); any |= d.hasData(); }
        Locale loc = new Locale(store.lang());
        SimpleDateFormat letter = new SimpleDateFormat("EEEEE", loc);
        LinearLayout bars = new LinearLayout(this);
        bars.setGravity(Gravity.BOTTOM);
        LinearLayout.LayoutParams bp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(96));
        bp.rightMargin = dp(8);
        bp.topMargin = dp(4);
        m.addView(bars, bp);
        for (int i = 0; i < week.size(); i++) {
            Days.Day d = week.get(i);
            int g = Days.grade(d, draft.targetPerHour);
            int color = g == Days.GOOD ? MINT : g == Days.OK ? AMBER : g == Days.BAD ? ROSE : LINE2;
            LinearLayout col = new LinearLayout(this);
            col.setOrientation(LinearLayout.VERTICAL);
            col.setGravity(Gravity.BOTTOM | Gravity.CENTER_HORIZONTAL);
            LinearLayout.LayoutParams cp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, 1);
            bars.addView(col, cp);
            View b = new View(this);
            b.setBackground(shape(color, 5, 0));
            int h = g == Days.NO_DATA ? dp(6) : Math.max(dp(8), (int) (dp(70) * d.realPerHour() / max));
            col.addView(b, new LinearLayout.LayoutParams(dp(22), h));
            boolean isToday = i == week.size() - 1;
            TextView l = text(col, letter.format(new Date(d.start)).toUpperCase(loc), 11, isToday ? ACCENT : SUB, isToday ? MED : REG);
            l.setPadding(0, dp(4), 0, 0);
        }
        if (!any) {
            note(m, t("week_empty")).setPadding(0, dp(8), dp(8), 0);
            return;
        }
        Days.Day bestDay = null;
        double sumNet = 0, sumMin = 0;
        for (Days.Day d : week) {
            if (!d.hasData()) continue;
            sumNet += d.net();
            sumMin += d.onlineMin;
            if (bestDay == null || d.realPerHour() > bestDay.realPerHour()) bestDay = d;
        }
        SimpleDateFormat dayName = new SimpleDateFormat("EEEE", loc);
        TextView l1 = text(m, t("week_best_day", dayName.format(new Date(bestDay.start)), Text.crc(bestDay.realPerHour())), 13, TXT, REG);
        l1.setPadding(0, dp(10), 0, 0);
        text(m, t("week_avg", Text.crc(sumNet / (sumMin / 60.0))), 13, SUB, REG).setPadding(0, dp(2), 0, 0);
        Store.Best best = store.bestTrip(week.get(0).start);
        if (best != null) text(m, t("best_trip_week", Text.crc(best.net), route(best)), 13, SUB, REG).setPadding(0, dp(2), dp(8), 0);
    }

    private View progress(ViewGroup parent, float f, int color) {
        LinearLayout track = new LinearLayout(this);
        track.setBackground(shape(0xFF1A3050, 4, 0));
        View fill = new View(this);
        fill.setBackground(shape(color, 4, 0));
        float ff = Math.max(0.02f, Math.min(1f, f));
        track.addView(fill, new LinearLayout.LayoutParams(0, dp(8), ff));
        track.addView(new View(this), new LinearLayout.LayoutParams(0, dp(8), 1f - ff));
        parent.addView(track, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(8)));
        return track;
    }

    private void stat(LinearLayout parent, int color, int n, String label, boolean gapRight) {
        LinearLayout s = new LinearLayout(this);
        s.setOrientation(LinearLayout.VERTICAL);
        s.setGravity(Gravity.CENTER_HORIZONTAL);
        s.setPadding(0, dp(10), 0, dp(10));
        s.setBackground(shape(SURFACE2, 12, 0));
        text(s, String.valueOf(n), 20, TXT, MED);
        LinearLayout lr = hrow(s);
        lr.setPadding(0, dp(2), 0, 0);
        View d = new View(this);
        d.setBackground(shape(color, 4, 0));
        lr.addView(d, new LinearLayout.LayoutParams(dp(7), dp(7)));
        TextView lt = text(lr, label, 11, SUB, REG);
        lt.setPadding(dp(5), 0, 0, 0);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1);
        if (gapRight) lp.rightMargin = dp(8);
        parent.addView(s, lp);
    }

    private void tile(LinearLayout row, int res, String title, String sub, boolean left, View.OnClickListener l) {
        LinearLayout t = new LinearLayout(this);
        t.setOrientation(LinearLayout.VERTICAL);
        t.setPadding(dp(14), dp(14), dp(14), dp(14));
        t.setBackground(shape(SURFACE, 18, LINE));
        icon(t, res, ACCENT, 24);
        TextView tt = text(t, title, 15, TXT, MED);
        tt.setPadding(0, dp(10), 0, 0);
        tt.setMinLines(2);
        TextView st = text(t, sub, 12, SUB, REG);
        st.setPadding(0, dp(2), 0, 0);
        st.setMaxLines(1);
        st.setEllipsize(android.text.TextUtils.TruncateAt.END);
        t.setOnClickListener(l);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1);
        lp.topMargin = dp(10);
        if (left) lp.rightMargin = dp(5); else lp.leftMargin = dp(5);
        row.addView(t, lp);
    }

    private void testSample() {
        Offer o = OfferParser.parse(Samples.escazu());
        if (o == null) return;
        Evaluation e = Evaluation.of(o, store.profile(), store.zones());
        dialog().setTitle(t("sample_title")).setMessage(e.summary()).setPositiveButton(t("ok"), null).show();
    }

    // ===================== SETUP (first run + stay on) =====================
    private void setup() {
        boolean reader = KeepAlive.readerEnabled(this);
        boolean battery = KeepAlive.batteryUnrestricted(this) || KeepAlive.canSelfRepair(this);
        boolean vehicle = store.configured();
        boolean home = !draft.homeTerms.isEmpty();
        boolean[] done = {reader, battery, vehicle, home};
        int current = 0;
        while (current < 4 && done[current]) current++;
        int doneCount = 0;
        for (boolean d : done) if (d) doneCount++;

        LinearLayout top = hrow(content);
        top.setMinimumHeight(dp(44));
        LinearLayout back = hrow(top);
        icon(back, R.drawable.ic_back, SUB, 18);
        text(back, t("back").replace("‹", "").trim(), 14, SUB, REG).setPadding(dp(4), 0, 0, 0);
        back.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
        back.setOnClickListener(v -> show(HOME));
        text(top, t("step", Math.min(current + 1, 4), 4), 13, SUB, REG);

        LinearLayout segs = new LinearLayout(this);
        LinearLayout.LayoutParams sp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(4));
        sp.topMargin = dp(12);
        content.addView(segs, sp);
        for (int i = 0; i < 4; i++) {
            View s = new View(this);
            s.setBackground(shape(i < doneCount ? ACCENT : LINE, 2, 0));
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, dp(4), 1);
            if (i > 0) lp.leftMargin = dp(6);
            segs.addView(s, lp);
        }

        TextView title = text(content, t("setup_title"), 28, TXT, MED);
        title.setPadding(0, dp(22), 0, 0);
        TextView sub = text(content, t("setup_sub"), 15, SUB, REG);
        sub.setLineSpacing(0, 1.3f);
        sub.setPadding(0, dp(10), 0, 0);

        LinearLayout list = card(content, SURFACE, LINE);
        list.setPadding(0, dp(4), 0, dp(4));
        int[] icons = {R.drawable.ic_shield, R.drawable.ic_battery, R.drawable.ic_car, R.drawable.ic_house};
        String[] titles = {t("step_reader"), t("battery"), t("step_vehicle"), t("step_home")};
        String[] subs = {t("step_reader_sub"), t("step_battery_sub"), t("step_vehicle_sub"), t("step_home_sub")};
        View.OnClickListener[] actions = {
                v -> startActivity(new Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)),
                v -> KeepAlive.askBattery(this),
                v -> navigate(VEHICLE),
                v -> navigate(HOME_AREA)};
        for (int i = 0; i < 4; i++) {
            if (i > 0) divider(list, 70);
            LinearLayout r = hrow(list);
            r.setPadding(dp(16), dp(14), dp(16), dp(14));
            if (i == current) r.setBackgroundColor(0x0F4D8DFF);
            LinearLayout circle = new LinearLayout(this);
            circle.setGravity(Gravity.CENTER);
            if (done[i]) {
                circle.setBackground(shape(0x242BD4A4, 20, 0));
                icon(circle, R.drawable.ic_check, MINT, 20);
            } else if (i == current) {
                circle.setBackground(shape(ACCENT, 20, 0));
                icon(circle, icons[i], ON_ACCENT, 20);
            } else {
                circle.setBackground(shape(0x00000000, 20, 0xFF3A3F47));
                icon(circle, icons[i], SUB, 20);
            }
            r.addView(circle, new LinearLayout.LayoutParams(dp(40), dp(40)));
            LinearLayout col = new LinearLayout(this);
            col.setOrientation(LinearLayout.VERTICAL);
            col.setPadding(dp(14), 0, dp(8), 0);
            r.addView(col, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
            text(col, titles[i] + (i == 3 ? "  · " + t("optional") : ""), 15, TXT, MED);
            text(col, done[i] ? t("ready") : subs[i], 13, done[i] ? MINT : SUB, REG).setPadding(0, dp(2), 0, 0);
            if (!done[i]) icon(r, R.drawable.ic_chevron, i == current ? ACCENT : MUTED, 20);
            r.setOnClickListener(actions[i]);
        }

        LinearLayout note = card(content, 0x00000000, LINE);
        LinearLayout nr = hrow(note);
        nr.setGravity(Gravity.TOP);
        icon(nr, R.drawable.ic_info, SUB, 20);
        TextView pt = text(nr, t("privacy"), 13, SUB, REG);
        pt.setLineSpacing(0, 1.3f);
        pt.setPadding(dp(12), 0, 0, 0);

        if (current < 4) {
            final int cur = current;
            primary(content, titles[cur], actions[cur]);
            TextView later = text(content, t("later"), 14, SUB, MED);
            later.setGravity(Gravity.CENTER);
            later.setPadding(0, dp(14), 0, dp(14));
            later.setOnClickListener(v -> show(HOME));
        }

        // Extra protection for phones that switch apps off
        TextView ex = caps(content, t("keep_alive"));
        ex.setPadding(0, dp(28), 0, 0);
        LinearLayout more = card(content, SURFACE, LINE);
        more.setPadding(dp(16), dp(4), dp(16), dp(4));
        LinearLayout ar = hrow(more);
        ar.setPadding(0, dp(14), 0, dp(14));
        TextView at = text(ar, t("autostart"), 15, TXT, REG);
        at.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
        icon(ar, R.drawable.ic_chevron, MUTED, 20);
        ar.setOnClickListener(v -> KeepAlive.openAutostart(this));
        divider(more, 0);
        LinearLayout lr = new LinearLayout(this);
        lr.setOrientation(LinearLayout.VERTICAL);
        lr.setPadding(0, dp(14), 0, dp(14));
        more.addView(lr);
        text(lr, t("lock_recents"), 15, TXT, REG);
        text(lr, t("lock_recents_hint"), 13, SUB, REG).setPadding(0, dp(2), 0, 0);
        divider(more, 0);
        LinearLayout hl = new LinearLayout(this);
        hl.setOrientation(LinearLayout.VERTICAL);
        hl.setPadding(0, dp(14), 0, dp(14));
        more.addView(hl);
        text(hl, t("selfheal"), 15, TXT, REG);
        if (KeepAlive.canSelfRepair(this)) {
            text(hl, t("selfheal_on"), 13, MINT, REG).setPadding(0, dp(2), 0, 0);
        } else {
            text(hl, t("selfheal_hint"), 13, SUB, REG).setPadding(0, dp(2), 0, dp(8));
            TextView cmd = text(hl, KeepAlive.ADB_COMMAND, 12, TXT, Typeface.MONOSPACE);
            cmd.setPadding(dp(12), dp(10), dp(12), dp(10));
            cmd.setBackground(shape(FIELD, 10, 0));
            cmd.setTextIsSelectable(true);
            TextView copy = text(hl, t("copy"), 14, ACCENT, MED);
            copy.setPadding(0, dp(10), 0, 0);
            copy.setOnClickListener(v -> {
                ClipboardManager cm = (ClipboardManager) getSystemService(Context.CLIPBOARD_SERVICE);
                if (cm != null) cm.setPrimaryClip(ClipData.newPlainText("adb", KeepAlive.ADB_COMMAND));
                toast(t("copied"));
            });
        }

        // Diagnostics: what the reader last saw
        TextView dc = caps(content, "Diagnóstico");
        dc.setPadding(0, dp(28), 0, 0);
        LinearLayout dg = card(content, SURFACE, LINE);
        String[][] rows = {{"Lector conectado", store.diag("connected")}, {"Última lectura de Uber", store.diag("seen")},
                {"Última oferta leída", store.diag("offer")}, {"Última lectura de pantalla", store.diag("ocr")},
                {"Último texto que parecía oferta", store.diag("raw")}, {"Último error", store.diag("error")},
                {"Último cierre inesperado", store.diag("crash")}, {"Historial de Uber leído", store.diag("history")}};
        for (String[] r : rows) {
            text(dg, r[0], 12, SUB, REG).setPadding(0, dp(6), 0, 0);
            TextView v = text(dg, r[1].isEmpty() ? "—" : r[1], 13, TXT, Typeface.MONOSPACE);
            v.setTextIsSelectable(true);
        }

        // Learning mode (tunes Uber alert-zone detection)
        TextView lc = caps(content, t("learning"));
        lc.setPadding(0, dp(28), 0, 0);
        LinearLayout lm = card(content, SURFACE, LINE);
        LinearLayout lmr = hrow(lm);
        TextView lmt = text(lmr, t("learning_hint"), 13, SUB, REG);
        lmt.setLineSpacing(0, 1.3f);
        lmt.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
        Switch lsw = styledSwitch(draft.learningMode);
        lmr.addView(lsw);
        lsw.setOnCheckedChangeListener((b, checked) -> {
            Profile p = store.profile();
            p.learningMode = checked;
            store.saveProfile(p);
            draft = p;
        });
        TextView exp = text(lm, t("export_log"), 14, ACCENT, MED);
        exp.setPadding(0, dp(12), 0, 0);
        exp.setOnClickListener(v -> exportLog());
        text(lm, t("learn_size", store.learningKb()), 12, SUB, REG).setPadding(0, dp(4), 0, 0);
    }

    // ===================== VEHICLE =====================
    private void vehicle() {
        backHeader(t("q_vehicle"), t("q_vehicle_sub"));
        int[] icons = {R.drawable.ic_bolt, R.drawable.ic_fuel, R.drawable.ic_drop, R.drawable.ic_leaf, R.drawable.ic_moto};
        LinearLayout row = null;
        for (int i = 0; i < Profile.TYPES.length; i++) {
            if (i % 3 == 0) {
                row = new LinearLayout(this);
                LinearLayout.LayoutParams rp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
                rp.topMargin = dp(i == 0 ? 16 : 8);
                content.addView(row, rp);
            }
            final String type = Profile.TYPES[i];
            boolean sel = type.equals(draft.type);
            LinearLayout b = new LinearLayout(this);
            b.setOrientation(LinearLayout.VERTICAL);
            b.setGravity(Gravity.CENTER);
            b.setPadding(dp(4), dp(14), dp(4), dp(14));
            GradientDrawable g = shape(sel ? ACCENT_SOFT : SURFACE, 16, 0);
            g.setStroke(dp(sel ? 1.5f : 1), sel ? ACCENT : LINE);
            b.setBackground(g);
            icon(b, icons[i], sel ? ACCENT : SUB, 26);
            text(b, t(type), 13, sel ? TXT : SUB, MED).setPadding(0, dp(8), 0, 0);
            b.setOnClickListener(v -> changeType(type));
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1);
            if (i % 3 != 0) lp.leftMargin = dp(8);
            row.addView(b, lp);
        }
        if (Profile.TYPES.length % 3 != 0 && row != null) {
            row.addView(new View(this), new LinearLayout.LayoutParams(0, 1, 3 - Profile.TYPES.length % 3));
        }

        boolean ev = draft.isElectric();
        LinearLayout a = card(content, SURFACE, LINE);
        a.setPadding(dp(16), dp(4), dp(8), dp(4));
        EditText eff = unitRowH(a, t("efficiency"), fmt(draft.efficiency), ev ? "km/kWh" : "km/l", false, "eff");
        EditText price = unitRowH(a, t("energy_price"), fmt(draft.energyPrice), ev ? "₡/kWh" : "₡/l", true, "price");
        EditText maint = unitRowH(a, t("maintenance"), fmt(draft.maintPerKm), "₡/km", true, "maint");

        LinearLayout extra = card(content, SURFACE, LINE);
        extra.setPadding(dp(16), dp(4), dp(8), dp(4));
        EditText fixed = unitRowH(extra, t("fixed_s"), fmt(draft.fixedPerHour), "₡/h", false, "fixed");
        EditText fee = unitRowH(extra, t("fee_s"), fmt(draft.feePercent), "%", true, "fee");
        note(content, t("estimates")).setPadding(dp(4), dp(10), 0, 0);

        primary(content, t("save"), v -> {
            draft.efficiency = val(eff, draft.efficiency);
            draft.energyPrice = val(price, draft.energyPrice);
            draft.maintPerKm = val(maint, draft.maintPerKm);
            draft.fixedPerHour = Math.max(0, val(fixed, 0));
            draft.feePercent = Math.max(0, val(fee, 0));
            store.saveProfile(draft);
            toast(t("saved"));
            show(parentTab(page));
        });
    }

    private void changeType(String type) {
        Profile d = Profile.defaults(type);
        draft.type = type;
        draft.efficiency = d.efficiency;
        draft.energyPrice = d.energyPrice;
        draft.maintPerKm = d.maintPerKm;
        show(VEHICLE);
    }

    // ===================== ¿CUÁNTO QUIERES GANAR? =====================
    private void earn() {
        backHeader(t("q_earn"), t("q_earn_sub"));

        // Hourly goal (slider)
        LinearLayout g = card(content, SURFACE, LINE);
        g.setPadding(dp(16), dp(6), dp(8), dp(14));
        LinearLayout gh = hrow(g);
        TextView gl = text(gh, t("goal_hour"), 15, TXT, MED);
        helpButton(gh, "hour");
        gl.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
        TextView gv = text(gh, Text.crc(draft.targetPerHour), 24, TXT, LIGHT);
        gv.setPadding(0, 0, dp(8), 0);
        SeekBar sb = new SeekBar(this);
        sb.setMax(70); // 3.000 .. 10.000 in steps of 100
        sb.setProgress((int) Math.round((Math.max(3000, Math.min(10000, draft.targetPerHour)) - 3000) / 100));
        sb.setProgressTintList(ColorStateList.valueOf(ACCENT));
        sb.setThumbTintList(ColorStateList.valueOf(TXT));
        LinearLayout.LayoutParams sbp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(40));
        sbp.rightMargin = dp(8);
        g.addView(sb, sbp);
        TextView practice = note(g, t("earn_practice", Text.crc(draft.targetPerHour / 2)));

        // Amber band
        LinearLayout am = card(content, SURFACE, LINE);
        am.setPadding(dp(16), dp(6), dp(8), dp(12));
        EditText amber = unitRowH(am, t("amber_s"), fmt(Math.round(draft.marginalFraction * 100)), "%", false, "amber");
        TextView amberLine = note(am, t("amber_line", Text.crc(draft.targetPerHour * draft.marginalFraction), Text.crc(draft.targetPerHour)));

        // Daily goal
        LinearLayout d = card(content, SURFACE, LINE);
        d.setPadding(dp(16), dp(6), dp(8), dp(12));
        EditText daily = unitRowH(d, t("daily_goal").split(",")[0].replace("Meta diaria", "Meta del día"), fmt(draft.dailyGoal), "₡", false, "day");
        note(d, t("day_goal_line"));

        // Big trip
        LinearLayout b = card(content, SURFACE, LINE);
        b.setPadding(dp(16), dp(6), dp(8), dp(12));
        EditText chunk = unitRowH(b, t("chunk"), fmt(Math.round(draft.chunkFraction * 100)), "%", false, "big");
        TextView bigLine = note(b, t("big_line", Text.crc(draft.dailyGoal), Text.crc(draft.dailyGoal * draft.chunkFraction)));

        sb.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override public void onProgressChanged(SeekBar s, int p, boolean fromUser) {
                draft.targetPerHour = 3000 + p * 100;
                gv.setText(Text.crc(draft.targetPerHour));
                practice.setText(t("earn_practice", Text.crc(draft.targetPerHour / 2)));
                double f = Math.max(0.3, Math.min(0.95, val(amber, 65) / 100.0));
                amberLine.setText(t("amber_line", Text.crc(draft.targetPerHour * f), Text.crc(draft.targetPerHour)));
            }
            @Override public void onStartTrackingTouch(SeekBar s) {}
            @Override public void onStopTrackingTouch(SeekBar s) {}
        });
        android.text.TextWatcher live = new android.text.TextWatcher() {
            @Override public void beforeTextChanged(CharSequence c, int a, int b2, int c2) {}
            @Override public void onTextChanged(CharSequence c, int a, int b2, int c2) {}
            @Override public void afterTextChanged(android.text.Editable e) {
                double dg = val(daily, draft.dailyGoal), f = Math.max(0.02, Math.min(0.5, val(chunk, 10) / 100.0));
                bigLine.setText(t("big_line", Text.crc(dg), Text.crc(dg * f)));
            }
        };
        daily.addTextChangedListener(live);
        amber.addTextChangedListener(new android.text.TextWatcher() {
            @Override public void beforeTextChanged(CharSequence c, int a, int b2, int c2) {}
            @Override public void onTextChanged(CharSequence c, int a, int b2, int c2) {}
            @Override public void afterTextChanged(android.text.Editable e) {
                double f = Math.max(0.3, Math.min(0.95, val(amber, 65) / 100.0));
                amberLine.setText(t("amber_line", Text.crc(draft.targetPerHour * f), Text.crc(draft.targetPerHour)));
            }
        });
        chunk.addTextChangedListener(live);

        // What the driver's own offers say
        LinearLayout adv = card(content, 0x14DCD0FF, 0x59DCD0FF);
        LinearLayout ah = hrow(adv);
        icon(ah, R.drawable.ic_clock, ACCENT, 16);
        TextView at = text(ah, t("your_offers_say"), 11, ACCENT, MED);
        at.setLetterSpacing(0.12f);
        at.setPadding(dp(8), 0, 0, 0);
        try {
            Market.GoalAdvice a = Market.advice(store.recentNetPerHour(), draft.targetPerHour);
            if (a != null) {
                TextView t1 = text(adv, t("advice", a.offers, a.pctReaching, Text.crc(a.median)), 14, TXT, REG);
                t1.setLineSpacing(0, 1.3f);
                t1.setPadding(0, dp(8), 0, 0);
                if (a.suggested > 0) note(adv, t("advice_suggest", Text.crc(a.suggested))).setTextColor(AMBER);
            } else {
                note(adv, t("advice_wait")).setPadding(0, dp(8), 0, 0);
            }
        } catch (Exception ignored) {}

        // What TOP means today
        LinearLayout tp = card(content, SURFACE, LINE);
        tp.setOrientation(LinearLayout.HORIZONTAL);
        tp.setGravity(Gravity.CENTER_VERTICAL);
        tp.setPadding(dp(16), dp(8), dp(8), dp(8));
        topPill(tp);
        try {
            List<double[]> hist = store.marketHistory();
            int hour = java.util.Calendar.getInstance().get(java.util.Calendar.HOUR_OF_DAY);
            String bar = Text.crc(Market.topPerKm(hist, hour));
            TextView th = text(tp, Market.learned(hist) ? t("top_hint_learned", bar) : t("top_hint_research", bar), 13, SUB, REG);
            th.setPadding(dp(12), 0, 0, 0);
            th.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
        } catch (Exception ignored) {}
        helpButton(tp, "top");

        primary(content, t("save"), v -> {
            draft.dailyGoal = Math.max(0, val(daily, 30000));
            draft.chunkFraction = Math.max(0.02, Math.min(0.5, val(chunk, 10) / 100.0));
            draft.marginalFraction = Math.max(0.3, Math.min(0.95, val(amber, 65) / 100.0));
            store.saveProfile(draft);
            toast(t("saved"));
            show(parentTab(page));
        });
    }

    // ===================== ¿QUÉ EVITAR? =====================
    private void avoid() {
        backHeader(t("q_avoid"), t("q_avoid_sub"));
        LinearLayout c = card(content, SURFACE, LINE);
        c.setPadding(dp(16), dp(4), dp(8), dp(4));
        Switch cash = switchRow(c, R.drawable.ic_cash_off, ROSE, t("avoid_cash"), t("avoid_cash_hint"), draft.avoidCash, "cash");
        cash.setOnCheckedChangeListener((b, checked) -> draft.avoidCash = checked);

        LinearLayout r = card(content, SURFACE, LINE);
        r.setPadding(dp(16), dp(4), dp(8), dp(4));
        EditText minTrips = unitRowH(r, t("min_trips"), String.valueOf(draft.minRiderTrips), t("trips"), false, "trips");
        EditText minRating = unitRowH(r, t("min_rating"), fmt(draft.minRating), "★", true, "rating");
        Switch unv = switchRow(r, R.drawable.ic_shield, ROSE, t("unverified_red"), t("unverified_red_hint"), draft.unverifiedNewRed, null);
        unv.setOnCheckedChangeListener((b, checked) -> draft.unverifiedNewRed = checked);

        int zc = store.zones().size();
        LinearLayout z = linkRow(R.drawable.ic_pin, t("zones_row"), zc > 0 ? String.valueOf(zc) : t("no_zones"), v -> {
            saveAvoid(minTrips, minRating);
            navigate(ZONES);
        });
        helpButton(z, "zones");

        primary(content, t("save"), v -> {
            saveAvoid(minTrips, minRating);
            toast(t("saved"));
            show(parentTab(page));
        });
    }

    private void saveAvoid(EditText minTrips, EditText minRating) {
        draft.minRiderTrips = (int) Math.max(0, val(minTrips, 10));
        draft.minRating = val(minRating, 4.7);
        store.saveProfile(draft);
    }

    // ===================== ¿DÓNDE VIVES? =====================
    private void homeArea() {
        backHeader(t("q_home"), t("q_home_sub"));
        LinearLayout c = card(content, SURFACE, LINE);
        c.setPadding(dp(16), dp(4), dp(8), dp(14));
        LinearLayout lh = hrow(c);
        TextView ll = text(lh, t("home_area_label"), 15, TXT, MED);
        ll.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
        helpButton(lh, "homeplace");
        EditText homeTerms = input(draft.homeTerms, CAPS);
        homeTerms.setHint("ALAJUELA");
        LinearLayout.LayoutParams hp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(48));
        hp.rightMargin = dp(8);
        c.addView(homeTerms, hp);
        note(c, t("place_type_hint")).setPadding(0, dp(8), dp(8), 0);
        attachSuggest(c, homeTerms);

        // ---- Camino a casa ----
        LinearLayout cm = card(content, SURFACE, LINE);
        cm.setPadding(dp(16), dp(4), dp(8), dp(4));
        Switch cOn = switchRow(cm, R.drawable.ic_house, ACCENT, t("c_title"), t("c_title_hint"), draft.commute, null);
        EditText cFrom = unitRowH(cm, t("c_from"), Commute.clock24(draft.commuteStartMin), "", true, null);
        EditText cBy = unitRowH(cm, t("c_by"), Commute.clock24(draft.arriveByMin), "", true, null);
        EditText cMax = unitRowH(cm, t("c_max"), String.valueOf(draft.maxExtraMin), "min", true, null);
        cMax.setInputType(NUM);
        Switch cDark = switchRow(cm, R.drawable.ic_moon, ROSE, t("c_dark_rule"), t("c_dark_rule_hint"), draft.strictAfterDark, null);
        Switch cWeek = switchRow(cm, R.drawable.ic_clock, ACCENT, t("c_weekdays"), null, draft.commuteWeekdays, null);
        Runnable keep = () -> {
            draft.commute = cOn.isChecked();
            int f = Commute.parseClock(cFrom.getText().toString()), b = Commute.parseClock(cBy.getText().toString());
            if (f >= 0) draft.commuteStartMin = f;
            if (b >= 0) draft.arriveByMin = b;
            draft.maxExtraMin = (int) Math.max(5, val(cMax, 30));
            draft.strictAfterDark = cDark.isChecked();
            draft.commuteWeekdays = cWeek.isChecked();
        };
        boolean pinned = draft.homeLat != 0;
        linkRow(R.drawable.ic_pin, t("c_pin"), pinned ? t("c_pinned") : t("c_not_pinned"), v -> { keep.run(); pinHome(); });
        if (draft.commute && !backgroundLocationOk()) {
            linkRow(R.drawable.ic_alert, t("c_allow_always"), "", v -> {
                keep.run(); store.saveProfile(draft);
                startActivity(new Intent(android.provider.Settings.ACTION_APPLICATION_DETAILS_SETTINGS, android.net.Uri.parse("package:" + getPackageName())));
            });
        }
        note(content, t("c_gps_note")).setPadding(dp(4), dp(8), 0, 0);

        LinearLayout a = card(content, SURFACE, LINE);
        a.setPadding(dp(16), dp(4), dp(8), dp(4));
        EditText after = unitRowH(a, t("auto_hour"), draft.headingHomeAfter >= 0 ? String.valueOf(draft.headingHomeAfter) : "", "h", false, "autohour");
        after.setInputType(NUM);
        EditText maxPickup = unitRowH(a, t("max_pickup_s"), fmt(draft.maxPickupKm), "km", true, "pickup");
        EditText maxTrip = unitRowH(a, t("max_trip_s"), fmt(draft.maxTripKm), "km", true, "triplen");
        EditText maxTime = unitRowH(a, t("max_time_s"), String.valueOf(draft.maxTotalMin), "min", true, "maxtime");
        maxTime.setInputType(NUM);
        note(content, t("no_limit")).setPadding(dp(4), dp(8), 0, 0);

        primary(content, t("save"), v -> {
            draft.homeTerms = Places.normalize(homeTerms.getText().toString(), store.recentPlaces(80));
            int h = (int) val(after, -1);
            draft.headingHomeAfter = h >= 0 && h <= 23 && !after.getText().toString().trim().isEmpty() ? h : -1;
            draft.maxPickupKm = Math.max(0, val(maxPickup, 0));
            draft.maxTripKm = Math.max(0, val(maxTrip, 0));
            draft.maxTotalMin = (int) Math.max(0, val(maxTime, 0));
            keep.run();
            store.saveProfile(draft);
            if (draft.commute && !locationOk()) requestPermissions(new String[]{android.Manifest.permission.ACCESS_FINE_LOCATION,
                    android.Manifest.permission.ACCESS_COARSE_LOCATION}, 41);
            toast(t("saved"));
            show(parentTab(page));
        });
    }

    // ---- location for Camino a casa ----
    private boolean locationOk() {
        return checkSelfPermission(android.Manifest.permission.ACCESS_FINE_LOCATION) == android.content.pm.PackageManager.PERMISSION_GRANTED
                || checkSelfPermission(android.Manifest.permission.ACCESS_COARSE_LOCATION) == android.content.pm.PackageManager.PERMISSION_GRANTED;
    }

    private boolean backgroundLocationOk() {
        if (!locationOk()) return false;
        if (android.os.Build.VERSION.SDK_INT < 29) return true;
        return checkSelfPermission(android.Manifest.permission.ACCESS_BACKGROUND_LOCATION) == android.content.pm.PackageManager.PERMISSION_GRANTED;
    }

    private boolean pinAfterPermission;

    @SuppressWarnings("MissingPermission")
    private void pinHome() {
        if (!locationOk()) {
            pinAfterPermission = true;
            requestPermissions(new String[]{android.Manifest.permission.ACCESS_FINE_LOCATION, android.Manifest.permission.ACCESS_COARSE_LOCATION}, 42);
            return;
        }
        android.location.LocationManager lm = (android.location.LocationManager) getSystemService(LOCATION_SERVICE);
        if (lm == null) return;
        toast(t("c_pinning"));
        android.location.LocationListener[] one = new android.location.LocationListener[1];
        one[0] = loc -> {
            try { lm.removeUpdates(one[0]); } catch (Exception ignored) {}
            if (draft.homeLat != 0 && System.currentTimeMillis() - pinnedAt < 60_000) return; // already done by the other provider
            pinnedAt = System.currentTimeMillis();
            draft.homeLat = loc.getLatitude();
            draft.homeLng = loc.getLongitude();
            store.saveProfile(draft);
            toast(t("c_pinned_ok"));
            show(HOME_AREA);
        };
        try {
            if (lm.isProviderEnabled(android.location.LocationManager.GPS_PROVIDER))
                lm.requestLocationUpdates(android.location.LocationManager.GPS_PROVIDER, 0L, 0f, one[0], getMainLooper());
            else lm.requestLocationUpdates(android.location.LocationManager.NETWORK_PROVIDER, 0L, 0f, one[0], getMainLooper());
        } catch (Exception ex) { toast(t("c_gps_off")); }
    }

    private long pinnedAt;

    @Override
    public void onRequestPermissionsResult(int code, String[] perms, int[] res) {
        super.onRequestPermissionsResult(code, perms, res);
        if (code == 42 && pinAfterPermission && locationOk()) { pinAfterPermission = false; pinHome(); }
        else if ((code == 41 || code == 42) && locationOk()) show(HOME_AREA);
    }

    // ===================== PANTALLA Y VOZ =====================
    private void more() {
        backHeader(t("more"), null);
        LinearLayout c = card(content, SURFACE, LINE);
        c.setPadding(dp(16), dp(4), dp(8), dp(4));
        Switch bub = switchRow(c, R.drawable.ic_shield, ACCENT, t("bubble"), null, draft.showBubble, "bubble");
        bub.setOnCheckedChangeListener((b, checked) -> draft.showBubble = checked);
        divider(c, 0);
        Switch rem = switchRow(c, R.drawable.ic_clock, ACCENT, t("remind_end"), null, draft.remindEnd, "remind");
        rem.setOnCheckedChangeListener((b, checked) -> draft.remindEnd = checked);
        divider(c, 0);
        Switch shift = switchRow(c, R.drawable.ic_car, ACCENT, t("shift_mode"), t("shift_mode_sub"), draft.shiftMode, "shift");
        shift.setOnCheckedChangeListener((b, checked) -> draft.shiftMode = checked);

        // Faster trigger: Uber's own notifications
        boolean notif = notificationsAllowed();
        LinearLayout nr = linkRow(R.drawable.ic_bolt, t("notif_title"), notif ? t("all_ready") : t("notif_off"), v -> {
            try { startActivity(new Intent(android.provider.Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS)); } catch (Exception ignored) {}
        });
        ((ImageView) nr.getChildAt(0)).setImageTintList(ColorStateList.valueOf(notif ? MINT : AMBER));
        helpButton(nr, "notif");

        LinearLayout vh = hrow(content);
        vh.setPadding(dp(4), dp(22), 0, 0);
        TextView vt = caps(vh, t("voice"));
        vt.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
        helpButton(vh, "voice");
        segmented(content, new String[]{t("voice_off"), t("voice_warn"), t("voice_all")},
                Math.max(0, Math.min(2, draft.voiceMode)), i -> draft.voiceMode = i);

        TextView test = text(content, t("test"), 14, ACCENT, MED);
        test.setPadding(dp(4), dp(22), 0, dp(4));
        test.setMinHeight(dp(44));
        test.setOnClickListener(v -> testSample());

        primary(content, t("save"), v -> {
            store.saveProfile(draft);
            toast(t("saved"));
            show(parentTab(page));
        });
    }

    // ===================== CÓMO LEER LA TARJETA =====================
    private void guide() {
        backHeader(t("card_guide"), t("card_guide_sub"));

        // Example: a rainbow + TOP card, exactly like the one over Uber
        LinearLayout frame = new LinearLayout(this);
        frame.setPadding(dp(2), dp(2), dp(2), dp(2));
        GradientDrawable rb = new GradientDrawable(GradientDrawable.Orientation.TL_BR,
                new int[]{0xFFFF5F6D, 0xFFFFC371, 0xFFF9F871, 0xFF3DDC97, 0xFF38BDF8, 0xFFA78BFA, 0xFFF472B6});
        rb.setCornerRadius(dp(20));
        frame.setBackground(rb);
        LinearLayout.LayoutParams fp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        fp.topMargin = dp(16);
        content.addView(frame, fp);
        LinearLayout cardv = new LinearLayout(this);
        cardv.setOrientation(LinearLayout.VERTICAL);
        cardv.setPadding(dp(16), dp(14), dp(16), dp(14));
        cardv.setBackground(shape(0xFF0E1013, 18, 0));
        frame.addView(cardv, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        LinearLayout top = hrow(cardv);
        icon(top, R.drawable.ic_star, 0xFFF9F871, 22);
        TextView amt = text(top, "₡3.100", 30, TXT, MED);
        amt.setPadding(dp(10), 0, dp(8), 0);
        topPill(top);
        TextView right = text(top, "30 min · 10 km", 13, 0xFF8B93A1, REG);
        right.setGravity(Gravity.END);
        right.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
        android.widget.FrameLayout barBox = new android.widget.FrameLayout(this);
        LinearLayout.LayoutParams bbp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(14));
        bbp.topMargin = dp(10);
        cardv.addView(barBox, bbp);
        View track = new View(this);
        track.setBackground(shape(0xFF242830, 4, 0));
        barBox.addView(track, new android.widget.FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(8), Gravity.CENTER_VERTICAL));
        LinearLayout fillRow = new LinearLayout(this);
        barBox.addView(fillRow, new android.widget.FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(8), Gravity.CENTER_VERTICAL));
        View fill = new View(this);
        GradientDrawable fg = new GradientDrawable(GradientDrawable.Orientation.LEFT_RIGHT,
                new int[]{0xFFFF5F6D, 0xFFFFC371, 0xFFF9F871, 0xFF3DDC97, 0xFF38BDF8, 0xFFA78BFA});
        fg.setCornerRadius(dp(4));
        fill.setBackground(fg);
        fillRow.addView(fill, new LinearLayout.LayoutParams(0, dp(8), 62));
        fillRow.addView(new View(this), new LinearLayout.LayoutParams(0, dp(8), 38));
        LinearLayout markRow = new LinearLayout(this);
        barBox.addView(markRow, new android.widget.FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(14)));
        markRow.addView(new View(this), new LinearLayout.LayoutParams(0, dp(14), 1));
        View mark = new View(this);
        mark.setBackgroundColor(0xFFEEF1F5);
        markRow.addView(mark, new LinearLayout.LayoutParams(dp(2), dp(14)));
        markRow.addView(new View(this), new LinearLayout.LayoutParams(0, dp(14), 1));
        text(cardv, "4,94 · 1.448 " + t("trips"), 12, 0xFF8B93A1, REG).setPadding(0, dp(10), 0, 0);

        // What each part means
        LinearLayout ex = card(content, SURFACE, LINE);
        guideRow(ex, "₡3.100", t("guide_amount"));
        guideRow(ex, "▏", t("guide_bar"));
        LinearLayout tr = hrow(ex);
        tr.setPadding(0, dp(8), 0, dp(8));
        LinearLayout tl = new LinearLayout(this);
        tr.addView(tl, new LinearLayout.LayoutParams(dp(76), ViewGroup.LayoutParams.WRAP_CONTENT));
        topPill(tl);
        TextView tt = text(tr, t("guide_top"), 14, SUB, REG);
        tt.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
        guideRow(ex, "30 min", t("guide_time"));
        guideRow(ex, "→", t("guide_route"));

        // Colours
        caps(content, t("colors")).setPadding(dp(4), dp(22), 0, 0);
        LinearLayout cl = card(content, SURFACE, LINE);
        cl.setPadding(dp(16), dp(4), dp(16), dp(4));
        colorRow(cl, 0, t("c_rainbow"), false);
        colorRow(cl, MINT, t("c_green"), true);
        colorRow(cl, AMBER, t("c_amber"), true);
        colorRow(cl, ROSE, t("c_rose"), true);
        colorRow(cl, 0xFFB3261E, t("c_red"), true);
        note(content, t("c_bubble")).setPadding(dp(4), dp(12), dp(4), 0);
    }

    private void guideRow(ViewGroup parent, String left, String right) {
        LinearLayout r = hrow(parent);
        r.setPadding(0, dp(8), 0, dp(8));
        r.setGravity(Gravity.TOP);
        TextView l = text(r, left, 15, TXT, MED);
        l.setLayoutParams(new LinearLayout.LayoutParams(dp(76), ViewGroup.LayoutParams.WRAP_CONTENT));
        TextView rt = text(r, right, 14, SUB, REG);
        rt.setLineSpacing(0, 1.3f);
        rt.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
    }

    private void colorRow(ViewGroup parent, int color, String label, boolean divider) {
        if (divider) divider(parent, 0);
        LinearLayout r = hrow(parent);
        r.setPadding(0, dp(12), 0, dp(12));
        View sw = new View(this);
        if (color == 0) {
            GradientDrawable g = new GradientDrawable(GradientDrawable.Orientation.LEFT_RIGHT,
                    new int[]{0xFFFF5F6D, 0xFFF9F871, 0xFF3DDC97, 0xFF38BDF8, 0xFFA78BFA});
            g.setCornerRadius(dp(5));
            sw.setBackground(g);
        } else sw.setBackground(shape(color, 5, 0));
        r.addView(sw, new LinearLayout.LayoutParams(dp(28), dp(10)));
        TextView t1 = text(r, label, 14, TXT, REG);
        t1.setPadding(dp(12), 0, 0, 0);
    }

    // ===================== ZONES =====================
    private void zones() {
        backHeader(t("tile_zones"), t("zones_sub"));
        List<Zone> all = store.zones();
        if (all.isEmpty()) {
            text(content, t("no_zones"), 18, SUB, LIGHT).setPadding(0, dp(24), 0, 0);
        } else {
            LinearLayout list = card(content, SURFACE, LINE);
            list.setPadding(0, dp(4), 0, dp(4));
            ((LinearLayout.LayoutParams) list.getLayoutParams()).topMargin = dp(18);
            for (int i = 0; i < all.size(); i++) {
                final int idx = i;
                Zone z = all.get(i);
                if (i > 0) divider(list, 72);
                boolean danger = Zone.DANGER.equals(z.level);
                boolean night = z.startHour >= 0 && z.endHour >= 0 && (z.startHour >= 18 || z.endHour <= 6);
                LinearLayout r = hrow(list);
                r.setPadding(dp(16), dp(14), dp(16), dp(14));
                iconBox(r, danger ? R.drawable.ic_shield : night ? R.drawable.ic_moon : R.drawable.ic_pin,
                        danger ? ROSE : AMBER, danger ? 0x24F87171 : 0x24FBBF24, 42, 12);
                LinearLayout col = new LinearLayout(this);
                col.setOrientation(LinearLayout.VERTICAL);
                col.setPadding(dp(14), 0, dp(8), 0);
                r.addView(col, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
                LinearLayout tl = hrow(col);
                text(tl, z.label, 15, TXT, MED);
                if (z.suggested) {
                    TextView tag = text(tl, t("suggested"), 10, ACCENT, MED);
                    tag.setLetterSpacing(0.08f);
                    tag.setPadding(dp(6), dp(1), dp(6), dp(1));
                    tag.setBackground(shape(ACCENT_SOFT, 6, 0));
                    ((LinearLayout.LayoutParams) tag.getLayoutParams()).leftMargin = dp(8);
                }
                text(col, t(danger ? "level_danger" : "level_caution") + " · " + sideText(z) + " · " + hoursText(z), 13, SUB, REG)
                        .setPadding(0, dp(2), 0, 0);
                if (z.suggested && !z.note.isEmpty()) {
                    TextView nt = text(col, z.note, 12, MUTED, REG);
                    nt.setPadding(0, dp(2), 0, 0);
                    nt.setLineSpacing(0, 1.2f);
                }
                icon(r, R.drawable.ic_chevron, MUTED, 20);
                r.setOnClickListener(v -> editZone(idx, null));
            }
        }

        // Quick add from recent offers
        List<String> places = store.recentPlaces(8);
        if (!places.isEmpty()) {
            LinearLayout qa = card(content, 0x00000000, 0xFF3A3F47);
            text(qa, t("quick_add"), 15, TXT, MED);
            text(qa, t("quick_add_hint"), 13, SUB, REG).setPadding(0, dp(4), 0, dp(6));
            for (String place : places) {
                LinearLayout chip = hrow(qa);
                chip.setPadding(dp(12), dp(10), dp(12), dp(10));
                chip.setBackground(shape(SURFACE, 12, LINE));
                ((LinearLayout.LayoutParams) chip.getLayoutParams()).topMargin = dp(6);
                icon(chip, R.drawable.ic_plus, ACCENT, 16);
                TextView ct = text(chip, place, 13, TXT, MED);
                ct.setPadding(dp(8), 0, 0, 0);
                chip.setOnClickListener(v -> pickPrecision(place));
            }
        }
        primary(content, "+  " + t("zone_new"), v -> editZone(-1, null));
    }

    /** One place from an offer → zone at the chosen precision (neighbourhood, district or canton). */
    private void pickPrecision(String place) {
        List<String> seg = Zone.segments(place);
        if (seg.isEmpty()) return;
        String[] options = new String[Math.min(3, seg.size())];
        String[] values = new String[options.length];
        String[] keys = {"mark_canton", "mark_district", "mark_exact"};
        for (int i = 0; i < options.length; i++) {
            List<String> tail = seg.subList(seg.size() - 1 - i, seg.size());
            values[i] = String.join(" - ", tail);
            options[i] = t(keys[i]) + "\n" + values[i];
        }
        dialog().setTitle(t("mark_how")).setItems(options, (d, which) -> editZone(-1, values[which])).show();
    }

    private String sideText(Zone z) {
        return t(Zone.PICKUP.equals(z.appliesTo) ? "side_pickup_only" : Zone.DROPOFF.equals(z.appliesTo) ? "side_dropoff_only" : "side_both");
    }

    private String hoursText(Zone z) {
        if (z.startHour < 0 || z.endHour < 0 || z.startHour == z.endHour) return t("all_day");
        return String.format(Locale.US, "%02d:00–%02d:00", z.startHour, z.endHour);
    }

    private void editZone(int index, String presetPlace) {
        List<Zone> all = store.zones();
        Zone z = index >= 0 ? all.get(index) : new Zone();
        if (index < 0 && presetPlace != null) {
            z.terms = presetPlace;
            z.label = presetPlace;
            z.level = Zone.CAUTION;
        }
        final int[] level = {Zone.CAUTION.equals(z.level) ? 1 : 0};
        final int[] side = {Zone.PICKUP.equals(z.appliesTo) ? 1 : Zone.DROPOFF.equals(z.appliesTo) ? 2 : 0};

        LinearLayout f = new LinearLayout(this);
        f.setOrientation(LinearLayout.VERTICAL);
        f.setPadding(dp(22), dp(4), dp(22), dp(8));
        EditText terms = field(f, t("zone_place"), z.terms, CAPS);
        terms.setHint("HATILLO");
        attachSuggest(f, terms);
        EditText name = field(f, t("zone_name"), z.label, PLAIN);
        segmented(f, new String[]{t("level_danger"), t("level_caution")}, level[0], i -> level[0] = i);
        segmented(f, new String[]{t("side_both"), t("side_pickup_only"), t("side_dropoff_only")}, side[0], i -> side[0] = i);
        EditText from = field(f, t("hours_from"), z.startHour >= 0 ? String.valueOf(z.startHour) : "", NUM);
        EditText to = field(f, t("hours_to"), z.endHour >= 0 ? String.valueOf(z.endHour) : "", NUM);
        EditText note = field(f, t("note"), z.note, PLAIN);

        ScrollView sv = new ScrollView(this);
        sv.addView(f);
        AlertDialog.Builder b = dialog().setTitle(t(index >= 0 ? "zone_edit" : "zone_new")).setView(sv)
                .setPositiveButton(t("save"), (d, w) -> {
                    z.terms = Places.normalize(terms.getText().toString(), store.recentPlaces(80));
                    if (z.terms.isEmpty()) { toast(t("need_terms")); return; }
                    z.label = name.getText().toString().trim();
                    if (z.label.isEmpty()) z.label = z.terms;
                    z.level = level[0] == 1 ? Zone.CAUTION : Zone.DANGER;
                    z.appliesTo = side[0] == 1 ? Zone.PICKUP : side[0] == 2 ? Zone.DROPOFF : Zone.BOTH;
                    int a = (int) val(from, -1), c = (int) val(to, -1);
                    boolean valid = a >= 0 && a <= 23 && c >= 0 && c <= 23;
                    z.startHour = valid ? a : -1;
                    z.endHour = valid ? c : -1;
                    z.note = note.getText().toString().trim();
                    if (index < 0) all.add(z);
                    store.saveZones(all);
                    show(ZONES);
                })
                .setNegativeButton(t("cancel"), null);
        if (index >= 0) b.setNeutralButton(t("delete"), (d, w) -> {
            all.remove(index);
            store.saveZones(all);
            show(ZONES);
        });
        b.show();
    }

    /**
     * Suggestions under a place field: type "san raf" and pick "SAN RAFAEL - ALAJUELA". Places Uber has shown
     * this phone come first, then official districts and cantons. The pick replaces the entry being typed.
     */
    private void attachSuggest(LinearLayout parent, EditText field) {
        final List<String> uber = store.recentPlaces(80);
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        parent.addView(box, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        field.addTextChangedListener(new android.text.TextWatcher() {
            @Override public void beforeTextChanged(CharSequence c, int a, int b, int d) {}
            @Override public void onTextChanged(CharSequence c, int a, int b, int d) {}
            @Override public void afterTextChanged(android.text.Editable e) {
                box.removeAllViews();
                String s = e.toString();
                int cut = s.lastIndexOf(',');
                String token = s.substring(cut + 1).trim();
                for (Places.Suggestion g : Places.suggest(token, uber, 5)) {
                    LinearLayout r = hrow(box);
                    r.setPadding(dp(4), dp(10), dp(4), dp(10));
                    r.setMinimumHeight(dp(44));
                    icon(r, R.drawable.ic_pin, ACCENT, 16);
                    LinearLayout col = new LinearLayout(MainActivity.this);
                    col.setOrientation(LinearLayout.VERTICAL);
                    col.setPadding(dp(10), 0, 0, 0);
                    r.addView(col, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
                    text(col, g.entry, 14, TXT, MED);
                    text(col, g.label, 12, SUB, REG);
                    r.setOnClickListener(v -> {
                        String head = cut >= 0 ? s.substring(0, cut + 1) + " " : "";
                        field.setText(head + g.entry + ", ");
                        field.setSelection(field.length());
                    });
                }
            }
        });
    }

    // ===================== WHERE IT PAYS BEST =====================
    private static final int GOLD = 0xFFF59E0B;

    private int tierColor(int tier) {
        return tier == 3 ? GOLD : tier == 2 ? MINT : tier == 1 ? 0xFF8B93A1 : 0xFF4B5563;
    }

    private void mapPage() {
        backHeader(t("map_title"), t("map_sub"));
        List<Areas.Row> rows = store.areaRows();
        if (rows.isEmpty()) {
            text(content, t("map_empty"), 16, SUB, LIGHT).setPadding(0, dp(24), 0, 0);
            return;
        }
        segmented(content, new String[]{t("p_all"), t("p_morning"), t("p_afternoon"), t("p_night")}, mapPeriod + 1, i -> {
            mapPeriod = i - 1;
            show(MAP);
        });
        int hour = mapPeriod == Areas.MORNING ? 8 : mapPeriod == Areas.AFTERNOON ? 15 : mapPeriod == Areas.NIGHT ? 20
                : java.util.Calendar.getInstance().get(java.util.Calendar.HOUR_OF_DAY);
        double top = Market.topPerKm(store.marketHistory(), hour);
        double typical = Areas.typicalPerKm(rows, mapPeriod);
        List<Areas.Area> areas = Areas.aggregate(rows, mapPeriod, top);
        int n = 0;
        for (Areas.Area a : areas) n += a.offers;

        // Map (OpenStreetMap, no API key), dark to match the app
        org.osmdroid.config.IConfigurationProvider cfg = org.osmdroid.config.Configuration.getInstance();
        cfg.setUserAgentValue("CopilotoCR/" + versionName());
        cfg.setOsmdroidBasePath(new java.io.File(getCacheDir(), "osmdroid"));
        cfg.setOsmdroidTileCache(new java.io.File(getCacheDir(), "osmdroid/tiles"));
        org.osmdroid.views.MapView map = new org.osmdroid.views.MapView(this);
        map.setTileSource(org.osmdroid.tileprovider.tilesource.TileSourceFactory.MAPNIK);
        map.setMultiTouchControls(true);
        map.getZoomController().setVisibility(org.osmdroid.views.CustomZoomButtonsController.Visibility.NEVER);
        // Invert and dim the light OSM tiles into a dark map
        map.getOverlayManager().getTilesOverlay().setColorFilter(new android.graphics.ColorMatrixColorFilter(new float[]{
                -0.8f, 0, 0, 0, 215,
                0, -0.8f, 0, 0, 220,
                0, 0, -0.8f, 0, 228,
                0, 0, 0, 1, 0}));
        map.getController().setZoom(11.5);
        map.getController().setCenter(new org.osmdroid.util.GeoPoint(9.985, -84.17)); // Alajuela – San José
        map.setOnTouchListener((v, ev) -> { v.getParent().requestDisallowInterceptTouchEvent(true); return false; });
        android.widget.FrameLayout holder = new android.widget.FrameLayout(this);
        holder.setBackground(shape(SURFACE, 16, LINE));
        holder.setClipToOutline(true);
        holder.addView(map);
        LinearLayout.LayoutParams hp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(340));
        hp.topMargin = dp(12);
        content.addView(holder, hp);
        mapView = map;
        TextView locating = text(content, t("map_locating"), 12, SUB, REG);
        locating.setPadding(dp(4), dp(6), 0, 0);

        // Legend
        LinearLayout lg = hrow(content);
        lg.setPadding(dp(2), dp(10), 0, 0);
        String[] names = {t("legend_top"), t("legend_above"), t("legend_below"), t("legend_few")};
        int[] tiers = {3, 2, 1, 0};
        for (int i = 0; i < 4; i++) {
            View dot = new View(this);
            dot.setBackground(shape(tierColor(tiers[i]), 5, 0));
            LinearLayout.LayoutParams dlp = new LinearLayout.LayoutParams(dp(10), dp(10));
            dlp.rightMargin = dp(5);
            lg.addView(dot, dlp);
            TextView lt = text(lg, names[i], 12, SUB, REG);
            lt.setPadding(0, 0, dp(12), 0);
        }
        text(content, t("map_based", n, Text.crc(typical)), 12, MUTED, REG).setPadding(dp(4), dp(6), 0, 0);

        // Ranked list
        caps(content, t("best_areas")).setPadding(0, dp(22), 0, 0);
        LinearLayout list = card(content, SURFACE, LINE);
        list.setPadding(dp(16), dp(4), dp(16), dp(4));
        int shown = 0;
        for (Areas.Area a : areas) {
            if (shown >= 8) break;
            shown++;
            LinearLayout r = hrow(list);
            r.setPadding(0, dp(12), 0, dp(12));
            View dot = new View(this);
            dot.setBackground(shape(tierColor(Areas.tier(a, top, typical)), 6, 0));
            r.addView(dot, new LinearLayout.LayoutParams(dp(12), dp(12)));
            LinearLayout col = new LinearLayout(this);
            col.setOrientation(LinearLayout.VERTICAL);
            col.setPadding(dp(12), 0, 0, 0);
            r.addView(col, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
            text(col, a.key, 15, TXT, MED);
            String line = t("area_line", Text.crc(a.perKm()), a.offers) + (a.top > 0 ? t("area_top", a.top) : "");
            text(col, line, 12, a.top > 0 ? GOLD : SUB, REG);
        }

        // Place the areas on the map in the background (geocoding is cached on the phone)
        final List<Areas.Area> place = new java.util.ArrayList<>(areas.subList(0, Math.min(40, areas.size())));
        final double fTop = top, fTypical = typical;
        new Thread(() -> {
            for (Areas.Area a : place) {
                double[] pt = Geo.point(this, store, a.key);
                if (pt == null) continue;
                runOnUiThread(() -> {
                    if (mapView != map) return;
                    int c = tierColor(Areas.tier(a, fTop, fTypical));
                    double radius = Math.min(1400, 350 + 120 * Math.sqrt(a.offers));
                    org.osmdroid.views.overlay.Polygon circle = new org.osmdroid.views.overlay.Polygon(map);
                    circle.setPoints(org.osmdroid.views.overlay.Polygon.pointsAsCircle(new org.osmdroid.util.GeoPoint(pt[0], pt[1]), radius));
                    circle.getFillPaint().setColor((c & 0x00FFFFFF) | 0x66000000);
                    circle.getOutlinePaint().setColor(c);
                    circle.getOutlinePaint().setStrokeWidth(dp(1.5f));
                    circle.setInfoWindow(null);
                    map.getOverlays().add(circle);
                    map.invalidate();
                });
            }
            runOnUiThread(() -> { if (mapView == map) locating.setVisibility(View.GONE); });
        }).start();
    }

    // ===================== HISTORY =====================
    private void history() {
        backHeader(t("tile_history"), null);

        caps(content, t("best_places")).setPadding(0, dp(22), 0, 0);
        LinearLayout bp = card(content, SURFACE, LINE);
        List<String> best = store.bestPlaces();
        if (best.isEmpty()) text(bp, t("best_empty"), 14, SUB, REG);
        for (int i = 0; i < best.size(); i++) text(bp, best.get(i), 14, TXT, REG).setPadding(0, i == 0 ? 0 : dp(8), 0, 0);

        caps(content, t("recent")).setPadding(0, dp(22), 0, 0);
        List<Store.Row> rows = store.recent(40);
        if (rows.isEmpty()) {
            text(content, t("no_history"), 18, SUB, LIGHT).setPadding(0, dp(10), 0, 0);
        } else {
            LinearLayout list = card(content, SURFACE, LINE);
            list.setPadding(dp(16), dp(2), dp(16), dp(2));
            SimpleDateFormat df = new SimpleDateFormat("dd/MM  HH:mm", Locale.US);
            for (int i = 0; i < rows.size(); i++) {
                Store.Row r = rows.get(i);
                if (i > 0) divider(list, 0);
                boolean risky = !"NONE".equals(r.risk);
                int color = risky ? ROSE : "EXCELLENT".equals(r.verdict) ? 0xFFF9F871 : "GOOD".equals(r.verdict) ? MINT
                        : "MARGINAL".equals(r.verdict) ? AMBER : SUB;
                int res = risky ? R.drawable.ic_alert : "EXCELLENT".equals(r.verdict) ? R.drawable.ic_star
                        : "GOOD".equals(r.verdict) ? R.drawable.ic_check_circle
                        : "MARGINAL".equals(r.verdict) ? R.drawable.ic_minus_circle : R.drawable.ic_x_circle;
                LinearLayout item = hrow(list);
                item.setPadding(0, dp(12), 0, dp(12));
                icon(item, res, color, 20);
                LinearLayout col = new LinearLayout(this);
                col.setOrientation(LinearLayout.VERTICAL);
                col.setPadding(dp(12), 0, 0, 0);
                item.addView(col, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
                LinearLayout top = hrow(col);
                TextView money = text(top, Text.crc(r.fare) + "  ·  " + Text.crc(r.netPerHour) + "/h", 15, TXT, MED);
                money.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
                text(top, df.format(new Date(r.ts)), 12, SUB, REG);
                String detail = Text.km(r.km) + " · " + r.min + " min" + (r.dropoff == null || r.dropoff.isEmpty() ? "" : "  →  " + r.dropoff);
                text(col, detail, 12, SUB, REG).setPadding(0, dp(2), 0, 0);
                if (r.accepted) text(col, "✓ " + t("ready"), 12, MINT, MED).setPadding(0, dp(2), 0, 0);
                item.setOnClickListener(v -> { store.markAccepted(r.id, !r.accepted); show(HISTORY); });
            }
        }

        LinearLayout actions = new LinearLayout(this);
        content.addView(actions);
        TextView exp = ghost(actions, t("export"), TXT, v -> {
            Intent i = new Intent(Intent.ACTION_SEND);
            i.setType("text/csv");
            i.putExtra(Intent.EXTRA_SUBJECT, "Copiloto CR");
            i.putExtra(Intent.EXTRA_TEXT, store.csv());
            startActivity(Intent.createChooser(i, t("export")));
        });
        TextView clr = ghost(actions, t("clear"), ROSE, v -> dialog().setMessage(t("clear_confirm"))
                .setPositiveButton(t("delete"), (d, w) -> { store.clearHistory(); show(HISTORY); })
                .setNegativeButton(t("cancel"), null).show());
        LinearLayout.LayoutParams l1 = new LinearLayout.LayoutParams(0, dp(50), 1);
        l1.topMargin = dp(18); l1.rightMargin = dp(6);
        exp.setLayoutParams(l1);
        LinearLayout.LayoutParams l2 = new LinearLayout.LayoutParams(0, dp(50), 1);
        l2.topMargin = dp(18); l2.leftMargin = dp(6);
        clr.setLayoutParams(l2);
    }
}
