package gestiontransports.dto.covoiturage;

/**
 * DTO d'entrée pour la modification complète d'un covoiturage existant, reçu via PUT /covoiturages/{id}.
 * Mêmes champs que la création. Le statut n'est plus modifiable par le client : il évolue
 * automatiquement (scheduler) ou via PATCH /covoiturages/{id}/annuler.
 */
public class ModifierCovoiturageDTO extends CreerCovoiturageRequest {
}
