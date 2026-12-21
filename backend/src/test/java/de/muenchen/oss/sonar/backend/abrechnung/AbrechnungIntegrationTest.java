package de.muenchen.oss.sonar.backend.abrechnung;

import static de.muenchen.oss.sonar.backend.TestConstants.SPRING_TEST_PROFILE;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.tuple;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.verifyNoMoreInteractions;
import static org.mockito.Mockito.when;

import de.muenchen.oss.refarch.integration.cosys.application.port.out.GenerateDocumentOutPort;
import de.muenchen.oss.refarch.integration.cosys.domain.exception.DocumentGenerationException;
import de.muenchen.oss.refarch.integration.cosys.domain.model.GenerateDocument;
import de.muenchen.oss.refarch.integration.s3.application.port.out.S3OutPort;
import de.muenchen.oss.refarch.integration.s3.domain.exception.S3Exception;
import de.muenchen.oss.refarch.integration.s3.domain.model.FileReference;
import de.muenchen.oss.sonar.backend.TestConstants;
import de.muenchen.oss.sonar.backend.TestSecurityConfiguration;
import de.muenchen.oss.sonar.backend.abrechnung.dto.AbrechnungMastRequestDTO;
import de.muenchen.oss.sonar.backend.abrechnung.dto.AbrechnungNutzungsobjektRequestDTO;
import de.muenchen.oss.sonar.backend.abrechnung.dto.AbrechnungNutzungsobjektResponseDTO;
import de.muenchen.oss.sonar.backend.abrechnung.dto.AbrechnungPositionRequestDTO;
import de.muenchen.oss.sonar.backend.abrechnung.dto.AbrechnungPositionResponseDTO;
import de.muenchen.oss.sonar.backend.abrechnung.dto.AbrechnungRequestDTO;
import de.muenchen.oss.sonar.backend.abrechnung.dto.AbrechnungResponseDTO;
import de.muenchen.oss.sonar.backend.abrechnung.dto.AbrechnungVersionResponseDTO;
import de.muenchen.oss.sonar.backend.abrechnung.dto.AbrechnungsanschlussResponseDTO;
import de.muenchen.oss.sonar.backend.abrechnung.dto.NutzungsobjektResponseDTO;
import de.muenchen.oss.sonar.backend.berechnung.BerechnungEntity;
import de.muenchen.oss.sonar.backend.berechnung.BerechnungRepository;
import de.muenchen.oss.sonar.backend.berechnung.gebuehren.Flaechengroessenstufe;
import de.muenchen.oss.sonar.backend.berechnung.gebuehren.Flaechenzeitindex;
import de.muenchen.oss.sonar.backend.common.Adressart;
import de.muenchen.oss.sonar.backend.common.AdressdatenEmbeddable;
import de.muenchen.oss.sonar.backend.common.Nutzung;
import de.muenchen.oss.sonar.backend.projekt.ProjektAdresseEntity;
import de.muenchen.oss.sonar.backend.projekt.ProjektEntity;
import de.muenchen.oss.sonar.backend.projekt.ProjektRepository;
import de.muenchen.oss.sonar.backend.stadtbezirk.Stadtbezirk;
import java.io.ByteArrayInputStream;
import java.io.InputStream;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.resttestclient.autoconfigure.AutoConfigureRestTestClient;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.context.annotation.Import;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.client.RestTestClient;
import org.springframework.transaction.support.TransactionTemplate;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.postgresql.PostgreSQLContainer;
import org.testcontainers.utility.DockerImageName;
import reactor.core.publisher.Mono;
import tools.jackson.databind.JsonNode;

@Testcontainers
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@AutoConfigureRestTestClient
@ActiveProfiles(profiles = { SPRING_TEST_PROFILE })
@Import(TestSecurityConfiguration.class)
class AbrechnungIntegrationTest {

    private static final LocalDate VON = LocalDate.of(2026, 1, 1);
    private static final LocalDate BIS = LocalDate.of(2026, 3, 31);

    private static final String ABRECHNUNG_PATH = "/projekt/{projektId}/abrechnung";
    private static final String ABRECHNUNG_BY_ID_PATH = "/projekt/{projektId}/abrechnung/{abrechnungId}";
    private static final String ABRECHNUNG_VERSION_PATH = "/projekt/{projektId}/abrechnung/{abrechnungId}/version";
    private static final String ABRECHNUNG_PDF_PATH = "/projekt/{projektId}/abrechnung/{abrechnungId}/pdf";
    private static final String NUTZUNGSOBJEKT_PATH = "/projekt/{projektId}/abrechnung/nutzungsobjekt";
    private static final String ABRECHNUNGSANSCHLUSS_PATH = "/projekt/{projektId}/abrechnung/anschluss";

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

    @MockitoBean
    private GenerateDocumentOutPort generateDocumentOutPort;

    @MockitoBean
    private S3OutPort s3OutPort;

    private UUID projektId;

    @BeforeEach
    public void setUp() throws DocumentGenerationException {
        when(generateDocumentOutPort.generateCosysDocument(any()))
                .thenReturn(Mono.fromSupplier(() -> new ByteArrayInputStream("%PDF-1.4".getBytes(StandardCharsets.US_ASCII))));

        berechnungRepository.deleteAll();
        final List<AbrechnungEntity> gespeicherteAbrechnungen = new ArrayList<>();
        abrechnungRepository.findAll().forEach(gespeicherteAbrechnungen::add);
        gespeicherteAbrechnungen.stream()
                .sorted(Comparator.comparing(AbrechnungEntity::getVersionsnummer).reversed())
                .forEach(abrechnungRepository::delete);
        transactionTemplate.executeWithoutResult(status -> projektRepository.findAll()
                .forEach(projekt -> projekt.setVorgaengerProjektId(null)));
        projektRepository.deleteAll();

        final ProjektAdresseEntity adresse = new ProjektAdresseEntity();
        adresse.setAnzahlMahnungen(0);
        adresse.setSondernutzungErlaubt(false);

        final AdressdatenEmbeddable adressdaten = adresse.getAdressdaten();
        adressdaten.setArt(Adressart.ADRESSE);
        adressdaten.setAdresse("Marienplatz");
        adressdaten.setHausnummerVon("8");

        final ProjektEntity projekt = new ProjektEntity();
        projekt.setProjektnummer("2026-0001");
        projekt.setStadtbezirk(Stadtbezirk.BEZIRK_01_ALTSTADT_LEHEL);
        projekt.setAbrechnungBeginn(VON);
        projekt.setAbrechnungEnde(BIS);
        projekt.addAdresse(adresse);

        projektId = projektRepository.save(projekt).getId();
    }

    @Nested
    class GetAbrechnungenPage {

        @Test
        void givenAbrechnungenOfSeveralProjekte_thenReturnOnlyThoseOfTheRequestedProjekt() {
            final AbrechnungPositionEntity eigenePosition = new AbrechnungPositionEntity();
            eigenePosition.setBeginn(VON);
            eigenePosition.setEnde(BIS);
            eigenePosition.setLaenge(new BigDecimal("12.00"));
            eigenePosition.setBreite(new BigDecimal("3.00"));
            eigenePosition.setFlaeche(new BigDecimal("36.00"));

            final NutzungsobjektEntity eigenesNutzungsobjekt = new NutzungsobjektEntity();
            eigenesNutzungsobjekt.setAufschlag50prozent(true);

            final AdressdatenEmbeddable eigeneAdressdaten = eigenesNutzungsobjekt.getAdressdaten();
            eigeneAdressdaten.setArt(Adressart.ADRESSE);
            eigeneAdressdaten.setAdresse("Marienplatz");
            eigeneAdressdaten.setHausnummerVon("8");
            eigenesNutzungsobjekt.addNutzung(Nutzung.BAUZAUN);

            final AbrechnungEntity eigeneAbrechnung = new AbrechnungEntity();
            eigeneAbrechnung.setProjektId(projektId);
            eigeneAbrechnung.setVersionsnummer(1);
            eigeneAbrechnung.setGeschaeftspartnerId("1000000001");
            eigeneAbrechnung.setZeitraumVon(VON);
            eigeneAbrechnung.setZeitraumBis(BIS);
            eigeneAbrechnung.setAbrechnungsArt(AbrechnungsArt.ENDABRECHNUNG);
            eigenePosition.setNutzungsobjekt(eigenesNutzungsobjekt);
            eigeneAbrechnung.addNutzungsobjekt(eigenesNutzungsobjekt);
            eigeneAbrechnung.addPosition(eigenePosition);
            abrechnungRepository.save(eigeneAbrechnung);

            final ProjektEntity anderesProjekt = new ProjektEntity();
            anderesProjekt.setProjektnummer("2026-0002");
            anderesProjekt.setStadtbezirk(Stadtbezirk.BEZIRK_01_ALTSTADT_LEHEL);
            anderesProjekt.setAbrechnungBeginn(VON);
            anderesProjekt.setAbrechnungEnde(BIS);

            final ProjektAdresseEntity adresse = new ProjektAdresseEntity();
            adresse.setAnzahlMahnungen(0);
            adresse.setSondernutzungErlaubt(false);
            adresse.getAdressdaten().setArt(Adressart.ADRESSE);
            adresse.getAdressdaten().setAdresse("Sendlinger Straße");
            adresse.getAdressdaten().setHausnummerVon("1");
            anderesProjekt.addAdresse(adresse);

            final UUID anderesProjektId = projektRepository.save(anderesProjekt).getId();

            final AbrechnungEntity fremdeAbrechnung = new AbrechnungEntity();
            fremdeAbrechnung.setProjektId(anderesProjektId);
            fremdeAbrechnung.setVersionsnummer(1);
            fremdeAbrechnung.setGeschaeftspartnerId("1000000002");
            fremdeAbrechnung.setZeitraumVon(VON);
            fremdeAbrechnung.setZeitraumBis(BIS);
            fremdeAbrechnung.setAbrechnungsArt(AbrechnungsArt.ENDABRECHNUNG);

            final AbrechnungPositionEntity fremdePosition = new AbrechnungPositionEntity();
            fremdePosition.setBeginn(VON);
            fremdePosition.setEnde(BIS);
            fremdePosition.setLaenge(new BigDecimal("12.00"));
            fremdePosition.setBreite(new BigDecimal("3.00"));
            fremdePosition.setFlaeche(new BigDecimal("36.00"));

            final NutzungsobjektEntity fremdesNutzungsobjekt = new NutzungsobjektEntity();
            fremdesNutzungsobjekt.setAufschlag50prozent(true);

            final AdressdatenEmbeddable fremdeAdressdaten = fremdesNutzungsobjekt.getAdressdaten();
            fremdeAdressdaten.setArt(Adressart.ADRESSE);
            fremdeAdressdaten.setAdresse("Sendlinger Straße");
            fremdeAdressdaten.setHausnummerVon("1");
            fremdesNutzungsobjekt.addNutzung(Nutzung.BAUZAUN);

            fremdePosition.setNutzungsobjekt(fremdesNutzungsobjekt);
            fremdeAbrechnung.addNutzungsobjekt(fremdesNutzungsobjekt);
            fremdeAbrechnung.addPosition(fremdePosition);
            abrechnungRepository.save(fremdeAbrechnung);

            restTestClient.get()
                    .uri(uriBuilder -> uriBuilder
                            .path(ABRECHNUNG_PATH)
                            .build(projektId))
                    .header(HttpHeaders.AUTHORIZATION, "Bearer SB_Mitte")
                    .exchange()
                    .expectStatus().isOk()
                    .expectHeader().contentType(MediaType.APPLICATION_JSON)
                    .expectBody()
                    .jsonPath("$.content..geschaeftspartnerId")
                    .value(new ParameterizedTypeReference<List<String>>() {
                    }, geschaeftspartnerIds -> assertThat(geschaeftspartnerIds).containsExactly("1000000001"));
        }

        @Test
        void givenNoSortParameters_thenPageByDescendingZeitraumVonWithoutRepeatingOrSkipping() {
            final AbrechnungPositionEntity position0001 = new AbrechnungPositionEntity();
            position0001.setBeginn(VON);
            position0001.setEnde(BIS);
            position0001.setLaenge(new BigDecimal("12.00"));
            position0001.setBreite(new BigDecimal("3.00"));
            position0001.setFlaeche(new BigDecimal("36.00"));

            final NutzungsobjektEntity nutzungsobjekt0001 = new NutzungsobjektEntity();
            nutzungsobjekt0001.setAufschlag50prozent(true);

            final AdressdatenEmbeddable adressdaten0001 = nutzungsobjekt0001.getAdressdaten();
            adressdaten0001.setArt(Adressart.ADRESSE);
            adressdaten0001.setAdresse("Marienplatz");
            adressdaten0001.setHausnummerVon("8");
            nutzungsobjekt0001.addNutzung(Nutzung.BAUZAUN);

            final AbrechnungEntity abrechnung0001 = new AbrechnungEntity();
            abrechnung0001.setProjektId(projektId);
            abrechnung0001.setVersionsnummer(1);
            abrechnung0001.setGeschaeftspartnerId("1000000001");
            abrechnung0001.setZeitraumVon(LocalDate.of(2026, 1, 1));
            abrechnung0001.setZeitraumBis(BIS);
            abrechnung0001.setAbrechnungsArt(AbrechnungsArt.ENDABRECHNUNG);
            position0001.setNutzungsobjekt(nutzungsobjekt0001);
            abrechnung0001.addNutzungsobjekt(nutzungsobjekt0001);
            abrechnung0001.addPosition(position0001);
            abrechnungRepository.save(abrechnung0001);

            final AbrechnungPositionEntity position0002 = new AbrechnungPositionEntity();
            position0002.setBeginn(VON);
            position0002.setEnde(BIS);
            position0002.setLaenge(new BigDecimal("12.00"));
            position0002.setBreite(new BigDecimal("3.00"));
            position0002.setFlaeche(new BigDecimal("36.00"));

            final NutzungsobjektEntity nutzungsobjekt0002 = new NutzungsobjektEntity();
            nutzungsobjekt0002.setAufschlag50prozent(true);

            final AdressdatenEmbeddable adressdaten0002 = nutzungsobjekt0002.getAdressdaten();
            adressdaten0002.setArt(Adressart.ADRESSE);
            adressdaten0002.setAdresse("Marienplatz");
            adressdaten0002.setHausnummerVon("8");
            nutzungsobjekt0002.addNutzung(Nutzung.BAUZAUN);

            final AbrechnungEntity abrechnung0002 = new AbrechnungEntity();
            abrechnung0002.setProjektId(projektId);
            abrechnung0002.setVersionsnummer(1);
            abrechnung0002.setGeschaeftspartnerId("1000000002");
            abrechnung0002.setZeitraumVon(LocalDate.of(2026, 3, 1));
            abrechnung0002.setZeitraumBis(BIS);
            abrechnung0002.setAbrechnungsArt(AbrechnungsArt.ENDABRECHNUNG);
            position0002.setNutzungsobjekt(nutzungsobjekt0002);
            abrechnung0002.addNutzungsobjekt(nutzungsobjekt0002);
            abrechnung0002.addPosition(position0002);
            abrechnungRepository.save(abrechnung0002);

            final AbrechnungPositionEntity position0003 = new AbrechnungPositionEntity();
            position0003.setBeginn(VON);
            position0003.setEnde(BIS);
            position0003.setLaenge(new BigDecimal("12.00"));
            position0003.setBreite(new BigDecimal("3.00"));
            position0003.setFlaeche(new BigDecimal("36.00"));

            final NutzungsobjektEntity nutzungsobjekt0003 = new NutzungsobjektEntity();
            nutzungsobjekt0003.setAufschlag50prozent(true);

            final AdressdatenEmbeddable adressdaten0003 = nutzungsobjekt0003.getAdressdaten();
            adressdaten0003.setArt(Adressart.ADRESSE);
            adressdaten0003.setAdresse("Marienplatz");
            adressdaten0003.setHausnummerVon("8");
            nutzungsobjekt0003.addNutzung(Nutzung.BAUZAUN);

            final AbrechnungEntity abrechnung0003 = new AbrechnungEntity();
            abrechnung0003.setProjektId(projektId);
            abrechnung0003.setVersionsnummer(1);
            abrechnung0003.setGeschaeftspartnerId("1000000003");
            abrechnung0003.setZeitraumVon(LocalDate.of(2026, 2, 1));
            abrechnung0003.setZeitraumBis(BIS);
            abrechnung0003.setAbrechnungsArt(AbrechnungsArt.ENDABRECHNUNG);
            position0003.setNutzungsobjekt(nutzungsobjekt0003);
            abrechnung0003.addNutzungsobjekt(nutzungsobjekt0003);
            abrechnung0003.addPosition(position0003);
            abrechnungRepository.save(abrechnung0003);

            restTestClient.get()
                    .uri(uriBuilder -> uriBuilder
                            .path(ABRECHNUNG_PATH)
                            .queryParam("pageNumber", "0")
                            .queryParam("pageSize", "2")
                            .build(projektId))
                    .header(HttpHeaders.AUTHORIZATION, "Bearer SB_Mitte")
                    .exchange()
                    .expectStatus().isOk()
                    .expectBody()
                    .jsonPath("$.content..geschaeftspartnerId")
                    .value(new ParameterizedTypeReference<List<String>>() {
                    }, geschaeftspartnerIds -> assertThat(geschaeftspartnerIds).containsExactly("1000000002", "1000000003"));

            restTestClient.get()
                    .uri(uriBuilder -> uriBuilder
                            .path(ABRECHNUNG_PATH)
                            .queryParam("pageNumber", "1")
                            .queryParam("pageSize", "2")
                            .build(projektId))
                    .header(HttpHeaders.AUTHORIZATION, "Bearer SB_Mitte")
                    .exchange()
                    .expectStatus().isOk()
                    .expectBody()
                    .jsonPath("$.content..geschaeftspartnerId")
                    .value(new ParameterizedTypeReference<List<String>>() {
                    }, geschaeftspartnerIds -> assertThat(geschaeftspartnerIds).containsExactly("1000000001"));
        }

        @Test
        void givenZeitraumBisAscending_thenOrderByThatColumn() {
            final AbrechnungPositionEntity position0001 = new AbrechnungPositionEntity();
            position0001.setBeginn(VON);
            position0001.setEnde(BIS);
            position0001.setLaenge(new BigDecimal("12.00"));
            position0001.setBreite(new BigDecimal("3.00"));
            position0001.setFlaeche(new BigDecimal("36.00"));

            final NutzungsobjektEntity nutzungsobjekt0001 = new NutzungsobjektEntity();
            nutzungsobjekt0001.setAufschlag50prozent(true);

            final AdressdatenEmbeddable adressdaten0001 = nutzungsobjekt0001.getAdressdaten();
            adressdaten0001.setArt(Adressart.ADRESSE);
            adressdaten0001.setAdresse("Marienplatz");
            adressdaten0001.setHausnummerVon("8");
            nutzungsobjekt0001.addNutzung(Nutzung.BAUZAUN);

            final AbrechnungEntity abrechnung0001 = new AbrechnungEntity();
            abrechnung0001.setProjektId(projektId);
            abrechnung0001.setVersionsnummer(1);
            abrechnung0001.setGeschaeftspartnerId("1000000001");
            abrechnung0001.setZeitraumVon(VON);
            abrechnung0001.setZeitraumBis(LocalDate.of(2026, 6, 30));
            abrechnung0001.setAbrechnungsArt(AbrechnungsArt.ENDABRECHNUNG);
            position0001.setNutzungsobjekt(nutzungsobjekt0001);
            abrechnung0001.addNutzungsobjekt(nutzungsobjekt0001);
            abrechnung0001.addPosition(position0001);
            abrechnungRepository.save(abrechnung0001);

            final AbrechnungPositionEntity position0002 = new AbrechnungPositionEntity();
            position0002.setBeginn(VON);
            position0002.setEnde(BIS);
            position0002.setLaenge(new BigDecimal("12.00"));
            position0002.setBreite(new BigDecimal("3.00"));
            position0002.setFlaeche(new BigDecimal("36.00"));

            final NutzungsobjektEntity nutzungsobjekt0002 = new NutzungsobjektEntity();
            nutzungsobjekt0002.setAufschlag50prozent(true);

            final AdressdatenEmbeddable adressdaten0002 = nutzungsobjekt0002.getAdressdaten();
            adressdaten0002.setArt(Adressart.ADRESSE);
            adressdaten0002.setAdresse("Marienplatz");
            adressdaten0002.setHausnummerVon("8");
            nutzungsobjekt0002.addNutzung(Nutzung.BAUZAUN);

            final AbrechnungEntity abrechnung0002 = new AbrechnungEntity();
            abrechnung0002.setProjektId(projektId);
            abrechnung0002.setVersionsnummer(1);
            abrechnung0002.setGeschaeftspartnerId("1000000002");
            abrechnung0002.setZeitraumVon(VON);
            abrechnung0002.setZeitraumBis(LocalDate.of(2026, 3, 31));
            abrechnung0002.setAbrechnungsArt(AbrechnungsArt.ENDABRECHNUNG);
            position0002.setNutzungsobjekt(nutzungsobjekt0002);
            abrechnung0002.addNutzungsobjekt(nutzungsobjekt0002);
            abrechnung0002.addPosition(position0002);
            abrechnungRepository.save(abrechnung0002);

            restTestClient.get()
                    .uri(uriBuilder -> uriBuilder
                            .path(ABRECHNUNG_PATH)
                            .queryParam("sortBy", "ZEITRAUM_BIS")
                            .queryParam("sortDirection", "ASC")
                            .build(projektId))
                    .header(HttpHeaders.AUTHORIZATION, "Bearer SB_Mitte")
                    .exchange()
                    .expectStatus().isOk()
                    .expectBody()
                    .jsonPath("$.content..geschaeftspartnerId")
                    .value(new ParameterizedTypeReference<List<String>>() {
                    }, geschaeftspartnerIds -> assertThat(geschaeftspartnerIds).containsExactly("1000000002", "1000000001"));
        }

