# Traçabilité : cahier des charges → code

Sert de liste de contrôle pendant le développement, puis de **tableau de traçabilité des RG** pour le rapport (partie 3).
Statut : ✅ fait et testé · 🔜 prévu (jour indiqué) · 👤 Nouhaila (plan B : Ichraq/Claude si pas fait au 30/12).
Mis à jour le 22/12/2026, après le Jour 4.

## Règles de gestion

| RG | Règle (résumé) | Où dans le code | Statut |
|---|---|---|---|
| RG1 | E-mail unique, mot de passe BCrypt | `Utilisateur.email` (unique) ; `BCryptPasswordEncoder` (`SecurityConfig`) à l'inscription, à la création et au changement de mot de passe | ✅ |
| RG2 | Un seul rôle par compte | `Utilisateur.role` + héritage JOINED (une sous-classe par rôle) | ✅ |
| RG3 | Entreprise non validée : connexion oui, publication non | `OffreService.soumettre()` | ✅ |
| RG4 | Étudiant rattaché à filière + année ; numéro unique | `Etudiant.numeroEtudiant` (unique), `filiere`, `anneeEtude` | ✅ |
| RG5 | Compte désactivé ne se connecte plus ; compte lié : désactivation, jamais suppression | `AuthService.connexion()` et `UtilisateurCourant.get()` (actif, vérifié à chaque requête) ; `CompteService.supprimer()` | ✅ |
| RG6 | Chacun n'accède qu'à ses données | JWT (`SecurityConfig`, `UtilisateurCourant`) + contrôles de propriété dans chaque service ; comptes filtrés par filière | ✅ |
| RG7 | Une entreprise par offre ; au moins une filière | `Offre.entreprise` ; `OffreService.soumettre()` | ✅ |
| RG8 | Durée selon le type (1-2, 2-3, 4-6 mois) | `OffreService.soumettre()` + paramètres `offre.duree_*` | ✅ |
| RG9 | Cycle de l'offre, refus motivé, correction | `OffreService` : `soumettre`, `valider`, `refuser`, `corriger`, `cloturer` | ✅ |
| RG10 | Date limite > aujourd'hui et < date de début | `OffreService.verifierDateLimite()` | ✅ |
| RG11 | Visible si PUBLIEE et date limite non dépassée | `Offre.estVisible()`, `OffreSpecifications.visibles()` | ✅ |
| RG12 | Offre publiée : seules description et date limite changent | `OffreService.modifier()` | ✅ |
| RG13 | Clôture auto (date limite dépassée ou places pourvues) | `OffreService.cloturerOffresEchues()` + `TachesPlanifiees` ; places : à la confirmation | ✅ |
| RG14 | Offre avec candidature : clôturée, pas supprimée | `OffreService.supprimer()` | ✅ |
| RG15 | Une seule candidature par offre | contrainte unique `candidature(etudiant_id, offre_id)` + service | ✅ |
| RG16 | Offre de sa filière ; PFE = dernière année | `CandidatureService.postuler()`, `Etudiant.estEnDerniereAnnee()` | ✅ |
| RG17 | 5 candidatures actives max | `CandidatureService.postuler()` + paramètre | ✅ |
| RG18 | Cycle de la candidature, retrait avant ACCEPTEE | `CandidatureService` (adaptée : entretien facultatif) | ✅ |
| RG19 | Refus motivé, visible de l'étudiant | `CandidatureService.refuser()` (dès EN_EXAMEN, RG18 adaptée) | ✅ |
| RG20 | Pas plus d'acceptations que de places | `CandidatureService.accepter()` | ✅ |
| RG21 | Entretien dans le futur ; étudiant notifié | `CandidatureService.planifierEntretien()` | ✅ |
| RG22 | Confirmer sous 7 jours ; annulation des autres ; expiration | `CandidatureService.confirmer()` + `TachesPlanifiees` | ✅ |
| RG23 | Un stage confirmé par type et par année | `CandidatureService.confirmer()` | ✅ |
| RG24 | Convention créée à la confirmation (1-1) | `ConventionService.creerDepuis()` ; `Convention.candidature` unique | ✅ |
| RG25 | Contenu obligatoire ; gratification > 0 si prévue | `ConventionService.completer()/soumettre()` | ✅ |
| RG26 | Cycle de la convention, refus motivé, annulation | `ConventionService` | ✅ |
| RG27 | VALIDEE avant la date de début | `ConventionService.valider()` | ✅ |
| RG28 | Alerte J-7 si non signée | `ConventionService.alerterNonSignees()` + `TachesPlanifiees` | ✅ |
| RG29 | SIGNEE non modifiable : avenant | `ConventionService.ajouterAvenant()` | ✅ |
| RG30 | PDF depuis la version validée, numéro CONV-ANNEE-NNNN | `ConventionService.valider()` + générateur PDF (OpenPDF) | ✅ |
| RG31 | Convention SIGNEE : exactement un encadrant et un tuteur | tuteur et encadrant exigés à la signature ; `Affectation.convention` unique | ✅ |
| RG32 | 8 étudiants max par enseignant et par année | `SuiviService.affecter()` + paramètre | ✅ |
| RG33 | Rapport tous les 15 jours ; alerte si retard | `SuiviService.rappelerRapportsEnRetard()` + `TachesPlanifiees` | ✅ |
| RG34 | Dépôt entre début et fin + 15 jours | `SuiviService.deposerRapport()` | ✅ |
| RG35 | Commentaire horodaté, non supprimable | `Commentaire.dateHeure` (non modifiable), aucun endpoint de suppression | ✅ |
| RG36 | Évaluation après la fin, une seule, critères 0-20 | `EvaluationTuteur.convention` unique + service | ✅ |
| RG37 | Soutenance seulement pour les PFE | `SoutenanceService.planifier()` | ✅ |
| RG38 | Rapport final (PDF ≤ 20 Mo) déposé avant de programmer la soutenance ; soutenance après la fin du stage | `SoutenanceService` + paramètre | ✅ |
| RG39 | Jury : 3 enseignants distincts dont l'encadrant | `SoutenanceService.planifier()` | ✅ |
| RG40 | Pas de conflit de salle ni d'enseignant, créneau de 45 min | `SoutenanceService.verifierConflits()` + paramètre | ✅ |
| RG41 | Note PFE = 60 % jury + 40 % tuteur ; autre stage = tuteur | `NoteFinaleService.calculer()` + paramètres | ✅ |
| RG42 | Admis si ≥ 10 ; mentions | `NoteFinaleService` + paramètres (seuil d'admission et seuils des mentions) | ✅ |
| RG43 | Notes verrouillées après PV validé ; modification sur demande motivée | `ProcesVerbal.valide` ; déverrouillage motivé par le coordinateur (historisé) | ✅ |
| RG44 | Changement d'état important : notification + e-mail | `NotificationService.notifier()` (dans l'application) + `EmailService` (e-mail, événements importants) | ✅ |
| RG45 | Validation/refus historisés (qui, quand, motif) | `HistoriqueService.enregistrer()` (offres, candidatures, conventions, PV, comptes entreprises, activation) | ✅ |
| RG46 | Valeurs chiffrées dans une table de paramètres | `Parametre`, `ParametreService` (valeurs par défaut au démarrage) ; `PUT /api/parametres/{cle}` réservé au coordinateur général | ✅ |
| RG47 | Taux de placement = conventions SIGNEE / étudiants de la filière, par année | requête JPQL `COUNT … GROUP BY` dans `TableauDeBordService` ; test `ReglesMetierTest` | ✅ |
| RG48 | Année clôturée : archivée, lecture seule | `AnneeUniversitaire.cloturee` ; contrôle dans les services ; `verifierOuverte()` dans toutes les méthodes qui modifient ; ouverture et clôture par le coordinateur général (`POST /api/annees/{id}/cloturer`) ; sélecteur d'année en lecture seule dans l'interface ; test | ✅ |

