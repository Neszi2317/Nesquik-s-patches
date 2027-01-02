# Native Cross-Device Sync 0.2.1

Patch facultatif pour **Digital Detox 11.44 (597)**, paquet `com.urbandroid.ddc`, Android 8 ou supérieur. La synchronisation relie deux appareils par Internet. Elle utilise ntfy directement en HTTPS, sans application auxiliaire ni distributeur UnifiedPush.

## Installation et mise à jour

1. Dans Morphe Manager, actualise **Nesquik’s patches** en version **0.4.62** ou ultérieure. Le [MPP autonome 0.2.1](../releases/Native-Cross-Device-Sync-0.2.1.mpp) peut aussi être importé. Utilise une seule de ces sources pour ce patch.
2. Sélectionne l’APK universel de Digital Detox **11.44 (597)** et coche **Native Cross-Device Sync**. La variante 595 porte le même nom de version et n’a pas été vérifiée.
3. Une fois les détox en cours terminées, installe l’application sur les deux appareils. Pour mettre à jour une version patchée, conserve le même nom de paquet et la même clé de signature. Une signature différente bloque la mise à jour sur place. Préserve les données utiles avant tout remplacement.
4. Configure les autorisations de blocage natives, les notifications, l’heure automatique et la batterie sans restriction. Vérifie le fonctionnement d’une courte détox locale.

La version 0.2.1 conserve la base et les clés de la 0.2.0. Les anciens codes du patch **Cross-Device Detox Sync** utilisant UnifiedPush sont incompatibles. Dans ce cas, associe à nouveau les appareils.

## Choisir pour une seule détox

Une fois les appareils associés et la synchronisation active, choisis la durée sur l’appareil qui doit démarrer. Dans la confirmation habituelle, sélectionne **Les deux appareils** pour envoyer l’échéance ou **Cet appareil uniquement** pour ne rien envoyer. Puis confirme. La sélection locale laisse la réception active. Tu peux faire ce choix dans les deux sens. La première option reste présélectionnée à l’installation.

Sous **Paramètres → Synchronisation des appareils → Détox manuelles**, tu peux changer la présélection sur chaque appareil séparément. Cela ne modifie ni une séance en cours ni les lancements automatiques. Si le dialogue de confirmation ne s’affiche pas sur un chemin de démarrage, le comportement de la 0.2.0 reste en vigueur. L’interrupteur général coupe l’envoi et la réception lorsqu’il est désactivé.

Pour tester la mise à jour, lance d’abord une courte détox « Cet appareil uniquement » sur le téléphone et vérifie que la tablette reste libre. Une fois la détox terminée, lance « Les deux appareils » sur la tablette. Vérifie que le téléphone démarre et que les deux échéances concordent. Vérifie aussi qu’une annulation du dialogue n’envoie rien.

## Consommation en veille

La synchronisation conserve une connexion HTTPS lorsque le réseau est disponible. « Cet appareil uniquement » ne coupe pas cette écoute. Le service attend un signal Android quand aucun réseau n’est disponible. Le travail de secours reste programmé pour conserver la récupération après interruption. La consommation réelle dépend de la qualité du réseau et de One UI.

Pour isoler l’impact, compare sur chaque appareil deux périodes de durée similaire, par exemple deux nuits de huit heures, au même endroit et sur le même Wi-Fi, écran éteint et sans recharge. Laisse la synchronisation active la première nuit, désactive uniquement son interrupteur la seconde, hors détox. Relève au début et à la fin le niveau global, puis consulte la ligne Digital Detox dans les statistiques de batterie Samsung. Compare les points de batterie perdus par heure et le temps d’activité en arrière-plan. Recommence si le signal ou l’usage diffère. Réactive la synchronisation à la fin. Une notification permanente ne permet pas à elle seule d’évaluer la dépense énergétique.

## Association unique

