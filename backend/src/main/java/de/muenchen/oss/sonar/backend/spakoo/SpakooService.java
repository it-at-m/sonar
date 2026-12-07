package de.muenchen.oss.sonar.backend.spakoo;

import static de.muenchen.oss.sonar.backend.common.ExceptionMessageConstants.MSG_NOT_FOUND;

import de.muenchen.oss.sonar.backend.common.NotFoundException;
import de.muenchen.oss.sonar.backend.projekt.ProjektZugriffService;
import de.muenchen.oss.sonar.backend.spakoo.client.KookvResponse;
import de.muenchen.oss.sonar.backend.spakoo.client.KooprResponse;
import de.muenchen.oss.sonar.backend.spakoo.client.SpakooClient;
import de.muenchen.oss.sonar.backend.spakoo.dto.ProjektVorlageResponseDTO;
import java.util.Optional;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionException;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.core.task.TaskExecutor;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

@Service
@Slf4j
@RequiredArgsConstructor
public class SpakooService {

    private final SpakooClient spakooClient;
    private final SpakooProjektMapper spakooProjektMapper;
    private final ProjektZugriffService projektZugriffService;
    private final TaskExecutor applicationTaskExecutor;

    public ProjektVorlageResponseDTO getProjektVorlage(final String projektnummer) {
        log.info("Get Projekt {} from SpaKoo", projektnummer);
        final CompletableFuture<Optional<KookvResponse>> kookvRequest = CompletableFuture
                .supplyAsync(() -> spakooClient.findKookv(projektnummer), applicationTaskExecutor);
        final Optional<KooprResponse> koopr = spakooClient.findKoopr(projektnummer);
        final Optional<KookvResponse> kookv = await(kookvRequest);
        if (koopr.isEmpty() && kookv.isEmpty()) {
            throw new NotFoundException(String.format(MSG_NOT_FOUND, projektnummer));
        }

        final ProjektVorlageResponseDTO vorlage = spakooProjektMapper.toProjektVorlage(projektnummer, koopr.orElse(null), kookv.orElse(null));
        // A Vorlage without a Stadtbezirk is not refused. The user sees it, but cannot save it,
        // because the empty Stadtbezirk stays locked in the form.
        if (vorlage.stadtbezirk() != null) {
            projektZugriffService.checkZugriffOnStadtbezirk(vorlage.stadtbezirk());
        }
        return vorlage;
    }

    private static <T> T await(final CompletableFuture<T> request) {
        try {
            return request.join();
        } catch (final CompletionException exception) {
            // The other thread hands its exception over wrapped. Without unwrapping, the 502 of the client would become a 500.
            if (exception.getCause() instanceof ResponseStatusException cause) {
                throw new ResponseStatusException(cause.getStatusCode(), cause.getReason(), exception);
            }
            throw exception;
        }
    }

}
