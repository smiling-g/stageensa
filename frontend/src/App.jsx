import { lazy, Suspense } from "react";
import { BrowserRouter, Routes, Route, Link, Navigate } from "react-router-dom";
import { getSession } from "./services/api";
import Home from "./pages/home/Home";
// three.js n'est chargé que sur la page qui en a besoin
const ApercuAvatar = lazy(() => import("./pages/apercu/ApercuAvatar"));
import GuideNis from "./components/GuideNis";
import Login from "./pages/login/Login";
import { MotDePasseOublie, ReinitialiserMotDePasse } from "./pages/login/MotDePasse";
import Register from "./pages/register/Register";
import Verifier from "./pages/verifier/Verifier";
import EspaceLayout from "./pages/espace/EspaceLayout";
import Notifications from "./pages/espace/Notifications";
import Profil from "./pages/espace/Profil";
// Étudiant
import TableauEtudiant from "./pages/etudiant/TableauEtudiant";
import OffresEtudiant from "./pages/etudiant/Offres";
import CandidaturesEtudiant from "./pages/etudiant/Candidatures";
import ConventionEtudiant from "./pages/etudiant/Convention";
import SuiviEtudiant from "./pages/etudiant/Suivi";
// Entreprise
import TableauEntreprise from "./pages/entreprise/TableauEntreprise";
import MesOffres from "./pages/entreprise/MesOffres";
import CandidaturesEntreprise from "./pages/entreprise/Candidatures";
import ConventionsEntreprise from "./pages/entreprise/Conventions";
import SuiviEntreprise from "./pages/entreprise/Suivi";
// Enseignant
import TableauEnseignant from "./pages/enseignant/TableauEnseignant";
import MesEtudiants from "./pages/enseignant/MesEtudiants";
import Jurys from "./pages/enseignant/Jurys";
// Coordinateur
import Dashboard from "./pages/coordinator/Dashboard";
import Validations from "./pages/coordinator/Validations";
import Encadrement from "./pages/coordinator/Encadrement";
import Soutenances from "./pages/coordinator/Soutenances";
import Observatoire from "./pages/coordinator/Observatoire";
import CentrePlagiat from "./pages/espace/CentrePlagiat";
import VerifierEspace from "./pages/espace/VerifierEspace";
import { Annees, Journal, ListeEcole, Parametres, Utilisateurs } from "./pages/coordinator/Gestion";

function Introuvable() {
  return (
    <div style={{ minHeight: "100vh", display: "grid", placeItems: "center", fontFamily: "system-ui", textAlign: "center" }}>
      <div>
        <h1 style={{ color: "#b91f1f" }}>Page introuvable</h1>
        <Link to="/">← Retour à l'accueil</Link>
      </div>
    </div>
  );
}

// Connexion et inscription réservées aux visiteurs : un utilisateur déjà connecté est renvoyé vers son espace.
// Pour changer de compte, il faut d'abord se déconnecter.
function VisiteurSeulement({ children }) {
  const session = getSession();
  return session ? <Navigate to={`/espace/${session.role}`} replace /> : children;
}

const communs = (
  <>
    <Route path="notifications" element={<Notifications />} />
    <Route path="profil" element={<Profil />} />
  </>
);

export default function App() {
  return (
    <BrowserRouter>
      <GuideNis />
      <Routes>
        <Route path="/" element={<Home />} />
        <Route path="/apercu-avatar" element={<Suspense fallback={null}><ApercuAvatar /></Suspense>} />
        <Route path="/login" element={<VisiteurSeulement><Login /></VisiteurSeulement>} />
        <Route path="/mot-de-passe-oublie" element={<MotDePasseOublie />} />
        <Route path="/reinitialiser-mot-de-passe" element={<ReinitialiserMotDePasse />} />
        {/* Ajout : vérification publique des documents officiels (QR code) */}
        <Route path="/verifier" element={<Verifier />} />
        <Route path="/verifier/:code" element={<Verifier />} />
        <Route path="/register" element={<VisiteurSeulement><Register /></VisiteurSeulement>} />
        <Route path="/register/:role" element={<VisiteurSeulement><Register /></VisiteurSeulement>} />

        <Route path="/espace/etudiant" element={<EspaceLayout role="etudiant" />}>
          <Route index element={<TableauEtudiant />} />
          <Route path="offres" element={<OffresEtudiant />} />
          <Route path="candidatures" element={<CandidaturesEtudiant />} />
          <Route path="convention" element={<ConventionEtudiant />} />
          <Route path="suivi" element={<SuiviEtudiant />} />
          {communs}
        </Route>

        <Route path="/espace/entreprise" element={<EspaceLayout role="entreprise" />}>
          <Route index element={<TableauEntreprise />} />
          <Route path="offres" element={<MesOffres />} />
          <Route path="candidatures" element={<CandidaturesEntreprise />} />
          <Route path="conventions" element={<ConventionsEntreprise />} />
          <Route path="suivi" element={<SuiviEntreprise />} />
          {communs}
        </Route>

        <Route path="/espace/enseignant" element={<EspaceLayout role="enseignant" />}>
          <Route index element={<TableauEnseignant />} />
          <Route path="etudiants" element={<MesEtudiants />} />
          <Route path="soutenances" element={<Jurys />} />
          <Route path="anti-plagiat" element={<CentrePlagiat />} />
          <Route path="verifier" element={<VerifierEspace />} />
          {communs}
        </Route>

        <Route path="/espace/coordinateur" element={<EspaceLayout role="coordinateur" />}>
          <Route index element={<Dashboard />} />
          <Route path="comptes" element={<Validations type="comptes" />} />
          <Route path="offres" element={<Validations type="offres" />} />
          <Route path="conventions" element={<Validations type="conventions" />} />
          <Route path="encadrement" element={<Encadrement />} />
          <Route path="soutenances" element={<Soutenances />} />
          <Route path="observatoire" element={<Observatoire />} />
          <Route path="anti-plagiat" element={<CentrePlagiat />} />
          <Route path="verifier" element={<VerifierEspace />} />
          <Route path="utilisateurs" element={<Utilisateurs />} />
          <Route path="liste-ecole" element={<ListeEcole />} />
          <Route path="parametres" element={<Parametres />} />
          <Route path="annees" element={<Annees />} />
          <Route path="journal" element={<Journal />} />
          {communs}
        </Route>

        <Route path="*" element={<Introuvable />} />
      </Routes>
    </BrowserRouter>
  );
}
