package ma.uca.code212;

/** Règles métier d'une soumission : transitions d'état et lien avec le commit et le digest. */
public record Soumission(String projet, String revision, String commit, Statut statut,
                         Integer buildNumber, String digest, boolean productLabel) {

    public static Soumission nouvelle(String projet, String revision, String commit) {
        return new Soumission(projet, revision, commit, Statut.VERIFYING, null, null, false);
    }

    public Soumission appliquer(ResultatBuild resultat) {
        if (!commit.equals(resultat.commit())) {
            throw new IllegalArgumentException("SHA refuse : le build " + resultat.buildNumber()
                    + " concerne " + resultat.commit() + " mais la soumission attend " + commit);
        }
        Statut cible = resultat.passed() ? Statut.VERIFIED : Statut.TO_FIX;
        if (statut == cible && Integer.valueOf(resultat.buildNumber()).equals(buildNumber)) {
            return this; // Même résultat reçu une seconde fois : aucun changement.
        }
        exiger(Statut.VERIFYING);
        return new Soumission(projet, revision, commit, cible, resultat.buildNumber(), null, false);
    }

    public Soumission autoriser(String digestApprouve) {
        exiger(Statut.VERIFIED);
        if (digestApprouve == null || !digestApprouve.matches("sha256:[0-9a-f]{64}")) {
            throw new IllegalArgumentException("Digest invalide : " + digestApprouve);
        }
        return new Soumission(projet, revision, commit, Statut.DEPLOYING, buildNumber, digestApprouve, false);
    }

    public Soumission terminerRecette(boolean reussie) {
        exiger(Statut.DEPLOYING);
        Statut cible = reussie ? Statut.READY : Statut.DEPLOY_FAILED;
        return new Soumission(projet, revision, commit, cible, buildNumber, digest, false);
    }

    public Soumission attribuerLabel() {
        exiger(Statut.READY);
        return new Soumission(projet, revision, commit, statut, buildNumber, digest, true);
    }

    private void exiger(Statut attendu) {
        if (statut != attendu) {
            throw new IllegalStateException("Transition interdite : statut " + statut + ", attendu " + attendu);
        }
    }
}
