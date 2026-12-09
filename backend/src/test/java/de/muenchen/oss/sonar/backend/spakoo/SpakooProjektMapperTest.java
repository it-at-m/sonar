package de.muenchen.oss.sonar.backend.spakoo;

import static org.assertj.core.api.Assertions.assertThat;

import de.muenchen.oss.sonar.backend.common.Adressart;
import de.muenchen.oss.sonar.backend.common.Nutzung;
import de.muenchen.oss.sonar.backend.spakoo.client.KookvAdresse;
import de.muenchen.oss.sonar.backend.spakoo.client.KookvAdressenperiode;
import de.muenchen.oss.sonar.backend.spakoo.client.KookvFlurstueck;
import de.muenchen.oss.sonar.backend.spakoo.client.KookvNutzungsart;
import de.muenchen.oss.sonar.backend.spakoo.client.KookvResponse;
import de.muenchen.oss.sonar.backend.spakoo.dto.ProjektVorlageAdresseResponseDTO;
import de.muenchen.oss.sonar.backend.spakoo.dto.ProjektVorlageResponseDTO;
import de.muenchen.oss.sonar.backend.stadtbezirk.Stadtbezirk;
import java.time.LocalDate;
import java.util.List;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

class SpakooProjektMapperTest {

    private final SpakooProjektMapper unitUnderTest = new SpakooProjektMapper();

    @Nested
    class ToProjektVorlage {
        @Test
        void givenKookv_thenFillTheVorlage() {
            final KookvResponse kookv = new KookvResponse(
                    "20260330",
                    "20260902",
                    new KookvNutzungsart(List.of("06", "11", ""), ""),
                    List.of(
                            new KookvAdressenperiode(
                                    new KookvAdresse("FINKENBOGEN", "0027", "", "", ""),
                                    new KookvFlurstueck(""),
                                    "017"),
                            new KookvAdressenperiode(
                                    new KookvAdresse("AHORNWINKEL", "0012", "", "", ""),
                                    new KookvFlurstueck(""),
                                    "017")));

            final ProjektVorlageResponseDTO vorlage = unitUnderTest.toProjektVorlage("2507318MMB0300", kookv);

            assertThat(vorlage).isEqualTo(new ProjektVorlageResponseDTO(
                    "2507318MMB0300",
                    Stadtbezirk.BEZIRK_17_OBERGIESING_FASANGARTEN,
                    LocalDate.of(2026, 3, 30),
                    LocalDate.of(2026, 9, 2),
                    List.of(
                            new ProjektVorlageAdresseResponseDTO(Adressart.ADRESSE, "FINKENBOGEN", "27", null, null,
                                    List.of(Nutzung.BAUZAUN, Nutzung.MATERIALLAGERUNG), null),
                            new ProjektVorlageAdresseResponseDTO(Adressart.ADRESSE, "AHORNWINKEL", "12", null, null,
                                    List.of(Nutzung.BAUZAUN, Nutzung.MATERIALLAGERUNG), null))));
        }

        @Test
        void givenEmptySlots_thenDropThem() {
            final KookvResponse kookv = new KookvResponse(
                    "",
                    "",
                    new KookvNutzungsart(List.of(), ""),
                    List.of(
                            new KookvAdressenperiode(
                                    new KookvAdresse("FINKENBOGEN", "0027", "", "", ""),
                                    new KookvFlurstueck(""),
                                    "017"),
                            new KookvAdressenperiode(
                                    new KookvAdresse("", "", "", "", ""),
                                    new KookvFlurstueck(""),
                                    ""),
                            new KookvAdressenperiode(
                                    new KookvAdresse("", "", "", "", ""),
                                    new KookvFlurstueck(""),
                                    "")));

            final ProjektVorlageResponseDTO vorlage = unitUnderTest.toProjektVorlage("2507318MMB0300", kookv);

            assertThat(vorlage.adressen()).extracting(ProjektVorlageAdresseResponseDTO::adresse).containsExactly("FINKENBOGEN");
        }

        @Test
        void givenZeroPaddedHausnummernWithBuchstaben_thenStripTheZerosAndAppendTheBuchstaben() {
            final KookvResponse kookv = new KookvResponse(
                    "",
                    "",
                    new KookvNutzungsart(List.of(), ""),
                    List.of(new KookvAdressenperiode(
                            new KookvAdresse("BIRKENWINKEL", "0043", "a", "0045 ", "b"),
                            new KookvFlurstueck(""),
                            "009")));

            final ProjektVorlageResponseDTO vorlage = unitUnderTest.toProjektVorlage("2508427MMB0300", kookv);

            assertThat(vorlage.adressen().getFirst().hausnummerVon()).isEqualTo("43a");
            assertThat(vorlage.adressen().getFirst().hausnummerBis()).isEqualTo("45b");
        }

