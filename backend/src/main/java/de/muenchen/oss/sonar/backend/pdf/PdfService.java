package de.muenchen.oss.sonar.backend.pdf;

import static de.muenchen.oss.sonar.backend.common.ExceptionMessageConstants.MSG_PDF_NOT_CREATED;

import de.muenchen.oss.refarch.integration.cosys.application.port.out.GenerateDocumentOutPort;
import de.muenchen.oss.refarch.integration.cosys.domain.exception.DocumentGenerationException;
import de.muenchen.oss.refarch.integration.cosys.domain.model.GenerateDocument;
import de.muenchen.oss.refarch.integration.s3.application.port.out.S3OutPort;
import de.muenchen.oss.refarch.integration.s3.domain.exception.S3Exception;
import de.muenchen.oss.refarch.integration.s3.domain.model.FileReference;
import de.muenchen.oss.sonar.backend.abrechnung.domain.Abrechnung;
import de.muenchen.oss.sonar.backend.berechnung.domain.Berechnungsergebnis;
import de.muenchen.oss.sonar.backend.common.BadGatewayException;
import de.muenchen.oss.sonar.backend.configuration.CosysProperties;
import de.muenchen.oss.sonar.backend.configuration.S3Properties;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import tools.jackson.databind.ObjectMapper;

@Service
@Slf4j
@RequiredArgsConstructor
public class PdfService {

    private final GenerateDocumentOutPort generateDocumentOutPort;
    private final S3OutPort s3OutPort;
    private final ObjectMapper objectMapper;
    private final CosysProperties cosysProperties;
    private final S3Properties s3Properties;

    public void createAndStoreBerechnungPdf(final Abrechnung abrechnung, final Berechnungsergebnis ergebnis) {
        final String notCreated = String.format(MSG_PDF_NOT_CREATED, abrechnung.id());
        final GenerateDocument document = GenerateDocument.builder()
                .client(cosysProperties.getClient())
                .role(cosysProperties.getRole())
                .guid(cosysProperties.getBerechnungTemplateGuid())
                .variables(objectMapper.valueToTree(Map.of("abrechnung", abrechnung, "berechnung", ergebnis)))
                .build();
        // The id of the version is in the key, so every version gets a PDF of its own.
        final FileReference pdfReference = new FileReference(s3Properties.getBucket(),
                String.format("projekt/%s/abrechnung/%s.pdf", abrechnung.projektId(), abrechnung.id()));
        log.info("Create the PDF of Abrechnung {} of Projekt {} in {}", abrechnung.id(), abrechnung.projektId(), pdfReference);

        try (InputStream pdfStream = generateDocumentOutPort.generateCosysDocument(document)
                .onErrorMap(error -> new BadGatewayException(notCreated, error))
                .blockOptional()
                .orElseThrow(() -> new BadGatewayException(notCreated))) {
            final byte[] pdf = pdfStream.readAllBytes();
            s3OutPort.saveFile(pdfReference, new ByteArrayInputStream(pdf), pdf.length);
        } catch (final DocumentGenerationException | S3Exception | IOException e) {
            throw new BadGatewayException(notCreated, e);
        }
    }
}
