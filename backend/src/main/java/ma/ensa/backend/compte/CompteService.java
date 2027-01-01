package ma.ensa.backend.compte;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import ma.ensa.backend.candidature.CandidatureRepository;
import ma.ensa.backend.commun.AccesRefuseException;
import ma.ensa.backend.commun.BusinessException;
import ma.ensa.backend.commun.ResourceNotFoundException;
import ma.ensa.backend.compte.dto.CompteDtos.CompteRequest;
import ma.ensa.backend.compte.dto.CompteDtos.ImportResponse;
import ma.ensa.backend.compte.dto.CompteDtos.ReferenceRequest;
import ma.ensa.backend.compte.dto.CompteDtos.ReferenceResponse;
import ma.ensa.backend.compte.dto.CompteDtos.UtilisateurResponse;
import ma.ensa.backend.offre.OffreRepository;
import ma.ensa.backend.referentiel.AnneeUniversitaireRepository;
import ma.ensa.backend.referentiel.Filiere;
import ma.ensa.backend.referentiel.FiliereRepository;
import ma.ensa.backend.securite.UtilisateurCourant;
import ma.ensa.backend.soutenance.SoutenanceRepository;
import ma.ensa.backend.suivi.AffectationRepository;
import ma.ensa.backend.transversal.Decision;
import ma.ensa.backend.transversal.HistoriqueService;
import ma.ensa.backend.transversal.HistoriqueValidationRepository;
import ma.ensa.backend.transversal.NotificationRepository;
import ma.ensa.backend.transversal.NotificationService;
import ma.ensa.backend.utilisateur.Coordinateur;
import ma.ensa.backend.utilisateur.Enseignant;
import ma.ensa.backend.utilisateur.Entreprise;
import ma.ensa.backend.utilisateur.Etudiant;
import ma.ensa.backend.utilisateur.Role;
import ma.ensa.backend.utilisateur.StatutCompteEntreprise;
import ma.ensa.backend.utilisateur.Utilisateur;
import ma.ensa.backend.utilisateur.UtilisateurRepository;

/** Module 1, côté coordinateur : F1.3, F1.6, F1.7, liste de l'école (F1.1), RG5. */
@Service
public class CompteService {

    private final UtilisateurRepository utilisateurRepository;
    private final EtudiantReferenceRepository referenceRepository;
    private final FiliereRepository filiereRepository;
    private final AnneeUniversitaireRepository anneeRepository;
    private final CandidatureRepository candidatureRepository;
    private final OffreRepository offreRepository;
    private final AffectationRepository affectationRepository;
    private final SoutenanceRepository soutenanceRepository;
    private final HistoriqueValidationRepository historiqueRepository;
    private final NotificationRepository notificationRepository;
    private final UtilisateurCourant utilisateurCourant;
    private final PasswordEncoder passwordEncoder;
    private final HistoriqueService historiqueService;
    private final NotificationService notificationService;

    public CompteService(UtilisateurRepository utilisateurRepository, EtudiantReferenceRepository referenceRepository,
            FiliereRepository filiereRepository, AnneeUniversitaireRepository anneeRepository,
            CandidatureRepository candidatureRepository, OffreRepository offreRepository,
            AffectationRepository affectationRepository, SoutenanceRepository soutenanceRepository,
            HistoriqueValidationRepository historiqueRepository, NotificationRepository notificationRepository,
            UtilisateurCourant utilisateurCourant, PasswordEncoder passwordEncoder, HistoriqueService historiqueService,
            NotificationService notificationService) {
        this.utilisateurRepository = utilisateurRepository;
        this.referenceRepository = referenceRepository;
        this.filiereRepository = filiereRepository;
        this.anneeRepository = anneeRepository;
        this.candidatureRepository = candidatureRepository;
        this.offreRepository = offreRepository;
        this.affectationRepository = affectationRepository;
        this.soutenanceRepository = soutenanceRepository;
        this.historiqueRepository = historiqueRepository;
        this.notificationRepository = notificationRepository;
        this.utilisateurCourant = utilisateurCourant;
        this.passwordEncoder = passwordEncoder;
        this.historiqueService = historiqueService;
        this.notificationService = notificationService;
    }

