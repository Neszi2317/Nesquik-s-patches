# Vérifications du filtre de dates

## Compatibilité YouTube 21.50.522

Nesquik’s patches **0.4.40**, Morphe Patches **2.7.0-dev.5** et Morphe Desktop **2.7.1-dev.5** : le test ciblé et le test étendu (142 patchs appliqués) réussissent sur l’APK YouTube **21.50.522** (versionCode 1561322576). Le test ciblé de non-régression passe aussi sur **21.49.128** avec Morphe **2.7.0-dev.3**.

Le vérificateur de l’APK signé confirme la loupe, la redirection vers le dialogue, le contrôle anti-doublon sur les menus compacts, le branchement des confirmations d’ajout à « À regarder plus tard », la voie Takeout et 234 références aux classes Morphe. Le nouveau callback copie son paramètre de réponse vers un registre local avant le cast : le hook utilise ce registre contrôlé. Pas de test de l’interface sur un téléphone connecté ni d’application des autres patchs personnalisés à cette version.

```bash
java -jar morphe-desktop-2.7.1-dev.5-all.jar patch --exclusive \
  -p patches-2.7.0-dev.5.mpp -e 'Playlist search' \
  -p bundles/Nesquiks-patches-0.4.40.mpp -e 'YouTube: Playlist Search & Date Filter (21.50.522)' \
  -o out-21.50.522.apk youtube-21.50.522.apk
java -cp morphe-desktop-2.7.1-dev.5-all.jar youtube/playlist-date-filter/tests/VerifyApk.java \
  out-21.50.522.apk 21.50.522 --playlist-only
```


## Version 0.2.8

Sur YouTube 21.49.128 avec Desktop 2.7.1-dev.5, la version 0.4.31 échoue avec Morphe Patches 2.7.0-dev.1 car SaveToWatchLaterRequest a disparu. Le bouton utilise maintenant une commande native. La version 0.4.32 conserve le contrôle de la réponse native et de EditPlaylistRequest, et vérifie aussi la requête dédiée quand elle existe.

Les essais avec 2.7.0-dev.1 (141 patchs) et 2.6.0-dev.12 (140 patchs) passent avec les options ci-dessous en remplaçant les versions du bundle et de Morphe. Les deux APK signés passent VerifyApk avec 234 références résolues. Les 67 assertions JVM passent. Le test ne couvre pas une session connectée sur téléphone.

## Version 0.2.7

YouTube 21.49.128, Morphe Desktop 2.7.0 et Morphe Patches 2.6.0-dev.12. Les 139 patchs ont été appliqués. La signature et les 234 références à Morphe sont valides. Le contrôle porte sur la playlist uniquement pour cette version. Les 67 assertions JVM passent.

La première compilation référençait encore la méthode à deux boutons de CustomDialog. Le contrôle DEX a détecté son absence dans dev.12. Le module construit désormais les trois rangées localement. Un essai isolé sous Robolectric (API 34, français, 360 dp et 320 dp en mode nuit) a ouvert le dialogue pour WL et une playlist ordinaire et transmis le texte par le clavier ou le bouton. Cet essai ne couvre ni le serveur ni le rendu sur un appareil Samsung.

    java -jar morphe-desktop-2.7.0-all.jar patch \
      -p patches-2.6.0-dev.12.mpp -e 'Playlist search' -e 'GmsCore support' \
      -e 'Save to Watch later' -e 'Feed video actions' \
      -p bundles/Nesquiks-patches-0.4.28.mpp -e 'YouTube: Playlist Search & Date Filter (21.49.128)' \
      -o out.apk youtube-21.49.128.apk
    java -Xmx3g -cp morphe-desktop-2.7.0-all.jar youtube/playlist-date-filter/tests/VerifyApk.java out.apk 21.49.128

## Version 0.2.6

Sur l’APK **YouTube 21.49.124**, **Morphe Patches 2.6.0-dev.2** et **Nesquik’s patches 0.4.24** ont appliqué et signé l’APK avec 135 patchs sélectionnés. Un second essai a appliqué 137 patchs en ajoutant les deux extensions Ask encore hors de leur plage déclarée. Le contrôle DEX vérifie l’accès à la loupe en l’absence du bouton de recherche globale, la redirection vers le dialogue arrondi, les ajouts confirmés à « À regarder plus tard » et le tracé natif des sous-titres arrondis avec **Captions** activé. Les 67 assertions JVM du filtre par dates passent également.

