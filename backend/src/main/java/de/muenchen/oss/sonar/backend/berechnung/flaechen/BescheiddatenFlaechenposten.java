package de.muenchen.oss.sonar.backend.berechnung.flaechen;

import de.muenchen.oss.sonar.backend.berechnung.gebuehren.Flaechengroessenstufe;
import de.muenchen.oss.sonar.backend.berechnung.gebuehren.Flaechenzeitindex;
import java.math.BigDecimal;
import java.util.List;

public record BescheiddatenFlaechenposten(
        Flaechengroessenstufe gebuehrenstufe,
        Flaechenzeitindex zeitindex,
        boolean aufschlag50prozent,
        int flaecheQm,
        BigDecimal gebuehr,
        List<BescheiddatenFlaechenverteilung> verteilung) {

    public BescheiddatenFlaechenposten {
        verteilung = List.copyOf(verteilung);
    }
}
