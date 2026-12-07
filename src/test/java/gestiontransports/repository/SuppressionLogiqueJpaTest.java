package gestiontransports.repository;

import gestiontransports.enums.Categorie;
import gestiontransports.enums.Motorisation;
import gestiontransports.enums.Role;
import gestiontransports.enums.StatutCovoiturage;
import gestiontransports.enums.StatutReservation;
import gestiontransports.enums.StatutVehicule;
import gestiontransports.model.Adresse;
import gestiontransports.model.Covoiturage;
import gestiontransports.model.ReservationCovoiturage;
import gestiontransports.model.Utilisateur;
import gestiontransports.model.Vehicule;
import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.test.context.TestPropertySource;

import java.time.LocalDateTime;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Vérifie sur une vraie base (H2) le comportement de la suppression logique :
 * les entités supprimées disparaissent des requêtes mais l'historique qui les référence reste lisible.
 */
@DataJpaTest
@TestPropertySource(properties = {
        "spring.jpa.database-platform=org.hibernate.dialect.H2Dialect",
        "spring.jpa.hibernate.ddl-auto=create-drop"
})
class SuppressionLogiqueJpaTest {

    @Autowired private EntityManager em;
    @Autowired private UtilisateurRepository utilisateurRepository;
    @Autowired private VehiculeRepository vehiculeRepository;
    @Autowired private CovoiturageRepository covoiturageRepository;
    @Autowired private ReservationCovoiturageRepository reservationCovoiturageRepository;

    private Utilisateur conducteur;
    private Utilisateur passager;
    private Vehicule vehicule;
    private Covoiturage covoiturage;
    private ReservationCovoiturage reservation;

    @BeforeEach
    void setUp() {
        Adresse adresse = new Adresse();
        adresse.setVille("Nantes");
        adresse.setRue("Rue de la Paix");
        adresse.setNumeroRue("1");
        em.persist(adresse);

        conducteur = utilisateur("conducteur@test.fr", adresse);
        passager = utilisateur("passager@test.fr", adresse);

        vehicule = new Vehicule();
        vehicule.setImmatriculation("AB-123-CD");
        vehicule.setMarque("Renault");
        vehicule.setModele("Clio");
        vehicule.setUrlPhoto("photo.jpg");
        vehicule.setCo2Km(100);
        vehicule.setNombreDePlace(5);
        vehicule.setCategorie(Categorie.CITADINES_POLYVALENTES);
        vehicule.setMotorisation(Motorisation.ESSENCE);
        vehicule.setStatutVehicule(StatutVehicule.EN_SERVICE);
        vehicule.setUtilisateur(conducteur);
        em.persist(vehicule);

        covoiturage = new Covoiturage();
        covoiturage.setNbrPlaceInitial(3);
        covoiturage.setNbrPlaceRestante(3);
        covoiturage.setDateHeureDebut(LocalDateTime.now().minusDays(10));
        covoiturage.setDureeMinutes(60);
        covoiturage.setAdresseDepart(adresse);
        covoiturage.setAdresseArrivee(adresse);
        covoiturage.setUtilisateur(conducteur);
        covoiturage.setVehicule(vehicule);
        covoiturage.setStatut(StatutCovoiturage.TERMINE);
        em.persist(covoiturage);

        reservation = new ReservationCovoiturage();
        reservation.setUtilisateur(passager);
        reservation.setCovoiturage(covoiturage);
        reservation.setStatut(StatutReservation.TERMINEE);
        em.persist(reservation);
        em.flush();
    }

    private Utilisateur utilisateur(String email, Adresse adresse) {
        Utilisateur u = new Utilisateur();
        u.setPrenom("Jean");
        u.setNom("Dupont");
        u.setEmail(email);
        u.setMotDePasse("x");
        u.setAdresse(adresse);
        u.setRoles(Set.of(Role.COLLABORATEUR));
        em.persist(u);
        return u;
    }

