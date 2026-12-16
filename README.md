# Italia TV

App Android nativa (Kotlin + Jetpack Compose) che funziona come **Hypnotix**: un player IPTV che riproduce i canali di playlist M3U.

## Cosa fa
- Fonte predefinita **Free-TV** (`https://raw.githubusercontent.com/Free-TV/IPTV/master/playlist.m3u8`), la stessa di Hypnotix: canali gratuiti e pubblici raggruppati per paese. Parte dal gruppo Italia.
- Player interno Media3/ExoPlayer (HLS, DASH, progressivo), con canale precedente/successivo.
- Aggiunta di altre fonti: URL M3U oppure file M3U locale (schermata *Fonti*).
- Provider Xtream Codes con username e password.
- Guida programmi EPG in formato XMLTV (`tvg-id` nei canali).
- Ricerca, filtro per paese/gruppo, preferiti salvati sul dispositivo, logo dei canali.
- Cache della playlist (6 ore) e aggiornamento manuale; se la rete manca usa l'ultima copia.
- Se un flusso non è riproducibile (es. YouTube live) c'è il pulsante «Apri fuori dall'app».
- Scheda *Siti* con i servizi ufficiali (RaiPlay, La7, Mediaset Infinity, Pluto TV, Rai Cultura).

## Nota
L'app non ospita né ritrasmette flussi: riproduce gli indirizzi contenuti nelle playlist configurate. Disponibilità e diritti dipendono dai rispettivi editori; le fonti aggiunte dall'utente sono sotto la sua responsabilità.

## Compilare su Linux
1. Aprire la cartella `ItaliaTV` in Android Studio (JDK 17).
2. Installare Android SDK Platform 35 e Build Tools, attendere il Gradle Sync.
3. Build > Build APK(s), oppure `./gradlew assembleDebug` (il wrapper va generato da Android Studio).

APK debug: `app/build/outputs/apk/debug/app-debug.apk`

## Prossimi sviluppi
- EPG XMLTV (tvg-id nelle playlist)
- Provider Xtream API (come Hypnotix)
- Navigazione D-pad / Android TV
- Header per canale (#EXTVLCOPT user-agent/referrer)
