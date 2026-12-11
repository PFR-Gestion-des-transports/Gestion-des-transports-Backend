package gestiontransports.service;

import gestiontransports.adapter.ReservationCovoiturageAdapter;
import gestiontransports.dto.reservation.AnnulerReservationCovoiturageDTO;
import gestiontransports.dto.reservation.CreerReservationCovoiturageDTO;
import gestiontransports.dto.reservation.ReservationCovoiturageDTO;
import gestiontransports.enums.Role;
import gestiontransports.enums.StatutCovoiturage;
import gestiontransports.enums.StatutReservation;
import gestiontransports.model.Covoiturage;
import gestiontransports.model.ReservationCovoiturage;
import gestiontransports.model.Utilisateur;
import gestiontransports.repository.CovoiturageRepository;
import gestiontransports.repository.ReservationCovoiturageRepository;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Objects;

/**
 * Service gérant les réservations de places dans les covoiturages.
 * Chaque opération vérifie que l'utilisateur connecté est le passager concerné
 * (ou un administrateur), et maintient le nombre de places restantes du covoiturage.
 */
@Service
public class ReservationCovoiturageService {

    private static final List<StatutReservation> STATUTS_ACTIFS =
            List.of(StatutReservation.PAS_COMMENCEE, StatutReservation.COMMENCEE);

    private final ReservationCovoiturageRepository reservationCovoiturageRepository;
    private final UtilisateurContextService utilisateurContextService;
    private final CovoiturageRepository covoiturageRepository;

    public ReservationCovoiturageService(ReservationCovoiturageRepository reservationCovoiturageRepository,
                                         UtilisateurContextService utilisateurContextService,
                                         CovoiturageRepository covoiturageRepository) {
        this.reservationCovoiturageRepository = reservationCovoiturageRepository;
        this.utilisateurContextService = utilisateurContextService;
        this.covoiturageRepository = covoiturageRepository;
    }

