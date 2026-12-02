# 11. Risks and Technical Debt

## 11.1 Risks

| ID | Risk | Probability | Impact | Mitigation |
|----|------|-------------|--------|------------|
| R1 | Google removes or restricts **Unknown sources** in Android Auto. Since the P0 spike showed that adb installs are denied without it, CapiCharge depends on this setting ([ADR-4](09-architecture-decisions.md#adr-4-install-with-adb-as-if-from-the-play-store)). | Low–medium | Critical: the app stops appearing in the car. | Follow Android Auto release notes. No workaround without a Play Store listing (for example a private Play Console testing track) or root. |
| R2 | A `WebView` on a `VirtualDisplay` backed by the car surface renders badly or not at all on some phones. | Low (P0: works on a Galaxy S25 with the DHU) | High | **Spike first** (see 11.3). Fallback: off-screen rendering to bitmaps drawn on the surface ([ADR-1](09-architecture-decisions.md#adr-1-render-web-content-through-a-virtualdisplay-on-the-navigation-surface), option 2). |
| R3 | Scroll/fling events only arrive in pan mode, and the host leaves pan mode on its own. | Low (P0: scroll arrived without pan mode) | Medium: pages can't be scrolled. | Keep `Action.PAN` as a fallback; scroll buttons in the nav rail as a last resort. |
| R4 | The host locks the keyboard while driving. | High | Low | Phone "Send to car" path ([ADR-6](09-architecture-decisions.md#adr-6-two-text-input-paths-car-keyboard-and-phone)). |
| R5 | Losing the release signing key. | Low | High: updates impossible without uninstalling (data loss). | Keep an offline backup of the keystore and its passwords. |
| R6 | Heavy pages (video, ads) drain the battery and heat up the phone in the car. | Medium | Medium | At most 3 live `WebView`s; pause inactive ones. |
| R7 | Android Auto's input injection rules change so that synthetic `MotionEvent`s on the presentation stop working. | Low | High | Isolated in `InputDispatcher`; covered by an instrumented test on the DHU. |

## 11.2 Technical Debt

| ID | Debt | Plan |
|----|------|------|
| TD1 | The current code is an **EV-charging skeleton** (Charging category, `PlaceListMapTemplate`, sample stations). It doesn't match this architecture. | Replace it with the navigation-category browser skeleton (`car`, `browser`, `session`, `phone`, `update` packages). Keep the name CapiCharge and the Gradle setup. |
| TD2 | No automated tests or CI yet. | Add unit tests for `session` and `browser` logic, and the release workflow from [chapter 7](07-deployment-view.md). |

## 11.3 Recommended Spike (before building features)

Build a throw-away version that:

1. declares the navigation category, gets the surface and shows a `WebView` on a `VirtualDisplay` (R2);
2. handles `onClick` and, in pan mode, `onScroll` (R3);
3. runs on the Desktop Head Unit **and** in a real car, installed with `scripts/install-as-play.sh spike` (installer = Play Store) and **without** Unknown sources (R1).

If any of these fail, revisit [ADR-1](09-architecture-decisions.md#adr-1-render-web-content-through-a-virtualdisplay-on-the-navigation-surface)
before writing more code.

### Spike results (2026-12-02, Samsung Galaxy S25, Android Auto 18.1, Desktop Head Unit 2.0)

| Question | Result |
|----------|--------|
| Surface for a navigation app (P0.1) | ✅ 800 × 400 at 160 dpi, Car API level 8 |
| `WebView` on a `VirtualDisplay` (P0.2, R2) | ✅ Wikipedia rendered and stayed responsive |
| Tap and scroll (P0.3, R3) | ✅ Taps open links; scroll events arrive even without pan mode |
| Keyboard on a focused web field | ❌ As expected: the phone keyboard can't show on the virtual display. Handled in P4 (car keyboard + phone) |
| Installed via adb as Play Store (R1) | ⚠️ Denied by Android Auto until *Unknown sources* is on (ADR-4) |
| Real car (P0.4) | Open |
