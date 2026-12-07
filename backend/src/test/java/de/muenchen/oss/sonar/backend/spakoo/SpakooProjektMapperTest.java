package de.muenchen.oss.sonar.backend.spakoo;

import static org.assertj.core.api.Assertions.assertThat;

import de.muenchen.oss.sonar.backend.common.Adressart;
import de.muenchen.oss.sonar.backend.common.Nutzung;
import de.muenchen.oss.sonar.backend.spakoo.client.KookvResponse;
import de.muenchen.oss.sonar.backend.spakoo.client.KooprResponse;
import de.muenchen.oss.sonar.backend.spakoo.client.KooprResponse.Adressenperiode;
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
        void givenKooprAndKookv_thenFillTheVorlage() {
            final KooprResponse koopr = new KooprResponse(
                    List.of(
                            new Adressenperiode(
                                    new Adressenperiode.Adresse("FINKENBOGEN", "0027", "", "", ""),
                                    new Adressenperiode.Flurstueck(""),
                                    "017"),
                            new Adressenperiode(
                                    new Adressenperiode.Adresse("AHORNWINKEL", "0012", "", "", ""),
                                    new Adressenperiode.Flurstueck(""),
                                    "017")));
            final KookvResponse kookv = new KookvResponse(
                    "20260330",
                    "20260902",
                    new KookvResponse.Nutzungsart(List.of("06", "11", ""), ""));

            final ProjektVorlageResponseDTO vorlage = unitUnderTest.toProjektVorlage("2507318MMB0300", koopr, kookv);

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
            final KooprResponse koopr = new KooprResponse(
                    List.of(
                            new Adressenperiode(
                                    new Adressenperiode.Adresse("FINKENBOGEN", "0027", "", "", ""),
                                    new Adressenperiode.Flurstueck(""),
                                    "017"),
                            new Adressenperiode(
                                    new Adressenperiode.Adresse("", "", "", "", ""),
                                    new Adressenperiode.Flurstueck(""),
                                    ""),
                            new Adressenperiode(
                                    new Adressenperiode.Adresse("", "", "", "", ""),
                                    new Adressenperiode.Flurstueck(""),
                                    "")));

            final ProjektVorlageResponseDTO vorlage = unitUnderTest.toProjektVorlage("2507318MMB0300", koopr, null);

            assertThat(vorlage.adressen()).extracting(ProjektVorlageAdresseResponseDTO::adresse).containsExactly("FINKENBOGEN");
        }

        @Test
        void givenZeroPaddedHausnummernWithBuchstaben_thenStripTheZerosAndAppendTheBuchstaben() {
            final KooprResponse koopr = new KooprResponse(
                    List.of(new Adressenperiode(
                            new Adressenperiode.Adresse("BIRKENWINKEL", "0043", "a", "0045 ", "b"),
                            new Adressenperiode.Flurstueck(""),
                            "009")));

            final ProjektVorlageResponseDTO vorlage = unitUnderTest.toProjektVorlage("2508427MMB0300", koopr, null);

            assertThat(vorlage.adressen().getFirst().hausnummerVon()).isEqualTo("43a");
            assertThat(vorlage.adressen().getFirst().hausnummerBis()).isEqualTo("45b");
        }

        @Test
        void givenFlurstueck_thenFillItWithoutGemarkung() {
            final KooprResponse koopr = new KooprResponse(
                    List.of(new Adressenperiode(
                            new Adressenperiode.Adresse("", "", "", "", ""),
                            new Adressenperiode.Flurstueck("1234/5"),
                            "009")));

            final ProjektVorlageResponseDTO vorlage = unitUnderTest.toProjektVorlage("2508427MMB0300", koopr, null);

            assertThat(vorlage.adressen()).containsExactly(
                    new ProjektVorlageAdresseResponseDTO(Adressart.FLURSTUECK, null, null, null, "1234/5", List.of(), null));
        }

        @Test
        void givenAddressesInDifferentStadtbezirke_thenTakeTheStadtbezirkOfTheFirst() {
            final KooprResponse koopr = new KooprResponse(
                    List.of(
                            new Adressenperiode(
                                    new Adressenperiode.Adresse("FINKENBOGEN", "0027", "", "", ""),
                                    new Adressenperiode.Flurstueck(""),
                                    "017"),
                            new Adressenperiode(
                                    new Adressenperiode.Adresse("AHORNWINKEL", "0012", "", "", ""),
                                    new Adressenperiode.Flurstueck(""),
                                    "018")));

            final ProjektVorlageResponseDTO vorlage = unitUnderTest.toProjektVorlage("2507318MMB0300", koopr, null);

            assertThat(vorlage.stadtbezirk()).isEqualTo(Stadtbezirk.BEZIRK_17_OBERGIESING_FASANGARTEN);
        }

        @Test
        void givenStadtbezirkNummerWithoutStadtbezirk_thenLeaveTheStadtbezirkEmpty() {
            final KooprResponse koopr = new KooprResponse(
                    List.of(new Adressenperiode(
                            new Adressenperiode.Adresse("FINKENBOGEN", "0027", "", "", ""),
                            new Adressenperiode.Flurstueck(""),
                            "026")));

            final ProjektVorlageResponseDTO vorlage = unitUnderTest.toProjektVorlage("2507318MMB0300", koopr, null);

            assertThat(vorlage.stadtbezirk()).isNull();
        }

        @Test
        void givenUnknownNutzungsartCode_thenSkipIt() {
            final KooprResponse koopr = new KooprResponse(
                    List.of(new Adressenperiode(
                            new Adressenperiode.Adresse("FINKENBOGEN", "0027", "", "", ""),
                            new Adressenperiode.Flurstueck(""),
                            "017")));
            final KookvResponse kookv = new KookvResponse(
                    "",
                    "",
                    new KookvResponse.Nutzungsart(List.of("99", "06", ""), ""));

            final ProjektVorlageResponseDTO vorlage = unitUnderTest.toProjektVorlage("2507318MMB0300", koopr, kookv);

            assertThat(vorlage.adressen().getFirst().nutzungen()).containsExactly(Nutzung.BAUZAUN);
        }

        @Test
        void givenSonstigesWithText_thenKeepTheText() {
            final KooprResponse koopr = new KooprResponse(
                    List.of(new Adressenperiode(
                            new Adressenperiode.Adresse("FINKENBOGEN", "0027", "", "", ""),
                            new Adressenperiode.Flurstueck(""),
                            "017")));
            final KookvResponse kookv = new KookvResponse(
                    "",
                    "",
                    new KookvResponse.Nutzungsart(List.of("15"), "Werbeanlage"));

            final ProjektVorlageResponseDTO vorlage = unitUnderTest.toProjektVorlage("2507318MMB0300", koopr, kookv);

            assertThat(vorlage.adressen().getFirst().nutzungen()).containsExactly(Nutzung.SONSTIGES);
            assertThat(vorlage.adressen().getFirst().nutzungSonstiges()).isEqualTo("Werbeanlage");
        }

        @Test
        void givenTextWithoutSonstiges_thenDropTheText() {
            final KooprResponse koopr = new KooprResponse(
                    List.of(new Adressenperiode(
                            new Adressenperiode.Adresse("FINKENBOGEN", "0027", "", "", ""),
                            new Adressenperiode.Flurstueck(""),
                            "017")));
            final KookvResponse kookv = new KookvResponse(
                    "",
                    "",
                    new KookvResponse.Nutzungsart(List.of("06"), "Werbeanlage"));

            final ProjektVorlageResponseDTO vorlage = unitUnderTest.toProjektVorlage("2507318MMB0300", koopr, kookv);

            assertThat(vorlage.adressen().getFirst().nutzungSonstiges()).isNull();
        }

        @Test
        void givenOnlyKookv_thenLeaveTheStadtbezirkAndTheAdressenEmpty() {
            final KookvResponse kookv = new KookvResponse(
                    "20251216",
                    "20261215",
                    new KookvResponse.Nutzungsart(List.of("08", "07"), ""));

            final ProjektVorlageResponseDTO vorlage = unitUnderTest.toProjektVorlage("2508427MMB0300", null, kookv);

            assertThat(vorlage.stadtbezirk()).isNull();
            assertThat(vorlage.abrechnungBeginn()).isEqualTo(LocalDate.of(2025, 12, 16));
            assertThat(vorlage.adressen()).isEmpty();
        }

        @Test
        void givenOnlyKoopr_thenLeaveTheAbrechnungAndTheNutzungenEmpty() {
            final KooprResponse koopr = new KooprResponse(
                    List.of(new Adressenperiode(
                            new Adressenperiode.Adresse("BIRKENWINKEL", "0043", "", "0045", ""),
                            new Adressenperiode.Flurstueck(""),
                            "009")));

            final ProjektVorlageResponseDTO vorlage = unitUnderTest.toProjektVorlage("2508427MMB0300", koopr, null);

            assertThat(vorlage.stadtbezirk()).isEqualTo(Stadtbezirk.BEZIRK_09_NEUHAUSEN_NYMPHENBURG);
            assertThat(vorlage.abrechnungBeginn()).isNull();
            assertThat(vorlage.abrechnungEnde()).isNull();
            assertThat(vorlage.adressen().getFirst().nutzungen()).isEmpty();
        }
    }
}
