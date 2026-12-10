package de.muenchen.oss.sonar.backend.berechnung.ueberspannungen;

import de.muenchen.oss.sonar.backend.berechnung.gebuehren.Mastzahlstufe;
import de.muenchen.oss.sonar.backend.berechnung.gebuehren.Mastzeitindex;
import java.math.BigDecimal;

public record BescheiddatenUeberspannungsposten(
        Mastzahlstufe gebuehrenstufe,
        Mastzeitindex zeitindex,
        BigDecimal gebuehr) {
}
