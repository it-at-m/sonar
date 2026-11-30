import type {
  ProjektAdresseResponseDTO,
  ProjektResponseDTO,
} from "@/api/generated/sonar-backend";
import type { ProjektSuggestion } from "@/types/projekt/ProjektSuggestion";

import { ApiFactory } from "@/api/ApiFactory";
import { ProjektControllerApi } from "@/api/generated/sonar-backend";
import { adresseTitle } from "@/util/common/adresseLabel";
import { toProjektAdresseSuggestion } from "@/util/projekt/projektAdresseMapper";
import { toProjektSuggestion } from "@/util/projekt/projektMapper";

export async function fetchVorgaengerSuggestionsSharingAnAdresse(
  nachfolgerProjektId: string,
  adressen: ProjektAdresseResponseDTO[] = []
): Promise<ProjektSuggestion[]> {
  const vorschlaege =
    await ApiFactory.getInstance(ProjektControllerApi).getVorgaengerVorschlaege(
      nachfolgerProjektId
    );
  return vorschlaege.filter(hasId).map((projekt) => ({
    ...toProjektSuggestion(projekt),
    gemeinsameAdressen: (projekt.adressen ?? [])
      .filter((adresse) =>
        adressen.some((eigene) => gleicheAdresse(adresse, eigene))
      )
      .map((adresse) => adresseTitle(toProjektAdresseSuggestion(adresse)))
      .filter((adresse, index, alle) => alle.indexOf(adresse) === index),
  }));
}

function gleicheAdresse(
  links: ProjektAdresseResponseDTO,
  rechts: ProjektAdresseResponseDTO
): boolean {
  return (
    links.art === rechts.art &&
    (
      [
        "adresse",
        "hausnummerVon",
        "hausnummerBis",
        "flurstueck",
        "gemarkung",
      ] as const
    ).every(
      (feld) =>
        (links[feld] ?? "").toLowerCase() === (rechts[feld] ?? "").toLowerCase()
    )
  );
}

function hasId(
  projekt: ProjektResponseDTO
): projekt is ProjektResponseDTO & { id: string } {
  return projekt.id !== undefined;
}