    // ===================== Liste des comptes (RG6) =====================

    /** Comptes d'un rôle ; pour les étudiants, seulement ceux de la filière du coordinateur (RG6). */
    @Transactional(readOnly = true)
    public List<UtilisateurResponse> lister(Role role, Long anneeId) {
        Coordinateur coord = utilisateurCourant.coordinateur();
        List<Utilisateur> liste = role == null ? utilisateurRepository.findAll() : utilisateurRepository.findByRole(role);
        return liste.stream().filter(u -> visible(coord, u)).filter(u -> deLAnnee(u, anneeId))
                .sorted(Comparator.comparing(Utilisateur::getRole).thenComparing(Utilisateur::getNomComplet))
                .map(UtilisateurResponse::de).toList();
    }

    @Transactional(readOnly = true)
    public UtilisateurResponse detail(Long id) {
        Coordinateur coord = utilisateurCourant.coordinateur();
        return UtilisateurResponse.de(compteVisible(coord, id));
    }

    // ===================== F1.3 : enseignants et coordinateurs =====================

    @Transactional
    public UtilisateurResponse creerEnseignant(CompteRequest req) {
        utilisateurCourant.coordinateurGeneral();
        Enseignant e = new Enseignant(emailLibre(req.email()), req.nom().trim(), req.prenom().trim());
        e.setMotDePasse(passwordEncoder.encode(req.motDePasse()));
        historiqueService.tracer(utilisateurCourant.get(), "Création de compte", "Enseignant " + e.getNomComplet());
        return UtilisateurResponse.de(utilisateurRepository.save(e));
    }

    /** Un coordinateur de filière, ou un coordinateur général (sans filière). */
    @Transactional
    public UtilisateurResponse creerCoordinateur(CompteRequest req) {
        // Seul le coordinateur général crée des coordinateurs : un coordinateur de filière ne peut pas se donner plus de droits
        utilisateurCourant.coordinateurGeneral();
        Coordinateur c = new Coordinateur(emailLibre(req.email()), req.nom().trim(), req.prenom().trim());
        if (req.filiereId() != null) {
            c.setFiliere(filiereRepository.findById(req.filiereId())
                    .orElseThrow(() -> new ResourceNotFoundException("Filière " + req.filiereId() + " introuvable")));
        }
        c.setMotDePasse(passwordEncoder.encode(req.motDePasse()));
        historiqueService.tracer(utilisateurCourant.get(), "Création de compte", "Coordinateur " + c.getNomComplet());
        return UtilisateurResponse.de(utilisateurRepository.save(c));
    }

    // ===================== F1.6 : comptes entreprises =====================

    @Transactional(readOnly = true)
    public List<UtilisateurResponse> entreprisesEnAttente() {
        utilisateurCourant.coordinateur();
        return utilisateurRepository.findByRole(Role.ENTREPRISE).stream()
                .filter(u -> ((Entreprise) u).getStatutCompte() == StatutCompteEntreprise.EN_ATTENTE)
                .sorted(Comparator.comparing(Utilisateur::getDateCreation)).map(UtilisateurResponse::de).toList();
    }

    /**
     * Choix de conception pour F1.6 : une entreprise n'appartient à aucune filière (RG7), sa validation revient donc
     * au coordinateur général, comme un service des stages central. Les coordinateurs de filière consultent la liste sans décider.
     * RG3, RG45 : l'entreprise validée peut publier des offres.
     */
    @Transactional
    public UtilisateurResponse validerEntreprise(Long id) {
        Coordinateur coord = utilisateurCourant.coordinateurGeneral();
        Entreprise en = entrepriseEnAttente(id);
        en.setStatutCompte(StatutCompteEntreprise.VALIDE);
        historiqueService.enregistrer(coord, "ENTREPRISE", en.getId(), Decision.VALIDE, null);
        notificationService.notifier(en, "COMPTE_VALIDE", "Votre compte entreprise est validé : vous pouvez publier des offres.");
        return UtilisateurResponse.de(en);
    }

