package com.copilotocr;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Intent;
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
import android.widget.TextView;
import android.widget.Toast;

import java.text.SimpleDateFormat;
import java.util.Arrays;
import java.util.Date;
import java.util.List;
import java.util.Locale;
import java.util.function.IntConsumer;

/** Simple, visual, dark UI: a home screen with big tiles and one page per topic. No libraries. */
public class MainActivity extends Activity {
    private static final int BG = 0xFF121418, CARD = 0xFF1E2228, CARD2 = 0xFF2C323A, TXT = 0xFFFFFFFF, SUB = 0xFF9AA3AD,
            GREEN = 0xFF1B7F3B, LIGHT_GREEN = 0xFF4CD083, RED = 0xFFB00020, ACCENT = 0xFF2E9D6B,
            DANGER_CARD = 0xFF40181F, CAUTION_CARD = 0xFF40310F;
    private static final String HOME = "home", VEHICLE = "vehicle", ZONES = "zones", RULES = "rules", HISTORY = "history";
    private static final int NUM = InputType.TYPE_CLASS_NUMBER, DEC = InputType.TYPE_CLASS_NUMBER | InputType.TYPE_NUMBER_FLAG_DECIMAL,
            TEXT = InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_CAP_CHARACTERS;

    private Store store;
    private ScrollView scroll;
    private LinearLayout content;
    private String page = HOME;
    private Profile draft;

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        store = new Store(this);
        getWindow().getDecorView().setBackgroundColor(BG);
        scroll = new ScrollView(this);
        scroll.setBackgroundColor(BG);
        content = new LinearLayout(this);
        content.setOrientation(LinearLayout.VERTICAL);
        content.setPadding(dp(16), dp(20), dp(16), dp(40));
        scroll.addView(content);
        setContentView(scroll);
    }

    @Override protected void onResume() {
        super.onResume();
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
            default: home(); break;
        }
        scroll.scrollTo(0, 0);
    }

    // =============== building blocks ===============
    private int dp(float v) {
        return Math.round(TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, v, getResources().getDisplayMetrics()));
    }

    private GradientDrawable round(int color, float radius) {
        GradientDrawable g = new GradientDrawable();
        g.setColor(color);
        g.setCornerRadius(dp(radius));
        return g;
    }

    private TextView label(ViewGroup parent, String s, float sp, int color, boolean bold) {
        TextView tv = new TextView(this);
        tv.setText(s);
        tv.setTextSize(TypedValue.COMPLEX_UNIT_SP, sp);
        tv.setTextColor(color);
        if (bold) tv.setTypeface(Typeface.DEFAULT_BOLD);
        parent.addView(tv);
        return tv;
    }

    private LinearLayout card(ViewGroup parent, int color) {
        LinearLayout c = new LinearLayout(this);
        c.setOrientation(LinearLayout.VERTICAL);
        c.setPadding(dp(16), dp(14), dp(16), dp(14));
        c.setBackground(round(color, 18));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.topMargin = dp(12);
        parent.addView(c, lp);
        return c;
    }

    private TextView bigButton(ViewGroup parent, String s, int color, View.OnClickListener l) {
        TextView b = new TextView(this);
        b.setText(s);
        b.setTextSize(TypedValue.COMPLEX_UNIT_SP, 18);
        b.setTextColor(TXT);
        b.setTypeface(Typeface.DEFAULT_BOLD);
        b.setGravity(Gravity.CENTER);
        b.setPadding(dp(16), dp(16), dp(16), dp(16));
        b.setBackground(round(color, 16));
        b.setOnClickListener(l);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.topMargin = dp(12);
        parent.addView(b, lp);
        return b;
    }

    /** A row of equal-width chips; the picked one turns green. */
    private void chips(ViewGroup parent, String[] labels, int selected, IntConsumer onPick) {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        LinearLayout.LayoutParams rp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        rp.topMargin = dp(8);
        parent.addView(row, rp);
        TextView[] all = new TextView[labels.length];
        for (int i = 0; i < labels.length; i++) {
            final int idx = i;
            TextView c = new TextView(this);
            c.setText(labels[i]);
            c.setTextSize(TypedValue.COMPLEX_UNIT_SP, 15);
            c.setTextColor(TXT);
            c.setGravity(Gravity.CENTER);
            c.setPadding(dp(6), dp(14), dp(6), dp(14));
            c.setBackground(round(i == selected ? ACCENT : CARD2, 14));
            c.setOnClickListener(v -> {
                for (int k = 0; k < all.length; k++) all[k].setBackground(round(k == idx ? ACCENT : CARD2, 14));
                onPick.accept(idx);
            });
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1);
            lp.leftMargin = i == 0 ? 0 : dp(6);
            row.addView(c, lp);
            all[i] = c;
        }
    }

    private EditText field(ViewGroup parent, String labelText, String value, int inputType) {
        TextView l = label(parent, labelText, 14, SUB, false);
        l.setPadding(0, dp(10), 0, dp(4));
        EditText e = new EditText(this);
        e.setInputType(inputType);
        e.setSingleLine(true);
        e.setText(value);
        e.setTextColor(TXT);
        e.setHintTextColor(SUB);
        e.setTextSize(TypedValue.COMPLEX_UNIT_SP, 18);
        e.setPadding(dp(14), dp(12), dp(14), dp(12));
        e.setBackground(round(CARD2, 12));
        parent.addView(e);
        return e;
    }

    private void pageHeader(String title) {
        TextView back = label(content, t("back"), 17, LIGHT_GREEN, true);
        back.setPadding(0, dp(4), dp(24), dp(10));
        back.setOnClickListener(v -> show(HOME));
        label(content, title, 28, TXT, true);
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

    // =============== HOME ===============
    private void home() {
        LinearLayout header = new LinearLayout(this);
        header.setOrientation(LinearLayout.HORIZONTAL);
        header.setGravity(Gravity.CENTER_VERTICAL);
        content.addView(header);
        TextView title = label(header, "Copiloto CR", 26, TXT, true);
        title.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
        for (String l : I18n.LANGS) {
            TextView c = new TextView(this);
            c.setText(l.toUpperCase(Locale.ROOT));
            c.setTextColor(TXT);
            c.setTypeface(Typeface.DEFAULT_BOLD);
            c.setPadding(dp(10), dp(6), dp(10), dp(6));
            c.setBackground(round(l.equals(store.lang()) ? ACCENT : CARD2, 12));
            c.setOnClickListener(v -> { store.setLang(l); draft = store.profile(); show(HOME); });
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            lp.leftMargin = dp(6);
            header.addView(c, lp);
        }
        label(content, t("tagline"), 14, SUB, false).setPadding(0, dp(6), 0, 0);

        // Reader status
        boolean on = readerEnabled();
        LinearLayout st = card(content, on ? GREEN : RED);
        label(st, t(on ? "reader_on" : "reader_off"), 18, TXT, true);
        if (!on) label(st, t("restricted"), 13, TXT, false).setPadding(0, dp(6), 0, 0);
        st.setOnClickListener(v -> startActivity(new Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)));

        // Today
        LinearLayout today = card(content, CARD);
        label(today, t("today"), 13, SUB, true);
        int[] c = store.todayCounts();
        if (c[0] == 0) {
            label(today, t("no_offers"), 18, TXT, false).setPadding(0, dp(6), 0, 0);
        } else {
            double[] r = store.todayRates();
            label(today, Text.crc(r[0]) + "/h", 40, r[0] >= draft.targetPerHour ? LIGHT_GREEN : TXT, true);
            label(today, t("avg_hour") + " · " + c[0] + " " + t("offers"), 14, SUB, false);
            label(today, "✅ " + c[1] + "     ⚠️ " + c[2] + "     ❌ " + c[3] + "     ⛔ " + c[4], 20, TXT, false)
                    .setPadding(0, dp(10), 0, 0);
        }

        // Heading home
        boolean hh = store.headingHomeNow();
        bigButton(content, t(hh ? "heading_on" : "heading_off"), hh ? GREEN : CARD, v -> {
            store.setHeadingHomeNow(!hh);
            show(HOME);
        });

        // Tiles
        String[][] tiles = {{"🚗", "tile_vehicle", VEHICLE}, {"📍", "tile_zones", ZONES},
                {"⚙️", "tile_rules", RULES}, {"📋", "tile_history", HISTORY}};
        for (int row = 0; row < 2; row++) {
            LinearLayout r = new LinearLayout(this);
            r.setOrientation(LinearLayout.HORIZONTAL);
            content.addView(r);
            for (int col = 0; col < 2; col++) {
                final String[] tile = tiles[row * 2 + col];
                LinearLayout tl = new LinearLayout(this);
                tl.setOrientation(LinearLayout.VERTICAL);
                tl.setGravity(Gravity.CENTER);
                tl.setBackground(round(CARD, 18));
                label(tl, tile[0], 38, TXT, false).setGravity(Gravity.CENTER);
                label(tl, t(tile[1]), 17, TXT, true).setGravity(Gravity.CENTER);
                tl.setOnClickListener(v -> navigate(tile[2]));
                LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, dp(124), 1);
                lp.topMargin = dp(12);
                if (col == 0) lp.rightMargin = dp(6); else lp.leftMargin = dp(6);
                r.addView(tl, lp);
            }
        }
        TextView test = bigButton(content, t("test"), CARD2, v -> testSample());
        test.setTextSize(TypedValue.COMPLEX_UNIT_SP, 15);
    }

    private boolean readerEnabled() {
        String s = Settings.Secure.getString(getContentResolver(), Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES);
        return s != null && s.contains(getPackageName() + "/");
    }

    private void testSample() {
        Offer o = OfferParser.parse(Samples.escazu());
        if (o == null) return;
        Evaluation e = Evaluation.of(o, store.profile(), store.zones());
        dialog().setTitle(t("sample_title")).setMessage(e.summary()).setPositiveButton(t("ok"), null).show();
    }

    // =============== VEHICLE ===============
    private void vehicle() {
        pageHeader("🚗  " + t("tile_vehicle"));
        LinearLayout tc = card(content, CARD);
        int sel = Arrays.asList(Profile.TYPES).indexOf(draft.type);
        String[] names = new String[Profile.TYPES.length];
        for (int i = 0; i < names.length; i++) names[i] = t(Profile.TYPES[i]);
        chips(tc, Arrays.copyOfRange(names, 0, 3), sel < 3 ? sel : -1, i -> changeType(Profile.TYPES[i]));
        chips(tc, Arrays.copyOfRange(names, 3, 5), sel >= 3 ? sel - 3 : -1, i -> changeType(Profile.TYPES[i + 3]));

        boolean ev = draft.isElectric();
        LinearLayout fc = card(content, CARD);
        EditText eff = field(fc, t(ev ? "km_kwh" : "km_l"), fmt(draft.efficiency), DEC);
        EditText price = field(fc, t(ev ? "price_kwh" : "price_l"), fmt(draft.energyPrice), DEC);
        EditText maint = field(fc, t("maint"), fmt(draft.maintPerKm), DEC);

        LinearLayout mc = card(content, CARD);
        EditText target = field(mc, t("target"), fmt(draft.targetPerHour), DEC);
        EditText fixed = field(mc, t("fixed"), fmt(draft.fixedPerHour), DEC);
        EditText fee = field(mc, t("fee"), fmt(draft.feePercent), DEC);
        label(content, t("estimates"), 13, SUB, false).setPadding(0, dp(10), 0, 0);

        bigButton(content, t("save"), GREEN, v -> {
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

    // =============== RULES ===============
    private void rules() {
        pageHeader("⚙️  " + t("tile_rules"));

        LinearLayout cc = card(content, draft.avoidCash ? RED : CARD);
        TextView ct = label(cc, t("avoid_cash") + (draft.avoidCash ? "   ✓" : "   ✗"), 19, TXT, true);
        label(cc, t("avoid_cash_hint"), 13, TXT, false);
        cc.setOnClickListener(v -> {
            draft.avoidCash = !draft.avoidCash;
            cc.setBackground(round(draft.avoidCash ? RED : CARD, 18));
            ct.setText(t("avoid_cash") + (draft.avoidCash ? "   ✓" : "   ✗"));
        });

        LinearLayout hc = card(content, CARD);
        label(hc, t("home_area"), 19, TXT, true);
        EditText home = field(hc, t("home_area_hint"), draft.homeTerms, TEXT);
        EditText after = field(hc, t("home_after"), draft.headingHomeAfter >= 0 ? String.valueOf(draft.headingHomeAfter) : "", NUM);

        LinearLayout dc = card(content, CARD);
        label(dc, t("limits"), 19, TXT, true);
        EditText maxPickup = field(dc, t("max_pickup"), fmt(draft.maxPickupKm), DEC);
        EditText maxTrip = field(dc, t("max_trip"), fmt(draft.maxTripKm), DEC);

        LinearLayout vc = card(content, CARD);
        label(vc, t("voice"), 19, TXT, true);
        chips(vc, new String[]{t("voice_off"), t("voice_warn"), t("voice_all")},
                Math.max(0, Math.min(2, draft.voiceMode)), i -> draft.voiceMode = i);

        LinearLayout rc = card(content, CARD);
        label(rc, t("rider_rules"), 19, TXT, true);
        EditText minTrips = field(rc, t("min_trips"), String.valueOf(draft.minRiderTrips), NUM);
        EditText minRating = field(rc, t("min_rating"), fmt(draft.minRating), DEC);

        bigButton(content, t("save"), GREEN, v -> {
            draft.homeTerms = home.getText().toString().trim();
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

    // =============== ZONES ===============
    private void zones() {
        pageHeader("📍  " + t("tile_zones"));
        label(content, t("zones_hint"), 14, SUB, false).setPadding(0, dp(6), 0, 0);
        List<Zone> all = store.zones();
        if (all.isEmpty()) label(content, t("no_zones"), 16, SUB, false).setPadding(0, dp(16), 0, 0);
        for (int i = 0; i < all.size(); i++) {
            final int idx = i;
            Zone z = all.get(i);
            boolean danger = Zone.DANGER.equals(z.level);
            LinearLayout zc = card(content, danger ? DANGER_CARD : CAUTION_CARD);
            label(zc, (danger ? "⛔  " : "⚠️  ") + z.label, 18, TXT, true);
            label(zc, z.terms, 14, SUB, false);
            label(zc, sideText(z) + " · " + hoursText(z), 13, SUB, false);
            zc.setOnClickListener(v -> editZone(idx));
        }
        bigButton(content, t("add_zone"), GREEN, v -> editZone(-1));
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
        f.setPadding(dp(20), dp(4), dp(20), dp(8));
        EditText terms = field(f, t("zone_terms"), z.terms, TEXT);
        terms.setHint("PAVAS, LEON XIII");
        EditText name = field(f, t("zone_name"), z.label, InputType.TYPE_CLASS_TEXT);
        chips(f, new String[]{t("level_danger"), t("level_caution")}, level[0], i -> level[0] = i);
        chips(f, new String[]{t("side_both"), t("side_pickup_only"), t("side_dropoff_only")}, side[0], i -> side[0] = i);
        EditText from = field(f, t("hours_from"), z.startHour >= 0 ? String.valueOf(z.startHour) : "", NUM);
        EditText to = field(f, t("hours_to"), z.endHour >= 0 ? String.valueOf(z.endHour) : "", NUM);
        EditText note = field(f, t("note"), z.note, InputType.TYPE_CLASS_TEXT);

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

    // =============== HISTORY ===============
    private void history() {
        pageHeader("📋  " + t("tile_history"));

        LinearLayout bp = card(content, CARD);
        label(bp, t("best_places"), 17, TXT, true);
        List<String> best = store.bestPlaces();
        if (best.isEmpty()) label(bp, t("best_empty"), 14, SUB, false);
        for (String s : best) label(bp, s, 14, TXT, false).setPadding(0, dp(4), 0, 0);

        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        content.addView(row);
        TextView exp = bigButton(row, t("export"), ACCENT, v -> {
            Intent i = new Intent(Intent.ACTION_SEND);
            i.setType("text/csv");
            i.putExtra(Intent.EXTRA_SUBJECT, "Copiloto CR");
            i.putExtra(Intent.EXTRA_TEXT, store.csv());
            startActivity(Intent.createChooser(i, t("export")));
        });
        TextView clr = bigButton(row, t("clear"), CARD2, v -> dialog().setMessage(t("clear_confirm"))
                .setPositiveButton(t("delete"), (d, w) -> { store.clearHistory(); show(HISTORY); })
                .setNegativeButton(t("cancel"), null).show());
        LinearLayout.LayoutParams l1 = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1);
        l1.topMargin = dp(12); l1.rightMargin = dp(6);
        exp.setLayoutParams(l1);
        LinearLayout.LayoutParams l2 = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1);
        l2.topMargin = dp(12); l2.leftMargin = dp(6);
        clr.setLayoutParams(l2);

        label(content, t("recent"), 17, TXT, true).setPadding(0, dp(18), 0, 0);
        List<Store.Row> rows = store.recent(40);
        if (rows.isEmpty()) label(content, t("no_history"), 15, SUB, false).setPadding(0, dp(8), 0, 0);
        SimpleDateFormat df = new SimpleDateFormat("dd/MM HH:mm", Locale.US);
        for (Store.Row r : rows) {
            boolean risky = !"NONE".equals(r.risk);
            String icon = "GOOD".equals(r.verdict) ? "✅" : "MARGINAL".equals(r.verdict) ? "⚠️" : "❌";
            LinearLayout rc = card(content, risky ? DANGER_CARD : CARD);
            label(rc, icon + "  " + Text.crc(r.netPerHour) + "/h" + (risky ? "   ⛔" : ""), 18, TXT, true);
            label(rc, df.format(new Date(r.ts)) + "  ·  " + Text.crc(r.fare) + "  ·  " + Text.km(r.km) + "  ·  " + r.min + " min", 13, SUB, false);
            if (r.dropoff != null && !r.dropoff.isEmpty()) label(rc, "→ " + r.dropoff, 13, SUB, false);
        }
    }
}
