package de.muenchen.oss.sonar.backend.berechnung;

import static de.muenchen.oss.sonar.backend.TestConstants.SPRING_TEST_PROFILE;
import static org.assertj.core.api.Assertions.assertThat;

import de.muenchen.oss.sonar.backend.TestConstants;
import de.muenchen.oss.sonar.backend.TestSecurityConfiguration;
import de.muenchen.oss.sonar.backend.abrechnung.AbrechnungEntity;
import de.muenchen.oss.sonar.backend.abrechnung.AbrechnungPositionEntity;
import de.muenchen.oss.sonar.backend.abrechnung.AbrechnungRepository;
import de.muenchen.oss.sonar.backend.abrechnung.AbrechnungsArt;
import de.muenchen.oss.sonar.backend.abrechnung.NutzungsobjektEntity;
import de.muenchen.oss.sonar.backend.abrechnung.dto.AbrechnungMastRequestDTO;
import de.muenchen.oss.sonar.backend.abrechnung.dto.AbrechnungNutzungsobjektRequestDTO;
import de.muenchen.oss.sonar.backend.abrechnung.dto.AbrechnungPositionRequestDTO;
import de.muenchen.oss.sonar.backend.abrechnung.dto.AbrechnungRequestDTO;
import de.muenchen.oss.sonar.backend.abrechnung.dto.AbrechnungResponseDTO;
import de.muenchen.oss.sonar.backend.berechnung.dto.BerechnungResponseDTO;
import de.muenchen.oss.sonar.backend.berechnung.dto.UeberspannungsadressabrechnungResponseDTO;
import de.muenchen.oss.sonar.backend.berechnung.gebuehren.Flaechengroessenstufe;
import de.muenchen.oss.sonar.backend.berechnung.gebuehren.Flaechenzeitindex;
import de.muenchen.oss.sonar.backend.berechnung.gebuehren.Mastzahlstufe;
import de.muenchen.oss.sonar.backend.berechnung.gebuehren.Mastzeitindex;
import de.muenchen.oss.sonar.backend.common.Adressart;
import de.muenchen.oss.sonar.backend.common.AdressdatenEmbeddable;
import de.muenchen.oss.sonar.backend.common.Nutzung;
import de.muenchen.oss.sonar.backend.projekt.ProjektAdresseEntity;
import de.muenchen.oss.sonar.backend.projekt.ProjektEntity;
import de.muenchen.oss.sonar.backend.projekt.ProjektRepository;
import de.muenchen.oss.sonar.backend.stadtbezirk.Stadtbezirk;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.resttestclient.autoconfigure.AutoConfigureRestTestClient;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.client.RestTestClient;
import org.springframework.transaction.support.TransactionTemplate;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.postgresql.PostgreSQLContainer;
import org.testcontainers.utility.DockerImageName;

@Testcontainers
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@AutoConfigureRestTestClient
@ActiveProfiles(profiles = { SPRING_TEST_PROFILE })
@Import(TestSecurityConfiguration.class)
class BerechnungIntegrationTest {

    private static final LocalDate BEGINN = LocalDate.of(2025, 1, 6);
    private static final LocalDate ENDE = LocalDate.of(2025, 1, 26);

    private static final String ABRECHNUNG_PATH = "/projekt/{projektId}/abrechnung";
    private static final String UNSAVED_PREVIEW_PATH = "/projekt/{projektId}/abrechnung/berechnung/preview";
    private static final String STORED_PREVIEW_PATH = "/projekt/{projektId}/abrechnung/{abrechnungId}/berechnung/preview";

    @Container
    @ServiceConnection
    @SuppressWarnings("unused")
    private static final PostgreSQLContainer POSTGRE_SQL_CONTAINER = new PostgreSQLContainer(
            DockerImageName.parse(TestConstants.TESTCONTAINERS_POSTGRES_IMAGE));

    @Autowired
    private RestTestClient restTestClient;

    @Autowired
    private AbrechnungRepository abrechnungRepository;

    @Autowired
    private BerechnungRepository berechnungRepository;

    @Autowired
    private ProjektRepository projektRepository;

    @Autowired
    private TransactionTemplate transactionTemplate;

    private UUID projektId;

