package de.muenchen.oss.sonar.backend.spakoo.dto;

import de.muenchen.oss.sonar.backend.projekt.ProjektArt;
import de.muenchen.oss.sonar.backend.stadtbezirk.Stadtbezirk;
import java.time.LocalDate;
import java.util.List;

/**
 * A Projekt as SpaKoo knows it, translated into the fields of a Projekt.
 * Every field but projektArt may be empty.
 *
 * @param projektArt UEBERSPANNUNG when the Nutzungsarten of the Projekt in SpaKoo include
 *            Überspannung, otherwise FLAECHE
 */
public record ProjektVorlageResponseDTO(
        String projektnummer,
        ProjektArt projektArt,
        Stadtbezirk stadtbezirk,
        LocalDate abrechnungBeginn,
        LocalDate abrechnungEnde,
        List<ProjektVorlageAdresseResponseDTO> adressen) {

    public ProjektVorlageResponseDTO {
        adressen = adressen == null ? List.of() : List.copyOf(adressen);
    }
}
