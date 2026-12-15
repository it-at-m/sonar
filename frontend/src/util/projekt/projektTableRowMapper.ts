import type { ProjektResponseDTO } from "@/api/generated/sonar-backend";
import type { ProjektTableRow } from "@/types/projekt/ProjektTableRow";
import type { Verknuepfungsstatus } from "@/types/projekt/Verknuepfungsstatus";

import { toDateString } from "@/util/formatter";
import { toLinkedProjekte } from "@/util/projekt/linkedProjektMapper";
import { projektArtLabel } from "@/util/projekt/projektArt";
import { stadtbezirkLabel } from "@/util/projekt/stadtbezirk";

export function toProjektTableRow(
  projekt: ProjektResponseDTO
): ProjektTableRow {
  return {
    id: projekt.id,
    projektnummer: projekt.projektnummer,
    projektArt: projektArtLabel(projekt.projektArt),
    stadtbezirk: stadtbezirkLabel(projekt.stadtbezirk),
    abrechnungBeginn: projekt.abrechnungBeginn
      ? toDateString(projekt.abrechnungBeginn)
      : "",
    abrechnungEnde: projekt.abrechnungEnde
      ? toDateString(projekt.abrechnungEnde)
      : "",
    anzahlAdressen: projekt.adressen?.length ?? 0,
    linkedProjekte: toLinkedProjekte(projekt),
    verknuepfungsstatus: toVerknuepfungsstatus(projekt),
  };
}

function toVerknuepfungsstatus(
  projekt: ProjektResponseDTO
): Verknuepfungsstatus {
  const hasNachfolger = (projekt.nachfolgerProjekte ?? []).length > 0;
  if (projekt.vorgaengerProjektId !== undefined || hasNachfolger) {
    return "VERKNUEPFT";
  }
  if (projekt.verknuepfungAbgelehnt) {
    return "ABGELEHNT";
  }
  return projekt.verknuepfungMoeglich ? "OFFEN" : "NICHT_MOEGLICH";
}
