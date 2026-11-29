# Phase 8 — Feature activation and permission UX

Status: **emulator-validated; physical-device pass still not run.**

Phase 7 proved the screens open. This phase attacked a narrower and less comfortable question: the
app was showing rows like *not read*, *unavailable* and *SSID hidden without location* for things the
phone can actually measure — so what exactly was standing between the user and real numbers, and
what could be removed without inventing a value?

Everything below was produced by running the app on an Android emulator in GitHub Actions. No
physical handset was available; nothing here is a claim about real hardware.

| | |
| --- | --- |
| Device under test | `sdk_gphone64_x86_64`, Android 14 (API 34), 720x1280 @ 320 dpi = **360x640 dp** |
| Evidence kind | **emulator** — not a physical handset |
| Run | [46243144944](https://github.com/sachi26698-LIMA/Phone-care/actions/runs/46243144944) — **success** |
| Walk log | `docs/testing/evidence/emulator/walk.log` |
| Screenshots | `docs/testing/evidence/emulator/*.png` (40 this run) |
| Failure dumps | written only when a run fails; this run had none, so none are present |
| APK under test | `app-debug.apk`, **1,067,730 bytes**, sha256 `192642fcf8747a9e845cdac1ff36cc5f928ea162dae4940609b8cca6edfde838` |
| Engine checks | 30/30 (`verify-engine.sh`) |
| Contract tests | 67/67 (`npm run test:contract`) |
| Parity audit | 20 website routes / 24 screens / 6 API routes |

## 1. What was actually inactive, and why

The audit was mechanical: grep every screen and collector for the strings that mean "we could not
read this", then trace each one back to a cause.

| Surface | What the user saw | Real cause | Fixed by |
| --- | --- | --- | --- |
| Dashboard → Signal | `not read` | nothing had been collected yet; there was no control to collect it | header **Read now** + automatic read at launch when access already exists |
| Dashboard → Signal (after a read) | still `not read` | the phone genuinely reported nothing, but the label implied the app never looked | new `not reported` state, distinct from `not read` |
| Cellular card | `Grant access` on that screen only, two permissions | access was requested one screen at a time, with no single place to finish the job | one **activation card** on the dashboard asking for everything at once |
| Cellular / Wi-Fi after a grant | still empty | permissions granted but the **device location switch** off — no amount of re-granting helps | location-services detection, a named banner and a route to `ACTION_LOCATION_SOURCE_SETTINGS` |
| Wi-Fi → network name | literal placeholder `SSID hidden without location` | a placeholder stood where an explanation belonged | names the actual blocker and offers the fix |
| Wi-Fi → everything | `Read Wi-Fi now` had to be pressed | the collector needs no dialog, so asking for a tap was pure friction | reads itself when the screen opens (once per visit) |
| Storage → app data | nothing at all | per-app size needs **usage access**, a special permission no dialog can grant | card shows the measured size, or the exact setting that grants it |
| Storage → cache | `Cache currently holds —` | `bytes(0)` rendered a missing-value dash for a real zero | `0 B` |
| Any screen | no way to re-read without leaving it | — | header **Read now** plus an indeterminate progress line while a read runs |
| Privacy & permissions | static list of four permission names | it described the manifest, not the device | live status of feature access, device location, usage access, and the grant buttons |

## 2. What was built

### 2.1 One place to grant everything

`PermissionManager` now models the things a user cares about rather than raw permission strings:

```kotlin
enum class Feature(val label: String, val unlocks: String) {
    CELLULAR("Cellular readings", "signal strength, band, carrier, SIM slots"),
    WIFI_IDENTITY("Wi-Fi name and link details", "network name, negotiated rate, channel width"),
}
fun missingPermissions(): List<String>
fun isEnabled(feature: Feature): Boolean
```

The dashboard card asks for the whole set in **one** `requestPermissions` batch, then the app
immediately reads, so the result is visible in the same interaction. On this emulator that is
`Enable 4 permissions` → 3 system prompts (the location dialog covers coarse and fine) → card
becomes **All features active**.

The card is deliberately above the run controls it gates, and it is replaced — not duplicated — by
a green `granted` state once nothing is missing.

### 2.2 The two blockers that look like one

Android withholds cell identity and the Wi-Fi name for two independent reasons, and users hit the
second one constantly:

1. the app has not been granted location, or
2. location is granted but switched off for the whole device.

Re-granting never fixes (2), so the app now checks it separately and offers
**Open location settings** with a sentence that says why. The Wi-Fi subtitle names the blocker
instead of printing a placeholder, and the same banner appears on the Cellular screen.

### 2.3 Usage access, told honestly

Per-app size lives behind `PACKAGE_USAGE_STATS`, which only Settings can grant. The card now says so,
offers the exact route, and shows the measured size after the grant. Running it proved the first
version of this was wrong in a way no code review would have caught — see §4.

### 2.4 Small UX work with a reason

- **Read now** in the header: re-reads whatever the current screen can read. Every screen benefits;
  none of them needed its own refresh button.
- **Indeterminate progress line** under the app bar while a read runs, and the refresh control
  disables itself, so a second tap cannot start a second read.
- **Live status on Privacy & permissions** instead of a static list, including the one thing the app
  never does (request a location fix).
- **Storage** distinguishes the volume card (`App data` — the volume's own label) from
  `PhoneCare data` (this app's size); two different facts no longer share one label.

## 3. The permission matrix

| Permission | Kind | Asked from | Unlocks | If denied |
| --- | --- | --- | --- | --- |
| `ACCESS_COARSE_LOCATION` | runtime | dashboard card, Cellular, Privacy | required alongside fine on Android 12+ | fine location cannot be granted at all |
| `ACCESS_FINE_LOCATION` | runtime | same | cell identity & signal, Wi-Fi network name | cards explain the blocker; link tests and Wi-Fi signal still work |
| `READ_PHONE_STATE` | runtime | same | carrier, SIM slots, network type | cellular card states the reason |
| `NEARBY_WIFI_DEVICES` (33+) | runtime | same | Wi-Fi details on Android 13+ (no scanning) | link details may be withheld |
| `ACCESS_NETWORK_STATE` | normal | install time | gateway, DNS, transitions | not requested again |
| `ACCESS_WIFI_STATE` | normal | install time | RSSI, link speed, band | not requested again |
| `INTERNET` | normal | install time | link and throughput tests | — |
| `PACKAGE_USAGE_STATS` | **special access** | Storage, Privacy | this app's installed size and cache | card names the setting; no number is guessed |

Deliberately **not** requested, with the reason recorded rather than a silent omission:

| Not requested | Why |
| --- | --- |
| `BATTERY_STATS` | signature/privileged; a third-party app cannot be granted it. Battery level and temperature come from public APIs instead. |
| `SCHEDULE_EXACT_ALARM` / `USE_EXACT_ALARM` | nothing in the app schedules exact alarms. |
| `POST_NOTIFICATIONS` | the app posts no notifications; asking would be noise. |
| `QUERY_ALL_PACKAGES` | the app enumerates nothing; per-app storage is read for its own package only. |
| `FOREGROUND_SERVICE*` | no measurement runs in the background; a read is tied to the screen that started it. |
| Modem internals (TX power, per-antenna values) | no public API; the app shows null with a reason instead of a plausible number. |

## 4. Defects found by running it

Four things were wrong in ways that only execution exposed:

1. **`PACKAGE_USAGE_STATS` was never declared.** The button opened Settings ▸ Usage access, the
   screen appeared — and PhoneCare was not in the list, because eligibility comes from the
   declaration, not the intent. The card could never have been satisfied. Fixed in the manifest
   (`tools:ignore="ProtectedPermissions"`), and the walk now finishes the job: it finds the app in
   the system list and flips the switch.
2. **The walk lost its place after leaving the app.** It counted `BACK` presses to return from
   Settings; one extra press landed on the Dashboard while the script believed it was on a hub, and
   nine later steps measured the wrong screen (the system Settings search field received the guide
   query). Replaced with a window-manager focus check (`ensure_app`) and a `Home` fallback; a
   resumed activity also needs a frame before its header is in the accessibility tree.
3. **An assertion could disappear.** The measured-size check was written so that an unreachable
   storage screen skipped it silently — no pass, no fail. It now fails loudly instead.
4. **Two cards shared the label `App data`.** The volume card already used that name; the per-app
   card is now `PhoneCare data`.

Plus the two value-level fixes already listed: `0 B` instead of a dash for a real zero, and
`not reported` instead of `not read` when the phone returned nothing.

## 5. Result

| | |
| --- | --- |
| Steps | **72** |
| Passed | **69** |
| Failed | **0** |
| Notes (non-blocking) | 3 |
| Screenshots | 40 |
| Crashes in logcat | 0 |
| Job conclusion | **success** |

Key lines from `walk.log` for this run:

```
[PASS] Dashboard offers one activation card — Enable 4 permissions
[PASS] Permission request shows the system prompt — Allow PhoneCare Diagnostics to access this device’s location?
[PASS] Permissions granted from the prompts — 3 system prompt(s) accepted
[PASS] Granting access turns the card into a live state — 3 prompt(s) accepted; card now says 'All features active'
[NOTE] Dashboard shows a measured signal after the read — no dBm value on this emulator image
[PASS] Wi-Fi fills itself in without a tap — first reading '2.4 GHz'
[PASS] Usage access button reaches the system setting — Usage access
[PASS] Usage access is granted for this app — granted via adb appops
[PASS] App size is measured once usage access is granted — 1.1 MB reported by StorageStatsManager
[PASS] Privacy screen reflects the usage-access grant — row reads granted after the system toggle
```

## 6. What is still not activated, and why

These are platform limits, not unfinished work. Each stays null with the reason visible in the app.

| Reading | Why it cannot be shown |
| --- | --- |
| TX power, per-antenna signal, modem firmware counters | no public Android API; OEM telephony extensions are vendor-signed |
| CPU die temperature, fan speed | not exposed to apps on this platform generation |
| Per-app network usage by radio | needs privileged `NETWORK_STATS`/`READ_NETWORK_USAGE_HISTORY` |
| Total disk usage of other apps | privileged `PACKAGE_USAGE_STATS` covers this app only; the app reports free space and its own size |
| Signal strength on the website | browsers expose no radio API; the site says so on `/methodology` |

## 7. Limitations of this evidence

1. Emulator only. A physical handset may report different modem values, and real radios behave
   differently under load.
2. The emulator's cell readings are synthetic (a fixed carrier and `other (10)` RAT). They are
   *measured*, in the sense that the app read them from the platform — they are not real-world RF.
3. The emulator returns no RSRP or Wi-Fi RSSI, so the dashboard records `not reported`; the dBm path
   is exercised only by the engine checks, not by this device.
4. Usage access was granted through `cmd appops` after the system label proved different from the
   documented one; the walk records which route it used, and the UI route was verified to open.
5. The site is unchanged in this phase: every metric it withholds is withheld by the browser
   platform, which `/methodology` already states.
