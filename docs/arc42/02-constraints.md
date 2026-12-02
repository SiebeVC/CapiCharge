# 2. Constraints

## 2.1 Technical Constraints

| Constraint | Consequence |
|------------|-------------|
| **No root** | No screen mirroring hacks, no patching Android Auto, no system-app privileges. Only public APIs. |
| **Not on the Play Store** | Android Auto hides apps that weren't really installed by the Play Store. Recording the Play Store as installer with `adb install -i com.android.vending` isn't enough: Android Auto 18.1 also sees that adb started the install and denies the app. So Android Auto's developer setting *Unknown sources* must be on (once per phone). Installs need a PC with adb and USB debugging on the phone. |
| **Android for Cars App Library** | The only supported way to put a third-party UI on Android Auto. UI is built from host-rendered *templates*. Arbitrary views (including `WebView`) aren't allowed in templates. |
| **Category rules** | The *Browser* category doesn't exist. Only **navigation** apps (`androidx.car.app.category.NAVIGATION`) get a drawable `Surface`, via `AppManager.setSurfaceCallback`. We have to use that category to draw web content. |
| **Touch input on the surface** | Delivered through `SurfaceCallback` (`onClick` from Car API level 5; `onScroll`, `onFling`, `onScale` from level 2). Scrolling is only delivered in *pan mode*. |
| **Text input** | Only the host keyboard via `SearchTemplate`. The host may lock it while the car is moving. |
| **Template limits** | The action strip holds at most 4 actions, and screen-stack depth is limited. Rich UI (nav rail, pinned sites, tabs) has to be drawn on the surface ourselves. |
| **Platform** | Kotlin 2.2 (bundled with AGP 9.4), minSdk 26, targetSdk 36, compileSdk 37.2 (required by current AndroidX/Compose), Car App Library 1.7, Jetpack Compose, Room 2.8 with KSP, Gradle 9. |

## 2.2 Organisational Constraints

| Constraint | Consequence |
|------------|-------------|
| Single developer, hobby project | Prefer simple, well-known libraries (Room, AndroidX). No backend. |
| Installation through adb | Every install and update needs the phone on a PC. Release APKs are kept on GitHub Releases; the signing key is kept outside the repository (CI secret). |

## 2.3 Conventions

- Architecture documentation: arc42 in `docs/arc42/`, diagrams in Mermaid.
- Code: Kotlin official style. Package `be.capicharge`.
