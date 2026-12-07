package de.muenchen.oss.sonar.backend.spakoo.client;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonProperty;
import java.util.List;

@JsonIgnoreProperties(ignoreUnknown = true)
public record KooprResponse(
        @JsonProperty("adressenperiode") List<Adressenperiode> adressenperioden) {

    public KooprResponse {
        adressenperioden = adressenperioden == null ? List.of() : List.copyOf(adressenperioden);
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    public record Adressenperiode(
            Adresse adresse,
            Flurstueck flurstueck,
            String stadtbezirk) {

        @JsonIgnoreProperties(ignoreUnknown = true)
        public record Adresse(
                String strassenklartext,
                @JsonProperty("hnr_von") String hausnummerVon,
                @JsonProperty("bu_von") String buchstabeVon,
                @JsonProperty("hnr_bis") String hausnummerBis,
                @JsonProperty("bu_bis") String buchstabeBis) {
        }

        @JsonIgnoreProperties(ignoreUnknown = true)
        public record Flurstueck(
                @JsonProperty("flurnr") String flurnummer) {
        }
    }
}
