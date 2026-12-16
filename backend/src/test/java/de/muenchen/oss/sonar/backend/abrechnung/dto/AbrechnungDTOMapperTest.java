package de.muenchen.oss.sonar.backend.abrechnung.dto;

import static org.assertj.core.api.Assertions.assertThat;

import de.muenchen.oss.sonar.backend.abrechnung.AbrechnungsArt;
import de.muenchen.oss.sonar.backend.abrechnung.ZustellungsbevollmaechtigterTyp;
import de.muenchen.oss.sonar.backend.abrechnung.domain.Abrechnung;
import de.muenchen.oss.sonar.backend.abrechnung.domain.AbrechnungMast;
import de.muenchen.oss.sonar.backend.abrechnung.domain.AbrechnungNutzungsobjekt;
import de.muenchen.oss.sonar.backend.abrechnung.domain.AbrechnungPosition;
import de.muenchen.oss.sonar.backend.abrechnung.domain.AbrechnungVersion;
import de.muenchen.oss.sonar.backend.abrechnung.domain.NutzungsobjektSuggestion;
import de.muenchen.oss.sonar.backend.common.Adressart;
import de.muenchen.oss.sonar.backend.common.Nutzung;
import de.muenchen.oss.sonar.backend.widerspruch.domain.Widerspruch;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.mapstruct.factory.Mappers;

class AbrechnungDTOMapperTest {

    private static final LocalDate VON = LocalDate.of(2026, 1, 1);
    private static final LocalDate BIS = LocalDate.of(2026, 3, 31);

    private final AbrechnungDTOMapper abrechnungDTOMapper = Mappers.getMapper(AbrechnungDTOMapper.class);

    @Nested
    class ToDTO {
        @Test
        void givenAbrechnung_thenReturnsCorrectDTO() {
            final AbrechnungPosition position = new AbrechnungPosition(UUID.randomUUID(), VON, BIS,
                    new BigDecimal("12.00"), new BigDecimal("3.00"), new BigDecimal("36.00"));
            final AbrechnungMast mast = new AbrechnungMast(UUID.randomUUID(), VON, BIS);
            final AbrechnungNutzungsobjekt nutzungsobjekt = new AbrechnungNutzungsobjekt(UUID.randomUUID(),
                    Adressart.FLURSTUECK, null, null, null, "1234/5", "Sendling", List.of(Nutzung.CONTAINER), null,
                    VON, BIS, null, "Bemerkung", true, List.of(position), List.of(mast));
            final Widerspruch widerspruch = new Widerspruch(UUID.randomUUID(), LocalDate.of(2026, 4, 1), null, null,
                    null, null, false, false, null);
            final Abrechnung abrechnung = new Abrechnung(UUID.randomUUID(), UUID.randomUUID(), 2, null, "1000000001", true,
                    "2000000002", ZustellungsbevollmaechtigterTyp.VORMUND, VON, BIS, AbrechnungsArt.ZWISCHENABRECHNUNG,
                    new BigDecimal("150.00"), widerspruch, true, List.of(nutzungsobjekt));

            final AbrechnungResponseDTO result = abrechnungDTOMapper.toDTO(abrechnung);

            assertThat(result.id()).isEqualTo(abrechnung.id());
            assertThat(result.projektId()).isEqualTo(abrechnung.projektId());
            assertThat(result.versionsnummer()).isEqualTo(2);
            assertThat(result.geschaeftspartnerId()).isEqualTo("1000000001");
            assertThat(result.zustellungsbevollmaechtigterGenutzt()).isTrue();
            assertThat(result.zustellungsbevollmaechtigterId()).isEqualTo("2000000002");
            assertThat(result.zustellungsbevollmaechtigterTyp()).isEqualTo(ZustellungsbevollmaechtigterTyp.VORMUND);
            assertThat(result.zeitraumVon()).isEqualTo(VON);
            assertThat(result.zeitraumBis()).isEqualTo(BIS);
            assertThat(result.abrechnungsArt()).isEqualTo(AbrechnungsArt.ZWISCHENABRECHNUNG);
            assertThat(result.verwaltungsgebuehr()).isEqualByComparingTo("150.00");
            assertThat(result.widerspruchVorhanden()).isTrue();
            assertThat(result.neuereVersionVorhanden()).isTrue();
            assertThat(result.nutzungsobjekte()).hasSize(1);

            final AbrechnungNutzungsobjektResponseDTO nutzungsobjektDTO = result.nutzungsobjekte().getFirst();
            assertThat(nutzungsobjektDTO.id()).isEqualTo(nutzungsobjekt.id());
            assertThat(nutzungsobjektDTO.art()).isEqualTo(Adressart.FLURSTUECK);
            assertThat(nutzungsobjektDTO.flurstueck()).isEqualTo("1234/5");
            assertThat(nutzungsobjektDTO.gemarkung()).isEqualTo("Sendling");
            assertThat(nutzungsobjektDTO.nutzungen()).containsExactly(Nutzung.CONTAINER);
            assertThat(nutzungsobjektDTO.tageUnerlaubteNutzung()).isEqualTo(90);
            assertThat(nutzungsobjektDTO.bemerkung()).isEqualTo("Bemerkung");
            assertThat(nutzungsobjektDTO.aufschlag50prozent()).isTrue();
            assertThat(nutzungsobjektDTO.positionen()).hasSize(1);

            final AbrechnungPositionResponseDTO positionDTO = nutzungsobjektDTO.positionen().getFirst();
            assertThat(positionDTO.id()).isEqualTo(position.id());
            assertThat(positionDTO.laenge()).isEqualByComparingTo("12.00");
            assertThat(positionDTO.breite()).isEqualByComparingTo("3.00");
            assertThat(positionDTO.flaeche()).isEqualByComparingTo("36.00");

            assertThat(nutzungsobjektDTO.masten()).hasSize(1);
            final AbrechnungMastResponseDTO mastDTO = nutzungsobjektDTO.masten().getFirst();
            assertThat(mastDTO.id()).isEqualTo(mast.id());
            assertThat(mastDTO.beginn()).isEqualTo(VON);
            assertThat(mastDTO.ende()).isEqualTo(BIS);
        }

