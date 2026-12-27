package de.muenchen.oss.sonar.backend.spakoo;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;

class SpakooPropertiesTest {

    private final ApplicationContextRunner contextRunner = new ApplicationContextRunner()
            .withUserConfiguration(SpakooPropertiesConfiguration.class);

    @Test
    void givenNoUrl_thenRefuseToStart() {
        contextRunner.run(context -> assertThat(context).hasFailed()
                .getFailure().rootCause().hasMessageContaining("url"));
    }

    @Test
    void givenUrl_thenBindIt() {
        contextRunner.withPropertyValues("sonar.spakoo.client.url=http://spakoo.test")
                .run(context -> assertThat(context.getBean(SpakooProperties.class).getUrl()).isEqualTo("http://spakoo.test"));
    }

    @EnableConfigurationProperties(SpakooProperties.class)
    static class SpakooPropertiesConfiguration {
    }

}
