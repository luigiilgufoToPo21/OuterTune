# Piano: YouTube Music in tempo reale in OuterTune (fork di Giovanni)

Base di partenza: ramo `lite`, commit `1b91406d` ("Update readme").
Riferimento pre-lite: commit `4c4b8815` (parent di `5e575e24` "Nuke core network components [1/2]", 2025-11-26).
Nota: upstream non ha più un ramo `main` con YouTube Music; il codice pre-lite è nella storia git. `origin/dev` (`12f61da0`, 0.10.2-b1) contiene ancora `:innertube` ed è identico a `4c4b8815` per quel modulo.

## 1. Confronto main/pre-lite vs lite

`lite` ha rimosso la rete e YouTube Music in 6 commit principali:

- `5e575e24` — nuke core network components (102 file, -5495 righe)
- `2ca4acea` — rimozione UI/browse YouTube e sync (114 file, +383 / -10993)
- `859010ce` — rimozione residui (122 righe)
- `21949bfc` — nuke remote database (45 file, +1269 / -624): crea la migrazione Room 20→21 e toglie le colonne remote da `SongEntity`, `FormatEntity`, `Playlist`, ecc.
- `e3a6ecfc`, `2a53a3c9` — bump lite e cache immagini remota

Diff complessivo `4c4b8815..1b91406d`: **343 file, +8606 / -19273 righe**.
Dopo il pre-lite ci sono stati ~96 commit lite: il codice non è solo cancellato, il database e il player sono divergenti.

## 2. Cosa serve per riportare YouTube Music in tempo reale

### Moduli e codice InnerTune

- Modulo Gradle `:innertube` (87 file Kotlin, `innertube/build.gradle.kts`):
  - `InnerTube.kt`: client Ktor con cookie `SAPISIDHASH`, `visitorData`, `dataSyncId`, client Android/iOS/Web.
  - `YouTube.kt`: API player, browse, search, accountInfo, playlist, ecc.
  - `NewPipe.kt`: integrazione NewPipeExtractor per signature timestamp e deobfuscazione URL.
  - `models/`, `pages/`: modelli JSON e pagine (Home, Search, Playlist, Artist, Album, Queue...).
  - `AndroidManifest` non necessario: è una libreria JVM.
- App pre-lite rimossa (circa 45 file):
  - `utils/YTPlayerUtils.kt` (player response, scelta formato audio, fallback client)
  - `utils/potoken/` (5 file) + `app/src/main/assets/po_token.html`
  - `ui/screens/LoginScreen.kt`, `AccountFrag.kt`
  - schermate browse/ricerca/playlist YouTube, menu YouTube, `YouTubeQueue`, `YouTubeAlbumRadio`, sync, ecc.

### Dipendenze

Pre-lite / prototipo:

- `io.ktor` 3.4.0: client-core, client-okhttp, content-negotiation, encoding
- `ktor-serialization-kotlinx-json`
- `org.brotli:dec:0.1.2`
- `NewPipeExtractor` (pre-lite pin `4368f2b9...`; nel prototipo `v0.25.1`)
- plugin Kotlin `serialization`
- `androidx.webkit:webkit:1.14.0`, `media3-datasource-okhttp` 1.10.1, OkHttp (per chiamate dirette e PoToken)
- `junit` solo per i test del modulo innertube

Nel `lite` mancano tutte, più `coil-network-okhttp` (le copertine remote non caricano).

### Autenticazione

- WebView su `https://accounts.google.com/ServiceLogin?continue=https%3A%2F%2Fmusic.youtube.com`.
- Da lì si leggono: cookie di `music.youtube.com`, `window.yt.config_.VISITOR_DATA`, `window.yt.config_.DATASYNC_ID`.
- Salvataggio in DataStore (`InnerTubeCookieKey`, `VisitorDataKey`, `DataSyncIdKey`) e applicazione a `YouTube.cookie/visitorData/dataSyncId` all'avvio.
- `YouTube.accountInfo()` per nome/email/handle (non indispensabile per suonare).

### Player e streaming

- `MusicService.createDataSourceFactory()` (in `playback/MusicService.kt` riga ~571):
  - in lite gestisce solo file locali, download e cache; altrimenti `PlaybackException("No datasource for song")`.
  - serve un ramo che, per una traccia YouTube non locale, chiami `YTPlayerUtils.playerResponseForPlayback(videoId, audioQuality, connectivityManager)`, risolva l'URL audio e lo passi a `ResolvingDataSource` con cache dell'URL fino a scadenza.
- `YTPlayerUtils`:
  - client principale `ANDROID_VR_NO_AUTH`, fallback `IOS`;
  - `WEB_REMIX` richiede PoToken; i formati premium/account dipendono da PoToken/BotGuard (`PoTokenGenerator` + `PoTokenWebView`);
  - `findFormat` sceglie il bitrate in base a `AudioQuality`, `findUrlOrNull` deobfusca con NewPipe.
- La traccia va inserita nel DB (`DatabaseDao.insert(mediaMetadata)`) prima di `playQueue`, perché eventi/ascolti hanno foreign key su `SongEntity`.
- Coda: `ListQueue` basta per una traccia singola; per radio/playlist servono `YouTubeQueue`/`YouTubeAlbumRadio`.

## 3. Cosa si può riportare pulito, cosa è rotto/obsoleto

### Riportabile pulito (verificato)

