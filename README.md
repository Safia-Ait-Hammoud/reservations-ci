# Code 212 Projets · Chantiers 01 à 06

Suivi des versions soumises au Centre Code 212. Ce travail part de la branche `chantier-01`
du dépôt `reservations-ci`. Le code de réservation d'origine est conservé et fournit `/health`.

Cycle de vie d'une soumission (`Soumission.java`) :
`VERIFYING` → `TO_FIX` ou `VERIFIED` → `DEPLOYING` → `READY` ou `DEPLOY_FAILED`.
Le Product Label n'est attribuable qu'à une soumission `READY`.

## Prérequis et modes

JDK 17 ou plus et Maven 3.9. Le mode se choisit avec `-Dinfra=...` et avec le paramètre `INFRA` de Jenkins.
Par défaut, `auto` choisit `docker` si Docker répond et `sans-docker` sinon.

| | `sans-docker` | `docker` |
|---|---|---|
| Base de test | PostgreSQL 16 embarqué (zonky), processus local jetable | PostgreSQL 16 via Testcontainers |
| Image et registre | **Simulation** : descripteur JSON et copie du JAR dans `~/.code212/etat/registre-simule` | Image construite avec le `Dockerfile`, publiée dans un registre OCI |

Le mode `docker` est écrit mais n'a pas encore été exécuté. Choisissez-le explicitement pour
garantir qu'un build ne bascule pas en simulation.
Les binaires PostgreSQL embarqués couvrent Windows et Linux amd64.

## Lancer en local

```sh
mvn -B clean verify
```

Cette commande exécute les tests, génère le contrat Pact, le vérifie, puis produit le JAR et le SBOM.

## Chantier 01 · Persistance PostgreSQL

- `V1__soumissions.sql` crée la table avec l'unicité projet/révision.
- `V2__contraintes_soumission.sql` contrôle les statuts, le format du SHA et du digest, et le label.
- `DepotSoumissions` enregistre le SHA, le statut, le build et le digest.
- `DepotSoumissionsTest` vérifie notamment le rejet d'un autre SHA et la répétition du même résultat.

Échec volontaire : `mvn -B test -Ddemo.migration.cassee=true` charge
`src/test/resources/db/demo-cassee/V3__migration_defectueuse.sql`. Relancez sans l'option pour repasser au vert.

## Chantier 02 · Contrat Pact

- `ClientResultatBuild` (consommateur) appelle `GET /builds/{n}` sur `FournisseurBuild`, un fournisseur de test.
- `ContratConsommateurTest` génère `target/pacts/plateforme-projets-fournisseur-build.json`.
  Une copie de référence est dans `pacts/`.
- `ContratFournisseurTest` vérifie ensuite ce contrat.
- `SoumissionTest.refuseUnResultatDeBuildPourUnAutreSha` est le test métier associé.

Échec volontaire : `mvn -B test -Ddemo.pact.sans.commit=true`.

## Chantier 03 · Provenance

- **SBOM** : `target/sbom-jar.json` (CycloneDX). Périmètre : dépendances Maven d'exécution du JAR.
  Les paquets système de l'image de base sont exclus.
- **Provenance** : manifeste `target/livraison/provenance.json` liant commit, build, digest et empreinte du SBOM.
  Il est signé en HMAC-SHA256 et archivé par le job Jenkins. C'est la variante prévue par l'énoncé
  quand le registre ne gère pas les attestations.
- **Clé** : variable `PROVENANCE_KEY` (à fournir par un identifiant Jenkins) ou, à défaut,
  `~/.code212/provenance.key`, créée hors du dépôt au premier lancement.
- **Contrôle** : signature, commit, build, digest, SBOM et commit inscrit dans l'image.

```sh
# Remplacez SHA par le commit complet (git rev-parse HEAD).
java -cp target/reservations-1.0.0.jar ma.uca.code212.livraison.Livraison publier sans-docker SHA 1
java -cp target/reservations-1.0.0.jar ma.uca.code212.livraison.Livraison verifier sans-docker SHA 1
java -cp target/reservations-1.0.0.jar ma.uca.code212.livraison.Livraison verifier-autre-image sans-docker SHA 1
```

