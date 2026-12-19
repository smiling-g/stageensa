// Données de démonstration de l'espace coordinateur.
// À remplacer plus tard par des appels au backend (requêtes SQL d'agrégation, F7.3).

export const YEARS = ["2025-2026", "2026-2027"];
export const CURRENT_YEAR = "2026-2027"; // l'autre année est archivée (lecture seule, RG48)

export const DASHBOARD = {
  "2026-2027": {
    sansEncadrant: 6,
    soutenances: 5,
    kpis: { etudiants: 312, entreprises: 104, offres: 86, conventions: 187 },
    placement: 68,
    evolution: {
      labels: ["Sep", "Oct", "Nov", "Déc", "Jan", "Fév", "Mar", "Avr", "Mai", "Juin"],
      values: [4, 12, 25, 38, 47, 55, 61, 64, 67, 68],
    },
    filieres: [
      { nom: "Génie Informatique", taux: 78, signees: 62, total: 80 },
      { nom: "IID", taux: 72, signees: 54, total: 75 },
      { nom: "Génie Réseaux & Télécoms", taux: 66, signees: 38, total: 58 },
      { nom: "Génie Industriel", taux: 61, signees: 34, total: 56 },
      { nom: "Génie des Procédés", taux: 54, signees: 28, total: 52 },
    ],
    secteurs: [
      { label: "Mines & Phosphates", value: 24 },
      { label: "Informatique & Digital", value: 31 },
      { label: "Industrie", value: 18 },
      { label: "Énergie", value: 12 },
      { label: "Banque & Finance", value: 9 },
      { label: "Autres", value: 10 },
    ],
    villes: [
      { label: "Casablanca", value: 34 },
      { label: "Khouribga", value: 22 },
      { label: "Rabat", value: 18 },
      { label: "Jorf Lasfar", value: 11 },
      { label: "Marrakech", value: 8 },
    ],
    encadrants: [
      { nom: "Pr. Benkirane", charge: 8 },
      { nom: "Pr. El Fassi", charge: 7 },
      { nom: "Pr. Chraibi", charge: 6 },
      { nom: "Pr. Lahlou", charge: 5 },
      { nom: "Pr. Mansouri", charge: 3 },
      { nom: "Pr. Haddad", charge: 2 },
    ],
    alertes: [
      { type: "convention", texte: "Convention non signée : Sara Alaoui chez OCP Group", delai: "Début dans 3 jours" },
      { type: "convention", texte: "Convention non signée : Omar Benali chez CGI Maroc", delai: "Début dans 5 jours" },
      { type: "rapport", texte: "Rapport d'avancement en retard : Yassine El Idrissi", delai: "18 jours sans dépôt" },
      { type: "rapport", texte: "Rapport d'avancement en retard : Salma Tazi", delai: "16 jours sans dépôt" },
    ],
    activite: [
      { texte: "Offre « Data Engineer PFE » validée", quand: "il y a 12 min" },
      { texte: "Compte OCP Group validé", quand: "il y a 1 h" },
      { texte: "Convention CONV-2026-0041 générée", quand: "il y a 3 h" },
      { texte: "Jury constitué pour Amine Kabbaj", quand: "hier" },
    ],
  },
  "2025-2026": {
    sansEncadrant: 0,
    soutenances: 0,
    kpis: { etudiants: 298, entreprises: 91, offres: 77, conventions: 241 },
    placement: 91,
    evolution: {
      labels: ["Sep", "Oct", "Nov", "Déc", "Jan", "Fév", "Mar", "Avr", "Mai", "Juin"],
      values: [6, 18, 34, 49, 62, 73, 81, 86, 90, 91],
    },
    filieres: [
      { nom: "Génie Informatique", taux: 95, signees: 76, total: 80 },
      { nom: "IID", taux: 93, signees: 66, total: 71 },
      { nom: "Génie Réseaux & Télécoms", taux: 90, signees: 50, total: 55 },
      { nom: "Génie Industriel", taux: 88, signees: 47, total: 53 },
      { nom: "Génie des Procédés", taux: 86, signees: 44, total: 51 },
    ],
    secteurs: [
      { label: "Mines & Phosphates", value: 21 },
      { label: "Informatique & Digital", value: 27 },
      { label: "Industrie", value: 16 },
      { label: "Énergie", value: 10 },
      { label: "Banque & Finance", value: 8 },
      { label: "Autres", value: 9 },
    ],
    villes: [
      { label: "Casablanca", value: 30 },
      { label: "Khouribga", value: 20 },
      { label: "Rabat", value: 16 },
      { label: "Jorf Lasfar", value: 9 },
      { label: "Marrakech", value: 6 },
    ],
    encadrants: [
      { nom: "Pr. Benkirane", charge: 8 },
      { nom: "Pr. El Fassi", charge: 8 },
      { nom: "Pr. Chraibi", charge: 7 },
      { nom: "Pr. Lahlou", charge: 7 },
      { nom: "Pr. Mansouri", charge: 6 },
      { nom: "Pr. Haddad", charge: 5 },
    ],
    alertes: [],
    activite: [{ texte: "Année universitaire clôturée et archivée", quand: "juillet 2026" }],
  },
};

const h = (action, motif = "", quand = "02/12/2026 10:15") => ({ qui: "Coordinateur", quand, action, motif });

