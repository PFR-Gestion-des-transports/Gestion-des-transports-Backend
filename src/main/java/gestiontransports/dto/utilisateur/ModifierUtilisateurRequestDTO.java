package gestiontransports.dto.utilisateur;

import gestiontransports.dto.adresse.AdresseInputDTO;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import jakarta.validation.constraints.NotNull;

/**
 * DTO d'entrée pour la modification du profil d'un utilisateur existant,
 * reçu via PUT /utilisateurs/{id}.
 */
public class ModifierUtilisateurRequestDTO {

    @NotBlank
    @Size(max = 50, message = "50 caractères maximum")
    private String prenom;

    @NotBlank
    @Size(max = 50, message = "50 caractères maximum")
    private String nom;

    @NotNull
    @Valid
    private AdresseInputDTO adresse;

    public String getPrenom() { return prenom; }
    public void setPrenom(String prenom) { this.prenom = prenom; }

    public String getNom() { return nom; }
    public void setNom(String nom) { this.nom = nom; }

    public AdresseInputDTO getAdresse() { return adresse; }
    public void setAdresse(AdresseInputDTO adresse) { this.adresse = adresse; }
}
