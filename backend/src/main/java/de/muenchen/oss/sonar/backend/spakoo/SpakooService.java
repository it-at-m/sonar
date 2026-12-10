package de.muenchen.oss.sonar.backend.spakoo;

import static de.muenchen.oss.sonar.backend.common.ExceptionMessageConstants.MSG_NOT_FOUND;

import de.muenchen.oss.sonar.backend.common.NotFoundException;
import de.muenchen.oss.sonar.backend.projekt.ProjektZugriffService;
import de.muenchen.oss.sonar.backend.spakoo.api.KookvAntwortDto;
import de.muenchen.oss.sonar.backend.spakoo.client.SpakooClient;
import de.muenchen.oss.sonar.backend.spakoo.dto.ProjektVorlageResponseDTO;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

@Service
@Slf4j
@RequiredArgsConstructor
public class SpakooService {

    private final SpakooClient spakooClient;
    private final SpakooProjektMapper spakooProjektMapper;
    private final ProjektZugriffService projektZugriffService;

    public ProjektVorlageResponseDTO getProjektVorlage(final String projektnummer) {
        log.info("Get Projekt {} from SpaKoo", projektnummer);
        final KookvAntwortDto kookv = spakooClient.findKookv(projektnummer)
                .orElseThrow(() -> new NotFoundException(String.format(MSG_NOT_FOUND, projektnummer)));

        final ProjektVorlageResponseDTO vorlage = spakooProjektMapper.toProjektVorlage(projektnummer, kookv);
        // A Vorlage without a Stadtbezirk is not refused. The user sees it, but cannot save it,
        // because the empty Stadtbezirk stays locked in the form.
        if (vorlage.stadtbezirk() != null) {
            projektZugriffService.checkZugriffOnStadtbezirk(vorlage.stadtbezirk());
        }
        return vorlage;
    }

}
