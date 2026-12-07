package gestiontransports.service;

import gestiontransports.dto.reservationvehicule.ReserverVehiculeServiceDTO;
import gestiontransports.dto.vehicule.ModifierStatutVehiculeRequestDTO;
import gestiontransports.enums.Role;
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
import org.springframework.web.server.ResponseStatusException;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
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

        reservationVehiculeService = new ReservationVehiculeService(
                reservationVehiculeRepository, vehiculeRepository, utilisateurContextService);
        vehiculeService = new VehiculeService(
                vehiculeRepository, reservationVehiculeService, utilisateurContextService, covoiturageRepository);
        utilisateurService = new UtilisateurService(utilisateurRepository, mock(AdresseRepository.class),
                utilisateurContextService, vehiculeRepository, covoiturageRepository, reservationCovoiturageRepository);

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
        when(covoiturageRepository.existsByVehicule(vehiculeService1)).thenReturn(true);

        ResponseStatusException ex = assertThrows(ResponseStatusException.class, () -> vehiculeService.deleteById(10));
        assertEquals(HttpStatus.CONFLICT, ex.getStatusCode());
        verify(vehiculeRepository, never()).delete(any());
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
        verify(utilisateurRepository).delete(cible);
    }
}
