package gestiontransports.service;

import gestiontransports.dto.reservation.*;
import gestiontransports.repository.*;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import gestiontransports.model.*;
import gestiontransports.enums.StatutReservation;
import gestiontransports.enums.StatutCovoiturage;
import gestiontransports.enums.Role;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;
import java.util.Set;

import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class ReservationCovoiturageServiceTest {

    @Mock
    private ReservationCovoiturageRepository reservationCovoiturageRepository;
    @Mock
    private UtilisateurContextService utilisateurContextService;
    @Mock
    private CovoiturageRepository covoiturageRepository;

    @InjectMocks
    private ReservationCovoiturageService service;

    private Utilisateur mockUtilisateur;
    private Covoiturage mockCovoiturage;
    private ReservationCovoiturage mockReservation;

    @BeforeEach
    void setUp() {
        mockUtilisateur = new Utilisateur(); // Adaptez si Utilisateur possède un constructeur spécifique
        mockUtilisateur.setId(1);
        Adresse utilisateurAdresse = new Adresse();
        utilisateurAdresse.setId(3);
        mockUtilisateur.setAdresse(utilisateurAdresse);
        
        mockCovoiturage = new Covoiturage();
        mockCovoiturage.setId(10);
        mockCovoiturage.setNbrPlaceRestante(3);
        mockCovoiturage.setNbrPlaceInitial(3);
        mockCovoiturage.setStatut(StatutCovoiturage.PAS_COMMENCER); // Statut valide pour réserver
        mockCovoiturage.setDateHeureDebut(java.time.LocalDateTime.now().plusDays(2));
        Vehicule vehicule = new Vehicule();
        vehicule.setId(1);
        mockCovoiturage.setVehicule(vehicule);
        Adresse adresseDepart = new Adresse();
        adresseDepart.setId(1);
        mockCovoiturage.setAdresseDepart(adresseDepart);
        Adresse adresseArrivee = new Adresse();
        adresseArrivee.setId(2);
        mockCovoiturage.setAdresseArrivee(adresseArrivee);

        mockReservation = new ReservationCovoiturage();
        mockReservation.setId(1);
        mockReservation.setCovoiturage(mockCovoiturage);
        mockReservation.setUtilisateur(mockUtilisateur);
        mockReservation.setStatut(StatutReservation.PAS_COMMENCEE);

        Utilisateur conducteur = new Utilisateur();
        conducteur.setId(50);
        mockCovoiturage.setUtilisateur(conducteur);

        autreUtilisateur = new Utilisateur();
        autreUtilisateur.setId(2);
        autreUtilisateur.setRoles(Set.of(Role.COLLABORATEUR));

        admin = new Utilisateur();
        admin.setId(99);
        admin.setRoles(Set.of(Role.ADMINISTRATEUR));
    }

    private Utilisateur autreUtilisateur;
    private Utilisateur admin;

    // ---------- findById ----------

    @Test
    void findById_ShouldReturnDto_WhenUserIsPassenger() {
        when(reservationCovoiturageRepository.findById(1)).thenReturn(Optional.of(mockReservation));
        when(utilisateurContextService.getCurrentUser()).thenReturn(mockUtilisateur);

        ReservationCovoiturageDTO result = service.findById(1);

        assertEquals(1, result.getId());
    }

    @Test
    void findById_ShouldReturnDto_WhenUserIsDriver() {
        when(reservationCovoiturageRepository.findById(1)).thenReturn(Optional.of(mockReservation));
        when(utilisateurContextService.getCurrentUser()).thenReturn(mockCovoiturage.getUtilisateur());

        assertEquals(1, service.findById(1).getId());
    }

    @Test
    void findById_ShouldThrow403_WhenUserIsNotConcerned() {
        when(reservationCovoiturageRepository.findById(1)).thenReturn(Optional.of(mockReservation));
        when(utilisateurContextService.getCurrentUser()).thenReturn(autreUtilisateur);

        ResponseStatusException ex = assertThrows(ResponseStatusException.class, () -> service.findById(1));
        assertEquals(HttpStatus.FORBIDDEN, ex.getStatusCode());
    }

    @Test
    void findById_ShouldThrow404_WhenIdDoesNotExist() {
        when(reservationCovoiturageRepository.findById(1)).thenReturn(Optional.empty());

        ResponseStatusException ex = assertThrows(ResponseStatusException.class, () -> service.findById(1));
        assertEquals(HttpStatus.NOT_FOUND, ex.getStatusCode());
    }

    // ---------- findAll / mes réservations ----------

    @Test
    void findAll_ShouldReturnEverything_ForAdmin() {
        when(utilisateurContextService.getCurrentUser()).thenReturn(admin);
        when(reservationCovoiturageRepository.findAll()).thenReturn(Arrays.asList(mockReservation));

        assertEquals(1, service.findAll().size());
        verify(reservationCovoiturageRepository, never()).findByUtilisateur(any());
    }

    @Test
    void findAll_ShouldReturnOnlyOwnReservations_ForCollaborator() {
        when(utilisateurContextService.getCurrentUser()).thenReturn(autreUtilisateur);
        when(reservationCovoiturageRepository.findByUtilisateur(autreUtilisateur)).thenReturn(Collections.emptyList());

        List<ReservationCovoiturageDTO> result = service.findAll();

        assertTrue(result.isEmpty());
        verify(reservationCovoiturageRepository, never()).findAll();
    }

    @Test
    void findMesReservations_ShouldReturnReservationsOfCurrentUser() {
        when(utilisateurContextService.getCurrentUser()).thenReturn(mockUtilisateur);
        when(reservationCovoiturageRepository.findByUtilisateur(mockUtilisateur)).thenReturn(List.of(mockReservation));

        assertEquals(1, service.findMesReservations().size());
    }

    // ---------- create ----------

    @Test
    void create_ShouldSucceed_WhenDataIsValid() {
        CreerReservationCovoiturageDTO request = new CreerReservationCovoiturageDTO();
        request.setCovoiturageId(10);

        when(utilisateurContextService.getCurrentUser()).thenReturn(mockUtilisateur);
        when(covoiturageRepository.findById(10)).thenReturn(Optional.of(mockCovoiturage));
        when(covoiturageRepository.findByIdPourMiseAJour(10)).thenReturn(Optional.of(mockCovoiturage));
        when(covoiturageRepository.prendrePlace(10)).thenReturn(1);
        when(reservationCovoiturageRepository.save(any(ReservationCovoiturage.class))).thenReturn(mockReservation);

        ReservationCovoiturageDTO result = service.create(request);

        assertNotNull(result);
        verify(covoiturageRepository).prendrePlace(10);
        verify(reservationCovoiturageRepository, times(1)).save(any(ReservationCovoiturage.class));
    }

    @Test
    void create_ShouldThrow409_WhenNoPlacesLeft() {
        CreerReservationCovoiturageDTO request = new CreerReservationCovoiturageDTO();
        request.setCovoiturageId(10);
        mockCovoiturage.setNbrPlaceRestante(0);

        when(utilisateurContextService.getCurrentUser()).thenReturn(mockUtilisateur);
        when(covoiturageRepository.findByIdPourMiseAJour(10)).thenReturn(Optional.of(mockCovoiturage));
        // La condition « reste une place » est évaluée par la base, pas sur la valeur lue (M11).
        when(covoiturageRepository.prendrePlace(10)).thenReturn(0);

        ResponseStatusException ex = assertThrows(ResponseStatusException.class, () -> service.create(request));
        assertEquals(HttpStatus.CONFLICT, ex.getStatusCode());
        verify(reservationCovoiturageRepository, never()).save(any());
    }

    @Test
    void create_ShouldThrow404_WhenCovoiturageNotFound() {
        CreerReservationCovoiturageDTO request = new CreerReservationCovoiturageDTO();
        request.setCovoiturageId(10);

        when(utilisateurContextService.getCurrentUser()).thenReturn(mockUtilisateur);
        when(covoiturageRepository.findByIdPourMiseAJour(10)).thenReturn(Optional.empty());

        ResponseStatusException ex = assertThrows(ResponseStatusException.class, () -> service.create(request));
        assertEquals(HttpStatus.NOT_FOUND, ex.getStatusCode());
        verify(reservationCovoiturageRepository, never()).save(any());
    }

    @Test
    void create_ShouldThrow400_WhenCovoiturageIsInProgress() {
        CreerReservationCovoiturageDTO request = new CreerReservationCovoiturageDTO();
        request.setCovoiturageId(10);
        mockCovoiturage.setStatut(StatutCovoiturage.EN_COURS);

        when(utilisateurContextService.getCurrentUser()).thenReturn(mockUtilisateur);
        when(covoiturageRepository.findByIdPourMiseAJour(10)).thenReturn(Optional.of(mockCovoiturage));

        ResponseStatusException ex = assertThrows(ResponseStatusException.class, () -> service.create(request));
        assertEquals(HttpStatus.BAD_REQUEST, ex.getStatusCode());
    }

    @Test
    void create_ShouldThrow400_WhenCovoiturageIsTermine() {
        CreerReservationCovoiturageDTO request = new CreerReservationCovoiturageDTO();
        request.setCovoiturageId(10);
        mockCovoiturage.setStatut(StatutCovoiturage.TERMINE);

        when(utilisateurContextService.getCurrentUser()).thenReturn(mockUtilisateur);
        when(covoiturageRepository.findByIdPourMiseAJour(10)).thenReturn(Optional.of(mockCovoiturage));

        assertThrows(ResponseStatusException.class, () -> service.create(request));
        verify(reservationCovoiturageRepository, never()).save(any());
    }

    // ---------- annuler ----------

    private AnnulerReservationCovoiturageDTO demandeAnnulation() {
        AnnulerReservationCovoiturageDTO request = new AnnulerReservationCovoiturageDTO();
        request.setReservationId(1);
        return request;
    }

    @Test
    void annuler_ShouldGiveBackOnePlace() {
        mockCovoiturage.setNbrPlaceRestante(2); // 1 place prise par cette réservation
        when(reservationCovoiturageRepository.findById(1)).thenReturn(Optional.of(mockReservation));
        when(utilisateurContextService.getCurrentUser()).thenReturn(mockUtilisateur);
        when(covoiturageRepository.findById(10)).thenReturn(Optional.of(mockCovoiturage));
        when(reservationCovoiturageRepository.save(any(ReservationCovoiturage.class))).thenReturn(mockReservation);

        service.annuler(demandeAnnulation());

        verify(covoiturageRepository).rendrePlace(10);
        assertEquals(StatutReservation.ANNULEE, mockReservation.getStatut());
    }

    @Test
    void annuler_ShouldThrow400_AndNotGiveBackPlace_WhenAlreadyCancelled() {
        mockReservation.setStatut(StatutReservation.ANNULEE);
        mockCovoiturage.setNbrPlaceRestante(3);
        when(reservationCovoiturageRepository.findById(1)).thenReturn(Optional.of(mockReservation));
        when(utilisateurContextService.getCurrentUser()).thenReturn(mockUtilisateur);

        ResponseStatusException ex = assertThrows(ResponseStatusException.class, () -> service.annuler(demandeAnnulation()));

        assertEquals(HttpStatus.BAD_REQUEST, ex.getStatusCode());
        verify(covoiturageRepository, never()).rendrePlace(anyInt());
        verify(reservationCovoiturageRepository, never()).save(any());
    }

    @Test
    void annuler_ShouldThrow403_WhenReservationBelongsToSomeoneElse() {
        when(reservationCovoiturageRepository.findById(1)).thenReturn(Optional.of(mockReservation));
        when(utilisateurContextService.getCurrentUser()).thenReturn(autreUtilisateur);

        ResponseStatusException ex = assertThrows(ResponseStatusException.class, () -> service.annuler(demandeAnnulation()));

        assertEquals(HttpStatus.FORBIDDEN, ex.getStatusCode());
        verify(reservationCovoiturageRepository, never()).save(any());
    }

    @Test
    void annuler_ShouldSucceed_ForAdmin() {
        mockCovoiturage.setNbrPlaceRestante(2);
        when(reservationCovoiturageRepository.findById(1)).thenReturn(Optional.of(mockReservation));
        when(utilisateurContextService.getCurrentUser()).thenReturn(admin);
        when(covoiturageRepository.findById(10)).thenReturn(Optional.of(mockCovoiturage));
        when(reservationCovoiturageRepository.save(any(ReservationCovoiturage.class))).thenReturn(mockReservation);

        service.annuler(demandeAnnulation());

        assertEquals(StatutReservation.ANNULEE, mockReservation.getStatut());
    }

    @Test
    void annuler_ShouldThrow404_WhenReservationNotFound() {
        when(reservationCovoiturageRepository.findById(1)).thenReturn(Optional.empty());

        ResponseStatusException ex = assertThrows(ResponseStatusException.class, () -> service.annuler(demandeAnnulation()));
        assertEquals(HttpStatus.NOT_FOUND, ex.getStatusCode());
        verify(reservationCovoiturageRepository, never()).save(any());
    }

    // ---------- delete ----------

    @Test
    void delete_ShouldGiveBackPlace_WhenReservationIsActive() {
        mockCovoiturage.setNbrPlaceRestante(2);
        when(reservationCovoiturageRepository.findById(1)).thenReturn(Optional.of(mockReservation));
        when(utilisateurContextService.getCurrentUser()).thenReturn(mockUtilisateur);
        when(covoiturageRepository.findById(10)).thenReturn(Optional.of(mockCovoiturage));

        service.delete(1);

        verify(covoiturageRepository).rendrePlace(10);
        assertEquals(StatutReservation.ANNULEE, mockReservation.getStatut());
        assertTrue(mockReservation.isEstSupprime());
        verify(reservationCovoiturageRepository, never()).deleteById(anyInt());
    }

    @Test
    void delete_ShouldThrow400_WhenTripIsInProgress() {
        mockReservation.setStatut(StatutReservation.COMMENCEE);
        when(reservationCovoiturageRepository.findById(1)).thenReturn(Optional.of(mockReservation));
        when(utilisateurContextService.getCurrentUser()).thenReturn(mockUtilisateur);

        ResponseStatusException ex = assertThrows(ResponseStatusException.class, () -> service.delete(1));
        assertEquals(HttpStatus.BAD_REQUEST, ex.getStatusCode());
        assertFalse(mockReservation.isEstSupprime());
    }

    @Test
    void delete_ShouldNotGiveBackPlaceTwice_WhenReservationWasCancelled() {
        mockReservation.setStatut(StatutReservation.ANNULEE);
        mockCovoiturage.setNbrPlaceRestante(3);
        when(reservationCovoiturageRepository.findById(1)).thenReturn(Optional.of(mockReservation));
        when(utilisateurContextService.getCurrentUser()).thenReturn(mockUtilisateur);

        service.delete(1);

        verify(covoiturageRepository, never()).rendrePlace(anyInt());
        assertTrue(mockReservation.isEstSupprime());
    }

    @Test
    void delete_ShouldThrow403_WhenReservationBelongsToSomeoneElse() {
        when(reservationCovoiturageRepository.findById(1)).thenReturn(Optional.of(mockReservation));
        when(utilisateurContextService.getCurrentUser()).thenReturn(autreUtilisateur);

        assertThrows(ResponseStatusException.class, () -> service.delete(1));
        assertFalse(mockReservation.isEstSupprime());
    }

    @Test
    void delete_ShouldThrow404_WhenIdDoesNotExist() {
        when(reservationCovoiturageRepository.findById(1)).thenReturn(Optional.empty());

        ResponseStatusException ex = assertThrows(ResponseStatusException.class, () -> service.delete(1));
        assertEquals(HttpStatus.NOT_FOUND, ex.getStatusCode());
        verify(reservationCovoiturageRepository, never()).deleteById(anyInt());
    }

    // ---------- nouvelles règles de réservation ----------

    private CreerReservationCovoiturageDTO demandeReservation() {
        CreerReservationCovoiturageDTO request = new CreerReservationCovoiturageDTO();
        request.setCovoiturageId(10);
        return request;
    }

    @Test
    void create_ShouldThrow400_WhenUserIsTheDriver() {
        when(utilisateurContextService.getCurrentUser()).thenReturn(mockCovoiturage.getUtilisateur());
        when(covoiturageRepository.findByIdPourMiseAJour(10)).thenReturn(Optional.of(mockCovoiturage));

        ResponseStatusException ex = assertThrows(ResponseStatusException.class, () -> service.create(demandeReservation()));
        assertEquals(HttpStatus.BAD_REQUEST, ex.getStatusCode());
        verify(reservationCovoiturageRepository, never()).save(any());
    }

    @Test
    void create_ShouldThrow409_WhenUserAlreadyBooked() {
        when(utilisateurContextService.getCurrentUser()).thenReturn(mockUtilisateur);
        when(covoiturageRepository.findByIdPourMiseAJour(10)).thenReturn(Optional.of(mockCovoiturage));
        when(reservationCovoiturageRepository.existsByCovoiturageAndUtilisateurAndStatutIn(any(), any(), any()))
                .thenReturn(true);

        ResponseStatusException ex = assertThrows(ResponseStatusException.class, () -> service.create(demandeReservation()));
        assertEquals(HttpStatus.CONFLICT, ex.getStatusCode());
        assertEquals(3, mockCovoiturage.getNbrPlaceRestante());
    }

    @Test
    void create_ShouldThrow400_WhenCovoiturageIsCancelled() {
        mockCovoiturage.setStatut(StatutCovoiturage.ANNULE);
        when(utilisateurContextService.getCurrentUser()).thenReturn(mockUtilisateur);
        when(covoiturageRepository.findByIdPourMiseAJour(10)).thenReturn(Optional.of(mockCovoiturage));

        ResponseStatusException ex = assertThrows(ResponseStatusException.class, () -> service.create(demandeReservation()));
        assertEquals(HttpStatus.BAD_REQUEST, ex.getStatusCode());
    }

    @Test
    void create_ShouldThrow400_WhenDepartureHasPassed() {
        mockCovoiturage.setDateHeureDebut(java.time.LocalDateTime.now().minusMinutes(5));
        when(utilisateurContextService.getCurrentUser()).thenReturn(mockUtilisateur);
        when(covoiturageRepository.findByIdPourMiseAJour(10)).thenReturn(Optional.of(mockCovoiturage));

        assertThrows(ResponseStatusException.class, () -> service.create(demandeReservation()));
    }

    @Test
    void annuler_ShouldThrow400_WhenReservationAlreadyStarted() {
        mockReservation.setStatut(StatutReservation.COMMENCEE);
        when(reservationCovoiturageRepository.findById(1)).thenReturn(Optional.of(mockReservation));
        when(utilisateurContextService.getCurrentUser()).thenReturn(mockUtilisateur);

        ResponseStatusException ex = assertThrows(ResponseStatusException.class, () -> service.annuler(demandeAnnulation()));
        assertEquals(HttpStatus.BAD_REQUEST, ex.getStatusCode());
    }
}
