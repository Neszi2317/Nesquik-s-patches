# Visual Segment Blocker 0.2.2

Dans **Nesquik’s patches 0.4.36**, chaque plage peut soit masquer l’image en gardant le son, soit avancer la lecture jusqu’à la fin du passage. Les listes sont locales et SponsorBlock reste facultatif.

## Installation

Dans Morphe Manager, actualise la source Nesquik’s patches. Sélectionne **Visual Segment Blocker** et garde **Save to Watch later** et **Seekbar** dans Morphe Patches pour les menus et les aperçus.

| YouTube Android | Morphe Patches testé |
| --- | --- |
| 21.49.124 | 2.6.0-dev.2 ou 2.6.0-dev.7 |
| 21.49.128 | 2.6.0-dev.12 ou 2.7.0-dev.1 |

## Choisir une action

1. Sur une fiche vidéo, ouvre **⋮ → Masquer des passages**. Vérifie l’identifiant affiché et colle les horaires. La vidéo peut rester fermée.
2. Choisis l’action des lignes sans lettre. **Masquer (M)** garde le son et noircit l’image. **Passer (S)** saute l’image et le son. Chaque ouverture commence sur **Masquer** pour les lignes sans indication.
3. Déplie **Personnaliser les passages**. Chaque bouton à droite indique l’action actuelle. Touche-le pour basculer entre les deux. **Tout masquer** et **Tout passer** réécrivent toutes les lignes de cette vidéo, y compris les exceptions. Tu peux ensuite modifier les exceptions une par une. La liste présente huit lignes par page.
4. Appuie sur **Enregistrer**. Une liste vide supprime la fiche. Une ligne invalide empêche la sauvegarde et signale son numéro.
5. Le même menu dans le lecteur cible la vidéo en cours. **Début** et **Fin** lisent la position au moment de chaque appui. **Ajouter** ouvre la saisie manuelle. **Copier** reprend les horaires avec leurs lettres, même quand les lignes collées n’en avaient pas.

## Exemple

```text
00:15 - 00:28 M
01:32 - 01:45 S
04:10 - 05:23
01:20:00.500 --> 01:20:03.250 s
```

La première plage conserve le son. La deuxième passe directement à 01:45. La troisième suit le choix par défaut et la dernière déclenche un saut. Les lettres minuscules sont acceptées. Pour chaque action, les plages adjacentes ou qui se chevauchent fusionnent à l’enregistrement. Si un saut de 00:12 à 00:15 se trouve dans un masque de 00:10 à 00:20, la lecture avance à 00:15 et l’écran reste noir jusqu’à 00:20, plus la marge visuelle.

## Repères sur la barre de progression

Les passages enregistrés apparaissent automatiquement dans le lecteur standard quand le module est actif. Les pastilles de l’éditeur reprennent les mêmes couleurs.

- 🟤 **Masquer (M)** garde le son pendant l’écran noir.
- 🟣 **Passer (S)** avance jusqu’à la fin du passage. Si les deux plages se chevauchent, la partie commune apparaît en violet.

![Exemple de masque marron traversé par un saut violet, puis de saut suivi d’un masque](tests/reports/markers.png)

*Rendu du module sur une barre simulée sous Android 14.* Les couleurs indiquent les horaires enregistrés, indépendamment de la marge de sécurité et du résultat effectif d’un saut. Chaque plage visible occupe au moins un pixel.

En portrait et en plein écran, la couleur remplit la hauteur de la piste native. Quand une plage personnelle chevauche SponsorBlock, sa couleur a priorité seulement sur la partie commune. Le curseur est dessiné en dernier. Les repères ne s’affichent pas en direct ou si la durée est inconnue. Les lecteurs qui utilisent une autre barre ou qui omettent le dessin du curseur peuvent aussi les omettre.

## Interface et réglages

Dans **Paramètres → Morphe → Vidéo → Visual Segment Blocker**, tu peux désactiver les deux actions, régler la marge, revoir les vidéos et gérer la sauvegarde JSON. Valide les réglages avec **Appliquer**. En l’absence de la rubrique Vidéo, cherche le réglage sous **Lecteur**, puis à la racine de Morphe.

Rendus de test Android 14 avec un identifiant fictif et les couleurs noir et blanc de Morphe simulées.

| Thème sombre | Thème clair |
| --- | --- |
| <img src="tests/reports/eye-dark.png" width="32" alt="Œil barré blanc"> | <img src="tests/reports/eye-light.png" width="32" alt="Œil barré noir"> |
| <img src="tests/reports/editor-dark.png" width="324" alt="Éditeur sombre"> | <img src="tests/reports/editor-light.png" width="324" alt="Éditeur clair"> |
| <img src="tests/reports/actions-dark.png" width="324" alt="Liste mixte sombre"> | <img src="tests/reports/actions-light.png" width="324" alt="Liste mixte claire"> |

