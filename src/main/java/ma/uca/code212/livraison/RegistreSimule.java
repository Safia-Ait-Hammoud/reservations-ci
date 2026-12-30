package ma.uca.code212.livraison;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;

/**
 * Simulation locale d'un registre, pour les postes sans Docker.
 * L'« image » est un descripteur JSON qui référence l'empreinte du JAR.
 * Le JAR et ses dépendances sont conservés à côté pour pouvoir être lancés.
 */
public class RegistreSimule implements Registre {
    private static final ObjectMapper JSON = new ObjectMapper();
    private final Path dossier;
    private final Path jar;
    private final String empreinteJar;

    public RegistreSimule(Path dossier, Path jar) throws IOException {
        this.dossier = Files.createDirectories(dossier);
        this.jar = jar;
        this.empreinteJar = Provenance.sha256(Files.readAllBytes(jar));
    }

    @Override public String mode() { return "SIMULATION-SANS-DOCKER"; }

    @Override public String image() { return "registre-simule/code212-projets"; }

    @Override
    public String publier(String commit, String etiquette) throws IOException {
        conserverJar();
        ObjectNode descripteur = JSON.createObjectNode()
                .put("simulation", true).put("commit", commit)
                .put("etiquette", etiquette).put("jar", empreinteJar);
        byte[] contenu = JSON.writeValueAsBytes(descripteur);
        String digest = Provenance.sha256(contenu);
        Files.write(fichier(digest), contenu);
        return Provenance.sha256(Files.readAllBytes(fichier(digest)));
    }

    @Override
    public String commitDe(String digest) throws IOException {
        return lire(digest).path("commit").asText();
    }

    /** Renvoie le JAR associé au digest après avoir contrôlé son empreinte. */
    Path jarDe(String digest) throws IOException {
        String empreinte = lire(digest).path("jar").asText();
        Path stocke = stockage(empreinte).resolve("app.jar");
        if (!Provenance.sha256(Files.readAllBytes(stocke)).equals(empreinte)) {
            throw new SecurityException("REFUS : JAR altere dans le registre pour " + digest);
        }
        return stocke;
    }

    private com.fasterxml.jackson.databind.JsonNode lire(String digest) throws IOException {
        byte[] contenu = Files.readAllBytes(fichier(digest));
        if (!Provenance.sha256(contenu).equals(digest)) {
            throw new SecurityException("REFUS : contenu altere dans le registre pour " + digest);
        }
        return JSON.readTree(contenu);
    }

    private void conserverJar() throws IOException {
        Path cible = stockage(empreinteJar);
        if (Files.exists(cible.resolve("app.jar"))) return;
        Path lib = jar.toAbsolutePath().getParent().resolve("lib");
        Files.createDirectories(cible.resolve("lib"));
        if (Files.isDirectory(lib)) {
            try (var fichiers = Files.list(lib)) {
                for (Path f : fichiers.toList()) {
                    Files.copy(f, cible.resolve("lib").resolve(f.getFileName()), StandardCopyOption.REPLACE_EXISTING);
                }
            }
        }
        Files.copy(jar, cible.resolve("app.jar"));
    }

    private Path stockage(String empreinte) {
        return dossier.resolve("jars").resolve(hex(empreinte));
    }

    private Path fichier(String digest) {
        return dossier.resolve(hex(digest) + ".json");
    }

    private static String hex(String digest) {
        if (!digest.matches("sha256:[0-9a-f]{64}")) {
            throw new IllegalArgumentException("Digest invalide : " + digest);
        }
        return digest.substring(7);
    }
}
