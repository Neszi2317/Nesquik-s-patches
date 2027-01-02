# Nesquik's patches

Collection personnelle de patchs Morphe pour **ChatGPT**, **X**, **Reddit**, **YouTube**, **Firefox**, **Samsung Internet**, **Discord** et **Digital Detox**. Le bundle unique affiche les patchs de l'application et de la version sélectionnées dans Morphe.

## Compatibilité

| Application | Patchs | Versions déclarées |
| --- | --- | --- |
| ChatGPT | [Universal Add to Chat](chatgpt/) · citation native sur les réponses compatibles, expérimental, connexion Google à vérifier | 1.2026.349 |
| ChatGPT | [Liquid Glass](chatgpt/glass/) · lentille tactile, saisie et commandes Dots, expérimental | 1.2026.349 ARM64 (2634921), Android 13+ |
| Digital Detox | [Native Cross-Device Sync](digital-detox/) · choix entre cet appareil et les deux appareils associés, sans application supplémentaire | 11.44 (597) |
| X | Filtre avancé de mots-clés, masquage des posts sensibles, avatars et bannières, Anonymous Names, flou des médias, masquage permanent par identifiant | 12.43.0-prod.01, 12.53.0-prod.01 et 12.54.3-prod.01 |
| X | [Liquid Glass](x/LIQUID-GLASS.md) · barre flottante, shader Morphe et loupe chromatique à l’appui (expérimental, 0.4.51) | 12.53.0-prod.01 / 12.54.3-prod.01 avec Piko 3.14.0-dev.1 |
| X | Filtre global par mots-clés, masquage des posts sensibles et flou des médias (bouton B indépendant de Grok) | 12.53.0-prod.01 / 12.54.3-prod.01 avec Piko 3.14.0-dev.1 |
| Reddit | Filtres locaux, masquage NSFW, accueil personnalisé, masquage individuel persistant | 2026.47.0, 2026.48.0 (masquage individuel sur 2026.48.0) |
| YouTube | [Visual Segment Blocker](youtube/visual-segment-blocker/) · cache tactile, écran noir avec audio ou saut par passage (expérimental) | 21.49.124, 21.49.128 |
| YouTube | Ask Native Action Bar 0.8.6 | 21.20.405, 21.30.216, 21.42.241, 21.44.528, 21.47.483 |
| YouTube | [Ask Flyout Menu – Shorts Support](youtube/ask-flyout-shorts/), expérimental | 21.30.216, 21.46.522, 21.47.483, 21.49.128 |
| YouTube | Bouton Gemini dans la description, expérimental | 21.30.216 |
| YouTube | Recherche dans les playlists, expérimentale | 21.16.256 |
| YouTube | [Playlist Search & Date Filter](youtube/playlist-date-filter), dont date d’ajout pour « À regarder plus tard » | 21.30.216, 21.47.483, 21.49.124, 21.49.128, 21.50.522 |
| YouTube | [Traduction automatique des sous-titres 0.4.0](youtube/auto-translated-captions/) | 21.16.256 et 21.46.522 testées par patching |
| YouTube | Sous-titres arrondis | 21.20.405, 21.44.528, 21.45.82, 21.46.522, 21.47.483, 21.49.124, 21.49.128 |
| Samsung Internet | [Local Website Blocker](samsung-internet/) | 31.0.2.62 avec SBrowserX 1.6.5 · 31.0.2.41 conservée |
| Samsung Internet | [Restore Original Samsung Homepage](samsung-internet/homepage/) | 31.0.2.41 avec SBrowserX 1.4.1 à 1.4.8 |
| Firefox | [Blocage local de sites 0.1.3](firefox/) | 159.0, 160.0, 160.0.1 |
| Discord | [Masquage des utilisateurs bloqués ou ignorés](discord/) | 357.17 - Stable, 355.10 - Stable |

