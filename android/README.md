# Forsaken Prison – Android

Native Android-Port des Java-Swing-Roguelikes. Die Spielregeln und das
Datenmodell unter `../src/Spiel/model` werden unverändert mitkompiliert
(Gradle kopiert die Quellen zur Build-Zeit nach `app/build/generated/shared-src`);
die Ressourcen unter `../src/resources` werden als Assets unter
`resources/...` verpackt. Es gibt keine AndroidX- oder Drittanbieter-Abhängigkeiten
(nur JUnit für Unit-Tests).

## Version 1.18.0 – Bewegung, Fertigkeitenbaum und Balance

- Direktere Bewegung: kein Gleiten, konstantes Tempo, Eingabepuffer, Umkehren mitten im Schritt.
- Fertigkeitenbaum neu gestaltet und ausbalanciert, vier neue Fertigkeiten, schnelleres Mana.
- Bosse mit 2,5-facher Lebensenergie.
- Längere Wege außerhalb des Kerkers.
- Ritter: Deckung offen beim Angriff, Deckung lässt sich brechen.

## Version 1.17.1 – Korrekturen und Balance

- Ton auch im Vibrations-/Stumm-Modus des Telefons (Medienlautstärke), lauter.
- Steuerkreuz wieder an der alten Position.
- Normaler Angriff zeigt nicht mehr den Feger-Effekt.
- Gleichmäßig steigende Schwierigkeit, sicherer Start je Ebene.

## Version 1.17.0 – Bogenschütze, Biome und Klang

- Fächerschuss, Abpraller und Durchschlag im Jäger-Zweig.
- Level etwa 25 % kleiner, unterschiedliche Biome je Ebene.
- Leise Soundeffekte mit Lautstärkeregler.
- HUD am Bildschirmrand; Ausrüstungsbildschirm mit Vergleich und Erklärungen.
- Rüstung verdeckt das Gesicht nicht mehr.

## Version 1.15.0 – Kampf, Fertigkeiten, Bosse und Vermächtnis

- Ausweichrolle, Rückstoß, kritische Treffer, unterschiedliches Gegnerverhalten.
- Fertigkeitenbaum (Kämpfer, Jäger, Überlebender), aktive Fertigkeiten mit Mana.
- Boss alle 5 Ebenen mit verschlossener Truhe, ein Zwischenboss pro Ebene.
- Deutlich seltenere Truhen und Beute.
- Seelensteine, dauerhafte Verbesserungen und Rekorde.

## Version 1.14.0 – Karte und Orientierung

- Karte (Symbol oben rechts) mit hervorgehobenen unerkundeten Wegen.
- Schlüssel und Treppe leuchten; HUD zeigt den gefundenen Schlüssel.
- Kompasspfeil merkt sich Treppe und Zeit über Neustarts hinweg.
- Fehlende Treppe oder fehlender Schlüssel werden beim Laden ersetzt.

## Version 1.13.0 – Gefahr, Händler und neue Oberfläche

- Gegner greifen gleichzeitig mit eigenem Takt an, warnen vor dem Schlag,
  verfolgen schneller und kreisen den Helden ein.
- Händler pro neuem Level, verkauft Tränke und Ausrüstung gegen Münzen.
- 6 Farbpaletten und 7 Raumthemen.
- Symbol-Buttons, XP-Leiste mit Levelabzeichen, Menü „Einstellungen“.
- Kein Bloom mehr; schwebende Texte liegen über Nebel und Licht.
- Randlose Darstellung unter der Kameraaussparung.
- Behoben: Absturz beim XP-Gewinn auf Level 14, Heilung nach dem Tod.
- 408 Unit-Tests grün.

## Version 1.12.0 – Sichtkegel und neue Level

- **Pixelgenaue Sicht**: Ein Sichtpolygon aus der Mitte des Helden ersetzt die
  kachelweise Nebelkante; Sichtlinien durch Türen und um Ecken sind gerade
  und wandern beim Gehen stufenlos mit. Wände bleiben ganze Kacheln.
- **Neuer Levelgenerator**: Flure (1–2 Kacheln breit, Kreuzungen, Knicke),
  Säulenhallen, L-/T-/Kreuzräume, Nischen und Zellentrakte.
- **Mehr Wege**: mehr Türen, offene Torbögen und Rundwege; die mittlere
  Laufstrecke zwischen Räumen sinkt um etwa ein Drittel.
- **Kein Hänger mehr** beim Erzeugen eines Levels; Treppe, Schlüssel und
  Truhen versperren keinen Weg, der Start liegt abseits von Treppe und
  Monstern.
- Spielstände aus 1.11.1 bleiben ladbar.
- 378 Unit-Tests grün.

## Version 1.11.1 – Wandbeleuchtung

- **Sicht auf Wände**: Wandkacheln, die eine sichtbare Bodenkachel berühren,
  gelten als sichtbar; flache Wände und Raumecken bleiben nicht mehr
  kachelweise im Erinnerungsnebel.
- **Pixelgenaues Wandlicht**: Sichtbarkeit wird gegen die dem Licht zugewandte
  Wandfläche geprüft, mit weicher Wrap-Antwort statt reinem Lambert. Keine
  Sägezahnmuster mehr, und eine Wand wird beim Zurücktreten nicht heller.
- **Weltfeste Schatten**: Die Spielermaske wird in 1/8-Tile-Schritten berechnet
  und an ihrer Berechnungsposition gezeichnet; es läuft höchstens eine
  Anfrage gleichzeitig.
- 356 Unit-Tests grün.

## Version 1.11.0 – Neuerungen

- **Sitzung automatisch fortsetzen**: robustes Auto-Resume nach Hintergrund
  oder Prozess-Ende, Speichern atomar.
- **Physikalisch gedämpfter Heldenlichtkegel**: normalisierter quadratischer
  Abfall (inverses Quadrat) plus Lambert-Wandantwort.
- **Feger**: Fähigkeit mit breitem Frontalschlag, trifft bis zu 3 Gegner.
- **Erinnernder Nebel des Krieges**: gesehene Räume bleiben schwach sichtbar,
  aktive Entitäten bleiben bis zur erneuten Beobachtung verborgen.
- **Kompass-Wegweiser**: Pfeil zur entdeckten Treppe (nach kurzer Verzögerung /
  sobald der Schlüssel gefunden ist) bzw. zum fehlenden Schlüssel nach
  3 Minuten; Schlüssel-/Treppen-Symbol oben im HUD.
- **Weltereignisse und Pfeiltreffer** werden im selben Tick in konsistenter
  Reihenfolge verarbeitet.
- 342 Unit-Tests grün.

## Version 1.10.1 – Funktionen im Überblick

- **ANR-Fix im GPU-Welt-Handoff + 120-Hz-Backpressure**:
  Die `SurfaceTexture`-Frame-Listener beider Kanäle laufen nicht mehr auf
  dem Main-Looper, sondern auf einem eigenen `ForsakenWorldFrames`-
  `HandlerThread`; der Callback setzt nur die atomare Frame-Flagge und ruft
  `GLSurfaceView.requestRender()` direkt (exception-sicher, ohne UI-Zustand
  oder Views zu berühren). Damit blockiert ein wartender RenderThread nicht
  mehr den Main-Thread und der GL-Thread konsumiert neue Frames auch bei
  120 Hz zeitnah. `beginFrame` überspringt außerdem neue Submits, solange
  beide Kanäle noch einen nicht konsumierten Frame melden (kein
  `syncAndDraw`/keine Metadaten-Veröffentlichung in diesem Tick); der
  Frame-Thread wird mit den Kanälen sauber beendet und bei `retry()` neu
  angelegt.