    @BeforeEach
    public void setUp() {
        berechnungRepository.deleteAll();
        abrechnungRepository.deleteAll();
        projektRepository.deleteAll();

        final ProjektAdresseEntity adresse = new ProjektAdresseEntity();
        adresse.setAnzahlMahnungen(0);
        adresse.setSondernutzungErlaubt(false);

        final AdressdatenEmbeddable adressdaten = adresse.getAdressdaten();
        adressdaten.setArt(Adressart.ADRESSE);
        adressdaten.setAdresse("Marienplatz");
        adressdaten.setHausnummerVon("8");

        final ProjektEntity projekt = new ProjektEntity();
        projekt.setProjektnummer("2025-0001");
        projekt.setStadtbezirk(Stadtbezirk.BEZIRK_01_ALTSTADT_LEHEL);
        projekt.setAbrechnungBeginn(BEGINN);
        projekt.setAbrechnungEnde(ENDE);
        projekt.addAdresse(adresse);

        projektId = projektRepository.save(projekt).getId();
    }

    @Nested
    class PreviewBerechnungOfUnsavedAbrechnung {

        @Test
        void givenNewNutzungsobjekt_thenReturnTheBerechnungAndStoreNothing() {
            final AbrechnungNutzungsobjektRequestDTO nutzungsobjekt = new AbrechnungNutzungsobjektRequestDTO(null,
                    Adressart.ADRESSE, "Marienplatz", "8", null, null, null, List.of(Nutzung.BAUZAUN), null,
                    null, null, null, null, false,
                    List.of(new AbrechnungPositionRequestDTO(BEGINN, ENDE, new BigDecimal("10.00"), new BigDecimal("5.00"),
                            new BigDecimal("50.00"))),
                    List.of());
            final AbrechnungRequestDTO requestDTO = new AbrechnungRequestDTO("1000000001", false, null, null, BEGINN, ENDE,
                    AbrechnungsArt.ENDABRECHNUNG, new BigDecimal("42"), List.of(nutzungsobjekt));

            restTestClient.post()
                    .uri(UNSAVED_PREVIEW_PATH, projektId)
                    .header(HttpHeaders.AUTHORIZATION, "Bearer SB_Mitte")
                    .body(requestDTO)
                    .accept(MediaType.APPLICATION_JSON)
                    .exchange()
                    .expectStatus().isOk()
                    .expectBody(BerechnungResponseDTO.class)
                    .value(ergebnis -> {
                        assertThat(ergebnis.gebuehrFlaechen()).isEqualByComparingTo("225");
                        assertThat(ergebnis.gebuehrVerwaltung()).isEqualByComparingTo("42");
                        assertThat(ergebnis.gebuehrGesamt()).isEqualByComparingTo("267");
                    });

            assertThat(abrechnungRepository.count()).isZero();
            assertThat(berechnungRepository.count()).isZero();
        }

