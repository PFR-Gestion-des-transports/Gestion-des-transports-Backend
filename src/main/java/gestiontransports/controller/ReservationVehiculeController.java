package gestiontransports.controller;

import gestiontransports.dto.reservationvehicule.ModifierReservationVehiculeDTO;
import gestiontransports.dto.reservationvehicule.ReservationVehiculeDTO;
import gestiontransports.dto.reservationvehicule.ReserverVehiculeServiceDTO;
import gestiontransports.service.ReservationVehiculeService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * Contrôleur REST exposant les opérations de gestion des réservations de véhicules de service.
 * Préfixe de toutes les routes : {@code /reservations-vehicules}.
 */
@RestController
@RequestMapping("/reservations-vehicules")
public class ReservationVehiculeController {

    private final ReservationVehiculeService reservationVehiculeService;

    public ReservationVehiculeController(ReservationVehiculeService reservationVehiculeService) {
        this.reservationVehiculeService = reservationVehiculeService;
    }

    /**
     * Liste toutes les réservations de véhicule de service de l'utilisateur connecté,
     * de la plus récente à la plus ancienne.
     *
     * @return 200 avec la liste de ses réservations
     */
    @GetMapping("/mes-reservations")
    public ResponseEntity<List<ReservationVehiculeDTO>> findMesReservations() {
        return ResponseEntity.ok(reservationVehiculeService.findMesReservations());
    }

    /**
     * Retourne les réservations actives (non terminées, non annulées) pour un véhicule donné : son planning,
     * visible de tous les collaborateurs. Le collaborateur de chaque réservation n'y figure que par son prénom et son nom.
     *
     * @param vehiculeId l'identifiant du véhicule
     * @return la liste des réservations actives du véhicule ; 404 si le véhicule est introuvable
     */
    @GetMapping("/vehicule/{vehiculeId}")
    public ResponseEntity<List<ReservationVehiculeDTO>> findActivesByVehiculeId(@PathVariable int vehiculeId) {
        return ResponseEntity.ok(reservationVehiculeService.findActivesByVehiculeId(vehiculeId));
    }

    /**
     * Retourne l'historique complet des réservations d'un véhicule (en cours, à venir, terminées, annulées),
     * de la plus récente à la plus ancienne. Accessible uniquement aux administrateurs.
     *
     * @param vehiculeId l'identifiant du véhicule
     * @return 200 avec l'historique ; 403 si l'appelant n'est pas administrateur, 404 si le véhicule est introuvable
     */
    @GetMapping("/vehicule/{vehiculeId}/historique")
    @PreAuthorize("hasRole('ADMINISTRATEUR')")
    public ResponseEntity<List<ReservationVehiculeDTO>> findHistoriqueByVehiculeId(@PathVariable int vehiculeId) {
        return ResponseEntity.ok(reservationVehiculeService.findHistoriqueByVehiculeId(vehiculeId));
    }

    /**
     * Met à jour les dates d'une réservation existante.
     *
     * @param id      l'identifiant de la réservation à modifier
     * @param request le DTO contenant les nouvelles dates de début et de fin
     * @return la réservation mise à jour
     */
    @PutMapping("/{id}")
    public ResponseEntity<ReservationVehiculeDTO> update(@PathVariable int id,
                                                         @Valid @RequestBody ModifierReservationVehiculeDTO request) {
        return ResponseEntity.ok(reservationVehiculeService.update(id, request));
    }

    /**
     * Annule une réservation identifiée par son identifiant.
     *
     * @param id l'identifiant de la réservation à annuler
     * @return une réponse HTTP 204 sans contenu
     */
    @PatchMapping("/{id}/annuler")
    public ResponseEntity<Void> annuler(@PathVariable int id) {
        reservationVehiculeService.annuler(id);
        return ResponseEntity.noContent().build();
    }

    /**
     * Crée une nouvelle réservation de véhicule de service.
     *
     * @param request le DTO contenant les informations de la réservation à créer
     * @return la réservation créée avec le statut HTTP 201
     */
    @PostMapping
    public ResponseEntity<ReservationVehiculeDTO> create(@Valid @RequestBody ReserverVehiculeServiceDTO request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(reservationVehiculeService.create(request));
    }
}
