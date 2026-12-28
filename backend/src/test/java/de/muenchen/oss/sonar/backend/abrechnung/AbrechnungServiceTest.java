package de.muenchen.oss.sonar.backend.abrechnung;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import de.muenchen.oss.sonar.backend.abrechnung.domain.Abrechnung;
import de.muenchen.oss.sonar.backend.abrechnung.domain.AbrechnungMast;
import de.muenchen.oss.sonar.backend.abrechnung.domain.AbrechnungNutzungsobjekt;
import de.muenchen.oss.sonar.backend.abrechnung.domain.AbrechnungPosition;
import de.muenchen.oss.sonar.backend.abrechnung.domain.AbrechnungVersion;
import de.muenchen.oss.sonar.backend.abrechnung.domain.Abrechnungsanschluss;
import de.muenchen.oss.sonar.backend.berechnung.BerechnungService;
import de.muenchen.oss.sonar.backend.berechnung.domain.Berechnungsergebnis;
import de.muenchen.oss.sonar.backend.berechnung.domain.VorgaengerProjekt;
import de.muenchen.oss.sonar.backend.common.Adressart;
import de.muenchen.oss.sonar.backend.common.AdressdatenEmbeddable;
import de.muenchen.oss.sonar.backend.common.BadRequestException;
import de.muenchen.oss.sonar.backend.common.ConflictException;
import de.muenchen.oss.sonar.backend.common.ForbiddenException;
import de.muenchen.oss.sonar.backend.common.NotFoundException;
import de.muenchen.oss.sonar.backend.common.Nutzung;
import de.muenchen.oss.sonar.backend.pdf.PdfService;
import de.muenchen.oss.sonar.backend.projekt.ProjektService;
import de.muenchen.oss.sonar.backend.projekt.ProjektZugriffService;
import de.muenchen.oss.sonar.backend.projekt.VorgaengerService;
import de.muenchen.oss.sonar.backend.projekt.domain.LinkedProjekt;
import de.muenchen.oss.sonar.backend.projekt.domain.Projekt;
import de.muenchen.oss.sonar.backend.stadtbezirk.Stadtbezirk;
import de.muenchen.oss.sonar.backend.widerspruch.WiderspruchEntity;
import de.muenchen.oss.sonar.backend.widerspruch.domain.Widerspruch;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mapstruct.factory.Mappers;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.Spy;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;

@ExtendWith(MockitoExtension.class)
class AbrechnungServiceTest {

    private static final UUID PROJEKT_ID = UUID.randomUUID();
    private static final LocalDate VON = LocalDate.of(2026, 1, 1);
    private static final LocalDate BIS = LocalDate.of(2026, 3, 31);

    private static final Sort DEFAULT_SORT = Sort.by(Sort.Direction.DESC, "zeitraumVon", "id");

    @Mock
    private AbrechnungRepository abrechnungRepository;

    @Mock
    private ProjektService projektService;

    @Mock
    private ProjektZugriffService projektZugriffService;

    @Mock
    private VorgaengerService vorgaengerService;

    @Mock
    private NutzungsobjektService nutzungsobjektService;

    @Mock
    private BerechnungService berechnungService;

    @Mock
    private PdfService pdfService;

    @Spy
    private final AbrechnungEntityMapper abrechnungEntityMapper = Mappers.getMapper(AbrechnungEntityMapper.class);

    @InjectMocks
    private AbrechnungService unitUnderTest;

    @Nested
    class GetAbrechnungenPage {

        private Sort captureRequestedSort(final List<AbrechnungSortBy> sortBy, final List<Sort.Direction> directions) {
            final ArgumentCaptor<Pageable> pageRequestCaptor = ArgumentCaptor.forClass(Pageable.class);
            when(abrechnungRepository.findNewestVersionsByProjektId(eq(PROJEKT_ID), any(Pageable.class)))
                    .thenReturn(new PageImpl<>(List.of()));

            unitUnderTest.getAbrechnungenOfProjekt(PROJEKT_ID, 0, 10, sortBy, directions);

            verify(abrechnungRepository).findNewestVersionsByProjektId(eq(PROJEKT_ID), pageRequestCaptor.capture());
            return pageRequestCaptor.getValue().getSort();
        }

        @Test
        void givenPageNumberAndPageSize_thenReturnPageOfAbrechnungen() {
            final Pageable pageRequest = PageRequest.of(0, 10, DEFAULT_SORT);

            final AbrechnungPositionEntity erstePosition = new AbrechnungPositionEntity();
            erstePosition.setBeginn(VON);
            erstePosition.setEnde(BIS);
            erstePosition.setLaenge(new BigDecimal("12.00"));
            erstePosition.setBreite(new BigDecimal("3.00"));
            erstePosition.setFlaeche(new BigDecimal("36.00"));

            final NutzungsobjektEntity erstesNutzungsobjekt = new NutzungsobjektEntity();
            erstesNutzungsobjekt.setId(UUID.randomUUID());
            erstesNutzungsobjekt.setAufschlag50prozent(true);

            final AdressdatenEmbeddable ersteAdressdaten = erstesNutzungsobjekt.getAdressdaten();
            ersteAdressdaten.setArt(Adressart.ADRESSE);
            ersteAdressdaten.setAdresse("Marienplatz");
            ersteAdressdaten.setHausnummerVon("8");
            erstesNutzungsobjekt.addNutzung(Nutzung.BAUZAUN);

            final AbrechnungEntity ersteAbrechnung = new AbrechnungEntity();
            ersteAbrechnung.setId(UUID.randomUUID());
            ersteAbrechnung.setProjektId(PROJEKT_ID);
            ersteAbrechnung.setGeschaeftspartnerId("1000000001");
            ersteAbrechnung.setZeitraumVon(VON);
            ersteAbrechnung.setZeitraumBis(BIS);
            ersteAbrechnung.setAbrechnungsArt(AbrechnungsArt.ENDABRECHNUNG);
            erstePosition.setNutzungsobjekt(erstesNutzungsobjekt);
            ersteAbrechnung.addNutzungsobjekt(erstesNutzungsobjekt);
            ersteAbrechnung.addPosition(erstePosition);

            final AbrechnungPositionEntity zweitePosition = new AbrechnungPositionEntity();
            zweitePosition.setBeginn(VON);
            zweitePosition.setEnde(BIS);
            zweitePosition.setLaenge(new BigDecimal("12.00"));
            zweitePosition.setBreite(new BigDecimal("3.00"));
            zweitePosition.setFlaeche(new BigDecimal("36.00"));

            final NutzungsobjektEntity zweitesNutzungsobjekt = new NutzungsobjektEntity();
            zweitesNutzungsobjekt.setId(UUID.randomUUID());
            zweitesNutzungsobjekt.setAufschlag50prozent(true);

            final AdressdatenEmbeddable zweiteAdressdaten = zweitesNutzungsobjekt.getAdressdaten();
            zweiteAdressdaten.setArt(Adressart.ADRESSE);
            zweiteAdressdaten.setAdresse("Marienplatz");
            zweiteAdressdaten.setHausnummerVon("8");
            zweitesNutzungsobjekt.addNutzung(Nutzung.BAUZAUN);

            final AbrechnungEntity zweiteAbrechnung = new AbrechnungEntity();
            zweiteAbrechnung.setId(UUID.randomUUID());
            zweiteAbrechnung.setProjektId(PROJEKT_ID);
            zweiteAbrechnung.setGeschaeftspartnerId("1000000002");
            zweiteAbrechnung.setZeitraumVon(VON);
            zweiteAbrechnung.setZeitraumBis(BIS);
            zweiteAbrechnung.setAbrechnungsArt(AbrechnungsArt.ZWISCHENABRECHNUNG);
            zweitePosition.setNutzungsobjekt(zweitesNutzungsobjekt);
            zweiteAbrechnung.addNutzungsobjekt(zweitesNutzungsobjekt);
            zweiteAbrechnung.addPosition(zweitePosition);

            final List<AbrechnungEntity> abrechnungen = List.of(ersteAbrechnung, zweiteAbrechnung);

            when(abrechnungRepository.findNewestVersionsByProjektId(PROJEKT_ID, pageRequest))
                    .thenReturn(new PageImpl<>(abrechnungen, pageRequest, abrechnungen.size()));

            final Page<Abrechnung> result = unitUnderTest.getAbrechnungenOfProjekt(PROJEKT_ID, 0, 10, null, null);

            assertThat(result.getTotalElements()).isEqualTo(abrechnungen.size());
            assertThat(result.getContent()).hasSize(2);
            assertThat(result.getContent().getFirst().projektId()).isEqualTo(PROJEKT_ID);
            assertThat(result.getContent().getFirst().abrechnungsArt()).isEqualTo(AbrechnungsArt.ENDABRECHNUNG);
            assertThat(result.getContent().getFirst().nutzungsobjekte()).hasSize(1);
        }

        @Test
        void givenOneAbrechnungWithWiderspruch_thenMarkOnlyThatOne() {
            final AbrechnungPositionEntity position = new AbrechnungPositionEntity();
            position.setBeginn(VON);
            position.setEnde(BIS);
            position.setLaenge(new BigDecimal("12.00"));
            position.setBreite(new BigDecimal("3.00"));
            position.setFlaeche(new BigDecimal("36.00"));

            final NutzungsobjektEntity nutzungsobjekt = new NutzungsobjektEntity();
            nutzungsobjekt.setId(UUID.randomUUID());
            nutzungsobjekt.setAufschlag50prozent(true);

            final AdressdatenEmbeddable adressdaten = nutzungsobjekt.getAdressdaten();
            adressdaten.setArt(Adressart.ADRESSE);
            adressdaten.setAdresse("Marienplatz");
            adressdaten.setHausnummerVon("8");
            nutzungsobjekt.addNutzung(Nutzung.BAUZAUN);

            final AbrechnungEntity mitWiderspruch = new AbrechnungEntity();
            mitWiderspruch.setId(UUID.randomUUID());
            mitWiderspruch.setProjektId(PROJEKT_ID);
            mitWiderspruch.setGeschaeftspartnerId("1000000001");
            mitWiderspruch.setZeitraumVon(VON);
            mitWiderspruch.setZeitraumBis(BIS);
            mitWiderspruch.setAbrechnungsArt(AbrechnungsArt.ENDABRECHNUNG);
            position.setNutzungsobjekt(nutzungsobjekt);
            mitWiderspruch.addNutzungsobjekt(nutzungsobjekt);
            mitWiderspruch.addPosition(position);

            final WiderspruchEntity widerspruch = new WiderspruchEntity();
            widerspruch.setId(UUID.randomUUID());
            widerspruch.setDatumEingang(LocalDate.of(2026, 4, 1));
            mitWiderspruch.setWiderspruch(widerspruch);

            final AbrechnungPositionEntity anderePosition = new AbrechnungPositionEntity();
            anderePosition.setBeginn(VON);
            anderePosition.setEnde(BIS);
            anderePosition.setLaenge(new BigDecimal("12.00"));
            anderePosition.setBreite(new BigDecimal("3.00"));
            anderePosition.setFlaeche(new BigDecimal("36.00"));

            final NutzungsobjektEntity anderesNutzungsobjekt = new NutzungsobjektEntity();
            anderesNutzungsobjekt.setId(UUID.randomUUID());
            anderesNutzungsobjekt.setAufschlag50prozent(true);

            final AdressdatenEmbeddable andereAdressdaten = anderesNutzungsobjekt.getAdressdaten();
            andereAdressdaten.setArt(Adressart.ADRESSE);
            andereAdressdaten.setAdresse("Sendlinger Straße");
            andereAdressdaten.setHausnummerVon("1");
            anderesNutzungsobjekt.addNutzung(Nutzung.BAUZAUN);

            final AbrechnungEntity ohneWiderspruch = new AbrechnungEntity();
            ohneWiderspruch.setId(UUID.randomUUID());
            ohneWiderspruch.setProjektId(PROJEKT_ID);
            ohneWiderspruch.setGeschaeftspartnerId("1000000002");
            ohneWiderspruch.setZeitraumVon(VON);
            ohneWiderspruch.setZeitraumBis(BIS);
            ohneWiderspruch.setAbrechnungsArt(AbrechnungsArt.ENDABRECHNUNG);
            anderePosition.setNutzungsobjekt(anderesNutzungsobjekt);
            ohneWiderspruch.addNutzungsobjekt(anderesNutzungsobjekt);
            ohneWiderspruch.addPosition(anderePosition);

            final Pageable pageRequest = PageRequest.of(0, 10, DEFAULT_SORT);
            final List<AbrechnungEntity> abrechnungen = List.of(mitWiderspruch, ohneWiderspruch);

            when(abrechnungRepository.findNewestVersionsByProjektId(PROJEKT_ID, pageRequest))
                    .thenReturn(new PageImpl<>(abrechnungen, pageRequest, abrechnungen.size()));

            final Page<Abrechnung> result = unitUnderTest.getAbrechnungenOfProjekt(PROJEKT_ID, 0, 10, null, null);

            assertThat(result.getContent()).extracting(Abrechnung::isWiderspruchVorhanden).containsExactly(true, false);
        }

