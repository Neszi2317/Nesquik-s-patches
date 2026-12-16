# SmartTube Local 0.3.0 · vérifications du 16 décembre 2026

## APK et sources

- SmartTube 32.97 stable, code 2487. Les empreintes SHA-256 des fichiers officiels ARM universel et x86 correspondent à celles de la publication GitHub. Le certificat de signature correspond au certificat vérifié en 32.80.
- Morphe a appliqué le MPP sur les APK 32.97 ARM et x86 et sur les APK universels 32.80 et 32.71. Les quatre contrôles DEX retrouvent les onze appels ajoutés et résolvent les dix-neuf références vérifiées. Ces vérifications sont structurelles pour les anciennes versions.
- Les APK ST Local2 ARM et x86 passent les contrôles de signature v1, v2, v3 et d’alignement. Le script prepare-local.sh produit exactement le même APK ARM avant signature.
- Le contrôle de l’extension vérifie l’absence d’appels directs à java.net, Firebase, aux réglages de volume, de vitesse et aux commandes de pause. Le saut utilise la méthode setPositionMs de SmartTube.

| Livrable | SHA-256 |
| --- | --- |
| SmartTube-Local-32.97-universal.apk | `7325613636081e3cf271194d35f023e4b4783edccfa9414b2a1ad389152e4db9` |
| SmartTube-Local-0.3.0.mpp | `fed6320b286bd8f5c121da31360f7d2a98755a91592241e6ba901a9895e9b005` |

## Tests automatisés

La suite JVM a validé 360 000 positions, le format long, les erreurs, les doublons, les plages contiguës, la marge et la vitesse. Un second test a comparé 50 000 positions aléatoires combinant masques, zones et sauts à un calcul indépendant, y compris les chevauchements et les recherches en arrière. Les dix tests Android 14 simulés avec Robolectric ont réussi.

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

## Essai à faire sur une TV physique

Sur une vidéo anodine de plus de 30 secondes avec son continu, ouvrir le menu par appui long et vérifier l’alignement de l’œil. Coller depuis la télécommande Google TV puis enregistrer.

```text
00:03-00:07 M
00:10-00:14 Z(0,0,500,500)
00:18-00:23 S
```

Vérifier le noir intégral, le rectangle en haut à gauche, le son continu pour ces deux masques, puis le saut direct de 18 à 23 secondes. Observer les couleurs et le curseur. Répéter avec SponsorBlock actif, une reprise en plein segment et le mode de cadrage habituel du téléviseur. Rouvrir la liste après redémarrage. Vérifier la copie d’une zone vers une autre vidéo puis supprimer ces données de test.

Les mesures ne garantissent pas une absence totale d’image fugace sur chaque décodeur. Le clavier Google TV du téléphone, le son physique, les flux YouTube en ligne, la coexistence avec un saut SponsorBlock réel, le HDR et la 4K nécessitent un essai sur appareil. Les [anciens relevés 32.80](TESTS-0.2.0.md) concernent uniquement la version 0.2.0.

## Émulation Android 9 x86 sur l’APK 32.97

Installation réussie des deux APK de test. La première version d’émulateur a perdu la connexion ADB. Lors du premier essai du menu sur le second émulateur, une alerte de l’interface système a pris le focus. Une fois l’alerte fermée, les sondes du lecteur et du menu ont toutes deux terminé avec RESULT_OK.

- MenuProbe appelle le constructeur de menu de SmartTube pour une vidéo factice, sélectionne « Masquer des passages », contrôle le focus et le mode multiligne, saisit une liste M, S, Z par l’accessibilité Android et vérifie les préférences après enregistrement. L’appui long physique et la télécommande Google TV ne sont pas simulés.
- Probe utilise un écran de test, la surface vidéo, les méthodes injectées du fragment et du contrôleur SmartTube, sa barre de progression native et un clip local avec piste AAC. Le masque intégral de 2 à 6 s est resté actif en pause et après le retour à 3,4 s. L’image est revenue après l’avance à 7,3 s. Après reprise à 1,5×, le test a vérifié le noir à l’intérieur de la zone de 10 à 13 s et la transparence à l’extérieur. Activation et désactivation ont été exercées. La plage de 14 à 18 s a émis une seule demande de saut à 18 000 ms. La lecture a continué au-delà de 19 s.
- La sonde a relevé 804 pixels marron et 459 violets sur la barre. Les [183 échantillons](tests/playback-32.97.csv) indiquent un volume logiciel constant de 1,0. Le contrôle ne mesure ni la sortie sonore ni chaque image.
- [Capture de la barre native pendant l’essai](tests/timeline-32.97.png). La couleur verte provient du clip synthétique. Le compteur supérieur est réservé à la sonde.
