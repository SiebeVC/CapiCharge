# 7. Deployment View

## 7.1 Infrastructure

```mermaid
flowchart LR
    subgraph GitHub
        Repo[Repository]
        CI[GitHub Actions<br/>build + sign]
        Rel[GitHub Release<br/>capicharge-x.y.z.apk<br/>capicharge-installer-x.y.z.apk]
    end
    PC[PC with adb<br/>scripts/install-as-play.sh<br/>development only]
    subgraph Phone["Android phone (unrooted)"]
        INS[CapiCharge Installer]
        PI[Android package installer]
        APK[CapiCharge<br/>installer = com.android.vending]
        AA[Android Auto app<br/>developer mode + Unknown sources]
        WV[Android System WebView]
    end
    HU[Car head unit]

    Repo -- tag vX.Y.Z --> CI --> Rel
    Rel -- download installer once --> INS
    Rel -- download app --> INS
    Repo -- local build --> PC -- push Dev APK --> INS
    INS -- ACTION_INSTALL_PACKAGE, installer = Play Store --> PI --> APK
    APK --- WV
    APK <--> AA <--> HU
```

| Node | Artifact / configuration |
|------|--------------------------|
| GitHub Actions | Workflow `release.yml` on tag `v*`: checks the tag matches `capicharge.versionName` in `gradle.properties`, runs the unit tests, `./gradlew :app:assembleRelease :installer:assembleRelease` signed with the key from the repository secrets (`CAPI_KEYSTORE_BASE64`, `CAPI_KEYSTORE_PASSWORD`, `CAPI_KEY_ALIAS`, `CAPI_KEY_PASSWORD`), verifies the signature and publishes the Release. The repository is public, so the app's update check needs no token. |
| GitHub Release | `capicharge-<version>.apk` and `capicharge-installer-<version>.apk` (CapiCharge Installer, P6.9), each with its SHA-256 checksum. Both are signed with the release key. |
| PC | Development only: Android SDK platform-tools (adb). `scripts/install-as-play.sh` pushes debug builds to CapiCharge Installer. |
| Phone | CapiCharge Installer, allowed to install apps. CapiCharge installed by it: initiated by Android's package installer, the Play Store recorded as installer. Android System WebView kept up to date by system updates. |
| Android Auto app | Developer mode on and **Unknown sources** checked. Android Auto 18.1 denies adb-installed apps even when the Play Store is recorded as installer (tested 2026-12-02); the MG4 needed the install through Android's package installer as well (ADR-4). |
| Head unit | No configuration. Any Android Auto head unit with a touchscreen, wired or wireless. |

## 7.2 One-time Phone Setup (no root, no PC)

1. **Install CapiCharge Installer:** download `capicharge-installer-<version>.apk` from the latest release on the phone
   and open it (allow the browser to install apps). With a PC, `adb install` works too.
2. **Install CapiCharge with it:** allow it to install apps once, tap *Install* at the latest version and confirm. It
   must then say *Shows in Android Auto*.
3. **Allow non-Play apps in Android Auto.** In the Android Auto settings, tap *Version* 10 times to turn on developer
   mode, then *⋮ → Developer settings →* check **Unknown sources**.
4. Connect to the car. The setting only takes effect on a new connection, so CapiCharge appears in the Android Auto
   launcher from the next time the phone connects (also in *Customize launcher* after that).

The phone companion screen shows these steps (*Setup*), and so does the root `README.md`.

## 7.3 Updates

- CapiCharge Installer installs the newer APK over the old one, which keeps the app data. It must be signed with
  **the same key**; the installer refuses release APKs signed otherwise. Otherwise Android refuses the update, and uninstalling first would wipe the stored tabs and logins.
- `update` checks `GET https://api.github.com/repos/SiebeVC/CapiCharge/releases/latest` at most once a day while the phone
  screen is open (*Check now* asks right away), and tells the user a new version is available, with a button that opens
  CapiCharge Installer (or the release page if it isn't installed). Nothing is downloaded or installed by the app itself. The answer is stored in DataStore; offline checks are retried next
  time.
- `versionCode` increases with every release. Room migrations keep the stored tabs and shortcuts across updates;
  `MigrationTest` opens a database of every exported schema version with the current app (QS-2).

## 7.4 Development

- Always install with `scripts/install-as-play.sh <module>`, never with `./gradlew installDebug`. For the app it goes
  through CapiCharge Installer, so the car keeps showing CapiCharge Dev; `--adb` installs with adb instead, which only
  the DHU accepts.
- Debug builds are `be.capicharge.debug` ("CapiCharge Dev"), signed with the debug key, so they install next to the
  release build instead of over it. Debug builds accept any host, so the Desktop Head Unit works. The DHU needs Android Auto developer mode and the head
  unit server (*⋮ → Start head unit server*); the first connection asks for authorization on the phone. Switching the
  phone's USB mode stops the head unit server. See the root `README.md`.
- The release keystore is never committed. `scripts/create-release-keystore.sh` created it once in `~/.capicharge/`
  (with a backup README and the values for the GitHub secrets); `keystore.properties` points to it and is git-ignored.
