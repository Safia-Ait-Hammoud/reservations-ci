package ma.uca.code212.livraison;

import java.util.List;

/** Règle de décision du déploiement progressif simulé. */
record Analyse(double seuilP95Ms, double seuilErreurs, int dureeSecondes, int minimumRequetes) {

    record Mesure(int requetes, int erreurs, double moyenneMs, double p95Ms) {
        static Mesure de(List<Double> latences, int erreurs) {
            if (latences.isEmpty()) return new Mesure(0, erreurs, 0, 0);
            var triees = latences.stream().sorted().toList();
            int rang = (int) Math.ceil(0.95 * triees.size()) - 1;
            double moyenne = triees.stream().mapToDouble(Double::doubleValue).average().orElse(0);
            return new Mesure(triees.size(), erreurs, moyenne, triees.get(rang));
        }

        double tauxErreurs() {
            return requetes == 0 ? 0 : (double) erreurs / requetes;
        }
    }

    record Decision(boolean acceptee, String motif) {}

    Decision decider(Mesure candidate) {
        if (candidate.requetes() < minimumRequetes) {
            return new Decision(false, "echantillon insuffisant : " + candidate.requetes()
                    + " requetes < " + minimumRequetes);
        }
        if (candidate.tauxErreurs() > seuilErreurs) {
            return new Decision(false, format("taux d'erreurs %.1f %% > %.1f %%",
                    candidate.tauxErreurs() * 100, seuilErreurs * 100));
        }
        if (candidate.p95Ms() > seuilP95Ms) {
            return new Decision(false, format("p95 %.0f ms > seuil %.0f ms", candidate.p95Ms(), seuilP95Ms));
        }
        return new Decision(true, format("p95 %.0f ms <= seuil %.0f ms", candidate.p95Ms(), seuilP95Ms));
    }

    static String format(String modele, Object... valeurs) {
        return String.format(java.util.Locale.ROOT, modele, valeurs);
    }
}
