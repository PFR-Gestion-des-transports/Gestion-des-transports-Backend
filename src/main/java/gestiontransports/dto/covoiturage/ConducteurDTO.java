package gestiontransports.dto.covoiturage;

/**
 * DTO de sortie résumant le conducteur d'un covoiturage : seules les informations
 * utiles à l'affichage d'une annonce sont exposées (pas d'email ni d'adresse).
 */
public class ConducteurDTO {

    private int id;
    private String prenom;
    private String nom;

    public int getId() { return id; }
    public void setId(int id) { this.id = id; }

    public String getPrenom() { return prenom; }
    public void setPrenom(String prenom) { this.prenom = prenom; }

    public String getNom() { return nom; }
    public void setNom(String nom) { this.nom = nom; }
}
