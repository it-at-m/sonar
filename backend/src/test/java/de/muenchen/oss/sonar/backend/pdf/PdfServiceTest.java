package de.muenchen.oss.sonar.backend.pdf;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import de.muenchen.oss.refarch.integration.cosys.application.port.out.GenerateDocumentOutPort;
import de.muenchen.oss.refarch.integration.cosys.domain.exception.DocumentGenerationException;
import de.muenchen.oss.refarch.integration.cosys.domain.model.GenerateDocument;
import de.muenchen.oss.refarch.integration.s3.application.port.out.S3OutPort;
import de.muenchen.oss.refarch.integration.s3.domain.exception.S3Exception;
import de.muenchen.oss.refarch.integration.s3.domain.model.FileReference;
import de.muenchen.oss.sonar.backend.abrechnung.AbrechnungsArt;
import de.muenchen.oss.sonar.backend.abrechnung.domain.Abrechnung;
import de.muenchen.oss.sonar.backend.berechnung.domain.Berechnungsergebnis;
import de.muenchen.oss.sonar.backend.common.BadGatewayException;
import de.muenchen.oss.sonar.backend.common.ForbiddenException;
import de.muenchen.oss.sonar.backend.common.NotFoundException;
import de.muenchen.oss.sonar.backend.configuration.CosysProperties;
import de.muenchen.oss.sonar.backend.configuration.S3Properties;
import de.muenchen.oss.sonar.backend.projekt.ProjektZugriffService;
import java.io.ByteArrayInputStream;
import java.io.InputStream;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import reactor.core.publisher.Mono;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

@ExtendWith(MockitoExtension.class)
class PdfServiceTest {

    private static final UUID PROJEKT_ID = UUID.randomUUID();
    private static final UUID ABRECHNUNG_ID = UUID.randomUUID();

    private static final LocalDate VON = LocalDate.of(2026, 1, 5);
    private static final LocalDate BIS = LocalDate.of(2026, 1, 25);

    @Mock
    private GenerateDocumentOutPort generateDocumentOutPort;

    @Mock
    private S3OutPort s3OutPort;

    @Mock
    private ProjektZugriffService projektZugriffService;

    private PdfService unitUnderTest;

    @BeforeEach
    void setUp() {
        final CosysProperties cosysProperties = new CosysProperties();
        cosysProperties.setClient("9001");
        cosysProperties.setRole("SACHBEARBEITUNG");
        cosysProperties.setBerechnungTemplateGuid("berechnung-template");
        final S3Properties s3Properties = new S3Properties();
        s3Properties.setBucket("sonar");
        unitUnderTest = new PdfService(generateDocumentOutPort, s3OutPort, JsonMapper.builder().build(),
                cosysProperties, s3Properties, projektZugriffService);
    }

    @Nested
    class CreateAndStoreBerechnungPdf {

        @Test
        void givenAbrechnungAndErgebnis_thenSendBothToCosys() throws Exception {
            final Abrechnung abrechnung = new Abrechnung(ABRECHNUNG_ID, PROJEKT_ID, 1, null, "1000000001", false, null, null,
                    VON, BIS, AbrechnungsArt.ENDABRECHNUNG, null, false, List.of());
            final Berechnungsergebnis ergebnis = new Berechnungsergebnis(1, VON, BIS, "Zusammenfassung", "Berechnungslog",
                    new BigDecimal("162.00"), BigDecimal.ZERO, new BigDecimal("42.00"), new BigDecimal("204.00"), new BigDecimal("204.00"),
                    List.of(), List.of());
            when(generateDocumentOutPort.generateCosysDocument(any()))
                    .thenReturn(Mono.just(new ByteArrayInputStream("%PDF-1.4".getBytes(StandardCharsets.US_ASCII))));

            unitUnderTest.createAndStoreBerechnungPdf(abrechnung, ergebnis);

            final ArgumentCaptor<GenerateDocument> documentCaptor = ArgumentCaptor.forClass(GenerateDocument.class);
            verify(generateDocumentOutPort).generateCosysDocument(documentCaptor.capture());
            final GenerateDocument document = documentCaptor.getValue();
            assertThat(document.client()).isEqualTo("9001");
            assertThat(document.role()).isEqualTo("SACHBEARBEITUNG");
            assertThat(document.guid()).isEqualTo("berechnung-template");
            final JsonNode variables = document.variables();
            assertThat(variables.get("abrechnung").get("id").asString()).isEqualTo(ABRECHNUNG_ID.toString());
            assertThat(variables.get("abrechnung").get("geschaeftspartnerId").asString()).isEqualTo("1000000001");
            assertThat(variables.get("berechnung").get("gebuehrGesamt").decimalValue()).isEqualByComparingTo("204");
            assertThat(variables.get("berechnung").get("abrechnungszeitraumBis").asString()).isEqualTo("2026-01-25");
        }

