# Musique du téléphone : étapes

Conception : `docs/superpowers/specs/2026-12-27-musique-du-telephone-design.md`. Réalisation directe, dans l'ordre.

1. **Règles pures et tests** : `local/LocalIds.kt` (identifiants, clé d'album, artiste tiré du dossier, filtre des sons), `src/test`.
2. **Lecture des tags partagée** : interface `ByteSource` (Drive et fichier local), `TrackTags` et `TrackStore` extraits de `DriveMusicScanner`.
3. **Base v10** : `album_view` sans dossier obligatoire.
4. **Scan local** : `LocalMusicScanner`, `LocalScanWorker`, `ScanMonitor` (progression commune).
5. **Lecture** : `file://` direct, préchargement limité à Drive, fichier disparu = morceau suivant.
6. **Interface** : accueil, menu, bibliothèque vide, « Bien ranger sa musique », navigation selon la source choisie, une seule à la fois, une base chacune (`MusicSource`).
7. **Vérification** : tests, mise à jour depuis la 0.2.19 et premier lancement sur l'émulateur, README, `REPRISE.md`.

Cas à surveiller : morceaux en vrac sans tag ; compilation sans artiste d'album ; autorisation retirée ; carte SD absente ; changement de source aller-retour.
