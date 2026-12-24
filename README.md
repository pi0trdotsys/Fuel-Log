<div align="center">

<img src="docs/icon.svg" width="96" alt="">

# Fuel Log

**Tells you how far you can still drive and when to refuel, from your own trips and real fuel use.**

🇬🇧 English · [🇵🇱 Polski](README.pl.md)

[![CI](https://github.com/pi0trdotsys/Fuel-Log/actions/workflows/ci.yml/badge.svg)](https://github.com/pi0trdotsys/Fuel-Log/actions/workflows/ci.yml)
![Android 10+](https://img.shields.io/badge/Android-10%2B-3DDC84?logo=android&logoColor=white)
[![License](https://img.shields.io/github/license/pi0trdotsys/Fuel-Log)](LICENSE)

[Changelog (in Polish)](CHANGELOG.md) · [Report a problem](https://github.com/pi0trdotsys/Fuel-Log/issues)

</div>

Fuel Log is an Android app for one car. You enter refuels, that is litres and the amount you paid. Trips are recorded by the app while the phone is connected to the car, or you add them by hand. The same journal is on the phone and on the car screen in Android Auto.

The app is in English and Polish. On a phone set to Polish it is called **Tankowanie** (Refuelling).

## Screenshots

![Four phone screens: range and refuel advice with the reasons, statistics, settings, and the journal in dark mode](docs/screens/phone.en.png)

*Rendered from the app code with sample data, not photographed on a phone.*

## Features

- **Range and refuel advice.** How far you can still go, the day to refuel by, how many litres and roughly how much it will cost, with the reasons listed.
- **Real fuel consumption.** Measured from one full tank to the next, together with the cost of 100 km and an estimated cost of every trip.
- **Automatic trips, if you want them.** While the phone is connected to the car, GPS measures distance, time, speed, harsh braking and hard acceleration.
- **Quick entries.** A trip is one number, or one tap for your most frequent distances. A refuel is litres, amount and whether the tank was filled up; the price per litre shows while you type.
- **Fuel prices.** Average prices of petrol, diesel and LPG in Poland, updated weekly and compared with what you pay.
- **Statistics.** Distance, driving time, speeds, driving style and spending for 30 days, 12 months or the whole journal, with charts of the consumption per tank, the weekdays you drive and the price per litre.
- **History split into tanks.** Each tank shows its own consumption and distance, and every entry can be edited or deleted.
- **One reminder per tank.** A notification when it is time to refuel, not the same one every day.
- **Android Auto.** The same entries on the car screen in two or three short steps.
- **English and Polish.** The app follows the language of the phone, or the one you choose in the settings.
- **Updates from inside the app.** Always with the full list of changes, including those of skipped versions.

## Getting started

### Install

You need a phone with Android 10 or newer.

1. Download the APK from the [Releases page](https://github.com/pi0trdotsys/Fuel-Log/releases) and open it on the phone; the first time, Android asks you to allow installing it. If the page is empty, the first version is not out yet: [build the app yourself](#build-from-source).
2. In **Settings** choose the fuel and enter the size of the tank.
3. Refuel to a full tank and add the entry. From that moment the app counts the range. It measures the consumption at the second full refuel; until then it uses the typical value from the settings.
4. For automatic trips tap **Choose the car** in the settings and allow location all the time. On a Xiaomi phone also turn on autostart for the app.

A real car only runs apps like this one when they come from a trusted source, for example a Google Play [internal testing track](https://developer.android.com/training/cars/testing). An APK copied to the phone is not enough for the car screen; the phone part works without it.

### Update

When you open the app, at most every 6 hours, it looks for a new version and shows what has changed since the one you have. About once a day it also checks in the background, even if you never open it, and sends one notification per version, with the list of changes and an **Update** button. A switch in the **Updates** section turns the notifications off. Tap **Update** and, if Android asks, confirm; the journal stays. You can also check by hand in the settings. While a trip is being recorded, the app does not offer updates or send this notification.

### Build from source

You need JDK 21 and the Android SDK (platform 37).

```bash
git clone https://github.com/pi0trdotsys/Fuel-Log.git
cd Fuel-Log
./gradlew assembleGithubDebug
```

The APK is written to `app/build/outputs/apk/github/debug/`. To see the car screen on a computer, use Google's [Desktop Head Unit](https://developer.android.com/training/cars/testing/dhu).

## How it works

- **Consumption** is measured from one full tank to the next: litres added after the first full tank, divided by the trips entered in between. Partial refuels count towards the current tank.
- **Order of entries.** A recorded trip belongs to the tank in which it ended, so a refuel entered just after setting off still comes before that trip.
- **Range** is the last full tank plus partial refuels, minus the fuel burnt by the trips since then.
- **The refuel date** comes from your usual kilometres on each weekday over the last eight weeks. It leaves a margin for busier days and keeps 15% of the tank in reserve.
- **Missing trips.** The app knows only the kilometres in the journal, so a missing trip makes the consumption look higher, and a trip missing since the last refuel makes the range look longer.
- **Prices** change the advice only when they say something. In 160 weeks of data, petrol and diesel usually kept falling after a fall, but an ordinary rise predicted nothing. The gain is small: about 3–4 grosze per litre for a week of waiting.
- **Source of prices.** They come from the European Commission's [Weekly Oil Bulletin](https://energy.ec.europa.eu/data-and-analysis/weekly-oil-bulletin_en). A [scheduled workflow](.github/workflows/prices.yml) turns it into a small file on the `data` branch, and the app downloads that file.
- **Android Auto** shows an app that runs on the phone, so both screens use the same database and there is nothing to synchronise.

## Privacy

- No account, no ads and no analytics.
- The journal stays on the phone. Android's own backup may include it.
- Of a GPS trip only the totals are saved, such as distance, time and top speed, never the route.
- The app connects only to GitHub: about once a week for the file with fuel prices, and, in the version from GitHub, when you open it and about once a day in the background, to ask about new versions. It sends nothing from the journal; like every website, GitHub sees your IP address.

## Tech stack

- **App:** Kotlin, Jetpack Compose with Material 3, Room, WorkManager.
- **Car screen:** Android for Cars App Library.
- **Tests:** JUnit and Robolectric, for the calculations and for the phone and car screens.
- **Build:** Gradle (Kotlin DSL), `minSdk 29`, `targetSdk 36`. The price script uses only the Python standard library.

## Development

The checks are the same as in CI:

```bash
./gradlew testGithubDebugUnitTest testPlayDebugUnitTest --tests '*PlayVariantTest' lintGithubDebug lintPlayDebug assembleDebug
```

The tests also save pictures of the screens to `app/build/screens/`, so changes in the interface can be looked at without a phone. Rules for pull requests are in [CONTRIBUTING.md](CONTRIBUTING.md).

| Path | What is inside |
|---|---|
| `app/src/main/java/app/tankowanie/data/` | Journal, consumption, range, refuel advice and prices |
| `app/src/main/java/app/tankowanie/trip/` | Automatic trips: connection to the car and GPS totals |
| `app/src/main/java/app/tankowanie/ui/`, `car/` | Phone screens and the Android Auto screen |
| `app/src/github/`, `app/src/play/` | The only difference between the two variants: updates |
| `scripts/update-prices.py` | Turns the Weekly Oil Bulletin into the price file |

**Two variants.** `github` is the APK from the releases and updates itself from inside the app. `play` is for Google Play, which updates apps itself and does not allow them to install their own updates, so this variant has no updater and does not ask for the permission to install apps.

**Releases.** Raise `versionName` and `versionCode` in `app/build.gradle.kts`, describe the changes in [CHANGELOG.md](CHANGELOG.md) and run the [Release workflow](.github/workflows/release.yml). It builds, signs and publishes the `github` variant. The app shows the same text before and after an update.

## Project status

Active, early version. Known limits:

- Tried on one phone (Pixel 8 Pro, Android 17): the journal, the consumption and an update from inside the app. Automatic trips, the Desktop Head Unit and a real car have not been tried yet; they are covered only by automated tests. This matters most for automatic trips, which depend on Bluetooth, GPS and the phone's battery saving.
- Fuel prices are national averages, not prices at a particular station.
- A fuel journal does not match any Android Auto category on Google Play. The app declares the closest one (POI), so a public listing for cars is unlikely to pass review.
- One car and one phone. Entries can be edited and deleted only on the phone.

## License

[MIT](LICENSE). Fuel prices: European Commission, Weekly Oil Bulletin.
