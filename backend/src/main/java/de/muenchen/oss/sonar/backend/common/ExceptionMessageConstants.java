package de.muenchen.oss.sonar.backend.common;

import lombok.AccessLevel;
import lombok.NoArgsConstructor;

@NoArgsConstructor(access = AccessLevel.PRIVATE)
@SuppressWarnings("PMD.DataClass")
public class ExceptionMessageConstants {
    public static final String MSG_NOT_FOUND = "Could not find entity with id %s";
    public static final String MSG_WIDERSPRUCH_ALREADY_EXISTS = "The Abrechnung with id %s already has a Widerspruch";
    public static final String MSG_NEWER_VERSION_ALREADY_EXISTS = "The Abrechnung with id %s already has a newer version";
    public static final String MSG_PROJEKT_LINKED_TO_ITSELF = "The Projekt with id %s cannot be its own Vorgaenger";
    public static final String MSG_PROJEKT_ALREADY_LINKED = "The Projekt with id %s is already linked to another Projekt";
    public static final String MSG_PROJEKT_HAS_NACHFOLGER = "The Projekt with id %s already has a Nachfolger";
    public static final String MSG_VORGAENGER_OF_ANOTHER_PROJEKT_ART = "The Projekt with id %s has another ProjektArt and cannot be the Vorgaenger";
    public static final String MSG_MASTEN_IN_FLAECHE_PROJEKT = "The Projekt with id %s bills Flaechen and takes no Masten";
    public static final String MSG_POSITIONEN_IN_UEBERSPANNUNG_PROJEKT = "The Projekt with id %s bills Ueberspannungen and takes no Positionen";
    public static final String MSG_VORGAENGER_WITHOUT_ABRECHNUNG = "The Vorgaenger of the Projekt with id %s has no Abrechnung yet";
    public static final String MSG_ZEITRAUM_VON_NOT_DAY_AFTER_VORGAENGER = "The first Abrechnung of the Projekt with id %s has to start on %s";
    public static final String MSG_STADTBEZIRK_FORBIDDEN = "The Stadtbezirk %s is not one of the Stadtbezirke of the user";
}
