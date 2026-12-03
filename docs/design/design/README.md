# capicharge — UI design spec

A browser for in-car screens, with tabs, pinned sites, reader view and a read-aloud "listen mode" for driving.

- **Live design canvas:** https://claude.ai/artifact/DrLa6VEforktSFwZQRoMMK (private until shared from its Share menu; PNG/PDF export is under Share › Export)
- **Tokens:** [`tokens.json`](tokens.json) · **Compose colours:** [`Theme.kt`](Theme.kt) · **Logo (PNG):** [`logo/`](logo/) · **App icon:** [`app-icon/`](app-icon/)

---

## 1. Platform notes

| Target | What it means for this design |
|---|---|
| **Android Auto (projected from phone)** | Third-party apps are limited to the Car App Library's templates (list, grid, pane, navigation…). Custom-drawn UI like these screens is not allowed, so treat this design as the visual direction and map it to templates. |
| **Android Automotive OS (built into the car)** | Browsers can ship as **parked-only** apps with custom UI. These screens apply here as drawn. |
| **Both** | Browsing must stop while driving. The *Driving lock* screen covers this: pages pause and read-aloud audio keeps playing. |

Check the current Google car-app quality guidelines before building; the rules change.

## 2. Screens

All screens are designed at **1920 × 720** (wide car display). Each exists in dark (default) and light.

| Screen | Purpose | Key parts |
|---|---|---|
| **Home · Pinned sites** | New-tab / start page | Tab strip, "Parked" status chip, tab counter, menu · Headline "Where to, next?" · 96 px search bar with voice button · 4 × 2 pinned-site grid · "Pick up where you left off" list with reading progress · Read aloud / History buttons |
| **Browsing · Reader view** | Reading a page | Left nav rail (Back, Forward, Reload, Home, Tabs) · Address pill with lock + pin toggle · Compact tab strip · Reader-view page (serif, large type) · Side panel: Read aloud, text size (A− / % / A+), Reader, Send to phone |
| **Tab overview** | Manage tabs | "Your tabs" header · Open / Private segmented switch · Close all, New tab · Pinned chips row · 4-column tab cards (preview, icon, title, host, close); active tab has an accent ring |
| **Driving lock · Listen mode** | Car is moving | Sleeping capybara illustration · "Driving" chip · "Eyes on the road. We'll keep listening." · Player card: page title, section, progress, previous / pause / next, speed, up next |

### Behaviour

- **Parked → Driving:** switch to *Driving lock* automatically. Keep tabs and scroll position. If read-aloud is playing, keep playing.
- **Driving → Parked (or charging):** go back to the last screen.
- **Pinned sites** are shown on Home (grid) and Tab overview (chips). "Edit pins" on Home and the pin toggle in the address bar add or remove them.
- **Site icons** in the mockups are letter monograms on pastel tiles. In the app, use the site's favicon and fall back to the monogram.

## 3. Colour

### Dark (default)

| Token | Hex | Use |
|---|---|---|
| `bg` | `#0A0C10` | Screen background |
| `surface` | `#12161D` | Cards, panels, nav rail |
| `surfaceRaised` | `#1A1F28` | Active tab, list rows, logo tile |
| `field` | `#151A22` | Search bar, address bar |
| `control` | `#1F2530` | Secondary buttons |
| `border` | `#222833` | Card borders |
| `borderStrong` | `#2E3542` | Button outlines |
| `track` | `#2A313D` | Progress tracks |
| `text` | `#F2F4F8` | Primary text |
| `textSecondary` | `#AEB6C4` | Inactive tabs, secondary labels |
| `textMuted` | `#9AA3B2` | Captions, hosts, section labels |
| `textDisabled` | `#5B6473` | Disabled icons |
| `accent` | `#6EE7D8` | Primary buttons, progress, highlights |
| `onAccent` | `#06201C` | Text/icons on accent |
| `warning` | `#FFC56B` | "Driving" chip |

Accent alternatives: violet `#A99BFF`, amber `#FFC56B`, blue `#7DB8FF`.

### Light

| Token | Hex |
|---|---|
| `bg` | `#F3F5F8` |
| `surface` | `#FFFFFF` |
| `surfaceRaised` | `#EEF1F5` |
| `field` | `#FFFFFF` |
| `control` | `#E9EDF2` |
| `border` | `#E1E5EB` |
| `borderStrong` | `#D5DBE3` |
| `track` | `#DCE1E8` |
| `text` | `#12151B` |
| `textSecondary` | `#4A5260` |
| `textMuted` | `#5B6472` |
| `textDisabled` | `#A9B0BB` |
| `accent` | `#12A594` |
| `onAccent` | `#06201C` |
| `warning` | `#8A5A00` |

Accent alternatives: violet `#6D5DF5`, amber `#D98A00`, blue `#2F7BEA`. The light accent is darker than the dark-mode mint so accent-coloured text stays readable on white.

### Site tile pastels (both themes)

`#FF8A7A` coral · `#E8ECF2` grey · `#6EE7D8` mint · `#7DB8FF` sky · `#FFB38A` peach · `#A99BFF` violet · `#C9D1DC` slate · `#FFC56B` amber. The monogram letter is always `#0A0C10`.

### Reader view page

Paper `#F4F1EA`, ink `#1B1C1F`, body `#2A2B2F`, label `#5C5A54`. It's the same in both themes. In light mode it gets a 1 px `border` outline.

## 4. Typography

