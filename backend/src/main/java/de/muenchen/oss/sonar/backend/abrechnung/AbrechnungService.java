package de.muenchen.oss.sonar.backend.abrechnung;

import static de.muenchen.oss.sonar.backend.common.ExceptionMessageConstants.MSG_NEWER_VERSION_ALREADY_EXISTS;
import static de.muenchen.oss.sonar.backend.common.ExceptionMessageConstants.MSG_NOT_FOUND;
import static de.muenchen.oss.sonar.backend.common.ExceptionMessageConstants.MSG_VORGAENGER_WITHOUT_ABRECHNUNG;
import static de.muenchen.oss.sonar.backend.common.ExceptionMessageConstants.MSG_ZEITRAUM_VON_NOT_DAY_AFTER_VORGAENGER;

import de.muenchen.oss.sonar.backend.abrechnung.domain.Abrechnung;
import de.muenchen.oss.sonar.backend.abrechnung.domain.AbrechnungMast;
import de.muenchen.oss.sonar.backend.abrechnung.domain.AbrechnungNutzungsobjekt;
import de.muenchen.oss.sonar.backend.abrechnung.domain.AbrechnungPosition;
import de.muenchen.oss.sonar.backend.abrechnung.domain.AbrechnungVersion;
import de.muenchen.oss.sonar.backend.abrechnung.domain.Abrechnungsanschluss;
import de.muenchen.oss.sonar.backend.berechnung.BerechnungService;
import de.muenchen.oss.sonar.backend.berechnung.domain.Berechnungsergebnis;
import de.muenchen.oss.sonar.backend.berechnung.domain.VorgaengerProjekt;
import de.muenchen.oss.sonar.backend.common.BadRequestException;
import de.muenchen.oss.sonar.backend.common.ConflictException;
import de.muenchen.oss.sonar.backend.common.NotFoundException;
import de.muenchen.oss.sonar.backend.pdf.PdfService;
import de.muenchen.oss.sonar.backend.projekt.ProjektService;
import de.muenchen.oss.sonar.backend.projekt.ProjektZugriffService;
import de.muenchen.oss.sonar.backend.projekt.VorgaengerService;
import de.muenchen.oss.sonar.backend.projekt.domain.Projekt;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.EnumSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Slf4j
@SuppressWarnings("PMD.CouplingBetweenObjects")
@RequiredArgsConstructor
public class AbrechnungService {

    private static final AbrechnungSortBy DEFAULT_SORT_BY = AbrechnungSortBy.ZEITRAUM_VON;

    private static final Sort.Direction DEFAULT_DIRECTION = Sort.Direction.DESC;

    private static final String TIEBREAKER_ATTRIBUTE = "id";

    private static final int FIRST_VERSION_NUMBER = 1;

    private final AbrechnungRepository abrechnungRepository;
    private final ProjektService projektService;
    private final ProjektZugriffService projektZugriffService;
    private final VorgaengerService vorgaengerService;
    private final AbrechnungEntityMapper abrechnungEntityMapper;
    private final NutzungsobjektService nutzungsobjektService;
    private final BerechnungService berechnungService;
    private final PdfService pdfService;

    @Transactional(readOnly = true)
    public Page<Abrechnung> getAbrechnungenOfProjekt(final UUID projektId, final int pageNumber, final int pageSize,
            final List<AbrechnungSortBy> sortBy, final List<Sort.Direction> directions) {
        projektZugriffService.checkZugriffOnProjekt(projektId);
        final Sort sort = resolveSortWithInputOrDefaults(sortBy, directions);
        log.info("Get Abrechnungen of Projekt {} at Page {} with a PageSize of {} ordered by {}", projektId, pageNumber, pageSize, sort);
        final Pageable pageRequest = PageRequest.of(pageNumber, pageSize, sort);
        // The page holds the newest version of each Abrechnung, so none of them has a newer one.
        return abrechnungRepository.findNewestVersionsByProjektId(projektId, pageRequest)
                .map(abrechnungEntity -> toAbrechnung(abrechnungEntity, false));
    }

    private List<Abrechnung> getNewestAbrechnungenOfProjekt(final UUID projektId) {
        log.info("Get the newest Abrechnungen of Projekt {}", projektId);
        final Sort sort = Sort.by(Sort.Direction.ASC, AbrechnungSortBy.ZEITRAUM_VON.getEntityAttribute(), TIEBREAKER_ATTRIBUTE);
        return abrechnungRepository.findNewestVersionsByProjektId(projektId, Pageable.unpaged(sort))
                .map(abrechnungEntity -> toAbrechnung(abrechnungEntity, false))
                .getContent();
    }

