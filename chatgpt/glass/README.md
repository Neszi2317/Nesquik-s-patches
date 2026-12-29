# ChatGPT · Liquid Glass

**Nesquik’s patches 0.4.59 · Module 0.2.1 expérimental · Android 13+ · ChatGPT 1.2026.349 ARM64, build 2634921**

Actualiser la source dans Morphe Manager, repartir du paquet original complet et sélectionner **ChatGPT: Liquid Glass**. Universal Add to Chat peut rester sélectionné. Conserver la clé de signature Morphe habituelle. La nouvelle signature de l’application peut affecter la connexion Google. Le patch ne modifie ni l’authentification ni la synchronisation.

## Changements de la 0.4.59

- **Navigation.** La lentille utilise la même destination que l’icône active. La progression animée de l’indicateur peut rester entre deux catégories sans déplacer la cible finale. Chaque rangée garde son propre état. Le moteur invalide le dessin Compose jusqu’à la dernière image du ressort.
- **Glissement.** Un geste à dominante horizontale depuis la lentille suit le doigt. Après le relâchement, la destination demandée dispose de 140 ms pour être confirmée. Un refus ramène la lentille à la sélection native. Un retour, un second doigt pendant le glissement, une perte de géométrie ou une annulation interrompent le choix.
- **Boutons supérieurs.** Le filtre optique existant vise les surfaces compactes de la barre supérieure utilisée par Dots. La capsule du nom et le champ de rédaction gardent leur traitement.
- **Menu +.** Le libellé PopupMenuCard pouvait englober le conteneur de positionnement et couper la carte hors de ses limites. Le filtre s’applique à présent à la carte intérieure dans eiy0.invoke, avec un fond plus opaque et une réaction locale au toucher. Les actions restent celles que ChatGPT propose.

