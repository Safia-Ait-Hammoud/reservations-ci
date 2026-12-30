package ma.uca.code212.livraison;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.nio.file.StandardOpenOption;
import java.time.Instant;

/**
 * Journal des événements de livraison pour le chantier 06.
 * Usage depuis Jenkins : Evenements BUILD_ECHEC COMMIT BUILD
 */
public final class Evenements {
    private Evenements() {}

    public static void main(String[] args) throws IOException {
        String commit = args[1];
        int build = Integer.parseInt(args[2]);
        noterCommit(commit, build, "");
        noter(Instant.now(), commit, build, "", "", args[0], "");
    }

    static Path fichier() {
        return Livraison.etat().resolve("evenements.csv");
    }

    /** Un même identifiant relie le commit, le build et le déploiement. */
    static String revision(String commit, int build) {
        return commit.substring(0, 8) + "-b" + build;
    }

    static void noterCommit(String commit, int build, String mode) throws IOException {
        long secondes = Long.parseLong(Commande.executer(null, "git", "show", "-s", "--format=%ct", commit));
        noter(Instant.ofEpochSecond(secondes), commit, build, "", "", "COMMIT", mode);
    }

    static void noter(Provenance p, String gitops, String type) throws IOException {
        noter(Instant.now(), p.commit(), p.buildNumber(), p.digest(), gitops, type, p.mode());
    }

    static void noter(Instant date, String commit, int build, String digest, String gitops, String type,
                      String mode) throws IOException {
        Path f = fichier();
        Files.createDirectories(f.toAbsolutePath().getParent());
        if (!Files.exists(f)) {
            Files.writeString(f, "horodatage,revision,commit,build,digest,revision_gitops,evenement,mode\n");
        }
        String numero = type.equals("COMMIT") ? "" : String.valueOf(build);
        Files.writeString(f, String.join(",", date.toString(), revision(commit, build), commit, numero,
                digest, gitops, type, mode) + "\n", StandardOpenOption.APPEND);
    }

    static void exporter(Path cible) throws IOException {
        Files.createDirectories(cible.toAbsolutePath().getParent());
        Files.copy(fichier(), cible, StandardCopyOption.REPLACE_EXISTING);
    }
}
