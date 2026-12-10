package de.muenchen.oss.sonar.backend.spakoo;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import de.muenchen.oss.sonar.backend.common.ForbiddenException;
import de.muenchen.oss.sonar.backend.common.NotFoundException;
import de.muenchen.oss.sonar.backend.projekt.ProjektZugriffService;
import de.muenchen.oss.sonar.backend.spakoo.api.KookvAdresseDto;
import de.muenchen.oss.sonar.backend.spakoo.api.KookvAdressenperiodeDto;
import de.muenchen.oss.sonar.backend.spakoo.api.KookvAntwortDto;
import de.muenchen.oss.sonar.backend.spakoo.api.KookvFlurstueckDto;
import de.muenchen.oss.sonar.backend.spakoo.api.KookvNutzungsartDto;
import de.muenchen.oss.sonar.backend.spakoo.client.SpakooClient;
import de.muenchen.oss.sonar.backend.stadtbezirk.Stadtbezirk;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.Spy;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class SpakooServiceTest {

    @Mock
    private SpakooClient spakooClient;

    @Spy
    private SpakooProjektMapper spakooProjektMapper;

    @Mock
    private ProjektZugriffService projektZugriffService;

    @InjectMocks
    private SpakooService unitUnderTest;

    @Nested
    class GetProjektVorlage {
        @Test
        void givenUnknownProjektnummer_thenThrowNotFoundException() {
            when(spakooClient.findKookv("0000000XXX0000")).thenReturn(Optional.empty());

            assertThatThrownBy(() -> unitUnderTest.getProjektVorlage("0000000XXX0000"))
                    .isInstanceOf(NotFoundException.class);
        }

        @Test
        void givenStadtbezirkOfTheUser_thenReturnTheVorlage() {
            when(spakooClient.findKookv("2507318MMB0300")).thenReturn(Optional.of(new KookvAntwortDto()
                    .datumBeginnVe("20260330")
                    .datumEndeVe("20260902")
                    .nutzungsart(new KookvNutzungsartDto().code(List.of("06", "11")).sonstigesText(""))
                    .adressenperiode(List.of(
                            new KookvAdressenperiodeDto()
                                    .adresse(new KookvAdresseDto().strassenklartext("FINKENBOGEN").hnrVon("0027").buVon("").hnrBis("").buBis(""))
                                    .flurstueck(new KookvFlurstueckDto().flurnr(""))
                                    .stadtbezirk("017")))));

            assertThat(unitUnderTest.getProjektVorlage("2507318MMB0300").stadtbezirk())
                    .isEqualTo(Stadtbezirk.BEZIRK_17_OBERGIESING_FASANGARTEN);
            verify(projektZugriffService).checkZugriffOnStadtbezirk(Stadtbezirk.BEZIRK_17_OBERGIESING_FASANGARTEN);
        }

        @Test
        void givenStadtbezirkOutsideThoseOfTheUser_thenPropagateTheForbiddenException() {
            when(spakooClient.findKookv("2507318MMB0300")).thenReturn(Optional.of(new KookvAntwortDto()
                    .datumBeginnVe("20260330")
                    .datumEndeVe("20260902")
                    .nutzungsart(new KookvNutzungsartDto().code(List.of("06", "11")).sonstigesText(""))
                    .adressenperiode(List.of(
                            new KookvAdressenperiodeDto()
                                    .adresse(new KookvAdresseDto().strassenklartext("FINKENBOGEN").hnrVon("0027").buVon("").hnrBis("").buBis(""))
                                    .flurstueck(new KookvFlurstueckDto().flurnr(""))
                                    .stadtbezirk("017")))));
            doThrow(new ForbiddenException("fremd"))
                    .when(projektZugriffService).checkZugriffOnStadtbezirk(Stadtbezirk.BEZIRK_17_OBERGIESING_FASANGARTEN);

            assertThatThrownBy(() -> unitUnderTest.getProjektVorlage("2507318MMB0300"))
                    .isInstanceOf(ForbiddenException.class);
        }

        @Test
        void givenNoStadtbezirk_thenSkipTheZugriffCheck() {
            when(spakooClient.findKookv("2507318MMB0300")).thenReturn(Optional.of(new KookvAntwortDto()
                    .datumBeginnVe("20260330")
                    .datumEndeVe("20260902")
                    .nutzungsart(new KookvNutzungsartDto().code(List.of("06", "11")).sonstigesText(""))
                    .adressenperiode(List.of(
                            new KookvAdressenperiodeDto()
                                    .adresse(new KookvAdresseDto().strassenklartext("FINKENBOGEN").hnrVon("0027").buVon("").hnrBis("").buBis(""))
                                    .flurstueck(new KookvFlurstueckDto().flurnr(""))
                                    .stadtbezirk("")))));

            assertThat(unitUnderTest.getProjektVorlage("2507318MMB0300").stadtbezirk()).isNull();
            verifyNoInteractions(projektZugriffService);
        }
    }
}
