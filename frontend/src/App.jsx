import { BrowserRouter, Routes, Route, Link, useParams } from "react-router-dom";
import Home from "./pages/home/Home";
import Login from "./pages/login/Login";
import Register from "./pages/register/Register";
import CoordinatorLayout, { ComingSoon } from "./pages/coordinator/CoordinatorLayout";
import Dashboard from "./pages/coordinator/Dashboard";
import Validations from "./pages/coordinator/Validations";

// Pages provisoires, le temps de construire les vraies
function Soon({ title }) {
  return (
    <div style={{ minHeight: "100vh", display: "grid", placeItems: "center", fontFamily: "system-ui", textAlign: "center" }}>
      <div>
        <h1 style={{ color: "#b91f1f" }}>{title}</h1>
        <p>Cette page sera construite prochainement.</p>
        <Link to="/">← Retour à l'accueil</Link>
      </div>
    </div>
  );
}

function Espace() {
  const { role } = useParams();
  return <Soon title={`Espace ${role}`} />;
}

export default function App() {
  return (
    <BrowserRouter>
      <Routes>
        <Route path="/" element={<Home />} />
        <Route path="/login" element={<Login />} />
        <Route path="/espace/coordinateur" element={<CoordinatorLayout />}>
          <Route index element={<Dashboard />} />
          <Route path="comptes" element={<Validations type="comptes" />} />
          <Route path="offres" element={<Validations type="offres" />} />
          <Route path="conventions" element={<Validations type="conventions" />} />
          <Route path="*" element={<ComingSoon />} />
        </Route>
        <Route path="/espace/:role" element={<Espace />} />
        <Route path="/register" element={<Register />} />
        <Route path="/register/:role" element={<Register />} />
        <Route path="*" element={<Soon title="Page introuvable" />} />
      </Routes>
    </BrowserRouter>
  );
}