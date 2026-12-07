package gestiontransports.dto.covoiturage;

import gestiontransports.dto.adresse.AdresseInputDTO;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;

import java.time.LocalDateTime;

/**
 * DTO d'entrée pour la création d'une annonce de covoiturage, reçu via POST /covoiturages/create.
 */
public class CreerCovoiturageRequest {

    /** Nombre de places proposées aux passagers. */
    @NotNull
    @Min(1)
    private Integer nbrPlaceInitial;

    /** Date et heure de départ, dans le futur. */
    @NotNull
    private LocalDateTime dateHeureDebut;

    /** Durée estimée du trajet en minutes (1 minute à 24 heures). */
    @NotNull
    @Min(1)
    @Max(1440)
    private Integer dureeMinutes;

    @NotNull
    @Valid
    private AdresseInputDTO adresseDepart;

    @NotNull
    @Valid
    private AdresseInputDTO adresseArrivee;

    /** Identifiant du véhicule utilisé : véhicule personnel du conducteur ou véhicule de service qu'il a réservé. */
    @NotNull
    private Integer vehiculeId;

    public Integer getNbrPlaceInitial() { return nbrPlaceInitial; }
    public void setNbrPlaceInitial(Integer nbrPlaceInitial) { this.nbrPlaceInitial = nbrPlaceInitial; }

    public LocalDateTime getDateHeureDebut() { return dateHeureDebut; }
    public void setDateHeureDebut(LocalDateTime dateHeureDebut) { this.dateHeureDebut = dateHeureDebut; }

    public Integer getDureeMinutes() { return dureeMinutes; }
    public void setDureeMinutes(Integer dureeMinutes) { this.dureeMinutes = dureeMinutes; }

    public AdresseInputDTO getAdresseDepart() { return adresseDepart; }
    public void setAdresseDepart(AdresseInputDTO adresseDepart) { this.adresseDepart = adresseDepart; }

    public AdresseInputDTO getAdresseArrivee() { return adresseArrivee; }
    public void setAdresseArrivee(AdresseInputDTO adresseArrivee) { this.adresseArrivee = adresseArrivee; }

    public Integer getVehiculeId() { return vehiculeId; }
    public void setVehiculeId(Integer vehiculeId) { this.vehiculeId = vehiculeId; }
}
