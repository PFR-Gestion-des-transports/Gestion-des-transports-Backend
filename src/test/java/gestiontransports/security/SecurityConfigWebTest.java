package gestiontransports.security;

import gestiontransports.controller.CovoiturageController;
import gestiontransports.service.CovoiturageService;
import gestiontransports.service.TokenBlacklistService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.servlet.MockMvc;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.options;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Vérifie la chaîne de sécurité réelle : CORS pour le front Angular et 401 sans token.
 */
@WebMvcTest(controllers = CovoiturageController.class)
@Import(SecurityConfig.class)
@TestPropertySource(properties = "app.cors.allowed-origins=http://localhost:4200")
class SecurityConfigWebTest {

    @Autowired
    private MockMvc mockMvc;

    @MockBean
    private CovoiturageService covoiturageService;

    @MockBean
    private JwtUtil jwtUtil;

    @MockBean
    private UserDetailsServiceImpl userDetailsService;

    @MockBean
    private TokenBlacklistService tokenBlacklistService;

    @Test
    void requestWithoutToken_ShouldReturn401() throws Exception {
        mockMvc.perform(get("/covoiturages/findall"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.status").value(401));
    }

    @Test
    void preflightFromAngular_ShouldBeAllowed() throws Exception {
        mockMvc.perform(options("/covoiturages/findall")
                        .header("Origin", "http://localhost:4200")
                        .header("Access-Control-Request-Method", "GET")
                        .header("Access-Control-Request-Headers", "Authorization"))
                .andExpect(status().isOk())
                .andExpect(header().string("Access-Control-Allow-Origin", "http://localhost:4200"));
    }

    @Test
    void preflightFromUnknownOrigin_ShouldBeRejected() throws Exception {
        mockMvc.perform(options("/covoiturages/findall")
                        .header("Origin", "http://site-pirate.example")
                        .header("Access-Control-Request-Method", "GET"))
                .andExpect(status().isForbidden());
    }
}
