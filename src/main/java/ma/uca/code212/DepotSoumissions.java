package ma.uca.code212;

import java.sql.Connection;
import java.sql.SQLException;
import java.util.Optional;
import java.util.function.UnaryOperator;

public class DepotSoumissions {
    private final Connection db;

    public DepotSoumissions(Connection db) { this.db = db; }

    public void soumettre(String projet, String revision, String sha) throws SQLException {
        try (var q = db.prepareStatement(
                "INSERT INTO soumission(projet,revision,commit_sha,statut) VALUES (?,?,?,'VERIFYING')")) {
            q.setString(1, projet);
            q.setString(2, revision);
            q.setString(3, sha);
            q.executeUpdate();
        }
    }

    public void enregistrerBuild(String projet, String revision, String sha, int build, boolean ok)
            throws SQLException {
        modifier(projet, revision, s -> s.appliquer(new ResultatBuild(sha, build, ok)));
    }

    public void autoriserDeploiement(String projet, String revision, String digest) throws SQLException {
        modifier(projet, revision, s -> s.autoriser(digest));
    }

    public void terminerRecette(String projet, String revision, boolean reussie) throws SQLException {
        modifier(projet, revision, s -> s.terminerRecette(reussie));
    }

    public void attribuerLabel(String projet, String revision) throws SQLException {
        modifier(projet, revision, Soumission::attribuerLabel);
    }

    public String statut(String projet, String revision) throws SQLException {
        return trouver(projet, revision).map(s -> s.statut().name()).orElse(null);
    }

    public Optional<Soumission> trouver(String projet, String revision) throws SQLException {
        return lire(projet, revision, "");
    }

    private Optional<Soumission> lire(String projet, String revision, String verrou) throws SQLException {
        try (var q = db.prepareStatement("SELECT commit_sha, statut, build_number, image_digest, product_label"
                + " FROM soumission WHERE projet=? AND revision=?" + verrou)) {
            q.setString(1, projet);
            q.setString(2, revision);
            try (var r = q.executeQuery()) {
                if (!r.next()) return Optional.empty();
                return Optional.of(new Soumission(projet, revision, r.getString(1),
                        Statut.valueOf(r.getString(2)), (Integer) r.getObject(3), r.getString(4),
                        r.getBoolean(5)));
            }
        }
    }

    /** Lit la ligne en la verrouillant, applique la règle métier et enregistre le résultat. */
    private void modifier(String projet, String revision, UnaryOperator<Soumission> regle) throws SQLException {
        db.setAutoCommit(false);
        try {
            var avant = lire(projet, revision, " FOR UPDATE").orElseThrow(() ->
                    new IllegalArgumentException("Soumission inconnue : " + projet + " " + revision));
            var apres = regle.apply(avant);
            try (var q = db.prepareStatement("UPDATE soumission SET statut=?, build_number=?, image_digest=?,"
                    + " product_label=? WHERE projet=? AND revision=?")) {
                q.setString(1, apres.statut().name());
                q.setObject(2, apres.buildNumber());
                q.setString(3, apres.digest());
                q.setBoolean(4, apres.productLabel());
                q.setString(5, projet);
                q.setString(6, revision);
                q.executeUpdate();
            }
            db.commit();
        } catch (SQLException | RuntimeException e) {
            db.rollback();
            throw e;
        } finally {
            db.setAutoCommit(true);
        }
    }
}
