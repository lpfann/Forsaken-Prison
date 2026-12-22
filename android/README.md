# Forsaken Prison – Android

Native Android-Port des Java-Swing-Roguelikes. Die Spielregeln und das
Datenmodell unter `../src/Spiel/model` werden unverändert mitkompiliert
(Gradle kopiert die Quellen zur Build-Zeit nach `app/build/generated/shared-src`);
die Ressourcen unter `../src/resources` werden als Assets unter
`resources/...` verpackt. Es gibt keine AndroidX- oder Drittanbieter-Abhängigkeiten
(nur JUnit für Unit-Tests).

## Build

Voraussetzungen:

- JDK 21: `JAVA_HOME=/home/lpfannschmidt/.local/jdk/jdk-21.0.13.1+2`
- Android SDK (Platform 35, Build-Tools 35.0.0): `ANDROID_HOME=/home/lpfannschmidt/Android/Sdk`
- Gradle 8.11.1 (Wrapper wird mitgeliefert)

```bash
export JAVA_HOME=/home/lpfannschmidt/.local/jdk/jdk-21.0.13.1+2
export ANDROID_HOME=/home/lpfannschmidt/Android/Sdk

# Debug-APK bauen
/home/lpfannschmidt/.local/gradle-8.11.1/bin/gradle -p android assembleDebug
# oder: ./android/gradlew -p android assembleDebug

# Unit-Tests ausführen
/home/lpfannschmidt/.local/gradle-8.11.1/bin/gradle -p android testDebugUnitTest
```

APK: `android/app/build/outputs/apk/debug/app-debug.apk`

## Installieren und starten

```bash
adb install -r android/app/build/outputs/apk/debug/app-debug.apk
adb shell am start -n com.lpfann.forsakenprison/.MainActivity
```

Die App ist im Landscape-Modus (`sensorLandscape`), ab Android 7.0 (API 24)
installierbar und läuft im Vollbild (immersive sticky). Während des Spiels
bleibt der Bildschirm an.

## Steuerung

Touch (Landscape):

- **Steuerkreuz unten links**: Bewegung (halten = weiterlaufen, Daumen gleiten
  lässt die Richtung wechseln; Multi-Touch-fähig).
- **Angriff** (unten rechts, groß): Monster in Blickrichtung angreifen.
- **Aktion**: Türen, Truhen und benutzbare Gegenstände benutzen.
- **Trank**: Heiltrank benutzen (es wird immer der kleinste verfügbare genommen).
- **Menü** (oben rechts): Pausenmenü (Weiterspielen, Speichern, Laden, Hilfe,
  Credits, Zum Hauptmenü, Beenden).

Hardware-Tastatur (z. B. für adb/Emulator):

- Pfeiltasten oder WASD: Bewegung
- Leertaste: Angriff
- E: Aktion
- R: Trank
- Esc: Pausenmenü
- F5: Schnellspeichern
- F9: Schnellladen

Zurück-Taste (System-Back): schließt Hilfe/Credits/Pausenmenü bzw. wechselt
Story → Menü, Spiel → Pausenmenü, Game Over → Hauptmenü, Menü → beenden.

## Speicherstand

Der Spielstand wird als Java-Serialisierung in `getFilesDir()/save.ser`
gespeichert und geladen (Datei-I/O läuft außerhalb des UI-Threads; Fehler
werden per Toast gemeldet). Gespeichert wird das vollständige `MainModel`
(Level, HP, XP, Münzen, Inventar, Karte, Entities, Dungeonlevel).

## Architektur

- `GameController`: besitzt `MainModel` und den Game-Loop-Thread (Port von
  `Spiel.Controller.Controller`), kapselt Eingaben, Speichern/Laden.
- `GameView`: Custom-View, Port von `Fieldpainter` + `Statspanel` (Sprites,
  Viewport, Fog-of-War-Cache, Entities, Effekte, HUD, Nachrichtenlog,
  Touch-Steuerung).
- `TouchControlsState`: reine Java-Zustandsmaschine für D-Pad/Multi-Touch/Buttons
  (unit-testbar).
- `MessageLog`: thread-sicherer Ringpuffer für `System.out` (unit-testbar),
  leitet Zeilen zusätzlich an `android.util.Log`.
- `MainActivity`: Menü, Story, Hilfe, Credits, Pause, Game Over, Immersive
  Fullscreen und Window-Insets.

## Tests

`gradle -p android testDebugUnitTest` führt JUnit-4-Tests aus:

- `RGBTest`: Konstanten, Equals/HashCode, Serialisierung.
- `MainModelSerializationTest`: Save/Load-Roundtrip des echten Spielmodells.
- `TouchControlsStateTest`: D-Pad, Sliden, Release, Multi-Touch, Hit-Regionen.
- `MessageLogTest`: Ringpuffer und PrintStream-Zeilenaufteilung.

## Noch offen (Runde 2)

- Inventar-Bildschirm (Taste I ist in dieser Runde bewusst nicht belegt).
- Soundausgabe.
