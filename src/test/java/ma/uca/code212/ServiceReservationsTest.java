package ma.uca.code212;

import java.time.LocalDateTime;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class ServiceReservationsTest {
    private final ServiceReservations service = new ServiceReservations();
    private final LocalDateTime debut = LocalDateTime.of(2026, 12, 15, 9, 0);

    @Test
    void reservationValideApparaitDansLaListe() {
        var reservation = service.reserver("CAM-01", "Equipe A", debut, debut.plusHours(1));
        assertEquals(1, service.lister().size());
        assertEquals(reservation, service.lister().get(0));
    }

    @Test
    void chevauchementPourLeMemeMaterielEstRefuse() {
        service.reserver("CAM-01", "Equipe A", debut, debut.plusHours(1));
        assertThrows(IllegalStateException.class, () ->
            service.reserver("CAM-01", "Equipe B", debut.plusMinutes(30), debut.plusHours(2)));
    }

    @Test
    void creneauxAdjacentsSontAutorises() {
        service.reserver("CAM-01", "Equipe A", debut, debut.plusHours(1));
        service.reserver("CAM-01", "Equipe B", debut.plusHours(1), debut.plusHours(2));
        assertEquals(2, service.lister().size());
    }

    @Test
    void materielsDistinctsPeuventEtreReservesEnMemeTemps() {
        service.reserver("CAM-01", "Equipe A", debut, debut.plusHours(1));
        service.reserver("VR-01", "Equipe B", debut, debut.plusHours(1));
        assertEquals(2, service.lister().size());
    }

    @Test
    void annulerLibereLeCreneau() {
        var reservation = service.reserver("CAM-01", "Equipe A", debut, debut.plusHours(1));
        assertTrue(service.annuler(reservation.id()));
        assertFalse(service.annuler(reservation.id()));
        assertDoesNotThrow(() -> service.reserver("CAM-01", "Equipe B", debut, debut.plusHours(1)));
    }

    @Test
    void refuseUnMaterielInconnu() {
        assertThrows(IllegalArgumentException.class, () ->
            service.reserver("INCONNU", "Equipe A", debut, debut.plusHours(1)));
    }

    @Test
    void refuseUnCreneauSansDuree() {
        assertThrows(IllegalArgumentException.class, () ->
            service.reserver("CAM-01", "Equipe A", debut, debut));
    }

    @Test
    void refuseUnDemandeurVide() {
        assertThrows(IllegalArgumentException.class, () ->
            service.reserver("CAM-01", " ", debut, debut.plusHours(1)));
    }

    @Test
    void listerParMaterielExclutLesAutresMateriels() {
        service.reserver("CAM-01", "Equipe A", debut, debut.plusHours(1));
        service.reserver("VR-01", "Equipe B", debut, debut.plusHours(1));

        var resultat = service.listerParMateriel("CAM-01");

        assertEquals(1, resultat.size());
        assertEquals("CAM-01", resultat.get(0).materiel());
    }

    @Test
    void listerParMaterielPeutRetournerUneListeVide() {
        assertTrue(service.listerParMateriel("CAM-01").isEmpty());
    }

    private java.util.List<Reservation> toutesLesReservations() {
        var liste = new java.util.ArrayList<Reservation>();
        liste.addAll(service.listerParMateriel("CAM-01"));
        liste.addAll(service.listerParMateriel("VR-01"));
        return liste;
    }

    @Test
    void rapportOccupationCalculeLesMinutes() {
        service.reserver("CAM-01", "A", debut, debut.plusHours(1));
        service.reserver("CAM-01", "B", debut.plusHours(2), debut.plusHours(3));
        service.reserver("VR-01", "C", debut, debut.plusMinutes(30));
        var liste = toutesLesReservations();

        assertEquals(150, RapportOccupation.totalMinutes(liste));
        assertEquals(120L, RapportOccupation.minutesParMateriel(liste).get("CAM-01"));
        assertEquals(120, RapportOccupation.minutesPour(liste, "CAM-01"));
        assertEquals(0, RapportOccupation.minutesPour(liste, "3D-01"));
        assertEquals("CAM-01", RapportOccupation.materielLePlusUtilise(liste));
        assertEquals(50.0, RapportOccupation.moyenneMinutes(liste));
        assertTrue(RapportOccupation.estSurcharge(liste, 100));
        assertFalse(RapportOccupation.estSurcharge(liste, 200));
        assertTrue(RapportOccupation.resume(liste).contains("3 reservation(s)"));
    }

    @Test
    void rapportOccupationGereLaListeVide() {
        var vide = new java.util.ArrayList<Reservation>();

        assertEquals(0.0, RapportOccupation.moyenneMinutes(vide));
        assertFalse(RapportOccupation.estSurcharge(vide, 0));
        assertEquals("Aucune reservation", RapportOccupation.resume(vide));
        assertNull(RapportOccupation.materielLePlusUtilise(vide));
    }
}
