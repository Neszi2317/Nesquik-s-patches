# YouTube Playlist Search & Date Filter

Version du module **0.2.8**, incluse dans **Nesquik’s patches 0.4.32**.

## Installation

1. Dans Morphe Manager, mets à jour la source « Nesquik’s patches ». Son [catalogue](https://raw.githubusercontent.com/Neszi2317/Nesquik-s-patches/refs/heads/main/patches-bundle.json) distribue le bundle de la collection.
2. Sélectionne **Playlist search** dans Morphe Patches et la variante correspondante dans la source Nesquik. Pour une installation sans root, sélectionne également le support GmsCore selon ton installation habituelle.
3. Sur **21.30.216**, utilise **YouTube: Playlist Search & Date Filter** avec [Morphe 2.4.0-dev.9](https://github.com/MorpheApp/morphe-patches/releases/tag/v2.4.0-dev.9). Sur **21.47.483**, utilise **YouTube: Playlist Search & Date Filter (21.47.483)** avec [Morphe 2.5.0](https://github.com/MorpheApp/morphe-patches/releases/tag/v2.5.0), [Morphe 2.5.0-dev.11](https://github.com/MorpheApp/morphe-patches/releases/tag/v2.5.0-dev.11) ou [Morphe 2.4.0-dev.12](https://github.com/MorpheApp/morphe-patches/releases/tag/v2.4.0-dev.12).
4. Sur **21.49.124**, utilise **YouTube: Playlist Search & Date Filter (21.49.124)** avec [Morphe Patches 2.6.0-dev.2](https://github.com/MorpheApp/morphe-patches/releases/tag/v2.6.0-dev.2). Active les versions expérimentales dans les réglages des sources si 21.49.124 n’apparaît pas.
5. Sur **21.49.128**, active les versions expérimentales et utilise **YouTube: Playlist Search & Date Filter (21.49.128)** avec [Morphe Patches 2.7.0-dev.1](https://github.com/MorpheApp/morphe-patches/releases/tag/v2.7.0-dev.1) ou [Morphe Patches 2.6.0-dev.12](https://github.com/MorpheApp/morphe-patches/releases/tag/v2.6.0-dev.12). Pour 2.7.0-dev.1, le test utilise Morphe Desktop 2.7.1-dev.5. La version 2.6.3 échoue dans ExperimentalAppNoticePatch sur cet APK.
6. Sur **21.50.522**, sélectionne **Playlist search** (Morphe Patches **2.7.0-dev.5**) et **YouTube: Playlist Search & Date Filter (21.50.522)** (Nesquik’s patches **0.4.40**). Les versions expérimentales doivent être affichées. Testé avec l’APK 21.50.522 code 1561322576 ; le fonctionnement sur compte réel reste à vérifier.
6. Ouvre une playlist et touche sa loupe Morphe dans la barre d’actions. Dans **Rechercher dans la playlist**, saisis un texte, une date ou les deux, puis touche **Rechercher**.
7. Pour retrouver la recherche textuelle habituelle, ouvre la même boîte de dialogue, touche **Effacer les dates**, puis **Rechercher**. **Annuler** abandonne les changements de la boîte de dialogue.

## Dates d’ajout pour « À regarder plus tard »

1. [Demande un export Google Takeout](https://takeout.google.com/) depuis le compte de ta playlist. Dans **YouTube et YouTube Music**, sélectionne **Playlists**.
2. Dans le ZIP, ouvre le dossier des playlists et extrais `Vidéos de Watch later.csv` en français, ou `Watch later-videos.csv` en anglais. Fais l’export près de la date d’import. Si tu retires et réajoutes une vidéo entre les deux, le CSV identifie la vidéo sans identifier la nouvelle entrée.
3. Dans YouTube patché, ouvre **À regarder plus tard**, puis sa loupe. Dans **Filtrer par période**, choisis **Date d’ajout** et **Importer le CSV Takeout**. Sélectionne le fichier de ce même compte.
4. Le message « dates Takeout enregistrées sur ce téléphone » confirme l’enregistrement local. L’import aboutit sans charger la playlist. Au moment de la recherche, le patch associe les dates aux entrées des pages reçues de YouTube. Les nouveaux ajouts confirmés sur ce téléphone sont enregistrés automatiquement, que tu utilises le menu natif ou le raccourci Morphe **Save to Watch later**.

Le patch utilise le jour correspondant à ton fuseau lors de la recherche. Après le premier rapprochement avec un identifiant d’entrée, une date importée ne s’applique qu’à cette entrée. Un nouvel ajout confirmé a priorité sur le CSV. Les entrées pour lesquelles aucune date n’a pu être vérifiée apparaissent dans le compteur des dates inconnues. Un nouvel export remplace les dates Takeout du profil courant et conserve les ajouts confirmés. Les imports sont associés à la chaîne lorsque YouTube fournit son identifiant. Pour les comptes sans identifiant exposé, le patch utilise le dernier CSV importé sur l’appareil dans ce cas. Utilise l’export de la chaîne ouverte dans YouTube. Les données restent dans le stockage local de l’application.

## Comportement

Le texte et les dates sont indépendants. Avec deux dates, les deux jours limites sont inclus. Avec une seule date, le filtre commence ou se termine ce jour-là. Si les dates sont inversées, le dialogue affiche l’erreur et bloque la recherche. La période appliquée est retenue par playlist tant que l’activité YouTube reste en mémoire.

La recherche conserve l’ordre et les doublons de la playlist. Le mode période affiche les correspondances au fil des pages et garde des boutons **Précédent** et **Suivant** lorsque plus de 60 résultats correspondent. Les résultats gardent la lecture dans la playlist d’origine.

Le mode publication utilise le jour civil de publication fourni explicitement par YouTube. Les entrées sans date disponible apparaissent dans le compteur **dates inconnues** et les entrées illisibles dans un compteur distinct. Les résultats ne contiennent que les correspondances confirmées. YouTube peut omettre certaines vidéos indisponibles du listing. Si une continuation échoue, la feuille signale la couverture partielle et conserve les correspondances déjà trouvées.

## Intégration et attribution

Le patch officiel est livré dans [Morphe 2.4.0-dev.9](https://github.com/MorpheApp/morphe-patches/tree/94c14a4f) avec le code du [PR 5200](https://github.com/MorpheApp/morphe-patches/pull/5200). L’original ajoute la loupe au menu d’une page playlist, suit le browse ID et ouvre `SearchDialog`, partagé avec la recherche dans les chaînes et les commentaires. Son moteur parcourt les continuations avec la requête de playlist du compte actif, recherche chaque mot dans le titre ou la chaîne et affiche la feuille `SearchResultsSheet`. La recherche officielle conserve ses listes complètes cinq minutes en mémoire.

L’extension ouvre le dialogue arrondi avec les contrôles de date et conserve le thème de Morphe. Sur YouTube 21.47.483, 21.49.124, 21.49.128 et 21.50.522, la loupe de la playlist reste dans la barre d’actions quand l’espace est réduit, y compris si YouTube omet sa loupe de recherche générale. Le mode texte seul rappelle le callback officiel avec son cache et ses propres résultats. Le mode date réutilise la pagination, la comparaison textuelle, le modèle vidéo et le rendu Morphe. Le moteur date consulte d’abord le texte et réutilise les dates exactes pendant 24 heures en mémoire. Il demande les autres dates à YouTube hors du thread principal, au maximum quatre requêtes en parallèle. Un code 429 ou 503 déclenche une pause de deux minutes. Une longue recherche à froid peut prendre plusieurs minutes. La pagination de playlist réutilise le compte courant lorsqu’il est disponible. La requête complémentaire de date ne transmet pas les en-têtes du compte ni le texte de recherche.

Le code adapté est distribué sous GPLv3. Les avis et l’origine du code sont conservés dans [LICENSE](LICENSE) et [NOTICE](NOTICE).

## Compilation reproductible

Depuis la racine du dépôt avec un JDK 21 dans le PATH.

```sh
python3 tools/fetch-toolchain.py .toolchain
youtube/playlist-date-filter/build.sh .toolchain dist/YouTube-Playlist-Search-Date-Filter-0.2.5.mpp
youtube/playlist-date-filter/tests/host.sh .toolchain
tools/build-collection.sh 0.4.7 .toolchain
```

Le build du module génère des références de compilation depuis le MPP officiel épinglé. Le runtime officiel vient de la source Morphe sélectionnée lors du patching. Le catalogue de la collection utilise le workflow de publication habituel.
