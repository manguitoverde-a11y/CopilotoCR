package com.copilotocr;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Intent;
import android.graphics.Color;
import android.graphics.Typeface;
import android.os.Bundle;
import android.provider.Settings;
import android.text.InputType;
import android.util.TypedValue;
import android.view.View;
import android.view.ViewGroup;
import android.widget.AdapterView;
import android.widget.ArrayAdapter;
import android.widget.Button;
import android.widget.CheckBox;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.Spinner;
import android.widget.TextView;
import android.widget.Toast;

import java.util.List;
import java.util.Locale;

/** Settings, zones, today's dashboard and history. Plain Android views, no libraries. */
public class MainActivity extends Activity {
    private Store store;
    private LinearLayout root;
    private TextView status, dashboard, places, history, effLabel, priceLabel;
    private Spinner typeSpinner;
    private EditText eff, price, maint, fixed, fee, target, minTrips, minRating;
    private LinearLayout zoneList;
    private boolean spinnerReady;
    private CheckBox avoidCash;
    private EditText homeTerms, maxPickup, maxTrip, homeAfter;
    private Spinner voiceSpinner;
    private Button headingHomeBtn;

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        store = new Store(this);
        ScrollView sv = new ScrollView(this);
        root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(dp(16), dp(16), dp(16), dp(48));
        sv.addView(root);
        setContentView(sv);
        build();
    }

    @Override protected void onResume() {
        super.onResume();
        refresh();
    }

    // ---------------- layout helpers ----------------
    private int dp(float v) {
        return Math.round(TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, v, getResources().getDisplayMetrics()));
    }

    private TextView heading(String s) {
        TextView t = new TextView(this);
        t.setText(s);
        t.setTextSize(TypedValue.COMPLEX_UNIT_SP, 20);
        t.setTypeface(t.getTypeface(), Typeface.BOLD);
        t.setPadding(0, dp(22), 0, dp(6));
        root.addView(t);
        return t;
    }

    private TextView text(String s) {
        TextView t = new TextView(this);
        t.setText(s);
        t.setTextSize(TypedValue.COMPLEX_UNIT_SP, 15);
        t.setPadding(0, dp(2), 0, dp(2));
        root.addView(t);
        return t;
    }

    private Button button(ViewGroup parent, String s, View.OnClickListener l) {
        Button btn = new Button(this);
        btn.setText(s);
        btn.setAllCaps(false);
        btn.setOnClickListener(l);
        parent.addView(btn);
        return btn;
    }

    private EditText field(ViewGroup parent, String label, boolean decimal) {
        TextView l = new TextView(this);
        l.setText(label);
        l.setPadding(0, dp(8), 0, 0);
        parent.addView(l);
        EditText e = new EditText(this);
        e.setInputType(InputType.TYPE_CLASS_NUMBER | (decimal ? InputType.TYPE_NUMBER_FLAG_DECIMAL : 0));
        e.setSingleLine(true);
        parent.addView(e);
        if (parent == root && effLabel == null) effLabel = l;
        else if (parent == root && priceLabel == null) priceLabel = l;
        return e;
    }

    private static String fmt(double v) {
        return v == Math.rint(v) ? String.valueOf((long) v) : String.format(Locale.US, "%.2f", v);
    }

    private static double val(EditText e, double def) {
        try { return Double.parseDouble(e.getText().toString().trim().replace(',', '.')); } catch (Exception x) { return def; }
    }

    // ---------------- screen ----------------
    private void build() {
        TextView title = new TextView(this);
        title.setText("Copiloto CR");
        title.setTextSize(TypedValue.COMPLEX_UNIT_SP, 28);
        title.setTypeface(title.getTypeface(), Typeface.BOLD);
        root.addView(title);
        text("Reads Uber offers, shows if they pay at least your hourly target, and warns about your risk zones. It never taps anything for you.");

        heading("Reader");
        status = text("");
        button(root, "Turn on the reader (Accessibility settings)", v ->
                startActivity(new Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)));
        text("If Android greys out the switch (\"restricted setting\"): open Settings → Apps → Copiloto CR → ⋮ menu → Allow restricted settings, then try again.");
        button(root, "Test with a sample offer", v -> testSample());
        headingHomeBtn = button(root, "", v -> {
            store.setHeadingHomeNow(!store.headingHomeNow());
            refresh();
        });

        heading("Today");
        dashboard = text("");
        text("Best drop-off places by average ₡/h:");
        places = text("");

        heading("Vehicle & earnings");
        TextView tl = new TextView(this);
        tl.setText("Vehicle type");
        root.addView(tl);
        typeSpinner = new Spinner(this);
        typeSpinner.setAdapter(new ArrayAdapter<>(this, android.R.layout.simple_spinner_dropdown_item, Profile.TYPES));
        root.addView(typeSpinner);
        eff = field(root, "km per liter", true);
        price = field(root, "₡ per liter", true);
        maint = field(root, "Maintenance & tire wear, ₡ per km", true);
        fixed = field(root, "Fixed costs per driving hour, ₡ (insurance, rental, phone…)", true);
        fee = field(root, "Extra commission % (0 if the card already shows your earnings)", true);
        target = field(root, "Good if net per hour is at least, ₡ (5000 ≈ US$10/h)", true);
        minTrips = field(root, "Warn if rider has fewer trips than", false);
        minRating = field(root, "Warn if rider rating below", true);
        text("Defaults are rough estimates. Put in your real consumption and prices for accurate results.");
        typeSpinner.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener() {
            @Override public void onItemSelected(AdapterView<?> p, View v, int pos, long id) {
                String type = Profile.TYPES[pos];
                boolean electric = Profile.ELECTRIC.equals(type);
                effLabel.setText(electric ? "km per kWh" : "km per liter");
                priceLabel.setText(electric ? "₡ per kWh" : "₡ per liter");
                if (spinnerReady) { // user changed type: load that type's starting estimates
                    Profile d = Profile.defaults(type);
                    eff.setText(fmt(d.efficiency));
                    price.setText(fmt(d.energyPrice));
                    maint.setText(fmt(d.maintPerKm));
                }
                spinnerReady = true;
            }
            @Override public void onNothingSelected(AdapterView<?> p) {}
        });
        heading("Trip rules");
        avoidCash = new CheckBox(this);
        avoidCash.setText("Avoid cash trips (red card, whatever they pay)");
        root.addView(avoidCash);
        TextView hl = new TextView(this);
        hl.setText("Home area — place names as Uber writes them, comma-separated (e.g. ESCAZU, SANTA ANA)");
        hl.setPadding(0, dp(8), 0, 0);
        root.addView(hl);
        homeTerms = new EditText(this);
        homeTerms.setSingleLine(true);
        root.addView(homeTerms);
        maxPickup = field(root, "Max km to pickup (0 = no limit)", true);
        maxTrip = field(root, "Max trip km (0 = no limit)", true);
        homeAfter = field(root, "Heading home automatically from hour (0-23, empty = never)", false);
        text("Heading home: only trips that end in your home area are good.");
        TextView vl = new TextView(this);
        vl.setText("Voice");
        vl.setPadding(0, dp(8), 0, 0);
        root.addView(vl);
        voiceSpinner = new Spinner(this);
        voiceSpinner.setAdapter(new ArrayAdapter<>(this, android.R.layout.simple_spinner_dropdown_item,
                new String[]{"Off (silent)", "Warnings only (cash, risk zones, new riders)", "Every offer"}));
        root.addView(voiceSpinner);

        button(root, "Save settings", v -> saveProfile());

        heading("Risk zones");
        text("Uber shows places as NEIGHBOURHOOD - DISTRICT - CANTON. Add the names you want to be warned about (district or neighbourhood works best).");
        zoneList = new LinearLayout(this);
        zoneList.setOrientation(LinearLayout.VERTICAL);
        root.addView(zoneList);
        button(root, "+ Add zone", v -> editZone(-1));

        heading("History");
        LinearLayout row = new LinearLayout(this);
        root.addView(row);
        button(row, "Export CSV", v -> {
            Intent i = new Intent(Intent.ACTION_SEND);
            i.setType("text/csv");
            i.putExtra(Intent.EXTRA_SUBJECT, "Copiloto CR offers");
            i.putExtra(Intent.EXTRA_TEXT, store.csv());
            startActivity(Intent.createChooser(i, "Export offers"));
        });
        button(row, "Clear", v -> new AlertDialog.Builder(this).setMessage("Delete all recorded offers?")
                .setPositiveButton("Delete", (d, w) -> { store.clearHistory(); refresh(); })
                .setNegativeButton("Cancel", null).show());
        history = text("");
        history.setTypeface(Typeface.MONOSPACE);
        history.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12);

        loadProfile();
    }

    private void refresh() {
        boolean on = readerEnabled();
        status.setText(on ? "● Reader is ON — open Uber Driver and go online." : "● Reader is OFF — turn it on below.");
        status.setTextColor(on ? Color.rgb(27, 127, 59) : Color.rgb(176, 0, 32));
        headingHomeBtn.setText(store.headingHomeNow() ? "🏠 Heading home: ON (tap to turn off)" : "🏠 Start heading home");
        dashboard.setText(store.todaySummary());
        places.setText(store.placeStats());
        history.setText(store.recent(30));
        renderZones();
    }

    private boolean readerEnabled() {
        String s = Settings.Secure.getString(getContentResolver(), Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES);
        return s != null && s.contains(getPackageName() + "/");
    }

    // ---------------- profile ----------------
    private void loadProfile() {
        Profile p = store.profile();
        int idx = 0;
        for (int i = 0; i < Profile.TYPES.length; i++) if (Profile.TYPES[i].equals(p.type)) idx = i;
        spinnerReady = false;
        typeSpinner.setSelection(idx);
        eff.setText(fmt(p.efficiency));
        price.setText(fmt(p.energyPrice));
        maint.setText(fmt(p.maintPerKm));
        fixed.setText(fmt(p.fixedPerHour));
        fee.setText(fmt(p.feePercent));
        target.setText(fmt(p.targetPerHour));
        minTrips.setText(String.valueOf(p.minRiderTrips));
        minRating.setText(fmt(p.minRating));
        avoidCash.setChecked(p.avoidCash);
        homeTerms.setText(p.homeTerms);
        maxPickup.setText(fmt(p.maxPickupKm));
        maxTrip.setText(fmt(p.maxTripKm));
        homeAfter.setText(p.headingHomeAfter >= 0 ? String.valueOf(p.headingHomeAfter) : "");
        voiceSpinner.setSelection(Math.max(0, Math.min(2, p.voiceMode)));
    }

    private Profile profileFromForm() {
        Profile p = Profile.defaults(Profile.TYPES[typeSpinner.getSelectedItemPosition()]);
        p.efficiency = val(eff, p.efficiency);
        p.energyPrice = val(price, p.energyPrice);
        p.maintPerKm = val(maint, p.maintPerKm);
        p.fixedPerHour = val(fixed, 0);
        p.feePercent = val(fee, 0);
        p.targetPerHour = val(target, 5000);
        p.minRiderTrips = (int) val(minTrips, 10);
        p.minRating = val(minRating, 4.7);
        p.avoidCash = avoidCash.isChecked();
        p.homeTerms = homeTerms.getText().toString().trim();
        p.maxPickupKm = Math.max(0, val(maxPickup, 0));
        p.maxTripKm = Math.max(0, val(maxTrip, 0));
        int after = (int) val(homeAfter, -1);
        p.headingHomeAfter = after >= 0 && after <= 23 ? after : -1;
        p.headingHomeNow = store.headingHomeNow();
        p.voiceMode = voiceSpinner.getSelectedItemPosition();
        return p;
    }

    private void saveProfile() {
        store.saveProfile(profileFromForm());
        Toast.makeText(this, "Saved", Toast.LENGTH_SHORT).show();
    }

    private void testSample() {
        Offer o = OfferParser.parse(Samples.escazu());
        if (o == null) { Toast.makeText(this, "Parser failed", Toast.LENGTH_LONG).show(); return; }
        Evaluation e = Evaluation.of(o, profileFromForm(), store.zones());
        new AlertDialog.Builder(this).setTitle("Sample: real Escazú offer")
                .setMessage(e.summary() + "\n\n(Uses the settings currently on screen, saved or not.)")
                .setPositiveButton("OK", null).show();
    }

    // ---------------- zones ----------------
    private void renderZones() {
        zoneList.removeAllViews();
        List<Zone> zones = store.zones();
        if (zones.isEmpty()) {
            TextView t = new TextView(this);
            t.setText("No zones yet.");
            zoneList.addView(t);
        }
        for (int i = 0; i < zones.size(); i++) {
            Zone z = zones.get(i);
            final int idx = i;
            LinearLayout row = new LinearLayout(this);
            row.setOrientation(LinearLayout.HORIZONTAL);
            row.setPadding(0, dp(4), 0, dp(4));
            TextView t = new TextView(this);
            String side = Zone.BOTH.equals(z.appliesTo) ? "pickup & drop-off" : Zone.PICKUP.equals(z.appliesTo) ? "pickup" : "drop-off";
            t.setText((Zone.DANGER.equals(z.level) ? "⛔ " : "⚠️ ") + z.label + "\n   " + z.terms + " · " + side + " · " + z.hoursText());
            t.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
            row.addView(t);
            button(row, "Edit", v -> editZone(idx));
            button(row, "✕", v -> {
                List<Zone> all = store.zones();
                all.remove(idx);
                store.saveZones(all);
                renderZones();
            });
            zoneList.addView(row);
        }
    }

    private void editZone(int index) {
        List<Zone> all = store.zones();
        Zone z = index >= 0 ? all.get(index) : new Zone();

        LinearLayout f = new LinearLayout(this);
        f.setOrientation(LinearLayout.VERTICAL);
        f.setPadding(dp(20), dp(8), dp(20), 0);
        TextView l1 = new TextView(this); l1.setText("Name (for you)"); f.addView(l1);
        EditText label = new EditText(this); label.setText(z.label); f.addView(label);
        TextView l2 = new TextView(this); l2.setText("Place names as Uber writes them, comma-separated\ne.g. PAVAS, LEON XIII"); f.addView(l2);
        EditText terms = new EditText(this); terms.setText(z.terms); f.addView(terms);
        TextView l3 = new TextView(this); l3.setText("Level"); f.addView(l3);
        Spinner level = new Spinner(this);
        level.setAdapter(new ArrayAdapter<>(this, android.R.layout.simple_spinner_dropdown_item, new String[]{"Danger (red)", "Caution (yellow)"}));
        level.setSelection(Zone.CAUTION.equals(z.level) ? 1 : 0);
        f.addView(level);
        TextView l4 = new TextView(this); l4.setText("Warn when it is the"); f.addView(l4);
        Spinner side = new Spinner(this);
        side.setAdapter(new ArrayAdapter<>(this, android.R.layout.simple_spinner_dropdown_item, new String[]{"Pickup or drop-off", "Pickup only", "Drop-off only"}));
        side.setSelection(Zone.PICKUP.equals(z.appliesTo) ? 1 : Zone.DROPOFF.equals(z.appliesTo) ? 2 : 0);
        f.addView(side);
        EditText from = field(f, "Active from hour (0-23, empty = all day)", false);
        EditText to = field(f, "Until hour (0-23), e.g. 20 → 5 for nights", false);
        if (z.startHour >= 0) from.setText(String.valueOf(z.startHour));
        if (z.endHour >= 0) to.setText(String.valueOf(z.endHour));
        TextView l5 = new TextView(this); l5.setText("Note (optional)"); f.addView(l5);
        EditText note = new EditText(this); note.setText(z.note); f.addView(note);

        ScrollView sv = new ScrollView(this);
        sv.addView(f);
        new AlertDialog.Builder(this).setTitle(index >= 0 ? "Edit zone" : "New zone").setView(sv)
                .setPositiveButton("Save", (d, w) -> {
                    z.terms = terms.getText().toString().trim();
                    if (z.terms.isEmpty()) { Toast.makeText(this, "Add at least one place name", Toast.LENGTH_LONG).show(); return; }
                    z.label = label.getText().toString().trim();
                    if (z.label.isEmpty()) z.label = z.terms;
                    z.level = level.getSelectedItemPosition() == 1 ? Zone.CAUTION : Zone.DANGER;
                    z.appliesTo = side.getSelectedItemPosition() == 1 ? Zone.PICKUP : side.getSelectedItemPosition() == 2 ? Zone.DROPOFF : Zone.BOTH;
                    int a = (int) val(from, -1), b = (int) val(to, -1);
                    boolean valid = a >= 0 && a <= 23 && b >= 0 && b <= 23;
                    z.startHour = valid ? a : -1;
                    z.endHour = valid ? b : -1;
                    z.note = note.getText().toString().trim();
                    if (index < 0) all.add(z);
                    store.saveZones(all);
                    renderZones();
                })
                .setNegativeButton("Cancel", null).show();
    }
}
