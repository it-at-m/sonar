package de.muenchen.oss.sonar.backend.spakoo.client;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonProperty;

@JsonIgnoreProperties(ignoreUnknown = true)
public record KookvAdresse(
        String strassenklartext,
        @JsonProperty("hnr_von") String hausnummerVon,
        @JsonProperty("bu_von") String buchstabeVon,
        @JsonProperty("hnr_bis") String hausnummerBis,
        @JsonProperty("bu_bis") String buchstabeBis) {
}
