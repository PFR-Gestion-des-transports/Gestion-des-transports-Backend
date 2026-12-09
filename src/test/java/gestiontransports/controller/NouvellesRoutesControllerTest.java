package gestiontransports.controller;

import gestiontransports.dto.utilisateur.ModifierMotDePasseRequestDTO;
import gestiontransports.dto.utilisateur.UtilisateurDTO;
import gestiontransports.dto.vehicule.VehiculeDTO;
import gestiontransports.enums.StatutVehicule;
import gestiontransports.security.JwtUtil;
import gestiontransports.security.UserDetailsServiceImpl;
import gestiontransports.service.ReservationVehiculeService;
import gestiontransports.service.TokenBlacklistService;
import gestiontransports.service.UtilisateurService;
import gestiontransports.service.VehiculeService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

import java.time.LocalDateTime;
import java.util.List;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Vérifie le routage des routes ajoutées pour le front (/me, /me/mot-de-passe, /vehicules/service, /vehicules/mes-vehicules, mes-reservations).
 */
@WebMvcTest(controllers = {UtilisateurController.class, VehiculeController.class, ReservationVehiculeController.class})
@AutoConfigureMockMvc(addFilters = false)
class NouvellesRoutesControllerTest {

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

    @Test
    void me_ShouldReturnCurrentUser_AndNotBeCapturedByIdRoute() throws Exception {
        UtilisateurDTO moi = new UtilisateurDTO();
        moi.setId(7);
        when(utilisateurService.findMe()).thenReturn(moi);

        mockMvc.perform(get("/utilisateurs/me"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(7));
    }

    @Test
    void mesVehicules_ShouldReturnPersonalVehicles_AndNotBeCapturedByIdRoute() throws Exception {
        VehiculeDTO enReparation = new VehiculeDTO();
        enReparation.setId(12);
        enReparation.setStatutVehicule(StatutVehicule.EN_REPARATION);
        when(vehiculeService.findMesVehicules()).thenReturn(List.of(enReparation));

        mockMvc.perform(get("/vehicules/mes-vehicules"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].id").value(12))
                .andExpect(jsonPath("$[0].statutVehicule").value("EN_REPARATION"));

        verify(vehiculeService).findMesVehicules();
    }

    @Test
    void vehiculesService_ShouldParseIsoDates() throws Exception {
        LocalDateTime debut = LocalDateTime.of(2026, 12, 15, 8, 30);
        LocalDateTime fin = LocalDateTime.of(2026, 12, 17, 18, 0);
        when(vehiculeService.findVehiculesService(debut, fin)).thenReturn(List.of());

        mockMvc.perform(get("/vehicules/service")
                        .param("dateDebut", "2026-12-15T08:30:00")
                        .param("dateFin", "2026-12-17T18:00:00"))
                .andExpect(status().isOk());

        verify(vehiculeService).findVehiculesService(debut, fin);
    }

    @Test
    void vehiculesService_ShouldWorkWithoutDates() throws Exception {
        when(vehiculeService.findVehiculesService(null, null)).thenReturn(List.of());

        mockMvc.perform(get("/vehicules/service")).andExpect(status().isOk());
    }

    @Test
    void mesReservationsVehicule_ShouldReturnOk() throws Exception {
        when(reservationVehiculeService.findMesReservations()).thenReturn(List.of());

        mockMvc.perform(get("/reservations-vehicules/mes-reservations")).andExpect(status().isOk());
    }

    @Test
    void changerMotDePasse_ShouldReturn204() throws Exception {
        mockMvc.perform(patch("/utilisateurs/me/mot-de-passe")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"motDePasseActuel\":\"ancienMotDePasse\",\"nouveauMotDePasse\":\"nouveauMotDePasse\"}"))
                .andExpect(status().isNoContent());

        verify(utilisateurService).changerMotDePasse(any(ModifierMotDePasseRequestDTO.class));
    }

    @Test
    void changerMotDePasse_ShouldReturn400_WhenNewPasswordIsTooShort() throws Exception {
        mockMvc.perform(patch("/utilisateurs/me/mot-de-passe")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"motDePasseActuel\":\"ancienMotDePasse\",\"nouveauMotDePasse\":\"court\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("nouveauMotDePasse : le mot de passe doit contenir entre 8 et 72 caractères"));

        verify(utilisateurService, never()).changerMotDePasse(any(ModifierMotDePasseRequestDTO.class));
    }
}
