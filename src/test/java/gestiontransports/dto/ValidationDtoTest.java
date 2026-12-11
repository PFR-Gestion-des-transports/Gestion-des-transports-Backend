package gestiontransports.dto;

import gestiontransports.dto.adresse.AdresseInputDTO;
import gestiontransports.dto.securite.CreerCompteRequestDTO;
import gestiontransports.dto.vehicule.CreerVehiculeRequestDTO;
import gestiontransports.enums.Categorie;
import gestiontransports.enums.Motorisation;
import gestiontransports.enums.StatutVehicule;
import jakarta.validation.ConstraintViolation;
import jakarta.validation.Validation;
import jakarta.validation.Validator;
import jakarta.validation.ValidatorFactory;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.util.Set;
import java.util.stream.Collectors;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Vérifie que les contraintes des DTO d'entrée sont alignées sur les colonnes : un texte trop long
 * ou un mot de passe trop court donne une erreur de validation (400) et pas une erreur SQL (500).
 */
class ValidationDtoTest {

    private static ValidatorFactory fabrique;
    private static Validator validator;

    @BeforeAll
    static void initialiser() {
        fabrique = Validation.buildDefaultValidatorFactory();
        validator = fabrique.getValidator();
    }

    @AfterAll
    static void fermer() {
        fabrique.close();
    }

    private static Set<String> champsEnErreur(Object dto) {
        return validator.validate(dto).stream()
                .map(ConstraintViolation::getPropertyPath)
                .map(Object::toString)
                .collect(Collectors.toSet());
    }

    private static CreerCompteRequestDTO compteValide() {
        CreerCompteRequestDTO dto = new CreerCompteRequestDTO();
        dto.setPrenom("Jean");
        dto.setNom("Dupont");
        dto.setEmail("jean.dupont@test.fr");
        dto.setMotDePasse("motdepasse");
        dto.setVille("Nantes");
        dto.setRue("Rue de la Paix");
        dto.setNumeroRue("1");
        return dto;
    }

    private static CreerVehiculeRequestDTO vehiculeValide() {
        CreerVehiculeRequestDTO dto = new CreerVehiculeRequestDTO();
        dto.setImmatriculation("AB-123-CD");
        dto.setMarque("Renault");
        dto.setModele("Clio");
        dto.setUrlPhoto("photo.jpg");
        dto.setCo2Km(100);
        dto.setNombreDePlace(5);
        dto.setCategorie(Categorie.CITADINES_POLYVALENTES);
        dto.setMotorisation(Motorisation.ESSENCE);
        dto.setStatutVehicule(StatutVehicule.EN_SERVICE);
        return dto;
    }

    @Test
    void creerCompte_ShouldBeValid_WhenAllFieldsAreCorrect() {
        assertThat(champsEnErreur(compteValide())).isEmpty();
    }

    @Test
    void creerCompte_ShouldRejectPassword_WhenShorterThan8Characters() {
        CreerCompteRequestDTO dto = compteValide();
        dto.setMotDePasse("court");
        assertThat(champsEnErreur(dto)).containsExactly("motDePasse");
    }

    @Test
    void creerCompte_ShouldRejectNameAndStreetNumber_WhenLongerThanColumns() {
        CreerCompteRequestDTO dto = compteValide();
        dto.setNom("x".repeat(51));
        dto.setNumeroRue("x".repeat(11));
        assertThat(champsEnErreur(dto)).containsExactlyInAnyOrder("nom", "numeroRue");
    }

    @Test
    void creerVehicule_ShouldRejectImmatriculationAndMarque_WhenLongerThanColumns() {
        CreerVehiculeRequestDTO dto = vehiculeValide();
        dto.setImmatriculation("x".repeat(21));
        dto.setMarque("x".repeat(51));
        assertThat(champsEnErreur(dto)).containsExactlyInAnyOrder("immatriculation", "marque");
    }

    @Test
    void adresse_ShouldRejectCity_WhenLongerThan100Characters() {
        AdresseInputDTO dto = new AdresseInputDTO();
        dto.setVille("x".repeat(101));
        dto.setRue("Rue de la Paix");
        dto.setNumeroRue("1");
        assertThat(champsEnErreur(dto)).containsExactly("ville");
    }
}
