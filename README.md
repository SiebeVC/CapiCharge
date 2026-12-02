# CapiCharge

A web browser for the car screen through Android Auto, built on the
[Android for Cars App Library](https://developer.android.com/training/cars/apps). It's installed with adb
(no Play Store, no root). Architecture: [`docs/arc42/`](docs/arc42/), planning:
[`docs/planning.md`](docs/planning.md), design: [`docs/design/design/`](docs/design/design/README.md).

## Structure

```
app/src/main/java/be/capicharge/
├── CapiChargeApp.kt, AppGraph.kt   Application and shared dependencies
├── car/                            Android Auto: CarAppService, Session, screens (navigation category)
├── browser/                        Browser engine and car-screen UI (from P2)
├── session/                        Room database (tabs, pinned sites) and settings (DataStore)
├── phone/                          Phone companion screen (Compose)
└── ui/theme/                       Design tokens, fonts and CapiTheme
spike/                              Throw-away P0 spike, removed after P0.4
scripts/install-as-play.sh          Build and install a module on the phone with adb
```

## Build

```
./gradlew assembleDebug test
```

Needs JDK 17 or newer (the JDK that ships with Android Studio works) and SDK platform `android-37.2`.

## Test on the Desktop Head Unit (DHU)

1. Install on a phone as a Play Store app: `scripts/install-as-play.sh app` (needs USB debugging).
2. On the phone, open Android Auto settings, tap the version number 10 times to
   turn on developer mode. In **⋮ → Developer settings**, check **Unknown sources**
   (needed for apps not installed by the Play Store). Then choose
   **⋮ → Start head unit server**. Changing the phone's USB mode stops the server.
3. Forward the port and start the DHU:
   ```
   adb forward tcp:5277 tcp:5277
   %LOCALAPPDATA%\Android\Sdk\extras\google\auto\desktop-head-unit.exe
   ```
   (Install "Android Auto Desktop Head Unit Emulator" from the SDK Manager if it's missing.)
4. Accept the authorization prompt on the phone the first time, then open CapiCharge
   from the DHU's app launcher.

Debug builds accept any host. Release builds accept only the hosts in the
library's allowlist (see `BrowserCarAppService`).
