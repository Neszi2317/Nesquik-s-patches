# ChatGPT · Liquid Glass

**Nesquik’s patches 0.4.55 · Correctif expérimental · Android 13+ · ChatGPT 1.2026.349 ARM64, build 2634921**

Actualiser la source dans Morphe Manager, repartir du paquet original complet et sélectionner **ChatGPT: Liquid Glass**. Universal Add to Chat peut rester sélectionné. Conserver la clé de signature Morphe habituelle. La nouvelle signature de l’application peut affecter la connexion Google. Le patch ne modifie ni l’authentification ni la synchronisation.

## Changements depuis la 0.4.54

- **Centrage de la lentille.** La version précédente répartissait les onglets sur toute la largeur de la fenêtre. La barre interne utilise des marges, un espacement et une largeur plafonnée. Le rendu et le glissement reprennent désormais les coordonnées mesurées par le marqueur de ChatGPT. Le patch ne peint plus de deuxième barre jusque sur la poignée du système.
- **Un seul indicateur.** La lentille remplace la pastille de sélection uniquement lorsque les coordonnées de tous les onglets sont valides et que le shader local est installé. Le dessin des icônes est conservé. Si la géométrie est incomplète ou le shader indisponible, ChatGPT dessine son indicateur.
- **Lecture et saisie.** Suppression des surfaces ajoutées sur les listes, les cartes, le champ de saisie, le nom de Dots, les menus et les boutons de retour génériques. Le fond et les bordures restent natifs. Le moteur ne réfracte plus les messages derrière le champ de rédaction. Les avatars, le curseur et les pièces jointes restent dans leur calque d’origine.
- **Appui.** Dix-huit noms de commandes ciblés, uniquement pour des boutons presque carrés de 32 à 56 dp. Aucun calque supplémentaire au repos sur ces boutons. Pendant l’appui, la déformation et le reflet conservent la transparence de chaque pixel du bouton. Les icônes de navigation gardent leur position au repos. La déformation diminue progressivement au bord de la lentille en mouvement.
- **Ouverture des projets.** Suppression de la réutilisation des calques de listes entre composants. Contrôles de rattachement des vues, des coordonnées et de la barre active. Annulation de la sélection en cas de disparition de la cible. Une fermeture au clic sur un projet a été signalée sur Galaxy S24 avec la 0.4.54. Sans trace d’exception ni reproduction sur appareil, sa cause reste inconnue.

## Gestes et réglages

Un appui ordinaire passe par le clic de ChatGPT. Pour glisser, partir de la lentille active et relâcher sur l’onglet voulu. Le patch ne demande aucune destination intermédiaire. Poser deux doigts sur la rangée des onglets puis relâcher pour ouvrir les options locales. La rangée doit être présente et mesurable. Ce geste reste disponible si l’effet de navigation est désactivé.

Les préréglages Subtil, Équilibré, iOS (défaut) et Intense ajustent neuf paramètres optiques et de mouvement. Cinq interrupteurs restent actifs pour le haut, la navigation, les boutons de rédaction, le menu latéral et Dots. L’ancien réglage des menus flottants est conservé dans les préférences et ignoré dans cette version.

## Intégration

La méthode uwm0.b installe le modificateur après les marges, juste avant le marqueur natif vqw0.Y0. Les positions et dimensions de xqw0.b sont lues dans le repère du marqueur. L’extension conserve le gestionnaire de navigation et les destinations fournis par ChatGPT. Le modificateur utilise un seul RenderNode local, restaure le canevas après dessin et cesse de programmer des images au repos. Les classes de stubs servent à la compilation. Aucun service de fond, accès réseau ou mécanisme de capture d’écran ajouté.

Les références iOS montrent des capsules indépendantes, une recherche circulaire, un profil détaché et un panneau décalé à coins arrondis. La capture Android distingue le nom Dots et l’avatar. Le moteur vise les contrôles interactifs, sans traitement général de la conversation. La [présentation Apple WWDC25](https://developer.apple.com/videos/play/wwdc2025/219/) a guidé le choix du mouvement, de la loupe et de la lumière.

Le dépôt contient déjà le [portage pour X](../../x/LIQUID-GLASS.md). La version étudiée de [Morphe pour YouTube](https://github.com/MorpheApp/morphe-patches/tree/3fa9f52241e26b204d2ba307485b0d191e6753f5/extensions/youtube/src/main/java/app/morphe/extension/youtube/patches/liquidglass) sépare le fond, les effets optiques et une lentille à ressorts de bord. Le présent module est une adaptation indépendante pour Compose sous GPLv3. Voir [MORPHE-NOTICE](MORPHE-NOTICE) et [la licence](../../LICENSE). Il n’embarque pas les implémentations de ChatGPT, Haze ou Piko.

## Vérifications du 25 décembre 2026

- JDK 21, Kotlin 2.4, D8 et Morphe Desktop 2.8.0. Reconstruction du XAPK à quatre parties, avec Liquid Glass seul puis avec Universal Add to Chat. Signatures v2 vérifiées. La double application et les builds 2634919 et 2634920 sont refusés.
- Conservation de 101 001 classes de l’application. Dix ajouts avec Liquid Glass seul, onze avec la citation. Vérification du shader intégré et des cinq appels injectés. Contrôle du catalogue de 41 patchs et des 40 fiches antérieures.
- Hôte Java simulé avec 22 dispositions de deux à douze catégories dans les deux sens de lecture. Tests des gestes, du repli natif, de la restauration du canevas et du retrait des vues. Sur une géométrie de test de 945 × 2048 pixels, les centres sont à 246, 472 et 698 pixels, à la hauteur 1925. La poignée système à 2030 reste hors zone.
- Skia sur processeur, cinq formats en clair et sombre. Vérification de la dispersion, de la réfraction, du flou, des reflets, de la transparence et des limites de la lentille. Simulation des ressorts à pas de 60, 90 et 120 Hz.
- Aucun test réel dans Morphe Manager, sur le Galaxy S24 ou la Tab S9 FE. Aucun appareil, émulateur configuré ou projet Firebase de test accessible. La simulation ne vérifie ni la cadence, ni la connexion, ni le clavier, ni les écrans Work et Dots sur Android.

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

La collection distribuée combine le MPP 0.4.53 et le module de verre avec tools/merge-bundles.py. Le script de compilation complète inclut également le nouveau module.

[Release 0.4.55](https://github.com/Neszi2317/Nesquik-s-patches/releases/tag/v0.4.55) · [Publication GitHub Actions](https://github.com/Neszi2317/Nesquik-s-patches/actions/runs/51788634512). Le fichier téléchargé est identique au bundle testé, avec l’empreinte SHA-256 `9e35255b7493160ca3c0bb825d9bb709a4a61292f140324e94490658bf7750c4`.
