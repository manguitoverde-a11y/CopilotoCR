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
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.Switch;
import android.widget.TextView;
import android.widget.Toast;

import java.text.SimpleDateFormat;
import java.util.Arrays;
import java.util.Date;
import java.util.List;
import java.util.Locale;
import java.util.function.IntConsumer;

/** Minimal, elegant dark UI: one hero number, quiet lists, a single mint accent. No libraries. */
public class MainActivity extends Activity {
    // Palette
    private static final int BG = 0xFF0E0F11, SURFACE = 0xFF16181B, SURFACE2 = 0xFF1F2226, LINE = 0xFF272A2F,
            TXT = 0xFFF2F3F5, SUB = 0xFF8A9099, MINT = 0xFF3DDC97, AMBER = 0xFFF5B84B, ROSE = 0xFFFF6B6B,
            ON_MINT = 0xFF0E0F11;
    private static final Typeface LIGHT = Typeface.create("sans-serif-light", Typeface.NORMAL),
            REG = Typeface.create("sans-serif", Typeface.NORMAL),
            MED = Typeface.create("sans-serif-medium", Typeface.NORMAL);

    private static final String HOME = "home", VEHICLE = "vehicle", ZONES = "zones", RULES = "rules",
            HISTORY = "history", KEEP = "keep";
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
        content.setPadding(dp(22), dp(28), dp(22), dp(48));
        scroll.addView(content);
        setContentView(scroll);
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
        if (draft == null) draft = store.profile();
        content.removeAllViews();
        switch (p) {
            case VEHICLE: vehicle(); break;
            case ZONES: zones(); break;
            case RULES: rules(); break;
            case HISTORY: history(); break;
            case KEEP: keepAlive(); break;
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
        parent.addView(tv);
        return tv;
    }

    /** Small spaced-out section label. */
    private TextView caps(ViewGroup parent, String s) {
        TextView tv = text(parent, s.toUpperCase(Locale.ROOT), 11, SUB, MED);
        tv.setLetterSpacing(0.18f);
        tv.setPadding(0, dp(28), 0, dp(4));
        return tv;
    }

    private LinearLayout surface(ViewGroup parent) {
        LinearLayout c = new LinearLayout(this);
        c.setOrientation(LinearLayout.VERTICAL);
        c.setPadding(dp(18), dp(6), dp(18), dp(6));
        c.setBackground(shape(SURFACE, 20, LINE));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.topMargin = dp(10);
        parent.addView(c, lp);
        return c;
    }

