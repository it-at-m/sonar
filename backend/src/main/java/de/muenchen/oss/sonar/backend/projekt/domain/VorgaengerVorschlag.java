package de.muenchen.oss.sonar.backend.projekt.domain;

import java.util.List;

public record VorgaengerVorschlag(Projekt projekt, List<ProjektAdresse> gemeinsameAdressen) {

    public VorgaengerVorschlag {
        gemeinsameAdressen = List.copyOf(gemeinsameAdressen);
    }
}