        @Test
        void givenSeveralSortColumns_thenOrderByTheSecondColumnWithinTheFirst() {
            final AbrechnungPositionEntity position0001 = new AbrechnungPositionEntity();
            position0001.setBeginn(VON);
            position0001.setEnde(BIS);
            position0001.setLaenge(new BigDecimal("12.00"));
            position0001.setBreite(new BigDecimal("3.00"));
            position0001.setFlaeche(new BigDecimal("36.00"));

            final NutzungsobjektEntity nutzungsobjekt0001 = new NutzungsobjektEntity();
            nutzungsobjekt0001.setAufschlag50prozent(true);

            final AdressdatenEmbeddable adressdaten0001 = nutzungsobjekt0001.getAdressdaten();
            adressdaten0001.setArt(Adressart.ADRESSE);
            adressdaten0001.setAdresse("Marienplatz");
            adressdaten0001.setHausnummerVon("8");
            nutzungsobjekt0001.addNutzung(Nutzung.BAUZAUN);

            final AbrechnungEntity abrechnung0001 = new AbrechnungEntity();
            abrechnung0001.setProjektId(projektId);
            abrechnung0001.setVersionsnummer(1);
            abrechnung0001.setGeschaeftspartnerId("1000000001");
            abrechnung0001.setZeitraumVon(LocalDate.of(2026, 1, 1));
            abrechnung0001.setZeitraumBis(BIS);
            abrechnung0001.setAbrechnungsArt(AbrechnungsArt.ENDABRECHNUNG);
            position0001.setNutzungsobjekt(nutzungsobjekt0001);
            abrechnung0001.addNutzungsobjekt(nutzungsobjekt0001);
            abrechnung0001.addPosition(position0001);
            abrechnungRepository.save(abrechnung0001);

            final AbrechnungPositionEntity position0002 = new AbrechnungPositionEntity();
            position0002.setBeginn(VON);
            position0002.setEnde(BIS);
            position0002.setLaenge(new BigDecimal("12.00"));
            position0002.setBreite(new BigDecimal("3.00"));
            position0002.setFlaeche(new BigDecimal("36.00"));

            final NutzungsobjektEntity nutzungsobjekt0002 = new NutzungsobjektEntity();
            nutzungsobjekt0002.setAufschlag50prozent(true);

            final AdressdatenEmbeddable adressdaten0002 = nutzungsobjekt0002.getAdressdaten();
            adressdaten0002.setArt(Adressart.ADRESSE);
            adressdaten0002.setAdresse("Marienplatz");
            adressdaten0002.setHausnummerVon("8");
            nutzungsobjekt0002.addNutzung(Nutzung.BAUZAUN);

            final AbrechnungEntity abrechnung0002 = new AbrechnungEntity();
            abrechnung0002.setProjektId(projektId);
            abrechnung0002.setVersionsnummer(1);
            abrechnung0002.setGeschaeftspartnerId("1000000002");
            abrechnung0002.setZeitraumVon(LocalDate.of(2026, 3, 1));
            abrechnung0002.setZeitraumBis(BIS);
            abrechnung0002.setAbrechnungsArt(AbrechnungsArt.ZWISCHENABRECHNUNG);
            position0002.setNutzungsobjekt(nutzungsobjekt0002);
            abrechnung0002.addNutzungsobjekt(nutzungsobjekt0002);
            abrechnung0002.addPosition(position0002);
            abrechnungRepository.save(abrechnung0002);

            final AbrechnungPositionEntity position0003 = new AbrechnungPositionEntity();
            position0003.setBeginn(VON);
            position0003.setEnde(BIS);
            position0003.setLaenge(new BigDecimal("12.00"));
            position0003.setBreite(new BigDecimal("3.00"));
            position0003.setFlaeche(new BigDecimal("36.00"));

            final NutzungsobjektEntity nutzungsobjekt0003 = new NutzungsobjektEntity();
            nutzungsobjekt0003.setAufschlag50prozent(true);

            final AdressdatenEmbeddable adressdaten0003 = nutzungsobjekt0003.getAdressdaten();
            adressdaten0003.setArt(Adressart.ADRESSE);
            adressdaten0003.setAdresse("Marienplatz");
            adressdaten0003.setHausnummerVon("8");
            nutzungsobjekt0003.addNutzung(Nutzung.BAUZAUN);

            final AbrechnungEntity abrechnung0003 = new AbrechnungEntity();
            abrechnung0003.setProjektId(projektId);
            abrechnung0003.setVersionsnummer(1);
            abrechnung0003.setGeschaeftspartnerId("1000000003");
            abrechnung0003.setZeitraumVon(LocalDate.of(2026, 2, 1));
            abrechnung0003.setZeitraumBis(BIS);
            abrechnung0003.setAbrechnungsArt(AbrechnungsArt.ENDABRECHNUNG);
            position0003.setNutzungsobjekt(nutzungsobjekt0003);
            abrechnung0003.addNutzungsobjekt(nutzungsobjekt0003);
            abrechnung0003.addPosition(position0003);
            abrechnungRepository.save(abrechnung0003);

            restTestClient.get()
                    .uri(uriBuilder -> uriBuilder
                            .path(ABRECHNUNG_PATH)
                            .queryParam("sortBy", "ABRECHNUNGS_ART,ZEITRAUM_VON")
                            .queryParam("sortDirection", "ASC,DESC")
                            .build(projektId))
                    .header(HttpHeaders.AUTHORIZATION, "Bearer SB_Mitte")
                    .exchange()
                    .expectStatus().isOk()
                    .expectBody()
                    .jsonPath("$.content..geschaeftspartnerId")
                    .value(new ParameterizedTypeReference<List<String>>() {
                    }, geschaeftspartnerIds -> assertThat(geschaeftspartnerIds)
                            .containsExactly("1000000003", "1000000001", "1000000002"));
        }

        @Test
        void givenMoreSortColumnsThanExist_thenAcceptTheRequest() {
            restTestClient.get()
                    .uri(uriBuilder -> uriBuilder
                            .path(ABRECHNUNG_PATH)
                            .queryParam("sortBy", "ZEITRAUM_VON,ZEITRAUM_BIS,ABRECHNUNGS_ART,GESCHAEFTSPARTNER_ID,ZEITRAUM_VON")
                            .build(projektId))
                    .header(HttpHeaders.AUTHORIZATION, "Bearer SB_Mitte")
                    .exchange()
                    .expectStatus().isOk();
        }

        @Test
        void givenAbrechnungenPage_thenIncludeTheirNutzungsobjekte() {
            final AbrechnungPositionEntity position = new AbrechnungPositionEntity();
            position.setBeginn(VON);
            position.setEnde(BIS);
            position.setLaenge(new BigDecimal("12.00"));
            position.setBreite(new BigDecimal("3.00"));
            position.setFlaeche(new BigDecimal("36.00"));

            final NutzungsobjektEntity nutzungsobjekt = new NutzungsobjektEntity();
            nutzungsobjekt.setAufschlag50prozent(true);

            final AdressdatenEmbeddable adressdaten = nutzungsobjekt.getAdressdaten();
            adressdaten.setArt(Adressart.ADRESSE);
            adressdaten.setAdresse("Marienplatz");
            adressdaten.setHausnummerVon("8");
            nutzungsobjekt.addNutzung(Nutzung.BAUZAUN);

            final AbrechnungEntity abrechnung = new AbrechnungEntity();
            abrechnung.setProjektId(projektId);
            abrechnung.setVersionsnummer(1);
            abrechnung.setGeschaeftspartnerId("1000000001");
            abrechnung.setZeitraumVon(VON);
            abrechnung.setZeitraumBis(BIS);
            abrechnung.setAbrechnungsArt(AbrechnungsArt.ZWISCHENABRECHNUNG);
            position.setNutzungsobjekt(nutzungsobjekt);
            abrechnung.addNutzungsobjekt(nutzungsobjekt);
            abrechnung.addPosition(position);
            abrechnungRepository.save(abrechnung);

            restTestClient.get()
                    .uri(uriBuilder -> uriBuilder
                            .path(ABRECHNUNG_PATH)
                            .build(projektId))
                    .header(HttpHeaders.AUTHORIZATION, "Bearer SB_Mitte")
                    .exchange()
                    .expectStatus().isOk()
                    .expectBody()
                    .jsonPath("$.page.totalElements").isEqualTo(1)
                    .jsonPath("$.content[0].abrechnungsArt").isEqualTo("ZWISCHENABRECHNUNG")
                    .jsonPath("$.content[0].nutzungsobjekte.length()").isEqualTo(1)
                    .jsonPath("$.content[0].nutzungsobjekte[0].adresse").isEqualTo("Marienplatz");
        }

        @Test
        void givenProjektWithoutAbrechnungen_thenReturnEmptyPage() {
            restTestClient.get()
                    .uri(uriBuilder -> uriBuilder
                            .path(ABRECHNUNG_PATH)
                            .build(projektId))
                    .header(HttpHeaders.AUTHORIZATION, "Bearer SB_Mitte")
                    .exchange()
                    .expectStatus().isOk()
                    .expectBody()
                    .jsonPath("$.page.totalElements").isEqualTo(0);
        }

        @Test
        void givenUnknownProjekt_thenReturnNotFound() {
            restTestClient.get()
                    .uri(uriBuilder -> uriBuilder
                            .path(ABRECHNUNG_PATH)
                            .build(UUID.randomUUID()))
                    .header(HttpHeaders.AUTHORIZATION, "Bearer SB_Mitte")
                    .exchange()
                    .expectStatus().isNotFound();
        }

        @Test
        void givenProjektInStadtbezirkOfAnotherRole_thenReturnForbidden() {
            restTestClient.get()
                    .uri(uriBuilder -> uriBuilder
                            .path(ABRECHNUNG_PATH)
                            .build(projektId))
                    .header(HttpHeaders.AUTHORIZATION, "Bearer SB_Nord")
                    .exchange()
                    .expectStatus().isForbidden();
        }

        @Test
        void givenNoSachbearbeiterRole_thenReturnForbidden() {
            restTestClient.get()
                    .uri(uriBuilder -> uriBuilder
                            .path(ABRECHNUNG_PATH)
                            .build(projektId))
                    .header(HttpHeaders.AUTHORIZATION, "Bearer reader")
                    .exchange()
                    .expectStatus().isForbidden();
        }

        @Test
        void givenUnknownSortBy_thenRejectTheRequest() {
            restTestClient.get()
                    .uri(uriBuilder -> uriBuilder
                            .path(ABRECHNUNG_PATH)
                            .queryParam("sortBy", "GEHEIMES_FELD")
                            .build(projektId))
                    .header(HttpHeaders.AUTHORIZATION, "Bearer SB_Mitte")
                    .exchange()
                    .expectStatus().isBadRequest();
        }

        @Test
        void givenPageSizeAboveMaximum_thenReturnBadRequest() {
            restTestClient.get()
                    .uri(uriBuilder -> uriBuilder
                            .path(ABRECHNUNG_PATH)
                            .queryParam("pageSize", "101")
                            .build(projektId))
                    .header(HttpHeaders.AUTHORIZATION, "Bearer SB_Mitte")
                    .exchange()
                    .expectStatus().isBadRequest();
        }

        @Test
        void givenNegativePageNumber_thenReturnBadRequest() {
            restTestClient.get()
                    .uri(uriBuilder -> uriBuilder
                            .path(ABRECHNUNG_PATH)
                            .queryParam("pageNumber", "-1")
                            .build(projektId))
                    .header(HttpHeaders.AUTHORIZATION, "Bearer SB_Mitte")
                    .exchange()
                    .expectStatus().isBadRequest();
        }
    }

    @Nested
    class SaveAbrechnung {
        @Test
        void givenAbrechnung_thenStoreItsBerechnungUpToTheEndOfTheZeitraum() {
            final LocalDate zeitraumVon = LocalDate.of(2026, 1, 5);
            final LocalDate zeitraumBis = LocalDate.of(2026, 1, 25);
            final AbrechnungNutzungsobjektRequestDTO nutzungsobjekt = new AbrechnungNutzungsobjektRequestDTO(null,
                    Adressart.ADRESSE, "Marienplatz", "8", null, null, null, List.of(Nutzung.BAUZAUN), null,
                    null, null, null, null, false,
                    List.of(new AbrechnungPositionRequestDTO(zeitraumVon, zeitraumBis, new BigDecimal("12.00"), new BigDecimal("3.00"),
                            new BigDecimal("36.00"))),
                    List.of());
            final AbrechnungRequestDTO requestDTO = new AbrechnungRequestDTO("1000000001", false, null, null, zeitraumVon, zeitraumBis,
                    AbrechnungsArt.ENDABRECHNUNG, List.of(nutzungsobjekt));

            final AbrechnungResponseDTO responseDTO = restTestClient.post()
                    .uri(ABRECHNUNG_PATH, projektId)
                    .header(HttpHeaders.AUTHORIZATION, "Bearer SB_Mitte")
                    .body(requestDTO)
                    .accept(MediaType.APPLICATION_JSON)
                    .exchange()
                    .expectStatus().isCreated()
                    .expectBody(AbrechnungResponseDTO.class)
                    .returnResult()
                    .getResponseBody();

            assertThat(responseDTO).isNotNull();
            transactionTemplate.executeWithoutResult(status -> {
                final List<BerechnungEntity> berechnungen = new ArrayList<>();
                berechnungRepository.findAll().forEach(berechnungen::add);
                assertThat(berechnungen).singleElement().satisfies(berechnung -> {
                    assertThat(berechnung.getAbrechnungId()).isEqualTo(responseDTO.id());
                    assertThat(berechnung.getAbrechnungszeitraumVon()).isEqualTo(zeitraumVon);
                    assertThat(berechnung.getAbrechnungszeitraumBis()).isEqualTo(zeitraumBis);
                    assertThat(berechnung.getGebuehrFlaechen()).isEqualByComparingTo("162");
                    assertThat(berechnung.getGebuehrUeberspannungen()).isEqualByComparingTo("0");
                    assertThat(berechnung.getGebuehrVerwaltung()).isEqualByComparingTo("42");
                    assertThat(berechnung.getGebuehrGesamt()).isEqualByComparingTo("204");
                    assertThat(berechnung.getGebuehrZahlung()).isEqualByComparingTo("204");
                    assertThat(berechnung.getFlaechenabschnitte()).singleElement().satisfies(flaechenabschnitt -> {
                        assertThat(flaechenabschnitt.getWocheBeginn()).isEqualTo(1);
                        assertThat(flaechenabschnitt.getWocheEnde()).isEqualTo(3);
                        assertThat(flaechenabschnitt.getGebuehr()).isEqualByComparingTo("162");
                        assertThat(flaechenabschnitt.getPosten()).singleElement().satisfies(flaechenposten -> {
                            assertThat(flaechenposten.getGebuehrenstufe()).isEqualTo(Flaechengroessenstufe.STUFE_1);
                            assertThat(flaechenposten.getZeitindex()).isEqualTo(Flaechenzeitindex.ZEITINDEX_1);
                            assertThat(flaechenposten.getFlaecheQm()).isEqualTo(36);
                            assertThat(flaechenposten.getGebuehr()).isEqualByComparingTo("162");
                            assertThat(flaechenposten.getVerteilung()).singleElement().satisfies(flaechenverteilung -> {
                                assertThat(flaechenverteilung.getNutzungsobjektId()).isEqualTo(responseDTO.nutzungsobjekte().getFirst().id());
                                assertThat(flaechenverteilung.getFlaecheQm()).isEqualByComparingTo("36");
                            });
                        });
                    });
                    assertThat(berechnung.getUeberspannungsadressen()).isEmpty();
                });
            });
        }

        @Test
        void givenAdresse_thenAbrechnungIsSaved() {
            final AbrechnungNutzungsobjektRequestDTO nutzungsobjekt = new AbrechnungNutzungsobjektRequestDTO(null,
                    Adressart.ADRESSE, "Marienplatz", "8", "12", null, null, List.of(Nutzung.BAUZAUN), null,
                    VON, BIS, null, "Bemerkung", true,
                    List.of(new AbrechnungPositionRequestDTO(VON, BIS, new BigDecimal("12.00"), new BigDecimal("3.00"),
                            new BigDecimal("36.00"))),
                    List.of());
            final AbrechnungRequestDTO requestDTO = new AbrechnungRequestDTO("1000000001", false, null, null, VON, BIS,
                    AbrechnungsArt.ENDABRECHNUNG, List.of(nutzungsobjekt));

            final AbrechnungResponseDTO responseDTO = restTestClient.post()
                    .uri(ABRECHNUNG_PATH, projektId)
                    .header(HttpHeaders.AUTHORIZATION, "Bearer SB_Mitte")
                    .body(requestDTO)
                    .accept(MediaType.APPLICATION_JSON)
                    .exchange()
                    .expectStatus().isCreated()
                    .expectHeader().contentType(MediaType.APPLICATION_JSON)
                    .expectBody(AbrechnungResponseDTO.class)
                    .value(dto -> {
                        assertThat(dto.projektId()).isEqualTo(projektId);
                        assertThat(dto.nutzungsobjekte()).hasSize(1);
                        assertThat(dto.nutzungsobjekte().getFirst().tageUnerlaubteNutzung()).isEqualTo(90);
                        assertThat(dto.nutzungsobjekte().getFirst().positionen().getFirst().flaeche())
                                .isEqualByComparingTo("36.00");
                    })
                    .returnResult()
                    .getResponseBody();

            assertThat(responseDTO).isNotNull();
            transactionTemplate.executeWithoutResult(status -> {
                final AbrechnungEntity abrechnung = abrechnungRepository.findById(responseDTO.id()).orElseThrow();
                assertThat(abrechnung.getGeschaeftspartnerId()).isEqualTo("1000000001");
                assertThat(abrechnung.getAbrechnungsArt()).isEqualTo(AbrechnungsArt.ENDABRECHNUNG);
                assertThat(abrechnung.getNutzungsobjekte()).hasSize(1);

                final NutzungsobjektEntity persisted = abrechnung.getNutzungsobjekte().getFirst();
                final AdressdatenEmbeddable persistedAdressdaten = persisted.getAdressdaten();
                assertThat(persistedAdressdaten.getArt()).isEqualTo(Adressart.ADRESSE);
                assertThat(persistedAdressdaten.getAdresse()).isEqualTo("Marienplatz");
                assertThat(persistedAdressdaten.getHausnummerVon()).isEqualTo("8");
                assertThat(persistedAdressdaten.getHausnummerBis()).isEqualTo("12");
                assertThat(persistedAdressdaten.getFlurstueck()).isNull();
                assertThat(persistedAdressdaten.getTageUnerlaubteNutzung()).isEqualTo(90);
                assertThat(persisted.isAufschlag50prozent()).isTrue();
                assertThat(abrechnung.getPositionen()).hasSize(1);

                final AbrechnungPositionEntity persistedPosition = abrechnung.getPositionen().getFirst();
                assertThat(persistedPosition.getFlaeche()).isEqualByComparingTo("36.00");
                assertThat(persistedPosition.getNutzungsobjekt().getId()).isEqualTo(persisted.getId());
            });
        }

        @Test
        void givenFlurstueck_thenAbrechnungIsSaved() {
            final AbrechnungNutzungsobjektRequestDTO nutzungsobjekt = new AbrechnungNutzungsobjektRequestDTO(null,
                    Adressart.FLURSTUECK, null, null, null, "1234/5", "Sendling", null, null,
                    null, null, 12, null, true,
                    List.of(new AbrechnungPositionRequestDTO(VON, BIS, new BigDecimal("12.00"), new BigDecimal("3.00"),
                            new BigDecimal("36.00"))),
                    List.of());
            final AbrechnungRequestDTO requestDTO = new AbrechnungRequestDTO("1000000001", false, null, null, VON, BIS,
                    AbrechnungsArt.ENDABRECHNUNG, List.of(nutzungsobjekt));

            restTestClient.post()
                    .uri(ABRECHNUNG_PATH, projektId)
                    .header(HttpHeaders.AUTHORIZATION, "Bearer SB_Mitte")
                    .body(requestDTO)
                    .accept(MediaType.APPLICATION_JSON)
                    .exchange()
                    .expectStatus().isCreated()
                    .expectBody(AbrechnungResponseDTO.class)
                    .value(dto -> {
                        assertThat(dto.nutzungsobjekte().getFirst().flurstueck()).isEqualTo("1234/5");
                        assertThat(dto.nutzungsobjekte().getFirst().gemarkung()).isEqualTo("Sendling");
                        assertThat(dto.nutzungsobjekte().getFirst().tageUnerlaubteNutzung()).isEqualTo(12);
                    });

            assertThat(abrechnungRepository.count()).isEqualTo(1);
        }

        @Test
        void givenOnlyFlaeche_thenAbrechnungIsSavedWithoutLaengeUndBreite() {
            final AbrechnungNutzungsobjektRequestDTO nutzungsobjekt = new AbrechnungNutzungsobjektRequestDTO(null,
                    Adressart.ADRESSE, "Marienplatz", "8", null, null, null, null, null,
                    null, null, null, null, false,
                    List.of(new AbrechnungPositionRequestDTO(VON, BIS, null, null,
                            new BigDecimal("36.00"))),
                    List.of());
            final AbrechnungRequestDTO requestDTO = new AbrechnungRequestDTO("1000000001", false, null, null, VON, BIS,
                    AbrechnungsArt.ENDABRECHNUNG, List.of(nutzungsobjekt));

            final AbrechnungResponseDTO responseDTO = restTestClient.post()
                    .uri(ABRECHNUNG_PATH, projektId)
                    .header(HttpHeaders.AUTHORIZATION, "Bearer SB_Mitte")
                    .body(requestDTO)
                    .accept(MediaType.APPLICATION_JSON)
                    .exchange()
                    .expectStatus().isCreated()
                    .expectBody(AbrechnungResponseDTO.class)
                    .value(dto -> {
                        assertThat(dto.nutzungsobjekte().getFirst().positionen().getFirst().laenge()).isNull();
                        assertThat(dto.nutzungsobjekte().getFirst().positionen().getFirst().breite()).isNull();
                        assertThat(dto.nutzungsobjekte().getFirst().positionen().getFirst().flaeche())
                                .isEqualByComparingTo("36.00");
                    })
                    .returnResult()
                    .getResponseBody();

            assertThat(responseDTO).isNotNull();
            transactionTemplate.executeWithoutResult(status -> {
                final AbrechnungPositionEntity persisted = abrechnungRepository.findById(responseDTO.id()).orElseThrow()
                        .getPositionen().getFirst();
                assertThat(persisted.getLaenge()).isNull();
                assertThat(persisted.getBreite()).isNull();
                assertThat(persisted.getFlaeche()).isEqualByComparingTo("36.00");
            });
        }

