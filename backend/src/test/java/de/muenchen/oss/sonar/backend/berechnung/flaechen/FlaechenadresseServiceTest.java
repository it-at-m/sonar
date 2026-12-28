package de.muenchen.oss.sonar.backend.berechnung.flaechen;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.tuple;

import de.muenchen.oss.sonar.backend.abrechnung.domain.AbrechnungNutzungsobjekt;
import de.muenchen.oss.sonar.backend.abrechnung.domain.AbrechnungPosition;
import de.muenchen.oss.sonar.backend.common.Adressart;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

class FlaechenadresseServiceTest {

    @Nested
    class From {

        @Test
        void givenPositionenOutOfOrder_thenNumberTheFlaechenByTheirBeginn() {
            final AbrechnungPosition spaetere = new AbrechnungPosition(null, LocalDate.of(2026, 1, 15), LocalDate.of(2026, 1, 31),
                    BigDecimal.TEN, BigDecimal.TEN, new BigDecimal("150"));
            final AbrechnungPosition fruehere = new AbrechnungPosition(null, LocalDate.of(2026, 1, 1), LocalDate.of(2026, 1, 31),
                    BigDecimal.TEN, BigDecimal.TEN, new BigDecimal("100"));
            final AbrechnungNutzungsobjekt nutzungsobjekt = new AbrechnungNutzungsobjekt(
                    null, Adressart.ADRESSE, "Marienplatz", "8", null, null, null, null, null,
                    null, null, null, null, false, List.of(spaetere, fruehere), List.of());

            final Flaechenadresse adresse = FlaechenadresseService.berechne(nutzungsobjekt, List.of(), LocalDate.of(2026, 12, 31), LocalDate.of(2026, 1, 1));

            assertThat(adresse.flaechen()).extracting(Flaeche::bezeichnung, Flaeche::beginn)
                    .containsExactly(
                            tuple("Position 1", LocalDate.of(2026, 1, 1)),
                            tuple("Position 2", LocalDate.of(2026, 1, 15)));
        }

        @Test
        void givenSeveralPositionen_thenReadEveryFlaecheAsTheGesamtflaecheOfTheAdresse() {
            final AbrechnungPosition erste = new AbrechnungPosition(null, LocalDate.of(2026, 1, 1), LocalDate.of(2026, 1, 31),
                    BigDecimal.TEN, BigDecimal.TEN, new BigDecimal("100"));
            final AbrechnungPosition zweite = new AbrechnungPosition(null, LocalDate.of(2026, 1, 15), LocalDate.of(2026, 1, 31),
                    BigDecimal.TEN, BigDecimal.TEN, new BigDecimal("150"));
            final AbrechnungNutzungsobjekt nutzungsobjekt = new AbrechnungNutzungsobjekt(
                    null, Adressart.ADRESSE, "Marienplatz", "8", null, null, null, null, null,
                    null, null, null, null, false, List.of(erste, zweite), List.of());

            final Flaechenadresse adresse = FlaechenadresseService.berechne(nutzungsobjekt, List.of(), LocalDate.of(2026, 12, 31), LocalDate.of(2026, 1, 1));

            assertThat(adresse.flaechen()).extracting(flaeche -> flaeche.flaechenaenderung().toString())
                    .containsExactly("100", "50");
        }

        @Test
        void givenPositionen_thenEndInTheLatestWocheOfAllFlaechen() {
            final AbrechnungPosition kuerzere = new AbrechnungPosition(null, LocalDate.of(2026, 1, 1), LocalDate.of(2026, 1, 15),
                    BigDecimal.TEN, BigDecimal.TEN, new BigDecimal("100"));
            final AbrechnungPosition laengere = new AbrechnungPosition(null, LocalDate.of(2026, 1, 8), LocalDate.of(2026, 1, 31),
                    BigDecimal.TEN, BigDecimal.TEN, new BigDecimal("150"));
            final AbrechnungNutzungsobjekt nutzungsobjekt = new AbrechnungNutzungsobjekt(
                    null, Adressart.ADRESSE, "Marienplatz", "8", null, null, null, null, null,
                    null, null, null, null, false, List.of(kuerzere, laengere), List.of());

            final Flaechenadresse adresse = FlaechenadresseService.berechne(nutzungsobjekt, List.of(), LocalDate.of(2026, 12, 31), LocalDate.of(2026, 1, 1));

            assertThat(adresse.letzteWoche()).isEqualTo(5);
        }

