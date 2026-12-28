# OnTime for Android

[![Build](https://github.com/vasste88/onTime/actions/workflows/build.yml/badge.svg?branch=main)](https://github.com/vasste88/onTime/actions/workflows/build.yml)
![Android 8.0+](https://img.shields.io/badge/Android-8.0%2B-3DDC84?logo=android&logoColor=white)
[![License: GPL-3.0](https://img.shields.io/badge/license-GPL--3.0-blue)](LICENSE)

![OnTime shows the next departures and the time to leave on the home screen](docs/store/overview-en.png)

<p align="center">
  <a href="https://github.com/vasste88/onTime/releases/latest/download/OnTime-plus.apk"><img src="docs/store/download.svg" width="360" alt="Download OnTime+, APK for Android 8.0 or later"></a>
</p>

Departure information at your fingertips: metros, trams, buses and trolleybuses, all a single touch away. It is by no means a replacement for BudapestGO, rather an extension that adds the features I found missing from the official app the most: widgets and location shortcuts.

OnTime is **free, open source and free of ads**. It collects no user data: **no account, no analytics**, not even telemetry. Your stops, places and settings stay on your phone. Departures are requested directly from BKK, via the BKK FUTÁR API. Only when you plan a route does BKK get your location and your destination.

**OnTime is an unofficial app. It is not made by, or affiliated with, BKK.**

## Features

- **Widgets**: see your most frequently used lines on your home screen. No need to open any apps.
- **Live vehicles**: see how many stops away your tram, trolleybus or bus is.
- **Places**: add your favourite places to your home screen and have a route planned with a single tap.
- **Leave reminders**: don't wait in the rain, leave exactly when you need to.
- **Service alerts**: know about disruptions on your lines, with a notification if you like.
- **Languages**: Hungarian (default) and English, in light and dark mode.

## Download

**[Download OnTime+ (APK)](https://github.com/vasste88/onTime/releases/latest/download/OnTime-plus.apk)**: the latest
version, for Android 8.0 or later. Older versions and release notes are under
[Releases](https://github.com/vasste88/onTime/releases).

Android asks for permission to install apps from the browser or file manager in which the APK is opened. Updates are
installed the same way, over the existing app; cards and settings are kept.

There are two versions of the app, which can be installed side by side:

| | OnTime | OnTime+ |
|---|---|---|
| Source | Google Play (maybe...) | APK from this page |
| Location, if enabled | Updated by opening the app or tapping a widget | Can also be updated in the background |
| Permission for exact reminders | Granted in the Android settings | Granted at installation (Android 13 and later) |

## Screenshots

<p>
  <img src="docs/examples/widgets-dark.png" width="380" alt="Place buttons and a widget in dark mode: when to leave, and the tram on its way">
</p>

<p>
  <img src="docs/examples/main-light.png" width="190" alt="Main screen: when to leave, places and an approaching tram">
  <img src="docs/examples/route.png" width="190" alt="Route to a place with its time to leave">
  <img src="docs/examples/pick-line.png" width="190" alt="Selection of a line">
</p>

## Getting started

1. **Add your stop.** Open the app, tap *Add stop*, choose your line and where you get on.
2. **Tell it how far you walk.** Set the minutes yourself, or allow location in *Settings* and let OnTime estimate them.
3. **Put it on your home screen.** Touch and hold an empty spot, open *Widgets* and pick OnTime.

That's it. Add as many widgets as you like, and make them bigger to see the stops along the line.

For route planning to your favourite places, tap *New place* and enter its name, icon and address, then place the *OnTime – Place* widget. Your places are also there when you touch and hold the app icon.

Changed your mind? In the app, tap the title of a card to change it. Touch and hold a widget to resize it or, on most launchers, to choose another line or place.

## How it works

**When to leave.** OnTime counts down to when *you* have to leave, not just to when the tram does. Departures you can't catch any more are hidden, and the way down to the deep metro lines is included.

**The panel on top.** The app opens with the line you have to leave for first. Would you rather keep an eye on another one? Tap its departure, and it moves to the top.

**The right stop.** Added several stops of a line? With location allowed, you see the one nearest to you. Add all of them, and the card works wherever you are along the line.

**Live times.** Widgets update by themselves while your phone is awake, more often when it's nearly time to go. Can't wait? Tap the widget, or pull down the list in the app. The little dot tells you how fresh the times are: green is good, yellow and red are getting old. No connection? You still see the last known times.

**Live vehicles.** From 20 minutes before departure you see how many stops away your tram, trolleybus or bus is, and it moves along the line as it gets closer. BKK doesn't share where the metro is, so that one stays a mystery.

**Places.** One tap shows the ways to get there from where you are: when to leave, where to change and when you arrive. The route that gets you there first is on top, and a tap on another one shows that instead. Nothing is planned, and no data is used, until you tap.

**Reminders.** Tap the time to leave, or a later departure, and OnTime tells you when to go. It works for routes too. If the tram is late, so is the reminder. If it's cancelled, you'll know.

**Alerts.** Disruptions show up on the lines they affect. Seen it? Hide it. Alerts about lifts and step-free access can be switched off altogether.

**Your location.** It's optional and off by default. It stays on your phone, except when you plan a route: BKK needs to know where you start. The address of a place is looked up by your phone's own address search, usually Google's.

## For developers

OnTime is written in Kotlin, with Jetpack Compose for the app and Glance for the widgets. You need Android Studio, or JDK 17 or later with the Android SDK.

```
./gradlew :app:assembleFullDebug         # OnTime+
./gradlew :app:assemblePlayDebug         # OnTime
./gradlew :app:testPlayDebugUnitTest     # the tests, no phone needed
./gradlew :app:lintPlayDebug             # Android's own code checks
```

Both versions come from the same source. What only OnTime+ has is in `app/src/full` or depends on `BuildConfig.BACKGROUND_LOCATION`.

### API key

For live times you need your own BKK FUTÁR key, available from https://opendata.bkk.hu. Enter it in the app under *Settings*, or put it into `local.properties`, which Git ignores:

```
bkk.apiKey=...
```

No key? The app still runs, with sample times.

### Finding your way around

The code is in `app/src/main/java/app/ontime`. A package only uses the ones above it in this list, and `AreasTest` makes sure it stays that way (`data`, `bkk` and `text` don't use each other either):

| Package | What it does |
|---|---|
| `rules` | All the thinking, in plain Kotlin without Android: which stop, when to leave, routes, vehicles, what fits in a widget |
| `data` | Everything the app remembers, owned by `Store`: what you chose (`Choices`) and what BKK said (`Known`). Also your position and the address search |
| `bkk` | Talks to the BKK FUTÁR API |
| `text` | Texts, line names and colours |
| `notify` | Reminders and alert notifications |
| `home` | The widgets and app shortcuts |
| `sync` | Fetches new data at the right time |
| `ui` | The screens |

Good to know before you change something:

- Android remembers the classes directly in `app/ontime` by name. Move or rename one, and widgets already on the home screen, reminders and syncs stop working.
- The app and the widgets show the same `CardView`, so a change there shows up in both.
- Texts are in Hungarian (`values/strings.xml`) and English (`values-en/strings.xml`). A test complains if one is missing.
- The list of lines (`app/src/main/assets/lines.json`) is made by `tools/lines.py` from BKK's GTFS feed.

## License

Copyright (C) 2026 Tamas Vass

OnTime is free software: you can redistribute it and/or modify it under the terms of the GNU General Public License, version 3, as published by the Free Software Foundation. It comes without any warranty. See [LICENSE](LICENSE) for the full text.

The license covers the app, not the data provided by BKK (departures, routes, alerts and the line list):

**Data source: BKK Zrt., [CC BY 4.0](https://creativecommons.org/licenses/by/4.0/)**

The line list in `lines.json` is adapted from BKK's GTFS feed. See https://opendata.bkk.hu for the original data.