        @Test
        void givenUebernommenesNutzungsobjekt_thenChargeWhatSavingStores() {
            final AbrechnungPositionEntity storedPosition = new AbrechnungPositionEntity();
            storedPosition.setBeginn(BEGINN);
            storedPosition.setEnde(ENDE);
            storedPosition.setLaenge(new BigDecimal("12.00"));
            storedPosition.setBreite(new BigDecimal("3.00"));
            storedPosition.setFlaeche(new BigDecimal("36.00"));

            final NutzungsobjektEntity storedNutzungsobjekt = new NutzungsobjektEntity();
            storedNutzungsobjekt.setAufschlag50prozent(true);
            storedNutzungsobjekt.addNutzung(Nutzung.BAUZAUN);

            final AdressdatenEmbeddable storedAdressdaten = storedNutzungsobjekt.getAdressdaten();
            storedAdressdaten.setArt(Adressart.ADRESSE);
            storedAdressdaten.setAdresse("Marienplatz");
            storedAdressdaten.setHausnummerVon("8");

            final AbrechnungEntity storedAbrechnung = new AbrechnungEntity();
            storedAbrechnung.setProjektId(projektId);
            storedAbrechnung.setVersionsnummer(1);
            storedAbrechnung.setGeschaeftspartnerId("1000000001");
            storedAbrechnung.setZeitraumVon(BEGINN);
            storedAbrechnung.setZeitraumBis(ENDE);
            storedAbrechnung.setAbrechnungsArt(AbrechnungsArt.ENDABRECHNUNG);
            storedAbrechnung.setVerwaltungsgebuehr(new BigDecimal("42"));
            storedPosition.setNutzungsobjekt(storedNutzungsobjekt);
            storedAbrechnung.addNutzungsobjekt(storedNutzungsobjekt);
            storedAbrechnung.addPosition(storedPosition);
            final UUID nutzungsobjektId = abrechnungRepository.save(storedAbrechnung).getNutzungsobjekte().getFirst().getId();

            final AbrechnungNutzungsobjektRequestDTO uebernommenesNutzungsobjekt = new AbrechnungNutzungsobjektRequestDTO(
                    nutzungsobjektId, Adressart.ADRESSE, "Sendlinger Straße", "1", null, null, null, List.of(Nutzung.CONTAINER), null,
                    null, null, null, "Wird ignoriert", false,
                    List.of(new AbrechnungPositionRequestDTO(BEGINN, ENDE, new BigDecimal("10.00"), new BigDecimal("2.00"),
                            new BigDecimal("20.00")),
                            new AbrechnungPositionRequestDTO(BEGINN, ENDE, new BigDecimal("5.00"), new BigDecimal("2.00"),
                                    new BigDecimal("10.00"))),
                    List.of());
            final AbrechnungNutzungsobjektRequestDTO newNutzungsobjekt = new AbrechnungNutzungsobjektRequestDTO(null,
                    Adressart.ADRESSE, "Kaufingerstraße", "1", null, null, null, List.of(Nutzung.BAUZAUN), null,
                    null, null, null, null, false,
                    List.of(),
                    List.of(new AbrechnungMastRequestDTO(BEGINN, ENDE)));
            final AbrechnungRequestDTO requestDTO = new AbrechnungRequestDTO("1000000002", false, null, null, BEGINN, ENDE,
                    AbrechnungsArt.ENDABRECHNUNG, new BigDecimal("42"), List.of(uebernommenesNutzungsobjekt, newNutzungsobjekt));

            final BerechnungResponseDTO beforeSaving = restTestClient.post()
                    .uri(UNSAVED_PREVIEW_PATH, projektId)
                    .header(HttpHeaders.AUTHORIZATION, "Bearer SB_Mitte")
                    .body(requestDTO)
                    .accept(MediaType.APPLICATION_JSON)
                    .exchange()
                    .expectStatus().isOk()
                    .expectBody(BerechnungResponseDTO.class)
                    .returnResult()
                    .getResponseBody();

            final AbrechnungResponseDTO saved = restTestClient.post()
                    .uri(ABRECHNUNG_PATH, projektId)
                    .header(HttpHeaders.AUTHORIZATION, "Bearer SB_Mitte")
                    .body(requestDTO)
                    .accept(MediaType.APPLICATION_JSON)
                    .exchange()
                    .expectStatus().isCreated()
                    .expectBody(AbrechnungResponseDTO.class)
                    .returnResult()
                    .getResponseBody();
            assertThat(saved).isNotNull();

            final BerechnungResponseDTO afterSaving = restTestClient.post()
                    .uri(STORED_PREVIEW_PATH, projektId, saved.id())
                    .header(HttpHeaders.AUTHORIZATION, "Bearer SB_Mitte")
                    .accept(MediaType.APPLICATION_JSON)
                    .exchange()
                    .expectStatus().isOk()
                    .expectBody(BerechnungResponseDTO.class)
                    .returnResult()
                    .getResponseBody();

            assertThat(beforeSaving).isNotNull();
            assertThat(beforeSaving.gebuehrFlaechen()).isPositive();
            assertThat(beforeSaving.gebuehrUeberspannungen()).isPositive();
            assertThat(beforeSaving)
                    .usingRecursiveComparison()
                    .withComparatorForType(BigDecimal::compareTo, BigDecimal.class)
                    .isEqualTo(afterSaving);
        }