    @Transactional(readOnly = true)
    public List<VorgaengerProjekt> getVorgaengerProjekte(final Projekt projekt) {
        return projekt.vorgaengerProjekte().stream()
                .map(vorgaengerProjekt -> new VorgaengerProjekt(vorgaengerProjekt.projektnummer(),
                        nutzungsobjekteOfNewestAbrechnungen(vorgaengerProjekt.id())))
                .toList();
    }

    private List<AbrechnungNutzungsobjekt> nutzungsobjekteOfNewestAbrechnungen(final UUID projektId) {
        return getNewestAbrechnungenOfProjekt(projektId).stream()
                .flatMap(abrechnung -> abrechnung.nutzungsobjekte().stream())
                .toList();
    }

    @Transactional(readOnly = true)
    public Abrechnung getAbrechnung(final UUID projektId, final UUID abrechnungId) {
        log.info("Get Abrechnung {} of Projekt {}", abrechnungId, projektId);
        projektZugriffService.checkZugriffOnProjekt(projektId);
        final AbrechnungEntity abrechnungEntity = abrechnungRepository.findByIdAndProjektId(abrechnungId, projektId)
                .orElseThrow(() -> new NotFoundException(String.format(MSG_NOT_FOUND, abrechnungId)));
        return toAbrechnung(abrechnungEntity, abrechnungRepository.existsByVorgaengerAbrechnungId(abrechnungId));
    }

    @Transactional(readOnly = true)
    public List<AbrechnungVersion> getVersionenOfAbrechnung(final UUID projektId, final UUID abrechnungId) {
        log.info("Get the versions of Abrechnung {} of Projekt {}", abrechnungId, projektId);
        projektZugriffService.checkZugriffOnProjekt(projektId);
        final List<AbrechnungVersion> versionenOfProjekt = abrechnungRepository.findByProjektId(projektId);
        final AbrechnungVersion angefragteVersion = versionenOfProjekt.stream()
                .filter(version -> version.id().equals(abrechnungId))
                .findFirst()
                .orElseThrow(() -> new NotFoundException(String.format(MSG_NOT_FOUND, abrechnungId)));

        final Deque<AbrechnungVersion> kette = new ArrayDeque<>();
        kette.add(angefragteVersion);

        AbrechnungVersion aeltere = vorgaengerOf(angefragteVersion, versionenOfProjekt);
        while (aeltere != null) {
            kette.addLast(aeltere);
            aeltere = vorgaengerOf(aeltere, versionenOfProjekt);
        }

        AbrechnungVersion neuere = nachfolgerOf(angefragteVersion, versionenOfProjekt);
        while (neuere != null) {
            kette.addFirst(neuere);
            neuere = nachfolgerOf(neuere, versionenOfProjekt);
        }

        return List.copyOf(kette);
    }

    private AbrechnungVersion vorgaengerOf(final AbrechnungVersion version, final List<AbrechnungVersion> versionen) {
        return versionen.stream()
                .filter(kandidat -> kandidat.id().equals(version.vorgaengerAbrechnungId()))
                .findFirst()
                .orElse(null);
    }

    private AbrechnungVersion nachfolgerOf(final AbrechnungVersion version, final List<AbrechnungVersion> versionen) {
        return versionen.stream()
                .filter(kandidat -> version.id().equals(kandidat.vorgaengerAbrechnungId()))
                .findFirst()
                .orElse(null);
    }

    @Transactional(readOnly = true)
    public Abrechnungsanschluss getAbrechnungsanschluss(final UUID projektId) {
        projektZugriffService.checkZugriffOnProjekt(projektId);
        log.info("Get the Abrechnungsanschluss of Projekt {}", projektId);
        final UUID vorgaengerProjektId = vorgaengerService.getVorgaengerProjektId(projektId);
        // Only the first Abrechnung of a Projekt continues where its Vorgaenger stops. Later ones and new versions start on any day.
        if (vorgaengerProjektId == null || abrechnungRepository.existsByProjektId(projektId)) {
            return new Abrechnungsanschluss(true, null);
        }
        final Pageable latestZeitraumBis = PageRequest.of(0, 1, Sort.by(Sort.Direction.DESC, AbrechnungSortBy.ZEITRAUM_BIS.getEntityAttribute()));
        return abrechnungRepository.findNewestVersionsByProjektId(vorgaengerProjektId, latestZeitraumBis).stream()
                .findFirst()
                .map(abrechnung -> new Abrechnungsanschluss(true, abrechnung.getZeitraumBis().plusDays(1)))
                .orElse(new Abrechnungsanschluss(false, null));
    }

