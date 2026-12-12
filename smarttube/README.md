# Masquer des passages · SmartTube Local 0.2.0

## Utilisation sur Android TV et Google TV

L’APK de test **ST Local+** utilise SmartTube stable 32.80 pour ARM64 et ARM 32 bits. Son identifiant `org.nesquik.tvlocal1` permet de garder SmartTube officiel installé. Les deux applications ont des réglages et des comptes séparés. Aucune configuration Firebase. Les intervalles restent dans les préférences privées de l’application, sur cette TV, communs aux profils SmartTube. Effacer les données ou désinstaller supprime les listes. Conserver une copie du texte sur le téléphone.

1. Installer l’APK sur la TV et ouvrir **ST Local+**.
2. Sur une vignette de vidéo, maintenir **OK**, puis sélectionner **Masquer des passages**.
3. Associer la télécommande Google TV du téléphone à la TV. Quand le curseur clignote, ouvrir le clavier de la télécommande et coller la liste. Vérifier le texte reçu sur la TV.
4. Si nécessaire, fermer le clavier avec Retour. Depuis la dernière ligne, deux pressions sur Bas conduisent à **Enregistrer** en passant par la case d’activation. Valider avec OK.
5. Pour modifier, rouvrir le même menu. Pour supprimer une plage, retirer la ligne. Pour tout retirer de cette vidéo, choisir **Effacer** puis **Enregistrer**. **Annuler** préserve les données. Décocher **Masquage actif sur cette TV** et enregistrer suspend le masquage de toutes les vidéos.

```text
00:12-00:27
02:40-02:42
04:15-04:39
07:09-07:38
01:04:15-01:04:39
```

Le champ accepte les sauts de ligne et les espaces que certains claviers intercalent à leur place. Si le clavier distant supprime tous les séparateurs, saisir les lignes séparément. La saisie invalide indique la ligne et conserve la liste précédente. Tri et fusion des doublons, chevauchements et plages contiguës. Les temps sont ceux de la vidéo. Une marge de 250 ms avant et après protège les transitions. Les miniatures de survol sont neutralisées pour toute vidéo masquée pendant l’activation.

![Fenêtre sur émulateur après fermeture du clavier](tests/editor.png)

La bande chiffrée en haut à gauche est un indicateur réservé aux essais.

## Choix technique et maintenance

Le patch Morphe indépendant **SmartTube Visual Segments** ajoute une action dans le chemin commun du menu connecté et déconnecté. Il conserve l’identifiant YouTube lors de l’ouverture. Le champ Android multiligne utilise la connexion standard au clavier. Le module ne lit pas le presse-papiers et ne communique avec aucun serveur. SmartTube utilise toujours son accès réseau habituel.

Une vue noire non interactive est placée entre la surface vidéo et les commandes. Le suivi se base sur la position média et les événements ExoPlayer. Les sauts, y compris ceux déclenchés par SponsorBlock, provoquent une nouvelle évaluation. Aucun changement dans SponsorBlock, aucun appel de transport ou de volume. Le masque peut rester en place pendant la mise en mémoire tampon pour éviter de montrer une image résiduelle.

Les signatures de méthodes et les appels uniques ont été retrouvés dans les APK 32.71 et 32.80. Cela permet de maintenir un petit module indépendant. Un fork exigerait de reconstruire SmartTube et ses dépendances et d’entretenir sa distribution. En contrepartie, les renommages de classes ou les modifications de hiérarchie visuelle peuvent casser le patch. Le contrôle automatique rejette les points d’injection absents ou ambigus. Une nouvelle version exige aussi un test de lecture. Éviter les autres patches qui réécrivent les mêmes méthodes.

L’APK livré utilise une signature de test. Aucune clé privée n’est distribuée. Pour des mises à jour durables, conserver sa propre signature dès la première installation. Le fichier MPP s’applique à l’APK officiel **stable** avec Morphe et conserve son identifiant d’origine. Une autre signature empêche de l’installer par-dessus l’original. Seul le script de préparation ci-dessous crée le paquet séparé ST Local+. Garder le même paquet et la même clé à chaque mise à jour. Pas de publication ni de mise à jour automatique de cette version.

## Reproduire et vérifier

Depuis la racine du dépôt, avec JDK 21, Python 3.11+, Maven, zip, unzip et les outils Android SDK Build Tools 35 ou ultérieurs dans PATH.

```sh
python3 tools/fetch-toolchain.py tool morphe.jar android.jar r8.jar json.jar annotations.jar kotlin-compiler-embeddable-2.4.jar kotlin-stdlib-2.4.jar kotlin-reflect.jar kotlin-script-runtime-2.4.jar kotlin-coroutines.jar
bash smarttube/tests/run.sh tool
bash smarttube/build.sh tool rebuilt.mpp
bash smarttube/prepare-local.sh tool SmartTube_stable_32.80_universal.apk local-unsigned.apk
apksigner sign --ks /chemin/prive/signature.jks --out local.apk local-unsigned.apk
apksigner verify --verbose local.apk
```

Le script de préparation utilise le MPP livré, vérifie le SHA-256 et la signature de l’original [32.80s](https://github.com/yuliskov/SmartTube/releases/tag/32.80s), puis vérifie les liens DEX. Pour tester une reconstruction, remplacer la copie locale du MPP livré par rebuilt.mpp. Le script `bash smarttube/verify-stable.sh tool` contrôle la dernière version stable sans la publier. Il ne valide pas le rendu.

Avec un appareil de test isolé, FFmpeg et ADB, signer les deux APK avec la même clé de test. Utiliser le paquet ST Local+ de l’architecture adaptée.

```sh
bash smarttube/tests/device/build.sh tool probe.apk
apksigner sign --ks /chemin/prive/signature.jks probe.apk
adb install -r local.apk
adb install -r probe.apk
adb shell am instrument -w fr.nesquik.tv.test/.MenuProbe
adb shell am instrument -w fr.nesquik.tv.test/.Probe
adb logcat -d -s SegmentProbe
```

Les sondes écrivent deux vidéos factices et changent la case globale. [Résultats et vérifications à faire sur TV](TESTS.md). Le code du patch suit la licence GPL-3.0 du dépôt. [Licence de SmartTube](LICENSE-SmartTube.txt).
