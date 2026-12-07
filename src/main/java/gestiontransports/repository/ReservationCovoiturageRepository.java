package gestiontransports.repository;

import gestiontransports.model.ReservationCovoiturage;
import gestiontransports.model.Utilisateur;
import org.springframework.data.jpa.repository.JpaRepository;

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
}
