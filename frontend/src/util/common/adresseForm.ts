import type { ProjektRequestDTOProjektArtEnum } from "@/api/generated/sonar-backend";
import type { Adresse } from "@/types/common/Adresse";

import {
  ProjektAdresseRequestDTOArtEnum,
  ProjektAdresseRequestDTONutzungenEnum,
} from "@/api/generated/sonar-backend";
import { preselectedNutzungen } from "@/util/common/nutzungForm";

export function clearFieldsOfUnselectedArt(adresse: Adresse): void {
  if (adresse.art === ProjektAdresseRequestDTOArtEnum.ADRESSE) {
    adresse.flurstueck = "";
    adresse.gemarkung = "";
  } else {
    adresse.adresse = "";
    adresse.hausnummerVon = "";
    adresse.hausnummerBis = "";
  }
}

export function clearSonstigesOfUnselectedNutzung(adresse: Adresse): void {
  if (
    !adresse.nutzungen.includes(ProjektAdresseRequestDTONutzungenEnum.SONSTIGES)
  ) {
    adresse.nutzungSonstiges = "";
  }
}

export function isAdresseDirty(
  adresse: Adresse,
  projektArt: ProjektRequestDTOProjektArtEnum
): boolean {
  const preselected = preselectedNutzungen(projektArt);
  return (
    adresse.art !== ProjektAdresseRequestDTOArtEnum.ADRESSE ||
    adresse.adresse !== "" ||
    adresse.hausnummerVon !== "" ||
    adresse.hausnummerBis !== "" ||
    adresse.flurstueck !== "" ||
    adresse.gemarkung !== "" ||
    adresse.nutzungen.some((nutzung) => !preselected.includes(nutzung)) ||
    adresse.nutzungSonstiges !== ""
  );
}
