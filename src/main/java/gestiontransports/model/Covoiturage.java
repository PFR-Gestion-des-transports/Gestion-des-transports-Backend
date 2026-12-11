package gestiontransports.model;

import org.hibernate.annotations.ColumnDefault;
import java.util.HashSet;
import java.util.Set;

import gestiontransports.enums.StatutCovoiturage;
import gestiontransports.interfaces.OwnedByUtilisateur;
import java.time.LocalDateTime;
import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.OneToMany;
import jakarta.persistence.Table;

/**
 * Entité représentant un trajet de covoiturage d'entreprise, avec ses adresses de départ et
 * d'arrivée, ses places disponibles, sa date de départ, le conducteur et le véhicule utilisé.
 * Un covoiturage peut avoir plusieurs réservations et évolue à travers différents statuts
 * (ex. : OUVERT, EN_COURS, TERMINE, ANNULE).
 */
@Entity
@Table(name = "Covoiturage")
public class Covoiturage implements OwnedByUtilisateur {

    /** Durée appliquée aux covoiturages créés avant l'ajout du champ {@code dureeMinutes}. */
    public static final int DUREE_PAR_DEFAUT_MINUTES = 120;

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Integer id;

    @Column(name = "nbrPlaceInitial", nullable = false, length = 100)
    private Integer nbrPlaceInitial;

    @Column(name = "nbrPlaceRestante", nullable = false, length = 150)
    private Integer nbrPlaceRestante;

    @Column(name = "dateHeureDebut", nullable = false, length = 10)
    private LocalDateTime dateHeureDebut;

    /** Durée estimée du trajet en minutes. Nullable en base pour les covoiturages créés avant ce champ. */
    @Column(name = "dureeMinutes")
    private Integer dureeMinutes;

    @ManyToOne
    @JoinColumn(name = "adresseDepart", nullable = false)
    private Adresse adresseDepart;

    @ManyToOne
    @JoinColumn(name = "adresseArrivee", nullable = false)
    private Adresse adresseArrivee;

    @OneToMany(mappedBy = "covoiturage", cascade = CascadeType.ALL, orphanRemoval = true)
    private Set<ReservationCovoiturage> reservations = new HashSet<>();

    @ManyToOne
    @JoinColumn(name = "utilisateur", nullable = false)
    private Utilisateur utilisateur;

    @Enumerated(EnumType.STRING)
    @Column(name = "Statut", nullable = false, length = 50)
    private StatutCovoiturage statut;

    @ManyToOne
    @JoinColumn(name = "vehicule", nullable = false)
    private Vehicule vehicule;



    /**
     * Suppression logique : le covoiturage reste en base pour garder l'historique,
     * mais les requêtes de son repository l'excluent. Pas de {@code @SQLRestriction} ici :
     * l'historique qui la référence (covoiturages, réservations) doit pouvoir la charger.
     */
    @Column(name = "est_supprime", nullable = false)
    @ColumnDefault("false")
    private boolean estSupprime = false;

    @Column(name = "date_suppression")
    private LocalDateTime dateSuppression;

    public Covoiturage() {}

    public boolean isEstSupprime() { return estSupprime; }
    public LocalDateTime getDateSuppression() { return dateSuppression; }

    /** Marque l'entité comme supprimée sans l'effacer de la base. */
    public void marquerSupprime() {
        this.estSupprime = true;
        this.dateSuppression = LocalDateTime.now();
    }

    public Integer getId() { return id; }
    public void setId(Integer id) { this.id = id; }

    public Integer getNbrPlaceInitial() { return nbrPlaceInitial; }
    public void setNbrPlaceInitial(Integer nbrPlaceInitial) { this.nbrPlaceInitial = nbrPlaceInitial; }

    public Integer getNbrPlaceRestante() { return nbrPlaceRestante; }
    public void setNbrPlaceRestante(Integer nbrPlaceRestante) { this.nbrPlaceRestante = nbrPlaceRestante; }

    public LocalDateTime getDateHeureDebut() { return dateHeureDebut; }
    public void setDateHeureDebut(LocalDateTime dateHeureDebut) { this.dateHeureDebut = dateHeureDebut; }

    public Integer getDureeMinutes() { return dureeMinutes; }
    public void setDureeMinutes(Integer dureeMinutes) { this.dureeMinutes = dureeMinutes; }

    /**
     * Retourne l'heure d'arrivée estimée : départ + durée, ou départ + 2 heures
     * pour les anciens covoiturages sans durée renseignée.
     *
     * @return la date et l'heure d'arrivée estimées
     */
    public LocalDateTime getDateHeureFinEstimee() {
        int duree = dureeMinutes != null ? dureeMinutes : DUREE_PAR_DEFAUT_MINUTES;
        return dateHeureDebut.plusMinutes(duree);
    }

    public Adresse getAdresseDepart() { return adresseDepart; }
    public void setAdresseDepart(Adresse adresseDepart) { this.adresseDepart = adresseDepart; }

    public Adresse getAdresseArrivee() { return adresseArrivee; }
    public void setAdresseArrivee(Adresse adresseArrivee) { this.adresseArrivee = adresseArrivee; }

    public Set<ReservationCovoiturage> getReservations() { return reservations; }
    public void setReservations(Set<ReservationCovoiturage> reservations) { this.reservations = reservations; } 

    @Override
    public Utilisateur getUtilisateur() { return utilisateur; }
    public void setUtilisateur(Utilisateur utilisateur) { this.utilisateur = utilisateur; }

    public StatutCovoiturage getStatut() { return statut; }
    public void setStatut(StatutCovoiturage statut) { this.statut = statut; }

    public Vehicule getVehicule() { return vehicule; }
    public void setVehicule(Vehicule vehicule) { this.vehicule = vehicule; }
}
