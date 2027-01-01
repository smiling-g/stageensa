// F7.1 : notifications dans l'application (RG44).
import { useOutletContext } from "react-router-dom";
import { api } from "../../services/api";
import { ParEtapes, Bouton, Carte, Chargement, EnTete, fmtDateHeure, useApi, useToast } from "./ui";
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
        {(etat.data || []).some((n) => !n.lue) && <Bouton variante="primary" icone="check" onClick={async () => (await action(() => api.post("/api/notifications/tout-lire"), "Tout est marqué comme lu."), etat.recharger(), rafraichir())}>
          Tout marquer comme lu
        </Bouton>}
      </EnTete>
      <Carte>
        <Chargement etat={etat}>
          {(liste) =>
            liste.length === 0 ? (
              <p className="co-empty co-empty--big">Aucune notification pour le moment.</p>
            ) : (
              <ParEtapes lignes={liste}>{(affichees) => <ul className="es-timeline">
                {affichees.map((n) => (
                  <li key={n.id} className={n.lue ? "es-lue" : "es-non-lue"}>
                    <header>
                      <strong>{n.message}</strong>
                      {!n.lue && <Bouton onClick={() => lire(n.id)}>Marquer comme lue</Bouton>}
                    </header>
                    <small className="es-muted">{fmtDateHeure(n.dateCreation)} · {libelle(n.type)}</small>
                  </li>
                ))}
              </ul>}</ParEtapes>
            )
          }
        </Chargement>
      </Carte>
      {element}
    </>
  );
}
