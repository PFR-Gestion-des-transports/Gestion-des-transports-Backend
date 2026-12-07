package gestiontransports.service;

import gestiontransports.adapter.VehiculeAdapter;
import gestiontransports.dto.vehicule.CreerVehiculeRequestDTO;
import gestiontransports.dto.vehicule.ModifierStatutVehiculeRequestDTO;
import gestiontransports.dto.vehicule.ModifierVehiculeRequestDTO;
import gestiontransports.dto.vehicule.VehiculeDTO;
import gestiontransports.dto.vehicule.VehiculeFlotteDTO;
import gestiontransports.enums.Motorisation;
import gestiontransports.enums.StatutCovoiturage;
import gestiontransports.enums.StatutVehicule;
import gestiontransports.model.Utilisateur;
import gestiontransports.model.Vehicule;
import gestiontransports.aop.RequiresAdminOrSelf;
import gestiontransports.repository.CovoiturageRepository;
import gestiontransports.repository.VehiculeRepository;
import gestiontransports.security.SecurityUtils;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.time.LocalDateTime;
import java.util.List;

/**
 * Service gérant les opérations CRUD sur les véhicules, qu'ils soient personnels ou de service.
 * La distinction entre véhicule personnel et de service est portée par le flag {@code estVehiculeService},
 * et les accès en lecture/modification sont restreints au propriétaire ou à un administrateur.
 */
@Service
public class VehiculeService {

    private final VehiculeRepository vehiculeRepository;
    private final ReservationVehiculeService reservationVehiculeService;
    private final UtilisateurContextService utilisateurContextService;
    private final CovoiturageRepository covoiturageRepository;
    private final AnnulationCovoiturageService annulationCovoiturageService;

    public VehiculeService(VehiculeRepository vehiculeRepository,
                           ReservationVehiculeService reservationVehiculeService,
                           UtilisateurContextService utilisateurContextService,
                           CovoiturageRepository covoiturageRepository,
                           AnnulationCovoiturageService annulationCovoiturageService) {
        this.vehiculeRepository = vehiculeRepository;
        this.reservationVehiculeService = reservationVehiculeService;
        this.utilisateurContextService = utilisateurContextService;
        this.covoiturageRepository = covoiturageRepository;
        this.annulationCovoiturageService = annulationCovoiturageService;
    }

    /**
     * Enregistre un nouveau véhicule associé à l'utilisateur authentifié.
     * Si la motorisation est électrique, l'émission de CO₂ au kilomètre est automatiquement fixée à 0.
     * La création d'un véhicule de service (flag {@code estVehiculeService = true}) est réservée aux administrateurs.
     *
     * @param request         les informations du véhicule à créer (immatriculation, marque, modèle, motorisation, etc.)
     * @param estVehiculeService {@code true} pour un véhicule appartenant à la flotte de service, {@code false} pour un véhicule personnel
     * @return le DTO du véhicule nouvellement créé
     * @throws org.springframework.web.server.ResponseStatusException 409 si l'immatriculation est déjà enregistrée
     */
    @Transactional
    public VehiculeDTO create(CreerVehiculeRequestDTO request, boolean estVehiculeService) {
        Utilisateur utilisateur = utilisateurContextService.getCurrentUser();

        if (vehiculeRepository.existsByImmatriculation(request.getImmatriculation())) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Immatriculation déjà utilisée");
        }

        Vehicule vehicule = new Vehicule();
        vehicule.setImmatriculation(request.getImmatriculation());
        vehicule.setMarque(request.getMarque());
        vehicule.setModele(request.getModele());
        vehicule.setUrlPhoto(request.getUrlPhoto());
        vehicule.setCo2Km(request.getMotorisation() == Motorisation.ELECTRIQUE ? 0.0 : request.getCo2Km());
        vehicule.setNombreDePlace(request.getNombreDePlace());
        vehicule.setCategorie(request.getCategorie());
        vehicule.setMotorisation(request.getMotorisation());
        vehicule.setEstVehiculeService(estVehiculeService);
        vehicule.setStatutVehicule(request.getStatutVehicule());
        vehicule.setUtilisateur(utilisateur);

