package de.muenchen.oss.sonar.backend.berechnung.flaechen;

import static de.muenchen.oss.sonar.backend.berechnung.gebuehren.Flaechengroessenstufe.STUFE_1;
import static de.muenchen.oss.sonar.backend.berechnung.gebuehren.Flaechengroessenstufe.STUFE_2;
import static de.muenchen.oss.sonar.backend.berechnung.gebuehren.Flaechenzeitindex.ZEITINDEX_1;
import static de.muenchen.oss.sonar.backend.berechnung.gebuehren.Flaechenzeitindex.ZEITINDEX_2;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.tuple;

import de.muenchen.oss.sonar.backend.abrechnung.domain.AbrechnungNutzungsobjekt;
import de.muenchen.oss.sonar.backend.abrechnung.domain.AbrechnungPosition;
import de.muenchen.oss.sonar.backend.common.Adressart;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import org.junit.jupiter.api.Test;

class FlaechenwocheServiceTest {

    private static final LocalDate BEGINN = LocalDate.of(2026, 1, 1);
    private static final LocalDate ENDE = LocalDate.of(2026, 5, 31);

    @Test
    void givenFractionalFlaechenerweiterung_thenChargeTheDifferenceOfRoundedGesamtflaechen() {
        final Flaechenadresse adresse = adresse(false, position(BEGINN, "59.50"), position(LocalDate.of(2026, 4, 2), "79.60"));

        final Flaechenabrechnung abrechnung = FlaechenabrechnungService.berechne(List.of(adresse), List.of(), 15);
        final Flaechenwoche woche = abrechnung.wochen().get(13);

        assertThat(woche.baustellenflaecheQm()).isEqualByComparingTo("79.6");
        assertThat(woche.flaechengroessenstufe()).isEqualTo(STUFE_2);
        assertThat(woche.posten()).extracting(Gebuehrenposten::flaechenzeitindex, Gebuehrenposten::roundedFlaecheQm)
                .containsExactly(tuple(ZEITINDEX_1, 20), tuple(ZEITINDEX_2, 60));
        assertThat(woche.gebuehr()).isEqualByComparingTo("150.00");
        assertThat(abrechnung.abschnitte()).anySatisfy(abschnitt -> {
            assertThat(abschnitt.wocheBeginn()).isEqualTo(14);
            assertThat(abschnitt.berechnung()).contains("20m² (20m²)", "60m² (60m²)");
            assertThat(abschnitt.gebuehr()).isEqualByComparingTo("300.00");
        });
    }

    @Test
    void givenFractionalFlaechenreduzierung_thenReduceTheRoundedContributions() {
        final Flaechenadresse adresse = adresse(false, position(BEGINN, "59.50"), position(LocalDate.of(2026, 4, 2), "79.60"),
                position(LocalDate.of(2026, 4, 9), "39.20"));

        final Flaechenwoche woche = FlaechenwocheService.berechne(List.of(adresse), List.of(), 15);

        assertThat(adresse.flaechen()).extracting(flaeche -> flaeche.flaechenaenderung().toString())
                .containsExactly("60", "20", "-40");
        assertThat(woche.baustellenflaecheQm()).isEqualByComparingTo("39.2");
        assertThat(woche.flaechengroessenstufe()).isEqualTo(STUFE_1);
        assertThat(woche.posten()).extracting(Gebuehrenposten::flaechenzeitindex, Gebuehrenposten::roundedFlaecheQm)
                .containsExactly(tuple(ZEITINDEX_1, 20), tuple(ZEITINDEX_2, 20));
        assertThat(woche.gebuehr()).isEqualByComparingTo("60.00");
    }

    @Test
    void givenDifferentFlaechenWithTheSameRoundedValue_thenKeepTheExistingZeitindex() {
        final Flaechenadresse adresse = adresse(false, position(BEGINN, "59.50"), position(LocalDate.of(2026, 4, 2), "59.90"));

        final Flaechenwoche woche = FlaechenwocheService.berechne(List.of(adresse), List.of(), 14);

        assertThat(adresse.flaechen()).extracting(flaeche -> flaeche.flaechenaenderung().toString()).containsExactly("60", "0");
        assertThat(woche.posten()).extracting(Gebuehrenposten::flaechenzeitindex, Gebuehrenposten::roundedFlaecheQm)
                .containsExactly(tuple(ZEITINDEX_2, 60));
        assertThat(woche.zwischenabrechnungGrund()).contains("Fläche unverändert");
    }