        @Test
        void givenAbrechnungVersion_thenReturnsCorrectDTO() {
            final AbrechnungVersion abrechnungVersion = new AbrechnungVersion(UUID.randomUUID(), 2, UUID.randomUUID());

            final AbrechnungVersionResponseDTO result = abrechnungDTOMapper.toDTO(abrechnungVersion);

            assertThat(result.id()).isEqualTo(abrechnungVersion.id());
            assertThat(result.versionsnummer()).isEqualTo(2);
        }

        @Test
        void givenNutzungsobjektSuggestion_thenCarryItsVorgaengerProjektnummerAlong() {
            final AbrechnungNutzungsobjekt nutzungsobjekt = new AbrechnungNutzungsobjekt(
                    UUID.fromString("123e4567-e89b-12d3-a456-426614174001"), Adressart.ADRESSE, "Marienplatz", "8", null, null, null,
                    List.of(Nutzung.BAUZAUN), null, null, null, null, "Aus Projekt 2026-0001", true, List.of(), List.of());

            final NutzungsobjektResponseDTO result = abrechnungDTOMapper.toDTO(new NutzungsobjektSuggestion(nutzungsobjekt, "2026-0001"));

            assertThat(result.id()).isEqualTo(UUID.fromString("123e4567-e89b-12d3-a456-426614174001"));
            assertThat(result.adresse()).isEqualTo("Marienplatz");
            assertThat(result.bemerkung()).isEqualTo("Aus Projekt 2026-0001");
            assertThat(result.aufschlag50prozent()).isTrue();
            assertThat(result.projektnummer()).isEqualTo("2026-0001");
        }
    }

