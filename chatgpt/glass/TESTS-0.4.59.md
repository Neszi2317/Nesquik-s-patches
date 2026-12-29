# Liquid Glass 0.4.59 · Vérifications du 29 décembre 2026

**Le patchage et les contrôles hors appareil ont réussi. Le démarrage, le rendu sur Android et les actions du menu restent à confirmer sur appareil.**

La cible est com.openai.chatgpt 1.2026.349, versionCode 2634921, ARM64. Le paquet complet testé contient la base et les splits arm64_v8a, en et mdpi. L’activité de lancement déclarée après reconstruction est com.openai.chatgpt.MainActivity.

| Fichier | SHA-256 |
|---|---|
| Base originale | `6feffcdd58598d9c1111cf47d5e659c0de73d8450081b06754d8197627854bfd` |
| XAPK original | `7c352898c13bd9b870c9efb42975d462ebea1583dc4ca6c84b2bd0e9cdc37abb` |
| Collection 0.4.59 | `010a2e5f51d37f83f73d4ee943f062eebf375c6370ad9f6fbe3308b6782a915a` |

## Résultats

| Exécution | Résultat |
|---|---|
| Module seul sur base APK | Patchage Morphe Desktop avec validation, reconstruction non signée et contrôle des DEX réussis. |
| Collection complète sur XAPK, Liquid Glass seul puis avec Universal Add to Chat | Fusion, patchage, reconstruction et signature dans les deux cas. Les deux signatures v2 sont valides. La seconde application de Liquid Glass sur un APK déjà modifié est refusée. |
| DEX des deux APK reconstruits | 101 001 classes d’origine présentes, 10 ajouts seuls et 11 avec la citation. 17 injections, shader exact. Sur les 12 classes examinées par VerifySurfaces, 4 453 appels natifs dans 152 méthodes conservent leurs cibles et registres. Les dix injections de surface précèdent la fabrique attendue. |
| Citation | Les 8 combinaisons du contrôle d’éligibilité et les 355 instructions de la méthode vérifiée correspondent au résultat prévu. Le test local de citation tient compte des 10 classes du verre. |
| Collection | 43 patchs listés. 42 autres fiches inchangées. 535 entrées conservées octet pour octet, hors DEX reconstruits, module Glass et manifeste global. |
| Hôte Java simulé, API 33 et 37 | Par configuration, 22 dispositions de 2 à 12 onglets, 90 changements natifs simulés, 100 gestes interrompus, désaccord entre index et destination, refus, retour, retrait de la vue, rangées concurrentes, écran recréé, défilement diagonal et gestes à deux doigts. Centres de référence à 246, 472 et 698 px. |
| Événements simulés | Par configuration, 320 premiers appuis sur la zone + et 320 appuis de ligne transmis, sur deux densités, deux positions du champ et deux groupes de compositeurs. 240 séquences de contact sur la carte. Le harnais utilise des compteurs et des coordonnées synthétiques. |
| Skia CPU | Shader exécuté en clair et sombre sur fonds synthétiques. Vérifications de réfraction, dispersion, flou, reflets, centrage, curseur et couleur des pièces jointes. Cartes de 398 × 402 et 646 × 672 px, quatre localisations de pression et contraste des libellés. |

## Limites

Aucun appareil ADB connecté. L’image API 37 disponible est x86_64 sans pont ARM64 et le système ne fournit pas KVM. Aucun AVD lancé. Aucun compte utilisé. Le test de saisie fait varier la géométrie et ne pilote pas un clavier Android.

Restent à vérifier sur téléphone et tablette, en clair et sombre, le démarrage, les retours et transitions de Dots connecté, le menu latéral, l’appel, la fluidité, la rotation, la citation et le clavier. Dans ChatGPT puis Dots, ouvrir + une fois, tester séparément Appareil photo, Photos, Fichiers et Plugins lorsque ces actions sont proposées, fermer chaque panneau et vérifier que le brouillon reste intact. La disponibilité des commandes dépend de l’application et du compte.

## Reproduction du test de la collection

Depuis la racine, avec la chaîne de compilation du module et le paquet original. Les clés de signature du laboratoire ne sont pas distribuées.

```bash
set -eu
d=chatgpt/glass
b=bundles/Nesquiks-patches-0.4.59.mpp
j=.toolchain/morphe.jar
python3 "$d/tests/host.py" .toolchain
python3 "$d/tests/optics.py"
java -jar "$j" list-patches --with-packages --with-versions --patches "$b"
for variant in only both; do
  extra=()
  if [ "$variant" = both ]; then extra=(-e 'Universal Add to Chat'); fi
  java -jar "$j" patch --exclusive --validate -p "$b" -e 'ChatGPT: Liquid Glass' "${extra[@]}" -o "$variant.apk" app.xapk
  apksigner verify --verbose "$variant.apk"
  java -cp "$j" "$d/tests/VerifyGlass.java" base.apk "$variant.apk" "$d/glass.agsl" "${extra[@]}"
done
java -cp "$j" "$d/tests/VerifySurfaces.java" base.apk only.apk both.apk
```
