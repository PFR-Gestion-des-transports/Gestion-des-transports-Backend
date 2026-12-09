package gestiontransports.service;

import gestiontransports.adapter.AdresseAdapter;
import gestiontransports.adapter.UtilisateurAdapter;
import gestiontransports.dto.utilisateur.ModifierMotDePasseRequestDTO;
import gestiontransports.dto.utilisateur.ModifierRolesRequestDTO;
import gestiontransports.dto.utilisateur.ModifierUtilisateurRequestDTO;
import gestiontransports.dto.utilisateur.UtilisateurDTO;
import gestiontransports.model.Adresse;
import gestiontransports.model.Utilisateur;
import gestiontransports.repository.AdresseRepository;
import gestiontransports.aop.RequiresAdminOrSelf;
import gestiontransports.repository.UtilisateurRepository;
import gestiontransports.repository.VehiculeRepository;
import gestiontransports.repository.CovoiturageRepository;
import gestiontransports.repository.ReservationCovoiturageRepository;
import gestiontransports.repository.ReservationVehiculeRepository;
import gestiontransports.model.ReservationVehicule;
import gestiontransports.model.Covoiturage;
import gestiontransports.model.ReservationCovoiturage;
import gestiontransports.enums.Role;
import gestiontransports.enums.StatutCovoiturage;
import gestiontransports.enums.StatutReservation;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * Service gérant les opérations CRUD sur les comptes utilisateurs.
 * L'accès aux données d'un utilisateur est restreint à l'utilisateur lui-même ou à un administrateur,
 * conformément à la politique d'autorisation {@code isUserAuthorizedAdminAndSelf}.
 */
@Service
public class UtilisateurService {

    private final UtilisateurRepository utilisateurRepository;
    private final AdresseRepository adresseRepository;
    private final UtilisateurContextService utilisateurContextService;
    private final VehiculeRepository vehiculeRepository;
    private final CovoiturageRepository covoiturageRepository;
    private final ReservationCovoiturageRepository reservationCovoiturageRepository;
    private final ReservationVehiculeRepository reservationVehiculeRepository;
    private final PasswordEncoder passwordEncoder;

    public UtilisateurService(UtilisateurRepository utilisateurRepository,
                              AdresseRepository adresseRepository,
                              UtilisateurContextService utilisateurContextService,
                              VehiculeRepository vehiculeRepository,
                              CovoiturageRepository covoiturageRepository,
                              ReservationCovoiturageRepository reservationCovoiturageRepository,
                              ReservationVehiculeRepository reservationVehiculeRepository,
                              PasswordEncoder passwordEncoder) {
        this.utilisateurRepository = utilisateurRepository;
        this.adresseRepository = adresseRepository;
        this.utilisateurContextService = utilisateurContextService;
        this.vehiculeRepository = vehiculeRepository;
        this.covoiturageRepository = covoiturageRepository;
        this.reservationCovoiturageRepository = reservationCovoiturageRepository;
        this.reservationVehiculeRepository = reservationVehiculeRepository;
        this.passwordEncoder = passwordEncoder;
    }

    /**
     * Retourne la liste complète de tous les utilisateurs enregistrés dans le système.
     * Accessible uniquement aux administrateurs.
     *
     * @return la liste de tous les utilisateurs sous forme de DTOs
     */
    public List<UtilisateurDTO> findAll() {
        return utilisateurRepository.findAll()
                .stream()
                .map(UtilisateurAdapter::toDTO)
                .toList();
    }

    /**
     * Retourne le profil de l'utilisateur connecté.
     *
     * @return le profil de l'utilisateur authentifié
     */
    public UtilisateurDTO findMe() {
        return UtilisateurAdapter.toDTO(utilisateurContextService.getCurrentUser());
    }

    /**
     * Retourne le profil d'un utilisateur identifié par son identifiant.
     * L'accès est autorisé uniquement si l'appelant est administrateur ou s'il consulte son propre profil.
     *
     * @param id l'identifiant de l'utilisateur recherché
     * @return le DTO de l'utilisateur trouvé
     * @throws org.springframework.web.server.ResponseStatusException 404 si l'utilisateur n'existe pas,
     *         403 si l'appelant n'est pas autorisé à consulter ce profil
     */
    @RequiresAdminOrSelf
    public UtilisateurDTO findById(int id) {
        Utilisateur utilisateur = utilisateurRepository.findById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Utilisateur introuvable"));
        return UtilisateurAdapter.toDTO(utilisateur);
    }

    /**
     * Met à jour le profil d'un utilisateur (prénom, nom et adresse).
     * L'adresse est réutilisée si elle existe déjà en base, sinon elle est créée à la volée.
     * L'accès est autorisé uniquement si l'appelant est administrateur ou s'il modifie son propre profil.
     *
     * @param id      l'identifiant de l'utilisateur à modifier
     * @param request les nouvelles données du profil (prénom, nom, adresse)
     * @return le DTO mis à jour de l'utilisateur
     * @throws org.springframework.web.server.ResponseStatusException 404 si l'utilisateur n'existe pas,
     *         403 si l'appelant n'est pas autorisé à modifier ce profil
     */
    @RequiresAdminOrSelf
    @Transactional
    public UtilisateurDTO update(int id, ModifierUtilisateurRequestDTO request) {
        Utilisateur utilisateur = utilisateurRepository.findById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Utilisateur introuvable"));

        utilisateur.setPrenom(request.getPrenom());
        utilisateur.setNom(request.getNom());

        Adresse adresse = adresseRepository
                .findByVilleAndRueAndNumeroRue(
                        request.getAdresse().getVille(),
                        request.getAdresse().getRue(),
                        request.getAdresse().getNumeroRue())
                .orElseGet(() -> {
                    Adresse nouvelleAdresse = AdresseAdapter.toModel(request.getAdresse());
                    return adresseRepository.save(nouvelleAdresse);
                });
        utilisateur.setAdresse(adresse);

        return UtilisateurAdapter.toDTO(utilisateurRepository.save(utilisateur));
    }

