package gestiontransports.exception;

import gestiontransports.dto.erreur.ErreurDTO;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.AuthenticationException;
import org.springframework.web.HttpMediaTypeNotSupportedException;
import org.springframework.web.HttpRequestMethodNotSupportedException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.MissingRequestHeaderException;
import org.springframework.web.bind.MissingServletRequestParameterException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.web.servlet.resource.NoResourceFoundException;

import java.util.stream.Collectors;

/**
 * Gestionnaire global des exceptions pour l'ensemble de l'API REST.
 * Intercepte les exceptions levées dans les contrôleurs et les traduit en réponses HTTP
 * structurées via {@link ErreurDTO}, avec le code HTTP et le message appropriés.
 */
@RestControllerAdvice
public class GlobalExceptionHandler {

    private static final Logger LOGGER = LoggerFactory.getLogger(GlobalExceptionHandler.class);

    private static ResponseEntity<ErreurDTO> erreur(HttpStatus status, String message) {
        return ResponseEntity.status(status).body(new ErreurDTO(status.value(), message));
    }

    /**
     * Traite les exceptions {@link ResponseStatusException} levées explicitement dans les services
     * ou contrôleurs (ex. : 404 Not Found, 403 Forbidden).
     *
     * @param ex l'exception contenant le code HTTP et le message de raison
     * @return une réponse HTTP avec le statut et le corps d'erreur correspondants
     */
    @ExceptionHandler(ResponseStatusException.class)
    public ResponseEntity<ErreurDTO> handleResponseStatusException(ResponseStatusException ex) {
        return ResponseEntity
                .status(ex.getStatusCode())
                .body(new ErreurDTO(ex.getStatusCode().value(), ex.getReason()));
    }

    /**
     * Traite les erreurs de validation des DTOs annotés avec les contraintes Bean Validation
     * (ex. : {@code @NotNull}, {@code @Size}).
     * Concatène tous les messages d'erreur de champ en une seule chaîne lisible.
     *
     * @param ex l'exception contenant la liste des violations de contraintes
     * @return une réponse HTTP 400 Bad Request avec le détail des champs invalides
     */
    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<ErreurDTO> handleValidationException(MethodArgumentNotValidException ex) {
        String message = ex.getBindingResult().getFieldErrors()
                .stream()
                .map(error -> error.getField() + " : " + error.getDefaultMessage())
                .collect(Collectors.joining(", "));

        return ResponseEntity
                .badRequest()
                .body(new ErreurDTO(400, message));
    }

    /**
     * Accès refusé par {@code @PreAuthorize} (ex. : route réservée à l'administrateur).
     * Sans ce handler, l'exception tombait dans le filet générique et sortait en 500.
     *
     * @param ex l'exception de refus d'accès
     * @return une réponse HTTP 403 Forbidden
     */
    @ExceptionHandler(AccessDeniedException.class)
    public ResponseEntity<ErreurDTO> handleAccessDenied(AccessDeniedException ex) {
        return erreur(HttpStatus.FORBIDDEN, "Accès interdit");
    }

    /**
     * Utilisateur non authentifié détecté pendant le traitement de la requête.
     *
     * @param ex l'exception d'authentification
     * @return une réponse HTTP 401 Unauthorized
     */
    @ExceptionHandler(AuthenticationException.class)
    public ResponseEntity<ErreurDTO> handleAuthentication(AuthenticationException ex) {
        return erreur(HttpStatus.UNAUTHORIZED, "Authentification requise");
    }

    /**
     * Corps de requête illisible : JSON mal formé, valeur d'enum inconnue, date au mauvais format.
     *
     * @param ex l'exception de lecture du corps
     * @return une réponse HTTP 400 Bad Request
     */
    @ExceptionHandler(HttpMessageNotReadableException.class)
    public ResponseEntity<ErreurDTO> handleNotReadable(HttpMessageNotReadableException ex) {
        return erreur(HttpStatus.BAD_REQUEST, "Corps de requête invalide (JSON mal formé, valeur ou format de date incorrect)");
    }

