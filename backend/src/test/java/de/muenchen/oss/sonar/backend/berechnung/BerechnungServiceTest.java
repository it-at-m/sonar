package de.muenchen.oss.sonar.backend.berechnung;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.verify;

import de.muenchen.oss.sonar.backend.abrechnung.AbrechnungsArt;
import de.muenchen.oss.sonar.backend.abrechnung.domain.Abrechnung;
import de.muenchen.oss.sonar.backend.abrechnung.domain.AbrechnungMast;
import de.muenchen.oss.sonar.backend.abrechnung.domain.AbrechnungNutzungsobjekt;
import de.muenchen.oss.sonar.backend.abrechnung.domain.AbrechnungPosition;
import de.muenchen.oss.sonar.backend.berechnung.domain.Berechnungsergebnis;
import de.muenchen.oss.sonar.backend.berechnung.domain.VorgaengerProjekt;
import de.muenchen.oss.sonar.backend.berechnung.gebuehren.Flaechengroessenstufe;
import de.muenchen.oss.sonar.backend.berechnung.gebuehren.Flaechenzeitindex;
import de.muenchen.oss.sonar.backend.berechnung.gebuehren.Mastzahlstufe;
import de.muenchen.oss.sonar.backend.berechnung.gebuehren.Mastzeitindex;
import de.muenchen.oss.sonar.backend.common.Adressart;
import de.muenchen.oss.sonar.backend.projekt.domain.LinkedProjekt;
import de.muenchen.oss.sonar.backend.projekt.domain.Projekt;
import de.muenchen.oss.sonar.backend.stadtbezirk.Stadtbezirk;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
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

@ExtendWith(MockitoExtension.class)
class BerechnungServiceTest {

    private static final UUID PROJEKT_ID = UUID.randomUUID();
    private static final UUID ABRECHNUNG_ID = UUID.randomUUID();

    private static final LocalDate BEGINN = LocalDate.of(2025, 1, 6);
    private static final LocalDate ENDE = LocalDate.of(2025, 1, 26);

    @Mock
    private BerechnungRepository berechnungRepository;

    @Spy
    private final BerechnungEntityMapper berechnungEntityMapper = Mappers.getMapper(BerechnungEntityMapper.class);

    @InjectMocks
    private BerechnungService unitUnderTest;

    @Nested
    class CalculateAndSave {

