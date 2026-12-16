package de.muenchen.oss.sonar.backend.abrechnung.dto;

import static org.assertj.core.api.Assertions.assertThat;

import de.muenchen.oss.sonar.backend.abrechnung.AbrechnungsArt;
import de.muenchen.oss.sonar.backend.abrechnung.ZustellungsbevollmaechtigterTyp;
import de.muenchen.oss.sonar.backend.common.Adressart;
import de.muenchen.oss.sonar.backend.common.Nutzung;
import jakarta.validation.ConstraintViolation;
import jakarta.validation.Validation;
import jakarta.validation.Validator;
import jakarta.validation.ValidatorFactory;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

/**
 * Verifies the constraints of the request DTOs, above all the cross-field ones which cannot be
 * expressed on a single field.
 */
class AbrechnungRequestDTOTest {

    private static final LocalDate VON = LocalDate.of(2026, 1, 1);
    private static final LocalDate BIS = LocalDate.of(2026, 3, 31);

    private static ValidatorFactory validatorFactory;
    private static Validator validator;

    @BeforeAll
    static void initValidator() {
        validatorFactory = Validation.buildDefaultValidatorFactory();
        validator = validatorFactory.getValidator();
    }

    @AfterAll
    static void closeValidator() {
        validatorFactory.close();
    }

    private static Set<String> messagesOf(final AbrechnungRequestDTO requestDTO) {
        return validator.validate(requestDTO).stream().map(ConstraintViolation::getMessage).collect(Collectors.toSet());
    }

    @Nested
    class Zeitraum {
        @Test
        void givenBisAfterVon_thenNoViolation() {
            final AbrechnungPositionRequestDTO position = new AbrechnungPositionRequestDTO(VON, BIS, new BigDecimal("12.00"),
                    new BigDecimal("3.00"), new BigDecimal("36.00"));
            final AbrechnungNutzungsobjektRequestDTO nutzungsobjekt = new AbrechnungNutzungsobjektRequestDTO(null,
                    Adressart.ADRESSE, "Marienplatz", "8", null, null, null, null, null, null, null, null, null, false, List.of(position), List.of());
            final AbrechnungRequestDTO requestDTO = new AbrechnungRequestDTO("1000000001", false, null, null, VON, BIS,
                    AbrechnungsArt.ENDABRECHNUNG, new BigDecimal("42"), List.of(nutzungsobjekt));

            assertThat(validator.validate(requestDTO)).isEmpty();
        }

        @Test
        void givenBisBeforeVon_thenViolation() {
            final AbrechnungPositionRequestDTO position = new AbrechnungPositionRequestDTO(VON, BIS, new BigDecimal("12.00"),
                    new BigDecimal("3.00"), new BigDecimal("36.00"));
            final AbrechnungNutzungsobjektRequestDTO nutzungsobjekt = new AbrechnungNutzungsobjektRequestDTO(null,
                    Adressart.ADRESSE, "Marienplatz", "8", null, null, null, null, null, null, null, null, null, false, List.of(position), List.of());
            final AbrechnungRequestDTO requestDTO = new AbrechnungRequestDTO("1000000001", false, null, null, BIS, VON,
                    AbrechnungsArt.ENDABRECHNUNG, new BigDecimal("42"), List.of(nutzungsobjekt));

            assertThat(messagesOf(requestDTO)).containsExactly("Das Ende des Zeitraums darf nicht vor dessen Beginn liegen.");
        }
    }

    @Nested
    class Verwaltungsgebuehr {
        @Test
        void givenVerwaltungsgebuehrOfZero_thenNoViolation() {
            final AbrechnungPositionRequestDTO position = new AbrechnungPositionRequestDTO(VON, BIS, new BigDecimal("12.00"),
                    new BigDecimal("3.00"), new BigDecimal("36.00"));
            final AbrechnungNutzungsobjektRequestDTO nutzungsobjekt = new AbrechnungNutzungsobjektRequestDTO(null,
                    Adressart.ADRESSE, "Marienplatz", "8", null, null, null, null, null, null, null, null, null, false, List.of(position), List.of());
            final AbrechnungRequestDTO requestDTO = new AbrechnungRequestDTO("1000000001", false, null, null, VON, BIS,
                    AbrechnungsArt.ENDABRECHNUNG, BigDecimal.ZERO, List.of(nutzungsobjekt));

            assertThat(validator.validate(requestDTO)).isEmpty();
        }

