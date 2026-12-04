# 8. Crosscutting Concepts

## 8.1 Rendering Pipeline

Android Auto doesn't let third-party apps show arbitrary views. Navigation apps, however, receive a `Surface` to draw a map
on. CapiCharge draws a browser on it instead:

```mermaid
flowchart LR
    SC["SurfaceCallback.onSurfaceAvailable<br/>(Surface, width, height, dpi)"]
    VD["DisplayManager.createVirtualDisplay<br/>(OWN_CONTENT_ONLY)"]
    P["Presentation on the virtual display"]
    V["ComposeView: CapiTheme screens + WebView"]
    SC --> VD --> P --> V
```

- The virtual display uses the surface's size and density, so pages lay out for the car screen, not the phone.
- `onStableAreaChanged` gives the area not covered by template chrome. On the DHU the action strip reserves a full-width
  band of 88 of 400 px, too much for a browser. So Back, Forward and Home are in our own nav rail on the surface, the
  action strip keeps only the one action the template requires (Reload), and the page starts at the top: that button
  overlaps the page's top-right corner. Only the host's edge margin (the stable area's left inset) is applied. The
  top row (address pill, tab strip, overview header) keeps that corner free for the button.
- On wide screens Android Auto can show its own card (e.g. the media player) over the right part of the surface, or,
  when another app is the main app, show us as the card on the right (visible area about x 1190–1775 of 1790); the
  surface keeps its size and `onVisibleAreaChanged` reports the smaller visible part. The UI then lays out in the
  visible part only, in the compact layout.
- Layout choice (`CarLayout.choose`): the whole screen gets the regular layout as drawn. When the screen is less than
  720 dp tall (a 1920 × 720 screen at 200 dpi is 552 dp) the Compose UI is drawn at a lower density so the design's
  720 dp fit the height; pages keep the car's density. With an Android Auto card next to us, or when the design would
  shrink below 75 % (the 800 × 400 DHU), the compact layout is used at the car's own density.
  As the narrow card beside another app (about 470 dp wide) Home drops its headline and stacks its pins, and the tab
  overview drops its title and shows 2 cards per row.
- Tab previews of pages drawn on the GPU (WebGL, Flutter apps) come out as one flat colour; those are dropped and the
  card shows the site's icon instead.
- The WebViews stay in the view tree under the *Home* screen and the tab overview, and the live WebViews of other tabs
  stay under the active one. Taking one out and putting it back loses its GPU surface (blank page). Home covers the
  page, swallows touches, and pauses the page's video and audio (`WebView.onPause()` plus a script that pauses media
  elements); background tabs are paused the same way.
- Tab previews are drawn from the WebView into a bitmap at 40 % size when the tab goes to the background or the
  overview opens.
- The WebView gets `MATCH_PARENT` layout params. With Compose's default (wrap content) pages saw a 0 px tall viewport, so
  `100vh` consent dialogs were invisible and inner scroll areas collapsed.
- Full screen (`WebChromeClient.onShowCustomView`, e.g. a video player) is drawn over the whole surface, nav rail
  included. Back or the page's own button leaves it.
- `onSurfaceDestroyed` releases the virtual display. Tabs aren't lost: they're restored from `session`.
- A private virtual display that shows only our own content needs no special permission.
- The manifest declares the navigation category and the `androidx.car.app.NAVIGATION_TEMPLATES` and
  `androidx.car.app.ACCESS_SURFACE` permissions.

## 8.2 Visual Design

The car-screen UI follows the design in [`docs/design/design/`](../design/design/README.md): colour tokens
(`tokens.json`, `Theme.kt`), fonts (Space Grotesk, Inter, Newsreader), shapes, spacing, the capybara logo, and the
*Home*, *Browsing* and *Tab overview* screens. Dark is the default, light follows the car's day mode. Touch targets are at
least 64 dp. The design's *Driving lock* screen is built for the optional driving lock (ADR-7), without its read-aloud player (X.5). The design's platform notes about
template-only UI don't apply here, because of ADR-1.

