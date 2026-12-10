package de.muenchen.oss.sonar.backend.berechnung;

import de.muenchen.oss.sonar.backend.berechnung.domain.Berechnungsergebnis;
import de.muenchen.oss.sonar.backend.berechnung.flaechen.BescheiddatenFlaeche;
import de.muenchen.oss.sonar.backend.berechnung.flaechen.BescheiddatenFlaechenposten;
import de.muenchen.oss.sonar.backend.berechnung.flaechen.BescheiddatenFlaechenverteilung;
import de.muenchen.oss.sonar.backend.berechnung.ueberspannungen.BescheiddatenUeberspannung;
import de.muenchen.oss.sonar.backend.berechnung.ueberspannungen.BescheiddatenUeberspannungsposten;
import de.muenchen.oss.sonar.backend.berechnung.ueberspannungen.Ueberspannungsadressabrechnung;
import java.util.UUID;
import org.mapstruct.CollectionMappingStrategy;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;
import org.mapstruct.ReportingPolicy;

@Mapper(collectionMappingStrategy = CollectionMappingStrategy.ADDER_PREFERRED, unmappedTargetPolicy = ReportingPolicy.ERROR)
public interface BerechnungEntityMapper {

    @Mapping(target = "id", ignore = true)
    @Mapping(target = "flaechenabschnitte", source = "berechnungsergebnis.bescheiddatenFlaechen")
    @Mapping(target = "ueberspannungsadressen", source = "berechnungsergebnis.abrechnungenUeberspannungen")
    BerechnungEntity toEntity(UUID abrechnungId, Berechnungsergebnis berechnungsergebnis);

    @Mapping(target = "id", ignore = true)
    BerechnungFlaechenabschnittEntity toEntity(BescheiddatenFlaeche bescheiddatenFlaeche);

    @Mapping(target = "id", ignore = true)
    BerechnungUeberspannungsadresseEntity toEntity(Ueberspannungsadressabrechnung ueberspannungsadressabrechnung);

    @Mapping(target = "id", ignore = true)
    BerechnungUeberspannungsabschnittEntity toEntity(BescheiddatenUeberspannung bescheiddatenUeberspannung);

    @Mapping(target = "id", ignore = true)
    BerechnungFlaechenpostenEntity toEntity(BescheiddatenFlaechenposten posten);

    @Mapping(target = "id", ignore = true)
    BerechnungFlaechenverteilungEntity toEntity(BescheiddatenFlaechenverteilung verteilung);

    @Mapping(target = "id", ignore = true)
    BerechnungMastpostenEntity toEntity(BescheiddatenUeberspannungsposten posten);

}