- Sur le premier appareil, ouvre **Digital Detox → Paramètres → Synchronisation des appareils → Associer un appareil → Créer un code**. Laisse la boîte ouverte.
- Sur le second appareil, suis le même chemin puis choisis **Saisir un code**. Entre les six groupes de six caractères, avec ou sans tirets. Valide. Si le dialogue a été fermé trop tôt, dissocie le premier appareil et recrée un code.
- Vérifie que les deux interrupteurs sont actifs. La mention **Relais connecté** confirme le flux HTTPS. Touche **Vérifier la connexion** et attends **L’appareil a répondu** pour confirmer que le pair répond avec la bonne clé. Le code reste secret, toute personne qui le détient peut envoyer une demande. En cas de divulgation, dissocie des deux côtés et recommence.
- Démarre ensuite une nouvelle détox normalement. Le second appareil calcule le temps restant jusqu’à la même échéance. Chaque appareil conserve ses règles locales. Aucune commande distante ne termine, raccourcit ou désactive une détox. L’interrupteur et la dissociation sont verrouillés pendant une session locale. Une session déjà active sur l’autre appareil est conservée, même si sa durée diffère.

## Essai recommandé sur les Samsung

| Essai | Résultat à observer |
| --- | --- |
| téléphone sur données mobiles, tablette en Wi-Fi | Lance 5 minutes sur le téléphone. La tablette doit démarrer une seule fois et afficher la même fin, à quelques secondes près. |
| Sens inverse | Une fois la première session finie, verrouille l’écran du téléphone. Lance une autre session sur la tablette. Vérifie le délai, le blocage et le message de confirmation. |
| Réception hors ligne | Coupe le réseau de la tablette avant le départ sur le téléphone. Reconnecte-la après une minute. Elle doit démarrer pour le temps restant uniquement. |
| Déconnexion pendant la détox | Coupe le réseau du récepteur pendant le blocage. Vérifie qu’une application interdite le reste. Rétablis le réseau et vérifie que le compteur ne repart pas de zéro. |
| Expiration et redémarrage | Reconnecte après l’échéance et vérifie qu’aucune session expirée ne démarre. Redémarre ensuite un appareil hors session, déverrouille-le une fois, puis teste l’autre sens sans ouvrir Digital Detox au préalable. |

Si **Réception non confirmée** persiste, vérifie l’accès à ntfy.sh sur les deux réseaux, notamment dans NextDNS, et la batterie. En cas d’autorisation insuffisante, une notification demande d’ouvrir Digital Detox. Le cache du relais, les restrictions Android et les arrêts forcés peuvent retarder ou empêcher la réception. Un arrêt forcé nécessite généralement une réouverture. Les envois sont conservés jusqu’à confirmation ou expiration. Une session déjà commencée avant association ou pendant une désactivation volontaire ne doit pas être rejouée à la réactivation.

## Android Studio ou PC Windows

Crée deux appareils virtuels Android 17 API 37 dans Device Manager avec accélération matérielle activée. Ouvre-les et attends l’écran d’accueil. Utilise les numéros renvoyés par adb devices dans le terminal PowerShell de platform-tools.

```powershell
.\adb.exe devices
.\adb.exe -s emulator-5554 install -r .\detox-patched.apk
.\adb.exe -s emulator-5556 install -r .\detox-patched.apk
```

Ouvre les deux applications, réalise l’association et les essais ci-dessus. En cas de fermeture, relève le journal avec `.\adb.exe -s emulator-5554 logcat -b crash -d`. Pour vérifier l’activité des services, utilise `.\adb.exe -s emulator-5554 shell dumpsys activity services com.urbandroid.ddc`. Note l’heure de démarrage, l’heure de fin des deux compteurs et l’état du relais. Ne partage ni code ni rubrique de réception. Un émulateur ne reproduit pas la gestion d’énergie One UI.

Consulte les [instructions de compilation et le rapport de tests](TESTS.md).