        @Test
        void givenNutzungsobjekt_thenTakeItsBezeichnungAndItsAufschlag() {
            final AbrechnungPosition position = new AbrechnungPosition(null, LocalDate.of(2026, 1, 1), LocalDate.of(2026, 1, 31),
                    BigDecimal.TEN, BigDecimal.TEN, new BigDecimal("100"));
            final AbrechnungNutzungsobjekt nutzungsobjekt = new AbrechnungNutzungsobjekt(
                    null, Adressart.ADRESSE, "Marienplatz", "8", null, null, null, null, null,
                    null, null, null, null, true, List.of(position), List.of());

            final Flaechenadresse adresse = FlaechenadresseService.berechne(nutzungsobjekt, List.of(), LocalDate.of(2026, 12, 31), LocalDate.of(2026, 1, 1));

            assertThat(adresse.adressbezeichnung()).isEqualTo("Marienplatz 8");
            assertThat(adresse.isAufschlag50Prozent()).isTrue();
        }

        @Test
        void givenNoPositionen_thenHoldNoFlaecheAndNoWoche() {
            final AbrechnungNutzungsobjekt nutzungsobjekt = new AbrechnungNutzungsobjekt(
                    null, Adressart.ADRESSE, "Marienplatz", "8", null, null, null, null, null,
                    null, null, null, null, false, List.of(), List.of());

            final Flaechenadresse adresse = FlaechenadresseService.berechne(nutzungsobjekt, List.of(), LocalDate.of(2026, 12, 31), LocalDate.of(2026, 1, 1));

            assertThat(adresse.flaechen()).isEmpty();
            assertThat(adresse.letzteWoche()).isZero();
        }

        @Test
        void givenVorgaengerPositionWithLessFlaeche_thenStartOnlyTheAdditionalFlaecheAnew() {
            final AbrechnungPosition eigenePosition = new AbrechnungPosition(null, LocalDate.of(2026, 4, 20), LocalDate.of(2026, 6, 28),
                    BigDecimal.TEN, new BigDecimal("40"), new BigDecimal("400"));
            final AbrechnungNutzungsobjekt nutzungsobjekt = new AbrechnungNutzungsobjekt(
                    null, Adressart.ADRESSE, "Musterstrasse", "1", null, null, null, null, null,
                    null, null, null, null, false, List.of(eigenePosition), List.of());
            final AbrechnungPosition vorgaengerPosition = new AbrechnungPosition(null, LocalDate.of(2026, 1, 5), LocalDate.of(2026, 4, 19),
                    BigDecimal.TEN, new BigDecimal("30"), new BigDecimal("300"));

            final Flaechenadresse adresse = FlaechenadresseService.berechne(nutzungsobjekt,
                    List.of(new VorgaengerPosition("2026-0001", vorgaengerPosition)), LocalDate.of(2026, 12, 31), LocalDate.of(2026, 1, 5));

            assertThat(adresse.flaechen()).extracting(flaeche -> flaeche.flaechenaenderung().toString())
                    .containsExactly("300", "100");
        }