    @Test
    void givenSeveralAdressen_thenCombineExactMeasurementsForTheStufeAndRoundAddressContributions() {
        final Flaechenadresse ohneAufschlag = adresse(false, position(BEGINN, "25.10"));
        final Flaechenadresse mitAufschlag = adresse(true, position(BEGINN, "24.10"));

        final Flaechenwoche woche = FlaechenwocheService.berechne(List.of(ohneAufschlag, mitAufschlag), List.of(), 14);

        assertThat(woche.baustellenflaecheQm()).isEqualByComparingTo("49.2");
        assertThat(woche.flaechengroessenstufe()).isEqualTo(STUFE_1);
        assertThat(woche.posten()).extracting(Gebuehrenposten::isAufschlag50Prozent, Gebuehrenposten::roundedFlaecheQm)
                .containsExactly(tuple(false, 26), tuple(true, 25));
        assertThat(woche.gebuehr()).isEqualByComparingTo("95.25");
    }

    @Test
    void givenFractionalVorgaengerAdresse_thenIncludeItsExactMeasurementOnlyInTheStufe() {
        final Flaechenadresse eigeneAdresse = adresse(false, position(BEGINN, "25.10"));
        final Flaechenadresse vorgaengerAdresse = adresse(false, position(BEGINN, "24.10"));

        final Flaechenwoche woche = FlaechenwocheService.berechne(List.of(eigeneAdresse), List.of(vorgaengerAdresse), 14);

        assertThat(woche.baustellenflaecheQm()).isEqualByComparingTo("49.2");
        assertThat(woche.flaechengroessenstufe()).isEqualTo(STUFE_1);
        assertThat(woche.posten()).extracting(Gebuehrenposten::roundedFlaecheQm).containsExactly(26);
        assertThat(woche.gebuehr()).isEqualByComparingTo("39.00");
    }

    @Test
    void givenCombinedExactMeasurementsAboveTheTierBoundary_thenRoundTheCombinedMeasurementUp() {
        final Flaechenadresse ersteAdresse = adresse(false, position(BEGINN, "25.10"));
        final Flaechenadresse zweiteAdresse = adresse(false, position(BEGINN, "24.91"));

        final Flaechenwoche woche = FlaechenwocheService.berechne(List.of(ersteAdresse, zweiteAdresse), List.of(), 14);

        assertThat(woche.baustellenflaecheQm()).isEqualByComparingTo("50.01");
        assertThat(woche.flaechengroessenstufe()).isEqualTo(STUFE_2);
        assertThat(woche.gebuehr()).isEqualByComparingTo("102.00");
    }

    @Test
    void givenAdresseNotYetActiveOrAlreadyEnded_thenExcludeItsExactMeasurement() {
        final Flaechenadresse adresse = adresse(false, position(LocalDate.of(2026, 4, 2), "59.50"));

        assertThat(FlaechenwocheService.berechne(List.of(adresse), List.of(), 1).baustellenflaecheQm()).isZero();
        assertThat(FlaechenwocheService.berechne(List.of(adresse), List.of(), adresse.letzteWoche() + 1).baustellenflaecheQm()).isZero();
    }

    @Test
    void givenPositionLastingOnlyOneDay_thenUseItsExactMeasurementForTheStufe() {
        final AbrechnungPosition position = new AbrechnungPosition(null, BEGINN, BEGINN, BigDecimal.TEN, BigDecimal.TEN, new BigDecimal("59.50"));
        final Flaechenadresse adresse = adresse(false, position);

        final Flaechenwoche woche = FlaechenwocheService.berechne(List.of(adresse), List.of(), 1);

        assertThat(woche.baustellenflaecheQm()).isEqualByComparingTo("59.5");
        assertThat(woche.flaechengroessenstufe()).isEqualTo(STUFE_2);
        assertThat(woche.posten()).extracting(Gebuehrenposten::roundedFlaecheQm).containsExactly(60);
    }

    private static Flaechenadresse adresse(final boolean aufschlag, final AbrechnungPosition... positionen) {
        final AbrechnungNutzungsobjekt nutzungsobjekt = new AbrechnungNutzungsobjekt(
                null, Adressart.ADRESSE, "Marienplatz", "8", null, null, null, null, null,
                null, null, null, null, aufschlag, List.of(positionen), List.of());
        return FlaechenadresseService.berechne(nutzungsobjekt, List.of(), ENDE, BEGINN);
    }

    private static AbrechnungPosition position(final LocalDate beginn, final String flaeche) {
        return new AbrechnungPosition(null, beginn, ENDE, BigDecimal.TEN, BigDecimal.TEN, new BigDecimal(flaeche));
    }
}
