package de.muenchen.oss.sonar.backend.spakoo.client;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonProperty;
import java.util.List;

@JsonIgnoreProperties(ignoreUnknown = true)
public record KookvNutzungsart(
        @JsonProperty("code") List<String> codes,
        @JsonProperty("sonstiges_text") String sonstigesText) {

    public KookvNutzungsart {
        codes = codes == null ? List.of() : List.copyOf(codes);
    }

}
