# Copiloto CR

Personal Android helper for Uber drivers in Costa Rica.

- Reads each Uber Driver offer card (fare, pickup/trip distance and time, rider rating/trips, places).
- Computes **net ₡ per hour** after energy, maintenance, fixed costs and any extra commission.
  - ✅ GOOD: at or above your target (default ₡5.000/h ≈ US$10/h)
  - ⚠️ MARGINAL: 80–100% of target
  - ❌ BAD: below 80%
- Works for electric, gasoline, diesel, hybrid and motorcycle (set km per kWh or km per liter).
- **Risk zones** matched against Uber's `NEIGHBOURHOOD - DISTRICT - CANTON` text, for pickup, drop-off or both, with optional night hours (e.g. 20 → 5).
- Flags riders with few trips or a low rating; new rider + risk zone = red alert.
- **Cash trips**: red "CASH — AVOID" card whatever they pay (can be turned off).
- **Home area** + **heading-home mode** (button, or automatic from an hour you pick): only trips ending in your home area count as good.
- Max pickup km and max trip km limits.
- **Voice is OFF by default.** Optional: "Warnings only" (cash, risk zones, new riders) or "Every offer".
- Today's dashboard, best-paying drop-off places, history and CSV export. All data stays on the phone.
- Read-only: never taps, accepts or declines. The overlay can't be touched, so it can't block Uber's buttons.

## Build the APK (GitHub, free, no computer needed)
1. Create a new **private** repository on github.com and upload everything in this folder (including `.github/`).
2. Open the **Actions** tab → "Build APK" runs on every upload (or press "Run workflow").
3. When it finishes, download **CopilotoCR-apk** at the bottom of the run, unzip it, install `CopilotoCR.apk`.

## First run
1. Open Copiloto CR → set vehicle type, consumption and energy price → **Save**.
2. Tap **Turn on the reader** and enable "Copiloto CR offer reader".
   If it's greyed out: Settings → Apps → Copiloto CR → ⋮ → **Allow restricted settings**, then retry.
3. Turn off battery optimisation for Copiloto CR.
4. **Test with a sample offer** to check the numbers, then add your risk zones.
