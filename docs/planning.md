# Feature Planning

Every feature from the [arc42 documentation](arc42/), ordered into phases. Each phase ends in something you can run in the
car (or on the Desktop Head Unit). There are no dates: a phase starts when the one before it is done.

**Sizes:** S = an evening, M = a few evenings, L = a week or more of evenings.
**IDs** are referenced in commits and `Depends on` columns.
**Status:** ✅ done, 🚧 in progress, no mark = not started. Kept up to date with every change (see `CLAUDE.md`).

## Overview

```mermaid
flowchart LR
    P0[P0 Spike] --> P1[P1 Foundation] --> P2[P2 Browsing core]
    P2 --> P3[P3 Navbar and shortcuts]
    P2 --> P4[P4 Text input]
    P3 --> P5[P5 Tabs and sessions]
    P4 --> P5
    P5 --> P6[P6 Distribution]
    P6 --> P7[P7 Polish and v1.0]
```

| Phase | Goal | Result |
|-------|------|--------|
| [P0](#p0-spike) | Prove the risky rendering approach works | Throw-away app showing a scrollable web page in the car |
| [P1](#p1-foundation) | Replace the charging skeleton with the real structure | Empty browser app that Android Auto launches as a navigation app |
| [P2](#p2-browsing-core) | Browse one page on the car screen | Load, tap links, scroll, back/forward/reload |
| [P3](#p3-navbar-and-shortcuts) | Navbar with your own shortcuts | Add, open, rename, reorder, delete shortcuts |
| [P4](#p4-text-input) | Type URLs and fill in web forms | Car keyboard and phone "Send to car" |
| [P5](#p5-tabs-and-sessions) | Several tabs, everything restored | Tabs and logins survive disconnects and reboots |
| [P6](#p6-distribution) | Install and update from an APK | Signed releases on GitHub, update check, setup guide |
| [P7](#p7-polish-and-v10) | Ready for daily use | Car-UI polish, performance, tests, v1.0.0 release |

---

## P0 Spike

Answers the open questions in [§11.3](arc42/11-risks-and-technical-debt.md#113-recommended-spike-before-building-features).
Code from this phase is thrown away. **If a step fails, stop and revisit
[ADR-1](arc42/09-architecture-decisions.md#adr-1-render-web-content-through-a-virtualdisplay-on-the-navigation-surface)
before starting P1.**

| ID | Feature | Size | Depends on | Done when |
|----|---------|------|------------|-----------|
| P0.1 | Navigation-category app that receives the car `Surface` | S | – | `onSurfaceAvailable` is called on the DHU |
| P0.2 | `WebView` in a `Presentation` on a `VirtualDisplay` backed by that surface | M | P0.1 | A website is visible on the DHU (risk R2) |
| P0.3 | Tap and scroll forwarded to the `WebView` | M | P0.2 | A link can be tapped; the page scrolls in pan mode (risk R3) |
| P0.4 | Run sideloaded in the real car | S | P0.2 | The APK appears in the car with Unknown sources on (risk R1) |

## P1 Foundation

Pays off [TD1](arc42/11-risks-and-technical-debt.md#112-technical-debt).

| ID | Feature | Size | Depends on | Done when |
|----|---------|------|------------|-----------|
| P1.1 | Remove the EV-charging code; switch the manifest to the navigation category with `ACCESS_SURFACE`, `NAVIGATION_TEMPLATES` and `minCarApiLevel = 5` | S | P0 | The app launches on the DHU as a navigation app |
| P1.2 | Package layout `car`, `browser`, `session`, `phone`, `update` and the `AppGraph` dependency container ([§5.1](arc42/05-building-block-view.md#51-level-1-whitebox-capicharge)) | S | P1.1 | Builds; only `car` imports `androidx.car.app` |
| P1.3 | Room database (`TabEntity`, `ShortcutEntity`) with exported schemas | S | P1.2 | Schema JSON is committed |
| P1.4 | `SettingsRepository` on DataStore (search engine, home page) | S | P1.2 | Settings survive an app restart |
| P1.5 | CI: build and unit tests on every push (GitHub Actions) | S | P1.2 | Green check on `main` |
| ✅ P1.6 | JUnit set up; Claude Code hook runs `gradlew test` before every `git push` and blocks it on failure | S | – | A failing test blocks the push |

## P2 Browsing core

| ID | Feature | Size | Depends on | Done when |
|----|---------|------|------------|-----------|
| P2.1 | `BrowserHost`: create, resize and release the `VirtualDisplay` and `Presentation` with the surface lifecycle ([§8.1](arc42/08-crosscutting-concepts.md#81-rendering-pipeline)) | M | P1 | Connect/disconnect 10 times without a crash or leak |
| P2.2 | `BrowserScreen` with `NavigationTemplate`, action strip and pan button | S | P2.1 | Template shows on the DHU with the page behind it |
| P2.3 | `SurfaceBridge` + `InputDispatcher`: click, scroll, fling, zoom ([§8.2](arc42/08-crosscutting-concepts.md#82-input-handling)) | M | P2.1 | Links can be tapped, pages scrolled and zoomed |
| P2.4 | Respect the stable area (no content under the action strips) | S | P2.2 | Nothing is hidden behind host buttons |
| P2.5 | Back, forward, reload, home page | S | P2.3 | Buttons work; disabled when there's nothing to go back to |
| P2.6 | Error page with Retry; recover from a WebView renderer crash ([§8.5](arc42/08-crosscutting-concepts.md#85-error-handling)) | S | P2.1 | Offline and `chrome://crash` both recover |
| P2.7 | WebView security settings: no file/content access, no JS interface; `https://` added to bare addresses; "Not secure" mark ([§8.6](arc42/08-crosscutting-concepts.md#86-security-and-privacy)) | S | P2.1 | Checked in a unit test of the WebView configuration |
| P2.8 | "Developer settings required" message when no surface is given | S | P2.2 | Shown when the host doesn't grant a surface |

## P3 Navbar and shortcuts

See [ADR-2](arc42/09-architecture-decisions.md#adr-2-draw-the-navbar-on-the-surface).

| ID | Feature | Size | Depends on | Done when |
|----|---------|------|------------|-----------|
| P3.1 | `NavbarView`: back, forward, reload, address chip, scrolling row of shortcut buttons | M | P2.5 | Buttons at least 76 dp tall (QS-5) |
| P3.2 | `ShortcutRepository` with `Flow`; navbar re-renders on change | S | P1.3, P3.1 | Adding a row in the database shows a new button |
| P3.3 | "Add shortcut" action: save the current page | S | P3.2 | One tap in the car adds the page |
| P3.4 | Favicons for shortcuts (cached in `filesDir/favicons/`) | S | P3.3 | Shortcuts show the site icon; a letter if none |
| P3.5 | Phone screen: list shortcuts; rename, reorder (drag), delete, add by URL | M | P3.2 | Changes show in the car without reconnecting |
| P3.6 | Default shortcuts on first launch (e.g. a search engine) | S | P3.2 | Fresh install shows them |

## P4 Text input

See [ADR-6](arc42/09-architecture-decisions.md#adr-6-two-text-input-paths-car-keyboard-and-phone) and the text part of
[§8.2](arc42/08-crosscutting-concepts.md#82-input-handling).

| ID | Feature | Size | Depends on | Done when |
|----|---------|------|------------|-----------|
| P4.1 | `TextInputBroker` with targets "address bar" and "focused web field" | S | P2 | Unit tests for routing |
| P4.2 | `TextEntryScreen` (`SearchTemplate`) for the address bar; URL vs search detection; suggestions from shortcuts and open tabs | M | P4.1 | Typing `example.com` or `weather ghent` does the right thing |
| P4.3 | Focus-tracking script (`focusin`/`focusout`) via `WebMessagePort` | M | P4.1 | Broker knows when a page field is focused |
| P4.4 | Fill a focused field with car keyboard text, firing `input` and `change` events | M | P4.2, P4.3 | Log in to a test site using the car keyboard |
| P4.5 | Phone "Send to car" screen showing the current target | M | P4.1 | Text typed on the phone lands in the car |
| P4.6 | Search engine setting on the phone | S | P1.4, P4.2 | Searches use the chosen engine |

## P5 Tabs and sessions

"Session" = open tabs + logins. No history. See [ADR-3](arc42/09-architecture-decisions.md#adr-3-room-for-tabs-and-shortcuts)
and [§8.3](arc42/08-crosscutting-concepts.md#83-persistence).

| ID | Feature | Size | Depends on | Done when |
|----|---------|------|------------|-----------|
| P5.1 | `TabRepository`: open, close, select, update URL/title/scroll | S | P1.3 | Unit tests |
| P5.2 | `TabController`: one `WebView` per tab, at most 3 alive, others recreated from their URL | M | P5.1, P2 | Switching between 5 tabs works; memory stays bounded |
| P5.3 | `TabsScreen` (`ListTemplate`): switch, close, new tab | S | P5.2 | Usable on the DHU |
| P5.4 | Save tab state on page load, tab switch, surface loss and `ON_STOP` | S | P5.2 | Killing the app keeps the tabs |
| P5.5 | Restore tabs, active tab and scroll position when the car reconnects | M | P5.4 | Scenario QS-3 (within 3 s) |
| P5.6 | Keep logins: `CookieManager.flush()` after page loads and on `ON_STOP` | S | P5.4 | Scenario QS-4 (still logged in after reboot) |
| P5.7 | "Clear browsing data" on the phone (tabs, cookies, site storage) | S | P5.6 | Everything is gone afterwards |
| P5.8 | Backup rules: back up shortcuts and settings, exclude tabs and the WebView profile | S | P5.1 | Verified with `adb shell bmgr` |

## P6 Distribution

See [ADR-4](arc42/09-architecture-decisions.md#adr-4-distribute-as-a-signed-apk-on-github-releases) and
[chapter 7](arc42/07-deployment-view.md).

| ID | Feature | Size | Depends on | Done when |
|----|---------|------|------------|-----------|
| P6.1 | Create the release keystore; back it up offline; `keystore.properties` git-ignored | S | – | Backup exists in two places (risk R5) |
| P6.2 | Release signing config read from `keystore.properties` or CI secrets | S | P6.1 | `./gradlew assembleRelease` gives a signed APK |
| P6.3 | GitHub Actions release workflow on `v*` tags: build, sign, upload APK + SHA-256 | M | P6.2, P1.5 | Tagging `v0.1.0` creates a Release with the APK |
| P6.4 | Release host validator (Google hosts only) | S | P1.1 | Release build still runs in the car |
| P6.5 | Update check against the GitHub Releases API, at most once a day | M | P6.3 | Older install shows the download link |
| P6.6 | Setup guide on the phone screen: install, developer mode, Unknown sources | S | P1.2 | Scenario QS-1 with a fresh phone |
| P6.7 | Room migration test so updates keep data | S | P5 | Scenario QS-2 |

## P7 Polish and v1.0

| ID | Feature | Size | Depends on | Done when |
|----|---------|------|------------|-----------|
| P7.1 | Day/night colours for navbar and overlays from `CarContext.isDarkMode` | S | P3.1 | Matches the car's theme |
| P7.2 | Performance pass: pause inactive WebViews, check frame rate | M | P5.2 | Scenario QS-6 (30 fps scrolling) |
| P7.3 | Unit tests for `session`, `browser` logic; instrumented DHU smoke test for input (risk R7) | M | P5 | Runs in CI |
| P7.4 | App icon and name polish, README update | S | – | – |
| P7.5 | Full run through all quality scenarios in [chapter 10](arc42/10-quality-requirements.md) in the real car | M | All | All QS pass |
| P7.6 | Tag and publish **v1.0.0** | S | P7.5 | Release on GitHub |

---

## Later (not planned for v1.0)

Ideas that came up but are out of scope for now ([§3.3](arc42/03-context-and-scope.md#33-out-of-scope)):

- Rotary controller / touchpad support for head units without a touchscreen.
- Scroll buttons in the navbar (fallback if pan-mode scrolling is unreliable, risk R3).
- Downloads and file uploads.
- Video playback while driving.
- Android Automotive OS (cars with Android built in).
