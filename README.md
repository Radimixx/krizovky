# České křížovky (Android)

Offline křížovky v češtině s tajenkou – Kotlin + Jetpack Compose.

## Stažení do telefonu
Nejnovější testovací APK: **https://github.com/Radimixx/krizovky/releases/latest/download/krizovky.apk**
(každý push do `main` ho automaticky sestaví GitHub Actions).

## Co hra umí
- 16 křížovek (3 balíčky: Základní zdarma, Příroda a zvířata, Česko a pověsti), obtížnost snadná / střední / těžká
- mřížka s číslovanými slovy vodorovně i svisle, tajenka z označených políček
- vlastní česká klávesnice: vrstva **ÁČ** se všemi písmeny s diakritikou, dlouhé podržení (C → Č, S → Š, E → É…)
- zvýraznění aktivního slova, automatický posun kurzoru, klepnutím na stejné políčko se přepne směr
- záchrana: Odhalit písmeno, Odhalit slovo, Kontrola křížovky (chyby červeně + shake, smazat/opravit), Rozšířená nápověda (délka, první a poslední písmeno), Druhá šance v časovém / chybovém režimu (za mince nebo reklamu)
- mince a drahokamy, denní odměna (7denní série), denní výzva (2× mince + ◆)
- obchod: Startovní nápovědy (úr. 1–5), Bonus za přesnost (úr. 1–5), vzhledy (papír, tmavý, vysoký kontrast), zvýraznění tajenky, balíčky křížovek
- `BillingManager` + `AdManager` rozhraní; v testu `FakeBillingManager` / `FakeAdManager` (nákupy a reklamy se jen simulují)
- vše se ukládá lokálně (DataStore): rozehrané mřížky, mince, vylepšení, nastavení

## Struktura
```
app/src/main/
  assets/puzzles/        index.json + křížovky v JSON
  java/cz/radimixx/krizovky/
    data/                Models, PuzzleRepository (+AssetPuzzleRepository), SaveRepository (DataStore)
    game/                GameEngine (čistá logika), Economy (ceny, odměny, vylepšení)
    billing/ ads/        stuby pro Google Play Billing a AdMob
    ui/                  AppViewModel, theme (skiny), components (mřížka, klávesnice), screens
app/src/test/            JUnit testy (konzistence křížovek, herní logika, ukládání, odměny)
```

## Nová křížovka
Přidej JSON do `assets/puzzles/` a jeho název do `index.json` (formát viz existující soubory:
`rows` = řádky mřížky, `#` = černé pole; `clues` = slova; `secret.cells` = [řádek, sloupec] políček tajenky).
Unit test `PuzzleDataTest` ověří, že křížovka sedí.

## Android Studio
1. Z Releases stáhni `krizovky-android-studio.zip` (obsahuje Gradle wrapper) a rozbal, nebo `git clone`.
2. Android Studio → **Open** → vyber složku projektu → počkej na Gradle sync.
3. Připoj telefon (Možnosti pro vývojáře → Ladění USB) → ▶ **Run 'app'**.
4. Testy: pravým na `app/src/test` → **Run Tests**, nebo `./gradlew testDebugUnitTest`.
