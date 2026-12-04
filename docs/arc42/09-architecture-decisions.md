# 9. Architecture Decisions

## ADR-1: Render web content through a VirtualDisplay on the navigation surface

**Status:** accepted (to be confirmed by the spike in [chapter 11](11-risks-and-technical-debt.md))

**Context.** Car App Library templates can't contain a `WebView`, and there's no browser category. The only way for a
third-party app to draw freely on Android Auto is the `Surface` given to navigation apps.

**Options.**
1. Navigation category + `Surface` + `VirtualDisplay` + `Presentation` with a `WebView`.
2. Render the WebView off-screen to bitmaps and draw them on the surface with a `Canvas`.
3. Use the unofficial, pre-Car-App-Library projection API (`CarActivity`) that some sideloaded apps use.
4. Mirror the phone screen to the car (needs root or system tweaks).

**Decision.** Option 1. It uses only public APIs, gives hardware-accelerated rendering with real view input handling, and
works without root.

**Consequences.** The app is declared as a navigation app, which would block Play Store approval (irrelevant: we
don't publish there). Input arrives only through `SurfaceCallback`. Option 2 is the fallback if virtual displays turn out to be
unreliable on some phones. Options 3 and 4 are rejected: 3 is undocumented and breaks with Android Auto updates, 4 breaks the
no-root constraint.

## ADR-2: Draw the browser UI on the surface, following the design

**Context.** Template action strips are limited to 4 actions and fixed styling. The user wants any number of pinned
sites and the look of the [design](../design/design/README.md).

**Decision.** The design's *Home*, *Browsing* (nav rail, address pill, tab strip) and *Tab overview* screens are drawn by
CapiCharge inside the `Presentation`. Template action strips hold only actions that need host UI (keyboard via
`SearchTemplate`, pan mode).

**Consequences.** Full control over layout and number of pinned sites. Car-UI rules are followed by hand: touch targets of
at least 64 dp, the design's high-contrast dark and light themes chosen from `CarContext.isDarkMode`.

## ADR-3: Room for tabs and shortcuts

**Context.** Tabs and shortcuts must survive disconnects, app kills and reboots (F4). They're small, ordered lists that both
the car and phone screens observe.

**Options.** Room; DataStore with JSON; `SharedPreferences`.

**Decision.** Room for tabs and shortcuts (ordering, partial updates, reactive `Flow` queries, migrations), in two
database files: `browser.db` for shortcuts and `tabs.db` for tabs, so backup can include one and leave out the other.
DataStore Preferences for the few settings. Logins are kept by WebView's own cookie and storage persistence; we don't
copy cookies.

**Consequences.** Schema migrations are needed with each schema change. Room schemas are exported and committed.
`browser.db` version 2 dropped its unused `tabs` table when the tabs moved to `tabs.db` (P5).

## ADR-4: Install through Android's installer as if from the Play Store

**Context.** No Play Store listing (F5). Android Auto only shows apps installed by the Play Store, unless the user turns
on *Unknown sources* in Android Auto's developer settings. Updates must install over the existing app without losing
data.

**Options.**
1. Download the APK on the phone and turn on *Unknown sources* in Android Auto.
2. Install from a PC with `adb install -i com.android.vending`, which records the Play Store as installer.

**Decision.** Install and update only through adb (`scripts/install-as-play.sh` for development builds), recording the
Play Store as installer. GitHub Actions still builds and signs a release APK on each `v*` tag and keeps it on a GitHub
Release. The app checks the Releases API and tells the user when a newer version is available to install.

**Finding (P0 spike, 2026-12-02).** Option 2 alone doesn't work with Android Auto 18.1. Android also records the
*initiating* installer (`initiatingPackageName=com.android.shell`), which adb can't change, and Android Auto's validator
logs `Package DENIED; failed all other checks`. With *Unknown sources* on, the app is accepted. The setting is applied
on the next connection to a head unit, not immediately.

**Finding (MG4, 2026-12-04).** The MG4 hid CapiCharge even with *Unknown sources* on, until it was reinstalled with
KingInstaller. That gives the record `initiatingPackageName=com.google.android.packageinstaller`,
`installerPackageName=com.android.vending`: KingInstaller hands the APK to Android's own package installer
(`ACTION_INSTALL_PACKAGE`) and names the Play Store with `EXTRA_INSTALLER_PACKAGE_NAME`.

**Decision (updated, P6.9).** Install and update through **CapiCharge Installer** (module `installer`), which does the
same: it downloads a release from GitHub (or takes an APK file, or one that `scripts/install-as-play.sh` pushes), checks
it and hands it to the system package installer with the Play Store named as installer. It shows whether each installed
CapiCharge is visible in Android Auto and can reinstall it ("Make visible"). The installer itself is an ordinary
sideloaded app, published as `capicharge-installer-<version>.apk` in every release, so no PC is needed.

**Consequences.** *Unknown sources* stays on once per phone. CapiCharge Installer needs the user's one-time
"Install unknown apps" permission, and each install is confirmed in Android's dialog. Plain adb installs remain for the
DHU only (`install-as-play.sh --adb`). The signing key must be kept safe and never change. Losing it means
uninstalling (losing tabs and logins) to update. Back up the keystore outside GitHub.

## ADR-5: Use Android System WebView

**Context.** We need a browser engine.

**Options.** Android System WebView; GeckoView (Firefox engine); a custom Chromium build.

**Decision.** Android System WebView. It's on every phone, updated by the system, small APK, and integrates with views on a
`Presentation`.

**Consequences.** Some sites behave differently than in Chrome. No extensions. If a WebView limitation becomes a blocker,
GeckoView is the fallback (adds ~50 MB to the APK).

## ADR-6: Two text input paths: car keyboard and phone

**Context.** Typing URLs and filling in web forms is needed. The car keyboard is only reachable through `SearchTemplate`
and may be locked while driving. The phone is always available but needs the user to pick it up.

**Decision.** Support both, behind one `TextInputBroker` that knows the current target (address bar or focused web field).

**Consequences.** A small injected script tracks focused fields. The phone screen must show what the text will go into.
While the car waits for text, the phone shows a notification with an inline reply field, so typing on the phone
doesn't need the app open.

## ADR-7: Optional driving lock, off by default

**Context.** Many car apps block content while the car is moving. An earlier draft of this documentation had such a lock with
an opt-in passenger mode; v1.0 shipped without any lock. Users asked for a way to block the browser while driving, for
themselves or for a shared car.

**Options.**
1. No driving lock (v1.0).
2. A lock that is always on, with a passenger mode to unlock it.
3. An optional lock, off by default, that the user turns on in the phone settings.

**Decision (X.11, 2026-12-04, replaces "no driving lock").** Option 3. With *Lock while driving* on, the car screen shows
the design's *Driving lock* screen while the car moves: everything is covered, nothing scrolls, Reload does nothing; the
tabs stay as they were. Speed comes from the car through the Car App Library (`CarInfo` speed, permission `CAR_SPEED`);
when the car doesn't send it, from the phone's GPS (location permission, asked when the lock is turned on). The lock
starts at 10 km/h and lifts after the car stood still (3 km/h or less) for a time the user chooses, 10 s to 2 min
(15 s by default), so red lights don't unlock it. The phone's GPS speed is filtered first (speeds within its own error
count as 0, then the median of 5 s), because a parked phone's GPS wanders. Sound keeps playing
unless *Pause sound while locked* is on. No passenger mode: CapiCharge can't tell a driver from a passenger, so turning
the lock on is the user's choice.

**Consequences.** Adds `CAR_SPEED` and location permissions, though nothing is measured while the lock is off. Whether a car
sends its speed depends on the head unit; the phone settings show which source was used. Without the car's speed or
location permission, the lock can't work. Responsibility stays with the user when the lock is off. Android Auto may
still restrict some host UI (such as the keyboard) while driving; CapiCharge can't change that. The design's read-aloud
player on the lock screen comes with read aloud (X.5).

## ADR-8: Jetpack Compose and the capicharge design for the car-screen UI

**Context.** The design ships its colour tokens as a Compose `Theme.kt`. The car-screen UI has several custom screens.

**Decision.** Build the UI inside the `Presentation` with Jetpack Compose, using `Theme.kt` and `tokens.json` from
`docs/design/design/` as the source of truth (package `be.capicharge.ui.theme` in the library module `ui`, which the installer app uses too). The `WebView` is embedded with
`AndroidView`.

**Consequences.** Adds the Compose compiler plugin and libraries. Design changes are made in the tokens first, then in
the code. Input events from `SurfaceCallback` are dispatched to the `ComposeView`, which routes them to Compose and the
embedded `WebView` alike.

## ADR-9: Block ads with filter lists inside the WebView client

**Context.** Users want what an ad-blocking extension gives them: cleaner, faster pages on the car screen. Android
System WebView ([ADR-5](#adr-5-use-android-system-webview)) has no extension support.

**Decision.** Block in the app: parse EasyList and EasyPrivacy, block requests in `shouldInterceptRequest`, and hide ad
boxes with CSS injected by a document-start script. Bundle the lists and download newer ones weekly (§8.8).

**Alternatives.** GeckoView with uBlock Origin (a second engine, ~50 MB, and Widevine/VRT MAX would need re-testing);
a private DNS or VPN filter (blocks whole hosts only, and a VPN app is out of scope); an existing Android ad-block
library (none maintained without native code or big dependencies).

**Consequences.** Only part of the filter syntax is supported, so some ads stay. A list can break a site: the user then
allows ads on that site from the phone. The app makes one new kind of outgoing request (the weekly download, nothing
about the user). The APK grows by about 1 MB (compressed lists).
