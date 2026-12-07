package gestiontransports.repository;

import gestiontransports.enums.StatutReservation;
import gestiontransports.model.Covoiturage;
import gestiontransports.model.ReservationCovoiturage;
import gestiontransports.model.Utilisateur;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Collection;
import java.util.List;

/**
 * Repository JPA pour l'entité {@link ReservationCovoiturage}.
 */
public interface ReservationCovoiturageRepository extends JpaRepository<ReservationCovoiturage, Integer> {

    /**
     * Retourne les réservations d'un passager.
     *
     * @param utilisateur le passager
     * @return la liste de ses réservations
     */
    List<ReservationCovoiturage> findByUtilisateur(Utilisateur utilisateur);

    /**
     * Retourne les réservations d'un passager dans les statuts donnés.
     *
     * @param utilisateur le passager
     * @param statuts     les statuts recherchés
     * @return la liste des réservations correspondantes
     */
    List<ReservationCovoiturage> findByUtilisateurAndStatutIn(Utilisateur utilisateur, Collection<StatutReservation> statuts);

    /**
     * Retourne les réservations d'un covoiturage dans les statuts donnés.
     *
     * @param covoiturage le covoiturage
     * @param statuts     les statuts recherchés
     * @return la liste des réservations correspondantes
     */
    List<ReservationCovoiturage> findByCovoiturageAndStatutIn(Covoiturage covoiturage, Collection<StatutReservation> statuts);

    /**
     * Compte les réservations d'un covoiturage dans les statuts donnés.
     *
     * @param covoiturage le covoiturage
     * @param statuts     les statuts recherchés
     * @return le nombre de réservations correspondantes
     */
    long countByCovoiturageAndStatutIn(Covoiturage covoiturage, Collection<StatutReservation> statuts);

    /**
     * Indique si un passager a déjà une réservation dans les statuts donnés sur ce covoiturage.
     *
     * @param covoiturage le covoiturage
     * @param utilisateur le passager
     * @param statuts     les statuts recherchés
     * @return {@code true} si une telle réservation existe
     */
    boolean existsByCovoiturageAndUtilisateurAndStatutIn(Covoiturage covoiturage, Utilisateur utilisateur,
                                                         Collection<StatutReservation> statuts);
}