        @Test
        void givenNoVerwaltungsgebuehr_thenViolation() {
            final AbrechnungPositionRequestDTO position = new AbrechnungPositionRequestDTO(VON, BIS, new BigDecimal("12.00"),
                    new BigDecimal("3.00"), new BigDecimal("36.00"));
            final AbrechnungNutzungsobjektRequestDTO nutzungsobjekt = new AbrechnungNutzungsobjektRequestDTO(null,
                    Adressart.ADRESSE, "Marienplatz", "8", null, null, null, null, null, null, null, null, null, false, List.of(position), List.of());
            final AbrechnungRequestDTO requestDTO = new AbrechnungRequestDTO("1000000001", false, null, null, VON, BIS,
                    AbrechnungsArt.ENDABRECHNUNG, null, List.of(nutzungsobjekt));

            assertThat(validator.validate(requestDTO)).hasSize(1);
        }

        @Test
        void givenNegativeVerwaltungsgebuehr_thenViolation() {
            final AbrechnungPositionRequestDTO position = new AbrechnungPositionRequestDTO(VON, BIS, new BigDecimal("12.00"),
                    new BigDecimal("3.00"), new BigDecimal("36.00"));
            final AbrechnungNutzungsobjektRequestDTO nutzungsobjekt = new AbrechnungNutzungsobjektRequestDTO(null,
                    Adressart.ADRESSE, "Marienplatz", "8", null, null, null, null, null, null, null, null, null, false, List.of(position), List.of());
            final AbrechnungRequestDTO requestDTO = new AbrechnungRequestDTO("1000000001", false, null, null, VON, BIS,
                    AbrechnungsArt.ENDABRECHNUNG, new BigDecimal("-0.01"), List.of(nutzungsobjekt));

            assertThat(validator.validate(requestDTO)).hasSize(1);
        }

        @Test
        void givenFractionOfACent_thenViolation() {
            final AbrechnungPositionRequestDTO position = new AbrechnungPositionRequestDTO(VON, BIS, new BigDecimal("12.00"),
                    new BigDecimal("3.00"), new BigDecimal("36.00"));
            final AbrechnungNutzungsobjektRequestDTO nutzungsobjekt = new AbrechnungNutzungsobjektRequestDTO(null,
                    Adressart.ADRESSE, "Marienplatz", "8", null, null, null, null, null, null, null, null, null, false, List.of(position), List.of());
            final AbrechnungRequestDTO requestDTO = new AbrechnungRequestDTO("1000000001", false, null, null, VON, BIS,
                    AbrechnungsArt.ENDABRECHNUNG, new BigDecimal("42.005"), List.of(nutzungsobjekt));

            assertThat(validator.validate(requestDTO)).hasSize(1);
        }

        @Test
        void givenHighestVerwaltungsgebuehr_thenNoViolation() {
            final AbrechnungPositionRequestDTO position = new AbrechnungPositionRequestDTO(VON, BIS, new BigDecimal("12.00"),
                    new BigDecimal("3.00"), new BigDecimal("36.00"));
            final AbrechnungNutzungsobjektRequestDTO nutzungsobjekt = new AbrechnungNutzungsobjektRequestDTO(null,
                    Adressart.ADRESSE, "Marienplatz", "8", null, null, null, null, null, null, null, null, null, false, List.of(position), List.of());
            final AbrechnungRequestDTO requestDTO = new AbrechnungRequestDTO("1000000001", false, null, null, VON, BIS,
                    AbrechnungsArt.ENDABRECHNUNG, new BigDecimal("999.99"), List.of(nutzungsobjekt));

            assertThat(validator.validate(requestDTO)).isEmpty();
        }

        @Test
        void givenVerwaltungsgebuehrOfThousand_thenViolation() {
            final AbrechnungPositionRequestDTO position = new AbrechnungPositionRequestDTO(VON, BIS, new BigDecimal("12.00"),
                    new BigDecimal("3.00"), new BigDecimal("36.00"));
            final AbrechnungNutzungsobjektRequestDTO nutzungsobjekt = new AbrechnungNutzungsobjektRequestDTO(null,
                    Adressart.ADRESSE, "Marienplatz", "8", null, null, null, null, null, null, null, null, null, false, List.of(position), List.of());
            final AbrechnungRequestDTO requestDTO = new AbrechnungRequestDTO("1000000001", false, null, null, VON, BIS,
                    AbrechnungsArt.ENDABRECHNUNG, new BigDecimal("1000.00"), List.of(nutzungsobjekt));

            assertThat(validator.validate(requestDTO)).hasSize(1);
        }
    }

