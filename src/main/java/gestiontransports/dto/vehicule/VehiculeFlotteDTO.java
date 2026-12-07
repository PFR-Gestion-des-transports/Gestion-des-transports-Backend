package gestiontransports.dto.vehicule;

/**
 * DTO de sortie d'un véhicule de service vu par l'administrateur (page « Administration ») :
 * le véhicule, quel que soit son statut, avec le nombre de ses réservations en cours ou à venir.
 */
public class VehiculeFlotteDTO extends VehiculeDTO {

    /** Nombre de réservations au statut PAS_COMMENCEE ou COMMENCEE. */
    private long nombreReservationsActives;

    public long getNombreReservationsActives() { return nombreReservationsActives; }
    public void setNombreReservationsActives(long nombreReservationsActives) { this.nombreReservationsActives = nombreReservationsActives; }
}
