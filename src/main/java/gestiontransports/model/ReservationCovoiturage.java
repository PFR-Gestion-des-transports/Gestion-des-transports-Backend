package gestiontransports.model;

import org.hibernate.annotations.ColumnDefault;
import org.hibernate.annotations.SQLRestriction;

import java.time.LocalDateTime;

import gestiontransports.enums.StatutReservation;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Table;
import jakarta.persistence.GenerationType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.Id;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.EnumType;

/**
 * Entité de liaison représentant la réservation d'une place dans un covoiturage par un utilisateur passager.
 * Elle établit la relation many-to-many entre {@link Utilisateur} et {@link Covoiturage}.
 */
@Entity
@SQLRestriction("est_supprime = false")
@Table(name = "ReservationCovoiturage")
public class ReservationCovoiturage {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Integer id;

    @ManyToOne
    @JoinColumn(name = "covoiturage", nullable = false)
    private Covoiturage covoiturage;
    
    @ManyToOne
    @JoinColumn(name = "utilisateur", nullable = false)
    private Utilisateur utilisateur;

    @Enumerated(EnumType.STRING)
    @Column(name = "Statut", nullable = false, length = 50)
    private StatutReservation statut;

    /**
     * Suppression logique : la réservation reste en base pour garder l'historique,
     * mais n'apparaît plus dans aucune requête JPA ({@code @SQLRestriction}). Aucune entité ne la référence
     * en many-to-one, ce filtre global ne casse donc aucun chargement.
     */
    @Column(name = "est_supprime", nullable = false)
    @ColumnDefault("false")
    private boolean estSupprime = false;

    @Column(name = "date_suppression")
    private LocalDateTime dateSuppression;

    public ReservationCovoiturage() {}

    public boolean isEstSupprime() { return estSupprime; }
    public LocalDateTime getDateSuppression() { return dateSuppression; }

    /** Marque l'entité comme supprimée sans l'effacer de la base. */
    public void marquerSupprime() {
        this.estSupprime = true;
        this.dateSuppression = LocalDateTime.now();
    }

    public Integer getId() { return id; }
    public void setId(Integer id) { this.id = id; }

    public Covoiturage getCovoiturage() { return covoiturage; }
    public void setCovoiturage(Covoiturage covoiturage) { this.covoiturage = covoiturage; }

    public Utilisateur getUtilisateur() { return utilisateur; }
    public void setUtilisateur(Utilisateur utilisateur) { this.utilisateur = utilisateur; }

    public StatutReservation getStatut() { return statut; }
    public void setStatut(StatutReservation statut) { this.statut = statut; }

}
