# Hide blocked or ignored users

Le composant **0.5.1** cible Discord Android **357.17 - Stable** (`com.discord`, `357017`) seul ou avec **Bettercord-Patches 0.0.13**. Il conserve le support de **355.10 - Stable** (`355010`) avec **Bettercord 0.0.12**. Dans Morphe Manager, coche **Hide blocked or ignored users** dans Nesquik’s patches. Les deux sources peuvent être sélectionnées dans la même opération.

Le filtre **Hide blocked or ignored messages** de Bettercord est distinct. Si tu utilises le filtre de messages de Nesquik, un seul filtre suffit. Les listes de membres, les indicateurs de saisie et le détail des réactions se règlent côté Nesquik.

Ouvre **Paramètres → Nesquik → Comptes masqués**. Les deux interrupteurs principaux sont désactivés à la première installation. Active le premier pour filtrer les personnes, puis choisis les comptes bloqués, ignorés, les listes de membres, les indications de saisie et le détail des réactions. L’interrupteur des messages fonctionne indépendamment et propose aussi le filtrage des réponses. Le total des réactions reste celui de Discord. Certaines lignes de réaction masquées peuvent laisser un espace vide.

## Réglages et données locales

Les choix sont enregistrés dans le fichier privé `nesquik-hide-users-v1.json`. À la première ouverture, si les anciennes données de l’application sont encore accessibles, le patch reprend uniquement les dix options booléennes reconnues dans le fichier de préférences de Venus. L’installation côte à côte sous un autre nom de paquet utilise un autre espace de stockage Android. Les préférences du patch sont propres à chaque installation.

Les opérations de filtrage s’appliquent aux données présentées à l’interface. Le code lit l’état des relations et laisse Discord gérer le compte. L’ancienne action facultative de Venus permettant de fermer un MP n’est pas reproduite, car elle agit sur la liste des conversations du compte.

## Compatibilité et maintenance

Le compilateur vérifie le SHA-256 du bundle Hermes 98 d’origine. Le patch contrôle également la table des chaînes, la signature et le contenu de la fonction Metro, ainsi que l’appel natif qui charge le bundle. Il installe le filtre dans la fonction Metro `define`. Bettercord conserve son propre point d’entrée global. Si Bettercord a déjà installé la séquence de chargement inspectée, le patch la reconnaît avant d’appliquer ses modifications.

Pour porter le composant, retrouver les exports Discord par nom et chemin dans le nouveau bundle. Examiner en particulier `UsersFastList`, `TypingStore`, `MessageReactionsContent`, `createChannelStream` et le registre des réglages. Vérifier les signatures de fonctions avant d’ajouter une version à la liste de compatibilité.

## Compilation et vérification

Depuis la racine du dépôt, ces commandes utilisent un APKM original déjà disponible localement.

```sh
python3 tools/fetch-toolchain.py .toolchain morphe.jar android.jar r8.jar kotlin-compiler-embeddable-2.4.jar kotlin-coroutines.jar kotlin-reflect.jar kotlin-script-runtime-2.4.jar kotlin-stdlib-2.4.jar annotations.jar
unzip -p discord-357017.apkm base.apk > /tmp/discord-base.apk
unzip -p /tmp/discord-base.apk assets/index.android.bundle > /tmp/discord-357017.hbc
discord/build.sh .toolchain /tmp/discord-357017.hbc /tmp/HideUsers_0.5.1.mpp
node discord/tests/runtime.cjs
node discord/tests/runtime.cjs --357017
```

Le test Node exerce les filtres et la persistance avec des données synthétiques. Le rapport fourni distingue ces tests, l’application par Morphe, l’exécution Hermes et les observations Android. L’archive historique du composant 0.4.4 reste disponible pour Discord 351.11 et Venus 1.21.1.

[Composant compilé](../releases/HideUsers_0.5.1.mpp) · [Rapport 357017](../verification/discord-bettercord-357017.json) · [Rapport historique 355010](../verification/discord-bettercord-355010.json) · [Dépôt Bettercord](https://github.com/Kevz-ozz/Bettercord-Patches)

Pour tester le MPP après application, `tests/probe-hbc.py` accepte le HBC original, l’APK signé par Morphe, une copie de Bettercord au tag v0.0.13 (v0.0.12 pour Discord 355.10) et l’exécutable Hermes 250829098.0.16. Ajouter `--nesquik` et/ou `--bettercord` selon les sources activées. La sonde travaille sur une copie temporaire. Elle exécute l’initialisation React Native du bundle puis exerce les deux extensions sur des entrées contrôlées dans Metro.

## Résultats sur 357017

Morphe a appliqué, reconstruit et signé les APK de test avec le patch seul et avec les réglages Bettercord 0.0.13. Un troisième test a activé aussi le filtre de messages Bettercord. Les sondes Hermes ont passé l’initialisation React Native, le menu de réglages et les filtres sur entrées contrôlées dans les trois configurations. Les tests ont utilisé un XAPK ARM64 signé de la même version, pas l’APKM multi-architecture d’APKMirror. Aucun test de salon connecté ni de démarrage sur téléphone n’a été réalisé.

## Résultats historiques sur 355010 (composant 0.5.0)

Morphe a reconstruit et signé les quatre configurations, dont les 185 patchs Bettercord avec Hide Users. Inverser les deux sources a produit le même bundle Hermes. Avec tous les patchs Bettercord, la comparaison des 12 181 entrées de l’APK a trouvé deux différences : le bytecode Hermes et la position de code enregistrée dans le diagnostic Bettercord. Les fichiers DEX, les bibliothèques natives et le bootstrap Bettercord ont conservé le même contenu.

Les sondes Hermes exercent les dix interrupteurs et les filtres avec des utilisateurs de test. Pour revenir à la distribution précédente, le MPP de la collection 0.4.24 reste disponible dans [la release historique](https://github.com/Neszi2317/Nesquik-s-patches/releases/tag/v0.4.24). Son ancien patch Discord cible 351.11 et Venus.

### Démarrage sur Android

Les APK reconstruits et signés par Morphe ont été installés sur un émulateur Android 11 x86_64.

| Sélection | Écran observé | Journal de crash au démarrage |
|---|---|---|
| Nesquik seul | Accueil Discord, Register et Log In | Vide |
| Bettercord seul (réglages) | Accueil Discord, Register et Log In | Vide |
| Bettercord (réglages et filtre de messages) avec Nesquik | Accueil Discord, Register et Log In | Vide |
| Les 185 patchs Bettercord avec Nesquik | Accueil Discord, Register et Log In | Vide |

Les démarrages ont été testés sans compte Discord connecté. Les contrôles du masquage des messages, des membres, de la saisie et des réactions ont été exécutés dans Hermes sur des données synthétiques. Les notifications de saisie et réactions d’un serveur actif restent à vérifier en session connectée.

Sur Android, le patch a repris les préférences d’un fichier Venus de test et conservé les dix clés booléennes attendues. Leur contenu a été retrouvé à l’identique après redémarrage du processus et retrait du fichier Venus.

Dans la suite de tests Bettercord, 51 contrôles passent et le même test de repli d’hébergement d’image Rich Presence échoue avec et sans Nesquik. Les 121 vérifications des modules avec les fonctionnalités désactivées passent dans les deux configurations.
