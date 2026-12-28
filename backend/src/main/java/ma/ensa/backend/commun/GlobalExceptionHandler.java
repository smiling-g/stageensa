package ma.ensa.backend.commun;

import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.validation.FieldError;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.MissingServletRequestParameterException;
import org.springframework.web.multipart.MaxUploadSizeExceededException;
import org.springframework.web.multipart.support.MissingServletRequestPartException;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

@RestControllerAdvice
public class GlobalExceptionHandler {

    // Une règle de gestion est violée : code 409
    @ExceptionHandler(NonAuthentifieException.class)
    public ResponseEntity<Map<String, Object>> handleNonAuthentifie(NonAuthentifieException e) {
        return reponse(HttpStatus.UNAUTHORIZED, e.getMessage());
    }

    @ExceptionHandler(BusinessException.class)
    public ResponseEntity<Map<String, Object>> handleBusiness(BusinessException e) {
        return reponse(HttpStatus.CONFLICT, e.getMessage());
    }

    // Une ressource n'existe pas : code 404
    @ExceptionHandler(ResourceNotFoundException.class)
    public ResponseEntity<Map<String, Object>> handleNotFound(ResourceNotFoundException e) {
        return reponse(HttpStatus.NOT_FOUND, e.getMessage());
    }

    // Action interdite pour cet utilisateur (rôle ou propriété, RG6) : code 403
    @ExceptionHandler(AccesRefuseException.class)
    public ResponseEntity<Map<String, Object>> handleAcces(AccesRefuseException e) {
        return reponse(HttpStatus.FORBIDDEN, e.getMessage());
    }

    // Des données envoyées par le front sont invalides : code 400
    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<Map<String, Object>> handleValidation(MethodArgumentNotValidException e) {
        return reponse(HttpStatus.BAD_REQUEST, resumer(e.getBindingResult().getFieldErrors()));
    }

    private static final Set<String> CHAMP_OUBLIE = Set.of("NotNull", "NotBlank", "NotEmpty");

    /** Noms affichés à l'écran quand le nom technique ne suffit pas (accents, identifiants). */
    private static final Map<String, String> NOMS = Map.ofEntries(
            Map.entry("dateDebut", "Date de début"), Map.entry("dateFin", "Date de fin"), Map.entry("dateHeure", "Date et heure"),
            Map.entry("dureeMois", "Durée"), Map.entry("nombrePlaces", "Nombre de places"), Map.entry("salleId", "Salle"),
            Map.entry("presidentId", "Président du jury"), Map.entry("examinateurId", "Examinateur"),
            Map.entry("enseignantId", "Enseignant"), Map.entry("conventionId", "Convention"), Map.entry("prenom", "Prénom"),
            Map.entry("email", "E-mail"), Map.entry("numeroEtudiant", "Numéro étudiant"), Map.entry("filiere", "Filière"),
            Map.entry("anneeEtude", "Année d'étude"), Map.entry("libelle", "Libellé"), Map.entry("capacite", "Capacité"),
            Map.entry("ancien", "Mot de passe actuel"), Map.entry("nouveau", "Nouveau mot de passe"),
            Map.entry("contenu", "Commentaire"));

    /** Une seule phrase, sans répétition : les champs oubliés d'abord (« À remplir : Date de début, Titre »), puis le reste. */
    static String resumer(List<FieldError> erreurs) {
        Set<String> oublies = new TreeSet<>();
        Set<String> autres = new LinkedHashSet<>();
        for (FieldError e : erreurs) {
            if (CHAMP_OUBLIE.contains(e.getCode()) && !dejaRedige(e.getDefaultMessage())) oublies.add(nom(e.getField()));
        }
        for (FieldError e : erreurs) {
            if (!oublies.contains(nom(e.getField()))) autres.add(lisible(e.getField(), e.getDefaultMessage()));
        }
        if (!oublies.isEmpty()) {
            String phrase = "À remplir : " + String.join(", ", oublies);
            return autres.isEmpty() ? phrase : phrase + " ; " + String.join(" ; ", autres);
        }
        return autres.isEmpty() ? "Données invalides" : String.join(" ; ", autres);
    }

    /** « dureeMois » + « doit être positif » → « Durée : doit être positif ». Un message déjà rédigé est gardé tel quel. */
    static String lisible(String champ, String message) {
        return dejaRedige(message) ? message : nom(champ) + " : " + message;
    }

    /** Un message écrit par nous commence par une majuscule. */
    private static boolean dejaRedige(String message) {
        return message != null && !message.isEmpty() && Character.isUpperCase(message.charAt(0));
    }

    /** « notes[0].critereId » → « critereId » → nom affiché, ou nom technique remis en forme (« dateLimite » → « Date limite »). */
    private static String nom(String champ) {
        String court = champ.replaceAll(".*\\.", "");
        if (NOMS.containsKey(court)) return NOMS.get(court);
        String n = court.replaceAll("([a-z])([A-Z])", "$1 $2").toLowerCase();
        return n.isEmpty() ? "Champ" : Character.toUpperCase(n.charAt(0)) + n.substring(1);
    }

    // JSON mal formé ou valeur d'un mauvais type (ex. une date invalide) : code 400
    @ExceptionHandler(HttpMessageNotReadableException.class)
    public ResponseEntity<Map<String, Object>> handleIllisible(HttpMessageNotReadableException e) {
        return reponse(HttpStatus.BAD_REQUEST, "Requête illisible : vérifiez le format JSON et les valeurs envoyées");
    }

    // Paramètre d'URL invalide (ex. type=XYZ) : code 400
    @ExceptionHandler(MethodArgumentTypeMismatchException.class)
    public ResponseEntity<Map<String, Object>> handleTypeParametre(MethodArgumentTypeMismatchException e) {
        return reponse(HttpStatus.BAD_REQUEST, "Valeur invalide pour le paramètre " + e.getName());
    }

    // Paramètre ou fichier obligatoire absent : code 400
    @ExceptionHandler({MissingServletRequestParameterException.class, MissingServletRequestPartException.class})
    public ResponseEntity<Map<String, Object>> handleManquant(Exception e) {
        return reponse(HttpStatus.BAD_REQUEST, "Champ obligatoire manquant : " + e.getMessage());
    }

    // Ajout hors cahier des charges : l'assistant Nis ne peut pas répondre (non configuré, saturé…) : code 503
    @ExceptionHandler(ma.ensa.backend.assistant.AssistantIndisponibleException.class)
    public ResponseEntity<Map<String, Object>> handleAssistant(ma.ensa.backend.assistant.AssistantIndisponibleException e) {
        return reponse(HttpStatus.SERVICE_UNAVAILABLE, e.getMessage());
    }

    // Fichier trop gros : code 413
    @ExceptionHandler(MaxUploadSizeExceededException.class)
    public ResponseEntity<Map<String, Object>> handleTropGros(MaxUploadSizeExceededException e) {
        return reponse(HttpStatus.CONTENT_TOO_LARGE, "Fichier trop volumineux (20 Mo maximum)");
    }

    // Fabrique la réponse JSON : status, message, date
    private ResponseEntity<Map<String, Object>> reponse(HttpStatus statut, String message) {
        Map<String, Object> corps = new LinkedHashMap<>();
        corps.put("status", statut.value());
        corps.put("message", MessagesUtilisateur.sansRepere(message));
        corps.put("date", LocalDateTime.now().toString());
        return ResponseEntity.status(statut).body(corps);
    }
}