        @Test
        void givenSeveralNutzungsobjekte_thenKeepTheOrderTheyWereEnteredIn() {
            final AbrechnungNutzungsobjektRequestDTO erste = new AbrechnungNutzungsobjektRequestDTO(null,
                    Adressart.ADRESSE, "Marienplatz", "8", null, null, null, null, null,
                    null, null, null, null, true,
                    List.of(new AbrechnungPositionRequestDTO(VON, BIS, new BigDecimal("12.00"), new BigDecimal("3.00"),
                            new BigDecimal("36.00"))),
                    List.of());
            final AbrechnungNutzungsobjektRequestDTO zweite = new AbrechnungNutzungsobjektRequestDTO(null,
                    Adressart.ADRESSE, "Sendlinger Straße", "1", null, null, null, null, null,
                    null, null, null, null, true,
                    List.of(new AbrechnungPositionRequestDTO(VON, BIS, new BigDecimal("12.00"), new BigDecimal("3.00"),
                            new BigDecimal("36.00"))),
                    List.of());
            final AbrechnungRequestDTO requestDTO = new AbrechnungRequestDTO("1000000001", false, null, null, VON, BIS,
                    AbrechnungsArt.ENDABRECHNUNG, List.of(erste, zweite));

            final AbrechnungResponseDTO responseDTO = restTestClient.post()
                    .uri(ABRECHNUNG_PATH, projektId)
                    .header(HttpHeaders.AUTHORIZATION, "Bearer SB_Mitte")
                    .body(requestDTO)
                    .accept(MediaType.APPLICATION_JSON)
                    .exchange()
                    .expectStatus().isCreated()
                    .expectBody(AbrechnungResponseDTO.class)
                    .returnResult()
                    .getResponseBody();

            assertThat(responseDTO).isNotNull();
            transactionTemplate.executeWithoutResult(status -> assertThat(
                    abrechnungRepository.findById(responseDTO.id()).orElseThrow().getNutzungsobjekte())
                    .extracting(nutzungsobjekt -> nutzungsobjekt.getAdressdaten().getAdresse())
                    .containsExactly("Marienplatz", "Sendlinger Straße"));
        }

        @Test
        void givenUnknownProjekt_thenReturnNotFound() {
            final AbrechnungNutzungsobjektRequestDTO nutzungsobjekt = new AbrechnungNutzungsobjektRequestDTO(null,
                    Adressart.ADRESSE, "Marienplatz", "8", null, null, null, null, null,
                    null, null, null, null, true,
                    List.of(new AbrechnungPositionRequestDTO(VON, BIS, new BigDecimal("12.00"), new BigDecimal("3.00"),
                            new BigDecimal("36.00"))),
                    List.of());
            final AbrechnungRequestDTO requestDTO = new AbrechnungRequestDTO("1000000001", false, null, null, VON, BIS,
                    AbrechnungsArt.ENDABRECHNUNG, List.of(nutzungsobjekt));

            restTestClient.post()
                    .uri(ABRECHNUNG_PATH, UUID.randomUUID())
                    .header(HttpHeaders.AUTHORIZATION, "Bearer SB_Mitte")
                    .body(requestDTO)
                    .accept(MediaType.APPLICATION_JSON)
                    .exchange()
                    .expectStatus().isNotFound();

            assertThat(abrechnungRepository.count()).isZero();
        }

        @Test
        void givenProjektInStadtbezirkOfAnotherRole_thenReturnForbidden() {
            final AbrechnungNutzungsobjektRequestDTO nutzungsobjekt = new AbrechnungNutzungsobjektRequestDTO(null,
                    Adressart.ADRESSE, "Marienplatz", "8", null, null, null, null, null,
                    null, null, null, null, true,
                    List.of(new AbrechnungPositionRequestDTO(VON, BIS, new BigDecimal("12.00"), new BigDecimal("3.00"),
                            new BigDecimal("36.00"))),
                    List.of());
            final AbrechnungRequestDTO requestDTO = new AbrechnungRequestDTO("1000000001", false, null, null, VON, BIS,
                    AbrechnungsArt.ENDABRECHNUNG, List.of(nutzungsobjekt));

            restTestClient.post()
                    .uri(ABRECHNUNG_PATH, projektId)
                    .header(HttpHeaders.AUTHORIZATION, "Bearer SB_Nord")
                    .body(requestDTO)
                    .accept(MediaType.APPLICATION_JSON)
                    .exchange()
                    .expectStatus().isForbidden();

            assertThat(abrechnungRepository.count()).isZero();
        }

        @Test
        void givenAdresseWithGemarkung_thenReturnBadRequest() {
            final AbrechnungNutzungsobjektRequestDTO nutzungsobjekt = new AbrechnungNutzungsobjektRequestDTO(null,
                    Adressart.ADRESSE, "Marienplatz", "8", null, null, "Sendling", null, null,
                    null, null, null, null, true,
                    List.of(new AbrechnungPositionRequestDTO(VON, BIS, new BigDecimal("12.00"), new BigDecimal("3.00"),
                            new BigDecimal("36.00"))),
                    List.of());
            final AbrechnungRequestDTO requestDTO = new AbrechnungRequestDTO("1000000001", false, null, null, VON, BIS,
                    AbrechnungsArt.ENDABRECHNUNG, List.of(nutzungsobjekt));

            restTestClient.post()
                    .uri(ABRECHNUNG_PATH, projektId)
                    .header(HttpHeaders.AUTHORIZATION, "Bearer SB_Mitte")
                    .body(requestDTO)
                    .accept(MediaType.APPLICATION_JSON)
                    .exchange()
                    .expectStatus().isBadRequest();

            assertThat(abrechnungRepository.count()).isZero();
        }

        @Test
        void givenInvertedZeitraum_thenReturnBadRequest() {
            final AbrechnungNutzungsobjektRequestDTO nutzungsobjekt = new AbrechnungNutzungsobjektRequestDTO(null,
                    Adressart.ADRESSE, "Marienplatz", "8", null, null, null, null, null,
                    null, null, null, null, true,
                    List.of(new AbrechnungPositionRequestDTO(VON, BIS, new BigDecimal("12.00"), new BigDecimal("3.00"),
                            new BigDecimal("36.00"))),
                    List.of());
            final AbrechnungRequestDTO requestDTO = new AbrechnungRequestDTO("1000000001", false, null, null, BIS, VON,
                    AbrechnungsArt.ENDABRECHNUNG, List.of(nutzungsobjekt));

            restTestClient.post()
                    .uri(ABRECHNUNG_PATH, projektId)
                    .header(HttpHeaders.AUTHORIZATION, "Bearer SB_Mitte")
                    .body(requestDTO)
                    .accept(MediaType.APPLICATION_JSON)
                    .exchange()
                    .expectStatus().isBadRequest();

            assertThat(abrechnungRepository.count()).isZero();
        }

        @Test
        void givenMasten_thenKeepThemInTheOrderTheyWereEnteredIn() {
            final AbrechnungNutzungsobjektRequestDTO nutzungsobjekt = new AbrechnungNutzungsobjektRequestDTO(null,
                    Adressart.ADRESSE, "Marienplatz", "8", null, null, null, null, null,
                    null, null, null, null, false,
                    List.of(),
                    List.of(new AbrechnungMastRequestDTO(VON, BIS),
                            new AbrechnungMastRequestDTO(LocalDate.of(2026, 2, 1), LocalDate.of(2026, 2, 28))));
            final AbrechnungRequestDTO requestDTO = new AbrechnungRequestDTO("1000000001", false, null, null, VON, BIS,
                    AbrechnungsArt.ENDABRECHNUNG, List.of(nutzungsobjekt));

            final AbrechnungResponseDTO responseDTO = restTestClient.post()
                    .uri(ABRECHNUNG_PATH, projektId)
                    .header(HttpHeaders.AUTHORIZATION, "Bearer SB_Mitte")
                    .body(requestDTO)
                    .accept(MediaType.APPLICATION_JSON)
                    .exchange()
                    .expectStatus().isCreated()
                    .expectBody(AbrechnungResponseDTO.class)
                    .value(dto -> {
                        assertThat(dto.nutzungsobjekte().getFirst().positionen()).isEmpty();
                        assertThat(dto.nutzungsobjekte().getFirst().masten()).hasSize(2);
                        assertThat(dto.nutzungsobjekte().getFirst().masten().getFirst().beginn()).isEqualTo(VON);
                        assertThat(dto.nutzungsobjekte().getFirst().masten().getFirst().ende()).isEqualTo(BIS);
                    })
                    .returnResult()
                    .getResponseBody();

            assertThat(responseDTO).isNotNull();
            transactionTemplate.executeWithoutResult(status -> {
                final AbrechnungEntity abrechnung = abrechnungRepository.findById(responseDTO.id()).orElseThrow();
                final NutzungsobjektEntity persisted = abrechnung.getNutzungsobjekte().getFirst();
                assertThat(abrechnung.getPositionen()).isEmpty();
                assertThat(abrechnung.getMasten()).hasSize(2);
                assertThat(abrechnung.getMasten().getFirst().getNutzungsobjekt().getId()).isEqualTo(persisted.getId());
                assertThat(abrechnung.getMasten().getFirst().getBeginn()).isEqualTo(VON);
                assertThat(abrechnung.getMasten().getLast().getBeginn()).isEqualTo(LocalDate.of(2026, 2, 1));
                assertThat(abrechnung.getMasten().getLast().getEnde()).isEqualTo(LocalDate.of(2026, 2, 28));
            });
        }

        @Test
        void givenInvertedMastZeitraum_thenReturnBadRequest() {
            final AbrechnungNutzungsobjektRequestDTO nutzungsobjekt = new AbrechnungNutzungsobjektRequestDTO(null,
                    Adressart.ADRESSE, "Marienplatz", "8", null, null, null, null, null,
                    null, null, null, null, false,
                    List.of(),
                    List.of(new AbrechnungMastRequestDTO(BIS, VON)));
            final AbrechnungRequestDTO requestDTO = new AbrechnungRequestDTO("1000000001", false, null, null, VON, BIS,
                    AbrechnungsArt.ENDABRECHNUNG, List.of(nutzungsobjekt));

            restTestClient.post()
                    .uri(ABRECHNUNG_PATH, projektId)
                    .header(HttpHeaders.AUTHORIZATION, "Bearer SB_Mitte")
                    .body(requestDTO)
                    .accept(MediaType.APPLICATION_JSON)
                    .exchange()
                    .expectStatus().isBadRequest();

            assertThat(abrechnungRepository.count()).isZero();
        }

        @Test
        void givenNoNutzungsobjekte_thenReturnBadRequest() {
            final AbrechnungRequestDTO requestDTO = new AbrechnungRequestDTO("1000000001", false, null, null, VON, BIS,
                    AbrechnungsArt.ENDABRECHNUNG, List.of());

            restTestClient.post()
                    .uri(ABRECHNUNG_PATH, projektId)
                    .header(HttpHeaders.AUTHORIZATION, "Bearer SB_Mitte")
                    .body(requestDTO)
                    .accept(MediaType.APPLICATION_JSON)
                    .exchange()
                    .expectStatus().isBadRequest();

            assertThat(abrechnungRepository.count()).isZero();
        }

        @Test
        void givenAbrechnung_thenStoreOnePdfOfItsDataAndItsBerechnung() throws Exception {
            final LocalDate zeitraumVon = LocalDate.of(2026, 1, 5);
            final LocalDate zeitraumBis = LocalDate.of(2026, 1, 25);
            final AbrechnungNutzungsobjektRequestDTO nutzungsobjekt = new AbrechnungNutzungsobjektRequestDTO(null,
                    Adressart.ADRESSE, "Marienplatz", "8", null, null, null, List.of(Nutzung.BAUZAUN), null,
                    null, null, null, null, false,
                    List.of(new AbrechnungPositionRequestDTO(zeitraumVon, zeitraumBis, new BigDecimal("12.00"), new BigDecimal("3.00"),
                            new BigDecimal("36.00"))),
                    List.of());
            final AbrechnungRequestDTO requestDTO = new AbrechnungRequestDTO("1000000001", false, null, null, zeitraumVon, zeitraumBis,
                    AbrechnungsArt.ENDABRECHNUNG, List.of(nutzungsobjekt));

            final AbrechnungResponseDTO responseDTO = restTestClient.post()
                    .uri(ABRECHNUNG_PATH, projektId)
                    .header(HttpHeaders.AUTHORIZATION, "Bearer SB_Mitte")
                    .body(requestDTO)
                    .accept(MediaType.APPLICATION_JSON)
                    .exchange()
                    .expectStatus().isCreated()
                    .expectBody(AbrechnungResponseDTO.class)
                    .returnResult()
                    .getResponseBody();

            assertThat(responseDTO).isNotNull();
            final ArgumentCaptor<GenerateDocument> documentCaptor = ArgumentCaptor.forClass(GenerateDocument.class);
            verify(generateDocumentOutPort).generateCosysDocument(documentCaptor.capture());
            final JsonNode variables = documentCaptor.getValue().variables();
            assertThat(variables.get("abrechnung").get("id").asString()).isEqualTo(responseDTO.id().toString());
            assertThat(variables.get("abrechnung").get("nutzungsobjekte").get(0).get("adresse").asString()).isEqualTo("Marienplatz");
            assertThat(variables.get("berechnung").get("gebuehrGesamt").decimalValue()).isEqualByComparingTo("204");
            verify(s3OutPort).saveFile(
                    eq(new FileReference("sonar-test", "projekt/" + projektId + "/abrechnung/" + responseDTO.id() + ".pdf")),
                    any(InputStream.class), anyLong());
            verifyNoMoreInteractions(s3OutPort);
        }

        @Test
        void givenCosysFails_thenReturnBadGatewayAndSaveNothing() throws Exception {
            when(generateDocumentOutPort.generateCosysDocument(any())).thenReturn(Mono.error(new DocumentGenerationException("COSYS is down")));
            final AbrechnungNutzungsobjektRequestDTO nutzungsobjekt = new AbrechnungNutzungsobjektRequestDTO(null,
                    Adressart.ADRESSE, "Marienplatz", "8", null, null, null, List.of(Nutzung.BAUZAUN), null,
                    null, null, null, null, false,
                    List.of(new AbrechnungPositionRequestDTO(VON, BIS, new BigDecimal("12.00"), new BigDecimal("3.00"),
                            new BigDecimal("36.00"))),
                    List.of());
            final AbrechnungRequestDTO requestDTO = new AbrechnungRequestDTO("1000000001", false, null, null, VON, BIS,
                    AbrechnungsArt.ENDABRECHNUNG, List.of(nutzungsobjekt));

            restTestClient.post()
                    .uri(ABRECHNUNG_PATH, projektId)
                    .header(HttpHeaders.AUTHORIZATION, "Bearer SB_Mitte")
                    .body(requestDTO)
                    .accept(MediaType.APPLICATION_JSON)
                    .exchange()
                    .expectStatus().isEqualTo(HttpStatus.BAD_GATEWAY);

            assertThat(abrechnungRepository.count()).isZero();
            assertThat(berechnungRepository.count()).isZero();
            verifyNoInteractions(s3OutPort);
        }

        @Test
        void givenUploadFails_thenReturnBadGatewayAndSaveNothing() throws Exception {
            doThrow(new S3Exception("S3 is down")).when(s3OutPort).saveFile(any(FileReference.class), any(InputStream.class), anyLong());
            final AbrechnungNutzungsobjektRequestDTO nutzungsobjekt = new AbrechnungNutzungsobjektRequestDTO(null,
                    Adressart.ADRESSE, "Marienplatz", "8", null, null, null, List.of(Nutzung.BAUZAUN), null,
                    null, null, null, null, false,
                    List.of(new AbrechnungPositionRequestDTO(VON, BIS, new BigDecimal("12.00"), new BigDecimal("3.00"),
                            new BigDecimal("36.00"))),
                    List.of());
            final AbrechnungRequestDTO requestDTO = new AbrechnungRequestDTO("1000000001", false, null, null, VON, BIS,
                    AbrechnungsArt.ENDABRECHNUNG, List.of(nutzungsobjekt));

            restTestClient.post()
                    .uri(ABRECHNUNG_PATH, projektId)
                    .header(HttpHeaders.AUTHORIZATION, "Bearer SB_Mitte")
                    .body(requestDTO)
                    .accept(MediaType.APPLICATION_JSON)
                    .exchange()
                    .expectStatus().isEqualTo(HttpStatus.BAD_GATEWAY);

            assertThat(abrechnungRepository.count()).isZero();
            assertThat(berechnungRepository.count()).isZero();
        }
    }

    @Nested
    class GetAbrechnung {

        @Test
        void givenAbrechnungOfProjekt_thenReturnItWithItsNutzungsobjekte() {
            final AbrechnungPositionEntity position = new AbrechnungPositionEntity();
            position.setBeginn(VON);
            position.setEnde(BIS);
            position.setLaenge(new BigDecimal("12.00"));
            position.setBreite(new BigDecimal("3.00"));
            position.setFlaeche(new BigDecimal("36.00"));

            final NutzungsobjektEntity nutzungsobjekt = new NutzungsobjektEntity();
            nutzungsobjekt.setAufschlag50prozent(true);

            final AdressdatenEmbeddable adressdaten = nutzungsobjekt.getAdressdaten();
            adressdaten.setArt(Adressart.ADRESSE);
            adressdaten.setAdresse("Marienplatz");
            adressdaten.setHausnummerVon("8");
            nutzungsobjekt.addNutzung(Nutzung.BAUZAUN);

            final AbrechnungEntity abrechnung = new AbrechnungEntity();
            abrechnung.setProjektId(projektId);
            abrechnung.setVersionsnummer(1);
            abrechnung.setGeschaeftspartnerId("1000000001");
            abrechnung.setZeitraumVon(VON);
            abrechnung.setZeitraumBis(BIS);
            abrechnung.setAbrechnungsArt(AbrechnungsArt.ENDABRECHNUNG);
            position.setNutzungsobjekt(nutzungsobjekt);
            abrechnung.addNutzungsobjekt(nutzungsobjekt);
            abrechnung.addPosition(position);
            final UUID abrechnungId = abrechnungRepository.save(abrechnung).getId();

            restTestClient.get()
                    .uri(ABRECHNUNG_BY_ID_PATH, projektId, abrechnungId)
                    .header(HttpHeaders.AUTHORIZATION, "Bearer SB_Mitte")
                    .exchange()
                    .expectStatus().isOk()
                    .expectHeader().contentType(MediaType.APPLICATION_JSON)
                    .expectBody(AbrechnungResponseDTO.class)
                    .value(dto -> {
                        assertThat(dto.id()).isEqualTo(abrechnungId);
                        assertThat(dto.versionsnummer()).isEqualTo(1);
                        assertThat(dto.neuereVersionVorhanden()).isFalse();
                        assertThat(dto.geschaeftspartnerId()).isEqualTo("1000000001");
                        assertThat(dto.nutzungsobjekte()).hasSize(1);
                        assertThat(dto.nutzungsobjekte().getFirst().adresse()).isEqualTo("Marienplatz");
                        assertThat(dto.nutzungsobjekte().getFirst().positionen().getFirst().flaeche())
                                .isEqualByComparingTo("36.00");
                    });
        }

        @Test
        void givenAbrechnungWithMasten_thenReturnThem() {
            final AbrechnungMastEntity mast0001 = new AbrechnungMastEntity();
            mast0001.setBeginn(VON);
            mast0001.setEnde(BIS);

            final AbrechnungMastEntity mast0002 = new AbrechnungMastEntity();
            mast0002.setBeginn(LocalDate.of(2026, 2, 1));
            mast0002.setEnde(LocalDate.of(2026, 2, 28));

            final NutzungsobjektEntity nutzungsobjekt = new NutzungsobjektEntity();
            nutzungsobjekt.setAufschlag50prozent(false);

            final AdressdatenEmbeddable adressdaten = nutzungsobjekt.getAdressdaten();
            adressdaten.setArt(Adressart.ADRESSE);
            adressdaten.setAdresse("Marienplatz");
            adressdaten.setHausnummerVon("8");
            nutzungsobjekt.addNutzung(Nutzung.BAUZAUN);

            final AbrechnungEntity abrechnung = new AbrechnungEntity();
            abrechnung.setProjektId(projektId);
            abrechnung.setVersionsnummer(1);
            abrechnung.setGeschaeftspartnerId("1000000001");
            abrechnung.setZeitraumVon(VON);
            abrechnung.setZeitraumBis(BIS);
            abrechnung.setAbrechnungsArt(AbrechnungsArt.ENDABRECHNUNG);
            mast0001.setNutzungsobjekt(nutzungsobjekt);
            mast0002.setNutzungsobjekt(nutzungsobjekt);
            abrechnung.addNutzungsobjekt(nutzungsobjekt);
            abrechnung.addMast(mast0001);
            abrechnung.addMast(mast0002);
            final UUID abrechnungId = abrechnungRepository.save(abrechnung).getId();

            restTestClient.get()
                    .uri(ABRECHNUNG_BY_ID_PATH, projektId, abrechnungId)
                    .header(HttpHeaders.AUTHORIZATION, "Bearer SB_Mitte")
                    .exchange()
                    .expectStatus().isOk()
                    .expectBody(AbrechnungResponseDTO.class)
                    .value(dto -> {
                        final AbrechnungNutzungsobjektResponseDTO gelesen = dto.nutzungsobjekte().getFirst();
                        assertThat(gelesen.positionen()).isEmpty();
                        assertThat(gelesen.masten()).hasSize(2);
                        assertThat(gelesen.masten().getFirst().id()).isNotNull();
                        assertThat(gelesen.masten().getFirst().beginn()).isEqualTo(VON);
                        assertThat(gelesen.masten().getFirst().ende()).isEqualTo(BIS);
                        assertThat(gelesen.masten().getLast().beginn()).isEqualTo(LocalDate.of(2026, 2, 1));
                        assertThat(gelesen.masten().getLast().ende()).isEqualTo(LocalDate.of(2026, 2, 28));
                    });
        }

