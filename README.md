<p align="center">
  <img src="docs/icon.svg" width="96" alt="Copiloto CR icon">
</p>

<h1 align="center">Copiloto CR</h1>

<p align="center">
  <b>A read-only co-pilot for Uber drivers in Costa Rica.</b><br>
  It reads every offer, works out what you <i>really</i> keep, and puts your safety first.
</p>

<p align="center">
  <img alt="Platform" src="https://img.shields.io/badge/Android-8.0%2B-3DDC84?logo=android&logoColor=white">
  <img alt="Language" src="https://img.shields.io/badge/Java-17-ED8B00?logo=openjdk&logoColor=white">
  <img alt="On-device" src="https://img.shields.io/badge/OCR-on--device-4D8DFF">
  <img alt="Languages" src="https://img.shields.io/badge/UI-ES%20%C2%B7%20EN%20%C2%B7%20PT-22D3EE">
  <img alt="Build" src="https://img.shields.io/github/actions/workflow/status/manguitoverde-a11y/CopilotoCR/build.yml?label=build">
</p>

---

## Contents

- [Why](#why)
- [What it does](#what-it-does)
- [Reading the card](#reading-the-card)
- [Safety rules](#safety-rules)
- [Camino a casa](#camino-a-casa-the-drive-home)
- [The app](#the-app)
- [Install](#install)
- [First run](#first-run)
- [Privacy](#privacy)
- [How it works](#how-it-works)
- [Project layout](#project-layout)
- [Build and test](#build-and-test)
- [Roadmap](#roadmap)
- [En español](#en-español)
- [Disclaimer](#disclaimer)

---

## Why

Uber's offer card shows a fare and a distance. It doesn't show what's left after electricity or fuel, wear and
Uber's cut. It doesn't show whether the destination is somewhere you'd rather not end up at 7 pm. And you only
get a few seconds to decide.

Copiloto CR answers that in one glance: **₡ per hour you actually keep**, a colour, and a reason when the answer
is no.

## What it does

| | |
|---|---|
| 💰 **Real earnings** | Net ₡/h after energy, maintenance, fixed costs and commission. Works for electric, gasoline, diesel, hybrid and motorcycle. |
| 🛡️ **Safety first** | Risk zones, Uber's own alert zones, cash, new or unverified riders and late arrivals **always** beat a good fare. |
| 📍 **Precise places** | Zones are matched against Uber's `NEIGHBOURHOOD - DISTRICT - CANTON` text and anchored to the canton, so *San Rafael de Escazú* isn't confused with *San Rafael de Alajuela*. |
| 🏠 **Camino a casa** | On weekdays it judges each offer against your drive home: minutes added, km closer or further, and the time you'd arrive. |
| ⭐ **Market TOP** | Flags deals that are good *by market standards*, learned from your own offers (90th percentile ₡/km for each time of day). |
| 📊 **Honest numbers** | Real ₡/h per day from Uber's earnings history, minus costs, divided by hours online. Cancelled trips don't count as trips, but any cancellation fee does count as income. |
| 🔄 **In-app updates** | Checks this repo's releases and installs new builds without a computer. |
| 🌙 **Quiet by default** | No voice unless you turn it on. Options are warnings only, or every offer. |
| 🌐 **Three languages** | Spanish (default), English and Portuguese. |

> **Read-only.** Copiloto never taps, accepts or declines anything. Its card can't be touched, so it can never
> cover Uber's buttons.

## Reading the card

The card appears just above Uber's offer. It uses one colour family per verdict, and **red is only used for things you shouldn't take.**

| Card | Meaning |
|---|---|
| 🌈 **EXCELENTE** | Rainbow border: well above your hourly goal, or a big chunk of your daily goal. |
| 🟢 **BUENO** | At or above your hourly goal. |
| 🟡 **PIÉNSALO** | Close to your goal (from 65% by default). Your call. |
| 🟤 **NO CONVIENE** | Pays too little. Not dangerous, just not worth it. |
| 🔴 **⚠ PELIGRO** | Risk zone, Uber alert zone, or a new rider without the *Verificado* badge. |
| 🔴 **💵 EFECTIVO** | The rider pays cash. |
| 🔴 **🌙 DE NOCHE** | You'd get home after your deadline, or it's dark and the trip takes you away from home. |
| 🟣 **★ TOP** | A badge, not a colour: the offer beats the market. Only shown when there are no warnings. |

Each card is meant to be read in a few seconds while driving:

- the **money you actually keep from this trip** in large type (₡/h is only used behind the scenes to pick the colour);
- total minutes and km;
- **pickup and destination in bold** (⚠ in yellow or red when one of them is flagged);
- the rider's rating, trip count and ✓ *Verificado* badge.

## Safety rules

These rules have no exceptions:

1. **A warning always wins.** Any risk or any cash trip removes TOP and rainbow, however much the offer pays.
2. **Cash is always red.**
3. **Uber's alert zones are always red.** You can't switch them off.
4. **A new rider without *Verificado*** is red, day or night. A verified new rider is yellow by day and red at night.
5. **Night hours are yours to set** (default 20:00 → 05:00).
6. **"Paga demasiado bien":** an offer paying far above normal gets a *check the destination* note, because
   other drivers may be declining it for a reason.
7. **21 suggested GAM risk zones** come preloaded from public OIJ data. They're marked *suggested*, and you can
   edit or delete them.

## Camino a casa (the drive home)

For drivers who pick up trips on their way home from work.

- **Turns on by itself** on weekdays, from a time you choose until your arrive-by time.
- **Uses GPS only while it's on.** Your location never leaves the phone.
- **Judges extra minutes, not raw ₡/h.** You're driving home anyway, so a ₡2.100 trip that adds 8 minutes is
  worth more than it looks.

  ```
  extra = pickup + trip + drive home from the drop-off − drive home from here
  ```

- **Arrive-by deadline.** If a trip would get you home late, the card is red with a moon.
- **After dark** (real sunset time for your location), only trips that bring you closer stay green.
- **Learns as you drive:**
  - your average speed, from Uber's trip history;
  - the real GPS point of each drop-off;
  - Android's geocoder for places it hasn't seen yet.

Every offer gets a 🏠 line, for example: `Te acerca 9 km · +8 min · llegas 5:20 pm`.

## The app

The app has four tabs, in a navy colour scheme with blue and cyan accents (called **Morfo**, after the blue morpho butterfly).

| Tab | What's there |
|---|---|
| **Hoy** | A status line, the **update banner**, today's progress, real ₡/h, best trip, your week, heading-home mode and where it pays best right now. |
| **Datos** | **Viajes** (real trips, including cancelled ones), **Semana** (good, OK and bad days) and **Mapa** (best-paying areas). |
| **Seguridad** | Rules grouped as **Dinero · Pasajeros · Lugares · Noche**. Each one is written as a plain sentence, and the page saves itself when you leave. |
| **Ajustes** | One card per topic: car, goals, area and drive home, display and voice, system, how to read the card, language. |

Every setting has a **?** button that explains it in one sentence, with an example.

## Install

1. On your phone, open the **[latest release](https://github.com/manguitoverde-a11y/CopilotoCR/releases/latest)**.
2. Download `CopilotoCR.apk` and install it. Allow installing from your browser if Android asks.
3. From then on, use **Actualizar** on the *Hoy* tab. Copiloto checks for new builds every 6 hours.

Requires **Android 8.0+**. Reading Uber's card through screenshots needs **Android 11+**.

## First run

1. **Ajustes → Mi carro:** vehicle type, consumption (km/kWh or km/L) and energy price.
2. **Ajustes → Sistema:** turn on the *Copiloto CR* accessibility reader.
   If the switch is greyed out, go to *Settings → Apps → Copiloto CR → ⋮ → Allow restricted settings* and try again.
3. **Turn off battery optimisation** for Copiloto, so Android doesn't kill the reader.
4. **Ajustes → Mi zona y camino a casa:** your home area. Optionally turn on *Camino a casa* and tap
   **"Estoy en casa"** while you're at home.
5. Check the **Seguridad** tab and adjust the rules to your comfort level.

When the status line on *Hoy* is green and says *Todo listo*, you're set.

## Privacy

- **Everything runs on the phone.** Text recognition uses Google ML Kit's on-device model. No screenshot,
  offer or location is ever uploaded.
- **Only Uber is read.** Screen reading only happens when Uber Driver is in front, or, in shift mode, when Uber is
  online. Text from other apps is discarded unless it looks like an Uber offer.
- **GPS is used only while *Camino a casa* is active.**
- **Network access** is used only to check this repository's releases and for Android's geocoder.
- **No accounts, no analytics, no ads.**

## How it works

```
Uber Driver ──► AccessibilityService ──► screenshot (API 30+) ──► ML Kit OCR (on-device)
                     │                                                 │
                     └── window events / notifications (wake-up)       ▼
                                                              OfferParser (clean-up + consistency checks)
                                                                       │
                     Profile · Zones · Market · Commute ──────► Evaluation (verdict, risk, TOP)
                                                                       │
                                                              Overlay card docked above Uber's card
```

- **Reading:**
  - Uber hides its offer card from accessibility, so the app reads it from a screenshot every 1.5 s.
  - A 24×16 brightness fingerprint skips frames where nothing changed.
  - Copiloto masks its own overlay before reading, so it never reads its own card.
- **Fixing OCR slips:**
  - `L768,54 CRC` → `1.768,54`; `l`, `I`, `O` and `S` confusions are corrected.
  - Text fragments that belong together are merged, and addresses that wrap onto two lines are joined.
- **Sanity checks** — an offer is thrown away rather than shown wrong when:
  - pickup + trip doesn't add up to the total;
  - the fare is under ₡140 per trip km;
  - the total km is implausible.
- **Sleep and wake:**
  - Copiloto sleeps when Uber is offline, or has done nothing for 10 minutes.
  - Any Uber event or notification wakes it up.
  - Shift mode keeps reading while Waze or WhatsApp is in front.
- **Your real day:**
  - Online sessions come from Uber's *Conectado / Desconectado* status.
  - Real trips come from the *Historial de ganancias* screen.
  - Accepted offers that don't match a real trip are un-marked.
- **Trip-end reminder:** a vibration and a small pill if a trip runs 5 minutes past its expected length, in case
  you forgot to end it in Uber.

## Project layout

```
app/src/main/java/com/copilotocr/
├── OfferService.java     Accessibility service: reading, OCR, overlay card, GPS, sleep/wake
├── OfferParser.java      Turns OCR lines into an Offer (fare, km, min, places, rider, cash…)
├── Evaluation.java       Verdict, risk, TOP, notes, commute re-judging
├── Commute.java          Camino a casa: extra minutes, arrive-by, sunset, learned speed
├── Profile.java          All settings
├── Store.java            SQLite + preferences: offers, trips, days, zones, caches
├── Market.java           Learned "TOP" bar per time of day
├── Areas.java            Where it pays best
├── Days.java / Trips.java  Real ₡/h per day, Uber earnings history parser
├── Zone.java / Presets.java / Places.java   Risk zones, OIJ presets, GAM place names
├── TripWatch.java        End-of-trip reminder
├── Updater.java          In-app updates from GitHub Releases
├── I18n.java             Spanish · English · Portuguese
└── MainActivity.java     The four tabs and every settings page
```

## Build and test

**CI:** every push to `main` runs the unit tests, then builds a signed APK with GitHub Actions (JDK 17,
Gradle 8.14.3) and publishes it as release `build-N`, where `N` is the version code. The in-app updater reads
those releases.

**Unit tests:** the decision logic is plain Java, so it can be tested without Android:

```bash
gradle testDebugUnitTest     # Gradle 8.14.3, JDK 17
```

The suite covers parsing real Costa Rica offer screenshots, OCR clean-up, wrapped addresses, warnings beating
TOP and rainbow, cash rules, the *Verificado* badge, night riders, risk-zone presets, place normalisation,
sessions, trip history, the amber band, distance and time limits, and *Camino a casa*, including sunset times
in Alajuela.

## Roadmap

See [ROADMAP.md](ROADMAP.md). Next up:

- [ ] *Camino a casa* panel on **Hoy** ("llegas 4:55 pm · 95 min de margen") and a weekly summary
- [ ] Driving cost to the pickup on cancelled trips
- [ ] *Contacto de confianza*: a WhatsApp message with your route, prepared for someone you trust (sent only by you)
- [ ] Battery report from real shifts

## En español

**Copiloto CR** es un copiloto de solo lectura para conductores de Uber en Costa Rica:

- Lee cada oferta y te dice **cuánto ganas de verdad por hora**.
- Te avisa en **rojo** de lo que no deberías tomar: zonas de riesgo, zonas de alerta de Uber, efectivo, pasajeros nuevos sin *Verificado* o llegar a casa de noche.
- Con **Camino a casa**, mide cada oferta contra tu vuelta a casa.
- Nunca toca nada en Uber, y todo se queda en tu teléfono.

Instálalo desde la [última versión](https://github.com/manguitoverde-a11y/CopilotoCR/releases/latest). Después, actualiza con el botón **Actualizar** en la pestaña *Hoy*.

## Disclaimer

Copiloto CR is a personal, independent project. It is **not affiliated with, endorsed by or connected to Uber
Technologies Inc.** It only reads what's already on your screen, never interacts with the Uber app, and makes
no decisions for you.

The risk zones are suggestions built from public data, not guarantees. **Always trust your own judgement.**
