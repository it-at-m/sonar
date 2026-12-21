package de.muenchen.oss.sonar.backend.abrechnung;

import de.muenchen.oss.sonar.backend.abrechnung.dto.AbrechnungDTOMapper;
import de.muenchen.oss.sonar.backend.abrechnung.dto.AbrechnungRequestDTO;
import de.muenchen.oss.sonar.backend.abrechnung.dto.AbrechnungResponseDTO;
import de.muenchen.oss.sonar.backend.abrechnung.dto.AbrechnungVersionResponseDTO;
import de.muenchen.oss.sonar.backend.abrechnung.dto.AbrechnungsanschlussResponseDTO;
import de.muenchen.oss.sonar.backend.abrechnung.dto.NutzungsobjektResponseDTO;
import de.muenchen.oss.sonar.backend.configuration.OpenAPIDocumentationConfiguration;
import de.muenchen.oss.sonar.backend.pdf.PdfService;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.enums.Explode;
import io.swagger.v3.oas.annotations.media.ArraySchema;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import java.util.List;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.core.io.ByteArrayResource;
import org.springframework.core.io.Resource;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@Slf4j
@RequiredArgsConstructor
@RequestMapping(value = "/projekt/{projektId}/abrechnung", produces = MediaType.APPLICATION_JSON_VALUE)
@SecurityRequirement(name = OpenAPIDocumentationConfiguration.SECURITY_SCHEME_NAME)
public class AbrechnungController {

    private static final String PROJEKT_ID = "projektId";
    private static final String ABRECHNUNG_ID = "abrechnungId";
    private static final String STATUS_FORBIDDEN = "403";
    private static final String STATUS_NOT_FOUND = "404";
    private static final String PROJEKT_NOT_FOUND = "the Projekt does not exist";
    private static final String PROJEKT_FORBIDDEN = "the Projekt lies outside the Stadtbezirke of the user";
    private static final String PDF_NOT_CREATED = "COSYS or S3 failed, so the PDF was not created and nothing was saved";

    private final AbrechnungService abrechnungService;
    private final NutzungsobjektService nutzungsobjektService;
    private final AbrechnungDTOMapper abrechnungDTOMapper;
    private final PdfService pdfService;

    /**
     * Retrieve the Abrechnungen of a Projekt with pagination.
     * Fetches a paginated list of the Abrechnungen belonging to the Projekt, each of them in its
     * newest version. An older version is reached from the Abrechnung it was carried forward to.
     * The order is applied by the database, so it holds for the whole result and not just for the
     * requested page.
     * Both sort parameters take a comma separated list. The order of the columns is the order they
     * are applied in, and the direction at the same position belongs to the column.
     * A column named more than once takes part in the order only at its first position.
     *
     * @param projektId the UUID of the Projekt the Abrechnungen belong to
     * @param pageNumber the number of the requested page (default: 0)
     * @param pageSize the size of the page to retrieve (default: 10, at most 100)
     * @param sortBy the columns to order by, the most significant one first (default: ZEITRAUM_VON)
     * @param sortDirection the direction of the column at the same position (default: DESC)
     * @return a page of Abrechnungen represented as DTOs
     */
    @GetMapping
    @ResponseStatus(HttpStatus.OK)
    @ApiResponse(responseCode = "400", description = "the pagination or sort parameters are invalid", content = @Content)
    @ApiResponse(responseCode = STATUS_FORBIDDEN, description = PROJEKT_FORBIDDEN, content = @Content)
    @ApiResponse(responseCode = STATUS_NOT_FOUND, description = PROJEKT_NOT_FOUND, content = @Content)
    public Page<AbrechnungResponseDTO> getAbrechnungenByPageAndSize(@PathVariable(PROJEKT_ID) final UUID projektId,
            @RequestParam(defaultValue = "0") @Min(0) final int pageNumber,
            @RequestParam(defaultValue = "10") @Min(1) @Max(100) final int pageSize,
            // Explode.FALSE documents the list as one comma separated value. The client is generated from
            // this document, and the API gateway in front of the application rejects a request that repeats
            // a query parameter as parameter pollution. The array annotation is what carries the item type
            // into the document, and springdoc ignores explode without it.
            // Once the array annotation supplies the schema, springdoc no longer copies the default of the
            // request parameter into it, so the default is repeated on the array schema.
            @RequestParam(defaultValue = "ZEITRAUM_VON") @Parameter(
                    explode = Explode.FALSE,
                    array = @ArraySchema(
                            arraySchema = @Schema(defaultValue = "[\"ZEITRAUM_VON\"]"),
                            schema = @Schema(implementation = AbrechnungSortBy.class)
                    )
            ) final List<AbrechnungSortBy> sortBy,
            @RequestParam(defaultValue = "DESC") @Parameter(
                    explode = Explode.FALSE,
                    array = @ArraySchema(
                            arraySchema = @Schema(defaultValue = "[\"DESC\"]"),
                            schema = @Schema(implementation = Sort.Direction.class)
                    )
            ) final List<Sort.Direction> sortDirection) {
        return abrechnungService.getAbrechnungenOfProjekt(projektId, pageNumber, pageSize, sortBy, sortDirection)
                .map(abrechnungDTOMapper::toDTO);
    }

