# Universal Add to Chat · Android 1.2026.349

Analyse statique du paquet com.openai.chatgpt, code 2634921, arm64-v8a.
Base SHA-256 `6feffcdd58598d9c1111cf47d5e659c0de73d8450081b06754d8197627854bfd`.
Les quatre APK du [XAPK](https://apkpure.net/chatgpt/com.openai.chatgpt/download) ont une signature v3 valide et le même certificat SHA-256
`b24f4bfbb3cf293f938703b9d87027c1102cc36dc4fa206910e08927db40473c`.
Les symboles ci-dessous sont propres à ce build.

## Chemin natif

- Dans `Lonu;->invoke` (ConversationItemView), la valeur transmise au rendu dépend de trois conditions locales, `li41.c`, `uzv.A2 == yit.a` et `uzv.P0 == null`. Les autres usages de ces états ne doivent pas changer.
- Le booléen et l'action optionnelle transitent par `ri0.K → yfh0.p → myo0.f → dwo0.d/e`. Dans `voo0.a`, deux appels à `rxq1.a` les fournissent au composant Compose AssistantQuoteMessageBubble.
- Dans cette bulle, le rôle Assistant et le rendu compatible précèdent le menu. Le libellé par défaut est la ressource 0x7f131854. La ressource 0x7f13011e appartient aux fichiers. L'action personnalisée `u1p0` fournit son propre libellé et sa fonction.
- `ls7` enregistre l'action avec l'icône 0x7f08017b. Le filtre du menu conserve cette entrée en présence de l'action Copier. `b61` délègue à cette action via `es7`, qui récupère le texte de la sélection. `js7` utilise le callback personnalisé ou produit un événement `a8p0(String)`.
- `zbp0.l0` normalise le passage, construit le contexte de type `pfe1.c` (Quote) et appelle `sfe1.h` qui met à jour le brouillon. L'événement standard ne contient pas d'identifiant source explicite. Le traitement du contexte après envoi reste à confirmer sur appareil.

## Compatibilité

[Loki Patches 3.11.0](https://github.com/lokesh-sparrow/loki-patches/blob/v3.11.0/docs/apps/chatgpt.md) déclare cette version. Sa documentation signale des échecs de connexion Google avec une nouvelle signature. Aucun composant de Loki n'est nécessaire ici. Les mécanismes de connexion et de protection restent inchangés.

## Condition modifiée

Dans la sélection standard de la réponse, le premier argument correspond à `conversationId` (champ `jmo0.e`, cinquième champ de la sérialisation `fmo0`). L’identifiant du message figure séparément dans `jmo0.a`. L'événement de citation n'a pas été modifié.

Avant, il fallait un identifiant de conversation **et** un booléen d’éligibilité vrai. Le patch demande un gestionnaire d’événement non nul et au moins un des deux critères précédents. Il garde ainsi une condition positive de l’application quand l’identifiant est absent. Le chemin avec action personnalisée reste prioritaire.

Le filtre structurel combine le marqueur Compose, le prototype, les alias des paramètres, les deux branchements vers la même destination et les trois ressources du menu. Il ne dépend pas du nom obfusqué de la classe. L’édition remplace un test de registre et ajoute une branche sans allouer de registre, de classe ou de tâche à l’exécution.

La vérification du rôle Assistant, le rendu vocal sans actions et le filtre Copier restent natifs. Les autres moteurs de rendu et les vues sans sélection compatible ne sont pas modifiés. Les activités Android PROCESS_TEXT sont toujours découvertes par le menu d’origine. Aucun test direct du nom de modèle ni appel réseau dans la branche modifiée. Les choix en amont du serveur, le rendu réellement utilisé selon le mode et l’exploitation de la citation par le modèle restent inconnus. Le patch ne garantit donc pas que chaque différence entre Work et le chat normal provienne de ce booléen.

## Correctif du menu Valdi dans la version 0.4.53

Sur le S24, le test de la 0.4.52 a montré **Demander à ChatGPT** et **Copier**, sans citation dans le débordement. Cette capture ne suffit pas à identifier le moteur du texte. Il existe cependant une seconde construction du menu qui explique ce résultat et qui échappait entièrement au premier correctif.

Pour le build 2634921, le contenu de message passé par `myo0.f` à `i3p0.a` peut suivre le chemin `gyo0 → iyo0 → juq1.b → gc31.a → bwq1.q → a960.p → i3v0.e → dz00.c → az00 → g510.q → s610.f`. L’implémentation `jur0.f` aboutit à `o610.f`. Les autres implémentations ne sont pas modifiées.

1. `o610.f` prépare une liste à un seul élément `six("ask_chatgpt", …)` avec la ressource 0x7f1301d8 et le gestionnaire `jc0`. La liste et le gestionnaire sont passés à `n510` (champs R1 et f). Valdi reçoit les propriétés `_textSelectionMenuActions` et `_textSelectionMenuActionHandler`. Le menu de sélection Android conserve ses autres commandes.
2. Après l’initialisation de ces deux valeurs, le correctif lit les actions fournies par la composition du message (`i3p0.b`). Il vérifie le contexte `dwo0.c`, le type et le discriminant de la fonction capturée (`q0c`, cas 11), son message et le rôle Assistant. Le premier argument capturé est le gestionnaire de message, également transmis au rendu depuis le registre 88 de `myo0.f`.
3. L’adaptateur ajoute en premier un objet `six` avec la ressource 0x7f131854, puis reprend toutes les entrées existantes. Il ne modifie pas la liste mémorisée par Compose. Pour le nouvel identifiant seulement, il lit `tix.b()` et construit l’événement natif `a8p0(String)` comme `js7`. Les autres identifiants sont délégués au gestionnaire initial, y compris le chemin `jc0 → bvq.m` pour Ask.
4. Si la composition ne fournit pas les actions, le rôle ou le gestionnaire attendu, le menu d’origine reste intact. Aucun gestionnaire global, accès au presse-papiers, service ou temporisateur. Il n’y a pas de lien source synthétique. Le champ de rédaction et la suite du traitement restent du ressort de l’application.

La correspondance utilise le texte `ask_chatgpt`, le prototype, les constructions d’objets, les registres de liste et de fonction, les accès Compose et des signatures de champs et méthodes publics. Les trois jeux de noms R8 sont propres à cette version. Une mise à jour exige une nouvelle vérification. La vue séparée de détail d’entité n’est pas ciblée.

Les tests sur JVM utilisent la classe ajoutée extraite du DEX de sortie, convertie avec dex2jar 2.4. ASM régénère les cadres de pile requis par la JVM pour cette copie de test uniquement. Des doublures remplacent Compose, les événements hôtes et les gestionnaires. Cela vérifie le routage local, sans prouver que le téléphone emprunte ce chemin, que Valdi affiche le bouton ou que le serveur utilise ensuite la citation.
