package gestiontransports.dto.utilisateur;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/**
 * DTO d'entrée pour changer son propre mot de passe, reçu via PATCH /utilisateurs/me/mot-de-passe.
 */
public class ModifierMotDePasseRequestDTO {

    /** Longueur minimale d'un mot de passe. */
    public static final int LONGUEUR_MIN = 8;

    /** Longueur maximale : BCrypt ne prend en compte que les 72 premiers octets. */
    public static final int LONGUEUR_MAX = 72;

    /** Mot de passe actuel, vérifié avant tout changement. */
    @NotBlank
    private String motDePasseActuel;

    /** Nouveau mot de passe, entre 8 et 72 caractères. */
    @NotBlank
    @Size(min = LONGUEUR_MIN, max = LONGUEUR_MAX, message = "le mot de passe doit contenir entre 8 et 72 caractères")
    private String nouveauMotDePasse;

    public String getMotDePasseActuel() {
        return motDePasseActuel;
    }

    public void setMotDePasseActuel(String motDePasseActuel) {
        this.motDePasseActuel = motDePasseActuel;
    }

    public String getNouveauMotDePasse() {
        return nouveauMotDePasse;
    }

    public void setNouveauMotDePasse(String nouveauMotDePasse) {
        this.nouveauMotDePasse = nouveauMotDePasse;
    }
}