        @Test
        void givenAbrechnungCarriedForward_thenReportItsVersionWithoutANewerVersion() {
            final AbrechnungPositionEntity position = new AbrechnungPositionEntity();
            position.setBeginn(VON);
            position.setEnde(BIS);
            position.setLaenge(new BigDecimal("12.00"));
            position.setBreite(new BigDecimal("3.00"));
            position.setFlaeche(new BigDecimal("36.00"));

            final NutzungsobjektEntity nutzungsobjekt = new NutzungsobjektEntity();
            nutzungsobjekt.setId(UUID.randomUUID());
            nutzungsobjekt.setAufschlag50prozent(true);

            final AdressdatenEmbeddable adressdaten = nutzungsobjekt.getAdressdaten();
            adressdaten.setArt(Adressart.ADRESSE);
            adressdaten.setAdresse("Marienplatz");
            adressdaten.setHausnummerVon("8");
            nutzungsobjekt.addNutzung(Nutzung.BAUZAUN);

            final UUID vorgaengerId = UUID.randomUUID();
            final AbrechnungEntity neueste = new AbrechnungEntity();
            neueste.setId(UUID.randomUUID());
            neueste.setProjektId(PROJEKT_ID);
            neueste.setVersionsnummer(2);
            neueste.setVorgaengerAbrechnungId(vorgaengerId);
            neueste.setGeschaeftspartnerId("1000000001");
            neueste.setZeitraumVon(VON);
            neueste.setZeitraumBis(BIS);
            neueste.setAbrechnungsArt(AbrechnungsArt.ENDABRECHNUNG);
            position.setNutzungsobjekt(nutzungsobjekt);
            neueste.addNutzungsobjekt(nutzungsobjekt);
            neueste.addPosition(position);

            final Pageable pageRequest = PageRequest.of(0, 10, DEFAULT_SORT);
            final List<AbrechnungEntity> abrechnungen = List.of(neueste);

            when(abrechnungRepository.findNewestVersionsByProjektId(PROJEKT_ID, pageRequest))
                    .thenReturn(new PageImpl<>(abrechnungen, pageRequest, abrechnungen.size()));

            final Page<Abrechnung> result = unitUnderTest.getAbrechnungenOfProjekt(PROJEKT_ID, 0, 10, null, null);

            assertThat(result.getContent().getFirst().versionsnummer()).isEqualTo(2);
            assertThat(result.getContent().getFirst().vorgaengerAbrechnungId()).isEqualTo(vorgaengerId);
            assertThat(result.getContent().getFirst().neuereVersionVorhanden()).isFalse();
        }

        @Test
        void givenProjektOutsideTheStadtbezirkeOfTheUser_thenThrowForbiddenWithoutLoadingAbrechnungen() {
            doThrow(new ForbiddenException("forbidden")).when(projektZugriffService).checkZugriffOnProjekt(PROJEKT_ID);

            assertThatThrownBy(() -> unitUnderTest.getAbrechnungenOfProjekt(PROJEKT_ID, 0, 10, null, null))
                    .isInstanceOf(ForbiddenException.class);
            verify(abrechnungRepository, never()).findNewestVersionsByProjektId(any(UUID.class), any(Pageable.class));
        }

        @Test
        void givenNoSort_thenSortByZeitraumVonDescendingWithIdAsTiebreaker() {
            assertThat(captureRequestedSort(null, null)).isEqualTo(DEFAULT_SORT);
        }

        @Test
        void givenEmptySort_thenSortByZeitraumVonDescendingWithIdAsTiebreaker() {
            assertThat(captureRequestedSort(List.of(), List.of())).isEqualTo(DEFAULT_SORT);
        }

        @Test
        void givenSortByAndDirection_thenSortByThatColumnWithIdAsTiebreaker() {
            assertThat(captureRequestedSort(List.of(AbrechnungSortBy.ABRECHNUNGS_ART), List.of(Sort.Direction.ASC)))
                    .isEqualTo(Sort.by(Sort.Direction.ASC, "abrechnungsArt", "id"));
        }

        @Test
        void givenSortByWithoutDirection_thenKeepTheDefaultDirection() {
            assertThat(captureRequestedSort(List.of(AbrechnungSortBy.ZEITRAUM_BIS), null))
                    .isEqualTo(Sort.by(Sort.Direction.DESC, "zeitraumBis", "id"));
        }

        @Test
        void givenDirectionWithoutSortBy_thenKeepTheDefaultColumn() {
            assertThat(captureRequestedSort(null, List.of(Sort.Direction.ASC)))
                    .isEqualTo(Sort.by(Sort.Direction.ASC, "zeitraumVon", "id"));
        }

        @Test
        void givenSeveralColumns_thenOrderByAllOfThemInTheGivenOrder() {
            final List<AbrechnungSortBy> sortBy = List.of(AbrechnungSortBy.GESCHAEFTSPARTNER_ID, AbrechnungSortBy.ZEITRAUM_VON);
            final List<Sort.Direction> directions = List.of(Sort.Direction.ASC, Sort.Direction.DESC);

            assertThat(captureRequestedSort(sortBy, directions))
                    .isEqualTo(Sort.by(
                            new Sort.Order(Sort.Direction.ASC, "geschaeftspartnerId"),
                            new Sort.Order(Sort.Direction.DESC, "zeitraumVon"),
                            new Sort.Order(Sort.Direction.DESC, "id")));
        }

        @Test
        void givenFewerDirectionsThanColumns_thenOrderTheRemainingColumnsByTheDefaultDirection() {
            final List<AbrechnungSortBy> sortBy = List.of(AbrechnungSortBy.ABRECHNUNGS_ART, AbrechnungSortBy.ZEITRAUM_BIS);
            final List<Sort.Direction> directions = List.of(Sort.Direction.ASC);

            assertThat(captureRequestedSort(sortBy, directions))
                    .isEqualTo(Sort.by(
                            new Sort.Order(Sort.Direction.ASC, "abrechnungsArt"),
                            new Sort.Order(Sort.Direction.DESC, "zeitraumBis"),
                            new Sort.Order(Sort.Direction.DESC, "id")));
        }

        @Test
        void givenBlankColumn_thenIgnoreItTogetherWithItsDirection() {
            final List<AbrechnungSortBy> sortBy = Arrays.asList(AbrechnungSortBy.ABRECHNUNGS_ART, null);
            final List<Sort.Direction> directions = List.of(Sort.Direction.ASC, Sort.Direction.DESC);

            assertThat(captureRequestedSort(sortBy, directions))
                    .isEqualTo(Sort.by(Sort.Direction.ASC, "abrechnungsArt", "id"));
        }

        @Test
        void givenOnlyBlankColumns_thenKeepTheDefaultColumn() {
            final List<AbrechnungSortBy> sortBy = Arrays.asList((AbrechnungSortBy) null);
            final List<Sort.Direction> directions = List.of(Sort.Direction.ASC);

            assertThat(captureRequestedSort(sortBy, directions))
                    .isEqualTo(Sort.by(Sort.Direction.ASC, "zeitraumVon", "id"));
        }

        @Test
        void givenBlankDirection_thenKeepTheDefaultDirection() {
            final List<AbrechnungSortBy> sortBy = List.of(AbrechnungSortBy.ABRECHNUNGS_ART);
            final List<Sort.Direction> directions = Arrays.asList((Sort.Direction) null);

            assertThat(captureRequestedSort(sortBy, directions))
                    .isEqualTo(Sort.by(Sort.Direction.DESC, "abrechnungsArt", "id"));
        }

        @Test
        void givenRepeatedColumn_thenOrderByItOnlyAtItsFirstPosition() {
            final List<AbrechnungSortBy> sortBy = List.of(AbrechnungSortBy.ZEITRAUM_VON, AbrechnungSortBy.ABRECHNUNGS_ART,
                    AbrechnungSortBy.ZEITRAUM_VON);
            final List<Sort.Direction> directions = List.of(Sort.Direction.ASC, Sort.Direction.DESC, Sort.Direction.ASC);

            assertThat(captureRequestedSort(sortBy, directions))
                    .isEqualTo(Sort.by(
                            new Sort.Order(Sort.Direction.ASC, "zeitraumVon"),
                            new Sort.Order(Sort.Direction.DESC, "abrechnungsArt"),
                            new Sort.Order(Sort.Direction.DESC, "id")));
        }

        @Test
        void givenEveryColumnRepeated_thenOrderByEachOfThemOnce() {
            final List<AbrechnungSortBy> sortBy = List.of(AbrechnungSortBy.ZEITRAUM_VON, AbrechnungSortBy.ZEITRAUM_BIS,
                    AbrechnungSortBy.ABRECHNUNGS_ART, AbrechnungSortBy.GESCHAEFTSPARTNER_ID, AbrechnungSortBy.ZEITRAUM_VON,
                    AbrechnungSortBy.ZEITRAUM_BIS);

            assertThat(captureRequestedSort(sortBy, null))
                    .isEqualTo(Sort.by(Sort.Direction.DESC, "zeitraumVon", "zeitraumBis", "abrechnungsArt", "geschaeftspartnerId", "id"));
        }

        @Test
        void givenMoreDirectionsThanColumns_thenIgnoreTheSurplus() {
            final List<AbrechnungSortBy> sortBy = List.of(AbrechnungSortBy.ZEITRAUM_BIS);
            final List<Sort.Direction> directions = List.of(Sort.Direction.ASC, Sort.Direction.DESC);

            assertThat(captureRequestedSort(sortBy, directions))
                    .isEqualTo(Sort.by(Sort.Direction.ASC, "zeitraumBis", "id"));
        }
    }

    @Nested
    class GetVorgaengerProjekte {

        @Test
        void givenVorgaenger_thenRequestAllItsNewestVersionsOrderedByZeitraumVonAndId() {
            final UUID vorgaengerProjektId = UUID.randomUUID();
            final Projekt projekt = new Projekt(PROJEKT_ID, "2026-0002", Stadtbezirk.BEZIRK_01_ALTSTADT_LEHEL, VON, BIS, BigDecimal.ZERO, List.of(),
                    vorgaengerProjektId, List.of(new LinkedProjekt(vorgaengerProjektId, "2026-0001")), List.of(), false, false);
            final ArgumentCaptor<Pageable> pageableCaptor = ArgumentCaptor.forClass(Pageable.class);
            when(abrechnungRepository.findNewestVersionsByProjektId(eq(vorgaengerProjektId), any(Pageable.class)))
                    .thenReturn(new PageImpl<>(List.of()));

            unitUnderTest.getVorgaengerProjekte(projekt);

            verify(abrechnungRepository).findNewestVersionsByProjektId(eq(vorgaengerProjektId), pageableCaptor.capture());
            assertThat(pageableCaptor.getValue().isUnpaged()).isTrue();
            assertThat(pageableCaptor.getValue().getSort()).isEqualTo(Sort.by(Sort.Direction.ASC, "zeitraumVon", "id"));
        }

