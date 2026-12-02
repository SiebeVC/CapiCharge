# 11. Risks and Technical Debt

## 11.1 Risks

| ID | Risk | Probability | Impact | Mitigation |
|----|------|-------------|--------|------------|
| R1 | Google removes or restricts **Unknown sources** in Android Auto developer settings. | Low–medium | Critical: the app stops appearing in the car. | Follow Android Auto release notes. No workaround without Play Store or root; accept this risk. |
| R2 | A `WebView` on a `VirtualDisplay` backed by the car surface renders badly or not at all on some phones. | Medium | High | **Spike first** (see 11.3). Fallback: off-screen rendering to bitmaps drawn on the surface ([ADR-1](09-architecture-decisions.md#adr-1-render-web-content-through-a-virtualdisplay-on-the-navigation-surface), option 2). |
| R3 | Scroll/fling events only arrive in pan mode, and the host leaves pan mode on its own. | Medium | Medium: pages can't be scrolled. | Spike. Fallback: scroll buttons in the navbar. |
| R4 | The host locks the keyboard while driving, even with passenger mode on. | High | Low | Phone "Send to car" path ([ADR-6](09-architecture-decisions.md#adr-6-two-text-input-paths-car-keyboard-and-phone)). |
| R5 | Speed isn't reported by some head units. | Medium | Medium: content always locked. | Treated as moving; passenger mode unlocks it ([ADR-7](09-architecture-decisions.md#adr-7-driving-lock-with-an-opt-in-passenger-mode)). |
| R6 | Losing the release signing key. | Low | High: updates impossible without uninstalling (data loss). | Keep an offline backup of the keystore and its passwords. |
| R7 | Heavy pages (video, ads) drain the battery and heat up the phone in the car. | Medium | Medium | At most 3 live `WebView`s; pause inactive ones; pause media when locked. |
| R8 | Android Auto's input injection rules change so that synthetic `MotionEvent`s on the presentation stop working. | Low | High | Isolated in `InputDispatcher`; covered by an instrumented test on the DHU. |

## 11.2 Technical Debt

| ID | Debt | Plan |
|----|------|------|
| TD1 | The current code is an **EV-charging skeleton** (Charging category, `PlaceListMapTemplate`, sample stations). It doesn't match this architecture. | Replace it with the navigation-category browser skeleton (`car`, `browser`, `session`, `phone`, `update` packages). Keep the name CapiCharge and the Gradle setup. |
| TD2 | No automated tests or CI yet. | Add unit tests for `session` and `browser` logic, and the release workflow from [chapter 7](07-deployment-view.md). |

## 11.3 Recommended Spike (before building features)

Build a throw-away version that:

1. declares the navigation category, gets the surface and shows a `WebView` on a `VirtualDisplay` (R2);
2. handles `onClick` and, in pan mode, `onScroll` (R3);
3. reads the speed through `CarHardwareManager` (R5);
4. runs on the Desktop Head Unit **and** in a real car, installed as a sideloaded APK with Unknown sources (R1).

If any of these fail, revisit [ADR-1](09-architecture-decisions.md#adr-1-render-web-content-through-a-virtualdisplay-on-the-navigation-surface)
before writing more code.
