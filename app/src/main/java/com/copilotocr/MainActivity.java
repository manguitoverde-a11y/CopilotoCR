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

/** The app, built from the approved mockup: dark, one mint accent, line icons, big touch targets. */
public class MainActivity extends Activity {
    private static final int BG = 0xFF0B0D10, SURFACE = 0xFF14171C, SURFACE2 = 0xFF1A1E24, FIELD = 0xFF1F2329,
            LINE = 0xFF242830, TXT = 0xFFEEF1F5, SUB = 0xFF8B93A1, MINT = 0xFF2BD4A4, AMBER = 0xFFFBBF24,
            ROSE = 0xFFF87171, ON_MINT = 0xFF0B0D10, MUTED = 0xFF5C626A;
    private static final Typeface LIGHT = Typeface.create("sans-serif-light", Typeface.NORMAL),
            REG = Typeface.create("sans-serif", Typeface.NORMAL),
            MED = Typeface.create("sans-serif-medium", Typeface.NORMAL);
    private static final String HOME = "home", SETUP = "setup", VEHICLE = "vehicle", ZONES = "zones",
            RULES = "rules", HISTORY = "history", MAP = "map";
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
        setContentView(scroll);
        // Android 15 draws apps edge to edge: keep content clear of the status and navigation bars.
        scroll.setOnApplyWindowInsetsListener((v, insets) -> {
            int top, bottom;
            if (android.os.Build.VERSION.SDK_INT >= 30) {
                android.graphics.Insets bars = insets.getInsets(android.view.WindowInsets.Type.systemBars()
                        | android.view.WindowInsets.Type.displayCutout());
                top = bars.top; bottom = bars.bottom;
            } else {
                top = insets.getSystemWindowInsetTop(); bottom = insets.getSystemWindowInsetBottom();
            }
            content.setPadding(dp(20), top + dp(16), dp(20), bottom + dp(32));
            return insets;
        });
        if (!store.configured()) page = SETUP;
    }

    @Override protected void onResume() {
        super.onResume();
        KeepAlive.repair(this);
        KeepAlive.scheduleWatchdog(this);
        show(page);
    }

    @Override public void onBackPressed() {
        if (!HOME.equals(page)) show(HOME);
        else super.onBackPressed();
    }

    private String t(String key, Object... args) { return I18n.t(store.lang(), key, args); }

    private void navigate(String p) {
        draft = store.profile();
        show(p);
    }

    private void show(String p) {
        page = p;
        if (mapView != null) { try { mapView.onDetach(); } catch (Exception ignored) {} mapView = null; }
        if (draft == null) draft = store.profile();
        content.removeAllViews();
        switch (p) {
            case SETUP: setup(); break;
            case VEHICLE: vehicle(); break;
            case ZONES: zones(); break;
            case RULES: rules(); break;
            case HISTORY: history(); break;
            case MAP: mapPage(); break;
            default: home(); break;
        }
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
        TextView b = text(null, s, 16, ON_MINT, MED);
        b.setGravity(Gravity.CENTER);
        b.setBackground(shape(MINT, 16, 0));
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
        s.setBackground(on ? shape(MINT, 11, 0) : null);
        s.setTextColor(on ? ON_MINT : SUB);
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
        sw.setThumbTintList(new ColorStateList(states, new int[]{MINT, 0xFF8B93A1}));
        sw.setTrackTintList(new ColorStateList(states, new int[]{0x802BD4A4, 0xFF2A2F37}));
        return sw;
    }

    private void backHeader(String title, String subtitle) {
        LinearLayout back = hrow(content);
        back.setMinimumHeight(dp(44));
        icon(back, R.drawable.ic_back, SUB, 18);
        TextView bt = text(back, t("back").replace("‹", "").trim(), 14, SUB, REG);
        bt.setPadding(dp(4), 0, dp(24), 0);
        back.setOnClickListener(v -> show(HOME));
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
                + "\noffer: " + store.diag("offer") + "\nocr: " + store.diag("ocr") + "\nraw: " + store.diag("raw") + "\nerror: " + store.diag("error")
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

    // ===================== HOME =====================
    private void home() {
        // Header: logo + name, language
        LinearLayout header = hrow(content);
        header.setMinimumHeight(dp(44));
        iconBox(header, R.drawable.ic_shield, ON_MINT, MINT, 34, 10);
        TextView name = text(header, "Copiloto", 20, TXT, MED);
        name.setPadding(dp(10), 0, 0, 0);
        name.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
        LinearLayout lang = hrow(header);
        lang.setPadding(dp(12), 0, dp(12), 0);
        lang.setMinimumHeight(dp(36));
        lang.setBackground(shape(SURFACE, 18, LINE));
        icon(lang, R.drawable.ic_globe, SUB, 16);
        TextView lt = text(lang, store.lang().toUpperCase(Locale.ROOT), 13, TXT, MED);
        lt.setPadding(dp(6), 0, 0, 0);
        lang.setOnClickListener(v -> {
            String cur = store.lang();
            String next = I18n.ES.equals(cur) ? I18n.EN : I18n.EN.equals(cur) ? I18n.PT : I18n.ES;
            store.setLang(next);
            draft = store.profile();
            show(HOME);
        });

        // Status bar
        boolean on = KeepAlive.readerEnabled(this);
        LinearLayout st = hrow(content);
        st.setPadding(dp(14), dp(12), dp(14), dp(12));
        st.setBackground(shape(on ? 0x1A2BD4A4 : 0x1AF87171, 14, on ? 0x472BD4A4 : 0x47F87171));
        ((LinearLayout.LayoutParams) st.getLayoutParams()).topMargin = dp(14);
        View dot = new View(this);
        dot.setBackground(shape(on ? MINT : ROSE, 4, 0));
        st.addView(dot, new LinearLayout.LayoutParams(dp(8), dp(8)));
        TextView s1 = text(st, t(on ? "reader_on" : "reader_off"), 14, TXT, MED);
        s1.setPadding(dp(10), 0, 0, 0);
        s1.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
        if (on) text(st, t("uber_ready"), 13, SUB, REG);
        else st.setOnClickListener(v -> navigate(SETUP));

        // Today
        LinearLayout today = card(content, SURFACE, LINE);
        LinearLayout th = hrow(today);
        TextView tl = caps(th, t("today"));
        tl.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
        int[] c = store.todayCounts();
        text(th, c[0] + " " + t("offers"), 12, SUB, REG);
        if (c[0] == 0) {
            text(today, t("no_offers"), 20, SUB, LIGHT).setPadding(0, dp(8), 0, dp(2));
        } else {
            double[] r = store.todayRates();
            LinearLayout big = hrow(today);
            big.setGravity(Gravity.BOTTOM);
            big.setPadding(0, dp(4), 0, 0);
            text(big, Text.crc(r[0]), 44, r[0] >= draft.targetPerHour ? MINT : TXT, LIGHT);
            TextView ph = text(big, "  " + t("per_hour_today"), 15, SUB, REG);
            ph.setPadding(0, 0, 0, dp(10));
        }
        double earned = store.todayEarned();
        double goal = Math.max(1, draft.dailyGoal);
        View bar = progress(today, (float) Math.min(1, earned / goal), MINT);
        ((LinearLayout.LayoutParams) bar.getLayoutParams()).topMargin = dp(10);
        String goalText = t("goal_progress", Text.crc(earned), Text.crc(goal)) + " · "
                + (earned >= goal ? t("goal_done") : t("goal_left", Text.crc(goal - earned)));
        text(today, goalText, 12, earned >= goal ? MINT : SUB, REG).setPadding(0, dp(6), 0, 0);
        if (c[0] > 0) {
            LinearLayout stats = new LinearLayout(this);
            LinearLayout.LayoutParams sp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            sp.topMargin = dp(14);
            today.addView(stats, sp);
            stat(stats, R.drawable.ic_check_circle, MINT, c[1], t("good_n"), true);
            stat(stats, R.drawable.ic_minus_circle, AMBER, c[2], t("marginal_n"), true);
            stat(stats, R.drawable.ic_x_circle, SUB, c[3], t("bad_n"), true);
            stat(stats, R.drawable.ic_alert, ROSE, c[4], t("risk_n"), false);
        }

        // Heading home
        LinearLayout hh = card(content, SURFACE, LINE);
        LinearLayout hr = hrow(hh);
        iconBox(hr, R.drawable.ic_house, TXT, SURFACE2, 40, 12);
        LinearLayout col = new LinearLayout(this);
        col.setOrientation(LinearLayout.VERTICAL);
        col.setPadding(dp(14), 0, dp(8), 0);
        hr.addView(col, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
        text(col, t("heading_off"), 15, TXT, MED);
        boolean auto = store.goalReachedToday(draft);
        text(col, auto ? t("goal_notice") : t("heading_auto"), 12, auto ? MINT : SUB, REG).setPadding(0, dp(2), 0, 0);
        Switch sw = styledSwitch(store.headingHomeNow() || auto);
        hr.addView(sw);
        sw.setOnCheckedChangeListener((b, checked) -> store.setHeadingHomeNow(checked));

        // Tiles
        String vehSub = draft.isElectric() ? t("tile_vehicle_sub_e", fmt(draft.efficiency))
                : t("tile_vehicle_sub", t(draft.type), fmt(draft.efficiency));
        int zc = store.zones().size();
        LinearLayout r1 = new LinearLayout(this);
        content.addView(r1);
        tile(r1, R.drawable.ic_car, t("tile_vehicle"), vehSub, true, v -> navigate(VEHICLE));
        tile(r1, R.drawable.ic_pin, t("tile_zones"), zc > 0 ? t("tile_zones_sub", zc) : t("no_zones"), false, v -> navigate(ZONES));
        LinearLayout r2 = new LinearLayout(this);
        content.addView(r2);
        tile(r2, R.drawable.ic_sliders, t("tile_rules"), draft.avoidCash ? t("tile_rules_sub_cash") : t("tile_rules_sub"), true, v -> navigate(RULES));
        tile(r2, R.drawable.ic_clock, t("tile_history"), t("tile_history_sub"), false, v -> navigate(HISTORY));

        // Where it pays best
        LinearLayout mr = hrow(content);
        mr.setPadding(dp(14), dp(14), dp(14), dp(14));
        mr.setBackground(shape(SURFACE, 14, LINE));
        ((LinearLayout.LayoutParams) mr.getLayoutParams()).topMargin = dp(12);
        icon(mr, R.drawable.ic_pin, 0xFFF59E0B, 20);
        LinearLayout mc = new LinearLayout(this);
        mc.setOrientation(LinearLayout.VERTICAL);
        mc.setPadding(dp(10), 0, 0, 0);
        mr.addView(mc, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
        text(mc, t("map_title"), 15, TXT, MED);
        text(mc, t("map_sub"), 12, SUB, REG);
        icon(mr, R.drawable.ic_chevron, SUB, 16);
        mr.setOnClickListener(v -> navigate(MAP));

        // Stay on
        boolean ok = keepAliveOk();
        LinearLayout ka = hrow(content);
        ka.setPadding(dp(14), dp(12), dp(14), dp(12));
        ka.setBackground(shape(0x00000000, 14, LINE));
        ((LinearLayout.LayoutParams) ka.getLayoutParams()).topMargin = dp(12);
        icon(ka, R.drawable.ic_shield, ok ? MINT : AMBER, 20);
        TextView kt = text(ka, t("keep_alive"), 14, TXT, REG);
        kt.setPadding(dp(10), 0, 0, 0);
        kt.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
        text(ka, ok ? t("all_ready") : t("needs_attention"), 13, ok ? MINT : AMBER, MED);
        ka.setOnClickListener(v -> navigate(SETUP));

        TextView test = text(content, t("test"), 14, SUB, REG);
        test.setGravity(Gravity.CENTER);
        test.setPadding(0, dp(18), 0, dp(8));
        test.setOnClickListener(v -> testSample());
        TextView ver = text(content, "Copiloto CR · v" + versionName(), 12, MUTED, REG);
        ver.setGravity(Gravity.CENTER);
        ver.setPadding(0, dp(4), 0, 0);
    }

    private View progress(ViewGroup parent, float f, int color) {
        LinearLayout track = new LinearLayout(this);
        track.setBackground(shape(LINE, 3, 0));
        View fill = new View(this);
        fill.setBackground(shape(color, 3, 0));
        float ff = Math.max(0.02f, Math.min(1f, f));
        track.addView(fill, new LinearLayout.LayoutParams(0, dp(6), ff));
        track.addView(new View(this), new LinearLayout.LayoutParams(0, dp(6), 1f - ff));
        parent.addView(track, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(6)));
        return track;
    }

    private void stat(LinearLayout parent, int res, int color, int n, String label, boolean gapRight) {
        LinearLayout s = new LinearLayout(this);
        s.setOrientation(LinearLayout.VERTICAL);
        s.setGravity(Gravity.CENTER_HORIZONTAL);
        s.setPadding(0, dp(10), 0, dp(10));
        s.setBackground(shape(SURFACE2, 12, 0));
        icon(s, res, color, 20);
        text(s, String.valueOf(n), 18, TXT, MED).setPadding(0, dp(4), 0, 0);
        text(s, label, 11, SUB, REG);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1);
        if (gapRight) lp.rightMargin = dp(8);
        parent.addView(s, lp);
    }

    private void tile(LinearLayout row, int res, String title, String sub, boolean left, View.OnClickListener l) {
        LinearLayout t = new LinearLayout(this);
        t.setOrientation(LinearLayout.VERTICAL);
        t.setPadding(dp(14), dp(14), dp(14), dp(14));
        t.setBackground(shape(SURFACE, 18, LINE));
        icon(t, res, MINT, 26);
        TextView tt = text(t, title, 15, TXT, MED);
        tt.setPadding(0, dp(10), 0, 0);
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
            s.setBackground(shape(i < doneCount ? MINT : LINE, 2, 0));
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
                v -> navigate(RULES)};
        for (int i = 0; i < 4; i++) {
            if (i > 0) divider(list, 70);
            LinearLayout r = hrow(list);
            r.setPadding(dp(16), dp(14), dp(16), dp(14));
            if (i == current) r.setBackgroundColor(0x0F2BD4A4);
            LinearLayout circle = new LinearLayout(this);
            circle.setGravity(Gravity.CENTER);
            if (done[i]) {
                circle.setBackground(shape(0x242BD4A4, 20, 0));
                icon(circle, R.drawable.ic_check, MINT, 20);
            } else if (i == current) {
                circle.setBackground(shape(MINT, 20, 0));
                icon(circle, icons[i], ON_MINT, 20);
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
            if (!done[i]) icon(r, R.drawable.ic_chevron, i == current ? MINT : MUTED, 20);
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
            TextView copy = text(hl, t("copy"), 14, MINT, MED);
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
                {"Último texto que parecía oferta", store.diag("raw")}, {"Último error", store.diag("error")}};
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
        TextView exp = text(lm, t("export_log"), 14, MINT, MED);
        exp.setPadding(0, dp(12), 0, 0);
        exp.setOnClickListener(v -> exportLog());
        text(lm, store.learningLog().length() / 1024 + " KB", 12, SUB, REG).setPadding(0, dp(4), 0, 0);
    }

    // ===================== VEHICLE =====================
    private void vehicle() {
        backHeader(t("tile_vehicle"), t("vehicle_q"));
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
            GradientDrawable g = shape(sel ? 0x1A2BD4A4 : SURFACE, 16, 0);
            g.setStroke(dp(sel ? 1.5f : 1), sel ? MINT : LINE);
            b.setBackground(g);
            icon(b, icons[i], sel ? MINT : 0xFFB4BAC2, 26);
            text(b, t(type), 13, sel ? TXT : 0xFFB4BAC2, MED).setPadding(0, dp(8), 0, 0);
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
        a.setPadding(dp(16), dp(4), dp(16), dp(4));
        EditText eff = unitRow(a, t("efficiency"), fmt(draft.efficiency), ev ? "km/kWh" : "km/l", false);
        EditText price = unitRow(a, t("energy_price"), fmt(draft.energyPrice), ev ? "₡/kWh" : "₡/l", true);
        EditText maint = unitRow(a, t("maintenance"), fmt(draft.maintPerKm), "₡/km", true);

        // Hourly goal with a slider
        LinearLayout g = card(content, SURFACE, LINE);
        LinearLayout gh = hrow(g);
        TextView gl = text(gh, t("goal_hour"), 15, TXT, REG);
        gl.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
        TextView gv = text(gh, Text.crc(draft.targetPerHour), 22, TXT, MED);
        SeekBar sb = new SeekBar(this);
        sb.setMax(70); // 3.000 .. 10.000 in steps of 100
        sb.setProgress((int) Math.round((Math.max(3000, Math.min(10000, draft.targetPerHour)) - 3000) / 100));
        sb.setProgressTintList(ColorStateList.valueOf(MINT));
        sb.setThumbTintList(ColorStateList.valueOf(TXT));
        sb.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override public void onProgressChanged(SeekBar s, int p, boolean fromUser) {
                draft.targetPerHour = 3000 + p * 100;
                gv.setText(Text.crc(draft.targetPerHour));
            }
            @Override public void onStartTrackingTouch(SeekBar s) {}
            @Override public void onStopTrackingTouch(SeekBar s) {}
        });
        LinearLayout.LayoutParams sbp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(36));
        sbp.topMargin = dp(6);
        g.addView(sb, sbp);
        LinearLayout gr = hrow(g);
        TextView g1 = text(gr, "₡3.000", 12, SUB, REG);
        g1.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
        TextView g2 = text(gr, t("usd_hint"), 12, SUB, REG);
        g2.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 2));
        g2.setGravity(Gravity.CENTER);
        TextView g3 = text(gr, "₡10.000", 12, SUB, REG);
        g3.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
        g3.setGravity(Gravity.END);

        LinearLayout extra = card(content, SURFACE, LINE);
        extra.setPadding(dp(16), dp(4), dp(16), dp(4));
        EditText fixed = unitRow(extra, t("fixed").split(",")[0], fmt(draft.fixedPerHour), "₡/h", false);
        EditText fee = unitRow(extra, t("fee").split("\\(")[0].trim(), fmt(draft.feePercent), "%", true);
        text(content, t("estimates"), 12, SUB, REG).setPadding(dp(4), dp(10), 0, 0);

        primary(content, t("save"), v -> {
            draft.efficiency = val(eff, draft.efficiency);
            draft.energyPrice = val(price, draft.energyPrice);
            draft.maintPerKm = val(maint, draft.maintPerKm);
            draft.fixedPerHour = Math.max(0, val(fixed, 0));
            draft.feePercent = Math.max(0, val(fee, 0));
            store.saveProfile(draft);
            toast(t("saved"));
            show(HOME);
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

    // ===================== RULES =====================
    private void rules() {
        backHeader(t("tile_rules"), null);

        caps(content, t("goals")).setPadding(0, dp(22), 0, 0);
        LinearLayout goals = card(content, SURFACE, LINE);
        goals.setPadding(dp(16), dp(4), dp(16), dp(4));
        EditText daily = unitRow(goals, t("daily_goal").replace(", ₡", ""), fmt(draft.dailyGoal), "₡", false);
        EditText hourly = unitRow(goals, t("goal_hour"), fmt(draft.targetPerHour), "₡/h", false);
        EditText chunk = unitRow(goals, t("chunk"), fmt(Math.round(draft.chunkFraction * 100)), "%", true);
        text(content, t("chunk_hint"), 12, SUB, REG).setPadding(dp(4), dp(8), dp(4), 0);
        // What the driver's own offers say about the hourly goal
        try {
            Market.GoalAdvice adv = Market.advice(store.recentNetPerHour(), draft.targetPerHour);
            if (adv != null) {
                TextView at = text(content, t("advice", adv.offers, adv.pctReaching, Text.crc(adv.median)), 13, TXT, REG);
                at.setPadding(dp(4), dp(10), dp(4), 0);
                at.setLineSpacing(0, 1.25f);
                if (adv.suggested > 0) text(content, t("advice_suggest", Text.crc(adv.suggested)), 13, AMBER, REG).setPadding(dp(4), dp(4), dp(4), 0);
            }
            java.util.List<double[]> hist = store.marketHistory();
            int hour = java.util.Calendar.getInstance().get(java.util.Calendar.HOUR_OF_DAY);
            String bar = Text.crc(Market.topPerKm(hist, hour));
            TextView th = text(content, Market.learned(hist) ? t("top_hint_learned", bar) : t("top_hint_research", bar), 12, 0xFFF59E0B, REG);
            th.setPadding(dp(4), dp(8), dp(4), 0);
        } catch (Exception ignored) {}

        caps(content, t("heading_off")).setPadding(0, dp(22), 0, 0);
        LinearLayout home = card(content, SURFACE, LINE);
        home.setPadding(dp(16), dp(2), dp(16), dp(16));
        EditText homeTerms = field(home, t("home_place"), draft.homeTerms, CAPS);
        homeTerms.setHint(t("home_example").replace("Ej: ", "").replace("E.g. ", "").replace("Ex: ", ""));
        EditText after = field(home, t("home_after"), draft.headingHomeAfter >= 0 ? String.valueOf(draft.headingHomeAfter) : "", NUM);

        caps(content, t("safety")).setPadding(0, dp(22), 0, 0);
        LinearLayout safety = card(content, SURFACE, LINE);
        safety.setPadding(dp(16), dp(4), dp(16), dp(4));
        LinearLayout cr = hrow(safety);
        cr.setPadding(0, dp(12), 0, dp(12));
        iconBox(cr, R.drawable.ic_cash_off, ROSE, 0x1FF87171, 40, 12);
        LinearLayout cc = new LinearLayout(this);
        cc.setOrientation(LinearLayout.VERTICAL);
        cc.setPadding(dp(14), 0, dp(8), 0);
        cr.addView(cc, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
        text(cc, t("avoid_cash"), 15, TXT, MED);
        text(cc, t("avoid_cash_hint"), 12, SUB, REG);
        Switch cash = styledSwitch(draft.avoidCash);
        cr.addView(cash);
        cash.setOnCheckedChangeListener((b, checked) -> draft.avoidCash = checked);
        EditText minTrips = unitRow(safety, t("min_trips"), String.valueOf(draft.minRiderTrips), t("trips"), true);
        EditText minRating = unitRow(safety, t("min_rating"), fmt(draft.minRating), "★", true);

        caps(content, t("limits")).setPadding(0, dp(22), 0, 0);
        LinearLayout lim = card(content, SURFACE, LINE);
        lim.setPadding(dp(16), dp(4), dp(16), dp(4));
        EditText maxPickup = unitRow(lim, t("max_pickup").split("\\(")[0].trim(), fmt(draft.maxPickupKm), "km", false);
        EditText maxTrip = unitRow(lim, t("max_trip").split("\\(")[0].trim(), fmt(draft.maxTripKm), "km", true);
        text(content, "0 = —", 12, SUB, REG).setPadding(dp(4), dp(8), 0, 0);

        caps(content, t("display")).setPadding(0, dp(22), 0, 0);
        LinearLayout disp = card(content, SURFACE, LINE);
        disp.setPadding(dp(16), dp(4), dp(16), dp(4));
        LinearLayout br = hrow(disp);
        br.setPadding(0, dp(12), 0, dp(12));
        iconBox(br, R.drawable.ic_shield, MINT, 0x1F2BD4A4, 40, 12);
        LinearLayout bc = new LinearLayout(this);
        bc.setOrientation(LinearLayout.VERTICAL);
        bc.setPadding(dp(14), 0, dp(8), 0);
        br.addView(bc, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
        text(bc, t("bubble"), 15, TXT, MED);
        text(bc, t("bubble_hint"), 12, SUB, REG);
        Switch bub = styledSwitch(draft.showBubble);
        br.addView(bub);
        bub.setOnCheckedChangeListener((b, checked) -> draft.showBubble = checked);

        caps(content, t("voice")).setPadding(0, dp(22), 0, 0);
        segmented(content, new String[]{t("voice_off"), t("voice_warn"), t("voice_all")},
                Math.max(0, Math.min(2, draft.voiceMode)), i -> draft.voiceMode = i);

        primary(content, t("save"), v -> {
            draft.dailyGoal = Math.max(0, val(daily, 30000));
            draft.targetPerHour = Math.max(1, val(hourly, 5000));
            draft.chunkFraction = Math.max(0.02, Math.min(0.5, val(chunk, 10) / 100.0));
            draft.homeTerms = homeTerms.getText().toString().trim();
            int a = (int) val(after, -1);
            draft.headingHomeAfter = a >= 0 && a <= 23 ? a : -1;
            draft.maxPickupKm = Math.max(0, val(maxPickup, 0));
            draft.maxTripKm = Math.max(0, val(maxTrip, 0));
            draft.minRiderTrips = (int) Math.max(0, val(minTrips, 10));
            draft.minRating = val(minRating, 4.7);
            store.saveProfile(draft);
            toast(t("saved"));
            show(HOME);
        });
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
                text(col, z.label, 15, TXT, MED);
                text(col, t(danger ? "level_danger" : "level_caution") + " · " + sideText(z) + " · " + hoursText(z), 13, SUB, REG)
                        .setPadding(0, dp(2), 0, 0);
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
                icon(chip, R.drawable.ic_plus, MINT, 16);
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
        terms.setHint("PUEBLO NUEVO - ALAJUELA - ALAJUELA");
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
                    z.terms = terms.getText().toString().trim();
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
