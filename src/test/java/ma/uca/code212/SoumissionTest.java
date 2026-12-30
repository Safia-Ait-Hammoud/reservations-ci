package ma.uca.code212;

import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.Test;

class SoumissionTest {
    private static final String SHA = "2".repeat(40);
    private static final String DIGEST = "sha256:" + "a".repeat(64);
    private final Soumission soumission = Soumission.nouvelle("p", "V2", SHA);

    @Test
    void refuseUnResultatDeBuildPourUnAutreSha() {
        var autre = new ResultatBuild("9".repeat(40), 42, true);
        assertThrows(IllegalArgumentException.class, () -> soumission.appliquer(autre));
    }

    @Test
    void parcoursCompletJusquAuLabel() {
        var s = soumission.appliquer(new ResultatBuild(SHA, 42, true))
                .autoriser(DIGEST).terminerRecette(true).attribuerLabel();
        assertEquals(new Soumission("p", "V2", SHA, Statut.READY, 42, DIGEST, true), s);
    }

    @Test
    void labelRefuseSiLaSoumissionNEstPasReady() {
        var enEchec = soumission.appliquer(new ResultatBuild(SHA, 42, true))
                .autoriser(DIGEST).terminerRecette(false);
        assertEquals(Statut.DEPLOY_FAILED, enEchec.statut());
        assertThrows(IllegalStateException.class, enEchec::attribuerLabel);
    }

    @Test
    void resultatContradictoireRefuse() {
        var s = soumission.appliquer(new ResultatBuild(SHA, 42, false));
        assertThrows(IllegalStateException.class, () -> s.appliquer(new ResultatBuild(SHA, 42, true)));
    }
}