    /** F1.6, RG45 : refus motivé et historisé. */
    @Transactional
    public UtilisateurResponse refuserEntreprise(Long id, String motif) {
        Coordinateur coord = utilisateurCourant.coordinateurGeneral();
        Entreprise en = entrepriseEnAttente(id);
        en.setStatutCompte(StatutCompteEntreprise.REFUSE);
        historiqueService.enregistrer(coord, "ENTREPRISE", en.getId(), Decision.REFUSE, motif.trim());
        notificationService.notifier(en, "COMPTE_REFUSE", "Votre compte entreprise est refusé : " + motif.trim());
        return UtilisateurResponse.de(en);
    }

    // ===================== F1.7, RG5 : activation, désactivation, suppression =====================

    @Transactional
    public UtilisateurResponse changerActivation(Long id, boolean actif) {
        Coordinateur coord = utilisateurCourant.coordinateur();
        Utilisateur u = compteVisible(coord, id);
        if (u.getId().equals(coord.getId())) throw new BusinessException("Vous ne pouvez pas désactiver votre propre compte");
        verifierGestion(coord, u, !actif);
        u.setActif(actif);
        historiqueService.enregistrer(coord, "COMPTE", u.getId(), actif ? Decision.VALIDE : Decision.REFUSE,
                actif ? "Activation du compte" : "Désactivation du compte");
        return UtilisateurResponse.de(u);
    }

    /** RG5 : un compte lié à des candidatures, conventions, offres, encadrements ou décisions est seulement désactivé. */
    @Transactional
    public void supprimer(Long id) {
        Coordinateur coord = utilisateurCourant.coordinateur();
        Utilisateur u = compteVisible(coord, id);
        if (u.getId().equals(coord.getId())) throw new BusinessException("Vous ne pouvez pas supprimer votre propre compte");
        verifierGestion(coord, u, true);
        boolean lie = switch (u) {
            case Etudiant e -> candidatureRepository.existsByEtudiantId(e.getId());
            case Entreprise en -> offreRepository.existsByEntrepriseId(en.getId());
            case Enseignant en -> affectationRepository.existsByEnseignantId(en.getId()) || soutenanceRepository.estDansUnJury(en.getId());
            default -> false;
        } || historiqueRepository.existsByAuteurId(u.getId());
        if (lie) {
            throw new BusinessException("Ce compte est lié à des candidatures, conventions ou décisions : désactivez-le au lieu de le supprimer (RG5)");
        }
        historiqueService.tracer(coord, "Suppression de compte", u.getNomComplet() + " (" + u.getRole() + ")");
        notificationRepository.deleteByDestinataireId(u.getId());
        utilisateurRepository.delete(u);
    }

    // ===================== F1.1 : liste des étudiants de l'école =====================

    @Transactional(readOnly = true)
    public List<ReferenceResponse> listeEcole(Long anneeId) {
        Coordinateur coord = utilisateurCourant.coordinateur();
        java.util.Set<String> inscrits = utilisateurRepository.numerosEtudiants();
        return referenceRepository.findAllByOrderByNomAscPrenomAsc().stream()
                .filter(r -> coord.getFiliere() == null || coord.getFiliere().getId().equals(r.getFiliere().getId()))
                .filter(r -> anneeId == null || r.getAnneeUniversitaire() == null || r.getAnneeUniversitaire().getId().equals(anneeId))
                .map(r -> ReferenceResponse.de(r, inscrits.contains(r.getNumeroEtudiant())))
                .toList();
    }

    /** F1.1 : ajoute un étudiant à la liste (inscrit en cours d'année, par exemple), sans fichier CSV. */
    @Transactional
    public ReferenceResponse ajouterALaListe(ReferenceRequest req) {
        Coordinateur coord = utilisateurCourant.coordinateur();
        String numero = req.numeroEtudiant().trim();
        if (referenceRepository.findByNumeroEtudiant(numero).isPresent()) {
            throw new BusinessException("Ce numéro étudiant est déjà dans la liste de l'école");
        }
        EtudiantReference r = new EtudiantReference();
        r.setNumeroEtudiant(numero);
        remplirReference(r, req, coord);
        r.setAnneeUniversitaire(anneeRepository.enCours().orElse(null));
        referenceRepository.save(r);
        historiqueService.tracer(coord, "Liste de l'école : ajout", r.getPrenom() + " " + r.getNom() + " (" + numero + ")");
        return ReferenceResponse.de(r, utilisateurRepository.numeroEtudiantExiste(numero));
    }

