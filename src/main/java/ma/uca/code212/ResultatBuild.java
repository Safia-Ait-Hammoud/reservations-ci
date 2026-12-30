package ma.uca.code212;

/** Résultat d'un build pour un commit donné. */
public record ResultatBuild(String commit, int buildNumber, boolean passed) {
}