        @Test
        void givenPdfFromCosys_thenStoreItUnderTheVersionInTheBucket() throws Exception {
            final Abrechnung abrechnung = new Abrechnung(ABRECHNUNG_ID, PROJEKT_ID, 2, UUID.randomUUID(), "1000000001", false, null, null,
                    VON, BIS, AbrechnungsArt.ENDABRECHNUNG, null, false, List.of());
            final Berechnungsergebnis ergebnis = new Berechnungsergebnis(1, VON, BIS, "Zusammenfassung", "Berechnungslog",
                    new BigDecimal("162.00"), BigDecimal.ZERO, new BigDecimal("42.00"), new BigDecimal("204.00"), new BigDecimal("204.00"),
                    List.of(), List.of());
            final byte[] pdf = "%PDF-1.4 Berechnung".getBytes(StandardCharsets.US_ASCII);
            when(generateDocumentOutPort.generateCosysDocument(any())).thenReturn(Mono.just(new ByteArrayInputStream(pdf)));

            unitUnderTest.createAndStoreBerechnungPdf(abrechnung, ergebnis);

            final ArgumentCaptor<FileReference> referenceCaptor = ArgumentCaptor.forClass(FileReference.class);
            final ArgumentCaptor<InputStream> contentCaptor = ArgumentCaptor.forClass(InputStream.class);
            final ArgumentCaptor<Long> lengthCaptor = ArgumentCaptor.forClass(Long.class);
            verify(s3OutPort).saveFile(referenceCaptor.capture(), contentCaptor.capture(), lengthCaptor.capture());
            assertThat(referenceCaptor.getValue())
                    .isEqualTo(new FileReference("sonar", "projekt/" + PROJEKT_ID + "/abrechnung/" + ABRECHNUNG_ID + ".pdf"));
            assertThat(contentCaptor.getValue()).hasBinaryContent(pdf);
            assertThat(lengthCaptor.getValue()).isEqualTo(pdf.length);
        }

        @Test
        void givenCosysFails_thenThrowBadGatewayWithoutStoringAnything() throws Exception {
            final Abrechnung abrechnung = new Abrechnung(ABRECHNUNG_ID, PROJEKT_ID, 1, null, "1000000001", false, null, null,
                    VON, BIS, AbrechnungsArt.ENDABRECHNUNG, null, false, List.of());
            final Berechnungsergebnis ergebnis = new Berechnungsergebnis(1, VON, BIS, "Zusammenfassung", "Berechnungslog",
                    new BigDecimal("162.00"), BigDecimal.ZERO, new BigDecimal("42.00"), new BigDecimal("204.00"), new BigDecimal("204.00"),
                    List.of(), List.of());
            final DocumentGenerationException cosysFailure = new DocumentGenerationException("COSYS is down");
            when(generateDocumentOutPort.generateCosysDocument(any())).thenReturn(Mono.error(cosysFailure));

            assertThatThrownBy(() -> unitUnderTest.createAndStoreBerechnungPdf(abrechnung, ergebnis))
                    .isInstanceOfSatisfying(BadGatewayException.class,
                            exception -> assertThat(exception.getStatusCode()).isEqualTo(HttpStatus.BAD_GATEWAY))
                    .hasMessageContaining(ABRECHNUNG_ID.toString())
                    .hasCause(cosysFailure);
            verifyNoInteractions(s3OutPort);
        }

        @Test
        void givenCosysAnswersWithoutPdf_thenThrowBadGatewayWithoutStoringAnything() throws Exception {
            final Abrechnung abrechnung = new Abrechnung(ABRECHNUNG_ID, PROJEKT_ID, 1, null, "1000000001", false, null, null,
                    VON, BIS, AbrechnungsArt.ENDABRECHNUNG, null, false, List.of());
            final Berechnungsergebnis ergebnis = new Berechnungsergebnis(1, VON, BIS, "Zusammenfassung", "Berechnungslog",
                    new BigDecimal("162.00"), BigDecimal.ZERO, new BigDecimal("42.00"), new BigDecimal("204.00"), new BigDecimal("204.00"),
                    List.of(), List.of());
            when(generateDocumentOutPort.generateCosysDocument(any())).thenReturn(Mono.empty());

            assertThatThrownBy(() -> unitUnderTest.createAndStoreBerechnungPdf(abrechnung, ergebnis))
                    .isInstanceOf(BadGatewayException.class)
                    .hasMessageContaining(ABRECHNUNG_ID.toString());
            verifyNoInteractions(s3OutPort);
        }