```sh
java -jar morphe-desktop-2.6.3-all.jar patch \
  -p patches-2.6.0-dev.2.mpp -e 'Playlist search' -e 'GmsCore support' -e 'Save to Watch later' \
  -p bundles/Nesquiks-patches-0.4.24.mpp -e 'YouTube: Playlist Search & Date Filter (21.49.124)' \
  -e 'Rounded YouTube Captions (21.49.124)' -e 'Universal auto-translated captions' \
  -o out-21.49.124.apk -r patch-report.json youtube-21.49.124.apk

java -Xmx4g -cp .toolchain/morphe.jar \
  youtube/playlist-date-filter/tests/VerifyApk.java out-21.49.124.apk 21.49.124
```

## Version 0.2.4

- Le vérificateur DEX contrôle la priorité d’affichage de la loupe pour **21.47.483** et l’absence d’appels aux anciennes méthodes de dialogue Morphe.
- Sur **21.47.483** avec **Morphe Patches 2.5.0-dev.11**, vérifier la loupe avec le Galaxy S24 en portrait et avec la Tab S9 FE. Ouvrir **Vidéos « J’aime »** et lancer une recherche textuelle, puis une recherche avec dates.
- Dans **À regarder plus tard**, vérifier la sélection **Date d’ajout**, le bouton d’import Takeout et la navigation des résultats. Vérifier également l’ouverture du dialogue sur la configuration historique **21.30.216 / Morphe 2.4.0-dev.9**.

## Version 0.2.3

| APK YouTube | Morphe Patches | Vérification |
| --- | --- | --- |
| 21.30.216 | 2.4.0-dev.9 et dev.12 | Patching et signature avec le patch historique. Une redirection de dialogue, une confirmation native et deux chemins d’ajout Morphe. |
| 21.47.483 | 2.4.0-dev.12 | Patching et signature avec les deux patchs de la tablette. Même vérification de la recherche et des confirmations. Le tracé arrondi et les deux alignements centrés sont présents dans le DEX. |
| 21.46.522 | — | Patching et signature de la variante des sous-titres arrondis. |

Les 67 assertions JVM de la suite historique passent. Un second essai sur 21.47.483 a appliqué 130 patchs, dont les deux corrections, avec les réglages par défaut des sources et la recherche de playlist activée. Les résultats sur un compte privé et l’affichage sur la tablette restent à vérifier en utilisation réelle.

Pour reproduire le test historique 21.47.483 avec le bundle complet, utilise le MPP officiel 2.4.0-dev.12 et le vérificateur DEX du tag `v0.4.7`.

```sh
java -jar .toolchain/morphe.jar patch --exclusive --validate --bytecode-mode FULL \
  -p patches-2.4.0-dev.12.mpp -e 'Playlist search' -e 'GmsCore support' \
  -e 'Save to Watch later' -e 'Feed video actions' \
  -p bundles/Nesquiks-patches-0.4.7.mpp -e 'YouTube: Playlist Search & Date Filter (21.47.483)' \
  -e 'Rounded YouTube Captions (21.47.483)' \
  -o out-21.47.483.apk -r patch-report.json youtube-21.47.483.apk

java -Xmx3g -cp .toolchain/morphe.jar \
  youtube/playlist-date-filter/tests/VerifyApk.java out-21.47.483.apk 21.47.483
```

## Version 0.2.2