    /**
     * F1.1 : corrige une ligne de la liste. Si l'étudiant a déjà créé son compte, ses informations
     * (nom, prénom, e-mail, filière, année, numéro) sont corrigées aussi dans son compte.
     */
    @Transactional
    public ReferenceResponse modifierDansLaListe(Long id, ReferenceRequest req) {
        Coordinateur coord = utilisateurCourant.coordinateur();
        EtudiantReference r = referenceDuCoordinateur(id, coord);
        String ancienNumero = r.getNumeroEtudiant();
        String numero = req.numeroEtudiant().trim();
        if (!numero.equals(ancienNumero) && referenceRepository.findByNumeroEtudiant(numero).isPresent()) {
            throw new BusinessException("Ce numéro étudiant est déjà dans la liste de l'école");
        }
        r.setNumeroEtudiant(numero);
        remplirReference(r, req, coord);
        utilisateurRepository.etudiantParNumero(ancienNumero).ifPresent(e -> {
            String email = r.getEmail();
            if (!email.equalsIgnoreCase(e.getEmail()) && utilisateurRepository.existsByEmailIgnoreCase(email)) {
                throw new BusinessException("Cette adresse e-mail est déjà utilisée par un autre compte");
            }
            e.setEmail(email);
            e.setNumeroEtudiant(numero);
            e.setNom(r.getNom());
            e.setPrenom(r.getPrenom());
            e.setFiliere(r.getFiliere());
            e.setAnneeEtude(r.getAnneeEtude());
        });
        historiqueService.tracer(coord, "Liste de l'école : correction", r.getPrenom() + " " + r.getNom() + " (" + numero + ")");
        return ReferenceResponse.de(r, utilisateurRepository.numeroEtudiantExiste(numero));
    }

    /**
     * F1.1 : retire un étudiant de la liste (il quitte l'école). S'il a un compte, celui-ci est désactivé (RG5) :
     * il ne peut plus se connecter, mais ses candidatures, conventions et notes restent dans l'historique.
     */
    @Transactional
    public void retirerDeLaListe(Long id) {
        Coordinateur coord = utilisateurCourant.coordinateur();
        EtudiantReference r = referenceDuCoordinateur(id, coord);
        utilisateurRepository.etudiantParNumero(r.getNumeroEtudiant()).ifPresent(e -> {
            e.setActif(false);
            historiqueService.enregistrer(coord, "COMPTE", e.getId(), Decision.REFUSE, "Désactivation : étudiant retiré de la liste de l'école");
        });
        historiqueService.tracer(coord, "Liste de l'école : retrait", r.getPrenom() + " " + r.getNom() + " (" + r.getNumeroEtudiant() + ")");
        referenceRepository.delete(r);
    }

    private EtudiantReference referenceDuCoordinateur(Long id, Coordinateur coord) {
        EtudiantReference r = referenceRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Étudiant introuvable dans la liste de l'école"));
        if (coord.getFiliere() != null && !coord.getFiliere().getId().equals(r.getFiliere().getId())) {
            throw new AccesRefuseException("Cet étudiant n'appartient pas à votre filière (RG6)");
        }
        return r;
    }

    // Mêmes contrôles que l'import CSV : filière connue et dans le périmètre (RG6), année valide, e-mail
    private void remplirReference(EtudiantReference r, ReferenceRequest req, Coordinateur coord) {
        Filiere filiere = filiereRepository.findAll().stream().filter(f -> f.getCode().equalsIgnoreCase(req.filiere().trim()))
                .findFirst().orElseThrow(() -> new BusinessException("Filière inconnue : " + req.filiere().trim()));
        if (coord.getFiliere() != null && !coord.getFiliere().getId().equals(filiere.getId())) {
            throw new BusinessException("La filière " + filiere.getCode() + " est hors de votre périmètre (RG6)");
        }
        if (req.anneeEtude() < 1 || req.anneeEtude() > Filiere.ANNEES_CYCLE) {
            throw new BusinessException("L'année du cycle ingénieur doit être 1, 2 ou 3");
        }
        if (emailPrisDansLaListe(req.email(), r)) {
            throw new BusinessException("Cette adresse e-mail appartient déjà à un autre étudiant de la liste");
        }
        r.setNom(req.nom().trim());
        r.setPrenom(req.prenom().trim());
        r.setEmail(req.email().trim().toLowerCase());
        r.setFiliere(filiere);
        r.setAnneeEtude(filiere.anneeEtude(req.anneeEtude()));
    }

