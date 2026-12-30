package ma.uca.code212;

import static org.junit.jupiter.api.Assertions.*;

import java.sql.Connection;
import java.sql.SQLException;
import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class DepotSoumissionsTest {
    private static final String SHA_V1 = "1".repeat(40);
    private static final String SHA_V2 = "2".repeat(40);
    private static final String DIGEST = "sha256:" + "a".repeat(64);

    private static BaseEphemere base;
    private static Connection db;
    private DepotSoumissions depot;

    @BeforeAll
    static void demarrer() throws Exception {
        base = BaseEphemere.demarrer();
        db = base.connexion();
    }

    @AfterAll
    static void arreter() throws Exception {
        if (db != null) db.close();
        if (base != null) base.close();
    }

    @BeforeEach
    void migrer() throws SQLException {
        String[] emplacements = Boolean.getBoolean("demo.migration.cassee")
                ? new String[] {"classpath:db/migration", "classpath:db/demo-cassee"}
                : new String[] {"classpath:db/migration"};
        Flyway.configure().dataSource(base.url, base.utilisateur, base.motDePasse)
                .locations(emplacements).load().migrate();
        try (var q = db.createStatement()) {
            q.execute("TRUNCATE soumission");
        }
        depot = new DepotSoumissions(db);
    }

    @Test
    void nouvelleSoumissionEstEnVerification() throws SQLException {
        depot.soumettre("p", "V1", SHA_V1);
        assertEquals(Soumission.nouvelle("p", "V1", SHA_V1), lire("V1"));
    }

    @Test
    void coupleProjetRevisionEstUnique() throws SQLException {
        depot.soumettre("p", "V1", SHA_V1);
        var e = assertThrows(SQLException.class, () -> depot.soumettre("p", "V1", SHA_V2));
        assertEquals("23505", e.getSQLState());
    }

    @Test
    void v1EtV2SontConserveesSeparement() throws SQLException {
        depot.soumettre("p", "V1", SHA_V1);
        depot.soumettre("p", "V2", SHA_V2);
        depot.enregistrerBuild("p", "V1", SHA_V1, 1, false);
        depot.enregistrerBuild("p", "V2", SHA_V2, 2, true);
        assertEquals("TO_FIX", depot.statut("p", "V1"));
        assertEquals("VERIFIED", depot.statut("p", "V2"));
        assertEquals(1, lire("V1").buildNumber());
        assertEquals(2, lire("V2").buildNumber());
    }

    @Test
    void buildDUnAutreShaEstRejete() throws SQLException {
        depot.soumettre("p", "V1", SHA_V1);
        assertThrows(IllegalArgumentException.class, () -> depot.enregistrerBuild("p", "V1", SHA_V2, 1, true));
        assertEquals("VERIFYING", depot.statut("p", "V1"));
        assertNull(lire("V1").buildNumber());
    }

    @Test
    void repetitionDuMemeResultatEstSansEffet() throws SQLException {
        depot.soumettre("p", "V1", SHA_V1);
        depot.enregistrerBuild("p", "V1", SHA_V1, 1, false);
        var avant = lire("V1");
        assertDoesNotThrow(() -> depot.enregistrerBuild("p", "V1", SHA_V1, 1, false));
        assertEquals(avant, lire("V1"));
    }

    @Test
    void digestApprouveEtLabelSontPersistes() throws SQLException {
        depot.soumettre("p", "V2", SHA_V2);
        depot.enregistrerBuild("p", "V2", SHA_V2, 2, true);
        depot.autoriserDeploiement("p", "V2", DIGEST);
        assertEquals("DEPLOYING", depot.statut("p", "V2"));
        depot.terminerRecette("p", "V2", true);
        depot.attribuerLabel("p", "V2");
        assertEquals(new Soumission("p", "V2", SHA_V2, Statut.READY, 2, DIGEST, true), lire("V2"));
    }

    private Soumission lire(String revision) throws SQLException {
        return depot.trouver("p", revision).orElseThrow();
    }
}
