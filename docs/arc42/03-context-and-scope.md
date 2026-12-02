# 3. Context and Scope

## 3.1 Business Context

```mermaid
flowchart LR
    Driver([Driver])
    subgraph Phone["Android phone (unrooted)"]
        App[CapiCharge]
        AA[Android Auto app]
    end
    HU[Car head unit]
    Web[(Websites)]
    GH[(GitHub Releases)]

    Driver -- touch, keyboard --> HU
    Driver -- manage shortcuts, type URLs --> App
    HU <-- projection: video out, touch in --> AA
    AA <-- Car App Library --> App
    App -- HTTPS --> Web
    Driver -- download APK --> GH
```

| Partner | Input to CapiCharge | Output from CapiCharge |
|---------|---------------------|------------------------|
| Driver (car screen) | Taps, scrolls, URL text from the host keyboard | Rendered web pages, navbar |
| Driver (phone) | Shortcut edits, URLs and text to send to the car, passenger-mode setting | Shortcut list, settings |
| Android Auto | Surface, touch events, car speed / parked state | Templates, frames drawn on the surface |
| Websites | HTML, JS, media | HTTP requests, cookies |
| GitHub Releases | Latest version metadata, APK | Update check (optional) |

## 3.2 Technical Context

| Channel | Technology |
|---------|------------|
| Phone ↔ head unit | Android Auto projection (USB or wireless), handled entirely by the Android Auto app |
| Android Auto ↔ CapiCharge | Car App Library IPC: `CarAppService` binding, templates, `SurfaceCallback` |
| CapiCharge ↔ web | Android System WebView (Chromium) over HTTPS |
| CapiCharge ↔ GitHub | HTTPS REST (`/repos/{owner}/{repo}/releases/latest`) for the update check |

## 3.3 Out of Scope

- Playing video while driving, DRM-protected streaming.
- Downloads and file uploads.
- Android Automotive OS (cars with Android built in). Only projected Android Auto.
- Syncing bookmarks with desktop browsers.
- Browsing history (not stored by design).