        @Test
        void givenUnknownUebernommenesNutzungsobjekt_thenReturnNotFound() {
            final AbrechnungNutzungsobjektRequestDTO nutzungsobjekt = new AbrechnungNutzungsobjektRequestDTO(UUID.randomUUID(),
                    Adressart.ADRESSE, "Marienplatz", "8", null, null, null, List.of(Nutzung.BAUZAUN), null,
                    null, null, null, null, false,
                    List.of(new AbrechnungPositionRequestDTO(BEGINN, ENDE, new BigDecimal("10.00"), new BigDecimal("5.00"),
                            new BigDecimal("50.00"))),
                    List.of());
            final AbrechnungRequestDTO requestDTO = new AbrechnungRequestDTO("1000000001", false, null, null, BEGINN, ENDE,
                    AbrechnungsArt.ENDABRECHNUNG, new BigDecimal("42"), List.of(nutzungsobjekt));

            restTestClient.post()
                    .uri(UNSAVED_PREVIEW_PATH, projektId)
                    .header(HttpHeaders.AUTHORIZATION, "Bearer SB_Mitte")
                    .body(requestDTO)
                    .accept(MediaType.APPLICATION_JSON)
                    .exchange()
                    .expectStatus().isNotFound();
        }

        @Test
        void givenUnknownProjekt_thenReturnNotFound() {
            final AbrechnungNutzungsobjektRequestDTO nutzungsobjekt = new AbrechnungNutzungsobjektRequestDTO(null,
                    Adressart.ADRESSE, "Marienplatz", "8", null, null, null, List.of(Nutzung.BAUZAUN), null,
                    null, null, null, null, false,
                    List.of(new AbrechnungPositionRequestDTO(BEGINN, ENDE, new BigDecimal("10.00"), new BigDecimal("5.00"),
                            new BigDecimal("50.00"))),
                    List.of());
            final AbrechnungRequestDTO requestDTO = new AbrechnungRequestDTO("1000000001", false, null, null, BEGINN, ENDE,
                    AbrechnungsArt.ENDABRECHNUNG, new BigDecimal("42"), List.of(nutzungsobjekt));

            restTestClient.post()
                    .uri(UNSAVED_PREVIEW_PATH, UUID.randomUUID())
                    .header(HttpHeaders.AUTHORIZATION, "Bearer SB_Mitte")
                    .body(requestDTO)
                    .accept(MediaType.APPLICATION_JSON)
                    .exchange()
                    .expectStatus().isNotFound();
        }

        @Test
        void givenProjektInStadtbezirkOfAnotherRoleAndUnknownNutzungsobjekt_thenReturnForbidden() {
            final AbrechnungNutzungsobjektRequestDTO nutzungsobjekt = new AbrechnungNutzungsobjektRequestDTO(UUID.randomUUID(),
                    Adressart.ADRESSE, "Marienplatz", "8", null, null, null, List.of(Nutzung.BAUZAUN), null,
                    null, null, null, null, false,
                    List.of(new AbrechnungPositionRequestDTO(BEGINN, ENDE, new BigDecimal("10.00"), new BigDecimal("5.00"),
                            new BigDecimal("50.00"))),
                    List.of());
            final AbrechnungRequestDTO requestDTO = new AbrechnungRequestDTO("1000000001", false, null, null, BEGINN, ENDE,
                    AbrechnungsArt.ENDABRECHNUNG, new BigDecimal("42"), List.of(nutzungsobjekt));

            restTestClient.post()
                    .uri(UNSAVED_PREVIEW_PATH, projektId)
                    .header(HttpHeaders.AUTHORIZATION, "Bearer SB_Nord")
                    .body(requestDTO)
                    .accept(MediaType.APPLICATION_JSON)
                    .exchange()
                    .expectStatus().isForbidden();
        }

        @Test
        void givenInvertedZeitraum_thenReturnBadRequest() {
            final AbrechnungNutzungsobjektRequestDTO nutzungsobjekt = new AbrechnungNutzungsobjektRequestDTO(null,
                    Adressart.ADRESSE, "Marienplatz", "8", null, null, null, List.of(Nutzung.BAUZAUN), null,
                    null, null, null, null, false,
                    List.of(new AbrechnungPositionRequestDTO(BEGINN, ENDE, new BigDecimal("10.00"), new BigDecimal("5.00"),
                            new BigDecimal("50.00"))),
                    List.of());
            final AbrechnungRequestDTO requestDTO = new AbrechnungRequestDTO("1000000001", false, null, null, ENDE, BEGINN,
                    AbrechnungsArt.ENDABRECHNUNG, new BigDecimal("42"), List.of(nutzungsobjekt));

            restTestClient.post()
                    .uri(UNSAVED_PREVIEW_PATH, projektId)
                    .header(HttpHeaders.AUTHORIZATION, "Bearer SB_Mitte")
                    .body(requestDTO)
                    .accept(MediaType.APPLICATION_JSON)
                    .exchange()
                    .expectStatus().isBadRequest();
        }