- **Lokale Absturzberichte (kein automatisches Hochladen)**:
  `ForsakenPrisonApp` installiert beim Start `CrashReporter` (globaler
  `UncaughtExceptionHandler`, idempotent; vorheriger Handler wird immer
  weiter aufgerufen) und liest crash-artige Prozessenden des letzten Laufs
  (API 30+, `ApplicationExitInfo`: Java-/nativer Absturz, ANR,
  Initialisierungsfehler, Ressourcenüberlastung; normale Beendigungen
  werden ignoriert). Berichte liegen unter `files/crash_reports/`
  (`crash-<ts>.txt`, `exit-<ts>.txt`), höchstens die 10 neuesten; Exit-Gründe
  werden über den Schlüssel `(Paket, Zeitstempel, Grund)` in
  `crash_reports_seen` dedupliziert; ein `REASON_CRASH`-Exit, für den der
  eigene Handler bereits einen Java-Bericht mit Stacktrace geschrieben hat,
  erzeugt keinen doppelten Exit-Bericht. Berichte enthalten Version/Paket,
  Zeitstempel, Gerät/Android/ABIs/Display, letzten Zustand
  (`last_state.txt`), Breadcrumb-Ringpuffer (64 Einträge), Render-Debug-
  Zusammenfassung (~4 Hz aus `GameView`), Thread, Exception und Stacktrace
  bzw. Exit-Beschreibung/-Trace sowie die letzten Aktionen (Laden/Speichern/
  Schalter/Game Mode/GL-Fehler); Text wird von Steuer-/Binärzeichen befreit
  und auf ~32 KB (Exit-Trace 16 KB) gekürzt. Im Hauptmenü öffnet
  **Absturzberichte** die Liste (Zeit + Typ) mit Detailvorschau sowie
  **Teilen** (`ACTION_SEND`-Chooser), **Kopieren** (Clipboard + Toast) und
  **Schließen**; ein neuer Bericht erscheint beim nächsten Start einmalig
  automatisch. Kein Netzwerk-Upload; als Fallback bleibt `adb logcat` bzw.
  das Teilen/Kopieren des Textes.
- **Als Spiel klassifiziert + Game Mode/Game State/ADPF (Android 12+)**:
  Das Manifest setzt `android:isGame="true"`, `android:appCategory="game"`,
  `android:hardwareAccelerated="true"`, die Launcher-Kategorie
  `android.intent.category.GAME`, optionale `uses-feature`-Einträge
  (GLES 3.0, Gamepad, Touchscreen – alle `required="false"`) und verweist per
  Meta-Data `android.game_mode_config` auf `res/xml/game_mode_config.xml`
  (`supportsBatteryGameMode` + `supportsPerformanceGameMode`). Zur Laufzeit
  liest `GameModePolicy` (Android-frei, getestet) den `GameManager`-Modus
  (API 31+, alle Aufrufe gekapselt/abgesichert) und bildet ihn auf die
  Ziel-Bildrate ab: **Performance** → Display-Maximum (bis 120 Hz),
  **Akku** → 60 Hz (sofern das Display 60 Hz kann, sonst Display-Ziel),
  **Standard/Benutzerdefiniert/Nicht unterstützt** → Display-Ziel. Der Modus
  wird beim Start, in `onResume` und ~1×/s abgefragt, damit Umschalten im
  System/OnePlus-Overlay live wirkt. Der Game State wird als
  `MODE_GAMEPLAY_UNINTERRUPTIBLE` (spielend), `MODE_GAMEPLAY_INTERRUPTIBLE`
  (Pause/Inventar/Game Over) oder `MODE_CONTENT` (Menü/Story/Hilfe/Credits)
  samt `isLoading` während Speichern/Laden gemeldet. ADPF-Performance-Hinweise
  (`FrameHintSession`, `PerformanceHintManager`, API 31+) laufen im
  Game-Loop-Thread (Logic-Zeit) und im GL-Thread (Render-Zeit) und melden
  Ziel-/Arbeitsdauer; auf älteren APIs oder bei Fehlern bleiben sie No-ops.
- **Explizite Hochwiederholraten-Anforderung**: `MainActivity` setzt
  `WindowManager.LayoutParams.preferredRefreshRate` und (bei passendem Modus
  innerhalb 1 Hz, aktuelle/maximale Auflösung) `preferredDisplayModeId` über
  `applyFrameRateRequest`; `ShaderRenderView` ruft nach Surface-Aufbau und bei
  Zielratenwechsel `Surface.setFrameRate(target, FIXED_SOURCE)` (API 30+) auf.
  Zusammen mit der Game-Mode-Zielrate fordert die App 120/90 Hz aktiv an,
  statt bei 60 Hz zu bleiben; 60-Hz-Geräte bleiben unverändert.
- **Automatischer 120/90/60-Hz-Loop**: ermittelt beim Start und bei
  `onResume` die maximale Display-Wiederholrate (`DisplayManager`,
  `getSupportedModes()`; Fallback aktuelle `getRefreshRate()`, sonst 60 Hz)
  und fährt den Game-Loop mit 120 Hz (≥119,5), 90 Hz (≥89,5) oder 60 Hz
  (Zielrate auf 30–120 Hz geklemmt, Live-Wechsel per `volatile`). Die
  Simulation bleibt delta-zeitbasiert (`MainModel.getDelta()` in ms); Pause/
  Resume setzt Deadline und `setLast` weiterhin zurück, 60-Hz-Geräte laufen
  unverändert. Die effektive Zielrate folgt Game Mode + Display-Maximum.
- **Render-Debug-Overlay**: im Pausenmenü per `Render-Debug: An/Aus`
  (`render_debug_enabled`, Standard aus, persistiert) zuschaltbar. Zeigt als
  halbtransparentes Monospace-Panel über dem Spiel (alle ~4 Hz aktualisiert,
  Touch bleibt unberührt, Größe/Schrift an kleine Screens angepasst) kompakte
  Zeilen für schmale Displays (~43–45 Zeichen): Gerät/Android/ABIs,
  `Display: WxH NHz Ddpi`, `Spiel: <GameMode> | Ziel N Hz`,
  `Render: Shader <Status> | ES <Version>`, `Grid An/Aus | Licht An/Aus [GPU] |
  ADPF An/Aus`, Shader-Fehlergrund, interne Weltgröße → Viewgröße samt
  Nearest-Faktor, GPU/GL-Strings (Vendor, Renderer, Version, GLSL, MaxTex,
  Kontextversion), UI-/GL-FPS, CPU-Timings (UI, Welt, HUD) und kompakte
  GL-Timings (`GL ms | Up | Post | Scale`; 60-Frame-Fenster). GPU-Daten
  kommen im Shader-Betrieb aus `PixelShaderRenderer.onSurfaceCreated`; bei
  ausgeschaltetem Shader probt `GpuInfoProbe` einmalig einen 1×1-EGL-Pbuffer
  (ES3, Fallback ES2) im Hintergrund. Zusätzlich alle ~4 s eine kompakte
  `RenderDebug:`-Zeile im Logcat (`ForsakenPrison`). Bei ausgeschaltetem
  Debug-Overlay entsteht kein Zeichenaufwand und nur ein trivialer
  `if`-Check pro Frame. Im GPU-Weltpfad misst `Welt` den kombinierten
  HWUI-Record+Submit beider Kanäle auf dem UI-Thread und `Upload` das
  `updateTexImage` beider external-OES-Texturen samt GPU-Beleuchtung
  (Lightmap/Cutouts/Additiv) und Overlay-Blitt auf dem GL-Thread
  (`lastSubmitMs()` an der Bridge verfügbar).

