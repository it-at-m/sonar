package de.muenchen.oss.sonar.backend.spakoo.client;

import de.muenchen.oss.sonar.backend.spakoo.api.KookvAntwortDto;
import de.muenchen.oss.sonar.backend.spakoo.api.KookvControllerApi;
import java.util.Optional;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.RestClientException;
import org.springframework.web.server.ResponseStatusException;

@Component
@Slf4j
@RequiredArgsConstructor
public class SpakooClient {

    public static final String MSG_NOT_REACHABLE = "Die Projektdaten aus SpaKoo konnten nicht abgerufen werden.";

    private final KookvControllerApi kookvApi;

    public Optional<KookvAntwortDto> findKookv(final String projektnummer) {
        try {
            return Optional.ofNullable(kookvApi.getProjectData1(projektnummer).getBody());
        } catch (final HttpClientErrorException.NotFound exception) {
            return Optional.empty();
        } catch (final RestClientException exception) {
            log.warn("Could not read Projekt {} from SpaKoo", projektnummer, exception);
            throw new ResponseStatusException(HttpStatus.BAD_GATEWAY, MSG_NOT_REACHABLE, exception);
        }
    }

}
