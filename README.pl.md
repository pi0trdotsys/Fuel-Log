# Fuel Log

**Log trips and refuels on your phone or in Android Auto, the app works out the fuel consumption · Wpisuj podróże i tankowania na telefonie lub w Android Auto, a spalanie policzy aplikacja**

[🇬🇧 English](README.md) · 🇵🇱 Polski

[![CI](https://github.com/pi0trdotsys/Fuel-Log/actions/workflows/ci.yml/badge.svg)](https://github.com/pi0trdotsys/Fuel-Log/actions/workflows/ci.yml)
[![License](https://img.shields.io/github/license/pi0trdotsys/Fuel-Log)](LICENSE)

Mała aplikacja na Androida, która mówi, ile jeszcze przejedziesz i kiedy zatankować. Tankowania (litry i kwotę) wpisujesz sam, a podróże aplikacja zapisuje, gdy telefon połączy się z autem; można je też wpisać ręcznie. Ten sam dziennik jest na telefonie i na ekranie auta. Na telefonie aplikacja nazywa się **Tankowanie**.

![Ekrany telefonu: zasięg i rada, statystyki, ustawienia, tryb ciemny](docs/screens/phone.png)

*Obraz wygenerowany z kodu aplikacji na przykładowych danych.*

## Funkcje

- Zasięg, dzień, do którego warto zatankować, ile litrów i za ile, razem z listą powodów
- Opcjonalny automatyczny zapis tras: dystans, czas, prędkość i gwałtowne hamowania mierzone GPS-em, gdy telefon jest połączony z autem
- Średnie ceny paliw w Polsce, odświeżane co tydzień
- Statystyki: dystans, czas jazdy, prędkości, styl jazdy, spalanie kolejnych baków, Twoje ceny na tle średniej
- Jedno przypomnienie na bak, gdy pora zatankować
- Średnie spalanie, koszt 100 km i przybliżony koszt każdej podróży
- Historia podzielona na baki, każdy z własnym spalaniem i dystansem
- Podróż: jedna liczba albo jedno dotknięcie dla najczęstszych tras
- Tankowanie: litry, kwota i informacja, czy było do pełna; cena za litr widoczna podczas wpisywania
- Android Auto: te same wpisy w dwóch lub trzech krótkich krokach
- Aktualizacje z wnętrza aplikacji, zawsze z pełną listą zmian, także z pominiętych wersji
- Bez konta i bez analityki. Internet służy tylko do pobierania cen paliw, a w wersji z GitHuba także do sprawdzania nowych wydań w tym repozytorium; aplikacja niczego nie wysyła. Dziennik zostaje na telefonie (może go objąć kopia zapasowa Androida), a z trasy GPS zapisywane są tylko sumy, nigdy jej przebieg

## Jak to działa

- Spalanie jest mierzone od pełnego do pełnego baku: litry dolane po pierwszym pełnym tankowaniu dzielone przez podróże wpisane pomiędzy. Pierwszy wynik pojawia się po drugim tankowaniu do pełna.
- Tankowania nie do pełna wliczają się do bieżącego baku.
- Trasa zmierzona przez aplikację należy do baku, w którym się skończyła, więc tankowanie wpisane tuż po ruszeniu jest liczone przed nią.
- Aplikacja zna tylko kilometry z dziennika, więc pominięta podróż zawyża spalanie, a pominięta od ostatniego tankowania także zasięg.
- Zasięg to ostatni pełny bak plus dolewki minus paliwo spalone przez późniejsze podróże. Termin tankowania wynika z Twoich zwykłych kilometrów w każdy dzień tygodnia z ostatnich ośmiu tygodni, z zapasem na dni większej jazdy i 15% baku w rezerwie.
- Ceny zmieniają radę tylko wtedy, gdy coś mówią. W 160 tygodniach danych benzyna i diesel po spadku zwykle taniały dalej, ale zwykły wzrost niczego nie zapowiadał. Zysk jest mały: ok. 3-4 gr na litrze za tydzień czekania.
- Ceny pochodzą z [Weekly Oil Bulletin](https://energy.ec.europa.eu/data-and-analysis/weekly-oil-bulletin_en) Komisji Europejskiej. [Cotygodniowe zadanie](.github/workflows/prices.yml) zamienia je na mały plik na gałęzi `data`, a aplikacja pobiera ten plik.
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
./gradlew assembleGithubDebug
```

Plik APK powstaje w `app/build/outputs/apk/github/debug/`. Ekran auta na komputerze pokaże [Desktop Head Unit](https://developer.android.com/training/cars/testing/dhu) od Google.

Prawdziwe auto uruchamia takie aplikacje tylko z zaufanego źródła, na przykład z [testów wewnętrznych](https://developer.android.com/training/cars/testing) w Google Play. Samo wgranie pliku APK na telefon nie wystarczy.

### Dwa warianty

- `github`: plik APK z wydań. Aktualizuje się z wnętrza aplikacji.
- `play`: do Google Play, który sam aktualizuje aplikacje i zabrania im instalować własne aktualizacje. Ten wariant nie ma mechanizmu aktualizacji ani uprawnienia do instalowania aplikacji.

### Wydania

[Workflow Release](.github/workflows/release.yml) buduje i podpisuje wariant `github`, a potem go publikuje. Przed uruchomieniem podnieś `versionName` i `versionCode` w `app/build.gradle.kts` i opisz zmiany w [CHANGELOG.md](CHANGELOG.md); ten sam tekst aplikacja pokazuje przed aktualizacją i po niej.

## Znane ograniczenia

- Jeszcze nie sprawdzona na fizycznym telefonie, w Desktop Head Unit ani w aucie; na razie działa w testach automatycznych. Najbardziej dotyczy to automatycznych tras, które zależą od Bluetootha, GPS-u i oszczędzania baterii w telefonie
- Ceny paliw to średnie krajowe, a nie ceny na konkretnej stacji
- Dziennik tankowania nie pasuje do żadnej kategorii Android Auto w Google Play; aplikacja deklaruje najbliższą (POI), więc publiczna wersja na auto raczej nie przejdzie weryfikacji
- Jedno auto i jeden telefon; wpisy można poprawiać i usuwać tylko na telefonie

## Status projektu

Aktywny, wczesna wersja

## Licencja

MIT - zob. [LICENSE](LICENSE)