    @Transactional
    public Abrechnung createAbrechnung(final Abrechnung abrechnung) {
        projektZugriffService.checkZugriffOnProjekt(abrechnung.projektId());
        checkContinuesVorgaengerProjekt(abrechnung);
        final AbrechnungEntity abrechnungEntity = toAbrechnungEntity(abrechnung);
        abrechnungEntity.setVersionsnummer(FIRST_VERSION_NUMBER);
        log.debug("Create Abrechnung {}", abrechnungEntity);
        return saveWithBerechnung(abrechnungEntity);
    }

    private void checkContinuesVorgaengerProjekt(final Abrechnung abrechnung) {
        final Abrechnungsanschluss abrechnungsanschluss = getAbrechnungsanschluss(abrechnung.projektId());
        if (!abrechnungsanschluss.anlegenMoeglich()) {
            throw new ConflictException(String.format(MSG_VORGAENGER_WITHOUT_ABRECHNUNG, abrechnung.projektId()));
        }
        if (abrechnungsanschluss.zeitraumVon() != null && !abrechnungsanschluss.zeitraumVon().equals(abrechnung.zeitraumVon())) {
            throw new BadRequestException(
                    String.format(MSG_ZEITRAUM_VON_NOT_DAY_AFTER_VORGAENGER, abrechnung.projektId(), abrechnungsanschluss.zeitraumVon()));
        }
    }

    /**
     * Only the latest version can be carried forward, so a Vorgänger that already has a Nachfolger is
     * refused. That keeps the versions of an Abrechnung a chain instead of a tree.
     */
    @Transactional
    public Abrechnung createNextVersion(final UUID vorgaengerAbrechnungId, final Abrechnung abrechnung) {
        projektZugriffService.checkZugriffOnProjekt(abrechnung.projektId());
        final AbrechnungEntity vorgaenger = abrechnungRepository.findByIdAndProjektId(vorgaengerAbrechnungId, abrechnung.projektId())
                .orElseThrow(() -> new NotFoundException(String.format(MSG_NOT_FOUND, vorgaengerAbrechnungId)));
        if (abrechnungRepository.existsByVorgaengerAbrechnungId(vorgaengerAbrechnungId)) {
            throw new ConflictException(String.format(MSG_NEWER_VERSION_ALREADY_EXISTS, vorgaengerAbrechnungId));
        }
        final AbrechnungEntity nextVersion = toAbrechnungEntity(abrechnung);
        nextVersion.setVersionsnummer(vorgaenger.getVersionsnummer() + 1);
        nextVersion.setVorgaengerAbrechnungId(vorgaengerAbrechnungId);
        log.debug("Create next version of Abrechnung {}: {}", vorgaengerAbrechnungId, nextVersion);
        return saveWithBerechnung(nextVersion);
    }

    private Abrechnung saveWithBerechnung(final AbrechnungEntity abrechnungEntity) {
        final Abrechnung savedAbrechnung = toAbrechnung(abrechnungRepository.save(abrechnungEntity), false);
        final Projekt projekt = projektService.getProjekt(savedAbrechnung.projektId());
        final Berechnungsergebnis ergebnis = berechnungService.calculateAndSave(projekt, savedAbrechnung, getVorgaengerProjekte(projekt));
        pdfService.createAndStoreBerechnungPdf(savedAbrechnung, ergebnis);
        return savedAbrechnung;
    }

    @Transactional(readOnly = true)
    public Abrechnung resolvePreexistingNutzungsobjekte(final Abrechnung abrechnung) {
        projektZugriffService.checkZugriffOnProjekt(abrechnung.projektId());
        final Map<UUID, NutzungsobjektEntity> selectedPreexistingNutzungsobjekte = nutzungsobjektService
                .selectedPreexistingNutzungsobjekte(abrechnung);
        final List<AbrechnungNutzungsobjekt> nutzungsobjekte = abrechnung.nutzungsobjekte().stream()
                .map(nutzungsobjekt -> nutzungsobjekt.id() == null
                        ? nutzungsobjekt
                        : abrechnungEntityMapper.toNutzungsobjekt(selectedPreexistingNutzungsobjekte.get(nutzungsobjekt.id()),
                                nutzungsobjekt.positionen(), nutzungsobjekt.masten()))
                .toList();
        return new Abrechnung(abrechnung.id(), abrechnung.projektId(), abrechnung.versionsnummer(),
                abrechnung.vorgaengerAbrechnungId(), abrechnung.geschaeftspartnerId(),
                abrechnung.zustellungsbevollmaechtigterGenutzt(), abrechnung.zustellungsbevollmaechtigterId(),
                abrechnung.zustellungsbevollmaechtigterTyp(), abrechnung.zeitraumVon(), abrechnung.zeitraumBis(),
                abrechnung.abrechnungsArt(), abrechnung.widerspruch(), abrechnung.neuereVersionVorhanden(),
                nutzungsobjekte);
    }

