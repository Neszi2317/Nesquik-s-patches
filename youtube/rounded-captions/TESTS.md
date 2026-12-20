# Vérifier Rounded Captions

Le portage 21.50.522 utilise `Lauva;` pour tracer le fond des sous-titres.
Le patch force le chemin natif des arrondis et centre les deux alignements
dans la mesure des lignes, y compris si Morphe enveloppe la méthode native.

Avec Java 21 et le CLI Morphe Desktop, appliquer le patch au fichier APK
d'origine (activer la compatibilité expérimentale dans Morphe Manager).
Contrôler la sortie signée :

```sh
java -cp "$MORPHE_CLI" youtube/rounded-captions/VerifyRoundedCaptions.java "$PATCHED_APK" 21.50.522
```

Configurations : 21.50.522 avec le patch seul, puis avec Morphe Patches
2.7.0-dev.5 et Playlist Search & Date Filter ; 21.49.128 avec le patch seul
pour la non-régression. Ces contrôles vérifient le code injecté, pas le rendu
sur un appareil. Pour le rendu, vérifier une vidéo avec des sous-titres
générés automatiquement puis une vidéo avec une piste fournie par l'auteur,
en portrait et en paysage.

## 21.50.523

La vue native reste `Lauva;`. Exécuter le même vérificateur avec
`21.50.523` en argument après application de Rounded YouTube Captions,
Playlist Search & Date Filter et Playlist search (Morphe Patches 2.7.0-dev.6).
Ne pas assimiler un test du fichier de base extrait d’un XAPK à un test
d’installation : pour tester la configuration complète, utiliser l’APK
autonome ou un APK de test réunissant les modules et leurs ressources.

## 21.50.524

APK standard universel, versionCode 1561322596 ; la vue native reste
`Lauva;`. Les arrondis et les deux alignements centrés sont vérifiés dans
l’APK patché avec Playlist search (Morphe Patches 2.7.0-dev.9) et notre
filtre. Vérification du code injecté, pas du rendu sur la Tab S9 FE.