    /**
     * Paramètre de chemin ou de requête du mauvais type (ex. : {@code /covoiturages/abc}).
     *
     * @param ex l'exception de conversion
     * @return une réponse HTTP 400 Bad Request
     */
    @ExceptionHandler(MethodArgumentTypeMismatchException.class)
    public ResponseEntity<ErreurDTO> handleTypeMismatch(MethodArgumentTypeMismatchException ex) {
        return erreur(HttpStatus.BAD_REQUEST, "Paramètre invalide : " + ex.getName());
    }

    /**
     * Paramètre de requête ou en-tête obligatoire absent.
     *
     * @param ex l'exception signalant l'élément manquant
     * @return une réponse HTTP 400 Bad Request
     */
    @ExceptionHandler({MissingServletRequestParameterException.class, MissingRequestHeaderException.class})
    public ResponseEntity<ErreurDTO> handleMissingParameter(Exception ex) {
        return erreur(HttpStatus.BAD_REQUEST, "Paramètre ou en-tête obligatoire manquant");
    }

    /**
     * Route inconnue.
     *
     * @param ex l'exception levée par Spring MVC
     * @return une réponse HTTP 404 Not Found
     */
    @ExceptionHandler(NoResourceFoundException.class)
    public ResponseEntity<ErreurDTO> handleNoResource(NoResourceFoundException ex) {
        return erreur(HttpStatus.NOT_FOUND, "Ressource introuvable");
    }

    /**
     * Méthode HTTP non supportée sur une route existante.
     *
     * @param ex l'exception levée par Spring MVC
     * @return une réponse HTTP 405 Method Not Allowed
     */
    @ExceptionHandler(HttpRequestMethodNotSupportedException.class)
    public ResponseEntity<ErreurDTO> handleMethodNotSupported(HttpRequestMethodNotSupportedException ex) {
        return erreur(HttpStatus.METHOD_NOT_ALLOWED, "Méthode HTTP non supportée sur cette route");
    }

    /**
     * Corps de requête envoyé dans un format non supporté (par exemple sans en-tête Content-Type JSON).
     *
     * @param ex l'exception levée par Spring MVC
     * @return une réponse HTTP 415 Unsupported Media Type
     */
    @ExceptionHandler(HttpMediaTypeNotSupportedException.class)
    public ResponseEntity<ErreurDTO> handleMediaTypeNotSupported(HttpMediaTypeNotSupportedException ex) {
        return erreur(HttpStatus.UNSUPPORTED_MEDIA_TYPE, "Format de requête non supporté : envoyez du JSON (Content-Type: application/json)");
    }

    /**
     * Contrainte de base de données violée (clé étrangère, unicité, longueur de colonne).
     *
     * @param ex l'exception d'intégrité
     * @return une réponse HTTP 409 Conflict
     */
    @ExceptionHandler(DataIntegrityViolationException.class)
    public ResponseEntity<ErreurDTO> handleDataIntegrity(DataIntegrityViolationException ex) {
        LOGGER.warn("Violation de contrainte en base", ex);
        return erreur(HttpStatus.CONFLICT, "Opération impossible : elle entre en conflit avec des données existantes");
    }

    /**
     * Filet de sécurité interceptant toute exception non gérée explicitement par les autres handlers.
     * L'exception est journalisée côté serveur ; le client reçoit un message générique
     * pour ne pas exposer de détails techniques.
     *
     * @param ex l'exception inattendue
     * @return une réponse HTTP 500 Internal Server Error
     */
    @ExceptionHandler(Exception.class)
    public ResponseEntity<ErreurDTO> handleException(Exception ex) {
        LOGGER.error("Erreur non gérée", ex);
        return erreur(HttpStatus.INTERNAL_SERVER_ERROR, "Une erreur interne est survenue");
    }
}