- **GPU-Welt-Pixel-Pipeline (API 29+, OpenGL ES 3.0)**: standardmäßig aktiv,
  wo `Build.VERSION.SDK_INT >= 29` und `reqGlEsVersion >= 0x30000` gemeldet
  werden; im Pausenmenü live umschaltbar (`Shader: An/Aus`, `Pixelgrid:
  An/Aus`, persistiert). Auf API < 29 oder ohne ES 3 bleibt der klassische
  Canvas-Pfad aktiv (`Shader: Nicht unterstützt`). Die Low-Res-Welt (1 Texel =
  1 logischer Weltpixel, z. B. 964×400 bei 2400×996 bzw. 712×400 bei 1280×720)
  wird **nicht mehr in Software-Bitmaps gerastert**: GameView zeichnet die
  aufgeteilten Weltschichten (`drawWorldBase` / `drawWorldOverlay`) direkt per
  Canvas in zwei HWUI-`RenderNode`-Kanäle — **Basis opak** (Void, Dungeon,
  Fackeln, Entities) und **Overlay transparent** (Atmosphäre, Fog, Effekte,
  Animationen, Projektil). Je Kanal rastersiert ein eigener
  `HardwareRenderer` (RenderThread/GPU, `setOpaque(true/false)`,
  `setWaitForPresent(false)`, `syncAndDraw()`) in eine eigene `SurfaceTexture`
  (external OES, detached-Subklasse als GC-Workaround). Der GL-Thread bindet
  beide Texturen per `attachToGLContext` ein, konsumiert beide neuen Frames
  gemeinsam (`updateTexImage` + Transformationsmatrix), blittet die Basis in
  die Low-Res-Szenentextur und führt bei aktiver Beleuchtung die
  **GPU-Beleuchtung** aus: dedizierter Lightmap-FBO (`lmW × 200`) mit
  Ambient-Dunkelfarbe, DST_OUT-Cutouts für Spieler-/Fackelmasken (aus
  gecachten Masken-Bitmaps einmalig hochgeladene Texturen, LRU ≤ 96),
  premultipliziertes Lightmap-Composite über die Szene und additive
  Masken/Kern-Glows (`GL_ONE, GL_ONE`) direkt auf die Szene — exakt in der
  Blend-/Alpha-Semantik des klassischen `drawLighting` (inkl. Fallback-Radius,
  Culling, Alpha-Klemmen 0..255). Danach wird das transparente Overlay
  premultipliziert (`GL_ONE, GL_ONE_MINUS_SRC_ALPHA`) über die beleuchtete
  Szene geblendet; Fog/Atmosphäre/Effekte bleiben dadurch unbeeinflusst von
  der Beleuchtung. Kein Software-`lightBitmap`/`lightCanvas` im GPU-Pfad
  (Masken werden nicht mehr recycelt, damit der GL-Thread keine recycelten
  Bitmaps hochlädt; GC übernimmt alte Masken). GL rendert dann Bright-Pass
  (halbe Auflösung), separablen 5-Tap-Gauß-Blur (2 Iterationen), Composite in
  **Szenen-/Low-Res-Auflösung** (Farb-Grade: Kontrast 1,04, Sättigung 1,06,
  additiver Bloom mit Stärke 0,40 und Schwellen 0,55–0,90, Vignette ~28 %,
  roter Niedrig-HP-Rand ≤ 35 % HP mit klassischem Puls) und einen finalen
  Vollbild-Upscale-Pass (Nearest-Sampling, optionales Pixelgrid ~10 %
  Kantenabdunklung, bei aktiver Beleuchtung günstiges Filmkorn ~0,04 ohne
  `sin()` pro Pixel). Bei ausgeschalteter Beleuchtung werden GPU-Beleuchtung
  und Composite-Pass komplett übersprungen und die Szene (Basis + Overlay)
  direkt per Nearest-Upscale (plus optional Pixelgrid) präsentiert.
  HUD/Nachrichtenlog/Touch-Steuerung bleiben native-res Canvas-Overlays über
  der GL-Surface; bei fehlender API 29/ES 3/external-OES-Erweiterung oder
  Shader-/FBO-/SurfaceTexture-Fehlern (Log + automatischer Fallback) zeichnet
  GameView wieder komplett opak auf Canvas. Die Architektur ist damit
  GPU-nativ für die Welt (HWUI RenderNode + GLES3 lighting/Post) mit
  unverändertem Canvas-Weltlayer-Code (klassischer Pfad unverändert) und ohne
  GL-Sprite-Batching.
  Performance: `GLSurfaceView` läuft mit **`RENDERMODE_WHEN_DIRTY`** statt
  kontinuierlich – GL zeichnet nur bei neuem GPU-Frame (`OnFrameAvailable` →
  `requestRender`), Shader-Toggle/Visibility/Resume, `onSurfaceChanged` und
  Retry; pausiert/idle entstehen keine GL-Draws. Die HWUI-Submits laufen
  asynchron mit `setWaitForPresent(false)`; die Scene-Blitze ersetzen den
  früheren CPU-Bitmap-Upload (`Upload`-Timing misst `updateTexImage` beider
  Kanäle + GPU-Beleuchtung + Overlay-Blitt). Die teuren Post-FX-Operationen
  (Grade, Bloom-Sampling, Vignette, Niedrig-HP) laufen nur auf 964×400 statt
  2400×1080, der Vollbild-Pass ist ein einziger Nearest-Upscale mit optionalem
  Grid/Korn (Farbmathe mediump; Koordinaten, Pixelgrid und Korn-Hash highp,
  Korn-Bucket 0..22 auf der CPU berechnet, `fract`/Multiplikations-Hash statt
  `sin()` pro Pixel). Bloom halb aufgelöst (482×200) und ohne Beleuchtung
  komplett übersprungen, Post-FBO in Szenenauflösung (nur bei Größenwechsel
  neu angelegt), Scene-/Blit-Pfad ohne Reallokation bei gleicher Größe und
  ohne eigene Allokationen pro Frame auf dem GL-Thread (Lightmap-/Masken-
  Texturen und FBOs werden gecacht); HUD bleibt voll aufgelöst.
- Ruhiges Licht ohne Flacker-/Pulsmodulation: Fackel- und Spielerlichtmasken
  haben konstante Helligkeit/Radius (Flammensprites animieren weiter);
  der Held wirft zusätzlich einen weichen Tropfen-Glow (Fokus 1,8 Tiles voraus,
  Reichweite 7 Tiles, laterale Halbachse ~3,4 Tiles, Basislicht 5,0 Tiles,
  Profil `(1-q²)^1.5`, Stärke 1,0) in Blickrichtung, der Wände und geschlossene
  Türen respektiert. Direkt nach Laden/Drehen zeichnet eine passende
  vorberechnete gerichtete Fallback-Maske (Basis + Tropfen, 7 Tiles), bis die
  schattenwerfende Worker-Maske eintrifft.
- Dungeon-Props sind entsättigt, abgedunkelt und halbtransparent in den
  Hintergrund gemalt (wie feste Deko statt aufhebbare Items); die Kisten-
  Optik (CRATE-Frame) wird nicht mehr platziert.
- Aufhebbare Gegenstände (Schlüssel, Münzen, Herzen, Tränke) per Überlaufen
  einsammeln; auf dem Boden liegende Items werden mit Glanz hervorgehoben.
- Skelett-Bogenschützen mit Pfeilgeschossen samt Flugbahn, Trefferfeedback
  und Gegner-Kollisionen; Leichen bleiben als Bodendekoration liegen.
- Dynamischer Fog-of-War aus Sichtlinie/Sichtradius (16 Kacheln): nur Wände
  und geschlossene Türen blockieren, Entities nicht; Türen öffnen/schließen
  zeigt bzw. verdeckt Räume sofort, keine dauerhafte Raumaufdeckung.
- Schwächere Startmonster (Basis-HP vor Levelskalierung: Ork 14, Troll 8,
  Skelett 6, Besessener Mönch/Ritter 22).
- Originale Story-Texte mit überarbeiteter Absatzformatierung und
  lesbarem Zweispalten-/Scroll-Layout.
- Vollflächiger, randloser Bildschirm mit dynamischem Viewport, großem
  HP-HUD, Safe-Insets und dunklem Dungeon-Void außerhalb der Karte; der
  Spieler bleibt auch an Kartenecken mittig im Viewport.
- Dynamische Beleuchtung (schattenwerfende Fackeln/Spielerlicht),
  Atmosphäre, Partikel, Wetter-/Boden-Prozedurdeko sowie Dungeon-/Gefängnis-Props.
- Sichtbare Rüstung am Spieler-Sprite (Helm, Torso, Handschuhe, Stiefel,
  Schild) mit Tier-Tönung; Diablo-artiges Paper-Doll-Inventar mit sieben
  Ausrüstungs-Sockets, Werte-Leiste, Item-Karten mit konsistenter
  Stat-Zeile, sichtbarer Scrollleiste und dauerhaft lesbaren Socket-Namen.

## Build

Voraussetzungen:

- JDK 21 (`JAVA_HOME` gesetzt)
- Android SDK mit Platform 37 und Build-Tools 36.0.0 (`ANDROID_HOME` gesetzt)
- Gradle über den mitgelieferten Wrapper (`./gradlew`)

```bash
cd android

# Debug-APK bauen
./gradlew assembleDebug

# Unit-Tests ausführen
./gradlew testDebugUnitTest
```

APK: `android/app/build/outputs/apk/debug/app-debug.apk`

`.github/workflows/android.yml` führt Unit-Tests und `assembleDebug` bei
Pull Requests und Pushes auf `master` aus und lädt die Debug-APK als Artifact
hoch.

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
- **Angriff** (unten rechts, groß): Monster in Blickrichtung angreifen
  (gedrückt halten = automatisch weiter angreifen im Takt des
  Angriffs-Cooldowns).
- **Schuss** (über Trank, links neben Aktion): Pfeil mit dem ausgerüsteten
  Bogen in Blickrichtung schießen (gedrückt halten = automatisch
  nachladen/schießen im Takt des Bogen-Cooldowns). Der Bogen wird im Inventar
  unter „Waffen“ angezeigt und per **Benutzen** ausgerüstet; ohne ausgerüsteten
  Bogen erscheint ein Hinweis im Nachrichtenlog.
