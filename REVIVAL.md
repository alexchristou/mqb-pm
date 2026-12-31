# Reviving Performance Monitor (0.90.0)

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

- Phone: Material 3 settings with four tabs, one tab per dashboard, light and dark mode, sheets with
  pictures, font samples and search. `SettingsScreen` lists every page.
- Car: larger buttons in the colour of the chosen theme. Arrows only show when there is more than one
  dashboard. The gauges are where they were in 0.89.0. The newer ConstraintLayout needed the left one
  anchored to the top of its parent for that.
- Leaving a screen before the data service has connected no longer crashes.
- Unchanged: gauge faces, themes, backgrounds, fonts, telemetry, and every stored setting.
  `SettingsKeptTest` compares them with the list from 0.89.0.
- Material components are for the phone only. The car SDK hosts its screens without an activity, so
  they use plain views. `CarHostTest` runs them in a similar host.
- The Service page was never finished in the original app. Its switch is kept, with a note saying so.
- Known and left alone: the last RPM alert is saved as `engineSpeedESWarn` but read as
  `engineSpeedESWarm` in `EngineSpeedMonitor.kt`, so changing it has no effect.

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
- Live data from the VAG service. The last car test crashed before any arrived.
