# Musique du téléphone d'abord, Google Drive en option

Version visée : 0.3.0. Même dépôt (public), même application, même APK.

## Pourquoi

Tashu doit pouvoir être montré à n'importe qui. Aujourd'hui il faut un compte Google, une autorisation Drive et un choix de dossiers avant d'entendre un morceau. Avec la musique du téléphone, un seul appui suffit.

## Buts

- Du premier lancement à la bibliothèque remplie : un bouton et l'autorisation d'Android, sans compte ni dossier à choisir.
- Le lecteur, les paroles, la 3D, les playlists, les stats et la radio marchent pareil avec les deux sources.
- Drive reste disponible, à la place du téléphone : une seule source à la fois (décision de Paul du 27/12, après une première version qui mélangeait les deux).
- Une installation Drive existante garde tout après la mise à jour : morceaux, likes, playlists, stats, réglages.

## Hors périmètre

- Modifier, déplacer ou supprimer des fichiers.
- Publier sur le Play Store, changer le nom de l'application ou du dépôt.
- Lire les fichiers `.lrc` et `cover.jpg` du téléphone.

## À éviter absolument

- Perdre les likes, playlists ou stats d'une source en passant à l'autre.
- Une bibliothèque vidée parce que l'autorisation a été retirée ou qu'une carte SD est absente.
- Un écran Google imposé à quelqu'un qui n'utilise que son téléphone.

## Approches

- **A. Une application, deux sources (choisie par Paul).** Un seul APK et « Mettre à jour » ne change pas. Chaque source a sa base.
- **B. Deux applications dans le dépôt.** L'application « téléphone » serait plus simple, mais chaque release aurait deux APK et la mise à jour serait à adapter.

## Ce que voit l'utilisateur

### Premier lancement

```
 [logo chat]
 Ta musique,
 partout avec toi.
 Tashu lit les morceaux de ton téléphone.
 Rien n'est modifié ni supprimé.

 (  Écouter la musique du téléphone  )
        Utiliser Google Drive
```

- Le gros bouton demande l'autorisation, puis ouvre la bibliothèque, qui se remplit pendant le scan.
- Autorisation refusée : un panneau explique pourquoi elle est nécessaire. Si Android ne la redemande plus, le bouton ouvre les réglages de l'application.
- « Utiliser Google Drive » suit le parcours actuel : connexion, puis choix des dossiers. Retour ramène à cet écran.
- Aucun morceau trouvé : la bibliothèque dit où mettre ses fichiers (dossier Musique ou Téléchargements) et propose Google Drive.

### Menu

```
 Bibliothèque
 Musique du téléphone      Changer
 Actualiser la bibliothèque
 Statistiques
 Bien ranger sa musique
 Personnalisation
```

- « Changer » demande une confirmation, puis relance l'application sur l'autre bibliothèque. La première est gardée telle quelle.
- « Actualiser » relance la source choisie. Avec Drive, une ligne « Dossiers Drive » s'ajoute au menu.
- Les textes qui supposent Drive (bibliothèque vide, indexation, sous-titre du menu) deviennent neutres.

### « Bien ranger sa musique »

Demandé par Paul : montrer comment les albums doivent être rangés. Un écran d'aide illustré, dans le style de l'application :

```
 Musique/
 └─ Daft Punk/               l'artiste
    └─ Discovery/            l'album
       ├─ 01 One More Time.mp3
       └─ 02 Aerodynamic.mp3
```

- Trois règles sous le schéma : un dossier par album, le numéro au début du nom, la pochette dans le fichier.
- Une phrase rassure : si les morceaux ont déjà leurs infos (tags), Tashu les range seul, même en vrac.
- Un sélecteur Téléphone / Google Drive : pour Drive, un dossier = un album, et `cover.jpg` et les fichiers `.lrc` du dossier sont lus.
- Accès : le menu, la bibliothèque vide et l'écran de choix des dossiers Drive. Pas d'étape en plus au premier lancement.
- Le même schéma figure dans le README.

