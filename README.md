# CapiCharge

A web browser for the car screen through Android Auto, built on the
[Android for Cars App Library](https://developer.android.com/training/cars/apps). It's installed with its own
installer app, CapiCharge Installer (no Play Store, no root, no PC). Website: **[siebevc.github.io/CapiCharge](https://siebevc.github.io/CapiCharge/)**. Architecture: [`docs/arc42/`](docs/arc42/), planning:
[`docs/planning.md`](docs/planning.md), design: [`docs/design/design/`](docs/design/design/README.md).

## Install on your phone

CapiCharge isn't in the Play Store, and Android Auto only shows apps that came from there. **CapiCharge Installer**
solves that: it installs CapiCharge through Android's own installer with the Play Store recorded as installer, the way
KingInstaller does. You only need the phone; no root, no PC. It takes about 5 minutes.

### 1. Install CapiCharge Installer

1. On the phone, open the [latest release](https://github.com/SiebeVC/CapiCharge/releases/latest) and download
   `capicharge-installer-<version>.apk`.
2. Open the downloaded file. Android asks whether your browser (or Files app) may install apps: allow it, go back and
   tap **Install**. If Play Protect warns about an unknown app, choose *More details → Install anyway*.

### 2. Install CapiCharge with it

1. Open **CapiCharge Installer**. The first time, Android asks whether it may install apps: turn on *Allow from this
   source* and go back.
2. Tap **Install** at the latest version and confirm Android's question. CapiCharge Installer downloads the APK from
   GitHub, checks it's signed with CapiCharge's key and installs it.
3. Under *On this phone* it should now say **Shows in Android Auto**.

### 3. Allow CapiCharge in Android Auto

1. On the phone, open the Android Auto settings (*Settings → Connected devices → Android Auto*, or search for
   "Android Auto" in Settings).
2. Scroll down and tap **Version** 10 times, then confirm to turn on developer mode.
3. Tap **⋮** (top right) → **Developer settings** and check **Unknown sources**.

### 4. Connect to the car

Plug the phone into the car (or connect wirelessly). From this connection on, CapiCharge appears in the Android Auto app
launcher. If it doesn't, add it in the launcher's *Customize launcher* (on the phone: Android Auto settings →
*Customize launcher*).

On the phone, open **CapiCharge** to pin sites, send addresses to the car and change settings (search engine, desktop
site, ad blocking). The phone screen also shows these steps under *Settings → Setup*.

### Updates

CapiCharge's phone screen tells you when a new release is out (it checks once a day). Tap **Open CapiCharge Installer**
and then **Update to …**: it installs over the old version, so your tabs, pinned sites and logins stay. Don't uninstall
first; that deletes them.

If CapiCharge is installed but hidden in the car (for example because it was installed with adb), CapiCharge Installer
shows **Make visible in Android Auto**: that reinstalls the same version the right way, keeping your data.

### With a PC instead

You can also install CapiCharge Installer from a PC with [adb](https://developer.android.com/tools/releases/platform-tools)
and USB debugging on: `adb install capicharge-installer-<version>.apk`. Don't install CapiCharge itself with adb: even
with `-i com.android.vending`, Android records that adb started the install and Android Auto hides the app.

### Your own build

Developers can build and install the debug version, **CapiCharge Dev** (`be.capicharge.debug`), next to a release with
`scripts/install-as-play.sh app` (see *Build* below). The script pushes the APK to CapiCharge Installer (installing a
Dev build of the installer first if needed) and has it do the install. It's signed with a different key, so it can't
update a release install.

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
└── ui/                             Site icons
ui/                                 Shared library: theme (tokens, fonts, CapiTheme), wordmark, phone building blocks
installer/                          CapiCharge Installer: installs CapiCharge so Android Auto shows it (P6.9)
spike/                              Throw-away P0 spike, removed after P0.4
scripts/install-as-play.sh          Build a module and install it on the phone (the app through CapiCharge Installer)
scripts/create-release-keystore.sh  Create the release signing key (once)
```

## Build

```
./gradlew assembleDebug test
```

Needs JDK 17 or newer (the JDK that ships with Android Studio works) and SDK platform `android-37.2`.

## Test on the Desktop Head Unit (DHU)

1. Install on a phone: `scripts/install-as-play.sh app` (needs USB debugging; `--adb` skips the installer, which is
   fine for the DHU because it doesn't check the installer). Own builds are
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
  The `Release` workflow tests, builds and signs the app and CapiCharge Installer and publishes `capicharge-0.2.0.apk`
  and `capicharge-installer-0.2.0.apk`, each with its SHA-256.
  The tag must match `capicharge.versionName`.
