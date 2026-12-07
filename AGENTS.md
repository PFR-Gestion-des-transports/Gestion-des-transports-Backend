# Règles de développement du back (humains et agents IA)

Ce fichier s'impose à tout agent IA (Claude Code, Codex, Cursor, Copilot…) et à tout développeur
qui travaille sur ce dépôt. Lis-le en entier avant de modifier le code. En cas de doute sur une
règle métier ou sur un choix qui sort de ces règles, **pose la question avant de coder**.

## 1. Avant de commencer

- Lis `README.md` (démarrage, variables d'environnement) et ce fichier.
- Pars toujours d'un `develop` à jour, sur une nouvelle branche (voir § 9).
- Une tâche = une branche = une PR, sur un seul sujet. Seule exception : les corrections
  « au passage » de la § 11, limitées et signalées dans la PR. Pas de reformatage massif,
  pas de renommage opportuniste.

## 2. Stack figée

- Java 21, Spring Boot 3.3.5 (web, data-jpa, validation, security, aop), MySQL, JWT avec
  jjwt 0.12.6, springdoc-openapi (Swagger), tests JUnit 5 + Mockito + H2. Build Maven.
- Pas de montée de version de Spring Boot ou de Java, pas de nouvelle dépendance (Lombok,
  MapStruct, Flyway…) sans accord explicite de l'équipe dans la PR.
- Le déploiement se fait sur Render via le `Dockerfile`, en heure de Paris (`TZ=Europe/Paris`).

## 3. Architecture

Architecture en couches, un package par couche, sous `src/main/java/gestiontransports/` :

```
controller/   routes REST : reçoit les DTO, appelle un service, renvoie une ResponseEntity
service/      logique métier, règles, transactions, droits fins
repository/   interfaces Spring Data JPA (requêtes dérivées ou @Query)
model/        entités JPA
dto/<domaine>/  DTO d'entrée (…RequestDTO, Creer…, Modifier…) et de sortie (…DTO)
adapter/      conversion entité -> DTO (méthodes statiques toDTO)
enums/        énumérations métier
exception/    GlobalExceptionHandler : traduit toute exception en ErreurDTO
security/     JWT, filtre, SecurityConfig, SecurityUtils
aop/          @RequiresAdminOrSelf et son aspect
config/       Swagger, AdminInitializer
interfaces/   OwnedByUtilisateur (entités qui ont un propriétaire)
```

- **Un contrôleur ne contient aucune logique** : pas de repository injecté, pas de règle
  métier, pas de conversion. Il valide l'entrée (`@Valid`) et délègue à un service.
- **Les entités ne sortent jamais de l'API.** Tout ce qui est renvoyé est un DTO, construit
  par un adapter. Tout ce qui est reçu est un DTO d'entrée, jamais une entité.
- Un repository n'est injecté que dans un service (ou l'aspect de sécurité).
- Injection par constructeur avec des champs `private final`, jamais `@Autowired` sur un champ.
- L'utilisateur connecté se récupère avec `UtilisateurContextService.getCurrentUser()`
  ou `SecurityUtils`, pas en recopiant `findByEmail(...).orElseThrow()`.

## 4. API REST et contrat avec le front

- Le front (`Gestion-des-transports-Frontend`) dépend des routes, des noms de champs et des
  valeurs d'enums. **Toute modification du contrat** (route, méthode HTTP, champ de DTO, enum,
  code de retour) se signale dans la PR, avec la liste de ce que le front doit changer.
  Ne casse jamais une route existante en silence.
- Nouvelles routes : noms au pluriel, en kebab-case, ressource dans le chemin
  (`GET /vehicules`, `POST /vehicules`, `GET /vehicules/{id}`, `PATCH /vehicules/{id}/statut`).
  Pas de verbe dans l'URL (`/findall`, `/create`) : la méthode HTTP le dit déjà.
  Une action métier qui n'est pas une modification simple passe par
  `PATCH /<ressource>/{id}/<action>` (`/annuler`). L'identifiant est dans le chemin, pas dans le body.
