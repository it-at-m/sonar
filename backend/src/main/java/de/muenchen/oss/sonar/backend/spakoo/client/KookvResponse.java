package de.muenchen.oss.sonar.backend.spakoo.client;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonProperty;
import java.util.List;

@JsonIgnoreProperties(ignoreUnknown = true)
public record KookvResponse(
        @JsonProperty("datum_beginn_ve") String beginnVe,
        @JsonProperty("datum_ende_ve") String endeVe,
        KookvNutzungsart nutzungsart,
        @JsonProperty("adressenperiode") List<KookvAdressenperiode> adressenperioden) {

    public KookvResponse {
        adressenperioden = adressenperioden == null ? List.of() : List.copyOf(adressenperioden);
    }

}
