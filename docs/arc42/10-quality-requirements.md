# 10. Quality Requirements

## 10.1 Quality Tree

```mermaid
flowchart LR
    Q[Quality]
    Q --> S[Safety]
    Q --> I[Installability]
    Q --> D[Session durability]
    Q --> U[Usability]
    Q --> M[Maintainability]
    S --> S1[QS-1 Lock while moving]
    S --> S2[QS-2 Unknown speed is safe]
    I --> I1[QS-3 Install without root]
    I --> I2[QS-4 Update keeps data]
    D --> D1[QS-5 Restore after disconnect]
    D --> D2[QS-6 Logins survive reboot]
    U --> U1[QS-7 One-tap shortcuts]
    U --> U2[QS-8 Responsive page]
    M --> M1[QS-9 Android Auto code isolated]
```

## 10.2 Quality Scenarios

| ID | Scenario | Expected response |
|----|----------|-------------------|
| QS-1 | The car starts moving while a page is shown and passenger mode is off. | The page is covered and media pauses within **1 second** of the speed update. |
| QS-2 | The head unit doesn't report speed and passenger mode is off. | Content stays locked. The overlay explains that passenger mode can be turned on in the phone app. |
| QS-3 | A user with a stock, unrooted phone follows the setup guide. | CapiCharge shows up in the Android Auto launcher within **10 minutes**, with no Play Store and no root. |
| QS-4 | A newer APK is installed over the old one. | Tabs, shortcuts, settings and logins are all still there. |
| QS-5 | The car is unplugged with 3 tabs open and reconnected later. | The same 3 tabs are back, with the same tab active, on the same URL and near the same scroll position, within **3 seconds** of the surface appearing. |
| QS-6 | The user logged into a website, then the phone reboots. | Opening the site again shows them still logged in (as long as the site's cookie hasn't expired). |
| QS-7 | The user taps a navbar shortcut. | The page starts loading immediately. Each shortcut button is at least **76 dp** tall. |
| QS-8 | The user scrolls a typical news page on the car screen. | Rendering stays at **30 fps or better** on a mid-range phone. |
| QS-9 | A new Android Auto version changes surface or input behaviour. | Fixes stay inside the `car` package. `browser` and `session` don't change. |
