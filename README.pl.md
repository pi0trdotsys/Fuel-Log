# Fuel Log

**Log trips and refuels on your phone or in Android Auto, the app works out the fuel consumption · Wpisuj podróże i tankowania na telefonie lub w Android Auto, a spalanie policzy aplikacja**

[🇬🇧 English](README.md) · 🇵🇱 Polski

[![CI](https://github.com/pi0trdotsys/Fuel-Log/actions/workflows/ci.yml/badge.svg)](https://github.com/pi0trdotsys/Fuel-Log/actions/workflows/ci.yml)
[![License](https://img.shields.io/github/license/pi0trdotsys/Fuel-Log)](LICENSE)

Mała aplikacja na Androida do jednej rzeczy: wpisujesz każdą podróż (kilometry) i każde tankowanie (litry i kwotę), a resztę liczy ona. Ten sam dziennik jest na telefonie i na ekranie auta. Na telefonie aplikacja nazywa się **Tankowanie**.

![Ekrany telefonu: dziennik, formularz podróży, formularz tankowania, tryb ciemny](docs/screens/phone.png)

*Obraz wygenerowany z kodu aplikacji na przykładowych danych; przyciemnione tło za formularzami jest doklejone.*

## Funkcje

- Średnie spalanie, koszt 100 km i przybliżony koszt każdej podróży
- Historia podzielona na baki, każdy z własnym spalaniem i dystansem
- Podróż: jedna liczba albo jedno dotknięcie dla najczęstszych tras
- Tankowanie: litry, kwota i informacja, czy było do pełna; cena za litr widoczna podczas wpisywania
- Android Auto: te same wpisy w dwóch lub trzech krótkich krokach
- Bez konta, bez dostępu do internetu i bez analityki; dane zostają w bazie aplikacji na telefonie (może je objąć kopia zapasowa Androida)

## Jak to działa

- Spalanie jest mierzone od pełnego do pełnego baku: litry dolane po pierwszym pełnym tankowaniu dzielone przez podróże wpisane pomiędzy. Pierwszy wynik pojawia się po drugim tankowaniu do pełna.
- Tankowania nie do pełna wliczają się do bieżącego baku.
- Aplikacja zna tylko wpisane kilometry, więc pominięta podróż zawyża spalanie.
- Android Auto pokazuje aplikację działającą na telefonie, więc oba ekrany korzystają z jednej bazy Room i nie ma czego synchronizować.

## Technologie

- Kotlin, Jetpack Compose + Material 3
- Android for Cars App Library (Android Auto)
- Room jako baza danych; Robolectric do testów ekranów telefonu i auta
- Gradle (Kotlin DSL); `minSdk 29`, `targetSdk 36`

## Jak zacząć

Potrzebne: JDK 21 i Android SDK (platforma 37).

```bash
git clone https://github.com/pi0trdotsys/Fuel-Log.git
cd Fuel-Log
./gradlew assembleDebug
```

Plik APK powstaje w `app/build/outputs/apk/debug/`. Ekran auta na komputerze pokaże [Desktop Head Unit](https://developer.android.com/training/cars/testing/dhu) od Google.

Prawdziwe auto uruchamia takie aplikacje tylko z zaufanego źródła, na przykład z [testów wewnętrznych](https://developer.android.com/training/cars/testing) w Google Play. Samo wgranie pliku APK na telefon nie wystarczy.

## Znane ograniczenia

- Jeszcze nie sprawdzona na fizycznym telefonie, w Desktop Head Unit ani w aucie; na razie działa w testach automatycznych
- Dziennik tankowania nie pasuje do żadnej kategorii Android Auto w Google Play; aplikacja deklaruje najbliższą (POI), więc publiczna wersja na auto raczej nie przejdzie weryfikacji
- Jedno auto i jeden telefon; wpisy można poprawiać i usuwać tylko na telefonie

## Status projektu

Aktywny, wczesna wersja

## Licencja

MIT - zob. [LICENSE](LICENSE)
