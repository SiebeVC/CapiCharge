# 6. Runtime View

## 6.1 Connecting to the car and restoring the session

```mermaid
sequenceDiagram
    participant AA as Android Auto
    participant S as BrowserSession
    participant B as BrowserScreen / SurfaceBridge
    participant H as BrowserHost
    participant R as TabRepository

    AA->>S: bind CarAppService, onCreateScreen()
    S->>R: load tabs, active tab
    S-->>AA: BrowserScreen (NavigationTemplate)
    AA->>B: onSurfaceAvailable(surface, w, h, dpi)
    B->>H: attach(surface, w, h, dpi)
    H->>H: createVirtualDisplay + show Presentation
    H->>R: activeTab
    H->>H: WebView.loadUrl(tab.url), restore scroll
    Note over H: Cookies and site storage come from the WebView profile,<br/>so the user is still logged in.
```

## 6.2 Tapping a navbar shortcut

```mermaid
sequenceDiagram
    participant AA as Android Auto
    participant B as SurfaceBridge
    participant D as InputDispatcher
    participant N as NavbarView
    participant T as TabController
    participant R as TabRepository

    AA->>B: onClick(x, y)
    B->>D: Tap(x, y)
    D->>N: ACTION_DOWN / ACTION_UP at (x, y)
    N->>T: open(shortcut.url)
    T->>T: WebView.loadUrl()
    T->>R: update(tabId, url, title) when the page finishes loading
```

## 6.3 Adding the current page as a shortcut

1. The driver taps **Add shortcut** in the template action strip.
2. `BrowserScreen` reads the active tab's URL and title and calls `ShortcutRepository.add()`.
3. The `shortcuts` flow emits. `NavbarView` re-renders with the new button.
4. Renaming, reordering and deleting are done in the phone companion screen.

## 6.4 Entering text with the car keyboard

1. **Address bar:** the driver taps **Address** in the action strip.
   **Web form:** the page focuses a text field. A small injected script reports the focus to `TextInputBroker`.
2. `TextEntryScreen` (`SearchTemplate`) is pushed. The host shows its keyboard. The host may lock the keyboard while driving.
3. On submit, `TextInputBroker` delivers the text:
   - address bar: a URL is loaded directly; anything else goes to the search engine;
   - web field: the text is set on the focused element through `evaluateJavascript` and an `input` event is fired.
4. The screen is popped.

## 6.5 Sending text from the phone

```mermaid
sequenceDiagram
    participant P as Phone companion
    participant TI as TextInputBroker
    participant T as TabController

    P->>TI: send("https://example.com") or send("my text")
    alt a web text field is focused
        TI->>T: fill the focused field
    else nothing focused
        TI->>T: treat as address: load URL or search
    end
```

The phone screen shows the current target ("Address bar" or "Field on example.com") so the user knows where the text will go.

## 6.6 Driving lock

1. `DrivingStateMonitor` emits `Moving` (or `Unknown`).
2. `ContentLock` checks `passengerMode`. If it's off, `locked` becomes `true`.
3. `BrowserPresentation` shows the "Locked while driving" overlay over the `WebView` and pauses media (`WebView.onPause()`).
   Taps on the page and navbar shortcuts are ignored.
4. When the car is `Parked` again, or passenger mode is turned on, the overlay goes away and `WebView.onResume()` is called.

## 6.7 Disconnecting

1. Android Auto calls `onSurfaceDestroyed`. `BrowserHost` saves the current URL and scroll position, releases the `VirtualDisplay`
   and dismisses the `Presentation`.
2. `Session` `ON_STOP` → `CookieManager.flush()`, and the tab state is written to Room.
3. On the next connection, flow 6.1 restores everything.