## Fonctionnalités

| F | Fonctionnalité | Statut |
|---|---|---|
| F1.1 | Inscription étudiant (vérifiée contre la liste de l'école, importée en CSV) | ✅ J4 (back) |
| F1.2 | Inscription entreprise (en attente) | ✅ J4 (back) |
| F1.3 | Comptes enseignants créés par le coordinateur général (+ coordinateurs, choix de conception) | ✅ J4 (back) |
| F1.4 | Authentification JWT, 4 rôles | ✅ J4 (back) |
| F1.5 | Profil ; étudiant : CV PDF, compétences, liens | ✅ J4 (back) |
| F1.6 | Validation / refus des comptes entreprise | ✅ J4 (back) |
| F1.7 | Activation / désactivation d'un compte | ✅ J4 (back) |
| F2.1 à F2.4 | Offres : création, brouillon/soumission, validation, catalogue filtré paginé | ✅ J1 (back) |
| F3.1 à F3.6 | Candidatures, suivi, traitement, entretien, retrait, confirmation | ✅ J2 (back) |
| F4.1 à F4.5 | Conventions : création auto, complément, validation, PDF, version signée | ✅ J2 (back) |
| F5.1 à F5.4 | Affectation (charge des enseignants), rapports, commentaires, évaluation | ✅ J3 (back) |
| F6.1 à F6.5 | Rapport final, jury, planification sans conflit, notification, notes + mention | ✅ J3 (back) |
| F7.1 | Notifications application + e-mail | ✅ application (`/api/notifications`, cloche) + e-mail pour les événements importants (`EmailService`, Spring Mail, SMTP Resend, envoi après validation de la transaction) |
| F7.2 | Tableau de bord étudiant | ✅ |
| F7.3 | Tableau de bord coordinateur (SQL d'agrégation, graphiques) | ✅ (graphiques : courbe, anneau, barres) |
| F7.4 | Export CSV | ✅ `/api/exports/{etudiants-sans-stage,conventions,soutenances}` (CSV « ; » + BOM pour Excel, filtré par filière RG6 et par année), boutons du tableau de bord ; `ReglesMetierTest` |
| F7.5 | Journal consultable par le coordinateur | ✅ entité `JournalAction`, `/api/journal`, écran Journal |

## Travail demandé (partie B) et livrables

| Exigence | Statut |
|---|---|
| Interface complète pour les 4 profils (modules 1 à 7) | ✅ React, testée dans le navigateur |
| Entités, repositories, services, contrôleurs REST, gestion des erreurs | ✅ |
| RG et cycles de vie dans la couche service | ✅ |
| Sécurité : authentification, rôles, accès aux données | ✅ Spring Security + JWT |
| Tâches planifiées : clôture des offres, expiration des acceptations, rappels | ✅ chaque nuit à 2 h + `POST /api/taches/executer` |
| PDF : **convention ET procès-verbal** | ✅ |
| E-mails de notification | ✅ `EmailService` (Spring Mail) ; désactivé en démo locale |
| Tableau de bord coordinateur par requêtes SQL d'agrégation (filière, secteur, ville) | ✅ |
| Données de démo : ≥ 30 étudiants, 10 entreprises, 25 offres, 60 candidatures | ✅ profil local : 39 étudiants, 11 entreprises (dont 10 validées), 28 offres, 63 candidatures |
| Tests (JUnit 5 / Mockito recommandés) + tests Postman | ✅ 33 tests JUnit 5 / Mockito (RG1, RG5, RG6, RG11, RG15 à RG17, RG41, RG42, RG47, RG48, F1.6, F2.4, F7.1, F7.4, F7.5, mot de passe oublié, favoris, compatibilité) |
| README (installation et exécution) | 👤 |
| Diagrammes D1, D3 (S1, S2, S3), D4 | 👤 |
| Diagrammes D2, D5 | ✅ (D2 à mettre à jour à la fin : entités `Fichier` et `EtudiantReference`, champs ajoutés, `JournalAction`) |
| Rapport (7 parties, dont ce tableau de traçabilité) | Ichraq, 31/12 → 04/01 |

## Choix de conception à justifier dans le rapport

- Fichiers stockés en base (`Fichier`, colonne bytea) : Vercel n'a pas de disque permanent. Remplace les attributs `chemin...` du D2.
- Premier coordinateur créé au démarrage à partir de variables d'environnement ; ce coordinateur général crée ensuite les comptes enseignants (F1.3) et coordinateurs.
- Inscription étudiant vérifiée contre la liste de l'école (numéro + e-mail), comme prévu dans le front.
- Pas de statut CONFIRMEE (RG18) : `Candidature.dateConfirmation`. Statut EXPIREE ajouté pour RG22.
- Note finale portée par `Convention` (tous les stages ont une note, RG37, RG41).
- **Adaptation de RG18** (autorisée par le prof pour les changements simples et plus logiques) : l'entretien est facultatif. Dès l'examen du dossier (EN_EXAMEN), l'entreprise peut accepter une candidature sur la base du CV et de la lettre de motivation (RG20 toujours vérifiée), ou la refuser, toujours avec un motif (RG19). Le D5 Candidature est mis à jour en conséquence.
- Le tuteur n'a pas de compte (le sujet prévoit 4 profils) : il commente les rapports et évalue le stage par le compte de son entreprise (RG35, F5.4).
- Une candidature acceptée doit toujours être confirmée, même si c'est la seule : la convention naît de la confirmation (RG24), et sans confirmation l'acceptation expire après 7 jours (RG22).
- Petits contrôles logiques ajoutés : les notes du jury se saisissent à partir du début de la soutenance ; l'alerte RG28 va au coordinateur, et aussi à l'étudiant et à l'entreprise ; un stage dont la convention n'est pas SIGNEE au début ne peut plus être signé (RG27).
- Liste de l'école (`EtudiantReference`) : le coordinateur l'importe en CSV ; un étudiant ne s'inscrit que si son numéro et son e-mail y figurent. Numéro, filière et année d'étude (F1.1, RG4) viennent donc de l'école et ne sont pas saisis à la main.
- Sécurité : jeton JWT signé (HMAC-SHA256) sans session ; clé `JWT_SECRET`, premier coordinateur `COORDINATEUR_EMAIL` / `COORDINATEUR_MOT_DE_PASSE`, tous en variables d'environnement. Le compte est relu à chaque requête : une désactivation agit tout de suite (RG5).
- Le D2 est à compléter à la fin avec les entités `Fichier` et `EtudiantReference`.

## Vérification de fin de journée

- 22/12/2026 (jours 1 à 3) : relecture du sujet règle par règle. Corrigé : RG6 (un enseignant ne voit que les conventions de ses étudiants encadrés ou de ses jurys), RG30 (format des numéros des données de démo), RG38 (le rapport final n'exige plus la fin du stage, seule la soutenance a lieu après), RG46 (seuils des mentions passés en paramètres).
- 22/12/2026 (jour 4) : relecture complète du sujet (objectifs, acteurs, concepts, F1 à F7, RG1 à RG48, travail demandé, technologies, livrables). Module 1 complet côté back. Ajouté pendant la vérification : endpoint des paramètres pour le coordinateur (RG46). Reste prévu : tableaux de bord, journal, notifications consultables, clôture d'année, données de démo, tests (J5) ; interface (J6) ; e-mails, CSV, README, D1, D3, D4 (Nouhaila) ; mise à jour du D2.
- 22/12/2026 (jours 5 et 6) : relecture complète du sujet. Module 7 fait (sauf e-mail et CSV : Nouhaila), RG47 et RG48 complets, données de démo conformes, 16 tests, interface des 4 profils testée dans le navigateur. Corrigé pendant la vérification : une 10e entreprise validée dans la démo, liste des soutenances à planifier limitée aux stages terminés ou avec rapport final (RG38), jeton périmé envoyé à la connexion. Nom affiché : NIStage ENSAKH (NI = Nouhaila et Ichraq). Ajouts visuels hors sujet : animations (sans changement de règle).

## Valeurs ajoutées (hors cahier des charges, aucune règle modifiée)

| Fonctionnalité | Où | Test |
|---|---|---|
| Offres favorites de l'étudiant | entité `OffreFavorite`, `/api/favoris`, cœur sur les offres, onglet « Mes favoris » | `FonctionnalitesBonusTest` |
| Taux de compatibilité étudiant / offre (compétences) | `Compatibilite.taux`, colonne côté entreprise, pastille et tri côté étudiant | `FonctionnalitesBonusTest` |
| Case « Autre » des compétences (offres et profils) : ajout sans doublon, proposé à tous après publication de l'offre | `CompetenceService`, `ChoixCompetences.jsx` | `AutresCompetencesTest` |
| Fiche d'évaluation du stagiaire en PDF (notes du tuteur, moyenne, appréciation, signature, cachet, QR code), pour l'étudiant et le coordinateur de sa filière | `FicheEvaluationService`, `FicheEvaluationPdfService`, `/api/suivi/conventions/{id}/fiche-evaluation` | `NouvellesReglesTest`, `CoherenceDonneesDemoTest` |
| Comptes à rebours des échéances (confirmation RG22, date limite, entretiens) | composant `Rebours` | navigateur |
| Mode sombre mémorisé | bouton lune/soleil, variables CSS | navigateur |
| Animations (transitions, cascade, compteurs, confettis) | `Espace.css`, `ui.jsx` | navigateur |
| Filières réelles de l'ENSA Khouribga et départements | `ReferentielInitial` (tous environnements) | `ReglesMetierTest` |
| Mot de passe oublié (lien par e-mail, 30 min, usage unique, empreinte SHA-256) | `MotDePasseOublieService`, pages `/mot-de-passe-oublie` et `/reinitialiser-mot-de-passe` | `MotDePasseEtFiltreTest` |
| Filtre « entreprise » du catalogue (complète F2.4) et recherche par nom d'entreprise | `/api/offres/entreprises`, liste déroulante | `MotDePasseEtFiltreTest` |
| Comptes enseignants, entreprises et coordinateurs gérés par le coordinateur général seulement (une filière gère les comptes de ses étudiants) ; coordinateur principal jamais supprimé ni désactivé | `CompteService.verifierGestion` | `ReglesMetierTest`, `DroitsCoordinateursTest` |
| Conventions, encadrants, soutenances et PV : décision du coordinateur de la filière ; le coordinateur général consulte. Sans coordinateur actif dans la filière, le général est notifié | `UtilisateurCourant.coordinateurDeFiliere`, `NotificationService.notifierCoordinateurs` | `DroitsCoordinateursTest` |
| Import CSV de la liste de l'école : pas de doublon (numéro mis à jour, e-mail déjà pris refusé), pas d'étudiant d'une autre filière (RG6) | `CompteService.importerListe` | `DroitsCoordinateursTest` |
| Représentant de l'école sur les conventions et les PV : le coordinateur général (nom, signature, cachet) ; le coordinateur de filière signe aussi, sans cachet | `SignatureService.representantEcole`, `SignatureService.filiere`, `ConventionPdfService`, `ProcesVerbalPdfService` | `NouvellesReglesTest`, `DroitsCoordinateursTest` |
| Paramètres, ouverture et clôture d'une année : coordinateur général seulement | `UtilisateurCourant.coordinateurGeneral` | `DroitsCoordinateursTest` |
| Confirmation avant déconnexion ; session gardée en revenant à l'accueil | `EspaceLayout`, `Navbar` | navigateur |
| Hypothèse F1.6 : comptes entreprises validés par le coordinateur général seul (une entreprise n'a pas de filière, RG7) ; les coordinateurs de filière consultent | `UtilisateurCourant.coordinateurGeneral`, `NotificationService.notifierCoordinateurGeneral` | `ReglesMetierTest` |
| Création des comptes coordinateurs réservée au coordinateur général | `CompteService.creerCoordinateur` | `ReglesMetierTest` |
| F7.1 : e-mail seulement pour les événements importants (18 types), les autres restent dans la cloche | `EmailService.IMPORTANTS` | `MotDePasseEtFiltreTest` |
| Statistiques réelles sur la page d'accueil (au lieu de chiffres fixes) | `/api/statistiques-publiques` | navigateur |
