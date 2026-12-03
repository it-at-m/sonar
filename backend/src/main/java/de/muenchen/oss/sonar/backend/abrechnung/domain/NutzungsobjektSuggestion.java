package de.muenchen.oss.sonar.backend.abrechnung.domain;

/**
 * A Nutzungsobjekt that the user can take over when creating an Abrechnung. It comes from an
 * earlier Abrechnung of the same Projekt or of one of its Vorgaenger. Taking it over makes the new
 * Abrechnung bill that same Nutzungsobjekt instead of a copy, so its Flächen keep their age in the
 * Berechnung. The suggestion carries no Positionen and no Masten, because every Abrechnung records
 * its own.
 *
 * @param vorgaengerProjektnummer the Projektnummer of the nearest Vorgaenger that bills it, or null
 *            when the Projekt itself bills it
 */
public record NutzungsobjektSuggestion(AbrechnungNutzungsobjekt nutzungsobjekt, String vorgaengerProjektnummer) {
}
