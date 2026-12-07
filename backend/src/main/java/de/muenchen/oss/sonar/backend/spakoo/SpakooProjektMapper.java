package de.muenchen.oss.sonar.backend.spakoo;

import de.muenchen.oss.sonar.backend.common.Adressart;
import de.muenchen.oss.sonar.backend.common.Nutzung;
import de.muenchen.oss.sonar.backend.spakoo.client.KookvResponse;
import de.muenchen.oss.sonar.backend.spakoo.client.KooprResponse;
import de.muenchen.oss.sonar.backend.spakoo.client.KooprResponse.Adressenperiode;
import de.muenchen.oss.sonar.backend.spakoo.dto.ProjektVorlageAdresseResponseDTO;
import de.muenchen.oss.sonar.backend.spakoo.dto.ProjektVorlageResponseDTO;
import de.muenchen.oss.sonar.backend.stadtbezirk.Stadtbezirk;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.Arrays;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

@Component
@Slf4j
public class SpakooProjektMapper {

    public ProjektVorlageResponseDTO toProjektVorlage(final String projektnummer, final KooprResponse koopr, final KookvResponse kookv) {
        final List<Adressenperiode> slots = koopr == null ? List.of() : koopr.adressenperioden();
        // SpaKoo sends a fixed number of slots and leaves the unused ones empty.
        final List<Adressenperiode> adressenperioden = slots.stream()
                .filter(periode -> toStrasse(periode) != null || toFlurnummer(periode) != null)
                .toList();

        // SpaKoo keeps the Nutzungsart per project, a Projekt keeps it per address. Every address gets the same set.
        final List<Nutzung> nutzungen = kookv == null ? List.of() : toNutzungen(kookv.nutzungsart());
        final String nutzungSonstiges = nutzungen.contains(Nutzung.SONSTIGES) ? blankToNull(kookv.nutzungsart().sonstigesText()) : null;

        final LocalDate abrechnungBeginn = kookv == null ? null : toDate(kookv.beginnVe());
        final LocalDate abrechnungEnde = kookv == null ? null : toDate(kookv.endeVe());

        return new ProjektVorlageResponseDTO(
                projektnummer,
                resolveStadtbezirk(adressenperioden),
                abrechnungBeginn,
                abrechnungEnde,
                adressenperioden.stream().map(periode -> toAdresse(periode, nutzungen, nutzungSonstiges)).toList());
    }

    private static Stadtbezirk resolveStadtbezirk(final List<Adressenperiode> adressenperioden) {
        final List<Stadtbezirk> stadtbezirke = adressenperioden.stream()
                .map(Adressenperiode::stadtbezirk)
                .map(SpakooProjektMapper::toStadtbezirk)
                .flatMap(Optional::stream)
                .distinct()
                .toList();
        if (stadtbezirke.isEmpty()) {
            return null;
        }
        if (stadtbezirke.size() > 1) {
            // SpaKoo keeps the Stadtbezirk per address, a Projekt has one. The first address decides.
            log.warn("Take {}, the first of the Stadtbezirke {} of the addresses from SpaKoo", stadtbezirke.getFirst(), stadtbezirke);
        }
        return stadtbezirke.getFirst();
    }

    private static Optional<Stadtbezirk> toStadtbezirk(final String nummer) {
        final String value = blankToNull(nummer);
        if (value == null || !value.matches("\\d{3}")) {
            return Optional.empty();
        }
        // SpaKoo writes the Stadtbezirk with three digits, the names of the Stadtbezirke carry two.
        final String prefix = "BEZIRK_" + value.substring(1);
        return Arrays.stream(Stadtbezirk.values()).filter(stadtbezirk -> stadtbezirk.name().startsWith(prefix)).findFirst();
    }

    private static ProjektVorlageAdresseResponseDTO toAdresse(final Adressenperiode periode, final List<Nutzung> nutzungen,
            final String nutzungSonstiges) {
        final String strasse = toStrasse(periode);
        if (strasse != null) {
            final Adressenperiode.Adresse adresse = periode.adresse();
            return new ProjektVorlageAdresseResponseDTO(Adressart.ADRESSE, strasse,
                    toHausnummer(adresse.hausnummerVon(), adresse.buchstabeVon()),
                    toHausnummer(adresse.hausnummerBis(), adresse.buchstabeBis()),
                    null, nutzungen, nutzungSonstiges);
        }
        // SpaKoo has no Gemarkung, so a Flurstück is taken over without one.
        return new ProjektVorlageAdresseResponseDTO(Adressart.FLURSTUECK, null, null, null, toFlurnummer(periode), nutzungen, nutzungSonstiges);
    }

    private static String toStrasse(final Adressenperiode periode) {
        return periode.adresse() == null ? null : blankToNull(periode.adresse().strassenklartext());
    }

    private static String toFlurnummer(final Adressenperiode periode) {
        return periode.flurstueck() == null ? null : blankToNull(periode.flurstueck().flurnummer());
    }

    private static String toHausnummer(final String nummer, final String buchstabe) {
        final String hausnummer = Objects.toString(nummer, "").strip().replaceFirst("^0+", "")
                + Objects.toString(buchstabe, "").strip();
        return hausnummer.isEmpty() ? null : hausnummer;
    }

    private static List<Nutzung> toNutzungen(final KookvResponse.Nutzungsart nutzungsart) {
        if (nutzungsart == null) {
            return List.of();
        }
        return nutzungsart.codes().stream()
                .map(SpakooProjektMapper::blankToNull)
                .filter(Objects::nonNull)
                .map(SpakooProjektMapper::findNutzung)
                .flatMap(Optional::stream)
                .toList();
    }

    private static Optional<Nutzung> findNutzung(final String code) {
        final Optional<Nutzung> nutzung = Nutzung.ofCode(code);
        if (nutzung.isEmpty()) {
            log.warn("Skip the unknown Nutzungsart code {} from SpaKoo", code);
        }
        return nutzung;
    }

    private static LocalDate toDate(final String datum) {
        final String value = blankToNull(datum);
        return value == null ? null : LocalDate.parse(value, DateTimeFormatter.BASIC_ISO_DATE);
    }

    private static String blankToNull(final String value) {
        return value == null || value.isBlank() ? null : value.strip();
    }

}
