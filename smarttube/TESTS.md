# SmartTube Local 0.4.0 · vérifications du 16 décembre 2026

## APK et sources

- SmartTube 32.97 stable, code 2487. Les empreintes SHA-256 des fichiers officiels ARM universel et x86 correspondent à celles de la publication GitHub. Le certificat de signature correspond au certificat vérifié en 32.80.
- Morphe a appliqué le MPP sur les APK 32.97 ARM et x86 et sur les APK universels 32.80 et 32.71. Les quatre contrôles DEX retrouvent les quatorze appels ajoutés et résolvent les vingt-trois références vérifiées. Ces vérifications sont structurelles pour les anciennes versions.
- Les APK ST Local3 ARM et x86 passent les contrôles de signature v1, v2, v3 et d’alignement. Le script prepare-local.sh produit exactement le même APK ARM avant signature.
- Le contrôle de l’extension vérifie l’absence d’appels directs à java.net, Firebase, aux réglages de volume, de vitesse et aux commandes de pause. Le saut utilise la méthode setPositionMs de SmartTube.

| Livrable | SHA-256 |
| --- | --- |
| ST-Local3-32.97-universal.apk | `7f66f95413f8f0b91fef8be36ced9708186852d7d690de91b5a4a7e674ca8086` |
| SmartTube-Local-0.4.0.mpp | `d0ab859dfd79c69b7ab07f215fe9bb10f96761d64b37576c7e87c15dfb4207a9` |

## Tests automatisés

La suite JVM a validé 360 000 positions, le format long, les erreurs, les doublons, les plages contiguës, la marge et la vitesse. Un second test a comparé 50 000 positions aléatoires combinant masques, zones et sauts à un calcul indépendant, y compris les chevauchements et les recherches en arrière. Les treize tests Android 14 simulés avec Robolectric ont réussi.

| Fonction | Contrôle |
| --- | --- |
| Lecture | Pause, reprise, avance, retour, mémoire tampon et changement de vitesse |
| Stockage | Changement de vidéo, activation, effacement et fermeture |
| Éditeur | Saisie erronée, conservation des anciennes données et correction |
| Clavier | InputConnection, collage multiligne, espaces entre intervalles, réouverture et suppression |
| Saut | Aucun saut anticipé ou en pause, reprise, refus du lecteur, absence de boucle, désactivation |
| Format mobile | S, M et Z, rectangles simultanés, allers-retours et coordonnées invalides |
| Télécommande | Déplacement, redimensionnement et limites de l’image |
| Rendu | Pixels du rectangle, du plein écran et des deux couleurs. Conservation de la partie supérieure de la barre sur un fond de contrôle |
| Actions | Copie dans le presse-papiers, réutilisation des coordonnées, changement de mode, tout sauter et retrait |
| Icône | Alignement vertical du dessin à 16, 24 et 36 pixels, sans modifier les métriques du texte |
| Sous-titres | Pixels transparents dans les angles, remplissage continu au milieu de deux lignes, alpha et anticrénelage conservés |
| En lecture | Focus, déplacement du cadre, durée de dix secondes, ajout, modification, annulation et refus après changement de vidéo |

## Essai à faire sur une TV physique

Sur une vidéo anodine de plus de 30 secondes avec son continu, ouvrir le menu par appui long et vérifier l’alignement de l’œil. Coller depuis la télécommande Google TV puis enregistrer.

```text
00:03-00:07 M
00:10-00:14 Z(0,0,500,500)
00:18-00:23 S
```

Vérifier le noir intégral, le rectangle en haut à gauche, le son continu pour ces deux masques, puis le saut direct de 18 à 23 secondes. Observer les couleurs et le curseur. Répéter avec SponsorBlock actif, une reprise en plein segment et le mode de cadrage habituel du téléviseur. Rouvrir la liste après redémarrage. Vérifier la copie d’une zone vers une autre vidéo puis supprimer ces données de test.

