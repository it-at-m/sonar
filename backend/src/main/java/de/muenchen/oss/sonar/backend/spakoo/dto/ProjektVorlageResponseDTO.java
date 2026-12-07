package de.muenchen.oss.sonar.backend.spakoo.dto;

import de.muenchen.oss.sonar.backend.stadtbezirk.Stadtbezirk;
import java.time.LocalDate;
import java.util.List;

/**
 * A Projekt as SpaKoo knows it, translated into the fields of a Projekt.
 * Every field may be empty.
 */
public record ProjektVorlageResponseDTO(
        String projektnummer,
        Stadtbezirk stadtbezirk,
        LocalDate abrechnungBeginn,
        LocalDate abrechnungEnde,
        List<ProjektVorlageAdresseResponseDTO> adressen) {

    public ProjektVorlageResponseDTO {
        adressen = adressen == null ? List.of() : List.copyOf(adressen);
    }
}
