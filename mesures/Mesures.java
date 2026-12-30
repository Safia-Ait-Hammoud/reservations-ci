import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Chantier 06. S'exécute sans compilation : java mesures/Mesures.java ...
 *   livraison EVENEMENTS.csv DEBUT FIN [SORTIE.md]
 *   livraison EVENEMENTS.csv 7j [SORTIE.md]
 *   comparer COMPARAISON.csv [SORTIE.md]
 */
public class Mesures {

    record Evenement(Instant date, String revision, String commit, String build, String digest,
                     String gitops, String type) {}

    public static void main(String[] args) throws IOException {
        String rapport;
        int sortie;
        if (args.length >= 3 && args[0].equals("livraison") && args[2].matches("\\d+j")) {
            long jours = Long.parseLong(args[2].replace("j", ""));
            Instant fin = Instant.now().truncatedTo(java.time.temporal.ChronoUnit.DAYS).plus(Duration.ofDays(1));
            rapport = livraison(Path.of(args[1]), fin.minus(Duration.ofDays(jours)), fin);
            sortie = 3;
        } else if (args.length >= 4 && args[0].equals("livraison")) {
            rapport = livraison(Path.of(args[1]), Instant.parse(args[2]), Instant.parse(args[3]));
            sortie = 4;
        } else if (args.length >= 2 && args[0].equals("comparer")) {
            rapport = comparer(Path.of(args[1]));
            sortie = 2;
        } else {
            System.err.println("Usage : java mesures/Mesures.java livraison FICHIER.csv DEBUT FIN [SORTIE.md]");
            System.err.println("        java mesures/Mesures.java comparer FICHIER.csv [SORTIE.md]");
            System.exit(2);
            return;
        }
        System.out.print(rapport);
        if (args.length > sortie) {
            Path f = Path.of(args[sortie]).toAbsolutePath();
            Files.createDirectories(f.getParent());
            Files.writeString(f, rapport);
        }
    }

    static List<String[]> lignes(Path csv, int colonnes) throws IOException {
        List<String[]> res = new ArrayList<>();
        List<String> tout = Files.readAllLines(csv);
        for (String l : tout.subList(1, tout.size())) {
            if (l.isBlank()) continue;
            String[] c = l.split(",", -1);
            if (c.length != colonnes) throw new IOException("Ligne invalide : " + l);
            res.add(c);
        }
        return res;
    }

    static String livraison(Path csv, Instant debut, Instant fin) throws IOException {
        if (!fin.isAfter(debut)) throw new IllegalArgumentException("La fin doit suivre le debut");
        Map<String, List<Evenement>> parRevision = new LinkedHashMap<>();
        for (String[] c : lignes(csv, 8)) {
            var e = new Evenement(Instant.parse(c[0]), c[1], c[2], c[3], c[4], c[5], c[6]);
            parRevision.computeIfAbsent(e.revision(), k -> new ArrayList<>()).add(e);
        }
        var sb = new StringBuilder("# Mesures de livraison\n\n");
        sb.append("Source : ").append(csv.getFileName()).append("\n\n");
        sb.append("Periode : [").append(debut).append(", ").append(fin).append("[\n\n");
        sb.append("| Revision | Commit | Build | Digest | Revision GitOps | Resultat | Delai commit-recette (min) |\n");
        sb.append("|---|---|---|---|---|---|---|\n");
        List<Double> delais = new ArrayList<>();
        for (var entree : parRevision.entrySet()) {
            var evts = entree.getValue();
            Evenement commit = premier(evts, "COMMIT");
            Evenement livre = premier(evts, "DEPLOYE");
            Evenement dernier = evts.get(evts.size() - 1);
            Evenement ref = livre != null ? livre : dernier;
            String delai = "exclu";
            String resultat = ref.type();
            if (livre != null) {
                if (livre.date().isBefore(debut) || !livre.date().isBefore(fin)) {
                    resultat = "DEPLOYE (hors periode)";
                } else if (commit == null) {
                    resultat = "DEPLOYE (commit inconnu)";
                } else {
                    double min = Duration.between(commit.date(), livre.date()).toMillis() / 60000.0;
                    delais.add(min);
                    delai = f(min);
                }
            }
            sb.append(String.join(" | ", "| " + entree.getKey(), court(ref.commit(), 8), ref.build(),
                    court(ref.digest(), 19), court(ref.gitops(), 8), resultat, delai + " |")).append('\n');
        }
        double jours = Duration.between(debut, fin).toMillis() / 86_400_000.0;
        sb.append("\n- Livraisons sur la periode : ").append(delais.size()).append('\n');
        sb.append("- Frequence : ").append(f(delais.size() / jours)).append(" livraison(s) par jour (periode de ")
                .append(f(jours)).append(" jour(s))\n");
        if (!delais.isEmpty()) {
            sb.append("- Delai moyen : ").append(f(moyenne(delais))).append(" min\n");
            sb.append("- Delai median : ").append(f(mediane(delais))).append(" min\n");
        }
        return sb.toString();
    }

    static String comparer(Path csv) throws IOException {
        Map<String, List<Double>> groupes = new LinkedHashMap<>();
        for (String[] c : lignes(csv, 3)) {
            groupes.computeIfAbsent(c[0], k -> new ArrayList<>()).add(Double.parseDouble(c[2]));
        }
        var sb = new StringBuilder("# Comparaison avant / apres\n\n");
        sb.append("| Groupe | Executions | Moyenne (s) | Mediane (s) | Min (s) | Max (s) |\n|---|---|---|---|---|---|\n");
        groupes.forEach((g, v) -> {
            var t = v.stream().sorted().toList();
            sb.append("| ").append(String.join(" | ", g, String.valueOf(v.size()), f(moyenne(v)), f(mediane(v)),
                    f(t.get(0)), f(t.get(t.size() - 1)))).append(" |\n");
        });
        if (groupes.containsKey("avant") && groupes.containsKey("apres")) {
            double a = mediane(groupes.get("avant")), b = mediane(groupes.get("apres"));
            sb.append("\nVariation de la mediane : ").append(f((b - a) / a * 100)).append(" %\n");
        }
        return sb.toString();
    }

    private static Evenement premier(List<Evenement> evts, String type) {
        return evts.stream().filter(e -> e.type().equals(type))
                .min((x, y) -> x.date().compareTo(y.date())).orElse(null);
    }

    private static double moyenne(List<Double> v) {
        return v.stream().mapToDouble(Double::doubleValue).average().orElse(0);
    }

    private static double mediane(List<Double> v) {
        var t = v.stream().sorted().toList();
        int n = t.size();
        return n % 2 == 1 ? t.get(n / 2) : (t.get(n / 2 - 1) + t.get(n / 2)) / 2;
    }

    private static String court(String s, int n) {
        return s.isEmpty() ? "-" : s.substring(0, Math.min(n, s.length()));
    }

    private static String f(double d) {
        return String.format(Locale.ROOT, "%.2f", d);
    }
}
