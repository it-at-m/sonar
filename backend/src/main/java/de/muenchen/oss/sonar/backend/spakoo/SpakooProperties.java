package de.muenchen.oss.sonar.backend.spakoo;

import jakarta.validation.constraints.NotBlank;
import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

@ConfigurationProperties(prefix = "sonar.spakoo.client")
@Validated
@Data
public class SpakooProperties {

    /** Base URL of the service that answers the KOOPR and KOOKV requests. */
    @NotBlank private String url;

}