        try {
            return VehiculeAdapter.toDTO(vehiculeRepository.save(vehicule));
        } catch (DataIntegrityViolationException e) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Immatriculation déjà utilisée");
        }
    }

    /**
     * Retourne les véhicules de service réservés par l'utilisateur connecté sur un créneau donné.
     *
     * @param dateDebut début du créneau à vérifier
     * @param dateFin   fin du créneau à vérifier
     * @return la liste des véhicules de service avec une réservation active chevauchant le créneau
     */
    public List<VehiculeDTO> findVehiculesServiceReservesParUtilisateur(LocalDateTime dateDebut, LocalDateTime dateFin) {
        Utilisateur utilisateur = utilisateurContextService.getCurrentUser();
        return reservationVehiculeService.findActivesByUtilisateurAndOverlap(utilisateur, dateDebut, dateFin)
                .stream()
                .map(r -> VehiculeAdapter.toDTO(r.getVehicule()))
                .toList();
    }

    /**
     * Retourne toute la flotte de service (en service, en réparation, hors service), sans les véhicules
     * supprimés, avec pour chacun le nombre de ses réservations en cours ou à venir.
     * Réservé à l'administrateur (voir le contrôleur).
     *
     * @return la flotte de service, triée par marque puis modèle
     */
    public List<VehiculeFlotteDTO> findFlotteService() {
        return vehiculeRepository.findFlotteService()
                .stream()
                .map(v -> VehiculeAdapter.toFlotteDTO(v, reservationVehiculeService.compterActives(v)))
                .toList();
    }

    /**
     * Retourne tous les véhicules personnels de l'utilisateur connecté, quel que soit leur statut
     * (en service, en réparation, hors service), sans les véhicules supprimés.
     *
     * @return la liste des véhicules personnels de l'utilisateur connecté
     */
    public List<VehiculeDTO> findMesVehicules() {
        Utilisateur utilisateur = utilisateurContextService.getCurrentUser();
        return vehiculeRepository.findPersonnelsByUtilisateur(utilisateur)
                .stream()
                .map(VehiculeAdapter::toDTO)
                .toList();
    }

    /**
     * Retourne les véhicules personnels EN_SERVICE appartenant à l'utilisateur connecté,
     * disponibles pour être associés à un covoiturage.
     *
     * @return la liste des véhicules personnels disponibles
     */
    public List<VehiculeDTO> findVehiculesDisponibles() {
        Utilisateur utilisateur = utilisateurContextService.getCurrentUser();

        return vehiculeRepository
                .findByUtilisateurAndStatutVehiculeAndEstVehiculeService(utilisateur, StatutVehicule.EN_SERVICE, false)
                .stream()
                .map(VehiculeAdapter::toDTO)
                .toList();
    }

    /**
     * Liste les véhicules de service en état {@code EN_SERVICE}. Si une période est fournie,
     * ne conserve que les véhicules sans réservation active qui la chevauche.
     *
     * @param dateDebut début de la période (optionnel)
     * @param dateFin   fin de la période (optionnel)
     * @return la liste des véhicules de service disponibles
     * @throws ResponseStatusException 400 si une seule des deux dates est fournie ou si la fin précède le début
     */
    public List<VehiculeDTO> findVehiculesService(LocalDateTime dateDebut, LocalDateTime dateFin) {
        if ((dateDebut == null) != (dateFin == null)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "dateDebut et dateFin doivent être fournies ensemble");
        }
        if (dateDebut != null && !dateFin.isAfter(dateDebut)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "dateFin doit être postérieure à dateDebut");
        }
        return vehiculeRepository.findByEstVehiculeServiceTrueAndStatutVehicule(StatutVehicule.EN_SERVICE)
                .stream()
                .filter(v -> dateDebut == null || reservationVehiculeService.estDisponible(v, dateDebut, dateFin))
                .map(VehiculeAdapter::toDTO)
                .toList();
    }

    /**
     * Retourne le détail d'un véhicule identifié par son identifiant.
     * L'accès est autorisé uniquement si l'appelant est administrateur ou s'il est le propriétaire du véhicule.
     *
     * @param id l'identifiant du véhicule recherché
     * @return le DTO du véhicule trouvé
     * @throws org.springframework.web.server.ResponseStatusException 404 si le véhicule n'existe pas,
     *         403 si l'appelant n'est pas autorisé à consulter ce véhicule
     */
    public VehiculeDTO findById(int id) {
        Vehicule vehicule = vehiculeRepository.findById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Véhicule introuvable"));
        // Un véhicule de service est consultable par tous (pour pouvoir le réserver) ;
        // un véhicule personnel reste réservé à son propriétaire et à l'administrateur.
        if (!vehicule.isEstVehiculeService() && !SecurityUtils.isUserAuthorizedAdminAndSelf(vehicule.getUtilisateur())) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Accès interdit");
        }
        return VehiculeAdapter.toDTO(vehicule);
    }

    /**
     * Met à jour les informations d'un véhicule existant.
     * Si la motorisation est modifiée en électrique, le CO₂ au kilomètre est automatiquement remis à 0.
     * L'accès est autorisé uniquement si l'appelant est administrateur ou s'il est le propriétaire du véhicule.
     *
     * @param id      l'identifiant du véhicule à modifier
     * @param request les nouvelles données du véhicule
     * @return le DTO mis à jour du véhicule
     * @throws org.springframework.web.server.ResponseStatusException 404 si le véhicule est introuvable,
     *         403 si l'appelant n'est pas autorisé, 409 si la nouvelle immatriculation est déjà utilisée par un autre véhicule
     */
    @RequiresAdminOrSelf(entity = Vehicule.class)
    @Transactional
    public VehiculeDTO update(int id, ModifierVehiculeRequestDTO request) {
        Vehicule vehicule = vehiculeRepository.findById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Véhicule introuvable"));

        if (vehiculeRepository.existsByImmatriculationAndIdNot(request.getImmatriculation(), id)) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Immatriculation déjà utilisée");
        }

        vehicule.setImmatriculation(request.getImmatriculation());
        vehicule.setMarque(request.getMarque());
        vehicule.setModele(request.getModele());
        vehicule.setUrlPhoto(request.getUrlPhoto());
        vehicule.setCo2Km(request.getMotorisation() == Motorisation.ELECTRIQUE ? 0.0 : request.getCo2Km());
        vehicule.setNombreDePlace(request.getNombreDePlace());
        vehicule.setCategorie(request.getCategorie());
        vehicule.setMotorisation(request.getMotorisation());
        vehicule.setStatutVehicule(request.getStatutVehicule());
        annulerReservationsSiIndisponible(vehicule);

        try {
            return VehiculeAdapter.toDTO(vehiculeRepository.save(vehicule));
        } catch (DataIntegrityViolationException e) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Immatriculation déjà utilisée");
        }
    }

    /**
     * Modifie uniquement le statut d'un véhicule (par exemple passage de {@code EN_SERVICE} à {@code HORS_SERVICE}).
     * L'accès est autorisé uniquement si l'appelant est administrateur ou s'il est le propriétaire du véhicule.
     *
     * @param id      l'identifiant du véhicule dont le statut doit être modifié
     * @param request le nouveau statut à appliquer
     * @return le DTO du véhicule avec le statut mis à jour
     * @throws org.springframework.web.server.ResponseStatusException 404 si le véhicule est introuvable,
     *         403 si l'appelant n'est pas autorisé à modifier ce véhicule
     */
    @RequiresAdminOrSelf(entity = Vehicule.class)
    @Transactional
    public VehiculeDTO modifierStatut(int id, ModifierStatutVehiculeRequestDTO request) {
        Vehicule vehicule = vehiculeRepository.findById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Véhicule introuvable"));

        vehicule.setStatutVehicule(request.getStatutVehicule());
        annulerReservationsSiIndisponible(vehicule);

        return VehiculeAdapter.toDTO(vehiculeRepository.save(vehicule));
    }

    /**
     * Supprime un véhicule par suppression logique : il reste en base pour l'historique
     * des covoiturages et réservations passés, mais n'apparaît plus dans l'application.
     * La suppression est autorisée uniquement si l'appelant est administrateur ou s'il est le propriétaire du véhicule.
     *
     * @param id l'identifiant du véhicule à supprimer
     * @throws org.springframework.web.server.ResponseStatusException 404 si le véhicule est introuvable,
     *         403 si l'appelant n'est pas autorisé à supprimer ce véhicule,
     *         409 si le véhicule a des réservations ou des covoiturages à venir ou en cours
     */
    @RequiresAdminOrSelf(entity = Vehicule.class)
    @Transactional
    public void deleteById(int id) {
        if (!reservationVehiculeService.findActivesByVehiculeId(id).isEmpty()) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "Impossible de supprimer un véhicule ayant des réservations actives : passez-le hors service pour les annuler");
        }

        Vehicule vehicule = vehiculeRepository.findById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Véhicule introuvable"));
        if (!covoiturageRepository.findByVehiculeAndStatutIn(vehicule,
                List.of(StatutCovoiturage.PAS_COMMENCER, StatutCovoiturage.EN_COURS)).isEmpty()) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "Impossible de supprimer un véhicule utilisé par des covoiturages à venir ou en cours : passez-le hors service pour les annuler");
        }

        vehicule.marquerSupprime();
        vehiculeRepository.save(vehicule);
    }

    /**
     * Un véhicule qui n'est plus en service ne peut plus être utilisé : les covoiturages non commencés
     * qui l'utilisent sont annulés et, pour un véhicule de service, ses réservations non commencées aussi.
     */
    private void annulerReservationsSiIndisponible(Vehicule vehicule) {
        if (vehicule.getStatutVehicule() == StatutVehicule.EN_SERVICE) {
            return;
        }
        annulationCovoiturageService.annulerCovoituragesDuVehicule(vehicule);
        if (vehicule.isEstVehiculeService()) {
            reservationVehiculeService.annulerReservationsNonCommencees(vehicule);
        }
    }
}
