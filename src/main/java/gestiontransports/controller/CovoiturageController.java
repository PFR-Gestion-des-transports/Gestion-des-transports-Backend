package gestiontransports.controller;

import gestiontransports.dto.covoiturage.CovoiturageDTO;
import gestiontransports.dto.covoiturage.CreerCovoiturageRequest;
import gestiontransports.dto.covoiturage.ModifierCovoiturageDTO;
import gestiontransports.dto.covoiturage.ModifierPlacesCovoiturageDTO;
import gestiontransports.service.CovoiturageService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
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
 * Contrôleur REST exposant les opérations CRUD sur les covoiturages d'entreprise.
 * Toutes les routes sont protégées par authentification JWT et accessibles sous le préfixe {@code /covoiturages}.
 */
@RestController
@RequestMapping("/covoiturages")
public class CovoiturageController {

    private final CovoiturageService covoiturageService;

    public CovoiturageController(CovoiturageService covoiturageService) {
        this.covoiturageService = covoiturageService;
    }

    /**
     * Récupère la liste de tous les covoiturages enregistrés.
     *
     * @return une réponse HTTP 200 contenant la liste des covoiturages
     */
    @GetMapping("/findall")
    public ResponseEntity<List<CovoiturageDTO>> findAll() {
        return ResponseEntity.ok(covoiturageService.findAll());
    }

    /**
     * Liste les annonces de covoiturage publiées par l'utilisateur connecté (conducteur).
     *
     * @return 200 avec la liste de ses covoiturages
     */
    @GetMapping("/mes-annonces")
    public ResponseEntity<List<CovoiturageDTO>> findMesAnnonces() {
        return ResponseEntity.ok(covoiturageService.findMesAnnonces());
    }

    /**
     * Récupère le détail d'un covoiturage à partir de son identifiant.
     *
     * @param id l'identifiant du covoiturage recherché
     * @return une réponse HTTP 200 contenant le covoiturage correspondant
     */
    @GetMapping("/{id}")
    public ResponseEntity<CovoiturageDTO> findById(@PathVariable Integer id) {
        return ResponseEntity.ok(covoiturageService.findById(id));
    }

    /**
     * Crée un nouveau covoiturage.
     *
     * @param request les données du covoiturage à créer (départ, arrivée, date, places, etc.)
     * @return une réponse HTTP 201 contenant le covoiturage nouvellement créé
     */
    @PostMapping("/create")
    public ResponseEntity<CovoiturageDTO> create(@Valid @RequestBody CreerCovoiturageRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(covoiturageService.create(request));
    }

    /**
     * Met à jour intégralement un covoiturage existant.
     *
     * @param id      l'identifiant du covoiturage à modifier
     * @param request les nouvelles données du covoiturage
     * @return une réponse HTTP 200 contenant le covoiturage mis à jour
     */
    @PutMapping("/{id}")
    public ResponseEntity<CovoiturageDTO> update(@PathVariable Integer id,
                                                  @Valid @RequestBody ModifierCovoiturageDTO request) {
        return ResponseEntity.ok(covoiturageService.update(id, request));
    }

    /**
     * Met à jour le nombre de places restantes d'un covoiturage.
     * Permet au conducteur de signaler qu'un passager l'a rejoint hors application.
     *
     * @param id      l'identifiant du covoiturage à modifier
     * @param request le nouveau nombre de places restantes (entre 0 et nbrPlaceInitial)
     * @return une réponse HTTP 200 contenant le covoiturage mis à jour
     */
    @PatchMapping("/{id}/places")
    public ResponseEntity<CovoiturageDTO> modifierPlaces(@PathVariable Integer id,
                                                          @Valid @RequestBody ModifierPlacesCovoiturageDTO request) {
        return ResponseEntity.ok(covoiturageService.modifierPlaces(id, request));
    }

    /**
     * Annule un covoiturage non commencé ; les réservations des passagers sont annulées.
     *
     * @param id l'identifiant du covoiturage
     * @return 200 avec le covoiturage annulé
     */
    @PatchMapping("/{id}/annuler")
    public ResponseEntity<CovoiturageDTO> annuler(@PathVariable Integer id) {
        return ResponseEntity.ok(covoiturageService.annuler(id));
    }

    /**
     * Supprime définitivement un covoiturage à partir de son identifiant.
     *
     * @param id l'identifiant du covoiturage à supprimer
     * @return une réponse HTTP 204 sans contenu
     */
    @DeleteMapping("/{id}")
    public ResponseEntity<Void> deleteById(@PathVariable Integer id) {
        covoiturageService.deleteById(id);
        return ResponseEntity.noContent().build();
    }

}