        @Test
        void givenAbrechnungOfAnotherProjekt_thenReturnNotFound() {
            final AbrechnungPositionEntity position = new AbrechnungPositionEntity();
            position.setBeginn(VON);
            position.setEnde(BIS);
            position.setLaenge(new BigDecimal("12.00"));
            position.setBreite(new BigDecimal("3.00"));
            position.setFlaeche(new BigDecimal("36.00"));

            final NutzungsobjektEntity nutzungsobjekt = new NutzungsobjektEntity();
            nutzungsobjekt.setAufschlag50prozent(true);

            final AdressdatenEmbeddable adressdaten = nutzungsobjekt.getAdressdaten();
            adressdaten.setArt(Adressart.ADRESSE);
            adressdaten.setAdresse("Marienplatz");
            adressdaten.setHausnummerVon("8");
            nutzungsobjekt.addNutzung(Nutzung.BAUZAUN);

            final AbrechnungEntity fremdeAbrechnung = new AbrechnungEntity();
            fremdeAbrechnung.setProjektId(projektId);
            fremdeAbrechnung.setVersionsnummer(1);
            fremdeAbrechnung.setGeschaeftspartnerId("1000000001");
            fremdeAbrechnung.setZeitraumVon(VON);
            fremdeAbrechnung.setZeitraumBis(BIS);
            fremdeAbrechnung.setAbrechnungsArt(AbrechnungsArt.ENDABRECHNUNG);
            position.setNutzungsobjekt(nutzungsobjekt);
            fremdeAbrechnung.addNutzungsobjekt(nutzungsobjekt);
            fremdeAbrechnung.addPosition(position);
            final UUID fremdeAbrechnungId = abrechnungRepository.save(fremdeAbrechnung).getId();

            final ProjektEntity anderesProjekt = new ProjektEntity();
            anderesProjekt.setProjektnummer("2026-0002");
            anderesProjekt.setStadtbezirk(Stadtbezirk.BEZIRK_01_ALTSTADT_LEHEL);
            anderesProjekt.setAbrechnungBeginn(VON);
            anderesProjekt.setAbrechnungEnde(BIS);

            final ProjektAdresseEntity adresse = new ProjektAdresseEntity();
            adresse.setAnzahlMahnungen(0);
            adresse.setSondernutzungErlaubt(false);
            adresse.getAdressdaten().setArt(Adressart.ADRESSE);
            adresse.getAdressdaten().setAdresse("Sendlinger Straße");
            adresse.getAdressdaten().setHausnummerVon("1");
            anderesProjekt.addAdresse(adresse);

            final UUID anderesProjektId = projektRepository.save(anderesProjekt).getId();

            restTestClient.get()
                    .uri(ABRECHNUNG_BY_ID_PATH, anderesProjektId, fremdeAbrechnungId)
                    .header(HttpHeaders.AUTHORIZATION, "Bearer SB_Mitte")
                    .exchange()
                    .expectStatus().isNotFound();
        }

        @Test
        void givenUnknownAbrechnung_thenReturnNotFound() {
            restTestClient.get()
                    .uri(ABRECHNUNG_BY_ID_PATH, projektId, UUID.randomUUID())
                    .header(HttpHeaders.AUTHORIZATION, "Bearer SB_Mitte")
                    .exchange()
                    .expectStatus().isNotFound();
        }

        @Test
        void givenProjektInStadtbezirkOfAnotherRole_thenReturnForbidden() {
            final AbrechnungPositionEntity position = new AbrechnungPositionEntity();
            position.setBeginn(VON);
            position.setEnde(BIS);
            position.setLaenge(new BigDecimal("12.00"));
            position.setBreite(new BigDecimal("3.00"));
            position.setFlaeche(new BigDecimal("36.00"));

            final NutzungsobjektEntity nutzungsobjekt = new NutzungsobjektEntity();
            nutzungsobjekt.setAufschlag50prozent(true);

            final AdressdatenEmbeddable adressdaten = nutzungsobjekt.getAdressdaten();
            adressdaten.setArt(Adressart.ADRESSE);
            adressdaten.setAdresse("Marienplatz");
            adressdaten.setHausnummerVon("8");
            nutzungsobjekt.addNutzung(Nutzung.BAUZAUN);

            final AbrechnungEntity abrechnung = new AbrechnungEntity();
            abrechnung.setProjektId(projektId);
            abrechnung.setVersionsnummer(1);
            abrechnung.setGeschaeftspartnerId("1000000001");
            abrechnung.setZeitraumVon(VON);
            abrechnung.setZeitraumBis(BIS);
            abrechnung.setAbrechnungsArt(AbrechnungsArt.ENDABRECHNUNG);
            position.setNutzungsobjekt(nutzungsobjekt);
            abrechnung.addNutzungsobjekt(nutzungsobjekt);
            abrechnung.addPosition(position);
            final UUID abrechnungId = abrechnungRepository.save(abrechnung).getId();

            restTestClient.get()
                    .uri(ABRECHNUNG_BY_ID_PATH, projektId, abrechnungId)
                    .header(HttpHeaders.AUTHORIZATION, "Bearer SB_Nord")
                    .exchange()
                    .expectStatus().isForbidden();
        }
    }

    @Nested
    class GetAbrechnungPdf {

        @Test
        void givenSavedAbrechnung_thenReturnThePdfStoredWithItWithoutGeneratingItAgain() throws Exception {
            final AbrechnungNutzungsobjektRequestDTO nutzungsobjekt = new AbrechnungNutzungsobjektRequestDTO(null,
                    Adressart.ADRESSE, "Marienplatz", "8", null, null, null, List.of(Nutzung.BAUZAUN), null,
                    null, null, null, null, false,
                    List.of(new AbrechnungPositionRequestDTO(VON, BIS, new BigDecimal("12.00"), new BigDecimal("3.00"),
                            new BigDecimal("36.00"))),
                    List.of());
            final AbrechnungRequestDTO requestDTO = new AbrechnungRequestDTO("1000000001", false, null, null, VON, BIS,
                    AbrechnungsArt.ENDABRECHNUNG, List.of(nutzungsobjekt));

            final AbrechnungResponseDTO abrechnung = restTestClient.post()
                    .uri(ABRECHNUNG_PATH, projektId)
                    .header(HttpHeaders.AUTHORIZATION, "Bearer SB_Mitte")
                    .body(requestDTO)
                    .accept(MediaType.APPLICATION_JSON)
                    .exchange()
                    .expectStatus().isCreated()
                    .expectBody(AbrechnungResponseDTO.class)
                    .returnResult()
                    .getResponseBody();
            assertThat(abrechnung).isNotNull();

            final FileReference pdfReference = new FileReference("sonar-test",
                    "projekt/" + projektId + "/abrechnung/" + abrechnung.id() + ".pdf");
            final ArgumentCaptor<InputStream> storedContent = ArgumentCaptor.forClass(InputStream.class);
            verify(s3OutPort).saveFile(eq(pdfReference), storedContent.capture(), anyLong());
            final byte[] storedPdf = storedContent.getValue().readAllBytes();
            when(s3OutPort.fileExists(pdfReference)).thenReturn(true);
            when(s3OutPort.getFileContent(pdfReference)).thenReturn(new ByteArrayInputStream(storedPdf));

            restTestClient.get()
                    .uri(ABRECHNUNG_PDF_PATH, projektId, abrechnung.id())
                    .header(HttpHeaders.AUTHORIZATION, "Bearer SB_Mitte")
                    .accept(MediaType.APPLICATION_PDF)
                    .exchange()
                    .expectStatus().isOk()
                    .expectHeader().contentType(MediaType.APPLICATION_PDF)
                    .expectBody(byte[].class)
                    .value(pdf -> assertThat(pdf).isEqualTo(storedPdf));

            verify(generateDocumentOutPort, times(1)).generateCosysDocument(any());
        }

        @Test
        void givenNoStoredPdf_thenReturnNotFound() {
            restTestClient.get()
                    .uri(ABRECHNUNG_PDF_PATH, projektId, UUID.randomUUID())
                    .header(HttpHeaders.AUTHORIZATION, "Bearer SB_Mitte")
                    .accept(MediaType.APPLICATION_PDF)
                    .exchange()
                    .expectStatus().isNotFound();
        }

        @Test
        void givenPdfOfAnotherProjekt_thenReturnNotFound() throws Exception {
            final UUID fremdeAbrechnungId = UUID.randomUUID();
            final FileReference fremdesPdf = new FileReference("sonar-test",
                    "projekt/" + projektId + "/abrechnung/" + fremdeAbrechnungId + ".pdf");
            when(s3OutPort.fileExists(fremdesPdf)).thenReturn(true);
            when(s3OutPort.getFileContent(fremdesPdf))
                    .thenReturn(new ByteArrayInputStream("%PDF-1.4".getBytes(StandardCharsets.US_ASCII)));

            final ProjektEntity anderesProjekt = new ProjektEntity();
            anderesProjekt.setProjektnummer("2026-0002");
            anderesProjekt.setStadtbezirk(Stadtbezirk.BEZIRK_01_ALTSTADT_LEHEL);
            anderesProjekt.setAbrechnungBeginn(VON);
            anderesProjekt.setAbrechnungEnde(BIS);

            final ProjektAdresseEntity adresse = new ProjektAdresseEntity();
            adresse.setAnzahlMahnungen(0);
            adresse.setSondernutzungErlaubt(false);
            adresse.getAdressdaten().setArt(Adressart.ADRESSE);
            adresse.getAdressdaten().setAdresse("Sendlinger Straße");
            adresse.getAdressdaten().setHausnummerVon("1");
            anderesProjekt.addAdresse(adresse);

            final UUID anderesProjektId = projektRepository.save(anderesProjekt).getId();

            restTestClient.get()
                    .uri(ABRECHNUNG_PDF_PATH, anderesProjektId, fremdeAbrechnungId)
                    .header(HttpHeaders.AUTHORIZATION, "Bearer SB_Mitte")
                    .accept(MediaType.APPLICATION_PDF)
                    .exchange()
                    .expectStatus().isNotFound();
        }

        @Test
        void givenProjektInStadtbezirkOfAnotherRole_thenReturnForbidden() throws Exception {
            final UUID abrechnungId = UUID.randomUUID();
            final FileReference pdfReference = new FileReference("sonar-test",
                    "projekt/" + projektId + "/abrechnung/" + abrechnungId + ".pdf");
            when(s3OutPort.fileExists(pdfReference)).thenReturn(true);
            when(s3OutPort.getFileContent(pdfReference))
                    .thenReturn(new ByteArrayInputStream("%PDF-1.4".getBytes(StandardCharsets.US_ASCII)));

            restTestClient.get()
                    .uri(ABRECHNUNG_PDF_PATH, projektId, abrechnungId)
                    .header(HttpHeaders.AUTHORIZATION, "Bearer SB_Nord")
                    .accept(MediaType.APPLICATION_PDF)
                    .exchange()
                    .expectStatus().isForbidden();
        }

        @Test
        void givenStorageFails_thenReturnBadGateway() throws Exception {
            when(s3OutPort.fileExists(any(FileReference.class))).thenThrow(new S3Exception("S3 is down"));

            restTestClient.get()
                    .uri(ABRECHNUNG_PDF_PATH, projektId, UUID.randomUUID())
                    .header(HttpHeaders.AUTHORIZATION, "Bearer SB_Mitte")
                    .accept(MediaType.APPLICATION_PDF)
                    .exchange()
                    .expectStatus().isEqualTo(HttpStatus.BAD_GATEWAY);
        }
    }

    @Nested
    class SaveAbrechnungVersion {

        @Test
        void givenChangedData_thenSaveThemAsTheSecondVersion() {
            final AbrechnungPositionEntity erstePosition = new AbrechnungPositionEntity();
            erstePosition.setBeginn(VON);
            erstePosition.setEnde(BIS);
            erstePosition.setLaenge(new BigDecimal("12.00"));
            erstePosition.setBreite(new BigDecimal("3.00"));
            erstePosition.setFlaeche(new BigDecimal("36.00"));

            final NutzungsobjektEntity erstesNutzungsobjekt = new NutzungsobjektEntity();
            erstesNutzungsobjekt.setAufschlag50prozent(true);

            final AdressdatenEmbeddable ersteAdressdaten = erstesNutzungsobjekt.getAdressdaten();
            ersteAdressdaten.setArt(Adressart.ADRESSE);
            ersteAdressdaten.setAdresse("Marienplatz");
            ersteAdressdaten.setHausnummerVon("8");
            erstesNutzungsobjekt.addNutzung(Nutzung.BAUZAUN);

            final AbrechnungEntity ersteVersion = new AbrechnungEntity();
            ersteVersion.setProjektId(projektId);
            ersteVersion.setVersionsnummer(1);
            ersteVersion.setGeschaeftspartnerId("1000000001");
            ersteVersion.setZeitraumVon(VON);
            ersteVersion.setZeitraumBis(BIS);
            ersteVersion.setAbrechnungsArt(AbrechnungsArt.ENDABRECHNUNG);
            erstePosition.setNutzungsobjekt(erstesNutzungsobjekt);
            ersteVersion.addNutzungsobjekt(erstesNutzungsobjekt);
            ersteVersion.addPosition(erstePosition);
            final UUID ersteVersionId = abrechnungRepository.save(ersteVersion).getId();

            final AbrechnungNutzungsobjektRequestDTO geaendertesNutzungsobjekt = new AbrechnungNutzungsobjektRequestDTO(null,
                    Adressart.ADRESSE, "Sendlinger Straße", "1", "3", null, null, List.of(Nutzung.CONTAINER), null,
                    null, null, 5, "Zweite Fassung", false,
                    List.of(new AbrechnungPositionRequestDTO(VON, BIS, new BigDecimal("15.00"), new BigDecimal("3.00"),
                            new BigDecimal("45.00"))),
                    List.of());
            final AbrechnungRequestDTO neueVersionDTO = new AbrechnungRequestDTO("1000000002", false, null, null, VON, BIS,
                    AbrechnungsArt.ZWISCHENABRECHNUNG, List.of(geaendertesNutzungsobjekt));

            final AbrechnungResponseDTO neueVersion = restTestClient.post()
                    .uri(ABRECHNUNG_VERSION_PATH, projektId, ersteVersionId)
                    .header(HttpHeaders.AUTHORIZATION, "Bearer SB_Mitte")
                    .body(neueVersionDTO)
                    .accept(MediaType.APPLICATION_JSON)
                    .exchange()
                    .expectStatus().isCreated()
                    .expectHeader().contentType(MediaType.APPLICATION_JSON)
                    .expectBody(AbrechnungResponseDTO.class)
                    .value(dto -> {
                        assertThat(dto.id()).isNotEqualTo(ersteVersionId);
                        assertThat(dto.versionsnummer()).isEqualTo(2);
                        assertThat(dto.geschaeftspartnerId()).isEqualTo("1000000002");
                        assertThat(dto.abrechnungsArt()).isEqualTo(AbrechnungsArt.ZWISCHENABRECHNUNG);
                        assertThat(dto.nutzungsobjekte().getFirst().adresse()).isEqualTo("Sendlinger Straße");
                        assertThat(dto.nutzungsobjekte().getFirst().tageUnerlaubteNutzung()).isEqualTo(5);
                    })
                    .returnResult()
                    .getResponseBody();

            assertThat(neueVersion).isNotNull();
            transactionTemplate.executeWithoutResult(status -> assertThat(
                    abrechnungRepository.findById(neueVersion.id()).orElseThrow().getVorgaengerAbrechnungId())
                    .isEqualTo(ersteVersionId));
        }

        @Test
        void givenNewVersion_thenStoreABerechnungOfItsOwnAndKeepTheOneOfTheVorgaenger() {
            final LocalDate zeitraumVon = LocalDate.of(2026, 1, 5);
            final LocalDate zeitraumBis = LocalDate.of(2026, 1, 25);
            final AbrechnungNutzungsobjektRequestDTO erstesNutzungsobjekt = new AbrechnungNutzungsobjektRequestDTO(null,
                    Adressart.ADRESSE, "Marienplatz", "8", null, null, null, List.of(Nutzung.BAUZAUN), null,
                    null, null, null, null, false,
                    List.of(new AbrechnungPositionRequestDTO(zeitraumVon, zeitraumBis, new BigDecimal("12.00"), new BigDecimal("3.00"),
                            new BigDecimal("36.00"))),
                    List.of());
            final AbrechnungRequestDTO ersteVersionDTO = new AbrechnungRequestDTO("1000000001", false, null, null, zeitraumVon,
                    zeitraumBis, AbrechnungsArt.ENDABRECHNUNG, List.of(erstesNutzungsobjekt));

            final AbrechnungResponseDTO ersteVersion = restTestClient.post()
                    .uri(ABRECHNUNG_PATH, projektId)
                    .header(HttpHeaders.AUTHORIZATION, "Bearer SB_Mitte")
                    .body(ersteVersionDTO)
                    .accept(MediaType.APPLICATION_JSON)
                    .exchange()
                    .expectStatus().isCreated()
                    .expectBody(AbrechnungResponseDTO.class)
                    .returnResult()
                    .getResponseBody();
            assertThat(ersteVersion).isNotNull();

            final AbrechnungNutzungsobjektRequestDTO geaendertesNutzungsobjekt = new AbrechnungNutzungsobjektRequestDTO(null,
                    Adressart.ADRESSE, "Marienplatz", "8", null, null, null, List.of(Nutzung.BAUZAUN), null,
                    null, null, null, null, false,
                    List.of(new AbrechnungPositionRequestDTO(zeitraumVon, zeitraumBis, new BigDecimal("15.00"), new BigDecimal("3.00"),
                            new BigDecimal("45.00"))),
                    List.of());
            final AbrechnungRequestDTO neueVersionDTO = new AbrechnungRequestDTO("1000000001", false, null, null, zeitraumVon,
                    zeitraumBis, AbrechnungsArt.ENDABRECHNUNG, List.of(geaendertesNutzungsobjekt));

            final AbrechnungResponseDTO neueVersion = restTestClient.post()
                    .uri(ABRECHNUNG_VERSION_PATH, projektId, ersteVersion.id())
                    .header(HttpHeaders.AUTHORIZATION, "Bearer SB_Mitte")
                    .body(neueVersionDTO)
                    .accept(MediaType.APPLICATION_JSON)
                    .exchange()
                    .expectStatus().isCreated()
                    .expectBody(AbrechnungResponseDTO.class)
                    .returnResult()
                    .getResponseBody();
            assertThat(neueVersion).isNotNull();

            final List<BerechnungEntity> berechnungen = new ArrayList<>();
            berechnungRepository.findAll().forEach(berechnungen::add);
            assertThat(berechnungen).hasSize(2);
            assertThat(berechnungen).filteredOn(BerechnungEntity::getAbrechnungId, ersteVersion.id()).singleElement()
                    .satisfies(berechnung -> assertThat(berechnung.getGebuehrFlaechen()).isEqualByComparingTo("162"));
            assertThat(berechnungen).filteredOn(BerechnungEntity::getAbrechnungId, neueVersion.id()).singleElement()
                    .satisfies(berechnung -> assertThat(berechnung.getGebuehrFlaechen()).isEqualByComparingTo("202.50"));
        }

        @Test
        void givenNewVersion_thenTheVorgaengerStaysAsItWas() {
            final AbrechnungPositionEntity erstePosition = new AbrechnungPositionEntity();
            erstePosition.setBeginn(VON);
            erstePosition.setEnde(BIS);
            erstePosition.setLaenge(new BigDecimal("12.00"));
            erstePosition.setBreite(new BigDecimal("3.00"));
            erstePosition.setFlaeche(new BigDecimal("36.00"));

            final NutzungsobjektEntity erstesNutzungsobjekt = new NutzungsobjektEntity();
            erstesNutzungsobjekt.setAufschlag50prozent(true);
            erstesNutzungsobjekt.setBemerkung("Erste Fassung");

            final AdressdatenEmbeddable ersteAdressdaten = erstesNutzungsobjekt.getAdressdaten();
            ersteAdressdaten.setArt(Adressart.ADRESSE);
            ersteAdressdaten.setAdresse("Marienplatz");
            ersteAdressdaten.setHausnummerVon("8");
            erstesNutzungsobjekt.addNutzung(Nutzung.BAUZAUN);

            final AbrechnungEntity ersteVersion = new AbrechnungEntity();
            ersteVersion.setProjektId(projektId);
            ersteVersion.setVersionsnummer(1);
            ersteVersion.setGeschaeftspartnerId("1000000001");
            ersteVersion.setZeitraumVon(VON);
            ersteVersion.setZeitraumBis(BIS);
            ersteVersion.setAbrechnungsArt(AbrechnungsArt.ENDABRECHNUNG);
            erstePosition.setNutzungsobjekt(erstesNutzungsobjekt);
            ersteVersion.addNutzungsobjekt(erstesNutzungsobjekt);
            ersteVersion.addPosition(erstePosition);
            final UUID ersteVersionId = abrechnungRepository.save(ersteVersion).getId();

            final AbrechnungNutzungsobjektRequestDTO geaendertesNutzungsobjekt = new AbrechnungNutzungsobjektRequestDTO(null,
                    Adressart.ADRESSE, "Sendlinger Straße", "1", null, null, null, List.of(Nutzung.CONTAINER), null,
                    null, null, null, "Zweite Fassung", false,
                    List.of(new AbrechnungPositionRequestDTO(VON, BIS, new BigDecimal("15.00"), new BigDecimal("3.00"),
                            new BigDecimal("45.00"))),
                    List.of());
            final AbrechnungRequestDTO neueVersionDTO = new AbrechnungRequestDTO("1000000002", false, null, null, VON, BIS,
                    AbrechnungsArt.ZWISCHENABRECHNUNG, List.of(geaendertesNutzungsobjekt));

            restTestClient.post()
                    .uri(ABRECHNUNG_VERSION_PATH, projektId, ersteVersionId)
                    .header(HttpHeaders.AUTHORIZATION, "Bearer SB_Mitte")
                    .body(neueVersionDTO)
                    .accept(MediaType.APPLICATION_JSON)
                    .exchange()
                    .expectStatus().isCreated();

            restTestClient.get()
                    .uri(ABRECHNUNG_BY_ID_PATH, projektId, ersteVersionId)
                    .header(HttpHeaders.AUTHORIZATION, "Bearer SB_Mitte")
                    .exchange()
                    .expectStatus().isOk()
                    .expectBody(AbrechnungResponseDTO.class)
                    .value(dto -> {
                        assertThat(dto.versionsnummer()).isEqualTo(1);
                        assertThat(dto.neuereVersionVorhanden()).isTrue();
                        assertThat(dto.geschaeftspartnerId()).isEqualTo("1000000001");
                        assertThat(dto.abrechnungsArt()).isEqualTo(AbrechnungsArt.ENDABRECHNUNG);
                        assertThat(dto.nutzungsobjekte().getFirst().adresse()).isEqualTo("Marienplatz");
                        assertThat(dto.nutzungsobjekte().getFirst().bemerkung()).isEqualTo("Erste Fassung");
                    });
        }

