# Copiloto CR — roadmap

## Done
- Offer reader (Uber Driver, Costa Rica card), net earnings after energy/maintenance/fixed costs
- Compact card: what you keep, goal bar (white mark = hourly goal), one key note, rider line
- Tiers: excellent (rainbow, for YOUR goals: ≥1.5× hourly goal, or above it while keeping ≥10% of the daily goal; surge alone no longer counts), good, marginal, bad; danger = red
- TOP badge (gold): good deal by market standards whatever the settings — ₡350/km research bar, then the best 10% of your own offers by time of day after 100 offers
- Goal advice in Reglas from your own offers (% that reach the goal, median ₡/h, a reachable goal)
- Cash = hard red (switchable)
- Daily goal; when reached, heading-home switches on and cards show "X km closer/further from home"
- Uber "Zonas de alerta": warning-icon label + brown/orange address colour check (Android 11+)
- Learning mode: saves how Uber builds each card, exportable, to tune alert detection
- Precise zones: exact neighbourhood/district/canton, canton-anchored; quick add from recent offers
- Spanish (default), English, Portuguese; voice off by default (warnings-only / every offer)
- Don't guess: pickup + trip must add up to Uber's total (km and min); lost decimal points repaired, otherwise re-read
- Card docks just above Uber's offer card (falls back to the top); reader masks its own views
- Status bubble at the screen edge while Uber is open (green reading / grey offline / amber can't read), switchable
- Diagnóstico shows the last raw text that looked like an offer
- Stay on: battery exemption, autostart shortcuts, ADB self-repair + 15-min watchdog

- UI v2 (navy/silver/lavender): modular home (status, today, your week, heading home, where it pays best), settings as questions, "?" help sheet on every module and setting, card guide, editable home
- Real ₡/h per day: (Uber earnings − trip costs) ÷ hours online (from Uber's own status), good/OK/slow days, best trip of the day and week

## To do
- **Real trip time tracking** — needs screenshots of 3 Uber screens: heading to pickup, trip in progress,
  trip completed (with final amount). Gives real pickup/trip time vs Uber's estimate, waiting between trips,
  and real ₡/h for the day. Until then, "accepted" is detected from words on Uber's screens and can be
  corrected by tapping a trip in History.
- **Confirm Uber alert-zone label/colour** on a real Costa Rica alert (export the learning log).
- Vibration patterns per verdict (e.g. three quick pulses for excellent).
- Android Auto: verdict as a messaging-style notification on the car screen.
- (Done) In-app updates: checks GitHub releases every 6 h, downloads and opens Android's installer (same key, data kept)
- Weekly report: best hours, best areas, totals.
- Charging/fuel log to replace estimated costs with real ones.
- Adjustable card size.
- (Done) "Dónde pagan mejor": OpenStreetMap of pickup areas coloured by ₡/km (TOP / above / below typical), by time of day, ranked list.
