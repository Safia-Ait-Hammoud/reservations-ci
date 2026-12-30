package ma.uca.code212;

import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import java.io.IOException;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import java.util.stream.Collectors;

public final class Application {
    private Application() {}

    public static void main(String[] args) throws IOException {
        int port = args.length == 0 ? 8080 : Integer.parseInt(args[0]);
        var service = new ServiceReservations();
        var debut = LocalDateTime.of(2026, 12, 15, 9, 0);
        service.reserver("CAM-01", "Equipe demo", debut, debut.plusHours(1));

        // APP_HOST=0.0.0.0 dans le conteneur, pour que /health soit joignable de l'extérieur.
        String hote = System.getenv().getOrDefault("APP_HOST", "127.0.0.1");
        var serveur = HttpServer.create(new InetSocketAddress(hote, port), 0);
        serveur.createContext("/health", exchange -> repondre(exchange, "/health", "ok\n"));
        // Identité de la version lancée, renseignée par l'outil de recette.
        String version = System.getenv().getOrDefault("APP_DIGEST", "inconnue");
        serveur.createContext("/version", exchange -> repondre(exchange, "/version", version + "\n"));
        // Variante de démonstration du chantier 05 : ralentit les réponses de /materiels.
        long latence = Long.parseLong(System.getenv().getOrDefault("APP_LATENCE_MS", "0"));
        serveur.createContext("/materiels", exchange -> {
            if (latence > 0) {
                try {
                    Thread.sleep(latence);
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                }
            }
            var catalogue = service.catalogue().entrySet().stream()
                .sorted(java.util.Map.Entry.comparingByKey())
                .map(entree -> entree.getKey() + " " + entree.getValue())
                .collect(Collectors.joining("\n", "", "\n"));
            repondre(exchange, "/materiels", catalogue);
        });
        serveur.createContext("/reservations", exchange -> {
            var liste = service.lister().stream()
                .map(Reservation::toString)
                .collect(Collectors.joining("\n", "", "\n"));
            repondre(exchange, "/reservations", liste);
        });
        serveur.setExecutor(java.util.concurrent.Executors.newFixedThreadPool(16));
        serveur.start();
        System.out.println("Code 212 : http://127.0.0.1:" + serveur.getAddress().getPort());
    }

    private static void repondre(HttpExchange exchange, String route, String contenu)
        throws IOException {
        try (exchange) {
            int statut = 200;
            if (!route.equals(exchange.getRequestURI().getPath())) {
                statut = 404;
                contenu = "Route inconnue\n";
            } else if (!"GET".equals(exchange.getRequestMethod())) {
                statut = 405;
                exchange.getResponseHeaders().set("Allow", "GET");
                contenu = "Méthode non autorisée\n";
            }
            byte[] donnees = contenu.getBytes(StandardCharsets.UTF_8);
            exchange.getResponseHeaders().set("Content-Type", "text/plain; charset=UTF-8");
            exchange.sendResponseHeaders(statut, donnees.length);
            exchange.getResponseBody().write(donnees);
        }
    }
}
