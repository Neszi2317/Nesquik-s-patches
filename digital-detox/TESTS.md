# Vérifications du 2 janvier 2027

## Entrées et sorties

- Base GitHub Neszi2317/Nesquik-s-patches, révision 43db729df627855da53ddc3bc88497fa404b790b. Le bundle 0.4.62 intègre le module 0.2.1.
- APK universel Urbandroid com.urbandroid.ddc 11.44 (597), Android cible 37. Source de téléchargement APKPure, variante du 8 décembre 2026 répertoriée par [APKMirror](https://www.apkmirror.com/apk/urbandroid-team/digital-detox-focus-live/digital-detox-focus-live-11-44-release/). Version la plus récente identifiée lors de la recherche. SHA-256 de l’original 7d60482ff3f7f5e11f553324bcdfe2194c4a18c619d961f33869595444ce994b.
- Certificat d’origine vérifié avec apksigner, même empreinte que l’APK 11.42 (592) de référence. Certificat de test Morphe SHA-256 ada954aaa36b26a84b765a740dfc43028d57a0cd64c97e9e79a38696a2d25346. Clé de signature exclue de l’archive.
- Le MPP autonome et le bundle 0.4.62 appliqués séparément en mode exclusif donnent un APK de test identique octet par octet. SHA-256 fe53656932e0fea331f564a4f4c8f0371bb39c894b16d43abceebbdfb96d6a9a.

## Ce qui a été exécuté

| Vérification | Résultat et portée |
| --- | --- |
| Java, Kotlin, D8, Morphe Desktop | Compilation réussie. Avertissements de dépréciation de l’API du dépôt. Reconstruction et signature v2 vérifiées, zipalign -c -p 4 réussi. |
| Comparaison de la collection | 467 classes JVM et extensions hors Detox identiques octet par octet. Le DEX global est recompilé. Aucun test fonctionnel des autres applications. |
| Contrôle des deux APK reconstruits | Bibliothèques natives, autorisations, composants préexistants et routage des paramètres vérifiés. Comparaison de 505 listings de méthodes ciblées, dont les services, récepteurs, MainActivity, Settings et Challenge. Trois points d’insertion vérifiés dans ChallengeAdapter.startChallenge, ChallengeService.start et MainActivity.onResume. Le bouton positif est décoré uniquement après le marqueur de nouvelle session. Les deux appels natifs de durée restent inchangés. Cet audit statique ne prouve pas tous les comportements anti-contournement. |
| Relais ntfy 2.19.2 | Véritable serveur local sur HTTPS avec certificat de test. Flux JSON direct, relecture du cache, accusés, durée, rejet d’une mauvaise clé, d’un message mal formé, inversé ou expiré dans les deux sens. Aucun trafic d’essai sur le relais public. |
| Robolectric Android 17 API 37 | 19 tests réussis. Deux bases distinctes, code partagé, envois et retours par ntfy local, file d’attente, même fin simulée après délai, déduplication et absence de réémission. Détox existante préservée, accès refusé puis reprise, clé simulée, message altéré ou révoqué, désactivation, verrouillage des réglages, reprise après réouverture de la base et demande de démarrage du service après réception simulée de BOOT_COMPLETED. |
| Paramètres | Clic sur la préférence AndroidX française, résolution de l’activité privée et affichage de l’interrupteur avec les ressources et classes tirées de l’APK sous Robolectric. Paquet original testé. Le test du clone est ignoré en l’absence de variante clonée. |

Les deux profils de test alternent dans une même JVM. L’intégration redirige uniquement une copie temporaire de Wire.java vers localhost. Le service de blocage, le trousseau matériel et les permissions Android sont simulés. Le transport des tests Android utilise la relecture HTTPS. Le flux continu est vérifié séparément. La latence en veille, le fonctionnement sur deux réseaux réels, la consommation, le blocage effectif hors ligne et le redémarrage physique restent à contrôler. Les étapes figurent dans README.md.

## Évolutions 0.2.1

- Le rapport porte sur la version 0.2.1. Les essais sur deux appareils physiques restent à effectuer.
- Le sélecteur Material utilise le contexte du dialogue hôte. Un ThreadLocal limité au rappel positif et restauré dans finally porte le choix. Les tests couvrent la détox locale puis double, le changement de présélection, le retour arrière, la désactivation, une exception et la réception maintenue après un choix local.
- L’activité privée utilise le thème DDCTheme.toolbar, le layout activity_settings, ToolbarUtil et les préférences AndroidX du paquet. Une fabrique de fragments propre à cette activité y place le panneau de synchronisation. Les préférences Android natives de l’application ne sont pas modifiées.
- Les tests de veille simulent un réseau absent et observent le thread en attente sans temporisation avant et après 2,3 secondes, puis sa terminaison à la destruction du service. Un test confirme que l’ouverture de l’application ne redémarre pas un flux déjà connecté. Aucune mesure énergétique en mAh ou en pourcentage n’a été effectuée. La notification et le trafic d’entretien en ligne subsistent.
- Même certificat de test que la version précédente, même base privée, mêmes alias AndroidKeyStore et même protocole. Mise à jour sur un appareil physique et conservation effective des données à confirmer.

## Architecture et limites

Le point d’émission est placé après la persistance du challenge et l’appel natif à startForegroundService. La réception passe par StartDetoxReceiver avec time_extra en millisecondes. Une garde locale exclut les appels reçus pendant ce trajet synchrone. La base SQLite privée hors sauvegarde conserve les identifiants, les états, les messages chiffrés et les échéances. En cas d’interruption entre l’appel et son observation, le patch privilégie l’absence de double lancement. Il peut signaler un état incertain.

Le code contient 128 bits aléatoires et quatre caractères de contrôle. Les deux rôles utilisent des rubriques distinctes dérivées du secret. Le chiffrement authentifié AES-GCM lie le paquet à son destinataire. Une personne qui possède le code a les mêmes droits que le pair. Le relais peut voir le volume et les horaires du trafic et retarder ou supprimer des messages. Aucun réglage de protection, liste d’applications ou moyen de sortie n’est transmis.

Un service au premier plan maintient le flux HTTPS. Le cache ntfy et le curseur permettent le rattrapage. Une tâche réseau périodique sert de secours et les requêtes sans accusé sont réessayées. Le système décide quand elle s’exécute. Le patch vise les nouvelles sessions de 90 jours au maximum qui passent par la méthode interceptée. Aucun ordre de fin, de remplacement de session en cours, de modification de pénalités ou d’extension à distance. Les appareils doivent être à l’heure. Les heures de fin sont comparées avec une tolérance de trois secondes pour l’accusé.

## Reproduire depuis la racine du dépôt

Environnement Bash, Java 21, Python 3.11+, curl, zip et unzip. Les outils de Morphe sont ceux du dépôt. Conserver la version 0.4.61 de départ pour recréer la collection. Le MPP autonome ne nécessite pas cette collection.

```bash
python3 tools/fetch-toolchain.py tc morphe.jar android.jar r8.jar kotlin-compiler-embeddable-2.4.jar kotlin-stdlib-2.4.jar kotlin-script-runtime-2.4.jar kotlin-coroutines.jar kotlin-reflect.jar annotations.jar json.jar dex-tools.zip
bash digital-detox/build.sh "$PWD/tc" "$PWD/detox.mpp"
python3 digital-detox/collection.py tc bundles/Nesquiks-patches-0.4.61.mpp detox.mpp collection.mpp
java -jar tc/morphe.jar patch --exclusive -p detox.mpp -e 'Native Cross-Device Sync' -o test.apk original.apk
python3 digital-detox/tests/audit.py original.apk test.apk tc
bash digital-detox/tests/android/run.sh "$PWD/tc" "$PWD/cache"
bash digital-detox/tests/relay.sh "$PWD/tc" "$PWD/cache/deps"
bash digital-detox/tests/android/settings-routing.sh "$PWD/tc" "$PWD/cache" "$PWD/test.apk"
```

L’audit requiert androguard 4.1.4 et lxml. Les tests utilisent JUnit 4.13.2, Robolectric 4.18.1 et android-all 17-robolectric-16653203. Le script run.sh prépare les dépendances avec Maven. Le test de relais demande ntfy et OpenSSL sur le PATH. Dans cet environnement, les dépendances Android déjà présentes ont été utilisées en mode hors ligne avec tests/android/offline.sh puis tests/relay.sh. Les commandes de préparation d’un nouvel environnement ne sont pas toutes retestées à partir de zéro.

## Limite de l’environnement constatée pendant la 0.2.0

Pour la 0.2.0, l’image Android 17 x86_64 a été démarrée en émulation logicielle, car KVM et les extensions de virtualisation ne sont pas disponibles ici. ADB a détecté un appareil. Après plus de douze minutes, le système ne proposait toujours pas les services nécessaires à l’installation et au lancement. L’essai a été limité à cette fenêtre. L’installation, le lancement à froid et les essais sur deux Android complets restent non vérifiés.

## Interface 0.2.1 contrôlée depuis l’APK final

Les fichiers historiques de tests/results concernent les versions antérieures. Le test de routage utilise les ressources françaises du paquet et les classes converties avec dex2jar. JvmInterfaces adapte la version de classe des interfaces pour la JVM du banc de test uniquement. Après le clic AndroidX, le panneau chargé avec DDCTheme.toolbar affiche le titre, l’interrupteur et le bouton d’association. Le test ouvre un dialogue Material contenant un message témoin, retrouve ce message et les deux choix, sélectionne « Cet appareil uniquement » puis contrôle le rappel positif et la remise à zéro. Deux avertissements « Invalid ID 0x00000000 » ont été émis par l’environnement simulé sans échec des assertions. La variante clonée est ignorée. L’aspect exact sur One UI, avec différentes tailles de texte et orientations, reste à contrôler visuellement. Le test ne lance pas l’application complète.

Pour la collecte d’énergie, voir la comparaison de deux périodes à usage constant décrite dans le guide. Les tests de veille ne sont pas un benchmark de batterie.