    @Nested
    class ToAbrechnung {
        @Test
        void givenRequestDTO_thenTakeTheProjektFromThePath() {
            final UUID projektId = UUID.randomUUID();
            final AbrechnungPositionRequestDTO positionDTO = new AbrechnungPositionRequestDTO(
                    VON, BIS, new BigDecimal("12.00"), new BigDecimal("3.00"), new BigDecimal("36.00"));
            final AbrechnungNutzungsobjektRequestDTO nutzungsobjektDTO = new AbrechnungNutzungsobjektRequestDTO(null,
                    Adressart.ADRESSE, "Marienplatz", "8", "12", null, null, List.of(Nutzung.BAUZAUN), null,
                    null, null, 12, null, false, List.of(positionDTO), List.of());
            final AbrechnungRequestDTO requestDTO = new AbrechnungRequestDTO("1000000001", false, null, null,
                    VON, BIS, AbrechnungsArt.ENDABRECHNUNG, new BigDecimal("150.00"), List.of(nutzungsobjektDTO));

            final Abrechnung result = abrechnungDTOMapper.toAbrechnung(projektId, requestDTO);

            assertThat(result.id()).isNull();
            assertThat(result.projektId()).isEqualTo(projektId);
            assertThat(result.geschaeftspartnerId()).isEqualTo("1000000001");
            assertThat(result.verwaltungsgebuehr()).isEqualByComparingTo("150.00");
            assertThat(result.isWiderspruchVorhanden()).isFalse();
            assertThat(result.neuereVersionVorhanden()).isFalse();
            assertThat(result.nutzungsobjekte()).hasSize(1);

            final AbrechnungNutzungsobjekt nutzungsobjekt = result.nutzungsobjekte().getFirst();
            assertThat(nutzungsobjekt.id()).isNull();
            assertThat(nutzungsobjekt.adresse()).isEqualTo("Marienplatz");
            assertThat(nutzungsobjekt.hausnummerVon()).isEqualTo("8");
            assertThat(nutzungsobjekt.hausnummerBis()).isEqualTo("12");
            assertThat(nutzungsobjekt.tageUnerlaubteNutzung()).isEqualTo(12);
            assertThat(nutzungsobjekt.positionen()).hasSize(1);
        }

        @Test
        void givenMasten_thenCarryThemIntoTheNutzungsobjekt() {
            final AbrechnungMastRequestDTO mastDTO = new AbrechnungMastRequestDTO(VON, BIS);
            final AbrechnungNutzungsobjektRequestDTO nutzungsobjektDTO = new AbrechnungNutzungsobjektRequestDTO(null,
                    Adressart.ADRESSE, "Marienplatz", "8", null, null, null, List.of(Nutzung.BAUZAUN), null,
                    null, null, null, null, false, List.of(), List.of(mastDTO));
            final AbrechnungRequestDTO requestDTO = new AbrechnungRequestDTO("1000000001", false, null, null,
                    VON, BIS, AbrechnungsArt.ENDABRECHNUNG, new BigDecimal("42"), List.of(nutzungsobjektDTO));

            final Abrechnung result = abrechnungDTOMapper.toAbrechnung(UUID.randomUUID(), requestDTO);

            final AbrechnungNutzungsobjekt nutzungsobjekt = result.nutzungsobjekte().getFirst();
            assertThat(nutzungsobjekt.positionen()).isEmpty();
            assertThat(nutzungsobjekt.masten()).hasSize(1);
            assertThat(nutzungsobjekt.masten().getFirst().id()).isNull();
            assertThat(nutzungsobjekt.masten().getFirst().beginn()).isEqualTo(VON);
            assertThat(nutzungsobjekt.masten().getFirst().ende()).isEqualTo(BIS);
        }

        @Test
        void givenPosition_thenKeepTheFlaecheAsGiven() {
            final AbrechnungPositionRequestDTO positionDTO = new AbrechnungPositionRequestDTO(
                    VON, BIS, new BigDecimal("1.15"), new BigDecimal("0.10"), new BigDecimal("5.00"));

            final AbrechnungPosition result = abrechnungDTOMapper.toAbrechnungPosition(positionDTO);

            assertThat(result.flaeche()).isEqualByComparingTo("5.00");
        }

        @Test
        void givenOnlyFlaeche_thenKeepItAsGiven() {
            final AbrechnungPositionRequestDTO positionDTO = new AbrechnungPositionRequestDTO(
                    VON, BIS, null, null, new BigDecimal("5.00"));

            final AbrechnungPosition result = abrechnungDTOMapper.toAbrechnungPosition(positionDTO);

            assertThat(result.laenge()).isNull();
            assertThat(result.breite()).isNull();
            assertThat(result.flaeche()).isEqualByComparingTo("5.00");
        }
    }
}
