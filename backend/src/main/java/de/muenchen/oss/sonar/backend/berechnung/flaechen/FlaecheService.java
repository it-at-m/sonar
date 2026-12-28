package de.muenchen.oss.sonar.backend.berechnung.flaechen;

import de.muenchen.oss.sonar.backend.abrechnung.domain.AbrechnungPosition;
import de.muenchen.oss.sonar.backend.common.Zeitraum;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import lombok.AccessLevel;
import lombok.NoArgsConstructor;

@NoArgsConstructor(access = AccessLevel.PRIVATE)
public final class FlaecheService {

    public static Flaeche berechne(final AbrechnungPosition position, final String bezeichnung, final boolean isFromOtherProjekt,
            final LocalDate berechnungsdatum, final LocalDate beginnWochenlauf, final BigDecimal gesamtflaecheVorher) {

        final BigDecimal gesamtflaecheAdresse = withoutTrailingZeros(position.flaeche());
        final BigDecimal gerundeteGesamtflaecheAdresse = gesamtflaecheAdresse.setScale(0, RoundingMode.CEILING);
        final BigDecimal gerundeteFlaecheVorher = gesamtflaecheVorher.setScale(0, RoundingMode.CEILING);

        return new Flaeche(
                bezeichnung,
                position.beginn(),
                Zeitraum.notAfter(position.ende(), berechnungsdatum),
                firstWeek(position.beginn(), beginnWochenlauf),
                gesamtflaecheAdresse,
                gerundeteGesamtflaecheAdresse.subtract(gerundeteFlaecheVorher),
                isFromOtherProjekt);
    }

    private static BigDecimal withoutTrailingZeros(final BigDecimal flaeche) {
        final BigDecimal gekuerzt = flaeche.stripTrailingZeros();
        return gekuerzt.scale() < 0 ? gekuerzt.setScale(0, RoundingMode.UNNECESSARY) : gekuerzt;
    }

    private static int firstWeek(final LocalDate beginn, final LocalDate beginnWochenlauf) {
        return (int) ChronoUnit.WEEKS.between(beginnWochenlauf, beginn) + 1;
    }

    public static boolean hasTakenEffectBy(final Flaeche flaeche, final int woche) {
        return flaeche.ersteWoche() <= woche && flaeche.isInAbrechnungszeitraum();
    }
}
