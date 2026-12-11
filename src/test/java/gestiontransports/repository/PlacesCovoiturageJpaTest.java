package gestiontransports.repository;

import gestiontransports.dto.reservation.AnnulerReservationCovoiturageDTO;
import gestiontransports.dto.reservation.CreerReservationCovoiturageDTO;
import gestiontransports.dto.reservation.ReservationCovoiturageDTO;
import gestiontransports.enums.Categorie;
import gestiontransports.enums.Motorisation;
import gestiontransports.enums.Role;
import gestiontransports.enums.StatutCovoiturage;
import gestiontransports.enums.StatutReservation;
import gestiontransports.enums.StatutVehicule;
import gestiontransports.model.Adresse;
import gestiontransports.model.Covoiturage;
import gestiontransports.model.Utilisateur;
import gestiontransports.model.Vehicule;
import gestiontransports.service.ReservationCovoiturageService;
import gestiontransports.service.UtilisateurContextService;
import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpStatus;
import org.springframework.test.context.TestPropertySource;
import org.springframework.web.server.ResponseStatusException;

import java.time.LocalDateTime;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.when;

/**
 * Vérifie sur une vraie base (H2) les mises à jour atomiques du nombre de places (M11) :
 * la condition est évaluée par la base, jamais sur une valeur lue avant. Les tests du service
 * passent par le vrai contexte de persistance, vidé par chaque mise à jour atomique.
 */
@DataJpaTest
@Import(ReservationCovoiturageService.class)
@TestPropertySource(properties = {
        "spring.jpa.database-platform=org.hibernate.dialect.H2Dialect",
        "spring.jpa.hibernate.ddl-auto=create-drop"
})
class PlacesCovoiturageJpaTest {

    @Autowired private EntityManager em;
    @Autowired private CovoiturageRepository covoiturageRepository;
    @Autowired private ReservationCovoiturageService reservationService;
    @MockBean private UtilisateurContextService utilisateurContextService;

    private Covoiturage covoiturage;
    private Utilisateur passager;
    private Utilisateur autrePassager;

    @BeforeEach
    void setUp() {
        Adresse adresse = new Adresse();
        adresse.setVille("Nantes");
        adresse.setRue("Rue de la Paix");
        adresse.setNumeroRue("1");
        em.persist(adresse);

        Utilisateur conducteur = utilisateur("conducteur@test.fr", adresse);
        passager = utilisateur("passager@test.fr", adresse);
        autrePassager = utilisateur("autre@test.fr", adresse);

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

    private Utilisateur utilisateur(String email, Adresse adresse) {
        Utilisateur u = new Utilisateur();
        u.setPrenom("Jean");
        u.setNom("Dupont");
        u.setEmail(email);
        u.setMotDePasse("x");
        u.setAdresse(adresse);
        u.setRoles(Set.of(Role.COLLABORATEUR));
        em.persist(u);
        return u;
    }

    private ReservationCovoiturageDTO reserverEnTantQue(Utilisateur utilisateur) {
        when(utilisateurContextService.getCurrentUser()).thenReturn(utilisateur);
        CreerReservationCovoiturageDTO demande = new CreerReservationCovoiturageDTO();
        demande.setCovoiturageId(covoiturage.getId());
        return reservationService.create(demande);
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

    @Test
    void create_ShouldTakeLastPlaceAndRefuseNext_WhenRunThroughTheService() {
        ReservationCovoiturageDTO reservation = reserverEnTantQue(passager);

        assertThat(reservation.getCovoiturage().getNbrPlaceRestante()).isZero();
        assertThat(reservation.getUtilisateur().getId()).isEqualTo(passager.getId());
        assertThatThrownBy(() -> reserverEnTantQue(autrePassager))
                .isInstanceOfSatisfying(ResponseStatusException.class,
                        e -> assertThat(e.getStatusCode()).isEqualTo(HttpStatus.CONFLICT));
        assertThat(placesRestantes()).isZero();
    }

    @Test
    void annuler_ShouldGiveBackThePlaceAndSaveTheStatus_WhenRunThroughTheService() {
        ReservationCovoiturageDTO reservation = reserverEnTantQue(passager);
        AnnulerReservationCovoiturageDTO demande = new AnnulerReservationCovoiturageDTO();
        demande.setReservationId(reservation.getId());

        ReservationCovoiturageDTO annulee = reservationService.annuler(demande);

        assertThat(annulee.getStatut()).isEqualTo(StatutReservation.ANNULEE);
        assertThat(annulee.getCovoiturage().getNbrPlaceRestante()).isEqualTo(1);
        em.flush();
        em.clear();
        assertThat(placesRestantes()).isEqualTo(1);
        assertThat(reservationService.findMesReservations()).singleElement()
                .satisfies(r -> assertThat(r.getStatut()).isEqualTo(StatutReservation.ANNULEE));
    }

    @Test
    void delete_ShouldGiveBackThePlaceAndHideTheReservation_WhenRunThroughTheService() {
        ReservationCovoiturageDTO reservation = reserverEnTantQue(passager);

        reservationService.delete(reservation.getId());
        em.flush();
        em.clear();

        assertThat(placesRestantes()).isEqualTo(1);
        assertThat(reservationService.findMesReservations()).isEmpty();
    }
}
