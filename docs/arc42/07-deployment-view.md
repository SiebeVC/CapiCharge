# 7. Deployment View

## 7.1 Infrastructure

```mermaid
flowchart LR
    subgraph GitHub
        Repo[Repository]
        CI[GitHub Actions<br/>build + sign]
        Rel[GitHub Release<br/>capicharge-x.y.z.apk]
    end
    PC[PC with adb<br/>scripts/install-as-play.sh]
    subgraph Phone["Android phone (unrooted, USB debugging on)"]
        APK[CapiCharge<br/>installer = com.android.vending]
        AA[Android Auto app<br/>developer mode + Unknown sources]
        WV[Android System WebView]
    end
    HU[Car head unit]

    Repo -- tag vX.Y.Z --> CI --> Rel
    Rel -- download --> PC
    Repo -- local build --> PC
    PC -- adb install -i com.android.vending --> APK
    APK --- WV
    APK <--> AA <--> HU
```

| Node | Artifact / configuration |
|------|--------------------------|
| GitHub Actions | Workflow `release.yml` on tag `v*`: checks the tag matches `capicharge.versionName` in `gradle.properties`, runs the unit tests, `./gradlew :app:assembleRelease :installer:assembleRelease` signed with the key from the repository secrets (`CAPI_KEYSTORE_BASE64`, `CAPI_KEYSTORE_PASSWORD`, `CAPI_KEY_ALIAS`, `CAPI_KEY_PASSWORD`), verifies the signature and publishes the Release. The repository is public, so the app's update check needs no token. |
| GitHub Release | `capicharge-<version>.apk` and `capicharge-installer-<version>.apk` (CapiCharge Installer, P6.9), each with its SHA-256 checksum. Both are signed with the release key. |
| PC | Android SDK platform-tools (adb). Installs with `scripts/install-as-play.sh` (debug builds) or `adb install -r -i com.android.vending capicharge-<version>.apk` (releases). |
| Phone | USB debugging on. CapiCharge installed with the Play Store recorded as installer. Android System WebView kept up to date by system updates. |
| Android Auto app | Developer mode on and **Unknown sources** checked. Required: Android Auto 18.1 denies adb-installed apps even when the Play Store is recorded as installer (tested 2026-12-02). |
| Head unit | No configuration. Any Android Auto head unit with a touchscreen, wired or wireless. |

## 7.2 One-time Phone Setup (no root)

1. **Turn on USB debugging.** Phone *Settings → About phone*, tap *Build number* 7 times, then *Settings → System →
   Developer options → USB debugging*.
2. **Connect the phone to the PC** and accept the "Allow USB debugging?" prompt.
3. **Install:** `scripts/install-as-play.sh app` (or the `adb install -r -i com.android.vending …` command for a release
   APK). The script prints the recorded installer; it must say `installer=com.android.vending`.
4. **Allow non-Play apps in Android Auto.** In the Android Auto settings, tap *Version* 10 times to turn on developer
   mode, then *⋮ → Developer settings →* check **Unknown sources**.
5. Connect to the car. The setting only takes effect on a new connection, so CapiCharge appears in the Android Auto
   launcher from the next time the phone connects (also in *Customize launcher* after that).

The phone companion screen shows these steps (*Setup*), and so does the root `README.md`.

## 7.3 Updates

- Install the newer APK over the old one with the same adb command (`-r` keeps the app data). It must be signed with
  **the same key**. Otherwise Android refuses the update, and uninstalling first would wipe the stored tabs and logins.
- `update` checks `GET https://api.github.com/repos/SiebeVC/CapiCharge/releases/latest` at most once a day while the phone
  screen is open (*Check now* asks right away), and tells the user a new version is available to install with adb.
  Nothing is downloaded or installed by the app. The answer is stored in DataStore; offline checks are retried next
  time.
- `versionCode` increases with every release. Room migrations keep the stored tabs and shortcuts across updates;
  `MigrationTest` opens a database of every exported schema version with the current app (QS-2).

## 7.4 Development

- Always install with `scripts/install-as-play.sh <module>`, never with `./gradlew installDebug`. Unknown sources is
  needed either way, but recording the Play Store keeps the option open should Android Auto relax its check.
- Debug builds are `be.capicharge.debug` ("CapiCharge Dev"), signed with the debug key, so they install next to the
  release build instead of over it. Debug builds accept any host, so the Desktop Head Unit works. The DHU needs Android Auto developer mode and the head
  unit server (*⋮ → Start head unit server*); the first connection asks for authorization on the phone. Switching the
  phone's USB mode stops the head unit server. See the root `README.md`.
- The release keystore is never committed. `scripts/create-release-keystore.sh` created it once in `~/.capicharge/`
  (with a backup README and the values for the GitHub secrets); `keystore.properties` points to it and is git-ignored.
