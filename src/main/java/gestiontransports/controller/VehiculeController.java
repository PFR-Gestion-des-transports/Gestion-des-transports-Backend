package gestiontransports.controller;

import gestiontransports.dto.vehicule.CreerVehiculeRequestDTO;
import gestiontransports.dto.vehicule.ModifierStatutVehiculeRequestDTO;
import gestiontransports.dto.vehicule.ModifierVehiculeRequestDTO;
import gestiontransports.dto.vehicule.VehiculeDTO;
import gestiontransports.dto.vehicule.VehiculeFlotteDTO;
import gestiontransports.service.VehiculeService;
import java.time.LocalDateTime;
import java.util.List;
import jakarta.validation.Valid;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * Contrôleur REST gérant les véhicules de l'application, qu'ils soient personnels ou de service.
 * La création d'un véhicule de service est réservée aux administrateurs ; les autres opérations
 * sont accessibles à tout utilisateur authentifié. Les routes sont exposées sous le préfixe {@code /vehicules}.
 */
@RestController
@RequestMapping("/vehicules")
public class VehiculeController {

    private final VehiculeService vehiculeService;

    public VehiculeController(VehiculeService vehiculeService) {
        this.vehiculeService = vehiculeService;
    }

    /**
     * Retourne les véhicules de service réservés par l'utilisateur connecté sur un créneau donné.
     *
     * @param dateDebut début du créneau à vérifier
     * @param dateFin   fin du créneau à vérifier
     * @return une réponse HTTP 200 contenant la liste des véhicules concernés
     */
    @GetMapping("/service/mes-reservations")
    public ResponseEntity<List<VehiculeDTO>> findVehiculesServiceReservesParUtilisateur(
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) LocalDateTime dateDebut,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) LocalDateTime dateFin) {
        return ResponseEntity.ok(vehiculeService.findVehiculesServiceReservesParUtilisateur(dateDebut, dateFin));
    }

    /**
     * Retourne tous les véhicules personnels de l'utilisateur connecté, quel que soit leur statut,
     * pour la page « Mes véhicules ». Les véhicules supprimés n'y figurent pas.
     *
     * @return une réponse HTTP 200 contenant la liste des véhicules personnels
     */
    @GetMapping("/mes-vehicules")
    public ResponseEntity<List<VehiculeDTO>> findMesVehicules() {
        return ResponseEntity.ok(vehiculeService.findMesVehicules());
    }

    /**
     * Retourne les véhicules personnels EN_SERVICE de l'utilisateur connecté,
     * disponibles pour être associés à un covoiturage.
     *
     * @return une réponse HTTP 200 contenant la liste des véhicules disponibles
     */
    @GetMapping("/disponibles")
    public ResponseEntity<List<VehiculeDTO>> findVehiculesDisponibles() {
        return ResponseEntity.ok(vehiculeService.findVehiculesDisponibles());
    }

    /**
     * Liste les véhicules de service en service. Avec {@code dateDebut} et {@code dateFin},
     * ne garde que ceux qui n'ont aucune réservation active sur cette période.
     *
     * @param dateDebut début de la période souhaitée (optionnel, format ISO)
     * @param dateFin   fin de la période souhaitée (optionnel, format ISO)
     * @return 200 avec la liste des véhicules de service
     */
    @GetMapping("/service")
    public ResponseEntity<List<VehiculeDTO>> findVehiculesService(
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) LocalDateTime dateDebut,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) LocalDateTime dateFin) {
        return ResponseEntity.ok(vehiculeService.findVehiculesService(dateDebut, dateFin));
    }

    /**
     * Liste toute la flotte de service, quel que soit le statut des véhicules, avec le nombre de
     * réservations en cours ou à venir de chacun. Accessible uniquement aux administrateurs.
     *
     * @return 200 avec la flotte de service ; 403 si l'appelant n'est pas administrateur
     */
    @GetMapping("/service/flotte")
    @PreAuthorize("hasRole('ADMINISTRATEUR')")
    public ResponseEntity<List<VehiculeFlotteDTO>> findFlotteService() {
        return ResponseEntity.ok(vehiculeService.findFlotteService());
    }

    /**
     * Récupère le détail d'un véhicule à partir de son identifiant.
     *
     * @param id l'identifiant du véhicule recherché
     * @return une réponse HTTP 200 contenant les informations du véhicule
     */
    @GetMapping("/{id}")
    public ResponseEntity<VehiculeDTO> findById(@PathVariable int id) {
        return ResponseEntity.ok(vehiculeService.findById(id));
    }

    /**
     * Crée un nouveau véhicule personnel associé à l'utilisateur connecté.
     *
     * @param request les données du véhicule à créer (marque, modèle, immatriculation, etc.)
     * @return une réponse HTTP 201 contenant le véhicule nouvellement créé
     */
    @PostMapping
    public ResponseEntity<VehiculeDTO> create(@Valid @RequestBody CreerVehiculeRequestDTO request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(vehiculeService.create(request, false));
    }

    /**
     * Crée un nouveau véhicule de service de l'entreprise.
     * Accessible uniquement aux administrateurs.
     *
     * @param request les données du véhicule de service à créer
     * @return une réponse HTTP 201 contenant le véhicule de service nouvellement créé
     */
    @PostMapping("/service")
    @PreAuthorize("hasRole('ADMINISTRATEUR')")
    public ResponseEntity<VehiculeDTO> createService(@Valid @RequestBody CreerVehiculeRequestDTO request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(vehiculeService.create(request, true));
    }

    /**
     * Met à jour intégralement les informations d'un véhicule existant.
     *
     * @param id      l'identifiant du véhicule à modifier
     * @param request les nouvelles données du véhicule
     * @return une réponse HTTP 200 contenant le véhicule mis à jour
     */
    @PutMapping("/{id}")
    public ResponseEntity<VehiculeDTO> update(@PathVariable int id,
                                               @Valid @RequestBody ModifierVehiculeRequestDTO request) {
        return ResponseEntity.ok(vehiculeService.update(id, request));
    }

    /**
     * Modifie uniquement le statut d'un véhicule (disponible, en maintenance, etc.).
     *
     * @param id      l'identifiant du véhicule dont le statut doit être modifié
     * @param request le nouveau statut à appliquer
     * @return une réponse HTTP 200 contenant le véhicule avec son statut mis à jour
     */
    @PatchMapping("/{id}/statut")
    public ResponseEntity<VehiculeDTO> modifierStatut(@PathVariable int id,
                                                       @Valid @RequestBody ModifierStatutVehiculeRequestDTO request) {
        return ResponseEntity.ok(vehiculeService.modifierStatut(id, request));
    }

    /**
     * Supprime définitivement un véhicule à partir de son identifiant.
     *
     * @param id l'identifiant du véhicule à supprimer
     * @return une réponse HTTP 204 sans contenu
     */
    @DeleteMapping("/{id}")
    public ResponseEntity<Void> deleteById(@PathVariable int id) {
        vehiculeService.deleteById(id);
        return ResponseEntity.noContent().build();
    }
}
