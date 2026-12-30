package ma.uca.code212;

import java.sql.*;

public class DepotSoumissions {
    private final Connection db;
    public DepotSoumissions(Connection db) { this.db = db; }

    public void soumettre(String projet, String revision, String sha) throws SQLException {
        try (var q = db.prepareStatement(
                "INSERT INTO soumission(projet,revision,commit_sha,statut) VALUES (?,?,?,'VERIFYING')")) {
            q.setString(1, projet); q.setString(2, revision); q.setString(3, sha);
            q.executeUpdate();
        }
    }

    public void enregistrerBuild(String projet, String revision, String sha, int build, boolean ok) throws SQLException {
        try (var q = db.prepareStatement(
                "UPDATE soumission SET statut=?, build_number=? WHERE projet=? AND revision=? AND commit_sha=?")) {
            q.setString(1, ok ? "VERIFIED" : "TO_FIX"); q.setInt(2, build);
            q.setString(3, projet); q.setString(4, revision); q.setString(5, sha);
            if (q.executeUpdate() != 1) throw new IllegalArgumentException("SHA ou revision inconnu");
        }
    }

    public String statut(String projet, String revision) throws SQLException {
        try (var q = db.prepareStatement("SELECT statut FROM soumission WHERE projet=? AND revision=?")) {
            q.setString(1, projet); q.setString(2, revision);
            try (var r = q.executeQuery()) { return r.next() ? r.getString(1) : null; }
        }
    }
}