- Codes de retour : 200 lecture et modification, 201 création, 204 suppression,
  400 entrée invalide, 401 non connecté, 403 interdit, 404 introuvable, 409 conflit avec une
  règle métier ou une donnée existante.
- Dates : `LocalDateTime` sans fuseau, au format ISO (`"2026-12-15T08:30:00"`), en heure de Paris.
- Chaque route est documentée par sa Javadoc (rôle, droits, codes d'erreur notables) ;
  Swagger (`/swagger-ui.html`) doit rester à jour.

## 5. Code Java : rigueur attendue

### 5.1 Pas de duplication

- **Cherche avant de créer.** Avant une nouvelle méthode utilitaire, un DTO, une requête ou un
  message d'erreur, regarde dans `service/`, `adapter/`, `repository/` et `security/` si
  l'équivalent existe. Réutilise-le ou étends-le, ne le recopie pas.
- **Deuxième usage = factorisation**, dans la même PR : un bloc qui sert à deux endroits part
  dans une méthode partagée ou un service dédié (ex. la recherche ou création d'adresse, § 12).
- Pas de code mort : ni code commenté, ni import, méthode, paramètre ou requête inutilisés.
- Pas de valeurs magiques répétées : constantes nommées (`private static final`).

### 5.2 Gestion des erreurs

- Une erreur attendue se lève dans le service avec
  `throw new ResponseStatusException(HttpStatus.XXX, "message en français")`.
  Le message est **lisible par l'utilisateur final** : le front l'affiche tel quel.
- Toutes les erreurs sortent en `ErreurDTO { status, message }` via `GlobalExceptionHandler`.
  Pour un nouveau type d'exception technique, ajoute un handler là plutôt qu'un `try/catch`
  dans un contrôleur.
- Jamais de 500 pour une entrée invalide : valide avec Bean Validation (§ 5.3) ou lève un 400.
- Pas de `catch` vide, pas de `e.printStackTrace()`, pas de `System.out` : un `Logger` SLF4J
  quand il faut tracer. Pas d'exception générique (`RuntimeException`, `orElseThrow()` sans
  argument) : un statut HTTP et un message explicites.
- Ne révèle jamais d'information sensible dans un message (existence d'un compte, détail SQL,
  trace Java).

### 5.3 Validation des entrées

- Tout `@RequestBody` est annoté `@Valid`.
- Chaque champ d'un DTO d'entrée porte ses contraintes (`@NotNull`, `@NotBlank`, `@Size`,
  `@Min`, `@Email`…), **alignées sur les colonnes** de l'entité (`length` de `@Column`) pour
  qu'une valeur trop longue donne un 400 et pas un 500.
- Identifiants reçus en `Integer` avec `@NotNull` (un `int` absent vaut 0 sans erreur).
- Les règles qui croisent plusieurs champs (date de fin après la date de début, 24 h avant le
  départ…) se vérifient dans le service, avec un 400 ou 409 et un message clair.

### 5.4 Persistance et transactions

- `@Transactional` sur toute méthode de service qui écrit plusieurs fois ou lit puis écrit.
- **Suppression logique** : `Utilisateur`, `Vehicule`, `Covoiturage` et `ReservationCovoiturage`
  ne sont jamais supprimés physiquement (`est_supprime` + `date_suppression`). Les requêtes des
  repositories de `Utilisateur`, `Vehicule` et `Covoiturage` filtrent explicitement les éléments
  supprimés : toute nouvelle requête doit le faire aussi. Ne mets pas `@SQLRestriction` sur une
  entité référencée en `@ManyToOne` : cela casse le chargement de l'historique.
- Les dates « maintenant » viennent de `LocalDateTime.now()`, le serveur étant en heure de Paris.
- `ddl-auto=update` : un champ ajouté à une entité modifie la base partagée. Signale-le dans la PR.

### 5.5 Sécurité

- Toute route est authentifiée par défaut (`SecurityConfig`). Une route publique s'ajoute
  explicitement et se justifie dans la PR.
