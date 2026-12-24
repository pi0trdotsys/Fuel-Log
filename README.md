# Fuel Log

**Log trips and refuels on your phone or in Android Auto, the app works out the fuel consumption · Wpisuj podróże i tankowania na telefonie lub w Android Auto, a spalanie policzy aplikacja**

🇬🇧 English · [🇵🇱 Polski](README.pl.md)

[![CI](https://github.com/pi0trdotsys/Fuel-Log/actions/workflows/ci.yml/badge.svg)](https://github.com/pi0trdotsys/Fuel-Log/actions/workflows/ci.yml)
[![License](https://img.shields.io/github/license/pi0trdotsys/Fuel-Log)](LICENSE)

A small Android app that tells you how far you can still drive and when to refuel. You enter refuels (litres and amount); trips are recorded by the app when the phone connects to the car, or entered by hand. The same journal is available on the phone and on the car screen. The interface is in Polish and the app is called **Tankowanie** on the phone.

![Phone screens: range and refuel advice, statistics, settings, dark mode](docs/screens/phone.png)

*Rendered from the app code with sample data.*

## Features

- Remaining range, the day to refuel by, how many litres and roughly how much it will cost, with the reasons listed
- Optional automatic trips: distance, time, speed and harsh braking measured with GPS while the phone is connected to the car
- Average fuel prices in Poland, updated weekly
- Statistics: distance, driving time, speeds, driving style, consumption per tank, your prices against the average
- One reminder per tank when it is time to refuel
- Average consumption, cost of 100 km and an estimated cost of every trip
- History split into tanks, each with its own consumption and distance
- Trip: one number, or one tap for the most frequent distances
- Refuel: litres, amount, and whether the tank was filled up; the price per litre is shown while typing
- Android Auto: the same entries in two or three short steps
- Updates from inside the app, always with the full list of changes, including those of skipped versions
- No account, no analytics. The internet is used only to download fuel prices and, in the GitHub version, to look for updates in this repository's releases; nothing is sent. The journal stays on the phone (Android's own backup may include it), and of a GPS trip only totals are saved, never the route

## How it works

- Consumption is measured from one full tank to the next: litres added after the first full tank, divided by the trips entered in between. The first result appears after the second full refuel.
- Partial refuels count towards the current tank.
- A recorded trip belongs to the tank in which it ended, so a refuel entered just after setting off still comes before that trip.
- The app knows only the kilometres in the journal, so a missing trip makes the consumption look higher, and a trip missing since the last refuel makes the range look longer.
- Range is the last full tank plus partial refuels minus the fuel burnt by the trips since then. The refuel date comes from your usual kilometres on each weekday over the last eight weeks, with a margin for busier days, and keeps 15% of the tank in reserve.
- Prices move the advice only when they say something. In 160 weeks of data, petrol and diesel usually kept falling after a fall, but an ordinary rise predicted nothing. The gain is small, about 3-4 grosze per litre for a week of waiting.
- Prices come from the European Commission's [Weekly Oil Bulletin](https://energy.ec.europa.eu/data-and-analysis/weekly-oil-bulletin_en). A [weekly workflow](.github/workflows/prices.yml) converts them to a small file on the `data` branch, and the app downloads that file.
- Android Auto shows an app that runs on the phone, so both screens use the same Room database and there is nothing to synchronise.

## Tech stack

- Kotlin, Jetpack Compose + Material 3
- Android for Cars App Library (Android Auto)
- Room for storage; Robolectric for the phone and car screen tests
- Gradle (Kotlin DSL); `minSdk 29`, `targetSdk 36`

## Getting started

Needs JDK 21 and the Android SDK (platform 37).

```bash
git clone https://github.com/pi0trdotsys/Fuel-Log.git
cd Fuel-Log
./gradlew assembleGithubDebug
```

The APK is written to `app/build/outputs/apk/github/debug/`. For the car screen on a computer, use Google's [Desktop Head Unit](https://developer.android.com/training/cars/testing/dhu).

A real car only runs apps like this one when they are installed from a trusted source, for example a Google Play [internal testing track](https://developer.android.com/training/cars/testing). An APK copied to the phone is not enough.

### Two variants

- `github`: the APK from the releases. It updates itself from inside the app.
- `play`: for Google Play, which updates apps itself and does not allow them to install their own updates. This variant has no updater and does not ask for the permission to install apps.

### Releases

The [Release workflow](.github/workflows/release.yml) builds and signs the `github` variant and publishes it. Before running it, raise `versionName` and `versionCode` in `app/build.gradle.kts` and describe the changes in [CHANGELOG.md](CHANGELOG.md); the app shows the same text before and after an update.

## Known limitations

- Not yet tried on a physical phone, in the Desktop Head Unit or in a car; so far it is covered by automated tests. This matters most for automatic trips, which depend on Bluetooth, GPS and the phone's battery saving
- Fuel prices are national averages, not prices at a particular station
- A fuel journal does not match any Android Auto category on Google Play; the app declares the closest one (POI), so a public listing for cars is unlikely to pass review
- One car, one phone; entries can be edited and deleted only on the phone

## Project status

Active, early version

## License

MIT - see [LICENSE](LICENSE)
