package ma.ensa.backend.commun;

import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.Map;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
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
        String message = e.getBindingResult().getFieldErrors().stream()
                .map(erreur -> lisible(erreur.getField(), erreur.getDefaultMessage()))
                .reduce((a, b) -> a + " ; " + b)
                .orElse("Données invalides");
        return reponse(HttpStatus.BAD_REQUEST, message);
    }

    /** « dateDebut » + « ne doit pas être nul » → « Date debut : ne doit pas être nul ». Un message déjà rédigé
     *  (qui commence par une majuscule) est gardé tel quel. */
    static String lisible(String champ, String message) {
        if (message != null && !message.isEmpty() && Character.isUpperCase(message.charAt(0))) return message;
        String nom = champ.replaceAll(".*\\.", "").replaceAll("([a-z])([A-Z])", "$1 $2").toLowerCase();
        nom = nom.isEmpty() ? "Champ" : Character.toUpperCase(nom.charAt(0)) + nom.substring(1);
        return nom + " : " + message;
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