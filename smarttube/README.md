# SmartTube Local · 0.3.0

Patch Morphe indépendant pour SmartTube stable 32.97, 32.80 et 32.71. [Résultats et limites des essais](TESTS.md).

## Installation

- **APK prêt à installer sur TV ARM** — [ST Local2 32.97](https://drive.google.com/file/d/1lgt6PcHO2ZZXmd5xfo2r3SHbvNietD9H/view). Le paquet de test signé `org.nesquik.tvlocal2` cohabite avec SmartTube officiel et ST Local+. Garder ST Local+ installé pour conserver les anciennes listes. La clé de la première version de test n’étant plus disponible, Android ne permet pas de mise à jour par-dessus celle-ci. Les listes ne sont pas transférées automatiquement entre deux applications.
- **Avec Morphe** — utiliser [SmartTube-Local-0.3.0.mpp](SmartTube-Local-0.3.0.mpp) sur l’[APK officiel stable 32.97](https://github.com/yuliskov/SmartTube/releases/tag/32.97s). Choisir « SmartTube Visual Segments ». Le MPP conserve le paquet officiel. Pour mettre à jour une précédente installation patchée par Morphe, réutiliser son identifiant et sa clé de signature. Une installation officielle signée par SmartTube ne peut pas être remplacée avec une autre signature.

Aucun serveur de synchronisation. Les données restent dans les préférences privées de l’application, par identifiant YouTube, communes aux profils de la même installation. Une désinstallation ou un effacement des données supprime ces listes. Garder une copie sur le téléphone. SmartTube utilise toujours Internet pour lire YouTube.

## Depuis la télécommande

1. Maintenir **OK** sur une vignette et choisir **Masquer des passages**. Le curseur se place dans le champ multiligne.
2. Coller depuis le clavier de la télécommande Google TV ou saisir les lignes. Les horaires sans suffixe masquent tout l’écran. Vérifier la liste reçue puis fermer le clavier avec Retour si nécessaire.
3. Depuis la dernière ligne, appuyer sur Bas puis choisir **Passages et zones**. Sélectionner une plage puis **Masquer en plein écran**, **Sauter** ou **Régler la zone**. Les deux commandes en fin de liste changent toutes les lignes de cette vidéo. Elles remplacent aussi les rectangles.
4. Dans le guide 16:9, déplacer le rectangle avec les flèches. **OK** alterne position et taille. Maintenir une flèche accélère le déplacement. **Retour** donne accès aux boutons puis **Appliquer** reporte les coordonnées dans la liste.
5. Pour reprendre une zone, choisir **Copier les coordonnées** sur la première plage puis **Appliquer la zone copiée** sur l’autre. La dernière zone copiée reste disponible sur cette TV, même si le presse-papiers est désactivé. **Copier ce passage** et **Copier la liste** utilisent le presse-papiers Android de la TV. Aucune copie automatique vers le téléphone.
6. Valider avec **Enregistrer**. Les modifications restent provisoires jusque-là. **Effacer** vide la liste de la vidéo et **Annuler** préserve la version précédente. La case d’activation concerne toutes les vidéos de cette installation.

![Éditeur 32.97 sur émulateur après fermeture du clavier](tests/editor-32.97.png)

## Format commun au téléphone et à la TV

```text
00:12-00:27
02:40-02:42 S
04:15-04:39 Z(250,100,500,300)
01:07:09-01:07:38 M
```

| Suffixe | Effet | Barre |
| --- | --- | --- |
| Aucun ou M | Image noire et audio conservé | Marron |
| S | Saut jusqu’à la fin du passage, audio compris | Violet |
| Z(x,y,largeur,hauteur) | Masque partiel, audio conservé | Marron |

Les coordonnées sont en millièmes de la surface vidéo depuis son coin supérieur gauche. Dans cet exemple, le rectangle commence à 25 % de la largeur et 10 % de la hauteur. Il couvre 50 % de la largeur et 30 % de la hauteur. Le guide est schématique, sans aperçu vidéo. Les dimensions s’adaptent à la surface du lecteur. Un zoom, une rotation ou des bandes noires intégrées à la source peuvent changer le cadrage apparent.

Les espaces autour du tiret et les retours à la ligne remplacés par des espaces sont acceptés. Une ligne invalide empêche la sauvegarde et reste modifiable. Les plages contiguës et les doublons fusionnent à action et rectangle identiques. Plusieurs zones peuvent se superposer. Un saut dans un masque reste prioritaire.

## Fonctionnement et mises à jour

La vue noire passe au-dessus de la vidéo et sous les commandes. Une marge visuelle de 250 ms protège chaque côté. Le saut commence au temps demandé et suit le lecteur, sans marge audio. En pause ou en cas de saut impossible, la plage reste noire. Les vignettes de survol sont désactivées sur les vidéos concernées quand le module est actif.

Les couleurs occupent la partie basse de la barre, juste avant le dessin du curseur. La couche native de SponsorBlock reste visible en haut en cas de superposition. Le module ne modifie ni sa liste ni son contrôleur. Le format reprend celui de Visual Segment Blocker, révision mobile f930d4e. Les sources mobiles et la branche principale restent inchangées.

Le patch vérifie les signatures, les appels et les registres nécessaires. Toute évolution du lecteur ou de sa barre impose de refaire les essais avant de déclarer une version compatible. Les scripts ne publient aucun APK automatiquement. Pour conserver ses mises à jour à long terme, utiliser sa propre clé et le même nom de paquet dès la première installation.

## Reproduire et vérifier

Depuis la racine du dépôt, avec JDK 21, Python 3.11+, Maven, zip, unzip et les outils Android SDK Build Tools 35 ou ultérieurs dans PATH.

```sh
python3 tools/fetch-toolchain.py tool morphe.jar android.jar r8.jar json.jar annotations.jar kotlin-compiler-embeddable-2.4.jar kotlin-stdlib-2.4.jar kotlin-reflect.jar kotlin-script-runtime-2.4.jar kotlin-coroutines.jar
bash smarttube/tests/run.sh tool
bash smarttube/build.sh tool rebuilt.mpp
bash smarttube/prepare-local.sh tool SmartTube_stable_32.97_universal.apk local-unsigned.apk
apksigner sign --ks /chemin/prive/signature.jks --out local.apk local-unsigned.apk
apksigner verify --verbose local.apk
```

Le script de préparation utilise le MPP livré, vérifie le SHA-256 et la signature de l’original [32.97s](https://github.com/yuliskov/SmartTube/releases/tag/32.97s), puis vérifie les liens DEX. Pour tester une reconstruction, remplacer la copie locale du MPP livré par rebuilt.mpp. Le script `bash smarttube/verify-stable.sh tool` contrôle la dernière version stable sans la publier. Il ne valide pas le rendu.

Avec un appareil de test isolé, FFmpeg et ADB, signer les deux APK avec la même clé de test. Utiliser le paquet ST Local2 de l’architecture adaptée.

```sh
bash smarttube/tests/device/build.sh tool probe.apk
apksigner sign --ks /chemin/prive/signature.jks probe.apk
adb install -r local.apk
adb install -r probe.apk
adb shell am instrument -w fr.nesquik.tv.test/.MenuProbe
adb shell am instrument -w fr.nesquik.tv.test/.Probe
adb logcat -d -v brief -s SegmentProbe > capture.log
python3 smarttube/tests/device/check-log.py capture.log resultats.csv
```

Les sondes écrivent deux vidéos factices et changent la case globale. [Résultats et vérifications à faire sur TV](TESTS.md). Le code du patch suit la licence GPL-3.0 du dépôt. [Licence de SmartTube](LICENSE-SmartTube.txt).
