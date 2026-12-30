package ma.uca.code212;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.sun.net.httpserver.HttpServer;
import java.io.IOException;
import java.net.InetSocketAddress;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/** Petit fournisseur HTTP de test : GET /builds/{numero}. */
public class FournisseurBuild implements AutoCloseable {
    private static final ObjectMapper JSON = new ObjectMapper();
    private final Map<String, ResultatBuild> resultats = new ConcurrentHashMap<>();
    private final HttpServer serveur;

    public FournisseurBuild(boolean omettreCommit) throws IOException {
        serveur = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        serveur.createContext("/builds/", echange -> {
            try (echange) {
                var resultat = resultats.get(echange.getRequestURI().getPath().substring("/builds/".length()));
                if (resultat == null) {
                    echange.sendResponseHeaders(404, -1);
                    return;
                }
                Map<String, Object> corps = new LinkedHashMap<>();
                if (!omettreCommit) corps.put("commit", resultat.commit());
                corps.put("buildNumber", resultat.buildNumber());
                corps.put("passed", resultat.passed());
                byte[] octets = JSON.writeValueAsBytes(corps);
                echange.getResponseHeaders().set("Content-Type", "application/json");
                echange.sendResponseHeaders(200, octets.length);
                echange.getResponseBody().write(octets);
            }
        });
        serveur.start();
    }

    public void publier(ResultatBuild resultat) {
        resultats.put(String.valueOf(resultat.buildNumber()), resultat);
    }

    public int port() {
        return serveur.getAddress().getPort();
    }

    @Override
    public void close() {
        serveur.stop(0);
    }
}