        @Test
        void givenAbrechnungWithFlaecheAndMast_thenStoreTheResultForThatAbrechnung() {
            final AbrechnungPosition position = new AbrechnungPosition(UUID.randomUUID(), BEGINN, ENDE,
                    new BigDecimal("50.00"), new BigDecimal("1.00"), new BigDecimal("50.00"));
            final AbrechnungMast mast = new AbrechnungMast(UUID.randomUUID(), BEGINN, ENDE);
            final UUID nutzungsobjektId = UUID.randomUUID();
            final AbrechnungNutzungsobjekt nutzungsobjekt = new AbrechnungNutzungsobjekt(nutzungsobjektId, Adressart.ADRESSE,
                    "Musterstrasse", "1", null, null, null, null, null, null, null, null, null, false, List.of(position), List.of(mast));
            final Abrechnung abrechnung = new Abrechnung(ABRECHNUNG_ID, PROJEKT_ID, 1, null, "1000000001", false, null, null,
                    BEGINN, ENDE, AbrechnungsArt.ENDABRECHNUNG, null, false, List.of(nutzungsobjekt));
            final Projekt projekt = new Projekt(PROJEKT_ID, "P-0001", Stadtbezirk.BEZIRK_01_ALTSTADT_LEHEL, BEGINN, ENDE, new BigDecimal("42"), List.of(), null,
                    List.of(), List.of(), false, false);

            final Berechnungsergebnis result = unitUnderTest.calculateAndSave(projekt, abrechnung, List.of());

            final ArgumentCaptor<BerechnungEntity> savedCaptor = ArgumentCaptor.forClass(BerechnungEntity.class);
            verify(berechnungRepository).save(savedCaptor.capture());
            final BerechnungEntity saved = savedCaptor.getValue();
            assertThat(saved.getAbrechnungId()).isEqualTo(ABRECHNUNG_ID);
            assertThat(saved.getAbrechnungszeitraumVon()).isEqualTo(BEGINN);
            assertThat(saved.getAbrechnungszeitraumBis()).isEqualTo(ENDE);
            assertThat(saved.getGebuehrFlaechen()).isEqualByComparingTo("225");
            assertThat(saved.getGebuehrUeberspannungen()).isEqualByComparingTo("50");
            assertThat(saved.getGebuehrVerwaltung()).isEqualByComparingTo("42");
            assertThat(saved.getGebuehrGesamt()).isEqualByComparingTo("317");
            assertThat(saved.getGebuehrZahlung()).isEqualByComparingTo("317");
            assertThat(result.gebuehrGesamt()).isEqualByComparingTo(saved.getGebuehrGesamt());
            assertThat(saved.getFlaechenabschnitte()).singleElement().satisfies(flaechenabschnitt -> {
                assertThat(flaechenabschnitt.getWocheBeginn()).isEqualTo(1);
                assertThat(flaechenabschnitt.getWocheEnde()).isEqualTo(3);
                assertThat(flaechenabschnitt.getWocheDauer()).isEqualTo(3);
                assertThat(flaechenabschnitt.getGebuehr()).isEqualByComparingTo("225");
                assertThat(flaechenabschnitt.getPosten()).singleElement().satisfies(flaechenposten -> {
                    assertThat(flaechenposten.getGebuehrenstufe()).isEqualTo(Flaechengroessenstufe.STUFE_1);
                    assertThat(flaechenposten.getZeitindex()).isEqualTo(Flaechenzeitindex.ZEITINDEX_1);
                    assertThat(flaechenposten.isAufschlag50prozent()).isFalse();
                    assertThat(flaechenposten.getFlaecheQm()).isEqualTo(50);
                    assertThat(flaechenposten.getGebuehr()).isEqualByComparingTo("225");
                    assertThat(flaechenposten.getVerteilung()).singleElement().satisfies(flaechenverteilung -> {
                        assertThat(flaechenverteilung.getNutzungsobjektId()).isEqualTo(nutzungsobjektId);
                        assertThat(flaechenverteilung.getFlaecheQm()).isEqualByComparingTo("50");
                    });
                });
            });
            assertThat(saved.getUeberspannungsadressen()).singleElement().satisfies(ueberspannungsadresse -> {
                assertThat(ueberspannungsadresse.getNutzungsobjektId()).isEqualTo(nutzungsobjektId);
                assertThat(ueberspannungsadresse.getGebuehr()).isEqualByComparingTo("50");
                assertThat(ueberspannungsadresse.getAbschnitte()).singleElement().satisfies(abschnitt -> {
                    assertThat(abschnitt.getMonatBeginn()).isEqualTo(1);
                    assertThat(abschnitt.getMonatEnde()).isEqualTo(1);
                    assertThat(abschnitt.getMonatDauer()).isEqualTo(1);
                    assertThat(abschnitt.getGebuehr()).isEqualByComparingTo("50");
                    assertThat(abschnitt.getPosten()).singleElement().satisfies(mastposten -> {
                        assertThat(mastposten.getGebuehrenstufe()).isEqualTo(Mastzahlstufe.ERSTER_MAST);
                        assertThat(mastposten.getZeitindex()).isEqualTo(Mastzeitindex.ZEITINDEX_1);
                        assertThat(mastposten.getGebuehr()).isEqualByComparingTo("50");
                    });
                });
            });
        }