En mode `docker`, remplacez `sans-docker` par `docker` dans ces commandes.
Si aucun registre ne répond sur `localhost:5000`, l'outil démarre un conteneur `registry:2`
nommé `registre-code212`. Un autre registre HTTP sans authentification se règle avec la variable `REGISTRE`.

## Chantier 04 · Déploiement et retour arrière (sans cluster)

Kubernetes et Argo CD ne sont pas utilisés. `Recette.java` applique localement l'état décrit dans Git.

- `deploiement/recette/` contient les modèles de manifestes : image désignée par digest et sondes `/health`.
- L'état voulu vit dans un dépôt Git local séparé, `~/.code212/etat/gitops-<mode>`.
  La variable `CODE212_ETAT` change l'emplacement de `~/.code212/etat`.
- Au premier passage, une version initiale est publiée à partir du même build pour disposer d'un point de retour.
  Les passages suivants repartent de la version réellement en place.
- Le nouveau digest est commité sur une branche `proposition-bN`. Elle n'est fusionnée dans `main`
  qu'après contrôle de la provenance et essai de démarrage.
- L'outil lance ensuite la version de `main` sur le port 8095 (`RECETTE_PORT`), vérifie `/health`
  et le digest observé (`/version`, et `docker inspect` en mode Docker), puis l'arrête.
- `deployer-puis-restaurer` annule le changement avec `git revert` et refait les mêmes contrôles.

```sh
java -cp target/reservations-1.0.0.jar ma.uca.code212.livraison.Recette deployer-puis-restaurer auto SHA 1
```

Les diffs, l'historique et `evenements.csv` sont écrits dans `target/recette/`.

## Chantier 05 · Arrêt d'une version dégradée (simulation sans cluster)

Argo Rollouts et Prometheus ne sont pas utilisés. `Canari.java` simule la décision d'un déploiement progressif
en comparant deux instances locales : la version en recette et la candidate.

| Paramètre | Valeur |
|---|---|
| Métrique | 95e centile (p95) du temps de réponse de `GET /materiels` |
| Seuil | 250 ms, et au plus 5 % d'erreurs |
| Observation | 8 secondes, après 10 requêtes de préchauffage |
| Échantillon minimal | 50 requêtes |
| Charge | 6 clients par instance, 100 ms de pause entre deux requêtes |
| Variante dégradée | `APP_LATENCE_MS=400` ajoute 400 ms à chaque réponse |

La règle se trouve dans `Canari.REGLE`. Si la candidate est refusée, elle est arrêtée,
la disponibilité de la référence est vérifiée et l'étape `Recette locale` n'a pas lieu.
Les mesures sont écrites dans `target/canari/`.

```sh
java -cp target/reservations-1.0.0.jar ma.uca.code212.livraison.Canari sain auto SHA 1
java -cp target/reservations-1.0.0.jar ma.uca.code212.livraison.Canari degrade auto SHA 1
```

## Chantier 06 · Délai et fréquence de livraison

Les scripts de calcul, les données et les résultats sont décrits dans [`mesures/README.md`](mesures/README.md).

## Jenkins

Plugins : Pipeline, Git, JUnit. Créez un job **Pipeline** avec « Pipeline script from SCM ».
Le premier lancement enregistre les paramètres. Utilisez ensuite « Build with Parameters » et choisissez `SCENARIO` :

1. `migration-cassee` puis `normal` (chantier 01)
2. `pact-sans-commit` puis `normal` (chantier 02)
3. `image-differente` puis `normal` (chantier 03)
4. `normal` puis `retour-arriere` (chantier 04)
5. `normal` puis `version-degradee` (chantier 05)

L'étape `Promotion` ne s'exécute que si tous les contrôles précédents ont réussi.

## Traces

`preuves/` contient des journaux produits **en local avec Maven**, en mode `sans-docker`.
Les traces du chantier 03 utilisent le commit du chantier 01 et le numéro de build 1 à titre d'exemple.
Ils ne remplacent pas les captures Jenkins demandées dans le rapport.
