package de.muenchen.oss.sonar.backend.berechnung.ueberspannungen;

import java.time.LocalDate;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * One Adresse as the Überspannungen are charged on it: the Masten overspanning it, in the order
 * they were entered. The Bescheid reports the Überspannungen per Adresse and not per Monat.
 */
public record Ueberspannungsadresse(
        UUID nutzungsobjektId,
        String adressbezeichnung,
        List<Mast> masten,
        int letzterMonat) {

    public Ueberspannungsadresse {
        masten = List.copyOf(masten);
    }

    public Optional<LocalDate> beginn() {
        return masten.stream().map(Mast::beginn).min(Comparator.naturalOrder());
    }

    public Optional<LocalDate> ende() {
        return masten.stream().map(Mast::berechnungsEnde).max(Comparator.naturalOrder());
    }
}