    /**
     * Change le mot de passe de l'utilisateur connecté, après vérification de son mot de passe actuel.
     * La session en cours reste ouverte : le token JWT ne dépend pas du mot de passe.
     *
     * @param request le mot de passe actuel et le nouveau (8 à 72 caractères, vérifié par le contrôleur)
     * @throws ResponseStatusException 400 si le mot de passe actuel est incorrect
     */
    @Transactional
    public void changerMotDePasse(ModifierMotDePasseRequestDTO request) {
        Utilisateur utilisateur = utilisateurContextService.getCurrentUser();
        if (!passwordEncoder.matches(request.getMotDePasseActuel(), utilisateur.getMotDePasse())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Le mot de passe actuel est incorrect");
        }
        utilisateur.setMotDePasse(passwordEncoder.encode(request.getNouveauMotDePasse()));
        utilisateurRepository.save(utilisateur);
    }

    /**
     * Nomme ou retire un administrateur. Le rôle COLLABORATEUR est toujours conservé.
     * Un administrateur ne peut pas retirer ses propres droits, pour que l'application garde au moins
     * un administrateur. Réservé à l'administrateur (voir le contrôleur). Le changement s'applique dès
     * la requête suivante de la personne : les rôles sont relus en base à chaque requête.
     *
     * @param id      l'identifiant de l'utilisateur
     * @param request {@code estAdministrateur} : le rôle à donner ou à retirer
     * @return le DTO mis à jour de l'utilisateur
     * @throws ResponseStatusException 404 si l'utilisateur n'existe pas,
     *         409 si l'administrateur connecté tente de retirer ses propres droits
     */
    @Transactional
    public UtilisateurDTO modifierRoles(int id, ModifierRolesRequestDTO request) {
        Utilisateur utilisateur = utilisateurRepository.findById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Utilisateur introuvable"));
        boolean estAdministrateur = request.getEstAdministrateur();

        if (!estAdministrateur && utilisateur.getId().equals(utilisateurContextService.getCurrentUser().getId())) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Vous ne pouvez pas retirer vos propres droits d'administrateur");
        }

        Set<Role> roles = new HashSet<>(Set.of(Role.COLLABORATEUR));
        if (estAdministrateur) {
            roles.add(Role.ADMINISTRATEUR);
        }
        utilisateur.setRoles(roles);
        return UtilisateurAdapter.toDTO(utilisateurRepository.save(utilisateur));
    }

    /**
     * Supprime le compte d'un utilisateur par suppression logique : il reste en base (historique des trajets
     * et réservations), mais ne peut plus se connecter et n'apparaît plus dans l'application.
     * Ses réservations non commencées (covoiturages et véhicules de service) sont annulées
     * et les places sont rendues aux conducteurs.
     * L'accès est autorisé uniquement si l'appelant est administrateur ou s'il supprime son propre compte.
     *
     * @param id l'identifiant de l'utilisateur à supprimer
     * @throws org.springframework.web.server.ResponseStatusException 404 si l'utilisateur n'existe pas,
     *         403 si l'appelant n'est pas autorisé à supprimer ce compte,
     *         409 s'il possède encore des véhicules ou des covoiturages non terminés
     */
    @RequiresAdminOrSelf
    @Transactional
    public void deleteById(int id) {
        Utilisateur utilisateur = utilisateurRepository.findById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Utilisateur introuvable"));

        if (vehiculeRepository.existsByUtilisateur(utilisateur)) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "Impossible de supprimer un utilisateur qui possède des véhicules : supprimez-les d'abord");
        }
        if (covoiturageRepository.existsByUtilisateurAndStatutIn(utilisateur,
                List.of(StatutCovoiturage.PAS_COMMENCER, StatutCovoiturage.EN_COURS))) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "Impossible de supprimer un utilisateur qui a des covoiturages à venir ou en cours : annulez-les d'abord");
        }

        for (ReservationCovoiturage reservation : reservationCovoiturageRepository.findByUtilisateurAndStatutIn(
                utilisateur, List.of(StatutReservation.PAS_COMMENCEE))) {
            reservation.setStatut(StatutReservation.ANNULEE);
            Covoiturage covoiturage = reservation.getCovoiturage();
            covoiturage.setNbrPlaceRestante(Math.min(covoiturage.getNbrPlaceRestante() + 1, covoiturage.getNbrPlaceInitial()));
        }
        for (ReservationVehicule reservation : reservationVehiculeRepository.findByUtilisateurAndStatutReservationIn(
                utilisateur, List.of(StatutReservation.PAS_COMMENCEE))) {
            reservation.setStatutReservation(StatutReservation.ANNULEE);
        }

        utilisateur.marquerSupprime();
        utilisateurRepository.save(utilisateur);
    }
}