- Droits : `@PreAuthorize("hasRole('ADMIN')")` pour l'administration,
  `@RequiresAdminOrSelf(entity = ...)` pour « admin ou propriétaire ». Une nouvelle entité qui
  a un propriétaire implémente `OwnedByUtilisateur`.
- Les DTO renvoyés aux **autres** utilisateurs n'exposent ni email, ni adresse, ni rôle
  (voir `ConducteurDTO`). Le mot de passe n'est jamais renvoyé.
- Aucun secret dans le code ni dans les docs : base, JWT, compte admin et CORS passent par
  des variables d'environnement (`README.md`).

## 6. Nommage et style

- Langue : **français** pour le métier, les méthodes, les variables, la Javadoc, les messages
  d'erreur et de commit (`covoiturage`, `reserver()`, `estVehiculeService`). Termes techniques
  Spring en anglais (`Controller`, `Service`, `Repository`, `DTO`).
- Classes en PascalCase avec suffixe de couche : `VehiculeController`, `VehiculeService`,
  `VehiculeRepository`, `VehiculeAdapter`, `CreerVehiculeRequestDTO`, `VehiculeDTO`.
  Booléens en `estXxx`, constantes en `MAJUSCULES_AVEC_TIRETS`.
- Indentation de 4 espaces, pas de tabulation, lignes de 150 caractères au plus, pas d'import
  avec `*`, accolades même pour une seule instruction.
- Javadoc en français sur chaque classe et méthode publique : rôle, paramètres, retour,
  erreurs (`@throws ResponseStatusException 404 si ...`).
- **Checkstyle** (`config/checkstyle/checkstyle.xml`) et **SpotBugs** tournent à chaque
  `mvn verify`. Ils ne bloquent pas encore le build, mais une PR ne doit **ajouter aucun**
  avertissement, et corrige ceux des fichiers qu'elle touche (§ 11).

## 7. Tests

- Tests unitaires de service avec Mockito (`@ExtendWith(MockitoExtension.class)`), tests de
  contrôleur avec `@WebMvcTest` (droits, validation, codes HTTP), tests de requêtes avec
  `@DataJpaTest` (H2).
- Nom des tests : `methode_ShouldResultat_WhenCondition`.
- Toute règle métier, route ou règle de droits ajoutée ou modifiée a son test. Un bug corrigé
  = un test qui l'aurait détecté.
- Les `@SpringBootTest` démarrent sur la base MySQL partagée : n'en ajoute pas sans raison,
  préfère `@WebMvcTest` ou `@DataJpaTest`. Un test ne dépend jamais de données déjà en base.

## 8. Avant d'ouvrir une PR

```bash
mvn verify
```

Cette commande compile, lance les tests, JaCoCo, Checkstyle et SpotBugs (la CI la relance sur
chaque PR). Elle demande les variables `SPRING_DATASOURCE_URL`, `SPRING_DATASOURCE_USERNAME`,
`SPRING_DATASOURCE_PASSWORD` et `JWT_SECRET`. Vérifie aussi les routes modifiées dans Swagger
(`http://localhost:8080/swagger-ui.html`).

## 9. Git

- Ne pousse jamais directement sur `develop` ni sur `main`. Passe par une PR vers `develop`,
  relue par un autre membre. `main` ne reçoit que `develop`, par une PR de fusion.
- Branches : `feature/<sujet>`, `fix/<sujet>`, `docs/<sujet>`, `chore/<sujet>`
  (ex. `feature/recherche-covoiturages`). Le numéro Jira est le bienvenu : `feature/KAN-40-recherche`.
- Commits en français, à l'impératif ou au présent, un sujet par commit :
  `Ajoute la recherche de covoiturages`, `Corrige le 500 sur un nom trop long`.
- PR fusionnées en squash. La description suit le modèle `.github/pull_request_template.md`.
- Ne committe ni `target/`, ni `.env`, ni fichier d'IDE. Pas de `push --force` sur une branche
  partagée.