        @Test
        void givenNewVersion_thenOnlyItIsListedForTheProjekt() {
            final AbrechnungPositionEntity erstePosition = new AbrechnungPositionEntity();
            erstePosition.setBeginn(VON);
            erstePosition.setEnde(BIS);
            erstePosition.setLaenge(new BigDecimal("12.00"));
            erstePosition.setBreite(new BigDecimal("3.00"));
            erstePosition.setFlaeche(new BigDecimal("36.00"));

            final NutzungsobjektEntity erstesNutzungsobjekt = new NutzungsobjektEntity();
            erstesNutzungsobjekt.setAufschlag50prozent(true);

            final AdressdatenEmbeddable ersteAdressdaten = erstesNutzungsobjekt.getAdressdaten();
            ersteAdressdaten.setArt(Adressart.ADRESSE);
            ersteAdressdaten.setAdresse("Marienplatz");
            ersteAdressdaten.setHausnummerVon("8");
            erstesNutzungsobjekt.addNutzung(Nutzung.BAUZAUN);

            final AbrechnungEntity ersteVersion = new AbrechnungEntity();
            ersteVersion.setProjektId(projektId);
            ersteVersion.setVersionsnummer(1);
            ersteVersion.setGeschaeftspartnerId("1000000001");
            ersteVersion.setZeitraumVon(VON);
            ersteVersion.setZeitraumBis(BIS);
            ersteVersion.setAbrechnungsArt(AbrechnungsArt.ENDABRECHNUNG);
            erstePosition.setNutzungsobjekt(erstesNutzungsobjekt);
            ersteVersion.addNutzungsobjekt(erstesNutzungsobjekt);
            ersteVersion.addPosition(erstePosition);
            final UUID ersteVersionId = abrechnungRepository.save(ersteVersion).getId();

            final AbrechnungNutzungsobjektRequestDTO geaendertesNutzungsobjekt = new AbrechnungNutzungsobjektRequestDTO(null,
                    Adressart.ADRESSE, "Sendlinger Straße", "1", null, null, null, List.of(Nutzung.CONTAINER), null,
                    null, null, null, "Zweite Fassung", false,
                    List.of(new AbrechnungPositionRequestDTO(VON, BIS, new BigDecimal("15.00"), new BigDecimal("3.00"),
                            new BigDecimal("45.00"))),
                    List.of());
            final AbrechnungRequestDTO neueVersionDTO = new AbrechnungRequestDTO("1000000002", false, null, null, VON, BIS,
                    AbrechnungsArt.ZWISCHENABRECHNUNG, List.of(geaendertesNutzungsobjekt));

            restTestClient.post()
                    .uri(ABRECHNUNG_VERSION_PATH, projektId, ersteVersionId)
                    .header(HttpHeaders.AUTHORIZATION, "Bearer SB_Mitte")
                    .body(neueVersionDTO)
                    .accept(MediaType.APPLICATION_JSON)
                    .exchange()
                    .expectStatus().isCreated();

            assertThat(abrechnungRepository.count()).isEqualTo(2);

            restTestClient.get()
                    .uri(uriBuilder -> uriBuilder
                            .path(ABRECHNUNG_PATH)
                            .build(projektId))
                    .header(HttpHeaders.AUTHORIZATION, "Bearer SB_Mitte")
                    .exchange()
                    .expectStatus().isOk()
                    .expectBody()
                    .jsonPath("$.page.totalElements").isEqualTo(1)
                    .jsonPath("$.content[0].versionsnummer").isEqualTo(2)
                    .jsonPath("$.content[0].vorgaengerAbrechnungId").isEqualTo(ersteVersionId.toString())
                    .jsonPath("$.content..geschaeftspartnerId")
                    .value(new ParameterizedTypeReference<List<String>>() {
                    }, geschaeftspartnerIds -> assertThat(geschaeftspartnerIds).containsExactly("1000000002"));
        }

        @Test
        void givenAbrechnungThatAlreadyHasANewerVersion_thenReturnConflict() {
            final AbrechnungPositionEntity erstePosition = new AbrechnungPositionEntity();
            erstePosition.setBeginn(VON);
            erstePosition.setEnde(BIS);
            erstePosition.setLaenge(new BigDecimal("12.00"));
            erstePosition.setBreite(new BigDecimal("3.00"));
            erstePosition.setFlaeche(new BigDecimal("36.00"));

            final NutzungsobjektEntity erstesNutzungsobjekt = new NutzungsobjektEntity();
            erstesNutzungsobjekt.setAufschlag50prozent(true);

            final AdressdatenEmbeddable ersteAdressdaten = erstesNutzungsobjekt.getAdressdaten();
            ersteAdressdaten.setArt(Adressart.ADRESSE);
            ersteAdressdaten.setAdresse("Marienplatz");
            ersteAdressdaten.setHausnummerVon("8");
            erstesNutzungsobjekt.addNutzung(Nutzung.BAUZAUN);

            final AbrechnungEntity ersteVersion = new AbrechnungEntity();
            ersteVersion.setProjektId(projektId);
            ersteVersion.setVersionsnummer(1);
            ersteVersion.setGeschaeftspartnerId("1000000001");
            ersteVersion.setZeitraumVon(VON);
            ersteVersion.setZeitraumBis(BIS);
            ersteVersion.setAbrechnungsArt(AbrechnungsArt.ENDABRECHNUNG);
            erstePosition.setNutzungsobjekt(erstesNutzungsobjekt);
            ersteVersion.addNutzungsobjekt(erstesNutzungsobjekt);
            ersteVersion.addPosition(erstePosition);
            final UUID ersteVersionId = abrechnungRepository.save(ersteVersion).getId();

            final AbrechnungNutzungsobjektRequestDTO nutzungsobjekt = new AbrechnungNutzungsobjektRequestDTO(null,
                    Adressart.ADRESSE, "Sendlinger Straße", "1", null, null, null, List.of(Nutzung.CONTAINER), null,
                    null, null, null, "Zweite Fassung", false,
                    List.of(new AbrechnungPositionRequestDTO(VON, BIS, new BigDecimal("15.00"), new BigDecimal("3.00"),
                            new BigDecimal("45.00"))),
                    List.of());
            final AbrechnungRequestDTO neueVersionDTO = new AbrechnungRequestDTO("1000000002", false, null, null, VON, BIS,
                    AbrechnungsArt.ZWISCHENABRECHNUNG, List.of(nutzungsobjekt));

            restTestClient.post()
                    .uri(ABRECHNUNG_VERSION_PATH, projektId, ersteVersionId)
                    .header(HttpHeaders.AUTHORIZATION, "Bearer SB_Mitte")
                    .body(neueVersionDTO)
                    .accept(MediaType.APPLICATION_JSON)
                    .exchange()
                    .expectStatus().isCreated();

            restTestClient.post()
                    .uri(ABRECHNUNG_VERSION_PATH, projektId, ersteVersionId)
                    .header(HttpHeaders.AUTHORIZATION, "Bearer SB_Mitte")
                    .body(neueVersionDTO)
                    .accept(MediaType.APPLICATION_JSON)
                    .exchange()
                    .expectStatus().isEqualTo(HttpStatus.CONFLICT);

            assertThat(abrechnungRepository.count()).isEqualTo(2);
        }

        @Test
        void givenUnknownAbrechnung_thenReturnNotFound() {
            final AbrechnungNutzungsobjektRequestDTO nutzungsobjekt = new AbrechnungNutzungsobjektRequestDTO(null,
                    Adressart.ADRESSE, "Marienplatz", "8", null, null, null, null, null,
                    null, null, null, null, true,
                    List.of(new AbrechnungPositionRequestDTO(VON, BIS, new BigDecimal("12.00"), new BigDecimal("3.00"),
                            new BigDecimal("36.00"))),
                    List.of());
            final AbrechnungRequestDTO requestDTO = new AbrechnungRequestDTO("1000000001", false, null, null, VON, BIS,
                    AbrechnungsArt.ENDABRECHNUNG, List.of(nutzungsobjekt));

            restTestClient.post()
                    .uri(ABRECHNUNG_VERSION_PATH, projektId, UUID.randomUUID())
                    .header(HttpHeaders.AUTHORIZATION, "Bearer SB_Mitte")
                    .body(requestDTO)
                    .accept(MediaType.APPLICATION_JSON)
                    .exchange()
                    .expectStatus().isNotFound();

            assertThat(abrechnungRepository.count()).isZero();
        }

        @Test
        void givenProjektInStadtbezirkOfAnotherRole_thenReturnForbidden() {
            final AbrechnungPositionEntity vorgaengerPosition = new AbrechnungPositionEntity();
            vorgaengerPosition.setBeginn(VON);
            vorgaengerPosition.setEnde(BIS);
            vorgaengerPosition.setLaenge(new BigDecimal("12.00"));
            vorgaengerPosition.setBreite(new BigDecimal("3.00"));
            vorgaengerPosition.setFlaeche(new BigDecimal("36.00"));

            final NutzungsobjektEntity vorgaengerNutzungsobjekt = new NutzungsobjektEntity();
            vorgaengerNutzungsobjekt.setAufschlag50prozent(true);

            final AdressdatenEmbeddable vorgaengerAdressdaten = vorgaengerNutzungsobjekt.getAdressdaten();
            vorgaengerAdressdaten.setArt(Adressart.ADRESSE);
            vorgaengerAdressdaten.setAdresse("Marienplatz");
            vorgaengerAdressdaten.setHausnummerVon("8");
            vorgaengerNutzungsobjekt.addNutzung(Nutzung.BAUZAUN);

            final AbrechnungEntity vorgaenger = new AbrechnungEntity();
            vorgaenger.setProjektId(projektId);
            vorgaenger.setVersionsnummer(1);
            vorgaenger.setGeschaeftspartnerId("1000000001");
            vorgaenger.setZeitraumVon(VON);
            vorgaenger.setZeitraumBis(BIS);
            vorgaenger.setAbrechnungsArt(AbrechnungsArt.ENDABRECHNUNG);
            vorgaengerPosition.setNutzungsobjekt(vorgaengerNutzungsobjekt);
            vorgaenger.addNutzungsobjekt(vorgaengerNutzungsobjekt);
            vorgaenger.addPosition(vorgaengerPosition);
            final UUID vorgaengerId = abrechnungRepository.save(vorgaenger).getId();

            final AbrechnungNutzungsobjektRequestDTO nutzungsobjekt = new AbrechnungNutzungsobjektRequestDTO(null,
                    Adressart.ADRESSE, "Marienplatz", "8", null, null, null, null, null,
                    null, null, null, null, true,
                    List.of(new AbrechnungPositionRequestDTO(VON, BIS, new BigDecimal("12.00"), new BigDecimal("3.00"),
                            new BigDecimal("36.00"))),
                    List.of());
            final AbrechnungRequestDTO requestDTO = new AbrechnungRequestDTO("1000000002", false, null, null, VON, BIS,
                    AbrechnungsArt.ENDABRECHNUNG, List.of(nutzungsobjekt));

            restTestClient.post()
                    .uri(ABRECHNUNG_VERSION_PATH, projektId, vorgaengerId)
                    .header(HttpHeaders.AUTHORIZATION, "Bearer SB_Nord")
                    .body(requestDTO)
                    .accept(MediaType.APPLICATION_JSON)
                    .exchange()
                    .expectStatus().isForbidden();

            assertThat(abrechnungRepository.count()).isEqualTo(1);
        }

        @Test
        void givenNewVersion_thenStoreAPdfOfItsOwnAndKeepTheOneOfTheVorgaenger() throws Exception {
            final AbrechnungNutzungsobjektRequestDTO erstesNutzungsobjekt = new AbrechnungNutzungsobjektRequestDTO(null,
                    Adressart.ADRESSE, "Marienplatz", "8", null, null, null, List.of(Nutzung.BAUZAUN), null,
                    null, null, null, null, false,
                    List.of(new AbrechnungPositionRequestDTO(VON, BIS, new BigDecimal("12.00"), new BigDecimal("3.00"),
                            new BigDecimal("36.00"))),
                    List.of());
            final AbrechnungRequestDTO ersteVersionDTO = new AbrechnungRequestDTO("1000000001", false, null, null, VON, BIS,
                    AbrechnungsArt.ENDABRECHNUNG, List.of(erstesNutzungsobjekt));

            final AbrechnungResponseDTO ersteVersion = restTestClient.post()
                    .uri(ABRECHNUNG_PATH, projektId)
                    .header(HttpHeaders.AUTHORIZATION, "Bearer SB_Mitte")
                    .body(ersteVersionDTO)
                    .accept(MediaType.APPLICATION_JSON)
                    .exchange()
                    .expectStatus().isCreated()
                    .expectBody(AbrechnungResponseDTO.class)
                    .returnResult()
                    .getResponseBody();
            assertThat(ersteVersion).isNotNull();

            final AbrechnungNutzungsobjektRequestDTO geaendertesNutzungsobjekt = new AbrechnungNutzungsobjektRequestDTO(null,
                    Adressart.ADRESSE, "Marienplatz", "8", null, null, null, List.of(Nutzung.BAUZAUN), null,
                    null, null, null, null, false,
                    List.of(new AbrechnungPositionRequestDTO(VON, BIS, new BigDecimal("15.00"), new BigDecimal("3.00"),
                            new BigDecimal("45.00"))),
                    List.of());
            final AbrechnungRequestDTO neueVersionDTO = new AbrechnungRequestDTO("1000000001", false, null, null, VON, BIS,
                    AbrechnungsArt.ENDABRECHNUNG, List.of(geaendertesNutzungsobjekt));

            final AbrechnungResponseDTO neueVersion = restTestClient.post()
                    .uri(ABRECHNUNG_VERSION_PATH, projektId, ersteVersion.id())
                    .header(HttpHeaders.AUTHORIZATION, "Bearer SB_Mitte")
                    .body(neueVersionDTO)
                    .accept(MediaType.APPLICATION_JSON)
                    .exchange()
                    .expectStatus().isCreated()
                    .expectBody(AbrechnungResponseDTO.class)
                    .returnResult()
                    .getResponseBody();
            assertThat(neueVersion).isNotNull();

            final ArgumentCaptor<FileReference> pdfCaptor = ArgumentCaptor.forClass(FileReference.class);
            verify(s3OutPort, times(2)).saveFile(pdfCaptor.capture(), any(InputStream.class), anyLong());
            assertThat(pdfCaptor.getAllValues()).extracting(FileReference::path).containsExactly(
                    "projekt/" + projektId + "/abrechnung/" + ersteVersion.id() + ".pdf",
                    "projekt/" + projektId + "/abrechnung/" + neueVersion.id() + ".pdf");
            verify(s3OutPort, never()).deleteFile(any(FileReference.class));
        }
    }

    @Nested
    class GetAbrechnungVersionen {

        @Test
        void givenChainOfThreeVersions_thenReturnAllOfThemNewestFirst() {
            final AbrechnungPositionEntity position = new AbrechnungPositionEntity();
            position.setBeginn(VON);
            position.setEnde(BIS);
            position.setLaenge(new BigDecimal("12.00"));
            position.setBreite(new BigDecimal("3.00"));
            position.setFlaeche(new BigDecimal("36.00"));

            final NutzungsobjektEntity nutzungsobjekt = new NutzungsobjektEntity();
            nutzungsobjekt.setAufschlag50prozent(true);

            final AdressdatenEmbeddable adressdaten = nutzungsobjekt.getAdressdaten();
            adressdaten.setArt(Adressart.ADRESSE);
            adressdaten.setAdresse("Marienplatz");
            adressdaten.setHausnummerVon("8");
            nutzungsobjekt.addNutzung(Nutzung.BAUZAUN);

            final AbrechnungEntity ersteVersion = new AbrechnungEntity();
            ersteVersion.setProjektId(projektId);
            ersteVersion.setVersionsnummer(1);
            ersteVersion.setGeschaeftspartnerId("1000000001");
            ersteVersion.setZeitraumVon(VON);
            ersteVersion.setZeitraumBis(BIS);
            ersteVersion.setAbrechnungsArt(AbrechnungsArt.ENDABRECHNUNG);
            position.setNutzungsobjekt(nutzungsobjekt);
            ersteVersion.addNutzungsobjekt(nutzungsobjekt);
            ersteVersion.addPosition(position);
            final UUID ersteVersionId = abrechnungRepository.save(ersteVersion).getId();

            final AbrechnungNutzungsobjektRequestDTO nutzungsobjektDTO = new AbrechnungNutzungsobjektRequestDTO(null,
                    Adressart.ADRESSE, "Marienplatz", "8", null, null, null, List.of(Nutzung.BAUZAUN), null,
                    null, null, null, null, true,
                    List.of(new AbrechnungPositionRequestDTO(VON, BIS, new BigDecimal("12.00"), new BigDecimal("3.00"),
                            new BigDecimal("36.00"))),
                    List.of());
            final AbrechnungRequestDTO neueVersionDTO = new AbrechnungRequestDTO("1000000001", false, null, null, VON, BIS,
                    AbrechnungsArt.ENDABRECHNUNG, List.of(nutzungsobjektDTO));

            final UUID zweiteVersionId = restTestClient.post()
                    .uri(ABRECHNUNG_VERSION_PATH, projektId, ersteVersionId)
                    .header(HttpHeaders.AUTHORIZATION, "Bearer SB_Mitte")
                    .body(neueVersionDTO)
                    .accept(MediaType.APPLICATION_JSON)
                    .exchange()
                    .expectStatus().isCreated()
                    .expectBody(AbrechnungResponseDTO.class)
                    .returnResult().getResponseBody().id();

            final UUID dritteVersionId = restTestClient.post()
                    .uri(ABRECHNUNG_VERSION_PATH, projektId, zweiteVersionId)
                    .header(HttpHeaders.AUTHORIZATION, "Bearer SB_Mitte")
                    .body(neueVersionDTO)
                    .accept(MediaType.APPLICATION_JSON)
                    .exchange()
                    .expectStatus().isCreated()
                    .expectBody(AbrechnungResponseDTO.class)
                    .returnResult().getResponseBody().id();

            restTestClient.get()
                    .uri(ABRECHNUNG_VERSION_PATH, projektId, zweiteVersionId)
                    .header(HttpHeaders.AUTHORIZATION, "Bearer SB_Mitte")
                    .exchange()
                    .expectStatus().isOk()
                    .expectHeader().contentType(MediaType.APPLICATION_JSON)
                    .expectBody(new ParameterizedTypeReference<List<AbrechnungVersionResponseDTO>>() {
                    })
                    .value(versionen -> {
                        assertThat(versionen).extracting(AbrechnungVersionResponseDTO::id)
                                .containsExactly(dritteVersionId, zweiteVersionId, ersteVersionId);
                        assertThat(versionen).extracting(AbrechnungVersionResponseDTO::versionsnummer)
                                .containsExactly(3, 2, 1);
                    });
        }

        @Test
        void givenOldestVersion_thenAlsoReturnTheNewerOnes() {
            final AbrechnungPositionEntity position = new AbrechnungPositionEntity();
            position.setBeginn(VON);
            position.setEnde(BIS);
            position.setLaenge(new BigDecimal("12.00"));
            position.setBreite(new BigDecimal("3.00"));
            position.setFlaeche(new BigDecimal("36.00"));

            final NutzungsobjektEntity nutzungsobjekt = new NutzungsobjektEntity();
            nutzungsobjekt.setAufschlag50prozent(true);

            final AdressdatenEmbeddable adressdaten = nutzungsobjekt.getAdressdaten();
            adressdaten.setArt(Adressart.ADRESSE);
            adressdaten.setAdresse("Marienplatz");
            adressdaten.setHausnummerVon("8");
            nutzungsobjekt.addNutzung(Nutzung.BAUZAUN);

            final AbrechnungEntity ersteVersion = new AbrechnungEntity();
            ersteVersion.setProjektId(projektId);
            ersteVersion.setVersionsnummer(1);
            ersteVersion.setGeschaeftspartnerId("1000000001");
            ersteVersion.setZeitraumVon(VON);
            ersteVersion.setZeitraumBis(BIS);
            ersteVersion.setAbrechnungsArt(AbrechnungsArt.ENDABRECHNUNG);
            position.setNutzungsobjekt(nutzungsobjekt);
            ersteVersion.addNutzungsobjekt(nutzungsobjekt);
            ersteVersion.addPosition(position);
            final UUID ersteVersionId = abrechnungRepository.save(ersteVersion).getId();

            final AbrechnungNutzungsobjektRequestDTO nutzungsobjektDTO = new AbrechnungNutzungsobjektRequestDTO(null,
                    Adressart.ADRESSE, "Marienplatz", "8", null, null, null, List.of(Nutzung.BAUZAUN), null,
                    null, null, null, null, true,
                    List.of(new AbrechnungPositionRequestDTO(VON, BIS, new BigDecimal("12.00"), new BigDecimal("3.00"),
                            new BigDecimal("36.00"))),
                    List.of());
            final AbrechnungRequestDTO neueVersionDTO = new AbrechnungRequestDTO("1000000001", false, null, null, VON, BIS,
                    AbrechnungsArt.ENDABRECHNUNG, List.of(nutzungsobjektDTO));

            final UUID zweiteVersionId = restTestClient.post()
                    .uri(ABRECHNUNG_VERSION_PATH, projektId, ersteVersionId)
                    .header(HttpHeaders.AUTHORIZATION, "Bearer SB_Mitte")
                    .body(neueVersionDTO)
                    .accept(MediaType.APPLICATION_JSON)
                    .exchange()
                    .expectStatus().isCreated()
                    .expectBody(AbrechnungResponseDTO.class)
                    .returnResult().getResponseBody().id();

            restTestClient.get()
                    .uri(ABRECHNUNG_VERSION_PATH, projektId, ersteVersionId)
                    .header(HttpHeaders.AUTHORIZATION, "Bearer SB_Mitte")
                    .exchange()
                    .expectStatus().isOk()
                    .expectBody(new ParameterizedTypeReference<List<AbrechnungVersionResponseDTO>>() {
                    })
                    .value(versionen -> assertThat(versionen).extracting(AbrechnungVersionResponseDTO::id)
                            .containsExactly(zweiteVersionId, ersteVersionId));
        }

