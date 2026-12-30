package ma.uca.code212.livraison;

import java.io.IOException;
import java.net.InetSocketAddress;
import java.net.ServerSocket;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.file.Path;
import java.time.Duration;
import java.util.Map;

/** Une version de l'application lancée localement : conteneur Docker ou processus Java. */
final class Instance implements AutoCloseable {
    private static final HttpClient HTTP = HttpClient.newBuilder()
            .version(HttpClient.Version.HTTP_1_1).connectTimeout(Duration.ofSeconds(2)).build();

    final int port;
    private final Process processus;
    private final String conteneur;

    private Instance(int port, Process processus, String conteneur) {
        this.port = port;
        this.processus = processus;
        this.conteneur = conteneur;
    }

    static int portLibre() throws IOException {
        try (var s = new ServerSocket()) {
            s.bind(new InetSocketAddress("127.0.0.1", 0));
            return s.getLocalPort();
        }
    }

    static Instance lancer(Registre registre, String digest, int port, Map<String, String> env) throws IOException {
        try (var s = new java.net.Socket()) {
            s.connect(new InetSocketAddress("127.0.0.1", port), 300);
            throw new IOException("Le port " + port + " est deja occupe");
        } catch (java.net.ConnectException | java.net.SocketTimeoutException libre) {
            // Port libre.
        }
        if (registre instanceof RegistreSimule simule) {
            String java = Path.of(System.getProperty("java.home"), "bin", "java").toString();
            var pb = new ProcessBuilder(java, "-Xmx128m", "-jar", simule.jarDe(digest).toString(), String.valueOf(port))
                    .redirectErrorStream(true).redirectOutput(ProcessBuilder.Redirect.DISCARD);
            pb.environment().putAll(env);
            pb.environment().put("APP_DIGEST", digest);
            return new Instance(port, pb.start(), null);
        }
        var args = new java.util.ArrayList<>(java.util.List.of("docker", "run", "-d", "--rm",
                "-p", "127.0.0.1:" + port + ":8080", "-e", "APP_DIGEST=" + digest));
        env.forEach((k, v) -> { args.add("-e"); args.add(k + "=" + v); });
        args.add(registre.image() + "@" + digest);
        String[] lignes = Commande.executer(null, args.toArray(String[]::new)).split("\\R");
        return new Instance(port, null, lignes[lignes.length - 1].trim());
    }

    /** Attend que /health réponde 200 et « ok ». */
    void attendreSante(int tentatives) throws IOException {
        for (int i = 1; i <= tentatives; i++) {
            if (processus != null && !processus.isAlive()) {
                throw new IOException("L'application s'est arretee au demarrage");
            }
            try {
                var r = get("/health");
                if (r.statusCode() == 200 && r.body().trim().equals("ok")) return;
            } catch (IOException pasPrete) {
                // Nouvelle tentative.
            }
            try {
                Thread.sleep(500);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                throw new IOException(e);
            }
        }
        throw new IOException("/health ne repond pas 200 et ok apres " + tentatives + " tentatives");
    }

    /** Digest réellement observé sur l'instance lancée. */
    String digestObserve() throws IOException {
        String annonce = get("/version").body().trim();
        if (conteneur == null) return annonce;
        String image = Commande.executer(null, "docker", "inspect", "--format", "{{.Config.Image}}", conteneur);
        String reel = image.substring(image.indexOf('@') + 1);
        if (!reel.equals(annonce)) throw new IOException("Digest incoherent : " + reel + " / " + annonce);
        return reel;
    }

    HttpResponse<String> get(String route) throws IOException {
        var requete = HttpRequest.newBuilder(URI.create("http://127.0.0.1:" + port + route))
                .timeout(Duration.ofSeconds(5)).build();
        try {
            return HTTP.send(requete, HttpResponse.BodyHandlers.ofString());
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IOException(e);
        }
    }

    @Override
    public void close() throws IOException {
        if (conteneur != null) {
            Commande.executer(null, "docker", "rm", "-f", conteneur);
            return;
        }
        processus.destroyForcibly();
        try {
            processus.waitFor();
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }
}
