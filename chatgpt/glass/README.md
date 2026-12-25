# ChatGPT · Liquid Glass

**Nesquik’s patches 0.4.54 · Expérimental · ChatGPT 1.2026.349 ARM64, build 2634921**

Le patch est facultatif. Il vise Android 13 et ultérieur. Il a été testé hors appareil. L’activation des effets sur un téléphone, les interactions réelles, les performances et la connexion restent à confirmer. La signature de l’application change lors du patchage, ce qui peut affecter la connexion Google.

## Installation et gestes

1. Dans Morphe Manager, actualiser la source Nesquik’s patches et ouvrir le paquet original complet de ChatGPT.
2. Cocher **ChatGPT: Liquid Glass**. **Universal Add to Chat** peut rester coché. Le patch ne nécessite ni Loki ni Piko.
3. Installer l’APK produit. Un appui normal utilise le clic de ChatGPT. Pour changer de catégorie par glissement, partir du centre de la lentille active et relâcher sur la catégorie choisie.
4. Poser **deux doigts simultanément sur la barre des onglets** puis relâcher pour ouvrir les réglages. La barre doit être présente. Ce geste reste disponible quand l’effet de navigation est désactivé.

Les préférences sont locales. Choisir Subtil, Équilibré, iOS (défaut) ou Intense. Régler ensuite la réfraction, le grossissement, la dispersion RVB, la transparence, le flou, les reflets, la goutte, l’élasticité et la vitesse. Les six interrupteurs concernent les commandes du haut, la navigation, la rédaction, le menu latéral, Dots et les menus flottants. Les commandes partagées entre plusieurs écrans peuvent suivre la catégorie commune. Le dialogue propose le français et l’anglais.

## Journal des modifications de la 0.4.54

- Nouveau module ChatGPT intégré à la collection, avec 40 entrées antérieures conservées. Les effets de X restent indépendants.
- Enregistrement des commandes de dessin des listes de messages susceptibles de se trouver derrière les contrôles. Le moteur réutilise ces calques GPU sans PixelCopy, capture système ou lecture des pixels par le processeur.
- Shader AGSL partagé par vue Compose. Calcul de la distance au bord arrondi, réfraction, loupe locale, séparation des couleurs, flou à cinq échantillons, reflet orienté par le toucher et contraste modulé par la luminance.
- Déformation à l’appui, suivi du point de contact et retour par ressort. La lentille réfracte les icônes de navigation. Le reste des commandes garde ses coordonnées de dessin pour éviter de déplacer le texte et le curseur.
- Navigation liée à la liste et au gestionnaire réels des onglets. Un glissement horizontal démarré sur la lentille annule le geste initial de Compose. La destination est choisie au relâchement. Aucun chargement de destination intermédiaire demandé par le patch. Un appui simple reste traité par ChatGPT.
- Réglages, tests de mouvement, rendu Skia indépendant, tests de gestes sur hôte simulé et vérification des DEX de sortie.

## Couverture et limites

| Zone | Cibles relevées dans l’APK | Limite |
| --- | --- | --- |
| Barre supérieure | Commandes de conversation, retour, menu, temporaire, titre, voix, nouveau chat, recherche, défilement vers le bas | Une capsule native commune peut rester groupée. Les variantes sont filtrées par taille. |
| Dots | NamePillLayout, DotsHeaderName, SimpleDotControl, SimpleDotComposer, pièce jointe, contrôles d’appel et contrôles supérieurs partagés | Aucune transformation volontaire des bulles ou de l’avatar. La présence des deux boutons dans la variante de la capture doit être vérifiée. |
| Rédaction | ConversationComposerPill, Composer, ModularComposer, pièce jointe, dictée, voix, envoi et arrêt lorsqu’ils empruntent un des contrôles ciblés | Le traitement distingue les fonds neutres du premier plan par couleur et luminance. Des éléments gris, pièces jointes ou thèmes forcés peuvent présenter des différences. Les grandes surfaces sont exclues. |
| Navigation | MainTabBarLayout, de 2 à 12 catégories, ordre physique inversé en RTL | La géométrie suppose des emplacements de même largeur. Les barres verticales et les dispositions non reconnues restent natives. |
| Menu latéral | Recherche, création, compte, commandes de l’en-tête et liste comme fond | La transition existante reste inchangée. Le déplacement à coins arrondis d’iOS n’est pas reproduit. |
| Menus Compose | PopupMenuCard, ComposerToolsMenu, ComposerCameraMenuImpl, sélecteur de modèles et menus d’action compatibles | Les fenêtres système, dont la barre de sélection Android avec Ajouter au chat, restent natives. Un popup dans une autre vue ne peut pas échantillonner le contenu de la fenêtre derrière lui. |

