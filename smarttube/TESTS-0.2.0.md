# Vérifications du 12 décembre 2026

## Résultats

- **JVM** — 360 000 positions comparées à une grille de référence, format long, erreurs, doublons, chevauchements, contiguïté, vitesse et marges. Succès.
- **Robolectric, Android 14 simulé** — 4 tests réussis. Envoi de texte via InputConnection.commitText avec CRLF, espace, séparateur Unicode et heures. Réouverture, effacement à confirmer, rejet d’une plage inversée sans perte, activation globale, changement de vidéo, pause, saut, vitesse et chargement.
- **Morphe** — patch appliqué sur SmartTube stable 32.80 ARM et x86 ainsi que 32.71 ARM. Dix appels injectés et seize liens résolus dans chaque cas. Aucune référence réseau ou Firebase détectée par les contrôles du module ajouté. Aucune mutation du volume ou du transport détectée. Original vérifié par certificat. Les APK ST Local+ 32.80 ont passé les contrôles d’alignement et de signature v1, v2 et v3. La préparation depuis le MPP a reproduit à l’identique l’APK ARM avant signature.
- **Émulateur Android 9 x86** — installation de ST Local+ et exécution dans le processus patché. MenuProbe a invoqué le point d’injection de VideoMenuPresenter avec une vidéo factice, retrouvé le bouton « Masquer des passages », sélectionné ce bouton, vérifié le focus et le mode multiligne, rempli le champ via l’accessibilité Android et validé les trois lignes en stockage local. Retour RESULT_OK. Ce test ne simule pas la pression longue physique sur une vignette YouTube.
- **Lecture sur émulateur** — clip MP4 local avec piste AAC, dans un écran de test utilisant le contrôleur, ExoPlayer et les méthodes de SmartTube. Deux séries de [154](tests/playback-first.csv) et [127](tests/playback.csv) relevés. Le premier essai a laissé l’éditeur ouvert après la lecture pour les captures. La réinstallation de l’instrumentation a interrompu ce processus. La sonde a ensuite été modifiée pour se fermer automatiquement et le second essai a fini avec RESULT_OK.

Pendant les deux passages de 2 à 6 s et de 10 à 13 s, aucun relevé en mode actif ne montre le masque désactivé. Les 281 relevés indiquent un volume de 1,0. Le test vérifie la progression du lecteur et le volume logiciel. Il ne mesure pas le signal sonore réel ni chaque image affichée. Un retard d’affichage ponctuel reste possible.

| Phase | Observation |
| --- | --- |
| 0 | Masque visible dès le relevé à 1,764 s |
| 1 | [Pause dans le noir](tests/black.png) |
| 2 | Saut à 7,3 s et [image rétablie](tests/visible.png) après chargement |
| 3 | Retour à 3,4 s, masque actif pendant le chargement et la pause |
| 4 | Reprise à 1,5×, sortie puis entrée dans le second passage |
| 5 | Désactivation volontaire, image visible |
| 6 | Réactivation, retour du noir puis de l’image après le passage |

## Essai à faire sur Android TV ou Google TV

Utiliser une vidéo anodine de plus d’une minute avec un son continu. Coller depuis la télécommande Google TV du téléphone les deux lignes suivantes.

```text
00:05-00:12
00:20-00:25
```

- Vérifier l’appui long depuis l’accueil, le clavier à distance, la réception des deux lignes et les boutons à la télécommande. Rouvrir la fiche après redémarrage.
- Vérifier le son, les commandes, les vignettes, la reprise à 8 s, la vitesse accélérée et les sauts avant et arrière. Essayer aussi une vidéo avec SponsorBlock et, si disponibles, les modes HDR et 4K.
- Vérifier qu’une autre vidéo s’affiche normalement. Effacer les deux lignes, enregistrer puis rouvrir.

Le téléphone et la TV physiques, la lecture YouTube en ligne, le rendu des commandes natives et la coexistence réelle avec SponsorBlock restent à vérifier.
