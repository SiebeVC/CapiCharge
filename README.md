# CapiCharge

A web browser for the car screen through Android Auto, built on the
[Android for Cars App Library](https://developer.android.com/training/cars/apps). It's installed with adb
(no Play Store, no root). Website: **[siebevc.github.io/CapiCharge](https://siebevc.github.io/CapiCharge/)**. Architecture: [`docs/arc42/`](docs/arc42/), planning:
[`docs/planning.md`](docs/planning.md), design: [`docs/design/design/`](docs/design/design/README.md).

## Install on your phone

CapiCharge isn't in the Play Store. You install it once from a PC with **adb** (Android's command-line tool); no root
needed. It takes about 10 minutes. You need an Android phone with Android Auto, a USB cable and a Windows, macOS or
Linux PC.

### 1. Get adb on the PC

Download the [SDK Platform-Tools](https://developer.android.com/tools/releases/platform-tools) for your PC and unzip
them, e.g. to `C:\platform-tools`. Open a terminal **in that folder** (on Windows: open the folder in Explorer, type
`cmd` in the address bar and press Enter). On macOS and Linux, type `./adb` instead of `adb` in the commands below.

### 2. Turn on USB debugging on the phone

1. Open *Settings → About phone → Software information* and tap *Build number* 7 times, until it says you're a
   developer. (On phones other than Samsung, *Build number* is directly under *About phone*.)
2. Open *Settings → Developer options* and turn on **USB debugging**.
3. Connect the phone to the PC with the USB cable. Tap **Allow** on the phone's "Allow USB debugging?" question
   (tick *Always allow from this computer*).
4. Check on the PC:
   ```
   adb devices
   ```
   The phone should be listed as `device`. If it says `unauthorized`, look for the question on the phone again.

### 3. Install CapiCharge

1. Download `capicharge-<version>.apk` from the [latest release](https://github.com/SiebeVC/CapiCharge/releases/latest)
   into the platform-tools folder.
2. Install it as if it came from the Play Store (replace `<version>`, e.g. `1.1.0`):
   ```
   adb install -r -i com.android.vending capicharge-<version>.apk
   ```
   It should end with `Success`.

Why not just open the APK on the phone? Android Auto only shows apps that came from the Play Store; `-i
com.android.vending` records the Play Store as the installer.

### 4. Allow CapiCharge in Android Auto

1. On the phone, open the Android Auto settings (*Settings → Connected devices → Android Auto*, or search for
   "Android Auto" in Settings).
2. Scroll down and tap **Version** 10 times, then confirm to turn on developer mode.
3. Tap **⋮** (top right) → **Developer settings** and check **Unknown sources**.

### 5. Connect to the car

Plug the phone into the car (or connect wirelessly). The setting applies from this connection on: CapiCharge appears in
the Android Auto app launcher. If it doesn't, add it in the launcher's *Customize launcher* (on the phone: Android Auto
settings → *Customize launcher*).

On the phone, open **CapiCharge** to pin sites, send addresses to the car and change settings (search engine, desktop
site, ad blocking). The phone screen also shows these steps under *Settings → Setup*.

### Updates

CapiCharge's phone screen tells you when a new release is out (it checks once a day). Download the new APK and run the
same `adb install -r -i com.android.vending …` command: it installs over the old version, so your tabs, pinned sites
and logins stay. Don't uninstall first; that deletes them.

### Your own build

Developers can build and install the debug version, **CapiCharge Dev** (`be.capicharge.debug`), next to a release with
`scripts/install-as-play.sh app` (see *Build* below). It's signed with a different key, so it can't update a release
install.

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
- **To release:** raise `capicharge.versionCode` and `capicharge.versionName` in `gradle.properties`, commit, then tag and push:
  ```
  git tag v0.2.0 && git push origin v0.2.0
  ```
  The `Release` workflow tests, builds and signs the app and publishes `capicharge-0.2.0.apk` with its SHA-256.
  The tag must match `capicharge.versionName`.
