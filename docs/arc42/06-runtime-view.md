# 6. Runtime View

## 6.1 Connecting to the car and restoring the session

```mermaid
sequenceDiagram
    participant AA as Android Auto
    participant S as BrowserSession
    participant B as BrowserScreen / SurfaceBridge
    participant H as BrowserHost
    participant R as TabRepository

    participant T as TabController

    Note over T,R: At app start, AppGraph creates the TabController,<br/>which loads the tabs and the active tab from tabs.db.
    T->>R: load()
    AA->>S: bind CarAppService, onCreateScreen()
    S-->>AA: BrowserScreen (NavigationTemplate)
    AA->>B: onSurfaceAvailable(surface, w, h, dpi)
    B->>H: attach(surface, w, h, dpi)
    H->>H: createVirtualDisplay + show Presentation
    H->>T: attach(presentation context)
    T->>T: WebView for the active tab: loadUrl(tab.url), then restore scroll
    Note over H: Cookies and site storage come from the WebView profile,<br/>so the user is still logged in.
```

If the process was still running, the `TabController` still has all tabs in memory (with their back/forward history),
so the car shows them right away. Other tabs get their `WebView` when they're shown.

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

1. Android Auto calls `onSurfaceDestroyed`. `BrowserHost` dismisses the `Presentation` and releases the
   `VirtualDisplay`. `TabController` keeps each live tab's scroll position and history in memory, destroys its `WebView`
   and saves the tab list to `tabs.db`.
2. `Session` `ON_STOP` → `CookieManager.flush()`, and the tab list is written to Room once more.

## 6.7 Switching tabs and opening new windows

1. The **Tabs** button at the bottom of the nav rail (or the tab counter on Home) opens the tab overview. Tapping a card
   or a chip in the tab strip makes that tab active: the old tab captures its preview, pauses its media and its
   `WebView`; the new tab gets a `WebView` if it has none (dropping the least recently shown one beyond 3) and resumes.
2. A tap on a `target=_blank` link or a `window.open()` call after a tap reaches `WebChromeClient.onCreateWindow`.
   `TabController` inserts a new tab right after the opener, gives it a fresh `WebView` and hands that to the page, so
   `window.opener` keeps working (sign-in popups). Without a tap the page can't open windows. When the page calls
   `window.close()`, the tab closes.
3. On the next connection, flow 6.1 restores everything.
