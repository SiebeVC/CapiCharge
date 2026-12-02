# 4. Solution Strategy

| Goal / constraint | Approach | Details |
|-------------------|----------|---------|
| Show web pages on Android Auto without root | Register as a **navigation app**, take the car **`Surface`**, create a **`VirtualDisplay`** on it and show a **`Presentation`** that hosts a `WebView` and our navbar. | [ADR-1](09-architecture-decisions.md#adr-1-render-web-content-through-a-virtualdisplay-on-the-navigation-surface), [§8.1](08-crosscutting-concepts.md#81-rendering-pipeline) |
| Interaction on the car screen | Translate `SurfaceCallback` events (click, scroll, fling, scale) into `MotionEvent`s and scroll calls on the `Presentation`'s views. | [§8.2](08-crosscutting-concepts.md#82-input-handling) |
| Navbar with unlimited shortcuts | Draw the navbar ourselves inside the `Presentation`, not with template action strips (max 4 actions). | [ADR-2](09-architecture-decisions.md#adr-2-draw-the-navbar-on-the-surface) |
| Typing URLs and filling in web forms | The car keyboard via `SearchTemplate`, **and** "Send to car" from the phone companion screen. Both feed the same `TextInputBroker`. | [ADR-6](09-architecture-decisions.md#adr-6-two-text-input-paths-car-keyboard-and-phone), [§8.2](08-crosscutting-concepts.md#82-input-handling) |
| Stored sessions (tabs + logins) | **Room** database for tabs and shortcuts, written on every page load. `WebView`'s own profile (cookies, localStorage, IndexedDB) keeps logins. No history. | [ADR-3](09-architecture-decisions.md#adr-3-room-for-tabs-and-shortcuts), [§8.3](08-crosscutting-concepts.md#83-persistence) |
| Sideloading | Signed release APK built by GitHub Actions on a tag and attached to a GitHub Release. Users turn on Android Auto *Unknown sources* once. | [ADR-4](09-architecture-decisions.md#adr-4-distribute-as-a-signed-apk-on-github-releases), [chapter 7](07-deployment-view.md) |
| Driving safety | Read the car's speed through `CarHardwareManager`. Cover web content while moving, unless the **passenger mode** setting is on. | [ADR-7](09-architecture-decisions.md#adr-7-driving-lock-with-an-opt-in-passenger-mode), [§8.4](08-crosscutting-concepts.md#84-driving-safety) |
| Fragile host behaviour | Isolate everything Android Auto-specific in the `car` package behind small interfaces. The browser engine doesn't know about Android Auto. | [chapter 5](05-building-block-view.md) |

Technology choices: Kotlin, Coroutines + Flow, Room, Jetpack DataStore (settings), Android System WebView,
AndroidX Car App Library 1.7. No third-party browser engine (see [ADR-5](09-architecture-decisions.md#adr-5-use-android-system-webview)).
