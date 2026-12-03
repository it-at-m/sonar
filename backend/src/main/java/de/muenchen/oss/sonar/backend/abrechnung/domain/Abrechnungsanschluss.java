package de.muenchen.oss.sonar.backend.abrechnung.domain;

import java.time.LocalDate;

public record Abrechnungsanschluss(boolean anlegenMoeglich, LocalDate zeitraumVon) {
}