export const INITIAL_ROWS = {
  comptes: [
    { id: "c1", nom: "TechNova Solutions", secteur: "Informatique & Digital", ville: "Casablanca", responsable: "Hamza Berrada", email: "contact@technova.ma", date: "13/12/2026", status: "EN_ATTENTE", history: [] },
    { id: "c2", nom: "AgriPlus Maroc", secteur: "Agroalimentaire", ville: "Settat", responsable: "Khadija Ouali", email: "rh@agriplus.ma", date: "12/12/2026", status: "EN_ATTENTE", history: [] },
    { id: "c3", nom: "Jorf Energy Services", secteur: "Énergie & Environnement", ville: "Jorf Lasfar", responsable: "Rachid Amrani", email: "stages@jorfenergy.ma", date: "10/12/2026", status: "EN_ATTENTE", history: [] },
    { id: "c4", nom: "OCP Group", secteur: "Mines & Phosphates", ville: "Khouribga", responsable: "Meryem Sebti", email: "contact@ocp-demo.ma", date: "01/12/2026", status: "VALIDEE", history: [h("Validée", "", "02/12/2026 09:40")] },
    { id: "c5", nom: "WebMasters SARL", secteur: "Conseil & Services", ville: "Rabat", responsable: "Anas Idrissi", email: "info@webmasters.ma", date: "28/11/2026", status: "REFUSEE", history: [h("Refusée", "Informations de l'entreprise non vérifiables.", "29/11/2026 14:05")] },
  ],
  offres: [
    { id: "o1", titre: "Data Engineer (PFE)", entreprise: "OCP Group", type: "PFE", duree: "6 mois", dates: "01/02/2027 → 31/07/2027", ville: "Khouribga", places: 3, limite: "10/01/2027", filieres: "IID, Génie Informatique", competences: "Python, SQL, Airflow, Docker", status: "EN_ATTENTE", history: [] },
    { id: "o2", titre: "Développeur Full-Stack React / Spring", entreprise: "TechNova Solutions", type: "STAGE_ETE", duree: "2 mois", dates: "01/07/2027 → 31/08/2027", ville: "Casablanca", places: 2, limite: "30/04/2027", filieres: "IID, Génie Informatique", competences: "React, Spring Boot, PostgreSQL", status: "EN_ATTENTE", history: [] },
    { id: "o3", titre: "Maintenance prédictive IoT", entreprise: "Jorf Energy Services", type: "PFE", duree: "5 mois", dates: "15/02/2027 → 15/07/2027", ville: "Jorf Lasfar", places: 1, limite: "20/01/2027", filieres: "Génie Industriel, IID", competences: "Machine Learning, séries temporelles", status: "EN_ATTENTE", history: [] },
    { id: "o4", titre: "Initiation à l'analyse de données", entreprise: "AgriPlus Maroc", type: "STAGE_INITIATION", duree: "1 mois", dates: "01/07/2027 → 31/07/2027", ville: "Settat", places: 4, limite: "15/05/2027", filieres: "IID", competences: "Excel, Python, Power BI", status: "EN_ATTENTE", history: [] },
    { id: "o5", titre: "Ingénieur Cybersécurité (PFE)", entreprise: "CGI Maroc", type: "PFE", duree: "6 mois", dates: "01/02/2027 → 31/07/2027", ville: "Rabat", places: 2, limite: "05/01/2027", filieres: "Génie Réseaux & Télécoms", competences: "SOC, SIEM, Pentest", status: "VALIDEE", history: [h("Validée", "", "03/12/2026 11:20")] },
    { id: "o6", titre: "Stage Marketing digital", entreprise: "WebMasters SARL", type: "STAGE_ETE", duree: "4 mois", dates: "01/06/2027 → 30/09/2027", ville: "Rabat", places: 1, limite: "01/05/2027", filieres: "IID", competences: "SEO, réseaux sociaux", status: "REFUSEE", history: [h("Refusée", "Durée incompatible avec un stage d'été (2 à 3 mois).", "04/12/2026 16:30")] },
  ],
  conventions: [
    { id: "v1", numero: "", etudiant: "Sara Alaoui", entreprise: "OCP Group", tuteur: "M. Karim Zahidi", sujet: "Pipeline de données pour la maintenance prédictive", periode: "01/02/2027 → 31/07/2027", gratification: 3500, type: "PFE", status: "EN_ATTENTE", history: [] },
    { id: "v2", numero: "", etudiant: "Omar Benali", entreprise: "CGI Maroc", tuteur: "Mme Nadia Fassi", sujet: "Détection d'anomalies réseau par apprentissage automatique", periode: "01/02/2027 → 31/07/2027", gratification: 0, type: "PFE", status: "EN_ATTENTE", history: [] },
    { id: "v3", numero: "", etudiant: "Yassine El Idrissi", entreprise: "TechNova Solutions", tuteur: "M. Adil Rahmouni", sujet: "Développement d'un portail client en React", periode: "01/07/2027 → 31/08/2027", gratification: 2000, type: "STAGE_ETE", status: "EN_ATTENTE", history: [] },
    { id: "v4", numero: "", etudiant: "Salma Tazi", entreprise: "AgriPlus Maroc", tuteur: "Mme Houda Benjelloun", sujet: "Tableau de bord de suivi de production", periode: "01/07/2027 → 31/07/2027", gratification: 0, type: "STAGE_INITIATION", status: "EN_ATTENTE", history: [] },
    { id: "v5", numero: "CONV-2026-0041", etudiant: "Amine Kabbaj", entreprise: "OCP Group", tuteur: "M. Said Lamrani", sujet: "Optimisation de la planification des maintenances", periode: "15/01/2027 → 15/07/2027", gratification: 4000, type: "PFE", status: "VALIDEE", history: [h("Validée", "", "05/12/2026 10:00")] },
  ],
};