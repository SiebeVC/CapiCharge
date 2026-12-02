# CapiCharge

An Android Auto app for finding EV charging stations, built on the
[Android for Cars App Library](https://developer.android.com/training/cars/apps)
in the **Charging** category.

## Structure

```
app/src/main/java/be/capicharge/
├── MainActivity.kt                 Phone-side screen (placeholder)
├── car/
│   ├── CapiChargeCarAppService.kt  Entry point that Android Auto binds to
│   ├── CapiChargeSession.kt        One connection to the car screen
│   ├── StationListScreen.kt        Map with a list of nearby chargers
│   └── StationDetailScreen.kt      Station details and a Navigate button
└── data/
    ├── ChargingStation.kt          Model
    └── StationRepository.kt        Interface plus sample data (FakeStationRepository)
```

## Build

```
./gradlew assembleDebug
```

Needs JDK 17 or newer. The JDK that ships with Android Studio works.

## Test on the Desktop Head Unit (DHU)

1. Install on a phone as a Play Store app: `scripts/install-as-play.sh app` (needs USB debugging).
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
library's allowlist (see `CapiChargeCarAppService`).
