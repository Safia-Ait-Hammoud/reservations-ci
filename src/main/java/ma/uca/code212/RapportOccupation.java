package ma.uca.code212;

import java.time.Duration;
import java.time.ZoneId;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public final class RapportOccupation {

    private RapportOccupation() {
    }

    private static long dureeMinutes(Reservation r) {
        ZoneId zone = ZoneId.of("Africa/Casablanca");
        return Duration.between(r.debut().atZone(zone), r.fin().atZone(zone)).toMinutes();
    }

    public static Map<String, Long> minutesParMateriel(List<Reservation> reservations) {
        Map<String, Long> resultat = new HashMap<>();
        for (Reservation r : reservations) {
            long minutes = dureeMinutes(r);
            resultat.merge(r.materiel(), minutes, Long::sum);
        }
        return resultat;
    }

    public static String materielLePlusUtilise(List<Reservation> reservations) {
        Map<String, Long> minutes = minutesParMateriel(reservations);
        String meilleur = null;
        long max = -1;
        for (Map.Entry<String, Long> entree : minutes.entrySet()) {
            if (entree.getValue() > max) {
                max = entree.getValue();
                meilleur = entree.getKey();
            }
        }
        return meilleur;
    }

    public static long totalMinutes(List<Reservation> reservations) {
        long total = 0;
        for (Reservation r : reservations) {
            total += dureeMinutes(r);
        }
        return total;
    }

    public static long minutesPour(List<Reservation> reservations, String code) {
        long total = 0;
        for (Reservation r : reservations) {
            if (r.materiel().equals(code)) {
                total += dureeMinutes(r);
            }
        }
        return total;
    }

    public static double moyenneMinutes(List<Reservation> reservations) {
        if (reservations.isEmpty()) {
            return 0;
        }
        return (double) totalMinutes(reservations) / reservations.size();
    }

    public static boolean estSurcharge(List<Reservation> reservations, long seuilMinutes) {
        if (reservations.isEmpty()) {
            return false;
        }
        return totalMinutes(reservations) > seuilMinutes;
    }

    public static String resume(List<Reservation> reservations) {
        if (reservations.isEmpty()) {
            return "Aucune reservation";
        }
        String plusUtilise = materielLePlusUtilise(reservations);
        long total = totalMinutes(reservations);
        return reservations.size() + " reservation(s), " + total
                + " minutes, materiel le plus utilise : " + plusUtilise;
    }
}