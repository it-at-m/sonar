package de.muenchen.oss.sonar.backend.projekt.dto;

import java.util.List;

/**
 * @param projekt the Projekt that can become the Vorgaenger
 * @param gemeinsameAdressen the Adressen of that Projekt which the Projekt looking for its
 *            Vorgaenger shares, in the order of that Projekt
 */
public record VorgaengerVorschlagResponseDTO(ProjektResponseDTO projekt, List<ProjektAdresseResponseDTO> gemeinsameAdressen) {

    public VorgaengerVorschlagResponseDTO {
        gemeinsameAdressen = gemeinsameAdressen == null ? List.of() : List.copyOf(gemeinsameAdressen);
    }
}
