// Service d'inscription (MODE DÉMO).
// À remplacer plus tard par des appels au backend Spring Boot :
//   POST /api/auth/verify-student   { numero, email }   -> infos de la liste de référence ou 404
//   POST /api/auth/register/student { numero, email, password }
//   POST /api/auth/register/company { raisonSociale, secteur, ville, responsable, email, password }

const wait = (ms) => new Promise((r) => setTimeout(r, ms));

// Liste de référence (ce que le coordinateur importera par CSV).
// annee = année d'étude ; derniereAnnee = vrai pour les étudiants éligibles au PFE (RG16).
const DEMO_STUDENTS = [
  { numero: "2201234", nom: "Alaoui", prenom: "Sara", email: "sara.alaoui@usms.ac.ma", filiere: "IID", annee: 5, derniereAnnee: true },
  { numero: "2201235", nom: "Benali", prenom: "Omar", email: "omar.benali@usms.ac.ma", filiere: "IID", annee: 5, derniereAnnee: true },
  { numero: "2301101", nom: "El Idrissi", prenom: "Yassine", email: "yassine.elidrissi@usms.ac.ma", filiere: "IID", annee: 4, derniereAnnee: false },
  { numero: "2301102", nom: "Tazi", prenom: "Salma", email: "salma.tazi@usms.ac.ma", filiere: "GINF", annee: 4, derniereAnnee: false },
];

const registeredEmails = new Set(["contact@ocp-demo.ma"]);
const registeredStudents = new Set();

const norm = (v) => v.trim().toLowerCase();

export async function verifyStudent({ numero, email }) {
  await wait(600);
  const s = DEMO_STUDENTS.find((x) => x.numero === numero.trim() && norm(x.email) === norm(email));
  return s ? { nom: s.nom, prenom: s.prenom, filiere: s.filiere, annee: s.annee, derniereAnnee: s.derniereAnnee } : null;
}

export async function registerStudent({ numero, email }) {
  await wait(900);
  const info = await verifyStudent({ numero, email });
  if (!info) throw new Error("Numéro étudiant ou e-mail non reconnu dans la liste de l'école.");
  if (registeredStudents.has(numero.trim())) throw new Error("Un compte existe déjà pour ce numéro étudiant.");
  registeredStudents.add(numero.trim());
  return { ...info, email: norm(email) };
}

export async function registerCompany({ email }) {
  await wait(900);
  if (registeredEmails.has(norm(email))) throw new Error("Cette adresse e-mail est déjà utilisée.");
  registeredEmails.add(norm(email));
  return { email: norm(email), statut: "EN_ATTENTE" };
}

export const SECTEURS = [
  "Mines & Phosphates",
  "Industrie & Production",
  "Informatique & Digital",
  "Énergie & Environnement",
  "BTP & Immobilier",
  "Banque, Finance & Assurance",
  "Télécommunications",
  "Logistique & Transport",
  "Agroalimentaire",
  "Conseil & Services",
  "Autre",
];

export const VILLES = [
  "Khouribga", "Casablanca", "Rabat", "Marrakech", "Tanger", "Fès", "Béni Mellal",
  "Settat", "Agadir", "Kénitra", "Meknès", "Oujda", "Jorf Lasfar", "Autre",
];