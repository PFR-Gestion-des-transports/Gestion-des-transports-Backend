package gestiontransports.dto.securite;

import gestiontransports.dto.utilisateur.ModifierMotDePasseRequestDTO;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/**
 * DTO d'entrée contenant les données d'inscription d'un nouvel utilisateur,
 * reçu via POST /auth/inscription.
 */
public class CreerCompteRequestDTO {

    @NotBlank
    @Size(max = 50, message = "50 caractères maximum")
    private String prenom;

    @NotBlank
    @Size(max = 50, message = "50 caractères maximum")
    private String nom;

    @NotBlank
    @Email
    @Size(max = 255, message = "255 caractères maximum")
    private String email;

    /** Mot de passe, entre 8 et 72 caractères (même règle qu'au changement de mot de passe). */
    @NotBlank
    @Size(min = ModifierMotDePasseRequestDTO.LONGUEUR_MIN, max = ModifierMotDePasseRequestDTO.LONGUEUR_MAX,
            message = "le mot de passe doit contenir entre 8 et 72 caractères")
    private String motDePasse;

    @NotBlank
    @Size(max = 100, message = "100 caractères maximum")
    private String ville;

    @NotBlank
    @Size(max = 150, message = "150 caractères maximum")
    private String rue;

    @NotBlank
    @Size(max = 10, message = "10 caractères maximum")
    private String numeroRue;

    public String getPrenom() { return prenom; }
    public void setPrenom(String prenom) { this.prenom = prenom; }

    public String getNom() { return nom; }
    public void setNom(String nom) { this.nom = nom; }

    public String getEmail() { return email; }
    public void setEmail(String email) { this.email = email; }

    public String getMotDePasse() { return motDePasse; }
    public void setMotDePasse(String motDePasse) { this.motDePasse = motDePasse; }

    public String getVille() { return ville; }
    public void setVille(String ville) { this.ville = ville; }

    public String getRue() { return rue; }
    public void setRue(String rue) { this.rue = rue; }

    public String getNumeroRue() { return numeroRue; }
    public void setNumeroRue(String numeroRue) { this.numeroRue = numeroRue; }
}