        @Test
        void givenVorgaengerWithSeveralAbrechnungen_thenReturnTheNutzungsobjekteOfAllOfThemWithTheirPositionen() {
            final UUID vorgaengerProjektId = UUID.randomUUID();

            final AbrechnungPositionEntity erstePosition = new AbrechnungPositionEntity();
            erstePosition.setBeginn(VON);
            erstePosition.setEnde(BIS);
            erstePosition.setLaenge(new BigDecimal("12.00"));
            erstePosition.setBreite(new BigDecimal("3.00"));
            erstePosition.setFlaeche(new BigDecimal("36.00"));

            final NutzungsobjektEntity erstesNutzungsobjekt = new NutzungsobjektEntity();
            erstesNutzungsobjekt.setId(UUID.randomUUID());
            erstesNutzungsobjekt.getAdressdaten().setArt(Adressart.ADRESSE);
            erstesNutzungsobjekt.getAdressdaten().setAdresse("Marienplatz");
            erstesNutzungsobjekt.getAdressdaten().setHausnummerVon("8");

            final AbrechnungEntity ersteAbrechnung = new AbrechnungEntity();
            ersteAbrechnung.setId(UUID.randomUUID());
            ersteAbrechnung.setProjektId(vorgaengerProjektId);
            ersteAbrechnung.setVersionsnummer(1);
            ersteAbrechnung.setGeschaeftspartnerId("1000000001");
            ersteAbrechnung.setZeitraumVon(VON);
            ersteAbrechnung.setZeitraumBis(BIS);
            ersteAbrechnung.setAbrechnungsArt(AbrechnungsArt.ENDABRECHNUNG);
            erstePosition.setNutzungsobjekt(erstesNutzungsobjekt);
            ersteAbrechnung.addNutzungsobjekt(erstesNutzungsobjekt);
            ersteAbrechnung.addPosition(erstePosition);

            final AbrechnungPositionEntity zweitePosition = new AbrechnungPositionEntity();
            zweitePosition.setBeginn(VON);
            zweitePosition.setEnde(BIS);
            zweitePosition.setLaenge(new BigDecimal("15.00"));
            zweitePosition.setBreite(new BigDecimal("3.00"));
            zweitePosition.setFlaeche(new BigDecimal("45.00"));

            final NutzungsobjektEntity zweitesNutzungsobjekt = new NutzungsobjektEntity();
            zweitesNutzungsobjekt.setId(UUID.randomUUID());
            zweitesNutzungsobjekt.getAdressdaten().setArt(Adressart.ADRESSE);
            zweitesNutzungsobjekt.getAdressdaten().setAdresse("Sendlinger Straße");
            zweitesNutzungsobjekt.getAdressdaten().setHausnummerVon("1");

            final AbrechnungEntity zweiteAbrechnung = new AbrechnungEntity();
            zweiteAbrechnung.setId(UUID.randomUUID());
            zweiteAbrechnung.setProjektId(vorgaengerProjektId);
            zweiteAbrechnung.setVersionsnummer(2);
            zweiteAbrechnung.setVorgaengerAbrechnungId(UUID.randomUUID());
            zweiteAbrechnung.setGeschaeftspartnerId("1000000002");
            zweiteAbrechnung.setZeitraumVon(VON);
            zweiteAbrechnung.setZeitraumBis(BIS);
            zweiteAbrechnung.setAbrechnungsArt(AbrechnungsArt.ENDABRECHNUNG);
            zweitePosition.setNutzungsobjekt(zweitesNutzungsobjekt);
            zweiteAbrechnung.addNutzungsobjekt(zweitesNutzungsobjekt);
            zweiteAbrechnung.addPosition(zweitePosition);

            final Projekt projekt = new Projekt(PROJEKT_ID, "2026-0002", Stadtbezirk.BEZIRK_01_ALTSTADT_LEHEL, VON, BIS, BigDecimal.ZERO, List.of(),
                    vorgaengerProjektId, List.of(new LinkedProjekt(vorgaengerProjektId, "2026-0001")), List.of(), false, false);
            when(abrechnungRepository.findNewestVersionsByProjektId(eq(vorgaengerProjektId), any(Pageable.class)))
                    .thenReturn(new PageImpl<>(List.of(ersteAbrechnung, zweiteAbrechnung)));

            final List<VorgaengerProjekt> result = unitUnderTest.getVorgaengerProjekte(projekt);

            assertThat(result).singleElement().satisfies(vorgaengerProjekt -> {
                assertThat(vorgaengerProjekt.projektnummer()).isEqualTo("2026-0001");
                assertThat(vorgaengerProjekt.nutzungsobjekte()).extracting(AbrechnungNutzungsobjekt::adresse)
                        .containsExactly("Marienplatz", "Sendlinger Straße");
                assertThat(vorgaengerProjekt.nutzungsobjekte().getFirst().positionen())
                        .extracting(AbrechnungPosition::flaeche)
                        .containsExactly(new BigDecimal("36.00"));
                assertThat(vorgaengerProjekt.nutzungsobjekte().getLast().positionen())
                        .extracting(AbrechnungPosition::flaeche)
                        .containsExactly(new BigDecimal("45.00"));
            });
        }

        @Test
        void givenSeveralVorgaenger_thenReturnEachOfThemWithTheNutzungsobjekteOfItsNewestAbrechnungen() {
            final UUID vorgaengerProjekt0001Id = UUID.randomUUID();
            final UUID vorgaengerProjekt0003Id = UUID.randomUUID();

            final NutzungsobjektEntity nutzungsobjektAmMarienplatz = new NutzungsobjektEntity();
            nutzungsobjektAmMarienplatz.setId(UUID.randomUUID());
            nutzungsobjektAmMarienplatz.getAdressdaten().setArt(Adressart.ADRESSE);
            nutzungsobjektAmMarienplatz.getAdressdaten().setAdresse("Marienplatz");
            nutzungsobjektAmMarienplatz.getAdressdaten().setHausnummerVon("8");

            final AbrechnungEntity abrechnungAmMarienplatz = new AbrechnungEntity();
            abrechnungAmMarienplatz.setId(UUID.randomUUID());
            abrechnungAmMarienplatz.setProjektId(vorgaengerProjekt0001Id);
            abrechnungAmMarienplatz.setVersionsnummer(1);
            abrechnungAmMarienplatz.setGeschaeftspartnerId("1000000002");
            abrechnungAmMarienplatz.setZeitraumVon(VON);
            abrechnungAmMarienplatz.setZeitraumBis(BIS);
            abrechnungAmMarienplatz.setAbrechnungsArt(AbrechnungsArt.ENDABRECHNUNG);
            abrechnungAmMarienplatz.addNutzungsobjekt(nutzungsobjektAmMarienplatz);

            final NutzungsobjektEntity nutzungsobjektAmRindermarkt = new NutzungsobjektEntity();
            nutzungsobjektAmRindermarkt.setId(UUID.randomUUID());
            nutzungsobjektAmRindermarkt.getAdressdaten().setArt(Adressart.ADRESSE);
            nutzungsobjektAmRindermarkt.getAdressdaten().setAdresse("Rindermarkt");
            nutzungsobjektAmRindermarkt.getAdressdaten().setHausnummerVon("3");

            final AbrechnungEntity abrechnungAmRindermarkt = new AbrechnungEntity();
            abrechnungAmRindermarkt.setId(UUID.randomUUID());
            abrechnungAmRindermarkt.setProjektId(vorgaengerProjekt0003Id);
            abrechnungAmRindermarkt.setVersionsnummer(1);
            abrechnungAmRindermarkt.setGeschaeftspartnerId("1000000003");
            abrechnungAmRindermarkt.setZeitraumVon(VON);
            abrechnungAmRindermarkt.setZeitraumBis(BIS);
            abrechnungAmRindermarkt.setAbrechnungsArt(AbrechnungsArt.ENDABRECHNUNG);
            abrechnungAmRindermarkt.addNutzungsobjekt(nutzungsobjektAmRindermarkt);

            final Projekt projekt = new Projekt(PROJEKT_ID, "2026-0004", Stadtbezirk.BEZIRK_01_ALTSTADT_LEHEL, VON, BIS, BigDecimal.ZERO, List.of(),
                    vorgaengerProjekt0003Id, List.of(new LinkedProjekt(vorgaengerProjekt0001Id, "2026-0001"),
                            new LinkedProjekt(vorgaengerProjekt0003Id, "2026-0003")),
                    List.of(), false, false);
            when(abrechnungRepository.findNewestVersionsByProjektId(eq(vorgaengerProjekt0001Id), any(Pageable.class)))
                    .thenReturn(new PageImpl<>(List.of(abrechnungAmMarienplatz)));
            when(abrechnungRepository.findNewestVersionsByProjektId(eq(vorgaengerProjekt0003Id), any(Pageable.class)))
                    .thenReturn(new PageImpl<>(List.of(abrechnungAmRindermarkt)));

            final List<VorgaengerProjekt> result = unitUnderTest.getVorgaengerProjekte(projekt);

            assertThat(result).extracting(VorgaengerProjekt::projektnummer).containsExactly("2026-0001", "2026-0003");
            assertThat(result.getFirst().nutzungsobjekte()).extracting(AbrechnungNutzungsobjekt::adresse).containsExactly("Marienplatz");
            assertThat(result.getLast().nutzungsobjekte()).extracting(AbrechnungNutzungsobjekt::adresse).containsExactly("Rindermarkt");
        }

        @Test
        void givenNachfolger_thenLoadNoOtherAbrechnung() {
            final Projekt projekt = new Projekt(PROJEKT_ID, "2026-0001", Stadtbezirk.BEZIRK_01_ALTSTADT_LEHEL, VON, BIS, BigDecimal.ZERO, List.of(), null,
                    List.of(), List.of(new LinkedProjekt(UUID.randomUUID(), "2026-0002")), false, false);

            final List<VorgaengerProjekt> result = unitUnderTest.getVorgaengerProjekte(projekt);

            assertThat(result).isEmpty();
            verify(abrechnungRepository, never()).findNewestVersionsByProjektId(any(UUID.class), any(Pageable.class));
        }
    }

    @Nested
    class CreateAbrechnung {
        @Test
        void givenAbrechnung_thenReturnSavedAbrechnung() {
            final AbrechnungPosition position = new AbrechnungPosition(null, VON, BIS, new BigDecimal("12.00"),
                    new BigDecimal("3.00"), new BigDecimal("36.00"));
            final AbrechnungNutzungsobjekt nutzungsobjekt = new AbrechnungNutzungsobjekt(
                    null, Adressart.ADRESSE, "Marienplatz", "8", "12", null, null, List.of(Nutzung.BAUZAUN), null,
                    VON, BIS, null, "Bemerkung", true, List.of(position), List.of());
            final Abrechnung abrechnung = new Abrechnung(null, PROJEKT_ID, 0, null, "1000000001", false, null, null, VON, BIS,
                    AbrechnungsArt.ENDABRECHNUNG, null, false, List.of(nutzungsobjekt));

            final UUID savedId = UUID.randomUUID();
            when(projektService.getProjekt(PROJEKT_ID))
                    .thenReturn(new Projekt(PROJEKT_ID, "2026-0001", Stadtbezirk.BEZIRK_01_ALTSTADT_LEHEL, VON, BIS, BigDecimal.ZERO, List.of(), null,
                            List.of(), List.of(), false, false));
            when(abrechnungRepository.save(any(AbrechnungEntity.class))).thenAnswer(invocation -> {
                final AbrechnungEntity toSave = invocation.getArgument(0);
                toSave.setId(savedId);
                // Saving hands out the ids, and the Positionen are read back below the Nutzungsobjekt they name.
                toSave.getNutzungsobjekte().forEach(gespeichertesNutzungsobjekt -> gespeichertesNutzungsobjekt.setId(UUID.randomUUID()));
                toSave.getPositionen().forEach(gespeichertePosition -> gespeichertePosition.setId(UUID.randomUUID()));
                return toSave;
            });

            final Abrechnung result = unitUnderTest.createAbrechnung(abrechnung);

            verify(abrechnungRepository).save(any(AbrechnungEntity.class));
            assertThat(result.id()).isEqualTo(savedId);
            assertThat(result.projektId()).isEqualTo(PROJEKT_ID);
            assertThat(result.nutzungsobjekte()).hasSize(1);

            final AbrechnungNutzungsobjekt savedNutzungsobjekt = result.nutzungsobjekte().getFirst();
            assertThat(savedNutzungsobjekt.adresse()).isEqualTo("Marienplatz");
            assertThat(savedNutzungsobjekt.hausnummerBis()).isEqualTo("12");
            assertThat(savedNutzungsobjekt.tageUnerlaubteNutzung()).isEqualTo(90);
            assertThat(savedNutzungsobjekt.aufschlag50prozent()).isTrue();
            assertThat(savedNutzungsobjekt.positionen()).hasSize(1);
            assertThat(savedNutzungsobjekt.positionen().getFirst().flaeche()).isEqualByComparingTo("36.00");
        }

