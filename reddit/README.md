# Patchs Reddit 2026.48.0

Les patchs personnalisés prennent en charge `com.reddit.frontpage` **2026.48.0 (2648001)** dans Nesquik’s patches **0.4.19**. Les trois patchs d’origine conservent aussi la cible **2026.47.0**.

| Patch Morphe | Module |
|---|---|
| Reddit - Local keyword filters | `RedditContentFilter-v2.5.mpp` |
| Reddit: Permanently Hide Posts | `RedditContentFilter-v2.5.mpp` |
| Hide NSFW posts | `reddit-hide-nsfw-1.2.0.mpp` |
| Custom Home & Disable Main Feed | `reddit-custom-home-0.3.0.mpp` |

1. Actualise la source Nesquik’s patches et garde **Morphe Patches 2.4.0** pour Reddit 2026.48.0.
2. Pars de l’APKM original et sélectionne les fonctions souhaitées. Pour **Custom Home**, active aussi un patch officiel qui installe les réglages Morphe, par exemple **Hide navigation buttons**.
3. Pour incorporer une liste, configure les options du filtre avant le patching. Les options acceptent du texte et des fichiers TXT UTF-8, avec une règle par ligne. Réutilise ta clé de signature pour mettre à jour une installation existante.

Les clés de préférences des deux extensions sont conservées. Le masquage NSFW est actif dès que le patch est inclus. L'accueil personnalisé utilise `nightfeeling` comme valeur initiale, modifiable dans ses réglages. L'inclusion d'un patch officiel installe ses options ; elle ne signifie pas que toutes ses options sont activées simultanément dans Reddit.

## Masquage individuel

Active **Reddit: Permanently Hide Posts** sur Reddit 2026.48.0. Le patch dépend de **Reddit - Local keyword filters**. Ouvre les trois points d’une publication et choisis **Masquer définitivement**. La liste privée suit les mises à jour signées avec la même clé tant que les données de l’application sont conservées.

Les options vides dans Manager conservent les listes de mots-clés et de subreddits présentes dans Reddit lorsque le masquage individuel est activé. Tu peux vider ces listes depuis les réglages du filtre dans Reddit.

Dans **Réglages Morphe → Filtres de contenu → Publications masquées**, consulte la liste ou efface un identifiant pour autoriser à nouveau cette publication. L’import ajoute les identifiants du fichier à la liste locale. L’export crée un TXT UTF-8 avec un identifiant `t3_…` par ligne. Reddit peut devoir recharger un fil pour réinclure une publication précédemment filtrée à son chargement.

## Vérification

Les quatre patchs ont été appliqués à l’APKM **2026.48.0** avec Morphe Desktop **2.4.0**, les patchs officiels activés par défaut et la validation des fingerprints. Les tests inspectent les DEX reconstruits et vérifient le filtrage par identifiant, la coexistence des filtres et la lecture du format TXT.

Sur Android 35 émulé, un test ART sur des publications de test a vérifié la ligne native et son icône, le filtrage d’un seul des deux posts de même titre dans un fil déjà chargé, la déduplication et la persistance après relance du processus avec les préférences Android. Le parcours visuel depuis les trois points, les écrans de Reddit et la vérification de Morphe Manager sur téléphone restent à valider.

Le [rapport de la version 2026.47.0](RAPPORT.md) décrit le portage précédent.

## Sources et reproduction

Linux x86_64, Python 3 et accès Internet aux dépendances officielles :

```sh
python3 fetch-tools.py
python3 build.py
python3 run-tests.py
python3 integration.py /chemin/reddit-original-2026.48.0.apkm
```

`TOOLS_DIR` peut désigner un dossier d'outils déjà installé. `toolchain.json` fixe toutes les URL et empreintes SHA-256. La vérification d'intégration produit un APK **non signé**, réservé à l'analyse. Les livrables à importer dans Morphe sont les `.mpp`.

Le code source, les stubs explicitement utilisés à la compilation, les tests, les licences, les résultats et les outils d'analyse sont inclus. Les APK propriétaires et les volumineuses dépendances ne sont pas redistribués.

La carte de correspondance des types de l'analyse est disponible dans `analysis/type-map-39-to-47.json.gz`. Pour lire le JSON, utiliser `gzip -dc analysis/type-map-39-to-47.json.gz`.
