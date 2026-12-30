package ma.uca.code212;

import io.zonky.test.db.postgres.embedded.EmbeddedPostgres;
import java.io.IOException;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
import org.testcontainers.DockerClientFactory;
import org.testcontainers.containers.PostgreSQLContainer;

/** Base PostgreSQL jetable, créée pour les tests puis détruite. */
final class BaseEphemere implements AutoCloseable {
    final String url;
    final String utilisateur;
    final String motDePasse;
    private final AutoCloseable arret;

    private BaseEphemere(String url, String utilisateur, String motDePasse, AutoCloseable arret) {
        this.url = url;
        this.utilisateur = utilisateur;
        this.motDePasse = motDePasse;
        this.arret = arret;
    }

    static BaseEphemere demarrer() throws IOException {
        String infra = System.getProperty("infra", "auto");
        if (infra.equals("auto")) {
            // Testcontainers dès que Docker répond, sinon PostgreSQL embarqué.
            infra = DockerClientFactory.instance().isDockerAvailable() ? "docker" : "sans-docker";
        }
        switch (infra) {
            case "docker" -> {
                var pg = new PostgreSQLContainer<>("postgres:16-alpine");
                pg.start();
                System.out.println("[infra] PostgreSQL ephemere via Testcontainers (Docker)");
                return new BaseEphemere(pg.getJdbcUrl(), pg.getUsername(), pg.getPassword(), pg);
            }
            case "sans-docker" -> {
                var pg = EmbeddedPostgres.builder().start();
                System.out.println("[infra] PostgreSQL ephemere embarque, sans Docker (port " + pg.getPort() + ")");
                return new BaseEphemere(pg.getJdbcUrl("postgres", "postgres"), "postgres", "postgres", pg);
            }
            default -> throw new IllegalArgumentException("infra inconnue : " + infra);
        }
    }

    Connection connexion() throws SQLException {
        return DriverManager.getConnection(url, utilisateur, motDePasse);
    }

    @Override
    public void close() throws Exception {
        arret.close();
    }
}
