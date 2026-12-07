package gestiontransports.repository;

import gestiontransports.enums.StatutCovoiturage;
import gestiontransports.model.Covoiturage;
import gestiontransports.model.Utilisateur;
import gestiontransports.model.Vehicule;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.time.LocalDateTime;
import java.util.Collection;
import java.util.List;
import java.util.Optional;

/**
 * Repository JPA pour l'entité {@link Covoiturage}.
 */
public interface CovoiturageRepository extends JpaRepository<Covoiturage, Integer> {

    /**
     * Recherche par identifiant en excluant les éléments supprimés (redéfinit la méthode de {@link JpaRepository}).
     *
     * @param id l'identifiant
     * @return l'élément, vide s'il n'existe pas ou a été supprimé
     */
    @Override
    @Query("SELECT c FROM Covoiturage c WHERE c.id = ?1 AND c.estSupprime = false")
    Optional<Covoiturage> findById(Integer id);

    /**
     * Liste les éléments non supprimés (redéfinit la méthode de {@link JpaRepository}).
     *
     * @return les éléments actifs
     */
    @Override
    @Query("SELECT c FROM Covoiturage c WHERE c.estSupprime = false")
    List<Covoiturage> findAll();

    /**
     * Retourne les covoiturages d'un véhicule dans les statuts donnés
     * (utilisé pour détecter un chevauchement d'horaires sur le même véhicule).
     *
     * @param vehicule le véhicule
     * @param statuts  les statuts à prendre en compte
     * @return la liste des covoiturages correspondants
     */
    @Query("SELECT c FROM Covoiturage c WHERE c.vehicule = ?1 AND c.statut IN ?2 AND c.estSupprime = false")
    List<Covoiturage> findByVehiculeAndStatutIn(Vehicule vehicule, Collection<StatutCovoiturage> statuts);

    /**
     * Retourne les covoiturages d'un statut donné partant au plus tard à la date fournie
     * (utilisé par le scheduler de mise à jour des statuts).
     *
     * @param statut le statut recherché
     * @param date   la borne supérieure de la date de départ
     * @return la liste des covoiturages correspondants
     */
    @Query("SELECT c FROM Covoiturage c WHERE c.statut = ?1 AND c.dateHeureDebut <= ?2 AND c.estSupprime = false")
    List<Covoiturage> findByStatutAndDateHeureDebutLessThanEqual(StatutCovoiturage statut, LocalDateTime date);

    /**
     * Retourne les covoiturages publiés par un conducteur, du départ le plus récent au plus ancien.
     *
     * @param utilisateur le conducteur
     * @return la liste de ses covoiturages
     */
    @Query("SELECT c FROM Covoiturage c WHERE c.utilisateur = ?1 AND c.estSupprime = false ORDER BY c.dateHeureDebut DESC")
    List<Covoiturage> findByUtilisateurOrderByDateHeureDebutDesc(Utilisateur utilisateur);


    /**
     * Indique si un utilisateur a publié au moins un covoiturage dans les statuts donnés.
     *
     * @param utilisateur le conducteur
     * @param statuts     les statuts recherchés
     * @return {@code true} si au moins un covoiturage correspond
     */
    @Query("SELECT COUNT(c) > 0 FROM Covoiturage c WHERE c.utilisateur = ?1 AND c.statut IN ?2 AND c.estSupprime = false")
    boolean existsByUtilisateurAndStatutIn(Utilisateur utilisateur, Collection<StatutCovoiturage> statuts);
}
