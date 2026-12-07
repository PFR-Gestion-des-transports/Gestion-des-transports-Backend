package gestiontransports.dto.utilisateur;

import gestiontransports.dto.adresse.AdresseOutputDTO;
import gestiontransports.enums.Role;

import java.util.ArrayList;
import java.util.List;

/**
 * DTO de sortie représentant un utilisateur exposé dans les réponses de l'API,
 * sans le mot de passe ni les informations sensibles.
 */
public class UtilisateurDTO {

    private int id;
    private String prenom;
    private String nom;
    private String email;
    private AdresseOutputDTO adresse;
    private List<Role> roles = new ArrayList<>();

    public int getId() { return id; }
    public void setId(int id) { this.id = id; }

    public String getPrenom() { return prenom; }
    public void setPrenom(String prenom) { this.prenom = prenom; }

    public String getNom() { return nom; }
    public void setNom(String nom) { this.nom = nom; }

    public String getEmail() { return email; }
    public void setEmail(String email) { this.email = email; }

    public AdresseOutputDTO getAdresse() { return adresse; }
    public void setAdresse(AdresseOutputDTO adresse) { this.adresse = adresse; }

    public List<Role> getRoles() { return new ArrayList<>(roles); }
    public void setRoles(List<Role> roles) { this.roles = roles == null ? new ArrayList<>() : new ArrayList<>(roles); }
}
