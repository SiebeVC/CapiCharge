# CapiCharge

Android Auto web browser, installed as a sideloaded APK (no Play Store, no root). The current code is still the
EV-charging skeleton that phase P1 replaces.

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

## Build and test

- `./gradlew assembleDebug` builds; `./gradlew test` runs the unit tests.
- Needs JDK 17+. The `java` on PATH may be too old; use Android Studio's JDK:
  `JAVA_HOME="/c/Program Files/Android/Android Studio/jbr"`.
- A project hook (`.claude/hooks/test-before-push.js`) runs `gradlew test` before every `git push` and blocks the push
  if any test fails. Fix the tests; don't bypass the hook.

## Product decisions (don't revisit without asking)

- No driving lock: no speed monitoring, no passenger mode (ADR-7).
- Session = open tabs + logins. No browsing history.
- Text input: car keyboard (`SearchTemplate`) and phone "Send to car".
- The app name stays CapiCharge.