    /**
     * Retourne une réservation. Accessible au passager, au conducteur du covoiturage et à l'administrateur.
     *
     * @param id l'identifiant de la réservation
     * @return la réservation
     * @throws ResponseStatusException 404 si introuvable, 403 si l'utilisateur n'y a pas accès
     */
    public ReservationCovoiturageDTO findById(int id) {
        ReservationCovoiturage reservation = trouverReservation(id);
        Utilisateur courant = utilisateurContextService.getCurrentUser();
        boolean estConducteur = memeUtilisateur(reservation.getCovoiturage().getUtilisateur(), courant);
        if (!estAdmin(courant) && !memeUtilisateur(reservation.getUtilisateur(), courant) && !estConducteur) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Accès interdit");
        }
        return ReservationCovoiturageAdapter.toDTO(reservation);
    }

    /**
     * Retourne toutes les réservations pour un administrateur,
     * et uniquement les siennes pour un collaborateur.
     *
     * @return la liste des réservations visibles par l'utilisateur connecté
     */
    public List<ReservationCovoiturageDTO> findAll() {
        Utilisateur courant = utilisateurContextService.getCurrentUser();
        List<ReservationCovoiturage> reservations = estAdmin(courant)
                ? reservationCovoiturageRepository.findAll()
                : reservationCovoiturageRepository.findByUtilisateur(courant);
        return reservations.stream().map(ReservationCovoiturageAdapter::toDTO).toList();
    }

    /**
     * Retourne les réservations de covoiturage de l'utilisateur connecté.
     *
     * @return la liste de ses réservations
     */
    public List<ReservationCovoiturageDTO> findMesReservations() {
        Utilisateur courant = utilisateurContextService.getCurrentUser();
        return reservationCovoiturageRepository.findByUtilisateur(courant).stream()
                .map(ReservationCovoiturageAdapter::toDTO)
                .toList();
    }

    /**
     * Réserve une place dans un covoiturage pour l'utilisateur connecté.
     *
     * @param request la demande contenant l'identifiant du covoiturage
     * @return la réservation créée
     * @throws ResponseStatusException 404 si le covoiturage est introuvable,
     *                                 409 s'il est complet ou déjà réservé par l'utilisateur,
     *                                 400 s'il n'est plus réservable ou si l'utilisateur en est le conducteur
     */
    @Transactional
    public ReservationCovoiturageDTO create(CreerReservationCovoiturageDTO request) {
        Utilisateur utilisateur = utilisateurContextService.getCurrentUser();
        // Verrou sur le covoiturage : deux réservations simultanées (même un double clic) passent
        // l'une après l'autre, la seconde voit donc la première.
        Covoiturage covoiturage = covoiturageRepository.findByIdPourMiseAJour(request.getCovoiturageId())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Covoiturage introuvable"));

        if (covoiturage.getStatut() != StatutCovoiturage.PAS_COMMENCER
                || !covoiturage.getDateHeureDebut().isAfter(LocalDateTime.now())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "Réservation impossible : le covoiturage est commencé, terminé ou annulé");
        }
        if (memeUtilisateur(covoiturage.getUtilisateur(), utilisateur)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "Réservation impossible : vous êtes le conducteur de ce covoiturage");
        }
        if (reservationCovoiturageRepository.existsByCovoiturageAndUtilisateurAndStatutIn(
                covoiturage, utilisateur, STATUTS_ACTIFS)) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "Vous avez déjà une réservation sur ce covoiturage");
        }
        // Décrément atomique en base (M11) : si deux réservations visent la dernière place, une seule passe.
        if (covoiturageRepository.prendrePlace(covoiturage.getId()) == 0) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Réservation impossible : le covoiturage est complet");
        }

        ReservationCovoiturage reservation = new ReservationCovoiturage();
        reservation.setCovoiturage(relireCovoiturage(covoiturage.getId()));
        reservation.setUtilisateur(utilisateur);
        reservation.setStatut(StatutReservation.PAS_COMMENCEE);
        return ReservationCovoiturageAdapter.toDTO(reservationCovoiturageRepository.save(reservation));
    }

    /**
     * Annule une réservation et rend la place au covoiturage.
     * Seule une réservation non commencée peut être annulée (pas une réservation en cours, terminée ou déjà annulée).
     *
     * @param request la demande contenant l'identifiant de la réservation
     * @return la réservation annulée
     * @throws ResponseStatusException 404 si introuvable, 403 si ce n'est pas la réservation de l'utilisateur,
     *                                 400 si elle n'est plus active
     */
    @Transactional
    public ReservationCovoiturageDTO annuler(AnnulerReservationCovoiturageDTO request) {
        ReservationCovoiturage reservation = trouverReservation(request.getReservationId());
        verifierPassagerOuAdmin(reservation);

        if (reservation.getStatut() != StatutReservation.PAS_COMMENCEE) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "Seule une réservation non commencée peut être annulée");
        }

        reservation.setStatut(StatutReservation.ANNULEE);
        rendrePlace(reservation);
        return ReservationCovoiturageAdapter.toDTO(reservationCovoiturageRepository.save(reservation));
    }

    /**
     * Supprime une réservation par suppression logique (elle reste en base pour l'historique).
     * Une réservation encore active est d'abord annulée et sa place rendue ; une réservation déjà annulée
     * ne rend pas sa place une deuxième fois.
     *
     * @param id l'identifiant de la réservation
     * @throws ResponseStatusException 404 si introuvable, 403 si ce n'est pas la réservation de l'utilisateur,
     *                                 400 si le trajet est en cours
     */
    @Transactional
    public void delete(int id) {
        ReservationCovoiturage reservation = trouverReservation(id);
        verifierPassagerOuAdmin(reservation);

        if (reservation.getStatut() == StatutReservation.COMMENCEE) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Impossible de supprimer une réservation en cours");
        }
        if (estActive(reservation)) {
            reservation.setStatut(StatutReservation.ANNULEE);
            rendrePlace(reservation);
        }
        reservation.marquerSupprime();
        reservationCovoiturageRepository.save(reservation);
    }

    private ReservationCovoiturage trouverReservation(int id) {
        return reservationCovoiturageRepository.findById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Réservation de covoiturage introuvable"));
    }

    private void verifierPassagerOuAdmin(ReservationCovoiturage reservation) {
        Utilisateur courant = utilisateurContextService.getCurrentUser();
        if (!estAdmin(courant) && !memeUtilisateur(reservation.getUtilisateur(), courant)) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Accès interdit");
        }
    }

    /**
     * Rend la place de la réservation à son covoiturage par une mise à jour atomique en base,
     * puis rattache à la réservation le covoiturage relu (la mise à jour vide le contexte de persistance).
     */
    private void rendrePlace(ReservationCovoiturage reservation) {
        Integer covoiturageId = reservation.getCovoiturage().getId();
        covoiturageRepository.rendrePlace(covoiturageId);
        reservation.setCovoiturage(relireCovoiturage(covoiturageId));
    }

    private Covoiturage relireCovoiturage(Integer id) {
        return covoiturageRepository.findById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Covoiturage introuvable"));
    }

    private static boolean estActive(ReservationCovoiturage reservation) {
        return reservation.getStatut() == StatutReservation.PAS_COMMENCEE
                || reservation.getStatut() == StatutReservation.COMMENCEE;
    }

    private static boolean estAdmin(Utilisateur utilisateur) {
        return utilisateur.getRoles() != null && utilisateur.getRoles().contains(Role.ADMINISTRATEUR);
    }

    private static boolean memeUtilisateur(Utilisateur a, Utilisateur b) {
        return a != null && b != null && Objects.equals(a.getId(), b.getId());
    }
}
