# Note sur le CSV d'exemple du chantier 06

## Contexte

L'énoncé du Projet 02 demande d'utiliser « le CSV fourni » dans le kit de départ pour vérifier
le calcul du délai et de la fréquence de livraison.

Ce kit n'était pas à notre disposition. Le seul kit disponible, `Kit_TP_Jenkins_Java`, correspond
aux TP Jenkins précédents et ne contient aucun fichier CSV.

## Solution retenue

Nous avons reconstruit un jeu de données fictif, [`exemple-reconstruit.csv`](exemple-reconstruit.csv).
**Ce fichier n'est pas le CSV officiel.** Toutes ses lignes portent la valeur `EXEMPLE` dans la colonne `mode`.

Il reprend les deux indications données par l'énoncé :

- V2 prend 13 minutes entre le commit et la recette.
- V1 n'entre pas dans la mesure du délai de livraison.

| Révision | Déroulement | Origine |
|---|---|---|
| V1 | Commit à 09:00, build en échec à 09:04 | Échec prévu par l'énoncé |
| V2 | Commit à 10:00, build réussi à 10:05, recette à 10:13 | Écart de 13 minutes imposé par l'énoncé |
| V3 | Commit à 11:00, build réussi à 11:05, déploiement en échec à 11:10 | Ajout inspiré du parcours de l'énoncé |

Les dates, les heures, les identifiants de commit et de build, les digests et les noms de colonnes
ont été choisis par l'équipe.

## Vérification

```sh
java mesures/Mesures.java livraison mesures/exemple-reconstruit.csv 2026-12-01T00:00:00Z 2026-12-02T00:00:00Z
```

Le résultat, conservé dans [`resultat-exemple.md`](resultat-exemple.md), donne 13,00 minutes pour V2,
exclut V1 et V3, et compte une livraison sur la journée.

## Limite et suite

Cette vérification montre que le calcul respecte les règles écrites dans l'énoncé.
Elle ne remplace pas une comparaison avec les données officielles.

Si le CSV officiel est obtenu, il suffit de convertir ses colonnes au format
`horodatage,revision,commit,build,digest,revision_gitops,evenement,mode`,
puis de relancer la commande avec la période correspondante.
