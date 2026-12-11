package gestiontransports.service;

import gestiontransports.adapter.AdresseAdapter;
import gestiontransports.adapter.CovoiturageAdapter;
import gestiontransports.aop.RequiresAdminOrSelf;
import gestiontransports.dto.adresse.AdresseInputDTO;
import gestiontransports.dto.covoiturage.CovoiturageDTO;
import gestiontransports.dto.covoiturage.CreerCovoiturageRequest;
import gestiontransports.dto.covoiturage.ModifierCovoiturageDTO;
import gestiontransports.dto.covoiturage.ModifierPlacesCovoiturageDTO;
import gestiontransports.enums.StatutCovoiturage;
import gestiontransports.enums.StatutReservation;
import gestiontransports.enums.StatutVehicule;
import gestiontransports.model.Adresse;
import gestiontransports.model.Covoiturage;
import gestiontransports.model.ReservationCovoiturage;
import gestiontransports.model.Utilisateur;
import gestiontransports.model.Vehicule;
import gestiontransports.repository.AdresseRepository;
import gestiontransports.repository.CovoiturageRepository;
import gestiontransports.repository.ReservationCovoiturageRepository;
import gestiontransports.repository.ReservationVehiculeRepository;
import gestiontransports.repository.VehiculeRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Objects;

/**
 * Service gérant les annonces de covoiturage : création, consultation, modification,
 * annulation, suppression, et mise à jour automatique des statuts.
 *
 * <p>Règles appliquées :</p>
 * <ul>
 *   <li>le véhicule est soit un véhicule personnel du conducteur, soit un véhicule de service
 *       qu'il a réservé sur tout le créneau du trajet ; dans les deux cas il doit être {@code EN_SERVICE} ;</li>
 *   <li>un véhicule ne peut pas servir à deux covoiturages dont les créneaux (départ + durée) se chevauchent ;</li>
 *   <li>le statut n'est jamais fixé par le client : il passe à {@code EN_COURS} au départ et à {@code TERMINE}
 *       à l'arrivée estimée (scheduler), ou à {@code ANNULE} via la route d'annulation.</li>
 * </ul>
 */
@Service
public class CovoiturageService {

    private static final Logger LOGGER = LoggerFactory.getLogger(CovoiturageService.class);

    private static final List<StatutCovoiturage> STATUTS_ACTIFS =
            List.of(StatutCovoiturage.PAS_COMMENCER, StatutCovoiturage.EN_COURS);
    private static final List<StatutReservation> RESERVATIONS_ACTIVES =
            List.of(StatutReservation.PAS_COMMENCEE, StatutReservation.COMMENCEE);

    private final CovoiturageRepository covoiturageRepository;
    private final AdresseRepository adresseRepository;
    private final VehiculeRepository vehiculeRepository;
    private final ReservationCovoiturageRepository reservationCovoiturageRepository;
    private final ReservationVehiculeRepository reservationVehiculeRepository;
    private final UtilisateurContextService utilisateurContextService;
    private final AnnulationCovoiturageService annulationCovoiturageService;

    public CovoiturageService(CovoiturageRepository covoiturageRepository,
                              AdresseRepository adresseRepository,
                              VehiculeRepository vehiculeRepository,
                              ReservationCovoiturageRepository reservationCovoiturageRepository,
                              ReservationVehiculeRepository reservationVehiculeRepository,
                              UtilisateurContextService utilisateurContextService,
                              AnnulationCovoiturageService annulationCovoiturageService) {
        this.covoiturageRepository = covoiturageRepository;
        this.adresseRepository = adresseRepository;
        this.vehiculeRepository = vehiculeRepository;
        this.reservationCovoiturageRepository = reservationCovoiturageRepository;
        this.reservationVehiculeRepository = reservationVehiculeRepository;
        this.utilisateurContextService = utilisateurContextService;
        this.annulationCovoiturageService = annulationCovoiturageService;
    }

    /**
     * Retourne la liste complète des covoiturages.
     *
     * @return la liste de tous les covoiturages sous forme de DTOs
     */
    public List<CovoiturageDTO> findAll() {
        return covoiturageRepository.findAll()
                .stream()
                .map(CovoiturageAdapter::toDTO)
                .toList();
    }

    /**
     * Retourne le détail d'un covoiturage.
     *
     * @param id l'identifiant du covoiturage
     * @return le DTO du covoiturage
     * @throws ResponseStatusException 404 si le covoiturage est introuvable
     */
    public CovoiturageDTO findById(int id) {
        return CovoiturageAdapter.toDTO(trouverCovoiturage(id));
    }

