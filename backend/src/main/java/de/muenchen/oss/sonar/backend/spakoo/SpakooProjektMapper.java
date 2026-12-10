package de.muenchen.oss.sonar.backend.spakoo;

import de.muenchen.oss.sonar.backend.common.Adressart;
import de.muenchen.oss.sonar.backend.common.Nutzung;
import de.muenchen.oss.sonar.backend.projekt.ProjektArt;
import de.muenchen.oss.sonar.backend.spakoo.api.KookvAdresseDto;
import de.muenchen.oss.sonar.backend.spakoo.api.KookvAdressenperiodeDto;
import de.muenchen.oss.sonar.backend.spakoo.api.KookvAntwortDto;
import de.muenchen.oss.sonar.backend.spakoo.api.KookvFlurstueckDto;
import de.muenchen.oss.sonar.backend.spakoo.api.KookvNutzungsartDto;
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

    public ProjektVorlageResponseDTO toProjektVorlage(final String projektnummer, final KookvAntwortDto kookv) {
        // SpaKoo sends a fixed number of slots and leaves the unused ones empty.
        final List<KookvAdressenperiodeDto> adressenperioden = Objects.requireNonNullElse(kookv.getAdressenperiode(), List.<KookvAdressenperiodeDto>of())
                .stream()
                .filter(periode -> toStrasse(periode.getAdresse()) != null || toFlurnummer(periode.getFlurstueck()) != null)
                .toList();

        // SpaKoo keeps the Nutzungsart per project, a Projekt keeps it per address. Every address gets the same set.
        final KookvNutzungsartDto nutzungsart = Objects.requireNonNullElseGet(kookv.getNutzungsart(), KookvNutzungsartDto::new);
        final List<Nutzung> nutzungen = toNutzungen(nutzungsart);
        final String nutzungSonstiges = nutzungen.contains(Nutzung.SONSTIGES) ? blankToNull(nutzungsart.getSonstigesText()) : null;
        final ProjektArt projektArt = nutzungen.contains(Nutzung.UEBERSPANNUNG) ? ProjektArt.UEBERSPANNUNG : ProjektArt.FLAECHE;

        final LocalDate abrechnungBeginn = toDate(kookv.getDatumBeginnVe());
        final LocalDate abrechnungEnde = toDate(kookv.getDatumEndeVe());

        final Stadtbezirk stadtbezirk = resolveStadtbezirk(adressenperioden);

        return new ProjektVorlageResponseDTO(
                projektnummer,
                projektArt,
                stadtbezirk,
                abrechnungBeginn,
                abrechnungEnde,
                adressenperioden.stream().map(periode -> toAdresse(periode, nutzungen, nutzungSonstiges)).toList());
    }

    private static Stadtbezirk resolveStadtbezirk(final List<KookvAdressenperiodeDto> adressenperioden) {
        final List<Stadtbezirk> stadtbezirke = adressenperioden.stream()
                .map(KookvAdressenperiodeDto::getStadtbezirk)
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

    private static ProjektVorlageAdresseResponseDTO toAdresse(final KookvAdressenperiodeDto periode, final List<Nutzung> nutzungen,
            final String nutzungSonstiges) {
        final KookvAdresseDto adresse = periode.getAdresse();
        final String strasse = toStrasse(adresse);
        if (adresse != null && strasse != null) {
            return new ProjektVorlageAdresseResponseDTO(Adressart.ADRESSE, strasse,
                    toHausnummer(adresse.getHnrVon(), adresse.getBuVon()),
                    toHausnummer(adresse.getHnrBis(), adresse.getBuBis()),
                    null, nutzungen, nutzungSonstiges);
        }
        // SpaKoo has no Gemarkung, so a Flurstück is taken over without one.
        return new ProjektVorlageAdresseResponseDTO(Adressart.FLURSTUECK, null, null, null, toFlurnummer(periode.getFlurstueck()), nutzungen,
                nutzungSonstiges);
    }

    private static String toStrasse(final KookvAdresseDto adresse) {
        return adresse == null ? null : blankToNull(adresse.getStrassenklartext());
    }

    private static String toFlurnummer(final KookvFlurstueckDto flurstueck) {
        return flurstueck == null ? null : blankToNull(flurstueck.getFlurnr());
    }

    private static String toHausnummer(final String nummer, final String buchstabe) {
        final String hausnummer = Objects.toString(nummer, "").strip().replaceFirst("^0+", "")
                + Objects.toString(buchstabe, "").strip();
        return hausnummer.isEmpty() ? null : hausnummer;
    }

    private static List<Nutzung> toNutzungen(final KookvNutzungsartDto nutzungsart) {
        return Objects.requireNonNullElse(nutzungsart.getCode(), List.<String>of()).stream()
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
