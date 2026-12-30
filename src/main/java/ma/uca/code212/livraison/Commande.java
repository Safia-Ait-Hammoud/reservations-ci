package ma.uca.code212.livraison;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.util.List;

/** Exécute une commande externe et renvoie sa sortie. */
final class Commande {
    private Commande() {}

    static String executer(Path dossier, String... args) throws IOException {
        var pb = new ProcessBuilder(List.of(args)).redirectErrorStream(true);
        if (dossier != null) pb.directory(dossier.toFile());
        Process p = pb.start();
        String sortie = new String(p.getInputStream().readAllBytes(), StandardCharsets.UTF_8).trim();
        try {
            if (p.waitFor() != 0) {
                throw new IOException("Echec de « " + String.join(" ", args) + " » : " + sortie);
            }
        } catch (InterruptedException e) {
            p.destroyForcibly();
            Thread.currentThread().interrupt();
            throw new IOException(e);
        }
        return sortie;
    }
}
