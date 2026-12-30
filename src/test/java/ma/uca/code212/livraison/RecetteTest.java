package ma.uca.code212.livraison;

import static org.junit.jupiter.api.Assertions.*;

import java.io.IOException;
import java.nio.file.Path;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class RecetteTest {
    private static final String A = "sha256:" + "a".repeat(64);
    private static final String B = "sha256:" + "b".repeat(64);

    @TempDir Path dossier;
    private DepotGitOps depot;

    @BeforeEach
    void preparer() throws IOException {
        depot = new DepotGitOps(dossier.resolve("gitops"));
        depot.initialiser(Path.of("deploiement", "recette"), "img@" + A);
        depot.proposer("proposition", "img@" + B, "promotion");
    }

    @Test
    void deploieApresVerificationPuisRestaure() throws IOException {
        assertEquals(A, depot.digest("main"));
        Recette.integrerSiVerifie(depot, "proposition", d -> assertEquals(B, d));
        assertEquals(B, depot.digest("main"));
        depot.annulerDernierChangement();
        assertEquals(A, depot.digest("main"));
    }

    @Test
    void changementRefuseNEstPasIntegre() throws IOException {
        String avant = depot.revision("main");
        assertThrows(IOException.class, () -> Recette.integrerSiVerifie(depot, "proposition", d -> {
            throw new IOException("service indisponible");
        }));
        assertEquals(avant, depot.revision("main"));
    }

    @Test
    void refuseUneImageSansDigest() {
        assertThrows(SecurityException.class,
                () -> DepotGitOps.extraireDigest("image: img:latest\npath: /health"));
    }
}
