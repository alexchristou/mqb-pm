# Reviving Performance Monitor (0.99.0)

## Why it stopped working

1. **Missing from the Android Auto launcher.** Android Auto checks who installed an app. The
   installed copy was not recorded as coming from Google Play, and the phone log showed
   `CAR.VALIDATOR: Package DENIED; failed all other checks`. After the same APK was reinstalled
   with Google Play recorded as the installer, the denials stopped and the app was listed again.
   That was not enough for the real car, see [Install](#install).
2. **Crash on opening in the car.** The installed copy came from AAAD, which had changed the
   package name to `com.mqbcoding.stats.aaad_…`. The resources inside still belong to
   `com.mqbcoding.stats`, so looking icons up with `getPackageName()` found nothing, and
   `DashboardFragment.setupClock` crashed on resource 0.
3. **The original 0.88 APK is blocked.** Google Play Protect refused it because it targets an old
   Android version.

## How it fits together

| Step | Where |
| --- | --- |
| Android Auto finds the app | `CarService` in `app/src/main/AndroidManifest.xml`, categories `CATEGORY_PROJECTION` and `CATEGORY_PROJECTION_OEM`, plus `res/xml/automotive_app_desc.xml` |
| Dashboard drawn on the car screen | `MainCarActivity`, `DashboardFragment`, through the unofficial `app/libs/aauto-sdk.aar` |
| Car data | The separate VAG service (`de.vw.exlap.android`) talks to the head unit and offers the data under the action `com.github.martoreto.aauto.vex.CAR_STATS_PROVIDER` |
| Data reaches the dashboard | `CarStatsClient` from `aauto-vex-base` |

The display part uses a private, undocumented Android Auto interface. Google can remove it at any
time. The supported Android for Cars app library uses fixed templates and categories, none of which
fits a free-form gauge dashboard.

## What changed

- Build: Gradle 9.8.1, Android Gradle plugin 9.5.3, AndroidX, target 35, minimum Android 6.
- `aauto-sdk` has to be downloaded once before building, see `app/libs/README.md`. The old git submodule is gone.
- Icons are looked up in the package that owns the resources. A missing icon stays empty.
- Exported flags, visibility of other apps, foreground service type, notification permission.
- Logs moved from `/CarLogs` to `Android/data/com.mqbcoding.stats/files/CarLogs`. Uninstalling the
  app deletes them.
- Unchanged: application ID, Android Auto categories, and the contract with the VAG service.

### Look and feel (0.90.0)

- Phone: Material 3 settings with four tabs, light and dark mode, sheets with
  pictures, font samples and search. `SettingsScreen` lists every page.
- Car: larger buttons in the colour of the chosen theme.
- Leaving a screen before the data service has connected no longer crashes.
- Unchanged: gauge faces, themes, backgrounds, fonts, telemetry, and every stored setting.
  `SettingsKeptTest` compares them with the list from 0.89.0.
- Material components are for the phone only. The car SDK hosts its screens without an activity, so
  they use plain views. `CarHostTest` runs them in a similar host.
- Known and left alone: the last RPM alert is saved as `engineSpeedESWarn` but read as
  `engineSpeedESWarm` in `EngineSpeedMonitor.kt`, so changing it has no effect.

### Light and dark, neon and tyres (0.97.0)

- The car pages follow Android Auto's light and dark. `MainCarActivity` gets the change in
  `onConfigurationChanged` and puts `CarDay` or `CarNight` (`styles.xml`) on top of the theme
  (`CarLook.wear`). The log says `Android Auto is light` or `dark`. Colours in the car layouts must be
  `?attr/car…`, because resource folders such as `values-night` do not follow the car.
- By day a picture background is drawn with light and dark exchanged (`CarLook.ground`), except for the beetle, which is
  light itself. The drawn ones have a light version of their own. The theme
  dials are pictures for the dark, so they are drawn with light and dark exchanged (`CarLook.lighten`).
- The Skoda vRS dials and stopwatch no longer have the glass band across the top, and their ring is even.
- A change keeps the page, open graphs and highest values. The 3D page only changes its colours.
- The 3D car has one view for driving and standing. It used to have three, and changed when the car stopped.
- A soft shade lies under the car. Style > 3D car has neon lights (`car3dNeon`, off) and their
  colour (`car3dNeonColour`).
- Tyres show "OK" or "Check". This car sends 0 for all four pressures and no `tyreStates`, so it has
  nothing to judge them by, and the page says "No tyre data from the car". The car's own list calls the
  values actual pressures, not lost pressure. Next to other pressures, 0 is a flat tyre.

### One list of dials (0.99.0)

- Style > Look has Dial style, Dial colour (only for dials that can have one), Background, Font, and Light and dark.
- `DialPreference` is the one list. It stores nothing itself: a picture dial is `gaugeStyle` = `theme` with its name in
  `selectedTheme`, a drawn one is `gaugeStyle` alone. Choices from before are kept. The "Test" theme is not in the list.
- `carLight` is `auto` (default, follows Android Auto), `dark` or `light`. `CarLook.isDay` reads it, so every page and the
  preview follow. On automatic, the preview follows the phone.
- The stopwatch has the chosen dial too (`GaugeFace.setRound`).

### One tab for what, one for how (0.98.0)

- Phone tabs: Content (`settings_content.xml`, what the car shows), Style (`settings_style.xml`, how it
  looks), Alerts and More. No setting changed its name or its stored value.
- `CarPreview` is a small picture of the gauges in the app bar. It stays while the list scrolls, for Content
  with the names of the data and for Style with made-up numbers. A tap opens the picker for that gauge, or
  for the dial. On a phone on its side it scrolls away.
- The switches for a 3D car that moves the wrong way are in More.

### Drawn backgrounds (0.97.0)

- `GroundArt` draws ten backgrounds: carbon weave, brushed metal, quilted leather, grille mesh, racing green,
  racing red, racing stripes, mountain dusk, contour map and aurora. Each has a light version for the day,
  where the pictures give way to a plain ground. A test keeps the contrast with the text at 7 or more.
- For one more, add it to `GroundArt.NAMES` and `paint`, and to `backgrounds`, `backgroundstrings` and (as
  `@null`) `thumbs_backgrounds` in `arrays.xml`.
- They are behind the gauges, stopwatch and readings. The 3D page has its own ground.

### Dials of other makes, and the same dial on the 3D page (0.97.0)

- `BrandDial` has the colours and shapes of the eight dials, for the dark and for the light. They are only
  in the manner of those makes: no badges. `GaugeFace.drawBrand` draws them. For one more, add it there, to
  `BrandDial.of` and to `gaugeStyleEntries` and `gaugeStyleValues` in `settings_strings.xml`.
- `DriveDial` lies over the 3D page and is the dial chosen for the gauges, with its font, colour, high
  visibility and numbers. The pointer is the engine speed up to `gaugeRpmMax`, the number is the speed and
  the gear is below. The page leaves its own dial out (option `ownDial`) and calls `Android.dial(shown)`
  when the car starts to drive or stops.

### Gauge styles and polished car pages (0.97.0)

New settings on the phone. Every default keeps the look of 0.96.0.

| Where | Setting | Key |
| --- | --- | --- |
| Style > Look | Dial style: the picture dials (themes), arc, segments, needle, bar, digital, and dials in the manner of Ferrari, Porsche, Lamborghini, Mercedes-AMG, Bentley, Alfa Romeo, McLaren and Honda Type R | `gaugeStyle` |
| | Colour, for arc, segments, needle, bar and digital only | `gaugeColour` |
| Content > Scale and highest values | Speed and RPM go up to | `gaugeSpeedMax`, `gaugeRpmMax` |
| Content > Car pages | Opens with | `firstPage` |
| Style > Car pages | Stats in two columns | `statsTwoColumns` |

- The only layouts are 3 and 2 gauges. Both use the same stored choices, so everything except the centre
  gauge is the same setting. To add a style, extend `GaugeFace` and the `gaugeStyle` arrays in
  `settings_strings.xml`, and it is in the picker for both.
- `GaugeFace` draws the five new styles, on the car and in the pictures on the phone. The theme dials
  still come from SpeedView.
- Stats is sorted by name, with the unit beside the value (`CarReading`). The stopwatch lists the
  newest lap first, with its own time and the total.
- Corrected on the gauges: the accelerator was multiplied by the tank size, the steering gauge was never
  set up, the yaw rate only reached 1, and "Accurate clocks" did nothing. Small tank and accelerator
  values are in percent. Cold temperatures are blue.
- Power follows the kW/HP setting on the gauge, the small value and the 3D page. The 3D page used to
  show hp always, and choosing power as a small value used to crash the Gauges page.
- Known and left alone: pressures are always in bar on the gauges, whatever the setting says, and the
  mph conversion has not been checked.

### The car in 3D (0.95.0)

The car screen starts with a new page. The order is 3D car, Gauges, Stats, Stopwatch.

- `assets/live-car.html` draws it with WebGL in a WebView (`Car3dFragment`). It is one file with the
  model and three.js inside. Network, file and content access are off, and the page can only call
  `ready`, `failed` and `viewChanged`.
- Drag on the car to turn it, or anywhere else to change pages. The view is remembered, and stays when the car stops.
- It stops while another page is open. If WebGL is missing or the renderer stops, a message is shown
  and the other pages go on. Opening the page again tries again.
- Phone: Style > 3D car has the number plate and the country, Content has what is shown. They are kept in the
  app's settings, which Android's own backup can include, as before.
- The log has one line 30 seconds after the page opens: `Car3dFragment: 3D page: {"fps":…}`.
- `CarPageData` turns car data into what the page shows. Only values whose meaning is known from the
  existing gauges are used. A value that the car does not send, or sends as "nodata" or "error", is
  hidden (since 0.96.0). 0 is a real value and is always shown, also by the
  temperature texts of the Gauges page, which used to leave out 0 and below.
- The VAG service subscribes to everything that the car lists (`ExlapReader`), whichever page is open. It
  passes on what the car sends and never repeats a value, so a value that stays the same is not old.

| Not used | Why |
| --- | --- |
| `lightState_front`, `lightState_rear` | Only the names are known. `displayNightDesign` switches the lights |
| Hazard lights | Only off, left and right are documented for `blinkingState` |

- G-force, body lean, yaw rate and accelerator are the car's own values, never worked out from others.
  If the car names a unit, it is used. If not, lateral is taken as g, longitudinal as m/s², yaw rate as °/s,
  accelerator as 0 to 1 and brake pressure as 0 to 100, as the gauges do. The log line
  `Units named by the car:` says what the car calls them.
- **Check the directions in the car:** the dot should go right in a left bend and down when speeding up.
  If not, More has switches under "If the 3D car moves the wrong way".
- `wheelAngle` is taken as positive to the left, as the gauge and the dashboard do. A variable name in
  `WheelStateMonitor` suggests the opposite. **Check in the car: the front wheels must turn the same
  way as the real ones.**
- Measured in the Desktop Head Unit on 29 December 2026: 30 pictures a second (its own limit) at the
  highest quality on an Adreno 810, without car data. The real head unit is not measured yet.
- Debug builds have `TestCarActivity` and `TestCarData`, which show the pages with made-up data on an
  emulator. They are in `src/debug` and not in the release.

### One dashboard, stats and a stopwatch (0.94.0)

The car screen has three pages: Gauges, Stats and Stopwatch. There is no menu.

- Swipe to change pages, or tap a dot, or turn the knob to a dot and press it. The next page is on the
  right, and after the last one the first one comes back (`CarPages`, `SwipeLayout`, `PageDots`).
- The pages stay loaded, so the stopwatch, its laps, the graphs and the place in the list are kept. The
  open page also comes back when the car screen is created again.
- Details of a value in Stats have a Back button. Swiping or tapping a dot leaves them too.
- Gauges shows 3 or 2 gauges, chosen on the phone (`threeGauges`, 3 by default). Both use the choices
  of the old Dashboard 1. With 2 gauges the centre choice is hidden but kept.
- Removed: dashboards 2 to 5, the two-gauge dashboard, titles, the consumption and service pages,
  Credits on the car screen, and navigation instructions. Credits and the licence are on the phone
  under More > About.
- Stored settings of removed pages are not deleted, only no longer read. `SettingsKeptTest` lists them.
  A gauge that was set to navigation instructions shows its usual value.
- Navigation instructions were removed because Google Maps posted no navigation notification while it
  ran on Android Auto (seen on 29 December 2026 with Maps 26.51 and Android Auto 18.3 in the Desktop
  Head Unit). The app no longer has a notification service.

### Simpler car screen (0.91.0)

- The title, the line and the arrows are gone.
- The line is part of the background pictures. `CarLook.background` uses them from below the line, so
  the files are unchanged. The phone preview does the same.
- The gauges are centred in the free height, so the lower small values are no longer cut off at 384
  pixels. With the proximity option they used to slide; now they stay and only the labels appear.

## Build

Needs JDK 21 and Android SDK platform 36. Put the SDK path in `local.properties` as `sdk.dir=…`.

    export JAVA_HOME=$(/usr/libexec/java_home -v 21)
    ./gradlew :app:assembleRelease

Result: `app/build/outputs/apk/release/app-release.apk`

Signing is read from `../signing/keystore.properties` (`storeFile`, `storePassword`, `keyAlias`,
`keyPassword`), or from the file given with `-PsigningProperties=…`. Without it the APK is unsigned.
**Back up the signing folder.** Android only accepts an update signed with the same key.

`./gradlew :app:testDebugUnitTest` checks the settings and draws every screen to `app/build/screens`.

`./gradlew :app:lintRelease` stops on three findings that were already in the original code: one
indentation, one stray comment in `rounded_corner.xml`, and a receiver that is only enabled on
Android 8 and later.

## Install

1. Keep the VAG service installed.
2. Install the release APK through the phone's own installer, with Google Play recorded as the
   source. Unlock the phone, connect it by USB and run this from the repository folder, with `adb`
   on the PATH:

       N=performance-monitor.apk
       adb push app/build/outputs/apk/release/app-release.apk /sdcard/Download/$N
       adb shell content call --uri content://media --method scan_file --arg /storage/emulated/0/Download/$N
       ID=$(adb shell "content query --uri content://media/external/file --projection _id --where \"_display_name='$N'\"" | sed -n 's/.*_id=\([0-9]*\).*/\1/p' | head -1)
       adb shell am start -a android.intent.action.INSTALL_PACKAGE -d content://media/external/file/$ID -t application/vnd.android.package-archive --grant-read-uri-permission --es android.intent.extra.INSTALLER_PACKAGE_NAME com.android.vending

   Tap Install or Update on the phone, then check the record:

       adb shell dumpsys package com.mqbcoding.stats | grep -E "installerPackageName|initiatingPackageName"

   `installerPackageName` must be `com.android.vending`, and `initiatingPackageName` must be
   `com.google.android.packageinstaller`. Then delete the APK from Downloads.

   **Do not use `adb install` for the car**, not even with `-i com.android.vending`. It records
   `com.android.shell` as the initiator, and Android Auto 18.3 then blocks the app. A later
   `adb install` also undoes a good record.
3. If Play Protect blocks it, stop and note the exact text.
4. Open Performance Monitor on the phone and answer the permission questions, including the car data
   one. Gauge settings start at their defaults, because this is a different app from the AAAD copy.
5. In Android Auto, open Customize launcher and check that the app is listed and ticked. The AAAD
   copy has the same name.

## Test plan

| Check | Expected |
| --- | --- |
| Phone: open the settings screen | Opens, and themes and backgrounds can be picked |
| Launcher: Customize launcher | Listed and ticked, no `Package DENIED` line |
| Car: open the dashboard | Gauges and icons appear, no crash |
| Car: engine running, a few minutes | Values change |
| Car: swipe left and right beside the car, tap the dots | 3D car, Gauges, Stats, Stopwatch, and round again |
| Car: drag on the 3D car | It turns, and the page stays |
| Car: stop after driving | The view of the 3D car stays |
| Car: Android Auto changes to light or dark | Every page follows |
| Car: steer left and right, indicate, brake, reverse | The 3D car does the same |
| Car: swipe in from the left edge | No side menu opens |
| Car: unplug and plug in again | Dashboard and data come back |

After a car test, without disconnecting the phone from power or restarting it:

    adb logcat -d -v time | grep -iE "CAR.VALIDATOR|mqbcoding|DashboardFragment|CarStats|exlap|AndroidRuntime"

## Try it on the Mac, without the car

Google's Desktop Head Unit shows Android Auto in a window, using the phone. It is installed in
`~/Library/Android/sdk/extras/google/auto`. It has no live car data and skips Android Auto's install
check, so a pass there does not prove that a car will list the app.

1. Phone, unlocked and on USB: Android Auto settings, three-dot menu, **Start head unit server**.
2. On the Mac:

       ~/Library/Android/sdk/platform-tools/adb forward tcp:5277 tcp:5277
       cd ~/Library/Android/sdk/extras/google/auto && ./desktop-head-unit

3. When done, type `quit`, run `adb forward --remove tcp:5277`, and stop the server in the same
   phone menu.

In the console, `screenshot file.png` saves the screen and `tap x y` clicks. The tap scale has
differed between runs (1 or 0.75 of the screenshot's coordinates), so try one tap and look first.

## Troubleshooting

- **Only "No new messages" in the car:** Android Auto has blocked the app's own screen and opened it as
  a messaging app instead. Install it again as described under Install.
- **Not listed in Android Auto:** look for `CAR.VALIDATOR` lines. `DENIED` means the install record.
- **Crash:** see the `AndroidRuntime` lines, or `crashlog_*.log` in the log folder above.
- **Dashboard opens but shows no data:** open the VAG service's app info. A force-stopped service
  stays off until something starts it. Check that both apps have the car data permission.

## Rollback

Uninstall `com.mqbcoding.stats`. The AAAD copy is a separate app and stays. For the original source,
as jilleb left it: `git switch --detach c47ca0e`.

## Tested in the car

After the reinstall through the phone's installer, the app opened in the car and everything was
reported working (December 2026, version 0.96.0, Android Auto 18.3). These were not reported one by one:

- The knob on the head unit, and that no side menu opens from the edge.
- The 3D page: directions of steering, G-force, indicators and lights, which values the car sends, and
  the frame rate on the head unit.
