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

## Install on your phone

No Play Store and no root: you build CapiCharge on a PC and install it with
[adb](https://developer.android.com/tools/releases/platform-tools).

1. **Turn on USB debugging.** On the phone, open *Settings → About phone → Software information* and tap
   *Build number* 7 times. Then turn on *Settings → Developer options → USB debugging*.
2. **Connect the phone to the PC** with a USB cable and allow the "Allow USB debugging?" prompt on the phone.
   `adb devices` should list it as `device`.
3. **Build and install:**
   ```
   scripts/install-as-play.sh app
   ```
   The script installs the app with the Play Store recorded as installer and prints `installer=com.android.vending`.
   Use it for updates too: it installs over the old version, so your tabs, pinned sites and logins stay.
4. **Allow the app in Android Auto.** Open the Android Auto settings on the phone, tap *Version* 10 times to turn on
   developer mode, then choose *⋮ → Developer settings* and check **Unknown sources**. Android Auto hides apps that
   didn't come from the Play Store without this, even with the Play Store recorded as installer.
5. **Connect to the car.** The setting applies from the next connection. CapiCharge then shows up in the Android Auto
   app launcher; if not, add it under *Customize launcher*.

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