        @Test
        void givenAbrechnungWithoutANewerVersion_thenReturnOnlyThatVersion() {
            final AbrechnungPositionEntity position = new AbrechnungPositionEntity();
            position.setBeginn(VON);
            position.setEnde(BIS);
            position.setLaenge(new BigDecimal("12.00"));
            position.setBreite(new BigDecimal("3.00"));
            position.setFlaeche(new BigDecimal("36.00"));

            final NutzungsobjektEntity nutzungsobjekt = new NutzungsobjektEntity();
            nutzungsobjekt.setAufschlag50prozent(true);

            final AdressdatenEmbeddable adressdaten = nutzungsobjekt.getAdressdaten();
            adressdaten.setArt(Adressart.ADRESSE);
            adressdaten.setAdresse("Marienplatz");
            adressdaten.setHausnummerVon("8");
            nutzungsobjekt.addNutzung(Nutzung.BAUZAUN);

            final AbrechnungEntity einzigeVersion = new AbrechnungEntity();
            einzigeVersion.setProjektId(projektId);
            einzigeVersion.setVersionsnummer(1);
            einzigeVersion.setGeschaeftspartnerId("1000000001");
            einzigeVersion.setZeitraumVon(VON);
            einzigeVersion.setZeitraumBis(BIS);
            einzigeVersion.setAbrechnungsArt(AbrechnungsArt.ENDABRECHNUNG);
            position.setNutzungsobjekt(nutzungsobjekt);
            einzigeVersion.addNutzungsobjekt(nutzungsobjekt);
            einzigeVersion.addPosition(position);
            final UUID einzigeVersionId = abrechnungRepository.save(einzigeVersion).getId();

            restTestClient.get()
                    .uri(ABRECHNUNG_VERSION_PATH, projektId, einzigeVersionId)
                    .header(HttpHeaders.AUTHORIZATION, "Bearer SB_Mitte")
                    .exchange()
                    .expectStatus().isOk()
                    .expectBody(new ParameterizedTypeReference<List<AbrechnungVersionResponseDTO>>() {
                    })
                    .value(versionen -> assertThat(versionen).extracting(AbrechnungVersionResponseDTO::id)
                            .containsExactly(einzigeVersionId));
        }

        @Test
        void givenAnotherAbrechnungInTheSameProjekt_thenReturnOnlyItsOwnVersions() {
            final AbrechnungPositionEntity eigenePosition = new AbrechnungPositionEntity();
            eigenePosition.setBeginn(VON);
            eigenePosition.setEnde(BIS);
            eigenePosition.setLaenge(new BigDecimal("12.00"));
            eigenePosition.setBreite(new BigDecimal("3.00"));
            eigenePosition.setFlaeche(new BigDecimal("36.00"));

            final NutzungsobjektEntity eigenesNutzungsobjekt = new NutzungsobjektEntity();
            eigenesNutzungsobjekt.setAufschlag50prozent(true);

            final AdressdatenEmbeddable eigeneAdressdaten = eigenesNutzungsobjekt.getAdressdaten();
            eigeneAdressdaten.setArt(Adressart.ADRESSE);
            eigeneAdressdaten.setAdresse("Marienplatz");
            eigeneAdressdaten.setHausnummerVon("8");
            eigenesNutzungsobjekt.addNutzung(Nutzung.BAUZAUN);

            final AbrechnungEntity eigeneAbrechnung = new AbrechnungEntity();
            eigeneAbrechnung.setProjektId(projektId);
            eigeneAbrechnung.setVersionsnummer(1);
            eigeneAbrechnung.setGeschaeftspartnerId("1000000001");
            eigeneAbrechnung.setZeitraumVon(VON);
            eigeneAbrechnung.setZeitraumBis(BIS);
            eigeneAbrechnung.setAbrechnungsArt(AbrechnungsArt.ENDABRECHNUNG);
            eigenePosition.setNutzungsobjekt(eigenesNutzungsobjekt);
            eigeneAbrechnung.addNutzungsobjekt(eigenesNutzungsobjekt);
            eigeneAbrechnung.addPosition(eigenePosition);
            final UUID eigeneAbrechnungId = abrechnungRepository.save(eigeneAbrechnung).getId();

            final AbrechnungPositionEntity fremdePosition = new AbrechnungPositionEntity();
            fremdePosition.setBeginn(VON);
            fremdePosition.setEnde(BIS);
            fremdePosition.setLaenge(new BigDecimal("15.00"));
            fremdePosition.setBreite(new BigDecimal("3.00"));
            fremdePosition.setFlaeche(new BigDecimal("45.00"));

            final NutzungsobjektEntity fremdesNutzungsobjekt = new NutzungsobjektEntity();
            fremdesNutzungsobjekt.setAufschlag50prozent(false);

            final AdressdatenEmbeddable fremdeAdressdaten = fremdesNutzungsobjekt.getAdressdaten();
            fremdeAdressdaten.setArt(Adressart.ADRESSE);
            fremdeAdressdaten.setAdresse("Sendlinger Straße");
            fremdeAdressdaten.setHausnummerVon("1");
            fremdesNutzungsobjekt.addNutzung(Nutzung.CONTAINER);

            final AbrechnungEntity fremdeAbrechnung = new AbrechnungEntity();
            fremdeAbrechnung.setProjektId(projektId);
            fremdeAbrechnung.setVersionsnummer(1);
            fremdeAbrechnung.setGeschaeftspartnerId("1000000002");
            fremdeAbrechnung.setZeitraumVon(VON);
            fremdeAbrechnung.setZeitraumBis(BIS);
            fremdeAbrechnung.setAbrechnungsArt(AbrechnungsArt.ZWISCHENABRECHNUNG);
            fremdePosition.setNutzungsobjekt(fremdesNutzungsobjekt);
            fremdeAbrechnung.addNutzungsobjekt(fremdesNutzungsobjekt);
            fremdeAbrechnung.addPosition(fremdePosition);
            final UUID fremdeAbrechnungId = abrechnungRepository.save(fremdeAbrechnung).getId();

            final AbrechnungNutzungsobjektRequestDTO nutzungsobjektDTO = new AbrechnungNutzungsobjektRequestDTO(null,
                    Adressart.ADRESSE, "Marienplatz", "8", null, null, null, List.of(Nutzung.BAUZAUN), null,
                    null, null, null, null, true,
                    List.of(new AbrechnungPositionRequestDTO(VON, BIS, new BigDecimal("12.00"), new BigDecimal("3.00"),
                            new BigDecimal("36.00"))),
                    List.of());
            final AbrechnungRequestDTO neueVersionDTO = new AbrechnungRequestDTO("1000000001", false, null, null, VON, BIS,
                    AbrechnungsArt.ENDABRECHNUNG, List.of(nutzungsobjektDTO));

            restTestClient.post()
                    .uri(ABRECHNUNG_VERSION_PATH, projektId, eigeneAbrechnungId)
                    .header(HttpHeaders.AUTHORIZATION, "Bearer SB_Mitte")
                    .body(neueVersionDTO)
                    .accept(MediaType.APPLICATION_JSON)
                    .exchange()
                    .expectStatus().isCreated();

            restTestClient.get()
                    .uri(ABRECHNUNG_VERSION_PATH, projektId, fremdeAbrechnungId)
                    .header(HttpHeaders.AUTHORIZATION, "Bearer SB_Mitte")
                    .exchange()
                    .expectStatus().isOk()
                    .expectBody(new ParameterizedTypeReference<List<AbrechnungVersionResponseDTO>>() {
                    })
                    .value(versionen -> assertThat(versionen).extracting(AbrechnungVersionResponseDTO::id)
                            .containsExactly(fremdeAbrechnungId));
        }

        @Test
        void givenAbrechnungOfAnotherProjekt_thenReturnNotFound() {
            final AbrechnungPositionEntity position = new AbrechnungPositionEntity();
            position.setBeginn(VON);
            position.setEnde(BIS);
            position.setLaenge(new BigDecimal("12.00"));
            position.setBreite(new BigDecimal("3.00"));
            position.setFlaeche(new BigDecimal("36.00"));

            final NutzungsobjektEntity nutzungsobjekt = new NutzungsobjektEntity();
            nutzungsobjekt.setAufschlag50prozent(true);

            final AdressdatenEmbeddable adressdaten = nutzungsobjekt.getAdressdaten();
            adressdaten.setArt(Adressart.ADRESSE);
            adressdaten.setAdresse("Marienplatz");
            adressdaten.setHausnummerVon("8");
            nutzungsobjekt.addNutzung(Nutzung.BAUZAUN);

            final AbrechnungEntity fremdeAbrechnung = new AbrechnungEntity();
            fremdeAbrechnung.setProjektId(projektId);
            fremdeAbrechnung.setVersionsnummer(1);
            fremdeAbrechnung.setGeschaeftspartnerId("1000000001");
            fremdeAbrechnung.setZeitraumVon(VON);
            fremdeAbrechnung.setZeitraumBis(BIS);
            fremdeAbrechnung.setAbrechnungsArt(AbrechnungsArt.ENDABRECHNUNG);
            position.setNutzungsobjekt(nutzungsobjekt);
            fremdeAbrechnung.addNutzungsobjekt(nutzungsobjekt);
            fremdeAbrechnung.addPosition(position);
            final UUID fremdeAbrechnungId = abrechnungRepository.save(fremdeAbrechnung).getId();

            final ProjektEntity anderesProjekt = new ProjektEntity();
            anderesProjekt.setProjektnummer("2026-0002");
            anderesProjekt.setStadtbezirk(Stadtbezirk.BEZIRK_01_ALTSTADT_LEHEL);
            anderesProjekt.setAbrechnungBeginn(VON);
            anderesProjekt.setAbrechnungEnde(BIS);

            final ProjektAdresseEntity adresse = new ProjektAdresseEntity();
            adresse.setAnzahlMahnungen(0);
            adresse.setSondernutzungErlaubt(false);
            adresse.getAdressdaten().setArt(Adressart.ADRESSE);
            adresse.getAdressdaten().setAdresse("Sendlinger Straße");
            adresse.getAdressdaten().setHausnummerVon("1");
            anderesProjekt.addAdresse(adresse);

            final UUID anderesProjektId = projektRepository.save(anderesProjekt).getId();

            restTestClient.get()
                    .uri(ABRECHNUNG_VERSION_PATH, anderesProjektId, fremdeAbrechnungId)
                    .header(HttpHeaders.AUTHORIZATION, "Bearer SB_Mitte")
                    .exchange()
                    .expectStatus().isNotFound();
        }

        @Test
        void givenUnknownAbrechnung_thenReturnNotFound() {
            restTestClient.get()
                    .uri(ABRECHNUNG_VERSION_PATH, projektId, UUID.randomUUID())
                    .header(HttpHeaders.AUTHORIZATION, "Bearer SB_Mitte")
                    .exchange()
                    .expectStatus().isNotFound();
        }

        @Test
        void givenUnknownProjekt_thenReturnNotFound() {
            restTestClient.get()
                    .uri(ABRECHNUNG_VERSION_PATH, UUID.randomUUID(), UUID.randomUUID())
                    .header(HttpHeaders.AUTHORIZATION, "Bearer SB_Mitte")
                    .exchange()
                    .expectStatus().isNotFound();
        }

        @Test
        void givenProjektInStadtbezirkOfAnotherRole_thenReturnForbidden() {
            final AbrechnungPositionEntity position = new AbrechnungPositionEntity();
            position.setBeginn(VON);
            position.setEnde(BIS);
            position.setLaenge(new BigDecimal("12.00"));
            position.setBreite(new BigDecimal("3.00"));
            position.setFlaeche(new BigDecimal("36.00"));

            final NutzungsobjektEntity nutzungsobjekt = new NutzungsobjektEntity();
            nutzungsobjekt.setAufschlag50prozent(true);

            final AdressdatenEmbeddable adressdaten = nutzungsobjekt.getAdressdaten();
            adressdaten.setArt(Adressart.ADRESSE);
            adressdaten.setAdresse("Marienplatz");
            adressdaten.setHausnummerVon("8");
            nutzungsobjekt.addNutzung(Nutzung.BAUZAUN);

            final AbrechnungEntity abrechnung = new AbrechnungEntity();
            abrechnung.setProjektId(projektId);
            abrechnung.setVersionsnummer(1);
            abrechnung.setGeschaeftspartnerId("1000000001");
            abrechnung.setZeitraumVon(VON);
            abrechnung.setZeitraumBis(BIS);
            abrechnung.setAbrechnungsArt(AbrechnungsArt.ENDABRECHNUNG);
            position.setNutzungsobjekt(nutzungsobjekt);
            abrechnung.addNutzungsobjekt(nutzungsobjekt);
            abrechnung.addPosition(position);
            final UUID abrechnungId = abrechnungRepository.save(abrechnung).getId();

            restTestClient.get()
                    .uri(ABRECHNUNG_VERSION_PATH, projektId, abrechnungId)
                    .header(HttpHeaders.AUTHORIZATION, "Bearer SB_Nord")
                    .exchange()
                    .expectStatus().isForbidden();
        }

    }

    @Nested
    class GetNutzungsobjekte {

        @Test
        void givenNutzungsobjektOfSeveralAbrechnungen_thenReturnItOnce() {
            final AbrechnungPositionEntity erstePosition = new AbrechnungPositionEntity();
            erstePosition.setBeginn(VON);
            erstePosition.setEnde(BIS);
            erstePosition.setLaenge(new BigDecimal("12.00"));
            erstePosition.setBreite(new BigDecimal("3.00"));
            erstePosition.setFlaeche(new BigDecimal("36.00"));

            final NutzungsobjektEntity gemeinsamesNutzungsobjekt = new NutzungsobjektEntity();
            gemeinsamesNutzungsobjekt.setAufschlag50prozent(true);
            gemeinsamesNutzungsobjekt.setBemerkung("Aus der Erstabrechnung");
            gemeinsamesNutzungsobjekt.addNutzung(Nutzung.BAUZAUN);

            final AdressdatenEmbeddable gemeinsameAdressdaten = gemeinsamesNutzungsobjekt.getAdressdaten();
            gemeinsameAdressdaten.setArt(Adressart.ADRESSE);
            gemeinsameAdressdaten.setAdresse("Marienplatz");
            gemeinsameAdressdaten.setHausnummerVon("8");

            final AbrechnungEntity ersteAbrechnung = new AbrechnungEntity();
            ersteAbrechnung.setProjektId(projektId);
            ersteAbrechnung.setVersionsnummer(1);
            ersteAbrechnung.setGeschaeftspartnerId("1000000001");
            ersteAbrechnung.setZeitraumVon(VON);
            ersteAbrechnung.setZeitraumBis(BIS);
            ersteAbrechnung.setAbrechnungsArt(AbrechnungsArt.ENDABRECHNUNG);
            erstePosition.setNutzungsobjekt(gemeinsamesNutzungsobjekt);
            ersteAbrechnung.addNutzungsobjekt(gemeinsamesNutzungsobjekt);
            ersteAbrechnung.addPosition(erstePosition);
            final UUID nutzungsobjektId = abrechnungRepository.save(ersteAbrechnung).getNutzungsobjekte().getFirst().getId();

            transactionTemplate.executeWithoutResult(status -> {
                final NutzungsobjektEntity gespeichertesNutzungsobjekt = abrechnungRepository
                        .findNutzungsobjekteImProjektByProjektIdIn(List.of(projektId)).getFirst().nutzungsobjekt();

                final AbrechnungPositionEntity zweitePosition = new AbrechnungPositionEntity();
                zweitePosition.setBeginn(VON);
                zweitePosition.setEnde(BIS);
                zweitePosition.setLaenge(new BigDecimal("15.00"));
                zweitePosition.setBreite(new BigDecimal("3.00"));
                zweitePosition.setFlaeche(new BigDecimal("45.00"));

                final AbrechnungEntity zweiteAbrechnung = new AbrechnungEntity();
                zweiteAbrechnung.setProjektId(projektId);
                zweiteAbrechnung.setVersionsnummer(1);
                zweiteAbrechnung.setGeschaeftspartnerId("1000000002");
                zweiteAbrechnung.setZeitraumVon(VON);
                zweiteAbrechnung.setZeitraumBis(BIS);
                zweiteAbrechnung.setAbrechnungsArt(AbrechnungsArt.ZWISCHENABRECHNUNG);
                zweitePosition.setNutzungsobjekt(gespeichertesNutzungsobjekt);
                zweiteAbrechnung.addNutzungsobjekt(gespeichertesNutzungsobjekt);
                zweiteAbrechnung.addPosition(zweitePosition);
                abrechnungRepository.save(zweiteAbrechnung);
            });

            restTestClient.get()
                    .uri(NUTZUNGSOBJEKT_PATH, projektId)
                    .header(HttpHeaders.AUTHORIZATION, "Bearer SB_Mitte")
                    .exchange()
                    .expectStatus().isOk()
                    .expectHeader().contentType(MediaType.APPLICATION_JSON)
                    .expectBody(new ParameterizedTypeReference<List<NutzungsobjektResponseDTO>>() {
                    })
                    .value(nutzungsobjekte -> {
                        assertThat(nutzungsobjekte).hasSize(1);
                        assertThat(nutzungsobjekte.getFirst().id()).isEqualTo(nutzungsobjektId);
                        assertThat(nutzungsobjekte.getFirst().adresse()).isEqualTo("Marienplatz");
                        assertThat(nutzungsobjekte.getFirst().bemerkung()).isEqualTo("Aus der Erstabrechnung");
                        assertThat(nutzungsobjekte.getFirst().aufschlag50prozent()).isTrue();
                    });
        }

        @Test
        void givenNutzungsobjektOfAnotherProjekt_thenLeaveItOut() {
            final AbrechnungPositionEntity eigenePosition = new AbrechnungPositionEntity();
            eigenePosition.setBeginn(VON);
            eigenePosition.setEnde(BIS);
            eigenePosition.setLaenge(new BigDecimal("12.00"));
            eigenePosition.setBreite(new BigDecimal("3.00"));
            eigenePosition.setFlaeche(new BigDecimal("36.00"));

            final NutzungsobjektEntity eigenesNutzungsobjekt = new NutzungsobjektEntity();
            eigenesNutzungsobjekt.setAufschlag50prozent(true);

            final AdressdatenEmbeddable eigeneAdressdaten = eigenesNutzungsobjekt.getAdressdaten();
            eigeneAdressdaten.setArt(Adressart.ADRESSE);
            eigeneAdressdaten.setAdresse("Marienplatz");
            eigeneAdressdaten.setHausnummerVon("8");

            final AbrechnungEntity eigeneAbrechnung = new AbrechnungEntity();
            eigeneAbrechnung.setProjektId(projektId);
            eigeneAbrechnung.setVersionsnummer(1);
            eigeneAbrechnung.setGeschaeftspartnerId("1000000001");
            eigeneAbrechnung.setZeitraumVon(VON);
            eigeneAbrechnung.setZeitraumBis(BIS);
            eigeneAbrechnung.setAbrechnungsArt(AbrechnungsArt.ENDABRECHNUNG);
            eigenePosition.setNutzungsobjekt(eigenesNutzungsobjekt);
            eigeneAbrechnung.addNutzungsobjekt(eigenesNutzungsobjekt);
            eigeneAbrechnung.addPosition(eigenePosition);
            abrechnungRepository.save(eigeneAbrechnung);

            final ProjektEntity anderesProjekt = new ProjektEntity();
            anderesProjekt.setProjektnummer("2026-0002");
            anderesProjekt.setStadtbezirk(Stadtbezirk.BEZIRK_01_ALTSTADT_LEHEL);
            anderesProjekt.setAbrechnungBeginn(VON);
            anderesProjekt.setAbrechnungEnde(BIS);

            final ProjektAdresseEntity adresse = new ProjektAdresseEntity();
            adresse.setAnzahlMahnungen(0);
            adresse.setSondernutzungErlaubt(false);
            adresse.getAdressdaten().setArt(Adressart.ADRESSE);
            adresse.getAdressdaten().setAdresse("Sendlinger Straße");
            adresse.getAdressdaten().setHausnummerVon("1");
            anderesProjekt.addAdresse(adresse);

            final UUID anderesProjektId = projektRepository.save(anderesProjekt).getId();

            final AbrechnungPositionEntity fremdePosition = new AbrechnungPositionEntity();
            fremdePosition.setBeginn(VON);
            fremdePosition.setEnde(BIS);
            fremdePosition.setLaenge(new BigDecimal("15.00"));
            fremdePosition.setBreite(new BigDecimal("3.00"));
            fremdePosition.setFlaeche(new BigDecimal("45.00"));

            final NutzungsobjektEntity fremdesNutzungsobjekt = new NutzungsobjektEntity();
            fremdesNutzungsobjekt.setAufschlag50prozent(false);

            final AdressdatenEmbeddable fremdeAdressdaten = fremdesNutzungsobjekt.getAdressdaten();
            fremdeAdressdaten.setArt(Adressart.ADRESSE);
            fremdeAdressdaten.setAdresse("Sendlinger Straße");
            fremdeAdressdaten.setHausnummerVon("1");

            final AbrechnungEntity fremdeAbrechnung = new AbrechnungEntity();
            fremdeAbrechnung.setProjektId(anderesProjektId);
            fremdeAbrechnung.setVersionsnummer(1);
            fremdeAbrechnung.setGeschaeftspartnerId("1000000002");
            fremdeAbrechnung.setZeitraumVon(VON);
            fremdeAbrechnung.setZeitraumBis(BIS);
            fremdeAbrechnung.setAbrechnungsArt(AbrechnungsArt.ENDABRECHNUNG);
            fremdePosition.setNutzungsobjekt(fremdesNutzungsobjekt);
            fremdeAbrechnung.addNutzungsobjekt(fremdesNutzungsobjekt);
            fremdeAbrechnung.addPosition(fremdePosition);
            abrechnungRepository.save(fremdeAbrechnung);

            restTestClient.get()
                    .uri(NUTZUNGSOBJEKT_PATH, projektId)
                    .header(HttpHeaders.AUTHORIZATION, "Bearer SB_Mitte")
                    .exchange()
                    .expectStatus().isOk()
                    .expectBody(new ParameterizedTypeReference<List<NutzungsobjektResponseDTO>>() {
                    })
                    .value(nutzungsobjekte -> assertThat(nutzungsobjekte)
                            .extracting(NutzungsobjektResponseDTO::adresse)
                            .containsExactly("Marienplatz"));
        }

