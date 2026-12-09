package de.muenchen.oss.sonar.backend.spakoo.client;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

@JsonIgnoreProperties(ignoreUnknown = true)
public record KookvAdressenperiode(
        KookvAdresse adresse,
        KookvFlurstueck flurstueck,
        String stadtbezirk) {
}
