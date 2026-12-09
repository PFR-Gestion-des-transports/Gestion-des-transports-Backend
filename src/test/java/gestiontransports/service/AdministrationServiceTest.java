package gestiontransports.service;

import gestiontransports.dto.reservationvehicule.ReservationVehiculeDTO;
import gestiontransports.dto.utilisateur.ModifierRolesRequestDTO;
import gestiontransports.dto.utilisateur.UtilisateurDTO;
import gestiontransports.dto.vehicule.VehiculeFlotteDTO;
import gestiontransports.enums.Role;
import gestiontransports.enums.StatutReservation;
import gestiontransports.enums.StatutVehicule;
import gestiontransports.model.Adresse;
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
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.web.server.ResponseStatusException;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * Règles des routes de la page « Administration » : flotte de service, historique d'un véhicule, rôles.
 */
class AdministrationServiceTest {

    private static final List<StatutReservation> STATUTS_ACTIFS =
            List.of(StatutReservation.PAS_COMMENCEE, StatutReservation.COMMENCEE);

    private ReservationVehiculeRepository reservationVehiculeRepository;
    private VehiculeRepository vehiculeRepository;
    private UtilisateurRepository utilisateurRepository;
    private UtilisateurContextService utilisateurContextService;

    private ReservationVehiculeService reservationVehiculeService;
    private VehiculeService vehiculeService;
    private UtilisateurService utilisateurService;

    private Utilisateur admin;
    private Utilisateur collaborateur;

    @BeforeEach
    void setUp() {
        reservationVehiculeRepository = mock(ReservationVehiculeRepository.class);
        vehiculeRepository = mock(VehiculeRepository.class);
        utilisateurRepository = mock(UtilisateurRepository.class);
        utilisateurContextService = mock(UtilisateurContextService.class);
        CovoiturageRepository covoiturageRepository = mock(CovoiturageRepository.class);
        ReservationCovoiturageRepository reservationCovoiturageRepository = mock(ReservationCovoiturageRepository.class);

        AnnulationCovoiturageService annulationCovoiturageService =
                new AnnulationCovoiturageService(covoiturageRepository, reservationCovoiturageRepository);
        reservationVehiculeService = new ReservationVehiculeService(
                reservationVehiculeRepository, vehiculeRepository, utilisateurContextService, annulationCovoiturageService);
        vehiculeService = new VehiculeService(vehiculeRepository, reservationVehiculeService,
                utilisateurContextService, covoiturageRepository, annulationCovoiturageService);
        utilisateurService = new UtilisateurService(utilisateurRepository, mock(AdresseRepository.class),
                utilisateurContextService, vehiculeRepository, covoiturageRepository, reservationCovoiturageRepository,
                reservationVehiculeRepository, mock(PasswordEncoder.class));

        admin = utilisateur(1, Role.COLLABORATEUR, Role.ADMINISTRATEUR);
        collaborateur = utilisateur(2, Role.COLLABORATEUR);
        when(utilisateurContextService.getCurrentUser()).thenReturn(admin);
        when(utilisateurRepository.findById(1)).thenReturn(Optional.of(admin));
        when(utilisateurRepository.findById(2)).thenReturn(Optional.of(collaborateur));
        when(utilisateurRepository.save(any(Utilisateur.class))).thenAnswer(inv -> inv.getArgument(0));
    }

    @Test
    void findFlotteService_ShouldCountActiveBookingsOfEachVehicle() {
        Vehicule megane = vehicule(11, StatutVehicule.EN_SERVICE);
        Vehicule duster = vehicule(15, StatutVehicule.EN_REPARATION);
        when(vehiculeRepository.findFlotteService()).thenReturn(List.of(megane, duster));
        when(reservationVehiculeRepository.countByVehiculeAndStatutReservationIn(megane, STATUTS_ACTIFS)).thenReturn(2L);
        when(reservationVehiculeRepository.countByVehiculeAndStatutReservationIn(duster, STATUTS_ACTIFS)).thenReturn(0L);

        List<VehiculeFlotteDTO> flotte = vehiculeService.findFlotteService();

        assertThat(flotte).extracting(VehiculeFlotteDTO::getId).containsExactly(11, 15);
        assertThat(flotte).extracting(VehiculeFlotteDTO::getNombreReservationsActives).containsExactly(2L, 0L);
        assertThat(flotte.get(1).getStatutVehicule()).isEqualTo(StatutVehicule.EN_REPARATION);
    }

