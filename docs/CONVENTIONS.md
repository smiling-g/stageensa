# Conventions de code : Stage-NI-ENSAKH

Ces règles servent à ce que le code d'Ichraq et celui de Nouhaila se ressemblent et ne se marchent pas dessus. Elles sont **proposées par Claude et validées par le binôme** (ce ne sont pas des règles du prof). Toute modification se discute à deux, puis se met à jour dans ce fichier.

Version 3, 22 décembre 2026.

---

## 1. Organisation des packages (back-end)

Package de base : `ma.ensa.backend`. On découpe **par module**, pas par type de fichier, pour que chacune travaille dans ses propres dossiers.

| Package | Contenu | Propriétaire |
|---|---|---|
| `commun` | `BusinessException`, gestionnaire d'erreurs global, utilitaires | Ichraq (petite PR au début) |
| `referentiel` | `Filiere`, `AnneeUniversitaire`, `Competence`, `Salle` | Nouhaila |
| `utilisateur` | `Utilisateur`, `Etudiant`, `Enseignant`, `Entreprise`, `Coordinateur`, `Role`, `TuteurEntreprise`, sécurité | Nouhaila |
| `offre` | `Offre`, `TypeOffre`, `StatutOffre` | Ichraq |
| `candidature` | `Candidature`, `PieceJointe`, `Entretien`, `StatutCandidature`, `TypePiece` | Ichraq |
| `convention` | `Convention`, `Avenant`, `StatutConvention` | Ichraq |
| `suivi` | `Affectation`, `RapportAvancement`, `Commentaire`, `EvaluationTuteur`, `CritereEvaluation`, `NoteCritere` | Nouhaila |
| `soutenance` | `RapportFinal`, `Soutenance`, `Jury`, `MembreJury`, `RoleJury`, `ProcesVerbal`, `Mention` | Nouhaila |
| `transversal` | `Notification`, `Parametre`, `HistoriqueValidation`, `Decision` | à répartir (proposition : Ichraq) |

Dans chaque package de module, un fichier par rôle, avec le nom du module :
`Offre.java`, `OffreRepository.java`, `OffreService.java`, `OffreController.java`, et un sous-dossier `dto/` (exemple : `dto/OffreRequest.java`, `dto/OffreResponse.java`).

Les noms de classes, de champs et de méthodes sont **en français**, comme dans le diagramme de classes (`postuler()`, `accepter()`, `confirmer()`).

---

## 2. Entités JPA

- **Identifiants** : `Long id`, avec `@GeneratedValue(strategy = GenerationType.IDENTITY)` (auto-incrément de PostgreSQL). Tout le monde utilise la même stratégie.
- **Énumérations** : toujours `@Enumerated(EnumType.STRING)` (texte lisible dans Supabase, pas un numéro).
  - ⚠️ **Piège à connaître** : avec PostgreSQL, Hibernate peut créer une *contrainte de vérification* qui liste les valeurs de l'énumération. `ddl-auto=update` **ne met pas à jour** cette contrainte. Si on ajoute plus tard une valeur à une énumération (par exemple un nouveau statut), il faudra supprimer l'ancienne contrainte dans Supabase. **Les valeurs des énumérations sont donc figées dès maintenant** (voir les diagrammes D5). À vérifier dans Supabase au premier lancement : onglet de la table, section des contraintes.