- `:innertube` compila senza modifiche con Kotlin 2.4.10, Ktor 3.4.0, NewPipe v0.25.1.
- `YTPlayerUtils` e `utils/potoken` si ricompilano; serve l'asset `po_token.html`.
- Login WebView + salvataggio cookie/visitorData/dataSyncId + sync all'avvio: codice piccolo, già ricostruito.
- Streaming minimo da ID/URL: `ResolvingDataSource` + risoluzione on-demand + `ListQueue`: funziona a compilazione.
- Test di rete dal VM (senza account):
  - endpoint `music.youtube.com/youtubei/v1/player` raggiungibile;
  - client `ANDROID_VR` (1.61.48) e `IOS`: risposta `OK`, formati audio con URL, download audio itag 139 via Range → HTTP 206;
  - `WEB_REMIX`: `UNPLAYABLE - The page needs to be reloaded` senza PoToken.

### Rotto / obsoleto / fragile

- **Login WebView Google**: dipende dalla WebView aggiornata del dispositivo, da 2FA/verifica e dai cambi di Google; non testabile in questo ambiente (nessun device/emulatore/account).
- **PoToken/BotGuard**: obbligatorio per `WEB_REMIX` e per flussi account/premium; `PoTokenWebView` richiede WebView reale e può fallire/bloccare; non verificato.
- **Client non ufficiali**: `ANDROID_VR`/`IOS` sono già stati cambiati da Google in passato (il codice pre-lite commenta "IOS: 403 dopo 30 secondi"); possono rompersi senza preavviso.
- **UI mancante**: il `lite` non ha ricerca, home, browse, playlist, album/artista YouTube né sync remoto: ~45 file app + routing/composable + adapter DB da riportare e adattare a 96 commit lite.
- **Schema Room divergente**: migrazione 20→21 ha tolto colonne remote; un sync remoto completo richiede nuova migrazione.
- **Copertine remote**: Coil lite non ha rete (`coil-network-okhttp` rimosso); nel prototipo le tracce live restano senza artwork remoto.
- **Scadenza URL**: gli URL YouTube scadono; vanno rinnovati su 403/errore e gestiti i retry.
- **Nessuna verifica runtime**: qui si è verificata solo la compilazione; login, PoToken e riproduzione reale vanno provati su telefono con account Google.

### Quanto lavoro

- **Prototipo minimo** (login + riproduzione di una singola traccia da ID/URL): 2–4 giorni su device reale, fragile ma fattibile. Già ricostruito e compilato in questo branch (`assembleCoreDebug` OK).
- **Ripristino completo** (home/ricerca/playlist/album/queue radio/account/sync + migrazioni): settimane di lavoro, con manutenzione continua contro i cambi di YouTube.
- **Alternativa di partenza**: riprendere `origin/dev` 0.10.2-b1 (contiene ancora tutto) e riportarci i fix/migliorie lite, invece di reinnestare YT Music nel lite.

## 4. Prototipo realizzato nel branch `feat/youtube-music-live` (da `1b91406d`)

- Ripristinato `:innertube` e `utils/potoken` + `utils/YTPlayerUtils.kt` + `assets/po_token.html` da `4c4b8815`.
- Aggiunte dipendenze in `gradle/libs.versions.toml`, `settings.gradle.kts`, `build.gradle.kts`, `app/build.gradle.kts`.
- Aggiunte chiavi DataStore dedicate in `constants/YouTubeLiveKeys.kt` (stessi nomi pre-lite: `visitorData`, `dataSyncId`, `innerTubeCookie`), senza toccare `PreferenceKeys.kt`.
- Inizializzazione locale YouTube e caricamento sessione in `App.kt`.
- Nuovo file `ui/screens/settings/YouTubeLiveSettings.kt` con `YouTubeLiveSection()`:
  - login Google in WebView con salvataggio cookie/visitorData/dataSyncId;
  - campo "Video ID or YouTube URL" + "Play stream": risolve metadata e stream con `YTPlayerUtils`, inserisce la canzone nel DB e la riproduce con `ListQueue`.
- Sezione "YouTube Music (live, experimental)" integrata in fondo alla schermata Impostazioni (`SettingsScreen.kt`), senza modificare `MainActivity.kt` né aggiungere route.
- `MusicService.createDataSourceFactory()`: ramo streaming YouTube per tracce non locali non in cache/download, con cache URL fino a scadenza.
- Totale modifiche rispetto a `lite` `1b91406d`: 103 file (94 ripristinati da `4c4b8815` + 9 modificati/nuovi).
- Nota build: `aboutLibraries` passa a `offlineMode = false` e aggiunge la licenza "GNU GENERAL PUBLIC LICENSE, Version 3" per NewPipeExtractor; da rivedere prima di qualunque merge.
- Verifica: `./gradlew :app:assembleCoreDebug` → **BUILD SUCCESSFUL** (APK core debug 33,5 MB; prima build senza cache ~4 min, incrementale ~2 min; JDK 21, Android SDK, `--max-workers=1`, `-Xmx3g`).
- Non aperta nessuna PR; nessuna modifica ai branch/PR #1305-#1316 e #1312.

## 5. Alternativa consigliata

Se l'obiettivo è "app viva" in modo stabile e manutenibile, la strada più sensata è:

1. **Tenere `lite` come base locale-first** e aggiungere una sorgente streaming stabile e legale: server Jellyfin/Subsonic/Navidrome (self-hosted), WebDAV o Plex, oltre a radio/IPTV. È testabile, non dipende da client non ufficiali né da PoToken, e non richiede il ripristino dello schema remoto.
2. Se Giovanni vuole specificamente YouTube Music completo, è più realistico **partire da `origin/dev` (0.10.2-b1)** che contiene già tutto, e riportarvi selettivamente i fix del lite, piuttosto che ricostruire ~45 file su 96 commit di divergenza.
3. Il prototipo `feat/youtube-music-live` resta un esperimento separato: utile per provare login e stream su device, ma non consigliato come base di produzione finché login WebView e PoToken non sono verificati e mantenuti.