    /**
     * Retrieve the Nutzungsobjekte that a new Abrechnung can take over.
     * These are all Nutzungsobjekte that an Abrechnung of the Projekt or of one of its Vorgaenger
     * already bills. Each one appears once, sorted by Adresse and Flurstueck.
     * The field projektnummer is empty when the Projekt bills the Nutzungsobjekt itself. Otherwise it
     * names the Vorgaenger that bills it. When several Vorgaenger do, it names the closest one.
     * Taking a Nutzungsobjekt over instead of entering it again keeps the age of its Flächen in the
     * Berechnung.
     *
     * @param projektId the UUID of the Projekt the new Abrechnung belongs to
     * @return the Nutzungsobjekte that can be taken over, represented as DTOs
     */
    @GetMapping("/nutzungsobjekt")
    @ResponseStatus(HttpStatus.OK)
    @ApiResponse(responseCode = STATUS_FORBIDDEN, description = PROJEKT_FORBIDDEN, content = @Content)
    @ApiResponse(responseCode = STATUS_NOT_FOUND, description = PROJEKT_NOT_FOUND, content = @Content)
    public List<NutzungsobjektResponseDTO> getNutzungsobjekte(@PathVariable(PROJEKT_ID) final UUID projektId) {
        return nutzungsobjektService.getNutzungsobjekteOfProjekt(projektId).stream()
                .map(abrechnungDTOMapper::toDTO)
                .toList();
    }

    /**
     * Retrieve whether a new Abrechnung can be created and on which day it has to start.
     * Only the first Abrechnung of a Projekt with a Vorgaenger is bound to a day. It has to start the
     * day after the last Abrechnung of the Vorgaenger ends. Only the newest version of each Abrechnung
     * counts.
     * As long as the Vorgaenger has no Abrechnung, the Projekt cannot get one either.
     * Every other Abrechnung and every new version may start on any day.
     *
     * @param projektId the UUID of the Projekt the new Abrechnung belongs to
     * @return whether an Abrechnung can be created, and the day it has to start, if any
     */
    @GetMapping("/anschluss")
    @ResponseStatus(HttpStatus.OK)
    @ApiResponse(responseCode = STATUS_FORBIDDEN, description = PROJEKT_FORBIDDEN, content = @Content)
    @ApiResponse(responseCode = STATUS_NOT_FOUND, description = PROJEKT_NOT_FOUND, content = @Content)
    public AbrechnungsanschlussResponseDTO getAbrechnungsanschluss(@PathVariable(PROJEKT_ID) final UUID projektId) {
        return abrechnungDTOMapper.toDTO(abrechnungService.getAbrechnungsanschluss(projektId));
    }

    /**
     * Retrieve a single Abrechnung of a Projekt.
     * Fetches the Abrechnung together with its Nutzungsobjekte, whatever version it is.
     *
     * @param projektId the UUID of the Projekt the Abrechnung belongs to
     * @param abrechnungId the UUID of the requested Abrechnung
     * @return the Abrechnung represented as a DTO
     */
    @GetMapping("/{abrechnungId}")
    @ResponseStatus(HttpStatus.OK)
    @ApiResponse(responseCode = STATUS_FORBIDDEN, description = PROJEKT_FORBIDDEN, content = @Content)
    @ApiResponse(responseCode = STATUS_NOT_FOUND, description = "the Projekt has no Abrechnung with that UUID", content = @Content)
    public AbrechnungResponseDTO getAbrechnung(@PathVariable(PROJEKT_ID) final UUID projektId,
            @PathVariable(ABRECHNUNG_ID) final UUID abrechnungId) {
        return abrechnungDTOMapper.toDTO(abrechnungService.getAbrechnung(projektId, abrechnungId));
    }

    /**
     * Retrieve every version of an Abrechnung.
     * Any version may be requested and the answer is always the whole chain, so a user who opened an
     * old version still gets the full list.
     * The entries are ordered by descending Versionsnummer, so the newest version comes first.
     * An entry carries only what a version list needs, the UUID and the Versionsnummer.
     *
     * @param projektId the UUID of the Projekt the Abrechnung belongs to
     * @param abrechnungId the UUID of any version of the Abrechnung
     * @return the versions of the Abrechnung represented as DTOs, newest first
     */
    @GetMapping("/{abrechnungId}/version")
    @ResponseStatus(HttpStatus.OK)
    @ApiResponse(responseCode = STATUS_FORBIDDEN, description = PROJEKT_FORBIDDEN, content = @Content)
    @ApiResponse(responseCode = STATUS_NOT_FOUND, description = "the Projekt has no Abrechnung with that UUID", content = @Content)
    public List<AbrechnungVersionResponseDTO> getAbrechnungVersionen(@PathVariable(PROJEKT_ID) final UUID projektId,
            @PathVariable(ABRECHNUNG_ID) final UUID abrechnungId) {
        return abrechnungService.getVersionenOfAbrechnung(projektId, abrechnungId).stream()
                .map(abrechnungDTOMapper::toDTO)
                .toList();
    }

