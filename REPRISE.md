# Reprise du travail en cours (02/12/2026)

La 0.2.10 est publiée (release sur `main`) : bouton « Mettre à jour » dans le menu, qui télécharge et installe l'APK de la dernière release GitHub (`update/AppUpdater.kt`, `ui/menu/UpdateCard.kt`). Il ne sera vérifiable de bout en bout qu'à la sortie de la 0.2.11. La branche `en-cours` est au même point que `main`.

## État par fonctionnalité

| Fonctionnalité | État |
|---|---|
| Suite automatique après un album (« radio de l'album ») | Fini, vérifié sur le téléphone |
| Boutons d'écouteurs : 1 appui pause, 2 suivant, 3 précédent (400 ms) | Fini, vérifié par Paul avec ses vrais écouteurs (02/12) |
| Genres trouvés en ligne (MusicBrainz puis Wikidata) + tri « Genre » et pastilles | Fini, vérifié sur le téléphone |
| Page artiste (photo Deezer, résumé Wikipédia, albums, morceaux, stats, Radio de l'artiste) | Fini, vérifié ; bouton Radio pas essayé sur l'appareil |
| Logo (chat sphynx au casque) | Fini, vu sur le téléphone |
| Playlists, Titres likés, onglet Playlists, onglets Morceaux et Dossiers refaits | Affichage vérifié (onglets, listes automatiques, base v8 conforme au schéma) ; **créer / renommer / réordonner / retirer / « Ajouter à une playlist » pas encore essayés** (pas de données de test dans la base de Paul : c'est lui qui essaie) |
| Rangée « Tes playlists » sur l'Accueil | Fini, vérifié |
| Bibliothèque > Artistes (grille de ronds, tri Nom / Nombre de morceaux, pastilles de genre) | Fini, vérifié |
| Titres nettoyés des caractères invisibles (« ️ Soul ») à l'affichage et au tri | Fini, vérifié |
| Barre du bas iOS 26 : pilule + rond Recherche, goutte-lentille (grossit, franges colorées) | Fini, vérifié |
| Paysage « Paroles » (4e choix avec Platine / Walkman / Liste) : pochette à gauche, paroles à droite, plein écran | Fini, vérifié |
| File d'attente en panneau de verre | Fini, vérifié |
| Tri « Nombre d'écoutes » sur la règle des stats (0.2.7) | Fini, testé sur le téléphone (79 s → +1 ; 11 s et 13 s → 0) |
| Numéro de piste lu au début du nom de fichier quand le tag manque (0.2.7, ex. « star » de 2hollis) | Fini ; 300 morceaux sur 355 sans numéro le retrouvent |
| Gestes (0.2.7) : pochette ← → suivant/précédent, mini-lecteur ← →, appui long sur une ligne = menu | Fini, testé par Paul (« c'est carré ») |
| Lecteur en calque qui se transforme mini ↔ plein écran en suivant le doigt (0.2.7, `ui/nowplaying/PlayerSheet.kt`, route `NOW_PLAYING` supprimée) | Fini, testé par Paul |
| Préchargement (0.2.8, `playback/Preloader.kt`, `OfflineManager.preload`) : fin du morceau en cours puis 3 suivants dans l'ordre réel, entrée de cache `ahead:<fileId>` ; réglage « Précharger seulement en Wi-Fi » (`preloadWifiOnly`, désactivé par défaut) | Compilé et installé ; coupure réseau (mode avion) **pas encore testée** |
| Couverture « Titres likés » = mosaïque des derniers titres likés + badge cœur (0.2.8) | Fini, vu sur le téléphone |
| Pochettes intégrées de plus de 4 Mo (0.2.9, `drive/scan/EmbeddedPicture.kt`) : image repérée dans le fichier (FLAC, ID3v2.3/2.4, M4A ; Front cover d'abord) puis téléchargée à part, plafond 16 Mo ; au scan, une pochette intégrée absente ou incomplète (pas de IEND/FFD9) est réextraite | Fini, vérifié par Paul (album NITROUS) |
| Tablette en paysage (plus petit côté ≥ 600 dp) : appli et lecteur comme sur téléphone (lecteur centré, 560 dp max) ; bouton « Plein écran » sur l'accueil et dans le lecteur pour la platine / walkman / liste / paroles, sortie par le bouton en haut à droite ou Retour (retour au lecteur s'il était ouvert). Téléphone inchangé | Installé sur la tablette ELN2-W29 ; accueil en paysage vu, **plein écran et lecteur pas encore essayés par Paul** |
| Économie en arrière-plan (0.2.11) : session Media3 sans republication de la position toutes les 3 s (`setPeriodicPositionUpdateEnabled(false)`), ExoPlayer `experimentalSetDynamicSchedulingEnabled`, analyse audio (nuage réactif, visualiseur) coupée hors premier plan (`WhileStarted`), boucle du fondu qui dort hors fondu, polling de position sans abonné arrêté. Tablette, musique en arrière-plan : 26 s → 17 s de CPU par minute (build debug) | Mesuré sur la tablette ; **barre de progression, nuage réactif au retour, visualiseur et fondu pas encore essayés par Paul** |
| Visualiseurs au choix (0.2.13, `ui/nowplaying/Visualizer.kt` + `VisualizerStyles.kt`, réglage `ThemeSettings.visualizer`, Personnalisation › Visualiseur) : Disque (vinyle, étiquette = pochette, sillons par bande), Liquide (ondes AGSL sur les coups de basse, Android 13+), Oscillo (goniomètre L/R, anneau `SpectrumAnalyzer.scopeL/R`), Paroles (ligne synchronisée en cours), Nuage. La grille de la 0.2.12 a été retirée (Paul : « c'est nul »). Aperçu sans Drive : `debug/VisualizerPreviewActivity` (build debug, beat synthétique) | Vu sur l'émulateur Pixel8 ; **pas encore vu sur le téléphone, menu Personnalisation non vu** |
| Égaliseur (0.2.12, `ui/nowplaying/EqualizerSheet.kt`, bouton ≋ du lecteur) : interface du GEQ 10 bandes existant, 10 préréglages (`EqPreset` dans `Models.kt`), glissières −12/+12 dB (double toucher = 0), préampli réglé par le préréglage | Compilé, **pas encore essayé par Paul** |
| Tempo (0.2.14) : `tools/bpm_tag.py` calcule le BPM sur le PC (numpy + ffmpeg, réglé 10/10 sur des morceaux de référence) et l'écrit en tag (`BPM` Vorbis, `TBPM` ID3) ; 2 030 fichiers de Life Music tagués le 20/12 (anciens tags faux remplacés, CSV local `tools/bpm_resultats.csv` non versionné). L'appli lit le tag (`TagParser`), colonne `tracks.bpm` (base v9, `MIGRATION_8_9`), extra `bpm` du MediaItem | Compilé ; **BPM visibles seulement après le prochain scan** (fichiers modifiés renvoyés par Drive) |
| Mini lecteur en disque (0.2.14, `ui/nowplaying/MiniDisc.kt`, réglage `miniDisc`) : un tour par temps, 33⅓ tr/min sans BPM | Vu sur l'émulateur ; **pas encore vu dans l'appli sur le téléphone** |
| Danseurs sur la barre de lecture (0.2.14, `ui/nowplaying/DancerGif.kt`, réglage `dancer`) : Aucun / Sonic / Hamsters / Chat / Lien perso ; GIF intégrés dans `assets/dancers` (viennent de Tenor et Giphy). Le chat hoche la tête au BPM (instants des hochements mesurés dans le GIF, lecture par `Movie`) et se recale sur les coups de basse (`MusicPulse`) | Vu sur l'émulateur (vitesse mesurée) ; **recalage sur les basses pas testé avec de la vraie musique** |
| Barre de lecture personnalisable (0.2.15, `ui/nowplaying/SeekTrack.kt`, réglages `seekColor` / `seekShape` / `seekLyricMarks`) : couleur Thème / Pochette, forme Ligne / Vague (façon Pixel, une crête par temps, amplitude sur les basses) / Spectre, repères des paroles (refrains soulignés) | Vague + couleur pochette vues sur le téléphone de Paul ; Spectre et repères vus seulement sur l'écran de test |
| Paroles façon Spicy Lyrics (0.2.15, `ui/nowplaying/SpicyLyrics.kt`, `Lyrics.kt`) : gras aligné à gauche, ligne active 1,05×, autres à 50 %, remplissage mot à mot (LRC enrichi) ou de haut en bas, chœurs entre parenthèses sous la ligne, interludes en 3 points ; paroles statiques au même style (repères « [Chorus] » en petites capitales) | Vu sur le téléphone (statiques) et sur l'écran de test (synchronisées) ; **pas de morceau de Paul avec paroles synchronisées testé** |
| Fond « Pochette animée » (0.2.16, `ui/theme/FlowingArtwork.kt`, Android 13+ ; avant : `AnimatedArtwork` de la 0.2.15) : même méthode que Spicy Lyrics / Kawarp, réécrite (pochette 128 px floutée, déformation par bruit simplex à 2 octaves, saturation, vitesse selon l'énergie de `MusicPulse`), rendu au tiers de la résolution ; au changement de pochette, l'ancienne reste jusqu'à ce que la nouvelle soit prête puis fondu de 1,2 s dans le shader ; cache des 6 dernières pochettes floutées | Vu sur le téléphone en thème clair (fondu mesuré : ~1 s, continu) ; **thème sombre pas vu par Paul** ; noir sur l'émulateur (GPU virtuel) |
| Aperçus dans Personnalisation (0.2.16, `PreviewTile` / `PreviewGrid` dans `ui/menu/PersonalizationScreen.kt`, `BackgroundPreview` dans `Glass.kt`) : fonds, visualiseurs, danseurs, couleur et forme de la barre rendus en vrai avec la pochette en cours ; disque à côté de « Mini lecteur en disque » | Vu sur le téléphone ; **réglages de barre / mini disque retrouvés à leurs valeurs par défaut après les installations du 20/12 : à vérifier** |
| Lecteur CD refait (0.2.17, `ui/coverflow/CdPlayerScene.kt`, `Stereo3D.kt`) : le CD sort par le haut, la caméra le suit, puis il descend dans le tiroir sans disparaître (CD 2D et disque 3D superposés pendant le relais, `engine.flushAndWait()` à chaque image de l'animation pour garder la 3D synchrone) ; pochette entière sur le disque 3D | Vu sur l'émulateur ; **fluidité pas vérifiée sur le téléphone** |
| Cassettes d'un bord à l'autre en paysage, plus de superposition Platine / Walkman en changeant de mode, bouton « Walkman » entier, plus d'écran noir avant les cassettes 3D (`SHOWN_FENCES`) (0.2.17) | Vu sur l'émulateur ; **connu, pas corrigé** : tourner l'écran pendant le tout premier chargement 3D après une installation peut figer l'appli (« ne répond pas », `flushAndWait` de SceneView à la destruction de la surface), déjà présent avant, vu seulement sur l'émulateur |
| Mode paysage économe (0.2.18, `ui/coverflow/ScenePacer.kt`, `LocalBackdropHidden`) : la 3D ne se redessine que si quelque chose bouge (ce qui n'est pas un état Compose doit appeler `pacer.wake()`), l'appli cachée par le plein écran ou le lecteur ne s'anime plus | CPU au repos sur l'émulateur : pochettes CD 100 % → 0 %, cassettes 154 % → 0 % ; **pas mesuré sur le téléphone** ; **connu, pas corrigé** : le premier chargement d'un CD après une installation peut bloquer l'interface plus de 5 s sur l'émulateur (`engine.flushAndWait()` de `Stereo3D.kt` pendant la compilation des shaders), déjà présent en 0.2.17 |
| Écrans de démarrage refaits (0.2.19, `ui/onboarding/Onboarding.kt`) : connexion et choix des dossiers dans le style de l'appli (nuage, verre), Retour qui remonte d'un dossier, flèche vers la bibliothèque depuis « Dossiers Drive ». Aperçu sans Drive : `VisualizerPreviewActivity --es onboarding signin` (ou `error`, `folders`, `subfolder`), build debug | Vu sur l'émulateur avec de faux dossiers ; **vraie connexion Google, style Minimaliste et tablette pas essayés** |
| Musique du téléphone (0.3.0, `local/`, conception dans `docs/superpowers/specs/`) : premier lancement en un bouton, **une seule source à la fois** (choix de Paul), changée dans le menu avec relance de l'appli ; une base par source (`MusicSource` : `tashu-local.db`, `tashu.db`), rien n'est perdu en changeant ; morceaux `local:<chemin>`, albums groupés par tag, base v10 (`album_view` sans dossier obligatoire), guide « Bien ranger sa musique » | Vérifié sur l'émulateur : migration v9, scan, lecture en mode avion, ajout et suppression de fichiers, autorisation refusée puis retirée, changement de source ; **pas testé** : vrai compte Drive, carte SD, Android 9 à 12, téléphone de Paul |
| Paroles mot par mot (0.3.1) : heure des mots lue dans le `lyricsfile` de LRCLIB (`LyricsFile`, converti en LRC enrichi), estimée sinon (`estimateWords`) ; anciennes paroles en cache recherchées une fois (`WORD_SYNC_SINCE`) | Tests et émulateur |
| Tablette en paysage (0.3.0) : lecteur en deux colonnes, grande pochette à gauche, commandes à droite (`wide` dans `NowPlayingScreen`) | Vu sur l'émulateur, pas sur une vraie tablette |
| Corrections 0.2.15 : bouton égaliseur à la même hauteur que les autres pastilles ; chat retourné au bout droit de la barre (ne cache plus la qualité audio) ; « Mon GIF » au lieu de « Lien perso » | Vu sur le téléphone |

## Décisions de Paul (à respecter)

- Commits et releases avec le compte GitHub perso de Paul : auteur `PaulGournay <151144120+PaulGournay@users.noreply.github.com>` (configuré en local dans ce dépôt), `gh` connecté en `PaulGournay`.
- Jamais de mention de l'assistant IA dans les commits, PR ou notes de release. Messages « Tashu 0.2.x : … ».
- Releases sur `main`, `versionName` + `versionCode` montés à chaque fois (prochaine : 0.3.2, `versionCode` 24), notes en français avec les crédits CC BY des modèles 3D, APK `Tashu-player-X.Y.Z.apk` signé avec la clé de debug (SHA-1 `2b86a3d8…16931`).
- Tests : depuis le 02/12, **c'est Paul qui teste**. Compiler, installer (`adb install -r`, téléphone Pixel 9 en USB) et lui donner une liste courte (une ligne par test : le geste, ce qu'il doit voir). Ne plus piloter son téléphone. Jamais `pm clear`, désinstallation ou données de test dans sa base. Pas d'émulateur.
- Valider les choix d'interface avec Paul avant de coder.

### Suite après l'album
Environ 1 morceau sur 3 du même artiste, le reste du même genre et des artistes écoutés juste avant/après (table `play_history`) ; jamais un morceau de l'album ni un doublon ; lots de 25. Interrupteur « Continuer après l'album » (Personnalisation > Lecture), activé par défaut. Libellé « Suite : radio de <album> » dans la file. Pas si répétition active ni si la file ne vient pas d'un album.

### Genres
Le tag du fichier reste prioritaire ; recherche en ligne seulement s'il est vide, « Music », « Unknown genre » ou « People & Blogs ». Last.fm abandonné (clé API réservée au Pro payant). Affichage « majuscule au début ». Fusions : Rap = « Hip hop », Rage = « Rage rap », French rap = « French hip hop ». Un album apparaît une fois dans le tri Genre (genre principal), dans tous ses genres avec une pastille. Artiste sans résultat : nouvel essai après 30 jours.

### Page artiste
Accès depuis Recherche, page album, lecteur, Accueil. Les invités (« feat. ») n'ont une photo que si une preuve Deezer confirme que c'est le bon artiste. La radio d'artiste marche même si « Continuer après l'album » est coupé.

### Playlists
- Onglet « Playlists » dans la barre du bas : Titres likés, puis playlists de Paul, puis listes automatiques. L'onglet « Listes » de la Bibliothèque disparaît.
- Créer / renommer / supprimer ; réordonner (glisser) et retirer (glisser de côté) ; « Ajouter à une playlist » depuis un morceau, un album entier et le lecteur.
- Like = `rating >= 5` (cœur déjà cliquable dans le lecteur et la page album). Ajouter un cœur cliquable sur le mini-lecteur, et un petit cœur indicateur (non cliquable) dans les autres listes. « Titres likés » trié du plus récemment liké.
- Listes automatiques gardées : « Ajoutés récemment », « Pas écoutés depuis 30 jours », nouvelle « Les plus écoutés » (50, règle des stats : ≥ 30 s et ≥ 50 % ou ≥ 4 min). Retirées : Hi-Res, FLAC jazz, Notés 4 étoiles.
- Onglet Morceaux : style de l'onglet Albums (verre, dégradé visible), pochette, cœur, durée, menu … (Ajouter à une playlist, Lire ensuite, Aller à l'album, Aller à l'artiste) ; compteur, tri (Titre, Artiste, Album, Date d'ajout, Écoutes) et pastilles de genre ; titres sans le numéro de piste collé au début (affichage seulement, prudence avec les vrais titres comme « 24 » ou « 12TH HR ») ; « Artiste inconnu » remplacé par l'artiste de l'album.
- Onglet Dossiers : liste améliorée, on entre directement dans le dossier racine s'il est seul (Life Music), petite pochette, nombre de morceaux, style verre.
- Bug : quand Tashu passe en arrière-plan pendant « Rescanner Drive », le ScanWorker est annulé puis rend RETRY. Le travail en cours ajoute un service de premier plan WorkManager (`dataSync`, voir le manifeste) : à vérifier.

## Ce qu'il reste à faire

1. Que Paul essaie les actions de playlist (créer, renommer, réordonner, retirer, ajouter depuis un morceau / album / le lecteur).
2. Vérifier : bouton Radio de la page artiste.
3. Questions ouvertes sur les gestes : seuil d'ouverture du lecteur à 20 % du trajet ; léger écrasement quand le mini-lecteur se repose ; activer le retour prédictif dans le manifeste (le lecteur suivrait le geste Retour) ; bouton « précédent » qui revient au début après 3 s alors que le glissé passe toujours au morceau précédent.

## Repères techniques

- Base Room : v5 (origine des morceaux de la file), v6 (`artist_genres`, `tracks.onlineGenre`), v7 (`artist_info`, `queues.radioArtist`), v8 (playlists). Schémas exportés dans `app/schemas/`.
- Sources en ligne : MusicBrainz (1 requête/s, User-Agent `TashuPlayer/<version> ( https://github.com/PaulGournay/Tashu-player )`), Wikidata (P136 genres, contrôle musicien/groupe), Deezer (`api.deezer.com`, photos), Wikipédia REST `page/summary`. Aucune clé.
- Correctif à garder : `releaseSceneView()` (`ui/coverflow/Stereo3D.kt`) appelé par un `DisposableEffect` placé APRÈS `Scene(...)` dans toute scène 3D.
- Compilation : la RAM était juste sur l'ancien poste (une compilation à la fois, `bash gradlew --stop` après). Le client OAuth vient de `TASHU_WEB_CLIENT_ID` dans `~/.gradle/gradle.properties` (hors dépôt) : à recopier sur le nouveau poste, ainsi que `~/.android/debug.keystore` (même clé de signature, sinon il faut désinstaller l'app du téléphone et la connexion Google casse).
- Logo : sources dans `design/logo/` (`logo_original.jpg` de Paul, `logo_buste_gemini.png` refait par Gemini, `tashu_logo_rond_1024.png`, `cadrage.txt` = rayon et centre du cercle sur l'image Gemini). Fond sable `#DCCEBE`. Cadrage choisi : le chat occupe 92 % du rond.
- Tri « Nombre d'écoutes » (`tracks.playCount`) : depuis le 02/12, incrémenté par `ListenTracker` seulement quand une écoute compte (règle `listenCounts`, la même que les stats) ; les compteurs d'avant restent tels quels.
