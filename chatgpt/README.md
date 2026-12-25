# Universal Add to Chat

**Nesquik’s patches 0.4.52 · Expérimental · ChatGPT 1.2026.349**

Dans Morphe Manager, actualiser la source Nesquik’s patches, sélectionner le paquet complet de ChatGPT et cocher **Universal Add to Chat**. L’option est désactivée par défaut. Aucun patch Loki n’est requis. Le module déclare APKM comme format préféré. Les tests de fusion ont utilisé des XAPK.

**Connexion** — Morphe signe l’application avec une autre clé. [Play Integrity](https://developer.android.com/google/play/integrity/verdicts) peut ne plus reconnaître l’application. Des échecs de connexion Google ont été signalés avec ChatGPT modifié. Éviter de remplacer une installation indispensable pour ce premier essai. Le patch ne modifie ni l’authentification, ni les contrôles d’intégrité, ni l’abonnement.

## Changelog de la version 0.4.52

- Ajout du premier patch ChatGPT, qui étend la disponibilité de **Ajouter au chat** dans les réponses utilisant le menu de sélection natif.
- Conservation du titre traduit, de l’icône, du thème, des actions de sélection et du traitement de la citation par ChatGPT. Aucun envoi automatique ni nouveau service en arrière-plan.
- Refus du patchage si la version ou la structure du menu ne correspond pas. Les 39 entrées existantes du catalogue restent identiques.

## Bilan du 25 décembre 2026

| Contrôle | Résultat |
| --- | --- |
| Compilation Kotlin 2.4, JVM 17 et D8 | Réussie avec JDK 21 |
| Morphe Desktop 2.3.0 | Module isolé appliqué à la base 2634921, reconstruction sans signature |
| Morphe Desktop 2.8.0, bundle complet avec seulement ce patch coché | Fusion, patchage, reconstruction et signature réussis pour 2634919 et 2634920 (ARMv7) et 2634921 (ARM64) |
| Signatures Android | Signature v3 des entrées vérifiée, même certificat sur les 12 fichiers. Signature v2 des trois sorties vérifiée |
| DEX 2634921 | Même ensemble de 101 001 classes, une seule passée en écriture. Les 355 instructions du menu correspondent exactement à la transformation attendue |
| Test logique | Les 8 combinaisons des trois entrées du bloc DEX ont donné le résultat attendu avant et après modification |
| Loki Patches 3.11.0 | Reconstruction conjointe réussie avec **Copy answers as plain text (ChatGPT)** sur le build 2634921, sans signature ni exécution |
| Double application | Refus explicite sur une sortie déjà modifiée |
| Compatibilité du catalogue | 40 entrées dont les 39 précédentes inchangées. Chargement dans l’interface Android de Manager non testé |

Le [bundle publié](https://github.com/Neszi2317/Nesquik-s-patches/releases/tag/v0.4.52) a été retéléchargé et comparé octet par octet au fichier testé. Son SHA-256 est `b5e6cec463bc7d8207ec7f43b59d93cd490b908215a67ab98c3dbc3e5c1659b6`.

Le journal de patchage ne démontre pas l’affichage du menu. La différence entre les modes observée par l’utilisateur n’a pas été reproduite sur appareil. Aucun test de connexion, de synchronisation, de consommation ou d’envoi réel. Voir [le fonctionnement et les limites](ANALYSIS.md).

## Essai à effectuer sur Android

1. Sur un appareil de test, vérifier la connexion et la synchronisation. Ouvrir un chat classique avec GPT‑6.2 Instant, puis répéter en raisonnement, dans un projet et dans Work.
2. Sélectionner une phrase puis deux paragraphes, une liste et du code dans une réponse longue. Essayer pendant la génération et après sa fin. Comparer les thèmes clair et sombre sur téléphone et tablette.
3. Vérifier la présence de **Copier**, des actions Android disponibles et d’une seule entrée **Ajouter au chat**. Vérifier qu’une copie ordinaire fonctionne encore.
4. Appuyer sur **Ajouter au chat**. Vérifier la citation, le brouillon existant et l’absence d’envoi. Supprimer la citation puis la remettre.
5. Poser manuellement une question ciblée sur le passage, contrôler la réponse et sa synchronisation. Vérifier que les messages de l’utilisateur n’ont pas acquis cette action.

## Reproduire le test depuis la racine du dépôt

Le fichier base.apk doit être celui du build 2634921. Le test Java est volontairement spécifique à ce build. Utiliser un répertoire temporaire privé pour les APK et la clé de test.

```bash
python3 tools/fetch-toolchain.py .toolchain morphe.jar android.jar r8.jar kotlin-compiler-embeddable-2.4.jar kotlin-stdlib-2.4.jar kotlin-script-runtime-2.4.jar kotlin-reflect.jar kotlin-coroutines.jar annotations.jar
chatgpt/build.sh .toolchain dist/chatgpt.mpp
java -jar .toolchain/morphe.jar patch --exclusive --validate --unsigned -p dist/chatgpt.mpp -e "Universal Add to Chat" -o dist/test.apk base.apk
java -cp .toolchain/morphe.jar chatgpt/tests/VerifyQuote.java base.apk dist/test.apk
```

La collection 0.4.52 a été assemblée avec `tools/merge-bundles.py` à partir du bundle 0.4.51 et du nouveau module. Le script de compilation de la collection inclut aussi le module pour les futures reconstructions.