- **Aktion**: Türen, Truhen und benutzbare Gegenstände benutzen.
- **Trank**: Heiltrank benutzen (es wird immer der kleinste verfügbare genommen).
- **Licht** (oben rechts, links neben Inventar): schaltet die dynamische
  Beleuchtung ein/aus (Standard: an; Zustand wird persistiert). Bei
  ausgeschalteter Beleuchtung ist der Button abgedunkelt und das Spiel zeigt
  wieder den klassischen hellen Look (Fog-of-War bleibt, inklusive weich
  gefeathertem Nebel). Bei aktiver Beleuchtung: tiefes kühles Ambient,
  schattenwerfende Lichtmasken für Fackeln (warm, konstant hell ohne
  Flackern) und Spieler (kühl, klarer Halo um 5,0 Tiles plus weicher
  gerichteter Tropfen-Glow mit Fokus 1,8 Tiles voraus, 7 Tiles Reichweite,
  lateraler Halbachse ~3,4 Tiles und Profil `(1-q²)^1.5` in Blickrichtung,
  ebenfalls konstant) via DDA-Sichtbarkeit mit nahezu
  vollständiger Occlusion (nur echte Wände und geschlossene Türen blockieren;
  weiche Penumbra, hinter Wänden bleibt nur ein minimaler Rest), additive
  Lichtschicht/Bloom, weicher bilinear skalierter
  Fog-of-War (1 Pixel pro Tile), dezente Vignette, animiertes Filmkorn und
  ein pulsierender roter Rand bei ≤ 35 % HP. Zusätzlich Atmosphäre und
  Effekte nur bei aktiver Beleuchtung: langsam driftende Staubmotten,
  Fackel-Glutfunken und dezente Rauchfahnen, weiche Bodennebel-Schleier,
  Laufstaub an den Füßen bei Bewegung, pulsierender Loot-Glanz (Schlüssel/
  Münze/Herz), radiale Trefferfunken, additiver Pfeilschweif samt
  Spitzenglühen sowie weichere Treffer-Flashs.
- **Inventar** (oben rechts, links neben Menü): öffnet den Inventar-Bildschirm
  als zentriertes, deckendes Panel (0.96 der Inhaltsfläche, dunkler Scrim
  dahinter) im dunklen Leder-/Bronze-Look und pausiert das Spiel. Links zeigt
  ein Paper-Doll (Spieler-Frame 0 aus `new-player.png`, nearest-neighbour,
  Rüstungs-Tönung über `ArmorVisual`) auf einem Podest sieben Diablo-artige
  Ausrüstungs-Sockets: Helm oben, Waffe links, Bogen rechts, Rüstung mittig
  unter dem Helden, Handschuhe unten links, Schild unten rechts, Stiefel
  unten mittig. Jeder Socket zeigt Icon bzw. leeren Rahmen, Slot-Label sowie
  Itemname und Stat/Def (leer z. B. „Kein Helm“); darunter liegt eine
  Werte-Leiste mit Verteidigung/Schaden/Münzen und den Trankvorräten
  (Klein/Mittel/Groß mit Icons). Rechts befindet sich der scrollbare
  Rucksack mit Item-Anzahl im Kopf, Item-Karten (Icon, Name +Stat sowie
  konsistenter zweiter Zeile: Waffen „Schaden: X“, Bögen „Schaden: X, Rw: Y“,
  Rüstung „X Def“, Tränke mit Heil-/Manawirkung; Benutzen/Verkaufen) und
  zentriertem Leerzustand „Inventar ist leer“; Schließen sitzt im Header.
  Schließen setzt das Spiel fort; das Spiel bleibt pausiert, solange das
  Inventar offen ist. Pausenmenü und Inventar stapeln sich nicht.
  `InventoryLayout` wählt anhand der tatsächlichen Inhaltsgröße in dp das
  Standard-Layout (breite Screens, z. B. 2400x1080, 16sp Itemnamen,
  15sp Buttons, 66dp-Zeilen) oder ein kompaktes Layout (z. B. 1920x1080@420
  und 1280x720@320, kleinere Schriften/Icons, 56dp-Zeilen) mit automatisch
  verkleinerten langen Namen statt Ellipsen; Socket-Namen dürfen bei
  Bedarf auf zwei Zeilen umbrechen und schrumpfen bis auf 7sp statt zu
  clippen. Der Rucksack hat unten 10–12dp Puffer und beide Spalten nutzen
  die Framework-Default-Scrollleiste (ohne eigene Drawables/Styles);
  7dp Freiraum sind in `InventoryLayout.scrollbarInsetDp` eingerechnet.
  `InventoryDollLayout` liefert die reine Socket-/Doll-Geometrie, links und
  rechts scrollen bei Bedarf unabhängig. Der Paper-Doll samt Sockets trägt
  eine Accessibility-Zusammenfassung der Ausrüstung.
- **Menü** (oben rechts): Pausenmenü (Weiterspielen, Speichern, Laden, Hilfe,
  Credits, Zum Hauptmenü, Licht: An/Aus, Shader: An/Aus, Pixelgrid: An/Aus,
  Render-Debug: An/Aus, Beenden).

Hardware-Tastatur (z. B. für adb/Emulator):

- Pfeiltasten oder WASD: Bewegung
- Leertaste: Angriff
- B: Schuss mit dem ausgerüsteten Bogen
- E: Aktion
- R: Trank
- I: Inventar öffnen/schließen
- L: Beleuchtung an/aus
- Esc: Pausenmenü (bzw. Inventar/Hilfe/Credits schließen)
- F5: Schnellspeichern
- F9: Schnellladen

Zurück-Taste (System-Back): schließt zuerst das Inventar, dann Hilfe/Credits/
Pausenmenü bzw. wechselt Story → Menü, Spiel → Pausenmenü, Game Over →
Hauptmenü, Menü → beenden.

Sound: Effekte (Treffer, Tod, Tür, Truhe, Level-Up, Bogenschuss, Schritte) laufen über
einen SoundPool-`Observer` (`SoundPlayer`) und folgen der Schrittschritt-Kadenz
aus `Spiel.View.Sounds`; die Audioausgabe wird bei `onPause`/`onResume`
pausiert/fortgesetzt und bei `onDestroy` freigegeben.

## Entwickler-Modus

Nur in debugfähigen Builds (`assembleDebug`); sonst unsichtbar und wirkungslos.
Unter *Einstellungen → Entwickler* (Haupt- und Pausenmenü): Ebenensprung 1–30,
Teleport neben Treppe, Schlüssel, Händler, Zwischenboss, Boss und Bosstruhe,
Karten-Teleport (Kachel auf der Karte antippen), Gottmodus (wird nicht
gespeichert) und diverse Cheats. Ein Lauf, in dem gecheatet wurde, zeigt „DEV“
in der Anzeige und bringt keine Seelensteine und Rekorde. „+50 Seelensteine“
schreibt direkt gut und markiert den Lauf nicht.

Per adb (`--activity-single-top` erreicht auch die laufende App; ohne laufendes
Spiel wird ein neues gestartet):

```sh
APP=com.lpfann.forsakenprison/.MainActivity
adb shell am start --activity-single-top -n $APP --ei dev_floor 10 --es dev_tp boss --ez dev_god true
adb shell am start --activity-single-top -n $APP --ei dev_level 5 --ei dev_coins 500 --ez dev_fill true
adb shell am start --activity-single-top -n $APP --ez dev_key true --es dev_tp stairs
adb shell am start --activity-single-top -n $APP --ez dev_reveal true --ez dev_kill true
adb shell am start --activity-single-top -n $APP --ei dev_stones 50
```

`dev_tp`: `stairs`, `key`, `merchant`, `miniboss`, `boss`, `bosschest`.

## Speicherstand

Der Spielstand wird als Java-Serialisierung in `getFilesDir()/save.ser`
gespeichert und geladen (Datei-I/O läuft außerhalb des UI-Threads; Fehler
werden per Toast gemeldet). Zusätzlich speichert `onPause` den aktuellen
Spielstand automatisch und synchron als atomare tmp+rename-Datei, bevor die
App in den Hintergrund wechselt – aber nur auf dem Spielbildschirm und nicht,
solange Game Over sichtbar ist oder das Modell bereits `isGameover()` meldet
(Pausenmenü und Inventar sind erlaubt; Menü/Story/… werden nie gespeichert).
Der Controller pausiert den Loop nur für die Dauer der Serialisierung und
stellt den vorherigen Pausenzustand danach wieder her. Gespeichert wird das
vollständige `MainModel`
(Level, HP, XP, Münzen, Inventar inkl. ausgerüstetem Bogen, Karte, Entities,
Dungeonlevel). Ältere Spielstände mit inkompatiblem Klassenlayout werden
abgefangen und mit „Spielstand ist mit dieser Version nicht kompatibel“
gemeldet, statt die App abstürzen zu lassen.

