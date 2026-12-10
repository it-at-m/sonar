package de.muenchen.oss.sonar.backend.berechnung.flaechen;

import java.math.BigDecimal;
import java.util.UUID;

public record BescheiddatenFlaechenverteilung(
        UUID nutzungsobjektId,
        BigDecimal flaecheQm) {
}