        @Test
        void givenAbrechnung_thenSaveItAsTheFirstVersion() {
            final AbrechnungPosition position = new AbrechnungPosition(null, VON, BIS, new BigDecimal("12.00"),
                    new BigDecimal("3.00"), new BigDecimal("36.00"));
            final AbrechnungNutzungsobjekt nutzungsobjekt = new AbrechnungNutzungsobjekt(
                    null, Adressart.ADRESSE, "Marienplatz", "8", null, null, null, List.of(Nutzung.BAUZAUN), null,
                    null, null, null, null, true, List.of(position), List.of());
            final Abrechnung abrechnung = new Abrechnung(null, PROJEKT_ID, 0, null, "1000000001", false, null, null, VON, BIS,
                    AbrechnungsArt.ENDABRECHNUNG, null, false, List.of(nutzungsobjekt));

            when(projektService.getProjekt(PROJEKT_ID))
                    .thenReturn(new Projekt(PROJEKT_ID, "2026-0001", Stadtbezirk.BEZIRK_01_ALTSTADT_LEHEL, VON, BIS, BigDecimal.ZERO, List.of(), null,
                            List.of(), List.of(), false, false));
            when(abrechnungRepository.save(any(AbrechnungEntity.class))).thenAnswer(invocation -> {
                final AbrechnungEntity toSave = invocation.getArgument(0);
                toSave.setId(UUID.randomUUID());
                // Saving hands out the ids, and the Positionen are read back below the Nutzungsobjekt they name.
                toSave.getNutzungsobjekte().forEach(gespeichertesNutzungsobjekt -> gespeichertesNutzungsobjekt.setId(UUID.randomUUID()));
                toSave.getPositionen().forEach(gespeichertePosition -> gespeichertePosition.setId(UUID.randomUUID()));
                return toSave;
            });

            final Abrechnung result = unitUnderTest.createAbrechnung(abrechnung);

            final ArgumentCaptor<AbrechnungEntity> savedCaptor = ArgumentCaptor.forClass(AbrechnungEntity.class);
            verify(abrechnungRepository).save(savedCaptor.capture());
            assertThat(savedCaptor.getValue().getVersionsnummer()).isEqualTo(1);
            assertThat(savedCaptor.getValue().getVorgaengerAbrechnungId()).isNull();
            assertThat(result.versionsnummer()).isEqualTo(1);
            assertThat(result.neuereVersionVorhanden()).isFalse();
        }

        @Test
        void givenAbrechnung_thenCreateTheBerechnungAndThePdfOfTheSavedAbrechnung() {
            final AbrechnungPosition position = new AbrechnungPosition(null, VON, BIS, new BigDecimal("12.00"),
                    new BigDecimal("3.00"), new BigDecimal("36.00"));
            final AbrechnungNutzungsobjekt nutzungsobjekt = new AbrechnungNutzungsobjekt(
                    null, Adressart.ADRESSE, "Marienplatz", "8", null, null, null, List.of(Nutzung.BAUZAUN), null,
                    null, null, null, null, false, List.of(position), List.of());
            final Abrechnung abrechnung = new Abrechnung(null, PROJEKT_ID, 0, null, "1000000001", false, null, null, VON, BIS,
                    AbrechnungsArt.ENDABRECHNUNG, null, false, List.of(nutzungsobjekt));

            final Projekt projekt = new Projekt(PROJEKT_ID, "2026-0001", Stadtbezirk.BEZIRK_01_ALTSTADT_LEHEL, VON, BIS, BigDecimal.ZERO, List.of(), null,
                    List.of(), List.of(), false, false);
            final Berechnungsergebnis ergebnis = new Berechnungsergebnis(1, VON, BIS, "Zusammenfassung", "Berechnungslog",
                    new BigDecimal("162.00"), BigDecimal.ZERO, new BigDecimal("42.00"), new BigDecimal("204.00"), new BigDecimal("204.00"),
                    List.of(), List.of());
            when(projektService.getProjekt(PROJEKT_ID)).thenReturn(projekt);
            when(abrechnungRepository.save(any(AbrechnungEntity.class))).thenAnswer(invocation -> {
                final AbrechnungEntity toSave = invocation.getArgument(0);
                toSave.setId(UUID.randomUUID());
                toSave.getNutzungsobjekte().forEach(gespeichertesNutzungsobjekt -> gespeichertesNutzungsobjekt.setId(UUID.randomUUID()));
                toSave.getPositionen().forEach(gespeichertePosition -> gespeichertePosition.setId(UUID.randomUUID()));
                return toSave;
            });
            when(berechnungService.calculateAndSave(eq(projekt), any(Abrechnung.class), eq(List.of()))).thenReturn(ergebnis);

            final Abrechnung result = unitUnderTest.createAbrechnung(abrechnung);

            verify(berechnungService).calculateAndSave(projekt, result, List.of());
            verify(pdfService).createAndStoreBerechnungPdf(result, ergebnis);
        }

        @Test
        void givenProjektWithVorgaenger_thenCreateTheBerechnungWithTheNutzungsobjekteOfTheVorgaenger() {
            final AbrechnungPosition position = new AbrechnungPosition(null, VON, BIS, new BigDecimal("12.00"),
                    new BigDecimal("3.00"), new BigDecimal("36.00"));
            final AbrechnungNutzungsobjekt nutzungsobjekt = new AbrechnungNutzungsobjekt(
                    null, Adressart.ADRESSE, "Sendlinger Straße", "1", null, null, null, List.of(Nutzung.BAUZAUN), null,
                    null, null, null, null, false, List.of(position), List.of());
            final Abrechnung abrechnung = new Abrechnung(null, PROJEKT_ID, 0, null, "1000000001", false, null, null, VON, BIS,
                    AbrechnungsArt.ENDABRECHNUNG, null, false, List.of(nutzungsobjekt));

            final UUID vorgaengerProjektId = UUID.randomUUID();
            final NutzungsobjektEntity nutzungsobjektAmMarienplatz = new NutzungsobjektEntity();
            nutzungsobjektAmMarienplatz.setId(UUID.randomUUID());
            nutzungsobjektAmMarienplatz.getAdressdaten().setArt(Adressart.ADRESSE);
            nutzungsobjektAmMarienplatz.getAdressdaten().setAdresse("Marienplatz");
            nutzungsobjektAmMarienplatz.getAdressdaten().setHausnummerVon("8");

            final AbrechnungEntity vorgaengerAbrechnung = new AbrechnungEntity();
            vorgaengerAbrechnung.setId(UUID.randomUUID());
            vorgaengerAbrechnung.setProjektId(vorgaengerProjektId);
            vorgaengerAbrechnung.setVersionsnummer(1);
            vorgaengerAbrechnung.setGeschaeftspartnerId("1000000001");
            vorgaengerAbrechnung.setZeitraumVon(LocalDate.of(2025, 10, 1));
            vorgaengerAbrechnung.setZeitraumBis(VON.minusDays(1));
            vorgaengerAbrechnung.setAbrechnungsArt(AbrechnungsArt.ENDABRECHNUNG);
            vorgaengerAbrechnung.addNutzungsobjekt(nutzungsobjektAmMarienplatz);

            final Projekt projekt = new Projekt(PROJEKT_ID, "2026-0002", Stadtbezirk.BEZIRK_01_ALTSTADT_LEHEL, VON, BIS, BigDecimal.ZERO, List.of(),
                    vorgaengerProjektId, List.of(new LinkedProjekt(vorgaengerProjektId, "2026-0001")), List.of(), false, false);
            when(vorgaengerService.getVorgaengerProjektId(PROJEKT_ID)).thenReturn(vorgaengerProjektId);
            when(abrechnungRepository.existsByProjektId(PROJEKT_ID)).thenReturn(false);
            when(abrechnungRepository.findNewestVersionsByProjektId(eq(vorgaengerProjektId), any(Pageable.class)))
                    .thenReturn(new PageImpl<>(List.of(vorgaengerAbrechnung)));
            when(projektService.getProjekt(PROJEKT_ID)).thenReturn(projekt);
            when(abrechnungRepository.save(any(AbrechnungEntity.class))).thenAnswer(invocation -> {
                final AbrechnungEntity toSave = invocation.getArgument(0);
                toSave.setId(UUID.randomUUID());
                toSave.getNutzungsobjekte().forEach(gespeichertesNutzungsobjekt -> gespeichertesNutzungsobjekt.setId(UUID.randomUUID()));
                toSave.getPositionen().forEach(gespeichertePosition -> gespeichertePosition.setId(UUID.randomUUID()));
                return toSave;
            });

            final Abrechnung result = unitUnderTest.createAbrechnung(abrechnung);

            final ArgumentCaptor<List<VorgaengerProjekt>> vorgaengerProjekteCaptor = ArgumentCaptor.captor();
            verify(berechnungService).calculateAndSave(eq(projekt), eq(result), vorgaengerProjekteCaptor.capture());
            assertThat(vorgaengerProjekteCaptor.getValue()).singleElement().satisfies(vorgaengerProjekt -> {
                assertThat(vorgaengerProjekt.projektnummer()).isEqualTo("2026-0001");
                assertThat(vorgaengerProjekt.nutzungsobjekte()).extracting(AbrechnungNutzungsobjekt::adresse).containsExactly("Marienplatz");
            });
        }

        @Test
        void givenUebernommenesNutzungsobjekt_thenBillTheStoredOneInsteadOfACopy() {
            final UUID nutzungsobjektId = UUID.randomUUID();
            final NutzungsobjektEntity gespeichertesNutzungsobjekt = new NutzungsobjektEntity();
            gespeichertesNutzungsobjekt.setId(nutzungsobjektId);

            final AdressdatenEmbeddable gespeicherteAdressdaten = gespeichertesNutzungsobjekt.getAdressdaten();
            gespeicherteAdressdaten.setArt(Adressart.ADRESSE);
            gespeicherteAdressdaten.setAdresse("Marienplatz");
            gespeicherteAdressdaten.setHausnummerVon("8");

            final AbrechnungPosition position = new AbrechnungPosition(null, VON, BIS, new BigDecimal("12.00"),
                    new BigDecimal("3.00"), new BigDecimal("36.00"));
            final AbrechnungNutzungsobjekt nutzungsobjekt = new AbrechnungNutzungsobjekt(
                    nutzungsobjektId, Adressart.ADRESSE, "Sendlinger Straße", "1", null, null, null, List.of(Nutzung.CONTAINER), null,
                    null, null, null, "Wird ignoriert", false, List.of(position), List.of());
            final Abrechnung abrechnung = new Abrechnung(null, PROJEKT_ID, 0, null, "1000000001", false, null, null, VON, BIS,
                    AbrechnungsArt.ENDABRECHNUNG, null, false, List.of(nutzungsobjekt));

            when(nutzungsobjektService.selectedPreexistingNutzungsobjekte(abrechnung))
                    .thenReturn(Map.of(nutzungsobjektId, gespeichertesNutzungsobjekt));
            when(projektService.getProjekt(PROJEKT_ID))
                    .thenReturn(new Projekt(PROJEKT_ID, "2026-0001", Stadtbezirk.BEZIRK_01_ALTSTADT_LEHEL, VON, BIS, BigDecimal.ZERO, List.of(), null,
                            List.of(), List.of(), false, false));
            when(abrechnungRepository.save(any(AbrechnungEntity.class))).thenAnswer(invocation -> {
                final AbrechnungEntity toSave = invocation.getArgument(0);
                toSave.setId(UUID.randomUUID());
                toSave.getPositionen().forEach(gespeichertePosition -> gespeichertePosition.setId(UUID.randomUUID()));
                return toSave;
            });

            final Abrechnung result = unitUnderTest.createAbrechnung(abrechnung);

            final ArgumentCaptor<AbrechnungEntity> savedCaptor = ArgumentCaptor.forClass(AbrechnungEntity.class);
            verify(abrechnungRepository).save(savedCaptor.capture());
            assertThat(savedCaptor.getValue().getNutzungsobjekte()).containsExactly(gespeichertesNutzungsobjekt);
            assertThat(savedCaptor.getValue().getPositionen().getFirst().getNutzungsobjekt()).isSameAs(gespeichertesNutzungsobjekt);
            assertThat(result.nutzungsobjekte().getFirst().id()).isEqualTo(nutzungsobjektId);
            assertThat(result.nutzungsobjekte().getFirst().adresse()).isEqualTo("Marienplatz");
            assertThat(result.nutzungsobjekte().getFirst().positionen()).hasSize(1);
        }

