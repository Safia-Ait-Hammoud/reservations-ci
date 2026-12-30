package ma.uca.code212;

import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.Test;
import org.testcontainers.containers.PostgreSQLContainer;
import java.sql.DriverManager;
import static org.junit.jupiter.api.Assertions.*;

class DepotSoumissionsTest {
    @Test
    void persisteV1EtV2() throws Exception {
        try (var pg = new PostgreSQLContainer<>("postgres:16-alpine")) {
            pg.start();
            Flyway.configure().dataSource(pg.getJdbcUrl(), pg.getUsername(), pg.getPassword()).load().migrate();
            try (var db = DriverManager.getConnection(pg.getJdbcUrl(), pg.getUsername(), pg.getPassword())) {
                var depot = new DepotSoumissions(db);
                depot.soumettre("p", "V1", "aaa");
                depot.soumettre("p", "V2", "bbb");
                assertThrows(IllegalArgumentException.class,
                        () -> depot.enregistrerBuild("p", "V1", "bbb", 1, true));
                depot.enregistrerBuild("p", "V1", "aaa", 1, false);
                depot.enregistrerBuild("p", "V1", "aaa", 1, false);
                depot.enregistrerBuild("p", "V2", "bbb", 2, true);
                assertEquals("TO_FIX", depot.statut("p", "V1"));
                assertEquals("VERIFIED", depot.statut("p", "V2"));
            }
        }
    }
}