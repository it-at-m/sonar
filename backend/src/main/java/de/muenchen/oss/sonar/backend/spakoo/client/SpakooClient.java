package de.muenchen.oss.sonar.backend.spakoo.client;

import de.muenchen.oss.sonar.backend.spakoo.SpakooProperties;
import java.util.Optional;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import org.springframework.web.server.ResponseStatusException;

@Component
@Slf4j
public class SpakooClient {

    public static final String MSG_NOT_REACHABLE = "Die Projektdaten aus SpaKoo konnten nicht abgerufen werden.";

    private final RestClient restClient;

    public SpakooClient(final RestClient.Builder restClientBuilder, final SpakooProperties spakooProperties) {
        this.restClient = restClientBuilder.baseUrl(spakooProperties.getUrl()).build();
    }

    public Optional<KooprResponse> findKoopr(final String projektnummer) {
        return find("/api/koopr/projects/{projectNumber}", projektnummer, KooprResponse.class);
    }

    public Optional<KookvResponse> findKookv(final String projektnummer) {
        return find("/api/kookv/projects/{projectNumber}", projektnummer, KookvResponse.class);
    }

    private <T> Optional<T> find(final String path, final String projektnummer, final Class<T> responseType) {
        try {
            return Optional.ofNullable(restClient.get().uri(path, projektnummer).retrieve().body(responseType));
        } catch (final HttpClientErrorException.NotFound exception) {
            return Optional.empty();
        } catch (final RestClientException exception) {
            log.warn("Could not read Projekt {} from SpaKoo at {}", projektnummer, path, exception);
            throw new ResponseStatusException(HttpStatus.BAD_GATEWAY, MSG_NOT_REACHABLE, exception);
        }
    }

}
