import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Locale;

/**
 * Mesure la durée de l'étape « Paquet et SBOM » avant et après l'amélioration.
 *   avant : les tests déjà exécutés sont relancés pendant l'empaquetage.
 *   apres : l'empaquetage ne relance pas ces tests.
 * Usage : java mesures/Experience.java NOMBRE SORTIE.csv
 */
public class Experience {
    public static void main(String[] args) throws Exception {
        int n = Integer.parseInt(args[0]);
        Path sortie = Path.of(args[1]);
        String mvn = System.getProperty("os.name").startsWith("Windows") ? "mvn.cmd" : "mvn";
        var apres = List.of(mvn, "-B", "-q", "package", "-Dskip.suite=true", "-Dskip.provider=true");
        var avant = List.of(mvn, "-B", "-q", "package");
        executer(apres); // Préchauffage non mesuré.
        var csv = new StringBuilder("groupe,execution,secondes\n");
        for (int i = 1; i <= n; i++) {
            // Ordre alterné pour limiter l'effet de l'ordre de passage.
            for (String g : i % 2 == 1 ? List.of("avant", "apres") : List.of("apres", "avant")) {
                long t = System.nanoTime();
                executer(g.equals("avant") ? avant : apres);
                String ligne = String.format(Locale.ROOT, "%s,%d,%.2f%n", g, i, (System.nanoTime() - t) / 1e9);
                System.out.print(ligne);
                csv.append(ligne.replace("\r", ""));
                Files.writeString(sortie, csv);
            }
        }
    }

    private static void executer(List<String> commande) throws Exception {
        int code = new ProcessBuilder(commande).redirectErrorStream(true)
                .redirectOutput(ProcessBuilder.Redirect.DISCARD).start().waitFor();
        if (code != 0) throw new IllegalStateException("Echec : " + String.join(" ", commande));
    }
}