Dans HQ, à 00:25 en pause, créer une zone, modifier la position et la taille, annuler, puis recommencer en enregistrant. Vérifier le retour au cadrage normal en fermant le panneau, la persistance et le rendu après reprise. Comparer les pistes manuelles, automatiques et traduites en changeant de langue et de taille de police. Vérifier les lignes superposées, la transparence et les pistes avec caractères de droite à gauche.

Les mesures ne garantissent pas une absence totale d’image fugace sur chaque décodeur. Le clavier Google TV du téléphone, le son physique, les flux YouTube en ligne, la coexistence avec un saut SponsorBlock réel, le HDR et la 4K nécessitent un essai sur appareil. Les [anciens relevés 32.80](TESTS-0.2.0.md) concernent uniquement la version 0.2.0.

## Émulation Android 9 x86 sur l’APK 32.97

ST Local3 et la sonde signée ont été installés sur un émulateur Android 9. MenuProbe a validé le menu contextuel pour une vidéo factice, le focus, le champ multiligne, la saisie par accessibilité et la sauvegarde de trois lignes M, S et Z. Le test utilise le code du menu, sans appui long physique.

- **Lecture sur un clip MP4 local avec piste AAC** — [149 échantillons](tests/playback-040.csv) avec volume logiciel à 1,0. Le masque intégral a tenu en pause et au retour à 3,4 s. L’image est revenue après l’avance à 7,3 s. Après accélération à 1,5×, le test a contrôlé les pixels dans et hors du rectangle, désactivé puis réactivé le module et relevé un seul saut à 18 s. La barre a affiché 804 pixels marron et 459 violets. Les relevés espacés de l’émulateur ne mesurent ni la première image noire ni le signal audio réel.
- **Menu HQ** — le premier essai a échoué après les mesures de lecture car le réglage audio natif ne trouvait pas le lecteur factice. La sonde corrigée rattache le fragment au présentateur de lecture. En mode `panel`, la méthode native onHighQualityClicked a produit la première catégorie « Masquer des passages · 3 passages ». Le choix de cette catégorie a ouvert [l’éditeur](tests/live-040.png). Les touches Android OK, Droite, OK, Haut, Retour ont permis [l’ajustement](tests/zone-040.png). Après validation, [la liste](tests/applied-040.png) contient bien le brouillon de 00:00.952 à 00:10.952 et les coordonnées Z(305,300,400,395). La sonde intercepte la navigation vers l’activité du panneau TV. Elle vérifie la construction de la catégorie et son action. L’animation de fermeture et le retour du zoom de la vraie activité nécessitent un essai sur TV.
- **Rendu** — quatre textes fournis directement au SubtitleView du lecteur, dont un en arabe et un sur deux lignes. Vérification des pixels de texte et de fond et de la transparence des coins. [Capture du rendu sur deux lignes](tests/captions-040.png) avec une couleur de contrôle sous la couche de texte. Les essais locaux ne sollicitent aucun service de transcription ou traduction.

- **Dernier essai complet** — [154 relevés supplémentaires](tests/playback-040-final.csv), retour Android RESULT_OK. Le décodeur WebVTT de SmartTube a traité une piste locale avec accents, balise temporelle interne, français et arabe. Six positions ont été contrôlées, dont l’instant de disparition et un retour en arrière. Le texte décodé reste identique après dessin. La sonde a ensuite vérifié à nouveau les quatre rendus et la catégorie HQ.
- **Ajustements de la sonde** — un essai intermédiaire a raté la fenêtre de pause en analysant la barre pendant la lecture sur émulateur logiciel. La sonde lit maintenant les pixels par bloc pendant la pause. La première attente WebVTT prévoyait aussi un saut de ligne que le Html.fromHtml du décodeur SmartTube remplace déjà par une espace. La sonde tient compte de ce comportement natif, sans modification du décodeur.

[Résultats de la version précédente](TESTS-0.3.0.md).