        @Test
        void givenFractionalVorgaengerPosition_thenCalculateTheExtensionFromRoundedGesamtflaechen() {
            final AbrechnungPosition eigenePosition = new AbrechnungPosition(null, LocalDate.of(2026, 4, 20), LocalDate.of(2026, 6, 28),
                    BigDecimal.TEN, BigDecimal.TEN, new BigDecimal("79.60"));
            final AbrechnungNutzungsobjekt nutzungsobjekt = new AbrechnungNutzungsobjekt(
                    null, Adressart.ADRESSE, "Musterstrasse", "1", null, null, null, null, null,
                    null, null, null, null, false, List.of(eigenePosition), List.of());
            final AbrechnungPosition vorgaengerPosition = new AbrechnungPosition(null, LocalDate.of(2026, 1, 5), LocalDate.of(2026, 4, 19),
                    BigDecimal.TEN, BigDecimal.TEN, new BigDecimal("59.50"));

            final Flaechenadresse adresse = FlaechenadresseService.berechne(nutzungsobjekt,
                    List.of(new VorgaengerPosition("2026-0001", vorgaengerPosition)), LocalDate.of(2026, 12, 31), LocalDate.of(2026, 1, 5));

            assertThat(adresse.flaechen()).extracting(flaeche -> flaeche.flaechenaenderung().toString())
                    .containsExactly("60", "20");
        }

        @Test
        void givenOwnAndVorgaengerPositionOnTheSameBeginn_thenPutTheOwnOneLast() {
            final AbrechnungPosition eigenePosition = new AbrechnungPosition(null, LocalDate.of(2026, 1, 5), LocalDate.of(2026, 2, 1),
                    BigDecimal.TEN, new BigDecimal("30"), new BigDecimal("300"));
            final AbrechnungNutzungsobjekt nutzungsobjekt = new AbrechnungNutzungsobjekt(
                    null, Adressart.ADRESSE, "Musterstrasse", "1", null, null, null, null, null,
                    null, null, null, null, false, List.of(eigenePosition), List.of());
            final AbrechnungPosition vorgaengerPosition = new AbrechnungPosition(null, LocalDate.of(2026, 1, 5), LocalDate.of(2026, 2, 1),
                    BigDecimal.TEN, new BigDecimal("20"), new BigDecimal("200"));

            final Flaechenadresse adresse = FlaechenadresseService.berechne(nutzungsobjekt,
                    List.of(new VorgaengerPosition("2026-0001", vorgaengerPosition)), LocalDate.of(2026, 12, 31), LocalDate.of(2026, 1, 5));

            assertThat(adresse.flaechen()).extracting(Flaeche::bezeichnung)
                    .containsExactly("Position 1 aus Projekt 2026-0001", "Position 2");
        }
    }

    @Nested
    class IsChargedInOtherProjekt {

        @Test
        void givenVorgaengerPositionBeginningAfterTheBerechnungsdatum_thenKeepChargingHere() {
            final Flaeche eigeneFlaeche = new Flaeche("Position 1", LocalDate.of(2026, 1, 5), LocalDate.of(2026, 2, 28), 1,
                    new BigDecimal("300"), new BigDecimal("300"), false);
            final Flaeche vorgaengerFlaeche = new Flaeche("Position 2 aus Projekt 2026-0001", LocalDate.of(2026, 3, 2),
                    LocalDate.of(2026, 2, 28), 9, new BigDecimal("300"), BigDecimal.ZERO, true);
            final Flaechenadresse adresse = new Flaechenadresse(null, "Musterstrasse 1", false, List.of(eigeneFlaeche, vorgaengerFlaeche), 9);

            assertThat(FlaechenadresseService.isChargedInOtherProjekt(adresse, 9)).isFalse();
        }
    }

    @Nested
    class Beitraege {

        @Test
        void givenSingleFlaeche_thenContributeItsFlaechenaenderung() {
            final Flaeche flaeche = new Flaeche("Position 1", LocalDate.of(2026, 1, 1), LocalDate.of(2026, 1, 31), 1,
                    new BigDecimal("100"), new BigDecimal("100"), false);
            final Flaechenadresse adresse = new Flaechenadresse(null, "Marienplatz 8", false, List.of(flaeche), 5);

            assertThat(FlaechenadresseService.beitraege(adresse, 1)).extracting(beitrag -> beitrag.flaecheQm().toString())
                    .containsExactly("100");
        }