        @Test
        void givenSeveralNeueNutzungsobjekte_thenLinkEachPositionToItsOwnNutzungsobjekt() {
            final AbrechnungPosition positionAmMarienplatz = new AbrechnungPosition(null, VON, BIS, new BigDecimal("12.00"),
                    new BigDecimal("3.00"), new BigDecimal("36.00"));
            final AbrechnungNutzungsobjekt marienplatz = new AbrechnungNutzungsobjekt(
                    null, Adressart.ADRESSE, "Marienplatz", "8", null, null, null, List.of(Nutzung.BAUZAUN), null,
                    null, null, null, null, true, List.of(positionAmMarienplatz), List.of());

            final AbrechnungPosition positionInDerSendlingerStrasse = new AbrechnungPosition(null, VON, BIS, new BigDecimal("15.00"),
                    new BigDecimal("3.00"), new BigDecimal("45.00"));
            final AbrechnungNutzungsobjekt sendlingerStrasse = new AbrechnungNutzungsobjekt(
                    null, Adressart.ADRESSE, "Sendlinger Straße", "1", null, null, null, List.of(Nutzung.CONTAINER), null,
                    null, null, null, null, false, List.of(positionInDerSendlingerStrasse), List.of());

            final Abrechnung abrechnung = new Abrechnung(null, PROJEKT_ID, 0, null, "1000000001", false, null, null, VON, BIS,
                    AbrechnungsArt.ENDABRECHNUNG, null, false, List.of(marienplatz, sendlingerStrasse));

            when(projektService.getProjekt(PROJEKT_ID))
                    .thenReturn(new Projekt(PROJEKT_ID, "2026-0001", Stadtbezirk.BEZIRK_01_ALTSTADT_LEHEL, VON, BIS, BigDecimal.ZERO, List.of(), null,
                            List.of(), List.of(), false, false));
            when(abrechnungRepository.save(any(AbrechnungEntity.class))).thenAnswer(invocation -> {
                final AbrechnungEntity toSave = invocation.getArgument(0);
                toSave.setId(UUID.randomUUID());
                // Saving hands out the ids, and the Positionen are read back below the Nutzungsobjekt they name.
                toSave.getNutzungsobjekte().forEach(gespeichertesNutzungsobjekt -> gespeichertesNutzungsobjekt.setId(UUID.randomUUID()));
                toSave.getPositionen().forEach(gespeichertePosition -> gespeichertePosition.setId(UUID.randomUUID()));
                return toSave;
            });

            final Abrechnung result = unitUnderTest.createAbrechnung(abrechnung);

            final ArgumentCaptor<AbrechnungEntity> savedCaptor = ArgumentCaptor.forClass(AbrechnungEntity.class);
            verify(abrechnungRepository).save(savedCaptor.capture());
            final AbrechnungEntity saved = savedCaptor.getValue();
            assertThat(saved.getNutzungsobjekte()).hasSize(2);
            assertThat(saved.getPositionen().getFirst().getNutzungsobjekt()).isSameAs(saved.getNutzungsobjekte().getFirst());
            assertThat(saved.getPositionen().getLast().getNutzungsobjekt()).isSameAs(saved.getNutzungsobjekte().getLast());

            assertThat(result.nutzungsobjekte()).extracting(AbrechnungNutzungsobjekt::adresse)
                    .containsExactly("Marienplatz", "Sendlinger Straße");
        }

        @Test
        void givenProjektOutsideTheStadtbezirkeOfTheUser_thenThrowForbiddenWithoutSaving() {
            final Abrechnung abrechnung = new Abrechnung(null, PROJEKT_ID, 0, null, "1000000001", false, null, null, VON, BIS,
                    AbrechnungsArt.ENDABRECHNUNG, null, false, List.of());
            doThrow(new ForbiddenException("forbidden")).when(projektZugriffService).checkZugriffOnProjekt(PROJEKT_ID);

            assertThatThrownBy(() -> unitUnderTest.createAbrechnung(abrechnung))
                    .isInstanceOf(ForbiddenException.class);
            verify(abrechnungRepository, never()).save(any(AbrechnungEntity.class));
            verify(berechnungService, never()).calculateAndSave(any(), any(), any());
            verify(pdfService, never()).createAndStoreBerechnungPdf(any(), any());
        }

        @Test
        void givenFirstAbrechnungStartingTheDayAfterTheVorgaenger_thenSaveIt() {
            final AbrechnungPosition position = new AbrechnungPosition(null, BIS.plusDays(1), LocalDate.of(2026, 6, 30),
                    new BigDecimal("12.00"), new BigDecimal("3.00"), new BigDecimal("36.00"));
            final AbrechnungNutzungsobjekt nutzungsobjekt = new AbrechnungNutzungsobjekt(
                    null, Adressart.ADRESSE, "Marienplatz", "8", null, null, null, List.of(Nutzung.BAUZAUN), null,
                    null, null, null, null, false, List.of(position), List.of());
            final Abrechnung abrechnung = new Abrechnung(null, PROJEKT_ID, 0, null, "1000000001", false, null, null,
                    BIS.plusDays(1), LocalDate.of(2026, 6, 30), AbrechnungsArt.ENDABRECHNUNG, null, false, List.of(nutzungsobjekt));

            final UUID vorgaengerProjektId = UUID.randomUUID();
            final AbrechnungEntity vorgaengerAbrechnung = new AbrechnungEntity();
            vorgaengerAbrechnung.setZeitraumBis(BIS);
            final Pageable latestZeitraumBis = PageRequest.of(0, 1, Sort.by(Sort.Direction.DESC, "zeitraumBis"));
            final Pageable allOrderedByZeitraumVon = Pageable.unpaged(Sort.by(Sort.Direction.ASC, "zeitraumVon", "id"));
            when(vorgaengerService.getVorgaengerProjektId(PROJEKT_ID)).thenReturn(vorgaengerProjektId);
            when(abrechnungRepository.existsByProjektId(PROJEKT_ID)).thenReturn(false);
            when(abrechnungRepository.findNewestVersionsByProjektId(vorgaengerProjektId, latestZeitraumBis))
                    .thenReturn(new PageImpl<>(List.of(vorgaengerAbrechnung)));
            when(projektService.getProjekt(PROJEKT_ID))
                    .thenReturn(new Projekt(PROJEKT_ID, "2026-0002", Stadtbezirk.BEZIRK_01_ALTSTADT_LEHEL, BIS.plusDays(1), LocalDate.of(2026, 6, 30),
                            BigDecimal.ZERO, List.of(), vorgaengerProjektId, List.of(new LinkedProjekt(vorgaengerProjektId, "2026-0001")), List.of(),
                            false, false));
            when(abrechnungRepository.findNewestVersionsByProjektId(vorgaengerProjektId, allOrderedByZeitraumVon))
                    .thenReturn(new PageImpl<>(List.of(vorgaengerAbrechnung)));
            when(abrechnungRepository.save(any(AbrechnungEntity.class))).thenAnswer(invocation -> {
                final AbrechnungEntity toSave = invocation.getArgument(0);
                toSave.setId(UUID.randomUUID());
                // Saving hands out the ids, and the Positionen are read back below the Nutzungsobjekt they name.
                toSave.getNutzungsobjekte().forEach(gespeichertesNutzungsobjekt -> gespeichertesNutzungsobjekt.setId(UUID.randomUUID()));
                toSave.getPositionen().forEach(gespeichertePosition -> gespeichertePosition.setId(UUID.randomUUID()));
                return toSave;
            });

            final Abrechnung result = unitUnderTest.createAbrechnung(abrechnung);

            assertThat(result.zeitraumVon()).isEqualTo(BIS.plusDays(1));
        }

        @Test
        void givenFirstAbrechnungStartingOnAnotherDay_thenThrowBadRequest() {
            final Abrechnung abrechnung = new Abrechnung(null, PROJEKT_ID, 0, null, "1000000001", false, null, null,
                    BIS.plusDays(2), LocalDate.of(2026, 6, 30), AbrechnungsArt.ENDABRECHNUNG, null, false, List.of());

            final UUID vorgaengerProjektId = UUID.randomUUID();
            final AbrechnungEntity vorgaengerAbrechnung = new AbrechnungEntity();
            vorgaengerAbrechnung.setZeitraumBis(BIS);
            final Pageable latestZeitraumBis = PageRequest.of(0, 1, Sort.by(Sort.Direction.DESC, "zeitraumBis"));
            when(vorgaengerService.getVorgaengerProjektId(PROJEKT_ID)).thenReturn(vorgaengerProjektId);
            when(abrechnungRepository.existsByProjektId(PROJEKT_ID)).thenReturn(false);
            when(abrechnungRepository.findNewestVersionsByProjektId(vorgaengerProjektId, latestZeitraumBis))
                    .thenReturn(new PageImpl<>(List.of(vorgaengerAbrechnung)));

            assertThatThrownBy(() -> unitUnderTest.createAbrechnung(abrechnung))
                    .isInstanceOf(BadRequestException.class)
                    .hasMessageContaining(BIS.plusDays(1).toString());
            verify(abrechnungRepository, never()).save(any(AbrechnungEntity.class));
        }

        @Test
        void givenVorgaengerWithoutAbrechnung_thenThrowConflict() {
            final Abrechnung abrechnung = new Abrechnung(null, PROJEKT_ID, 0, null, "1000000001", false, null, null, VON, BIS,
                    AbrechnungsArt.ENDABRECHNUNG, null, false, List.of());

            final UUID vorgaengerProjektId = UUID.randomUUID();
            final Pageable latestZeitraumBis = PageRequest.of(0, 1, Sort.by(Sort.Direction.DESC, "zeitraumBis"));
            when(vorgaengerService.getVorgaengerProjektId(PROJEKT_ID)).thenReturn(vorgaengerProjektId);
            when(abrechnungRepository.existsByProjektId(PROJEKT_ID)).thenReturn(false);
            when(abrechnungRepository.findNewestVersionsByProjektId(vorgaengerProjektId, latestZeitraumBis)).thenReturn(Page.empty());

            assertThatThrownBy(() -> unitUnderTest.createAbrechnung(abrechnung))
                    .isInstanceOf(ConflictException.class);
            verify(abrechnungRepository, never()).save(any(AbrechnungEntity.class));
        }
    }

    @Nested
    class GetAbrechnungsanschluss {
        @Test
        void givenProjektWithoutVorgaenger_thenAllowAnyDay() {
            when(vorgaengerService.getVorgaengerProjektId(PROJEKT_ID)).thenReturn(null);

            final Abrechnungsanschluss result = unitUnderTest.getAbrechnungsanschluss(PROJEKT_ID);

            assertThat(result).isEqualTo(new Abrechnungsanschluss(true, null));
            verify(abrechnungRepository, never()).findNewestVersionsByProjektId(any(UUID.class), any(Pageable.class));
        }

