package gestiontransports.dto.reservation;

import jakarta.validation.constraints.NotNull;

/**
 * DTO d'entrée pour annuler une réservation de covoiturage, reçu via PUT /reservations-covoiturage/annuler.
 */
public class AnnulerReservationCovoiturageDTO {

    /** Identifiant de la réservation à annuler. */
    @NotNull
    private Integer reservationId;

    public Integer getReservationId() {
        return reservationId;
    }

    public void setReservationId(Integer reservationId) {
        this.reservationId = reservationId;
    }
}
