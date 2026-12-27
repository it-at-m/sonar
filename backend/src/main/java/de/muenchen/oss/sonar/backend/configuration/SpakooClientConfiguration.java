package de.muenchen.oss.sonar.backend.configuration;

import de.muenchen.oss.sonar.backend.spakoo.SpakooProperties;
import de.muenchen.oss.sonar.backend.spakoo.api.HttpInterfacesAbstractConfigurator;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.client.RestClient;

@Configuration
public class SpakooClientConfiguration extends HttpInterfacesAbstractConfigurator {

    public SpakooClientConfiguration(final RestClient.Builder restClientBuilder, final SpakooProperties spakooProperties) {
        super(restClientBuilder.baseUrl(spakooProperties.getUrl()).build());
    }

}