    /**
     * Retourne les annonces publiées par l'utilisateur connecté, du départ le plus récent au plus ancien.
     *
     * @return la liste des covoiturages dont l'utilisateur courant est le conducteur
     */
    public List<CovoiturageDTO> findMesAnnonces() {
        Utilisateur utilisateur = utilisateurContextService.getCurrentUser();
        return covoiturageRepository.findByUtilisateurOrderByDateHeureDebutDesc(utilisateur)
                .stream()
                .map(CovoiturageAdapter::toDTO)
                .toList();
    }

    /**
     * Crée une annonce de covoiturage pour l'utilisateur connecté, au statut {@code PAS_COMMENCER}.
     *
     * @param request les informations de l'annonce
     * @return le DTO du covoiturage créé
     * @throws ResponseStatusException 404 si le véhicule est introuvable, 400 si une règle métier est violée
     */
    @Transactional
    public CovoiturageDTO create(CreerCovoiturageRequest request) {
        Utilisateur conducteur = utilisateurContextService.getCurrentUser();
        Vehicule vehicule = trouverVehicule(request.getVehiculeId());

        verifierDepartFutur(request.getDateHeureDebut());
        verifierVehiculeUtilisable(vehicule, conducteur, request.getDateHeureDebut(), request.getDureeMinutes(), null);
        verifierCapacite(vehicule, request.getNbrPlaceInitial());

        Covoiturage covoiturage = CovoiturageAdapter.toModel(request);
        covoiturage.setAdresseDepart(trouverOuCreerAdresse(request.getAdresseDepart()));
        covoiturage.setAdresseArrivee(trouverOuCreerAdresse(request.getAdresseArrivee()));
        covoiturage.setUtilisateur(conducteur);
        covoiturage.setVehicule(vehicule);
        covoiturage.setStatut(StatutCovoiturage.PAS_COMMENCER);

        return CovoiturageAdapter.toDTO(covoiturageRepository.save(covoiturage));
    }