    @Nested
    class Zustellungsbevollmaechtigter {
        @Test
        void givenGenutztWithIdAndTyp_thenNoViolation() {
            final AbrechnungPositionRequestDTO position = new AbrechnungPositionRequestDTO(VON, BIS, new BigDecimal("12.00"),
                    new BigDecimal("3.00"), new BigDecimal("36.00"));
            final AbrechnungNutzungsobjektRequestDTO nutzungsobjekt = new AbrechnungNutzungsobjektRequestDTO(null,
                    Adressart.ADRESSE, "Marienplatz", "8", null, null, null, null, null, null, null, null, null, false, List.of(position), List.of());
            final AbrechnungRequestDTO requestDTO = new AbrechnungRequestDTO("1000000001", true, "2000000002",
                    ZustellungsbevollmaechtigterTyp.VORMUND, VON, BIS, AbrechnungsArt.ENDABRECHNUNG, new BigDecimal("42"), List.of(nutzungsobjekt));

            assertThat(validator.validate(requestDTO)).isEmpty();
        }

        @Test
        void givenGenutztWithoutIdAndTyp_thenViolation() {
            final AbrechnungPositionRequestDTO position = new AbrechnungPositionRequestDTO(VON, BIS, new BigDecimal("12.00"),
                    new BigDecimal("3.00"), new BigDecimal("36.00"));
            final AbrechnungNutzungsobjektRequestDTO nutzungsobjekt = new AbrechnungNutzungsobjektRequestDTO(null,
                    Adressart.ADRESSE, "Marienplatz", "8", null, null, null, null, null, null, null, null, null, false, List.of(position), List.of());
            final AbrechnungRequestDTO requestDTO = new AbrechnungRequestDTO("1000000001", true, null, null, VON, BIS,
                    AbrechnungsArt.ENDABRECHNUNG, new BigDecimal("42"), List.of(nutzungsobjekt));

            assertThat(messagesOf(requestDTO)).containsExactly("Zu einem Zustellungsbevollmächtigten sind ID und Typ anzugeben.");
        }

        @Test
        void givenLeftoverIdWithoutGenutzt_thenViolation() {
            final AbrechnungPositionRequestDTO position = new AbrechnungPositionRequestDTO(VON, BIS, new BigDecimal("12.00"),
                    new BigDecimal("3.00"), new BigDecimal("36.00"));
            final AbrechnungNutzungsobjektRequestDTO nutzungsobjekt = new AbrechnungNutzungsobjektRequestDTO(null,
                    Adressart.ADRESSE, "Marienplatz", "8", null, null, null, null, null, null, null, null, null, false, List.of(position), List.of());
            final AbrechnungRequestDTO requestDTO = new AbrechnungRequestDTO("1000000001", false, "2000000002", null, VON, BIS,
                    AbrechnungsArt.ENDABRECHNUNG, new BigDecimal("42"), List.of(nutzungsobjekt));

            assertThat(messagesOf(requestDTO)).containsExactly("Ohne Zustellungsbevollmächtigten sind weder ID noch Typ anzugeben.");
        }
    }

    @Nested
    class AdressartAdresse {
        @Test
        void givenAdresseWithHausnummer_thenNoViolation() {
            final AbrechnungPositionRequestDTO position = new AbrechnungPositionRequestDTO(VON, BIS, new BigDecimal("12.00"),
                    new BigDecimal("3.00"), new BigDecimal("36.00"));
            final AbrechnungNutzungsobjektRequestDTO nutzungsobjekt = new AbrechnungNutzungsobjektRequestDTO(null,
                    Adressart.ADRESSE, "Marienplatz", "8", null, null, null, null, null, null, null, null, null, false, List.of(position), List.of());
            final AbrechnungRequestDTO requestDTO = new AbrechnungRequestDTO("1000000001", false, null, null, VON, BIS,
                    AbrechnungsArt.ENDABRECHNUNG, new BigDecimal("42"), List.of(nutzungsobjekt));

            assertThat(validator.validate(requestDTO)).isEmpty();
        }

