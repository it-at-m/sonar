import type {
  ProjektRequestDTO,
  ProjektResponseDTO,
} from "@/api/generated/sonar-backend";
import type { ProjektForm } from "@/types/projekt/ProjektForm";
import type { ProjektSuggestion } from "@/types/projekt/ProjektSuggestion";

import { toDateString } from "@/util/formatter";
import { toProjektAdresseRequestDTO } from "@/util/projekt/projektAdresseMapper";

export function toProjektRequestDTO(projekt: ProjektForm): ProjektRequestDTO {
  const stadtbezirk = projekt.stadtbezirk;
  if (stadtbezirk === null) {
    throw new Error("Der Stadtbezirk fehlt.");
  }

  return {
    projektnummer: projekt.projektnummer.trim(),
    stadtbezirk,
    abrechnungBeginn: new Date(projekt.abrechnungBeginn),
    abrechnungEnde: new Date(projekt.abrechnungEnde),
    adressen: projekt.adressen.map(toProjektAdresseRequestDTO),
  };
}

export function toProjektSuggestion(
  projekt: ProjektResponseDTO & { id: string }
): ProjektSuggestion {
  const projektnummer = projekt.projektnummer ?? "";
  const beginn = projekt.abrechnungBeginn
    ? toDateString(projekt.abrechnungBeginn)
    : "";
  const ende = projekt.abrechnungEnde
    ? toDateString(projekt.abrechnungEnde)
    : "";
  return {
    id: projekt.id,
    projektnummer,
    title: `${projektnummer} (${beginn} bis ${ende})`,
    zeitraum: beginn && ende ? `${beginn} bis ${ende}` : "",
    vorgaengerProjektnummern: (projekt.vorgaengerProjekte ?? [])
      .map((vorgaenger) => vorgaenger.projektnummer)
      .filter((nummer): nummer is string => Boolean(nummer)),
  };
}
