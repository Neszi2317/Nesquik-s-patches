# Samsung Internet - Local Website Blocker 0.2.0

Le bloqueur filtre localement les requêtes HTTP et HTTPS. La collection [0.4.56](../bundles/Nesquiks-patches-0.4.56.mpp) et le [MPP indépendant](../releases/Samsung-Internet-Local-Website-Blocker-0.2.0.mpp) contiennent le même bloqueur. Utiliser une seule de ces sources avec Morphe Patcher 2.9.2.

## Dans Morphe Manager

1. Choisir Samsung Internet 31.0.2.62 ARM64 d’origine. La cible historique 31.0.2.41 reste déclarée.
2. Activer **Samsung Internet - Local Website Blocker**. Au besoin, conserver aussi les 16 patchs par défaut de SBrowserX 1.6.5. Le patch séparé pour restaurer la page d’accueil reste réservé à 31.0.2.41.
3. Décompresser le TXT dans le stockage interne (par exemple Téléchargements). Dans **Importer un TXT**, sélectionner le fichier. Les fournisseurs cloud ne donnent pas toujours un chemin de fichier lisible. **Domaines bloqués** accepte les entrées manuelles en complément.
4. Lancer le patchage et vérifier le nombre de règles distinctes dans le journal. Une liste vide laisse le filtre Samsung inchangé. Pour changer la liste, repatcher l’APK d’origine.

La liste est intégrée à l’APK produit. Son index est lisible par quiconque possède cet APK. Ne pas partager un APK personnalisé. Le MPP distribué ne contient aucune liste personnelle.

## Règles

| Entrée | Décision |
| --- | --- |
| example.org, *.example.org, https://www.example.org/ | Domaine et sous-domaines. Les préfixes www. et *. sont retirés comme en 0.1.0. Aucun joker interne. |
| example.org/dossier | Bloque le chemin et ses descendants, autorise /dossier-bis. |
| example.org/page?x=1 | Bloque la valeur exacte et les paramètres suivants, autorise ?x=12. L’ordre compte. |
| /r/exemple ou reddit.com/r/exemple | Bloque ce subreddit et ses descendants, y compris sur old.reddit.com. Le reste de Reddit reste autorisé sauf autre règle. |

Le format UTF-8 accepte le BOM, les lignes vides, CRLF ou LF et plusieurs entrées séparées par des espaces. Un mot commençant par # introduit un commentaire. Les domaines sont insensibles à la casse. Les chemins et paramètres le restent par défaut comme auparavant. L’option **Respecter la casse des chemins et paramètres** permet une comparaison stricte hors des règles sur reddit.com. Utiliser le nom canonique Punycode en cas de différence entre la conversion IDN Java et Chromium.

Le TXT est limité à 32 Mio, chaque entrée à 65 536 caractères UTF-16 et l’ensemble à 2 000 000 de règles distinctes après normalisation. L’index accepte 96 Mio de clés et 32 Mio de table au maximum. Un excès, une entrée invalide, un encodage incorrect ou une chaîne de collisions excessive interrompt le patchage. La mémoire disponible peut limiter l’import avant ces plafonds.

## Exécution

La compilation construit une table de hachage à adressage ouvert et un bloc de clés ASCII. Chaque recherche compare aussi la clé complète. Un indicateur par hôte distingue les domaines bloqués et les hôtes qui demandent un contrôle de chemin. Les suffixes sont vérifiés aux limites des labels DNS, les préfixes aux séparateurs de chemin ou de requête. Les adresses numériques sont traitées en entier. La recherche ne parcourt pas la liste et ne garde aucun historique de navigation.

Le chargement démarre dans un thread dédié depuis SBrowserApplication.onCreate. Le filtre publie l’index immuable après vérification CRC32. Avant publication, une requête sur le thread principal est refusée immédiatement. Un autre thread peut attendre au maximum 250 ms, puis refuse la requête si nécessaire. Une première navigation autorisée peut donc nécessiter une actualisation. Un index absent ou corrompu bloque HTTP(S) et produit une erreur NesquikFilter sans URL. Repatcher l’APK original dans ce cas.

La décision passe par TerraceUrlFilter et conserve la délégation Knox si elle était active. Le filtre reçoit les URL sérialisées de Chromium. Un changement de page interne sans nouvelle requête interceptée peut lui échapper. Voir le [rapport](TESTS.md).

## Reproduction sous JDK 21 et Python 3.11

Depuis la racine du dépôt, dans un répertoire de dépendances réservé à ce module, télécharger Morphe Desktop 2.9.0 et vérifier son empreinte avant emploi.

~~~sh
python3 tools/fetch-toolchain.py .sbtools r8.jar android.jar annotations.jar kotlin-compiler-embeddable-2.4.jar kotlin-stdlib-2.4.jar kotlin-script-runtime-2.4.jar kotlin-reflect.jar kotlin-coroutines.jar dex-tools.zip morphe-sbrowser.jar
cp .sbtools/morphe-sbrowser.jar .sbtools/morphe.jar
echo '3da858a137836cf0c98499183320d8689a4df90c7fc62e560156ff6c9d4b54bd  .sbtools/morphe.jar' | sha256sum -c -
mpp=dist/Samsung-Internet-Local-Website-Blocker-0.2.0.mpp
bash samsung-internet/build.sh .sbtools "$mpp"
python3 samsung-internet/bench/assemble.py .sbtools "$mpp"
bash samsung-internet/bench/run.sh .sbtools "$mpp" /chemin/liste.txt
java -jar .sbtools/morphe.jar patch --exclusive --validate -p "$mpp" -e 'Samsung Internet - Local Website Blocker' -OdomainsFile="$PWD/samsung-internet/tests/domains.txt" -o dist/test.apk /chemin/original.apk
bash samsung-internet/tests/check.sh .sbtools dist/test.apk
~~~

Le comparatif utilise le commit 6d82ab8 et nécessite son historique Git. Son fichier facultatif en troisième argument doit contenir une règle canonique par ligne, sans commentaire, pour l’oracle du benchmark. Le lecteur de production accepte les formats décrits ci-dessus. Code sous [MPL-2.0](https://www.mozilla.org/MPL/2.0/).