        @Test
        void givenAdresseWithoutHausnummer_thenViolation() {
            final AbrechnungPositionRequestDTO position = new AbrechnungPositionRequestDTO(VON, BIS, new BigDecimal("12.00"),
                    new BigDecimal("3.00"), new BigDecimal("36.00"));
            final AbrechnungNutzungsobjektRequestDTO nutzungsobjekt = new AbrechnungNutzungsobjektRequestDTO(null,
                    Adressart.ADRESSE, "Marienplatz", null, null, null, null, null, null, null, null, null, null, false, List.of(position), List.of());
            final AbrechnungRequestDTO requestDTO = new AbrechnungRequestDTO("1000000001", false, null, null, VON, BIS,
                    AbrechnungsArt.ENDABRECHNUNG, new BigDecimal("42"), List.of(nutzungsobjekt));

            assertThat(messagesOf(requestDTO)).containsExactly("Zu einer Adresse sind Adresse und Hausnummer von anzugeben.");
        }

        @Test
        void givenAdresseWithGemarkung_thenViolation() {
            final AbrechnungPositionRequestDTO position = new AbrechnungPositionRequestDTO(VON, BIS, new BigDecimal("12.00"),
                    new BigDecimal("3.00"), new BigDecimal("36.00"));
            final AbrechnungNutzungsobjektRequestDTO nutzungsobjekt = new AbrechnungNutzungsobjektRequestDTO(null,
                    Adressart.ADRESSE, "Marienplatz", "8", null, null, "Sendling", null, null, null, null, null, null, false, List.of(position), List.of());
            final AbrechnungRequestDTO requestDTO = new AbrechnungRequestDTO("1000000001", false, null, null, VON, BIS,
                    AbrechnungsArt.ENDABRECHNUNG, new BigDecimal("42"), List.of(nutzungsobjekt));

            assertThat(messagesOf(requestDTO)).containsExactly("Zu einer Adresse sind weder Flurstück noch Gemarkung anzugeben.");
        }

        @Test
        void givenAdresseWithHausnummerSpan_thenNoViolation() {
            final AbrechnungPositionRequestDTO position = new AbrechnungPositionRequestDTO(VON, BIS, new BigDecimal("12.00"),
                    new BigDecimal("3.00"), new BigDecimal("36.00"));
            final AbrechnungNutzungsobjektRequestDTO nutzungsobjekt = new AbrechnungNutzungsobjektRequestDTO(null,
                    Adressart.ADRESSE, "Marienplatz", "8", "12", null, null, null, null, null, null, null, null, false, List.of(position), List.of());
            final AbrechnungRequestDTO requestDTO = new AbrechnungRequestDTO("1000000001", false, null, null, VON, BIS,
                    AbrechnungsArt.ENDABRECHNUNG, new BigDecimal("42"), List.of(nutzungsobjekt));

            assertThat(validator.validate(requestDTO)).isEmpty();
        }
    }

    @Nested
    class AdressartFlurstueck {
        @Test
        void givenFlurstueckWithGemarkung_thenNoViolation() {
            final AbrechnungPositionRequestDTO position = new AbrechnungPositionRequestDTO(VON, BIS, new BigDecimal("12.00"),
                    new BigDecimal("3.00"), new BigDecimal("36.00"));
            final AbrechnungNutzungsobjektRequestDTO nutzungsobjekt = new AbrechnungNutzungsobjektRequestDTO(null,
                    Adressart.FLURSTUECK, null, null, null, "1234/5", "Sendling", null, null, null, null, null, null, false, List.of(position), List.of());
            final AbrechnungRequestDTO requestDTO = new AbrechnungRequestDTO("1000000001", false, null, null, VON, BIS,
                    AbrechnungsArt.ENDABRECHNUNG, new BigDecimal("42"), List.of(nutzungsobjekt));

            assertThat(validator.validate(requestDTO)).isEmpty();
        }

