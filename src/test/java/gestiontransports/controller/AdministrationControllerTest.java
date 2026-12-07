package gestiontransports.controller;

import gestiontransports.dto.reservationvehicule.ReservationVehiculeDTO;
import gestiontransports.dto.utilisateur.ModifierRolesRequestDTO;
import gestiontransports.dto.utilisateur.UtilisateurDTO;
import gestiontransports.dto.utilisateur.UtilisateurResumeDTO;
import gestiontransports.dto.vehicule.VehiculeFlotteDTO;
import gestiontransports.enums.Role;
import gestiontransports.enums.StatutVehicule;
import gestiontransports.security.JwtUtil;
import gestiontransports.security.SecurityConfig;
import gestiontransports.security.UserDetailsServiceImpl;
import gestiontransports.service.ReservationVehiculeService;
import gestiontransports.service.TokenBlacklistService;
import gestiontransports.service.UtilisateurService;
import gestiontransports.service.VehiculeService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.userdetails.User;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.servlet.MockMvc;

import java.util.Arrays;
import java.util.List;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Routes de la page « Administration » : réservées au rôle ADMINISTRATEUR. La chaîne de sécurité est la vraie
 * (filtre JWT compris) ; seuls le décodage du token et le chargement de l'utilisateur sont simulés.
 */
@WebMvcTest(controllers = {UtilisateurController.class, VehiculeController.class, ReservationVehiculeController.class})
@Import(SecurityConfig.class)
@TestPropertySource(properties = "app.cors.allowed-origins=http://localhost:4200")
class AdministrationControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockBean
    private UtilisateurService utilisateurService;

    @MockBean
    private VehiculeService vehiculeService;

    @MockBean
    private ReservationVehiculeService reservationVehiculeService;

    @MockBean
    private JwtUtil jwtUtil;

    @MockBean
    private UserDetailsServiceImpl userDetailsService;

    @MockBean
    private TokenBlacklistService tokenBlacklistService;

    private static final String ADMIN = "Bearer jeton-admin";
    private static final String COLLABORATEUR = "Bearer jeton-collaborateur";

    @BeforeEach
    void simulerLesComptes() {
        simulerCompte("jeton-admin", "admin@test.fr", "ROLE_COLLABORATEUR", "ROLE_ADMINISTRATEUR");
        simulerCompte("jeton-collaborateur", "camille@test.fr", "ROLE_COLLABORATEUR");
    }

    private void simulerCompte(String jeton, String email, String... roles) {
        when(jwtUtil.extractEmail(jeton)).thenReturn(email);
        when(jwtUtil.isTokenValid(jeton, email)).thenReturn(true);
        when(userDetailsService.loadUserByUsername(email)).thenReturn(new User(email, "x",
                Arrays.stream(roles).map(SimpleGrantedAuthority::new).toList()));
    }

    @Test
    void flotte_ShouldReturn403_WhenCallerIsNotAdmin() throws Exception {
        mockMvc.perform(get("/vehicules/service/flotte").header("Authorization", COLLABORATEUR))
                .andExpect(status().isForbidden());
        verifyNoInteractions(vehiculeService);
    }

    @Test
    void flotte_ShouldReturnAllServiceVehiclesWithActiveBookings_WhenCallerIsAdmin() throws Exception {
        VehiculeFlotteDTO enReparation = new VehiculeFlotteDTO();
        enReparation.setId(15);
        enReparation.setStatutVehicule(StatutVehicule.EN_REPARATION);
        enReparation.setNombreReservationsActives(2);
        when(vehiculeService.findFlotteService()).thenReturn(List.of(enReparation));

        mockMvc.perform(get("/vehicules/service/flotte").header("Authorization", ADMIN))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].id").value(15))
                .andExpect(jsonPath("$[0].statutVehicule").value("EN_REPARATION"))
                .andExpect(jsonPath("$[0].nombreReservationsActives").value(2));
    }

    @Test
    void historique_ShouldReturn403_WhenCallerIsNotAdmin() throws Exception {
        mockMvc.perform(get("/reservations-vehicules/vehicule/11/historique").header("Authorization", COLLABORATEUR))
                .andExpect(status().isForbidden());
        verifyNoInteractions(reservationVehiculeService);
    }

    @Test
    void historique_ShouldReturnBookings_WhenCallerIsAdmin() throws Exception {
        ReservationVehiculeDTO reservation = new ReservationVehiculeDTO();
        reservation.setId(101);
        when(reservationVehiculeService.findHistoriqueByVehiculeId(11)).thenReturn(List.of(reservation));

        mockMvc.perform(get("/reservations-vehicules/vehicule/11/historique").header("Authorization", ADMIN))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].id").value(101));
    }

    @Test
    void planning_ShouldExposeOnlyNameOfWhoBooked_WhenCallerIsNotAdmin() throws Exception {
        UtilisateurResumeDTO auteur = new UtilisateurResumeDTO();
        auteur.setId(3);
        auteur.setPrenom("Hugo");
        auteur.setNom("Lefèvre");
        ReservationVehiculeDTO reservation = new ReservationVehiculeDTO();
        reservation.setId(101);
        reservation.setUtilisateur(auteur);
        when(reservationVehiculeService.findActivesByVehiculeId(11)).thenReturn(List.of(reservation));

        mockMvc.perform(get("/reservations-vehicules/vehicule/11").header("Authorization", COLLABORATEUR))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].utilisateur.prenom").value("Hugo"))
                .andExpect(jsonPath("$[0].utilisateur.email").doesNotExist())
                .andExpect(jsonPath("$[0].utilisateur.adresse").doesNotExist())
                .andExpect(jsonPath("$[0].utilisateur.roles").doesNotExist());
    }

    @Test
    void modifierRoles_ShouldReturn403_WhenCallerIsNotAdmin() throws Exception {
        mockMvc.perform(patch("/utilisateurs/4/roles").header("Authorization", COLLABORATEUR)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"estAdministrateur\":true}"))
                .andExpect(status().isForbidden());
        verifyNoInteractions(utilisateurService);
    }

    @Test
    void modifierRoles_ShouldReturnUpdatedUser_WhenCallerIsAdmin() throws Exception {
        UtilisateurDTO promu = new UtilisateurDTO();
        promu.setId(4);
        promu.setRoles(List.of(Role.ADMINISTRATEUR, Role.COLLABORATEUR));
        when(utilisateurService.modifierRoles(eq(4), any(ModifierRolesRequestDTO.class))).thenReturn(promu);

        mockMvc.perform(patch("/utilisateurs/4/roles").header("Authorization", ADMIN)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"estAdministrateur\":true}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.roles[0]").value("ADMINISTRATEUR"));
    }

    @Test
    void modifierRoles_ShouldReturn400_WhenFlagIsMissing() throws Exception {
        mockMvc.perform(patch("/utilisateurs/4/roles").header("Authorization", ADMIN)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isBadRequest());
        verifyNoInteractions(utilisateurService);
    }
}
