# 12. Glossary

| Term | Definition |
|------|------------|
| Android Auto | Google's system that projects apps running on the phone onto the car's head unit. |
| Android Automotive OS | Android running natively in the car (no phone). Out of scope. |
| Car App Library | AndroidX library (`androidx.car.app`) for building Android Auto apps from host-rendered templates. |
| Car API level | Version of the Car App Library features a host supports. CapiCharge needs level 5 or higher. |
| `CarAppService` | The service Android Auto binds to in order to start a car app. |
| DHU | Desktop Head Unit: Google's Android Auto emulator for a PC, used for development. |
| Head unit | The car's infotainment screen. |
| Host | The Android Auto app on the phone, which renders templates and forwards input to car apps. |
| Nav rail | The design's left rail on the car screen: Back, Forward, Reload, Home, Tabs. |
| Pan mode | Template state in which the host forwards scroll and fling gestures to the app's surface. |
| `Presentation` | An Android dialog that shows its content on a secondary display (here: the virtual display). |
| Session (browser) | The open tabs (URL, title, scroll position, active tab) plus logins (cookies and site storage). |
| Session (Car App Library) | `androidx.car.app.Session`: one connection between the app and the car screen. |
| Pinned site / shortcut | A user-defined site (label + URL) shown on Home and in the tab overview. |
| Installer package | The app Android records as having installed an app. `adb install -i com.android.vending` records the Play Store. |
| Sideloading | Installing an app from an APK file instead of an app store. CapiCharge is sideloaded with adb. |
| Surface | A drawing buffer provided by the host to navigation apps, shown on the car screen. |
| Template | Host-rendered UI building block (list, pane, search, navigation) that car apps fill with data. |
| Unknown sources | Android Auto developer setting that lets apps not installed from the Play Store show up in the car. Required for CapiCharge (ADR-4). |
| `VirtualDisplay` | An Android display whose output goes to a given `Surface`. Here: the car surface. |