        @Test
        void givenFlurstueckWithoutGemarkung_thenViolation() {
            final AbrechnungPositionRequestDTO position = new AbrechnungPositionRequestDTO(VON, BIS, new BigDecimal("12.00"),
                    new BigDecimal("3.00"), new BigDecimal("36.00"));
            final AbrechnungNutzungsobjektRequestDTO nutzungsobjekt = new AbrechnungNutzungsobjektRequestDTO(null,
                    Adressart.FLURSTUECK, null, null, null, "1234/5", null, null, null, null, null, null, null, false, List.of(position), List.of());
            final AbrechnungRequestDTO requestDTO = new AbrechnungRequestDTO("1000000001", false, null, null, VON, BIS,
                    AbrechnungsArt.ENDABRECHNUNG, new BigDecimal("42"), List.of(nutzungsobjekt));

            assertThat(messagesOf(requestDTO)).containsExactly("Zu einem Flurstück sind Flurstück und Gemarkung anzugeben.");
        }

        @Test
        void givenFlurstueckWithAdresse_thenViolation() {
            final AbrechnungPositionRequestDTO position = new AbrechnungPositionRequestDTO(VON, BIS, new BigDecimal("12.00"),
                    new BigDecimal("3.00"), new BigDecimal("36.00"));
            final AbrechnungNutzungsobjektRequestDTO nutzungsobjekt = new AbrechnungNutzungsobjektRequestDTO(null,
                    Adressart.FLURSTUECK, "Marienplatz", null, null, "1234/5", "Sendling", null, null, null, null, null, null, false,
                    List.of(position), List.of());
            final AbrechnungRequestDTO requestDTO = new AbrechnungRequestDTO("1000000001", false, null, null, VON, BIS,
                    AbrechnungsArt.ENDABRECHNUNG, new BigDecimal("42"), List.of(nutzungsobjekt));

            assertThat(messagesOf(requestDTO)).containsExactly("Zu einem Flurstück sind weder Adresse noch Hausnummern anzugeben.");
        }
    }

    @Nested
    class UnerlaubteNutzung {
        @Test
        void givenOnlyBeginn_thenViolation() {
            final AbrechnungPositionRequestDTO position = new AbrechnungPositionRequestDTO(VON, BIS, new BigDecimal("12.00"),
                    new BigDecimal("3.00"), new BigDecimal("36.00"));
            final AbrechnungNutzungsobjektRequestDTO nutzungsobjekt = new AbrechnungNutzungsobjektRequestDTO(null,
                    Adressart.ADRESSE, "Marienplatz", "8", null, null, null, null, null, VON, null, null, null, false, List.of(position), List.of());
            final AbrechnungRequestDTO requestDTO = new AbrechnungRequestDTO("1000000001", false, null, null, VON, BIS,
                    AbrechnungsArt.ENDABRECHNUNG, new BigDecimal("42"), List.of(nutzungsobjekt));

            assertThat(messagesOf(requestDTO)).containsExactly("Der Zeitraum der unerlaubten Nutzung ist mit Beginn und Ende anzugeben.");
        }

        @Test
        void givenZeitraumAndTage_thenViolation() {
            final AbrechnungPositionRequestDTO position = new AbrechnungPositionRequestDTO(VON, BIS, new BigDecimal("12.00"),
                    new BigDecimal("3.00"), new BigDecimal("36.00"));
            final AbrechnungNutzungsobjektRequestDTO nutzungsobjekt = new AbrechnungNutzungsobjektRequestDTO(null,
                    Adressart.ADRESSE, "Marienplatz", "8", null, null, null, null, null, VON, BIS, 12, null, false, List.of(position), List.of());
            final AbrechnungRequestDTO requestDTO = new AbrechnungRequestDTO("1000000001", false, null, null, VON, BIS,
                    AbrechnungsArt.ENDABRECHNUNG, new BigDecimal("42"), List.of(nutzungsobjekt));

            assertThat(messagesOf(requestDTO))
                    .containsExactly("Bitte entweder den Zeitraum oder die Anzahl der Tage der unerlaubten Nutzung angeben.");
        }
    }

    @Nested
    class Positionen {
        @Test
        void givenInvertedPositionZeitraum_thenViolation() {
            final AbrechnungPositionRequestDTO position = new AbrechnungPositionRequestDTO(BIS, VON, new BigDecimal("12.00"),
                    new BigDecimal("3.00"), new BigDecimal("36.00"));
            final AbrechnungNutzungsobjektRequestDTO nutzungsobjekt = new AbrechnungNutzungsobjektRequestDTO(null,
                    Adressart.ADRESSE, "Marienplatz", "8", null, null, null, null, null, null, null, null, null, false, List.of(position), List.of());
            final AbrechnungRequestDTO requestDTO = new AbrechnungRequestDTO("1000000001", false, null, null, VON, BIS,
                    AbrechnungsArt.ENDABRECHNUNG, new BigDecimal("42"), List.of(nutzungsobjekt));

            assertThat(messagesOf(requestDTO)).containsExactly("Das Ende einer Position darf nicht vor deren Beginn liegen.");
        }

