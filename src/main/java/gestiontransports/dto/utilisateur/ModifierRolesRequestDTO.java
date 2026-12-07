package gestiontransports.dto.utilisateur;

import jakarta.validation.constraints.NotNull;

/**
 * DTO d'entrée pour nommer ou retirer un administrateur, reçu via PATCH /utilisateurs/{id}/roles.
 * Le rôle COLLABORATEUR est toujours conservé.
 */
public class ModifierRolesRequestDTO {

    /** {@code true} pour donner le rôle ADMINISTRATEUR, {@code false} pour le retirer. */
    @NotNull
    private Boolean estAdministrateur;

    public Boolean getEstAdministrateur() { return estAdministrateur; }
    public void setEstAdministrateur(Boolean estAdministrateur) { this.estAdministrateur = estAdministrateur; }
}
