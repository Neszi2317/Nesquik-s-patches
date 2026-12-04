# Restore Original Samsung Homepage

Pour **Samsung Internet 31.0.2.41** et **SBrowserX 1.4.1 à 1.4.8**. Dans Morphe Manager, prends l’APK Samsung d’origine, sélectionne **SBrowserX Settings, Extensions & Privacy Core** dans la source SBrowserX et **Restore Original Samsung Homepage** dans Nesquik’s patches 0.4.23. Le **Local Website Blocker** est compatible avec cette sélection.

Dans **Paramètres → Page d’accueil**, tu peux choisir les modes suivants.

| Option | Rendu |
| --- | --- |
| Page d’accueil Samsung | Accès rapide Samsung, avec les vues et raccourcis natifs et le chemin Samsung vers leurs réglages |
| Page personnalisée | URL enregistrée avec le dialogue Samsung |
| Page d’accueil SBrowserX | Raccourcis, fonds d’écran, réglages et widgets SBrowserX |

Les deux pages d’accueil internes utilisent le type Samsung `quick_access` et la même adresse interne. Le booléen persistant `start_page_enabled` de SBrowserX distingue leurs rendus. La page personnalisée garde son URL et son type Samsung. Un ancien réglage d’URL personnalisée prévaut si un bundle antérieur a conservé un booléen SBrowserX actif.

## Implémentation

SBrowserX 1.4.1 a réaffecté le bouton radio `quick_access`. Il ajoute aussi une vue SBrowserX dans `QuickAccessPageView` en masquant les enfants Samsung. Le patch ajoute un bouton radio SBrowserX après les deux lignes d’origine pour conserver leurs indices. Il choisit à quel moment appeler l’overlay et restitue l’alpha, le fond, l’accessibilité et la gestion du focus des vues Samsung lors du retour à l’accueil d’origine.

Les mutations sont effectuées dans la phase de finalisation de Morphe, après l’exécution du core. Elles ciblent les signatures exactes du fragment d’accueil, du type d’accueil Samsung et des points d’entrée de l’extension SBrowserX. La finalisation échoue si le point d’insertion de SBrowserX manque. Le patch s’appuie sur les préférences existantes et n’ajoute ni autorisation Android ni dépendance réseau.

Les protections SBrowserX restent actives avec l’accueil Samsung. Cela inclut le blocage du fil d’actualité Samsung lorsqu’on sélectionne **Remove telemetry, promotions & updates**.

SBrowserX 1.4.3 a déplacé l’ouverture d’un onglet d’accueil au démarrage vers un autre hook. La version 0.1.1 cible séparément le choix du mode de démarrage et la migration de l’accueil. Les deux opérations respectent le choix entre Samsung, SBrowserX et une URL personnalisée.

Depuis SBrowserX 1.4.5, le bouton d’engrenage Samsung passe par un branchement conditionnel. La version 0.1.2 reconnaît les deux formes du branchement et remet en service le fragment Quick Access de Samsung. L’option SBrowserX conserve son propre bouton de réglages.

## Compilation et tests

```sh
samsung-internet/homepage/build.sh .toolchain /tmp/Restore-Original-Samsung-Homepage-0.1.2.mpp
samsung-internet/homepage/tests/check.sh .toolchain /chemin/vers/sbrowser-patche.apk
```

Le module chargeable par Morphe contient le code du patch et son extension DEX. Le dossier `stubs` est utilisé uniquement pour compiler l’extension. Le script de test analyse le DEX assemblé, vérifie les références aux classes stock et exécute le code extrait dans une JVM avec des doubles de test pour Android et les API du navigateur.

Le correctif 0.1.1 a été appliqué à l’APK 31.0.2.41 avec les 16 patchs SBrowserX et le bloqueur. Les trois versions 1.4.1, 1.4.2 et 1.4.3 ont passé le patching et les tests DEX avec Morphe Patcher 2.7.0. La première version du patch a aussi passé le patching avec l’ordre inverse des bundles et le package Samsung d’origine. La sélection des trois modes, le retour à la vue Samsung, le bouton SBrowserX et le respect d’une URL personnalisée ont été testés avec les doubles. Le démarrage sur Android, le rendu réel, les interactions avec les raccourcis et la persistance après arrêt forcé restent à vérifier sur un Galaxy. Les extensions, Gemini, le traducteur, les favoris et la synchronisation restent disponibles au patching. Leur utilisation sur l’appareil reste à vérifier.

Avec le correctif 0.1.2 et Morphe Desktop 2.6.3 (Patcher 2.8.2), l’APK Samsung Internet 31.0.2.41 a été reconstruit avec les 18 patchs sélectionnés sur SBrowserX 1.4.8, bloqueur local inclus. Les tests DEX et les scénarios d’accueil sur JVM sont passés. Le patching a également réussi avec SBrowserX 1.4.3.