        @Test
        void givenPositionRunningBeyondTheZeitraumBis_thenChargeOnlyUpToIt() {
            final AbrechnungNutzungsobjektRequestDTO nutzungsobjekt = new AbrechnungNutzungsobjektRequestDTO(null,
                    Adressart.ADRESSE, "Marienplatz", "8", null, null, null, List.of(Nutzung.BAUZAUN), null,
                    null, null, null, null, false,
                    List.of(new AbrechnungPositionRequestDTO(BEGINN, LocalDate.of(2025, 3, 30), new BigDecimal("10.00"),
                            new BigDecimal("5.00"), new BigDecimal("50.00"))),
                    List.of());
            final AbrechnungRequestDTO requestDTO = new AbrechnungRequestDTO("1000000001", false, null, null, BEGINN, ENDE,
                    AbrechnungsArt.ENDABRECHNUNG, new BigDecimal("42"), List.of(nutzungsobjekt));

            restTestClient.post()
                    .uri(UNSAVED_PREVIEW_PATH, projektId)
                    .header(HttpHeaders.AUTHORIZATION, "Bearer SB_Mitte")
                    .body(requestDTO)
                    .accept(MediaType.APPLICATION_JSON)
                    .exchange()
                    .expectStatus().isOk()
                    .expectBody(BerechnungResponseDTO.class)
                    .value(ergebnis -> {
                        assertThat(ergebnis.abrechnungszeitraumBis()).isEqualTo(ENDE);
                        assertThat(ergebnis.gebuehrFlaechen()).isEqualByComparingTo("225");
                    });
        }

