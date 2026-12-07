package gestiontransports.exception;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

import java.util.Map;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Vérifie que chaque type d'erreur est traduit dans le bon code HTTP, au format {@code ErreurDTO}.
 */
class GlobalExceptionHandlerTest {

    @RestController
    static class ControleurDeTest {

        @GetMapping("/test/interdit")
        public String interdit() {
            throw new AccessDeniedException("Access Denied");
        }

        @GetMapping("/test/introuvable")
        public String introuvable() {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Covoiturage introuvable");
        }

        @GetMapping("/test/plantage")
        public String plantage() {
            throw new IllegalStateException("détail technique interne");
        }

        @GetMapping("/test/entier/{id}")
        public String entier(@PathVariable int id) {
            return "ok";
        }

        @PostMapping("/test/corps")
        public String corps(@RequestBody Map<String, Object> corps) {
            return "ok";
        }
    }

    private MockMvc mockMvc;

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders.standaloneSetup(new ControleurDeTest())
                .setControllerAdvice(new GlobalExceptionHandler())
                .build();
    }

    @Test
    void accessDenied_ShouldReturn403_InsteadOf500() throws Exception {
        mockMvc.perform(get("/test/interdit"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.status").value(403));
    }

    @Test
    void responseStatusException_ShouldKeepItsStatusAndMessage() throws Exception {
        mockMvc.perform(get("/test/introuvable"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.message").value("Covoiturage introuvable"));
    }

    @Test
    void unexpectedException_ShouldReturn500_WithoutTechnicalDetails() throws Exception {
        mockMvc.perform(get("/test/plantage"))
                .andExpect(status().isInternalServerError())
                .andExpect(jsonPath("$.message").value("Une erreur interne est survenue"));
    }

    @Test
    void wrongPathVariableType_ShouldReturn400() throws Exception {
        mockMvc.perform(get("/test/entier/abc"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void malformedJson_ShouldReturn400() throws Exception {
        mockMvc.perform(post("/test/corps").contentType(MediaType.APPLICATION_JSON).content("{pas du json"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void wrongHttpMethod_ShouldReturn405() throws Exception {
        mockMvc.perform(post("/test/introuvable"))
                .andExpect(status().isMethodNotAllowed());
    }

    @Test
    void unsupportedContentType_ShouldReturn415() throws Exception {
        mockMvc.perform(post("/test/corps").contentType(MediaType.TEXT_PLAIN).content("texte"))
                .andExpect(status().isUnsupportedMediaType())
                .andExpect(jsonPath("$.status").value(415));
    }
}
