package gestiontransports.service;

import gestiontransports.enums.StatutCovoiturage;
import gestiontransports.enums.StatutReservation;
import gestiontransports.model.Covoiturage;
import gestiontransports.model.ReservationCovoiturage;
import gestiontransports.model.ReservationVehicule;
import gestiontransports.model.Vehicule;
import gestiontransports.repository.CovoiturageRepository;
import gestiontransports.repository.ReservationCovoiturageRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Objects;

/**
 * Annule les covoiturages qui ne peuvent plus avoir lieu parce que leur véhicule n'est plus utilisable.
 * Isolé dans son propre service pour être appelé depuis les services véhicule et réservation de véhicule
 * sans créer de dépendance circulaire avec {@link CovoiturageService}.
 */
@Service
public class AnnulationCovoiturageService {

    private static final Logger LOGGER = LoggerFactory.getLogger(AnnulationCovoiturageService.class);

    private static final List<StatutReservation> RESERVATIONS_ACTIVES =
            List.of(StatutReservation.PAS_COMMENCEE, StatutReservation.COMMENCEE);

    private final CovoiturageRepository covoiturageRepository;
    private final ReservationCovoiturageRepository reservationCovoiturageRepository;

    public AnnulationCovoiturageService(CovoiturageRepository covoiturageRepository,
                                        ReservationCovoiturageRepository reservationCovoiturageRepository) {
        this.covoiturageRepository = covoiturageRepository;
        this.reservationCovoiturageRepository = reservationCovoiturageRepository;
    }

    /**
     * Annule un covoiturage : son statut passe à {@code ANNULE}, les réservations actives
     * des passagers passent à {@code ANNULEE} et les places sont remises à leur valeur initiale.
     *
     * @param covoiturage le covoiturage à annuler (entité managée)
     */
    @Transactional
    public void annuler(Covoiturage covoiturage) {
        for (ReservationCovoiturage reservation
                : reservationCovoiturageRepository.findByCovoiturageAndStatutIn(covoiturage, RESERVATIONS_ACTIVES)) {
            reservation.setStatut(StatutReservation.ANNULEE);
        }
        covoiturage.setStatut(StatutCovoiturage.ANNULE);
        covoiturage.setNbrPlaceRestante(covoiturage.getNbrPlaceInitial());
    }

    /**
     * Annule tous les covoiturages non commencés qui utilisent ce véhicule
     * (véhicule hors service, en réparation ou supprimé).
     *
     * @param vehicule le véhicule devenu indisponible
     * @return le nombre de covoiturages annulés
     */
    @Transactional
    public int annulerCovoituragesDuVehicule(Vehicule vehicule) {
        List<Covoiturage> aAnnuler = covoiturageRepository
                .findByVehiculeAndStatutIn(vehicule, List.of(StatutCovoiturage.PAS_COMMENCER));
        aAnnuler.forEach(this::annuler);
        if (!aAnnuler.isEmpty()) {
            LOGGER.info("{} covoiturage(s) annulé(s) : véhicule {} indisponible", aAnnuler.size(), vehicule.getId());
        }
        return aAnnuler.size();
    }

    /**
     * Retourne les covoiturages non commencés que le conducteur a planifiés avec le véhicule de service
     * de cette réservation, sur le créneau de la réservation.
     *
     * @param reservation la réservation de véhicule de service
     * @return les covoiturages qui dépendent de cette réservation
     */
    public List<Covoiturage> covoituragesCouvertsPar(ReservationVehicule reservation) {
        return covoiturageRepository
                .findByVehiculeAndStatutIn(reservation.getVehicule(), List.of(StatutCovoiturage.PAS_COMMENCER))
                .stream()
                .filter(c -> c.getUtilisateur() != null && reservation.getUtilisateur() != null
                        && Objects.equals(c.getUtilisateur().getId(), reservation.getUtilisateur().getId()))
                .filter(c -> !c.getDateHeureDebut().isBefore(reservation.getDateHeureDebut())
                        && !c.getDateHeureFinEstimee().isAfter(reservation.getDateHeureFin()))
                .toList();
    }

    /**
     * Annule les covoiturages qui reposaient sur une réservation de véhicule de service qu'on annule.
     *
     * @param reservation la réservation annulée
     * @return le nombre de covoiturages annulés
     */
    @Transactional
    public int annulerCovoituragesCouvertsPar(ReservationVehicule reservation) {
        List<Covoiturage> aAnnuler = covoituragesCouvertsPar(reservation);
        aAnnuler.forEach(this::annuler);
        return aAnnuler.size();
    }
}
