# Vérification de Visual Segment Blocker

## Caches tactiles · 0.3.0 dans la collection 0.4.38

Morphe Desktop 2.7.1-dev.5 et JDK 21. Les quatre APK ont été générés puis inspectés par `tests/CheckDex.java`. Les 34 références entre le module et l’hôte sont résolues dans chaque cas.

| YouTube | Patches Morphe | Collection avec SponsorBlock, signature vérifiée | Module avec Save to Watch later et Seekbar, non signé |
| --- | --- | --- | --- |
| 21.49.124 | 2.6.0-dev.2 | [136 patchs](tests/reports/zone-124.json) | [3 patchs](tests/reports/zone-mini124.json) |
| 21.49.128 | 2.7.0-dev.3 | [144 patchs](tests/reports/zone-128.json) | [3 patchs](tests/reports/zone-mini128.json) |

Le catalogue contient toujours 32 patchs. Seule la description du bloqueur change. Les autres extensions embarquées sont identiques à celles de la 0.4.37.

- **JVM** — 1 200 159 assertions. Coordonnées invalides, fusion par rectangle, lecture des sauvegardes v1 et v2, aller-retour v3 et comparaison des caches visibles avec une référence calculée indépendamment sur 200 000 positions, dont des retours arrière.
- **Android 14 simulé** — 26 tests Robolectric. Pixels dans et hors du cache, arrondi des bords au changement de taille, rectangles simultanés, priorité du noir intégral, délai à 2×, pause, déplacement manuel, changement de vidéo, dessin libre, carré, déplacement, redimensionnement, annulation et copie. Le test du placement utilise une vue de rendu simulée décalée dans la fenêtre. La [grille de placement](tests/reports/zone-grid.png) correspond à une fiche différente du lecteur.
- **Sur appareil** — aucun essai de lecture réelle pour cette version. Vérifier en particulier le cadrage après rotation, le zoom, les bandes noires et la conservation de la surface en mini-lecteur et PiP. Les tests ne mesurent pas la latence du décodeur ni le son.

Pour reconstruire la collection, suivre les commandes de compilation ci-dessous avec la 0.4.37 comme entrée, `other-0.4.37.mpp` comme intermédiaire et la version de sortie 0.4.38. Pour la 21.49.128, utiliser 2.7.0-dev.3 avec **Feed video actions** et **Ask flyout menu** côté Morphe et **Ask Flyout Menu – Shorts Support** côté collection. Les sections suivantes décrivent les vérifications des versions antérieures.

## Morphe Patches 2.7.0-dev.3 — Nesquik’s patches 0.4.37

Sur YouTube 21.49.128, la 0.4.36 échoue sur Visual Segment Blocker, les
sous-titres arrondis et l’extension Ask pour les Shorts (si activée).
Morphe a introduit un décodeur RenderNext partagé et une étape supplémentaire
dans le calcul du contour des sous-titres. La 0.4.37 reconnaît les deux formes
du décodeur et conserve la gestion de l’ancien chemin. Une fiche RenderNext
non décodable ne peut pas déclencher l’éditeur pour la vidéo en cours.
Le module Shorts n’a changé que de point de lecture de l’identifiant ;
la disponibilité d’Ask reste gérée par YouTube. Les extensions d’exécution
DEX et le catalogue des 32 patchs sont inchangés.

Sur l’APK YouTube 21.49.128, Morphe Desktop 2.7.1-dev.5 applique 143 patchs
avec Morphe Patches 2.7.0-dev.3, sans échec, y compris les trois correctifs,
la recherche dans les playlists et SponsorBlock. Un essai avec 2.7.0-dev.2
applique aussi les trois patchs dans une configuration minimale de sept patchs.
Aucun essai de lecture sur appareil physique.

## Compatibilité des réglages — Nesquik’s patches 0.4.36

Morphe Patches 2.7.0-dev.2 a déplacé l’appel à `sortPreferenceGroups` dans
`initializeMainScreen`. Visual Segment Blocker installe désormais sa préférence
juste après l’affectation de l’écran, avant que Morphe le prépare et le trie.
L’extension d’exécution et le catalogue des 32 patchs sont inchangés.

Sur YouTube 21.49.128 avec Morphe Desktop 2.7.1-dev.5 et Patches 2.7.0-dev.2,
la 0.4.35 reproduit « Settings screen not recognized ». La 0.4.36 produit un
APK signé avec 141 patchs, dont SponsorBlock, Seekbar et Save to Watch later.
`CheckDex.java` valide la signature, les 34 références de l’extension et les
points d’insertion, dont le tracé sur la barre. Aucun essai sur S24 physique.