The logo is shaded artwork (gradients, blur), so the app uses the design's PNG exports: the adaptive launcher icon
(foreground, background and a themed monochrome layer) and a 256 px header mark. Brand colours that `Theme.kt` doesn't
carry, such as the wordmark gradient, live in `Brand.kt`, taken from `tokens.json`.

## 8.3 Input Handling

### Touch

| Car event (`SurfaceCallback`) | Car API level | Mapped to |
|-------------------------------|---------------|-----------|
| `onClick(x, y)` | 5 | `ACTION_DOWN` + `ACTION_UP` at (x, y) |
| `onScroll(dx, dy)` | 2, pan mode only | A simulated finger drag on the WebView (`TouchScroller`): `ACTION_DOWN`, then `ACTION_MOVE` by (-dx, -dy) |
| `onFling(vx, vy)` | 2, pan mode only | Lifts the simulated finger (`ACTION_UP`); Chromium flings with the drag's own speed |
| `onScroll` / `onFling` on Flutter web apps | 2 | Mouse-wheel `ACTION_SCROLL` events over the page centre (`WheelScroller`); a fling is played out as 24 slowing wheel steps |
| `onScale(fx, fy, factor)` | 2 | `WebView.zoomBy(factor)`; a factor of exactly 2.0 is Android Auto's double-tap zoom and is ignored. Reload zooms all the way out again |

- The manifest sets `androidx.car.app.minCarApiLevel = 5` so `onClick` is always available.
- The Car App Library documents scroll and fling as pan-mode events. In the P0 spike (Android Auto 18.1, Car API level 8,
  DHU) scroll events arrived **without** entering pan mode. `BrowserScreen` still adds `Action.PAN` to the map action
  strip as a fallback for hosts that need it.
- Scrolling is a drag, not `WebView.scrollBy`: `scrollBy` only moves the document, and web apps (VRT MAX, VTM GO)
  scroll an inner element. The drag starts in the middle of the page, restarts there when it would leave the page, and
  ends 120 ms after the last scroll event. The car sends drags as many 1–3 px scroll events.
- Flutter web apps (Telenet TV once signed in) set `touch-action: none` and ignore simulated drags; they only scroll
  from wheel events. At the start of every scroll gesture the tab asks the page whether it's a Flutter app
  (`flutter-view` / `flt-glass-pane` element) and the next gesture uses the wheel if so.
- Coordinates arrive in surface pixels, the same as the virtual display, so only the stable-area offset has to be applied.
- Rotary controllers and touchpads (head units without a touchscreen) aren't supported in version 1.

### Text

Two input paths, one broker (`TextInputBroker`):

| Path | Used for | Limits |
|------|----------|--------|
| Car keyboard (`SearchTemplate`) | Address bar, focused web text fields | The host may lock the keyboard while driving. Plain text only. |
| Phone companion "Send to car" | Same targets | Needs the phone in hand. |

- A document-start script in every frame (`FieldScript`) reports text fields through a WebView message listener
  (`addWebMessageListener`, object `capiInput`): `focus`, `blur`, and `tap`. A tap is a focus within a second of a
  real touch, or a click on a field that already has focus; only taps open the keyboard, so autofocus doesn't.
- Text goes back to the frame that reported the field. The script sets the value through the native setter and fires
  `input` and `change`, so frameworks like React notice. Then it moves to the form's next text field, or the app
  presses a real Enter key (`KeyEvent.KEYCODE_ENTER`) so the page's own submit handling runs.
- Password fields work the same way, but their value is never sent to the app. Typed text is never logged or stored.
  The car keyboard can't hide what you type; its hint says so.
- The phone gets a "Type for the car" notification with an inline reply field while the car waits for text.

## 8.4 Persistence

"Session" means **open tabs + logins**. Browsing history isn't stored.

