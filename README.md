# Sursis

Mod NeoForge pour Minecraft 26.2. Mourir n'est plus gratuit : la Mort te prête une vie, et il faut la rembourser en âmes.

## Version 1.0 (actuelle) : la Mort, les trois fins, le multijoueur

- **Le Bureau de la Mort** : au fond des archives du Guichet, derrière une porte scellée. Il faut une **Convocation**, envoyée après 3 victoires contre le Recouvreur. Combat en trois phases (coups de faux, téléportations, Huissiers spectraux, sablier qui vole des cœurs). Les autres joueurs peuvent rejoindre l'audience.
- **Trois fins**, chacune avec un titre affiché dans la liste des joueurs :
  - **Affranchi** (Quittance finale, 300 éclats et une bonne note) : tes morts redeviennent ordinaires.
  - **Faucheur** (vaincre la Mort) : plus de prêts, et 10 % des remboursements des autres te reviennent.
  - **Huissier** (contrat perpétuel, dette d'au moins 200 âmes et note exécrable) : dette effacée, mais chaque mort te vaut un service au Guichet. Tu touches une commission sur les saisies.
- **Caution solidaire** : accroupi main vide sur une Urne, tu paies la dette d'un autre joueur.
- **Modèles propres** pour les cinq créatures (Mort, Recouvreur, huissier, Greffier, âme fugitive), avec leurs animations.
- **Registre** en formulaire, HUD avec flèche vers l'âme fugitive, prospectus et recettes débloqués à la première mort.

L'univers et la suite sont décrits dans `extras/BIBLE.md`, la liste de test dans `extras/TESTS.md`.

## Version 0.4 : Recouvreur, dossier de crédit, Salle des ventes

- **Le Recouvreur** : mini-boss (120 PV, armure, barre de boss) envoyé à partir de la 4e relance. Il ne vise que son débiteur, le suit d'une dimension à l'autre, se téléporte près de lui et le tire à lui avec des chaînes d'âmes (lenteur). Il patiente quand le joueur est au Guichet et s'en va si la dette est soldée. Vaincu : 30 % de la dette effacée, mais -20 au dossier. Il lâche 10 éclats et 2 Sceaux.
- **Sceau du Recouvreur** : clic droit sur un conteneur scellé pour lever le scellé.
- **Dossier de crédit** (0 à 100, départ à 50) :
  - Remboursement à temps +10, en retard +3, service rendu +5, cœur en gage -2, pot-de-vin -3, outrage -5, relance -10, Recouvreur tué -20.
  - Mentions : Exemplaire (prêts -25 %, +1 jour, un prêt gratuit par semaine, Salle des ventes -20 %), Bon, Moyen, Mauvais (prêts +25 %, -1 jour, 15 s de file d'attente au Guichet), Exécrable (prêts +50 %, -1 jour, 40 s de file d'attente).
  - Affiché dans le HUD, le Registre et le formulaire du Greffier.
- **Salle des ventes** : bouton du Greffier. Les objets saisis n'y sont plus rendus gratuitement : on les rachète en éclats (prix selon leur valeur et le dossier). Les biens d'un autre joueur coûtent le double, et leur propriétaire est prévenu.
- Nouvelles commandes : `/sursis recouvreur`, `/sursis credit <note>`.

## Version 0.3 : le Guichet des Trépassés

- **Convocation** : après chaque mort, le joueur réapparaît au Guichet, une dimension à part (bureau, comptoir, archives, salle d'attente). On peut aussi y aller quand on veut : clic droit accroupi avec le Registre.
- **Lieu sûr** : aucun dégât, aucun bloc ne peut être cassé, posé ou utilisé (sauf en créatif). Les relances sont suspendues tant qu'on y est.
- **Le Greffier** : clic droit pour ouvrir son formulaire (fenêtre de dialogue native) :
  - **Mettre un cœur en gage** : +3 jours de délai, un cœur maximum en moins jusqu'au remboursement (3 au plus).
  - **Céder des souvenirs** : 10 niveaux d'XP contre 25 % de remise.
  - **Rendre un service** : un Avis de recherche (boussole) pointe vers une âme fugitive cachée à 150-300 blocs. Elle apparaît à l'approche, s'enfuit, et sa capture donne 50 % de remise et 3 éclats.
  - **Signer et repartir** : retour à l'endroit d'où l'on vient.
- **HUD** : affiche aussi les cœurs en gage et le service en cours.
- Nouvelle commande : `/sursis guichet`.

## Version 0.2 : les Huissiers

- **Arrivée** : à partir de la 2e relance, 2 huissiers (puis un de plus à chaque relance, 4 maximum) apparaissent près du joueur.
- **Saisie** : ils cherchent un conteneur proche avec un objet de valeur, posent un scellé dessus et emportent le meilleur objet. Sans conteneur intéressant, ils fouillent les poches du joueur. Chaque huissier saisit 2 objets puis repart.
- **Scellés** : un conteneur scellé ne s'ouvre pas, ne se casse pas et résiste aux explosions. Des flammes d'âme le signalent.
- **Pot-de-vin** : clic droit sur un huissier avec un diamant ou une émeraude (ou mieux) : toute l'équipe repart.
- **Outrage à agent** : tuer un huissier ajoute 15 âmes à la dette.
- **Levée** : dette soldée = scellés levés (les objets saisis partent à la Salle des ventes depuis la V0.4).
- **HUD** : panneau en haut à gauche (âmes dues, compte à rebours qui clignote, éclats en poche avec barre de progression, relances, alerte huissiers).

### Commandes de test (opérateur)

- `/sursis dette <n>` : fixe la dette
- `/sursis echeance` : fait expirer l'échéance tout de suite
- `/sursis huissiers [n]` : envoie des huissiers (il faut une dette en cours)
- `/sursis solder` : efface la dette, lève les scellés, rend les objets
- `/sursis recouvreur` : envoie le Recouvreur
- `/sursis credit <0-100>` : fixe la note de crédit
- `/sursis guichet` : convocation au Guichet
- `/sursis fin <aucune|affranchi|faucheur|huissier>` : impose une fin
- `/sursis convocation` : donne une Convocation

## Version 0.1

- **Prêt à la mort** : chaque mort ajoute une dette (10 âmes, +5 par mort précédente). L'échéance est fixée à 3 jours Minecraft.
- **Éclats d'âme** : les monstres tués par un joueur en lâchent (60 % de chance).
- **Urne de paiement** : clic droit avec des éclats pour rembourser.
- **Registre des Trépassés** : clic droit pour consulter son dossier.
- **Relances** : échéance dépassée = pénalité de 10 % et un jour de grâce, en boucle.

Tous les chiffres sont réglables dans `serverconfig/sursis-server.toml` (ou via l'écran de config du mod).

### Recettes

- Urne de paiement : 6 deepslate (taillée, polie ou en briques), 1 lanterne (en haut au centre), 1 éclat d'âme (au centre). Tout se trouve à la Surface.
- Registre : livre + os + poche d'encre (sans forme).

## Langue

Le mod est en français quelle que soit la langue du jeu : `en_us.json` est une copie de `fr_fr.json`. La traduction anglaise est conservée dans `extras/en_us.json` (non chargée).

## Lancer le jeu en dev

Il faut un JDK 25 (`JAVA_HOME`).

```
./gradlew runClient     # client de test
./gradlew build         # jar dans build/libs/
./gradlew runGameTestServer   # tests automatiques
./gradlew runTour       # visite guidée en captures (monde run/saves/SursisTour requis)
```

## Feuille de route

| Version | Contenu |
|---|---|
| 1.0.1 | Passe de test en jeu |
| 1.1 | « Le Registre raconte » : l'histoire dans le jeu |
| 1.2 | « Les Archives mortes » : une structure dans le Nether |
| 1.3 | Finitions |