    private void supprimerEtRecharger(Object... entites) {
        for (Object entite : entites) {
            if (entite instanceof Utilisateur u) { u.marquerSupprime(); }
            if (entite instanceof Vehicule v) { v.marquerSupprime(); }
            if (entite instanceof Covoiturage c) { c.marquerSupprime(); }
            if (entite instanceof ReservationCovoiturage r) { r.marquerSupprime(); }
        }
        em.flush();
        em.clear();
    }

    @Test
    void compteSupprime_disparaitDesRecherches_maisSonEmailResteBloque() {
        supprimerEtRecharger(conducteur);

        assertThat(utilisateurRepository.findById(conducteur.getId())).isEmpty();
        assertThat(utilisateurRepository.findByEmail("conducteur@test.fr")).isEmpty();
        assertThat(utilisateurRepository.findAll()).extracting(Utilisateur::getEmail).containsExactly("passager@test.fr");
        assertThat(utilisateurRepository.compterParEmailYComprisSupprimes("conducteur@test.fr")).isEqualTo(1);
        assertThat(utilisateurRepository.compterParEmailYComprisSupprimes("inconnu@test.fr")).isZero();
    }

    @Test
    void historique_resteLisible_quandConducteurEtVehiculeSontSupprimes() {
        supprimerEtRecharger(vehicule, conducteur);

        assertThat(vehiculeRepository.findById(vehicule.getId())).isEmpty();
        assertThat(covoiturageRepository.findById(covoiturage.getId())).isPresent();

        ReservationCovoiturage historique = reservationCovoiturageRepository.findByUtilisateur(
                utilisateurRepository.findById(passager.getId()).orElseThrow()).get(0);
        Covoiturage trajet = historique.getCovoiturage();
        assertThat(trajet.getUtilisateur()).isNotNull();
        assertThat(trajet.getUtilisateur().getNom()).isEqualTo("Dupont");
        assertThat(trajet.getVehicule()).isNotNull();
        assertThat(trajet.getVehicule().getImmatriculation()).isEqualTo("AB-123-CD");
    }

    @Test
    void reservationSupprimee_disparaitDeLHistoriqueDuPassager() {
        supprimerEtRecharger(reservation);

        Utilisateur p = utilisateurRepository.findById(passager.getId()).orElseThrow();
        assertThat(reservationCovoiturageRepository.findByUtilisateur(p)).isEmpty();
        assertThat(reservationCovoiturageRepository.findById(reservation.getId())).isEmpty();
    }

    @Test
    void covoiturageSupprime_disparaitDesRecherches() {
        supprimerEtRecharger(covoiturage);

        assertThat(covoiturageRepository.findById(covoiturage.getId())).isEmpty();
        assertThat(covoiturageRepository.findAll()).isEmpty();
        assertThat(covoiturageRepository.findByUtilisateurOrderByDateHeureDebutDesc(
                utilisateurRepository.findById(conducteur.getId()).orElseThrow())).isEmpty();
    }

    @Test
    void historiqueDuPassager_resteLisible_quandLeCovoiturageEstSupprime() {
        supprimerEtRecharger(covoiturage, vehicule, conducteur);

        ReservationCovoiturage historique = reservationCovoiturageRepository.findByUtilisateur(
                utilisateurRepository.findById(passager.getId()).orElseThrow()).get(0);
        assertThat(historique.getCovoiturage().getId()).isEqualTo(covoiturage.getId());
        assertThat(historique.getCovoiturage().getUtilisateur().getNom()).isEqualTo("Dupont");
    }

    @Test
    void vehiculeSupprime_garde_sonImmatriculationReservee() {
        supprimerEtRecharger(vehicule);

        assertThat(vehiculeRepository.findAll()).isEmpty();
        assertThat(vehiculeRepository.existsByImmatriculation("AB-123-CD")).isTrue();
        assertThat(vehiculeRepository.existsByUtilisateur(utilisateurRepository.findById(conducteur.getId()).orElseThrow())).isFalse();
    }
}
