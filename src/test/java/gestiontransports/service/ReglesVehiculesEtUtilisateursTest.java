package gestiontransports.service;

import gestiontransports.dto.reservationvehicule.ModifierReservationVehiculeDTO;
import gestiontransports.dto.reservationvehicule.ReserverVehiculeServiceDTO;
import gestiontransports.dto.vehicule.ModifierStatutVehiculeRequestDTO;
import gestiontransports.enums.Role;
import gestiontransports.enums.StatutCovoiturage;
import gestiontransports.enums.StatutReservation;
import gestiontransports.enums.StatutVehicule;
import gestiontransports.model.Covoiturage;
import gestiontransports.model.ReservationCovoiturage;
import gestiontransports.model.ReservationVehicule;
import gestiontransports.model.Utilisateur;
import gestiontransports.model.Vehicule;
import gestiontransports.repository.AdresseRepository;
import gestiontransports.repository.CovoiturageRepository;
import gestiontransports.repository.ReservationCovoiturageRepository;
import gestiontransports.repository.ReservationVehiculeRepository;
import gestiontransports.repository.UtilisateurRepository;
import gestiontransports.repository.VehiculeRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.web.server.ResponseStatusException;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * Règles métier sur les véhicules de service (M9) et les suppressions (M8).
 */
class ReglesVehiculesEtUtilisateursTest {

    private ReservationVehiculeRepository reservationVehiculeRepository;
    private VehiculeRepository vehiculeRepository;
    private CovoiturageRepository covoiturageRepository;
    private UtilisateurRepository utilisateurRepository;
    private ReservationCovoiturageRepository reservationCovoiturageRepository;
    private UtilisateurContextService utilisateurContextService;

    private ReservationVehiculeService reservationVehiculeService;
    private VehiculeService vehiculeService;
    private UtilisateurService utilisateurService;

    private Utilisateur admin;
    private Vehicule vehiculeService1;

    @BeforeEach
    void setUp() {
        reservationVehiculeRepository = mock(ReservationVehiculeRepository.class);
        vehiculeRepository = mock(VehiculeRepository.class);
        covoiturageRepository = mock(CovoiturageRepository.class);
        utilisateurRepository = mock(UtilisateurRepository.class);
        reservationCovoiturageRepository = mock(ReservationCovoiturageRepository.class);
        utilisateurContextService = mock(UtilisateurContextService.class);

        AnnulationCovoiturageService annulationCovoiturageService =
                new AnnulationCovoiturageService(covoiturageRepository, reservationCovoiturageRepository);
        reservationVehiculeService = new ReservationVehiculeService(
                reservationVehiculeRepository, vehiculeRepository, utilisateurContextService, annulationCovoiturageService);
        vehiculeService = new VehiculeService(vehiculeRepository, reservationVehiculeService,
                utilisateurContextService, covoiturageRepository, annulationCovoiturageService);
        utilisateurService = new UtilisateurService(utilisateurRepository, mock(AdresseRepository.class),
                utilisateurContextService, vehiculeRepository, covoiturageRepository, reservationCovoiturageRepository,
                reservationVehiculeRepository, mock(PasswordEncoder.class));

        admin = new Utilisateur();
        admin.setId(1);
        admin.setEmail("admin@test.fr");
        admin.setRoles(Set.of(Role.ADMINISTRATEUR));

        vehiculeService1 = new Vehicule();
        vehiculeService1.setId(10);
        vehiculeService1.setEstVehiculeService(true);
        vehiculeService1.setStatutVehicule(StatutVehicule.EN_SERVICE);
        vehiculeService1.setUtilisateur(admin);

        when(vehiculeRepository.findById(10)).thenReturn(Optional.of(vehiculeService1));
        when(vehiculeRepository.save(any(Vehicule.class))).thenAnswer(inv -> inv.getArgument(0));
        when(utilisateurContextService.getCurrentUser()).thenReturn(admin);

        // Contexte de sécurité administrateur pour l'aspect @RequiresAdminOrSelf / SecurityUtils
        SecurityContextHolder.getContext().setAuthentication(new UsernamePasswordAuthenticationToken(
                "admin@test.fr", null, List.of(new SimpleGrantedAuthority("ROLE_ADMINISTRATEUR"))));
    }

    @Test
    void reserverVehiculeEnReparation_ShouldThrow400() {
        vehiculeService1.setStatutVehicule(StatutVehicule.EN_REPARATION);
        ReserverVehiculeServiceDTO request = new ReserverVehiculeServiceDTO();
        request.setVehiculeId(10);
        request.setDateHeureDebut(LocalDateTime.now().plusDays(1));
        request.setDateHeureFin(LocalDateTime.now().plusDays(3));

        ResponseStatusException ex = assertThrows(ResponseStatusException.class, () -> reservationVehiculeService.create(request));
        assertEquals(HttpStatus.BAD_REQUEST, ex.getStatusCode());
        verify(reservationVehiculeRepository, never()).save(any());
    }