| Data | Store | When written |
|------|-------|--------------|
| Tabs (id, URL, title, position, active, scroll Y) | Room `TabEntity` in `tabs.db` | `onPageFinished`, tab switch, open/close, `onSurfaceDestroyed`, `Session` `ON_STOP` |
| Shortcuts (id, label, URL, position, favicon path) | Room `ShortcutEntity` in `browser.db` | Every edit |
| Settings (search engine, home page, desktop site, ad blocking, sites with ads allowed) | DataStore Preferences | Every change |
| Filter lists (EasyList, EasyPrivacy) | Bundled in `assets/adblock/`; newer downloads in `filesDir/adblock/` | Weekly download (§8.8) |
| Cookies (logins) | WebView `CookieManager` | WebView's own storage. `flush()` on `ON_STOP` and after each page load |
| localStorage, IndexedDB, cache | WebView profile in the app data dir | Managed by WebView |
| Favicons | `filesDir/favicons/` | When a shortcut is added |

- `WebView.saveState()` bundles aren't persisted to disk (not stable across WebView versions). Restoring a tab reloads its
  URL and scroll position. The back/forward list inside a tab is kept in memory while the app runs, not across restarts.
- The stored scroll position is the page's (`WebView.scrollY`). Sites that scroll an inner element instead (most web
  apps) open at the top after a restart.
- Tab previews in the tab overview live in memory only.
- Tabs are in their own database file so that Android backup (`backup_rules.xml`, `data_extraction_rules.xml`) can
  include `browser.db`, the DataStore settings and favicons, and leave out `tabs.db` and the WebView profile: logins
  stay on the device.
- "Clear browsing data" on the phone screen closes all tabs (one new Home tab is left) and deletes the stored tabs,
  cookies, site storage (`WebStorage`) and the WebView cache. Pinned sites and settings stay.

## 8.5 Driving Behaviour

- The **driving lock is optional and off by default**
  ([ADR-7](09-architecture-decisions.md#adr-7-optional-driving-lock-off-by-default)). Off, pages, media and the nav rail
  behave the same whether the car is parked or moving, and nothing is measured.
- On (*Settings → Driving → Lock while driving* on the phone), `car.DrivingMonitor` listens to the car's speed
  (`CarHardwareManager` → `CarInfo.addSpeedListener`, raw or display speed, whichever the car fills) and to the phone's
  GPS as fallback; the car's speed wins while it arrived in the last 5 seconds. `car.GpsSpeedFilter` cleans the GPS
  speed: a speed within the GPS's own error or with a position fix worse than 25 m counts as 0, and the result is the
  median of the last 5 samples, so a parked phone's wandering GPS neither locks nor keeps the lock. `car.DrivingDetector`
  (both unit tested) locks at 10 km/h or more and unlocks after the user's *Unlock after standing still* time (10 s to
  2 min, 15 s by default) at 3 km/h or less; speeds in between and missing samples keep the state. The state is in `AppGraph.driving`, so the phone shows where the speed came from.
- Locked, `BrowserHost` draws `DrivingLockScreen` over everything (full-screen video included), ignores scroll, fling and
  zoom, and Reload does nothing. The tabs keep running: sound keeps playing unless *Pause sound while locked* is on,
  which pauses every page's media once when the lock starts. Debug builds take a fake speed:
  `DebugLoadReceiver --ef speed 50`.
- Android Auto's own restrictions still apply and can't be turned off by the app. For example, the host may lock the
  `SearchTemplate` keyboard while driving or limit list lengths. The phone "Send to car" path covers the keyboard case.

## 8.6 Error Handling

- Page load errors show a simple error page with a Retry button.
- If the WebView renderer crashes (`onRenderProcessGone`), destroy and recreate that tab's `WebView` from its stored URL.
- If the host never provides a surface, `BrowserScreen` shows a `MessageTemplate` explaining the required Android Auto
  developer settings.

## 8.7 Security and Privacy

- HTTPS preferred: typed addresses without a scheme get `https://`. `http://` pages show a "Not secure" mark instead of the lock icon in the address pill.
- JavaScript is enabled. File access, content access and `addJavascriptInterface` are disabled. The focus-tracking script talks
  back via `WebMessagePort`, not a JavaScript interface.
- Third-party cookies are accepted: consent and login flows hop between domains (vtmgo.be → myprivacy.dpgmedia.be).
- Of the page permission requests only `RESOURCE_PROTECTED_MEDIA_ID` (Widevine DRM video) is granted; camera,
  microphone and the rest are denied. Geolocation is off.
- Sites must see a browser, not an embedded WebView: the user agent drops the WebView markers (`; wv`, `Version/4.0`),
  and a document-start script (`androidx.webkit`) adds an empty `window.chrome`. Without it VRT MAX took the WebView for
  Safari and chose a FairPlay stream that can't play.
- WebView's Widevine only accepts the robustness `SW_SECURE_CRYPTO` (or none), not `SW_SECURE_DECODE` or `HW_*`.
  Players such as Shaka ask for `SW_SECURE_DECODE` on non-Android browsers, so with desktop site (X.1) on VRT MAX found
  no usable DRM. A second document-start script retries refused Widevine requests (`requestMediaKeySystemAccess` and
  `mediaCapabilities.decodingInfo`) with `SW_SECURE_DECODE` lowered to `SW_SECURE_CRYPTO`; `HW_*` requests still fail.
- WebView has no `speechSynthesis`, which every browser has. A third document-start script adds a silent one; VTM GO
  called `speechSynthesis.cancel()` unchecked at play and showed its error page ("Sorry, een fout aan onze kant").
- Release host validator: only Google's Android Auto hosts (`hosts_allowlist_sample`) may bind the service.
- Nothing is sent anywhere except the websites visited, the GitHub update check and the weekly filter-list download
  from easylist.to (no data about the user or the pages goes with it).
- Ads and trackers are blocked by default (§8.8).
- The phone's photos and videos (X.12) are read through Android's media library (`media.PhoneMediaLibrary`), only
  after the user allows it on the phone, and never changed. A page gets a file only when the user picks one in the
  car's picker after the page's upload button asked (`WebChromeClient.onShowFileChooser`); the page sees just that
  file. The picker offers only the kinds the page's `accept` list names, and always answers the page (`null` on
  cancel), or its upload button stops working.

