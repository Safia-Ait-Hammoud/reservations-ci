package ma.uca.code212;

import au.com.dius.pact.provider.junit5.HttpTestTarget;
import au.com.dius.pact.provider.junit5.PactVerificationContext;
import au.com.dius.pact.provider.junit5.PactVerificationInvocationContextProvider;
import au.com.dius.pact.provider.junitsupport.Provider;
import au.com.dius.pact.provider.junitsupport.State;
import au.com.dius.pact.provider.junitsupport.loader.PactFolder;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.TestTemplate;
import org.junit.jupiter.api.extension.ExtendWith;

/** Rejoue le contrat généré par le consommateur contre le fournisseur. */
@Tag("pact-provider")
@Provider("fournisseur-build")
@PactFolder("target/pacts")
class ContratFournisseurTest {
    private static FournisseurBuild fournisseur;

    @BeforeAll
    static void demarrer() throws Exception {
        fournisseur = new FournisseurBuild(Boolean.getBoolean("demo.pact.sans.commit"));
    }

    @AfterAll
    static void arreter() {
        if (fournisseur != null) fournisseur.close();
    }

    @BeforeEach
    void cible(PactVerificationContext contexte) {
        contexte.setTarget(new HttpTestTarget("127.0.0.1", fournisseur.port()));
    }

    @State("le build 42 a reussi")
    void buildReussi() {
        fournisseur.publier(new ResultatBuild("3".repeat(40), 42, true));
    }

    @TestTemplate
    @ExtendWith(PactVerificationInvocationContextProvider.class)
    void verifieLeContrat(PactVerificationContext contexte) {
        contexte.verifyInteraction();
    }
}