        @Test
        void givenVorgaengerWithAbrechnungen_thenStartTheDayAfterTheirLatestZeitraumBis() {
            final UUID vorgaengerProjektId = UUID.randomUUID();
            final AbrechnungEntity vorgaengerAbrechnung = new AbrechnungEntity();
            vorgaengerAbrechnung.setZeitraumBis(LocalDate.of(2026, 12, 31));
            final Pageable latestZeitraumBis = PageRequest.of(0, 1, Sort.by(Sort.Direction.DESC, "zeitraumBis"));
            when(vorgaengerService.getVorgaengerProjektId(PROJEKT_ID)).thenReturn(vorgaengerProjektId);
            when(abrechnungRepository.existsByProjektId(PROJEKT_ID)).thenReturn(false);
            when(abrechnungRepository.findNewestVersionsByProjektId(vorgaengerProjektId, latestZeitraumBis))
                    .thenReturn(new PageImpl<>(List.of(vorgaengerAbrechnung)));

            final Abrechnungsanschluss result = unitUnderTest.getAbrechnungsanschluss(PROJEKT_ID);

            assertThat(result).isEqualTo(new Abrechnungsanschluss(true, LocalDate.of(2027, 1, 1)));
        }

        @Test
        void givenVorgaengerWithoutAbrechnung_thenRefuseTheFirstAbrechnung() {
            final UUID vorgaengerProjektId = UUID.randomUUID();
            final Pageable latestZeitraumBis = PageRequest.of(0, 1, Sort.by(Sort.Direction.DESC, "zeitraumBis"));
            when(vorgaengerService.getVorgaengerProjektId(PROJEKT_ID)).thenReturn(vorgaengerProjektId);
            when(abrechnungRepository.existsByProjektId(PROJEKT_ID)).thenReturn(false);
            when(abrechnungRepository.findNewestVersionsByProjektId(vorgaengerProjektId, latestZeitraumBis)).thenReturn(Page.empty());

            final Abrechnungsanschluss result = unitUnderTest.getAbrechnungsanschluss(PROJEKT_ID);

            assertThat(result).isEqualTo(new Abrechnungsanschluss(false, null));
        }

        @Test
        void givenProjektWithOwnAbrechnung_thenAllowAnyDay() {
            when(vorgaengerService.getVorgaengerProjektId(PROJEKT_ID)).thenReturn(UUID.randomUUID());
            when(abrechnungRepository.existsByProjektId(PROJEKT_ID)).thenReturn(true);

            final Abrechnungsanschluss result = unitUnderTest.getAbrechnungsanschluss(PROJEKT_ID);

            assertThat(result).isEqualTo(new Abrechnungsanschluss(true, null));
            verify(abrechnungRepository, never()).findNewestVersionsByProjektId(any(UUID.class), any(Pageable.class));
        }

        @Test
        void givenProjektOutsideTheStadtbezirkeOfTheUser_thenThrowForbiddenWithoutLookingForTheVorgaenger() {
            doThrow(new ForbiddenException("forbidden")).when(projektZugriffService).checkZugriffOnProjekt(PROJEKT_ID);

            assertThatThrownBy(() -> unitUnderTest.getAbrechnungsanschluss(PROJEKT_ID))
                    .isInstanceOf(ForbiddenException.class);
            verify(vorgaengerService, never()).getVorgaengerProjektId(any(UUID.class));
        }
    }

    @Nested
    class GetAbrechnung {
        @Test
        void givenAbrechnungOfProjekt_thenReturnItWithItsVersionsnummer() {
            final AbrechnungPositionEntity position = new AbrechnungPositionEntity();
            position.setBeginn(VON);
            position.setEnde(BIS);
            position.setLaenge(new BigDecimal("12.00"));
            position.setBreite(new BigDecimal("3.00"));
            position.setFlaeche(new BigDecimal("36.00"));

            final NutzungsobjektEntity nutzungsobjekt = new NutzungsobjektEntity();
            nutzungsobjekt.setId(UUID.randomUUID());
            nutzungsobjekt.setAufschlag50prozent(true);

            final AdressdatenEmbeddable adressdaten = nutzungsobjekt.getAdressdaten();
            adressdaten.setArt(Adressart.ADRESSE);
            adressdaten.setAdresse("Marienplatz");
            adressdaten.setHausnummerVon("8");
            nutzungsobjekt.addNutzung(Nutzung.BAUZAUN);

            final UUID abrechnungId = UUID.randomUUID();
            final AbrechnungEntity abrechnung = new AbrechnungEntity();
            abrechnung.setId(abrechnungId);
            abrechnung.setProjektId(PROJEKT_ID);
            abrechnung.setVersionsnummer(2);
            abrechnung.setGeschaeftspartnerId("1000000001");
            abrechnung.setZeitraumVon(VON);
            abrechnung.setZeitraumBis(BIS);
            abrechnung.setAbrechnungsArt(AbrechnungsArt.ENDABRECHNUNG);
            position.setNutzungsobjekt(nutzungsobjekt);
            abrechnung.addNutzungsobjekt(nutzungsobjekt);
            abrechnung.addPosition(position);

            when(abrechnungRepository.findByIdAndProjektId(abrechnungId, PROJEKT_ID)).thenReturn(Optional.of(abrechnung));
            when(abrechnungRepository.existsByVorgaengerAbrechnungId(abrechnungId)).thenReturn(false);

            final Abrechnung result = unitUnderTest.getAbrechnung(PROJEKT_ID, abrechnungId);

            assertThat(result.id()).isEqualTo(abrechnungId);
            assertThat(result.versionsnummer()).isEqualTo(2);
            assertThat(result.neuereVersionVorhanden()).isFalse();
            assertThat(result.nutzungsobjekte()).hasSize(1);
            assertThat(result.nutzungsobjekte().getFirst().adresse()).isEqualTo("Marienplatz");
        }

        @Test
        void givenAbrechnungWithANewerVersion_thenMarkIt() {
            final AbrechnungPositionEntity position = new AbrechnungPositionEntity();
            position.setBeginn(VON);
            position.setEnde(BIS);
            position.setLaenge(new BigDecimal("12.00"));
            position.setBreite(new BigDecimal("3.00"));
            position.setFlaeche(new BigDecimal("36.00"));

            final NutzungsobjektEntity nutzungsobjekt = new NutzungsobjektEntity();
            nutzungsobjekt.setId(UUID.randomUUID());
            nutzungsobjekt.setAufschlag50prozent(true);

            final AdressdatenEmbeddable adressdaten = nutzungsobjekt.getAdressdaten();
            adressdaten.setArt(Adressart.ADRESSE);
            adressdaten.setAdresse("Marienplatz");
            adressdaten.setHausnummerVon("8");
            nutzungsobjekt.addNutzung(Nutzung.BAUZAUN);

            final UUID abrechnungId = UUID.randomUUID();
            final AbrechnungEntity abrechnung = new AbrechnungEntity();
            abrechnung.setId(abrechnungId);
            abrechnung.setProjektId(PROJEKT_ID);
            abrechnung.setVersionsnummer(1);
            abrechnung.setGeschaeftspartnerId("1000000001");
            abrechnung.setZeitraumVon(VON);
            abrechnung.setZeitraumBis(BIS);
            abrechnung.setAbrechnungsArt(AbrechnungsArt.ENDABRECHNUNG);
            position.setNutzungsobjekt(nutzungsobjekt);
            abrechnung.addNutzungsobjekt(nutzungsobjekt);
            abrechnung.addPosition(position);

            when(abrechnungRepository.findByIdAndProjektId(abrechnungId, PROJEKT_ID)).thenReturn(Optional.of(abrechnung));
            when(abrechnungRepository.existsByVorgaengerAbrechnungId(abrechnungId)).thenReturn(true);

            assertThat(unitUnderTest.getAbrechnung(PROJEKT_ID, abrechnungId).neuereVersionVorhanden()).isTrue();
        }

        @Test
        void givenSeveralNutzungsobjekte_thenShowEachOfThemOnlyItsOwnPositionen() {
            final UUID erstesNutzungsobjektId = UUID.randomUUID();
            final NutzungsobjektEntity erstesNutzungsobjekt = new NutzungsobjektEntity();
            erstesNutzungsobjekt.setId(erstesNutzungsobjektId);
            erstesNutzungsobjekt.getAdressdaten().setArt(Adressart.ADRESSE);
            erstesNutzungsobjekt.getAdressdaten().setAdresse("Marienplatz");

            final UUID zweitesNutzungsobjektId = UUID.randomUUID();
            final NutzungsobjektEntity zweitesNutzungsobjekt = new NutzungsobjektEntity();
            zweitesNutzungsobjekt.setId(zweitesNutzungsobjektId);
            zweitesNutzungsobjekt.getAdressdaten().setArt(Adressart.ADRESSE);
            zweitesNutzungsobjekt.getAdressdaten().setAdresse("Sendlinger Straße");

            final AbrechnungPositionEntity positionAmMarienplatz = new AbrechnungPositionEntity();
            positionAmMarienplatz.setNutzungsobjekt(erstesNutzungsobjekt);
            positionAmMarienplatz.setBeginn(VON);
            positionAmMarienplatz.setEnde(BIS);
            positionAmMarienplatz.setLaenge(new BigDecimal("12.00"));
            positionAmMarienplatz.setBreite(new BigDecimal("3.00"));
            positionAmMarienplatz.setFlaeche(new BigDecimal("36.00"));

            final AbrechnungPositionEntity positionInDerSendlingerStrasse = new AbrechnungPositionEntity();
            positionInDerSendlingerStrasse.setNutzungsobjekt(zweitesNutzungsobjekt);
            positionInDerSendlingerStrasse.setBeginn(VON);
            positionInDerSendlingerStrasse.setEnde(BIS);
            positionInDerSendlingerStrasse.setLaenge(new BigDecimal("15.00"));
            positionInDerSendlingerStrasse.setBreite(new BigDecimal("3.00"));
            positionInDerSendlingerStrasse.setFlaeche(new BigDecimal("45.00"));

            final UUID abrechnungId = UUID.randomUUID();
            final AbrechnungEntity abrechnung = new AbrechnungEntity();
            abrechnung.setId(abrechnungId);
            abrechnung.setProjektId(PROJEKT_ID);
            abrechnung.setVersionsnummer(1);
            abrechnung.setGeschaeftspartnerId("1000000001");
            abrechnung.setZeitraumVon(VON);
            abrechnung.setZeitraumBis(BIS);
            abrechnung.setAbrechnungsArt(AbrechnungsArt.ENDABRECHNUNG);
            abrechnung.addNutzungsobjekt(erstesNutzungsobjekt);
            abrechnung.addNutzungsobjekt(zweitesNutzungsobjekt);
            abrechnung.addPosition(positionAmMarienplatz);
            abrechnung.addPosition(positionInDerSendlingerStrasse);

            when(abrechnungRepository.findByIdAndProjektId(abrechnungId, PROJEKT_ID)).thenReturn(Optional.of(abrechnung));
            when(abrechnungRepository.existsByVorgaengerAbrechnungId(abrechnungId)).thenReturn(false);

            final Abrechnung result = unitUnderTest.getAbrechnung(PROJEKT_ID, abrechnungId);

            assertThat(result.nutzungsobjekte()).hasSize(2);
            assertThat(result.nutzungsobjekte().getFirst().id()).isEqualTo(erstesNutzungsobjektId);
            assertThat(result.nutzungsobjekte().getFirst().positionen())
                    .extracting(AbrechnungPosition::flaeche)
                    .containsExactly(new BigDecimal("36.00"));
            assertThat(result.nutzungsobjekte().getLast().id()).isEqualTo(zweitesNutzungsobjektId);
            assertThat(result.nutzungsobjekte().getLast().positionen())
                    .extracting(AbrechnungPosition::flaeche)
                    .containsExactly(new BigDecimal("45.00"));
        }

        @Test
        void givenAbrechnungOfAnotherProjekt_thenThrowNotFound() {
            final UUID abrechnungId = UUID.randomUUID();
            when(abrechnungRepository.findByIdAndProjektId(abrechnungId, PROJEKT_ID)).thenReturn(Optional.empty());

            assertThatThrownBy(() -> unitUnderTest.getAbrechnung(PROJEKT_ID, abrechnungId))
                    .isInstanceOf(NotFoundException.class)
                    .hasMessageContaining(abrechnungId.toString());
        }

