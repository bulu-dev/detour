# Detour – Stand / Übergabe

Auftrag (2026-12-09): Android-App (vorerst nur Eigengebrauch, später evtl. Play Store), die Social-Media-Apps nicht sperrt,
sondern eine Hürde einbaut: Text abtippen (+ optional PIN), Motivationssätze. Dazu Bereiche in Apps ausblenden:
YouTube Shorts (Feed-Reihen, Tab, Player), Instagram Reels (Tab, Viewer), Explore-Raster bei der Suche. Alles in der App
ein-/ausschaltbar. Design muss cool aussehen. Kein Handy angeschlossen -> Erkennung geraten, mit Inspektor nachschärfbar.
Repo bulu-dev/detour, Release mit APK.

## Technik
- Kotlin + Compose, AGP 9.5.3, Gradle 9.9.3, compileSdk 37.2, minSdk 26, targetSdk 36, package dev.bulu.detour
- JDK 17: C:/Users/User/Tools/jdk/jdk-17.0.21.0.2+1
- Keystore ~/.android-keys/detour.keystore + detour.properties (verschlüsselt in signing-keys/detour, Passwort ~/.android-keys/signing-keys-detour.passwort.txt)
- Tests: ./gradlew :app:testDebugUnitTest (15 Tests: Engine, Phrase, Unlocks, Config)
- Design-Screenshots: ./gradlew :app:testDebugUnitTest -Pshots=true --tests '*ShotsTest*' -> shots/ (Robolectric NATIVE, Still.on stoppt Endlos-Animationen)
- Release: ./release.sh (Version in app/build.gradle.kts, Notizen docs/release-notes-<v>.md)

## Aufbau
- core/Model.kt: Regeln (Rules) + editierbare Erkennungs-Signale (Signals), core/Engine.kt: reine Logik
- core/Gate.kt: Satz-Prüfung, Paste-Sperre, Unlocks (Ablauf, Neu-Sperre nach 45 s weg), Escalation
- service/DetourService.kt: AccessibilityService, Gate-Start, Block (Back -> Home-Tab -> Launcher), Covers.kt (Overlays, Wisch-Weitergabe), Inspector.kt
- ui/: GateActivity/GateScreen, MainActivity (Today/Apps/Filters/Settings), Theme (Mint/Koralle, weiches Dunkel)

## Erledigt
- [x] App komplett, Tests grün, Release-APK signiert (1,4 MB)
- [x] 0.1.1: Einrichtungs-Bildschirm beim Start (SetupScreen), solange der Dienst aus ist
- [x] 0.1.2: User-Test: IG wurde geschlossen (Home-Fallback nach 1,2 s), danach keine Reaktion (Dienst vermutlich abgestürzt/gestoppt). Fix: Shield-Overlay statt Home, Diag-Log + Crash-Handler (Settings → Diagnostics), Warnung "on but not running", Akku-Ausnahme. Ursache noch offen -> Log vom User abwarten
- [x] 0.1.3: User zufrieden. Robustheit: guardTick (1 s) für Ablauf ohne Events + zweite Schutz-App, Swipe-Tippen erlaubt, Motivation bei Drehung, Unlock-Restore max. 16 min, Resync gedrosselt
- [x] 0.1.4: Design-Tokens `Ui` (Theme.kt) für Rand/Abstände/Ecken, Kacheln gleich hoch, ActionRow-Symbol rechts wie Schalter
- [x] 0.2.0: App-eigene Einstellungen (AppOverride in Store.kt, AppSettingsScreen, effective(pkg) schlägt global, Strict via loosenedBy), Statistik pro App (Day.apps), Speichern per commit()
- [x] Design-Review per Screenshots (Akzentfläche dunkel auf Pflaume, Slider ohne Ticks)
- [x] Code-Review (Sonnet) eingearbeitet: Vordergrund-Resync nach Popups, Gate-Fallback Home, kein Relaunch nach Turn back, Drossel 180 ms, Absturz-Schutz

## Offen / nächste Schritte
- Erkennung am echten Handy prüfen: Inspektor-Captures von YouTube-Home (Shorts-Reihe), Shorts-Player, IG-Reels, IG-Explore, IG-Suche mit Text, IG-Chat
- Danach Signals-Defaults anpassen

## 0.2.1 (2026-12-09)
- Log from Xiaomi 2510EPC8BG (HyperOS, API 36): the first gate start was silently blocked, so the shield appeared, and the service was killed several times.
- Fix:
  - Oem.kt with the MIUI AppOps check (10021 background pop-ups, 10008 Autostart) and intents into the security center;
  - Xiaomi steps in Setup and Diagnostics;
  - a gate retry after 600 ms;
  - onNewIntent for the same package keeps the input.
- Open: the user should grant the pop-up permission and Autostart on the phone, then send a new log.