| Role | Font | Size / weight |
|---|---|---|
| Display headline | Space Grotesk | 54–58 px / 600, tracking −0.035em |
| Screen title | Space Grotesk | 40 px / 600 |
| Card title | Space Grotesk | 24–30 px / 600 |
| Wordmark | Space Grotesk | 26 px / 700 |
| Body / buttons | Inter | 18–22 px / 500–600 |
| Search input | Inter | 26 px / 400 |
| Caption, host | Inter | 15–17 px / 400 |
| Section label | Inter | 14–15 px / 600, uppercase, tracking 0.14em |
| Reader body | Newsreader (serif) | 27 px / 400, line-height 1.55 |
| Reader title | Newsreader | 54 px / 500 |

All three are free Google Fonts.

## 5. Shape, spacing, sizing

- **Touch targets:** at least **64 px**. Primary controls are 72–96 px, and the player's main button is 132 px.
- **Corner radius:** buttons 17–24 px · cards 26–30 px · panels 32–36 px · logo tile 18 px.
- **Screen padding:** 24–36 px. **Gaps:** 10–14 px inside groups, 20–28 px between sections.
- **Icons:** 2.2 px stroke, round caps and joins, 22–36 px.
- **Elevation:** use borders more than shadows. Only the search bar has a shadow: dark `0 20px 50px rgba(0,0,0,.35)`, light `0 16px 40px rgba(20,30,45,.10)`.
- **Accent halo:** primary round buttons get `0 0 0 8–10px` of the accent at 10–12 % opacity.

## 6. Logo

A chubby, side-on capybara drawn with real depth: soft shading on the body and head, light along the back, a darker snout, a relaxed half-closed eye, a rosy cheek and a ground shadow. A glossy golden bolt glows on its side. Its "tail" is a mint charging cable ending in a glossy violet plug.

![capicharge logo](logo/capicharge-lockup-dark.png)

| File | Size | Use |
|---|---|---|
| [`logo/capicharge-logo.png`](logo/capicharge-logo.png) | 1024 × 1024 | Main logo mark, transparent background |
| [`logo/capicharge-logo-256.png`](logo/capicharge-logo-256.png) | 256 × 256 | Small mark for headers, favicons, UI |
| [`logo/capicharge-logo-sleeping.png`](logo/capicharge-logo-sleeping.png) | 1024 × 1024 | Driving-lock illustration (eyes closed, "z z") |
| [`logo/capicharge-lockup-dark.png`](logo/capicharge-lockup-dark.png) | 1848 × 460 | Mark + wordmark, for dark backgrounds |
| [`logo/capicharge-lockup-light.png`](logo/capicharge-lockup-light.png) | 1848 × 460 | Mark + wordmark, for light backgrounds |
| [`logo/capicharge-badge.png`](logo/capicharge-badge.png) | 1024 × 1024 | App-icon badge (rounded), for store pages, websites and social avatars |
| `logo/source/*.svg` | — | Editable sources the PNGs are rendered from. Edit these and re-export rather than editing the PNGs. |

**Wordmark:** "capi" in the text colour and "charge" in a mint gradient (`#B4FFF6` → `#6EE7D8` → `#22B3A2`). On light backgrounds the gradient is a teal one (`#22C7B3` → `#12A594` → `#0B7A6E`). Set in Space Grotesk Bold with −0.045em letter spacing.

**Main colours:** body `#C68653` (lit `#E6B07C`, shadow `#94592F`), belly `#E7B886`, snout `#9A6440` → `#6E4329`, legs `#7E5034` → `#4E301F`, bolt `#FFF0A0` → `#FFCC33` → `#FF9414`, cable `#9AF7EC` → `#2DBFAE`, plug `#C9C0FF` → `#7C69F0`, cheek `#FF8F7A`.

**Usage:**
- **Minimum size:** 32 px for the mark and 120 px wide for the lockup. Below that, use the badge.
- **Clear space:** at least the height of the ear on every side.
- **Backgrounds:** don't place the mark on busy photos or brown backgrounds. Use the badge instead.

## 7. App icon

An Android **adaptive icon**: the shaded capybara inside a glowing mint charging ring (about 87 % full), with the plug resting in the ring's gap. Behind it is a dark navy gradient with a soft mint halo.

| File | What it is |
|---|---|
| [`app-icon/play-store-512.png`](app-icon/play-store-512.png) | Google Play listing icon, 512 × 512 (Play adds the rounded mask) |
| `app-icon/android/res/mipmap-{mdpi…xxxhdpi}/ic_launcher_foreground.png` | Adaptive icon foreground layer, 108 dp (108–432 px) |
| `app-icon/android/res/mipmap-{mdpi…xxxhdpi}/ic_launcher_background.png` | Adaptive icon background layer, 108 dp |
| `app-icon/android/res/mipmap-{mdpi…xxxhdpi}/ic_launcher.png`, `ic_launcher_round.png` | Legacy icons for Android 7.1 and older (48–192 px) |
| `app-icon/android/res/mipmap-anydpi-v26/ic_launcher.xml`, `ic_launcher_round.xml` | Adaptive icon definitions (point at the PNG layers) |
| `app-icon/android/res/drawable/ic_launcher_monochrome.xml` | Flat themed icon for Android 13+ (the system tints it) |

**To use it:** copy the contents of `app-icon/android/res/` into your app's `app/src/main/res/`, replacing the default launcher icons. Then make sure `AndroidManifest.xml` has:

```xml
<application
    android:icon="@mipmap/ic_launcher"
    android:roundIcon="@mipmap/ic_launcher_round"
    ... >
```

**Geometry (108 dp canvas):**
- Ring: centre 54, radius 29, stroke 3.4. Everything fits inside the 66 dp safe zone, so it works with circle, squircle and rounded-square masks.
- Ring colours: gradient `#B4FFF6` → `#6EE7D8` → `#22B3A2` with a soft glow, on track `#1B2731`.
- Background: gradient `#18262F` → `#080C10`, with a mint halo.
