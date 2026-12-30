package ma.uca.code212.livraison;

import static org.junit.jupiter.api.Assertions.*;

import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class ProvenanceTest {
    private static final String SHA = "2".repeat(40);
    private static final byte[] CLE = "cle-de-test".getBytes();

    @TempDir Path dossier;
    private Registre registre;
    private Provenance provenance;
    private Path manifeste;

    @BeforeEach
    void preparer() throws Exception {
        registre = new RegistreSimule(dossier.resolve("registre"), Files.writeString(dossier.resolve("a.jar"), "jar"));
        String digest = registre.publier(SHA, "b7");
        provenance = new Provenance(registre.mode(), registre.image(), SHA, 7, digest, "sbom", Livraison.PERIMETRE);
        manifeste = dossier.resolve("provenance.json");
        provenance.ecrire(manifeste, CLE);
    }

    @Test
    void accepteLImageDuBuildValide() throws Exception {
        var lue = Provenance.lire(manifeste, CLE);
        assertEquals(provenance, lue);
        assertDoesNotThrow(() -> Livraison.controler(registre, lue, SHA, 7, lue.digest(), "sbom"));
    }

    @Test
    void refuseUneImageDifferente() throws Exception {
        String autre = registre.publier(SHA, "autre");
        var e = assertThrows(SecurityException.class,
                () -> Livraison.controler(registre, provenance, SHA, 7, autre, "sbom"));
        assertTrue(e.getMessage().contains("digest"));
    }

    @Test
    void refuseUnAutreCommitOuUnAutreBuild() {
        assertThrows(SecurityException.class, () -> provenance.verifier("9".repeat(40), 7, provenance.digest()));
        assertThrows(SecurityException.class, () -> provenance.verifier(SHA, 8, provenance.digest()));
    }

    @Test
    void refuseUnManifesteModifie() throws Exception {
        Files.writeString(manifeste, Files.readString(manifeste).replace(SHA, "9".repeat(40)));
        assertThrows(SecurityException.class, () -> Provenance.lire(manifeste, CLE));
    }
}
