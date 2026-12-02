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

## 6.2 Tapping a pinned site

```mermaid
sequenceDiagram
    participant AA as Android Auto
    participant B as SurfaceBridge
    participant D as InputDispatcher
    participant N as HomeScreen
    participant T as TabController
    participant R as TabRepository

    AA->>B: onClick(x, y)
    B->>D: Tap(x, y)
    D->>N: ACTION_DOWN / ACTION_UP at (x, y)
    N->>T: open(shortcut.url)
    T->>T: WebView.loadUrl()
    T->>R: update(tabId, url, title) when the page finishes loading
```

## 6.3 Pinning the current page

1. The driver taps the **pin toggle** in the address pill.
2. `NavRail` reads the active tab's URL and title and calls `ShortcutRepository.add()`.
3. The `shortcuts` flow emits. The Home grid and the tab overview's pinned chips re-render with the new site.
4. Renaming, reordering and deleting are done in the phone companion screen.

## 6.4 Entering text with the car keyboard

1. **Address bar:** the driver taps the address pill or the Home search bar.
   **Web form:** the driver taps a text field. The injected field script reports the tap to `TextInputBroker`. A field
   the page focuses on its own (autofocus) only becomes the target; it doesn't open the keyboard.
2. `TextEntryScreen` (`SearchTemplate`) is pushed. The host shows its keyboard. The address starts empty and lists
   matching pinned sites; a web field starts with its current text (empty for passwords). At the same time the phone
   shows a "Type for the car" notification (6.5).
3. On Search, `TextInputBroker` delivers the text:
   - address bar: an address is loaded directly; anything else goes to the search engine;
   - web field: the field script sets the value with the native setter and fires `input` and `change`. If the form
     has another text field after it, that field gets focus and the keyboard opens again for it (like Next on a phone
     keyboard); otherwise the app presses a real Enter key, so the page submits.
4. The screen is popped. It also closes when the text arrives from the phone instead.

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

The phone screen shows the current target ("Address or search", or the field's label) so the user knows where the
text will go. While the car waits for text, the phone also shows a "Type for the car" notification: its inline reply
field opens the phone keyboard without unlocking into the app, and the reply goes through the same `send`. If the app
is open, its "Send to car" field takes focus instead.

## 6.6 Disconnecting

1. Android Auto calls `onSurfaceDestroyed`. `BrowserHost` saves the current URL and scroll position, releases the `VirtualDisplay`
   and dismisses the `Presentation`.
2. `Session` `ON_STOP` → `CookieManager.flush()`, and the tab state is written to Room.
3. On the next connection, flow 6.1 restores everything.
