# Android UI walk — emulator run

- Steps: **56** · pass 39 · fail 15 · notes 2 · skipped 0
- Screenshots: **23** in this folder
- Device: Device: sdk_gphone64_x86_64 · Android 14 (API 34) · emulator, not physical hardware

> Produced by `native/android/ui-walk.py` on a GitHub Actions emulator. This is emulator
> evidence, not a physical handset. Every line came from a `uiautomator` dump or `logcat`.

| Result | Step | Detail |
| --- | --- | --- |
| ✅ | Emulator finished booting | 1 |
| ✅ | Install APK | 1067730 bytes, runtime permissions granted |
| ✅ | Launch MainActivity | Complete |
| ✅ | Dashboard renders | app bar title and content present |
| ✅ | Dashboard offers one activation card | Enable 4 permissions |
| ✅ | Permission request shows the system prompt | Allow PhoneCare Diagnostics to access this device’s location? |
| ✅ | Permissions granted from the prompts | 3 system prompt(s) accepted |
| ✅ | Granting access turns the card into a live state | 3 prompt(s) accepted; card now says 'All features active' |
| ℹ️ | Dashboard shows a measured signal after the read | no dBm value on this emulator image |
| ✅ | Tab Home → Dashboard |  |
| ✅ | Tab Diagnose → Diagnostics |  |
| ✅ | Tab Network → Network |  |
| ✅ | Tab Results → Results |  |
| ✅ | Tab More → More |  |
| ✅ | Device identity opens |  |
| ✅ | Device identity back returns to Diagnostics |  |
| ✅ | Battery & health opens |  |
| ✅ | Battery & health back returns to Diagnostics |  |
| ✅ | Storage opens |  |
| ✅ | Storage back returns to Diagnostics |  |
| ✅ | Temperature opens |  |
| ✅ | Temperature back returns to Diagnostics |  |
| ✅ | Display opens |  |
| ✅ | Display back returns to Diagnostics |  |
| ✅ | Touch opens |  |
| ✅ | Touch back returns to Diagnostics |  |
| ✅ | Performance opens |  |
| ✅ | Performance back returns to Diagnostics |  |
| ❌ | Compatibility opens | header 'Compatibility' not found |
| ❌ | Compatibility back returns to Diagnostics | hub title missing after back |
| ❌ | Cellular diagnostics opens | row never scrolled into view above the bottom nav |
| ❌ | Wi-Fi diagnostics opens | row never scrolled into view above the bottom nav |
| ❌ | Internet quality opens | row never scrolled into view above the bottom nav |
| ❌ | Indoor survey opens | row never scrolled into view above the bottom nav |
| ❌ | Troubleshoot opens | row never scrolled into view above the bottom nav |
| ❌ | Guides opens | row never scrolled into view above the bottom nav |
| ❌ | Assistant opens | row never scrolled into view above the bottom nav |
| ❌ | Methodology opens | row never scrolled into view above the bottom nav |
| ❌ | Settings opens | header 'Settings' not found |
| ❌ | Settings back returns to More | hub title missing after back |
| ❌ | Privacy & permissions opens | row never scrolled into view above the bottom nav |
| ❌ | Cellular diagnostics opens for the permission test | row not reachable |
| ❌ | Wi-Fi diagnostics opens for the auto-read test | row not reachable |
| ✅ | Back in the app | resumed the app after the system setting |
| ✅ | Guide detail opens | battery-health-decline |
| ✅ | Guide back returns to the list |  |
| ✅ | Guide search filters results | field accepted 'wifi'; Wi-Fi guide listed: 'Diagnosing slow Wi-Fi and laggy connecti' |
| ✅ | Permission dialog shown | Every reading this phone allows is unlocked. Use “Read now” in the header any ti |
| ✅ | Permission granted from the dialog | tapped the system prompt |
| ✅ | Full check reports progress or results | on-screen measurement text present |
| ✅ | Export opens the system share sheet | No recommended people to share with |
| ✅ | Settings save round-trips | confirmation shown |
| ℹ️ | System dark mode captured | the app must stay light; compare 01-dashboard |
| ✅ | Wide layout still renders the dashboard | 1600x1000 @ 160 dpi (800x500 dp) |
| ✅ | No uncaught exceptions in logcat | clean run |
| ✅ | App process still alive at the end |  |

## Screenshots

- `01-dashboard.png`
- `01b-activation.png`
- `25-permission-dialog.png`
- `01c-activated.png`
- `tab-home.png`
- `tab-diagnose.png`
- `tab-network.png`
- `tab-results.png`
- `tab-more.png`
- `03-device-identity.png`
- `04-battery-health.png`
- `05-storage.png`
- `06-temperature.png`
- `07-display.png`
- `08-touch.png`
- `09-performance.png`
- `24-guide-detail.png`
- `23-guides-search.png`
- `25-permission-dialog.png`
- `26-full-check.png`
- `27-export-sheet.png`
- `28-system-dark-mode.png`
- `29-wide-layout.png`