        @Test
        void givenFlaechenreduzierung_thenTakeTheQuadratmeterFromTheFruehereFlaeche() {
            final Flaeche fruehere = new Flaeche("Position 1", LocalDate.of(2026, 1, 1), LocalDate.of(2026, 3, 31), 1,
                    new BigDecimal("100"), new BigDecimal("100"), false);
            final Flaeche reduzierende = new Flaeche("Position 2", LocalDate.of(2026, 1, 29), LocalDate.of(2026, 3, 31), 5,
                    new BigDecimal("60"), new BigDecimal("-40"), false);
            final Flaechenadresse adresse = new Flaechenadresse(null, "Marienplatz 8", false, List.of(fruehere, reduzierende), 13);

            assertThat(FlaechenadresseService.beitraege(adresse, 5)).extracting(beitrag -> beitrag.flaecheQm().toString())
                    .containsExactly("60", "0");
        }

        @Test
        void givenFlaechenreduzierungBeyondTheErsteFlaeche_thenTakeTheRestFromTheNextOne() {
            final Flaeche erste = new Flaeche("Position 1", LocalDate.of(2026, 1, 1), LocalDate.of(2026, 3, 31), 1,
                    new BigDecimal("40"), new BigDecimal("40"), false);
            final Flaeche zweite = new Flaeche("Position 2", LocalDate.of(2026, 1, 15), LocalDate.of(2026, 3, 31), 3,
                    new BigDecimal("100"), new BigDecimal("60"), false);
            final Flaeche reduzierende = new Flaeche("Position 3", LocalDate.of(2026, 1, 29), LocalDate.of(2026, 3, 31), 5,
                    new BigDecimal("20"), new BigDecimal("-80"), false);
            final Flaechenadresse adresse = new Flaechenadresse(null, "Marienplatz 8", false, List.of(erste, zweite, reduzierende), 13);

            assertThat(FlaechenadresseService.beitraege(adresse, 5)).extracting(beitrag -> beitrag.flaecheQm().toString())
                    .containsExactly("0", "20", "0");
        }

        @Test
        void givenWocheBeforeTheFlaechenreduzierung_thenLeaveTheFruehereFlaecheWhole() {
            final Flaeche fruehere = new Flaeche("Position 1", LocalDate.of(2026, 1, 1), LocalDate.of(2026, 3, 31), 1,
                    new BigDecimal("100"), new BigDecimal("100"), false);
            final Flaeche reduzierende = new Flaeche("Position 2", LocalDate.of(2026, 1, 29), LocalDate.of(2026, 3, 31), 5,
                    new BigDecimal("60"), new BigDecimal("-40"), false);
            final Flaechenadresse adresse = new Flaechenadresse(null, "Marienplatz 8", false, List.of(fruehere, reduzierende), 13);

            assertThat(FlaechenadresseService.beitraege(adresse, 4)).extracting(beitrag -> beitrag.flaecheQm().toString())
                    .containsExactly("100", "-40");
        }

        @Test
        void givenWoche_thenPassItAndTheLetzteWocheOfTheAdresseOn() {
            final Flaeche flaeche = new Flaeche("Position 1", LocalDate.of(2026, 1, 1), LocalDate.of(2026, 1, 31), 1,
                    new BigDecimal("100"), new BigDecimal("100"), false);
            final Flaechenadresse adresse = new Flaechenadresse(null, "Marienplatz 8", false, List.of(flaeche), 5);

            assertThat(FlaechenadresseService.beitraege(adresse, 3)).extracting(Flaechenbeitrag::woche, Flaechenbeitrag::letzteWocheAdresse)
                    .containsExactly(tuple(3, 5));
        }
    }
}