        @Test
        void givenProjektOutsideTheStadtbezirkeOfTheUser_thenThrowForbiddenWithoutLoadingTheAbrechnung() {
            final UUID abrechnungId = UUID.randomUUID();
            doThrow(new ForbiddenException("forbidden")).when(projektZugriffService).checkZugriffOnProjekt(PROJEKT_ID);

            assertThatThrownBy(() -> unitUnderTest.getAbrechnung(PROJEKT_ID, abrechnungId))
                    .isInstanceOf(ForbiddenException.class);
            verify(abrechnungRepository, never()).findByIdAndProjektId(any(UUID.class), any(UUID.class));
        }
    }

    @Nested
    class GetVersionenOfAbrechnung {

        @Test
        void givenVersionInTheMiddleOfTheChain_thenReturnEveryVersionNewestFirst() {
            final UUID ersteVersionId = UUID.randomUUID();
            final UUID zweiteVersionId = UUID.randomUUID();
            final UUID dritteVersionId = UUID.randomUUID();
            when(abrechnungRepository.findByProjektId(PROJEKT_ID)).thenReturn(List.of(
                    new AbrechnungVersion(ersteVersionId, 1, null),
                    new AbrechnungVersion(zweiteVersionId, 2, ersteVersionId),
                    new AbrechnungVersion(dritteVersionId, 3, zweiteVersionId)));

            final List<AbrechnungVersion> versionen = unitUnderTest.getVersionenOfAbrechnung(PROJEKT_ID, zweiteVersionId);

            assertThat(versionen).extracting(AbrechnungVersion::id)
                    .containsExactly(dritteVersionId, zweiteVersionId, ersteVersionId);
            assertThat(versionen).extracting(AbrechnungVersion::versionsnummer).containsExactly(3, 2, 1);
        }

        @Test
        void givenOldestVersion_thenAlsoReturnTheNewerOnes() {
            final UUID ersteVersionId = UUID.randomUUID();
            final UUID zweiteVersionId = UUID.randomUUID();
            final UUID dritteVersionId = UUID.randomUUID();
            when(abrechnungRepository.findByProjektId(PROJEKT_ID)).thenReturn(List.of(
                    new AbrechnungVersion(ersteVersionId, 1, null),
                    new AbrechnungVersion(zweiteVersionId, 2, ersteVersionId),
                    new AbrechnungVersion(dritteVersionId, 3, zweiteVersionId)));

            final List<AbrechnungVersion> versionen = unitUnderTest.getVersionenOfAbrechnung(PROJEKT_ID, ersteVersionId);

            assertThat(versionen).extracting(AbrechnungVersion::id)
                    .containsExactly(dritteVersionId, zweiteVersionId, ersteVersionId);
        }

        @Test
        void givenNewestVersion_thenAlsoReturnTheOlderOnes() {
            final UUID ersteVersionId = UUID.randomUUID();
            final UUID zweiteVersionId = UUID.randomUUID();
            final UUID dritteVersionId = UUID.randomUUID();
            when(abrechnungRepository.findByProjektId(PROJEKT_ID)).thenReturn(List.of(
                    new AbrechnungVersion(ersteVersionId, 1, null),
                    new AbrechnungVersion(zweiteVersionId, 2, ersteVersionId),
                    new AbrechnungVersion(dritteVersionId, 3, zweiteVersionId)));

            final List<AbrechnungVersion> versionen = unitUnderTest.getVersionenOfAbrechnung(PROJEKT_ID, dritteVersionId);

            assertThat(versionen).extracting(AbrechnungVersion::id)
                    .containsExactly(dritteVersionId, zweiteVersionId, ersteVersionId);
        }

        @Test
        void givenVersionWithoutAnyOtherVersion_thenReturnOnlyThatVersion() {
            final UUID abrechnungId = UUID.randomUUID();
            when(abrechnungRepository.findByProjektId(PROJEKT_ID))
                    .thenReturn(List.of(new AbrechnungVersion(abrechnungId, 1, null)));

            final List<AbrechnungVersion> versionen = unitUnderTest.getVersionenOfAbrechnung(PROJEKT_ID, abrechnungId);

            assertThat(versionen).extracting(AbrechnungVersion::id).containsExactly(abrechnungId);
        }

        @Test
        void givenAnotherChainInTheSameProjekt_thenReturnOnlyTheOwnChain() {
            final UUID eigeneErsteVersionId = UUID.randomUUID();
            final UUID eigeneZweiteVersionId = UUID.randomUUID();
            final UUID fremdeErsteVersionId = UUID.randomUUID();
            final UUID fremdeZweiteVersionId = UUID.randomUUID();
            when(abrechnungRepository.findByProjektId(PROJEKT_ID)).thenReturn(List.of(
                    new AbrechnungVersion(eigeneErsteVersionId, 1, null),
                    new AbrechnungVersion(eigeneZweiteVersionId, 2, eigeneErsteVersionId),
                    new AbrechnungVersion(fremdeErsteVersionId, 1, null),
                    new AbrechnungVersion(fremdeZweiteVersionId, 2, fremdeErsteVersionId)));

            final List<AbrechnungVersion> versionen = unitUnderTest.getVersionenOfAbrechnung(PROJEKT_ID, eigeneErsteVersionId);

            assertThat(versionen).extracting(AbrechnungVersion::id)
                    .containsExactly(eigeneZweiteVersionId, eigeneErsteVersionId);
        }

        @Test
        void givenVersionenInArbitraryOrder_thenStillReturnThemNewestFirst() {
            final UUID ersteVersionId = UUID.randomUUID();
            final UUID zweiteVersionId = UUID.randomUUID();
            final UUID dritteVersionId = UUID.randomUUID();
            when(abrechnungRepository.findByProjektId(PROJEKT_ID)).thenReturn(List.of(
                    new AbrechnungVersion(zweiteVersionId, 2, ersteVersionId),
                    new AbrechnungVersion(dritteVersionId, 3, zweiteVersionId),
                    new AbrechnungVersion(ersteVersionId, 1, null)));

            final List<AbrechnungVersion> versionen = unitUnderTest.getVersionenOfAbrechnung(PROJEKT_ID, ersteVersionId);

            assertThat(versionen).extracting(AbrechnungVersion::versionsnummer).containsExactly(3, 2, 1);
        }

        @Test
        void givenUnknownAbrechnung_thenThrowNotFound() {
            final UUID abrechnungId = UUID.randomUUID();
            when(abrechnungRepository.findByProjektId(PROJEKT_ID))
                    .thenReturn(List.of(new AbrechnungVersion(UUID.randomUUID(), 1, null)));

            assertThatThrownBy(() -> unitUnderTest.getVersionenOfAbrechnung(PROJEKT_ID, abrechnungId))
                    .isInstanceOf(NotFoundException.class)
                    .hasMessageContaining(abrechnungId.toString());
        }

        @Test
        void givenProjektWithoutAbrechnungen_thenThrowNotFound() {
            final UUID abrechnungId = UUID.randomUUID();
            when(abrechnungRepository.findByProjektId(PROJEKT_ID)).thenReturn(List.of());

            assertThatThrownBy(() -> unitUnderTest.getVersionenOfAbrechnung(PROJEKT_ID, abrechnungId))
                    .isInstanceOf(NotFoundException.class)
                    .hasMessageContaining(abrechnungId.toString());
        }

        @Test
        void givenProjektOutsideTheStadtbezirkeOfTheUser_thenThrowForbiddenWithoutLoadingVersionen() {
            final UUID abrechnungId = UUID.randomUUID();
            doThrow(new ForbiddenException("forbidden")).when(projektZugriffService).checkZugriffOnProjekt(PROJEKT_ID);

            assertThatThrownBy(() -> unitUnderTest.getVersionenOfAbrechnung(PROJEKT_ID, abrechnungId))
                    .isInstanceOf(ForbiddenException.class);
            verify(abrechnungRepository, never()).findByProjektId(any(UUID.class));
        }
    }

    @Nested
    class CreateNextVersion {
        @Test
        void givenVorgaenger_thenSaveTheChangedDataAsTheNextVersion() {
            final UUID vorgaengerId = UUID.randomUUID();
            final AbrechnungEntity vorgaenger = new AbrechnungEntity();
            vorgaenger.setId(vorgaengerId);
            vorgaenger.setProjektId(PROJEKT_ID);
            vorgaenger.setVersionsnummer(2);
            vorgaenger.setGeschaeftspartnerId("1000000001");
            vorgaenger.setZeitraumVon(VON);
            vorgaenger.setZeitraumBis(BIS);
            vorgaenger.setAbrechnungsArt(AbrechnungsArt.ENDABRECHNUNG);

            final AbrechnungPosition position = new AbrechnungPosition(null, VON, BIS, new BigDecimal("15.00"),
                    new BigDecimal("3.00"), new BigDecimal("45.00"));
            final AbrechnungNutzungsobjekt nutzungsobjekt = new AbrechnungNutzungsobjekt(
                    null, Adressart.ADRESSE, "Sendlinger Straße", "1", null, null, null, List.of(Nutzung.BAUZAUN), null,
                    null, null, null, null, false, List.of(position), List.of());
            final Abrechnung geaenderteAbrechnung = new Abrechnung(null, PROJEKT_ID, 0, null, "1000000002", false, null, null,
                    VON, BIS, AbrechnungsArt.ZWISCHENABRECHNUNG, null, false, List.of(nutzungsobjekt));

            final UUID savedId = UUID.randomUUID();
            when(abrechnungRepository.findByIdAndProjektId(vorgaengerId, PROJEKT_ID)).thenReturn(Optional.of(vorgaenger));
            when(abrechnungRepository.existsByVorgaengerAbrechnungId(vorgaengerId)).thenReturn(false);
            when(projektService.getProjekt(PROJEKT_ID))
                    .thenReturn(new Projekt(PROJEKT_ID, "2026-0001", Stadtbezirk.BEZIRK_01_ALTSTADT_LEHEL, VON, BIS, BigDecimal.ZERO, List.of(), null,
                            List.of(), List.of(), false, false));
            when(abrechnungRepository.save(any(AbrechnungEntity.class))).thenAnswer(invocation -> {
                final AbrechnungEntity toSave = invocation.getArgument(0);
                toSave.setId(savedId);
                // Saving hands out the ids, and the Positionen are read back below the Nutzungsobjekt they name.
                toSave.getNutzungsobjekte().forEach(gespeichertesNutzungsobjekt -> gespeichertesNutzungsobjekt.setId(UUID.randomUUID()));
                toSave.getPositionen().forEach(gespeichertePosition -> gespeichertePosition.setId(UUID.randomUUID()));
                return toSave;
            });

            final Abrechnung result = unitUnderTest.createNextVersion(vorgaengerId, geaenderteAbrechnung);

            final ArgumentCaptor<AbrechnungEntity> savedCaptor = ArgumentCaptor.forClass(AbrechnungEntity.class);
            verify(abrechnungRepository).save(savedCaptor.capture());
            final AbrechnungEntity saved = savedCaptor.getValue();
            assertThat(saved.getVersionsnummer()).isEqualTo(3);
            assertThat(saved.getVorgaengerAbrechnungId()).isEqualTo(vorgaengerId);
            assertThat(saved.getGeschaeftspartnerId()).isEqualTo("1000000002");
            assertThat(saved.getAbrechnungsArt()).isEqualTo(AbrechnungsArt.ZWISCHENABRECHNUNG);
            assertThat(saved.getNutzungsobjekte()).hasSize(1);

            assertThat(result.id()).isEqualTo(savedId);
            assertThat(result.versionsnummer()).isEqualTo(3);
            assertThat(result.neuereVersionVorhanden()).isFalse();
            assertThat(result.nutzungsobjekte().getFirst().adresse()).isEqualTo("Sendlinger Straße");
        }