        @Test
        void givenLaengeOfZero_thenViolation() {
            final AbrechnungPositionRequestDTO position = new AbrechnungPositionRequestDTO(VON, BIS, BigDecimal.ZERO,
                    new BigDecimal("3.00"), new BigDecimal("36.00"));
            final AbrechnungNutzungsobjektRequestDTO nutzungsobjekt = new AbrechnungNutzungsobjektRequestDTO(null,
                    Adressart.ADRESSE, "Marienplatz", "8", null, null, null, null, null, null, null, null, null, false, List.of(position), List.of());
            final AbrechnungRequestDTO requestDTO = new AbrechnungRequestDTO("1000000001", false, null, null, VON, BIS,
                    AbrechnungsArt.ENDABRECHNUNG, new BigDecimal("42"), List.of(nutzungsobjekt));

            assertThat(validator.validate(requestDTO)).hasSize(1);
        }

        @Test
        void givenFlaecheOfZero_thenViolation() {
            final AbrechnungPositionRequestDTO position = new AbrechnungPositionRequestDTO(VON, BIS, new BigDecimal("12.00"),
                    new BigDecimal("3.00"), BigDecimal.ZERO);
            final AbrechnungNutzungsobjektRequestDTO nutzungsobjekt = new AbrechnungNutzungsobjektRequestDTO(null,
                    Adressart.ADRESSE, "Marienplatz", "8", null, null, null, null, null, null, null, null, null, false, List.of(position), List.of());
            final AbrechnungRequestDTO requestDTO = new AbrechnungRequestDTO("1000000001", false, null, null, VON, BIS,
                    AbrechnungsArt.ENDABRECHNUNG, new BigDecimal("42"), List.of(nutzungsobjekt));

            assertThat(validator.validate(requestDTO)).hasSize(1);
        }

        @Test
        void givenLaengeAboveTheColumn_thenViolation() {
            final AbrechnungPositionRequestDTO position = new AbrechnungPositionRequestDTO(VON, BIS, new BigDecimal("10000000000.00"),
                    new BigDecimal("3.00"), new BigDecimal("36.00"));
            final AbrechnungNutzungsobjektRequestDTO nutzungsobjekt = new AbrechnungNutzungsobjektRequestDTO(null,
                    Adressart.ADRESSE, "Marienplatz", "8", null, null, null, null, null, null, null, null, null, false, List.of(position), List.of());
            final AbrechnungRequestDTO requestDTO = new AbrechnungRequestDTO("1000000001", false, null, null, VON, BIS,
                    AbrechnungsArt.ENDABRECHNUNG, new BigDecimal("42"), List.of(nutzungsobjekt));

            assertThat(validator.validate(requestDTO)).hasSize(1);
        }
    }

    @Nested
    class Flaeche {
        @Test
        void givenOnlyFlaeche_thenNoViolation() {
            final AbrechnungPositionRequestDTO position = new AbrechnungPositionRequestDTO(VON, BIS, null, null,
                    new BigDecimal("36.00"));
            final AbrechnungNutzungsobjektRequestDTO nutzungsobjekt = new AbrechnungNutzungsobjektRequestDTO(null,
                    Adressart.ADRESSE, "Marienplatz", "8", null, null, null, null, null, null, null, null, null, false, List.of(position), List.of());
            final AbrechnungRequestDTO requestDTO = new AbrechnungRequestDTO("1000000001", false, null, null, VON, BIS,
                    AbrechnungsArt.ENDABRECHNUNG, new BigDecimal("42"), List.of(nutzungsobjekt));

            assertThat(validator.validate(requestDTO)).isEmpty();
        }

