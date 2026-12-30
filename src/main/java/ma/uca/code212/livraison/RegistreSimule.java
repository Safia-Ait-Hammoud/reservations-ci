package ma.uca.code212.livraison;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

/**
 * Simulation locale d'un registre, pour les postes sans Docker.
 * L'« image » est un descripteur JSON qui référence l'empreinte du JAR.
 */
public class RegistreSimule implements Registre {
    private static final ObjectMapper JSON = new ObjectMapper();
    private final Path dossier;
    private final String empreinteJar;

    public RegistreSimule(Path dossier, Path jar) throws IOException {
        this.dossier = Files.createDirectories(dossier);
        this.empreinteJar = Provenance.sha256(Files.readAllBytes(jar));
    }

    @Override public String mode() { return "SIMULATION-SANS-DOCKER"; }

    @Override public String image() { return "registre-simule/code212-projets"; }

    @Override
    public String publier(String commit, String etiquette) throws IOException {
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
        byte[] contenu = Files.readAllBytes(fichier(digest));
        if (!Provenance.sha256(contenu).equals(digest)) {
            throw new SecurityException("REFUS : contenu altere dans le registre pour " + digest);
        }
        return JSON.readTree(contenu).path("commit").asText();
    }

    private Path fichier(String digest) {
        if (!digest.matches("sha256:[0-9a-f]{64}")) {
            throw new IllegalArgumentException("Digest invalide : " + digest);
        }
        return dossier.resolve(digest.substring(7) + ".json");
    }
}
