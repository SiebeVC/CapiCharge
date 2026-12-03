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
├── update/                         Daily check for a newer GitHub release
├── adblock/                        Ad and tracker blocking with EasyList / EasyPrivacy (lists in assets/adblock/)
└── ui/                             Site icons, wordmark; theme/: design tokens, fonts and CapiTheme
spike/                              Throw-away P0 spike, removed after P0.4
scripts/install-as-play.sh          Build and install a module on the phone with adb
scripts/create-release-keystore.sh  Create the release signing key (once)
```

## Build

```
./gradlew assembleDebug test
```

Needs JDK 17 or newer (the JDK that ships with Android Studio works) and SDK platform `android-37.2`.

## Install on your phone

No Play Store and no root, just a PC with [adb](https://developer.android.com/tools/releases/platform-tools).

1. **Turn on USB debugging.** On the phone, open *Settings → About phone → Software information* and tap
   *Build number* 7 times. Then turn on *Settings → Developer options → USB debugging*.
2. **Connect the phone to the PC** with a USB cable and allow the "Allow USB debugging?" prompt on the phone.
   `adb devices` should list it as `device`.
3. **Install CapiCharge as a Play Store app**, either a release or your own build:
   - **Release:** download `capicharge-<version>.apk` from [Releases](https://github.com/SiebeVC/CapiCharge/releases)
     and run
     ```
     adb install -r -i com.android.vending capicharge-<version>.apk
     ```
   - **Own build:** `scripts/install-as-play.sh app` builds the debug version and installs it the same way.

   Both record the Play Store as installer and install over an older version, so your tabs, pinned sites and logins
   stay. A release and an own build are signed with different keys, so you can't switch between them without
   uninstalling (which deletes that data).
4. **Allow the app in Android Auto.** Open the Android Auto settings on the phone, tap *Version* 10 times to turn on
   developer mode, then choose *⋮ → Developer settings* and check **Unknown sources**. Android Auto hides apps that
   didn't come from the Play Store without this, even with the Play Store recorded as installer.
5. **Connect to the car.** The setting applies from the next connection. CapiCharge then shows up in the Android Auto
   app launcher; if not, add it under *Customize launcher*.

**Updates:** CapiCharge's phone screen says when a new release is out (it checks once a day). Install it with the
same command. The phone screen also shows these steps under *Setup*.

## Test on the Desktop Head Unit (DHU)

1. Install on a phone as a Play Store app: `scripts/install-as-play.sh app` (needs USB debugging). Own builds are
   **CapiCharge Dev** (`be.capicharge.debug`, with the DEV icon), so they sit next to a release build.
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
library's allowlist (see `BrowserCarAppService`). Debug builds can also be driven from adb with
`DebugLoadReceiver` (open a URL, run JavaScript, replay scrolls), e.g.
`adb shell am broadcast -n be.capicharge.debug/be.capicharge.debug.DebugLoadReceiver --es url https://example.com`.
`adb shell setprop log.tag.CapiAdblock DEBUG` makes any build log the requests ad blocking blocks.

## Release

Releases are signed with one key that must never change (ADR-4, risk R5): an update signed with another key can
only be installed by uninstalling first, which deletes the user's tabs and logins.

- **The key** was created once with `scripts/create-release-keystore.sh` in `~/.capicharge/` (back that folder up
  in two places). `keystore.properties` points Gradle at it and is git-ignored, so `./gradlew assembleRelease`
  gives a signed APK on that PC.
- **GitHub Actions** signs with the repository secrets `CAPI_KEYSTORE_BASE64`, `CAPI_KEYSTORE_PASSWORD`,
  `CAPI_KEY_ALIAS` and `CAPI_KEY_PASSWORD` (already set; the password is in `~/.capicharge/BACKUP-README.txt`).
- **To release:** raise `versionCode` and `versionName` in `app/build.gradle.kts`, commit, then tag and push:
  ```
  git tag v0.2.0 && git push origin v0.2.0
  ```
  The `Release` workflow tests, builds and signs the app and publishes `capicharge-0.2.0.apk` with its SHA-256.
  The tag must match `versionName`.
