package gestiontransports.adapter;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import gestiontransports.enums.Role;
import gestiontransports.enums.StatutCovoiturage;
import gestiontransports.enums.StatutReservation;
import gestiontransports.model.Adresse;
import gestiontransports.model.Covoiturage;
import gestiontransports.model.ReservationCovoiturage;
import gestiontransports.model.Utilisateur;
import gestiontransports.model.Vehicule;
import org.junit.jupiter.api.Test;

import java.time.LocalDateTime;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * M10 : une réservation de covoiturage est visible par le conducteur, elle ne doit exposer
 * du passager que son identifiant, son prénom et son nom.
 */
class ReservationCovoiturageAdapterTest {

    @Test
    void toDTO_ShouldExposeOnlyPassengerSummary_WhenSerialized() throws Exception {
        Adresse adresse = new Adresse();
        adresse.setId(1);
        adresse.setVille("Nantes");

        Utilisateur passager = new Utilisateur();
        passager.setId(7);
        passager.setPrenom("Jeanne");
        passager.setNom("Martin");
        passager.setEmail("jeanne.martin@test.fr");
        passager.setAdresse(adresse);
        passager.setRoles(Set.of(Role.COLLABORATEUR));

        Utilisateur conducteur = new Utilisateur();
        conducteur.setId(8);

        Vehicule vehicule = new Vehicule();
        vehicule.setId(3);

        Covoiturage covoiturage = new Covoiturage();
        covoiturage.setId(10);
        covoiturage.setStatut(StatutCovoiturage.PAS_COMMENCER);
        covoiturage.setDateHeureDebut(LocalDateTime.of(2026, 12, 15, 8, 30));
        covoiturage.setAdresseDepart(adresse);
        covoiturage.setAdresseArrivee(adresse);
        covoiturage.setUtilisateur(conducteur);
        covoiturage.setVehicule(vehicule);

        ReservationCovoiturage reservation = new ReservationCovoiturage();
        reservation.setId(1);
        reservation.setCovoiturage(covoiturage);
        reservation.setUtilisateur(passager);
        reservation.setStatut(StatutReservation.PAS_COMMENCEE);

        ObjectMapper mapper = new ObjectMapper().registerModule(new JavaTimeModule());
        var json = mapper.valueToTree(ReservationCovoiturageAdapter.toDTO(reservation)).get("utilisateur");

        assertThat(json.get("id").asInt()).isEqualTo(7);
        assertThat(json.get("prenom").asText()).isEqualTo("Jeanne");
        assertThat(json.get("nom").asText()).isEqualTo("Martin");
        assertThat(json.has("email")).isFalse();
        assertThat(json.has("adresse")).isFalse();
        assertThat(json.has("roles")).isFalse();
    }
}