`CheckSettingsHook.java` exécute le point d’insertion contre les extensions
officielles 2.6.0-dev.12, 2.7.0-dev.1 et 2.7.0-dev.2. Il vérifie qu’un seul
appel est inséré, au bon emplacement et avec le bon registre, et qu’un écran
non reconnu est refusé. Exécution après compilation du module :

```sh
java -cp "morphe-desktop.jar:visual-segments.mpp" \
  youtube/visual-segment-blocker/tests/CheckSettingsHook.java \
  patches-2.6.0-dev.12.mpp patches-2.7.0-dev.1.mpp patches-2.7.0-dev.2.mpp
```

## Alignement des repères — Nesquik’s patches 0.4.35

Le test de rendu partagé colore la piste de haut en bas, même si l’ordonnée
du curseur est différente de celle de la piste. Il vérifie l’absence de pixels
hors de la barre, la conservation de SponsorBlock hors des chevauchements
et la limite droite de la vidéo. Sans SponsorBlock, le test vérifie aussi
une piste de hauteur impaire.

Par rapport à la 0.4.34, seules l’extension d’exécution du module et la version
du manifeste changent dans le bundle. Le catalogue des 32 patchs reste identique.
Le rendu en lecture sur un S24 physique reste à confirmer.

## YouTube 21.49.128 et Nesquik’s patches 0.4.33

La 0.4.32 échoue sur Morphe Patches 2.7.0-dev.1 car getLockupVideoId fournit un troisième point de lecture pour les fiches sans description. CheckDex vérifie désormais chaque écriture de flyoutVideoId dans les deux méthodes de décodage et le registre transmis à Editor.card.

Essais sur APK signé avec Morphe Desktop 2.7.1-dev.5, SponsorBlock, Seekbar, Save to Watch later, recherche en playlist et sous-titres arrondis activés. Morphe 2.7.0-dev.1 utilise trois captures et 2.6.0-dev.12 en utilise deux. Les essais ne couvrent pas le rendu sur un appareil physique.

## Archives de la version 0.2.1
## Résultats sur YouTube 21.49.124 et 21.49.128

SHA-256 de la 21.49.128 `8abaafe969b4c8b9938a3b56124fd44ad19e092596ec79d1e02942cc013f9ef2`. SHA-256 de la 21.49.124 `57ee5cb287dc7080ec93063e97cb6484d0bcfb177e74cb31ef9bda44d47ab45f`. Java 21, Morphe Desktop 2.7.0. Les rapports proviennent du patcher. Les chemins locaux ont été retirés et les sources sont indiquées.

| Configuration | Résultat |
| --- | --- |
| Module et prérequis seuls sur [dev.2](tests/reports/mini.json), [dev.7](tests/reports/mini7.json) et [dev.12](tests/reports/mini12.json) | Save to Watch later, Seekbar et Visual Segment Blocker appliqués sans SponsorBlock. Trois APK non signés pour inspection. |
| [Bundle 0.4.31 et Morphe 2.6.0-dev.2](tests/reports/full.json) | 21.49.124, 136 patchs appliqués, APK signé, signature vérifiée. |
| [Bundle 0.4.31 et Morphe 2.6.0-dev.7](tests/reports/seven.json) | 21.49.124, 141 patchs appliqués, APK signé, signature vérifiée. |
| [Bundle 0.4.31 et Morphe 2.6.0-dev.12](tests/reports/twelve.json) | 21.49.128, 142 patchs appliqués, APK signé, signature vérifiée. |
| [Contrôle négatif](tests/reports/guard.json) | Refus attendu avec Seekbar seul, sans le système de menus des fiches. |
| Catalogue Morphe | Les 32 patchs de la 0.4.30 sont conservés. Les sorties de `list-patches --with-packages --with-versions` sont identiques. |
| Vérificateur de la playlist sur dev.2 | 234 références officielles résolues, loupe compacte et chemin de dessin des sous-titres arrondis détectés. |
| Analyse des six APK produits | Les 34 références distinctes entre le module et l’hôte sont résolues. Les deux écritures d’identifiant, les menus flottants, la feuille de menu, la vue vidéo, le saut et les points d’accès aux aperçus sont présents. Aucun doublon de classe. |
| Tests JVM | 1 000 142 assertions dont comparaison de 100 jeux de plages aléatoires sur 5 000 positions chacun. |
| Robolectric 4.14.1, Android 14 | 22 tests avec doublures Morphe. Dialogues en français et anglais, format tablette paysage, fiche différente du lecteur, ID périmé, sauvegarde et suppression, position initiale inconnue, 00:00, changement de dimensions, reprise, pause, saut lent, 0,5× et 2×, changement de vidéo et libération du blocage des aperçus. |

