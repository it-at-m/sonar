package de.muenchen.oss.sonar.backend.berechnung.ueberspannungen;

import de.muenchen.oss.sonar.backend.berechnung.gebuehren.Mastzahlstufe;
import de.muenchen.oss.sonar.backend.berechnung.gebuehren.Mastzeitindex;
import java.math.BigDecimal;

public record Mastposten(int rang, Mast mast, int alterInMonaten) {

    public Mastzahlstufe mastzahlstufe() {
        return Mastzahlstufe.from(rang);
    }

    public Mastzeitindex mastzeitindex() {
        return Mastzeitindex.from(alterInMonaten);
    }

    public BigDecimal gebuehr() {
        return mastzahlstufe().gebuehrensatzProMonat(mastzeitindex());
    }
}
