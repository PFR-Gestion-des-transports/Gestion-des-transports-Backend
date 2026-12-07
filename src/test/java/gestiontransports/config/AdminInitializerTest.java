package gestiontransports.config;

import gestiontransports.enums.Role;
import gestiontransports.model.Adresse;
import gestiontransports.model.Utilisateur;
import gestiontransports.repository.AdresseRepository;
import gestiontransports.repository.UtilisateurRepository;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.util.HashSet;
import java.util.Optional;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

class AdminInitializerTest {

    private final UtilisateurRepository utilisateurRepository = mock(UtilisateurRepository.class);
    private final AdresseRepository adresseRepository = mock(AdresseRepository.class);
    private final PasswordEncoder passwordEncoder = mock(PasswordEncoder.class);

    private AdminInitializer initializer(String email, String motDePasse) {
        return new AdminInitializer(utilisateurRepository, adresseRepository, passwordEncoder, email, motDePasse);
    }

    @Test
    void sansVariables_NeFaitRien() {
        initializer("", "").run(null);
        verifyNoInteractions(utilisateurRepository);
    }

    @Test
    void creeLAdministrateur_QuandIlNExistePas() {
        when(utilisateurRepository.findByEmail("admin@test.fr")).thenReturn(Optional.empty());
        when(adresseRepository.findByVilleAndRueAndNumeroRue(any(), any(), any())).thenReturn(Optional.of(new Adresse()));
        when(passwordEncoder.encode("secret")).thenReturn("hash");

        initializer("admin@test.fr", "secret").run(null);

        ArgumentCaptor<Utilisateur> captor = ArgumentCaptor.forClass(Utilisateur.class);
        verify(utilisateurRepository).save(captor.capture());
        assertTrue(captor.getValue().getRoles().contains(Role.ADMINISTRATEUR));
        assertEquals("hash", captor.getValue().getMotDePasse());
    }

    @Test
    void promeutUnCompteExistant_SansChangerSonMotDePasse() {
        Utilisateur existant = new Utilisateur();
        existant.setMotDePasse("ancien");
        existant.setRoles(new HashSet<>(Set.of(Role.COLLABORATEUR)));
        when(utilisateurRepository.findByEmail("admin@test.fr")).thenReturn(Optional.of(existant));

        initializer("admin@test.fr", "secret").run(null);

        assertTrue(existant.getRoles().contains(Role.ADMINISTRATEUR));
        assertEquals("ancien", existant.getMotDePasse());
        verify(passwordEncoder, never()).encode(any());
    }
}