Les trois tests de dessin sur Canvas Android vérifient les pixels du marron et du violet, leur position sur deux largeurs, la priorité du saut, le bord droit, un masque de 1 ms et le maintien de la partie inférieure d’une bande SponsorBlock simulée. Ils vérifient aussi la disparition des repères après changement de vidéo, suppression, désactivation, passage au direct ou perte de la durée. L’[aperçu](tests/reports/markers.png) utilise une piste et un curseur de test.

Dans les six APK, `CheckDex.java` vérifie la capture du rectangle de la barre juste après sa mise à jour et l’appel de dessin juste avant le curseur. Il compare les registres du rectangle, du Canvas et de l’ordonnée. Dans les trois APK avec SponsorBlock, il exige que les repères personnels soient dessinés immédiatement après les siens.

La couverture aléatoire compare la protection visuelle et la destination des sauts à deux tableaux de référence indépendants. Les tests Android simulent un saut réussi, différé, refusé, bloqué et en exception, le retour arrière, un masque entourant un saut, la dernière seconde, une vidéo en direct et une autre commande de déplacement en cours. Les trois APK signés comprennent SponsorBlock, les sous-titres arrondis et la recherche en playlist. La coexistence pendant la lecture réelle reste à vérifier.

Les tests de l’interface vérifient le collage, les choix par ligne et en masse, le presse-papiers, la pagination après remplacement de la liste, le rendu de l’œil barré sur les deux fonds, le contraste de la saisie et de la validation quand les thèmes Android et YouTube diffèrent, le pied de fenêtre avec une hauteur réduite et le placement de la préférence sans doublon. Le scénario de saisie ouvre le dialogue d’ajout, prend deux positions, refuse une marge invalide, puis restaure le JSON. Les trois variantes XML de réglages de chaque APK signé contiennent la clé `morphe_video_screen`. Le rendu sur un appareil physique reste à confirmer.

La simulation injecte les positions, les états et les identifiants. Elle inspecte le masque et ses dimensions. Les tests de patching vérifient le code de l’APK et sa signature. Ils ne mesurent ni la latence du décodeur ni la continuité sonore.

## Reproduire

Depuis la racine du dépôt, avec JDK 21, Maven et Python 3.11+. Les fichiers officiels pour les tests sont ceux des releases GitHub de Morphe. Le JAR 2.3.0 fournit les API de compilation du dépôt. Utiliser **Desktop 2.7.0** pour exécuter les patchs officiels 2.6.0-dev.2, dev.7 et dev.12.

```sh
d=youtube/visual-segment-blocker
t=.toolchain
python3 tools/fetch-toolchain.py "$t" morphe.jar android.jar r8.jar json.jar annotations.jar \
  kotlin-compiler-embeddable-2.4.jar kotlin-stdlib-2.4.jar kotlin-reflect.jar \
  kotlin-script-runtime-2.4.jar kotlin-coroutines.jar
"$d/tests/run.sh" "$t"
"$d/build.sh" "$t" "$t/visual-segments.mpp"
python3 "$d/replace.py" bundles/Nesquiks-patches-0.4.30.mpp "$t/other-0.4.30.mpp"
python3 tools/merge-bundles.py --version 0.4.31 --r8 "$t/r8.jar" --android-jar "$t/android.jar" \
  --morphe-jar "$t/morphe.jar" --output "$t/collection.mpp" \
  "$t/other-0.4.30.mpp" "$t/visual-segments.mpp"
cli=morphe-desktop-2.7.0-all.jar
java -Xmx5g -jar "$cli" patch -p patches-2.6.0-dev.2.mpp \
  -e 'Playlist search' -e 'GmsCore support' -e 'Save to Watch later' \
  -e 'AI channel filter' -e 'Seekbar' -e 'SponsorBlock' \
  -p "$t/collection.mpp" -e 'Visual Segment Blocker' \
  -e 'YouTube: Playlist Search & Date Filter (21.49.124)' \
  -e 'Rounded YouTube Captions (21.49.124)' -e 'Universal auto-translated captions' \
  -o out.apk -r results.json youtube-21.49.124.apk
java -Xmx4g -cp "$cli" "$d/tests/CheckDex.java" out.apk
```

Pour vérifier le dessin sans SponsorBlock avec les deux prérequis, exécuter aussi le test minimal.

```sh
java -Xmx5g -jar "$cli" patch --exclusive --unsigned -p patches-2.6.0-dev.2.mpp \
  -e 'Save to Watch later' -e 'Seekbar' -p "$t/visual-segments.mpp" \
  -e 'Visual Segment Blocker' -o mini.apk -r mini-results.json youtube-21.49.124.apk
java -Xmx4g -cp "$cli" "$d/tests/CheckDex.java" mini.apk unsigned
```