## 10. Spécifique aux agents IA

- Fais le plus petit changement qui répond à la demande, plus les corrections « au passage »
  autorisées par la § 11, et rien d'autre.
- Avant d'écrire une classe ou une méthode, liste ce qui existe déjà (§ 5.1) et dis dans la PR
  ce que tu as réutilisé ou factorisé.
- Ne supprime pas, ne désactive pas (`@Disabled`) et n'affaiblis pas un test pour faire passer
  la CI.
- N'invente pas de règle métier : vérifie dans le code et les tests, ou demande. Les décisions
  déjà prises sont dans le code et la Javadoc ; ne les remets pas en cause sans le signaler.
- Ne modifie jamais le contrat de l'API (§ 4) sans le dire explicitement dans la PR.
- Si une règle de ce fichier t'empêche de faire ce qui est demandé, dis-le au lieu de la contourner.
- Si tu introduis une nouvelle convention validée par l'équipe, mets ce fichier à jour dans la
  même PR. Quand tu corriges un point de la § 12, retire-le de la liste dans la même PR.

## 11. Corriger au passage (règle du boy scout)

Laisse le code plus propre que tu ne l'as trouvé. Quand tu travailles sur un fichier ou une
méthode et que tu y rencontres un défaut (gestion d'erreur, validation, style, duplication,
code mort, Javadoc fausse, point de la § 12) :

- **Corrige-le dans la même PR** s'il est dans la zone que tu modifies déjà (même fichier ou
  même méthode appelée), si le correctif reste petit (quelques dizaines de lignes) et s'il ne
  change pas le contrat de l'API ni une règle métier.
- Ajoute un test si le correctif change un comportement (ex. un 500 qui devient un 400).
- Liste chaque correction dans la section « Corrigé au passage » de la PR, à part du sujet
  principal, pour que le relecteur la voie.
- Si le correctif change le contrat de l'API (route, champ, enum, code HTTP attendu par le
  front) ou une règle métier, ou s'il est trop gros : **ne le fais pas en silence**. Signale-le
  dans la PR (section « Repéré, non corrigé ») ou demande, pour qu'il ait sa propre PR,
  coordonnée avec le front.
- Ne pars pas à la chasse dans des fichiers sans rapport avec ta tâche.

## 12. Points connus à corriger

Liste tenue à jour : retire un point quand il est corrigé. Les points marqués **[contrat]**
changent l'API vue par le front : ils demandent une PR dédiée et une PR front en parallèle,
pas une correction au passage.

### Gestion des erreurs et validation

- `ReservationCovoiturageController` : `create` et `annuler` reçoivent leur body sans `@Valid`,
  et `CreerReservationCovoiturageDTO` / `AnnulerReservationCovoiturageDTO` ont des `int` sans
  contrainte (absent = 0, ce qui donne un 404 trompeur). Correctif : `Integer` + `@NotNull`,
  `@Valid` sur le body.
- DTO d'entrée sans `@Size` : un texte plus long que la colonne (`Marque` 50, `Modele` 50,
  `Immatriculation` 20, `NumeroRue` 10, `Nom` et `Prenom` 50…) donne un 500 au lieu d'un 400.
  Correctif : `@Size(max = ...)` aligné sur `@Column(length = ...)`.
