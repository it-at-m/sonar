package de.muenchen.oss.sonar.backend.spakoo.client;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonProperty;

@JsonIgnoreProperties(ignoreUnknown = true)
public record KookvFlurstueck(
        @JsonProperty("flurnr") String flurnummer) {
}