        @Test
        void givenNutzungsobjektOfAVorgaenger_thenOfferItWithItsProjektnummer() {
            final ProjektEntity nachfolgerProjekt = new ProjektEntity();
            nachfolgerProjekt.setProjektnummer("2026-0002");
            nachfolgerProjekt.setStadtbezirk(Stadtbezirk.BEZIRK_01_ALTSTADT_LEHEL);
            nachfolgerProjekt.setAbrechnungBeginn(VON);
            nachfolgerProjekt.setAbrechnungEnde(BIS);
            nachfolgerProjekt.setVorgaengerProjektId(projektId);

            final ProjektAdresseEntity adresse = new ProjektAdresseEntity();
            adresse.setAnzahlMahnungen(0);
            adresse.setSondernutzungErlaubt(false);
            adresse.getAdressdaten().setArt(Adressart.ADRESSE);
            adresse.getAdressdaten().setAdresse("Sendlinger Straße");
            adresse.getAdressdaten().setHausnummerVon("1");
            nachfolgerProjekt.addAdresse(adresse);

            final UUID nachfolgerProjektId = projektRepository.save(nachfolgerProjekt).getId();

            final AbrechnungPositionEntity position = new AbrechnungPositionEntity();
            position.setBeginn(VON);
            position.setEnde(BIS);
            position.setLaenge(new BigDecimal("15.00"));
            position.setBreite(new BigDecimal("3.00"));
            position.setFlaeche(new BigDecimal("45.00"));

            final NutzungsobjektEntity nutzungsobjekt = new NutzungsobjektEntity();
            nutzungsobjekt.setAufschlag50prozent(false);

            final AdressdatenEmbeddable adressdaten = nutzungsobjekt.getAdressdaten();
            adressdaten.setArt(Adressart.ADRESSE);
            adressdaten.setAdresse("Sendlinger Straße");
            adressdaten.setHausnummerVon("1");

            final AbrechnungEntity abrechnung = new AbrechnungEntity();
            abrechnung.setProjektId(projektId);
            abrechnung.setVersionsnummer(1);
            abrechnung.setGeschaeftspartnerId("1000000002");
            abrechnung.setZeitraumVon(VON);
            abrechnung.setZeitraumBis(BIS);
            abrechnung.setAbrechnungsArt(AbrechnungsArt.ENDABRECHNUNG);
            position.setNutzungsobjekt(nutzungsobjekt);
            abrechnung.addNutzungsobjekt(nutzungsobjekt);
            abrechnung.addPosition(position);
            abrechnungRepository.save(abrechnung);

            restTestClient.get()
                    .uri(NUTZUNGSOBJEKT_PATH, nachfolgerProjektId)
                    .header(HttpHeaders.AUTHORIZATION, "Bearer SB_Mitte")
                    .exchange()
                    .expectStatus().isOk()
                    .expectBody(new ParameterizedTypeReference<List<NutzungsobjektResponseDTO>>() {
                    })
                    .value(nutzungsobjekte -> assertThat(nutzungsobjekte)
                            .extracting(NutzungsobjektResponseDTO::adresse, NutzungsobjektResponseDTO::projektnummer)
                            .containsExactly(tuple("Sendlinger Straße", "2026-0001")));
        }

        @Test
        void givenNutzungsobjektOfANachfolger_thenLeaveItOut() {
            final ProjektEntity nachfolgerProjekt = new ProjektEntity();
            nachfolgerProjekt.setProjektnummer("2026-0002");
            nachfolgerProjekt.setStadtbezirk(Stadtbezirk.BEZIRK_01_ALTSTADT_LEHEL);
            nachfolgerProjekt.setAbrechnungBeginn(VON);
            nachfolgerProjekt.setAbrechnungEnde(BIS);
            nachfolgerProjekt.setVorgaengerProjektId(projektId);

            final ProjektAdresseEntity adresse = new ProjektAdresseEntity();
            adresse.setAnzahlMahnungen(0);
            adresse.setSondernutzungErlaubt(false);
            adresse.getAdressdaten().setArt(Adressart.ADRESSE);
            adresse.getAdressdaten().setAdresse("Sendlinger Straße");
            adresse.getAdressdaten().setHausnummerVon("1");
            nachfolgerProjekt.addAdresse(adresse);

            final UUID nachfolgerProjektId = projektRepository.save(nachfolgerProjekt).getId();

            final AbrechnungPositionEntity position = new AbrechnungPositionEntity();
            position.setBeginn(VON);
            position.setEnde(BIS);
            position.setLaenge(new BigDecimal("15.00"));
            position.setBreite(new BigDecimal("3.00"));
            position.setFlaeche(new BigDecimal("45.00"));

            final NutzungsobjektEntity nutzungsobjekt = new NutzungsobjektEntity();
            nutzungsobjekt.setAufschlag50prozent(false);

            final AdressdatenEmbeddable adressdaten = nutzungsobjekt.getAdressdaten();
            adressdaten.setArt(Adressart.ADRESSE);
            adressdaten.setAdresse("Sendlinger Straße");
            adressdaten.setHausnummerVon("1");

            final AbrechnungEntity abrechnung = new AbrechnungEntity();
            abrechnung.setProjektId(nachfolgerProjektId);
            abrechnung.setVersionsnummer(1);
            abrechnung.setGeschaeftspartnerId("1000000002");
            abrechnung.setZeitraumVon(VON);
            abrechnung.setZeitraumBis(BIS);
            abrechnung.setAbrechnungsArt(AbrechnungsArt.ENDABRECHNUNG);
            position.setNutzungsobjekt(nutzungsobjekt);
            abrechnung.addNutzungsobjekt(nutzungsobjekt);
            abrechnung.addPosition(position);
            abrechnungRepository.save(abrechnung);

            restTestClient.get()
                    .uri(NUTZUNGSOBJEKT_PATH, projektId)
                    .header(HttpHeaders.AUTHORIZATION, "Bearer SB_Mitte")
                    .exchange()
                    .expectStatus().isOk()
                    .expectBody(new ParameterizedTypeReference<List<NutzungsobjektResponseDTO>>() {
                    })
                    .value(nutzungsobjekte -> assertThat(nutzungsobjekte).isEmpty());
        }

        @Test
        void givenUnknownProjekt_thenReturnNotFound() {
            restTestClient.get()
                    .uri(NUTZUNGSOBJEKT_PATH, UUID.randomUUID())
                    .header(HttpHeaders.AUTHORIZATION, "Bearer SB_Mitte")
                    .exchange()
                    .expectStatus().isNotFound();
        }

        @Test
        void givenProjektInStadtbezirkOfAnotherRole_thenReturnForbidden() {
            restTestClient.get()
                    .uri(NUTZUNGSOBJEKT_PATH, projektId)
                    .header(HttpHeaders.AUTHORIZATION, "Bearer SB_Nord")
                    .exchange()
                    .expectStatus().isForbidden();
        }

    }

    @Nested
    class SaveAbrechnungMitUebernommenemNutzungsobjekt {

        private UUID nutzungsobjektId;
        private UUID ersteAbrechnungId;

        @BeforeEach
        void setUp() {
            final AbrechnungPositionEntity erstePosition = new AbrechnungPositionEntity();
            erstePosition.setBeginn(VON);
            erstePosition.setEnde(BIS);
            erstePosition.setLaenge(new BigDecimal("12.00"));
            erstePosition.setBreite(new BigDecimal("3.00"));
            erstePosition.setFlaeche(new BigDecimal("36.00"));

            final NutzungsobjektEntity nutzungsobjekt = new NutzungsobjektEntity();
            nutzungsobjekt.setAufschlag50prozent(true);
            nutzungsobjekt.setBemerkung("Aus der Erstabrechnung");
            nutzungsobjekt.addNutzung(Nutzung.BAUZAUN);

            final AdressdatenEmbeddable adressdaten = nutzungsobjekt.getAdressdaten();
            adressdaten.setArt(Adressart.ADRESSE);
            adressdaten.setAdresse("Marienplatz");
            adressdaten.setHausnummerVon("8");

            final AbrechnungEntity ersteAbrechnung = new AbrechnungEntity();
            ersteAbrechnung.setProjektId(projektId);
            ersteAbrechnung.setVersionsnummer(1);
            ersteAbrechnung.setGeschaeftspartnerId("1000000001");
            ersteAbrechnung.setZeitraumVon(VON);
            ersteAbrechnung.setZeitraumBis(BIS);
            ersteAbrechnung.setAbrechnungsArt(AbrechnungsArt.ENDABRECHNUNG);
            erstePosition.setNutzungsobjekt(nutzungsobjekt);
            ersteAbrechnung.addNutzungsobjekt(nutzungsobjekt);
            ersteAbrechnung.addPosition(erstePosition);

            final AbrechnungEntity gespeicherte = abrechnungRepository.save(ersteAbrechnung);
            ersteAbrechnungId = gespeicherte.getId();
            nutzungsobjektId = gespeicherte.getNutzungsobjekte().getFirst().getId();
        }

        @Test
        void givenUebernommenesNutzungsobjekt_thenShowEachAbrechnungOnlyItsOwnPositionen() {
            final AbrechnungNutzungsobjektRequestDTO nutzungsobjekt = new AbrechnungNutzungsobjektRequestDTO(nutzungsobjektId,
                    Adressart.ADRESSE, "Sendlinger Straße", "1", null, null, null, List.of(Nutzung.CONTAINER), null,
                    null, null, null, "Wird ignoriert", false,
                    List.of(new AbrechnungPositionRequestDTO(VON, BIS, new BigDecimal("15.00"), new BigDecimal("3.00"),
                            new BigDecimal("45.00"))),
                    List.of());
            final AbrechnungRequestDTO requestDTO = new AbrechnungRequestDTO("1000000002", false, null, null, VON, BIS,
                    AbrechnungsArt.ZWISCHENABRECHNUNG, List.of(nutzungsobjekt));

            final AbrechnungResponseDTO zweiteAbrechnung = restTestClient.post()
                    .uri(ABRECHNUNG_PATH, projektId)
                    .header(HttpHeaders.AUTHORIZATION, "Bearer SB_Mitte")
                    .body(requestDTO)
                    .accept(MediaType.APPLICATION_JSON)
                    .exchange()
                    .expectStatus().isCreated()
                    .expectBody(AbrechnungResponseDTO.class)
                    .value(dto -> {
                        assertThat(dto.nutzungsobjekte()).hasSize(1);
                        assertThat(dto.nutzungsobjekte().getFirst().id()).isEqualTo(nutzungsobjektId);
                        assertThat(dto.nutzungsobjekte().getFirst().adresse()).isEqualTo("Marienplatz");
                        assertThat(dto.nutzungsobjekte().getFirst().bemerkung()).isEqualTo("Aus der Erstabrechnung");
                        assertThat(dto.nutzungsobjekte().getFirst().aufschlag50prozent()).isTrue();
                        assertThat(dto.nutzungsobjekte().getFirst().positionen())
                                .extracting(AbrechnungPositionResponseDTO::flaeche)
                                .containsExactly(new BigDecimal("45.00"));
                    })
                    .returnResult()
                    .getResponseBody();

            assertThat(zweiteAbrechnung).isNotNull();

            restTestClient.get()
                    .uri(ABRECHNUNG_BY_ID_PATH, projektId, ersteAbrechnungId)
                    .header(HttpHeaders.AUTHORIZATION, "Bearer SB_Mitte")
                    .exchange()
                    .expectStatus().isOk()
                    .expectBody(AbrechnungResponseDTO.class)
                    .value(dto -> {
                        assertThat(dto.nutzungsobjekte()).hasSize(1);
                        assertThat(dto.nutzungsobjekte().getFirst().id()).isEqualTo(nutzungsobjektId);
                        assertThat(dto.nutzungsobjekte().getFirst().positionen())
                                .extracting(AbrechnungPositionResponseDTO::flaeche)
                                .containsExactly(new BigDecimal("36.00"));
                    });
        }

        @Test
        void givenUebernommenesNutzungsobjekt_thenStoreItOnlyOnce() {
            final AbrechnungNutzungsobjektRequestDTO nutzungsobjekt = new AbrechnungNutzungsobjektRequestDTO(nutzungsobjektId,
                    Adressart.ADRESSE, "Marienplatz", "8", null, null, null, List.of(Nutzung.BAUZAUN), null,
                    null, null, null, null, true,
                    List.of(new AbrechnungPositionRequestDTO(VON, BIS, new BigDecimal("15.00"), new BigDecimal("3.00"),
                            new BigDecimal("45.00"))),
                    List.of());
            final AbrechnungRequestDTO requestDTO = new AbrechnungRequestDTO("1000000002", false, null, null, VON, BIS,
                    AbrechnungsArt.ZWISCHENABRECHNUNG, List.of(nutzungsobjekt));

            restTestClient.post()
                    .uri(ABRECHNUNG_PATH, projektId)
                    .header(HttpHeaders.AUTHORIZATION, "Bearer SB_Mitte")
                    .body(requestDTO)
                    .accept(MediaType.APPLICATION_JSON)
                    .exchange()
                    .expectStatus().isCreated();

            restTestClient.get()
                    .uri(NUTZUNGSOBJEKT_PATH, projektId)
                    .header(HttpHeaders.AUTHORIZATION, "Bearer SB_Mitte")
                    .exchange()
                    .expectStatus().isOk()
                    .expectBody(new ParameterizedTypeReference<List<NutzungsobjektResponseDTO>>() {
                    })
                    .value(nutzungsobjekte -> assertThat(nutzungsobjekte)
                            .extracting(NutzungsobjektResponseDTO::id)
                            .containsExactly(nutzungsobjektId));
        }

        @Test
        void givenNutzungsobjektOfAnotherProjekt_thenReturnNotFound() {
            final ProjektEntity anderesProjekt = new ProjektEntity();
            anderesProjekt.setProjektnummer("2026-0002");
            anderesProjekt.setStadtbezirk(Stadtbezirk.BEZIRK_01_ALTSTADT_LEHEL);
            anderesProjekt.setAbrechnungBeginn(VON);
            anderesProjekt.setAbrechnungEnde(BIS);

            final ProjektAdresseEntity adresse = new ProjektAdresseEntity();
            adresse.setAnzahlMahnungen(0);
            adresse.setSondernutzungErlaubt(false);
            adresse.getAdressdaten().setArt(Adressart.ADRESSE);
            adresse.getAdressdaten().setAdresse("Sendlinger Straße");
            adresse.getAdressdaten().setHausnummerVon("1");
            anderesProjekt.addAdresse(adresse);

            final UUID anderesProjektId = projektRepository.save(anderesProjekt).getId();

            final AbrechnungNutzungsobjektRequestDTO nutzungsobjekt = new AbrechnungNutzungsobjektRequestDTO(nutzungsobjektId,
                    Adressart.ADRESSE, "Marienplatz", "8", null, null, null, List.of(Nutzung.BAUZAUN), null,
                    null, null, null, null, true,
                    List.of(new AbrechnungPositionRequestDTO(VON, BIS, new BigDecimal("15.00"), new BigDecimal("3.00"),
                            new BigDecimal("45.00"))),
                    List.of());
            final AbrechnungRequestDTO requestDTO = new AbrechnungRequestDTO("1000000002", false, null, null, VON, BIS,
                    AbrechnungsArt.ZWISCHENABRECHNUNG, List.of(nutzungsobjekt));

            restTestClient.post()
                    .uri(ABRECHNUNG_PATH, anderesProjektId)
                    .header(HttpHeaders.AUTHORIZATION, "Bearer SB_Mitte")
                    .body(requestDTO)
                    .accept(MediaType.APPLICATION_JSON)
                    .exchange()
                    .expectStatus().isNotFound();
        }

        @Test
        void givenNutzungsobjektOfAVorgaenger_thenTakeItOver() {
            final ProjektEntity nachfolgerProjekt = new ProjektEntity();
            nachfolgerProjekt.setProjektnummer("2026-0002");
            nachfolgerProjekt.setStadtbezirk(Stadtbezirk.BEZIRK_01_ALTSTADT_LEHEL);
            nachfolgerProjekt.setAbrechnungBeginn(VON);
            nachfolgerProjekt.setAbrechnungEnde(BIS);
            nachfolgerProjekt.setVorgaengerProjektId(projektId);

            final ProjektAdresseEntity adresse = new ProjektAdresseEntity();
            adresse.setAnzahlMahnungen(0);
            adresse.setSondernutzungErlaubt(false);
            adresse.getAdressdaten().setArt(Adressart.ADRESSE);
            adresse.getAdressdaten().setAdresse("Sendlinger Straße");
            adresse.getAdressdaten().setHausnummerVon("1");
            nachfolgerProjekt.addAdresse(adresse);

            final UUID nachfolgerProjektId = projektRepository.save(nachfolgerProjekt).getId();

            final AbrechnungNutzungsobjektRequestDTO nutzungsobjekt = new AbrechnungNutzungsobjektRequestDTO(nutzungsobjektId,
                    Adressart.ADRESSE, "Marienplatz", "8", null, null, null, List.of(Nutzung.BAUZAUN), null,
                    null, null, null, null, true,
                    List.of(new AbrechnungPositionRequestDTO(LocalDate.of(2026, 4, 1), LocalDate.of(2026, 6, 30),
                            new BigDecimal("15.00"), new BigDecimal("3.00"), new BigDecimal("45.00"))),
                    List.of());
            final AbrechnungRequestDTO requestDTO = new AbrechnungRequestDTO("1000000002", false, null, null,
                    LocalDate.of(2026, 4, 1), LocalDate.of(2026, 6, 30), AbrechnungsArt.ZWISCHENABRECHNUNG, List.of(nutzungsobjekt));

            restTestClient.post()
                    .uri(ABRECHNUNG_PATH, nachfolgerProjektId)
                    .header(HttpHeaders.AUTHORIZATION, "Bearer SB_Mitte")
                    .body(requestDTO)
                    .accept(MediaType.APPLICATION_JSON)
                    .exchange()
                    .expectStatus().isCreated();

            restTestClient.get()
                    .uri(NUTZUNGSOBJEKT_PATH, nachfolgerProjektId)
                    .header(HttpHeaders.AUTHORIZATION, "Bearer SB_Mitte")
                    .exchange()
                    .expectStatus().isOk()
                    .expectBody(new ParameterizedTypeReference<List<NutzungsobjektResponseDTO>>() {
                    })
                    .value(nutzungsobjekte -> assertThat(nutzungsobjekte)
                            .extracting(NutzungsobjektResponseDTO::id, NutzungsobjektResponseDTO::projektnummer)
                            .containsExactly(tuple(nutzungsobjektId, null)));
        }

        @Test
        void givenNutzungsobjektOfANachfolger_thenReturnNotFound() {
            final ProjektEntity vorgaengerProjekt = new ProjektEntity();
            vorgaengerProjekt.setProjektnummer("2026-0000");
            vorgaengerProjekt.setStadtbezirk(Stadtbezirk.BEZIRK_01_ALTSTADT_LEHEL);
            vorgaengerProjekt.setAbrechnungBeginn(VON);
            vorgaengerProjekt.setAbrechnungEnde(BIS);

            final ProjektAdresseEntity adresse = new ProjektAdresseEntity();
            adresse.setAnzahlMahnungen(0);
            adresse.setSondernutzungErlaubt(false);
            adresse.getAdressdaten().setArt(Adressart.ADRESSE);
            adresse.getAdressdaten().setAdresse("Sendlinger Straße");
            adresse.getAdressdaten().setHausnummerVon("1");
            vorgaengerProjekt.addAdresse(adresse);

            final UUID vorgaengerProjektId = projektRepository.save(vorgaengerProjekt).getId();
            transactionTemplate.executeWithoutResult(status -> projektRepository.findById(projektId).orElseThrow()
                    .setVorgaengerProjektId(vorgaengerProjektId));

            final AbrechnungNutzungsobjektRequestDTO nutzungsobjekt = new AbrechnungNutzungsobjektRequestDTO(nutzungsobjektId,
                    Adressart.ADRESSE, "Marienplatz", "8", null, null, null, List.of(Nutzung.BAUZAUN), null,
                    null, null, null, null, true,
                    List.of(new AbrechnungPositionRequestDTO(VON, BIS, new BigDecimal("15.00"), new BigDecimal("3.00"),
                            new BigDecimal("45.00"))),
                    List.of());
            final AbrechnungRequestDTO requestDTO = new AbrechnungRequestDTO("1000000002", false, null, null, VON, BIS,
                    AbrechnungsArt.ZWISCHENABRECHNUNG, List.of(nutzungsobjekt));

            restTestClient.post()
                    .uri(ABRECHNUNG_PATH, vorgaengerProjektId)
                    .header(HttpHeaders.AUTHORIZATION, "Bearer SB_Mitte")
                    .body(requestDTO)
                    .accept(MediaType.APPLICATION_JSON)
                    .exchange()
                    .expectStatus().isNotFound();
        }

        @Test
        void givenTheSameNutzungsobjektTwice_thenRefuseToCreateTheAbrechnung() {
            final AbrechnungNutzungsobjektRequestDTO erstesNutzungsobjekt = new AbrechnungNutzungsobjektRequestDTO(nutzungsobjektId,
                    Adressart.ADRESSE, "Marienplatz", "8", null, null, null, List.of(Nutzung.BAUZAUN), null,
                    null, null, null, null, true,
                    List.of(new AbrechnungPositionRequestDTO(VON, BIS, new BigDecimal("15.00"), new BigDecimal("3.00"),
                            new BigDecimal("45.00"))),
                    List.of());
            final AbrechnungNutzungsobjektRequestDTO zweitesNutzungsobjekt = new AbrechnungNutzungsobjektRequestDTO(nutzungsobjektId,
                    Adressart.ADRESSE, "Marienplatz", "8", null, null, null, List.of(Nutzung.BAUZAUN), null,
                    null, null, null, null, true,
                    List.of(new AbrechnungPositionRequestDTO(VON, BIS, new BigDecimal("12.00"), new BigDecimal("3.00"),
                            new BigDecimal("36.00"))),
                    List.of());
            final AbrechnungRequestDTO requestDTO = new AbrechnungRequestDTO("1000000002", false, null, null, VON, BIS,
                    AbrechnungsArt.ZWISCHENABRECHNUNG, List.of(erstesNutzungsobjekt, zweitesNutzungsobjekt));

            restTestClient.post()
                    .uri(ABRECHNUNG_PATH, projektId)
                    .header(HttpHeaders.AUTHORIZATION, "Bearer SB_Mitte")
                    .body(requestDTO)
                    .accept(MediaType.APPLICATION_JSON)
                    .exchange()
                    .expectStatus().is5xxServerError();

            restTestClient.get()
                    .uri(NUTZUNGSOBJEKT_PATH, projektId)
                    .header(HttpHeaders.AUTHORIZATION, "Bearer SB_Mitte")
                    .exchange()
                    .expectStatus().isOk()
                    .expectBody(new ParameterizedTypeReference<List<NutzungsobjektResponseDTO>>() {
                    })
                    .value(nutzungsobjekte -> assertThat(nutzungsobjekte)
                            .extracting(NutzungsobjektResponseDTO::id)
                            .containsExactly(nutzungsobjektId));
        }

    }