        @Test
        void givenAPositionRunningBeyondTheZeitraumBis_thenStoreOnlyWhatIsChargedUpToIt() {
            final AbrechnungPosition position = new AbrechnungPosition(UUID.randomUUID(), BEGINN, LocalDate.of(2025, 3, 30),
                    new BigDecimal("50.00"), new BigDecimal("1.00"), new BigDecimal("50.00"));
            final AbrechnungNutzungsobjekt nutzungsobjekt = new AbrechnungNutzungsobjekt(UUID.randomUUID(), Adressart.ADRESSE,
                    "Musterstrasse", "1", null, null, null, null, null, null, null, null, null, false, List.of(position), List.of());
            final Abrechnung abrechnung = new Abrechnung(ABRECHNUNG_ID, PROJEKT_ID, 1, null, "1000000001", false, null, null,
                    BEGINN, ENDE, AbrechnungsArt.ENDABRECHNUNG, null, false, List.of(nutzungsobjekt));
            final Projekt projekt = new Projekt(PROJEKT_ID, "P-0001", Stadtbezirk.BEZIRK_01_ALTSTADT_LEHEL, BEGINN, LocalDate.of(2025, 3, 30), BigDecimal.ZERO,
                    List.of(), null, List.of(), List.of(), false, false);

            unitUnderTest.calculateAndSave(projekt, abrechnung, List.of());

            final ArgumentCaptor<BerechnungEntity> savedCaptor = ArgumentCaptor.forClass(BerechnungEntity.class);
            verify(berechnungRepository).save(savedCaptor.capture());
            assertThat(savedCaptor.getValue().getAbrechnungszeitraumBis()).isEqualTo(ENDE);
            assertThat(savedCaptor.getValue().getGebuehrFlaechen()).isEqualByComparingTo("225");
        }

        @Test
        void givenVorgaengerProjekt_thenCountItsFlaechenForTheGebuehrenstufe() {
            final UUID vorgaengerProjektId = UUID.randomUUID();
            final AbrechnungPosition eigenePosition = new AbrechnungPosition(UUID.randomUUID(), BEGINN, ENDE,
                    new BigDecimal("8.00"), new BigDecimal("10.00"), new BigDecimal("80.00"));
            final AbrechnungNutzungsobjekt eigenesNutzungsobjekt = new AbrechnungNutzungsobjekt(UUID.randomUUID(), Adressart.ADRESSE,
                    "Musterstrasse", "1", null, null, null, null, null, null, null, null, null, false, List.of(eigenePosition), List.of());
            final Abrechnung abrechnung = new Abrechnung(ABRECHNUNG_ID, PROJEKT_ID, 1, null, "1000000001", false, null, null,
                    BEGINN, ENDE, AbrechnungsArt.ENDABRECHNUNG, null, false, List.of(eigenesNutzungsobjekt));
            final AbrechnungPosition positionAmMarienplatz = new AbrechnungPosition(UUID.randomUUID(), BEGINN, ENDE,
                    new BigDecimal("12.00"), new BigDecimal("10.00"), new BigDecimal("120.00"));
            final AbrechnungNutzungsobjekt nutzungsobjektAmMarienplatz = new AbrechnungNutzungsobjekt(UUID.randomUUID(),
                    Adressart.ADRESSE, "Marienplatz", "8", null, null, null, null, null, null, null, null, null, false,
                    List.of(positionAmMarienplatz), List.of());
            final Projekt projekt = new Projekt(PROJEKT_ID, "2026-0002", Stadtbezirk.BEZIRK_01_ALTSTADT_LEHEL, BEGINN, ENDE, BigDecimal.ZERO,
                    List.of(), vorgaengerProjektId, List.of(new LinkedProjekt(vorgaengerProjektId, "2026-0001")), List.of(), false, false);

            unitUnderTest.calculateAndSave(projekt, abrechnung,
                    List.of(new VorgaengerProjekt("2026-0001", List.of(nutzungsobjektAmMarienplatz))));

            final ArgumentCaptor<BerechnungEntity> savedCaptor = ArgumentCaptor.forClass(BerechnungEntity.class);
            verify(berechnungRepository).save(savedCaptor.capture());
            assertThat(savedCaptor.getValue().getFlaechenabschnitte()).singleElement()
                    .satisfies(flaechenabschnitt -> assertThat(flaechenabschnitt.getPosten())
                            .extracting(BerechnungFlaechenpostenEntity::getGebuehrenstufe)
                            .containsOnly(Flaechengroessenstufe.STUFE_3));
        }
    }
}
