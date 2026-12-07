package gestiontransports.repository;

import gestiontransports.enums.StatutVehicule;
import gestiontransports.model.Utilisateur;
import gestiontransports.model.Vehicule;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.util.List;
import java.util.Optional;

/**
 * Repository JPA pour l'entité {@link Vehicule}.
 * Offre des requêtes de filtrage multi-critères et des vérifications d'unicité
 * sur l'immatriculation, en complément des opérations CRUD standard.
 */
public interface VehiculeRepository extends JpaRepository<Vehicule, Integer> {

    /**
     * Recherche par identifiant en excluant les éléments supprimés (redéfinit la méthode de {@link JpaRepository}).
     *
     * @param id l'identifiant
     * @return l'élément, vide s'il n'existe pas ou a été supprimé
     */
    @Override
    @Query("SELECT v FROM Vehicule v WHERE v.id = ?1 AND v.estSupprime = false")
    Optional<Vehicule> findById(Integer id);

    /**
     * Liste les éléments non supprimés (redéfinit la méthode de {@link JpaRepository}).
     *
     * @return les éléments actifs
     */
    @Override
    @Query("SELECT v FROM Vehicule v WHERE v.estSupprime = false")
    List<Vehicule> findAll();

    /**
     * Retourne les véhicules d'un utilisateur filtrés par statut et par type (service ou personnel).
     * Utilisé notamment pour lister les véhicules disponibles pour un covoiturage.
     *
     * @param utilisateur        le propriétaire du véhicule
     * @param statutVehicule     le statut souhaité (ex. : EN_SERVICE)
     * @param estVehiculeService {@code true} pour les véhicules de service, {@code false} pour les personnels
     * @return la liste des véhicules correspondant aux critères, vide si aucun résultat
     */
    @Query("SELECT v FROM Vehicule v WHERE v.utilisateur = ?1 AND v.statutVehicule = ?2 AND v.estVehiculeService = ?3"
            + " AND v.estSupprime = false")
    List<Vehicule> findByUtilisateurAndStatutVehiculeAndEstVehiculeService(
            Utilisateur utilisateur, StatutVehicule statutVehicule, Boolean estVehiculeService);

    /**
     * Retourne tous les véhicules personnels non supprimés d'un utilisateur, quel que soit leur statut,
     * du plus ancien au plus récent.
     *
     * @param utilisateur le propriétaire
     * @return ses véhicules personnels, vide s'il n'en a aucun
     */
    @Query("SELECT v FROM Vehicule v WHERE v.utilisateur = ?1 AND v.estVehiculeService = false AND v.estSupprime = false ORDER BY v.id")
    List<Vehicule> findPersonnelsByUtilisateur(Utilisateur utilisateur);

    /**
     * Vérifie si un véhicule avec cette immatriculation existe déjà en base.
     * Utilisé lors de la création pour garantir l'unicité de l'immatriculation.
     *
     * @param immatriculation le numéro d'immatriculation à vérifier
     * @return {@code true} si un véhicule avec cette immatriculation existe, {@code false} sinon
     */
    boolean existsByImmatriculation(String immatriculation);

    /**
     * Vérifie si un autre véhicule (différent de celui identifié par {@code id}) possède déjà
     * cette immatriculation. Utilisé lors de la mise à jour pour détecter les conflits.
     *
     * @param immatriculation le numéro d'immatriculation à vérifier
     * @param id              l'identifiant du véhicule exclu de la vérification
     * @return {@code true} si un autre véhicule a la même immatriculation, {@code false} sinon
     */
    boolean existsByImmatriculationAndIdNot(String immatriculation, Integer id);

    /**
     * Retourne les véhicules de service dans un statut donné.
     *
     * @param statutVehicule le statut recherché
     * @return la liste des véhicules de service correspondants
     */
    @Query("SELECT v FROM Vehicule v WHERE v.estVehiculeService = true AND v.statutVehicule = ?1 AND v.estSupprime = false")
    List<Vehicule> findByEstVehiculeServiceTrueAndStatutVehicule(StatutVehicule statutVehicule);

    /**
     * Indique si un utilisateur possède au moins un véhicule.
     *
     * @param utilisateur le propriétaire
     * @return {@code true} s'il possède au moins un véhicule
     */
    @Query("SELECT COUNT(v) > 0 FROM Vehicule v WHERE v.utilisateur = ?1 AND v.estSupprime = false")
    boolean existsByUtilisateur(Utilisateur utilisateur);

    /**
     * Retourne tous les véhicules de service non supprimés, quel que soit leur statut,
     * triés par marque puis modèle.
     *
     * @return la flotte de service
     */
    @Query("SELECT v FROM Vehicule v WHERE v.estVehiculeService = true AND v.estSupprime = false ORDER BY v.marque, v.modele, v.id")
    List<Vehicule> findFlotteService();
}