La version expérimentale de Gemini dans la description restaure un bouton déjà reçu par YouTube pour la même vidéo et la même configuration d'écran. Voir les limites dans [la documentation du patch](youtube/native-ask/description/README_FR.md).

## Patch X indépendant

[Permanently Hide Posts 0.1.3](Piko-NewX/Permanently-Hide-Posts/) ajoute « Masquer définitivement ce post » au menu ⋮. Sur X 12.53.0-prod.01, actualise Nesquik’s patches en **0.4.51** et Piko en **3.13.0-dev.3** ; sur X 12.43.0-prod.01, conserve **Piko 3.12.0-dev.6**. Coche **NewX: Permanently Hide Posts** et **NewX: Filter posts by keyword**. **Browse tweet object** est facultatif. Si tu utilisais le MPP local, désactive sa source séparée avant de repatcher.

## Importer dans Morphe

Dans **Sources → + → Remote**, ajouter [l’URL du catalogue](https://raw.githubusercontent.com/Neszi2317/Nesquik-s-patches/refs/heads/main/patches-bundle.json). Tu peux aussi [télécharger le MPP depuis la dernière release](https://github.com/Neszi2317/Nesquik-s-patches/releases/latest) et l’ajouter depuis ton appareil.

- **Résumé des Shorts**. Dans Nesquik’s patches **0.4.34**, coche **Ask Flyout Menu – Shorts Support** avec le patch officiel **Ask flyout menu**. Après installation, active l’option Ask dans les paramètres Morphe, rubrique **Flux**.
- **Bouton Ask sous le lecteur sur YouTube 21.47.483**. Dans Nesquik’s patches **0.4.20**, coche **ZZ Ask native action button** avec **Ask flyout menu** de Morphe. Le patching a été vérifié avec Morphe Patches **2.5.0-dev.11** et **2.5.0-dev.5**.
- **YouTube 21.30.216**. Pour le filtre par période, sélectionne **Playlist search** dans Morphe 2.4.0-dev.9 et **YouTube: Playlist Search & Date Filter** dans Nesquik’s patches. Les deux utilisent la même loupe et la même boîte de dialogue.
- **YouTube 21.47.483**. Coche **Playlist search** dans Morphe Patches et **YouTube: Playlist Search & Date Filter (21.47.483)** dans Nesquik’s patches **0.4.24**. La loupe reste dans la barre des playlists sur les écrans compacts.
- **Masquer ou passer des passages**. Dans **Nesquik’s patches 0.4.38**, coche **Visual Segment Blocker** avec **Save to Watch later** et **Seekbar** de Morphe Patches (2.6.0-dev.2 ou dev.7 pour 21.49.124, 2.6.0-dev.12, 2.7.0-dev.1 ou dev.3 pour 21.49.128). Dans **⋮ → Masquer des passages**, colle les horaires, choisis **Masquer (M)** ou **Passer (S)** et enregistre. Pour un cache partiel, touche **Personnaliser les passages → Zone**, trace ton rectangle, puis valide et enregistre. Sur la barre de progression, le marron indique un masque et le violet un saut. [Exemples et limites](youtube/visual-segment-blocker/).
- **YouTube 21.50.524 (standard)**. Affiche les versions expérimentales et coche **YouTube: Playlist Search & Date Filter (21.50.524)** dans **Nesquik’s patches 0.4.44** et **Playlist search** dans **Morphe Patches 2.7.0-dev.9** sur téléphone et tablette. Sur la tablette, coche aussi **Rounded YouTube Captions (21.50.524)**. Ne sélectionne pas les variantes SECONDARY ou EXTENDED.
- **YouTube 21.50.523**. Active les versions expérimentales et coche **Rounded YouTube Captions (21.50.523)** et **YouTube: Playlist Search & Date Filter (21.50.523)** dans **Nesquik’s patches 0.4.42**. Pour le filtre, coche aussi **Playlist search** (Morphe Patches **2.7.0-dev.6**).
- **YouTube 21.50.522**. Active les versions expérimentales et coche **Rounded YouTube Captions (21.50.522)** dans **Nesquik’s patches 0.4.41** pour le fond arrondi et le texte centré. Pour la recherche en playlist, coche aussi **Playlist search** (Morphe Patches **2.7.0-dev.5**) et **YouTube: Playlist Search & Date Filter (21.50.522)** (Nesquik’s patches).
- **YouTube 21.49.128**. Active les versions expérimentales. Dans **Nesquik’s patches 0.4.32**, coche **Rounded YouTube Captions (21.49.128)** pour le fond arrondi et le texte centré. Pour la recherche en playlist, coche **Playlist search** dans Morphe Patches **2.7.0-dev.1 ou 2.6.0-dev.12** et **YouTube: Playlist Search & Date Filter (21.49.128)** dans **0.4.32**. La loupe ouvre le filtre. La touche de recherche du clavier lance la même recherche que le bouton.
- **YouTube 21.49.124**. Avec Nesquik’s patches **0.4.24**, coche **Rounded YouTube Captions (21.49.124)** et **YouTube: Playlist Search & Date Filter (21.49.124)**. Pour la recherche en playlist, coche aussi **Playlist search** dans Morphe Patches **2.6.0-dev.2**. Active les versions expérimentales dans les réglages des sources si 21.49.124 n’apparaît pas. [Instructions pour le filtre et les dates d’ajout](youtube/playlist-date-filter/).

- **X 12.54.3**. Actualise Nesquik en **0.4.60** et Piko en **3.14.0-dev.1**. Le pont détecte la nouvelle signature du filtre de timeline et conserve le paramètre de type. Les sept patchs X sont portés ; rendu et démarrage sur téléphone à confirmer.
- **X**. Ajoute la source officielle **Piko 3.13.0-dev.3** pour X 12.53 ou **Piko 3.12.0-dev.6** pour X 12.43 et le bundle **Nesquik's patches**. Dans le même patching, sélectionne le patch officiel **NewX: Filter posts by keyword**, puis les patchs Nesquik souhaités. Leurs réglages apparaissent sous **Piko → Contenu** sur l'APK généré. Tu peux laisser la liste officielle vide et remplir le filtre avancé. Pour reproduire la configuration testée, laisse **NewX: Show sensitive media** décoché.
- **Reddit**. Garde la source officielle Morphe et sélectionne au moins un patch qui installe ses réglages, par exemple **Hide navigation buttons**, avec les patchs personnalisés. Sur **2026.48.0**, utilise **Morphe Patches 2.4.0**. Le bundle **0.4.19** ajoute **Reddit: Permanently Hide Posts**, disponible avec le moteur du filtre local. Le menu d’une publication propose **Masquer définitivement** et les réglages **Filtres de contenu → Publications masquées** donnent accès à la liste locale.
- **YouTube**. Sur **21.30.216**, les deux patchs Ask/Gemini ont été appliqués avec **Ask flyout menu** et **Hide video action buttons** de Morphe Patches **2.1.0-dev.8**. Sur **21.46.522**, la traduction et la variante correspondante des sous-titres arrondis ont été appliquées ensemble.
- **Samsung Internet 31.0.2.62**. Dans la collection 0.4.56, coche **Samsung Internet - Local Website Blocker** et sélectionne ton TXT UTF-8 local (32 Mio maximum). Voir les [mesures et limites](samsung-internet/TESTS.md).
- **Samsung Internet 31.0.2.41**. Dans le même patching, garde **SBrowserX Settings, Extensions & Privacy Core** de SBrowserX **1.4.1 à 1.4.8** et coche **Restore Original Samsung Homepage** dans Nesquik’s patches **0.4.23**. Les choix apparaissent dans **Paramètres → Page d’accueil**.
- **Firefox**. Configure la liste des sites à bloquer dans les options de **Firefox - Local Website Blocker** avant de lancer le patching. Sur Firefox 160.0.1, utilise la préversion Heval 3.1.0-dev.1 pour combiner les deux sources.
- **Discord 357.17 - Stable (357017)**. Sélectionne **Hide blocked or ignored users**. Bettercord 0.0.13 peut être chargé comme deuxième source. Discord 355.10 reste pris en charge avec Bettercord 0.0.12. Les réglages du filtre se trouvent dans **Paramètres → Nesquik → Comptes masqués**. [Compatibilité et tests](discord/).

Les sept patchs X sont sélectionnables individuellement. Leur code JVM est chargé par la source Nesquik. Cette source ajoute ses entrées au registre de l'APK généré par Piko et réutilise son mécanisme de filtrage. La version de Piko indiquée est celle vérifiée pour ce portage.

## Développement et publication

| Dossier | Contenu |
| --- | --- |
| [x/](x/) | Le portage X, ses extensions et le pont de réglages Piko |
| [digital-detox/](digital-detox/) | Synchronisation native entre deux appareils, configuration et tests |
| [reddit/](reddit/) | Les patchs Reddit et leurs scripts de construction |
| [youtube/](youtube/) | Ask Native, Gemini dans la description, recherche dans les playlists, traduction et fonds arrondis des sous-titres |
| [firefox/](firefox/) et [discord/](discord/) | Compatibilité et configuration des patchs |
| [releases/](releases/) | Les dix MPP de référence utilisés pour assembler le bundle avec les patchs X |
| [tools/](tools/) | La compilation du bundle et les dépendances épinglées |
| [verification/](verification/) | Rapports Morphe et contrôle des réglages X dans l'APK |

Avec Java 21 et Python 3.11+ :

```sh
python3 tools/fetch-toolchain.py .toolchain
tools/build-collection.sh 0.4.2 .toolchain
```

Le workflow GitHub **Release Morphe bundle** publie le MPP et actualise `patches-bundle.json` quand un nouveau bundle versionné est ajouté dans `bundles/`. Le lancement manuel reconstruit le bundle pour la version demandée.

## In-App Media Blur dans la version 0.4.2

Actualise la source, sélectionne **NewX: In-App Media Blur**, puis appuie sur le bouton Flou à la place de Grok dans le détail de la publication. Le rendu des médias dans les réponses suit désormais l’état du bouton sur les deux chemins d’affichage pris en charge. [Détails et vérifications](x/README.md)

## Vérifications de la première version

- **X 12.43.0**. 51 patchs appliqués, dont les cinq personnalisés et 46 officiels, en chargeant Piko et Nesquik comme deux sources.
- **Reddit 2026.47.0**. Les trois patchs personnalisés ont été appliqués avec les patchs officiels. Les réglages d'accueil et de filtrage utilisent Morphe Settings.
- **YouTube 21.30.216**. Ask Native et Gemini Description ont été appliqués ensemble avec les deux patchs officiels sélectionnés. La recherche dans les playlists conserve sa cible historique 21.16.256 et a été vérifiée au chargement du catalogue commun.

## Vérifications de la version 0.2.0

- **Firefox 159.0**. Le patch a intégré deux règles d’un fichier TXT et Morphe a signé l’APK. [Rapport Firefox](verification/firefox-0.2.0.json).
- **Discord 351.11 - Stable**. Les réglages Venus et le patch Hide Users ont été appliqués ensemble. [Rapport Discord](verification/discord-0.2.0.json).
- **YouTube 21.46.522**. La traduction automatique et les sous-titres arrondis ont été appliqués ensemble. Les trois autres variantes de sous-titres arrondis figurent au catalogue. [Rapport YouTube](verification/youtube-0.2.0.json).

Les rapports concernent le patching et l'inspection statique des APK. Les tests d'utilisation sur Android restent à faire.

Consulter les licences dans les dossiers de chaque patch et les manifestes des composants dans `META-INF/notices/` du MPP. Le blocage Firefox déclare la MPL-2.0.
