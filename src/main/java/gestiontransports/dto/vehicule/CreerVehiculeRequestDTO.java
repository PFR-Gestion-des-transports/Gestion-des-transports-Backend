package gestiontransports.dto.vehicule;

import gestiontransports.enums.Categorie;
import gestiontransports.enums.Motorisation;
import gestiontransports.enums.StatutVehicule;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PositiveOrZero;


/**
 * DTO d'entrée contenant les données nécessaires à la création d'un véhicule,
 * reçu via POST /vehicules.
 */
public class CreerVehiculeRequestDTO {

    @NotBlank
    @Size(max = 20, message = "20 caractères maximum")
    private String immatriculation;

    @NotBlank
    @Size(max = 50, message = "50 caractères maximum")
    private String marque;

    @NotBlank
    @Size(max = 50, message = "50 caractères maximum")
    private String modele;

    /** URL de la photo du véhicule. */
    @NotBlank
    @Size(max = 500, message = "500 caractères maximum")
    private String urlPhoto;

    /** Émissions de CO2 en grammes par kilomètre. */
    @PositiveOrZero
    private double co2Km;

    @NotNull
    @Min(2)
    private Integer nombreDePlace;

    @NotNull
    private Categorie categorie;

    @NotNull
    private Motorisation motorisation;

    @NotNull
    private StatutVehicule statutVehicule;

    public String getImmatriculation() { return immatriculation; }
    public void setImmatriculation(String immatriculation) { this.immatriculation = immatriculation; }

    public String getMarque() { return marque; }
    public void setMarque(String marque) { this.marque = marque; }

    public String getModele() { return modele; }
    public void setModele(String modele) { this.modele = modele; }

    public String getUrlPhoto() { return urlPhoto; }
    public void setUrlPhoto(String urlPhoto) { this.urlPhoto = urlPhoto; }

    public double getCo2Km() { return co2Km; }
    public void setCo2Km(double co2Km) { this.co2Km = co2Km; }

    public Integer getNombreDePlace() { return nombreDePlace; }
    public void setNombreDePlace(Integer nombreDePlace) { this.nombreDePlace = nombreDePlace; }

    public Categorie getCategorie() { return categorie; }
    public void setCategorie(Categorie categorie) { this.categorie = categorie; }

    public Motorisation getMotorisation() { return motorisation; }
    public void setMotorisation(Motorisation motorisation) { this.motorisation = motorisation; }

    public StatutVehicule getStatutVehicule() { return statutVehicule; }
    public void setStatutVehicule(StatutVehicule statutVehicule) { this.statutVehicule = statutVehicule; }
}
