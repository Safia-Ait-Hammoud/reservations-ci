package ma.uca.code212.livraison;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.time.Instant;
import java.util.Map;

/**
 * Chantier 04 en mode sans cluster.
 * Usage : Recette (deployer|deployer-puis-restaurer) (auto|docker|sans-docker) COMMIT BUILD
 */
public final class Recette {
    private static final Path SORTIE = Path.of("target", "recette");
    private static final int TENTATIVES = 40;

    interface Verification { void executer(String digest) throws IOException; }

    private Recette() {}

    public static void main(String[] args) throws IOException {
        if (args.length != 4 || !args[0].matches("deployer|deployer-puis-restaurer")) {
            System.err.println("Usage : Recette <deployer|deployer-puis-restaurer> <auto|docker|sans-docker> <commit> <build>");
            System.exit(2);
        }
        try {
            executer(args[0].equals("deployer-puis-restaurer"), Livraison.registre(args[1]),
                    args[2], Integer.parseInt(args[3]));
        } catch (IOException | SecurityException e) {
            System.out.println("[recette] ECHEC : " + e.getMessage());
            System.exit(1);
        }
    }

    private static void executer(boolean restaurer, Registre registre, String commit, int build) throws IOException {
        log("Mode : recette locale sans cluster (" + registre.mode() + ")");
        Provenance p = Livraison.provenanceValidee(registre, commit, build);
        Files.createDirectories(SORTIE);
        int port = Integer.parseInt(System.getenv().getOrDefault("RECETTE_PORT", "8095"));
        var depot = new DepotGitOps(Livraison.etat().resolve("gitops-" + registre.mode().toLowerCase()));

        if (!depot.existe()) {
            // Premier passage : une version de départ est nécessaire pour pouvoir revenir en arrière.
            String initiale = registre.publier(commit, "initiale-b" + build);
            depot.initialiser(Path.of("deploiement", "recette"), registre.image() + "@" + initiale);
            log("Depot GitOps cree avec une version initiale issue du meme build.");
        }
        String avant = depot.revision("main");
        String digestAvant = depot.digest("main");
        log("Etat actuel : revision " + avant + ", digest " + digestAvant);

        if (digestAvant.equals(p.digest())) {
            throw new IOException("Ce digest est deja deploye");
        }
        String branche = "proposition-b" + build;
        depot.proposer(branche, p.image() + "@" + p.digest(),
                "Promouvoir le build " + build + " du commit " + commit.substring(0, 12));
        String diff = depot.diff("main", branche);
        Files.writeString(SORTIE.resolve("promotion.diff"), diff + "\n");
        log("Changement prepare sur la branche " + branche + " :\n" + diff);

        integrerSiVerifie(depot, branche, candidat -> {
            p.verifier(commit, build, candidat);
            try (var essai = Instance.lancer(registre, candidat, Instance.portLibre(), Map.of())) {
                essai.attendreSante(TENTATIVES);
            }
            log("Verification prealable reussie : digest et /health conformes.");
        });
        String apres = depot.revision("main");
        log("Changement integre dans main : " + avant.substring(0, 8) + " -> " + apres.substring(0, 8));
        synchroniser(depot, registre, port, p.digest());
        evenement(p, apres, "DEPLOYE");

        if (restaurer) {
            depot.annulerDernierChangement();
            String retour = depot.revision("main");
            String diffRetour = depot.diff(apres, retour);
            Files.writeString(SORTIE.resolve("retour.diff"), diffRetour + "\n");
            log("Retour arriere dans Git :\n" + diffRetour);
            synchroniser(depot, registre, port, digestAvant);
            evenement(p, retour, "RESTAURE");
        }
        String historique = depot.historique();
        Files.writeString(SORTIE.resolve("historique.txt"), historique + "\n");
        log("Historique GitOps :\n" + historique);
    }

    /** Le changement n'entre dans main que si la vérification réussit. */
    static void integrerSiVerifie(DepotGitOps depot, String branche, Verification verification) throws IOException {
        try {
            verification.executer(depot.digest(branche));
        } catch (IOException | RuntimeException e) {
            depot.abandonner(branche);
            throw e;
        }
        depot.integrer(branche);
    }

    /** Applique localement l'état décrit par main et contrôle le résultat observé. */
    private static void synchroniser(DepotGitOps depot, Registre registre, int port, String attendu)
            throws IOException {
        String voulu = depot.digest("main");
        try (var instance = Instance.lancer(registre, voulu, port, Map.of())) {
            instance.attendreSante(TENTATIVES);
            String observe = instance.digestObserve();
            if (!observe.equals(attendu)) {
                throw new IOException("Digest observe " + observe + ", attendu " + attendu);
            }
            log("SYNCHRONISE revision " + depot.revision("main") + " | /health 200 ok sur le port " + port
                    + " | digest observe " + observe);
        }
    }

    private static void evenement(Provenance p, String revisionGitOps, String type) throws IOException {
        Path f = Livraison.etat().resolve("evenements.csv");
        Files.createDirectories(f.getParent());
        if (!Files.exists(f)) {
            Files.writeString(f, "horodatage,revision,commit,build,digest,revision_gitops,evenement,mode\n");
        }
        Files.writeString(f, String.join(",", Instant.now().toString(), "b" + p.buildNumber(), p.commit(),
                String.valueOf(p.buildNumber()), p.digest(), revisionGitOps, type, p.mode()) + "\n",
                StandardOpenOption.APPEND);
        Files.copy(f, SORTIE.resolve("evenements.csv"), java.nio.file.StandardCopyOption.REPLACE_EXISTING);
    }

    private static void log(String message) {
        System.out.println("[recette] " + message);
    }
}
