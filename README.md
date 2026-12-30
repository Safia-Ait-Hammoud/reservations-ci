# Code 212 Projets · Chantier 01

Persistance PostgreSQL des soumissions. Le code de réservation d'origine est conservé et fournit `/health`.

Cycle de vie (`Soumission.java`) : `VERIFYING` → `TO_FIX` ou `VERIFIED` → `DEPLOYING` → `READY` ou `DEPLOY_FAILED`.
Le Product Label n'est attribuable qu'à une soumission `READY`.

## Contenu

- `V1__soumissions.sql` crée la table avec l'unicité projet/révision.
- `V2__contraintes_soumission.sql` contrôle les statuts, le format du SHA et du digest, et le label.
- `DepotSoumissions` enregistre le SHA, le statut, le build et le digest.
- `DepotSoumissionsTest` vérifie notamment le rejet d'un autre SHA et la répétition du même résultat.

## Lancer les tests

Prérequis : JDK 17 ou plus et Maven 3.9.

```sh
mvn -B clean verify
```

Par défaut (`-Dinfra=auto`), les tests utilisent Testcontainers si Docker répond.
Sinon ils démarrent un PostgreSQL 16 embarqué et jetable (Windows et Linux amd64).
`-Dinfra=docker` ou `-Dinfra=sans-docker` impose un mode. Le mode utilisé est affiché dans la sortie.

Échec volontaire : `mvn -B clean verify -Ddemo.migration.cassee=true` charge
`src/test/resources/db/demo-cassee/V3__migration_defectueuse.sql`.

## Jenkins

Créez un job **Pipeline** avec « Pipeline script from SCM » (plugins Pipeline, Git et JUnit).
Après un premier lancement, utilisez « Build with Parameters » : `migration-cassee` puis `normal`.
L'étape `Livraison` ne s'exécute que si les tests réussissent.

`preuves/` contient des journaux produits en local avec Maven, sans Docker.
