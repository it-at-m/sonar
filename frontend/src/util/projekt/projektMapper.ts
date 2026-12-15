import type {
  ProjektAdresseResponseDTO,
  ProjektRequestDTO,
  ProjektResponseDTO,
} from "@/api/generated/sonar-backend";
import type { ProjektForm } from "@/types/projekt/ProjektForm";
import type { ProjektSuggestion } from "@/types/projekt/ProjektSuggestion";

import { adresseTitle } from "@/util/common/adresseLabel";
import { toDateString } from "@/util/formatter";
import {
  toProjektAdresseRequestDTO,
  toProjektAdresseSuggestion,
} from "@/util/projekt/projektAdresseMapper";

export function toProjektRequestDTO(projekt: ProjektForm): ProjektRequestDTO {
  const stadtbezirk = projekt.stadtbezirk;
  if (stadtbezirk === null) {
    throw new Error("Der Stadtbezirk fehlt.");
  }

  return {
    projektArt: projekt.projektArt,
    projektnummer: projekt.projektnummer.trim(),
    stadtbezirk,
    abrechnungBeginn: new Date(projekt.abrechnungBeginn),
    abrechnungEnde: new Date(projekt.abrechnungEnde),
    adressen: projekt.adressen.map(toProjektAdresseRequestDTO),
  };
}

export function toProjektSuggestion(
  projekt: ProjektResponseDTO & { id: string },
  gemeinsameAdressen: ProjektAdresseResponseDTO[]
): ProjektSuggestion {
  return {
    id: projekt.id,
    projektnummer: projekt.projektnummer ?? "",
    abrechnungBeginn: projekt.abrechnungBeginn
      ? toDateString(projekt.abrechnungBeginn)
      : "",
    abrechnungEnde: projekt.abrechnungEnde
      ? toDateString(projekt.abrechnungEnde)
      : "",
    gemeinsameAdressen: gemeinsameAdressen
      .map((adresse) => adresseTitle(toProjektAdresseSuggestion(adresse)))
      .join("; "),
    vorgaengerProjektnummern: (projekt.vorgaengerProjekte ?? []).map(
      (vorgaenger) => vorgaenger.projektnummer ?? ""
    ),
  };
}
