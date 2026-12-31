# Performance Monitor for VAG Cars, revived

Live gauges from your Volkswagen, Skoda, Seat, Cupra or Audi on the Android Auto screen.

**This is an effort to bring [jilleb/mqb-pm](https://github.com/jilleb/mqb-pm) back to life:** the app
builds and runs again on current Android and Android Auto, and it has new screens in the car and on the phone.

![The car in 3D with live data, by night and by day](docs/car.png)

## Kudos to the original

This app exists because of **[jilleb](https://github.com/jilleb)**, who created Performance Monitor, designed
its many themes, and supported its users for years. Thank you for all that work, and for sharing it.
Thanks also to everyone who contributed to it, to [martoreto](https://github.com/martoreto), whose aa-stats and
VAG data service it is built on, and to [cupral](https://github.com/cupral) for keeping the Android Auto SDK available.

jilleb no longer maintains the app or gives support for it. **Please do not contact them about this version.**
Use the issues of this repository instead.

# What is new
- **Works with current versions:** updated build, libraries and permissions for current Android and Android Auto.
- **Your car in 3D:** steering, lights, indicators, G-force and body movement follow the live data.
- **One simple car screen:** swipe between the 3D car, gauges, all values, and a stopwatch with laps.
- **Light and dark:** every page follows Android Auto, or stays light or dark if you prefer.
- **More dials and backgrounds:** the original themes, five simple dials, eight inspired by sports cars, and ten new backgrounds.
- **New phone settings:** one tab for what is shown, one for how it looks, with a preview on top.

![Gauges by night and by day](docs/gauges.png)

![Settings on the phone](docs/settings.png)

All pictures show made-up values.

# Status
- Version 0.96.0 was tried in one car with Android Auto 18.3 in December 2026, and it worked.
- The newer screens, up to 0.99.0, pass the automated tests but have not been confirmed in a car yet.
- The app draws its screens through an unofficial Android Auto interface. Google can remove it at any time.
- Look at the road, not at the gauges. Set the app up while you are parked.

# Main features
- Display data from the in-car exlap channel on your infotainment screen
- Display OBD2 data from Torque
- Many OEM-styled themes and backgrounds

It was made for the Volkswagen, Skoda, Seat and Audi MIB2 units. It might also work on others, as long as they have
Android Auto and the exlap channel.

# Installation
There is no ready-made download of this version yet. The releases of the original project are the old app.

1. Get the Android Auto SDK, which is not included here: see [app/libs/README.md](app/libs/README.md).
2. Build and install the app as described in [REVIVAL.md](REVIVAL.md). A plain `adb install` is not enough for a real car.
3. Install [aauto-vex-vag](https://github.com/martoreto/aauto-vex-vag/), the service by martoreto that gets the data
   from the head unit. It does not show up in your launcher.
4. In Android Auto, turn on developer mode and "Unknown sources".
5. Open Performance Monitor on the phone and allow what it asks for, or it will not show any data.
6. Connect the phone to the car and open Performance Monitor from the Android Auto launcher.
7. For Torque data, install [Torque](https://play.google.com/store/apps/details?id=org.prowl.torque) and enable full
   plugin access in its settings.

# Known issues
Most of these were collected by the original project.

- Google blocks custom apps for Android Auto unless they are recorded as installed from Google Play. See [REVIVAL.md](REVIVAL.md#install).

- Black screen of death: On some cars it doesn't work for unknown reasons. This will not kill your car or headunit.
On Huawei and Honor devices this is a common problem, caused by a bug in their ROMs. A workaround to get OEM apps working again is to clear the Android Auto apk cache when this happens. (thanks to nerone-github for the information.)

- No data
If you don't see any data in the app, it can have various reasons:
Some cars don't provide any data to the headunit. Workaround: Use Torque with an OBD2 dongle to get data. 
Some MIB2 firmware versions don't provide data to the exlap channel.
Not all data elements are available on all cars. If one element doesn't provide data, try an other one.
Most cars do not report oil and coolant temperatures below 50.
Most cars do not report any turbo pressure. Consider yourself lucky when your car does.

- Appkillers/memory managers kill the service
Put the Vag extensions for Android Auto app in the whitelist of your memory manager.

- Phone locking causes data to stop
Some phones kill the datafeed as soon as the screen is locked. This doesn't happen with all phones.

# What to do when it's not working?
- Try choosing a different type of data in the settings app. Not all cars have all data available. Reconnect to the car after you've done this.
- Check if you have applied all rights. Did you open the settings app after installing? Did you install both APK's?
- Unplug/replug your phone and try again

# Firmware versions
These lists come from the original project and have not been checked again.

## Reported as not working
**MIB2 High:**
- VW 0245
- VW 0343
- VW 0430 
- VW 0613
- VW 0617
- VW 0751
- VW 0753
- VW 0755
- VW 1156
- VW 1427


**MIB2 Std**
- Seat 0351
- Seat 0359

**RCD330:**
- VW 5406

## Reported as working
**MIB2 Std**
- Seat 0462
- Skoda 0468

**MIB2 High:**
- VW 0814
- VW 1187
- Seat 0472
- Seat 1146
- Seat 1219
- Seat 1308
- Seat 1338
- Seat 1409
- Seat 1447
- Skoda 0468
- Skoda 1433

**MIB2.5 High**
- VW 1161
- VW 1367
- Skoda 1440

**MIB3**
MIB3 has no exlap channel, so it won't show any data.

# Licence
[GPL version 3](LICENSE.md), as the original. This is a hobby project. It is not affiliated with Google or any car maker,
and all brand names belong to their owners.
