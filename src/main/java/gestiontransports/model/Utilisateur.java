package gestiontransports.model;

import org.hibernate.annotations.ColumnDefault;

import java.time.LocalDateTime;

import com.fasterxml.jackson.annotation.JsonIgnore;
import gestiontransports.enums.Role;
import gestiontransports.interfaces.OwnedByUtilisateur;
import jakarta.persistence.CascadeType;
import jakarta.persistence.CollectionTable;
import jakarta.persistence.Column;
import jakarta.persistence.ElementCollection;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.OneToMany;
import jakarta.persistence.Table;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * Entité représentant un collaborateur de l'entreprise, qui peut être passager, conducteur
 * ou administrateur. Chaque utilisateur possède une adresse, un ensemble de rôles, et peut
 * être associé à des réservations, des covoiturages créés et des véhicules déclarés.
 */
@Entity
@Table(name = "Utilisateur")
public class Utilisateur implements OwnedByUtilisateur {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "Id")
    private Integer id;

    @Column(name = "Prenom", nullable = false, length = 50)
    private String prenom;

    @Column(name = "Nom", nullable = false, length = 50)
    private String nom;

    @Column(name = "Email", nullable = false, unique = true, length = 255)
    private String email;

    @JsonIgnore
    @Column(name = "MotDePasse", nullable = false, length = 60)
    private String motDePasse;

    @ManyToOne
    @JoinColumn(name = "adresse_id", nullable = false)
    private Adresse adresse;

    @OneToMany(mappedBy = "utilisateur", cascade = CascadeType.ALL, orphanRemoval = true)
    private Set<ReservationCovoiturage> reservations = new HashSet<>();

    @OneToMany(mappedBy = "utilisateur", cascade = CascadeType.ALL, orphanRemoval = true)
    private Set<Covoiturage> covoiturages = new HashSet<>();

    @OneToMany(mappedBy = "utilisateur")
    private List<Vehicule> vehicules = new ArrayList<>();

    @OneToMany(mappedBy = "utilisateur", cascade = CascadeType.ALL, orphanRemoval = true)
    private List<ReservationVehicule> reservationsVehicule = new ArrayList<>();

    @ElementCollection(fetch = FetchType.EAGER)
    @CollectionTable(name = "utilisateur_roles", joinColumns = @JoinColumn(name = "utilisateur_id"))
    @Column(name = "role")
    @Enumerated(EnumType.STRING)
    private Set<Role> roles = new HashSet<>();

    /**
     * Suppression logique : le compte reste en base pour garder l'historique,
     * mais les requêtes de son repository l'excluent. Pas de {@code @SQLRestriction} ici :
     * l'historique qui la référence (covoiturages, réservations) doit pouvoir la charger.
     */
    @Column(name = "est_supprime", nullable = false)
    @ColumnDefault("false")
    private boolean estSupprime = false;

    @Column(name = "date_suppression")
    private LocalDateTime dateSuppression;

    public Utilisateur() {}

    public boolean isEstSupprime() { return estSupprime; }
    public LocalDateTime getDateSuppression() { return dateSuppression; }

    /** Marque l'entité comme supprimée sans l'effacer de la base. */
    public void marquerSupprime() {
        this.estSupprime = true;
        this.dateSuppression = LocalDateTime.now();
    }

    @Override
    public Utilisateur getUtilisateur() { return this; }

    public Integer getId() { return id; }
    public void setId(Integer id) { this.id = id; }

    public String getPrenom() { return prenom; }
    public void setPrenom(String prenom) { this.prenom = prenom; }

    public String getNom() { return nom; }
    public void setNom(String nom) { this.nom = nom; }

    public String getEmail() { return email; }
    public void setEmail(String email) { this.email = email; }

    public String getMotDePasse() { return motDePasse; }
    public void setMotDePasse(String motDePasse) { this.motDePasse = motDePasse; }

    public Adresse getAdresse() { return adresse; }
    public void setAdresse(Adresse adresse) { this.adresse = adresse; }

    public Set<Role> getRoles() { return roles; }
    public void setRoles(Set<Role> roles) { this.roles = roles; }

    public List<Vehicule> getVehicules() { return vehicules; }
    public void setVehicules(List<Vehicule> vehicules) { this.vehicules = vehicules; }

    public List<ReservationVehicule> getReservationsVehicule() { return reservationsVehicule; }
    public void setReservationsVehicule(List<ReservationVehicule> reservationsVehicule) { this.reservationsVehicule = reservationsVehicule; }
}
