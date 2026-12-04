# 5. Building Block View

## 5.1 Level 1: Whitebox CapiCharge

```mermaid
flowchart TB
    subgraph app["CapiCharge APK"]
        car["car<br/>(Android Auto integration)"]
        browser["browser<br/>(WebView engine and Compose UI)"]
        session["session<br/>(tabs, shortcuts, settings)"]
        phone["phone<br/>(companion activity)"]
        update["update<br/>(GitHub release check)"]
        adblock["adblock<br/>(filter lists)"]
    end
    AA[Android Auto host] <--> car
    car --> browser
    car --> session
    browser --> session
    phone --> session
    phone --> browser
    browser --> adblock
    phone --> adblock
    phone --> update
```

| Building block | Responsibility | Depends on |
|----------------|----------------|------------|
| `car` | `CarAppService`, `Session`, the template screens (`NavigationTemplate`, `SearchTemplate`, `ListTemplate`), surface lifecycle, input translation | `browser`, `session`, Car App Library |
| `browser` | Owns the `VirtualDisplay` + `Presentation`, the `WebView`s (one per tab), the Compose screens (Home, Browsing, Tab overview), navigation commands (load, back, forward, reload) and the `TextInputBroker` | `session`, Android WebView |
| `session` | Repositories for tabs and shortcuts (Room) and settings (DataStore). Exposes `Flow`s | Room, DataStore |
| `phone` | Launcher activity: manage shortcuts, "Send to car" for URLs and text, settings, setup guide (CapiCharge Installer) | `session`, `browser` (`TextInputBroker`), `update` |
| `update` | Compares the installed version with the latest GitHub Release and sends the user to CapiCharge Installer | HTTPS |
| `ui` (module) | The design's theme: `CapiTheme`, colours, fonts and sizes from `tokens.json`, the wordmark and the phone building blocks. A library module, so CapiCharge Installer looks the same | Compose |
| `installer` (app module) | CapiCharge Installer (P6.9, ADR-4): lists the GitHub releases, downloads and checks an APK and hands it to Android's package installer with the Play Store as installer; shows whether CapiCharge is visible in Android Auto | `ui`, HTTPS |
| `adblock` | Ad and tracker blocking (X.2, §8.8): parses EasyList and EasyPrivacy (`FilterSet`), answers "block this request?" and "which CSS hides ad boxes here?" (`AdBlocker`), and keeps the lists up to date (`FilterLists`). Plain Kotlin apart from `FilterLists`, so the JVM tests cover it | HTTPS |

Rule: **only `car` imports `androidx.car.app`**. `browser` receives a plain `Surface` plus size and density, and input as
`BrowserInput` events, so it can be tested on a phone screen too.

All blocks run in the same app process. The phone activity and the car session share the repositories and the
`TextInputBroker` through a small manual dependency container (`AppGraph`) in the `Application` class.

## 5.2 Level 2: `car`

| Element | Responsibility |
|---------|----------------|
| `BrowserCarAppService` | Entry point. Host validation (Google hosts only in release). Creates `BrowserSession`. |
| `BrowserSession` | Session lifecycle. Restores the browser state when created, flushes it on `ON_STOP`. |
| `BrowserScreen` | Returns a `NavigationTemplate` with an action strip (Address, Add shortcut, Tabs) and a map action strip with the pan button. |
| `TextEntryScreen` | `SearchTemplate` used for the address bar (suggestions from shortcuts and open tabs) and for filling in a focused web text field. |
| `SurfaceBridge` | Implements `SurfaceCallback`. Forwards the surface to `browser.BrowserHost` and maps click/scroll/fling/scale to `BrowserInput`. |

## 5.3 Level 2: `browser`

| Element | Responsibility |
|---------|----------------|
| `BrowserHost` | Creates and resizes the `VirtualDisplay` when the surface appears, changes or goes away. Owns the `Presentation`. |
| `BrowserPresentation` | Hosts a `ComposeView` with the `CapiTheme` from the design. Switches between the Home, Browsing and Tab overview screens. |
| `NavRail` | Compose: left rail with Back, Forward, Reload, Home, Tabs; address pill with lock icon and pin toggle. |
| `HomeScreen` | Compose: header, search bar, 4 × 2 pinned-site grid, "Edit pins". |
| `TabOverview` | Compose: "Your tabs", Close all, New tab, pinned chips (each opens a new tab), 4-column tab cards with the page's last preview and a close button. Car drags scroll the cards. |
| `TabStrip` | Compose: the Browsing screen's compact tab strip; as many tab chips as fit next to the address pill, always including the active tab. |
| `TabController` | Lives in `AppGraph` for the whole process. Owns the `BrowserTab`s and the active one; at most 3 keep a `WebView` (least recently shown lose it first, keeping their history in memory), background tabs are paused. Opens tabs for new windows. Saves the tab list through `TabRepository` and restores it at app start. |
| `BrowserTab` | One tab: its `WebView` while alive, URL, title, scroll position, icon and preview image. |
| `InputDispatcher` | Turns `BrowserInput` into `MotionEvent`s or scroll/zoom calls on the presentation's content. The `WebView` is embedded with `AndroidView`. |
| `TextInputBroker` | Single entry point for text from either the car keyboard or the phone. Knows whether the target is the address bar or a focused web field and delivers the text there. |

## 5.4 Level 2: `session`

| Element | Responsibility |
|---------|----------------|
| `BrowserDatabase` | Room database `browser.db`: `ShortcutEntity`. Included in Android backup. |
| `TabDatabase` | Room database `tabs.db`: `TabEntity`. Left out of Android backup. |
| `TabRepository` | Loads and saves the tab list as one snapshot (order, active tab, URL, title, scroll Y) and keeps it consistent. `TabOrder` holds the rules for where a new tab goes and which tab becomes active after a close. |
| `ShortcutRepository` | Add, rename, reorder, delete. Exposes `shortcuts: Flow<List<Shortcut>>` (the pinned sites). |
| `SettingsRepository` | DataStore: search engine URL template, home page. |