        @Test
        void givenNoFlaeche_thenViolation() {
            final AbrechnungPositionRequestDTO position = new AbrechnungPositionRequestDTO(VON, BIS, null, null, null);
            final AbrechnungNutzungsobjektRequestDTO nutzungsobjekt = new AbrechnungNutzungsobjektRequestDTO(null,
                    Adressart.ADRESSE, "Marienplatz", "8", null, null, null, null, null, null, null, null, null, false, List.of(position), List.of());
            final AbrechnungRequestDTO requestDTO = new AbrechnungRequestDTO("1000000001", false, null, null, VON, BIS,
                    AbrechnungsArt.ENDABRECHNUNG, new BigDecimal("42"), List.of(nutzungsobjekt));

            assertThat(validator.validate(requestDTO)).hasSize(1);
        }
    }

    @Nested
    class NutzungSonstiges {
        @Test
        void givenSonstigesWithBeschreibung_thenNoViolation() {
            final AbrechnungPositionRequestDTO position = new AbrechnungPositionRequestDTO(VON, BIS, new BigDecimal("12.00"),
                    new BigDecimal("3.00"), new BigDecimal("36.00"));
            final AbrechnungNutzungsobjektRequestDTO nutzungsobjekt = new AbrechnungNutzungsobjektRequestDTO(null,
                    Adressart.ADRESSE, "Marienplatz", "8", null, null, null, List.of(Nutzung.SONSTIGES), "Gerüst über dem Gehweg", null, null, null,
                    null, false, List.of(position), List.of());
            final AbrechnungRequestDTO requestDTO = new AbrechnungRequestDTO("1000000001", false, null, null, VON, BIS,
                    AbrechnungsArt.ENDABRECHNUNG, new BigDecimal("42"), List.of(nutzungsobjekt));

            assertThat(validator.validate(requestDTO)).isEmpty();
        }

        @Test
        void givenAndereNutzungWithBeschreibung_thenViolation() {
            final AbrechnungPositionRequestDTO position = new AbrechnungPositionRequestDTO(VON, BIS, new BigDecimal("12.00"),
                    new BigDecimal("3.00"), new BigDecimal("36.00"));
            final AbrechnungNutzungsobjektRequestDTO nutzungsobjekt = new AbrechnungNutzungsobjektRequestDTO(null,
                    Adressart.ADRESSE, "Marienplatz", "8", null, null, null, List.of(Nutzung.BAUZAUN), "Gerüst über dem Gehweg", null, null, null,
                    null, false, List.of(position), List.of());
            final AbrechnungRequestDTO requestDTO = new AbrechnungRequestDTO("1000000001", false, null, null, VON, BIS,
                    AbrechnungsArt.ENDABRECHNUNG, new BigDecimal("42"), List.of(nutzungsobjekt));

            assertThat(messagesOf(requestDTO)).containsExactly("Eine Beschreibung der Nutzung ist nur zu Sonstiges anzugeben.");
        }
    }

    @Nested
    class Masten {
        @Test
        void givenOnlyMasten_thenNoViolation() {
            final AbrechnungMastRequestDTO mast = new AbrechnungMastRequestDTO(VON, BIS);
            final AbrechnungNutzungsobjektRequestDTO nutzungsobjekt = new AbrechnungNutzungsobjektRequestDTO(null,
                    Adressart.ADRESSE, "Marienplatz", "8", null, null, null, null, null, null, null, null, null, false, List.of(),
                    List.of(mast));
            final AbrechnungRequestDTO requestDTO = new AbrechnungRequestDTO("1000000001", false, null, null, VON, BIS,
                    AbrechnungsArt.ENDABRECHNUNG, new BigDecimal("42"), List.of(nutzungsobjekt));

            assertThat(validator.validate(requestDTO)).isEmpty();
        }

        @Test
        void givenInvertedMastZeitraum_thenViolation() {
            final AbrechnungMastRequestDTO mast = new AbrechnungMastRequestDTO(BIS, VON);
            final AbrechnungNutzungsobjektRequestDTO nutzungsobjekt = new AbrechnungNutzungsobjektRequestDTO(null,
                    Adressart.ADRESSE, "Marienplatz", "8", null, null, null, null, null, null, null, null, null, false, List.of(),
                    List.of(mast));
            final AbrechnungRequestDTO requestDTO = new AbrechnungRequestDTO("1000000001", false, null, null, VON, BIS,
                    AbrechnungsArt.ENDABRECHNUNG, new BigDecimal("42"), List.of(nutzungsobjekt));

            assertThat(messagesOf(requestDTO)).containsExactly("Das Ende eines Masten darf nicht vor dessen Beginn liegen.");
        }