### README et page GitHub

- Accroche, description du dépôt et installation : la musique du téléphone d'abord.
- Google Drive passe plus bas, en « option avancée », avec sa limite : tant que le projet Google est en mode Test, seuls les comptes ajoutés à la main peuvent se connecter.

## Comment ça marche

### Trouver les morceaux

- Source : `MediaStore.Audio`. Autorisation `READ_MEDIA_AUDIO` (Android 13+) ou `READ_EXTERNAL_STORAGE` (avant). Android 10 a besoin de `requestLegacyExternalStorage`.
- Gardés : fichiers marqués comme musique, d'au moins 30 s. Exclus : sonneries, alarmes, notifications, enregistrements, dossiers WhatsApp.
- Tags lus dans le fichier avec le même code que Drive (`TagParser`, `EmbeddedPictures`, `MediaMetadataRetriever`), pour garder ReplayGain, BPM, paroles et qualité audio. Le lecteur d'octets devient une interface avec deux versions : Drive et fichier local.
- Un fichier dont la taille et la date n'ont pas changé est ignoré.
- Scan au lancement, quand le contenu change pendant que l'application est ouverte, et à la demande. Pas besoin de réseau.

### Identifiants

- Morceau local : `local:<chemin complet>`. Un morceau Drive garde son `fileId` actuel, donc rien à migrer.
- Le chemin est préféré au numéro MediaStore, qui peut changer (carte SD retirée, base d'Android reconstruite). Conséquence : renommer ou déplacer un fichier en fait un nouveau morceau.

### Albums

Avec Drive, un dossier est un album. Sur un téléphone, tout est souvent en vrac dans Téléchargements, qui deviendrait un seul faux album.

- Morceau local : album = tag Album + artiste de l'album. Sans tag Album : le dossier, comme pour Drive.
- `album_view` ne doit plus exiger un dossier du même identifiant. Base v10, avec une migration qui recrée seulement la vue.
- Morceau local sans tag Artiste, rangé dans `Musique/Artiste/Album/` : l'artiste est le nom du dossier parent de l'album. Ailleurs : « Artiste inconnu ».
- L'onglet Dossiers montre l'arborescence réelle du téléphone .

### Une base par source

- `tashu.db` reste celle de Drive, `tashu-local.db` est celle du téléphone. La source, lue avant l'ouverture de la base, décide du fichier ; en changer relance l'application.
- Installation déjà connectée à Drive : elle y reste sans rien demander.
- Scan local sans autorisation : arrêt sans rien effacer. Volume (carte SD) absent : ses morceaux sont gardés.

### Lecture

- `file://` pour les morceaux locaux, `gdrive://` pour Drive ; la pile de lecture choisit selon l'adresse. Un morceau local ne passe par aucun cache.
- Préchargement et hors ligne ignorent les morceaux locaux.
- Fichier disparu : le lecteur passe au suivant.
- Drive déconnecté : aucune demande Google automatique.

### Démarrage

- Téléphone : bibliothèque directe. Drive : connexion, dossiers, bibliothèque. Rien de choisi : accueil.
- Accès Drive expiré : écran de connexion, avec un retour vers l'accueil pour choisir le téléphone.

## Vérification

- Tests automatiques : clé d'album, artiste tiré du dossier, filtre des sons ; à la main, migration v9 vers v10.
- Émulateur : premier lancement, refus de l'autorisation, fichiers en vrac dans Téléchargements, fichiers sans tag, ajout et suppression d'un fichier, lecture en mode avion.
- Par Paul, sur son téléphone : mise à jour par-dessus la 0.2.19, bibliothèque Drive intacte, puis passage à la musique du téléphone et retour.

## Laissé à la réalisation

Découpage des classes, noms, ordre des étapes, disposition fine du menu dans le style existant.