    private AbrechnungEntity toAbrechnungEntity(final Abrechnung abrechnung) {
        final Map<UUID, NutzungsobjektEntity> selectedPreexistingNutzungsobjekte = nutzungsobjektService
                .selectedPreexistingNutzungsobjekte(abrechnung);
        final AbrechnungEntity abrechnungEntity = abrechnungEntityMapper.toEntity(abrechnung);
        for (final AbrechnungNutzungsobjekt nutzungsobjekt : abrechnung.nutzungsobjekte()) {
            final NutzungsobjektEntity nutzungsobjektEntity = nutzungsobjekt.id() == null
                    ? abrechnungEntityMapper.toEntity(nutzungsobjekt)
                    : selectedPreexistingNutzungsobjekte.get(nutzungsobjekt.id());
            abrechnungEntity.addNutzungsobjekt(nutzungsobjektEntity);
            for (final AbrechnungPosition position : nutzungsobjekt.positionen()) {
                final AbrechnungPositionEntity positionEntity = abrechnungEntityMapper.toEntity(position);
                positionEntity.setNutzungsobjekt(nutzungsobjektEntity);
                abrechnungEntity.addPosition(positionEntity);
            }
            for (final AbrechnungMast mast : nutzungsobjekt.masten()) {
                final AbrechnungMastEntity mastEntity = abrechnungEntityMapper.toEntity(mast);
                mastEntity.setNutzungsobjekt(nutzungsobjektEntity);
                abrechnungEntity.addMast(mastEntity);
            }
        }
        return abrechnungEntity;
    }

    private Abrechnung toAbrechnung(final AbrechnungEntity abrechnungEntity, final boolean neuereVersionVorhanden) {
        return abrechnungEntityMapper.toAbrechnung(abrechnungEntity, neuereVersionVorhanden, toNutzungsobjekte(abrechnungEntity));
    }

    /**
     * Filters the Positionen and the Masten of this Abrechnung below the Nutzungsobjekt they name.
     * Several Abrechnungen bill the same Nutzungsobjekt, and each of them shows only its own.
     */
    private List<AbrechnungNutzungsobjekt> toNutzungsobjekte(final AbrechnungEntity abrechnungEntity) {
        final Map<UUID, List<AbrechnungPosition>> positionenJeNutzungsobjekt = abrechnungEntity.getPositionen().stream()
                .collect(Collectors.groupingBy(position -> position.getNutzungsobjekt().getId(),
                        Collectors.mapping(abrechnungEntityMapper::toPosition, Collectors.toList())));
        final Map<UUID, List<AbrechnungMast>> mastenJeNutzungsobjekt = abrechnungEntity.getMasten().stream()
                .collect(Collectors.groupingBy(mast -> mast.getNutzungsobjekt().getId(),
                        Collectors.mapping(abrechnungEntityMapper::toMast, Collectors.toList())));
        return abrechnungEntity.getNutzungsobjekte().stream()
                .map(nutzungsobjekt -> abrechnungEntityMapper.toNutzungsobjekt(nutzungsobjekt,
                        positionenJeNutzungsobjekt.getOrDefault(nutzungsobjekt.getId(), List.of()),
                        mastenJeNutzungsobjekt.getOrDefault(nutzungsobjekt.getId(), List.of())))
                .toList();
    }

    private Sort resolveSortWithInputOrDefaults(final List<AbrechnungSortBy> sortBy, final List<Sort.Direction> directions) {
        final List<AbrechnungSortBy> requestedColumns = sortBy == null ? List.of() : sortBy;
        final Set<AbrechnungSortBy> orderedColumns = EnumSet.noneOf(AbrechnungSortBy.class);
        final List<Sort.Order> orders = new ArrayList<>();
        for (int position = 0; position < requestedColumns.size(); position++) {
            final AbrechnungSortBy column = requestedColumns.get(position);
            if (column != null && orderedColumns.add(column)) {
                orders.add(new Sort.Order(directionAtPosition(directions, position), column.getEntityAttribute()));
            }
        }
        if (orders.isEmpty()) {
            orders.add(new Sort.Order(directionAtPosition(directions, 0), DEFAULT_SORT_BY.getEntityAttribute()));
        }
        orders.add(new Sort.Order(orders.getLast().getDirection(), TIEBREAKER_ATTRIBUTE));
        return Sort.by(orders);
    }

    private Sort.Direction directionAtPosition(final List<Sort.Direction> directions, final int position) {
        if (directions == null || position >= directions.size()) {
            return DEFAULT_DIRECTION;
        }
        final Sort.Direction direction = directions.get(position);
        return direction == null ? DEFAULT_DIRECTION : direction;
    }
}
