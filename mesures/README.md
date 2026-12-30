# Chantier 06 · Délai et fréquence de livraison

Les scripts s'exécutent depuis la racine du dépôt avec Java 17 ou plus, sans compilation.

## Définitions

- **Délai commit–recette** : date du premier `DEPLOYE` moins la date du `COMMIT`, pour une même révision.
- **Fréquence** : nombre de révisions livrées pendant la période `[début, fin[`, divisé par sa durée en jours.
- Les révisions non livrées (`BUILD_ECHEC`, `CANDIDATE_INTERROMPUE`, `DEPLOIEMENT_ECHEC`) sont exclues.
- L'identifiant de révision `<commit court>-b<build>` relie le commit, le build et le déploiement.

## 1. Vérification du calcul

Le CSV officiel du kit n'était pas disponible. `exemple-reconstruit.csv` est un jeu fictif
reconstruit d'après l'énoncé : V1 échoue et V2 est livrée en 13 minutes.
Voir [`NOTE_CSV.md`](NOTE_CSV.md) pour le détail.

```sh
java mesures/Mesures.java livraison mesures/exemple-reconstruit.csv 2026-12-01T00:00:00Z 2026-12-02T00:00:00Z
```

## 2. Événements exportés

Le pipeline écrit dans `~/.code212/etat/evenements.csv`. L'étape `Mesures de livraison`
archive `target/mesures/rapport.md`, calculé sur les 7 derniers jours UTC.

```sh
java mesures/Mesures.java livraison mesures/evenements-exportes.csv 2026-12-30T00:00:00Z 2026-12-31T00:00:00Z
```

Cet export vient d'une exécution manuelle des étapes de livraison, en mode sans Docker.
Les quatre révisions partagent le même commit, les étapes Maven ont été omises et l'échec
du build 1 a été enregistré à la main. Ces délais illustrent le calcul et ne mesurent pas
la performance réelle du pipeline. Pour le rapport final, utilisez l'export de vos builds Jenkins.

## 3. Avant / après une amélioration

Amélioration : l'étape `Paquet et SBOM` ne relance plus les tests déjà passés dans les étapes précédentes.
Seule la durée de cette étape est mesurée.

```sh
java mesures/Experience.java 3 mesures/comparaison.csv
java mesures/Mesures.java comparer mesures/comparaison.csv
```

| Groupe | Exécutions | Médiane | Étendue |
|---|---|---|---|
| Avant | 3 | 124,14 s | 123,99 – 126,22 s |
| Après | 3 | 43,82 s | 42,67 – 45,58 s |

Conditions : 3 exécutions par groupe en ordre alterné, cache Maven rempli, une exécution de
préchauffage écartée, PostgreSQL embarqué, poste Windows 10 (i5-4310U, 8 Go).

Conclusion : sur ce poste, l'étape gagne environ 80 s (65 %). Les étendues ne se chevauchent pas,
donc le gain est net malgré le petit échantillon. Il ne se transpose pas tel quel à une autre machine
ni au mode Docker, et le gain relatif sur le pipeline complet est plus faible.
