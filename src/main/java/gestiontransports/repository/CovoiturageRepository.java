package gestiontransports.repository;

import gestiontransports.enums.StatutCovoiturage;
import gestiontransports.model.Covoiturage;
import gestiontransports.model.Utilisateur;
import gestiontransports.model.Vehicule;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Modifying;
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
     * Charge un covoiturage non supprimé en posant un verrou en écriture sur sa ligne
     * ({@code SELECT ... FOR UPDATE}) jusqu'à la fin de la transaction. Les réservations et les
     * modifications de places d'un même covoiturage s'exécutent ainsi l'une après l'autre.
     *
     * @param id l'identifiant du covoiturage
     * @return le covoiturage verrouillé, ou vide s'il n'existe pas ou est supprimé
     */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT c FROM Covoiturage c WHERE c.id = ?1 AND c.estSupprime = false")
    Optional<Covoiturage> findByIdPourMiseAJour(Integer id);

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

    /**
     * Retire une place au covoiturage en une seule requête, seulement s'il en reste une.
     * Deux réservations simultanées ne peuvent donc pas prendre la même dernière place.
     * Le contexte de persistance est vidé ensuite : relire le covoiturage pour avoir le nouveau nombre.
     *
     * @param id l'identifiant du covoiturage
     * @return 1 si une place a été prise, 0 si le covoiturage était complet
     */
    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("UPDATE Covoiturage c SET c.nbrPlaceRestante = c.nbrPlaceRestante - 1 WHERE c.id = ?1 AND c.nbrPlaceRestante > 0")
    int prendrePlace(Integer id);

    /**
     * Rend une place au covoiturage en une seule requête, sans dépasser le nombre de places initial.
     * Le contexte de persistance est vidé ensuite : relire le covoiturage pour avoir le nouveau nombre.
     *
     * @param id l'identifiant du covoiturage
     * @return 1 si une place a été rendue, 0 si le covoiturage était déjà plein
     */
    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("UPDATE Covoiturage c SET c.nbrPlaceRestante = c.nbrPlaceRestante + 1 "
            + "WHERE c.id = ?1 AND c.nbrPlaceRestante < c.nbrPlaceInitial")
    int rendrePlace(Integer id);
}
