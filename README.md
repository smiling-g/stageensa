# NIStage ENSAKH

Application web de gestion des stages de l'ENSA Khouribga, de l'offre de l'entreprise à la note finale.

Mini-projet JEE, filière IID, deuxième année du cycle ingénieur, année universitaire 2026-2027.
Réalisé par **Ichraq ALOUANI** et **Nouhaila ABOUTALEB**, encadrées par le **Pr. Noreddine GHERABI**.

| | |
|---|---|
| Site en ligne | https://stageensa.vercel.app |
| API en ligne | https://stageensa-api.vercel.app/api/health |

> Projet étudiant : les données affichées sont des données de démonstration. Après une période sans visite, la première réponse de l'API peut prendre une vingtaine de secondes.

## Sommaire

1. [Fonctionnalités](#1-fonctionnalités)
2. [Technologies](#2-technologies)
3. [Installation et lancement en local](#3-installation-et-lancement-en-local)
4. [Comptes de démonstration](#4-comptes-de-démonstration)
5. [Tests](#5-tests)
6. [Lancement avec PostgreSQL](#6-lancement-avec-postgresql)
7. [Structure du dépôt](#7-structure-du-dépôt)
8. [Problèmes fréquents](#8-problèmes-fréquents)

## 1. Fonctionnalités

| Profil | Ce qu'il peut faire |
|---|---|
| **Étudiant** | Chercher une offre, postuler, confirmer son choix, suivre sa convention, déposer ses rapports |
| **Entreprise** | Publier des offres, traiter les candidatures, planifier les entretiens, compléter la convention, évaluer le stagiaire |
| **Enseignant** | Encadrer des étudiants, commenter leurs rapports, participer aux jurys, saisir ses notes |
| **Coordinateur** | De filière : valider les offres et les conventions, affecter les encadrants, planifier les soutenances. Général : valider les entreprises, gérer les comptes, les paramètres et les années. Suivre les statistiques |

Des tâches automatiques clôturent les offres, font expirer les acceptations non confirmées et envoient les rappels, chaque nuit à 2 h.

Les 48 règles de gestion du sujet sont appliquées dans la couche service. Le tableau [docs/tracabilite.md](docs/tracabilite.md) indique où se trouve chacune.

**Ajouts au-delà du sujet**

- **Vérification des documents** : un QR code sur chaque convention et chaque procès-verbal permet de contrôler son authenticité sur la page publique `/verifier`.
- **Anti-plagiat** : chaque rapport final est comparé aux rapports déposés avant lui.
- **Observatoire des compétences** : compétences demandées par les entreprises et compétences qui manquent aux étudiants.
- **Nis** : un guide 3D et un chatbot qui répond aux questions sur le site et sur les données de l'utilisateur connecté.
- Offres favorites et recommandées, taux de compatibilité, mot de passe oublié, mode sombre.

## 2. Technologies

| Partie | Technologies |
|---|---|
| Back-end | Java 21, Spring Boot 4.2.1, Spring Security (JWT, BCrypt), Spring Data JPA, Bean Validation, Spring Mail |
| Front-end | React 19, Vite 8, React Router 7, Three.js |
| Base de données | PostgreSQL en ligne, H2 en mémoire en local |
| Documents | OpenPDF (génération des PDF), ZXing (QR code), Apache PDFBox (lecture des PDF) |
| Chatbot | API Groq, facultative |
| Tests | JUnit 5, Mockito |
| Hébergement | Vercel (site et API), Supabase (base) |

## 3. Installation et lancement en local

Ni base de données ni clé ne sont nécessaires : la base H2 est créée en mémoire avec ses données de démonstration.

### Prérequis

- **Git**
- **Java 21** (JDK) : `java -version`
- **Node.js 22.12 ou plus** : `node -v`

Maven n'est pas à installer, il est fourni avec le projet (`mvnw`).

### Étape 1 : récupérer le code

```bash
git clone https://github.com/smiling-g/stageensa.git
cd stageensa
```

### Étape 2 : lancer le back-end (premier terminal)

Windows (PowerShell) :

```powershell
cd backend
.\mvnw.cmd spring-boot:run "-Dspring-boot.run.profiles=local" "-Dspring-boot.run.arguments=--server.port=8081"
```

Linux, macOS ou Git Bash :

```bash
cd backend
./mvnw spring-boot:run -Dspring-boot.run.profiles=local -Dspring-boot.run.arguments=--server.port=8081
```

Le premier lancement télécharge les bibliothèques. Le back-end est prêt quand http://localhost:8081/api/health répond.

### Étape 3 : lancer le front-end (second terminal)

Depuis le dossier `stageensa` :

```bash
cd frontend
npm install
npm run dev
```

Ouvrir ensuite **http://localhost:5173**.

Pour tout arrêter : `Ctrl + C` dans chaque terminal. Les données locales sont recréées à chaque lancement, et aucun e-mail n'est envoyé.

## 4. Comptes de démonstration

Ces comptes fonctionnent **en local seulement**. Leur mot de passe commun est la valeur de `stageensa.demo.mot-de-passe` dans [application-local.properties](backend/src/main/resources/application-local.properties).

Sur la page de connexion, choisir d'abord le bon profil.

| Profil | Adresse | À voir |
|---|---|---|
| Coordinateur général | `coordinateur@ensa.ma` | Vue de toute l'école, entreprises à valider, comptes, paramètres et années |
| Coordinateur de filière | `coord.iid@ensa.ma` | Offres, conventions et soutenances de la filière IID |
| Étudiante, troisième année | `sara.alaoui@usms.ac.ma` | Un entretien prévu et une offre acceptée à confirmer |
| Étudiante, deuxième année | `lina.cherkaoui@usms.ac.ma` | Aucune candidature : idéal pour postuler |
| Étudiante en stage | `rania.bouzidi@usms.ac.ma` | Convention signée et rapports d'avancement |
| Entreprise | `rh@atlasdigital-demo.ma` | Offres, candidatures et stagiaires |
| Enseignant | `enseignant@ensa.ma` | Étudiants encadrés et jury |

Le jeu de démonstration contient 39 étudiants, 12 entreprises, 29 offres et 69 candidatures. Les personnes et les entreprises sont fictives.

## 5. Tests

```bash
cd backend
./mvnw test
```

Sous PowerShell : `.\mvnw.cmd test`. Les 94 tests utilisent une base en mémoire, sans configuration.

Vérifier que le front-end se construit :

```bash
cd frontend
npm run build
```

## 6. Lancement avec PostgreSQL

Sans le profil `local`, l'application lit sa configuration dans des variables d'environnement. **Leurs valeurs ne doivent jamais être écrites dans le dépôt.**

| Variable | Rôle | Nécessaire |
|---|---|---|
| `DB_URL` | Adresse JDBC de la base PostgreSQL | Oui |
| `DB_USER`, `DB_PASSWORD` | Accès à la base | Oui |
| `JWT_SECRET` | Clé de signature des jetons, 32 caractères au moins | Oui en ligne |
| `COORDINATEUR_EMAIL`, `COORDINATEUR_MOT_DE_PASSE` | Premier coordinateur, créé s'il n'en existe aucun | Au premier lancement |
| `DB_POOL_MAX` | Nombre maximum de connexions à la base | Non |
| `CORS_ORIGINES` | Adresses autorisées à appeler l'API | Non |
| `SITE_URL` | Adresse du site, utilisée dans les e-mails | Non |
| `MAIL_ACTIF` | `true` pour envoyer les e-mails | Non |
| `MAIL_HOST`, `MAIL_PORT`, `MAIL_USERNAME`, `MAIL_PASSWORD`, `MAIL_EXPEDITEUR` | Serveur SMTP | Si les e-mails sont actifs |
| `MAIL_REDIRECTION` | Envoie tous les e-mails vers une seule adresse, pour les essais | Non |
| `GROQ_API_KEY` | Clé du chatbot. Sans elle, Nis répond sans IA | Non |
| `ASSISTANT_ACTIF`, `ASSISTANT_FOURNISSEUR`, `ASSISTANT_MODELE` | Réglages du chatbot | Non |

Les tables sont créées au premier démarrage. Côté front-end, `VITE_API_URL` permet d'indiquer une autre adresse d'API.

En ligne, chaque fusion sur `main` redéploie le site et l'API, qui est construite avec [backend/Dockerfile](backend/Dockerfile).

## 7. Structure du dépôt

```
stageensa/
├── backend/                  API Spring Boot
│   └── src/
│       ├── main/java/ma/ensa/backend/   un package par module (offre, candidature, convention…)
│       ├── main/resources/              configuration, logos, fiches du chatbot
│       └── test/                        tests JUnit
├── frontend/                 site React
│   └── src/
│       ├── pages/            pages publiques et espaces des 4 profils
│       ├── components/       guide 3D et chatbot
│       └── services/         appels à l'API
└── docs/
    ├── CONVENTIONS.md        règles de code
    ├── tracabilite.md        règles de gestion : classe et test
    ├── diagrammes/           diagrammes UML (PlantUML et PNG)
    └── rapport/              rapport technique (LaTeX)
```

## 8. Problèmes fréquents

| Problème | Solution |
|---|---|
| `release version 21 not supported` ou erreur sur `JAVA_HOME` | Installer un JDK 21 et faire pointer `JAVA_HOME` vers lui |
| Le back-end s'arrête avec `'url' must start with "jdbc"` | Le profil `local` manque : reprendre la commande de l'étape 2 en entier |
| Le port 8081 est déjà utilisé | Fermer l'autre programme : en local, le site cherche l'API sur ce port |
| Le site s'ouvre mais ne charge aucune donnée | Vérifier que http://localhost:8081/api/health répond et ouvrir le site par `http://localhost:5173` |
| Connexion refusée avec un bon mot de passe | Choisir le profil qui correspond au compte |
| Un fichier est refusé en ligne | La limite est de 4 Mo par envoi (1 Mo pour un logo), imposée par l'hébergement |
