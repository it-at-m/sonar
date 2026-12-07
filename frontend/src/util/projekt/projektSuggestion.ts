import type { ProjektResponseDTO } from "@/api/generated/sonar-backend";
import type { ProjektSuggestion } from "@/types/projekt/ProjektSuggestion";

import { ApiFactory } from "@/api/ApiFactory";
import { ProjektControllerApi } from "@/api/generated/sonar-backend";
import { toProjektSuggestion } from "@/util/projekt/projektMapper";

export async function fetchVorgaengerSuggestionsSharingAnAdresse(
  nachfolgerProjektId: string
): Promise<ProjektSuggestion[]> {
  const vorschlaege =
    await ApiFactory.getInstance(ProjektControllerApi).getVorgaengerVorschlaege(
      nachfolgerProjektId
    );
  return vorschlaege.flatMap(({ projekt, gemeinsameAdressen }) =>
    projekt !== undefined && hasId(projekt)
      ? [toProjektSuggestion(projekt, gemeinsameAdressen ?? [])]
      : []
  );
}

function hasId(
  projekt: ProjektResponseDTO
): projekt is ProjektResponseDTO & { id: string } {
  return projekt.id !== undefined;
}
