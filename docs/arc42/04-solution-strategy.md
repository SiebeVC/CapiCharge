# 4. Solution Strategy

| Goal / constraint | Approach | Details |
|-------------------|----------|---------|
| Show web pages on Android Auto without root | Register as a **navigation app**, take the car **`Surface`**, create a **`VirtualDisplay`** on it and show a **`Presentation`** that hosts our Compose UI and the `WebView`. | [ADR-1](09-architecture-decisions.md#adr-1-render-web-content-through-a-virtualdisplay-on-the-navigation-surface), [§8.1](08-crosscutting-concepts.md#81-rendering-pipeline) |
| Interaction on the car screen | Translate `SurfaceCallback` events (click, scroll, fling, scale) into `MotionEvent`s and scroll calls on the `Presentation`'s content. | [§8.2](08-crosscutting-concepts.md#83-input-handling) |
| The look of the design, with unlimited pinned sites | Draw the design's screens (Home, Browsing, Tab overview) ourselves inside the `Presentation` with Jetpack Compose, not with template action strips (max 4 actions). | [ADR-2](09-architecture-decisions.md#adr-2-draw-the-browser-ui-on-the-surface-following-the-design), [ADR-8](09-architecture-decisions.md#adr-8-jetpack-compose-and-the-capicharge-design-for-the-car-screen-ui) |
| Typing URLs and filling in web forms | The car keyboard via `SearchTemplate`, **and** "Send to car" from the phone companion screen. Both feed the same `TextInputBroker`. | [ADR-6](09-architecture-decisions.md#adr-6-two-text-input-paths-car-keyboard-and-phone), [§8.2](08-crosscutting-concepts.md#83-input-handling) |
| Stored sessions (tabs + logins) | **Room** database for tabs and shortcuts, written on every page load. `WebView`'s own profile (cookies, localStorage, IndexedDB) keeps logins. No history. | [ADR-3](09-architecture-decisions.md#adr-3-room-for-tabs-and-shortcuts), [§8.3](08-crosscutting-concepts.md#84-persistence) |
| Installing without the Play Store | Signed release APK built by GitHub Actions and kept on GitHub Releases. Installed with `adb install -i com.android.vending` (`scripts/install-as-play.sh`), plus Android Auto *Unknown sources* turned on once. | [ADR-4](09-architecture-decisions.md#adr-4-install-with-adb-as-if-from-the-play-store), [chapter 7](07-deployment-view.md) |
| No driving lock | Web content is always available. CapiCharge doesn't read the car's speed. Only Android Auto's own restrictions (such as a locked keyboard) apply. | [ADR-7](09-architecture-decisions.md#adr-7-no-driving-lock), [§8.4](08-crosscutting-concepts.md#85-driving-behaviour) |
| Fragile host behaviour | Isolate everything Android Auto-specific in the `car` package behind small interfaces. The browser engine doesn't know about Android Auto. | [chapter 5](05-building-block-view.md) |

Technology choices: Kotlin, Coroutines + Flow, Jetpack Compose, Room, Jetpack DataStore (settings), Android System WebView,
AndroidX Car App Library 1.7. No third-party browser engine (see [ADR-5](09-architecture-decisions.md#adr-5-use-android-system-webview)).
