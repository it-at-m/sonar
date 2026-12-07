package de.muenchen.oss.sonar.backend.spakoo.client;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonProperty;
import java.util.List;

@JsonIgnoreProperties(ignoreUnknown = true)
public record KookvResponse(
        @JsonProperty("datum_beginn_ve") String beginnVe,
        @JsonProperty("datum_ende_ve") String endeVe,
        Nutzungsart nutzungsart) {

    @JsonIgnoreProperties(ignoreUnknown = true)
    public record Nutzungsart(
            @JsonProperty("code") List<String> codes,
            @JsonProperty("sonstiges_text") String sonstigesText) {

        public Nutzungsart {
            codes = codes == null ? List.of() : List.copyOf(codes);
        }
    }

}
