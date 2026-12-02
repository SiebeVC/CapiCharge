# 8. Crosscutting Concepts

## 8.1 Rendering Pipeline

Android Auto doesn't let third-party apps show arbitrary views. Navigation apps, however, receive a `Surface` to draw a map
on. CapiCharge draws a browser on it instead:

```mermaid
flowchart LR
    SC["SurfaceCallback.onSurfaceAvailable<br/>(Surface, width, height, dpi)"]
    VD["DisplayManager.createVirtualDisplay<br/>(OWN_CONTENT_ONLY)"]
    P["Presentation on the virtual display"]
    V["NavbarView + WebView + lock overlay"]
    SC --> VD --> P --> V
```

- The virtual display uses the surface's size and density, so pages lay out for the car screen, not the phone.
- `onStableAreaChanged` gives the area not covered by template chrome (action strips). The navbar and page are padded to
  stay inside it.
- `onSurfaceDestroyed` releases the virtual display. Tabs aren't lost: they're restored from `session`.
- A private virtual display that shows only our own content needs no special permission.
- The manifest declares the navigation category and the `androidx.car.app.NAVIGATION_TEMPLATES` and
  `androidx.car.app.ACCESS_SURFACE` permissions.

## 8.2 Input Handling

### Touch

| Car event (`SurfaceCallback`) | Car API level | Mapped to |
|-------------------------------|---------------|-----------|
| `onClick(x, y)` | 5 | `ACTION_DOWN` + `ACTION_UP` at (x, y) |
| `onScroll(dx, dy)` | 2, pan mode only | `WebView.scrollBy(dx, dy)` |
| `onFling(vx, vy)` | 2, pan mode only | `WebView.flingScroll(-vx, -vy)` |
| `onScale(fx, fy, factor)` | 2 | `WebView.zoomBy(factor)` |

- The manifest sets `androidx.car.app.minCarApiLevel = 5` so `onClick` is always available.
- Scroll and fling are only delivered in **pan mode**. `BrowserScreen` adds `Action.PAN` to the map action strip and keeps the
  app in pan mode while a page is shown.
- Coordinates arrive in surface pixels, the same as the virtual display, so only the stable-area offset has to be applied.
- Rotary controllers and touchpads (head units without a touchscreen) aren't supported in version 1.

### Text

Two input paths, one broker (`TextInputBroker`):

| Path | Used for | Limits |
|------|----------|--------|
| Car keyboard (`SearchTemplate`) | Address bar, focused web text fields | The host may lock the keyboard while driving. Plain text only. |
| Phone companion "Send to car" | Same targets | Needs the phone in hand, so effectively for passengers or while parked. |

- An injected script (`focusin` / `focusout` listeners) tells the broker when a web text field gets focus.
- Text is written into the field with `evaluateJavascript`, followed by `input` and `change` events, so web frameworks notice.
- Password fields work the same way. The text is never logged or stored by CapiCharge.

## 8.3 Persistence

"Session" means **open tabs + logins**. Browsing history isn't stored.

| Data | Store | When written |
|------|-------|--------------|
| Tabs (id, URL, title, position, active, scroll Y) | Room `TabEntity` | `onPageFinished`, tab switch, `onSurfaceDestroyed`, `Session` `ON_STOP` |
| Shortcuts (id, label, URL, position, favicon path) | Room `ShortcutEntity` | Every edit |
| Settings (passenger mode, search engine, home page) | DataStore Preferences | Every change |
| Cookies (logins) | WebView `CookieManager` | WebView's own storage. `flush()` on `ON_STOP` and after each page load |
| localStorage, IndexedDB, cache | WebView profile in the app data dir | Managed by WebView |
| Favicons | `filesDir/favicons/` | When a shortcut is added |

- `WebView.saveState()` bundles aren't persisted to disk (not stable across WebView versions). Restoring a tab reloads its
  URL and scroll position. The back/forward list inside a tab isn't kept across restarts.
- Android backup includes shortcuts and settings but excludes tabs and the WebView profile, so logins stay on the device.
- A "Clear browsing data" action on the phone screen wipes tabs, cookies and site storage.

## 8.4 Driving Safety

- `DrivingStateMonitor` uses `CarHardwareManager.carInfo` speed (requires the `com.google.android.gms.permission.CAR_SPEED`
  permission). Speed above 0 means `Moving`. If the head unit doesn't report speed, the state is `Unknown`.
- `ContentLock`: `locked = (state != Parked) && !passengerMode`.
- While locked: web content covered, media paused, page taps and navbar shortcuts ignored. Template actions (Tabs, Address)
  stay available, but the host may restrict them on its own.
- **Passenger mode** is a setting on the phone screen only (not on the car screen), off by default. Turning it on shows a
  confirmation that it's meant for passengers. It stays on until turned off.

## 8.5 Error Handling

- Page load errors show a simple error page with a Retry button.
- If the WebView renderer crashes (`onRenderProcessGone`), destroy and recreate that tab's `WebView` from its stored URL.
- If the host never provides a surface, `BrowserScreen` shows a `MessageTemplate` explaining the required Android Auto
  developer settings.

## 8.6 Security and Privacy

- HTTPS preferred: typed addresses without a scheme get `https://`. `http://` pages show a "Not secure" mark in the navbar.
- JavaScript is enabled. File access, content access and `addJavascriptInterface` are disabled. The focus-tracking script talks
  back via `WebMessagePort`, not a JavaScript interface.
- Release host validator: only Google's Android Auto hosts (`hosts_allowlist_sample`) may bind the service.
- Nothing is sent anywhere except the websites visited and the GitHub update check.
