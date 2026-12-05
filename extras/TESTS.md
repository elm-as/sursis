# Passe de test V1.0.1

À jouer dans l'ordre, dans un monde de test en survie avec les commandes autorisées.
Pour chaque étape : coche si ça marche, sinon note ce qui s'est passé (et une capture si c'est visuel).

Rappel des commandes (opérateur) :
`/sursis dette <n>` · `/sursis echeance` · `/sursis huissiers [n]` · `/sursis solder` · `/sursis recouvreur` ·
`/sursis credit <0-100>` · `/sursis guichet` · `/sursis fin <aucune|affranchi|faucheur|huissier>` · `/sursis convocation`

Astuce : `/gamemode survival` pour tout ce qui implique des dégâts, des huissiers ou la Mort (ils ignorent le mode créatif).

---

## 0. Déjà vérifié par les outils (4 décembre 2026)

**Tests automatiques** (`./gradlew runGameTestServer`, 15 tests, tous verts) :
prêt à la mort et recette de l'Urne débloquée, paiement et note, caution solidaire, part du Faucheur,
fins à la mort (affranchi, huissier), dette gelée d'un huissier, contrat perpétuel (dette effacée, cœur rendu),
couronnement (un affranchi garde son titre), boussole reprise après capture, âme morte sans capture (le service continue),
huissier qui repart sans dette, huissier qui scelle et vide un coffre (commission de l'huissier joueur),
3e victoire contre le Recouvreur (convocation et remise), phases de la Mort et immunité au feu.

**Visite guidée** (`./gradlew runTour`, captures dans `run/screenshots/sursis_*.png`) :
les 5 modèles de face, de profil, en action et de nuit ; le Guichet, la porte scellée, les formulaires
(comptoir, Registre, Affaires définitives, audience) ; le Bureau de la Mort. Elle demande une copie de monde
nommée `SursisTour` dans `run/saves`.

Bugs trouvés et corrigés pendant cette passe :
- le tampon du Greffier **déconnectait le joueur** (code d'événement 63 déjà pris par Minecraft) ; les quatre animations du mod utilisent maintenant 100 à 103 ;
- deux colonnes du Bureau bouchaient l'entrée et le trône ; décalées (le Bureau se reconstruit tout seul dans les mondes existants) ;
- le panneau de dette restait affiché avec F1.

Ce qu'il te reste à juger : les sensations (difficulté, rythme, sons), le multijoueur réel, et les points ci-dessous
que les outils ne couvrent pas (coffre scellé contre une TNT, téléportations du Recouvreur, combat complet contre la Mort).

## 1. Les bases (V0.1, déjà validé, juste un contrôle)
- [ ] Dans un **monde neuf** : ramasser un éclat d'âme débloque la recette de l'Urne dans le livre de recettes.
- [ ] Première mort : arrivée au Guichet, écran noir, titre « Vous êtes mort. », le Greffier explique en 5 répliques. Impossible de bouger pendant ce temps.
- [ ] Puis le **contrat de prêt** s'ouvre : Échap ne le ferme pas, cliquer sur le Greffier le rouvre, aucun moyen de repartir sans signer.
- [ ] Après signature : le comptoir s'ouvre, bouton « Repartir parmi les vivants ». Recettes de l'Urne et du Registre débloquées.
- [ ] Morts suivantes : scène courte (titre avec le n° du prêt, une réplique), contrat résumé à signer.
- [ ] Se déconnecter avant de signer, se reconnecter : le contrat revient.
- [ ] Le HUD en haut à gauche affiche la dette, l'échéance, les éclats en poche.
- [ ] Payer à l'Urne avec des éclats : la dette baisse.

## 2. Les huissiers et les scellés (V0.2)
Prépare un coffre près de toi avec quelques objets de valeur (diamants, fer).
- [ ] `/sursis dette 30` puis `/sursis echeance` deux fois : à la 2e relance, des huissiers arrivent.
- [ ] Ils marchent vers le coffre, donnent un **coup de tampon**, posent un scellé (flammes d'âme dessus) et saisissent un objet.
- [ ] Le coffre scellé ne s'ouvre pas, ne se casse pas, résiste à une TNT.
- [ ] Sans coffre intéressant, ils fouillent tes poches.
- [ ] Leur visite finie, ils **saluent en touchant leur chapeau** et disparaissent.
- [ ] Donner un objet de valeur à un huissier (clic droit) : pot-de-vin, toute la troupe s'en va.
- [ ] Tuer un huissier : amende « outrage à agent » et baisse de la note.
- [ ] `/sursis huissiers` **sans dette** : la commande refuse et explique pourquoi.
- [ ] `/sursis solder` : scellés levés, message sur les objets à la Salle des ventes.
- [ ] Visuel : silhouette, haut-de-forme, registre, yeux violets la nuit, basques qui flottent.

## 3. Le Guichet (V0.3)
- [ ] Clic droit accroupi avec le Registre : tu arrives au Guichet.
- [ ] Clic droit sur le Greffier : il **tamponne** et le formulaire s'ouvre. Sa phrase d'accueil change selon ton dossier (essaie avec `/sursis credit 90`, puis `10`).
- [ ] Avec une mauvaise note : file d'attente avant d'être reçu.
- [ ] Cœur en gage : un cœur en moins, échéance repoussée. `/sursis solder` le rend.
- [ ] Souvenirs : 10 niveaux contre une remise.
- [ ] Aucun dégât possible dans le Guichet, aucun bloc cassable ou posable.
- [ ] « Signer et repartir » : retour à l'endroit d'où tu venais.
- [ ] Visuel : le Greffier écrit, lève la tête quand tu le regardes, visière verte, lunettes.

## 4. La chasse à l'âme fugitive (V0.3, avec les nouveautés)
- [ ] Au comptoir, prendre un service : tu reçois l'avis de recherche (boussole).
- [ ] Le HUD affiche **une flèche et la distance** vers la cachette. La flèche tourne quand tu tournes.
- [ ] Jeter la boussole, revenir au Greffier : il donne un **duplicata**.
- [ ] Arrivé près de la cachette, l'âme apparaît et fuit.
- [ ] La tuer : remise sur la dette, **la boussole disparaît de l'inventaire**.
- [ ] Refaire un service puis « Renoncer au service » : boussole reprise, petite baisse de note.
- [ ] Visuel : translucide, queue de brume, menotte au poignet, regards par-dessus l'épaule en fuite.

## 5. Le Recouvreur et la Salle des ventes (V0.4)
- [ ] `/sursis dette 50` puis `/sursis recouvreur` : barre de boss, il te suit, se téléporte, lance ses chaînes (bras tendu, tu es tiré vers lui).
- [ ] Changer de dimension : il te suit.
- [ ] Le vaincre : remise, baisse de note, message « encore 2 victoires ». Le Registre affiche 1/3.
- [ ] Le vaincre encore deux fois : **convocation** dans le sac.
- [ ] Salle des ventes : racheter un objet saisi.
- [ ] Brise-scellés : lève un scellé.
- [ ] Visuel : colosse voûté, casque, lanterne lumineuse, chaînes qui se balancent.

## 6. Le Registre (V1.0)
- [ ] Clic droit : un **formulaire** s'ouvre au lieu de messages dans le chat (dette, historique, conditions de crédit, victoires contre le Recouvreur).

## 7. Le combat contre la Mort (V1.0)
- [ ] Au Guichet : la porte scellée est visible au fond des archives.
- [ ] Sans convocation (`/sursis fin aucune`, inventaire vide) : « Affaires définitives… » puis audience → refus poli.
- [ ] Avec `/sursis convocation` : la Mort parle (tutoiement), bouton « Entrer dans le Bureau ».
- [ ] Le Bureau : salle ronde, trône, colonnes. On peut y prendre des dégâts.
- [ ] Phase 1 : coups de faux en cercle, téléportations dans ton dos.
- [ ] Phase 2 (2/3 de vie) : réplique, barre violette, Vex « Huissiers spectraux ».
- [ ] Phase 3 (1/3) : yeux rouges, le sablier retire des cœurs, elle accélère.
- [ ] Mourir pendant le combat : réplique moqueuse, tes cœurs te sont rendus.
- [ ] Quitter le Bureau (mourir et ne pas revenir) : au bout de 10 s, la Mort repart.
- [ ] **À deux joueurs** : le second rejoint via « Rejoindre l'audience en cours », la Mort gagne des PV.
- [ ] Victoire : titre « Faucheur », 32 éclats + totem, convocation consommée, retour au Guichet après 20 s.
- [ ] Visuel : capuche, crâne au fond, robe en lambeaux, faux, lévitation, bras levés pour les invocations.

## 8. Les fins (V1.0)
- [ ] **Rachat** : `/sursis fin aucune`, `/sursis credit 70`, dette à 0, 300 éclats → Quittance finale. Titre « Affranchi », mourir ne coûte plus rien et ne convoque plus.
- [ ] **Servitude** : `/sursis fin aucune`, `/sursis credit 5`, `/sursis dette 250` → contrat perpétuel. Dette effacée, titre « Huissier ». Mourir : convocation et service de 60 s avant de pouvoir repartir.
- [ ] **Faucheur** : `/sursis fin faucheur`, mourir : aucun prêt, aucune convocation.
- [ ] Le titre apparaît dans la liste des joueurs (Tab), dans le Registre, et dans le HUD quand celui-ci est affiché (dette, service ou huissiers en cours).

## 9. Multijoueur (si un second joueur est disponible)
- [ ] Caution solidaire : accroupi main vide sur une Urne, choisir le joueur, payer pour lui. Les deux reçoivent un message.
- [ ] Un Faucheur connecté touche 10 % quand un autre rembourse.
- [ ] Un huissier (joueur) connecté touche 2 éclats à chaque saisie chez un autre.
- [ ] Les annonces de fin apparaissent chez tout le monde.

---

## Notes de test

(Écris ici ce qui cloche : étape, ce que tu attendais, ce qui s'est passé.)
