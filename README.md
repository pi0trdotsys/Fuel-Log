# Fuel Log

**Log trips and refuels on your phone or in Android Auto, the app works out the fuel consumption · Wpisuj podróże i tankowania na telefonie lub w Android Auto, a spalanie policzy aplikacja**

🇬🇧 English · [🇵🇱 Polski](README.pl.md)

[![CI](https://github.com/pi0trdotsys/Fuel-Log/actions/workflows/ci.yml/badge.svg)](https://github.com/pi0trdotsys/Fuel-Log/actions/workflows/ci.yml)
[![License](https://img.shields.io/github/license/pi0trdotsys/Fuel-Log)](LICENSE)

A small Android app with one job: you enter every trip (kilometres) and every refuel (litres and amount), and it calculates the rest. The same journal is available on the phone and on the car screen. The interface is in Polish and the app is called **Tankowanie** on the phone.

![Phone screens: journal, trip form, refuel form, dark mode](docs/screens/phone.png)

*Rendered from the app code with sample data; the dimmed background behind the forms is composited.*

## Features

- Average consumption, cost of 100 km and an estimated cost of every trip
- History split into tanks, each with its own consumption and distance
- Trip: one number, or one tap for the most frequent distances
- Refuel: litres, amount, and whether the tank was filled up; the price per litre is shown while typing
- Android Auto: the same entries in two or three short steps
- No account, no internet permission, no analytics; the data stays in the app's database on the phone (Android's own backup may include it)

## How it works

- Consumption is measured from one full tank to the next: litres added after the first full tank, divided by the trips entered in between. The first result appears after the second full refuel.
- Partial refuels count towards the current tank.
- The app knows only the kilometres you enter, so a forgotten trip makes the consumption look higher.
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
./gradlew assembleDebug
```

The APK is written to `app/build/outputs/apk/debug/`. For the car screen on a computer, use Google's [Desktop Head Unit](https://developer.android.com/training/cars/testing/dhu).

A real car only runs apps like this one when they are installed from a trusted source, for example a Google Play [internal testing track](https://developer.android.com/training/cars/testing). An APK copied to the phone is not enough.

## Known limitations

- Not yet tried on a physical phone, in the Desktop Head Unit or in a car; so far it is covered by automated tests
- A fuel journal does not match any Android Auto category on Google Play; the app declares the closest one (POI), so a public listing for cars is unlikely to pass review
- One car, one phone; entries can be edited and deleted only on the phone

## Project status

Active, early version

## License

MIT - see [LICENSE](LICENSE)
