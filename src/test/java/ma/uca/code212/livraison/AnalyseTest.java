package ma.uca.code212.livraison;

import static org.junit.jupiter.api.Assertions.*;

import java.util.stream.IntStream;
import org.junit.jupiter.api.Test;

class AnalyseTest {
    private final Analyse regle = new Analyse(250, 0.05, 8, 50);

    @Test
    void calculeLeP95() {
        var m = Analyse.Mesure.de(IntStream.rangeClosed(1, 100).mapToObj(i -> (double) i).toList(), 0);
        assertEquals(95, m.p95Ms());
    }

    @Test
    void accepteUneVersionSaine() {
        assertTrue(regle.decider(new Analyse.Mesure(100, 0, 10, 20)).acceptee());
    }

    @Test
    void interromptUneVersionLente() {
        assertFalse(regle.decider(new Analyse.Mesure(100, 0, 400, 420)).acceptee());
    }

    @Test
    void interromptSiTropDErreursOuTropPeuDeRequetes() {
        assertFalse(regle.decider(new Analyse.Mesure(100, 10, 10, 20)).acceptee());
        assertFalse(regle.decider(new Analyse.Mesure(20, 0, 10, 20)).acceptee());
    }
}
