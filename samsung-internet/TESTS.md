# Samsung Internet · Local Website Blocker 0.2.0

**27 décembre 2026 — collection 0.4.56.** Sur l’APK Samsung Internet 31.0.2.62 fourni, les 316 789 règles sont toutes intégrées et reconnues. Les 16 patchs par défaut de SBrowserX 1.6.5 et le bloqueur s’appliquent en une seule opération. Aucun test interactif Android n’a été réalisé.

## Résultat principal

La 0.4.55 échoue avant l’import du TXT de 5 060 731 octets. L’erreur a été reproduite avec Morphe Desktop en forçant la cible de cette ancienne version. La limite de 1 Mio était suivie de deux contrôles à 50 000 entrées. Le lecteur Samsung est maintenant indépendant de Firefox. Les plafonds et la syntaxe figurent dans le [mode d’emploi](README.md).

Avec la liste réelle, l’index utilise **7,13 Mio de tableaux** contre environ **29,40 Mio** pour les collections Java de l’ancien moteur isolé, soit environ 76 % de moins. La médiane de recherche est identique à 0,851 µs dans les deux cas. Le nouvel index est un peu plus lent en moyenne et au p99 pour cette liste. Le gain porte sur la mémoire, le chargement et la possibilité de créer l’APK.

## Patchage sur le véritable APK

Morphe Desktop 2.9.0, Patcher 2.9.2, JDK 21, Linux x86-64. APK ARM64 original, versionCode 1310262502, minSdk 30, signature v3 vérifiée. SHA-256 de l’APK d’entrée `e19d1cdf552e6c6234e248391e43e211a2e7ef38d8c82a95d4ff4744e0cb2ef1`.

| Règles | Exécution du patch (s) | Patching total CLI (s) | Index compressé dans l’APK (octets) | APK signé (octets) |
| ---: | ---: | ---: | ---: | ---: |
| 1 000 | 0,655 | 11,5 | 6 177 | 268 277 690 |
| 10 000 | 1,790 | 14,7 | 62 791 | 268 335 034 |
| 100 000 | 2,437 | 10,7 | 696 342 | 268 965 818 |
| **316 789** | **3,719** | **16,7** | **3 100 243** | **271 370 170** |
| 500 000 | 3,448 | 14,8 | 3 492 665 | 271 763 386 |
| 1 000 000 | 6,326 | 16,9 | 7 024 483 | 275 294 138 |

Une exécution par taille avec le bloqueur seul. Les temps dépendent de la charge de la machine partagée. Les six mesures ont utilisé un assemblage de test dont les classes, le DEX du patch et l’extension Samsung sont identiques octet pour octet à ceux de la livraison. Le conditionnement final restaure neuf ressources DEX d’autres applications omises dans l’assemblage de test. Vérification des 534 entrées hors remplacement par comparaison binaire. Les 41 patchs sont listés par Morphe.

L’APK témoin avec SBrowserX seul mesure 271 458 788 octets. Avec la collection finale et la liste réelle, il atteint 274 575 973 octets, soit **+3 117 185 octets**. Les modifications de compression et de signature rendent la comparaison directe à l’original de 295 186 263 octets peu informative. Le patchage combiné final a pris 40,6 s dont 2,528 s pour le bloqueur. Signature v2 vérifiée. Morphe --validate émet un diagnostic minSdk également présent avec SBrowserX seul. Il est absent avec le bloqueur seul. Les 17 applications de patchs ont abouti. Le patch distinct de restauration de la page d’accueil reste exclu sur cette version.

Pour comparaison, en 0.4.55 avec cible forcée, les patchages de 1 000 et 10 000 règles prennent 22,6 et 13,3 s. Les APK mesurent 268 269 427 et 268 302 195 octets. Les tailles supérieures dépassent les anciennes limites.

## Comparaison JVM des moteurs

| Règles | Tableaux (Mio) | Anciennes collections (Mio, env.) | Lecture ZIP + CRC (ms) | Ancien chargement (ms) | Nouvelle moyenne (µs) | Ancienne moyenne (µs) |
| ---: | ---: | ---: | ---: | ---: | ---: | ---: |
| 1 000 | 0,025 | 0,096 | 0,149 | 20,60 | 0,437 | 0,575 |
| 10 000 | 0,235 | 0,917 | 1,302 | 16,28 | 0,722 | 1,674 |
| 100 000 | 2,73 | 9,51 | 12,199 | 110,96 | 1,069 | 1,103 |
| **316 789** | **7,13** | **29,40** | **47,485** | **416,41** | **1,863** | **1,622** |
| 500 000 | 12,65 | 46,55 | 37,756 | 321,09 | 4,197 | 1,817 |
| 1 000 000 | 25,29 | 93,09 | 73,076 | 855,18 | 1,482 | 1,811 |

