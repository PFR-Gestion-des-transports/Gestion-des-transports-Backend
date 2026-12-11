package gestiontransports.controller;

import gestiontransports.dto.reservation.AnnulerReservationCovoiturageDTO;
import gestiontransports.dto.reservation.CreerReservationCovoiturageDTO;
import gestiontransports.dto.reservation.ReservationCovoiturageDTO;
import gestiontransports.service.ReservationCovoiturageService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/reservations-covoiturage")
public class ReservationCovoiturageController {
    
    private final ReservationCovoiturageService reservationCovoiturageService;

    public ReservationCovoiturageController(ReservationCovoiturageService reservationCovoiturageService) {
        this.reservationCovoiturageService = reservationCovoiturageService;
    }

    @GetMapping("/findall")
    public ResponseEntity<List<ReservationCovoiturageDTO>> findAll() {
        return ResponseEntity.ok(reservationCovoiturageService.findAll());
    }

    /**
     * Liste les réservations de covoiturage de l'utilisateur connecté.
     *
     * @return 200 avec la liste de ses réservations
     */
    @GetMapping("/mes-reservations")
    public ResponseEntity<List<ReservationCovoiturageDTO>> findMesReservations() {
        return ResponseEntity.ok(reservationCovoiturageService.findMesReservations());
    }

    @GetMapping("/{id}")
    public ResponseEntity<ReservationCovoiturageDTO> findById(@PathVariable int id) {
        return ResponseEntity.ok(reservationCovoiturageService.findById(id));
    }

    @PostMapping("/create")
    public ResponseEntity<ReservationCovoiturageDTO> create(@Valid @RequestBody CreerReservationCovoiturageDTO request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(reservationCovoiturageService.create(request));
    }

    @PutMapping("/annuler")
    public ResponseEntity<ReservationCovoiturageDTO> annuler(@Valid @RequestBody AnnulerReservationCovoiturageDTO request) {
        return ResponseEntity.ok(reservationCovoiturageService.annuler(request));
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> delete(@PathVariable int id) {
        reservationCovoiturageService.delete(id);
        return ResponseEntity.noContent().build();
    }
}
