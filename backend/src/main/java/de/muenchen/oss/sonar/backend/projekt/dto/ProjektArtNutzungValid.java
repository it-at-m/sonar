package de.muenchen.oss.sonar.backend.projekt.dto;

import de.muenchen.oss.sonar.backend.common.Nutzung;
import de.muenchen.oss.sonar.backend.projekt.ProjektArt;
import jakarta.validation.Constraint;
import jakarta.validation.ConstraintValidator;
import jakarta.validation.ConstraintValidatorContext;
import jakarta.validation.Payload;
import java.lang.annotation.Documented;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;
import java.util.List;

@Documented
@Constraint(validatedBy = ProjektArtNutzungValid.Validator.class)
@Target(ElementType.TYPE)
@Retention(RetentionPolicy.RUNTIME)
public @interface ProjektArtNutzungValid {

    String message() default "Die Nutzungen passen nicht zur Art des Projekts.";

    Class<?>[] groups() default {};

    Class<? extends Payload>[] payload() default {};

    class Validator implements ConstraintValidator<ProjektArtNutzungValid, ProjektRequestDTO> {

        private static final String UEBERSPANNUNG_MISSING = "In einem Projekt der Art Überspannung ist zu jeder Adresse die Nutzung Überspannung anzugeben.";
        private static final String UEBERSPANNUNG_FORBIDDEN = "In einem Projekt der Art Fläche ist die Nutzung Überspannung nicht zulässig.";

        private static final String ADRESSEN = "adressen";
        private static final String NUTZUNGEN = "nutzungen";

        @Override
        public boolean isValid(final ProjektRequestDTO projekt, final ConstraintValidatorContext context) {
            if (projekt.projektArt() == null) {
                return true;
            }
            context.disableDefaultConstraintViolation();

            final boolean ueberspannungRequired = projekt.projektArt() == ProjektArt.UEBERSPANNUNG;
            final String message = ueberspannungRequired ? UEBERSPANNUNG_MISSING : UEBERSPANNUNG_FORBIDDEN;
            final List<ProjektAdresseRequestDTO> adressen = projekt.adressen();

            boolean valid = true;
            for (int index = 0; index < adressen.size(); index++) {
                if (adressen.get(index).nutzungen().contains(Nutzung.UEBERSPANNUNG) != ueberspannungRequired) {
                    context.buildConstraintViolationWithTemplate(message)
                            .addPropertyNode(ADRESSEN)
                            .addPropertyNode(NUTZUNGEN).inIterable().atIndex(index)
                            .addConstraintViolation();
                    valid = false;
                }
            }
            return valid;
        }

    }

}
