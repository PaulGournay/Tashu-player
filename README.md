<div align="center">

<img src="app/src/main/res/drawable-nodpi/tashu_logo.png" alt="Logo Tashu" width="180" />

# Tashu

**Le lecteur Android pour la musique de ton téléphone. Sans compte, sans pub.**

[![Dernière version](https://img.shields.io/github/v/release/PaulGournay/Tashu-player?label=version&color=c8a27a)](https://github.com/PaulGournay/Tashu-player/releases/latest)
![Android 9+](https://img.shields.io/badge/Android-9%2B-3ddc84?logo=android&logoColor=white)
![Kotlin](https://img.shields.io/badge/Kotlin-100%25-7f52ff?logo=kotlin&logoColor=white)
![Jetpack Compose](https://img.shields.io/badge/Jetpack%20Compose-Material%203-4285f4?logo=jetpackcompose&logoColor=white)
![Media3](https://img.shields.io/badge/Media3-ExoPlayer-ff6f00)

[**⬇️ Télécharger la dernière version**](https://github.com/PaulGournay/Tashu-player/releases/latest)

</div>

---

## ✨ Fonctionnalités

<div align="center">
<img src="docs/images/player-morph.webp" width="240" alt="Le mini-lecteur se transforme en lecteur plein écran" />
&nbsp;
<img src="docs/images/tab-bar.webp" width="240" alt="Barre du bas façon iOS 26 avec goutte de verre" />
&nbsp;
<img src="docs/images/wrapped.webp" width="240" alt="Tashu Wrapped du mois" />
</div>

### 🎧 Un vrai lecteur, prêt en un appui

Installe Tashu, autorise l'accès à ta musique : ta bibliothèque est là. FLAC, ALAC, WAV, Opus, AAC, MP3 et Ogg, rien n'est modifié ni supprimé. Ta musique est sur **Google Drive** ? Tashu sait aussi la lire de là : voir [Google Drive](#️-google-drive-option-avancée).

<table>
<tr>
<td align="center"><img src="docs/images/player.webp" width="230" alt="Lecteur" /><br/><sub>Lecteur « Liquid Glass », couleurs tirées de la pochette</sub></td>
<td align="center"><img src="docs/images/lyrics.webp" width="230" alt="Paroles synchronisées" /><br/><sub>Paroles synchronisées, la ligne se remplit en rythme</sub></td>
<td align="center"><img src="docs/images/queue.webp" width="230" alt="File d'attente" /><br/><sub>File d'attente en panneau de verre</sub></td>
</tr>
</table>

- Lecture sans blanc entre les pistes, fondu enchaîné, **ReplayGain**, sortie vers un **DAC USB**.
- **Égaliseur 10 bandes** ouvert depuis le lecteur, avec 10 préréglages (Rap / Trap, Basses, R&B, Voix…) et un préampli.
- **Suite automatique** à la fin d'un album : morceaux proches (même artiste, même genre, artistes que tu écoutes juste avant ou après).
- **Gestes** : le mini-lecteur se transforme en lecteur en suivant le doigt, glisser la pochette change de morceau, appui long sur un morceau pour son menu.
- Boutons d'écouteurs : 1 appui pause, 2 appuis suivant, 3 appuis précédent.
- Paroles **synchronisées** (tag du fichier, ou [LRCLIB](https://lrclib.net)), LRC enrichi, plein écran et zoom.

### 📚 Toute ta bibliothèque

<table>
<tr>
<td align="center"><img src="docs/images/home.webp" width="180" alt="Accueil" /><br/><sub>Accueil</sub></td>
<td align="center"><img src="docs/images/library.webp" width="180" alt="Bibliothèque" /><br/><sub>Albums</sub></td>
<td align="center"><img src="docs/images/album.webp" width="180" alt="Page album" /><br/><sub>Page album</sub></td>
<td align="center"><img src="docs/images/artist.webp" width="180" alt="Page artiste" /><br/><sub>Page artiste</sub></td>
</tr>
</table>

- Albums, morceaux, artistes et dossiers, triés et filtrés par **genre** (genres complétés en ligne avec MusicBrainz et Wikidata quand le fichier n'en a pas).
- Morceaux ajoutés ou supprimés sur le téléphone : la bibliothèque suit toute seule.
- **Pages artistes** avec photo, résumé Wikipédia, albums, morceaux les plus écoutés et **radio** de l'artiste.
- Recherche sans accents ni majuscules.

### 💿 En paysage : platine CD, walkman, paroles

Tourne le téléphone : tes albums défilent en carrousel 3D. Touche une pochette et le CD part dans la **platine**, ou la cassette dans le **walkman**.

<div align="center">
<img src="docs/images/cd-player.webp" width="720" alt="Carrousel de pochettes puis CD inséré dans la platine 3D" />
<br/><br/>
<img src="docs/images/walkman.webp" width="720" alt="Cassettes 3D puis cassette insérée dans le walkman" />
<br/><br/>
<img src="docs/images/lyrics-landscape.webp" width="720" alt="Paroles synchronisées en grand, en paysage" />
</div>

Sur **tablette**, le lecteur en paysage montre la pochette en grand à côté des commandes ; un bouton « Plein écran » ouvre la platine, le walkman ou les paroles quand tu le veux.

### 📊 Statistiques et Wrapped

<table>
<tr>
<td align="center"><img src="docs/images/stats.webp" width="230" alt="Statistiques" /><br/><sub>Temps d'écoute, tops, 12 dernières semaines</sub></td>
<td align="center"><img src="docs/images/wrapped_card.webp" width="230" alt="Carte Tashu Wrapped" /><br/><sub>Tashu Wrapped, chaque mois, à partager</sub></td>
<td align="center"><img src="docs/images/playlists.webp" width="230" alt="Playlists" /><br/><sub>Playlists, Titres likés, listes automatiques</sub></td>
</tr>
</table>

- **Playlists**, **Titres likés** (couverture faite des pochettes de tes derniers likes) et listes automatiques (ajoutés récemment, les plus écoutés, pas écoutés depuis 30 jours).
- Section « Pas écouté depuis longtemps » pour redécouvrir des albums.

### 🎨 Personnalisation

<table>
<tr>
<td align="center"><img src="docs/images/visualizer.webp" width="180" alt="Visualiseur en vinyle, barre en vague et danseur" /><br/><sub>Visualiseur, barre en vague et danseur</sub></td>
<td align="center"><img src="docs/images/equalizer.webp" width="180" alt="Égaliseur 10 bandes" /><br/><sub>Égaliseur et préréglages</sub></td>
<td align="center"><img src="docs/images/personalization.webp" width="180" alt="Choix du fond" /><br/><sub>Fonds, avec aperçu en direct</sub></td>
<td align="center"><img src="docs/images/personalization-visualizer.webp" width="180" alt="Mini lecteur en disque et danseurs" /><br/><sub>Mini lecteur en disque, danseurs</sub></td>
</tr>
</table>

- Couleurs tirées de la **pochette** en cours, mode clair et sombre.
- **Fond** au choix : « nuage vivant » qui peut réagir à la musique, pochette floue, **pochette animée** dont les couleurs coulent (Android 13+), ou uni.
- **Visualiseur** au dos de la pochette (touche-la dans le lecteur) : disque, liquide, oscilloscope, paroles ou nuage.
- **Mini lecteur en disque** : un petit vinyle qui tourne au tempo du morceau (BPM lu dans le fichier).
- **Barre de lecture** en ligne, en vague ou en spectre, avec les repères des paroles si tu veux, et un **danseur** posé dessus : Sonic, hamsters, chat ou ton propre GIF.
- En paysage, au choix : platine CD en 3D, walkman à cassettes en 3D, liste, ou paroles en grand.

---

## 📲 Installation

1. Télécharge le fichier `Tashu-player-X.Y.Z.apk` de la [dernière version](https://github.com/PaulGournay/Tashu-player/releases/latest).
2. Ouvre-le sur ton téléphone (Android 9 ou plus, processeur ARM 64 bits) et autorise l'installation.
3. Touche **Écouter la musique du téléphone** et autorise l'accès. C'est tout.

## 🗂️ Bien ranger sa musique

Si tes morceaux contiennent leurs infos (titre, artiste, album), ne change rien : Tashu les range tout seul, même en vrac dans Téléchargements. Sinon, fais un dossier par album :

```
Music/
└── Daft Punk/                      l'artiste
    └── Discovery/                  l'album
        ├── 01 One More Time.mp3
        └── 02 Aerodynamic.mp3
```

- Commence le nom des morceaux par leur numéro.
- La pochette doit être dans le fichier du morceau : Android ne laisse pas lire les images posées à côté.

Le même guide est dans l'appli : menu › Bien ranger sa musique.

## ☁️ Google Drive (option avancée)

Tashu peut lire directement les fichiers de ton Drive (lecture seule), à la place de ceux du téléphone. Choisis « Utiliser Google Drive » au premier lancement, ou touche « Musique du téléphone » dans le menu pour changer. Chaque bibliothèque garde ses likes, ses playlists et ses statistiques.

- **Préchargement** du morceau en cours et des 3 suivants : une coupure de réseau n'arrête pas la musique (option « Wi-Fi seulement »).
- Téléchargement **hors ligne** des albums et des morceaux.
- Un dossier = un album ; `cover.jpg` et les paroles `.lrc` posés dans le dossier sont lus.

> Le projet Google de Tashu est en mode test : seuls les comptes ajoutés à la main peuvent se connecter. Pour utiliser ton propre compte, il faut créer tes identifiants Google Cloud et compiler l'appli : voir [Configuration Google Cloud Console](#configuration-google-cloud-console).

---

## 🛠️ Technique

Kotlin 100 %, Jetpack Compose (Material You piloté par la pochette), Media3/ExoPlayer
(`MediaLibraryService`), Room, Hilt, Credential Manager + Google Drive REST API v3 (`drive.readonly`).

<details>
<summary><b>Architecture du code</b></summary>

Module unique `:app`, découpé en couches Clean Architecture. Les dépendances pointent vers `domain`.

```
app/src/main/java/com/tashu/player/
├── TashuApp.kt                       @HiltAndroidApp + WorkManager (scan périodique)
├── di/AppModule.kt                   OkHttp, Json, Room, bindings repositories
├── domain/                           Kotlin pur, sans Android
│   ├── model/Models.kt               Track, Album, AudioCodec, SmartPlaylistDefinition, AudioSettings…
│   ├── lyrics/                       parseur LRC (LRC enrichi, [offset:], [length:]) + choix du résultat LRCLIB
│   └── repository/                   LibraryRepository, SettingsRepository, LyricsRepository (interfaces)
├── data/
│   ├── db/Entities.kt                tracks, albums (dossier Drive ou tag Album), artists, genres, composers, folders, smart_playlists, queues
│   ├── db/LyricsDb.kt                lyrics : choix manuel, cache LRCLIB, décalage par piste
│   ├── db/Daos.kt                    DAO Flow + @RawQuery pour les smart playlists
│   ├── db/SmartPlaylistQueryBuilder  règles vers SQL paramétré (colonnes en liste blanche)
│   ├── lyrics/                       client LRCLIB + LyricsRepositoryImpl (priorité des sources)
│   └── repo/                         LibraryRepositoryImpl, SettingsRepositoryImpl (DataStore)
├── local/                            musique du téléphone : MediaStore vers Room, identifiants local:<chemin>, règles de rangement
├── drive/
│   ├── auth/GoogleAuthManager.kt     Credential Manager (identité) + AuthorizationClient (token OAuth)
│   ├── api/DriveApi.kt               files.list paginé, Range Requests, Bearer, rejeu sur 401
│   └── scan/
│       ├── DriveRangeReader.kt       accès aléatoire par blocs de 64 Kio (+ MediaDataSource)
│       ├── TrackStore.kt             lecture des tags et écriture dans Room, communes aux deux sources
│       ├── TagParser.kt              FLAC STREAMINFO/Vorbis comments, Ogg/Opus, ID3v2 (ReplayGain, paroles)
│       ├── DriveMusicScanner.kt      parcours récursif incrémental vers Room
│       └── ScanWorker.kt             WorkManager (à la demande + toutes les 12 h en Wi-Fi)
├── playback/
│   ├── datasource/GoogleDriveDataSource.kt   gdrive://<id> vers alt=media + Bearer + Range
│   ├── cache/PlaybackModule.kt       cache hors-ligne (sans éviction) > cache LRU 1 Gio > Drive
│   ├── cache/OfflineManager.kt       téléchargements hors ligne, préchargement (morceau en cours + 3 suivants), quota disque
│   ├── dsp/ParametricEqAudioProcessor.kt     PEQ 10 bandes (biquads RBJ) dans le DefaultAudioSink
│   ├── dsp/AudioEffectsController.kt GEQ 10 bandes + ReplayGain + limiteur (DynamicsProcessing)
│   ├── MusicPlaybackService.kt       MediaLibraryService : gapless, Auto, notification, extras audio
│   ├── QueueManager.kt               files d'attente multiples avec position exacte
│   ├── CrossfadeController.kt        fondu intelligent (désactivé entre pistes d'un même album)
│   ├── UsbDacRouter.kt               routage vers DAC USB (setPreferredAudioDevice)
│   ├── MediaItemMapper.kt            Track vers MediaItem (clé de cache = fileId)
│   └── PlayerConnection.kt           MediaController côté UI, état en StateFlow
└── ui/
    ├── MainActivity.kt               edge-to-edge, consentement OAuth, notifications
    ├── MainViewModel.kt              bibliothèque, onboarding, sélecteur de dossiers
    ├── navigation/TashuNavHost.kt
    ├── theme/Theme.kt                Palette API vers schéma Material 3 complet (MaterialKolor), selon les réglages du thème
    ├── menu/AppDrawer.kt             menu latéral : bannière Tashu, raccourcis, thème (mode, couleur, noir pur, style)
    ├── onboarding/                   accueil, accès à la musique, connexion et dossiers Drive, guide de rangement
    ├── library/                      albums, morceaux, Mode Fichiers, listes dynamiques, mini-lecteur
    └── nowplaying/                   NowPlayingScreen (3 styles), paroles synchronisées, recherche, plein écran
```

</details>

## Paroles

Ordre des sources : choix manuel, tag
synchronisé du fichier, `.lrc` de même nom dans le dossier Drive, tag en texte simple, puis
[LRCLIB](https://lrclib.net) (titre, artiste et album envoyés ; désactivable dans le menu des paroles).
Le résultat LRCLIB est choisi par ressemblance du titre et de l'artiste, puis par durée la plus proche,
et mis en cache dans Room. Affichage : ligne courante à 40 % de la hauteur, voisines estompées,
mots suivis un par un (heure donnée par LRCLIB ou par le LRC enrichi, estimée sinon), toucher une ligne pour s'y placer, appui long pour la copier,
pincer pour zoomer, décalage réglable par pas de 0,1 s, plein écran.

## Albums

Musique du téléphone : un album regroupe les morceaux de même tag Album et de même artiste d'album, où que
soient les fichiers ; sans artiste d'album, ceux du même dossier ; sans tag Album, le dossier fait l'album.

Chaque dossier Drive qui contient des fichiers audio est un album. Son titre est le tag Album
s'il est commun à toutes les pistes du dossier, sinon le nom du dossier ; son artiste est l'artiste
d'album de plus de la moitié des pistes, sinon « Artistes divers ».

## Configuration Google Cloud Console

1. Sur https://console.cloud.google.com, créez un projet (par exemple `tashu-player`).
2. Dans **APIs & Services, Library**, activez **Google Drive API**.
3. Dans **Google Auth Platform** (anciennement *OAuth consent screen*) :
   - type d'audience **External** ;
   - nom de l'app, e-mail de support ;
   - **Data access, Add scopes** : `https://www.googleapis.com/auth/drive.readonly` ;
   - **Audience, Test users** : ajoutez votre compte Google. Tant que l'app est en mode *Testing*,
     seuls ces comptes peuvent se connecter.
4. Dans **Clients, Create client**, créez **deux** clients OAuth :
   - **Android** : package `com.tashu.player` et empreinte SHA-1 du keystore.
     Pour le debug : `keytool -list -v -keystore ~/.android/debug.keystore -alias androiddebugkey -storepass android -keypass android`.
     Créez un client Android de plus pour la clé de release ou celle de Play App Signing.
   - **Web application** : aucun redirect nécessaire. C'est son **Client ID** que l'app utilise
     comme `serverClientId` de Credential Manager.
5. Ajoutez le Client ID Web dans `~/.gradle/gradle.properties` (hors dépôt) :
   ```
   TASHU_WEB_CLIENT_ID=1234567890-abc.apps.googleusercontent.com
   ```
6. `drive.readonly` est un scope **restreint**. Pour une publication publique, Google exige une
   vérification de l'app et un audit de sécurité (CASA). Pour un usage personnel ou avec moins de
   100 testeurs, le mode *Testing* suffit, mais les grants y expirent au bout de 7 jours.

## Ouvrir et compiler

- Android Studio (Ladybug ou plus récent), JDK 17, SDK 35.
- Le wrapper Gradle 8.11.1 est versionné : `.\gradlew.bat :app:assembleDebug` (Windows) ou `./gradlew :app:assembleDebug`.
- Installation sur téléphone : `.\gradlew.bat :app:installDebug` (USB ou débogage sans fil).
- Montez les versions de `gradle/libs.versions.toml` via *Project Structure, Suggestions* si besoin.
- Nouveau poste de développement : voir [docs/NOUVEAU_PC.md](docs/NOUVEAU_PC.md).
- Ce qui a été fait, ce qui reste à vérifier et la suite : voir [docs/SUIVI_DEV.md](docs/SUIVI_DEV.md).

## Limites connues

- **ALAC** : le décodeur MediaCodec n'est pas présent sur tous les appareils. Ajoutez l'extension
  FFmpeg de Media3 (`decoder_ffmpeg`, à compiler soi-même) ; `EXTENSION_RENDERER_MODE_PREFER` est déjà activé.
- **ReplayGain** est appliqué à la transition de piste, via le gain d'entrée DynamicsProcessing.
  Le tampon audio déjà décodé (environ 100 à 500 ms) passe donc encore au gain précédent.
- **Crossfade** : il fait un fondu sortant puis un fondu entrant, sans superposition des deux pistes.
  Une vraie superposition demande deux ExoPlayer mixés.
- **Hi-Res bout en bout** : la sortie float (24 bits et plus) et le mode bit-perfect USB
  (API 34+, `AudioMixerAttributes`) ne sont pas encore activés. Le DAC USB reçoit aujourd'hui un flux PCM 16 bits.
- **Chromecast** : `media3-cast` est déclaré mais pas encore branché. Le Chromecast ne peut pas
  envoyer l'en-tête `Authorization` vers Drive, et Drive refuse le token passé en paramètre d'URL.
  Il faut donc un petit proxy HTTP local sur le téléphone (par exemple NanoHTTPD) qui relaie le flux authentifié.
- **Android Auto** : la navigation passe par Albums et Morceaux. Les vignettes des listes ont besoin d'URI
  `content://` (FileProvider) : les `file://` actuels ne s'affichent que pour la piste en cours.
