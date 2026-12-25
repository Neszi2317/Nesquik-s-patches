# Universal Add to Chat

**Nesquik’s patches 0.4.53 · Expérimental · ChatGPT 1.2026.349**

Dans Morphe Manager, actualiser la source Nesquik’s patches, sélectionner le paquet complet de ChatGPT et cocher **Universal Add to Chat**. L’option est désactivée par défaut. Aucun patch Loki n’est requis. Le module déclare APKM comme format préféré. Les tests de fusion ont utilisé des XAPK.

**Connexion** — Morphe signe l’application avec une autre clé. [Play Integrity](https://developer.android.com/google/play/integrity/verdicts) peut ne plus reconnaître l’application. Des échecs de connexion Google ont été signalés avec ChatGPT modifié. Éviter de remplacer une installation indispensable pour ce premier essai. Le patch ne modifie ni l’authentification, ni les contrôles d’intégrité, ni l’abonnement.

## Changelog de la version 0.4.53

- Correction du second menu de sélection (Valdi/DIL) que la 0.4.52 ne traitait pas. Avec un gestionnaire de réponse compatible, **Ajouter au chat** est inséré avant **Demander à ChatGPT**. Android décide quelles actions sont visibles directement.
- Transmission du passage à l’événement natif de citation du brouillon. Les autres actions conservent leur traitement d’origine. Aucune commande d’envoi, modification de modèle ou intervention sur la connexion.
- Conservation du correctif Compose de la 0.4.52. Le menu reste inchangé si le contexte de message attendu est absent.

Après actualisation de la source, **repatcher le paquet original** et installer le résultat. La mise à jour de la source seule ne change pas l’application déjà installée. Pour reproduire le signalement, sélectionner dans un chat normal plusieurs lignes d'une réponse terminée comportant des sources.

## Bilan du 25 décembre 2026

| Contrôle | Résultat |
| --- | --- |
| Compilation Kotlin, Java et D8 | Réussie avec JDK 21 |
| Morphe Desktop 2.3.0 | Module isolé appliqué à la base 2634921, reconstruction sans signature |
| Morphe Desktop 2.8.0, bundle complet avec seulement ce patch coché | Fusion, patchage, reconstruction, signature et vérification v2 réussis pour 2634919 et 2634920 (ARMv7) et 2634921 (ARM64) |
| DEX 2634921 | 101 001 classes d’origine conservées, deux modifiées et un adaptateur ajouté. Les 355 instructions du menu Compose correspondent au résultat attendu, les 8 combinaisons d’éligibilité sont vérifiées |
| Adaptateur extrait des trois APK, hôtes simulés sur JVM | Ordre des actions, rôle, sélection vide, isolation de deux gestionnaires, délégation, paragraphes, Markdown, code et texte Unicode long vérifiés |
| Loki Patches 3.11.0 | Reconstruction conjointe avec **Copy answers as plain text (ChatGPT)** sur 2634921, sans signature ni exécution |
| Double application | Refus sur une sortie déjà modifiée |
| Catalogue | 40 entrées dont les 39 précédentes inchangées |

[Version 0.4.53](https://github.com/Neszi2317/Nesquik-s-patches/releases/tag/v0.4.53) · [Publication GitHub Actions](https://github.com/Neszi2317/Nesquik-s-patches/actions/runs/51767354279) réussie. Le MPP retéléchargé correspond octet par octet au fichier testé. SHA-256 `064eac8a6fcf0bbe2a48ecdea5bec3d70104903d548a981ff32f91a184ce0276`.

Aucun appareil ou émulateur disponible. L’interface de Morphe Manager, l’affichage réel, le brouillon, l’envoi, les modèles, Work, les projets, l’authentification, la synchronisation et la consommation restent à vérifier. Voir [le fonctionnement et les limites](ANALYSIS.md).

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

La collection 0.4.53 a été assemblée avec `tools/merge-bundles.py` à partir du bundle 0.4.51 et du nouveau module. Le script de compilation de la collection inclut aussi le module pour les futures reconstructions.


Pour tester le nouveau menu sur JVM, extraire le DEX contenant `NesQuote` (classes12.dex dans les trois sorties testées) et utiliser dex2jar 2.4 et Python 3.10 ou plus récent. Adapter le numéro du build à l’entrée.

```bash
unzip -p dist/test.apk classes12.dex > dist/selection.dex
bash dex-tools-v2.4/d2j-dex2jar.sh --force -o dist/selection.jar dist/selection.dex
python3 chatgpt/tests/test-selection.py 2634921 dist/selection.jar .toolchain/kotlin-stdlib-2.4.jar dex-tools-v2.4/lib/asm-9.5.jar
```
