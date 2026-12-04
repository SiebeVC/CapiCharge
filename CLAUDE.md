# CapiCharge

Android Auto web browser, installed with adb (no Play Store, no root). The `app` module is the browser; the
`spike` module is the throw-away P0 spike and is deleted once P0.4 is done.

- Architecture: arc42 in `docs/arc42/`. Decisions are in `docs/arc42/09-architecture-decisions.md`.
- Feature planning: `docs/planning.md`, phases P0–P7 with feature IDs like `P2.3`.

## Keep the planning up to date

Whenever work touches a feature in `docs/planning.md`, update the planning in the same commit:

- **Started** a feature: mark its ID 🚧 (e.g. `🚧 P2.3`).
- **Finished** a feature (its "Done when" check is met): mark its ID ✅. When all features of a phase are ✅, mark the
  phase ✅ in the overview table too.
- **Scope changed**: edit the feature's description, size, dependencies or "Done when" to match what was actually built.
- **New work** that isn't in the planning: add it as a new feature with the next free ID in the right phase.
- **Dropped work**: remove the feature, or move it to "Later" if it may come back.

Mention the feature IDs in the commit message. If a change also affects the architecture, update the matching arc42
chapter as well.

## Design: the app must look like this

All car-screen UI must look like the design in `docs/design/design/`. Read its `README.md` before building or changing
any screen.

- **Screens:** build *Home*, *Browsing* (nav rail, address pill, tab strip) and *Tab overview* as drawn. The *Driving lock*
  screen is only for the optional driving lock (ADR-7), without the read-aloud player until X.5. The README's platform note that Android Auto only allows
  templates doesn't apply: we draw on the navigation surface (ADR-1).
- **Theme:** use the colours, fonts (Space Grotesk, Inter, Newsreader), radii, sizes and spacing from `tokens.json` /
  `Theme.kt`. Never hard-code a colour or size that has a token. Dark is the default; light follows the car's day mode.
- **Toolkit:** Jetpack Compose (ADR-8). Copy `Theme.kt` into package `be.capicharge.ui.theme` (module `ui`, shared by
  the app and CapiCharge Installer). `tokens.json` stays the
  source of truth; change it first when the design changes.
- **Sizes:** touch targets at least 64 dp. Site icons fall back to a letter monogram on a pastel tile.
- **Logo:** the app icon is the design's adaptive icon from `app-icon/android/res/` (copied into `app/src/main/res`);
  the header mark is `logo/capicharge-logo-256.png` (`drawable-nodpi/ic_capicharge_logo.png`). The SVG sources in
  `logo/source/` use blur filters, so they can't be vector drawables: re-export the PNGs when the logo changes.
  Own builds (CapiCharge Dev) get the Dev variants in `app/src/debug/res`: the adaptive icon is made from
  `app-icon/dev-icon-1024.png` (scaled into the middle 72 of 108 dp, background `#181A26`), the header mark from
  `logo/capicharge-logo-dev.png`.
- Parts of the design that belong to extras (reader view, read aloud, private tabs, voice, history, send to phone) are
  only built in phase X of the planning.

## Build and test

- `./gradlew assembleDebug` builds; `./gradlew test` runs the unit tests. CI (`.github/workflows/ci.yml`) runs both on
  every push.
- compileSdk is 37.2 (current AndroidX/Compose need it); install `platforms;android-37.2` with the SDK manager.
- Needs JDK 17+. The `java` on PATH may be too old; use Android Studio's JDK:
  `JAVA_HOME="/c/Program Files/Android/Android Studio/jbr"`.
- **Installing on the phone:** always use `scripts/install-as-play.sh <module>` (e.g. `app`, `spike`). For the app it
  pushes the Dev APK to CapiCharge Installer (P6.9; installed with adb first if missing), which hands it to Android's own
  package installer with the Play Store as installer, so the MG4 keeps showing the app; confirm on the phone if asked.
  `--adb` installs with `adb install -i com.android.vending` instead: no confirmation, but the car hides the app until
  the next install through the installer (fine for the DHU, which doesn't check). Never use `./gradlew installDebug`
  or a plain `adb install` for the app. Android Auto 18.1 still denies apps from unknown sources unless its developer
  setting *Unknown sources* is on (ADR-4); the setting applies from the next car/DHU connection.
- A project hook (`.claude/hooks/test-before-push.js`) runs `gradlew test` before every `git push` and blocks the push
  if any test fails. Fix the tests; don't bypass the hook.

## Product decisions (don't revisit without asking)

- Driving lock is optional and off by default; speed from the car, phone GPS as fallback; no passenger mode (ADR-7, X.11).
- Session = open tabs + logins. No browsing history in v1.0 (history is extra X.8, which updates ADR-3 when built).
- The design's extras (reader view, read aloud, private tabs, voice, history, send to phone) come after v1.0.
- Text input: car keyboard (`SearchTemplate`) and phone "Send to car".
- The app name stays CapiCharge.
