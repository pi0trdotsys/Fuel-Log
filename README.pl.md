<div align="center">

<img src="docs/icon.svg" width="96" alt="">

# Fuel Log

**Mówi, ile jeszcze przejedziesz i kiedy zatankować, na podstawie Twoich tras i prawdziwego spalania.**

[🇬🇧 English](README.md) · 🇵🇱 Polski

[![CI](https://github.com/pi0trdotsys/Fuel-Log/actions/workflows/ci.yml/badge.svg)](https://github.com/pi0trdotsys/Fuel-Log/actions/workflows/ci.yml)
![Android 10+](https://img.shields.io/badge/Android-10%2B-3DDC84?logo=android&logoColor=white)
[![Licencja](https://img.shields.io/github/license/pi0trdotsys/Fuel-Log)](LICENSE)

[Historia zmian](CHANGELOG.md) · [Zgłoś problem](https://github.com/pi0trdotsys/Fuel-Log/issues)

</div>

Fuel Log to aplikacja na Androida dla jednego auta. Tankowania wpisujesz ręcznie: litry i zapłaconą kwotę. Podróże aplikacja zapisuje, gdy telefon jest połączony z autem, albo dodajesz je ręcznie. Ten sam dziennik jest na telefonie i na ekranie auta w Android Auto.

Aplikacja jest po polsku i po angielsku. Na polskim telefonie nazywa się **Tankowanie**, na innych Fuel Log.

## Zrzuty ekranu

![Cztery ekrany telefonu: zasięg i rada z powodami, statystyki, ustawienia oraz dziennik w trybie ciemnym](docs/screens/phone.png)

*Obraz wygenerowany z kodu aplikacji na przykładowych danych, a nie zrobiony na telefonie.*

## Funkcje

- **Zasięg i rada, kiedy zatankować.** Ile jeszcze przejedziesz, do którego dnia zatankować, ile litrów i za ile mniej więcej, razem z powodami.
- **Prawdziwe spalanie.** Mierzone od pełnego do pełnego baku, razem z kosztem 100 km i przybliżonym kosztem każdej podróży.
- **Automatyczny zapis tras, jeśli chcesz.** Gdy telefon jest połączony z autem, GPS mierzy dystans, czas, prędkość, gwałtowne hamowania i przyspieszenia.
- **Szybkie wpisy.** Podróż to jedna liczba albo jedno dotknięcie dla najczęstszych dystansów. Tankowanie to litry, kwota i informacja, czy było do pełna; cenę za litr widać podczas wpisywania.
- **Ceny paliw.** Średnie ceny benzyny, diesla i LPG w Polsce, odświeżane co tydzień i porównane z tym, ile płacisz.
- **Statystyki.** Dystans, czas jazdy, prędkości, styl jazdy i wydatki z 30 dni, 12 miesięcy albo całego dziennika oraz wykresy: spalanie kolejnych baków, dni, w które jeździsz, i cena litra.
- **Historia podzielona na baki.** Każdy bak ma własne spalanie i dystans, a każdy wpis można poprawić lub usunąć.
- **Jedno przypomnienie na bak.** Powiadomienie, gdy pora zatankować, a nie codziennie to samo.
- **Android Auto.** Te same wpisy na ekranie auta w dwóch lub trzech krótkich krokach.
- **Po polsku i po angielsku.** Aplikacja mówi językiem telefonu albo tym, który wybierzesz w ustawieniach.
- **Aktualizacje z wnętrza aplikacji.** Zawsze z pełną listą zmian, także z pominiętych wersji.

## Jak zacząć

### Instalacja

Potrzebny jest telefon z Androidem 10 lub nowszym.

1. Pobierz plik APK ze [strony z wydaniami](https://github.com/pi0trdotsys/Fuel-Log/releases) i otwórz go na telefonie; za pierwszym razem Android poprosi o zgodę na instalację. Jeśli strona jest pusta, pierwszej wersji jeszcze nie ma: [zbuduj aplikację ze źródeł](#budowanie-ze-źródeł).
2. W **Ustawieniach** wybierz paliwo i podaj pojemność baku.
3. Zatankuj do pełna i dodaj wpis. Od tej chwili aplikacja liczy zasięg. Spalanie zmierzy przy drugim tankowaniu do pełna, a do tego czasu używa typowego spalania z ustawień.
4. Żeby trasy zapisywały się same, dotknij w ustawieniach **Wybierz auto** i zezwól na lokalizację „zawsze”. Na telefonie Xiaomi włącz jeszcze autostart aplikacji.

Prawdziwe auto uruchamia takie aplikacje tylko z zaufanego źródła, na przykład z [testów wewnętrznych](https://developer.android.com/training/cars/testing) w Google Play. Do ekranu auta samo wgranie pliku APK na telefon nie wystarczy; część na telefonie działa bez tego.

### Aktualizacja

Po otwarciu, najwyżej co 6 godzin, aplikacja sprawdza, czy jest nowa wersja, i pokazuje, co się zmieniło od tej, którą masz. Raz na dobę sprawdza też w tle, także gdy nikt jej nie otwiera, i wysyła jedno powiadomienie na wersję: z listą zmian i przyciskiem **Zaktualizuj**. Powiadomienia wyłączysz przełącznikiem w sekcji **Aktualizacje**. Dotknij **Zaktualizuj** i potwierdź, jeśli Android zapyta; dziennik zostaje. Możesz też sprawdzić ręcznie w ustawieniach. W trakcie zapisu trasy aplikacja nie proponuje aktualizacji i nie wysyła tego powiadomienia.

### Budowanie ze źródeł

Potrzebne są JDK 21 i Android SDK (platforma 37).

```bash
git clone https://github.com/pi0trdotsys/Fuel-Log.git
cd Fuel-Log
./gradlew assembleGithubDebug
```

Plik APK powstaje w `app/build/outputs/apk/github/debug/`. Ekran auta na komputerze pokaże [Desktop Head Unit](https://developer.android.com/training/cars/testing/dhu) od Google.

## Jak to działa

- **Spalanie** jest mierzone od pełnego do pełnego baku: litry dolane po pierwszym pełnym tankowaniu dzielone przez podróże wpisane pomiędzy. Tankowania nie do pełna wliczają się do bieżącego baku.
- **Kolejność wpisów.** Trasa zmierzona przez aplikację należy do baku, w którym się skończyła, więc tankowanie wpisane tuż po ruszeniu jest liczone przed nią.
- **Zasięg** to ostatni pełny bak plus dolewki minus paliwo spalone przez późniejsze podróże.
- **Termin tankowania** wynika z Twoich zwykłych kilometrów w każdy dzień tygodnia z ostatnich ośmiu tygodni. Zostawia zapas na dni większej jazdy i 15% baku w rezerwie.
- **Brakujące podróże.** Aplikacja zna tylko kilometry z dziennika, więc pominięta podróż zawyża spalanie, a pominięta od ostatniego tankowania także zasięg.
- **Ceny** zmieniają radę tylko wtedy, gdy coś mówią. W 160 tygodniach danych benzyna i diesel po spadku zwykle taniały dalej, ale zwykły wzrost niczego nie zapowiadał. Zysk jest mały: ok. 3–4 gr na litrze za tydzień czekania.
- **Źródło cen.** Pochodzą z [Weekly Oil Bulletin](https://energy.ec.europa.eu/data-and-analysis/weekly-oil-bulletin_en) Komisji Europejskiej. [Cykliczne zadanie](.github/workflows/prices.yml) zamienia go na mały plik na gałęzi `data`, a aplikacja pobiera ten plik.
- **Android Auto** pokazuje aplikację działającą na telefonie, więc oba ekrany korzystają z jednej bazy i nie ma czego synchronizować.

## Prywatność

- Bez konta, bez reklam i bez analityki.
- Dziennik zostaje na telefonie. Może go objąć kopia zapasowa Androida.
- Z trasy GPS zapisywane są tylko sumy, na przykład dystans, czas i najwyższa prędkość, nigdy jej przebieg.
- Aplikacja łączy się tylko z GitHubem: mniej więcej raz w tygodniu po plik z cenami paliw, a w wersji z GitHuba także po otwarciu i raz na dobę w tle, z pytaniem o nowe wersje. Nie wysyła niczego z dziennika; jak każda strona, GitHub widzi Twój adres IP.

## Technologie

- **Aplikacja:** Kotlin, Jetpack Compose z Material 3, Room, WorkManager.
- **Ekran auta:** Android for Cars App Library.
- **Testy:** JUnit i Robolectric, dla obliczeń oraz ekranów telefonu i auta.
- **Budowanie:** Gradle (Kotlin DSL), `minSdk 29`, `targetSdk 36`. Skrypt z cenami używa tylko biblioteki standardowej Pythona.

## Dla deweloperów

Sprawdzenia są takie same jak w CI:

```bash
./gradlew testGithubDebugUnitTest testPlayDebugUnitTest --tests '*PlayVariantTest' lintGithubDebug lintPlayDebug assembleDebug
```

Testy zapisują też obrazy ekranów w `app/build/screens/`, więc zmiany wyglądu da się obejrzeć bez telefonu. Zasady dla pull requestów opisuje [CONTRIBUTING.md](CONTRIBUTING.md) (po angielsku).

| Ścieżka | Co tam jest |
|---|---|
| `app/src/main/java/app/tankowanie/data/` | Dziennik, spalanie, zasięg, rada i ceny |
| `app/src/main/java/app/tankowanie/trip/` | Automatyczne trasy: połączenie z autem i sumy z GPS |
| `app/src/main/java/app/tankowanie/ui/`, `car/` | Ekrany telefonu i ekran Android Auto |
| `app/src/github/`, `app/src/play/` | Jedyna różnica między wariantami: aktualizacje |
| `scripts/update-prices.py` | Zamienia Weekly Oil Bulletin na plik z cenami |

**Dwa warianty.** `github` to plik APK z wydań, który aktualizuje się z wnętrza aplikacji. `play` jest do Google Play, który sam aktualizuje aplikacje i zabrania im instalować własne aktualizacje, więc ten wariant nie ma mechanizmu aktualizacji ani uprawnienia do instalowania aplikacji.

**Wydania.** Podnieś `versionName` i `versionCode` w `app/build.gradle.kts`, opisz zmiany w [CHANGELOG.md](CHANGELOG.md) i uruchom [workflow Release](.github/workflows/release.yml). Buduje, podpisuje i publikuje wariant `github`. Ten sam tekst aplikacja pokazuje przed aktualizacją i po niej.

## Status projektu

Projekt aktywny, wczesna wersja. Znane ograniczenia:

- Sprawdzone na jednym telefonie (Pixel 8 Pro, Android 17): dziennik, spalanie i aktualizacja z wnętrza aplikacji. Automatyczne trasy, Desktop Head Unit i prawdziwe auto nie były jeszcze sprawdzone; mają tylko testy automatyczne. Najbardziej dotyczy to automatycznych tras, które zależą od Bluetootha, GPS-u i oszczędzania baterii w telefonie.
- Ceny paliw to średnie krajowe, a nie ceny na konkretnej stacji.
- Dziennik tankowania nie pasuje do żadnej kategorii Android Auto w Google Play. Aplikacja deklaruje najbliższą (POI), więc publiczna wersja na auto raczej nie przejdzie weryfikacji.
- Jedno auto i jeden telefon. Wpisy można poprawiać i usuwać tylko na telefonie.

## Licencja

[MIT](LICENSE). Ceny paliw: Komisja Europejska, Weekly Oil Bulletin.