    @Test
    void findHistoriqueByVehiculeId_ShouldReturnAllBookingsWithNameOnly() {
        Vehicule megane = vehicule(11, StatutVehicule.EN_SERVICE);
        ReservationVehicule terminee = new ReservationVehicule();
        terminee.setId(90);
        terminee.setVehicule(megane);
        terminee.setUtilisateur(collaborateur);
        terminee.setStatutReservation(StatutReservation.TERMINEE);
        terminee.setDateHeureDebut(LocalDateTime.of(2026, 11, 3, 8, 0));
        terminee.setDateHeureFin(LocalDateTime.of(2026, 11, 3, 18, 0));
        when(vehiculeRepository.findById(11)).thenReturn(Optional.of(megane));
        when(reservationVehiculeRepository.findByVehiculeOrderByDateHeureDebutDesc(megane)).thenReturn(List.of(terminee));

        List<ReservationVehiculeDTO> historique = reservationVehiculeService.findHistoriqueByVehiculeId(11);

        assertThat(historique).extracting(ReservationVehiculeDTO::getStatutReservation).containsExactly(StatutReservation.TERMINEE);
        assertThat(historique.get(0).getUtilisateur().getPrenom()).isEqualTo("Prénom2");
    }

    @Test
    void findHistoriqueByVehiculeId_ShouldThrow404_WhenVehicleIsUnknown() {
        when(vehiculeRepository.findById(99)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> reservationVehiculeService.findHistoriqueByVehiculeId(99))
                .isInstanceOf(ResponseStatusException.class)
                .extracting(e -> ((ResponseStatusException) e).getStatusCode())
                .isEqualTo(HttpStatus.NOT_FOUND);
    }

    @Test
    void modifierRoles_ShouldGrantAdminAndKeepCollaborator_WhenFlagIsTrue() {
        UtilisateurDTO resultat = utilisateurService.modifierRoles(2, roles(true));

        assertThat(resultat.getRoles()).containsExactlyInAnyOrder(Role.ADMINISTRATEUR, Role.COLLABORATEUR);
    }

    @Test
    void modifierRoles_ShouldRemoveAdminAndKeepCollaborator_WhenFlagIsFalse() {
        collaborateur.setRoles(Set.of(Role.COLLABORATEUR, Role.ADMINISTRATEUR));

        UtilisateurDTO resultat = utilisateurService.modifierRoles(2, roles(false));

        assertThat(resultat.getRoles()).containsExactly(Role.COLLABORATEUR);
    }

    @Test
    void modifierRoles_ShouldThrow409_WhenAdminRemovesHisOwnRights() {
        assertThatThrownBy(() -> utilisateurService.modifierRoles(1, roles(false)))
                .isInstanceOf(ResponseStatusException.class)
                .extracting(e -> ((ResponseStatusException) e).getStatusCode())
                .isEqualTo(HttpStatus.CONFLICT);
        verify(utilisateurRepository, never()).save(any());
    }

    @Test
    void modifierRoles_ShouldThrow404_WhenUserIsUnknown() {
        when(utilisateurRepository.findById(eq(99))).thenReturn(Optional.empty());

        assertThatThrownBy(() -> utilisateurService.modifierRoles(99, roles(true)))
                .isInstanceOf(ResponseStatusException.class)
                .extracting(e -> ((ResponseStatusException) e).getStatusCode())
                .isEqualTo(HttpStatus.NOT_FOUND);
    }

    private static ModifierRolesRequestDTO roles(boolean estAdministrateur) {
        ModifierRolesRequestDTO request = new ModifierRolesRequestDTO();
        request.setEstAdministrateur(estAdministrateur);
        return request;
    }

    private static Utilisateur utilisateur(int id, Role... roles) {
        Utilisateur u = new Utilisateur();
        u.setId(id);
        u.setPrenom("Prénom" + id);
        u.setNom("Nom" + id);
        u.setEmail("u" + id + "@test.fr");
        u.setRoles(Set.of(roles));
        Adresse adresse = new Adresse();
        adresse.setId(1);
        adresse.setVille("Nantes");
        adresse.setRue("rue de Strasbourg");
        adresse.setNumeroRue("12");
        u.setAdresse(adresse);
        return u;
    }

    private Vehicule vehicule(int id, StatutVehicule statut) {
        Vehicule v = new Vehicule();
        v.setId(id);
        v.setEstVehiculeService(true);
        v.setStatutVehicule(statut);
        v.setUtilisateur(admin);
        return v;
    }
}
