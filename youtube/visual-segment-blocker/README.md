# Visual Segment Blocker 0.1.1

Extension expérimentale de Nesquik’s patches 0.4.27 pour **YouTube Android 21.49.124**. Le masque noir couvre le rendu vidéo. Le son, la vitesse, la lecture et les commandes restent sous le contrôle de YouTube.

## Utilisation

1. Dans Morphe Manager, actualise la source Nesquik’s patches et active les versions expérimentales si nécessaire.
2. Sélectionne **Visual Segment Blocker**. Dans Morphe Patches 2.6.0-dev.2 ou 2.6.0-dev.7, garde **Save to Watch later** et **Seekbar**. Le premier installe les points d’accès communs du menu et du flux, le second ceux des aperçus. SponsorBlock est facultatif.
3. Depuis une fiche, ouvre **⋮ → Masquer des passages** (œil barré). Vérifie l’identifiant affiché, colle la liste et appuie sur **Enregistrer**. La vidéo peut rester fermée.
4. Dans le menu des réglages du lecteur, la même commande cible la vidéo ouverte. **Début** et **Fin** lisent la position au moment de chaque appui. Tu peux aussi ajouter une plage à la main. Après modification, enregistre la liste. Une liste vide supprime la fiche.
5. Ouvre **Paramètres → Morphe → Vidéo → Visual Segment Blocker** pour consulter les identifiants et les compteurs, régler la marge, activer ou désactiver le masque, copier la sauvegarde ou la restaurer. Valide les réglages avec **Appliquer** avant de quitter cet écran.

## Interface

La fenêtre suit le thème de YouTube, même si Android utilise l’autre thème. **Ajouter** ouvre la saisie manuelle et **Copier** reprend le texte du champ. La section **Position actuelle** apparaît seulement si la vidéo est chargée dans le lecteur. Les boutons de validation restent séparés de la liste défilante. Si une sélection minimale de patchs omet **Vidéo**, cherche le réglage dans **Lecteur**, puis à la racine de Morphe.

Rendus de test Android 14 avec un identifiant fictif et les couleurs noir et blanc de Morphe simulées.

| Thème sombre | Thème clair |
| --- | --- |
| <img src="tests/reports/eye-dark.png" width="32" alt="Œil barré blanc"> | <img src="tests/reports/eye-light.png" width="32" alt="Œil barré noir"> |
| <img src="tests/reports/editor-dark.png" width="324" alt="Éditeur sombre"> | <img src="tests/reports/editor-light.png" width="324" alt="Éditeur clair"> |

## Texte et sauvegarde

Une plage par ligne, début inclus et fin exclue. Les temps utilisent la position vidéo. Les plages adjacentes et celles qui se chevauchent sont réunies. Une ligne invalide empêche l’enregistrement de toute la liste.

```text
00:15 - 00:28
01:32 - 01:45
04:10 - 05:23
12:05 - 13:42
01:20:00.500 --> 01:20:03.250
```

Les secondes ont deux chiffres, de 00 à 59. Les fractions facultatives acceptent de un à trois chiffres, avec point ou virgule. Les séparateurs acceptés sont `-`, `–`, `—`, `→` et `-->`. La marge vaut **250 ms** de chaque côté par défaut et se règle entre 0 et 10 000 ms. Elle ne modifie pas les horaires exportés.

Les données sont privées à l’installation. Le module ne fait aucun appel réseau. Les autres patchs et YouTube conservent leurs propres comportements. L’export copie le JSON dans le presse-papiers Android. Conserve-le dans un fichier avant de désinstaller l’application. La restauration remplace les réglages et toutes les listes après validation. Limites de 200 000 caractères par liste et de 500 000 pour la sauvegarde.

```json
{
  "version": 1,
  "enabled": true,
  "marginMs": 250,
  "videos": {
    "A1234567890": "00:00 - 00:08\n01:32 - 01:45"
  }
}
```

## Fonctionnement et limites

- Le menu réutilise le constructeur de lignes de Morphe utilisé par « Signaler une chaîne IA ». La sélection est capturée avant fermeture. La ligne est omise si Morphe ne fournit pas un identifiant exploitable. Les fiches de l’accueil, des abonnements, des résultats, des playlists, de l’historique et des recommandations dépendent des formats envoyés par YouTube. Leur disponibilité n’est pas garantie pour chaque compte.
- Le module se branche sur AddOnApi et VideoInformation, sans dépendance au code de SponsorBlock. Il utilise les événements de lecture et programme une vérification à la prochaine borne selon la vitesse. Un saut signalé vers une zone masquée arme le noir avant la mise à jour de la position. La fin est vérifiée sur l’horloge locale. L’écran peut rester noir pendant le chargement si l’identité ou la position est encore inconnue.
- Le masque est un dessin opaque sur la vue de rendu interne de PlayerView. Il suit ses dimensions et ne reçoit pas les gestes. Le lecteur réduit et le PiP ne sont couverts que si Android conserve cette vue. Un changement de surface, une reprise ou un retard du fil graphique peuvent laisser passer des images. **Aucune garantie image par image**, même à 00:00. Pour un passage sensible, conserve une marge et utilise le lecteur standard.
- Dès qu’une liste est active, le module demande à Morphe de suspendre **tous les aperçus automatiques du flux**. Leur lecteur séparé ne fournit pas d’identifiant fiable pour chaque image. Cette demande est retirée quand le masque est désactivé ou quand la dernière liste est supprimée. Le réglage permanent de YouTube reste intact. Si des aperçus passent encore, désactive « Lecture dans les flux » dans YouTube.
- Pour toute la durée d’une vidéo enregistrée, les points d’accès de Seekbar bloquent les grandes prévisualisations, les bitmaps des petites vignettes Morphe et le geste de recherche précise. Les vignettes fixes, les interfaces expérimentales, les Shorts dans leur lecteur dédié, les autres appareils et le Cast restent hors garantie. Aucun marqueur supplémentaire n’est dessiné sur la barre.
- La compatibilité déclarée reste limitée à l’APK testé. Les versions Morphe 2.6.0-dev.8 à dev.10 ciblent 21.49.127 ou sa variante secondaire. Ne force pas leur utilisation sur 21.49.124.

[Tests et compilation](TESTS.md)
