# Reprise du travail en cours (01/12/2026)

Travail fait après la 0.2.5, **pas encore publié** (pas de release). Tout est sur la branche `en-cours` ; `main` reste à la 0.2.5.

## État par fonctionnalité

| Fonctionnalité | État |
|---|---|
| Suite automatique après un album (« radio de l'album ») | Fini, vérifié sur le téléphone |
| Boutons d'écouteurs : 1 appui pause, 2 suivant, 3 précédent (400 ms) | Fini, vérifié par `adb input keyevent 79` ; pas encore avec de vrais écouteurs |
| Genres trouvés en ligne (MusicBrainz puis Wikidata) + tri « Genre » et pastilles dans Bibliothèque > Albums | Fini, vérifié sur le téléphone |
| Page artiste (photo Deezer, résumé Wikipédia FR sinon EN, albums, morceaux, stats, Radio de l'artiste) + pastilles de genre sur la page album | Fini, vérifié ; bouton Radio pas essayé sur l'appareil |
| Logo (chat sphynx au casque) : icône, démarrage Android 12+, menu 3 barres, connexion, bibliothèque vide | Fini, vu sur le téléphone (démarrage, menu) |
| Playlists, Titres likés, onglet Playlists, refonte des onglets Morceaux et Dossiers, bug du scan | **Interrompu en cours de route** : compile (APK du 01/12 17:10, installé sur le téléphone à 17:11) mais **rien n'est vérifié** |

## Décisions de Paul (à respecter)

- Jamais de mention de l'assistant IA dans les commits, PR ou notes de release. Messages « Tashu 0.2.x : … ».
- Releases sur `main`, `versionName` + `versionCode` montés à chaque fois (prochaine : 0.2.6, `versionCode` 8), notes en français avec les crédits CC BY des modèles 3D, APK `Tashu-player-X.Y.Z.apk` signé avec la clé de debug (SHA-1 `2b86a3d8…16931`).
- Tests sur le téléphone de Paul (Pixel 9 en USB), pas sur l'émulateur, et **courts** : une installation (`adb install -r`), les chiffres lus dans la base, quelques captures. Jamais `pm clear`, désinstallation ou données de test dans sa base. Ne lancer aucune lecture. Vérifier avant chaque geste que Tashu est au premier plan (Paul se sert de son téléphone).
- Valider les choix d'interface avec Paul avant de coder.

### Suite après l'album
Environ 1 morceau sur 3 du même artiste, le reste du même genre et des artistes écoutés juste avant/après (table `play_history`) ; jamais un morceau de l'album ni un doublon ; lots de 25. Interrupteur « Continuer après l'album » (Personnalisation > Lecture), activé par défaut. Libellé « Suite : radio de <album> » dans la file. Pas si répétition active ni si la file ne vient pas d'un album.

### Genres
Le tag du fichier reste prioritaire ; recherche en ligne seulement s'il est vide, « Music », « Unknown genre » ou « People & Blogs ». Last.fm abandonné (clé API réservée au Pro payant). Affichage « majuscule au début ». Fusions : Rap = « Hip hop », Rage = « Rage rap », French rap = « French hip hop ». Un album apparaît une fois dans le tri Genre (genre principal), dans tous ses genres avec une pastille. Artiste sans résultat : nouvel essai après 30 jours.

### Page artiste
Accès depuis Recherche, page album, lecteur, Accueil. Les invités (« feat. ») n'ont une photo que si une preuve Deezer confirme que c'est le bon artiste. La radio d'artiste marche même si « Continuer après l'album » est coupé.

### Playlists (en cours)
- Onglet « Playlists » dans la barre du bas : Titres likés, puis playlists de Paul, puis listes automatiques. L'onglet « Listes » de la Bibliothèque disparaît.
- Créer / renommer / supprimer ; réordonner (glisser) et retirer (glisser de côté) ; « Ajouter à une playlist » depuis un morceau, un album entier et le lecteur.
- Like = `rating >= 5` (cœur déjà cliquable dans le lecteur et la page album). Ajouter un cœur cliquable sur le mini-lecteur, et un petit cœur indicateur (non cliquable) dans les autres listes. « Titres likés » trié du plus récemment liké.
- Listes automatiques gardées : « Ajoutés récemment », « Pas écoutés depuis 30 jours », nouvelle « Les plus écoutés » (50, règle des stats : ≥ 30 s et ≥ 50 % ou ≥ 4 min). Retirées : Hi-Res, FLAC jazz, Notés 4 étoiles.
- Onglet Morceaux : style de l'onglet Albums (verre, dégradé visible), pochette, cœur, durée, menu … (Ajouter à une playlist, Lire ensuite, Aller à l'album, Aller à l'artiste) ; compteur, tri (Titre, Artiste, Album, Date d'ajout, Écoutes) et pastilles de genre ; titres sans le numéro de piste collé au début (affichage seulement, prudence avec les vrais titres comme « 24 » ou « 12TH HR ») ; « Artiste inconnu » remplacé par l'artiste de l'album.
- Onglet Dossiers : liste améliorée, on entre directement dans le dossier racine s'il est seul (Life Music), petite pochette, nombre de morceaux, style verre.
- Bug : quand Tashu passe en arrière-plan pendant « Rescanner Drive », le ScanWorker est annulé puis rend RETRY. Le travail en cours ajoute un service de premier plan WorkManager (`dataSync`, voir le manifeste) : à vérifier.

## Ce qu'il reste à faire

1. Relire le diff des playlists (fichiers `ui/library/Playlists.kt`, `ui/library/Tracks.kt`, base v8 `MIGRATION_7_8`, `ScanWorker.kt`, manifeste), comparer `MIGRATION_7_8` avec `app/schemas/.../8.json`, finir ce qui manque, compiler, tester court sur le téléphone. La base du téléphone est peut-être déjà en v8 (APK installé à 17:11) : ne pas changer la v8 sans le vérifier.
2. Vérifier : bouton Radio de la page artiste, vrais écouteurs (1, 2, 3 appuis), fin de la recherche des photos d'artistes (menu > Rescanner Drive, Tashu au premier plan, ~11 à 17 min la première fois).
3. Quand Paul le demande : release 0.2.6 (tout ce qui précède).

## Repères techniques

- Base Room : v5 (origine des morceaux de la file), v6 (`artist_genres`, `tracks.onlineGenre`), v7 (`artist_info`, `queues.radioArtist`), v8 (playlists, en cours). Schémas exportés dans `app/schemas/`.
- Sources en ligne : MusicBrainz (1 requête/s, User-Agent `TashuPlayer/<version> ( https://github.com/PaulGournay/Tashu-player )`), Wikidata (P136 genres, contrôle musicien/groupe), Deezer (`api.deezer.com`, photos), Wikipédia REST `page/summary`. Aucune clé.
- Correctif à garder : `releaseSceneView()` (`ui/coverflow/Stereo3D.kt`) appelé par un `DisposableEffect` placé APRÈS `Scene(...)` dans toute scène 3D.
- Compilation : la RAM était juste sur l'ancien poste (une compilation à la fois, `bash gradlew --stop` après). Le client OAuth vient de `TASHU_WEB_CLIENT_ID` dans `~/.gradle/gradle.properties` (hors dépôt) : à recopier sur le nouveau poste, ainsi que `~/.android/debug.keystore` (même clé de signature, sinon il faut désinstaller l'app du téléphone et la connexion Google casse).
- Logo : sources dans `design/logo/` (`logo_original.jpg` de Paul, `logo_buste_gemini.png` refait par Gemini, `tashu_logo_rond_1024.png`, `cadrage.txt` = rayon et centre du cercle sur l'image Gemini). Fond sable `#DCCEBE`. Cadrage choisi : le chat occupe 92 % du rond.
- Hors code, pour mémoire : liste Keep « Albums à mettre sur le Drive (Canette) » faite ; demandes de données Spotify (compte + historique étendu) en attente de confirmation dans la boîte calamarskate1@gmail.com.
- Question restée sans réponse : aligner le tri « Nombre d'écoutes » (ancien `markPlayed`, compte chaque changement de morceau) sur la règle des statistiques ?
