package de.muenchen.oss.sonar.backend.berechnung;

import de.muenchen.oss.sonar.backend.abrechnung.domain.Abrechnung;
import de.muenchen.oss.sonar.backend.berechnung.domain.Berechnungsergebnis;
import de.muenchen.oss.sonar.backend.berechnung.domain.BerechnungsergebnisService;
import de.muenchen.oss.sonar.backend.berechnung.domain.Berechnungslauf;
import de.muenchen.oss.sonar.backend.berechnung.domain.BerechnungslaufService;
import de.muenchen.oss.sonar.backend.projekt.ProjektService;
import de.muenchen.oss.sonar.backend.security.AuthUtils;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Slf4j
@RequiredArgsConstructor
public class BerechnungService {

    private final ProjektService projektService;
    private final BerechnungsergebnisRepository berechnungsergebnisRepository;
    private final BerechnungsergebnisEntityMapper berechnungsergebnisEntityMapper;

    @Transactional
    public void createBerechnung(final Abrechnung abrechnung) {

        final Berechnungslauf berechnungslauf = BerechnungslaufService.berechne(
                projektService.getProjekt(abrechnung.projektId()),
                abrechnung,
                abrechnung.zeitraumBis(),
                null,
                AuthUtils.getUsername());

        final Berechnungsergebnis ergebnis = BerechnungsergebnisService.berechne(berechnungslauf);

        log.info("Create Berechnung of Abrechnung {} of Projekt {}: Flaechen {}, Ueberspannungen {}, Verwaltung {}, Gesamt {}",
                abrechnung.id(), abrechnung.projektId(), ergebnis.gebuehrFlaechen(), ergebnis.gebuehrUeberspannungen(),
                ergebnis.gebuehrVerwaltung(), ergebnis.gebuehrGesamt());
        berechnungsergebnisRepository.save(berechnungsergebnisEntityMapper.toEntity(abrechnung.id(), ergebnis));
    }
}
