# Car test (P7.5)

The quality scenarios of [arc42 chapter 10](arc42/10-quality-requirements.md), as steps for the real car.
Use the **release build** (CapiCharge, not CapiCharge Dev): that's what v1.0.0 ships. Tick a box when it passes;
write what happened next to anything that doesn't.

Already checked on the DHU (1920 × 720) on 2026-12-03: QS-2 (update 0.1.0 → 0.1.1 kept tabs and pins), QS-6
(99 % of frames ≤ 14 ms while scrolling VRT NWS) and QS-7 (only `car` uses the Car App Library). The car still has
the last word for QS-2 and QS-6: other screen, other connection.

**Chosen for the car (2026-12-03):** QS-1, QS-3, QS-4, QS-5, *Layout and look* and *Input*. QS-2 and QS-6 count
as covered by the DHU. v1.0.0 was published before this test; fixes go into 1.0.x.

## Before you go

- [ ] Phone has CapiCharge **1.0.0 or newer** from GitHub Releases, installed as a Play Store app.
- [ ] Android Auto developer setting *Unknown sources* is on.
- [ ] Log in to one website you use (for QS-4), in CapiCharge on the car screen or the DHU.

## Scenarios

### QS-1 Setup in 10 minutes *(needs a second, fresh phone; can be skipped)*
- [ ] Someone follows the README's *Install on your phone* on a phone that never had CapiCharge, with a timer.
- [ ] CapiCharge shows up in the car's launcher within **10 minutes**.

### QS-2 Update keeps everything
- [ ] Open 3 tabs, pin a site, log in somewhere.
- [ ] Install a newer release over it (`adb install -r -i com.android.vending capicharge-<version>.apk`).
- [ ] In the car: the 3 tabs, the pin, the setting and the login are all still there.

### QS-3 Reconnect restores the session
- [ ] Open **3 tabs**, scroll the active one halfway down a long page.
- [ ] Unplug the phone (or switch the car off), wait at least a minute, plug in again.
- [ ] Within **3 seconds** of CapiCharge appearing: the same 3 tabs, the same active tab, same page, about the same
      scroll position.
- [ ] Also once after the phone sat unplugged for an hour or more (Android may have stopped the app).
- [ ] The screen is never **blank** after reconnecting. (Seen once on the DHU after the Android Auto connection
      restarted; if it happens, note what you did just before.)

### QS-4 Logins survive a reboot
- [ ] Logged in to a site (see *Before you go*).
- [ ] Reboot the phone, connect to the car, open the site again.
- [ ] Still logged in.

### QS-5 Pins and touch targets
- [ ] Tap a pinned site on Home: the page starts loading **at once**.
- [ ] Every button can be hit with a finger at the first try, while parked: nav rail, tab strip, address pill, pin,
      tab cards, close buttons, *Edit pins*.

### QS-6 Smooth scrolling
- [ ] Scroll a news site (e.g. VRT NWS) up and down and fling it: no visible stutter.
- [ ] Same on a Flutter page (Telenet TV, logged in).

### Layout and look
- [ ] **Full screen:** the regular layout fills the screen (Home, page, tab overview).
- [ ] **With a card** (Spotify, Maps) next to CapiCharge: the compact layout, nothing cut off.
- [ ] **As the card** next to another app: Home and the tab overview are readable.
- [ ] **Day and night:** the theme follows the car's headlights / day-night mode.

### Input
- [ ] Car keyboard: tap the search bar on Home, type a site, it opens.
- [ ] Phone *Type for the car* notification: send an address from the phone, it opens.
- [ ] Note what the car does with the keyboard **while moving** (passenger only): Android Auto may block typing.

## Result

| Scenario | Pass? | Notes |
|---|---|---|
| QS-1 | | |
| QS-2 | | |
| QS-3 | | |
| QS-4 | | |
| QS-5 | | |
| QS-6 | | |
| Layout and look | | |
| Input | | |

When everything you chose to test passes, P7.5 is done and v1.0.0 can be tagged (P7.6).