[Résultats et limites des tests 0.4.59](TESTS-0.4.59.md) · [Release 0.4.59](https://github.com/Neszi2317/Nesquik-s-patches/releases/tag/v0.4.59)

## Gestes et réglages

Glisser depuis la lentille active et relâcher sur l’onglet voulu. Le patch demande au plus une destination, au relâchement. Pour ouvrir les options locales, poser deux doigts sur la rangée des onglets puis les retirer. Ce geste reste disponible si la navigation en verre est désactivée et que les onglets sont mesurables.

Les préréglages Subtil, Équilibré, iOS (par défaut) et Intense ajustent réfraction, grossissement, dispersion RGB, transparence, flou, reflets, goutte, élasticité et vitesse. Les six interrupteurs couvrent le haut, la navigation, la rédaction, le menu latéral, Dots et les menus flottants. Les préférences précédentes sont conservées.

## Rendu et limites

Le filtre AGSL agit sur la surface native. Il réduit l’opacité des tons neutres du fond et conserve les couleurs contrastées pour le texte, le curseur et les pièces jointes. Cette distinction par couleur reste approximative, notamment sur une miniature grise ou lorsque le thème forcé diffère du thème de la fenêtre. Un champ dépassant 202 dp de hauteur ou une surface hors limites garde le rendu d’origine.

La réfraction du contenu derrière une capsule nécessite [RenderNode.setBackdropRenderEffect](https://developer.android.com/reference/android/graphics/RenderNode#setBackdropRenderEffect(android.graphics.RenderEffect)), introduit en 37.2, et du contenu déjà dessiné derrière elle dans la même fenêtre. Le moteur vérifie la présence de la méthode. Android 17 seul ne suffit pas à la garantir. Sans cette possibilité, la transparence, les reflets, la réaction locale et la loupe des onglets restent disponibles. Les menus flottants utilisent uniquement le filtre local. Le patch ne déplace pas les messages, ne modifie pas le clavier et ne remplace pas l’animation du tiroir latéral.

## Intégration

Le patch vérifie le build et les signatures Compose. Six appels historiques ciblent les surfaces avant leur dessin dans `fgd1.d`, `j4q0.j`, `cml0.h`, `tz91.b`, `mwp1.c` et `vx30.e`. Six appels supplémentaires couvrent la carte et les commandes supérieures. Le marqueur de `vqw0.Y0` fournit les coordonnées. La sélection vient du premier argument de `uwm0.b`. Le moteur laisse l’indicateur natif si la mesure ou le filtre échoue. Chaque surface enregistre son dessin une seule fois dans son propre RenderNode. Le moteur partage le shader par vue, réutilise les filtres locaux au repos et arrête le ressort une fois stabilisé. Aucun service de fond, accès réseau ou mécanisme de capture d’écran ajouté.

Les références iOS montrent des capsules indépendantes, une recherche circulaire, un profil détaché et un panneau décalé à coins arrondis. La capture Android distingue le nom Dots et l’avatar. Le moteur vise les contrôles interactifs, sans traitement général de la conversation. La [présentation Apple WWDC25](https://developer.apple.com/videos/play/wwdc2025/219/) a guidé le choix du mouvement, de la loupe et de la lumière.

Le dépôt contient déjà le [portage pour X](../../x/LIQUID-GLASS.md). La version étudiée de [Morphe pour YouTube](https://github.com/MorpheApp/morphe-patches/tree/3fa9f52241e26b204d2ba307485b0d191e6753f5/extensions/youtube/src/main/java/app/morphe/extension/youtube/patches/liquidglass) sépare le fond, les effets optiques et une lentille à ressorts de bord. Le présent module est une adaptation indépendante pour Compose sous GPLv3. Voir [MORPHE-NOTICE](MORPHE-NOTICE) et [la licence](../../LICENSE). Il n’embarque pas les implémentations de ChatGPT, Haze ou Piko.

## Historique des tests 0.4.58 du 27 décembre 2026

- JDK 21, Kotlin 2.4, D8, Morphe Desktop 2.9.0. Compilation du module, application sur le paquet de base, puis reconstruction et signature du XAPK à quatre parties avec la collection 0.4.58. Liquid Glass seul et avec Universal Add to Chat. Signatures v2 vérifiées, deuxième application refusée comme prévu.
- DEX des deux APK reconstruits. Les 101 001 classes initiales sont présentes. Dix ajouts avec Liquid Glass seul, onze avec la citation. Shader intégré et onze appels vérifiés. Les 42 autres fiches du catalogue et 478 entrées hors métadonnées des autres modules correspondent à la 0.4.57.
- Hôte Java simulé avec et sans effet de fond. 22 dispositions de deux à douze catégories, 90 changements rapides, refus de navigation, progression fractionnaire, retrait et retour de la vue, rangée déplacée, largeur modifiée, coordonnées incomplètes et restauration du canevas. Sur le gabarit 945 × 2048, centres à 246, 472 et 698 pixels, hors de la zone système.
- Contrôles simulés sur 41 noms, entrée et sortie du clavier par déplacement du champ, champ redimensionné, imbrication, contact, défilement et réutilisation du filtre sur 100 dessins. Shader exécuté sous Skia CPU en clair et sombre sur fonds synthétiques, avec trois hauteurs de saisie, capsule et bouton. Contrôle du curseur, de la couleur d’une pièce jointe, de la réfraction, des reflets, de la transparence et des limites de la lentille. Ressorts simulés par pas de 60, 90 et 120 Hz.
- Aucun appareil, émulateur configuré ou projet Firebase de test accessible. Les essais ne valident pas Morphe Manager Android, les transitions réelles de Dots, Work et des projets, la citation, le mode vocal, la génération, les pièces jointes réelles, les thèmes forcés, la rotation, l’authentification, les performances ou la batterie sur Galaxy S24 ou Tab S9 FE.

## Vérification sur appareil à compléter

Ouvrir plusieurs fois un projet depuis la liste puis revenir en arrière, clavier ouvert et fermé. Confirmer que le contenu de Dots reste lisible lors du défilement, que le champ de recherche des paramètres garde une seule bordure et que chaque onglet reste centré après un glissement. Si la fermeture se reproduit, relever dans le journal Android le bloc FATAL EXCEPTION de com.openai.chatgpt avec ses causes, en masquant les informations privées.

## Reproduction

Depuis la racine du dépôt, avec la chaîne de compilation indiquée dans [le module de citation](../README.md), Python, skia-python 144.1, NumPy et FFmpeg.

```bash
d=chatgpt/glass
mkdir -p dist/test
"$d/build.sh" .toolchain dist/glass.mpp
python3 "$d/tests/host.py" .toolchain
javac -cp .toolchain/android.jar -d dist/test "$d"/runtime/Nes{Motion,Options}.java "$d/tests/MotionTest.java"
java -ea -cp dist/test:.toolchain/android.jar MotionTest >dist/trace.txt
python3 "$d/tests/optics.py" dist/trace.txt dist/Skia.mp4
java -jar .toolchain/morphe.jar patch --exclusive --validate --unsigned -p dist/glass.mpp -e 'ChatGPT: Liquid Glass' -o dist/glass.apk base.apk
java -cp .toolchain/morphe.jar "$d/tests/VerifyGlass.java" base.apk dist/glass.apk "$d/glass.agsl"
```

La distribution 0.4.59 remplace le module Liquid Glass de la collection 0.4.58 avant de reconstruire les DEX avec `tools/merge-bundles.py`. Le script de compilation complète inclut également le module.

[Release 0.4.58](https://github.com/Neszi2317/Nesquik-s-patches/releases/tag/v0.4.58) · [Publication GitHub Actions](https://github.com/Neszi2317/Nesquik-s-patches/actions/runs/52179362189) · SHA-256 du MPP testé et retéléchargé `3280098ba66f0a6a1869da8c264b1f97ad799b3a7ea1cb3cabe6edf843e339bd`.
