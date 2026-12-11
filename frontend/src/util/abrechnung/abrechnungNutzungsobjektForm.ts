import type { AbrechnungNutzungsobjektForm } from "@/types/abrechnung/AbrechnungNutzungsobjektForm";

import {
  ProjektAdresseRequestDTOArtEnum,
  ProjektRequestDTOProjektArtEnum,
} from "@/api/generated/sonar-backend";
import {
  createAbrechnungMast,
  isAbrechnungMastDirty,
} from "@/util/abrechnung/abrechnungMastForm";
import {
  createAbrechnungPosition,
  isAbrechnungPositionDirty,
} from "@/util/abrechnung/abrechnungPositionForm";
import { isAdresseDirty } from "@/util/common/adresseForm";
import { preselectedNutzungen } from "@/util/common/nutzungOptions";
import { hasUnerlaubteNutzung } from "@/util/common/unerlaubteNutzungForm";

export function createAbrechnungNutzungsobjekt(
  projektArt: ProjektRequestDTOProjektArtEnum
): AbrechnungNutzungsobjektForm {
  const isUeberspannung =
    projektArt === ProjektRequestDTOProjektArtEnum.UEBERSPANNUNG;
  return {
    id: crypto.randomUUID(),
    uebernahme: null,
    art: ProjektAdresseRequestDTOArtEnum.ADRESSE,
    adresse: "",
    hausnummerVon: "",
    hausnummerBis: "",
    flurstueck: "",
    gemarkung: "",
    nutzungen: preselectedNutzungen(projektArt),
    nutzungSonstiges: "",
    unerlaubteNutzungVon: "",
    unerlaubteNutzungBis: "",
    tageUnerlaubteNutzung: null,
    bemerkung: "",
    aufschlag50prozent: false,
    positionen: isUeberspannung ? [] : [createAbrechnungPosition()],
    masten: isUeberspannung
      ? [createAbrechnungMast(), createAbrechnungMast()]
      : [],
  };
}

export function isAbrechnungNutzungsobjektDirty(
  nutzungsobjekt: AbrechnungNutzungsobjektForm,
  projektArt: ProjektRequestDTOProjektArtEnum
): boolean {
  const untouched = createAbrechnungNutzungsobjekt(projektArt);
  return (
    nutzungsobjekt.uebernahme !== null ||
    isAdresseDirty(nutzungsobjekt, projektArt) ||
    nutzungsobjekt.bemerkung !== "" ||
    nutzungsobjekt.aufschlag50prozent ||
    hasUnerlaubteNutzung(nutzungsobjekt) ||
    nutzungsobjekt.positionen.length !== untouched.positionen.length ||
    nutzungsobjekt.positionen.some(isAbrechnungPositionDirty) ||
    nutzungsobjekt.masten.length !== untouched.masten.length ||
    nutzungsobjekt.masten.some(isAbrechnungMastDirty)
  );
}

/**
 * Answers whether a Nutzungsobjekt held rows of the other Projektart. Such rows are an error in
 * the data. The backend rejects them, so they only come from an Abrechnung that mixed Positionen
 * and Masten before the Projektart existed.
 */
export function dropRowsOfOtherProjektArt(
  nutzungsobjekte: AbrechnungNutzungsobjektForm[],
  projektArt: ProjektRequestDTOProjektArtEnum
): boolean {
  let dropped = false;
  for (const nutzungsobjekt of nutzungsobjekte) {
    if (projektArt === ProjektRequestDTOProjektArtEnum.UEBERSPANNUNG) {
      dropped ||= nutzungsobjekt.positionen.length > 0;
      nutzungsobjekt.positionen = [];
    } else {
      dropped ||= nutzungsobjekt.masten.length > 0;
      nutzungsobjekt.masten = [];
    }
  }
  return dropped;
}

export function uebernommenesNutzungsobjektId(
  nutzungsobjekt: AbrechnungNutzungsobjektForm
): string | undefined {
  return nutzungsobjekt.uebernahme?.quelle === "NUTZUNGSOBJEKT"
    ? nutzungsobjekt.uebernahme.nutzungsobjektId
    : undefined;
}
