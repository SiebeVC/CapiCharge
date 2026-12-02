# 1. Introduction and Goals

CapiCharge is a web browser that runs on the car's screen through **Android Auto**.
It's installed from a PC with adb, marked as if it came from the Play Store, and works on an
unrooted phone.

## 1.1 Requirements Overview

| ID | Requirement |
|----|-------------|
| F1 | Browse websites on the Android Auto head unit: load a URL, follow links, scroll, go back and forward, reload. |
| F2 | A **nav rail** and **pinned sites** (user-defined shortcuts: label + URL) on the car screen, laid out as in the [design](../design/design/README.md). One tap opens the site. |
| F3 | Shortcuts can be added (including "add the current page"), renamed, reordered and removed. |
| F4 | **Sessions are stored**: open tabs, the active tab, the last URL per tab, cookies and site storage survive disconnecting the car, closing the app and rebooting the phone. |
| F5 | Installed and updated with **adb** from a PC, with the Play Store recorded as installer. Not published on the Play Store. |
| F6 | Works on a **stock, unrooted** phone. |
| F7 | Text input in two ways: the car's on-screen keyboard, and a phone companion screen that sends a URL or text to the car. The companion screen also manages shortcuts. |

## 1.2 Quality Goals

| Priority | Quality goal | Motivation |
|----------|--------------|------------|
| 1 | **Installability without root or Play Store** | A hard user requirement (F5, F6). Every design choice has to work on a stock phone with an app installed through adb. |
| 2 | **Session durability** | Users expect to pick up where they left off (F4). Android Auto disconnects often (unplugging, short trips). |
| 3 | **Usability on a car display** | Large touch targets (at least 64 dp), the look of the [design](../design/design/README.md), and little typing. |
| 4 | **Maintainability** | Android Auto's rules for third-party apps change between releases. Keep the Android Auto-specific parts small and isolated. |

## 1.3 Stakeholders

| Role | Expectation |
|------|-------------|
| Driver / owner (the developer) | Browses the web on the car screen and installs updates with adb from a PC. |
| Google Android Auto (host) | Enforces the Car App Library templates. Only shows apps installed by the Play Store, or any app once *Unknown sources* is on (needed for CapiCharge, see ADR-4). |
