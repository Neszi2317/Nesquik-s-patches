# Patchs X de Nesquik

**0.4.61** : correctif du VerifyError Coil `ImageRequest` signalé sur Galaxy S24 avec X 12.54.3. Les transformations du modèle, des clés de cache et du placeholder sont insérées juste avant leurs stores typés, sans réutiliser le registre de Context à l’entrée du constructeur. Les six autres patchs ne sont pas modifiés.

**0.4.60 — X 12.54.3-prod.01 et Piko 3.14.0-dev.1.** Les sept patchs sont portés : contenus sensibles, mots-clés avancés, noms anonymes, avatars/bannières, bouton B et flou des réponses, Liquid Glass, masquage permanent. Les filtres personnalisés acceptent les deux signatures de Piko (ancienne liste seule, nouvelle type + liste), sans modifier le type de timeline. Le patchage ARM64 a été testé ; les gestes et le fonctionnement avec un compte réel restent à vérifier sur appareil.

**0.4.51** ajoute une loupe chromatique à l’appui dans [NewX: Liquid Glass](LIQUID-GLASS.md) pour X 12.53.0-prod.01 avec Piko 3.13.0-dev.3. Le rendu sur Android reste à valider.

Les cinq autres patchs du module, ainsi que le module séparé de masquage permanent, sont compatibles avec `com.twitter.android` 12.43.0-prod.01 et 12.53.0-prod.01. Ajouter le bundle Nesquik et la source Piko 3.12.0-dev.6 dans Morphe. Dans le même patching, sélectionner au minimum **NewX: Filter posts by keyword** dans Piko, puis les patchs personnalisés souhaités.

### X 12.53.0-prod.01

Avec **Piko 3.13.0-dev.3**, sélectionner le filtre par mots-clés officiel **NewX: Filter posts by keyword**. Le bundle **0.4.46** prend en charge les six patchs X. Le portage ajoute les noms anonymes à l’attribution des posts, le masquage des avatars et bannières au nouveau moteur Coil, et remet l’action de masquage permanent dans le menu natif. L’anonymisation ne couvre pas textuellement les mentions ni l’ensemble des écrans.

Le bouton B apparaît à côté du menu ⋮ de la publication principale ouverte, indépendamment de la présence du bouton Grok. Il agit sur les médias des réponses, pas sur la publication principale ni sur le fil d'accueil. Les réglages sont dans **Piko → Contenu**. La construction de l'APK et les scénarios du bouton ont été vérifiés avec Morphe et des tests JVM ; l'affichage et les gestes sur un téléphone Android n'ont pas été vérifiés.


## Intégration

- L'adaptateur ajoute les titres dans les ressources anglaises et françaises, puis enregistre les réglages dans le catalogue **Piko → Contenu**. Il vérifie que le catalogue officiel a été initialisé avant d'y ajouter les entrées.
- Les filtres sensibles et par mots-clés personnalisés complètent le pipeline de filtrage de la version de Piko testée. Les résolveurs nécessaires à cette opération proviennent du tag Piko `v3.12.0-dev.5`. Le script récupère quelques classes de support dans l'artefact publié à la compilation. Les patchs Piko sélectionnables et ses extensions Android sont fournis par la source officielle.
- Les clés des réglages restent celles du portage 12.43 précédent. Les préférences de l'application se conservent lors d'une mise à jour avec le même paquet et la même signature.
- Sur X 12.43, le bouton Flou occupe la place de Grok dans l’en-tête de la publication principale. Depuis le bundle **0.4.2**, le rendu du corps des réponses reçoit aussi l’état de ce bouton quand il est appelé directement. Le flou s’applique aux médias des réponses et de leurs citations. Les médias de la publication principale gardent leur rendu d’origine.
- Les tests JVM exécutent le bouton et les renderers avec des doublures Compose. Ils reproduisent le passage sans flou de la version précédente et vérifient le nouveau rendu dans le détail et le panneau de réponses. Les essais visuels et tactiles dans X restent à faire sur Android. [Résultats du patching](../verification/x-blur-0.4.2.json)

## Build et audit

```sh
x/build.sh .toolchain/piko.mpp .toolchain/morphe.jar .toolchain Nesquik-X.mpp
x/test-host.sh .toolchain
java -Xmx2600m --class-path .toolchain/morphe.jar x/AuditPort.java X-patched.apk
```

Le [tag Piko épinglé](https://github.com/crimera/piko/tree/v3.12.0-dev.5) fournit le code amont. Le module est distribué sous GPL-3.0 et la licence RE2/J est conservée.
