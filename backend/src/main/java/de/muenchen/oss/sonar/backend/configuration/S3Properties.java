package de.muenchen.oss.sonar.backend.configuration;

import jakarta.validation.constraints.NotBlank;
import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

@ConfigurationProperties(prefix = "sonar.s3")
@Validated
@Data
public class S3Properties {

    @NotBlank private String bucket;

}