Das Nachrichtenlog blendet Meldungen nach 6 Sekunden aus (die letzte Sekunde
faded der Text); Monster finden ihren Weg per BFS-Pfadsuche um Wände und
Gegenstände herum.

## Architektur

- `GameController`: besitzt `MainModel` und den Game-Loop-Thread (Port von
  `Spiel.Controller.Controller`), kapselt Eingaben, Speichern/Laden und hält
  eine Observer-Liste (`GameView` + `SoundPlayer`), die nach Neustart und Laden
  automatisch am neuen Modell registriert wird. Der Loop läuft auf einer
  festen Deadline mit der Display-Zielrate (60/90/120 Hz aus
  `TargetFps.choose`, geklemmt auf 30–120 Hz, `LoopTiming.frameNanos`,
  `LoopTiming.nextDeadline`, kein Delta-Feedback), klemmt großen Rückstand auf
  einen Tick statt nachzuholen und setzt Deadline samt `setLast` nach Pause/
  Resume zurück. Die Zielrate wird bei `onResume` und ~1×/s beim Game-Mode-
  Polling neu ermittelt und live gesetzt (`volatile`); ADPF-Hinweise laufen
  über `FrameHintSession` im Loop-Thread.
- `ModelLifecycle`: reiner Java-Helfer, der ausstehende Fog-of-War-Berechnung
  und Repaint-Markierungen vor dem Benachrichtigen der Observer abarbeitet.
- `BackgroundSavePolicy`: reine Regel für das automatische Speichern beim
  Wechsel in den Hintergrund (nur `Screen.GAME`, kein sichtbares Game Over,
  Modell nicht gameover).
- `GameView`: Custom-View, Port von `Fieldpainter` + `Statspanel` (Sprites,
  randloser dynamischer Viewport, Fog-of-War-Cache, Entities, Effekte,
  großes HP-HUD mit Sekundärzeile, Nachrichtenlog, Touch-Steuerung inkl.
  Licht-/Inventar-/Menü-Buttons oben rechts). Der Viewport zeigt immer 10
  vertikale Tiles (quadratische Pixel, `ViewportMath`), die sichtbare Breite
  folgt aus dem echten View-Seitenverhältnis (z. B. 20:9 → ~22,2 Tiles,
  16:10 → 16 Tiles); die Kamera zentriert den Spieler immer exakt im
  Viewport (auch an Kartenecken, ohne Klemmen), außerhalb der Karte
  erscheint dunkler Dungeon-Void statt UI-Grau. Das HUD (`HudLayout`) zeigt
  links oben ein großes Herz (~28–32 dp), große HP-Zeile (~20–23 sp), einen
  runden roten Gesundheitsbalken (12–13 dp hoch, ~228–240 dp breit, mit
  Niedrig-HP-Puls unter 35 %) und darunter kompakt XP/LVL/DMG/DEF/Münzen;
  es bleibt innerhalb der Safe-Insets und kollidiert nicht mit den
  Top-Right-Buttons. Der Dungeon wird beim Generieren einmal in
  `dungeonBitmap` gecacht (keine Allokationen pro Frame): 2.5D-Wände mit
  heller Oberkante, dunkler 12-px-Front, Varianten und Rissen/Moos, Boden
  mit dezenter Tönung, Haarrisse, Pfützen, Moos und Geröll an Wänden,
  weicher Wurfschatten/Kontakt-AO an Wandkanten sowie deterministische
  Dungeon-/Gefängnis-Props aus `src/resources/props.png` (20 Frames à
  32x32, davon 12 Boden-Frames (11 genutzt) wie Strohmatratze, Fass, Tisch, Hocker,
  Waffenständer, Sack, Knochen, Geröll, kaputter Stuhl, Kettenhaufen und
  Eimer – der Kisten-Frame 3 bleibt ungenutzt – an wandnahen Boden-Tiles mit
  Chebyshev-Abstand ≥ 2, ~17–19 % der Kandidaten bzw. ~90–105 Props pro
  40x40-Level; 8 Wand-Props wie vergittertes Fenster, Wandketten, Fesseln,
  Spinnweben, Hängekäfig, Moos, Wasserschaden und Gitter an Fackel-freien,
  türfernen Wand-Tiles, ~9–12 % bzw. ~31–48 pro Level; keine Props auf
  Entity-/Tür-/Treppen-Tiles, unter Entities/Beleuchtung/Nebel gecacht).
  Props laufen durch einen eigenen gecachten `propsPaint` mit gedämpfter
  ColorMatrix (Sättigung 0,50, RGB × 0,70, leichte Kühltoenung) und
  halbtransparenter Alpha (Boden 150/255, Wände 134/255), damit sie wie in
  den Dungeon gemalte Szenerie wirken statt wie aufhebbare Gegenstände.
  Basiskacheln und
  Entity-Sprites laufen durch eine einmalige Kontrast-/Sättigungs-ColorMatrix
  (Kontrast 1,14, Sättigung 1,08, +4 Helligkeit); Overlays (AO, Schatten,
  Effekte, HUD) bleiben ungefiltert. Zeichnet optional die dynamische
  Beleuchtung: Low-Res-Lightmap (Höhe 200, Breite passend zum dynamischen
  Weltspektrum, z. B. 445 px bei 20:9) mit tiefem blauschwarzem Schleier
  (Alpha ~65 %), per `DST_OUT` ausgestanzten, schattenwerfenden Lichtmasken
  (Spieler ~5,0 Tiles radial + gerichteter Tropfen bis 7 Tiles Reichweite
  und ~3,4 Tiles lateraler Halbachse, Occlusion 0,91; Fackeln ~4,2 Tiles warm mit
  0,95; beide Masken konstant hell ohne Flacker-/Pulsmultiplikation, glatte
  192er-Masken mit weicher Penumbra; Torch-LRU ≤ 32, Player-LRU ≤ 64
  Einträge, Player-Key aus Tile + Blickrichtung, damit Drehen sofort eine
  neue Maske anfordert), additiver farbiger Lichtschicht + Fackel-Kern-Bloom
  (Torch-Add-Alpha 60, Player-Add-Alpha 44), 4-Frame-Fackel-Sprites
  (`src/resources/torch.png`, 8 fps, nur Flammensprite), weichem Fog-of-War (1 Pixel/Tile,
  bilinear auf Map-Größe skaliert) danach sowie Screen-Post-FX (Vignette,
  subtiles Filmkorn, roter Niedrig-HP-Puls) vor dem HUD. Dazwischen liegt
  die gecachte Atmosphäre (26 Staubmotten, 3 Glutfunken + Rauchfahne pro
  sichtbarer Fackel, 4 Bodennebel-Schleier, Ringpuffer für 6 Laufstaub-Wolken,
  Loot-Glanz, Trefferfunken und Pfeilschweif; feste Anzahlen, keine
  Allokationen pro Frame). Einheiten werfen weiche Kontaktschatten
  (vorgefertigte 64x32-Ellipse, unter allen Sprites) und stehen mit leichtem,
  deterministischem Atem-Bob. Deaktiviert wird Beleuchtung inkl.
  Fackel-Sprites, Schleier, Masken, Glow, Atmosphäre, Partikel-Effekten und
  Post-FX komplett übersprungen; Kontaktschatten/Bodendeko bleiben.
  Ausgerüstete Rüstung ist am Spieler-Sprite sichtbar (alle vier
  Blickrichtungen, Laufen/Idle/Angriff, beide Lichtmodi): Torso- und
  Schulterplatten, Helm mit Visier/Kamm, Handschuhe, Stiefel und ein
  getönter Schild-Sprite (`resources/shield.png`) an der Seite/am Rücken;
  der Anzeige-Tier (0 keine, 1 Leder/Braun-Bronze, 2 Eisen/Blaustahl,
  3 Stahl/Silber, 4 Gold) folgt der Gesamtverteidigung und färbt die
  Overlays um. Alle Paints/ColorFilters sind gecacht, keine Allokationen
  pro Frame.
- `ArmorVisual`: reine Java-Helfer, die aus den fünf Rüstungsslots
  (Körper, Helm, Schild, Handschuhe, Stiefel) Tier (Schwellen 0/1–4/5–10/
  11–19/20+), Flags und Farbpalette deterministisch ableiten (Android-frei,
  unit-testbar). Der Snapshot (`PlayerSnap`) trägt nur die abgeleiteten
  Werte, das serialisierte Spielmodell bleibt unverändert.
