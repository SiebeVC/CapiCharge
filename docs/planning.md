# Feature Planning

Every feature from the [arc42 documentation](arc42/) and the [design](design/design/README.md), ordered into phases. Each phase ends in something you can run in the
car (or on the Desktop Head Unit). There are no dates: a phase starts when the one before it is done.

**Sizes:** S = an evening, M = a few evenings, L = a week or more of evenings.
**IDs** are referenced in commits and `Depends on` columns.
**Status:** ✅ done, 🚧 in progress, no mark = not started. Kept up to date with every change (see `CLAUDE.md`).

## Overview

```mermaid
flowchart LR
    P0[P0 Spike] --> P1[P1 Foundation] --> P2[P2 Browsing core]
    P2 --> P3[P3 Nav rail and pinned sites]
    P2 --> P4[P4 Text input]
    P3 --> P5[P5 Tabs and sessions]
    P4 --> P5
    P5 --> P6[P6 Distribution]
    P6 --> P7[P7 Polish and v1.0]
    P7 -.-> X[X Extras]
```

| Phase | Goal | Result |
|-------|------|--------|
| [P0](#p0-spike) | Prove the risky rendering approach works | Throw-away app showing a scrollable web page in the car |
| [P1](#p1-foundation) | Replace the charging skeleton with the real structure | Empty browser app that Android Auto launches as a navigation app |
| [P2](#p2-browsing-core) | Browse one page on the car screen | Load, tap links, scroll, back/forward/reload |
| ✅ [P3](#p3-nav-rail-and-pinned-sites) | The design's nav rail, address pill and Home screen with your pinned sites | Pin, open, rename, reorder, unpin sites |
| ✅ [P4](#p4-text-input) | Type URLs and fill in web forms | Car keyboard and phone "Send to car" |
| [P5](#p5-tabs-and-sessions) | Several tabs, everything restored | Tabs and logins survive disconnects and reboots |
| [P6](#p6-distribution) | Install and update with adb as a Play Store app | Signed releases on GitHub, update check, setup guide |
| [P7](#p7-polish-and-v10) | Ready for daily use | Car-UI polish, performance, tests, v1.0.0 release |
| [X](#x-extras-after-v10) | Optional extras from the design, after v1.0 | Reader view, read aloud, private tabs, voice, history, send to phone, driving lock, phone photos and videos |

---

## P0 Spike

Answers the open questions in [§11.3](arc42/11-risks-and-technical-debt.md#113-recommended-spike-before-building-features).
Code from this phase is thrown away. **If a step fails, stop and revisit
[ADR-1](arc42/09-architecture-decisions.md#adr-1-render-web-content-through-a-virtualdisplay-on-the-navigation-surface)
before starting P1.**

| ID | Feature | Size | Depends on | Done when |
|----|---------|------|------------|-----------|
| ✅ P0.1 | Navigation-category app that receives the car `Surface` | S | – | `onSurfaceAvailable` is called on the DHU |
| ✅ P0.2 | `WebView` in a `Presentation` on a `VirtualDisplay` backed by that surface | M | P0.1 | A website is visible on the DHU (risk R2) |
| ✅ P0.3 | Tap and scroll forwarded to the `WebView` | M | P0.2 | A link can be tapped; the page scrolls in pan mode (risk R3) |
| 🚧 P0.4 | Install with `scripts/install-as-play.sh spike` and run in the real car | S | P0.2 | The app opens in the real car (with Unknown sources on, see ADR-4) and shows a web page |

## P1 Foundation

Pays off [TD1](arc42/11-risks-and-technical-debt.md#112-technical-debt).

| ID | Feature | Size | Depends on | Done when |
|----|---------|------|------------|-----------|
| ✅ P1.1 | Remove the EV-charging code; switch the manifest to the navigation category with `ACCESS_SURFACE`, `NAVIGATION_TEMPLATES` and `minCarApiLevel = 5` | S | P0 | The app launches on the DHU as a navigation app |
| ✅ P1.2 | Package layout `car`, `browser`, `session`, `phone`, `ui.theme` and the `AppGraph` dependency container (`update` is added with P6.5) ([§5.1](arc42/05-building-block-view.md#51-level-1-whitebox-capicharge)) | S | P1.1 | Builds; only `car` imports `androidx.car.app` |
| ✅ P1.3 | Room database (`TabEntity`, `ShortcutEntity`) with exported schemas | S | P1.2 | Schema JSON is committed |
| ✅ P1.4 | `SettingsRepository` on DataStore (search engine, home page) | S | P1.2 | Settings survive an app restart |
| ✅ P1.5 | CI: build and unit tests on every push (GitHub Actions) | S | P1.2 | Green check on `main` |
| ✅ P1.6 | JUnit set up; Claude Code hook runs `gradlew test` before every `git push` and blocks it on failure | S | – | A failing test blocks the push |
| ✅ P1.7 | Jetpack Compose + design theme: `Theme.kt` and tokens from [`docs/design/design/`](design/design/), fonts (Space Grotesk, Inter, Newsreader), dark (default) and light, capybara logo as app icon (since 2026-12-03 the design's shaded logo: adaptive launcher icon with a charging ring and themed monochrome icon, header mark as PNG, wordmark "charge" in the brand gradient) ([ADR-8](arc42/09-architecture-decisions.md#adr-8-jetpack-compose-and-the-capicharge-design-for-the-car-screen-ui)) | M | P1.2 | A Compose preview matches the design's colours and type |
| ✅ P1.8 | `scripts/install-as-play.sh`: build and install a module with adb, installer = Play Store | S | – | Installed app shows `installer=com.android.vending` |

## P2 Browsing core

| ID | Feature | Size | Depends on | Done when |
|----|---------|------|------------|-----------|
| ✅ P2.1 | `BrowserHost`: create, resize and release the `VirtualDisplay` and `Presentation` with the surface lifecycle; the `Presentation` hosts a `ComposeView` ([§8.1](arc42/08-crosscutting-concepts.md#81-rendering-pipeline)) | M | P1 | Connect/disconnect 10 times without a crash or leak |
| ✅ P2.2 | `BrowserScreen` with `NavigationTemplate`, a one-button action strip (Reload; the template requires one) and pan button | S | P2.1 | Template shows on the DHU with the page behind it |
| ✅ P2.3 | `SurfaceBridge`: click, scroll (as a simulated finger drag, so inner scroll areas of web apps scroll too), fling, pinch zoom; Android Auto's double-tap zoom (scale 2.0) is ignored ([§8.2](arc42/08-crosscutting-concepts.md#83-input-handling)) | M | P2.1 | Links can be tapped, pages scrolled and zoomed |
| ✅ P2.4 | Use the full surface height: our own nav rail replaces the host's action strip, so only the single host button overlaps the page's top-right corner; the host's edge margin is kept | S | P2.2 | Only one host button overlaps the page |
| ✅ P2.5 | Back, Forward and Home in a left nav rail drawn as in the design (72 dp buttons); Reload in the host action strip, which also zooms the page all the way out (WebView keeps the zoom through a reload); Home opens the home page setting or Google | S | P2.3 | Buttons work; disabled when there's nothing to go back to |
| ✅ P2.6 | Error page with Retry; recover from a WebView renderer crash by reloading once, showing the error page if it crashes again within 10 s ([§8.5](arc42/08-crosscutting-concepts.md#86-error-handling)) | S | P2.1 | An unreachable address and `chrome://crash` both recover (tested via the debug-only `DebugLoadReceiver`) |
| ✅ P2.7 | WebView security settings: no file/content access, no JS interface; `https://` added to bare addresses; "Not secure" mark ([§8.6](arc42/08-crosscutting-concepts.md#87-security-and-privacy)) | S | P2.1 | Checked in a unit test of the WebView configuration |
| 🚧 P2.8 | "Developer settings required" message when no surface is given | S | P2.2 | Shown when the host doesn't grant a surface |
| ✅ P2.9 | Keep the UI inside the visible area when Android Auto covers part of a wide screen with its own card (split screen with the media player) | S | P2.4 | On the 1920 × 720 DHU the UI fits next to the Spotify card |
| ✅ P2.10 | Layout by screen use: the whole screen gets the regular layout (scaled to fit screens under 720 dp tall), split screen the compact one, both when a card sits beside us and when we're the card beside another app (there, under 640 dp wide, Home stacks its pins as icon-over-name tiles and the tab overview shows 2 cards per row); tiny screens stay compact ([§8.1](arc42/08-crosscutting-concepts.md#81-rendering-pipeline)) | S | P2.9, P3.5 | 1920 × 720 DHU at 200 dpi: regular layout full screen, compact next to Spotify and in the card beside Spotify |
| ✅ P2.11 | Scroll Flutter web apps (Telenet TV signed in) with mouse-wheel events, as they ignore simulated drags; flings as slowing wheel steps ([§8.3](arc42/08-crosscutting-concepts.md#83-input-handling)) | S | P2.3 | Telenet TV's "TV kijken" grid scrolls from car drags |

## P3 Nav rail and pinned sites

Built as drawn in the [design](design/design/README.md) (*Home* and *Browsing* screens). "Pinned sites" are the
user's shortcuts. See [ADR-2](arc42/09-architecture-decisions.md#adr-2-draw-the-browser-ui-on-the-surface-following-the-design).

| ID | Feature | Size | Depends on | Done when |
|----|---------|------|------------|-----------|
| ✅ P3.1 | Address pill with lock icon (or "Not secure"), host and path, and pin toggle next to the nav rail from P2.5; Reload stays the host's one action. The rail's Tabs button comes with the tab overview (P5.3) | M | P2.5, P1.7 | Matches the *Browsing* screen; touch targets at least 64 dp (QS-5) |
| ✅ P3.2 | `ShortcutRepository` with `Flow`; pinned sites re-render on change | S | P1.3 | Adding a row in the database shows a new pin |
| ✅ P3.3 | Pin toggle in the address pill: pin or unpin the current page | S | P3.1, P3.2 | One tap in the car pins the page |
| ✅ P3.4 | Site icons: favicon (cached in `filesDir/favicons/`), falling back to a letter monogram on a pastel tile | S | P3.2 | Matches the design's site tiles |
| ✅ P3.5 | Home screen: header with logo and wordmark, "Where to, next?", 96 dp search bar (typing comes with P4.2), 4 × 2 pinned-site grid (at most 8 pins), "Edit pins"; regular layout as drawn, but across the full width while the design's right column holds only extras, and a compact layout for split screen and short screens, both with 64 dp targets. Home covers the page, which stays loaded; its video and audio are paused | M | P3.2, P3.4 | Matches the *Home* screen (without the extras' parts) |
| ✅ P3.6 | Phone screen: list pinned sites; rename, reorder (drag), unpin, add by URL | M | P3.2 | Changes show in the car without reconnecting |
| ✅ P3.7 | Default pinned sites on first launch: YouTube, Wikipedia, VRT MAX, VTM GO, Telenet TV | S | P3.2 | Fresh install shows them |
| ✅ P3.8 | Site compatibility: WebView fills its space (pages saw a 0 px tall viewport), `window.chrome` and a Chrome user agent (VRT MAX took the WebView for Safari and picked a FairPlay stream, "Error 200"), third-party cookies for consent redirects, Widevine permission ([§8.7](arc42/08-crosscutting-concepts.md#87-security-and-privacy)) | M | P2 | VRT MAX and VTM GO consent dialogs work, pages scroll, VRT MAX Ketnet live plays |
| ✅ P3.9 | Full-screen video: the page's full-screen view covers the whole car screen; Back or the player's button leaves it | S | P2 | VRT MAX player goes full screen and back |

## P4 Text input

See [ADR-6](arc42/09-architecture-decisions.md#adr-6-two-text-input-paths-car-keyboard-and-phone) and the text part of
[§8.2](arc42/08-crosscutting-concepts.md#83-input-handling).

| ID | Feature | Size | Depends on | Done when |
|----|---------|------|------------|-----------|
| ✅ P4.1 | `TextInputBroker` with targets "address bar" and "focused web field" | S | P2 | Unit tests for routing |
| ✅ P4.2 | `TextEntryScreen` (`SearchTemplate`) opened from the address pill and the Home search bar; URL vs search detection; suggestions from open tabs (switch to them, P5) and pinned sites; the address starts empty | M | P4.1 | Typing `example.com` or `weather ghent` does the right thing |
| ✅ P4.3 | Focus-tracking script (`focusin`/`focusout` and taps on fields) via a WebView message listener in every frame; the car keyboard opens only when you tap a field, not on autofocus | M | P4.1 | Broker knows when a page field is focused |
| ✅ P4.4 | Fill a focused field with car keyboard text, firing `input` and `change` events; then move to the form's next text field (the keyboard opens again) or press Enter | M | P4.2, P4.3 | Log in to a test site using the car keyboard |
| ✅ P4.5 | Phone "Send to car" screen showing the current target | M | P4.1 | Text typed on the phone lands in the car |
| ✅ P4.6 | Search engine setting on the phone: Google (default), DuckDuckGo, Bing, Ecosia | S | P1.4, P4.2 | Searches use the chosen engine |
| ✅ P4.7 | Type on the phone too: when the car asks for text, the phone shows a "Type for the car" notification with an inline reply field, and the open phone app focuses its "Send to car" field | S | P4.5 | Tapping a web field in the car lets you type it on the phone |

## P5 Tabs and sessions

"Session" = open tabs + logins. No history. See [ADR-3](arc42/09-architecture-decisions.md#adr-3-room-for-tabs-and-shortcuts)
and [§8.3](arc42/08-crosscutting-concepts.md#84-persistence).

| ID | Feature | Size | Depends on | Done when |
|----|---------|------|------------|-----------|
| ✅ P5.1 | `TabRepository`: load and save the tab list as one snapshot (order, active tab, URL, title, scroll) in its own `tabs.db`; `TabOrder` rules for where a new tab goes and which tab is active after a close | S | P1.3 | Unit tests |
| ✅ P5.2 | `TabController` in `AppGraph`: one `WebView` per tab, at most 3 alive (least recently shown lose theirs, history kept in memory), others recreated from their URL; background tabs paused with their media stopped | M | P5.1, P2 | Switching between 5 tabs works; memory stays bounded |
| ✅ P5.3 | Tab overview as in the design: "Your tabs" header, pinned chips row (each opens a new tab), 4-column tab cards with preview, close, Close all, New tab; Tabs button with count in the nav rail and on Home; compact tab strip on the *Browsing* screen with as many tabs as fit | M | P5.2, P3.1 | Matches the *Tab overview* screen (without the Private switch) |
| ✅ P5.4 | Save tab state on page load, tab switch, open/close, surface loss and `ON_STOP` | S | P5.2 | Killing the app keeps the tabs |
| ✅ P5.5 | Restore tabs, active tab and scroll position when the car reconnects | M | P5.4 | Scenario QS-3 (within 3 s) |
| 🚧 P5.6 | Keep logins: `CookieManager.flush()` after page loads and on `ON_STOP` | S | P5.4 | Scenario QS-4 (still logged in after reboot) |
| ✅ P5.7 | "Clear browsing data" on the phone (tabs, cookies, site storage, cache); pinned sites and settings stay | S | P5.6 | Everything is gone afterwards |
| ✅ P5.8 | Backup rules: back up pinned sites, settings and favicons, exclude tabs and the WebView profile | S | P5.1 | Verified with `adb shell bmgr` |
| ✅ P5.9 | New windows (`target=_blank`, `window.open` after a tap) open as a new tab after the opener; `window.close()` closes it and returns to the opener | S | P5.2 | A `target=_blank` link opens a new tab; a sign-in popup returns to its page |

## P6 Distribution

See [ADR-4](arc42/09-architecture-decisions.md#adr-4-install-with-adb-as-if-from-the-play-store) and
[chapter 7](arc42/07-deployment-view.md).

| ID | Feature | Size | Depends on | Done when |
|----|---------|------|------------|-----------|
| ✅ P6.1 | Create the release keystore (`scripts/create-release-keystore.sh`, in `~/.capicharge/`); back it up offline; `keystore.properties` git-ignored | S | – | Backup exists in two places (risk R5) |
| ✅ P6.2 | Release signing config read from `keystore.properties` or CI secrets | S | P6.1 | `./gradlew assembleRelease` gives a signed APK |
| ✅ P6.3 | GitHub Actions release workflow on `v*` tags: check the tag matches `versionName`, test, build, sign, verify, upload APK + SHA-256 | M | P6.2, P1.5 | Tagging `v0.1.0` creates a Release with the APK |
| ✅ P6.4 | Release host validator (Google hosts only); own builds get the app ID `be.capicharge.debug` ("CapiCharge Dev") so they sit next to the release build, with their own Dev app icon and header logo | S | P1.1 | Release build still runs in the car |
| ✅ P6.5 | Update check against the GitHub Releases API, at most once a day, with "Check now" on the phone screen (the repository is public, so no token) | M | P6.3 | Older install says a new version is available and opens CapiCharge Installer (P6.9) |
| 🚧 P6.6 | Setup guide on the phone screen and in the README: install CapiCharge Installer (no PC), install CapiCharge with it, Android Auto Unknown sources, "Make visible" when the car hides it | S | P1.2 | Scenario QS-1 with a fresh phone |
| ✅ P6.7 | Room migration test so updates keep data: every exported schema version is built with data and opened by the current app, on the JVM with Robolectric (instrumented tests would uninstall the app) | S | P5 | Scenario QS-2 |
| ✅ P6.8 | Project website on GitHub Pages, from its own `gh-pages` branch (plain HTML/CSS/JS in the design's colours and fonts): an interactive recreation of the car screens (Home, Browsing, Tab overview), a Day / Night switch for the whole page, features and limits, how it works, install guide, links to the latest release | S | P6.3 | The site is live at `siebevc.github.io/CapiCharge` |
| 🚧 P6.9 | **CapiCharge Installer**, a separate app (module `installer`, `be.capicharge.installer`) in the app's style (theme and phone building blocks shared through module `ui`), installed once from the release on the phone (or with adb). It lists the releases on GitHub (or takes an APK file from the phone), downloads the chosen one, checks it (CapiCharge, release key, not older than installed, same key as installed) and hands it to Android's own package installer with the Play Store named as installer (`EXTRA_INSTALLER_PACKAGE_NAME`, like KingInstaller's classic method), so the record is what Android Auto accepts (initiating `com.google.android.packageinstaller`, installer `com.android.vending`). It shows whether each installed CapiCharge is visible in Android Auto, with "Make visible" (reinstall the same version). `scripts/install-as-play.sh` pushes Dev builds into its folder and has it install them. Published as `capicharge-installer-<version>.apk` in every release; CapiCharge's update notice opens it. Needs the user's one-time "Install unknown apps" permission. Updates ADR-4, the setup guide (P6.6), the README and the website | M | P6.5 | A release installed with the installer shows in the MG4, "Make visible" fixes an adb install, and an update through it keeps it visible and keeps the data |

## P7 Polish and v1.0

| ID | Feature | Size | Depends on | Done when |
|----|---------|------|------------|-----------|
| ✅ P7.1 | Switch between the design's dark and light theme from `CarContext.isDarkMode` (the app's own screens; web pages follow the phone) | S | P1.7 | Matches the car's day/night mode |
| ✅ P7.2 | Performance pass: pause inactive WebViews, check frame rate | M | P5.2 | Scenario QS-6 (30 fps scrolling) |
| ✅ P7.3 | Unit tests for `session`, `browser` logic; JVM (Robolectric) tests for the car input path: finger drag, wheel scroll and fling (risk R7). The DHU stays a manual check | M | P5 | Runs in CI |
| ✅ P7.4 | Design review: compare every screen with the design canvas and fix differences; README update | S | P5 | No visible differences left |
| 🚧 P7.5 | Full run through all quality scenarios in [chapter 10](arc42/10-quality-requirements.md) in the real car, following the checklist in [`car-test.md`](car-test.md): QS-1, QS-3, QS-4, QS-5, layout and input in the car; QS-2, QS-6 and QS-7 on the DHU and in code | M | All | All QS pass |
| ✅ P7.6 | Tag and publish **v1.0.0** (published before the car test, by choice; fixes from P7.5 go into 1.0.x) | S | P7.4 | Release on GitHub |

---

## X Extras (after v1.0)

Optional features from the [design](design/design/README.md). They aren't needed for v1.0 and can be built in any
order once P7 is done. Each one updates the arc42 docs when it's built.

| ID | Feature | Size | Depends on | Done when |
|----|---------|------|------------|-----------|
| 🚧 X.1 | Desktop site: a switch on the phone's new **Settings page** (which now also holds search engine, browsing data, updates and setup) that sends desktop Chrome's user agent (Linux) and client hints (`mobile` off) instead of the mobile ones, reloading open pages, for sites that only play video on desktop (e.g. Netflix blocks playback in mobile browsers). Widevine is already available (checked on the Netflix page). Desktop players ask Widevine for `SW_SECURE_DECODE`, which WebView refuses, so a page-start script retries with `SW_SECURE_CRYPTO` (VRT MAX showed "Schakel videobeveiliging (DRM) in"). WebView lacks `speechSynthesis`; a silent stub stops VTM GO's player from crashing to "Sorry, een fout aan onze kant" | S | P3.8 | With the switch on, a Netflix title and the VRT MAX livestream play in the car |
| 🚧 X.2 | Ad and tracker blocking (§8.8, ADR-9): EasyList and EasyPrivacy block requests in `shouldInterceptRequest` before they load, and their hiding rules hide the empty ad boxes (CSS from a document-start script). The lists are bundled and downloaded again weekly from easylist.to. On by default; a switch on the phone's Settings page turns it off, and "Allow ads on <site open in the car>" turns it off per site | M | P5 | Ads on a typical news site are gone and the page still works |
| X.3 | Reader view: the design's serif reader page (Newsreader, paper colours) with a Reader toggle in the side panel | L | P7 | Articles open in reader view as on the *Browsing* screen |
| X.4 | Text size control (A− / % / A+) in the side panel, for reader view and normal pages | S | X.3 | Size persists per site |
| X.5 | Read aloud: text-to-speech of the current page with a player (previous / pause / next, speed, up next) | L | X.3 | A page is read aloud through the car speakers |
| X.6 | Private tabs: Open / Private switch in the tab overview; private tabs aren't stored and use a separate WebView profile | M | P5 | Closing a private tab leaves no cookies or tab behind |
| X.7 | Voice search: the voice button in the Home search bar, using the car microphone | M | P4.2 | Speaking a query opens the results |
| X.8 | Browsing history: History button and "Pick up where you left off" list with reading progress on Home. Reverses the "no history" decision, so ADR-3 and §8.3 must be updated | M | P5 | Recently read pages show on Home with progress |
| X.9 | Send to phone: open the current page on the phone (notification with the link) | S | P5 | Tapping it in the car shows the page on the phone |
| X.10 | Install an older version (downgrade): Android refuses an older version over a newer one, so the app first backs up its data (tabs, pinned sites, settings, and the WebView profile with logins), uninstalls itself and installs the chosen release through the installer of P6.9; the older version then restores the backup. The backup is in a version-independent format (an older app can't open a newer database), stays on the phone, holds login cookies so it is deleted after the restore, and only versions that have the restore can be downgraded to | M | P6.9 | Going back one release keeps tabs, pins, settings and logins, and the app still shows in the car |
| 🚧 X.11 | Optional driving lock, off by default (ADR-7 changed): *Lock while driving* in the phone settings covers the car screen with the design's *Driving lock* screen (sleeping capybara, "Driving" chip, "Eyes on the road."; no read-aloud player before X.5) while the car moves. Speed from the car (`CAR_SPEED`), the phone's GPS as fallback; locks at 10 km/h, lifts after standing still for a time the user sets with a slider (10 s – 2 min, 15 s by default); the GPS speed is filtered against parked-GPS wander. Sound keeps playing unless *Pause sound while locked* is on. Phone shows the speed source. Debug: `--ef speed` | M | P7 | In the MG4 the lock starts when driving off, stays at a red light and lifts 15 s after parking |
| ✅ X.12 | Phone photos and videos (§8.7): *Photos button in the car* on the phone's Settings page (off by default, asks for the photos and videos permission) adds a Photos button to Home in the car. It opens a grid of the phone's photos and videos (Android's media library, newest first) and shows a photo or plays a video full screen in a player whose controls lie over the picture and hide after 3 s while it plays (a tap shows them): seek bar, play / pause / play again, ±10 s, sound on/off, speed (0.5–2×), full screen (fill, edges cropped, or fit) and previous / next; the driving lock's *Pause sound* pauses it too. A page's upload button (`<input type=file>`) opens the same grid in the car as its picker, limited to what the page accepts; one file, no camera | M | P5 | On the DHU: the button opens the grid, a video plays, a page's upload button receives the chosen photo, and cancelling leaves the button working |

## Later (not planned)

Ideas that came up but are out of scope for now ([§3.3](arc42/03-context-and-scope.md#33-out-of-scope)):

- Rotary controller / touchpad support for head units without a touchscreen.
- Scroll buttons in the nav rail (fallback if pan-mode scrolling is unreliable, risk R3).
- Downloads and file uploads.
- Video playback while driving.
- Android Automotive OS (cars with Android built in).
