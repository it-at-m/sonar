package de.muenchen.oss.sonar.backend.spakoo;

import static org.assertj.core.api.Assertions.assertThat;

import de.muenchen.oss.sonar.backend.common.Adressart;
import de.muenchen.oss.sonar.backend.common.Nutzung;
import de.muenchen.oss.sonar.backend.projekt.ProjektArt;
import de.muenchen.oss.sonar.backend.spakoo.api.KookvAdresseDto;
import de.muenchen.oss.sonar.backend.spakoo.api.KookvAdressenperiodeDto;
import de.muenchen.oss.sonar.backend.spakoo.api.KookvAntwortDto;
import de.muenchen.oss.sonar.backend.spakoo.api.KookvFlurstueckDto;
import de.muenchen.oss.sonar.backend.spakoo.api.KookvNutzungsartDto;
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
            final KookvAntwortDto kookv = new KookvAntwortDto()
                    .datumBeginnVe("20260330")
                    .datumEndeVe("20260902")
                    .nutzungsart(new KookvNutzungsartDto().code(List.of("06", "11", "")).sonstigesText(""))
                    .adressenperiode(List.of(
                            new KookvAdressenperiodeDto()
                                    .adresse(new KookvAdresseDto().strassenklartext("FINKENBOGEN").hnrVon("0027").buVon("").hnrBis("").buBis(""))
                                    .flurstueck(new KookvFlurstueckDto().flurnr(""))
                                    .stadtbezirk("017"),
                            new KookvAdressenperiodeDto()
                                    .adresse(new KookvAdresseDto().strassenklartext("AHORNWINKEL").hnrVon("0012").buVon("").hnrBis("").buBis(""))
                                    .flurstueck(new KookvFlurstueckDto().flurnr(""))
                                    .stadtbezirk("017")));

            final ProjektVorlageResponseDTO vorlage = unitUnderTest.toProjektVorlage("2507318MMB0300", kookv);

            assertThat(vorlage).isEqualTo(new ProjektVorlageResponseDTO(
                    "2507318MMB0300", ProjektArt.FLAECHE,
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
            final KookvAntwortDto kookv = new KookvAntwortDto()
                    .datumBeginnVe("")
                    .datumEndeVe("")
                    .nutzungsart(new KookvNutzungsartDto().code(List.of()).sonstigesText(""))
                    .adressenperiode(List.of(
                            new KookvAdressenperiodeDto()
                                    .adresse(new KookvAdresseDto().strassenklartext("FINKENBOGEN").hnrVon("0027").buVon("").hnrBis("").buBis(""))
                                    .flurstueck(new KookvFlurstueckDto().flurnr(""))
                                    .stadtbezirk("017"),
                            new KookvAdressenperiodeDto()
                                    .adresse(new KookvAdresseDto().strassenklartext("").hnrVon("").buVon("").hnrBis("").buBis(""))
                                    .flurstueck(new KookvFlurstueckDto().flurnr(""))
                                    .stadtbezirk(""),
                            new KookvAdressenperiodeDto()
                                    .adresse(new KookvAdresseDto().strassenklartext("").hnrVon("").buVon("").hnrBis("").buBis(""))
                                    .flurstueck(new KookvFlurstueckDto().flurnr(""))
                                    .stadtbezirk("")));

            final ProjektVorlageResponseDTO vorlage = unitUnderTest.toProjektVorlage("2507318MMB0300", kookv);

            assertThat(vorlage.adressen()).extracting(ProjektVorlageAdresseResponseDTO::adresse).containsExactly("FINKENBOGEN");
        }

        @Test
        void givenListsSetToNull_thenTreatThemAsEmpty() {
            final KookvAntwortDto kookv = new KookvAntwortDto()
                    .datumBeginnVe("20260330")
                    .datumEndeVe("20260902")
                    .nutzungsart(new KookvNutzungsartDto().code(null).sonstigesText(""))
                    .adressenperiode(null);

            final ProjektVorlageResponseDTO vorlage = unitUnderTest.toProjektVorlage("2507318MMB0300", kookv);

            assertThat(vorlage).isEqualTo(new ProjektVorlageResponseDTO(
                    "2507318MMB0300", ProjektArt.FLAECHE,
                    null,
                    LocalDate.of(2026, 3, 30),
                    LocalDate.of(2026, 9, 2),
                    List.of()));
        }

        @Test
        void givenZeroPaddedHausnummernWithBuchstaben_thenStripTheZerosAndAppendTheBuchstaben() {
            final KookvAntwortDto kookv = new KookvAntwortDto()
                    .datumBeginnVe("")
                    .datumEndeVe("")
                    .nutzungsart(new KookvNutzungsartDto().code(List.of()).sonstigesText(""))
                    .adressenperiode(List.of(
                            new KookvAdressenperiodeDto()
                                    .adresse(new KookvAdresseDto().strassenklartext("BIRKENWINKEL").hnrVon("0043").buVon("a").hnrBis("0045 ").buBis("b"))
                                    .flurstueck(new KookvFlurstueckDto().flurnr(""))
                                    .stadtbezirk("009")));

            final ProjektVorlageResponseDTO vorlage = unitUnderTest.toProjektVorlage("2508427MMB0300", kookv);

            assertThat(vorlage.adressen().getFirst().hausnummerVon()).isEqualTo("43a");
            assertThat(vorlage.adressen().getFirst().hausnummerBis()).isEqualTo("45b");
        }

        @Test
        void givenFlurstueck_thenFillItWithoutGemarkung() {
            final KookvAntwortDto kookv = new KookvAntwortDto()
                    .datumBeginnVe("")
                    .datumEndeVe("")
                    .nutzungsart(new KookvNutzungsartDto().code(List.of()).sonstigesText(""))
                    .adressenperiode(List.of(
                            new KookvAdressenperiodeDto()
                                    .adresse(new KookvAdresseDto().strassenklartext("").hnrVon("").buVon("").hnrBis("").buBis(""))
                                    .flurstueck(new KookvFlurstueckDto().flurnr("1234/5"))
                                    .stadtbezirk("009")));

            final ProjektVorlageResponseDTO vorlage = unitUnderTest.toProjektVorlage("2508427MMB0300", kookv);

            assertThat(vorlage.adressen()).containsExactly(
                    new ProjektVorlageAdresseResponseDTO(Adressart.FLURSTUECK, null, null, null, "1234/5", List.of(), null));
        }

        @Test
        void givenAddressesInDifferentStadtbezirke_thenTakeTheStadtbezirkOfTheFirst() {
            final KookvAntwortDto kookv = new KookvAntwortDto()
                    .datumBeginnVe("")
                    .datumEndeVe("")
                    .nutzungsart(new KookvNutzungsartDto().code(List.of()).sonstigesText(""))
                    .adressenperiode(List.of(
                            new KookvAdressenperiodeDto()
                                    .adresse(new KookvAdresseDto().strassenklartext("FINKENBOGEN").hnrVon("0027").buVon("").hnrBis("").buBis(""))
                                    .flurstueck(new KookvFlurstueckDto().flurnr(""))
                                    .stadtbezirk("017"),
                            new KookvAdressenperiodeDto()
                                    .adresse(new KookvAdresseDto().strassenklartext("AHORNWINKEL").hnrVon("0012").buVon("").hnrBis("").buBis(""))
                                    .flurstueck(new KookvFlurstueckDto().flurnr(""))
                                    .stadtbezirk("018")));

            final ProjektVorlageResponseDTO vorlage = unitUnderTest.toProjektVorlage("2507318MMB0300", kookv);

            assertThat(vorlage.stadtbezirk()).isEqualTo(Stadtbezirk.BEZIRK_17_OBERGIESING_FASANGARTEN);
        }

        @Test
        void givenStadtbezirkNummerWithoutStadtbezirk_thenLeaveTheStadtbezirkEmpty() {
            final KookvAntwortDto kookv = new KookvAntwortDto()
                    .datumBeginnVe("")
                    .datumEndeVe("")
                    .nutzungsart(new KookvNutzungsartDto().code(List.of()).sonstigesText(""))
                    .adressenperiode(List.of(
                            new KookvAdressenperiodeDto()
                                    .adresse(new KookvAdresseDto().strassenklartext("FINKENBOGEN").hnrVon("0027").buVon("").hnrBis("").buBis(""))
                                    .flurstueck(new KookvFlurstueckDto().flurnr(""))
                                    .stadtbezirk("026")));

            final ProjektVorlageResponseDTO vorlage = unitUnderTest.toProjektVorlage("2507318MMB0300", kookv);

            assertThat(vorlage.stadtbezirk()).isNull();
        }

        @Test
        void givenUnknownNutzungsartCode_thenSkipIt() {
            final KookvAntwortDto kookv = new KookvAntwortDto()
                    .datumBeginnVe("")
                    .datumEndeVe("")
                    .nutzungsart(new KookvNutzungsartDto().code(List.of("99", "06", "")).sonstigesText(""))
                    .adressenperiode(List.of(
                            new KookvAdressenperiodeDto()
                                    .adresse(new KookvAdresseDto().strassenklartext("FINKENBOGEN").hnrVon("0027").buVon("").hnrBis("").buBis(""))
                                    .flurstueck(new KookvFlurstueckDto().flurnr(""))
                                    .stadtbezirk("017")));

            final ProjektVorlageResponseDTO vorlage = unitUnderTest.toProjektVorlage("2507318MMB0300", kookv);

            assertThat(vorlage.adressen().getFirst().nutzungen()).containsExactly(Nutzung.BAUZAUN);
        }

        @Test
        void givenSonstigesWithText_thenKeepTheText() {
            final KookvAntwortDto kookv = new KookvAntwortDto()
                    .datumBeginnVe("")
                    .datumEndeVe("")
                    .nutzungsart(new KookvNutzungsartDto().code(List.of("15")).sonstigesText("Werbeanlage"))
                    .adressenperiode(List.of(
                            new KookvAdressenperiodeDto()
                                    .adresse(new KookvAdresseDto().strassenklartext("FINKENBOGEN").hnrVon("0027").buVon("").hnrBis("").buBis(""))
                                    .flurstueck(new KookvFlurstueckDto().flurnr(""))
                                    .stadtbezirk("017")));

            final ProjektVorlageResponseDTO vorlage = unitUnderTest.toProjektVorlage("2507318MMB0300", kookv);

            assertThat(vorlage.adressen().getFirst().nutzungen()).containsExactly(Nutzung.SONSTIGES);
            assertThat(vorlage.adressen().getFirst().nutzungSonstiges()).isEqualTo("Werbeanlage");
        }

        @Test
        void givenTextWithoutSonstiges_thenDropTheText() {
            final KookvAntwortDto kookv = new KookvAntwortDto()
                    .datumBeginnVe("")
                    .datumEndeVe("")
                    .nutzungsart(new KookvNutzungsartDto().code(List.of("06")).sonstigesText("Werbeanlage"))
                    .adressenperiode(List.of(
                            new KookvAdressenperiodeDto()
                                    .adresse(new KookvAdresseDto().strassenklartext("FINKENBOGEN").hnrVon("0027").buVon("").hnrBis("").buBis(""))
                                    .flurstueck(new KookvFlurstueckDto().flurnr(""))
                                    .stadtbezirk("017")));

            final ProjektVorlageResponseDTO vorlage = unitUnderTest.toProjektVorlage("2507318MMB0300", kookv);

            assertThat(vorlage.adressen().getFirst().nutzungSonstiges()).isNull();
        }

        @Test
        void givenNutzungsartUeberspannungAmongOthers_thenUeberspannungProjektKeepingEveryNutzung() {
            final KookvAntwortDto kookv = new KookvAntwortDto()
                    .datumBeginnVe("")
                    .datumEndeVe("")
                    .nutzungsart(new KookvNutzungsartDto().code(List.of("06", "13", "11")).sonstigesText(""))
                    .adressenperiode(List.of(
                            new KookvAdressenperiodeDto()
                                    .adresse(new KookvAdresseDto().strassenklartext("FINKENBOGEN").hnrVon("0027").buVon("").hnrBis("").buBis(""))
                                    .flurstueck(new KookvFlurstueckDto().flurnr(""))
                                    .stadtbezirk("017"),
                            new KookvAdressenperiodeDto()
                                    .adresse(new KookvAdresseDto().strassenklartext("AHORNWINKEL").hnrVon("0012").buVon("").hnrBis("").buBis(""))
                                    .flurstueck(new KookvFlurstueckDto().flurnr(""))
                                    .stadtbezirk("017")));

            final ProjektVorlageResponseDTO vorlage = unitUnderTest.toProjektVorlage("2507318MMB0300", kookv);

            assertThat(vorlage.projektArt()).isEqualTo(ProjektArt.UEBERSPANNUNG);
            assertThat(vorlage.adressen()).extracting(ProjektVorlageAdresseResponseDTO::nutzungen).containsExactly(
                    List.of(Nutzung.BAUZAUN, Nutzung.MATERIALLAGERUNG, Nutzung.UEBERSPANNUNG),
                    List.of(Nutzung.BAUZAUN, Nutzung.MATERIALLAGERUNG, Nutzung.UEBERSPANNUNG));
        }
    }
}