## 8.8 Ad and Tracker Blocking

Extra X.2, [ADR-9](09-architecture-decisions.md#adr-9-block-ads-with-filter-lists-inside-the-webview-client).

- **Lists:** EasyList (ads) and EasyPrivacy (trackers), unmodified. They ship in the APK, so blocking works offline from
  the first start. `FilterLists` downloads newer ones from easylist.to when the loaded lists' *Last modified* is a week
  old, checks that they're real lists, and keeps them in `filesDir/adblock/`; a failed download is tried again a day
  later. Parsing both takes about 1.6 s on a Galaxy S25, on a background thread at app start; until then nothing is
  blocked.
- **Requests:** `BrowserTab`'s `WebViewClient.shouldInterceptRequest` asks `AdBlocker` about every request except the
  page itself, and answers a blocked one with an empty `403`. Rules are indexed by a word their URLs must contain, so a
  check takes about 10 µs. WebView doesn't tell a request's type, so `RequestTypes` guesses it from `Sec-Fetch-Dest`,
  `Accept` and the extension; when it can't, type-specific rules only apply if they cover scripts or XHR.
- **Ad boxes:** a document-start script asks the app, over a web message listener (`capiAdblock`), for the hiding CSS of
  its frame's site and adds it as a `<style>`: EasyList's generic `##` rules (about 220 KB) plus the site's own,
  minus its `#@#` exceptions, in groups of 20 selectors so one selector Chromium doesn't know only drops its group.
- **Not supported** (filters skipped): scriptlets (`+js`), extended CSS (`#?#`, `:has-text`…), `$redirect`, `$csp`,
  `$removeparam`, popup filters. `$document`, `$elemhide` and `$generichide` exceptions are honoured.
- **Off switches:** a phone setting turns blocking off, and a site that breaks can be allowed ("Allow ads on <site open in
  the car>"); sites count by registrable domain (`m.nieuwsblad.be` → `nieuwsblad.be`). Pages on affected sites reload.
- **Debugging:** `adb shell setprop log.tag.CapiAdblock DEBUG` logs every blocked URL; `FilterSet.blockingFilter` says
  which filter blocked it.