L’ancien moteur est extrait du commit 6d82ab8 et alimenté en blocs normalisés en mémoire. Au-delà de 50 000 règles, seule cette simulation du moteur isolé est possible. L’ancien chargement chronomètre la construction à partir de ces blocs, hors stockage des littéraux DEX. Sa mémoire est estimée par différence de tas après GC. Pour le nouveau moteur, les chiffres correspondent à la somme exacte des longueurs des deux tableaux, hors en-têtes, mémoire native, tampons, JVM et reste du navigateur. La lecture ZIP est la médiane de 11 ouvertures de l’entrée de l’APK sur JVM avec décompression et contrôle. Elle ne mesure pas le démarrage du navigateur. Le maximum de lecture à un million a atteint 443 ms sur l’hôte.

### Latence du nouvel index

| Règles | Médiane (µs) | p95 (µs) | p99 (µs) | Maximum (ms) |
| ---: | ---: | ---: | ---: | ---: |
| 1 000 | 0,290 | 0,420 | 0,581 | 1,97 |
| 10 000 | 0,360 | 0,762 | 1,152 | 9,35 |
| 100 000 | 0,590 | 1,181 | 1,663 | 7,35 |
| **316 789** | **0,851** | **2,044** | **3,476** | **14,08** |
| 500 000 | 0,821 | 1,763 | 10,386 | 32,75 |
| 1 000 000 | 0,741 | 1,472 | 2,023 | 13,35 |

Chaque taille utilise un processus Java 21 avec SerialGC, 512 Mio initiaux et 1 Gio maximum. Après 100 000 vérifications d’échauffement, 200 000 décisions successives sur 16 384 URL prédéfinies alternent 50 % de refus et 50 % d’autorisations. Chaque décision est vérifiée. Seule la ligne 316 789 utilise la liste privée. Les autres listes sont générées avec des domaines, jokers, chemins Reddit et paramètres. Le chronomètre inclut les pauses JVM et les interruptions du système. La pointe à 500 000 est conservée. Ces séries ne permettent pas d’attribuer les maxima au seul filtre.

L’index compact conserve le texte des clés et résout les collisions par comparaison exacte. Le HashSet historique était déjà rapide mais créait de nombreux objets. Un trie inversé à objets n’a pas été mesuré. Les suffixes DNS sont peu nombreux et la table mesurée répond au besoin sans la complexité supplémentaire d’un trie compact. Un cache d’URL a été écarté pour ne conserver aucune trace de navigation, notamment en mode Secret. Chaque APK porte son propre instantané immuable. Les chemins très longs ne provoquent plus un parcours de toutes les règles d’un domaine.

## Vérification fonctionnelle

- 74 assertions JVM, deux modes de casse, UTF-8 et BOM, CRLF, LF, lignes vides, commentaires, doublons, import manuel, IDN, IPv4 et IPv6, port, utilisateur, points finaux, échappements, chemins longs, limites de paramètres, fichier absent, trop gros, mal encodé et index corrompu. 200 000 décisions concurrentes supplémentaires.
- Classes extraites des APK via dexlib2 et dex2jar, vérification JVM -Xverify:all, doublures Android et Knox. Les 316 789 URL du fichier réel et le million d’URL synthétiques ont toutes été refusées, avec puis sans Knox simulé. Le contrôle a été répété sur la liste réelle dans l’APK final avec SBrowserX. La racine Reddit et un subreddit témoin restent autorisés.
- Sur la fixture de 9 règles, 22 cas d’URL dans chaque configuration Knox et deux redirections HTTP 302 locales par configuration. La cible interdite n’a reçu aucune requête, la cible autorisée en a reçu une. Le banc appelle explicitement le filtre pour la redirection. Il ne lance pas Chromium.
- Avant initialisation ou avec un index tronqué, le contrôle refuse HTTP(S). Les schémas internes restent disponibles. Le thread principal n’attend pas la lecture. Les autres threads peuvent attendre 250 ms, puis une première requête légitime peut être refusée. Une erreur de chargement est journalisée sans URL.
- L’extension DEX reste identique à toutes les tailles, 7 540 octets et 67 références de méthodes. Aucune règle dans le code ou les MPP publics. Le module n’ajoute ni client réseau, ni télémétrie, ni journal des URL.

## Ce qui reste à vérifier sur Galaxy

Aucun téléphone ni émulateur Android opérationnel dans cet environnement. Les essais ne couvrent pas le rendu, les performances ART sur S24, le démarrage à froid, les redémarrages de Samsung, le mode Secret, les intents externes, les redirections réelles du moteur, les fuites mémoire sur la durée, la batterie ou les ANR. Les contrôles JVM et DEX ne prouvent pas leur absence. L’interface de Morphe Manager 2.13.0 n’a pas été exécutée.

Sur appareil, utiliser une règle de test sur un domaine neutre et un seul subreddit, puis contrôler la racine, un voisin de nom proche et la cible en mode normal et Secret. Répéter après arrêt forcé, depuis une autre application et via redirection. Vérifier la première page autorisée immédiatement après ouverture. Ne pas diffuser l’APK compilé avec une liste personnelle.
