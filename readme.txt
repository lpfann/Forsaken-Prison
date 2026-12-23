This is a Netbeans Project.
Open it in Netbeans or import it in your IDE.
Android-Port (nativ, Java, keine Drittanbieter-Abhängigkeiten):
Siehe android/README.md. Build mit JDK 21 und Android SDK (Platform 35,
Build-Tools 35.0.0):
  cd android
  ./gradlew assembleDebug
APK: android/app/build/outputs/apk/debug/app-debug.apk
Steuerung: Steuerkreuz unten links = Bewegung, Angriff/Aktion/Trank/Schuss unten rechts (Angriff/Schuss gedrückt halten = automatisch weiter angreifen/nachladen und schießen), Licht/Inventar/Menü oben rechts (Tasten: I = Inventar, L = Licht, E = Aktion, R = Trank, B = Schuss mit dem ausgerüsteten Bogen, Leertaste = Angriff, Esc = Menü/Zurück, F5 = Schnellspeichern, F9 = Schnellladen). Dynamische Beleuchtung mit Fackeln ist standardmäßig an (Licht-Button, Pausenmenü oder L schaltet sie um; Einstellung wird gespeichert). Bogen im Inventar unter "Waffen" per Benutzen ausrüsten; Hilfe im Spiel nennt alle Belegungen.
