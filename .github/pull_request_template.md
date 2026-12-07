## Ce qui change

<!-- Une phrase ou deux. Une PR = un sujet. -->

## Comment tester

<!-- Route(s), compte à utiliser, body d'exemple, résultat attendu. -->

## Contrat de l'API

<!-- Aucun changement, ou : routes, champs, enums ou codes HTTP modifiés, et ce que le front doit adapter. -->

## Corrigé au passage

<!-- Aucun, ou la liste des petites corrections faites hors du sujet principal (AGENTS.md § 11). -->

## Repéré, non corrigé

<!-- Aucun, ou les défauts trouvés qui demandent leur propre PR. -->

## Vérifications

- [ ] `mvn verify` passe, sans nouvel avertissement Checkstyle ni SpotBugs
- [ ] Tests ajoutés ou mis à jour pour chaque règle, route ou correction
- [ ] Javadoc et Swagger à jour pour les routes touchées
- [ ] Respecte `AGENTS.md` (architecture, erreurs, validation, nommage) et met à jour sa § 12
