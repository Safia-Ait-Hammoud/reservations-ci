package ma.uca.code212.livraison;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Pattern;

/** Dépôt Git local qui décrit l'état voulu de la recette. La branche main fait foi. */
final class DepotGitOps {
    private static final String MANIFESTE = "recette/deployment.yaml";
    private static final Pattern IMAGE = Pattern.compile("image: (\\S+)");
    private static final Pattern PAR_DIGEST = Pattern.compile("\\S+@(sha256:[0-9a-f]{64})");
    private final Path dossier;

    DepotGitOps(Path dossier) {
        this.dossier = dossier;
    }

    boolean existe() {
        return Files.isDirectory(dossier.resolve(".git"));
    }

    void initialiser(Path modeles, String image) throws IOException {
        Files.createDirectories(dossier.resolve("recette"));
        git("init", "-q");
        git("checkout", "-q", "-b", "main");
        Files.copy(modeles.resolve("service.yaml"), dossier.resolve("recette/service.yaml"));
        Files.writeString(dossier.resolve(MANIFESTE),
                Files.readString(modeles.resolve("deployment.yaml")).replace("IMAGE_PAR_DIGEST", image));
        git("add", ".");
        git("commit", "-q", "-m", "Version initiale de la recette");
    }

    /** Prépare le changement sur une branche séparée, sans toucher à main. */
    void proposer(String branche, String image, String message) throws IOException {
        git("checkout", "-q", "-B", branche, "main");
        Path f = dossier.resolve(MANIFESTE);
        Files.writeString(f, IMAGE.matcher(Files.readString(f)).replaceFirst("image: " + image));
        git("commit", "-q", "-am", message);
        git("checkout", "-q", "main");
    }

    void integrer(String branche) throws IOException {
        git("merge", "-q", "--ff-only", branche);
        git("branch", "-q", "-d", branche);
    }

    void abandonner(String branche) throws IOException {
        git("branch", "-q", "-D", branche);
    }

    void annulerDernierChangement() throws IOException {
        git("revert", "--no-edit", "HEAD");
    }

    String revision(String ref) throws IOException {
        return git("rev-parse", ref);
    }

    String diff(String avant, String apres) throws IOException {
        return git("diff", avant, apres, "--", MANIFESTE);
    }

    String historique() throws IOException {
        return git("log", "--oneline", "-n", "5");
    }

    String digest(String ref) throws IOException {
        return extraireDigest(git("show", ref + ":" + MANIFESTE));
    }

    static String extraireDigest(String manifeste) {
        var m = IMAGE.matcher(manifeste);
        if (!m.find()) throw new SecurityException("REFUS : aucune image dans le manifeste");
        var d = PAR_DIGEST.matcher(m.group(1));
        if (!d.matches()) throw new SecurityException("REFUS : l'image doit etre designee par digest : " + m.group(1));
        if (!manifeste.contains("path: /health")) {
            throw new SecurityException("REFUS : controle /health absent du manifeste");
        }
        return d.group(1);
    }

    private String git(String... args) throws IOException {
        List<String> c = new ArrayList<>(List.of("git", "-c", "user.name=code212-recette",
                "-c", "user.email=recette@code212.local", "-c", "commit.gpgsign=false",
                "-c", "core.autocrlf=false", "-c", "core.safecrlf=false"));
        c.addAll(List.of(args));
        return Commande.executer(dossier, c.toArray(String[]::new));
    }
}
