This is a Netbeans Project.
Open it in Netbeans or import it in your IDE.
Android-Port (nativ, Java, keine Drittanbieter-Abhängigkeiten):
Siehe android/README.md. Build mit JDK 21 und Android SDK:
  JAVA_HOME=/home/lpfannschmidt/.local/jdk/jdk-21.0.13.1+2 \
  ANDROID_HOME=/home/lpfannschmidt/Android/Sdk \
  /home/lpfannschmidt/.local/gradle-8.11.1/bin/gradle -p android assembleDebug
APK: android/app/build/outputs/apk/debug/app-debug.apk
Steuerung: Steuerkreuz unten links = Bewegung, Angriff/Aktion/Trank unten rechts, Inventar/Menü oben rechts (Tasten: I = Inventar, E = Aktion, R = Trank, Leertaste = Angriff, Esc = Menü/Zurück).