        @Test
        void givenVorgaenger_thenCreateTheBerechnungAndThePdfOfTheNextVersion() {
            final UUID vorgaengerId = UUID.randomUUID();
            final AbrechnungEntity vorgaenger = new AbrechnungEntity();
            vorgaenger.setId(vorgaengerId);
            vorgaenger.setProjektId(PROJEKT_ID);
            vorgaenger.setVersionsnummer(1);
            vorgaenger.setGeschaeftspartnerId("1000000001");
            vorgaenger.setZeitraumVon(VON);
            vorgaenger.setZeitraumBis(BIS);
            vorgaenger.setAbrechnungsArt(AbrechnungsArt.ENDABRECHNUNG);

            final AbrechnungPosition position = new AbrechnungPosition(null, VON, BIS, new BigDecimal("15.00"),
                    new BigDecimal("3.00"), new BigDecimal("45.00"));
            final AbrechnungNutzungsobjekt nutzungsobjekt = new AbrechnungNutzungsobjekt(
                    null, Adressart.ADRESSE, "Sendlinger Straße", "1", null, null, null, List.of(Nutzung.BAUZAUN), null,
                    null, null, null, null, false, List.of(position), List.of());
            final Abrechnung geaenderteAbrechnung = new Abrechnung(null, PROJEKT_ID, 0, null, "1000000001", false, null, null,
                    VON, BIS, AbrechnungsArt.ENDABRECHNUNG, null, false, List.of(nutzungsobjekt));

            when(abrechnungRepository.findByIdAndProjektId(vorgaengerId, PROJEKT_ID)).thenReturn(Optional.of(vorgaenger));
            when(abrechnungRepository.existsByVorgaengerAbrechnungId(vorgaengerId)).thenReturn(false);
            final Projekt projekt = new Projekt(PROJEKT_ID, "2026-0001", Stadtbezirk.BEZIRK_01_ALTSTADT_LEHEL, VON, BIS, BigDecimal.ZERO, List.of(), null,
                    List.of(), List.of(), false, false);
            final Berechnungsergebnis ergebnis = new Berechnungsergebnis(1, VON, BIS, "Zusammenfassung", "Berechnungslog",
                    new BigDecimal("202.50"), BigDecimal.ZERO, new BigDecimal("42.00"), new BigDecimal("244.50"), new BigDecimal("244.50"),
                    List.of(), List.of());
            when(projektService.getProjekt(PROJEKT_ID)).thenReturn(projekt);
            when(abrechnungRepository.save(any(AbrechnungEntity.class))).thenAnswer(invocation -> {
                final AbrechnungEntity toSave = invocation.getArgument(0);
                toSave.setId(UUID.randomUUID());
                // Saving hands out the ids, and the Positionen are read back below the Nutzungsobjekt they name.
                toSave.getNutzungsobjekte().forEach(gespeichertesNutzungsobjekt -> gespeichertesNutzungsobjekt.setId(UUID.randomUUID()));
                toSave.getPositionen().forEach(gespeichertePosition -> gespeichertePosition.setId(UUID.randomUUID()));
                return toSave;
            });
            when(berechnungService.calculateAndSave(eq(projekt), any(Abrechnung.class), eq(List.of()))).thenReturn(ergebnis);

            final Abrechnung result = unitUnderTest.createNextVersion(vorgaengerId, geaenderteAbrechnung);

            verify(berechnungService).calculateAndSave(projekt, result, List.of());
            verify(pdfService).createAndStoreBerechnungPdf(result, ergebnis);
        }

        @Test
        void givenVorgaengerThatAlreadyHasANachfolger_thenThrowConflict() {
            final UUID vorgaengerId = UUID.randomUUID();
            final AbrechnungEntity vorgaenger = new AbrechnungEntity();
            vorgaenger.setId(vorgaengerId);
            vorgaenger.setProjektId(PROJEKT_ID);
            vorgaenger.setVersionsnummer(1);
            vorgaenger.setGeschaeftspartnerId("1000000001");
            vorgaenger.setZeitraumVon(VON);
            vorgaenger.setZeitraumBis(BIS);
            vorgaenger.setAbrechnungsArt(AbrechnungsArt.ENDABRECHNUNG);

            final Abrechnung abrechnung = new Abrechnung(null, PROJEKT_ID, 0, null, "1000000001", false, null, null, VON, BIS,
                    AbrechnungsArt.ENDABRECHNUNG, null, false, List.of());

            when(abrechnungRepository.findByIdAndProjektId(vorgaengerId, PROJEKT_ID)).thenReturn(Optional.of(vorgaenger));
            when(abrechnungRepository.existsByVorgaengerAbrechnungId(vorgaengerId)).thenReturn(true);

            assertThatThrownBy(() -> unitUnderTest.createNextVersion(vorgaengerId, abrechnung))
                    .isInstanceOf(ConflictException.class)
                    .hasMessageContaining(vorgaengerId.toString());
            verify(abrechnungRepository, never()).save(any(AbrechnungEntity.class));
            verify(berechnungService, never()).calculateAndSave(any(), any(), any());
            verify(pdfService, never()).createAndStoreBerechnungPdf(any(), any());
        }

        @Test
        void givenVorgaengerOfAnotherProjekt_thenThrowNotFound() {
            final UUID vorgaengerId = UUID.randomUUID();
            final Abrechnung abrechnung = new Abrechnung(null, PROJEKT_ID, 0, null, "1000000001", false, null, null, VON, BIS,
                    AbrechnungsArt.ENDABRECHNUNG, null, false, List.of());
            when(abrechnungRepository.findByIdAndProjektId(vorgaengerId, PROJEKT_ID)).thenReturn(Optional.empty());

            assertThatThrownBy(() -> unitUnderTest.createNextVersion(vorgaengerId, abrechnung))
                    .isInstanceOf(NotFoundException.class)
                    .hasMessageContaining(vorgaengerId.toString());
            verify(abrechnungRepository, never()).save(any(AbrechnungEntity.class));
        }

        @Test
        void givenProjektOutsideTheStadtbezirkeOfTheUser_thenThrowForbiddenWithoutSaving() {
            final UUID vorgaengerId = UUID.randomUUID();
            final Abrechnung abrechnung = new Abrechnung(null, PROJEKT_ID, 0, null, "1000000001", false, null, null, VON, BIS,
                    AbrechnungsArt.ENDABRECHNUNG, null, false, List.of());
            doThrow(new ForbiddenException("forbidden")).when(projektZugriffService).checkZugriffOnProjekt(PROJEKT_ID);

            assertThatThrownBy(() -> unitUnderTest.createNextVersion(vorgaengerId, abrechnung))
                    .isInstanceOf(ForbiddenException.class);
            verify(abrechnungRepository, never()).findByIdAndProjektId(any(UUID.class), any(UUID.class));
            verify(abrechnungRepository, never()).save(any(AbrechnungEntity.class));
        }
    }

    @Nested
    class ResolvePreexistingNutzungsobjekte {
        @Test
        void givenUebernommenesNutzungsobjekt_thenTakeItsStoredDetailsWithTheEnteredPositionenAndMasten() {
            final UUID nutzungsobjektId = UUID.randomUUID();
            final NutzungsobjektEntity storedNutzungsobjekt = new NutzungsobjektEntity();
            storedNutzungsobjekt.setId(nutzungsobjektId);
            storedNutzungsobjekt.setAufschlag50prozent(true);
            storedNutzungsobjekt.setBemerkung("Aus der Erstabrechnung");
            storedNutzungsobjekt.addNutzung(Nutzung.BAUZAUN);

            final AdressdatenEmbeddable storedAdressdaten = storedNutzungsobjekt.getAdressdaten();
            storedAdressdaten.setArt(Adressart.ADRESSE);
            storedAdressdaten.setAdresse("Marienplatz");
            storedAdressdaten.setHausnummerVon("8");

            final AbrechnungPosition enteredPosition = new AbrechnungPosition(null, VON, BIS, new BigDecimal("15.00"),
                    new BigDecimal("3.00"), new BigDecimal("45.00"));
            final AbrechnungMast enteredMast = new AbrechnungMast(null, VON, BIS);
            final AbrechnungNutzungsobjekt uebernommenesNutzungsobjekt = new AbrechnungNutzungsobjekt(
                    nutzungsobjektId, Adressart.ADRESSE, "Sendlinger Straße", "1", null, null, null, List.of(Nutzung.CONTAINER), null,
                    null, null, null, "Wird ignoriert", false, List.of(enteredPosition), List.of(enteredMast));
            final Abrechnung abrechnung = new Abrechnung(null, PROJEKT_ID, 0, null, "1000000001", false, null, null, VON, BIS,
                    AbrechnungsArt.ENDABRECHNUNG, null, false, List.of(uebernommenesNutzungsobjekt));

            when(nutzungsobjektService.selectedPreexistingNutzungsobjekte(abrechnung))
                    .thenReturn(Map.of(nutzungsobjektId, storedNutzungsobjekt));

            final Abrechnung result = unitUnderTest.resolvePreexistingNutzungsobjekte(abrechnung);

            assertThat(result.nutzungsobjekte()).singleElement().satisfies(nutzungsobjekt -> {
                assertThat(nutzungsobjekt.id()).isEqualTo(nutzungsobjektId);
                assertThat(nutzungsobjekt.adresse()).isEqualTo("Marienplatz");
                assertThat(nutzungsobjekt.hausnummerVon()).isEqualTo("8");
                assertThat(nutzungsobjekt.nutzungen()).containsExactly(Nutzung.BAUZAUN);
                assertThat(nutzungsobjekt.bemerkung()).isEqualTo("Aus der Erstabrechnung");
                assertThat(nutzungsobjekt.aufschlag50prozent()).isTrue();
                assertThat(nutzungsobjekt.positionen()).containsExactly(enteredPosition);
                assertThat(nutzungsobjekt.masten()).containsExactly(enteredMast);
            });
        }

        @Test
        void givenOnlyNewNutzungsobjekte_thenKeepTheAbrechnungAsEntered() {
            final AbrechnungPosition position = new AbrechnungPosition(null, VON, BIS, new BigDecimal("12.00"),
                    new BigDecimal("3.00"), new BigDecimal("36.00"));
            final AbrechnungNutzungsobjekt newNutzungsobjekt = new AbrechnungNutzungsobjekt(
                    null, Adressart.ADRESSE, "Kaufingerstraße", "1", null, null, null, List.of(Nutzung.BAUZAUN), null,
                    null, null, null, null, true, List.of(position), List.of());
            final Widerspruch widerspruch = new Widerspruch(UUID.randomUUID(), VON, null, null, null, null, false, false, null);
            final Abrechnung abrechnung = new Abrechnung(UUID.randomUUID(), PROJEKT_ID, 2, UUID.randomUUID(), "1000000001", true,
                    "1000000002", ZustellungsbevollmaechtigterTyp.BETREUER, VON, BIS, AbrechnungsArt.ZWISCHENABRECHNUNG, widerspruch,
                    false, List.of(newNutzungsobjekt));

            final Abrechnung result = unitUnderTest.resolvePreexistingNutzungsobjekte(abrechnung);

            assertThat(result).isEqualTo(abrechnung);
        }

        @Test
        void givenProjektOutsideTheStadtbezirkeOfTheUser_thenThrowForbiddenWithoutLoadingNutzungsobjekte() {
            final AbrechnungPosition position = new AbrechnungPosition(null, VON, BIS, new BigDecimal("12.00"),
                    new BigDecimal("3.00"), new BigDecimal("36.00"));
            final AbrechnungNutzungsobjekt uebernommenesNutzungsobjekt = new AbrechnungNutzungsobjekt(
                    UUID.randomUUID(), Adressart.ADRESSE, "Marienplatz", "8", null, null, null, List.of(Nutzung.BAUZAUN), null,
                    null, null, null, null, false, List.of(position), List.of());
            final Abrechnung abrechnung = new Abrechnung(null, PROJEKT_ID, 0, null, "1000000001", false, null, null, VON, BIS,
                    AbrechnungsArt.ENDABRECHNUNG, null, false, List.of(uebernommenesNutzungsobjekt));
            doThrow(new ForbiddenException("forbidden")).when(projektZugriffService).checkZugriffOnProjekt(PROJEKT_ID);

            assertThatThrownBy(() -> unitUnderTest.resolvePreexistingNutzungsobjekte(abrechnung))
                    .isInstanceOf(ForbiddenException.class);
            verify(nutzungsobjektService, never()).selectedPreexistingNutzungsobjekte(any());
        }
    }
}
