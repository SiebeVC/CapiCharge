# 1. Introduction and Goals

CapiCharge is a web browser that runs on the car's screen through **Android Auto**.
It's installed from an APK (sideloaded), not from the Play Store, and works on an
unrooted phone.

## 1.1 Requirements Overview

| ID | Requirement |
|----|-------------|
| F1 | Browse websites on the Android Auto head unit: load a URL, follow links, scroll, go back and forward, reload. |
| F2 | A **navbar** on the car screen with user-defined **shortcuts** (label + URL). One tap opens the site. |
| F3 | Shortcuts can be added (including "add the current page"), renamed, reordered and removed. |
| F4 | **Sessions are stored**: open tabs, the active tab, the last URL per tab, cookies and site storage survive disconnecting the car, closing the app and rebooting the phone. |
| F5 | Distributed as a signed **APK** (GitHub Releases). No Play Store. |
| F6 | Works on a **stock, unrooted** phone. |
| F7 | Text input in two ways: the car's on-screen keyboard, and a phone companion screen that sends a URL or text to the car. The companion screen also manages shortcuts. |
| F8 | Browsing is locked while the car is moving. A **passenger mode** setting (off by default) turns the lock off. |

## 1.2 Quality Goals

| Priority | Quality goal | Motivation |
|----------|--------------|------------|
| 1 | **Driving safety** | Web content is distracting. Browsing is locked while moving unless passenger mode is turned on (see [§8.4](08-crosscutting-concepts.md#84-driving-safety)). |
| 2 | **Installability without root or Play Store** | A hard user requirement (F5, F6). Every design choice has to stay inside what stock Android Auto allows for sideloaded apps. |
| 3 | **Session durability** | Users expect to pick up where they left off (F4). Android Auto disconnects often (unplugging, short trips). |
| 4 | **Usability on a car display** | Large touch targets, a readable navbar and little typing. |
| 5 | **Maintainability** | Android Auto's rules for sideloaded apps change between releases. Keep the Android Auto-specific parts small and isolated. |

## 1.3 Stakeholders

| Role | Expectation |
|------|-------------|
| Driver / owner (the developer) | Browses the web in the car while parked and installs updates by hand from an APK. |
| Passengers | Browse while the car is moving once passenger mode is turned on in settings. |
| Google Android Auto (host) | Enforces the Car App Library templates and, for sideloaded apps, developer mode + "Unknown sources". |