    // Un étudiant n'apparaît qu'une fois dans la liste : même e-mail avec un autre numéro = doublon (r : sa propre ligne, ou null)
    private boolean emailPrisDansLaListe(String email, EtudiantReference r) {
        return referenceRepository.findByEmailIgnoreCase(email.trim()).stream()
                .anyMatch(x -> r == null || !x.getId().equals(r.getId()));
    }

    /**
     * Import CSV (séparateur ; ou ,), une ligne par étudiant : numero;nom;prenom;email;filiere;annee
     * (annee : 1, 2 ou 3, l'année du cycle ingénieur).
     * Une première ligne d'en-tête est ignorée. Un numéro déjà présent est mis à jour, sauf s'il appartient à une autre
     * filière que celle du coordinateur (RG6) ; un e-mail déjà pris par un autre étudiant est refusé. Le reste du fichier passe.
     */
    @Transactional
    public ImportResponse importerListe(MultipartFile fichier) {
        Coordinateur coord = utilisateurCourant.coordinateur();
        if (fichier == null || fichier.isEmpty()) throw new BusinessException("Fichier CSV vide");
        var annee = anneeRepository.enCours().orElse(null);
        int ajoutes = 0, maj = 0, numero = 0;
        List<String> erreurs = new ArrayList<>();
        try (BufferedReader lecteur = new BufferedReader(new InputStreamReader(fichier.getInputStream(), StandardCharsets.UTF_8))) {
            String ligne;
            while ((ligne = lecteur.readLine()) != null) {
                numero++;
                ligne = ligne.replace("\uFEFF", "").trim();
                if (ligne.isEmpty() || (numero == 1 && ligne.toLowerCase().startsWith("numero"))) continue;
                String[] c = ligne.split("[;,]");
                if (c.length < 6) {
                    erreurs.add("Ligne " + numero + " : 6 colonnes attendues (numero;nom;prenom;email;filiere;annee)");
                    continue;
                }
                Filiere filiere = filiereRepository.findAll().stream().filter(f -> f.getCode().equalsIgnoreCase(c[4].trim()))
                        .findFirst().orElse(null);
                if (filiere == null) {
                    erreurs.add("Ligne " + numero + " : filière inconnue « " + c[4].trim() + " »");
                    continue;
                }
                if (coord.getFiliere() != null && !coord.getFiliere().getId().equals(filiere.getId())) {
                    erreurs.add("Ligne " + numero + " : filière " + filiere.getCode() + " hors de votre périmètre");
                    continue;
                }
                int anneeEtude;
                try {
                    anneeEtude = Integer.parseInt(c[5].trim());
                } catch (NumberFormatException e) {
                    erreurs.add("Ligne " + numero + " : année invalide (1, 2 ou 3, cycle ingénieur)");
                    continue;
                }
                if (anneeEtude < 1 || anneeEtude > Filiere.ANNEES_CYCLE) {
                    erreurs.add("Ligne " + numero + " : année invalide (1, 2 ou 3, cycle ingénieur)");
                    continue;
                }
                if (!c[3].trim().contains("@")) {
                    erreurs.add("Ligne " + numero + " : e-mail invalide");
                    continue;
                }
                EtudiantReference r = referenceRepository.findByNumeroEtudiant(c[0].trim()).orElse(null);
                if (r != null && coord.getFiliere() != null && !coord.getFiliere().getId().equals(r.getFiliere().getId())) {
                    erreurs.add("Ligne " + numero + " : le numéro " + c[0].trim() + " appartient à un étudiant d'une autre filière");
                    continue;
                }
                if (emailPrisDansLaListe(c[3], r)) {
                    erreurs.add("Ligne " + numero + " : l'e-mail " + c[3].trim() + " appartient déjà à un autre étudiant de la liste");
                    continue;
                }
                if (r == null) {
                    r = new EtudiantReference();
                    r.setNumeroEtudiant(c[0].trim());
                    ajoutes++;
                } else {
                    maj++;
                }
                r.setNom(c[1].trim());
                r.setPrenom(c[2].trim());
                r.setEmail(c[3].trim().toLowerCase());
                r.setFiliere(filiere);
                r.setAnneeEtude(filiere.anneeEtude(anneeEtude));
                r.setAnneeUniversitaire(annee);
                referenceRepository.save(r);
            }
        } catch (IOException e) {
            throw new BusinessException("Lecture du fichier CSV impossible");
        }
        historiqueService.tracer(utilisateurCourant.get(), "Import de la liste de l'école", ajoutes + " ajoutés, " + maj + " mis à jour, " + erreurs.size() + " erreurs");
        return new ImportResponse(ajoutes, maj, erreurs);
    }