        @Test
        void givenUploadFails_thenThrowBadGateway() throws Exception {
            final Abrechnung abrechnung = new Abrechnung(ABRECHNUNG_ID, PROJEKT_ID, 1, null, "1000000001", false, null, null,
                    VON, BIS, AbrechnungsArt.ENDABRECHNUNG, null, false, List.of());
            final Berechnungsergebnis ergebnis = new Berechnungsergebnis(1, VON, BIS, "Zusammenfassung", "Berechnungslog",
                    new BigDecimal("162.00"), BigDecimal.ZERO, new BigDecimal("42.00"), new BigDecimal("204.00"), new BigDecimal("204.00"),
                    List.of(), List.of());
            when(generateDocumentOutPort.generateCosysDocument(any()))
                    .thenReturn(Mono.just(new ByteArrayInputStream("%PDF-1.4".getBytes(StandardCharsets.US_ASCII))));
            final S3Exception s3Failure = new S3Exception("S3 is down");
            doThrow(s3Failure).when(s3OutPort).saveFile(any(FileReference.class), any(InputStream.class), anyLong());

            assertThatThrownBy(() -> unitUnderTest.createAndStoreBerechnungPdf(abrechnung, ergebnis))
                    .isInstanceOf(BadGatewayException.class)
                    .hasMessageContaining(ABRECHNUNG_ID.toString())
                    .hasCause(s3Failure);
        }
    }

    @Nested
    class GetBerechnungPdf {

        @Test
        void givenStoredPdf_thenReturnItFromTheKeyOfTheVersion() throws Exception {
            final FileReference pdfReference = new FileReference("sonar", "projekt/" + PROJEKT_ID + "/abrechnung/" + ABRECHNUNG_ID + ".pdf");
            final byte[] pdf = "%PDF-1.4 Berechnung".getBytes(StandardCharsets.US_ASCII);
            when(s3OutPort.fileExists(pdfReference)).thenReturn(true);
            when(s3OutPort.getFileContent(pdfReference)).thenReturn(new ByteArrayInputStream(pdf));

            final byte[] result = unitUnderTest.getBerechnungPdf(PROJEKT_ID, ABRECHNUNG_ID);

            assertThat(result).isEqualTo(pdf);
            verify(projektZugriffService).checkZugriffOnProjekt(PROJEKT_ID);
            verifyNoInteractions(generateDocumentOutPort);
        }

        @Test
        void givenProjektOutsideTheStadtbezirkeOfTheUser_thenThrowForbiddenWithoutLookingForThePdf() {
            doThrow(new ForbiddenException("forbidden")).when(projektZugriffService).checkZugriffOnProjekt(PROJEKT_ID);

            assertThatThrownBy(() -> unitUnderTest.getBerechnungPdf(PROJEKT_ID, ABRECHNUNG_ID))
                    .isInstanceOf(ForbiddenException.class);
            verifyNoInteractions(s3OutPort);
        }

        @Test
        void givenNoStoredPdf_thenThrowNotFoundWithoutDownloading() throws Exception {
            when(s3OutPort.fileExists(any(FileReference.class))).thenReturn(false);

            assertThatThrownBy(() -> unitUnderTest.getBerechnungPdf(PROJEKT_ID, ABRECHNUNG_ID))
                    .isInstanceOfSatisfying(NotFoundException.class,
                            exception -> assertThat(exception.getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND))
                    .hasMessageContaining(ABRECHNUNG_ID.toString());
            verify(s3OutPort, never()).getFileContent(any(FileReference.class));
        }

        @Test
        void givenExistenceCheckFails_thenThrowBadGateway() throws Exception {
            final S3Exception s3Failure = new S3Exception("S3 is down");
            when(s3OutPort.fileExists(any(FileReference.class))).thenThrow(s3Failure);

            assertThatThrownBy(() -> unitUnderTest.getBerechnungPdf(PROJEKT_ID, ABRECHNUNG_ID))
                    .isInstanceOfSatisfying(BadGatewayException.class,
                            exception -> assertThat(exception.getStatusCode()).isEqualTo(HttpStatus.BAD_GATEWAY))
                    .hasMessageContaining(ABRECHNUNG_ID.toString())
                    .hasCause(s3Failure);
        }

        @Test
        void givenDownloadFails_thenThrowBadGateway() throws Exception {
            final S3Exception s3Failure = new S3Exception("S3 is down");
            when(s3OutPort.fileExists(any(FileReference.class))).thenReturn(true);
            when(s3OutPort.getFileContent(any(FileReference.class))).thenThrow(s3Failure);

            assertThatThrownBy(() -> unitUnderTest.getBerechnungPdf(PROJEKT_ID, ABRECHNUNG_ID))
                    .isInstanceOf(BadGatewayException.class)
                    .hasMessageContaining(ABRECHNUNG_ID.toString())
                    .hasCause(s3Failure);
        }
    }
}
