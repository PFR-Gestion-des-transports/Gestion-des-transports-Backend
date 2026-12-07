package gestiontransports.repository;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import gestiontransports.model.Covoiturage;
import gestiontransports.model.Utilisateur;
import java.time.LocalDateTime;
import java.util.List;


/**
 * Repository JPA pour l'entité {@link Covoiturage}.
 * Propose des méthodes de recherche par adresse de départ, d'arrivée ou date de départ,
 * en plus des opérations CRUD standard héritées de {@link JpaRepository}.
 */
public interface CovoiturageRepository extends JpaRepository<Covoiturage, Integer> {

    @Query("SELECT COUNT(c) > 0 FROM Covoiturage c WHERE c.vehicule.id = :vehiculeId AND c.dateHeureDebut = :dateHeureDebut")
    boolean existsByVehiculeAndDatesOverlapping(
        @Param("vehiculeId") Integer vehiculeId, 
        @Param("dateHeureDebut") LocalDateTime dateHeureDebut
    );

    /**
     * Indique si un AUTRE covoiturage que celui identifié par {@code covoiturageExcluId}
     * utilise déjà ce véhicule à cette date et heure de départ. Utilisé lors de la modification
     * d'un covoiturage, pour que l'annonce modifiée ne se détecte pas elle-même.
     *
     * @param vehiculeId        l'identifiant du véhicule
     * @param dateHeureDebut    la date et heure de départ
     * @param covoiturageExcluId l'identifiant du covoiturage à ignorer
     * @return {@code true} si un autre covoiturage utilise le véhicule à cette date
     */
    @Query("SELECT COUNT(c) > 0 FROM Covoiturage c WHERE c.vehicule.id = :vehiculeId "
            + "AND c.dateHeureDebut = :dateHeureDebut AND c.id <> :covoiturageExcluId")
    boolean existsAutreCovoiturageAvecVehiculeEtDate(
        @Param("vehiculeId") Integer vehiculeId,
        @Param("dateHeureDebut") LocalDateTime dateHeureDebut,
        @Param("covoiturageExcluId") Integer covoiturageExcluId
    );

    /**
     * Retourne les covoiturages publiés par un conducteur, du départ le plus récent au plus ancien.
     *
     * @param utilisateur le conducteur
     * @return la liste de ses covoiturages
     */
    List<Covoiturage> findByUtilisateurOrderByDateHeureDebutDesc(Utilisateur utilisateur);

    /**
     * Retourne tous les covoiturages partant d'une adresse donnée.
     *
     * @param adresseDepartId l'identifiant de l'adresse de départ
     * @return la liste des covoiturages correspondants, vide si aucun résultat
     */
    List<Covoiturage> findByAdresseDepartId(Integer adresseDepartId);

    /**
     * Retourne tous les covoiturages à destination d'une adresse donnée.
     *
     * @param adresseArriveeId l'identifiant de l'adresse d'arrivée
     * @return la liste des covoiturages correspondants, vide si aucun résultat
     */
    List<Covoiturage> findByAdresseArriveeId(Integer adresseArriveeId);

    /**
     * Retourne tous les covoiturages planifiés à une date et heure de départ exactes.
     *
     * @param dateHeureDebut la date et heure de départ à rechercher
     * @return la liste des covoiturages correspondants, vide si aucun résultat
     */
    List<Covoiturage> findByDateHeureDebut(LocalDateTime dateHeureDebut);
}
