package de.muenchen.oss.sonar.backend.spako;

import jakarta.validation.constraints.NotBlank;
import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

@ConfigurationProperties(prefix = "sonar.spako.client")
@Validated
@Data
public class SpakoProperties {

    /** Base URL of the sonar-rpc-client, which reads the Projekte from SPAKO. */
    @NotBlank private String url;

}