Le verre utilise les pixels des listes **seulement lorsqu’un calque source existe sous la surface dans la même vue**. S’il n’y a pas de recouvrement, la teinte, les reflets et la lentille locale restent possibles, sans inventer des messages sous la barre. Le patch ne change ni les marges réservées par l’application au clavier et aux listes, ni le défilement. Les variantes de Work, des projets et des tablettes peuvent donc différer. Le thème initial est celui de la configuration Android de la vue.

## Intégration et investigation

Les références iOS montrent des capsules indépendantes, une recherche circulaire, un profil détaché et un panneau décalé à coins arrondis. La capture Android distingue le nom Dots et l’avatar. Le moteur vise les contrôles interactifs, sans traitement général de la conversation. La [présentation Apple WWDC25](https://developer.apple.com/videos/play/wwdc2025/219/) a guidé le choix du mouvement, de la loupe et de la lumière.

Le dépôt contient déjà le [portage pour X](../../x/LIQUID-GLASS.md). La version étudiée de [Morphe pour YouTube](https://github.com/MorpheApp/morphe-patches/tree/3fa9f52241e26b204d2ba307485b0d191e6753f5/extensions/youtube/src/main/java/app/morphe/extension/youtube/patches/liquidglass) sépare le fond, les effets optiques et une lentille à ressorts de bord. Le présent module est une adaptation indépendante pour Compose sous GPLv3. Voir [MORPHE-NOTICE](MORPHE-NOTICE) et [la licence](../../LICENSE). Il n’embarque pas les implémentations de ChatGPT, Haze ou Piko.

L’APK contient HazeGlass.runtimeDraw mais le chemin vbc.b ne couvre pas toutes les commandes du chat. Le module ajoute un modificateur de dessin aux composants dont le nom est reconnu au point où Compose leur associe une étiquette. Les étiquettes existantes sont conservées. Il ne consulte aucun contenu conversationnel sous forme de texte. Le modificateur enregistre le dessin normal une fois, avec restauration du canevas dans un bloc finally. Les deux bandes locales du RenderNode contiennent le fond et le premier plan. La source ne peut pas réutiliser sa propre sortie. Les mises à jour de la lentille s’arrêtent quand les ressorts se stabilisent. Aucune permission, tâche réseau ou télémétrie ajoutée.

Le point uwm0.b construit MainTabBarLayout et son clic natif distribue cwm0.a. Le point AndroidComposeView.dispatchTouchEvent permet de suivre le toucher et de distinguer appui, glissement et annulation. Les signatures des classes, le prototype et les registres utilisés sont vérifiés avant modification. Les classes dans stubs servent exclusivement à la compilation. Le panneau latéral passe par eq91.b, eq91.h et eq91.k avec ses propres gestionnaires de déplacement. Une seconde translation risquerait de décaler les zones tactiles et le panneau permanent sur tablette.

## Tests du 25 décembre 2026

- JDK 21, Kotlin 2.4, D8 et Morphe Desktop 2.8.0. Deux reconstructions signées du XAPK à quatre parties, seul puis avec Universal Add to Chat. Signatures v2 vérifiées. Refus de la double application et des variantes 2634919 et 2634920.
- Les 101 001 classes initiales sont conservées. Les sorties contiennent 10 classes supplémentaires avec Liquid Glass et 11 avec la citation. Le test vérifie les quatre appels injectés, le shader exact et les références aux fonctions natives.
- 55 noms de contrôles exercés individuellement sur un hôte Java simulé. Le test appelle le code de dessin et les ressorts avec des objets factices. Il ne montre pas quelle commande est réellement visible sur un appareil. Douze dispositions de navigation de deux à sept catégories, tests de retour en arrière, annulation, défilement vertical, délégation du clic, réglages et arrêt au repos.
- Skia 144.1 sur processeur, cinq géométries dans les deux thèmes. Comparaison numérique des effets, d’une source mobile, d’un curseur contrasté et de la couleur du premier plan. La vidéo de démonstration est synthétique. Les pas de simulation à 60, 90 et 120 Hz ne mesurent pas la cadence du téléphone.
- Aucun appareil, émulateur configuré ou projet Firebase Test Lab accessible. Pas de validation sur Galaxy S24 ou Tab S9 FE, dans Morphe Manager, sur le clavier réel, dans Work ou Dots, en paysage, avec une session connectée, ni de mesure thermique ou énergétique.

[Release 0.4.54](https://github.com/Neszi2317/Nesquik-s-patches/releases/tag/v0.4.54) · [Publication réussie](https://github.com/Neszi2317/Nesquik-s-patches/actions/runs/51784083378). Le fichier téléchargé depuis GitHub est identique octet par octet au bundle testé. SHA-256 `ae6b5b7112838d5f8bee90096c991be0dc2b6d03259bc8b1c38e8c331cc8ad96`.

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