    /**
     * Modifie une annonce non commencée, au plus tard 24 heures avant son départ.
     * Le nouveau départ doit lui aussi être à plus de 24 heures, pour que les passagers soient prévenus à temps.
     * Les places déjà réservées sont conservées : les places restantes sont recalculées.
     *
     * @param id      l'identifiant du covoiturage
     * @param request les nouvelles données de l'annonce
     * @return le DTO du covoiturage modifié
     * @throws ResponseStatusException 404 si introuvable, 403 si non autorisé, 400 si une règle métier est violée
     */
    @RequiresAdminOrSelf(entity = Covoiturage.class)
    @Transactional
    public CovoiturageDTO update(int id, ModifierCovoiturageDTO request) {
        Covoiturage covoiturage = trouverCovoiturageVerrouille(id);

        if (covoiturage.getStatut() != StatutCovoiturage.PAS_COMMENCER) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "Seul un covoiturage non commencé et non annulé peut être modifié");
        }
        if (moinsDe24hAvant(covoiturage.getDateHeureDebut())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "Impossible de modifier un covoiturage moins de 24 heures avant son départ");
        }

        Vehicule vehicule = trouverVehicule(request.getVehiculeId());

        // Tous les contrôles sont faits AVANT de modifier l'entité managée.
        if (moinsDe24hAvant(request.getDateHeureDebut())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "Le nouveau départ doit être au moins 24 heures après maintenant");
        }
        verifierVehiculeUtilisable(vehicule, covoiturage.getUtilisateur(),
                request.getDateHeureDebut(), request.getDureeMinutes(), covoiturage.getId());
        verifierCapacite(vehicule, request.getNbrPlaceInitial());

        int placesReservees = (int) reservationCovoiturageRepository.countByCovoiturageAndStatutIn(covoiturage, RESERVATIONS_ACTIVES);
        if (request.getNbrPlaceInitial() < placesReservees) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "Le nombre de places ne peut pas être inférieur au nombre de places déjà réservées (" + placesReservees + ")");
        }

        covoiturage.setNbrPlaceInitial(request.getNbrPlaceInitial());
        covoiturage.setNbrPlaceRestante(request.getNbrPlaceInitial() - placesReservees);
        covoiturage.setDateHeureDebut(request.getDateHeureDebut());
        covoiturage.setDureeMinutes(request.getDureeMinutes());
        covoiturage.setAdresseDepart(trouverOuCreerAdresse(request.getAdresseDepart()));
        covoiturage.setAdresseArrivee(trouverOuCreerAdresse(request.getAdresseArrivee()));
        covoiturage.setVehicule(vehicule);
        return CovoiturageAdapter.toDTO(covoiturageRepository.save(covoiturage));
    }

    /**
     * Ajuste le nombre de places restantes (ex. : places prises hors application).
     * La valeur ne peut pas dépasser le nombre de places initial moins les places réservées.
     *
     * @param id      l'identifiant du covoiturage
     * @param request le nouveau nombre de places restantes
     * @return le DTO du covoiturage modifié
     * @throws ResponseStatusException 404 si introuvable, 403 si non autorisé, 400 si la valeur est incohérente
     */
    @RequiresAdminOrSelf(entity = Covoiturage.class)
    @Transactional
    public CovoiturageDTO modifierPlaces(int id, ModifierPlacesCovoiturageDTO request) {
        Covoiturage covoiturage = trouverCovoiturageVerrouille(id);

        if (covoiturage.getStatut() != StatutCovoiturage.PAS_COMMENCER) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "Les places ne sont modifiables que sur un covoiturage non commencé");
        }

        int placesReservees = (int) reservationCovoiturageRepository.countByCovoiturageAndStatutIn(covoiturage, RESERVATIONS_ACTIVES);
        int maximum = covoiturage.getNbrPlaceInitial() - placesReservees;
        if (request.getNbrPlaceRestante() > maximum) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "Le nombre de places restantes ne peut pas dépasser " + maximum
                            + " (places initiales moins places déjà réservées)");
        }

        covoiturage.setNbrPlaceRestante(request.getNbrPlaceRestante());
        return CovoiturageAdapter.toDTO(covoiturageRepository.save(covoiturage));
    }

    /**
     * Annule un covoiturage non commencé. Toutes les réservations actives des passagers
     * passent au statut {@code ANNULEE}.
     *
     * @param id l'identifiant du covoiturage
     * @return le DTO du covoiturage annulé
     * @throws ResponseStatusException 404 si introuvable, 403 si non autorisé, 400 s'il n'est plus annulable
     */
    @RequiresAdminOrSelf(entity = Covoiturage.class)
    @Transactional
    public CovoiturageDTO annuler(int id) {
        Covoiturage covoiturage = trouverCovoiturage(id);

        if (covoiturage.getStatut() != StatutCovoiturage.PAS_COMMENCER) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "Seul un covoiturage non commencé peut être annulé");
        }

        annulationCovoiturageService.annuler(covoiturage);
        return CovoiturageAdapter.toDTO(covoiturageRepository.save(covoiturage));
    }

    /**
     * Supprime un covoiturage par suppression logique (il reste en base pour l'historique).
     * Refusé s'il est en cours ou terminé, ou s'il a encore des passagers : il faut alors l'annuler.
     *
     * @param id l'identifiant du covoiturage
     * @throws ResponseStatusException 404 si introuvable, 403 si non autorisé,
     *                                 400 s'il est en cours ou terminé, 409 s'il a des réservations actives
     */
    @RequiresAdminOrSelf(entity = Covoiturage.class)
    @Transactional
    public void deleteById(int id) {
        Covoiturage covoiturage = trouverCovoiturage(id);

        if (covoiturage.getStatut() == StatutCovoiturage.TERMINE || covoiturage.getStatut() == StatutCovoiturage.EN_COURS) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Impossible de supprimer un covoiturage terminé ou en cours");
        }
        if (reservationCovoiturageRepository.countByCovoiturageAndStatutIn(covoiturage, RESERVATIONS_ACTIVES) > 0) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "Ce covoiturage a des passagers : annulez-le au lieu de le supprimer");
        }

        covoiturage.setStatut(StatutCovoiturage.ANNULE);
        covoiturage.marquerSupprime();
        covoiturageRepository.save(covoiturage);
    }

    /**
     * Met à jour automatiquement les statuts, toutes les 5 minutes :
     * {@code PAS_COMMENCER → EN_COURS} au départ (réservations {@code PAS_COMMENCEE → COMMENCEE}),
     * puis {@code EN_COURS → TERMINE} à l'arrivée estimée (réservations {@code COMMENCEE → TERMINEE}).
     */
    @Scheduled(cron = "0 */5 * * * *")
    @Transactional
    public void mettreAJourStatutsCovoiturages() {
        LocalDateTime maintenant = LocalDateTime.now();

        List<Covoiturage> aDemarrer = covoiturageRepository
                .findByStatutAndDateHeureDebutLessThanEqual(StatutCovoiturage.PAS_COMMENCER, maintenant);
        for (Covoiturage covoiturage : aDemarrer) {
            covoiturage.setStatut(StatutCovoiturage.EN_COURS);
            changerStatutReservations(covoiturage, StatutReservation.PAS_COMMENCEE, StatutReservation.COMMENCEE);
        }

        List<Covoiturage> enCours = covoiturageRepository
                .findByStatutAndDateHeureDebutLessThanEqual(StatutCovoiturage.EN_COURS, maintenant);
        int termines = 0;
        for (Covoiturage covoiturage : enCours) {
            if (!covoiturage.getDateHeureFinEstimee().isAfter(maintenant)) {
                covoiturage.setStatut(StatutCovoiturage.TERMINE);
                changerStatutReservations(covoiturage, StatutReservation.COMMENCEE, StatutReservation.TERMINEE);
                termines++;
            }
        }

        if (!aDemarrer.isEmpty() || termines > 0) {
            LOGGER.info("Statuts covoiturage : {} démarré(s), {} terminé(s)", aDemarrer.size(), termines);
        }
    }

    // ------------------------------------------------------------------ règles

    private void verifierDepartFutur(LocalDateTime dateHeureDebut) {
        if (!dateHeureDebut.isAfter(LocalDateTime.now())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "La date de départ doit être dans le futur");
        }
    }

    private void verifierCapacite(Vehicule vehicule, int nbrPlaceInitial) {
        // Une place est occupée par le conducteur.
        int placesPassagers = vehicule.getNombreDePlace() - 1;
        if (nbrPlaceInitial > placesPassagers) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "Le nombre de places proposées ne peut pas dépasser " + placesPassagers
                            + " (capacité du véhicule moins le conducteur)");
        }
    }

    /**
     * Vérifie que le véhicule est en service, qu'il appartient au conducteur (véhicule personnel)
     * ou qu'il est réservé par lui sur tout le trajet (véhicule de service), et qu'aucun autre
     * covoiturage actif ne l'utilise sur un créneau qui chevauche.
     */
    private void verifierVehiculeUtilisable(Vehicule vehicule, Utilisateur conducteur, LocalDateTime debut,
                                            int dureeMinutes, Integer covoiturageExcluId) {
        LocalDateTime fin = debut.plusMinutes(dureeMinutes);

        if (vehicule.getStatutVehicule() != StatutVehicule.EN_SERVICE) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Ce véhicule n'est pas en service");
        }

        if (vehicule.isEstVehiculeService()) {
            boolean reserveSurLeTrajet = reservationVehiculeRepository
                    .findByUtilisateurAndStatutReservationIn(conducteur, RESERVATIONS_ACTIVES)
                    .stream()
                    .anyMatch(r -> Objects.equals(r.getVehicule().getId(), vehicule.getId())
                            && !r.getDateHeureDebut().isAfter(debut)
                            && !r.getDateHeureFin().isBefore(fin));
            if (!reserveSurLeTrajet) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                        "Pour utiliser un véhicule de service, le conducteur doit l'avoir réservé sur toute la durée du trajet");
            }
        } else if (vehicule.getUtilisateur() == null || !Objects.equals(vehicule.getUtilisateur().getId(), conducteur.getId())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "Ce véhicule personnel n'appartient pas au conducteur");
        }

        boolean chevauchement = covoiturageRepository.findByVehiculeAndStatutIn(vehicule, STATUTS_ACTIFS)
                .stream()
                .filter(c -> covoiturageExcluId == null || !Objects.equals(c.getId(), covoiturageExcluId))
                .anyMatch(c -> c.getDateHeureDebut().isBefore(fin) && c.getDateHeureFinEstimee().isAfter(debut));
        if (chevauchement) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "Ce véhicule est déjà utilisé par un autre covoiturage sur ce créneau");
        }
    }

    // ------------------------------------------------------------------ utilitaires

    private void changerStatutReservations(Covoiturage covoiturage, StatutReservation source, StatutReservation cible) {
        for (ReservationCovoiturage reservation
                : reservationCovoiturageRepository.findByCovoiturageAndStatutIn(covoiturage, List.of(source))) {
            reservation.setStatut(cible);
        }
    }

    /**
     * Charge le covoiturage en verrouillant sa ligne jusqu'à la fin de la transaction, pour que le
     * nombre de places soit recalculé sans qu'une réservation ou une annulation ne passe entre-temps.
     */
    private Covoiturage trouverCovoiturageVerrouille(int id) {
        return covoiturageRepository.findByIdPourMiseAJour(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Covoiturage introuvable"));
    }

    private Covoiturage trouverCovoiturage(int id) {
        return covoiturageRepository.findById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Covoiturage introuvable"));
    }

    private Vehicule trouverVehicule(int id) {
        return vehiculeRepository.findById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Véhicule introuvable"));
    }

    private static boolean moinsDe24hAvant(LocalDateTime dateHeureDebut) {
        return LocalDateTime.now().plusHours(24).isAfter(dateHeureDebut);
    }

    private Adresse trouverOuCreerAdresse(AdresseInputDTO adresse) {
        return adresseRepository
                .findByVilleAndRueAndNumeroRue(adresse.getVille(), adresse.getRue(), adresse.getNumeroRue())
                .orElseGet(() -> adresseRepository.save(AdresseAdapter.toModel(adresse)));
    }
}