La cible reste YouTube **21.30.216** et Morphe **2.4.0-dev.9**. La validation de la version précédente est disponible dans la [release 0.4.3](https://github.com/Neszi2317/Nesquik-s-patches/blob/v0.4.3/youtube/playlist-date-filter/TESTS.md).

| Vérification | Résultat |
| --- | --- |
| Filtre par dates de publication | 26 assertions Java |
| Import Google Takeout | 13 assertions sur les en-têtes français, les horodatages, les dates strictes, le BOM, les guillemets, les doublons incohérents et les colonnes attendues |
| Rapprochement local des dates | 15 assertions sur les dates inconnues, la première association, le fuseau, les entrées retirées puis réajoutées et la priorité des confirmations |
| Confirmation d’un ajout | 13 assertions sur les réponses natives et JSON, dont échec, autre playlist, doublon sans résultat d’ajout, suppression, vidéo différente et ajout de plusieurs vidéos |
| Bundle Morphe | Archives MPP validées et patch listé pour YouTube 21.30.216 via la CLI |
| Validation de l’APK | Compilation, patching signé et audit des appels d’import et de confirmation dans l’APK fourni |
| Essai avec un compte YouTube réel | Le chargement des pages privées et l’affichage des résultats restent à vérifier sur téléphone. |

La version 0.2.1 rejetait l’import si le chargement complet de la playlist échouait après lecture du CSV. La version 0.2.2 enregistre les dates dans la base locale dès que le CSV est validé. Elle n’associe chaque date qu’au moment où l’identifiant de l’entrée apparaît dans une page. Une pagination interrompue conserve les résultats déjà trouvés et affiche le manque de couverture.

Le callback dédié aux éditions de playlists traite la réponse typée du serveur. Le filtre ne stocke aucun horodatage au moment où YouTube prépare la requête. Il choisit les entrées nouvellement ajoutées confirmées dans la réponse, rapproche chaque résultat de la vidéo demandée et conserve l’horodatage existant si le même identifiant d’entrée est rencontré de nouveau.

## Reproduire la version 0.2.2

Utilise le vérificateur DEX du tag `v0.4.6`.

```sh
youtube/playlist-date-filter/tests/host.sh .toolchain

java -jar .toolchain/morphe.jar patch --exclusive --validate --bytecode-mode FULL \
  -p .toolchain/official-playlist.mpp -e 'Playlist search' -e 'GmsCore support' \
  -e 'Save to Watch later' -e 'Feed video actions' \
  -p bundles/Nesquiks-patches-0.4.6.mpp -e 'YouTube: Playlist Search & Date Filter' \
  -o out.apk -r patch-report.json youtube-21.30.216.apk

java -Xmx3g -cp .toolchain/morphe.jar \
  youtube/playlist-date-filter/tests/VerifyApk.java out.apk
```

## Essai sur téléphone

1. Choisir une ancienne entrée de la liste connue dans le CSV. Dans « À regarder plus tard », ouvrir **Date d’ajout** et importer le CSV. Vérifier le nombre de dates stockées. Chercher ensuite le jour de l’entrée, fermer et rouvrir YouTube, puis répéter la recherche sans réimporter.
2. Ajouter une nouvelle vidéo par le bouton natif **Enregistrer**, fermer l’application, la relancer et chercher les ajouts du jour. Répéter avec le raccourci Morphe si activé.
3. Tester le doublon et le retrait suivi d’un nouvel ajout. Le doublon conserve la date existante, tandis qu’un nouvel identifiant d’entrée reçoit la date du nouvel ajout.
4. Ajouter une vidéo sur un deuxième appareil, puis vérifier le compteur des dates inconnues. Réimporter un export plus récent pour récupérer la date si nécessaire.

## YouTube 21.50.523

La méthode native reste `Lanic;->o(Lamxo;Ljava/lang/Object;)V` ; ses types et
champs ont été comparés sur la base de version 1561322586 signée par Google.
Activer **Playlist search** (Morphe Patches 2.7.0-dev.6) et **YouTube: Playlist
Search & Date Filter (21.50.523)**. Passer `21.50.523 --playlist-only` à
`VerifyApk.java` pour vérifier la signature, le menu, la boîte de recherche
et les chemins d’ajout à Regarder plus tard. Le test ne remplace pas un essai
de l’interface avec un compte connecté.

## YouTube 21.50.524

APK standard universel signé par Google, versionCode 1561322596.
Avec Morphe Patches 2.7.0-dev.9, sélectionner **Playlist search** et
**YouTube: Playlist Search & Date Filter (21.50.524)**. Le vérificateur
`VerifyApk.java APK 21.50.524 --playlist-only` contrôle notamment que le
menu compact garde la loupe même en l’absence de la recherche générale
(configuration téléphone), sans dupliquer l’action ni l’afficher ailleurs
que dans les playlists. Vérification du code injecté et de la signature,
pas un essai sur téléphone ou tablette avec compte connecté.

## Morphe 2.8.0-dev.3 (2026-12-24)

The official editor now calls `PlaylistRoutes.send` from `EditPlaylistRequest.fetch`.
The patch captures the request body and the returned JSONObject before the
official parser converts it to String. Morphe 2.7 still uses `sendRequest`.
The renderer text parser is local because Morphe 2.8 removed
`ChannelSearchRequest.parseText`. The complete bundle preserves every other
runtime extension byte for byte from 0.4.46.

- Run `tests/host.sh` (73 assertions including text renderer tests).
- Compile `src/PlaylistDateFilterPatch.kt` and `tests/WatchLaterHookTest.kt` together
  with the pinned Kotlin toolchain; invoke `fr.nesquik.patch.playlistdate.WatchLaterHookTestKt`
  with `extensions/youtube.mpe` extracted as DEX from authentic official 2.7.0-dev.9 and 2.8.0-dev.3 bundles respectively.
- Extract the three Morphe extension DEX files as `yt27.dex`, `shared27.dex`,
  `shared-youtube27.dex` and equivalent `28` files, plus the updated
  `extensions/nesquik-playlist-date.dex` as `runtime.dex`; run
  `java -cp morphe28.jar CheckLinks.java 27 28` from that directory.
  All 231 method/field references resolved for both versions.

The hook and runtime linkage checks use the exact official extension DEX files.
A full APK patch of YouTube 21.50.524 and phone/tablet testing were not performed
in this update: the original APK was not accessible from APKMirror. The native
YouTube completion fingerprint is unchanged from the previously tested 0.4.44.
