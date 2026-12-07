package gestiontransports.repository;

import gestiontransports.enums.Categorie;
import gestiontransports.enums.Motorisation;
import gestiontransports.enums.Role;
import gestiontransports.enums.StatutVehicule;
import gestiontransports.model.Adresse;
import gestiontransports.model.Utilisateur;
import gestiontransports.model.Vehicule;
import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.test.context.TestPropertySource;

import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Vérifie sur H2 la requête des véhicules personnels d'un utilisateur (page « Mes véhicules »).
 */
@DataJpaTest
@TestPropertySource(properties = {
        "spring.jpa.database-platform=org.hibernate.dialect.H2Dialect",
        "spring.jpa.hibernate.ddl-auto=create-drop"
})
class VehiculeRepositoryJpaTest {

    @Autowired private EntityManager em;
    @Autowired private VehiculeRepository vehiculeRepository;

    private Adresse adresse;
    private Utilisateur proprietaire;

    @BeforeEach
    void setUp() {
        adresse = new Adresse();
        adresse.setVille("Montpellier");
        adresse.setRue("rue de la Loge");
        adresse.setNumeroRue("12");
        em.persist(adresse);
        proprietaire = utilisateur("camille@test.fr");
    }

    @Test
    void findPersonnelsByUtilisateur_ShouldReturnAllStatuses_WhenVehiclesArePersonalAndNotDeleted() {
        Vehicule enService = vehicule("AA-001-AA", proprietaire, StatutVehicule.EN_SERVICE, false);
        Vehicule enReparation = vehicule("AA-002-AA", proprietaire, StatutVehicule.EN_REPARATION, false);
        Vehicule horsService = vehicule("AA-003-AA", proprietaire, StatutVehicule.HORS_SERVICE, false);
        Vehicule supprime = vehicule("AA-004-AA", proprietaire, StatutVehicule.EN_SERVICE, false);
        supprime.marquerSupprime();
        vehicule("AA-005-AA", proprietaire, StatutVehicule.EN_SERVICE, true);
        vehicule("AA-006-AA", utilisateur("autre@test.fr"), StatutVehicule.EN_SERVICE, false);
        em.flush();
        em.clear();

        assertThat(vehiculeRepository.findPersonnelsByUtilisateur(proprietaire))
                .extracting(Vehicule::getId)
                .containsExactly(enService.getId(), enReparation.getId(), horsService.getId());
    }

    @Test
    void findPersonnelsByUtilisateur_ShouldReturnEmpty_WhenUserHasNoVehicle() {
        assertThat(vehiculeRepository.findPersonnelsByUtilisateur(proprietaire)).isEmpty();
    }

    private Utilisateur utilisateur(String email) {
        Utilisateur u = new Utilisateur();
        u.setPrenom("Camille");
        u.setNom("Martin");
        u.setEmail(email);
        u.setMotDePasse("x");
        u.setAdresse(adresse);
        u.setRoles(Set.of(Role.COLLABORATEUR));
        em.persist(u);
        return u;
    }

    private Vehicule vehicule(String immatriculation, Utilisateur utilisateur, StatutVehicule statut, boolean estVehiculeService) {
        Vehicule v = new Vehicule();
        v.setImmatriculation(immatriculation);
        v.setMarque("Renault");
        v.setModele("Clio");
        v.setUrlPhoto("photo.jpg");
        v.setCo2Km(100);
        v.setNombreDePlace(5);
        v.setCategorie(Categorie.CITADINES_POLYVALENTES);
        v.setMotorisation(Motorisation.ESSENCE);
        v.setStatutVehicule(statut);
        v.setEstVehiculeService(estVehiculeService);
        v.setUtilisateur(utilisateur);
        em.persist(v);
        return v;
    }
}
