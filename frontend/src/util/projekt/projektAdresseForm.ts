import type { ProjektRequestDTOProjektArtEnum } from "@/api/generated/sonar-backend";
import type { ProjektAdresseForm } from "@/types/projekt/ProjektAdresseForm";

import { ProjektAdresseRequestDTOArtEnum } from "@/api/generated/sonar-backend";
import { isAdresseDirty } from "@/util/common/adresseForm";
import { preselectedNutzungen } from "@/util/common/nutzungForm";
import { hasUnerlaubteNutzung } from "@/util/common/unerlaubteNutzungForm";

export function createProjektAdresse(
  projektArt: ProjektRequestDTOProjektArtEnum
): ProjektAdresseForm {
  return {
    id: crypto.randomUUID(),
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
    anzahlMahnungen: 0,
    sondernutzungErlaubt: false,
  };
}

export function isProjektAdresseDirty(
  adresse: ProjektAdresseForm,
  projektArt: ProjektRequestDTOProjektArtEnum
): boolean {
  return (
    isAdresseDirty(adresse, projektArt) ||
    hasUnerlaubteNutzung(adresse) ||
    adresse.anzahlMahnungen !== 0 ||
    adresse.sondernutzungErlaubt
  );
}