        @Test
        void givenFlurstueck_thenFillItWithoutGemarkung() {
            final KookvResponse kookv = new KookvResponse(
                    "",
                    "",
                    new KookvNutzungsart(List.of(), ""),
                    List.of(new KookvAdressenperiode(
                            new KookvAdresse("", "", "", "", ""),
                            new KookvFlurstueck("1234/5"),
                            "009")));

            final ProjektVorlageResponseDTO vorlage = unitUnderTest.toProjektVorlage("2508427MMB0300", kookv);

            assertThat(vorlage.adressen()).containsExactly(
                    new ProjektVorlageAdresseResponseDTO(Adressart.FLURSTUECK, null, null, null, "1234/5", List.of(), null));
        }

        @Test
        void givenAddressesInDifferentStadtbezirke_thenTakeTheStadtbezirkOfTheFirst() {
            final KookvResponse kookv = new KookvResponse(
                    "",
                    "",
                    new KookvNutzungsart(List.of(), ""),
                    List.of(
                            new KookvAdressenperiode(
                                    new KookvAdresse("FINKENBOGEN", "0027", "", "", ""),
                                    new KookvFlurstueck(""),
                                    "017"),
                            new KookvAdressenperiode(
                                    new KookvAdresse("AHORNWINKEL", "0012", "", "", ""),
                                    new KookvFlurstueck(""),
                                    "018")));

            final ProjektVorlageResponseDTO vorlage = unitUnderTest.toProjektVorlage("2507318MMB0300", kookv);

            assertThat(vorlage.stadtbezirk()).isEqualTo(Stadtbezirk.BEZIRK_17_OBERGIESING_FASANGARTEN);
        }

        @Test
        void givenStadtbezirkNummerWithoutStadtbezirk_thenLeaveTheStadtbezirkEmpty() {
            final KookvResponse kookv = new KookvResponse(
                    "",
                    "",
                    new KookvNutzungsart(List.of(), ""),
                    List.of(new KookvAdressenperiode(
                            new KookvAdresse("FINKENBOGEN", "0027", "", "", ""),
                            new KookvFlurstueck(""),
                            "026")));

            final ProjektVorlageResponseDTO vorlage = unitUnderTest.toProjektVorlage("2507318MMB0300", kookv);

            assertThat(vorlage.stadtbezirk()).isNull();
        }

        @Test
        void givenUnknownNutzungsartCode_thenSkipIt() {
            final KookvResponse kookv = new KookvResponse(
                    "",
                    "",
                    new KookvNutzungsart(List.of("99", "06", ""), ""),
                    List.of(new KookvAdressenperiode(
                            new KookvAdresse("FINKENBOGEN", "0027", "", "", ""),
                            new KookvFlurstueck(""),
                            "017")));

            final ProjektVorlageResponseDTO vorlage = unitUnderTest.toProjektVorlage("2507318MMB0300", kookv);

            assertThat(vorlage.adressen().getFirst().nutzungen()).containsExactly(Nutzung.BAUZAUN);
        }

        @Test
        void givenSonstigesWithText_thenKeepTheText() {
            final KookvResponse kookv = new KookvResponse(
                    "",
                    "",
                    new KookvNutzungsart(List.of("15"), "Werbeanlage"),
                    List.of(new KookvAdressenperiode(
                            new KookvAdresse("FINKENBOGEN", "0027", "", "", ""),
                            new KookvFlurstueck(""),
                            "017")));

            final ProjektVorlageResponseDTO vorlage = unitUnderTest.toProjektVorlage("2507318MMB0300", kookv);

            assertThat(vorlage.adressen().getFirst().nutzungen()).containsExactly(Nutzung.SONSTIGES);
            assertThat(vorlage.adressen().getFirst().nutzungSonstiges()).isEqualTo("Werbeanlage");
        }

        @Test
        void givenTextWithoutSonstiges_thenDropTheText() {
            final KookvResponse kookv = new KookvResponse(
                    "",
                    "",
                    new KookvNutzungsart(List.of("06"), "Werbeanlage"),
                    List.of(new KookvAdressenperiode(
                            new KookvAdresse("FINKENBOGEN", "0027", "", "", ""),
                            new KookvFlurstueck(""),
                            "017")));

            final ProjektVorlageResponseDTO vorlage = unitUnderTest.toProjektVorlage("2507318MMB0300", kookv);

            assertThat(vorlage.adressen().getFirst().nutzungSonstiges()).isNull();
        }
    }
}
