package gestiontransports.service;

import gestiontransports.dto.utilisateur.ModifierMotDePasseRequestDTO;
import gestiontransports.model.Utilisateur;
import gestiontransports.repository.AdresseRepository;
import gestiontransports.repository.CovoiturageRepository;
import gestiontransports.repository.ReservationCovoiturageRepository;
import gestiontransports.repository.ReservationVehiculeRepository;
import gestiontransports.repository.UtilisateurRepository;
import gestiontransports.repository.VehiculeRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.web.server.ResponseStatusException;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * Changement de son propre mot de passe (PATCH /utilisateurs/me/mot-de-passe).
 */
class ChangerMotDePasseServiceTest {

    private static final String ANCIEN = "ancienMotDePasse";
    private static final String NOUVEAU = "nouveauMotDePasse";

    private final PasswordEncoder passwordEncoder = new BCryptPasswordEncoder(4);
    private UtilisateurRepository utilisateurRepository;
    private UtilisateurService utilisateurService;
    private Utilisateur moi;

    @BeforeEach
    void setUp() {
        utilisateurRepository = mock(UtilisateurRepository.class);
        UtilisateurContextService utilisateurContextService = mock(UtilisateurContextService.class);
        utilisateurService = new UtilisateurService(utilisateurRepository, mock(AdresseRepository.class),
                utilisateurContextService, mock(VehiculeRepository.class), mock(CovoiturageRepository.class),
                mock(ReservationCovoiturageRepository.class), mock(ReservationVehiculeRepository.class), passwordEncoder);

        moi = new Utilisateur();
        moi.setId(3);
        moi.setMotDePasse(passwordEncoder.encode(ANCIEN));
        when(utilisateurContextService.getCurrentUser()).thenReturn(moi);
        when(utilisateurRepository.save(any(Utilisateur.class))).thenAnswer(inv -> inv.getArgument(0));
    }

    @Test
    void changerMotDePasse_ShouldStoreNewHashedPassword_WhenCurrentPasswordIsRight() {
        utilisateurService.changerMotDePasse(requete(ANCIEN, NOUVEAU));

        assertTrue(passwordEncoder.matches(NOUVEAU, moi.getMotDePasse()));
        verify(utilisateurRepository).save(moi);
    }

    @Test
    void changerMotDePasse_ShouldThrow400AndKeepPassword_WhenCurrentPasswordIsWrong() {
        ResponseStatusException ex = assertThrows(ResponseStatusException.class,
                () -> utilisateurService.changerMotDePasse(requete("mauvaisMotDePasse", NOUVEAU)));

        assertEquals(HttpStatus.BAD_REQUEST, ex.getStatusCode());
        assertEquals("Le mot de passe actuel est incorrect", ex.getReason());
        assertTrue(passwordEncoder.matches(ANCIEN, moi.getMotDePasse()));
        verify(utilisateurRepository, never()).save(any(Utilisateur.class));
    }

    private static ModifierMotDePasseRequestDTO requete(String actuel, String nouveau) {
        ModifierMotDePasseRequestDTO request = new ModifierMotDePasseRequestDTO();
        request.setMotDePasseActuel(actuel);
        request.setNouveauMotDePasse(nouveau);
        return request;
    }
}