- `DungeonProps`: reine Java-Helfer für deterministische Props-Platzierung
  (Boden-Props nur auf `' '` an Wänden, nicht neben Türen, Chebyshev-Abstand
  ≥ 2, hash-sortierte Auswahl ~23 % vor Abstand; Wand-Props nur auf `'*'`
  an Boden, nicht an Türen und nie auf Fackel-Tiles aus
  `LightingLayout.torchTiles`; Frame-Auswahl deterministisch mit
  Bereichs-Themen für Gefängnis/Lager/Verlies, `CRATE` wird in keinem Pool
  verwendet; `isFloorFrameUsed` prüft die Pool-Mitgliedschaft; unit-testbar).
- `HeroLightCone`: reine Java-Helfer für den gerichteten Spieler-Glow
  (Blickrichtungsvektoren aus `MainModel.Richtung`, `null`/Diagonalen fallen
  sicher zurück; weicher Tropfen aus einer um 1,8 Tiles voraus verschobenen
  Ellipse mit 7 Tiles Vorwärtsreichweite, lateraler Halbachse
  `rx * tan(33°)` ≈ 3,4 Tiles, maximal ~6,8 Tiles Gesamtbreite nahe dem Fokus
  und Taper nach außen, Profil `(1-q²)^1.5` mit Standardstärke 1,0, 0
  außerhalb von `q² >= 1`; Kombination `max(Basis, Tropfen)` mit 5,0-Tile-
  Basislicht, hinter dem Spieler dominiert das Basislicht; Android-frei,
  unit-testbar).
- `LightOcclusion`: reine Java-Helfer für schattenwerfende Lichtmasken
  (radialer Falloff `(1-(d/r)^2)^1.5` × weicher Sichtbarkeit
  `1 - strength + strength * visibility` mit DDA-Line-of-Sight, zweifach
  separierter Box-Blur als breitere Penumbra (Radius skaliert mit Maskengröße);
  nur Wände (`*`) und geschlossene Türen (`D`) blockieren, Entity-Icons und
  offene Türen sind transparent, der Ursprung darf seine eigene Zelle verlassen,
  konservative Eckprüfung gegen Diagonal-Leaks, `strength` 0..1 geklemmt,
  außerhalb des Radius exakt 0, `occluderSignature` erkennt Wand-/Tür-Änderungen
  für die Cache-Invalidierung, `computeHeroMask` kombiniert Radiallicht und
  gerichteten Kegel mit derselben Occlusion, unit-testbar). Die Masken werden
  auf einem einzelnen Daemon-Worker-Thread aus einem auf dem UI-Thread
  erstellten Map-Snapshot berechnet (Player-Cache-Key = Tile + Blickrichtung,
  LRU ≤ 64, Pending ≤ 8 mit monotoner Request-ID und 2-s-Timeout);
  bis zum Ergebnis zeichnet eine der vier vorberechneten unoccludierten
  gerichteten Fallback-Masken (Basis + Tropfen bis 7 Tiles, `HeroLightCone`
  `unoccludedMask`) passend zur Blickrichtung; Cache-/Bitmap-Änderungen
  bleiben auf dem UI-Thread (Epoch prüft auf veraltete Ergebnisse, jeder
  Abschluss räumt seinen Pending-Eintrag unabhängig von der Epoche auf).
- `Atmosphere`: reine Java-Helfer für deterministische Atmosphäre/Effekte
  (Staub-Drift/Wrap/Größe/Alpha, Glut-Zyklus/Aufstieg/Drift/Blenden,
  Rauchfahne, Nebel-Wrap, Laufstaub-Schwelle/Fade, Loot-Puls, Funkenzahl/
  -winkel/-abstand; Android-frei, unit-testbar).
- `DungeonDecor`: reine Java-Helfer für deterministische, Android-freie
  Dungeon-Deko aus Tile-Koordinaten (Boden-/Wandtönung, Risse, Pfützen nur
  auf Boden und nicht an Türen, Moos/Geröll an Wänden, Wandvarianten,
  Wandrisse/-moos; sparse Schwellen, unit-testbar).
- `LightingLayout`: reine Java-Helfer für deterministische Fackelpositionen
  (Wand-Tiles an Boden, Abstand ≥ 4 Tiles, nicht an Türen), Sichtbarkeit über
  Fog-of-War sowie Flammen-Frame (unit-testbar). Die reinen Kurven-Helfer
  `torchFlicker`/`playerPulse` bleiben für Kompatibilität/Tests erhalten,
  werden von `GameView` aber nicht mehr zur Lichtmodulation verwendet (die
  Lichtausgabe ist konstant, nur Flammensprites animieren).
- Visuelle Animationen (`GameView` + `AnimationMath`): rein aus Snapshots
  abgeleitet, ohne Spielzustand zu ändern — Truhen-Pop mit goldenem Flash und
  Funken (~650 ms), Tür-Dunst/Warm-Flash (~350 ms), grüner Heil-Ring mit
  aufsteigenden Funken bei HP-Anstieg (~600 ms), Treffer-Jitter + weiß/roter
  Flash bei Monstern, Todes-Puff beim Verschwinden (stabile Objekt-Identität,
  kein Puff bei laufenden Monstern) und goldener Burst bei „LEVEL UP!“.
  Animationen werden bei Neustart/Laden/Ebenenwechsel/Pause zurückgesetzt.
- `TouchControlsState`: reine Java-Zustandsmaschine für D-Pad/Multi-Touch/Buttons
  (unit-testbar).
- `SoundPlayer`/`SoundRule`: Android-SoundPool-Observer bzw. reine
  Nachbildung der Desktop-Soundlogik (Schrittschritt-Kadenz, unit-testbar).
- `InventoryText`: reine Textformatierung für den Inventar-Bildschirm
  (Socket-Namen/-Stats, Zeilenlabels plus konsistente zweite Stat-/
  Beschreibungszeile, Werte-Zusammenfassung, Accessibility-Ausrüstungsübersicht;
  unit-testbar); Icons werden gecacht aus `items1.png` und
  `items/<Typ> (<n>).png`, der Doll-Sprite aus Frame 0 von `new-player.png`.
- `InventoryLayout`: reine dp-Metriken für das Inventar (Standard vs. kompakt,
  Panel/Header, Doll-/Socket-Maße, Werte-Leiste, Rucksack-Zeilen und
  -Buttons, Höhenbudget, unit-testbar).
- `InventoryDollLayout`: reine Socket-Rechtecke des Paper-Dolls (Helm,
  Waffe, Bogen, Rüstung, Handschuhe, Schild, Stiefel), Doll- und
  Werte-Leisten-Fläche, Überlappungs-/Grenzen-Geometrie (unit-testbar).
- `InventoryDollView`: Canvas-View für den Helden-Sprite mit Podest,
  Vignette und Rüstungs-Tönung nach `ArmorVisual`-Tier.
- `ViewportMath`: reine Java-Helfer für den randlosen Viewport (10 feste
  Zeilen, breitenabhängige Spaltenzahl, quadratischer Tile-Maßstab,
  Kamera-Zentrierung des Spielers ohne Klemmen an Kartengrenzen,
  dynamische Lightmap-Breite mit einheitlichem Pixelmaßstab; unit-testbar).
- `HudLayout`: reine dp-Metriken für das HP-HUD (Standard vs. kompakt unter
  700 dp Breite, Herz-/HP-Schrift-/Balkenmaße, Abstand zu den
  Top-Right-Buttons und Safe-Insets, unit-testbar).
- `MessageLog`: thread-sicherer Ringpuffer für `System.out` (unit-testbar),
  leitet Zeilen zusätzlich an `android.util.Log`.
- `StoryLayout`: reine dp-Metriken für den Story-Bildschirm (Zweispalten-Layout
  auf breiten Landscape-Screens ab 660x330dp Inhalt, inkl. kompakter
  „dense“-Variante für ~682x355dp nach Cutout-/Gesten-Insets; einspaltig
  scrollbar mit sichtbarer Scrollleiste und „weiterlesen …“-Hinweis auf
  schmalen Screens wie 1280x720@320, Titel und Start bleiben fix). Die
  tatsächliche Inhaltsfläche wird nach Anwenden der Window-Insets neu
  ausgewertet und der Story-Bildschirm bei Bedarf neu aufgebaut; unit-testbar).
