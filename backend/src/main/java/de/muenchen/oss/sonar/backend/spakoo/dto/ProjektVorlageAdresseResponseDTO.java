package de.muenchen.oss.sonar.backend.spakoo.dto;

import de.muenchen.oss.sonar.backend.common.Adressart;
import de.muenchen.oss.sonar.backend.common.Nutzung;
import java.util.List;

public record ProjektVorlageAdresseResponseDTO(
        Adressart art,
        String adresse,
        String hausnummerVon,
        String hausnummerBis,
        String flurstueck,
        List<Nutzung> nutzungen,
        String nutzungSonstiges) {

    public ProjektVorlageAdresseResponseDTO {
        nutzungen = List.copyOf(Nutzung.distinctSorted(nutzungen));
    }
}
