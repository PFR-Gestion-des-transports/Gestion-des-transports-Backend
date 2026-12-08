package gestiontransports.service;

import gestiontransports.dto.reservationvehicule.ModifierReservationVehiculeDTO;
import gestiontransports.dto.reservationvehicule.ReservationVehiculeDTO;
import gestiontransports.dto.reservationvehicule.ReserverVehiculeServiceDTO;
import gestiontransports.enums.StatutReservation;
import gestiontransports.enums.StatutVehicule;
import gestiontransports.model.ReservationVehicule;
import gestiontransports.model.Utilisateur;
import gestiontransports.model.Vehicule;
import gestiontransports.repository.ReservationVehiculeRepository;
import gestiontransports.repository.VehiculeRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * Règle « une seule réservation de véhicule de service à la fois » à la création et à la modification.
 */
@ExtendWith(MockitoExtension.class)
class ReservationVehiculeServiceTest {

    @Mock
    private ReservationVehiculeRepository reservationVehiculeRepository;

    @Mock
    private VehiculeRepository vehiculeRepository;

    @Mock
    private UtilisateurContextService utilisateurContextService;

    @Mock
    private AnnulationCovoiturageService annulationCovoiturageService;

    @InjectMocks
    private ReservationVehiculeService service;

    private Utilisateur camille;
    private Vehicule yaris;
    private Vehicule megane;
    private LocalDateTime debut;
    private LocalDateTime fin;

    @BeforeEach
    void preparer() {
        camille = new Utilisateur();
        camille.setId(2);
        camille.setPrenom("Camille");
        camille.setNom("Martin");
        yaris = vehiculeDeService(14, "Toyota", "Yaris");
        megane = vehiculeDeService(11, "Renault", "Mégane E-Tech");
        debut = LocalDateTime.now().plusDays(2).withHour(8).withMinute(0).withSecond(0).withNano(0);
        fin = debut.plusDays(1);
    }

    @Test
    void create_ShouldThrow409_WhenUtilisateurADejaUneReservationSurCesDates() {
        when(utilisateurContextService.getCurrentUser()).thenReturn(camille);
        when(vehiculeRepository.findById(14)).thenReturn(Optional.of(yaris));
        when(reservationVehiculeRepository.findByUtilisateurAndStatutReservationIn(eq(camille), any()))
                .thenReturn(List.of(reservation(50, megane, debut.plusHours(4), fin.plusHours(4))));

        assertThatThrownBy(() -> service.create(demande(14, debut, fin)))
                .isInstanceOfSatisfying(ResponseStatusException.class, e -> {
                    assertThat(e.getStatusCode()).isEqualTo(HttpStatus.CONFLICT);
                    assertThat(e.getReason()).contains("Renault Mégane E-Tech");
                });
        verify(reservationVehiculeRepository, never()).save(any());
    }

    @Test
    void create_ShouldReserver_WhenAutreReservationSurDesDatesDifferentes() {
        when(utilisateurContextService.getCurrentUser()).thenReturn(camille);
        when(vehiculeRepository.findById(14)).thenReturn(Optional.of(yaris));
        when(reservationVehiculeRepository.findByUtilisateurAndStatutReservationIn(eq(camille), any()))
                .thenReturn(List.of(reservation(50, megane, fin, fin.plusDays(1))));
        when(reservationVehiculeRepository.save(any(ReservationVehicule.class))).thenAnswer(i -> {
            ReservationVehicule enregistree = i.getArgument(0);
            enregistree.setId(61);
            return enregistree;
        });

        ReservationVehiculeDTO resultat = service.create(demande(14, debut, fin));

        assertThat(resultat.getVehicule().getId()).isEqualTo(14);
        assertThat(resultat.getStatutReservation()).isEqualTo(StatutReservation.PAS_COMMENCEE);
    }

    @Test
    void update_ShouldThrow409_WhenAutreReservationDuTitulaireChevaucheLesNouvellesDates() {
        ReservationVehicule modifiee = reservation(60, yaris, debut.plusDays(3), fin.plusDays(3));
        when(reservationVehiculeRepository.findById(60)).thenReturn(Optional.of(modifiee));
        when(reservationVehiculeRepository.findByUtilisateurAndStatutReservationIn(eq(camille), any()))
                .thenReturn(List.of(modifiee, reservation(50, megane, debut, fin)));

        assertThatThrownBy(() -> service.update(60, modification(debut, fin)))
                .isInstanceOfSatisfying(ResponseStatusException.class,
                        e -> assertThat(e.getStatusCode()).isEqualTo(HttpStatus.CONFLICT));
        verify(reservationVehiculeRepository, never()).save(any());
    }

    @Test
    void update_ShouldModifier_WhenSeuleLaReservationModifieeChevauche() {
        ReservationVehicule modifiee = reservation(60, yaris, debut, fin);
        when(reservationVehiculeRepository.findById(60)).thenReturn(Optional.of(modifiee));
        when(reservationVehiculeRepository.findByUtilisateurAndStatutReservationIn(eq(camille), any()))
                .thenReturn(List.of(modifiee));
        when(reservationVehiculeRepository.save(any(ReservationVehicule.class))).thenAnswer(i -> i.getArgument(0));

        ReservationVehiculeDTO resultat = service.update(60, modification(debut, fin.plusHours(6)));

        assertThat(resultat.getDateHeureFin()).isEqualTo(fin.plusHours(6));
    }

    private static Vehicule vehiculeDeService(int id, String marque, String modele) {
        Vehicule vehicule = new Vehicule();
        vehicule.setId(id);
        vehicule.setMarque(marque);
        vehicule.setModele(modele);
        vehicule.setEstVehiculeService(true);
        vehicule.setStatutVehicule(StatutVehicule.EN_SERVICE);
        Utilisateur admin = new Utilisateur();
        admin.setId(1);
        vehicule.setUtilisateur(admin);
        return vehicule;
    }

    private ReservationVehicule reservation(int id, Vehicule vehicule, LocalDateTime dateDebut, LocalDateTime dateFin) {
        ReservationVehicule reservation = new ReservationVehicule();
        reservation.setId(id);
        reservation.setUtilisateur(camille);
        reservation.setVehicule(vehicule);
        reservation.setDateHeureDebut(dateDebut);
        reservation.setDateHeureFin(dateFin);
        reservation.setStatutReservation(StatutReservation.PAS_COMMENCEE);
        return reservation;
    }

    private static ReserverVehiculeServiceDTO demande(int vehiculeId, LocalDateTime dateDebut, LocalDateTime dateFin) {
        ReserverVehiculeServiceDTO dto = new ReserverVehiculeServiceDTO();
        dto.setVehiculeId(vehiculeId);
        dto.setDateHeureDebut(dateDebut);
        dto.setDateHeureFin(dateFin);
        return dto;
    }

    private static ModifierReservationVehiculeDTO modification(LocalDateTime dateDebut, LocalDateTime dateFin) {
        ModifierReservationVehiculeDTO dto = new ModifierReservationVehiculeDTO();
        dto.setDateHeureDebut(dateDebut);
        dto.setDateHeureFin(dateFin);
        return dto;
    }
}