- `CreerCompteRequestDTO.motDePasse` : pas de longueur minimale. Correctif : `@Size(min = 8)`
  (valeur à confirmer avec l'équipe) et même règle à la modification du profil.
- Les annotations `@NotBlank` / `@PositiveOrZero` placées avant la Javadoc du champ
  (ex. `CreerVehiculeRequestDTO.urlPhoto`) : mettre la Javadoc au-dessus des annotations.

### Sécurité et données

- **[contrat]** M10, données personnelles exposées : `ReservationVehiculeDTO.utilisateur` et
  `ReservationCovoiturageDTO.utilisateur` sont des `UtilisateurDTO` complets (email, adresse,
  rôles), visibles par d'autres utilisateurs (ex. `GET /reservations-vehicules/vehicule/{id}`).
  Correctif : un DTO réduit (id, prénom, nom), comme `ConducteurDTO`, pour les vues publiques.
- M11, dernière place d'un covoiturage : `ReservationCovoiturageService.create` lit puis
  décrémente `nbrPlaceRestante` sans verrou ; deux réservations simultanées passent.
  Correctif : `@Version` sur `Covoiturage` (409 sur conflit) ou requête
  `UPDATE ... SET nbrPlaceRestante = nbrPlaceRestante - 1 WHERE id = ? AND nbrPlaceRestante > 0`.

### Duplication et code mort

- Le bloc « trouver ou créer l'adresse » est recopié dans `AuthService`, `CovoiturageService`
  et `UtilisateurService`. Correctif : un `AdresseService.trouverOuCreer(AdresseInputDTO)`.
- `CovoiturageController.create`, `ReservationCovoiturageController.create` et
  `ReservationVehiculeController.create` écrivent `status(201)` au lieu de
  `status(HttpStatus.CREATED)` comme les autres contrôleurs.

### Style

- 10 imports avec `*` (`import org.springframework.web.bind.annotation.*;`…), 3 lignes de plus
  de 150 caractères, 2 lignes avec plusieurs instructions, mauvaise indentation de
  `ReservationCovoiturageController.findById` : voir le rapport Checkstyle
  (`mvn checkstyle:checkstyle`, puis `target/checkstyle-result.xml`).
- Nommage des colonnes incohérent (`Statut`, `Marque` en PascalCase, `nbrPlaceRestante` en
  camelCase, `est_supprime` en snake_case) et `length` inutiles sur des colonnes numériques ou
  dates (`Covoiturage.nbrPlaceInitial`, `dateHeureDebut`). À ne pas changer sans migration de la
  base : signaler seulement.

### Contrat de l'API (D1, D2)

- **[contrat]** D1, routes : `GET /covoiturages/findall`, `POST /covoiturages/create`,
  `GET /reservations-covoiturage/findall`, `POST /reservations-covoiturage/create` et
  `PUT /reservations-covoiturage/annuler` (id dans le body) au lieu de `GET /covoiturages`,
  `POST /covoiturages`, `PATCH /reservations-covoiturage/{id}/annuler`… Préfixe
  `reservations-covoiturage` au singulier contre `reservations-vehicules` au pluriel.
- **[contrat]** D2, enums et champs : `StatutCovoiturage.PAS_COMMENCER` contre
  `StatutReservation.PAS_COMMENCEE` ; champ `statut` sur `ReservationCovoiturage` mais
  `statutReservation` sur `ReservationVehicule`.
- D6 : pas de recherche ni de pagination sur `GET /covoiturages/findall` (le front filtre
  lui-même par ville et date). Correctif : paramètres `villeDepart`, `villeArrivee`, `date`.

### Configuration et CI

- D8 : `show-sql=true` et Swagger public en production, pas de profil dev/prod ;
  `workflow-gdt.yaml` lance `-Dspring.profiles.active=test` sans `application-test.properties`.
- D9 : les `@SpringBootTest` tournent sur la base MySQL partagée (secrets `DB_URL`…) au lieu de
  H2. Deux exécutions simultanées (deux PR, ou une PR et un push sur `develop`) peuvent se
  gêner : relance le job s'il échoue sur des données en double. Correctif : profil `test` sur H2.
- D10 : peu de tests sur `VehiculeService`, `UtilisateurService` et `SecurityAspect`.

### Choix assumés (ne pas « corriger » sans décision de l'équipe)

- D7 : relations `@ManyToOne` en EAGER, acceptable au volume du projet.
- D12 : adresse sans code postal, adresses partagées entre utilisateurs et covoiturages
  (ne jamais modifier une adresse en place : en créer une nouvelle).
- D13 : JWT valable 1 h sans refresh token ; déconnexion par liste noire en base.
- L'email d'un compte supprimé reste pris (inscription en 409).