- **Dates** : `LocalDate` et `LocalDateTime`. **Montants** : `BigDecimal`. **Booléens** : `boolean`.
- **Relations** :
  - Toujours `fetch = FetchType.LAZY` sur les `@ManyToOne` (par défaut c'est EAGER, ce qui charge trop de données).
  - **Relations dans un seul sens** autant que possible : la classe « enfant » porte la clé étrangère (`Candidature` a un `@ManyToOne Offre`). On n'ajoute le sens inverse que si on en a vraiment besoin.
  - Compositions du diagramme (`PieceJointe`, `Commentaire`, etc.) : `cascade = CascadeType.ALL` et `orphanRemoval = true`.
- **Héritage de `Utilisateur`** : `@Inheritance(strategy = InheritanceType.JOINED)` (une table `utilisateur` commune + une table par sous-classe). C'est le plus clair pour le rapport et pour l'unicité de `numeroEtudiant` (RG4). Décision de Nouhaila, à confirmer avant d'écrire l'entité.
- **Mots réservés SQL** : ne jamais nommer une classe ou un champ `user`, `order`, `group`, `limit`, `table`. C'est pour cela que la classe s'appelle `Utilisateur`.
- **Lombok** (depuis le 22/12) : `@Getter @Setter @NoArgsConstructor` sur les entités, pour ne pas écrire des centaines de getters/setters. Jamais `@Data` sur une entité (problèmes avec les relations JPA).

---

## 3. Services (règles de gestion)

- **Toutes les règles de gestion sont dans la couche service**, jamais dans les contrôleurs (exigence du sujet). Chaque règle appliquée est citée en commentaire : `// RG15 : une seule candidature par offre`.
- Les méthodes du service portent les **mêmes noms que les transitions des diagrammes d'états** : `soumettre()`, `valider()`, `refuser(motif)`, `cloturer()`, `confirmer()`, etc.
- `@Transactional` sur les méthodes qui modifient plusieurs choses (par exemple `confirmer()`, qui annule d'autres candidatures et crée la convention).
- Une règle violée lève une `BusinessException` avec un message clair en français.
- **Valeurs chiffrées** (5 candidatures actives, 7 jours, 8 étudiants par encadrant, durées par type, 60/40) : **jamais en dur**. On les lit dans la table de paramètres (`ParametreService`), clé de la forme `candidature.max_actives` (RG46).
- Les actions importantes écrivent dans `HistoriqueValidation` (RG45) et déclenchent une notification (RG44).

---

## 4. API REST

- **URL** : toutes sous `/api/`, ressource au pluriel : `/api/offres`, `/api/candidatures`, `/api/conventions`, `/api/utilisateurs`.
- **Verbes** : `GET` (lire), `POST` (créer), `PUT` (modifier), `DELETE` (supprimer).
- **Transitions d'état** : une action = une URL, avec le même nom que la transition du diagramme.
  Exemples : `POST /api/offres/{id}/soumettre`, `POST /api/offres/{id}/valider`, `POST /api/offres/{id}/refuser`, `POST /api/candidatures/{id}/confirmer`.
  On ne change **jamais** un statut directement par un `PUT` : le service contrôle la transition.
- **DTO** : le back ne renvoie **jamais** une entité directement. On utilise des `record` Java (très courts) : `OffreRequest` pour ce qui entre, `OffreResponse` pour ce qui sort. Raisons : ne jamais exposer `motDePasse`, éviter les boucles infinies entre entités liées, et garder le contrôle de ce que voit le front. La conversion entité ↔ DTO se fait à la main dans le service.
- **Validation** : annotations Bean Validation (`@NotBlank`, `@NotNull`, `@Positive`, `@Valid`) sur les DTO d'entrée.
- **Codes HTTP** : `200` OK, `201` créé, `400` données invalides, `403` rôle non autorisé, `404` introuvable, `409` règle de gestion violée (transition interdite, doublon, quota dépassé).
- **Format des erreurs** (JSON) :
  ```json
  { "status": 409, "message": "Vous avez déjà postulé à cette offre (RG15)", "date": "2026-12-20T15:00:00" }
  ```
- Les dates sont envoyées au format ISO 8601 (`2027-01-04` ou `2027-01-04T10:30:00`).

---

## 5. Sécurité

- Les mots de passe sont stockés avec **BCrypt**, jamais en clair, et **ne sont jamais renvoyés par l'API** (RG1).
- Le contrôle d'accès (qui a le droit de faire quoi, RG6) est configuré par Nouhaila dans Spring Security. Les contrôleurs d'Ichraq indiquent le rôle attendu pour chaque URL dans le contrat d'API.
- Spring Security **n'est pas encore ajouté** au projet (il verrouille toutes les routes). Nouhaila l'ajoute avec le login, dans une PR dédiée, en laissant `/api/health` ouvert. D'ici là, on teste avec Postman sans connexion.
- Aucun mot de passe, clé ou fichier `.env` dans Git (le dépôt est public).

---

## 6. Front-end (React)

- Chacune crée ses pages dans son **propre dossier** : `frontend/src/pages/<module>/`.
- Les appels à l'API sont dans `frontend/src/services/<module>.js` (comme `auth.js`, `register.js`).
- Les fichiers partagés (`App.jsx`, routes) ne se modifient qu'en **petites PR**, et on prévient l'autre.
- **Casse des noms de fichiers** : on respecte exactement les majuscules (`Login.jsx`), car Vercel (Linux) distingue majuscules et minuscules, pas Windows.
- Avant chaque push qui touche au front : `npm run build` doit réussir.

---

## 7. Outils et dépendances

- **Lombok : utilisé depuis le 22/12.** Eclipse doit l'avoir installé une fois (`java -jar lombok.jar`, puis choisir Eclipse), sinon le code apparaît en erreur dans l'éditeur (Maven, lui, compile toujours).
- **`pom.xml`** : fichier qui crée le plus de conflits. Un ajout de dépendance = **une petite PR dédiée**, et on prévient l'autre. Dépendances prévues : Spring Security (Nouhaila), OpenPDF, Spring Mail, Springdoc (Swagger).
- **Postman** : chaque endpoint est testé avant la PR. On peut exporter la collection dans `docs/postman/` pour la partager.
- `spring.jpa.hibernate.ddl-auto=update` : **ne jamais changer**. Ne jamais supprimer ni vider les tables de Supabase.

---

## 8. Git

- **Jamais de travail direct sur `main`.** Une branche par tâche : `feature/nom-de-la-tache`, `docs/...` pour la documentation.
- Rythme : `git checkout main` → `git pull` → `git checkout -b feature/...` → travail → `git add` → `git commit` → `git push -u origin feature/...` → **Pull Request** → relecture rapide par l'autre → **Merge**.
- Chaque fusion dans `main` met le site en ligne : **ne jamais fusionner du code cassé**. Avant une PR : le back démarre sans erreur et le front passe `npm run build`.
- Une entité commune (voir le tableau de la section 1) ne se modifie qu'**après avoir prévenu** la propriétaire.
- Messages de commit courts et clairs, en français : « Ajout de l'entité Offre ».

---

## 9. Ordre d'écriture des entités (dépendances croisées)

Les deux parties dépendent l'une de l'autre, dans les deux sens :

1. **Nouhaila** : entités de base (`referentiel` et `utilisateur`). Les entités d'Ichraq en dépendent (`Offre` → `Entreprise`, `Candidature` → `Etudiant`).
2. **Ichraq** : `Offre`, `Candidature` et `Convention` (entités et énumérations seulement). Les modules de Nouhaila en dépendent : `suivi` et `soutenance` pointent tous vers `Convention`.
3. Ensuite, chacune développe ses services, contrôleurs et écrans **en parallèle**.

Objectif : les entités des deux côtés sont fusionnées dans `main` **avant le 24 décembre**.