## Texte et sauvegarde

Une plage par ligne, début inclus et fin exclue. Les secondes ont deux chiffres, de 00 à 59. Les fractions facultatives acceptent de un à trois chiffres, avec point ou virgule. Les séparateurs acceptés sont `-`, `–`, `—`, `→` et `-->`. La marge vaut **250 ms** de chaque côté par défaut et se règle entre 0 et 10 000 ms. Elle protège l’image et ne rallonge aucun saut. Les temps exportés restent inchangés.

Les anciennes sauvegardes JSON v1 et les listes déjà présentes restent en mode masquage. Le module enregistre les actions dans la version 2 du format, avec la même clé de stockage. Exporte une copie avant de revenir à une ancienne version du patch, qui ne sait pas lire la v2.

Les données sont privées à l’installation. Le module ne fait aucun appel réseau. Les autres patchs et YouTube conservent leurs propres comportements. L’export copie le JSON dans le presse-papiers Android. Conserve-le dans un fichier avant de désinstaller l’application. La restauration remplace les réglages et toutes les listes après validation. Limites de 200 000 caractères par liste et de 500 000 pour la sauvegarde.

```json
{
  "version": 2,
  "enabled": true,
  "marginMs": 250,
  "videos": {
    "A1234567890": "00:00 - 00:08 M\n01:32 - 01:45 S"
  }
}
```

## Fonctionnement et limites

- Le saut utilise la même méthode que SponsorBlock, `VideoInformation.seekTo`. Le masque est demandé avant le saut et la position est relue. Si le saut échoue ou reste bloqué, le passage reste masqué pendant la lecture. Le module limite les tentatives à une par traversée. Revenir manuellement dans un passage permet de le sauter de nouveau.
- En pause, le saut attend la reprise. En direct, sans durée disponible ou dans la dernière seconde, le module privilégie le masque. Morphe réserve la dernière seconde pour permettre à la vidéo de se terminer. Son audio peut donc être audible. Un déplacement manuel ou un saut SponsorBlock déjà signalé a priorité sur une ancienne position.

- Le menu réutilise le constructeur de lignes de Morphe utilisé par « Signaler une chaîne IA ». La sélection est capturée avant fermeture. La ligne est omise si Morphe ne fournit pas un identifiant exploitable. Les fiches de l’accueil, des abonnements, des résultats, des playlists, de l’historique et des recommandations dépendent des formats envoyés par YouTube. Leur disponibilité n’est pas garantie pour chaque compte.
- Le module se branche sur AddOnApi et VideoInformation, sans dépendance au code de SponsorBlock. Il utilise les événements de lecture et programme une vérification à la prochaine borne selon la vitesse. Un saut signalé vers une zone masquée arme le noir avant la mise à jour de la position. La fin est vérifiée sur l’horloge locale. L’écran peut rester noir pendant le chargement si l’identité ou la position est encore inconnue.
- Le masque est un dessin opaque sur la vue de rendu interne de PlayerView. Il suit ses dimensions et ne reçoit pas les gestes. Le lecteur réduit et le PiP ne sont couverts que si Android conserve cette vue. Un changement de surface, une reprise ou un retard du fil graphique peuvent laisser passer des images. **Aucune garantie image par image**, même à 00:00. Pour un passage sensible, conserve une marge et utilise le lecteur standard.
- Dès qu’une liste est active, le module demande à Morphe de suspendre **tous les aperçus automatiques du flux**. Leur lecteur séparé ne fournit pas d’identifiant fiable pour chaque image. Cette demande est retirée quand le masque est désactivé ou quand la dernière liste est supprimée. Le réglage permanent de YouTube reste intact. Si des aperçus passent encore, désactive « Lecture dans les flux » dans YouTube.
- Pour toute la durée d’une vidéo enregistrée, les points d’accès de Seekbar bloquent les grandes prévisualisations, les bitmaps des petites vignettes Morphe et le geste de recherche précise. Les vignettes fixes, les interfaces expérimentales, les Shorts dans leur lecteur dédié, les autres appareils et le Cast restent hors garantie.
- Utilise les couples de versions du tableau. Les essais de lecture de cette version ont été simulés avec des doublures Morphe. Le comportement sur appareil réel reste à vérifier.

[Tests et compilation](TESTS.md)
