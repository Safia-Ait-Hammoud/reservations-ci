package ma.uca.code212.livraison;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Queue;
import java.util.concurrent.ConcurrentLinkedQueue;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * Chantier 05 : simulation d'un déploiement progressif, sans cluster.
 * Usage : Canari (sain|degrade) (auto|docker|sans-docker) COMMIT BUILD
 */
public final class Canari {
    static final Analyse REGLE = new Analyse(250, 0.05, 8, 50);
    private static final int CLIENTS = 6;
    private static final int PAUSE_MS = 100;
    private static final String LATENCE_DEGRADEE = "400";
    private static final Path SORTIE = Path.of("target", "canari");

    private Canari() {}

    public static void main(String[] args) throws Exception {
        if (args.length != 4 || !args[0].matches("sain|degrade")) {
            System.err.println("Usage : Canari <sain|degrade> <auto|docker|sans-docker> <commit> <build>");
            System.exit(2);
        }
        boolean degrade = args[0].equals("degrade");
        Registre registre = Livraison.registre(args[1]);
        log("SIMULATION de deploiement progressif, sans cluster (" + registre.mode() + ")");
        Provenance p = Livraison.provenanceValidee(registre, args[2], Integer.parseInt(args[3]));

        var depot = new DepotGitOps(Livraison.etat().resolve("gitops-" + registre.mode().toLowerCase()));
        String digestStable = depot.existe() ? depot.digest("main") : p.digest();
        if (!depot.existe()) log("Aucune version en recette : la reference utilise la meme image, sans ralentissement.");
        log("Reference : " + digestStable);
        log("Candidate : " + p.digest() + (degrade ? " (variante degradee, +" + LATENCE_DEGRADEE + " ms)" : ""));
        log(Analyse.format("Regle : p95 de /materiels <= %.0f ms, erreurs <= %.0f %%, observation %d s, minimum %d requetes",
                REGLE.seuilP95Ms(), REGLE.seuilErreurs() * 100, REGLE.dureeSecondes(), REGLE.minimumRequetes()));
        log("Meme charge des deux cotes : " + CLIENTS + " clients, pause de " + PAUSE_MS + " ms entre requetes");

        Analyse.Decision decision;
        try (var stable = Instance.lancer(registre, digestStable, Instance.portLibre(), Map.of())) {
            var env = degrade ? Map.of("APP_LATENCE_MS", LATENCE_DEGRADEE) : Map.<String, String>of();
            try (var candidate = Instance.lancer(registre, p.digest(), Instance.portLibre(), env)) {
                stable.attendreSante(40);
                candidate.attendreSante(40);
                for (int i = 0; i < 10; i++) { // Préchauffage, exclu des mesures.
                    stable.get("/materiels");
                    candidate.get("/materiels");
                }
                long fin = System.nanoTime() + REGLE.dureeSecondes() * 1_000_000_000L;
                var chargeStable = new Charge(stable, fin);
                var chargeCandidate = new Charge(candidate, fin);
                var mStable = chargeStable.resultat();
                var mCandidate = chargeCandidate.resultat();
                afficher("reference", mStable);
                afficher("candidate", mCandidate);
                decision = REGLE.decider(mCandidate);
                enregistrer(p, args[0], mStable, mCandidate, decision);
            }
            log("DECISION : " + (decision.acceptee() ? "ACCEPTEE" : "INTERROMPUE") + " (" + decision.motif() + ")");
            if (!decision.acceptee()) {
                stable.attendreSante(5);
                log("Candidate arretee. La version de reference repond toujours : /health 200 ok, digest "
                        + stable.digestObserve());
            }
        }
        if (!decision.acceptee()) {
            Evenements.noter(p, "", "CANDIDATE_INTERROMPUE");
            System.exit(1);
        }
    }

    /** Envoie des requêtes jusqu'à l'échéance commune. */
    private static final class Charge {
        private final Queue<Double> latences = new ConcurrentLinkedQueue<>();
        private final AtomicInteger erreurs = new AtomicInteger();
        private final List<Thread> clients = new ArrayList<>();

        Charge(Instance cible, long fin) {
            for (int i = 0; i < CLIENTS; i++) {
                var t = new Thread(() -> {
                    while (System.nanoTime() < fin) {
                        long debut = System.nanoTime();
                        try {
                            if (cible.get("/materiels").statusCode() != 200) erreurs.incrementAndGet();
                        } catch (IOException e) {
                            erreurs.incrementAndGet();
                        }
                        latences.add((System.nanoTime() - debut) / 1e6);
                        try {
                            Thread.sleep(PAUSE_MS);
                        } catch (InterruptedException e) {
                            return;
                        }
                    }
                });
                clients.add(t);
                t.start();
            }
        }

        Analyse.Mesure resultat() throws InterruptedException {
            for (Thread t : clients) t.join();
            return Analyse.Mesure.de(new ArrayList<>(latences), erreurs.get());
        }
    }

    private static void afficher(String nom, Analyse.Mesure m) {
        log(Analyse.format("%-9s : %d requetes, %d erreurs, moyenne %.1f ms, p95 %.1f ms",
                nom, m.requetes(), m.erreurs(), m.moyenneMs(), m.p95Ms()));
    }

    private static void enregistrer(Provenance p, String variante, Analyse.Mesure s, Analyse.Mesure c,
                                    Analyse.Decision d) throws IOException {
        Files.createDirectories(SORTIE);
        String ligne = "%s,%s,%d,%d,%.1f,%.1f,%.0f,%d,%d,%s\n";
        String csv = "variante,version,requetes,erreurs,moyenne_ms,p95_ms,seuil_p95_ms,duree_s,minimum_requetes,decision\n";
        String verdict = d.acceptee() ? "ACCEPTEE" : "INTERROMPUE";
        csv += Analyse.format(ligne, variante, "reference", s.requetes(), s.erreurs(), s.moyenneMs(), s.p95Ms(),
                REGLE.seuilP95Ms(), REGLE.dureeSecondes(), REGLE.minimumRequetes(), "");
        csv += Analyse.format(ligne, variante, "candidate", c.requetes(), c.erreurs(), c.moyenneMs(), c.p95Ms(),
                REGLE.seuilP95Ms(), REGLE.dureeSecondes(), REGLE.minimumRequetes(), verdict);
        Files.writeString(SORTIE.resolve("mesures-b" + p.buildNumber() + ".csv"), csv);
    }

    private static void log(String message) {
        System.out.println("[canari] " + message);
    }
}