    /**
     * Retrieve the stored PDF of an Abrechnung.
     * Every version got a PDF of its own when it was saved. This returns that PDF as it was stored,
     * without generating it again.
     *
     * @param projektId the UUID of the Projekt the Abrechnung belongs to
     * @param abrechnungId the UUID of the version whose PDF is requested
     * @return the stored PDF
     */
    @GetMapping(value = "/{abrechnungId}/pdf", produces = MediaType.APPLICATION_PDF_VALUE)
    @ResponseStatus(HttpStatus.OK)
    @ApiResponse(responseCode = STATUS_FORBIDDEN, description = PROJEKT_FORBIDDEN, content = @Content)
    @ApiResponse(responseCode = STATUS_NOT_FOUND, description = "the Projekt has no Abrechnung with that UUID, or no PDF is stored for it", content = @Content)
    @ApiResponse(responseCode = "502", description = "S3 failed, so the PDF could not be loaded", content = @Content)
    public Resource getAbrechnungPdf(@PathVariable(PROJEKT_ID) final UUID projektId,
            @PathVariable(ABRECHNUNG_ID) final UUID abrechnungId) {
        return new ByteArrayResource(pdfService.getBerechnungPdf(projektId, abrechnungId));
    }

    /**
     * Create a new Abrechnung for a Projekt.
     * Creates the Abrechnung in one call. The end of a Zeitraum must not be before its beginn.
     * An Adresse with a Hausnummer or a Flurstueck with a Gemarkung is allowed, never both.
     * The first Abrechnung of a Projekt with a Vorgaenger has to start on the day that
     * GET /projekt/{projektId}/abrechnung/anschluss names.
     * The Berechnung of the Abrechnung is stored with it. It charges up to the end of the Zeitraum.
     * A PDF of the Berechnung is generated by COSYS and stored in S3. If that fails, nothing is saved.
     *
     * @param projektId the UUID of the Projekt the Abrechnung belongs to
     * @param abrechnungRequestDTO the details of the Abrechnung to create
     * @return the created Abrechnung as a DTO
     */
    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @ApiResponse(
            responseCode = "400",
            description = "the details of the Abrechnung are invalid, or it does not start the day after the Vorgaenger stops",
            content = @Content
    )
    @ApiResponse(responseCode = STATUS_FORBIDDEN, description = PROJEKT_FORBIDDEN, content = @Content)
    @ApiResponse(responseCode = STATUS_NOT_FOUND, description = PROJEKT_NOT_FOUND, content = @Content)
    @ApiResponse(responseCode = "409", description = "the Projekt has no Abrechnung yet and its Vorgaenger has none either", content = @Content)
    @ApiResponse(responseCode = "502", description = PDF_NOT_CREATED, content = @Content)
    public AbrechnungResponseDTO saveAbrechnung(@PathVariable(PROJEKT_ID) final UUID projektId,
            @Valid @RequestBody final AbrechnungRequestDTO abrechnungRequestDTO) {
        return abrechnungDTOMapper.toDTO(
                abrechnungService.createAbrechnung(abrechnungDTOMapper.toAbrechnung(projektId, abrechnungRequestDTO)));
    }

    /**
     * Create the next version of an Abrechnung.
     * The given Abrechnung stays as it is and the details of the request become a version of its own.
     * They may differ from the ones of the Vorgaenger in every field.
     * The new version gets a Berechnung of its own. It charges up to the end of the Zeitraum.
     * It also gets a PDF of its own, generated by COSYS and stored in S3. If that fails, nothing is
     * saved.
     * Only the latest version can be carried forward, so an Abrechnung that already has a newer
     * version is refused.
     *
     * @param projektId the UUID of the Projekt the Abrechnung belongs to
     * @param abrechnungId the UUID of the Abrechnung to create the next version of
     * @param abrechnungRequestDTO the details of the new version
     * @return the created version as a DTO
     */
    @PostMapping("/{abrechnungId}/version")
    @ResponseStatus(HttpStatus.CREATED)
    @ApiResponse(responseCode = "400", description = "the details of the new version are invalid", content = @Content)
    @ApiResponse(responseCode = STATUS_FORBIDDEN, description = PROJEKT_FORBIDDEN, content = @Content)
    @ApiResponse(responseCode = STATUS_NOT_FOUND, description = "the Projekt has no Abrechnung with that UUID", content = @Content)
    @ApiResponse(responseCode = "409", description = "the Abrechnung already has a newer version", content = @Content)
    @ApiResponse(responseCode = "502", description = PDF_NOT_CREATED, content = @Content)
    public AbrechnungResponseDTO saveAbrechnungVersion(@PathVariable(PROJEKT_ID) final UUID projektId,
            @PathVariable(ABRECHNUNG_ID) final UUID abrechnungId,
            @Valid @RequestBody final AbrechnungRequestDTO abrechnungRequestDTO) {
        return abrechnungDTOMapper.toDTO(abrechnungService.createNextVersion(abrechnungId,
                abrechnungDTOMapper.toAbrechnung(projektId, abrechnungRequestDTO)));
    }

}
