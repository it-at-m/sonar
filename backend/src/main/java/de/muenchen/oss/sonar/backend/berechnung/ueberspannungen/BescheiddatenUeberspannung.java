package de.muenchen.oss.sonar.backend.berechnung.ueberspannungen;

import de.muenchen.oss.sonar.backend.berechnung.gebuehren.Mastzahlstufe;
import de.muenchen.oss.sonar.backend.berechnung.gebuehren.Mastzeitindex;
import java.math.BigDecimal;
import java.util.List;

/**
 * One Abschnitt of the Überspannungen of an Adresse as the Bescheid prints it.
 * <p>
 * This record is temporary. It exists for the summary the UI shows, and will be removed.
 * </p>
 *
 * @param posten one entry per Mast of the last Monat of the Abschnitt, charged for every Monat of
 *            the Abschnitt
 */
public record BescheiddatenUeberspannung(
        int monatBeginn,
        int monatEnde,
        int monatDauer,
        String grund,
        String berechnung,
        BigDecimal gebuehr,
        List<Posten> posten) {

    public BescheiddatenUeberspannung {
        posten = List.copyOf(posten);
    }

    public record Posten(
            Mastzahlstufe gebuehrenstufe,
            Mastzeitindex zeitindex,
            BigDecimal gebuehr) {
    }
}