    @Nested
    class AbrechnungImNachfolger {

        private UUID vorgaengerProjektId;

        @BeforeEach
        void setUp() {
            final ProjektAdresseEntity adresse = new ProjektAdresseEntity();
            adresse.setAnzahlMahnungen(0);
            adresse.setSondernutzungErlaubt(false);
            adresse.getAdressdaten().setArt(Adressart.ADRESSE);
            adresse.getAdressdaten().setAdresse("Marienplatz");
            adresse.getAdressdaten().setHausnummerVon("8");

            final ProjektEntity vorgaengerProjekt = new ProjektEntity();
            vorgaengerProjekt.setProjektnummer("2026-0000");
            vorgaengerProjekt.setStadtbezirk(Stadtbezirk.BEZIRK_01_ALTSTADT_LEHEL);
            vorgaengerProjekt.setAbrechnungBeginn(VON);
            vorgaengerProjekt.setAbrechnungEnde(BIS);
            vorgaengerProjekt.addAdresse(adresse);

            vorgaengerProjektId = projektRepository.save(vorgaengerProjekt).getId();
            transactionTemplate.executeWithoutResult(status -> projektRepository.findById(projektId).orElseThrow()
                    .setVorgaengerProjektId(vorgaengerProjektId));
        }

        @Test
        void givenFirstLinkedProjekt_thenAllowAnyDay() {
            restTestClient.get()
                    .uri(ABRECHNUNGSANSCHLUSS_PATH, vorgaengerProjektId)
                    .header(HttpHeaders.AUTHORIZATION, "Bearer SB_Mitte")
                    .exchange()
                    .expectStatus().isOk()
                    .expectBody(AbrechnungsanschlussResponseDTO.class)
                    .value(dto -> {
                        assertThat(dto.anlegenMoeglich()).isTrue();
                        assertThat(dto.zeitraumVon()).isNull();
                    });
        }

        @Test
        void givenVorgaengerWithSeveralAbrechnungen_thenStartTheDayAfterTheLatestZeitraumBis() {
            final AbrechnungPositionEntity spaetePosition = new AbrechnungPositionEntity();
            spaetePosition.setBeginn(LocalDate.of(2026, 4, 1));
            spaetePosition.setEnde(LocalDate.of(2026, 6, 30));
            spaetePosition.setLaenge(new BigDecimal("12.00"));
            spaetePosition.setBreite(new BigDecimal("3.00"));
            spaetePosition.setFlaeche(new BigDecimal("36.00"));

            final NutzungsobjektEntity spaetesNutzungsobjekt = new NutzungsobjektEntity();
            spaetesNutzungsobjekt.setAufschlag50prozent(false);
            spaetesNutzungsobjekt.getAdressdaten().setArt(Adressart.ADRESSE);
            spaetesNutzungsobjekt.getAdressdaten().setAdresse("Marienplatz");
            spaetesNutzungsobjekt.getAdressdaten().setHausnummerVon("8");
            spaetesNutzungsobjekt.addNutzung(Nutzung.BAUZAUN);

            final AbrechnungEntity spaeteAbrechnung = new AbrechnungEntity();
            spaeteAbrechnung.setProjektId(vorgaengerProjektId);
            spaeteAbrechnung.setVersionsnummer(1);
            spaeteAbrechnung.setGeschaeftspartnerId("1000000001");
            spaeteAbrechnung.setZeitraumVon(LocalDate.of(2026, 4, 1));
            spaeteAbrechnung.setZeitraumBis(LocalDate.of(2026, 6, 30));
            spaeteAbrechnung.setAbrechnungsArt(AbrechnungsArt.ENDABRECHNUNG);
            spaetePosition.setNutzungsobjekt(spaetesNutzungsobjekt);
            spaeteAbrechnung.addNutzungsobjekt(spaetesNutzungsobjekt);
            spaeteAbrechnung.addPosition(spaetePosition);
            abrechnungRepository.save(spaeteAbrechnung);

            final AbrechnungPositionEntity fruehePosition = new AbrechnungPositionEntity();
            fruehePosition.setBeginn(VON);
            fruehePosition.setEnde(BIS);
            fruehePosition.setLaenge(new BigDecimal("12.00"));
            fruehePosition.setBreite(new BigDecimal("3.00"));
            fruehePosition.setFlaeche(new BigDecimal("36.00"));

            final NutzungsobjektEntity fruehesNutzungsobjekt = new NutzungsobjektEntity();
            fruehesNutzungsobjekt.setAufschlag50prozent(false);
            fruehesNutzungsobjekt.getAdressdaten().setArt(Adressart.ADRESSE);
            fruehesNutzungsobjekt.getAdressdaten().setAdresse("Marienplatz");
            fruehesNutzungsobjekt.getAdressdaten().setHausnummerVon("8");
            fruehesNutzungsobjekt.addNutzung(Nutzung.BAUZAUN);

            final AbrechnungEntity frueheAbrechnung = new AbrechnungEntity();
            frueheAbrechnung.setProjektId(vorgaengerProjektId);
            frueheAbrechnung.setVersionsnummer(1);
            frueheAbrechnung.setGeschaeftspartnerId("1000000001");
            frueheAbrechnung.setZeitraumVon(VON);
            frueheAbrechnung.setZeitraumBis(BIS);
            frueheAbrechnung.setAbrechnungsArt(AbrechnungsArt.ZWISCHENABRECHNUNG);
            fruehePosition.setNutzungsobjekt(fruehesNutzungsobjekt);
            frueheAbrechnung.addNutzungsobjekt(fruehesNutzungsobjekt);
            frueheAbrechnung.addPosition(fruehePosition);
            abrechnungRepository.save(frueheAbrechnung);

            restTestClient.get()
                    .uri(ABRECHNUNGSANSCHLUSS_PATH, projektId)
                    .header(HttpHeaders.AUTHORIZATION, "Bearer SB_Mitte")
                    .exchange()
                    .expectStatus().isOk()
                    .expectBody(AbrechnungsanschlussResponseDTO.class)
                    .value(dto -> {
                        assertThat(dto.anlegenMoeglich()).isTrue();
                        assertThat(dto.zeitraumVon()).isEqualTo(LocalDate.of(2026, 7, 1));
                    });
        }

        @Test
        void givenOlderVersionEndingLater_thenCountOnlyTheNewestVersion() {
            final AbrechnungPositionEntity erstePosition = new AbrechnungPositionEntity();
            erstePosition.setBeginn(VON);
            erstePosition.setEnde(LocalDate.of(2026, 9, 30));
            erstePosition.setLaenge(new BigDecimal("12.00"));
            erstePosition.setBreite(new BigDecimal("3.00"));
            erstePosition.setFlaeche(new BigDecimal("36.00"));

            final NutzungsobjektEntity erstesNutzungsobjekt = new NutzungsobjektEntity();
            erstesNutzungsobjekt.setAufschlag50prozent(false);
            erstesNutzungsobjekt.getAdressdaten().setArt(Adressart.ADRESSE);
            erstesNutzungsobjekt.getAdressdaten().setAdresse("Marienplatz");
            erstesNutzungsobjekt.getAdressdaten().setHausnummerVon("8");
            erstesNutzungsobjekt.addNutzung(Nutzung.BAUZAUN);

            final AbrechnungEntity ersteVersion = new AbrechnungEntity();
            ersteVersion.setProjektId(vorgaengerProjektId);
            ersteVersion.setVersionsnummer(1);
            ersteVersion.setGeschaeftspartnerId("1000000001");
            ersteVersion.setZeitraumVon(VON);
            ersteVersion.setZeitraumBis(LocalDate.of(2026, 9, 30));
            ersteVersion.setAbrechnungsArt(AbrechnungsArt.ENDABRECHNUNG);
            erstePosition.setNutzungsobjekt(erstesNutzungsobjekt);
            ersteVersion.addNutzungsobjekt(erstesNutzungsobjekt);
            ersteVersion.addPosition(erstePosition);
            final UUID ersteVersionId = abrechnungRepository.save(ersteVersion).getId();

            final AbrechnungPositionEntity zweitePosition = new AbrechnungPositionEntity();
            zweitePosition.setBeginn(VON);
            zweitePosition.setEnde(LocalDate.of(2026, 6, 30));
            zweitePosition.setLaenge(new BigDecimal("12.00"));
            zweitePosition.setBreite(new BigDecimal("3.00"));
            zweitePosition.setFlaeche(new BigDecimal("36.00"));

            final NutzungsobjektEntity zweitesNutzungsobjekt = new NutzungsobjektEntity();
            zweitesNutzungsobjekt.setAufschlag50prozent(false);
            zweitesNutzungsobjekt.getAdressdaten().setArt(Adressart.ADRESSE);
            zweitesNutzungsobjekt.getAdressdaten().setAdresse("Marienplatz");
            zweitesNutzungsobjekt.getAdressdaten().setHausnummerVon("8");
            zweitesNutzungsobjekt.addNutzung(Nutzung.BAUZAUN);

            final AbrechnungEntity zweiteVersion = new AbrechnungEntity();
            zweiteVersion.setProjektId(vorgaengerProjektId);
            zweiteVersion.setVersionsnummer(2);
            zweiteVersion.setVorgaengerAbrechnungId(ersteVersionId);
            zweiteVersion.setGeschaeftspartnerId("1000000001");
            zweiteVersion.setZeitraumVon(VON);
            zweiteVersion.setZeitraumBis(LocalDate.of(2026, 6, 30));
            zweiteVersion.setAbrechnungsArt(AbrechnungsArt.ENDABRECHNUNG);
            zweitePosition.setNutzungsobjekt(zweitesNutzungsobjekt);
            zweiteVersion.addNutzungsobjekt(zweitesNutzungsobjekt);
            zweiteVersion.addPosition(zweitePosition);
            abrechnungRepository.save(zweiteVersion);

            restTestClient.get()
                    .uri(ABRECHNUNGSANSCHLUSS_PATH, projektId)
                    .header(HttpHeaders.AUTHORIZATION, "Bearer SB_Mitte")
                    .exchange()
                    .expectStatus().isOk()
                    .expectBody(AbrechnungsanschlussResponseDTO.class)
                    .value(dto -> {
                        assertThat(dto.anlegenMoeglich()).isTrue();
                        assertThat(dto.zeitraumVon()).isEqualTo(LocalDate.of(2026, 7, 1));
                    });
        }

        @Test
        void givenVorgaengerWithoutAbrechnung_thenRefuseTheFirstAbrechnung() {
            restTestClient.get()
                    .uri(ABRECHNUNGSANSCHLUSS_PATH, projektId)
                    .header(HttpHeaders.AUTHORIZATION, "Bearer SB_Mitte")
                    .exchange()
                    .expectStatus().isOk()
                    .expectBody(AbrechnungsanschlussResponseDTO.class)
                    .value(dto -> {
                        assertThat(dto.anlegenMoeglich()).isFalse();
                        assertThat(dto.zeitraumVon()).isNull();
                    });
        }

        @Test
        void givenNachfolgerWithOwnAbrechnung_thenAllowAnyDay() {
            final AbrechnungPositionEntity eigenePosition = new AbrechnungPositionEntity();
            eigenePosition.setBeginn(VON);
            eigenePosition.setEnde(BIS);
            eigenePosition.setLaenge(new BigDecimal("12.00"));
            eigenePosition.setBreite(new BigDecimal("3.00"));
            eigenePosition.setFlaeche(new BigDecimal("36.00"));

            final NutzungsobjektEntity eigenesNutzungsobjekt = new NutzungsobjektEntity();
            eigenesNutzungsobjekt.setAufschlag50prozent(false);
            eigenesNutzungsobjekt.getAdressdaten().setArt(Adressart.ADRESSE);
            eigenesNutzungsobjekt.getAdressdaten().setAdresse("Marienplatz");
            eigenesNutzungsobjekt.getAdressdaten().setHausnummerVon("8");
            eigenesNutzungsobjekt.addNutzung(Nutzung.BAUZAUN);

            final AbrechnungEntity eigeneAbrechnung = new AbrechnungEntity();
            eigeneAbrechnung.setProjektId(projektId);
            eigeneAbrechnung.setVersionsnummer(1);
            eigeneAbrechnung.setGeschaeftspartnerId("1000000001");
            eigeneAbrechnung.setZeitraumVon(VON);
            eigeneAbrechnung.setZeitraumBis(BIS);
            eigeneAbrechnung.setAbrechnungsArt(AbrechnungsArt.ZWISCHENABRECHNUNG);
            eigenePosition.setNutzungsobjekt(eigenesNutzungsobjekt);
            eigeneAbrechnung.addNutzungsobjekt(eigenesNutzungsobjekt);
            eigeneAbrechnung.addPosition(eigenePosition);
            abrechnungRepository.save(eigeneAbrechnung);

            restTestClient.get()
                    .uri(ABRECHNUNGSANSCHLUSS_PATH, projektId)
                    .header(HttpHeaders.AUTHORIZATION, "Bearer SB_Mitte")
                    .exchange()
                    .expectStatus().isOk()
                    .expectBody(AbrechnungsanschlussResponseDTO.class)
                    .value(dto -> {
                        assertThat(dto.anlegenMoeglich()).isTrue();
                        assertThat(dto.zeitraumVon()).isNull();
                    });
        }

        @Test
        void givenUnknownProjekt_thenReturnNotFound() {
            restTestClient.get()
                    .uri(ABRECHNUNGSANSCHLUSS_PATH, UUID.randomUUID())
                    .header(HttpHeaders.AUTHORIZATION, "Bearer SB_Mitte")
                    .exchange()
                    .expectStatus().isNotFound();
        }

        @Test
        void givenFirstAbrechnungStartingTheDayAfterTheVorgaenger_thenAbrechnungIsSaved() {
            final AbrechnungPositionEntity vorgaengerPosition = new AbrechnungPositionEntity();
            vorgaengerPosition.setBeginn(VON);
            vorgaengerPosition.setEnde(BIS);
            vorgaengerPosition.setLaenge(new BigDecimal("12.00"));
            vorgaengerPosition.setBreite(new BigDecimal("3.00"));
            vorgaengerPosition.setFlaeche(new BigDecimal("36.00"));

            final NutzungsobjektEntity vorgaengerNutzungsobjekt = new NutzungsobjektEntity();
            vorgaengerNutzungsobjekt.setAufschlag50prozent(false);
            vorgaengerNutzungsobjekt.getAdressdaten().setArt(Adressart.ADRESSE);
            vorgaengerNutzungsobjekt.getAdressdaten().setAdresse("Marienplatz");
            vorgaengerNutzungsobjekt.getAdressdaten().setHausnummerVon("8");
            vorgaengerNutzungsobjekt.addNutzung(Nutzung.BAUZAUN);

            final AbrechnungEntity vorgaengerAbrechnung = new AbrechnungEntity();
            vorgaengerAbrechnung.setProjektId(vorgaengerProjektId);
            vorgaengerAbrechnung.setVersionsnummer(1);
            vorgaengerAbrechnung.setGeschaeftspartnerId("1000000001");
            vorgaengerAbrechnung.setZeitraumVon(VON);
            vorgaengerAbrechnung.setZeitraumBis(BIS);
            vorgaengerAbrechnung.setAbrechnungsArt(AbrechnungsArt.ENDABRECHNUNG);
            vorgaengerPosition.setNutzungsobjekt(vorgaengerNutzungsobjekt);
            vorgaengerAbrechnung.addNutzungsobjekt(vorgaengerNutzungsobjekt);
            vorgaengerAbrechnung.addPosition(vorgaengerPosition);
            abrechnungRepository.save(vorgaengerAbrechnung);

            final AbrechnungNutzungsobjektRequestDTO nutzungsobjekt = new AbrechnungNutzungsobjektRequestDTO(null,
                    Adressart.ADRESSE, "Marienplatz", "8", null, null, null, List.of(Nutzung.BAUZAUN), null,
                    null, null, null, null, false,
                    List.of(new AbrechnungPositionRequestDTO(LocalDate.of(2026, 4, 1), LocalDate.of(2026, 6, 30),
                            new BigDecimal("12.00"), new BigDecimal("3.00"), new BigDecimal("36.00"))),
                    List.of());
            final AbrechnungRequestDTO requestDTO = new AbrechnungRequestDTO("1000000001", false, null, null,
                    LocalDate.of(2026, 4, 1), LocalDate.of(2026, 6, 30), AbrechnungsArt.ENDABRECHNUNG, List.of(nutzungsobjekt));

            restTestClient.post()
                    .uri(ABRECHNUNG_PATH, projektId)
                    .header(HttpHeaders.AUTHORIZATION, "Bearer SB_Mitte")
                    .body(requestDTO)
                    .accept(MediaType.APPLICATION_JSON)
                    .exchange()
                    .expectStatus().isCreated()
                    .expectBody(AbrechnungResponseDTO.class)
                    .value(dto -> {
                        assertThat(dto.projektId()).isEqualTo(projektId);
                        assertThat(dto.zeitraumVon()).isEqualTo(LocalDate.of(2026, 4, 1));
                    });
        }

        @Test
        void givenFirstAbrechnungStartingOnAnotherDay_thenReturnBadRequest() {
            final AbrechnungPositionEntity vorgaengerPosition = new AbrechnungPositionEntity();
            vorgaengerPosition.setBeginn(VON);
            vorgaengerPosition.setEnde(BIS);
            vorgaengerPosition.setLaenge(new BigDecimal("12.00"));
            vorgaengerPosition.setBreite(new BigDecimal("3.00"));
            vorgaengerPosition.setFlaeche(new BigDecimal("36.00"));

            final NutzungsobjektEntity vorgaengerNutzungsobjekt = new NutzungsobjektEntity();
            vorgaengerNutzungsobjekt.setAufschlag50prozent(false);
            vorgaengerNutzungsobjekt.getAdressdaten().setArt(Adressart.ADRESSE);
            vorgaengerNutzungsobjekt.getAdressdaten().setAdresse("Marienplatz");
            vorgaengerNutzungsobjekt.getAdressdaten().setHausnummerVon("8");
            vorgaengerNutzungsobjekt.addNutzung(Nutzung.BAUZAUN);

            final AbrechnungEntity vorgaengerAbrechnung = new AbrechnungEntity();
            vorgaengerAbrechnung.setProjektId(vorgaengerProjektId);
            vorgaengerAbrechnung.setVersionsnummer(1);
            vorgaengerAbrechnung.setGeschaeftspartnerId("1000000001");
            vorgaengerAbrechnung.setZeitraumVon(VON);
            vorgaengerAbrechnung.setZeitraumBis(BIS);
            vorgaengerAbrechnung.setAbrechnungsArt(AbrechnungsArt.ENDABRECHNUNG);
            vorgaengerPosition.setNutzungsobjekt(vorgaengerNutzungsobjekt);
            vorgaengerAbrechnung.addNutzungsobjekt(vorgaengerNutzungsobjekt);
            vorgaengerAbrechnung.addPosition(vorgaengerPosition);
            abrechnungRepository.save(vorgaengerAbrechnung);

            final AbrechnungNutzungsobjektRequestDTO nutzungsobjekt = new AbrechnungNutzungsobjektRequestDTO(null,
                    Adressart.ADRESSE, "Marienplatz", "8", null, null, null, List.of(Nutzung.BAUZAUN), null,
                    null, null, null, null, false,
                    List.of(new AbrechnungPositionRequestDTO(LocalDate.of(2026, 4, 2), LocalDate.of(2026, 6, 30),
                            new BigDecimal("12.00"), new BigDecimal("3.00"), new BigDecimal("36.00"))),
                    List.of());
            final AbrechnungRequestDTO requestDTO = new AbrechnungRequestDTO("1000000001", false, null, null,
                    LocalDate.of(2026, 4, 2), LocalDate.of(2026, 6, 30), AbrechnungsArt.ENDABRECHNUNG, List.of(nutzungsobjekt));

            restTestClient.post()
                    .uri(ABRECHNUNG_PATH, projektId)
                    .header(HttpHeaders.AUTHORIZATION, "Bearer SB_Mitte")
                    .body(requestDTO)
                    .accept(MediaType.APPLICATION_JSON)
                    .exchange()
                    .expectStatus().isBadRequest();

            assertThat(abrechnungRepository.count()).isEqualTo(1);
        }

        @Test
        void givenVorgaengerWithoutAbrechnung_thenReturnConflict() {
            final AbrechnungNutzungsobjektRequestDTO nutzungsobjekt = new AbrechnungNutzungsobjektRequestDTO(null,
                    Adressart.ADRESSE, "Marienplatz", "8", null, null, null, List.of(Nutzung.BAUZAUN), null,
                    null, null, null, null, false,
                    List.of(new AbrechnungPositionRequestDTO(VON, BIS, new BigDecimal("12.00"), new BigDecimal("3.00"),
                            new BigDecimal("36.00"))),
                    List.of());
            final AbrechnungRequestDTO requestDTO = new AbrechnungRequestDTO("1000000001", false, null, null, VON, BIS,
                    AbrechnungsArt.ENDABRECHNUNG, List.of(nutzungsobjekt));

            restTestClient.post()
                    .uri(ABRECHNUNG_PATH, projektId)
                    .header(HttpHeaders.AUTHORIZATION, "Bearer SB_Mitte")
                    .body(requestDTO)
                    .accept(MediaType.APPLICATION_JSON)
                    .exchange()
                    .expectStatus().isEqualTo(HttpStatus.CONFLICT);

            assertThat(abrechnungRepository.count()).isZero();
        }

    }

}
