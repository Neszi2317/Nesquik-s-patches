# Hide blocked or ignored users

Le composant **0.5.0** cible Discord Android **355.10 - Stable** (`com.discord`, code `355010`, APKM). Il s’utilise seul ou avec **Bettercord-Patches 0.0.12**. Dans Morphe Manager, coche **Hide blocked or ignored users** dans Nesquik’s patches. Les deux sources peuvent être sélectionnées dans la même opération.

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
unzip -p discord-355010.apkm base.apk > /tmp/discord-base.apk
unzip -p /tmp/discord-base.apk assets/index.android.bundle > /tmp/discord-355010.hbc
discord/build.sh .toolchain /tmp/discord-355010.hbc /tmp/HideUsers_0.5.0.mpp
node discord/tests/runtime.cjs
```

Le test Node exerce les filtres et la persistance avec des données synthétiques. Le rapport fourni distingue ces tests, l’application par Morphe, l’exécution Hermes et les observations Android. L’archive historique du composant 0.4.4 reste disponible pour Discord 351.11 et Venus 1.21.1.

[Composant compilé](../releases/HideUsers_0.5.0.mpp) · [Rapport de validation](../verification/discord-bettercord-355010.json) · [Dépôt Bettercord](https://github.com/Kevz-ozz/Bettercord-Patches)
