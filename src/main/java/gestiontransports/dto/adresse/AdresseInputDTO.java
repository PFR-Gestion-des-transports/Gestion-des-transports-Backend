package gestiontransports.dto.adresse;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/**
 * DTO d'entrée représentant une adresse, utilisé lors de la création ou de la modification
 * d'une ressource nécessitant une adresse (covoiturage, profil utilisateur).
 */
public class AdresseInputDTO {

    @NotBlank
    @Size(max = 100, message = "100 caractères maximum")
    private String ville;

    @NotBlank
    @Size(max = 150, message = "150 caractères maximum")
    private String rue;

    @NotBlank
    @Size(max = 10, message = "10 caractères maximum")
    private String numeroRue;

    public String getVille() { return ville; }
    public void setVille(String ville) { this.ville = ville; }

    public String getRue() { return rue; }
    public void setRue(String rue) { this.rue = rue; }

    public String getNumeroRue() { return numeroRue; }
    public void setNumeroRue(String numeroRue) { this.numeroRue = numeroRue; }
}