    // ===================== Outils internes =====================

    private String emailLibre(String email) {
        String e = email.trim().toLowerCase();
        if (utilisateurRepository.existsByEmailIgnoreCase(e)) throw new BusinessException("Cette adresse e-mail est déjà utilisée (RG1)");
        return e;
    }

    private Entreprise entrepriseEnAttente(Long id) {
        Utilisateur u = trouver(id);
        if (!(u instanceof Entreprise en)) throw new BusinessException("Ce compte n'est pas un compte entreprise");
        if (en.getStatutCompte() != StatutCompteEntreprise.EN_ATTENTE) {
            throw new BusinessException("Ce compte entreprise est déjà " + en.getStatutCompte());
        }
        return en;
    }

    private Utilisateur trouver(Long id) {
        return utilisateurRepository.findById(id).orElseThrow(() -> new ResourceNotFoundException("Compte " + id + " introuvable"));
    }

    /**
     * Enseignants, entreprises et coordinateurs servent toute l'école : seul le coordinateur général gère ces comptes.
     * Un coordinateur de filière gère les comptes de ses étudiants (RG6).
     * Le premier coordinateur général (créé au démarrage) ne peut être ni désactivé ni supprimé : la plateforme garde toujours un administrateur.
     */
    private void verifierGestion(Coordinateur coord, Utilisateur cible, boolean retrait) {
        if (coord.getFiliere() != null && !(cible instanceof Etudiant)) {
            throw new AccesRefuseException("Seul le coordinateur général peut gérer les comptes des enseignants, des entreprises et des coordinateurs");
        }
        if (!(cible instanceof Coordinateur c)) return;
        if (retrait && c.getFiliere() != null) return;
        Long principal = utilisateurRepository.findByRole(Role.COORDINATEUR).stream()
                .filter(u -> u instanceof Coordinateur x && x.getFiliere() == null)
                .map(Utilisateur::getId).min(Long::compare).orElse(null);
        if (retrait && c.getId().equals(principal)) {
            throw new BusinessException("Le coordinateur général principal ne peut être ni désactivé ni supprimé");
        }
    }

    private Utilisateur compteVisible(Coordinateur coord, Long id) {
        Utilisateur u = trouver(id);
        if (!visible(coord, u)) throw new AccesRefuseException("Ce compte ne concerne pas votre filière (RG6)");
        return u;
    }

    // RG6 : le coordinateur d'une filière ne gère que les étudiants de sa filière
    /** Les étudiants sont rattachés à une année universitaire ; les autres comptes servent toutes les années. */
    private static boolean deLAnnee(Utilisateur u, Long anneeId) {
        return anneeId == null || !(u instanceof Etudiant e) || e.getAnneeUniversitaire() == null
                || e.getAnneeUniversitaire().getId().equals(anneeId);
    }

    private static boolean visible(Coordinateur coord, Utilisateur u) {
        // Seul le coordinateur général gère les comptes des coordinateurs (chacun voit le sien)
        if (u instanceof Coordinateur && coord.getFiliere() != null && !u.getId().equals(coord.getId())) return false;
        return !(u instanceof Etudiant e) || coord.getFiliere() == null || coord.getFiliere().getId().equals(e.getFiliere().getId());
    }
}
