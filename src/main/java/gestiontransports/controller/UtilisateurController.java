package gestiontransports.controller;

import gestiontransports.dto.utilisateur.ModifierMotDePasseRequestDTO;
import gestiontransports.dto.utilisateur.ModifierRolesRequestDTO;
import gestiontransports.dto.utilisateur.ModifierUtilisateurRequestDTO;
import gestiontransports.dto.utilisateur.UtilisateurDTO;
import gestiontransports.service.UtilisateurService;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * Contrôleur REST gérant les opérations CRUD sur les utilisateurs de l'application.
 * Certaines routes sont restreintes au rôle ADMINISTRATEUR ; un utilisateur peut également
 * consulter et modifier son propre profil. Les routes sont exposées sous le préfixe {@code /utilisateurs}.
 */
@RestController
@RequestMapping("/utilisateurs")
public class UtilisateurController {

    private final UtilisateurService utilisateurService;

    public UtilisateurController(UtilisateurService utilisateurService) {
        this.utilisateurService = utilisateurService;
    }

    /**
     * Récupère la liste de tous les utilisateurs enregistrés.
     * Accessible uniquement aux administrateurs.
     *
     * @return une réponse HTTP 200 contenant la liste complète des utilisateurs
     */
    @GetMapping
    @PreAuthorize("hasRole('ADMINISTRATEUR')")
    public ResponseEntity<List<UtilisateurDTO>> findAll() {
        return ResponseEntity.ok(utilisateurService.findAll());
    }

    /**
     * Retourne le profil de l'utilisateur connecté (identifié par son token JWT).
     *
     * @return 200 avec le profil, incluant l'identifiant et les rôles
     */
    @GetMapping("/me")
    public ResponseEntity<UtilisateurDTO> findMe() {
        return ResponseEntity.ok(utilisateurService.findMe());
    }

    /**
     * Change le mot de passe de l'utilisateur connecté. Il reste connecté.
     *
     * @param request le mot de passe actuel et le nouveau (8 à 72 caractères)
     * @return 204 ; 400 si le mot de passe actuel est incorrect ou si le nouveau est trop court ou trop long
     */
    @PatchMapping("/me/mot-de-passe")
    public ResponseEntity<Void> changerMotDePasse(@Valid @RequestBody ModifierMotDePasseRequestDTO request) {
        utilisateurService.changerMotDePasse(request);
        return ResponseEntity.noContent().build();
    }

    /**
     * Récupère le profil d'un utilisateur à partir de son identifiant.
     *
     * @param id l'identifiant de l'utilisateur recherché
     * @return une réponse HTTP 200 contenant le profil de l'utilisateur
     */
    @GetMapping("/{id}")
    public ResponseEntity<UtilisateurDTO> findById(@PathVariable int id) {
        return ResponseEntity.ok(utilisateurService.findById(id));
    }

    /**
     * Met à jour les informations d'un utilisateur existant.
     * Un collaborateur ne peut modifier que son propre profil ; un administrateur peut modifier n'importe quel profil.
     *
     * @param id      l'identifiant de l'utilisateur à modifier
     * @param request les nouvelles données de l'utilisateur
     * @return une réponse HTTP 200 contenant le profil mis à jour
     */
    @PutMapping("/{id}")
    public ResponseEntity<UtilisateurDTO> update(@PathVariable int id,
                                                  @Valid @RequestBody ModifierUtilisateurRequestDTO request) {
        return ResponseEntity.ok(utilisateurService.update(id, request));
    }

    /**
     * Nomme ou retire un administrateur ({@code {"estAdministrateur": true|false}}).
     * Accessible uniquement aux administrateurs.
     *
     * @param id      l'identifiant de l'utilisateur
     * @param request le rôle à donner ou à retirer
     * @return 200 avec l'utilisateur mis à jour ; 403 si l'appelant n'est pas administrateur,
     *         404 si l'utilisateur est introuvable, 409 si l'administrateur retire ses propres droits
     */
    @PatchMapping("/{id}/roles")
    @PreAuthorize("hasRole('ADMINISTRATEUR')")
    public ResponseEntity<UtilisateurDTO> modifierRoles(@PathVariable int id,
                                                        @Valid @RequestBody ModifierRolesRequestDTO request) {
        return ResponseEntity.ok(utilisateurService.modifierRoles(id, request));
    }

    /**
     * Supprime un utilisateur par suppression logique : il ne peut plus se connecter, son historique est conservé.
     * Accessible uniquement aux administrateurs.
     *
     * @param id l'identifiant de l'utilisateur à supprimer
     * @return une réponse HTTP 204 sans contenu ; 409 s'il possède des véhicules ou des covoiturages non terminés
     */
    @DeleteMapping("/{id}")
    @PreAuthorize("hasRole('ADMINISTRATEUR')")
    public ResponseEntity<Void> deleteById(@PathVariable int id) {
        utilisateurService.deleteById(id);
        return ResponseEntity.noContent().build();
    }
}
