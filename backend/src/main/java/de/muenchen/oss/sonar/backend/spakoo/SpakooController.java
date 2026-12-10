package de.muenchen.oss.sonar.backend.spakoo;

import de.muenchen.oss.sonar.backend.configuration.OpenAPIDocumentationConfiguration;
import de.muenchen.oss.sonar.backend.spakoo.dto.ProjektVorlageResponseDTO;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import jakarta.validation.constraints.Size;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@Slf4j
@RequiredArgsConstructor
@RequestMapping(value = "/spakoo", produces = MediaType.APPLICATION_JSON_VALUE)
@SecurityRequirement(name = OpenAPIDocumentationConfiguration.SECURITY_SCHEME_NAME)
public class SpakooController {

    private static final int PROJEKTNUMMER_LENGTH = 14;

    private final SpakooService spakooService;

    /**
     * Retrieve a Projekt from SpaKoo, to take it over into Sonar.
     * Translates the KOOKV data of the Projekt into the fields of a Projekt.
     * The ProjektArt is UEBERSPANNUNG when the Nutzungsarten in SpaKoo include Überspannung, otherwise
     * FLAECHE. Every known Nutzungsart is taken over, so the Nutzungen always fit the ProjektArt.
     * A Projekt in a Stadtbezirk assigned to none of the roles of the user is refused.
     *
     * @param projektnummer the Projektnummer in SpaKoo
     * @return the Projekt as SpaKoo knows it
     */
    @GetMapping("projekt/{projektnummer}")
    @ResponseStatus(HttpStatus.OK)
    @ApiResponse(responseCode = "400", description = "the Projektnummer does not have 14 characters", content = @Content)
    @ApiResponse(responseCode = "403", description = "the Projekt lies outside the Stadtbezirke of the user", content = @Content)
    @ApiResponse(responseCode = "404", description = "SpaKoo does not know the Projektnummer", content = @Content)
    @ApiResponse(responseCode = "502", description = "SpaKoo could not be reached", content = @Content)
    public ProjektVorlageResponseDTO getProjektVorlage(@PathVariable("projektnummer") @Size(
            min = PROJEKTNUMMER_LENGTH, max = PROJEKTNUMMER_LENGTH
    ) final String projektnummer) {
        return spakooService.getProjektVorlage(projektnummer);
    }

}
