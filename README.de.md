# Stroboskop

[English](README.md) · **Deutsch**

<img src="docs/screenshot-de.png" width="240" alt="Bildschirmfoto der App">

Android-App (ab Android 5, Leuchte ab Android 6) zum Messen von Drehzahlen, z. B. PC-Lüfter mit einem weißen Punkt auf einem Blatt.
Blitzt wahlweise mit der Kameraleuchte oder dem Display. Ohne Berechtigungen, ohne Internet, ohne Fremdbibliotheken.
Deutsch und Englisch: Die App folgt der Systemsprache (Deutsch, sonst Englisch), unten in der App lässt sie sich fest wählen.

**Installieren:** APK aus den [Releases](https://github.com/Kmaritime/stroboskop/releases) laden und auf dem Handy öffnen.

> **Achtung:** Blitzlicht kann bei lichtempfindlicher Epilepsie Anfälle auslösen. Der Lüfter sieht stehend aus, dreht sich aber weiter. Nicht hineinfassen.

## Messen
1. Raum abdunkeln, Handy nah an den Lüfter.
2. Oben beginnen und die Blitzrate senken (Regler, Knöpfe, Lautstärketasten oder „Suchlauf“), bis **genau ein** Punkt
   stillsteht. „Merken“.
3. Weiter senken bis zum nächsten Bild mit genau einem Punkt. „Merken“. Die App zeigt die Drehzahl.

**Warum zwei Bilder?** Ein einzelner Punkt steht bei Drehzahl, Drehzahl/2, Drehzahl/3 … still. Ein Bild allein ist
mehrdeutig. Zwei benachbarte Bilder legen den Teiler fest (1200 und 800 → 2400). So lassen sich auch Drehzahlen messen,
für die die Leuchte zu langsam ist. Die beiden Bilder müssen direkt aufeinander folgen. Berücksichtigt werden Teiler bis 7.

## Grenzen
- **Leuchte:** Wie schnell sie schaltet, hängt vom Handy ab. Die Statuszeile zeigt Ist-Rate und Schwankung der
  Schaltbefehle. Eine Verzögerung in der LED-Ansteuerung selbst sieht die App nicht.
- **Display:** Ein Blitz dauert ein Bild (60 Hz: 16,7 ms, 120 Hz: 8,3 ms). Bei 1200/min dreht der Lüfter in 8,3 ms
  schon 60° weiter, der Punkt wird zum Bogen. Ohne Schwankung nur bei Bildrate/ganze Zahl (z. B. 120/6 = 20 Hz = 1200/min).
  Die App misst die echte Bildrate und nennt die nächste ruhige Rate.
- **Fairphone 3+ (29.12.2026):** Leuchte bis 3000/min ohne Aussetzer, Schaltbefehle ±0,3–1,0 ms. Display real ca. 60,4 statt 60 Hz.

## Geräte
- Android 5 und neuer, jeder Prozessor (kein nativer Code), Handy oder Tablet, jede Bildrate.
- Ohne Leuchte oder mit Android 5 bleibt der Display-Modus.
- Schaltet eine Leuchte langsam, lässt die App Blitze aus, warnt und bleibt im Takt. Dann bei niedriger Rate zwei Bilder merken.
- Bleibt die Leuchte bei kurzen Blitzen dunkel, die Blitzdauer erhöhen.

## Bauen
Nötig: JDK 17 oder 21 (`JAVA_HOME`) und das Android-SDK 35 (`ANDROID_HOME` oder `local.properties`).

    ./gradlew testReleaseUnitTest assembleRelease
APK: `app/build/outputs/apk/release/app-release.apk` (ohne eigenen Schlüssel mit dem Debug-Schlüssel des Rechners signiert;
eigener Schlüssel: `STROBOSKOP_SIGNING` zeigt auf eine Datei mit `storeFile`, `storePassword`, `keyAlias`)

- `Rechnung.kt`: Drehzahl aus den Bildern, Bildtakt (mit Tests)
- `Leuchte.kt`: Blitz-Thread · `BlitzView.kt`: Display-Blitz · `MainActivity.kt`: Oberfläche · `Sprache.kt`: Sprachwahl
- Texte: `res/values` (Englisch), `res/values-de` (Deutsch)

## Lizenz
Freie Software: GNU General Public License, Version 3 oder (nach Wahl) später, siehe [LICENSE](LICENSE).
`SPDX-License-Identifier: GPL-3.0-or-later`. Ohne jede Gewährleistung. Wer die APK weitergibt, muss auch den Quelltext anbieten.