        @Test
        void givenFlaecheAndMast_thenSavingStoresTheBerechnungThePreviewShowed() {
            final AbrechnungNutzungsobjektRequestDTO nutzungsobjekt = new AbrechnungNutzungsobjektRequestDTO(null,
                    Adressart.ADRESSE, "Marienplatz", "8", null, null, null, List.of(Nutzung.BAUZAUN), null,
                    null, null, null, null, false,
                    List.of(new AbrechnungPositionRequestDTO(BEGINN, ENDE, new BigDecimal("10.00"), new BigDecimal("5.00"),
                            new BigDecimal("50.00"))),
                    List.of(new AbrechnungMastRequestDTO(BEGINN, ENDE)));
            final AbrechnungRequestDTO requestDTO = new AbrechnungRequestDTO("1000000001", false, null, null, BEGINN, ENDE,
                    AbrechnungsArt.ENDABRECHNUNG, new BigDecimal("42"), List.of(nutzungsobjekt));

            final BerechnungResponseDTO preview = restTestClient.post()
                    .uri(UNSAVED_PREVIEW_PATH, projektId)
                    .header(HttpHeaders.AUTHORIZATION, "Bearer SB_Mitte")
                    .body(requestDTO)
                    .accept(MediaType.APPLICATION_JSON)
                    .exchange()
                    .expectStatus().isOk()
                    .expectBody(BerechnungResponseDTO.class)
                    .returnResult()
                    .getResponseBody();

            final AbrechnungResponseDTO saved = restTestClient.post()
                    .uri(ABRECHNUNG_PATH, projektId)
                    .header(HttpHeaders.AUTHORIZATION, "Bearer SB_Mitte")
                    .body(requestDTO)
                    .accept(MediaType.APPLICATION_JSON)
                    .exchange()
                    .expectStatus().isCreated()
                    .expectBody(AbrechnungResponseDTO.class)
                    .returnResult()
                    .getResponseBody();

            assertThat(preview).isNotNull();
            assertThat(saved).isNotNull();
            transactionTemplate.executeWithoutResult(status -> {
                final List<BerechnungEntity> berechnungen = new ArrayList<>();
                berechnungRepository.findAll().forEach(berechnungen::add);
                assertThat(berechnungen).singleElement().satisfies(berechnung -> {
                    assertThat(berechnung.getAbrechnungId()).isEqualTo(saved.id());
                    assertThat(berechnung.getAbrechnungszeitraumVon()).isEqualTo(preview.abrechnungszeitraumVon());
                    assertThat(berechnung.getAbrechnungszeitraumBis()).isEqualTo(preview.abrechnungszeitraumBis());
                    assertThat(berechnung.getGebuehrFlaechen()).isEqualByComparingTo(preview.gebuehrFlaechen());
                    assertThat(berechnung.getGebuehrUeberspannungen()).isEqualByComparingTo(preview.gebuehrUeberspannungen());
                    assertThat(berechnung.getGebuehrVerwaltung()).isEqualByComparingTo(preview.gebuehrVerwaltung());
                    assertThat(berechnung.getGebuehrGesamt()).isEqualByComparingTo(preview.gebuehrGesamt());
                    assertThat(berechnung.getGebuehrZahlung()).isEqualByComparingTo(preview.gebuehrZahlung());
                    assertThat(berechnung.getFlaechenabschnitte())
                            .usingRecursiveComparison()
                            .comparingOnlyFields("wocheBeginn", "wocheEnde", "wocheDauer", "gebuehr")
                            .withComparatorForType(BigDecimal::compareTo, BigDecimal.class)
                            .isEqualTo(preview.bescheiddatenFlaechen());
                    assertThat(berechnung.getFlaechenabschnitte()).singleElement().satisfies(flaechenabschnitt -> assertThat(
                            flaechenabschnitt.getPosten()).singleElement().satisfies(flaechenposten -> {
                                assertThat(flaechenposten.getGebuehrenstufe()).isEqualTo(Flaechengroessenstufe.STUFE_1);
                                assertThat(flaechenposten.getZeitindex()).isEqualTo(Flaechenzeitindex.ZEITINDEX_1);
                                assertThat(flaechenposten.isAufschlag50prozent()).isFalse();
                                assertThat(flaechenposten.getFlaecheQm()).isEqualTo(50);
                                assertThat(flaechenposten.getGebuehr()).isEqualByComparingTo(preview.bescheiddatenFlaechen().getFirst().gebuehr());
                                assertThat(flaechenposten.getVerteilung()).singleElement().satisfies(flaechenverteilung -> {
                                    assertThat(flaechenverteilung.getNutzungsobjektId()).isEqualTo(saved.nutzungsobjekte().getFirst().id());
                                    assertThat(flaechenverteilung.getFlaecheQm()).isEqualByComparingTo("50");
                                });
                            }));
                    assertThat(berechnung.getUeberspannungsadressen()).singleElement().satisfies(ueberspannungsadresse -> {
                        final UeberspannungsadressabrechnungResponseDTO previewAdresse = preview.abrechnungenUeberspannungen().getFirst();
                        assertThat(ueberspannungsadresse.getNutzungsobjektId()).isEqualTo(saved.nutzungsobjekte().getFirst().id());
                        assertThat(ueberspannungsadresse.getGebuehr()).isEqualByComparingTo(previewAdresse.gebuehr());
                        assertThat(ueberspannungsadresse.getAbschnitte())
                                .usingRecursiveComparison()
                                .comparingOnlyFields("monatBeginn", "monatEnde", "monatDauer", "gebuehr")
                                .withComparatorForType(BigDecimal::compareTo, BigDecimal.class)
                                .isEqualTo(previewAdresse.abschnitte());
                        assertThat(ueberspannungsadresse.getAbschnitte()).singleElement().satisfies(abschnitt -> assertThat(
                                abschnitt.getPosten()).singleElement().satisfies(mastposten -> {
                                    assertThat(mastposten.getGebuehrenstufe()).isEqualTo(Mastzahlstufe.ERSTER_MAST);
                                    assertThat(mastposten.getZeitindex()).isEqualTo(Mastzeitindex.ZEITINDEX_1);
                                    assertThat(mastposten.getGebuehr()).isEqualByComparingTo(previewAdresse.gebuehr());
                                }));
                    });
                });
            });
        }
    }
}