    @Test
    void passerVehiculeServiceEnReparation_ShouldCancelNotStartedReservations() {
        ReservationVehicule reservation = new ReservationVehicule();
        reservation.setStatutReservation(StatutReservation.PAS_COMMENCEE);
        when(reservationVehiculeRepository.findAllByVehiculeAndStatutReservationIn(eq(vehiculeService1), anyList()))
                .thenReturn(List.of(reservation));
        ModifierStatutVehiculeRequestDTO request = new ModifierStatutVehiculeRequestDTO();
        request.setStatutVehicule(StatutVehicule.EN_REPARATION);

        vehiculeService.modifierStatut(10, request);

        assertEquals(StatutReservation.ANNULEE, reservation.getStatutReservation());
    }

    @Test
    void supprimerVehiculeUtiliseParUnCovoiturage_ShouldThrow409() {
        when(covoiturageRepository.findByVehiculeAndStatutIn(eq(vehiculeService1), anyList()))
                .thenReturn(List.of(covoiturage(vehiculeService1, admin, LocalDateTime.now().plusDays(2))));

        ResponseStatusException ex = assertThrows(ResponseStatusException.class, () -> vehiculeService.deleteById(10));
        assertEquals(HttpStatus.CONFLICT, ex.getStatusCode());
        assertFalse(vehiculeService1.isEstSupprime());
    }

    @Test
    void supprimerUtilisateurAvecVehicules_ShouldThrow409() {
        Utilisateur cible = new Utilisateur();
        cible.setId(5);
        when(utilisateurRepository.findById(5)).thenReturn(Optional.of(cible));
        when(vehiculeRepository.existsByUtilisateur(cible)).thenReturn(true);

        ResponseStatusException ex = assertThrows(ResponseStatusException.class, () -> utilisateurService.deleteById(5));
        assertEquals(HttpStatus.CONFLICT, ex.getStatusCode());
        verify(utilisateurRepository, never()).delete(any());
    }

    @Test
    void supprimerUtilisateur_ShouldGiveBackPlacesOfHisBookings() {
        Utilisateur cible = new Utilisateur();
        cible.setId(5);
        Covoiturage covoiturage = new Covoiturage();
        covoiturage.setNbrPlaceInitial(3);
        covoiturage.setNbrPlaceRestante(1);
        ReservationCovoiturage reservation = new ReservationCovoiturage();
        reservation.setCovoiturage(covoiturage);
        when(utilisateurRepository.findById(5)).thenReturn(Optional.of(cible));
        when(reservationCovoiturageRepository.findByUtilisateurAndStatutIn(eq(cible), any()))
                .thenReturn(List.of(reservation));

        utilisateurService.deleteById(5);

        assertEquals(2, covoiturage.getNbrPlaceRestante());
        assertEquals(StatutReservation.ANNULEE, reservation.getStatut());
        assertTrue(cible.isEstSupprime());
        verify(utilisateurRepository).save(cible);
        verify(utilisateurRepository, never()).delete(any());
    }

    @Test
    void supprimerUtilisateur_ShouldCancelHisServiceVehicleBookings() {
        Utilisateur cible = new Utilisateur();
        cible.setId(5);
        ReservationVehicule reservation = new ReservationVehicule();
        reservation.setStatutReservation(StatutReservation.PAS_COMMENCEE);
        when(utilisateurRepository.findById(5)).thenReturn(Optional.of(cible));
        when(reservationVehiculeRepository.findByUtilisateurAndStatutReservationIn(eq(cible), anyList()))
                .thenReturn(List.of(reservation));

        utilisateurService.deleteById(5);

        assertEquals(StatutReservation.ANNULEE, reservation.getStatutReservation());
    }

    @Test
    void supprimerVehiculeSansActivite_ShouldMarkItDeletedAndKeepIt() {
        vehiculeService.deleteById(10);

        assertTrue(vehiculeService1.isEstSupprime());
        verify(vehiculeRepository).save(vehiculeService1);
        verify(vehiculeRepository, never()).delete(any());
    }

    // ---------------------------------------------------------------- covoiturages sans véhicule

    private Covoiturage covoiturage(Vehicule vehicule, Utilisateur conducteur, LocalDateTime depart) {
        Covoiturage c = new Covoiturage();
        c.setVehicule(vehicule);
        c.setUtilisateur(conducteur);
        c.setDateHeureDebut(depart);
        c.setDureeMinutes(60);
        c.setNbrPlaceInitial(3);
        c.setNbrPlaceRestante(1);
        c.setStatut(StatutCovoiturage.PAS_COMMENCER);
        return c;
    }

