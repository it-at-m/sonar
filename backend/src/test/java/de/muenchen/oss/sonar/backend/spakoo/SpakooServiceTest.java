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
import de.muenchen.oss.sonar.backend.spakoo.client.KookvResponse;
import de.muenchen.oss.sonar.backend.spakoo.client.KooprResponse;
import de.muenchen.oss.sonar.backend.spakoo.client.KooprResponse.Adressenperiode;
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
import org.springframework.core.task.SyncTaskExecutor;
import org.springframework.core.task.TaskExecutor;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

@ExtendWith(MockitoExtension.class)
class SpakooServiceTest {

    @Mock
    private SpakooClient spakooClient;

    @Spy
    private SpakooProjektMapper spakooProjektMapper;

    @Mock
    private ProjektZugriffService projektZugriffService;

    @Spy
    private TaskExecutor applicationTaskExecutor = new SyncTaskExecutor();

    @InjectMocks
    private SpakooService unitUnderTest;

    @Nested
    class GetProjektVorlage {
        @Test
        void givenNeitherKooprNorKookvKnowsTheProjektnummer_thenThrowNotFoundException() {
            when(spakooClient.findKoopr("0000000XXX0000")).thenReturn(Optional.empty());
            when(spakooClient.findKookv("0000000XXX0000")).thenReturn(Optional.empty());

            assertThatThrownBy(() -> unitUnderTest.getProjektVorlage("0000000XXX0000"))
                    .isInstanceOf(NotFoundException.class);
        }

        @Test
        void givenUnreachableKookv_thenPropagateTheBadGateway() {
            when(spakooClient.findKoopr("2507318MMB0300")).thenReturn(Optional.empty());
            when(spakooClient.findKookv("2507318MMB0300"))
                    .thenThrow(new ResponseStatusException(HttpStatus.BAD_GATEWAY, SpakooClient.MSG_NOT_REACHABLE));

            assertThatThrownBy(() -> unitUnderTest.getProjektVorlage("2507318MMB0300"))
                    .isInstanceOfSatisfying(ResponseStatusException.class,
                            exception -> assertThat(exception.getStatusCode()).isEqualTo(HttpStatus.BAD_GATEWAY));
        }

        @Test
        void givenStadtbezirkOfTheUser_thenReturnTheVorlage() {
            when(spakooClient.findKoopr("2507318MMB0300")).thenReturn(Optional.of(new KooprResponse(
                    List.of(new Adressenperiode(
                            new Adressenperiode.Adresse("FINKENBOGEN", "0027", "", "", ""),
                            new Adressenperiode.Flurstueck(""),
                            "017")))));
            when(spakooClient.findKookv("2507318MMB0300")).thenReturn(Optional.empty());

            assertThat(unitUnderTest.getProjektVorlage("2507318MMB0300").stadtbezirk())
                    .isEqualTo(Stadtbezirk.BEZIRK_17_OBERGIESING_FASANGARTEN);
            verify(projektZugriffService).checkZugriffOnStadtbezirk(Stadtbezirk.BEZIRK_17_OBERGIESING_FASANGARTEN);
        }

        @Test
        void givenStadtbezirkOutsideThoseOfTheUser_thenPropagateTheForbiddenException() {
            when(spakooClient.findKoopr("2507318MMB0300")).thenReturn(Optional.of(new KooprResponse(
                    List.of(new Adressenperiode(
                            new Adressenperiode.Adresse("FINKENBOGEN", "0027", "", "", ""),
                            new Adressenperiode.Flurstueck(""),
                            "017")))));
            when(spakooClient.findKookv("2507318MMB0300")).thenReturn(Optional.empty());
            doThrow(new ForbiddenException("fremd"))
                    .when(projektZugriffService).checkZugriffOnStadtbezirk(Stadtbezirk.BEZIRK_17_OBERGIESING_FASANGARTEN);

            assertThatThrownBy(() -> unitUnderTest.getProjektVorlage("2507318MMB0300"))
                    .isInstanceOf(ForbiddenException.class);
        }

        @Test
        void givenNoStadtbezirk_thenSkipTheZugriffCheck() {
            when(spakooClient.findKoopr("2507318MMB0300")).thenReturn(Optional.empty());
            when(spakooClient.findKookv("2507318MMB0300")).thenReturn(Optional.of(new KookvResponse(
                    "20260330",
                    "20260902",
                    new KookvResponse.Nutzungsart(List.of("06", "11"), ""))));

            assertThat(unitUnderTest.getProjektVorlage("2507318MMB0300").stadtbezirk()).isNull();
            verifyNoInteractions(projektZugriffService);
        }
    }
}
