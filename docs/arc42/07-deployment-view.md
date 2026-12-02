# 7. Deployment View

## 7.1 Infrastructure

```mermaid
flowchart LR
    subgraph GitHub
        Repo[Repository]
        CI[GitHub Actions<br/>build + sign]
        Rel[GitHub Release<br/>capicharge-x.y.z.apk]
    end
    subgraph Phone["Android phone (unrooted)"]
        APK[CapiCharge APK]
        AA[Android Auto app<br/>developer mode + Unknown sources]
        WV[Android System WebView]
    end
    HU[Car head unit]

    Repo -- tag vX.Y.Z --> CI --> Rel
    Rel -- download over HTTPS --> APK
    APK --- WV
    APK <--> AA <--> HU
```

| Node | Artifact / configuration |
|------|--------------------------|
| GitHub Actions | Workflow on tag `v*`: `./gradlew assembleRelease`, signs with the keystore from repository secrets, uploads the APK to the Release. |
| GitHub Release | `capicharge-<version>.apk` plus its SHA-256 checksum. |
| Phone | CapiCharge installed from the APK. Android System WebView kept up to date by system updates. |
| Android Auto app | Developer mode turned on, **Unknown sources** checked. |
| Head unit | No configuration. Any Android Auto head unit with a touchscreen, wired or wireless. |

## 7.2 One-time Phone Setup (no root)

1. **Allow installing the APK.** Open the downloaded APK. Android asks to allow "Install unknown apps" for the browser or
   file manager. Allow it, then install.
2. **Turn on Android Auto developer mode.** Open the Android Auto settings (*Settings → Connected devices → Android Auto*
   on most phones), scroll to *Version* and tap it **10 times**. Confirm the prompt.
3. **Allow sideloaded car apps.** In Android Auto settings, *⋮ → Developer settings →* check **Unknown sources**.
4. Connect to the car. CapiCharge appears in the Android Auto launcher. If it doesn't, disconnect and reconnect once.

The phone companion screen shows these steps.

## 7.3 Updates

- Install a newer APK over the old one. It must be signed with **the same key**. Otherwise Android refuses the update, and
  uninstalling first would wipe the stored tabs and logins.
- `update` checks `GET https://api.github.com/repos/SiebeVC/CapiCharge/releases/latest` at most once a day while the phone
  screen is open, and shows the download link. Nothing is installed silently.
- `versionCode` increases with every release. Room migrations keep the stored tabs and shortcuts across updates.

## 7.4 Development

- Debug builds accept any host, so the Desktop Head Unit works. See the root `README.md` for the DHU setup.
- The release keystore is never committed. `keystore.properties` is git-ignored.