- `MainActivity`: Menü, Story, Inventar, Hilfe, Credits, Pause, Game Over,
  Immersive Fullscreen und Window-Insets (nur Display-Cutout + Pflicht-Gesten,
  Systemleisten sind ausgeblendet). Hält `ShaderRenderView` als unterste Ebene
  im Game-Container (GameView darüber) sowie `HardwareWorldFrame` (nur ab
  API 29), verwaltet die Shader-/Pixelgrid-Präferenzen, Pausen-Toggles,
  `onPause`/`onResume` des GL-Views, verdrahtet `OnFrameAvailable` →
  `requestRender` und gibt die GPU-Bridge in `onDestroy` frei (Renderer
  stop/destroy → Surface → SurfaceTexture). Bei `ShaderRenderView.isSupported()
  ==false` (API < 29 oder kein ES 3) oder gemeldetem HWUI-/GL-Fehler fällt sie
  automatisch auf den klassischen Canvas-Pfad zurück; erneutes Einschalten
  startet Renderer und Bridge per `retry()` neu.
- `HardwareWorldFrame` / `WorldFrameState` / `WorldLightingState`: API-29-Bridge
  mit zwei RenderNode-Kanälen (Basis opak, Overlay transparent, jeweils eigener
  HardwareRenderer + detached `SurfaceTexture`-Subklasse + Surface, `start()`,
  frischer `createRenderRequest().setWaitForPresent(false).syncAndDraw()` pro
  Kanal mit Bitmask-Auswertung (`SYNC_FRAME_DROPPED`/`SYNC_REDRAW_REQUESTED`
  unkritisch, nur `SYNC_LOST_SURFACE`/`SYNC_CONTEXT_IS_STOPPED` fatal)).
  `beginFrame`/`endFrame` zeichnen die Basis, `beginOverlayFrame`/
  `endOverlayFrame` das transparente Overlay; `WorldFrameState` veröffentlicht
  synchronisiert die Metadaten (`lowHp`, `postFx`, `pixelGrid`, `timeMs`,
  `width`, `height`, monotone Sequenz, Latest-Wins, ungültige Maße abgelehnt),
  `WorldLightingState` die Beleuchtung (enabled, premultiplizierte
  Dunkelfarbe, Lightmap-/Szenenmaße, Cutout-Quellen in Lightmap-Pixeln,
  additive Quellen in Welt-Low-Res-Pixeln, jeweils gekappt auf 48/96,
  Alpha 0..255 geklemmt/normiert, Sequenz, Latest-Wins, ohne Quellen bei
  disabled). `OnFrameAvailableListener` (eigener `ForsakenWorldFrames`-
  `HandlerThread`, nicht Main-Looper) markiert die Frame-Verfügbarkeit je
  Kanal und fordert einen GL-Draw direkt per `requestRender()` an; GL
  konsumiert beide Flaggen nur gemeinsam. Sind beide Flaggen noch gesetzt,
  überspringt `beginFrame` den nächsten Submit als Backpressure-Schutz
  (keine `syncAndDraw`-Blockade, keine neuen Metadaten). `onHidden()`
  verwirft wartende Frames, `retry()`/`release()` räumen beide Kanäle in
  AndroidX-Reihenfolge auf und beenden den Frame-Thread;
  Fehler werden geloggt und per Listener an den Main-Thread gemeldet
  (klassischer Fallback).
- `ShaderRenderView` / `PixelShaderRenderer`: GLSurfaceView (EGL 8/8/8/8,
  GLES-3-Kontext, `RENDERMODE_WHEN_DIRTY`, EGL-Kontext bei Pause erhalten)
  und der Renderer mit sechs GLSL-ES-3.0-Programmen: Blit (`#extension
  GL_OES_EGL_image_external_essl3 : require`, `samplerExternalOES`,
  `uTexMatrix` aus `SurfaceTexture.getTransformMatrix`, `uOpaque` für
  Basis/Overlay), Sprite (Masken/Glows mit `uRect`/`uTarget`/`uFlipY`/
  `uAlpha`), Lightmap-Composite, Bright, Blur, Composite in Szenenauflösung,
  Upscale auf Vollbild (Farbmathe mediump, Koordinaten/Pixelgrid/Korn highp),
  Fullscreen-Quad-VAO/VBO, zwei external-OES-Texturen (`GL_LINEAR`/`CLAMP`,
  `attachToGLContext`/`detachFromGLContext` inkl. sauberem Reattach nach
  Kontextverlust/Retry), Scene-Textur (`GL_NEAREST`, `GL_CLAMP_TO_EDGE`) mit
  Scene-FBO als Blit-Ziel (Reallokation nur bei Größenwechsel), Lightmap-FBO
  (RGBA8, linear, Größe aus dem Beleuchtungs-Snapshot, nur bei Änderung neu
  angelegt), Masken-Textur-Cache (Bitmap-Identität, LRU ≤ 96, Upload einmalig
  per `GLUtils.texImage2D`, LINEAR/CLAMP_TO_EDGE, recycelte/ungültige Bitmaps
  werden übersprungen), zwei halb-aufgelösten Bloom-FBOs (linear) und einem
  Post-FBO samt Textur in Szenenauflösung (Nearest, vollständigkeitsgeprüft),
  gecachten Uniform-Locations sowie Request-Render-Callback für
  `onSurfaceChanged`/Retry; Shader-/Link-/FBO-/Attach-/GL-Fehler werden
  geloggt und per Main-Thread-Callback gemeldet. Die Szene bleibt top-origin
  (Texture-Zeile 0 = obere Bildzeile); der OES-Blitt schreibt die Quelle mit
  Standard-Quad-UVs + SurfaceTexture-Matrix in den Scene-FBO, sodass
  Sampling/Composite/Upscale exakt der früheren Bitmap-Upload-Orientierung
  entsprechen; die GPU-Beleuchtung spiegelt `drawLighting` (Lightmap-Clear
  premultipliziert, DST_OUT-Cutouts, Premult-Composite, additives
  `GL_ONE, GL_ONE` für Masken/Glows); das Overlay wird premultipliziert
  (`GL_ONE, GL_ONE_MINUS_SRC_ALPHA`) darübergelegt. FBO-Texturen werden in
  Blur/Composite mit gespiegeltem V gelesen, die gespiegelte Post-Textur im
  Upscale ebenfalls mit gespiegeltem V, damit das Bild aufrecht bleibt.
- `ShaderPipelineMath` + Legacy `ShaderFrameRing` / `ShaderFrameBuffers`:
  Low-Res-Maße, Bloom-Halbauflösung und Niedrig-HP-Alpha-Berechnung
  (28..104/255) ohne GL testbar. `ShaderFrameRing`/`ShaderFrameBuffers`
  bleiben als historische, nicht mehr verdrahtete Software-Bitmap-Übergabe
  samt alten Tests im Baum, werden aber von `GameView`, `MainActivity` und
  `PixelShaderRenderer` nicht mehr verwendet.
- `RenderDebugStats` / `RenderDebugData` / `RenderDebugFormatter` /
  `FpsCounter` / `RollingAverage`: Android-freier Debug-Zustand mit
  synchronisierten 60-Frame-Ringfenstern, FPS-/ms-Berechnung mit Klemmen und
  Stale-Erkennung sowie deterministischer Zeilenformatierung (GPU-/GL-Zeilen
  max. zwei Zeilen, Rest geklemmt). `GameView` erfasst Gerät/Display, misst
  UI-/Welt-/HUD-Zeiten in `onDraw` und zeichnet das Panel nach HUD/Controls;
  `PixelShaderRenderer` liefert GPU-Strings aus `onSurfaceCreated` und
  GL-CPU-/Upload-/Post-/Upscale-Timings aus `onDrawFrame`; `GpuInfoProbe`
  ermittelt GPU-Daten bei klassischem Pfad per Offscreen-Pbuffer (ES3/ES2).

## Tests

`./gradlew testDebugUnitTest` (im Verzeichnis `android`) führt JUnit-4-Tests aus:

- `RGBTest`: Konstanten, Equals/HashCode, Serialisierung.
- `MainModelSerializationTest`: Save/Load-Roundtrip des echten Spielmodells.
- `ModelLifecycleTest`: Fog-of-War wird vor dem Anzeigen frisch berechnet.
- `BackgroundSavePolicyTest`: Speichern im Hintergrund nur bei aktivem Spiel,
  nicht bei sichtbarem Game Over, gameover-Modell oder auf Menübildschirmen.
