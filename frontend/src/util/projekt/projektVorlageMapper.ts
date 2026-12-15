import type {
  ProjektVorlageAdresseResponseDTO,
  ProjektVorlageResponseDTO,
} from "@/api/generated/sonar-backend";
import type { ProjektAdresseForm } from "@/types/projekt/ProjektAdresseForm";
import type { ProjektForm } from "@/types/projekt/ProjektForm";

import { ProjektAdresseRequestDTOArtEnum } from "@/api/generated/sonar-backend";
import { toIsoDateString } from "@/util/formatter";
import { createProjektAdresse } from "@/util/projekt/projektAdresseForm";

export function toProjektForm(
  vorlage: ProjektVorlageResponseDTO
): ProjektForm | undefined {
  const projektArt = vorlage.projektArt;
  if (projektArt === undefined) {
    return undefined;
  }
  const adressen = (vorlage.adressen ?? []).map(toProjektAdresseForm);
  return {
    projektArt,
    projektnummer: vorlage.projektnummer ?? "",
    stadtbezirk: vorlage.stadtbezirk ?? null,
    abrechnungBeginn: toIsoDateString(vorlage.abrechnungBeginn),
    abrechnungEnde: toIsoDateString(vorlage.abrechnungEnde),
    adressen: adressen.length > 0 ? adressen : [createProjektAdresse()],
  };
}

function toProjektAdresseForm(
  adresse: ProjektVorlageAdresseResponseDTO
): ProjektAdresseForm {
  return {
    ...createProjektAdresse(),
    art: adresse.art ?? ProjektAdresseRequestDTOArtEnum.ADRESSE,
    adresse: adresse.adresse ?? "",
    hausnummerVon: adresse.hausnummerVon ?? "",
    hausnummerBis: adresse.hausnummerBis ?? "",
    flurstueck: adresse.flurstueck ?? "",
    nutzungen: adresse.nutzungen ?? [],
    nutzungSonstiges: adresse.nutzungSonstiges ?? "",
  };
}
