package de.muenchen.oss.sonar.backend.spako.client;

import de.muenchen.oss.sonar.backend.spako.SpakoProperties;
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
public class SpakoClient {

    public static final String MSG_NOT_REACHABLE = "Die Projektdaten aus SPAKO konnten nicht abgerufen werden.";

    private final RestClient restClient;

    public SpakoClient(final RestClient.Builder restClientBuilder, final SpakoProperties spakoProperties) {
        this.restClient = restClientBuilder.baseUrl(spakoProperties.getUrl()).build();
    }

    public Optional<KooprAntwort> findKoopr(final String projektnummer) {
        return find("/api/koopr/projects/{projectNumber}", projektnummer, KooprAntwort.class);
    }

    public Optional<KookvAntwort> findKookv(final String projektnummer) {
        return find("/api/kookv/projects/{projectNumber}", projektnummer, KookvAntwort.class);
    }

    private <T> Optional<T> find(final String path, final String projektnummer, final Class<T> antwortType) {
        try {
            return Optional.ofNullable(restClient.get().uri(path, projektnummer).retrieve().body(antwortType));
        } catch (final HttpClientErrorException.NotFound exception) {
            return Optional.empty();
        } catch (final RestClientException exception) {
            log.warn("Could not read Projekt {} from SPAKO at {}", projektnummer, path, exception);
            throw new ResponseStatusException(HttpStatus.BAD_GATEWAY, MSG_NOT_REACHABLE, exception);
        }
    }

}
