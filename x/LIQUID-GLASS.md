# Liquid Glass pour X

**Nesquik 0.4.50 • expérimental • X Android 12.53.0-prod.01 • Piko 3.13.0-dev.3**

## Installation

1. Actualiser les deux sources dans Morphe Manager. Ouvrir le fichier APKM de X.
2. Sélectionner **NewX: Filter posts by keyword** chez Piko et **NewX: Liquid Glass** chez Nesquik. La liste de mots peut rester vide. Liquid Glass est facultatif et décoché par défaut.
3. Installer l’application patchée. Ouvrir **Piko → Contenu → Liquid Glass**. Après un changement, arrêter complètement X puis le relancer.

Le préréglage active la barre inférieure, la lentille et son animation. Il utilise un flou de 4 dp, une réfraction de 90 %, une transparence de teinte de 80 % et des reflets à 92 %. La couleur suit le thème de X, avec une teinte noire sur fond sombre ou AMOLED. Pour une barre plus nette, réduire le flou. Pour renforcer la lisibilité des icônes, réduire la transparence.

Le mode économe garde la barre flottante de X sans lancer le shader supplémentaire. La barre du haut est facultative et utilise le rendu natif de X. Le bouton de publication ne change pas. Le réglage général désactivé restitue les décisions de X et Piko, y compris si X active déjà son propre verre.

## Origine et rendu

Portage indépendant, modifié pour Nesquik, du moteur de Faizaan et Morphe sous GPLv3. Voir [MORPHE-NOTICE](MORPHE-NOTICE) et [NOTICE](NOTICE).

Le [changement initial #6768](https://github.com/MorpheApp/morphe-patches/commit/3b1fc40f1385ec413aad73e05fca32871f027e19) est inclus dans la branche 2.8.0-dev.3. La source utilisée est [LiquidGlassEngine.java](https://github.com/MorpheApp/morphe-patches/blob/739d663d4b28c77b3efecfe29a804fa3abb1518f/extensions/youtube/src/main/java/app/morphe/extension/youtube/patches/liquidglass/LiquidGlassEngine.java). Les classes YouTube utilisent des RenderNode pour enregistrer les vues situées derrière les capsules. Le shader AGSL calcule la distance signée au bord, la normale, la déviation selon Snell, la dispersion chromatique, la réflexion de Fresnel et une lentille locale. Le flou précède la réfraction. La géométrie et les animations de YouTube dépendent des vues de son lecteur et de sa navigation.

Dans X 12.53.0-prod.01, la navigation Compose utilise déjà Haze et ses couches Source, Optical et Rim. Le pont exploite ce contenu dynamique. Aucun code de X ou de Haze n’est redistribué. Les réglages de XChat et de réduction des couches à l’échelle de toute l’application restent intacts.

Le code de rendu vient de la branche de développement, avec les corrections postérieures à la PR, dont [c0a422f](https://github.com/MorpheApp/morphe-patches/commit/c0a422f) pour les appels Android 13. Le [correctif d’appui sur les commandes vidéo](https://github.com/MorpheApp/morphe-patches/commit/d0756fc) concerne des vues YouTube absentes du portage. La partie AGSL de LiquidGlassEngine est reprise telle quelle. Aucune bibliothèque native ni permission supplémentaire n’est requise.

| Point d’intégration | Choix du portage |
| --- | --- |
| `android_x_lite_glass_bottom_nav_enabled` | Active la barre de X au point de lecture local. Conserve les contrôles tactiles, les badges et le réordonnancement de Piko. |
| `android_x_lite_glass_app_bar_band_enabled` et `android_x_lite_glass_floating_app_bar_enabled` | Activés ensemble si la barre supérieure est demandée. |
| `android_x_lite_glass_bottom_nav_collapse_all_screens_enabled` | Inchangé pour respecter les écrans de X. |
| `xchat_liquid_glass_convo_header_enabled` | Ne concerne que le chat. Inchangé. |
| `GlassBottomBarPress` | Identifie le composant de navigation. La liste réelle, la sélection, la progression du ressort et le déploiement de la barre alimentent la lentille. Le choix de geste Samsung `LiftInPlace` est conservé. |
| `HazeGlass.optical` et `GlassCoordinates` | Le pont Compose limite le remplacement de RenderEffect au dessin de la barre. Le shader travaille dans les coordonnées et à l’échelle de la texture Haze. Les icônes restent au premier plan. |

YouTube anime une lentille séparée à deux ressorts et réagit aux glissements. Ici la lentille intégrée au shader suit les changements de position de X. Les dimensions sont estimées à partir des emplacements disponibles et des marges de cette version. L’animation de la lentille peut être désactivée indépendamment des animations de X. Les reflets natifs de X peuvent subsister à 0 %.

La phase de compilation vérifie les signatures, les types et les embranchements avant injection. Si un point indispensable est ambigu, le patch échoue. La version déclarée se limite à l’APKM étudié. Au démarrage, les versions antérieures à Android 13 restent sur X. Si la couche optique est indisponible, X conserve son rendu. En cas d’erreur Java de compilation ou de configuration du shader, le processus revient au rendu natif et écrit un avertissement sous `NesquikGlass`.

Il n’y a ni capture de l’écran, ni lecture de pixels sur le processeur, ni minuterie de rafraîchissement. Haze continue de gérer les mises à jour du fond. Le code réutilise le shader et le dernier effet à paramètres constants. La dispersion peut effectuer cinq lectures par échantillon de bord, et la lentille ajoute des lectures locales. Le coût GPU et la consommation restent à mesurer.

## Vérification

Voir [le relevé des tests](../verification/x-liquid-glass-0.4.50.json). Le bundle de publication combine le module X recompilé et les autres modules du bundle 0.4.49. La compilation du module utilise les dépendances épinglées du dépôt. Pour appliquer le bundle avec Piko 3.13.0-dev.3, utiliser Morphe Desktop 2.8.0. L’ancienne CLI 2.3.0 ne fournit pas une méthode attendue par Piko.

Depuis la racine du dépôt, avec JDK 21, NumPy et skia-python 144.1, le test suivant vérifie la géométrie, les cas droite-gauche, la compilation du shader et l’effet des réglages sur une mire synthétique. Le script compte les pixels dont au moins un canal change de plus de trois niveaux. Le flou de test utilise le filtre Skia du poste de développement.

```sh
out=$(mktemp -d)
javac -d "$out" x/runtime/app/morphe/extension/newx/liquidglass/Optics.java x/GlassTests.java
java -ea -cp "$out" app.morphe.extension.newx.liquidglass.GlassTests | python3 x/test-glass.py
```

Aucun essai Android n’a été effectué. Sur Galaxy S24, vérifier un démarrage à froid, le défilement rapide sur images et vidéos, les changements d’onglet interrompus, le clavier, la rotation, les badges, les thèmes et le retour depuis un post. Comparer les temps d’image et l’énergie sur le même trajet en mode normal puis économe. Un résultat visuel identique à iOS ou à YouTube n’est pas établi.