    private void divider(ViewGroup parent) {
        View d = new View(this);
        d.setBackgroundColor(LINE);
        parent.addView(d, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, Math.max(1, dp(0.7f))));
    }

    /** A list row: title on the left, quiet value + chevron on the right. */
    private LinearLayout row(ViewGroup parent, String title, String value, int valueColor, boolean withDivider, View.OnClickListener l) {
        if (withDivider) divider(parent);
        LinearLayout r = new LinearLayout(this);
        r.setOrientation(LinearLayout.HORIZONTAL);
        r.setGravity(Gravity.CENTER_VERTICAL);
        r.setPadding(0, dp(16), 0, dp(16));
        parent.addView(r);
        TextView tt = text(r, title, 16, TXT, REG);
        tt.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
        if (value != null && !value.isEmpty()) text(r, value, 14, valueColor, REG).setPadding(dp(8), 0, dp(8), 0);
        if (l != null) {
            text(r, "›", 22, SUB, LIGHT);
            r.setOnClickListener(l);
        }
        return r;
    }

    private Switch switchRow(ViewGroup parent, String title, String hint, boolean on, boolean withDivider) {
        if (withDivider) divider(parent);
        LinearLayout r = new LinearLayout(this);
        r.setOrientation(LinearLayout.HORIZONTAL);
        r.setGravity(Gravity.CENTER_VERTICAL);
        r.setPadding(0, dp(14), 0, dp(14));
        parent.addView(r);
        LinearLayout col = new LinearLayout(this);
        col.setOrientation(LinearLayout.VERTICAL);
        r.addView(col, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
        text(col, title, 16, TXT, REG);
        if (hint != null && !hint.isEmpty()) text(col, hint, 13, SUB, REG).setPadding(0, dp(2), dp(8), 0);
        Switch sw = new Switch(this);
        sw.setChecked(on);
        int[][] states = {{android.R.attr.state_checked}, {}};
        sw.setThumbTintList(new ColorStateList(states, new int[]{MINT, 0xFFB4BAC2}));
        sw.setTrackTintList(new ColorStateList(states, new int[]{0x803DDC97, 0xFF3A3F45}));
        r.addView(sw);
        r.setOnClickListener(v -> sw.toggle());
        return sw;
    }

    private TextView button(ViewGroup parent, String s, boolean primary, View.OnClickListener l) {
        TextView b = new TextView(this);
        b.setText(s);
        b.setTextSize(TypedValue.COMPLEX_UNIT_SP, 16);
        b.setTypeface(MED);
        b.setTextColor(primary ? ON_MINT : TXT);
        b.setGravity(Gravity.CENTER);
        b.setPadding(dp(16), dp(16), dp(16), dp(16));
        b.setBackground(primary ? shape(MINT, 14, 0) : shape(0x00000000, 14, LINE));
        b.setOnClickListener(l);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.topMargin = dp(16);
        parent.addView(b, lp);
        return b;
    }

    /** Segmented control; the chosen segment turns mint. */
    private void segmented(ViewGroup parent, String[] labels, int selected, IntConsumer onPick) {
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.HORIZONTAL);
        box.setPadding(dp(4), dp(4), dp(4), dp(4));
        box.setBackground(shape(SURFACE2, 14, 0));
        LinearLayout.LayoutParams bp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        bp.topMargin = dp(10);
        bp.bottomMargin = dp(6);
        parent.addView(box, bp);
        TextView[] segs = new TextView[labels.length];
        for (int i = 0; i < labels.length; i++) {
            final int idx = i;
            TextView s = new TextView(this);
            s.setText(labels[i]);
            s.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14);
            s.setTypeface(MED);
            s.setGravity(Gravity.CENTER);
            s.setPadding(dp(4), dp(11), dp(4), dp(11));
            style(s, i == selected);
            s.setOnClickListener(v -> {
                for (int k = 0; k < segs.length; k++) style(segs[k], k == idx);
                onPick.accept(idx);
            });
            box.addView(s, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
            segs[i] = s;
        }
    }

    private void style(TextView seg, boolean on) {
        seg.setBackground(on ? shape(MINT, 11, 0) : null);
        seg.setTextColor(on ? ON_MINT : SUB);
    }

    private EditText field(ViewGroup parent, String label, String value, int inputType) {
        TextView l = text(parent, label, 13, SUB, REG);
        l.setPadding(0, dp(12), 0, dp(6));
        EditText e = new EditText(this);
        e.setInputType(inputType);
        e.setSingleLine(true);
        e.setText(value);
        e.setTextColor(TXT);
        e.setHintTextColor(0xFF5C626A);
        e.setTypeface(REG);
        e.setTextSize(TypedValue.COMPLEX_UNIT_SP, 17);
        e.setPadding(dp(14), dp(12), dp(14), dp(12));
        e.setBackground(shape(SURFACE2, 12, 0));
        parent.addView(e);
        return e;
    }

    private void pageHeader(String title, String subtitle) {
        TextView back = text(content, t("back"), 15, MINT, MED);
        back.setPadding(0, 0, dp(32), dp(18));
        back.setOnClickListener(v -> show(HOME));
        text(content, title, 30, TXT, LIGHT);
        if (subtitle != null) text(content, subtitle, 14, SUB, REG).setPadding(0, dp(6), 0, 0);
    }

    private LinearLayout padded(LinearLayout surface) {
        surface.setPadding(dp(18), dp(8), dp(18), dp(18));
        return surface;
    }

    private void saved() {
        Toast.makeText(this, t("saved"), Toast.LENGTH_SHORT).show();
        show(HOME);
    }

    private static String fmt(double v) {
        return v == Math.rint(v) ? String.valueOf((long) v) : String.format(Locale.US, "%.2f", v);
    }

    private static double val(EditText e, double def) {
        try { return Double.parseDouble(e.getText().toString().trim().replace(',', '.')); } catch (Exception x) { return def; }
    }

    private AlertDialog.Builder dialog() {
        return new AlertDialog.Builder(this, android.R.style.Theme_Material_Dialog_Alert);
    }

    private boolean keepAliveOk() {
        return KeepAlive.canSelfRepair(this) || KeepAlive.batteryUnrestricted(this);
    }

    // ===================== HOME =====================
    private void home() {
        // Title + language
        LinearLayout header = new LinearLayout(this);
        header.setOrientation(LinearLayout.HORIZONTAL);
        header.setGravity(Gravity.CENTER_VERTICAL);
        content.addView(header);
        TextView title = text(header, "Copiloto", 32, TXT, LIGHT);
        title.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
        for (String l : I18n.LANGS) {
            boolean sel = l.equals(store.lang());
            TextView c = text(header, l.toUpperCase(Locale.ROOT), 13, sel ? TXT : 0xFF5C626A, MED);
            c.setLetterSpacing(0.1f);
            c.setPadding(dp(8), dp(8), dp(8), dp(8));
            if (sel) c.setBackground(shape(0x00000000, 10, LINE));
            c.setOnClickListener(v -> { store.setLang(l); draft = store.profile(); show(HOME); });
        }

        // Status line
        boolean on = KeepAlive.readerEnabled(this);
        TextView status = text(content, "●  " + t(on ? "reader_on" : "reader_off"), 14, on ? SUB : ROSE, REG);
        status.setPadding(0, dp(6), 0, 0);
        android.text.SpannableString sp = new android.text.SpannableString(status.getText());
        sp.setSpan(new android.text.style.ForegroundColorSpan(on ? MINT : ROSE), 0, 1, 0);
        status.setText(sp);
        if (!on) {
            status.setOnClickListener(v -> startActivity(new Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)));
            text(content, t("restricted"), 12, SUB, REG).setPadding(0, dp(4), 0, 0);
        }

        // Hero: today
        caps(content, t("today"));
        int[] c = store.todayCounts();
        if (c[0] == 0) {
            text(content, t("no_offers"), 22, SUB, LIGHT).setPadding(0, dp(4), 0, dp(4));
        } else {
            double[] r = store.todayRates();
            LinearLayout big = new LinearLayout(this);
            big.setOrientation(LinearLayout.HORIZONTAL);
            big.setGravity(Gravity.BOTTOM);
            content.addView(big);
            text(big, Text.crc(r[0]), 60, r[0] >= draft.targetPerHour ? MINT : TXT, LIGHT);
            text(big, " /h", 20, SUB, LIGHT).setPadding(0, 0, 0, dp(12));
            text(content, t("avg_hour") + "  ·  " + c[0] + " " + t("offers"), 13, SUB, REG);

            LinearLayout stats = new LinearLayout(this);
            stats.setOrientation(LinearLayout.HORIZONTAL);
            stats.setPadding(0, dp(18), 0, 0);
            content.addView(stats);
            stat(stats, c[1], t("good_n"), MINT);
            stat(stats, c[2], t("marginal_n"), AMBER);
            stat(stats, c[3], t("bad_n"), SUB);
            stat(stats, c[4], t("risk_n"), ROSE);
        }

        // Heading home
        LinearLayout hh = surface(content);
        ((LinearLayout.LayoutParams) hh.getLayoutParams()).topMargin = dp(24);
        String homeHint = draft.homeTerms.isEmpty() ? t("home_area_hint") : draft.homeTerms;
        Switch sw = switchRow(hh, t("heading_off"), homeHint, store.headingHomeNow(), false);
        sw.setOnCheckedChangeListener((b, checked) -> store.setHeadingHomeNow(checked));

        // Settings list
        caps(content, t("settings"));
        LinearLayout list = surface(content);
        row(list, t("tile_vehicle"), t(draft.type), SUB, false, v -> navigate(VEHICLE));
        int zc = store.zones().size();
        row(list, t("tile_zones"), zc > 0 ? String.valueOf(zc) : "", SUB, true, v -> navigate(ZONES));
        row(list, t("tile_rules"), "", SUB, true, v -> navigate(RULES));
        row(list, t("tile_history"), "", SUB, true, v -> navigate(HISTORY));
        boolean ok = keepAliveOk() && on;
        row(list, t("keep_alive"), t(ok ? "ready" : "needs_attention"), ok ? MINT : AMBER, true, v -> navigate(KEEP));
        row(list, t("test"), "", SUB, true, v -> testSample());
    }

    private void stat(LinearLayout parent, int n, String label, int color) {
        LinearLayout col = new LinearLayout(this);
        col.setOrientation(LinearLayout.VERTICAL);
        parent.addView(col, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
        text(col, String.valueOf(n), 26, color, LIGHT);
        TextView l = text(col, label.toUpperCase(Locale.ROOT), 10, SUB, MED);
        l.setLetterSpacing(0.12f);
    }

    private void testSample() {
        Offer o = OfferParser.parse(Samples.escazu());
        if (o == null) return;
        Evaluation e = Evaluation.of(o, store.profile(), store.zones());
        dialog().setTitle(t("sample_title")).setMessage(e.summary()).setPositiveButton(t("ok"), null).show();
    }

    // ===================== VEHICLE =====================
    private void vehicle() {
        pageHeader(t("tile_vehicle"), null);
        int sel = Arrays.asList(Profile.TYPES).indexOf(draft.type);
        String[] names = new String[Profile.TYPES.length];
        for (int i = 0; i < names.length; i++) names[i] = t(Profile.TYPES[i]);
        caps(content, t("tile_vehicle"));
        segmented(content, Arrays.copyOfRange(names, 0, 3), sel < 3 ? sel : -1, i -> changeType(Profile.TYPES[i]));
        segmented(content, Arrays.copyOfRange(names, 3, 5), sel >= 3 ? sel - 3 : -1, i -> changeType(Profile.TYPES[i + 3]));

        boolean ev = draft.isElectric();
        LinearLayout a = padded(surface(content));
        EditText eff = field(a, t(ev ? "km_kwh" : "km_l"), fmt(draft.efficiency), DEC);
        EditText price = field(a, t(ev ? "price_kwh" : "price_l"), fmt(draft.energyPrice), DEC);
        EditText maint = field(a, t("maint"), fmt(draft.maintPerKm), DEC);

        LinearLayout b = padded(surface(content));
        EditText target = field(b, t("target"), fmt(draft.targetPerHour), DEC);
        EditText fixed = field(b, t("fixed"), fmt(draft.fixedPerHour), DEC);
        EditText fee = field(b, t("fee"), fmt(draft.feePercent), DEC);
        text(content, t("estimates"), 12, SUB, REG).setPadding(dp(4), dp(12), 0, 0);

        button(content, t("save"), true, v -> {
            draft.efficiency = val(eff, draft.efficiency);
            draft.energyPrice = val(price, draft.energyPrice);
            draft.maintPerKm = val(maint, draft.maintPerKm);
            draft.targetPerHour = Math.max(1, val(target, 5000));
            draft.fixedPerHour = Math.max(0, val(fixed, 0));
            draft.feePercent = Math.max(0, val(fee, 0));
            store.saveProfile(draft);
            saved();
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
        pageHeader(t("tile_rules"), null);

        LinearLayout cash = surface(content);
        Switch cashSw = switchRow(cash, t("avoid_cash"), t("avoid_cash_hint"), draft.avoidCash, false);
        cashSw.setOnCheckedChangeListener((b, checked) -> draft.avoidCash = checked);

        caps(content, t("home_area"));
        LinearLayout home = padded(surface(content));
        EditText homeTerms = field(home, t("home_area_hint"), draft.homeTerms, CAPS);
        EditText after = field(home, t("home_after"), draft.headingHomeAfter >= 0 ? String.valueOf(draft.headingHomeAfter) : "", NUM);

        caps(content, t("limits"));
        LinearLayout lim = padded(surface(content));
        EditText maxPickup = field(lim, t("max_pickup"), fmt(draft.maxPickupKm), DEC);
        EditText maxTrip = field(lim, t("max_trip"), fmt(draft.maxTripKm), DEC);

        caps(content, t("voice"));
        segmented(content, new String[]{t("voice_off"), t("voice_warn"), t("voice_all")},
                Math.max(0, Math.min(2, draft.voiceMode)), i -> draft.voiceMode = i);

        caps(content, t("rider_rules"));
        LinearLayout rider = padded(surface(content));
        EditText minTrips = field(rider, t("min_trips"), String.valueOf(draft.minRiderTrips), NUM);
        EditText minRating = field(rider, t("min_rating"), fmt(draft.minRating), DEC);

        button(content, t("save"), true, v -> {
            draft.homeTerms = homeTerms.getText().toString().trim();
            int a = (int) val(after, -1);
            draft.headingHomeAfter = a >= 0 && a <= 23 ? a : -1;
            draft.maxPickupKm = Math.max(0, val(maxPickup, 0));
            draft.maxTripKm = Math.max(0, val(maxTrip, 0));
            draft.minRiderTrips = (int) Math.max(0, val(minTrips, 10));
            draft.minRating = val(minRating, 4.7);
            store.saveProfile(draft);
            saved();
        });
    }

    // ===================== ZONES =====================
    private void zones() {
        pageHeader(t("tile_zones"), t("zones_hint"));
        List<Zone> all = store.zones();
        if (all.isEmpty()) {
            text(content, t("no_zones"), 18, SUB, LIGHT).setPadding(0, dp(28), 0, 0);
        } else {
            LinearLayout list = surface(content);
            ((LinearLayout.LayoutParams) list.getLayoutParams()).topMargin = dp(20);
            for (int i = 0; i < all.size(); i++) {
                final int idx = i;
                Zone z = all.get(i);
                if (i > 0) divider(list);
                LinearLayout r = new LinearLayout(this);
                r.setOrientation(LinearLayout.VERTICAL);
                r.setPadding(0, dp(14), 0, dp(14));
                list.addView(r);
                boolean danger = Zone.DANGER.equals(z.level);
                TextView name = text(r, "●  " + z.label, 16, TXT, REG);
                android.text.SpannableString sp = new android.text.SpannableString(name.getText());
                sp.setSpan(new android.text.style.ForegroundColorSpan(danger ? ROSE : AMBER), 0, 1, 0);
                name.setText(sp);
                text(r, z.terms + "  ·  " + sideText(z) + "  ·  " + hoursText(z), 13, SUB, REG).setPadding(dp(22), dp(2), 0, 0);
                r.setOnClickListener(v -> editZone(idx));
            }
        }
        button(content, t("add_zone"), true, v -> editZone(-1));
    }

    private String sideText(Zone z) {
        return t(Zone.PICKUP.equals(z.appliesTo) ? "side_pickup_only" : Zone.DROPOFF.equals(z.appliesTo) ? "side_dropoff_only" : "side_both");
    }

    private String hoursText(Zone z) {
        if (z.startHour < 0 || z.endHour < 0 || z.startHour == z.endHour) return t("all_day");
        return String.format(Locale.US, "%02d:00–%02d:00", z.startHour, z.endHour);
    }

    private void editZone(int index) {
        List<Zone> all = store.zones();
        Zone z = index >= 0 ? all.get(index) : new Zone();
        final int[] level = {Zone.CAUTION.equals(z.level) ? 1 : 0};
        final int[] side = {Zone.PICKUP.equals(z.appliesTo) ? 1 : Zone.DROPOFF.equals(z.appliesTo) ? 2 : 0};

        LinearLayout f = new LinearLayout(this);
        f.setOrientation(LinearLayout.VERTICAL);
        f.setPadding(dp(22), dp(4), dp(22), dp(8));
        EditText terms = field(f, t("zone_terms"), z.terms, CAPS);
        terms.setHint("PAVAS, LEON XIII");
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
                    if (z.terms.isEmpty()) {
                        Toast.makeText(this, t("need_terms"), Toast.LENGTH_LONG).show();
                        return;
                    }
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

    // ===================== HISTORY =====================
    private void history() {
        pageHeader(t("tile_history"), null);

        caps(content, t("best_places"));
        LinearLayout bp = padded(surface(content));
        List<String> best = store.bestPlaces();
        if (best.isEmpty()) text(bp, t("best_empty"), 14, SUB, REG).setPadding(0, dp(10), 0, 0);
        for (String s : best) text(bp, s, 14, TXT, REG).setPadding(0, dp(10), 0, 0);

        caps(content, t("recent"));
        List<Store.Row> rows = store.recent(40);
        if (rows.isEmpty()) {
            text(content, t("no_history"), 18, SUB, LIGHT).setPadding(0, dp(8), 0, 0);
        } else {
            LinearLayout list = surface(content);
            SimpleDateFormat df = new SimpleDateFormat("dd/MM  HH:mm", Locale.US);
            for (int i = 0; i < rows.size(); i++) {
                Store.Row r = rows.get(i);
                if (i > 0) divider(list);
                boolean risky = !"NONE".equals(r.risk);
                int color = risky ? ROSE : "GOOD".equals(r.verdict) ? MINT : "MARGINAL".equals(r.verdict) ? AMBER : SUB;
                LinearLayout item = new LinearLayout(this);
                item.setOrientation(LinearLayout.VERTICAL);
                item.setPadding(0, dp(12), 0, dp(12));
                list.addView(item);
                LinearLayout top = new LinearLayout(this);
                top.setOrientation(LinearLayout.HORIZONTAL);
                item.addView(top);
                TextView money = text(top, "●  " + Text.crc(r.netPerHour) + " /h", 16, TXT, REG);
                android.text.SpannableString sp = new android.text.SpannableString(money.getText());
                sp.setSpan(new android.text.style.ForegroundColorSpan(color), 0, 1, 0);
                money.setText(sp);
                money.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
                text(top, df.format(new Date(r.ts)), 12, SUB, REG);
                String detail = Text.crc(r.fare) + "  ·  " + Text.km(r.km) + "  ·  " + r.min + " min"
                        + (r.dropoff == null || r.dropoff.isEmpty() ? "" : "  →  " + r.dropoff);
                text(item, detail, 12, SUB, REG).setPadding(dp(22), dp(2), 0, 0);
            }
        }

        LinearLayout actions = new LinearLayout(this);
        actions.setOrientation(LinearLayout.HORIZONTAL);
        content.addView(actions);
        TextView exp = button(actions, t("export"), false, v -> {
            Intent i = new Intent(Intent.ACTION_SEND);
            i.setType("text/csv");
            i.putExtra(Intent.EXTRA_SUBJECT, "Copiloto CR");
            i.putExtra(Intent.EXTRA_TEXT, store.csv());
            startActivity(Intent.createChooser(i, t("export")));
        });
        TextView clr = button(actions, t("clear"), false, v -> dialog().setMessage(t("clear_confirm"))
                .setPositiveButton(t("delete"), (d, w) -> { store.clearHistory(); show(HISTORY); })
                .setNegativeButton(t("cancel"), null).show());
        clr.setTextColor(ROSE);
        LinearLayout.LayoutParams l1 = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1);
        l1.topMargin = dp(20); l1.rightMargin = dp(6);
        exp.setLayoutParams(l1);
        LinearLayout.LayoutParams l2 = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1);
        l2.topMargin = dp(20); l2.leftMargin = dp(6);
        clr.setLayoutParams(l2);
    }

    // ===================== KEEP ALIVE =====================
    private void keepAlive() {
        pageHeader(t("keep_alive"), t("keep_alive_hint"));

        LinearLayout list = surface(content);
        ((LinearLayout.LayoutParams) list.getLayoutParams()).topMargin = dp(20);
        boolean reader = KeepAlive.readerEnabled(this);
        row(list, t(reader ? "reader_on" : "reader_off"), t(reader ? "ready" : "needs_attention"), reader ? MINT : AMBER, false,
                v -> startActivity(new Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)));
        boolean battery = KeepAlive.batteryUnrestricted(this);
        row(list, t("battery"), battery ? t("ready") : t("battery_hint"), battery ? MINT : AMBER, true,
                battery ? null : (View.OnClickListener) v -> KeepAlive.askBattery(this));
        LinearLayout auto = row(list, t("autostart"), "", SUB, true, v -> KeepAlive.openAutostart(this));
        divider(list);
        LinearLayout lock = new LinearLayout(this);
        lock.setOrientation(LinearLayout.VERTICAL);
        lock.setPadding(0, dp(14), 0, dp(14));
        list.addView(lock);
        text(lock, t("lock_recents"), 16, TXT, REG);
        text(lock, t("lock_recents_hint"), 13, SUB, REG).setPadding(0, dp(2), 0, 0);
        text(content, t("autostart_hint"), 12, SUB, REG).setPadding(dp(4), dp(10), 0, 0);

        caps(content, t("selfheal"));
        LinearLayout heal = padded(surface(content));
        if (KeepAlive.canSelfRepair(this)) {
            TextView ok = text(heal, "●  " + t("selfheal_on"), 15, TXT, REG);
            ok.setPadding(0, dp(10), 0, 0);
            android.text.SpannableString sp = new android.text.SpannableString(ok.getText());
            sp.setSpan(new android.text.style.ForegroundColorSpan(MINT), 0, 1, 0);
            ok.setText(sp);
        } else {
            text(heal, t("selfheal_hint"), 14, SUB, REG).setPadding(0, dp(10), 0, dp(8));
            TextView cmd = text(heal, KeepAlive.ADB_COMMAND, 12, TXT, Typeface.MONOSPACE);
            cmd.setPadding(dp(12), dp(12), dp(12), dp(12));
            cmd.setBackground(shape(SURFACE2, 10, 0));
            cmd.setTextIsSelectable(true);
            button(heal, t("copy"), false, v -> {
                ClipboardManager cm = (ClipboardManager) getSystemService(Context.CLIPBOARD_SERVICE);
                if (cm != null) cm.setPrimaryClip(ClipData.newPlainText("adb", KeepAlive.ADB_COMMAND));
                Toast.makeText(this, t("copied"), Toast.LENGTH_SHORT).show();
            });
        }
    }
}
