package gestiontransports.dto.reservation;

import jakarta.validation.constraints.NotNull;

/**
 * DTO d'entrée pour réserver une place dans un covoiturage, reçu via POST /reservations-covoiturage/create.
 */
public class CreerReservationCovoiturageDTO {

    /** Identifiant du covoiturage à réserver. */
    @NotNull
    private Integer covoiturageId;

    public Integer getCovoiturageId() {
        return covoiturageId;
    }

    public void setCovoiturageId(Integer covoiturageId) {
        this.covoiturageId = covoiturageId;
    }
}