- `FogOfWarTest`: dynamische Sichtlinie über offene/geschlossene Türen und
  Wände, Wanddiagonalen, transparente Entity-Icons, Bewegung ohne dauerhafte
  Aufdeckung, Sichtradius und Fog-Neuberechnung nach altem Spielstand.
- `MonsterHpTest`: gesenkte Level-1-Basis-HP und weiterhin steigende HP mit
  der Dungeonebene.
- `TouchControlsStateTest`: D-Pad, Sliden, Release, Multi-Touch, Hit-Regionen,
  Licht-/Inventar-/Menü-Buttons oben rechts, Gehalten-Zustand von Angriff/Schuss.
- `HoldAttackTest`: Auto-Wiederholen von Angriff/Schuss respektiert den
  Modell-Cooldown (mehrere Treffer, schnelleres Polling umgeht ihn nicht).
- `LightingLayoutTest`: deterministische Fackelplatzierung/Abstände,
  Wand-/Tür-Regeln, Fog-Sichtbarkeit, Flacker-/Puls-Grenzen der reinen
  Kurven-Helfer, Niedrig-HP-Puls, Flammen-Frames.
- `HeroLightConeTest`: vier Blickrichtungen, `null`-/Diagonal-/NaN-Fallback,
  Symmetrie, Achse heller als Rand, Tropfen-Profil über f=0..7, monotone
  Abnahme nach dem Fokus, Taper der Breite nach außen, 0 hinter/außerhalb
  von Reichweite (~7) und Breite (~3,5), weicher Abfall und kombinierte
  Basis+Tropfen-Maske (`max`).
- `ViewportMathTest`: 2400x1080/1280x720/1920x1080/1280x800,
  Tile-Maßstab, Spieler mittig an allen vier Kamerarändern ohne Klemmen,
  kleine Karten, winzige/schiefe Größen, Lightmap-Seitenverhältnis.
- `HudLayoutTest`: HUD-Geometrie für 2400x1080@420, 1280x720@320 (kompakt),
  1920x1080@420, Safe-Insets, Balken-/Icon-Grenzen und Nicht-Überlappung mit
  den Top-Right-Buttons.
- `LightOcclusionTest`: offene Korridore, nahezu blockierende Restlicht-Werte
  hinter Wänden (deutlich unter offenem Licht), Diagonal-Leaks, wandmontierte
  Fackel-Ursprünge, Radius-/Falloff-Monotonie, Penumbra-Zwischenwerte,
  `occlusionStrength` (0 = reines Radiallicht, monoton steigender Schatten,
  Klemmen), Occluder-Regeln (nur `*`/`D`, Entity-Icons transparent, offene
  Tür lässt Licht durch), `occluderSignature`, Determinismus, null/leere
  Karten, Spieler-Kegelmaske (Basis+Kegel, Blickrichtungswechsel, Wand/
  geschlossene Tür blockieren, weicher Rest bei Spielstärke).
- `TargetFpsTest`: Zielratenwahl aus der Display-Refresh-Rate (59/60/89,9/
  90/119/120/144 Hz, NaN/Infinity/0/negativ → 60) und Klemmen auf 30–120 Hz.
- `LoopTimingTest`: `sleepMillis`-Kompatibilität, feste 60-Hz-Deadline ohne
  Drift, Reset nach Pause, Klemmen bei großem Rückstand.
- `AtmosphereTest`: Staub-Grenzen/Determinismus, Glut-Zyklus/Aufstieg/Blenden,
  Rauch-Alpha ≤ 20, Nebel-Wrap/Breiten, Laufstaub-Schwelle und Fade,
  Loot-Glanz-Pulsbereich, begrenzte Funkenzahl/-abstände/-alpha.
- `DungeonDecorTest`: Determinismus, Tönungs-/Varianten-Grenzen, sparsame
  Verteilung von Rissen/Pfützen/Moos/Geröll/Wandvarianten, Pfützen nie auf
  Wänden oder neben Türen.
- `ArmorVisualTest`: Tier-Schwellen, Flags pro Rüstungsslot, geklemmte
  negative/übergroße Werte, deterministische Paletten/Tints.
- `DungeonPropsTest`: Determinismus, gültige Platzierung (Boden/Wand,
  Wandnähe, Türferne, Entity-Tiles frei), Boden-Abstand ≥ 2, Dichte-
  grenzen auf 40x40-Räumen, Fackel-Ausschluss, CRATE-Frame in keinem Pool
  und nie platziert, leere/null Karten.
- `AnimationMathTest`: Übergangserkennung (Truhe/Tür/HP), Fortschritts- und
  Partikelkurven, deterministische Partikel-Hashes, Todes-Puff nur bei
  verschwundenen (nicht laufenden) Monstern, beschränkter deterministischer
  Idle-Bob.
- `StoryLayoutTest`: Zweispalten-/Scroll-Umschaltung, Höhenbudget für
  2400x1080 und 1920x1080@420, Panelbreite innerhalb des Screens.
- `InventoryTextTest`: Item-/Waffen-/Bogen-/Rüstungstexte, konsistente
  zweite Stat-/Beschreibungszeile (inkl. Tränke), Socket-Name/Stat-Trennung
  und Accessibility-Ausrüstungsübersicht des Inventars.
- `InventoryLayoutTest`: Standard-/Kompaktwahl, Panel-/Spaltenbreiten,
  Zeilen-/Button-/Schriftmaße und Höhenbudget für 2400x1080, 1920x1080@420,
  1280x720@320, 600x340 und winzige Flächen.
- `InventoryDollLayoutTest`: sieben Socket-Rechtecke plus Doll/Werte-Leiste
  innerhalb der linken Spalte, keine Überlappungen, Diablo-Anordnung
  (Helm oben, Waffe links, Bogen rechts, Rüstung mittig, Handschuhe/Schild
  unten, Stiefel unten mittig), Textbreiten, Doll-Höhe und Scroll-Fallback
  für 2400x1080, 1920x1080@420, 1280x720@320 und 600x340.
- `SoundRuleTest`: Event-Zuordnung und Schrittschritt-Kadenz.
- `MessageLogTest`: Ringpuffer und PrintStream-Zeilenaufteilung.
- `CrashReportTest`: Berichtsformatierung (Kopfzeile mit Version/Gerät/
  Zustand/Aktivitätsspur, Stacktrace, Exit-Metadaten inkl. Trace),
  UTF-8-bytegenaues Kürzen mit Marker (32 KB/16 KB), Bereinigung von
  Steuer-/Binärzeichen, null-sichere Felder, Exit-Grund-Mapping,
  Listenlabel/Share-Betreff/Typ-Extraktion sowie Vorschau- und
  Breadcrumb-Grenzen.
- `RenderDebugTest`: FPS-Fenster (Rolling, Out-of-Order, Cap, Stale),
  Rolling-Average-Klemmen/Eviction, Stats-Timing-/GPU-Publish-Regeln,
  Ziel-FPS-Klemmen und Formatter (alle Zeilen inkl. `Ziel N Hz` auf der
  Display-Zeile, `Licht`/`(GPU)`-Indikator, Fehler/Unbekannt/Inaktiv,
  Klemmen/Wrap).
- `ShaderPipelineMathTest`: Low-Res-Framebuffer-Maße für 2400×996 (964×400),
  1280×720 (712×400) und weitere Seitenverhältnisse, Ungültig-/Kleinstwerte,
  Bloom-Halbauflösung sowie Niedrig-HP-Alpha-Bereich/Schwelle/Puls.
- `ShaderFrameRingTest`: drei Slots, `acquire` liefert -1 wenn voll,
  Publish/Take/Release-Roundtrip samt Parametern, Latest-Wins (älterer
  PENDING wird verworfen), ungültiges Publish, Release ignoriert Nicht-
  READING-Slots, `discardPending`/`releaseAll` schützen WRITING.
- `WorldFrameStateTest`: Metadaten-Übernahme (lowHp/Zeit geklemmt),
  Latest-Wins, Ablehnung ungültiger/zu großer Dimensionen ohne Sequenz-
  fortschritt, monotone Sequenz sowie `discard()`/`read()`-Verhalten.
- `WorldLightingStateTest`: premultiplizierte Dunkelfarbe (0xA6070A14),
  Kappen von Cutout-/Additiv-Listen (48/96) mit sicherer Trunkierung,
  Alpha-Klemmen/Runden (0..255, NaN/Inf), Lightmap-Skalierung, deaktiviertes
  Publish ohne Quellen, Ablehnung ungültiger Maße ohne Sequenzfortschritt
  sowie Latest-Wins/`discard()`.