    @Test
    void passerVehiculePersoHorsService_ShouldCancelItsUpcomingCarpoolsAndBookings() {
        Vehicule perso = new Vehicule();
        perso.setId(20);
        perso.setEstVehiculeService(false);
        perso.setStatutVehicule(StatutVehicule.EN_SERVICE);
        perso.setUtilisateur(admin);
        when(vehiculeRepository.findById(20)).thenReturn(Optional.of(perso));
        Covoiturage trajet = covoiturage(perso, admin, LocalDateTime.now().plusDays(2));
        ReservationCovoiturage passager = new ReservationCovoiturage();
        passager.setStatut(StatutReservation.PAS_COMMENCEE);
        when(covoiturageRepository.findByVehiculeAndStatutIn(eq(perso), anyList())).thenReturn(List.of(trajet));
        when(reservationCovoiturageRepository.findByCovoiturageAndStatutIn(eq(trajet), anyList())).thenReturn(List.of(passager));
        ModifierStatutVehiculeRequestDTO request = new ModifierStatutVehiculeRequestDTO();
        request.setStatutVehicule(StatutVehicule.HORS_SERVICE);

        vehiculeService.modifierStatut(20, request);

        assertEquals(StatutCovoiturage.ANNULE, trajet.getStatut());
        assertEquals(3, trajet.getNbrPlaceRestante());
        assertEquals(StatutReservation.ANNULEE, passager.getStatut());
        verify(reservationVehiculeRepository, never()).findAllByVehiculeAndStatutReservationIn(any(), anyList());
    }

    @Test
    void passerVehiculeServiceEnReparation_ShouldCancelCarpoolsUsingIt() {
        Covoiturage trajet = covoiturage(vehiculeService1, admin, LocalDateTime.now().plusDays(2));
        when(covoiturageRepository.findByVehiculeAndStatutIn(eq(vehiculeService1), anyList())).thenReturn(List.of(trajet));
        ModifierStatutVehiculeRequestDTO request = new ModifierStatutVehiculeRequestDTO();
        request.setStatutVehicule(StatutVehicule.EN_REPARATION);

        vehiculeService.modifierStatut(10, request);

        assertEquals(StatutCovoiturage.ANNULE, trajet.getStatut());
    }

    private ReservationVehicule reservationService(LocalDateTime debut, LocalDateTime fin) {
        ReservationVehicule reservation = new ReservationVehicule();
        reservation.setId(7);
        reservation.setUtilisateur(admin);
        reservation.setVehicule(vehiculeService1);
        reservation.setDateHeureDebut(debut);
        reservation.setDateHeureFin(fin);
        reservation.setStatutReservation(StatutReservation.PAS_COMMENCEE);
        when(reservationVehiculeRepository.findById(7)).thenReturn(Optional.of(reservation));
        return reservation;
    }

    @Test
    void annulerReservationVehiculeService_ShouldCancelOnlyCarpoolsItCovered() {
        LocalDateTime debut = LocalDateTime.now().plusDays(2);
        reservationService(debut, debut.plusDays(2));
        Covoiturage couvert = covoiturage(vehiculeService1, admin, debut.plusHours(3));
        Covoiturage apres = covoiturage(vehiculeService1, admin, debut.plusDays(5));
        when(covoiturageRepository.findByVehiculeAndStatutIn(eq(vehiculeService1), anyList()))
                .thenReturn(List.of(couvert, apres));

        reservationVehiculeService.annuler(7);

        assertEquals(StatutCovoiturage.ANNULE, couvert.getStatut());
        assertEquals(StatutCovoiturage.PAS_COMMENCER, apres.getStatut());
    }

    @Test
    void modifierReservationVehiculeService_ShouldThrow409_WhenACarpoolWouldNoLongerBeCovered() {
        LocalDateTime debut = LocalDateTime.now().plusDays(2);
        reservationService(debut, debut.plusDays(3));
        Covoiturage couvert = covoiturage(vehiculeService1, admin, debut.plusDays(2));
        when(covoiturageRepository.findByVehiculeAndStatutIn(eq(vehiculeService1), anyList())).thenReturn(List.of(couvert));
        ModifierReservationVehiculeDTO request = new ModifierReservationVehiculeDTO();
        request.setDateHeureDebut(debut);
        request.setDateHeureFin(debut.plusDays(1));

        ResponseStatusException ex = assertThrows(ResponseStatusException.class,
                () -> reservationVehiculeService.update(7, request));
        assertEquals(HttpStatus.CONFLICT, ex.getStatusCode());
        verify(reservationVehiculeRepository, never()).save(any());
    }
}
