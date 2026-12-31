# Reviving Performance Monitor (0.96.0)

## Why it stopped working

1. **Missing from the Android Auto launcher.** Android Auto checks who installed an app. The
   installed copy was not recorded as coming from Google Play, and the phone log showed
   `CAR.VALIDATOR: Package DENIED; failed all other checks`. After the same APK was reinstalled
   with Google Play recorded as the installer, the denials stopped and the app was listed again.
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
- `aauto-sdk` is kept in the tree, because its old source is gone. See `app/libs/README.md` before sharing this repository.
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

### Gauge styles and polished car pages (after 0.96.0)

New settings on the phone. Every default keeps the look of 0.96.0.

| Where | Setting | Key |
| --- | --- | --- |
| Gauges > Gauge style | Style: theme dial, arc, segments, needle, bar, digital | `gaugeStyle` |
| | Colour, for the drawn styles only | `gaugeColour` |
| | Speed and RPM go up to | `gaugeSpeedMax`, `gaugeRpmMax` |
| Appearance > Car pages | Opens with | `firstPage` |
| | Stats in two columns | `statsTwoColumns` |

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
- Drag on the car to turn it, or anywhere else to change pages. The view is remembered.
- It stops while another page is open. If WebGL is missing or the renderer stops, a message is shown
  and the other pages go on. Opening the page again tries again.
- Phone: Appearance > 3D car has the number plate, the country and what is shown. They are kept in the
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
| `tyreStates.*` other than `OK` | Possible words not known. Low tyres are found by comparing pressures |
| `lightState_front`, `lightState_rear` | Only the names are known. `displayNightDesign` switches the lights |
| Hazard lights | Only off, left and right are documented for `blinkingState` |

- G-force, body lean, yaw rate and accelerator are the car's own values, never worked out from others.
  If the car names a unit, it is used. If not, lateral is taken as g, longitudinal as m/s², yaw rate as °/s,
  accelerator as 0 to 1 and brake pressure as 0 to 100, as the gauges do. The log line
  `Units named by the car:` says what the car calls them.
- **Check the directions in the car:** the dot should go right in a left bend and down when speeding up.
  If not, Appearance has switches under "If something moves the wrong way".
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
2. Install the APK with Google Play recorded as the installer. An ordinary install is expected to
   leave the app out of the Android Auto launcher.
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

- **Not listed in Android Auto:** look for `CAR.VALIDATOR` lines. `DENIED` means the install record.
- **Crash:** see the `AndroidRuntime` lines, or `crashlog_*.log` in the log folder above.
- **Dashboard opens but shows no data:** open the VAG service's app info. A force-stopped service
  stays off until something starts it. Check that both apps have the car data permission.

## Rollback

Uninstall `com.mqbcoding.stats`. The AAAD copy is a separate app and stays. For the original source:
`git switch master`.

## Not verified without the car

- The car showing the app. On the phone, Android Auto lists it in Customize launcher.
- The dashboard drawing on the real head unit. It does draw in the Desktop Head Unit.
- Real finger swipes and the knob on the head unit, and that no side menu opens from the edge.
- The 3D page with live data: directions of steering, indicators, lights, and which values the car sends.
- Live data from the VAG service. The last car test crashed before any arrived.
