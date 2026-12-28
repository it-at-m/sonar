package de.muenchen.oss.sonar.backend.berechnung;

import de.muenchen.oss.sonar.backend.abrechnung.domain.Abrechnung;
import de.muenchen.oss.sonar.backend.berechnung.domain.Berechnungsergebnis;
import de.muenchen.oss.sonar.backend.berechnung.domain.BerechnungsergebnisService;
import de.muenchen.oss.sonar.backend.berechnung.domain.Berechnungslauf;
import de.muenchen.oss.sonar.backend.berechnung.domain.BerechnungslaufService;
import de.muenchen.oss.sonar.backend.berechnung.domain.VorgaengerProjekt;
import de.muenchen.oss.sonar.backend.projekt.domain.Projekt;
import de.muenchen.oss.sonar.backend.security.AuthUtils;
import java.util.List;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Slf4j
@RequiredArgsConstructor
public class BerechnungService {

    private final BerechnungRepository berechnungRepository;
    private final BerechnungEntityMapper berechnungEntityMapper;

    @Transactional
    public Berechnungsergebnis calculateAndSave(final Projekt projekt, final Abrechnung abrechnung, final List<VorgaengerProjekt> vorgaengerProjekte) {

        final Berechnungslauf berechnungslauf = BerechnungslaufService.berechne(
                projekt,
                abrechnung,
                vorgaengerProjekte,
                abrechnung.zeitraumBis(),
                null,
                AuthUtils.getUsername());

        final Berechnungsergebnis ergebnis = BerechnungsergebnisService.berechne(berechnungslauf);

        log.info("Save Berechnung of Abrechnung {} of Projekt {}: Flaechen {}, Ueberspannungen {}, Verwaltung {}, Gesamt {}",
                abrechnung.id(), abrechnung.projektId(), ergebnis.gebuehrFlaechen(), ergebnis.gebuehrUeberspannungen(),
                ergebnis.gebuehrVerwaltung(), ergebnis.gebuehrGesamt());
        berechnungRepository.save(berechnungEntityMapper.toEntity(abrechnung.id(), ergebnis));
        return ergebnis;
    }
}
