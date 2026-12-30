package ma.uca.code212;

import static org.junit.jupiter.api.Assertions.assertEquals;

import au.com.dius.pact.consumer.MockServer;
import au.com.dius.pact.consumer.dsl.PactDslJsonBody;
import au.com.dius.pact.consumer.dsl.PactDslWithProvider;
import au.com.dius.pact.consumer.junit5.PactConsumerTestExt;
import au.com.dius.pact.consumer.junit5.PactTestFor;
import au.com.dius.pact.core.model.PactSpecVersion;
import au.com.dius.pact.core.model.V4Pact;
import au.com.dius.pact.core.model.annotations.Pact;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

/** Génère le contrat target/pacts/plateforme-projets-fournisseur-build.json. */
@Tag("pact-consumer")
@ExtendWith(PactConsumerTestExt.class)
@PactTestFor(providerName = "fournisseur-build", pactVersion = PactSpecVersion.V4)
class ContratConsommateurTest {
    private static final String SHA = "2".repeat(40);

    @Pact(consumer = "plateforme-projets")
    V4Pact contrat(PactDslWithProvider pact) {
        return pact.given("le build 42 a reussi")
                .uponReceiving("une demande du resultat du build 42")
                .method("GET")
                .path("/builds/42")
                .willRespondWith()
                .status(200)
                .body(new PactDslJsonBody()
                        .stringMatcher("commit", "[0-9a-f]{40}", SHA)
                        .integerType("buildNumber", 42)
                        .booleanType("passed", true))
                .toPact(V4Pact.class);
    }

    @Test
    @PactTestFor(pactMethod = "contrat")
    void litLeResultatDuBuild(MockServer serveur) throws Exception {
        var resultat = new ClientResultatBuild(serveur.getUrl()).lire(42);
        assertEquals(new ResultatBuild(SHA, 42, true), resultat);
    }
}
