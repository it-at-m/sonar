package de.muenchen.oss.sonar.backend.berechnung;

import de.muenchen.oss.sonar.backend.berechnung.domain.Berechnungsergebnis;
import de.muenchen.oss.sonar.backend.berechnung.flaechen.BescheiddatenFlaeche;
import de.muenchen.oss.sonar.backend.berechnung.ueberspannungen.BescheiddatenUeberspannung;
import de.muenchen.oss.sonar.backend.berechnung.ueberspannungen.Ueberspannungsadressabrechnung;
import java.util.UUID;
import org.mapstruct.CollectionMappingStrategy;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;
import org.mapstruct.ReportingPolicy;

@Mapper(collectionMappingStrategy = CollectionMappingStrategy.ADDER_PREFERRED, unmappedTargetPolicy = ReportingPolicy.ERROR)
public interface BerechnungsergebnisEntityMapper {

    @Mapping(target = "id", ignore = true)
    @Mapping(target = "flaechenabschnitte", source = "berechnungsergebnis.bescheiddatenFlaechen")
    @Mapping(target = "ueberspannungsadressen", source = "berechnungsergebnis.abrechnungenUeberspannungen")
    BerechnungsergebnisEntity toEntity(UUID abrechnungId, Berechnungsergebnis berechnungsergebnis);

    @Mapping(target = "id", ignore = true)
    BerechnungFlaechenabschnittEntity toEntity(BescheiddatenFlaeche bescheiddatenFlaeche);

    @Mapping(target = "id", ignore = true)
    BerechnungUeberspannungsadresseEntity toEntity(Ueberspannungsadressabrechnung ueberspannungsadressabrechnung);

    @Mapping(target = "id", ignore = true)
    BerechnungUeberspannungsabschnittEntity toEntity(BescheiddatenUeberspannung bescheiddatenUeberspannung);

    @Mapping(target = "id", ignore = true)
    BerechnungFlaechenpostenEntity toEntity(BescheiddatenFlaeche.Posten posten);

    @Mapping(target = "id", ignore = true)
    BerechnungFlaechenverteilungEntity toEntity(BescheiddatenFlaeche.Verteilung verteilung);

    @Mapping(target = "id", ignore = true)
    BerechnungMastpostenEntity toEntity(BescheiddatenUeberspannung.Posten posten);

}
