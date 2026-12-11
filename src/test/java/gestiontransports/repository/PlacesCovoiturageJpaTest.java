package gestiontransports.repository;

import gestiontransports.enums.Categorie;
import gestiontransports.enums.Motorisation;
import gestiontransports.enums.Role;
import gestiontransports.enums.StatutCovoiturage;
import gestiontransports.enums.StatutVehicule;
import gestiontransports.model.Adresse;
import gestiontransports.model.Covoiturage;
import gestiontransports.model.Utilisateur;
import gestiontransports.model.Vehicule;
import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.test.context.TestPropertySource;

import java.time.LocalDateTime;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Vérifie sur une vraie base (H2) les mises à jour atomiques du nombre de places (M11) :
 * la condition est évaluée par la base, jamais sur une valeur lue avant.
 */
@DataJpaTest
@TestPropertySource(properties = {
        "spring.jpa.database-platform=org.hibernate.dialect.H2Dialect",
        "spring.jpa.hibernate.ddl-auto=create-drop"
})
class PlacesCovoiturageJpaTest {

    @Autowired private EntityManager em;
    @Autowired private CovoiturageRepository covoiturageRepository;

    private Covoiturage covoiturage;

    @BeforeEach
    void setUp() {
        Adresse adresse = new Adresse();
        adresse.setVille("Nantes");
        adresse.setRue("Rue de la Paix");
        adresse.setNumeroRue("1");
        em.persist(adresse);

        Utilisateur conducteur = new Utilisateur();
        conducteur.setPrenom("Jean");
        conducteur.setNom("Dupont");
        conducteur.setEmail("conducteur@test.fr");
        conducteur.setMotDePasse("x");
        conducteur.setAdresse(adresse);
        conducteur.setRoles(Set.of(Role.COLLABORATEUR));
        em.persist(conducteur);

        Vehicule vehicule = new Vehicule();
        vehicule.setImmatriculation("AB-123-CD");
        vehicule.setMarque("Renault");
        vehicule.setModele("Clio");
        vehicule.setUrlPhoto("photo.jpg");
        vehicule.setCo2Km(100);
        vehicule.setNombreDePlace(5);
        vehicule.setCategorie(Categorie.CITADINES_POLYVALENTES);
        vehicule.setMotorisation(Motorisation.ESSENCE);
        vehicule.setStatutVehicule(StatutVehicule.EN_SERVICE);
        vehicule.setUtilisateur(conducteur);
        em.persist(vehicule);

        covoiturage = new Covoiturage();
        covoiturage.setNbrPlaceInitial(2);
        covoiturage.setNbrPlaceRestante(1);
        covoiturage.setDateHeureDebut(LocalDateTime.now().plusDays(2));
        covoiturage.setDureeMinutes(60);
        covoiturage.setAdresseDepart(adresse);
        covoiturage.setAdresseArrivee(adresse);
        covoiturage.setUtilisateur(conducteur);
        covoiturage.setVehicule(vehicule);
        covoiturage.setStatut(StatutCovoiturage.PAS_COMMENCER);
        em.persist(covoiturage);
        em.flush();
    }

    private int placesRestantes() {
        return covoiturageRepository.findById(covoiturage.getId()).orElseThrow().getNbrPlaceRestante();
    }

    @Test
    void prendrePlace_ShouldTakeTheLastPlaceOnce_WhenCalledTwice() {
        assertThat(covoiturageRepository.prendrePlace(covoiturage.getId())).isEqualTo(1);
        assertThat(covoiturageRepository.prendrePlace(covoiturage.getId())).isZero();
        assertThat(placesRestantes()).isZero();
    }

    @Test
    void rendrePlace_ShouldNotExceedInitialPlaces() {
        assertThat(covoiturageRepository.rendrePlace(covoiturage.getId())).isEqualTo(1);
        assertThat(covoiturageRepository.rendrePlace(covoiturage.getId())).isZero();
        assertThat(placesRestantes()).isEqualTo(2);
    }
}
