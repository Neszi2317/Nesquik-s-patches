# Restore Original Samsung Homepage

Pour **Samsung Internet 31.0.2.41** et **SBrowserX 1.4.1**. Dans Morphe Manager, prends l’APK Samsung d’origine, sélectionne **SBrowserX Settings, Extensions & Privacy Core** dans la source SBrowserX et **Restore Original Samsung Homepage** dans Nesquik’s patches 0.4.15. Le **Local Website Blocker** est compatible avec cette sélection.

Dans **Paramètres → Page d’accueil**, tu peux choisir les modes suivants.

| Option | Rendu |
| --- | --- |
| Page d’accueil Samsung | Accès rapide Samsung, avec les vues et raccourcis natifs et le chemin Samsung vers leurs réglages |
| Page personnalisée | URL enregistrée avec le dialogue Samsung |
| Page d’accueil SBrowserX | Raccourcis, fonds d’écran, réglages et widgets SBrowserX |

Les deux pages d’accueil internes utilisent le type Samsung `quick_access` et la même adresse interne. Le booléen persistant `start_page_enabled` de SBrowserX distingue leurs rendus. La page personnalisée garde son URL et son type Samsung. Un ancien réglage d’URL personnalisée prévaut si un bundle antérieur a conservé un booléen SBrowserX actif.

## Implémentation

SBrowserX 1.4.1 a réaffecté le bouton radio `quick_access`. Il ajoute aussi une vue SBrowserX dans `QuickAccessPageView` en masquant les enfants Samsung. Le patch ajoute un bouton radio SBrowserX après les deux lignes d’origine pour conserver leurs indices. Il choisit à quel moment appeler l’overlay et restitue l’alpha, le fond, l’accessibilité et la gestion du focus des vues Samsung lors du retour à l’accueil d’origine.

Les mutations sont effectuées dans la phase de finalisation de Morphe, après l’exécution du core. Elles ciblent les signatures exactes du fragment d’accueil, du type d’accueil Samsung et des points d’entrée de l’extension SBrowserX 1.4.1. La finalisation échoue si le point d’insertion de SBrowserX manque. Le patch s’appuie sur les préférences existantes et n’ajoute ni autorisation Android ni dépendance réseau.

Les protections SBrowserX restent actives avec l’accueil Samsung. Cela inclut le blocage du fil d’actualité Samsung lorsqu’on sélectionne **Remove telemetry, promotions & updates**.

## Compilation et tests

```sh
samsung-internet/homepage/build.sh .toolchain /tmp/Restore-Original-Samsung-Homepage-0.1.0.mpp
samsung-internet/homepage/tests/check.sh .toolchain /chemin/vers/sbrowser-patche.apk
```

Le module chargeable par Morphe contient le code du patch et son extension DEX. Le dossier `stubs` est utilisé uniquement pour compiler l’extension. Le script de test analyse le DEX assemblé, vérifie les références aux classes stock et exécute le code extrait dans une JVM avec des doubles de test pour Android et les API du navigateur.

Le patching avec les 16 patchs SBrowserX et le bloqueur a été vérifié sur l’APK 31.0.2.41. L’ordre inverse des bundles et le package Samsung d’origine ont aussi été testés au patching. La sélection des trois modes, le retour à la vue Samsung, le bouton SBrowserX et le respect d’une URL personnalisée ont été testés avec les doubles. Le démarrage sur Android, le rendu réel, les interactions avec les raccourcis et la persistance après arrêt forcé restent à vérifier sur un Galaxy. Les extensions, Gemini, le traducteur, les favoris et la synchronisation restent disponibles au patching. Leur utilisation sur l’appareil reste à vérifier.
