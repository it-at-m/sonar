package de.muenchen.oss.sonar.backend.spako.dto;

import de.muenchen.oss.sonar.backend.stadtbezirk.Stadtbezirk;
import java.time.LocalDate;
import java.util.List;

/**
 * A Projekt prefilled from SPAKO, for the user to complete before saving.
 * Every field may be empty. The Baustelle dates are for information and fill no field of a Projekt.
 */
public record ProjektVorlageResponseDTO(
        String projektnummer,
        Stadtbezirk stadtbezirk,
        LocalDate abrechnungBeginn,
        LocalDate abrechnungEnde,
        LocalDate baustelleBeginn,
        LocalDate baustelleEnde,
        List<ProjektVorlageAdresseResponseDTO> adressen) {

    public ProjektVorlageResponseDTO {
        adressen = adressen == null ? List.of() : List.copyOf(adressen);
    }
}
