package gestiontransports.config;

import gestiontransports.enums.Role;
import gestiontransports.model.Adresse;
import gestiontransports.model.Utilisateur;
import gestiontransports.repository.AdresseRepository;
import gestiontransports.repository.UtilisateurRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.util.HashSet;
import java.util.Optional;
import java.util.Set;

/**
 * Crée (ou promeut) le compte administrateur au démarrage, à partir des variables
 * d'environnement {@code ADMIN_EMAIL} et {@code ADMIN_PASSWORD}.
 * Si l'une des deux est absente, rien n'est fait. Si le compte existe déjà, il reçoit
 * le rôle administrateur sans que son mot de passe soit modifié.
 */
@Component
public class AdminInitializer implements ApplicationRunner {

    private static final Logger LOGGER = LoggerFactory.getLogger(AdminInitializer.class);
    private static final String NON_RENSEIGNE = "Non renseigné";

    private final UtilisateurRepository utilisateurRepository;
    private final AdresseRepository adresseRepository;
    private final PasswordEncoder passwordEncoder;
    private final String email;
    private final String motDePasse;

    public AdminInitializer(UtilisateurRepository utilisateurRepository,
                            AdresseRepository adresseRepository,
                            PasswordEncoder passwordEncoder,
                            @Value("${app.admin.email:}") String email,
                            @Value("${app.admin.mot-de-passe:}") String motDePasse) {
        this.utilisateurRepository = utilisateurRepository;
        this.adresseRepository = adresseRepository;
        this.passwordEncoder = passwordEncoder;
        this.email = email;
        this.motDePasse = motDePasse;
    }

    /**
     * Point d'entrée exécuté au démarrage de l'application.
     *
     * @param args arguments de démarrage (non utilisés)
     */
    @Override
    @Transactional
    public void run(ApplicationArguments args) {
        if (email == null || email.isBlank() || motDePasse == null || motDePasse.isBlank()) {
            return;
        }

        Optional<Utilisateur> existant = utilisateurRepository.findByEmail(email);
        if (existant.isPresent()) {
            Utilisateur utilisateur = existant.get();
            if (!utilisateur.getRoles().contains(Role.ADMINISTRATEUR)) {
                Set<Role> roles = new HashSet<>(utilisateur.getRoles());
                roles.add(Role.ADMINISTRATEUR);
                utilisateur.setRoles(roles);
                utilisateurRepository.save(utilisateur);
                LOGGER.info("Rôle administrateur ajouté au compte {}", email);
            }
            return;
        }
        if (utilisateurRepository.compterParEmailYComprisSupprimes(email) > 0) {
            LOGGER.warn("Le compte administrateur {} a été supprimé : il n'est pas recréé", email);
            return;
        }

        Adresse adresse = adresseRepository.findByVilleAndRueAndNumeroRue(NON_RENSEIGNE, NON_RENSEIGNE, "-")
                .orElseGet(() -> {
                    Adresse nouvelle = new Adresse();
                    nouvelle.setVille(NON_RENSEIGNE);
                    nouvelle.setRue(NON_RENSEIGNE);
                    nouvelle.setNumeroRue("-");
                    return adresseRepository.save(nouvelle);
                });

        Utilisateur admin = new Utilisateur();
        admin.setPrenom("Admin");
        admin.setNom("Gestion transports");
        admin.setEmail(email);
        admin.setMotDePasse(passwordEncoder.encode(motDePasse));
        admin.setAdresse(adresse);
        admin.setRoles(new HashSet<>(Set.of(Role.COLLABORATEUR, Role.ADMINISTRATEUR)));
        utilisateurRepository.save(admin);
        LOGGER.info("Compte administrateur créé : {}", email);
    }
}