        @Test
        void givenMastWithoutEnde_thenViolation() {
            final AbrechnungMastRequestDTO mast = new AbrechnungMastRequestDTO(VON, null);
            final AbrechnungNutzungsobjektRequestDTO nutzungsobjekt = new AbrechnungNutzungsobjektRequestDTO(null,
                    Adressart.ADRESSE, "Marienplatz", "8", null, null, null, null, null, null, null, null, null, false, List.of(),
                    List.of(mast));
            final AbrechnungRequestDTO requestDTO = new AbrechnungRequestDTO("1000000001", false, null, null, VON, BIS,
                    AbrechnungsArt.ENDABRECHNUNG, new BigDecimal("42"), List.of(nutzungsobjekt));

            assertThat(validator.validate(requestDTO)).hasSize(1);
        }
    }

    @Nested
    class Nutzungsobjekte {
        @Test
        void givenNoNutzungsobjekte_thenViolation() {
            final AbrechnungRequestDTO requestDTO = new AbrechnungRequestDTO("1000000001", false, null, null, VON, BIS,
                    AbrechnungsArt.ENDABRECHNUNG, new BigDecimal("42"), List.of());

            assertThat(validator.validate(requestDTO)).hasSize(1);
        }

        @Test
        void givenTwoDifferentNutzungsobjekte_thenNoViolation() {
            final AbrechnungPositionRequestDTO erstePosition = new AbrechnungPositionRequestDTO(VON, BIS, new BigDecimal("12.00"),
                    new BigDecimal("3.00"), new BigDecimal("36.00"));
            final AbrechnungNutzungsobjektRequestDTO erstesNutzungsobjekt = new AbrechnungNutzungsobjektRequestDTO(UUID.randomUUID(),
                    Adressart.ADRESSE, "Marienplatz", "8", null, null, null, null, null, null, null, null, null, false,
                    List.of(erstePosition), List.of());
            final AbrechnungPositionRequestDTO zweitePosition = new AbrechnungPositionRequestDTO(VON, BIS, new BigDecimal("15.00"),
                    new BigDecimal("3.00"), new BigDecimal("45.00"));
            final AbrechnungNutzungsobjektRequestDTO zweitesNutzungsobjekt = new AbrechnungNutzungsobjektRequestDTO(UUID.randomUUID(),
                    Adressart.ADRESSE, "Sendlinger Straße", "1", null, null, null, null, null, null, null, null, null, false,
                    List.of(zweitePosition), List.of());
            final AbrechnungRequestDTO requestDTO = new AbrechnungRequestDTO("1000000001", false, null, null, VON, BIS,
                    AbrechnungsArt.ENDABRECHNUNG, new BigDecimal("42"), List.of(erstesNutzungsobjekt, zweitesNutzungsobjekt));

            assertThat(validator.validate(requestDTO)).isEmpty();
        }

        @Test
        void givenTwoNewNutzungsobjekte_thenNoViolation() {
            final AbrechnungPositionRequestDTO erstePosition = new AbrechnungPositionRequestDTO(VON, BIS, new BigDecimal("12.00"),
                    new BigDecimal("3.00"), new BigDecimal("36.00"));
            final AbrechnungNutzungsobjektRequestDTO erstesNutzungsobjekt = new AbrechnungNutzungsobjektRequestDTO(null,
                    Adressart.ADRESSE, "Marienplatz", "8", null, null, null, null, null, null, null, null, null, false,
                    List.of(erstePosition), List.of());
            final AbrechnungPositionRequestDTO zweitePosition = new AbrechnungPositionRequestDTO(VON, BIS, new BigDecimal("15.00"),
                    new BigDecimal("3.00"), new BigDecimal("45.00"));
            final AbrechnungNutzungsobjektRequestDTO zweitesNutzungsobjekt = new AbrechnungNutzungsobjektRequestDTO(null,
                    Adressart.ADRESSE, "Sendlinger Straße", "1", null, null, null, null, null, null, null, null, null, false,
                    List.of(zweitePosition), List.of());
            final AbrechnungRequestDTO requestDTO = new AbrechnungRequestDTO("1000000001", false, null, null, VON, BIS,
                    AbrechnungsArt.ENDABRECHNUNG, new BigDecimal("42"), List.of(erstesNutzungsobjekt, zweitesNutzungsobjekt));

            assertThat(validator.validate(requestDTO)).isEmpty();
        }
    }
}