Pour reproduire la configuration 21.49.128, remplacer 21.49.124 par 21.49.128, dev.2 par dev.12 et « AI channel filter » par « Feed video actions » dans la commande de patching.

## Essais restant à effectuer dans YouTube

Contrôler le placement du marron et du violet sur téléphone et tablette, en portrait et en plein écran, avec et sans SponsorBlock. Tester le chevauchement avec un repère SponsorBlock, le changement de vidéo et le rafraîchissement après modification en pause.

Sur une vidéo de test sans contenu sensible, mélanger un masque, un saut et un saut imbriqué dans un masque. Vérifier la reprise du son au point demandé, l’absence de boucle, puis refaire le test en revenant en arrière et avec un saut SponsorBlock voisin.

Sur téléphone et tablette, conserver une vidéo A en mini-lecteur puis choisir une vidéo B depuis chaque type de fiche. Enregistrer sur B des plages à 00:00 et au milieu, contrôler l’ID après réouverture et vérifier que A reste intacte. Tester après arrêt complet, puis pendant la rotation, les sauts avant et arrière, un saut SponsorBlock, le passage en plein écran, la lecture automatique, le mini-lecteur, la recherche précise et le PiP. Vérifier le son et les premières images sur une vidéo de test sans contenu sensible. Contrôler aussi les aperçus du flux, puis la libération du blocage après désactivation.

## Essai de rendu Android 11 effectué avec la 0.4.26

Un lecteur de test séparé utilise MediaPlayer et une SurfaceView, avec l’implémentation du masque et des doublures pour les interfaces Morphe. Une vidéo verte de 16 secondes avec une piste audio tourne en boucle. Les intervalles 00:00–00:04 et 00:08–00:12 ont une marge de 250 ms. Sur les [18 captures échantillonnées](tests/reports/surface.csv), le pixel du rendu en (240, 210) est noir dans les dix cas couverts, vert dans les huit autres. L’indicateur de lecture affiche PLAY dans les 18 cas. L’émulateur sans accélération matérielle a affiché un dialogue de lenteur de l’interface système au centre de l’écran. Le point mesuré est au-dessus de ce dialogue. La cadence des captures ne permet pas de vérifier les transitions image par image. Le son n’a pas été mesuré.

Le même lecteur de test a ensuite été placé en Picture-in-Picture. Android indiquait `mode=pinned`. Cinq captures montrent le noir à 100, 1 545, 1 988, 9 117 et 9 927 ms. La sixième montre le vert avec 12 092 ms affichées. Ce dernier affichage est dans la marge de sortie théorique de 250 ms, mais le compteur du test ne se rafraîchit que toutes les 500 ms. Le moment exact de la restauration de l’image reste indéterminé. Ce test ne permet pas de valider le PiP de YouTube.

Pour reproduire le test de rendu sur un émulateur vierge, installer FFmpeg, aapt2 et adb puis lancer ces commandes depuis la racine. Le script génère un clip et une clé de test temporaires. Il utilise les sources du masque, sans embarquer l’application YouTube.

```sh
youtube/visual-segment-blocker/tests/surface/build.sh .toolchain smoke.apk
adb install smoke.apk
adb shell am start -n fr.nesquik.visual/.Harness
```

## Morphe 2.8.0-dev.3 / YouTube 21.50.524 (0.4.49)

Morphe now keeps the screen in a local variable rather than assigning
`YouTubePreferenceFragment.preferenceScreen`. The insertion is anchored at the
actual `initializeMainScreen(PreferenceScreen)` call after validating the
getter, result register, and fragment instance. Older field-based layouts are
still supported. The preference is inserted before sorting/indexing.

- `CheckSettingsHook.java` passed against exact official MPPs 2.7.0-dev.9 and
  2.8.0-dev.3, and rejected the artificial unsupported layout in each.
- `CheckExtensionApi.java` verified all 18 extension hook method signatures,
  flyout decoder ID stores, and 32 runtime method/field links against both.
  Extract `extensions/{youtube,shared,shared-youtube}.mpe` as
  `youtube27.dex`, `shared27.dex`, `shared-youtube27.dex` and corresponding
  `28` files, plus the visual runtime as `runtime.dex`, then run
  `java -cp morphe28.jar CheckExtensionApi.java 27 28`.
- SegmentsTest passed 1,200,159 assertions. The visual runtime and every other
  runtime are byte-identical to 0.4.48.
- The full APK and live Android interface have not been retested for 21.50.524.
  Its compatibility is marked experimental; all native hooks remain unchanged.
