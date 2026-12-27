// F7.1 : notifications dans l'application (RG44).
import { useOutletContext } from "react-router-dom";
import { api } from "../../services/api";
import { Bouton, Carte, Chargement, EnTete, fmtDateHeure, useApi, useToast } from "./ui";
import { libelle } from "./libelles";

export default function Notifications() {
  const { rafraichir } = useOutletContext();
  const etat = useApi("/api/notifications");
  const { action, element } = useToast();
  const lire = async (id) => {
    await action(() => api.post(`/api/notifications/${id}/lue`));
    etat.recharger();
    rafraichir();
  };
  return (
    <>
      <EnTete titre="Notifications" sous="Chaque changement d'état important vous est signalé ici.">
        <Bouton variante="primary" icone="check" onClick={async () => (await action(() => api.post("/api/notifications/tout-lire"), "Tout est marqué comme lu."), etat.recharger(), rafraichir())}>
          Tout marquer comme lu
        </Bouton>
      </EnTete>
      <Carte>
        <Chargement etat={etat}>
          {(liste) =>
            liste.length === 0 ? (
              <p className="co-empty co-empty--big">Aucune notification pour le moment.</p>
            ) : (
              <ul className="es-timeline">
                {liste.map((n) => (
                  <li key={n.id} style={n.lue ? { opacity: 0.7 } : { borderColor: "#f3c4c4", background: "#fffafa" }}>
                    <header>
                      <strong>{n.message}</strong>
                      {!n.lue && <Bouton onClick={() => lire(n.id)}>Marquer comme lue</Bouton>}
                    </header>
                    <small className="es-muted">{fmtDateHeure(n.dateCreation)} · {libelle(n.type)}</small>
                  </li>
                ))}
              </ul>
            )
          }
        </Chargement>
      </Carte>
      {element}
    </>
  );
}
