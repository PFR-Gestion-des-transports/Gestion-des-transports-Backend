package gestiontransports.repository;

import gestiontransports.dto.reservation.CreerReservationCovoiturageDTO;
import gestiontransports.enums.Categorie;
import gestiontransports.enums.Motorisation;
import gestiontransports.enums.Role;
import gestiontransports.enums.StatutCovoiturage;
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
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.web.server.ResponseStatusException;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.when;

/**
 * Vérifie sur H2, avec de vraies transactions concurrentes, qu'un double clic sur « Réserver »
 * ne crée qu'une réservation : le verrou posé sur le covoiturage fait passer les deux demandes
 * l'une après l'autre, et la seconde voit la première.
 */
@DataJpaTest
@Import(ReservationCovoiturageService.class)
@Transactional(propagation = Propagation.NOT_SUPPORTED)
@TestPropertySource(properties = {
        "spring.jpa.database-platform=org.hibernate.dialect.H2Dialect",
        "spring.jpa.hibernate.ddl-auto=create-drop"
})
class ConcurrenceReservationsJpaTest {

    private static final int DEMANDES_SIMULTANEES = 2;

    @Autowired private EntityManager em;
    @Autowired private PlatformTransactionManager transactionManager;
    @Autowired private ReservationCovoiturageService reservationService;
    @Autowired private ReservationCovoiturageRepository reservationRepository;
    @Autowired private CovoiturageRepository covoiturageRepository;
    @MockBean private UtilisateurContextService utilisateurContextService;

    private TransactionTemplate transaction;
    private Integer covoiturageId;
    private Utilisateur passager;

    @BeforeEach
    void setUp() {
        transaction = new TransactionTemplate(transactionManager);
        transaction.executeWithoutResult(statut -> {
            Adresse adresse = new Adresse();
            adresse.setVille("Nantes");
            adresse.setRue("Rue de la Paix");
            adresse.setNumeroRue("1");
            em.persist(adresse);

            Utilisateur conducteur = utilisateur("conducteur.concurrence@test.fr", adresse);
            passager = utilisateur("passager.concurrence@test.fr", adresse);

            Vehicule vehicule = new Vehicule();
            vehicule.setImmatriculation("CC-123-CC");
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

            Covoiturage covoiturage = new Covoiturage();
            covoiturage.setNbrPlaceInitial(3);
            covoiturage.setNbrPlaceRestante(3);
            covoiturage.setDateHeureDebut(LocalDateTime.now().plusDays(2));
            covoiturage.setDureeMinutes(60);
            covoiturage.setAdresseDepart(adresse);
            covoiturage.setAdresseArrivee(adresse);
            covoiturage.setUtilisateur(conducteur);
            covoiturage.setVehicule(vehicule);
            covoiturage.setStatut(StatutCovoiturage.PAS_COMMENCER);
            em.persist(covoiturage);
            covoiturageId = covoiturage.getId();
        });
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

    @Test
    void create_ShouldKeepOneReservation_WhenSameUserBooksTwiceAtTheSameTime() throws Exception {
        when(utilisateurContextService.getCurrentUser()).thenReturn(passager);
        CreerReservationCovoiturageDTO demande = new CreerReservationCovoiturageDTO();
        demande.setCovoiturageId(covoiturageId);

        CountDownLatch depart = new CountDownLatch(1);
        ExecutorService executeur = Executors.newFixedThreadPool(DEMANDES_SIMULTANEES);
        List<Future<HttpStatus>> resultats = new ArrayList<>();
        for (int i = 0; i < DEMANDES_SIMULTANEES; i++) {
            resultats.add(executeur.submit(() -> {
                depart.await();
                try {
                    reservationService.create(demande);
                    return HttpStatus.CREATED;
                } catch (ResponseStatusException e) {
                    return HttpStatus.valueOf(e.getStatusCode().value());
                }
            }));
        }
        depart.countDown();
        executeur.shutdown();
        assertThat(executeur.awaitTermination(30, TimeUnit.SECONDS)).isTrue();

        List<HttpStatus> statuts = new ArrayList<>();
        for (Future<HttpStatus> resultat : resultats) {
            statuts.add(resultat.get());
        }
        assertThat(statuts).containsExactlyInAnyOrder(HttpStatus.CREATED, HttpStatus.CONFLICT);
        transaction.executeWithoutResult(statut -> {
            assertThat(reservationRepository.findByUtilisateur(passager)).hasSize(1);
            assertThat(covoiturageRepository.findById(covoiturageId).orElseThrow().getNbrPlaceRestante()).isEqualTo(2);
        });
    }
}
