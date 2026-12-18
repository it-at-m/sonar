package de.muenchen.oss.sonar.backend.configuration;

import jakarta.validation.constraints.NotBlank;
import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

@ConfigurationProperties(prefix = "sonar.cosys")
@Validated
@Data
public class CosysProperties {

    @NotBlank private String client;

    @NotBlank private String role;

    @NotBlank private String berechnungTemplateGuid;

}
