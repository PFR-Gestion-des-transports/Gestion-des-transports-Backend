package gestiontransports.service;

import gestiontransports.dto.adresse.AdresseInputDTO;
import gestiontransports.dto.covoiturage.CovoiturageDTO;
import gestiontransports.dto.covoiturage.CreerCovoiturageRequest;
import gestiontransports.dto.covoiturage.ModifierCovoiturageDTO;
import gestiontransports.dto.covoiturage.ModifierPlacesCovoiturageDTO;
import gestiontransports.enums.StatutCovoiturage;
import gestiontransports.enums.StatutReservation;
import gestiontransports.enums.StatutVehicule;
import gestiontransports.model.Adresse;
import gestiontransports.model.Covoiturage;
import gestiontransports.model.ReservationCovoiturage;
import gestiontransports.model.ReservationVehicule;
import gestiontransports.model.Utilisateur;
import gestiontransports.model.Vehicule;
import gestiontransports.repository.AdresseRepository;
import gestiontransports.repository.CovoiturageRepository;
import gestiontransports.repository.ReservationCovoiturageRepository;
import gestiontransports.repository.ReservationVehiculeRepository;
import gestiontransports.repository.VehiculeRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyCollection;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class CovoiturageServiceTest {

    @Mock
    private CovoiturageRepository covoiturageRepository;
    @Mock
    private AdresseRepository adresseRepository;
    @Mock
    private VehiculeRepository vehiculeRepository;
    @Mock
    private ReservationCovoiturageRepository reservationCovoiturageRepository;
    @Mock
    private ReservationVehiculeRepository reservationVehiculeRepository;
    @Mock
    private UtilisateurContextService utilisateurContextService;

    @InjectMocks
    private CovoiturageService covoiturageService;

    private Utilisateur conducteur;
    private Utilisateur autre;
    private Vehicule vehicule;
    private Covoiturage covoiturage;
    private Adresse adresse;

    @BeforeEach
    void setUp() {
        conducteur = new Utilisateur();
        conducteur.setId(1);
        conducteur.setPrenom("Alice");
        conducteur.setNom("Martin");

        autre = new Utilisateur();
        autre.setId(2);

        vehicule = new Vehicule();
        vehicule.setId(1);
        vehicule.setNombreDePlace(5);
        vehicule.setStatutVehicule(StatutVehicule.EN_SERVICE);
        vehicule.setEstVehiculeService(false);
        vehicule.setUtilisateur(conducteur);

        adresse = new Adresse();
        adresse.setId(1);
        adresse.setVille("Montpellier");
        adresse.setRue("Avenue d'Occitanie");
        adresse.setNumeroRue("10");

        covoiturage = new Covoiturage();
        covoiturage.setId(1);
        covoiturage.setNbrPlaceInitial(3);
        covoiturage.setNbrPlaceRestante(3);
        covoiturage.setStatut(StatutCovoiturage.PAS_COMMENCER);
        covoiturage.setVehicule(vehicule);
        covoiturage.setUtilisateur(conducteur);
        covoiturage.setAdresseDepart(adresse);
        covoiturage.setAdresseArrivee(adresse);
        covoiturage.setDateHeureDebut(LocalDateTime.now().plusDays(5));
        covoiturage.setDureeMinutes(90);

        when(utilisateurContextService.getCurrentUser()).thenReturn(conducteur);
        when(vehiculeRepository.findById(1)).thenReturn(Optional.of(vehicule));
        when(covoiturageRepository.findById(1)).thenReturn(Optional.of(covoiturage));
        when(covoiturageRepository.findByIdPourMiseAJour(1)).thenReturn(Optional.of(covoiturage));
        when(adresseRepository.findByVilleAndRueAndNumeroRue(anyString(), anyString(), anyString()))
                .thenReturn(Optional.of(adresse));
        when(covoiturageRepository.save(any(Covoiturage.class))).thenAnswer(inv -> {
            Covoiturage enregistre = inv.getArgument(0);
            if (enregistre.getId() == null) {
                enregistre.setId(42);
            }
            return enregistre;
        });
        when(covoiturageRepository.findByVehiculeAndStatutIn(eq(vehicule), anyCollection())).thenReturn(List.of());

        // Service d'annulation réel (il ne dépend que de mocks) pour vérifier ses effets.
        covoiturageService = new CovoiturageService(covoiturageRepository, adresseRepository, vehiculeRepository,
                reservationCovoiturageRepository, reservationVehiculeRepository, utilisateurContextService,
                new AnnulationCovoiturageService(covoiturageRepository, reservationCovoiturageRepository));
    }

    private AdresseInputDTO adresseInput() {
        AdresseInputDTO dto = new AdresseInputDTO();
        dto.setVille("Montpellier");
        dto.setRue("Avenue d'Occitanie");
        dto.setNumeroRue("10");
        return dto;
    }

    private <T extends CreerCovoiturageRequest> T remplir(T request, int places, LocalDateTime depart) {
        request.setNbrPlaceInitial(places);
        request.setDateHeureDebut(depart);
        request.setDureeMinutes(90);
        request.setAdresseDepart(adresseInput());
        request.setAdresseArrivee(adresseInput());
        request.setVehiculeId(1);
        return request;
    }

    private static void assertStatut(HttpStatus attendu, Runnable action) {
        ResponseStatusException ex = assertThrows(ResponseStatusException.class, action::run);
        assertEquals(attendu, ex.getStatusCode());
    }

    // ---------------------------------------------------------------- lecture

    @Test
    void findAll_ShouldReturnList() {
        when(covoiturageRepository.findAll()).thenReturn(List.of(covoiturage));
        assertEquals(1, covoiturageService.findAll().size());
    }

    @Test
    void findById_ShouldExposeRemainingPlacesDriverAndDuration() {
        covoiturage.setNbrPlaceRestante(2);

        CovoiturageDTO result = covoiturageService.findById(1);

        assertEquals(2, result.getNbrPlaceRestante());
        assertEquals(90, result.getDureeMinutes());
        assertEquals("Alice", result.getConducteur().getPrenom());
    }

    @Test
    void findById_ShouldThrow404_WhenNotExists() {
        when(covoiturageRepository.findById(99)).thenReturn(Optional.empty());
        assertStatut(HttpStatus.NOT_FOUND, () -> covoiturageService.findById(99));
    }

    @Test
    void findMesAnnonces_ShouldReturnCarpoolsOfCurrentUser() {
        when(covoiturageRepository.findByUtilisateurOrderByDateHeureDebutDesc(conducteur)).thenReturn(List.of(covoiturage));
        assertEquals(1, covoiturageService.findMesAnnonces().size());
    }

    // ---------------------------------------------------------------- création

    @Test
    void create_ShouldSucceed_WithOwnPersonalVehicle() {
        CovoiturageDTO result = covoiturageService.create(
                remplir(new CreerCovoiturageRequest(), 3, LocalDateTime.now().plusDays(2)));

        assertNotNull(result);
        assertEquals(StatutCovoiturage.PAS_COMMENCER, result.getStatut());
        assertEquals(3, result.getNbrPlaceRestante());
    }

    @Test
    void create_ShouldThrow400_WhenPersonalVehicleBelongsToSomeoneElse() {
        vehicule.setUtilisateur(autre);
        assertStatut(HttpStatus.BAD_REQUEST, () -> covoiturageService.create(
                remplir(new CreerCovoiturageRequest(), 3, LocalDateTime.now().plusDays(2))));
        verify(covoiturageRepository, never()).save(any());
    }

    @Test
    void create_ShouldThrow400_WhenVehicleIsNotInService() {
        vehicule.setStatutVehicule(StatutVehicule.EN_REPARATION);
        assertStatut(HttpStatus.BAD_REQUEST, () -> covoiturageService.create(
                remplir(new CreerCovoiturageRequest(), 3, LocalDateTime.now().plusDays(2))));
    }

    @Test
    void create_ShouldThrow400_WhenDepartureIsInThePast() {
        assertStatut(HttpStatus.BAD_REQUEST, () -> covoiturageService.create(
                remplir(new CreerCovoiturageRequest(), 3, LocalDateTime.now().minusHours(1))));
    }

    @Test
    void create_ShouldThrow400_WhenPlacesExceedVehicleCapacityMinusDriver() {
        // 5 places dont le conducteur : 4 places passagers au maximum
        assertStatut(HttpStatus.BAD_REQUEST, () -> covoiturageService.create(
                remplir(new CreerCovoiturageRequest(), 5, LocalDateTime.now().plusDays(2))));
    }

    @Test
    void create_ShouldThrow400_WhenServiceVehicleIsNotReservedByDriver() {
        vehicule.setEstVehiculeService(true);
        vehicule.setUtilisateur(autre);
        when(reservationVehiculeRepository.findByUtilisateurAndStatutReservationIn(eq(conducteur), any()))
                .thenReturn(List.of());

        assertStatut(HttpStatus.BAD_REQUEST, () -> covoiturageService.create(
                remplir(new CreerCovoiturageRequest(), 3, LocalDateTime.now().plusDays(2))));
    }

    @Test
    void create_ShouldSucceed_WhenServiceVehicleIsReservedOverWholeTrip() {
        LocalDateTime depart = LocalDateTime.now().plusDays(2);
        vehicule.setEstVehiculeService(true);
        vehicule.setUtilisateur(autre);
        ReservationVehicule reservation = new ReservationVehicule();
        reservation.setVehicule(vehicule);
        reservation.setUtilisateur(conducteur);
        reservation.setDateHeureDebut(depart.minusHours(1));
        reservation.setDateHeureFin(depart.plusDays(1));
        reservation.setStatutReservation(StatutReservation.PAS_COMMENCEE);
        when(reservationVehiculeRepository.findByUtilisateurAndStatutReservationIn(eq(conducteur), any()))
                .thenReturn(List.of(reservation));

        assertNotNull(covoiturageService.create(remplir(new CreerCovoiturageRequest(), 3, depart)));
    }

    @Test
    void create_ShouldThrow400_WhenVehicleUsedByOverlappingCarpool() {
        LocalDateTime depart = LocalDateTime.now().plusDays(2);
        Covoiturage autreTrajet = new Covoiturage();
        autreTrajet.setId(2);
        autreTrajet.setDateHeureDebut(depart.minusMinutes(30)); // se termine 1h après notre départ
        autreTrajet.setDureeMinutes(90);
        when(covoiturageRepository.findByVehiculeAndStatutIn(eq(vehicule), anyCollection())).thenReturn(List.of(autreTrajet));

        assertStatut(HttpStatus.BAD_REQUEST, () -> covoiturageService.create(remplir(new CreerCovoiturageRequest(), 3, depart)));
    }

    @Test
    void create_ShouldSucceed_WhenOtherCarpoolEndsBeforeDeparture() {
        LocalDateTime depart = LocalDateTime.now().plusDays(2);
        Covoiturage autreTrajet = new Covoiturage();
        autreTrajet.setId(2);
        autreTrajet.setDateHeureDebut(depart.minusHours(3));
        autreTrajet.setDureeMinutes(60);
        when(covoiturageRepository.findByVehiculeAndStatutIn(eq(vehicule), anyCollection())).thenReturn(List.of(autreTrajet));

        assertNotNull(covoiturageService.create(remplir(new CreerCovoiturageRequest(), 3, depart)));
    }

    // ---------------------------------------------------------------- modification

    @Test
    void update_ShouldSucceed_WithSameVehicle_IgnoringItself() {
        when(covoiturageRepository.findByVehiculeAndStatutIn(eq(vehicule), anyCollection())).thenReturn(List.of(covoiturage));

        CovoiturageDTO result = covoiturageService.update(1,
                remplir(new ModifierCovoiturageDTO(), 3, covoiturage.getDateHeureDebut()));

        assertNotNull(result);
    }

    @Test
    void update_ShouldRecomputeRemainingPlaces() {
        when(reservationCovoiturageRepository.countByCovoiturageAndStatutIn(eq(covoiturage), any())).thenReturn(2L);

        CovoiturageDTO result = covoiturageService.update(1,
                remplir(new ModifierCovoiturageDTO(), 4, covoiturage.getDateHeureDebut()));

        assertEquals(4, result.getNbrPlaceInitial());
        assertEquals(2, result.getNbrPlaceRestante());
    }

    @Test
    void update_ShouldThrow400_WhenNewCapacityBelowReservedPlaces() {
        when(reservationCovoiturageRepository.countByCovoiturageAndStatutIn(eq(covoiturage), any())).thenReturn(3L);

        assertStatut(HttpStatus.BAD_REQUEST, () -> covoiturageService.update(1,
                remplir(new ModifierCovoiturageDTO(), 2, covoiturage.getDateHeureDebut())));
        verify(covoiturageRepository, never()).save(any());
    }

    @Test
    void update_ShouldThrow400_WhenCancelled() {
        covoiturage.setStatut(StatutCovoiturage.ANNULE);
        assertStatut(HttpStatus.BAD_REQUEST, () -> covoiturageService.update(1,
                remplir(new ModifierCovoiturageDTO(), 3, covoiturage.getDateHeureDebut())));
    }

    @Test
    void update_ShouldThrow400_WhenLessThan24HoursBeforeDeparture() {
        covoiturage.setDateHeureDebut(LocalDateTime.now().plusHours(12));
        ResponseStatusException ex = assertThrows(ResponseStatusException.class, () -> covoiturageService.update(1,
                remplir(new ModifierCovoiturageDTO(), 3, LocalDateTime.now().plusDays(3))));
        assertEquals("Impossible de modifier un covoiturage moins de 24 heures avant son départ", ex.getReason());
    }

    @Test
    void update_ShouldThrow400_WhenNewDepartureIsWithin24Hours() {
        ResponseStatusException ex = assertThrows(ResponseStatusException.class, () -> covoiturageService.update(1,
                remplir(new ModifierCovoiturageDTO(), 3, LocalDateTime.now().plusHours(10))));
        assertEquals(HttpStatus.BAD_REQUEST, ex.getStatusCode());
        assertEquals("Le nouveau départ doit être au moins 24 heures après maintenant", ex.getReason());
        verify(covoiturageRepository, never()).save(any());
    }

    // ---------------------------------------------------------------- places, annulation, suppression

    @Test
    void modifierPlaces_ShouldThrow400_WhenAboveInitialMinusReserved() {
        when(reservationCovoiturageRepository.countByCovoiturageAndStatutIn(eq(covoiturage), any())).thenReturn(2L);
        ModifierPlacesCovoiturageDTO request = new ModifierPlacesCovoiturageDTO();
        request.setNbrPlaceRestante(2);

        assertStatut(HttpStatus.BAD_REQUEST, () -> covoiturageService.modifierPlaces(1, request));
    }

    @Test
    void modifierPlaces_ShouldSucceed_WhenValueIsValid() {
        when(reservationCovoiturageRepository.countByCovoiturageAndStatutIn(eq(covoiturage), any())).thenReturn(1L);
        ModifierPlacesCovoiturageDTO request = new ModifierPlacesCovoiturageDTO();
        request.setNbrPlaceRestante(1);

        assertEquals(1, covoiturageService.modifierPlaces(1, request).getNbrPlaceRestante());
    }

    @Test
    void annuler_ShouldCancelCarpoolAndPassengerReservations() {
        ReservationCovoiturage reservation = new ReservationCovoiturage();
        reservation.setStatut(StatutReservation.PAS_COMMENCEE);
        when(reservationCovoiturageRepository.findByCovoiturageAndStatutIn(eq(covoiturage), any())).thenReturn(List.of(reservation));

        CovoiturageDTO result = covoiturageService.annuler(1);

        assertEquals(StatutCovoiturage.ANNULE, result.getStatut());
        assertEquals(StatutReservation.ANNULEE, reservation.getStatut());
    }

    @Test
    void annuler_ShouldThrow400_WhenAlreadyStarted() {
        covoiturage.setStatut(StatutCovoiturage.EN_COURS);
        assertStatut(HttpStatus.BAD_REQUEST, () -> covoiturageService.annuler(1));
    }

    @Test
    void deleteById_ShouldSucceed_WhenNoPassenger() {
        covoiturageService.deleteById(1);
        assertTrue(covoiturage.isEstSupprime());
        assertNotNull(covoiturage.getDateSuppression());
        verify(covoiturageRepository).save(covoiturage);
        verify(covoiturageRepository, never()).delete(any());
    }

    @Test
    void deleteById_ShouldThrow409_WhenCarpoolHasPassengers() {
        when(reservationCovoiturageRepository.countByCovoiturageAndStatutIn(eq(covoiturage), any())).thenReturn(1L);
        assertStatut(HttpStatus.CONFLICT, () -> covoiturageService.deleteById(1));
        assertFalse(covoiturage.isEstSupprime());
    }

    @Test
    void deleteById_ShouldThrow400_WhenInProgress() {
        covoiturage.setStatut(StatutCovoiturage.EN_COURS);
        assertStatut(HttpStatus.BAD_REQUEST, () -> covoiturageService.deleteById(1));
    }

    // ---------------------------------------------------------------- scheduler

    @Test
    void scheduler_ShouldStartCarpoolsWhoseDepartureHasPassed() {
        covoiturage.setDateHeureDebut(LocalDateTime.now().minusMinutes(10));
        ReservationCovoiturage reservation = new ReservationCovoiturage();
        reservation.setStatut(StatutReservation.PAS_COMMENCEE);
        when(covoiturageRepository.findByStatutAndDateHeureDebutLessThanEqual(eq(StatutCovoiturage.PAS_COMMENCER), any()))
                .thenReturn(List.of(covoiturage));
        when(reservationCovoiturageRepository.findByCovoiturageAndStatutIn(covoiturage, List.of(StatutReservation.PAS_COMMENCEE)))
                .thenReturn(List.of(reservation));

        covoiturageService.mettreAJourStatutsCovoiturages();

        assertEquals(StatutCovoiturage.EN_COURS, covoiturage.getStatut());
        assertEquals(StatutReservation.COMMENCEE, reservation.getStatut());
    }

    @Test
    void scheduler_ShouldFinishCarpoolsAfterEstimatedArrival() {
        covoiturage.setStatut(StatutCovoiturage.EN_COURS);
        covoiturage.setDateHeureDebut(LocalDateTime.now().minusHours(2)); // durée 90 min : arrivé
        ReservationCovoiturage reservation = new ReservationCovoiturage();
        reservation.setStatut(StatutReservation.COMMENCEE);
        when(covoiturageRepository.findByStatutAndDateHeureDebutLessThanEqual(eq(StatutCovoiturage.EN_COURS), any()))
                .thenReturn(List.of(covoiturage));
        when(reservationCovoiturageRepository.findByCovoiturageAndStatutIn(covoiturage, List.of(StatutReservation.COMMENCEE)))
                .thenReturn(List.of(reservation));

        covoiturageService.mettreAJourStatutsCovoiturages();

        assertEquals(StatutCovoiturage.TERMINE, covoiturage.getStatut());
        assertEquals(StatutReservation.TERMINEE, reservation.getStatut());
    }

    @Test
    void scheduler_ShouldKeepCarpoolInProgressBeforeArrival() {
        covoiturage.setStatut(StatutCovoiturage.EN_COURS);
        covoiturage.setDateHeureDebut(LocalDateTime.now().minusMinutes(30));
        when(covoiturageRepository.findByStatutAndDateHeureDebutLessThanEqual(eq(StatutCovoiturage.EN_COURS), any()))
                .thenReturn(List.of(covoiturage));

        covoiturageService.mettreAJourStatutsCovoiturages();

        assertEquals(StatutCovoiturage.EN_COURS, covoiturage.getStatut());
    }
}
