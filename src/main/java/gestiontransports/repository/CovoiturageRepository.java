package gestiontransports.repository;

import gestiontransports.enums.StatutCovoiturage;
import gestiontransports.model.Covoiturage;
import gestiontransports.model.Utilisateur;
import gestiontransports.model.Vehicule;
import org.springframework.data.jpa.repository.JpaRepository;

import java.time.LocalDateTime;
import java.util.Collection;
import java.util.List;

/**
 * Repository JPA pour l'entité {@link Covoiturage}.
 */
public interface CovoiturageRepository extends JpaRepository<Covoiturage, Integer> {

    /**
     * Retourne les covoiturages d'un véhicule dans les statuts donnés
     * (utilisé pour détecter un chevauchement d'horaires sur le même véhicule).
     *
     * @param vehicule le véhicule
     * @param statuts  les statuts à prendre en compte
     * @return la liste des covoiturages correspondants
     */
    List<Covoiturage> findByVehiculeAndStatutIn(Vehicule vehicule, Collection<StatutCovoiturage> statuts);

    /**
     * Retourne les covoiturages d'un statut donné partant au plus tard à la date fournie
     * (utilisé par le scheduler de mise à jour des statuts).
     *
     * @param statut le statut recherché
     * @param date   la borne supérieure de la date de départ
     * @return la liste des covoiturages correspondants
     */
    List<Covoiturage> findByStatutAndDateHeureDebutLessThanEqual(StatutCovoiturage statut, LocalDateTime date);

    /**
     * Retourne les covoiturages publiés par un conducteur, du départ le plus récent au plus ancien.
     *
     * @param utilisateur le conducteur
     * @return la liste de ses covoiturages
     */
    List<Covoiturage> findByUtilisateurOrderByDateHeureDebutDesc(Utilisateur utilisateur);

    /**
     * Indique si un véhicule est utilisé par au moins un covoiturage, quel que soit son statut.
     *
     * @param vehicule le véhicule
     * @return {@code true} si au moins un covoiturage référence ce véhicule
     */
    boolean existsByVehicule(Vehicule vehicule);

    /**
     * Indique si un utilisateur a publié au moins un covoiturage dans les statuts donnés.
     *
     * @param utilisateur le conducteur
     * @param statuts     les statuts recherchés
     * @return {@code true} si au moins un covoiturage correspond
     */
    boolean existsByUtilisateurAndStatutIn(Utilisateur utilisateur, Collection<StatutCovoiturage> statuts);
}
