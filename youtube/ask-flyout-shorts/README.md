# Ask Flyout Menu – Shorts Support

Ce patch expérimental ajoute **✦ Résumer la vidéo** au menu ⋮ des fiches Shorts reconnues par Morphe. Le panneau Ask s’ouvre au-dessus du flux, à partir de l’identifiant porté par l’action YouTube **Partager** ou résolu par Morphe lors de l’ouverture du menu de la fiche. L’icône, la traduction, la ligne et le déclenchement proviennent d’Ask flyout menu.

## Installation

1. Dans Morphe Manager, actualise Nesquik’s patches vers **0.4.34**. Pour la source officielle Morphe, les versions testées incluent **2.7.0-dev.1**, **2.6.0-dev.12**,  **2.4.0-dev.12** et **2.5.0-dev.5**.
2. Sélectionne **Ask flyout menu** dans la source officielle et **Ask Flyout Menu – Shorts Support** dans Nesquik’s patches. Le bouton **ZZ Ask native action button** peut être sélectionné simultanément sur ses versions compatibles.
3. Repatche ton APK YouTube original puis installe la mise à jour. Dans YouTube, active l’ajout de l’entrée Ask au menu dans les **paramètres Morphe → Flux**.
4. Depuis l’accueil, les abonnements ou la recherche, ouvre le menu ⋮ d’une fiche Shorts puis touche **Résumer la vidéo**.

Le moteur utilise les menus natifs de flux qui exposent une cible vidéo non ambiguë. Le partage imbriqué dans la feuille d’action et l’ID résolu lors de l’ouverture du menu sont pris en charge. Cela couvre aussi les étagères Shorts qui passent par ces mêmes menus. Un format de menu différent peut omettre l’entrée. YouTube décide quels contenus et comptes obtiennent une réponse Ask. Sur une session sans modèle Ask enregistré, Morphe essaie de récupérer le panneau Ask du Short via la réponse YouTube de sa page vidéo.

## Vérifications

| YouTube | Résultat |
| --- | --- |
| 21.47.483 | APK fourni, patching avec validation des fingerprints et bouton Ask sous le lecteur. Application du bundle et des patchs YouTube compatibles, 132 patchs au total. Patching et signature avec Morphe 2.4.0-dev.15. Correctif 0.4.17 testé avec 135 patchs appliqués, dont Ask, le bouton sous le lecteur, Add to queue et Clone app, avec Morphe 2.5.0-dev.5. |
| 21.49.128 | Morphe 2.7.0-dev.1 et 2.6.0-dev.12. Contrôle des trois appels natifs, du clic et de la demande de résumé sur données simulées. |

Avec la version 1.0.2, le contrôle du patch officiel recherche son appel dans YouTube. Les fiches sans description peuvent fournir leur identifiant par getLockupVideoId. Sur 21.49.128 avec Morphe 2.7.0-dev.1, 144 patchs ont été appliqués en sélection normale et 145 avec le bouton Ask sous le lecteur forcé hors de sa plage déclarée. Ce dernier essai exclut les anciens modules de sous-titres et de recherche réservés à d’autres versions. Le test local ne confirme pas la disponibilité du service Ask sur un compte donné.
| 21.30.216 | Patching avec validation des fingerprints, Ask officiel et bouton sous le lecteur. |
| 21.46.522 | Patching avec validation des fingerprints et Ask officiel. |

Les tests relisent le DEX généré et exécutent les méthodes du menu extraites de l’APK dans une JVM avec des données simulées. Ils vérifient l’identifiant sélectionné malgré un autre ID en mémoire, le maintien du menu des vidéos classiques, la ligne native, la sélection du libellé officiel, les doublons, la position devant Partager et le respect du réglage Morphe. Le correctif ajoute des cas de partage imbriqué, de résolution de l’ID à partir de la fiche et de rejet des anciens IDs. Sur 21.46.522, un test du clic natif vérifie la fermeture du menu, l’envoi de la commande d’ouverture du panneau et la requête de résumé pour l’ID du Short sélectionné.

L’affichage réel sur Android et l’obtention d’un résumé Gemini pour un Short restent à vérifier avec un compte YouTube éligible.

## Reproduire

Avec Java 21, Python 3 et les dépendances épinglées dans `tools/toolchain.json` depuis la racine du dépôt.

```bash
python3 tools/fetch-toolchain.py .toolchain
tools/build-collection.sh 0.4.17 .toolchain
java -jar .toolchain/morphe.jar patch youtube-21.47.483.apk \
  -p .toolchain/official-ask.mpp -e 'Ask flyout menu' -e 'Hide video action buttons' \
  -p dist/Nesquiks-patches-0.4.17.mpp -e 'Ask Flyout Menu – Shorts Support' -e 'ZZ Ask native action button' \
  --exclusive --unsigned --validate --bytecode-mode STRIP_SAFE -o patched.apk
youtube/ask-flyout-shorts/tests/run.sh .toolchain patched.apk player
```
