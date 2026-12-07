package gestiontransports.repository;

import gestiontransports.model.Utilisateur;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import java.util.List;
import java.util.Optional;

/**
 * Repository JPA pour l'entité {@link Utilisateur}.
 * Étend les opérations CRUD standard avec une recherche par email,
 * utilisée notamment lors de l'authentification JWT.
 */
public interface UtilisateurRepository extends JpaRepository<Utilisateur, Integer> {

    /**
     * Recherche un utilisateur non supprimé par son identifiant (redéfinit la méthode de {@link JpaRepository}).
     *
     * @param id l'identifiant
     * @return l'utilisateur, vide s'il n'existe pas ou a été supprimé
     */
    @Override
    @Query("SELECT u FROM Utilisateur u WHERE u.id = :id AND u.estSupprime = false")
    Optional<Utilisateur> findById(@Param("id") Integer id);

    /**
     * Liste les utilisateurs non supprimés (redéfinit la méthode de {@link JpaRepository}).
     *
     * @return les utilisateurs actifs
     */
    @Override
    @Query("SELECT u FROM Utilisateur u WHERE u.estSupprime = false")
    List<Utilisateur> findAll();

    /**
     * Recherche un utilisateur par son adresse email.
     * Utilisée par la couche de sécurité pour charger les détails de l'utilisateur lors de la
     * vérification du token JWT ou lors de la connexion.
     *
     * @param email l'adresse email unique de l'utilisateur
     * @return un {@link Optional} contenant l'utilisateur si trouvé, vide sinon
     */
    @Query("SELECT u FROM Utilisateur u WHERE u.email = :email AND u.estSupprime = false")
    Optional<Utilisateur> findByEmail(@Param("email") String email);

    /**
     * Indique si un email est déjà pris, y compris par un compte supprimé (suppression logique).
     * Requête native pour échapper au filtre {@code est_supprime = false} de l'entité.
     *
     * @param email l'adresse email à tester
     * @return le nombre de comptes, supprimés ou non, utilisant cet email
     */
    @Query(value = "SELECT COUNT(*) FROM utilisateur WHERE email = :email", nativeQuery = true)
    long compterParEmailYComprisSupprimes(@Param("email") String email);
}
