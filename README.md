# Espresso Professor

Nativer 10-Sekunden Espresso „Dial-In“-Tracker in **Kotlin**, **Jetpack Compose** und **Material 3 Expressive** für das **Google Pixel 11 Pro**, speziell abgestimmt auf die **Sage Barista Pro**.

---

## Architektur- & Dateiplan

- **100 % Lokal & Offline-First:** Room (SQLite) + Jetpack DataStore (Preferences), keine Cloud-Pflicht, kein Login.
- **Architektur:** MVVM + Repository-Pattern + `StateFlow` + Navigation Compose (Edge-to-Edge).
- **Sprache:** Deutsche App-UI.
- **Design-System:** Espresso-OLED-Darkmode (`#0B0908` Hintergrund, `#161210` Cards, `#D9A05B` Crema-Gold, `#B86B35` Kupfer, `#F5EFEA` Textkontrast) + `MaterialExpressiveTheme` (`MotionScheme.expressive()`) mit optionalem Theme-Switch (*Dunkel* / *System* / *Hell*).

### Modulstruktur (`app/src/main/java/com/espressoprofessor/app/`)

- `domain/`
  - `model/ShotMetrics.kt` — Brew-Ratio-, Röstalter- und deutsche Formatierungshelfer.
  - `model/BeanWithSummary.kt` — Aggregierte Hopper-/Tresor-Modelle & Delta-Baseline.
  - `engine/DialInRuleEngine.kt` — Reine Kotlin-Regel-Engine (God-Shot-Erkennung, Channeling-Schutz, Sauer/Bitter-Logik, Inner-Burr-Grenzen 1–30 / 1–10, Temperatur, Frische-Badges).
- `data/`
  - `local/entity/` — Room-Entities `Bean`, `Shot` (FK Cascade Delete) und Enums (`RoastLevel`, `BeanStatus`, `BasketType`, `ThemeMode`).
  - `local/dao/` — `BeanDao`, `ShotDao`.
  - `local/Converters.kt`, `local/EspressoDatabase.kt`.
  - `preferences/SettingsDataStore.kt` — Theme, Standard-Inner-Burr, optionaler Gemini API-Key & Modell, reaktivierte Bohnen.
  - `storage/ImageStorageManager.kt` — Clientseitige Skalierung auf max. 1080 px Kantenlänge + EXIF-Korrektur + WebP (~80 % Qualität) unter `filesDir/bean_images/`.
  - `backup/BackupModels.kt`, `backup/BackupManager.kt` — Versionierter 1-Klick-Export/Import als `.zip` (`backup.json` + `images/`) über SAF.
  - `repository/EspressoRepository.kt` — Koordiniert Delta-Vorbelegung, Shot-Logging, God-Shot-Speicherung und Wiederkauf-Modus.
- `network/`
  - `GeminiLabelScanner.kt` — Optionaler direkter OkHttp-Request an die Google Gemini `generateContent` API (`responseMimeType = "application/json"`).
- `ui/`
  - `theme/` — `Color.kt`, `Shape.kt`, `Type.kt`, `Theme.kt`.
  - `components/` — `ExpressiveStepper.kt` (haptische `-`/`+`-Stepper inkl. Long-Press), `TasteSlider.kt` (Sauer/Ausgewogen/Bitter mit starker 0-Rastung), `SegmentedPills.kt`, `BeanAvatar.kt`, `ShotProgressionChart.kt`, `ReactivateBeanDialog.kt`.
  - `screens/hopper/` — Startscreen mit aktivem Hopper-Rezept und `+ Shot`-CTA in der Daumenzone.
  - `screens/shotlog/` — 10-Sekunden Zero-Keyboard Delta-Logging + Ergebnis-Sheet.
  - `screens/vault/` — Bohnen-Tresor mit Suche, Filter und *Wieder im Hopper*.
  - `screens/beandetail/` — Bohnen-Details, God Shot, Verlaufschart & komplette Shot-Historie.
  - `screens/beaneditor/` — Bohne anlegen/bearbeiten, Kamera/Galerie + optionaler KI-Etiketten-Scan.
  - `screens/settings/` — Theme-Switch, Standard-Inner-Burr, Gemini-Konfiguration, Backup/Restore.
  - `navigation/EspressoNavGraph.kt`, `MainActivity.kt`.

---

## Build & Tests

```bash
./gradlew testDebugUnitTest
./gradlew assembleDebug
```