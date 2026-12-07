import type { ProjektResponseDTO } from "@/api/generated/sonar-backend";
import type { LinkedProjektEintrag } from "@/types/projekt/LinkedProjektEintrag";

export function toLinkedProjekte(
  projekt: ProjektResponseDTO
): LinkedProjektEintrag[] {
  const vorgaenger = projekt.vorgaengerProjekte ?? [];
  const nachfolger = projekt.nachfolgerProjekte ?? [];
  if (vorgaenger.length === 0 && nachfolger.length === 0) {
    return [];
  }
  return [
    ...vorgaenger.map((vorgaengerProjekt) => ({
      projektnummer: vorgaengerProjekt.projektnummer ?? "",
      current: false,
    })),
    { projektnummer: projekt.projektnummer ?? "", current: true },
    ...nachfolger.map((nachfolgerProjekt) => ({
      projektnummer: nachfolgerProjekt.projektnummer ?? "",
      current: false,
    })),
  ];
}
