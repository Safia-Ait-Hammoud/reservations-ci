package ma.uca.code212.livraison;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.SecureRandom;
import java.util.HexFormat;

/**
 * Outil en ligne de commande du chantier 03, appelé par Jenkins.
 * Usage : Livraison (publier|verifier|verifier-autre-image) (auto|docker|sans-docker) COMMIT BUILD
 */
public final class Livraison {
    private static final Path CIBLE = Path.of("target");
    private static final Path SORTIE = CIBLE.resolve("livraison");
    private static final Path MANIFESTE = SORTIE.resolve("provenance.json");
    private static final Path SBOM = CIBLE.resolve("sbom-jar.json");
    static final String PERIMETRE = "JAR : dependances Maven d'execution uniquement, hors systeme de l'image";

    private Livraison() {}

    public static void main(String[] args) throws IOException {
        if (args.length != 4) {
            System.err.println("Usage : Livraison <action> <auto|docker|sans-docker> <commit> <build>");
            System.exit(2);
        }
        Registre registre = registre(args[1]);
        String commit = args[2];
        int build = Integer.parseInt(args[3]);
        byte[] cle = cle();
        System.out.println("[livraison] Mode : " + registre.mode());
        try {
            switch (args[0]) {
                case "publier" -> {
                    Evenements.noterCommit(commit, build, registre.mode());
                    Evenements.noter(publier(registre, commit, build, cle), "", "BUILD_REUSSI");
                }
                case "verifier" -> verifier(registre, commit, build, Provenance.lire(MANIFESTE, cle).digest(), cle);
                case "verifier-autre-image" -> {
                    String autre = registre.publier(commit, "autre-" + build);
                    System.out.println("[livraison] Image differente soumise : " + autre);
                    verifier(registre, commit, build, autre, cle);
                }
                default -> throw new IllegalArgumentException("Action inconnue : " + args[0]);
            }
        } catch (SecurityException e) {
            System.out.println("[livraison] " + e.getMessage());
            System.out.println("[livraison] Promotion bloquee.");
            System.exit(1);
        }
    }

    /** État conservé entre deux builds, hors du dossier target. */
    static Path etat() {
        String env = System.getenv("CODE212_ETAT");
        return env != null && !env.isBlank() ? Path.of(env)
                : Path.of(System.getProperty("user.home"), ".code212", "etat");
    }

    static Registre registre(String choix) throws IOException {
        String mode = choix.equals("auto") ? (RegistreDocker.disponible() ? "docker" : "sans-docker") : choix;
        return switch (mode) {
            case "docker" -> new RegistreDocker(System.getenv().getOrDefault("REGISTRE", "localhost:5000"));
            case "sans-docker" -> new RegistreSimule(etat().resolve("registre-simule"),
                    CIBLE.resolve("reservations-1.0.0.jar"));
            default -> throw new IllegalArgumentException("Mode inconnu : " + choix);
        };
    }

    static Provenance provenanceValidee(Registre registre, String commit, int build) throws IOException {
        byte[] cle = cle();
        var p = Provenance.lire(MANIFESTE, cle);
        verifier(registre, commit, build, p.digest(), cle);
        return p;
    }

    static Provenance publier(Registre registre, String commit, int build, byte[] cle) throws IOException {
        String digest = registre.publier(commit, commit.substring(0, 12) + "-b" + build);
        var provenance = new Provenance(registre.mode(), registre.image(), commit, build, digest,
                Provenance.sha256(Files.readAllBytes(SBOM)), PERIMETRE);
        provenance.ecrire(MANIFESTE, cle);
        System.out.println("[livraison] Image publiee : " + registre.image() + "@" + digest);
        System.out.println("[livraison] Digest : " + digest);
        System.out.println("[livraison] SBOM : " + SBOM + " (" + PERIMETRE + ")");
        System.out.println("[livraison] Provenance signee : " + MANIFESTE);
        return provenance;
    }

    static void verifier(Registre registre, String commit, int build, String candidat, byte[] cle)
            throws IOException {
        controler(registre, Provenance.lire(MANIFESTE, cle), commit, build, candidat,
                Provenance.sha256(Files.readAllBytes(SBOM)));
        System.out.println("[livraison] ACCEPTE : " + candidat + " correspond au commit " + commit
                + " et au build " + build);
    }

    static void controler(Registre registre, Provenance p, String commit, int build, String candidat,
                          String sbom) throws IOException {
        if (!p.mode().equals(registre.mode())) {
            throw new SecurityException("REFUS : manifeste produit en mode " + p.mode());
        }
        p.verifier(commit, build, candidat);
        if (!p.sbomSha256().equals(sbom)) {
            throw new SecurityException("REFUS : le SBOM ne correspond pas au manifeste");
        }
        String commitImage = registre.commitDe(candidat);
        if (!commit.equals(commitImage)) {
            throw new SecurityException("REFUS : l'image porte le commit " + commitImage);
        }
    }

    /** La clé vient de PROVENANCE_KEY ou d'un fichier hors du dépôt, créé au premier usage. */
    private static byte[] cle() throws IOException {
        String env = System.getenv("PROVENANCE_KEY");
        if (env != null && !env.isBlank()) return env.getBytes(StandardCharsets.UTF_8);
        Path fichier = Path.of(System.getProperty("user.home"), ".code212", "provenance.key");
        if (!Files.exists(fichier)) {
            byte[] alea = new byte[32];
            new SecureRandom().nextBytes(alea);
            Files.createDirectories(fichier.getParent());
            Files.writeString(fichier, HexFormat.of().formatHex(alea));
        }
        return Files.readString(fichier).trim().getBytes(StandardCharsets.UTF_8);
    }
}
