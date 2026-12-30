package ma.uca.code212.livraison;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;

/** Registre OCI local en HTTP (par exemple localhost:5000), alimenté par la commande docker. */
public class RegistreDocker implements Registre {
    private static final String LABEL = "org.opencontainers.image.revision";
    private static final String TYPES = String.join(", ",
            "application/vnd.oci.image.index.v1+json", "application/vnd.oci.image.manifest.v1+json",
            "application/vnd.docker.distribution.manifest.list.v2+json",
            "application/vnd.docker.distribution.manifest.v2+json");
    private final String hote;
    private final String depot = "code212-projets";

    public RegistreDocker(String hote) {
        this.hote = hote;
    }

    @Override public String mode() { return "DOCKER"; }

    @Override public String image() { return hote + "/" + depot; }

    static boolean disponible() {
        try {
            return new ProcessBuilder("docker", "info").redirectErrorStream(true)
                    .redirectOutput(ProcessBuilder.Redirect.DISCARD).start().waitFor() == 0;
        } catch (IOException e) {
            return false;
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            return false;
        }
    }

    /** Démarre le registre local par défaut s'il ne répond pas. */
    private void assurerRegistreLocal() throws IOException {
        if (!hote.equals("localhost:5000") || repond()) return;
        try {
            docker(false, "start", "registre-code212");
        } catch (IOException absent) {
            docker(false, "run", "-d", "-p", "127.0.0.1:5000:5000", "--name", "registre-code212", "registry:2");
        }
        for (int i = 0; i < 20 && !repond(); i++) {
            try {
                Thread.sleep(500);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                throw new IOException(e);
            }
        }
    }

    private boolean repond() {
        try (var s = new java.net.Socket()) {
            s.connect(new java.net.InetSocketAddress("127.0.0.1", 5000), 1000);
            return true;
        } catch (IOException e) {
            return false;
        }
    }

    @Override
    public String publier(String commit, String etiquette) throws IOException {
        assurerRegistreLocal();
        String ref = image() + ":" + etiquette;
        docker(false, "build", "--label", LABEL + "=" + commit,
                "--label", "org.opencontainers.image.version=" + etiquette, "-t", ref, ".");
        docker(false, "push", ref);
        var requete = HttpRequest.newBuilder(URI.create("http://" + hote + "/v2/" + depot + "/manifests/" + etiquette))
                .header("Accept", TYPES).method("HEAD", HttpRequest.BodyPublishers.noBody()).build();
        try {
            var reponse = HttpClient.newHttpClient().send(requete, HttpResponse.BodyHandlers.discarding());
            return reponse.headers().firstValue("Docker-Content-Digest").orElseThrow(() ->
                    new IOException("Digest introuvable dans le registre (HTTP " + reponse.statusCode() + ")"));
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IOException(e);
        }
    }

    @Override
    public String commitDe(String digest) throws IOException {
        String ref = image() + "@" + digest;
        docker(false, "pull", ref);
        String labels = docker(true, "image", "inspect", "--format", "{{json .Config.Labels}}", ref);
        return new com.fasterxml.jackson.databind.ObjectMapper().readTree(labels).path(LABEL).asText();
    }

    private static String docker(boolean capturer, String... args) throws IOException {
        List<String> commande = new ArrayList<>(List.of("docker"));
        commande.addAll(List.of(args));
        var pb = new ProcessBuilder(commande);
        if (capturer) pb.redirectError(ProcessBuilder.Redirect.INHERIT);
        else pb.inheritIO();
        try {
            Process p = pb.start();
            String sortie = capturer ? new String(p.getInputStream().readAllBytes(), StandardCharsets.UTF_8) : "";
            if (p.waitFor() != 0) throw new IOException("Echec de la commande : " + String.join(" ", commande));
            return sortie;
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IOException(e);
        }
    }
}
