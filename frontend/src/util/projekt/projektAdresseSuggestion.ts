import type { AbrechnungNutzungsobjektForm } from "@/types/abrechnung/AbrechnungNutzungsobjektForm";
import type { ProjektAdresseSuggestion } from "@/types/projekt/ProjektAdresseSuggestion";

export function applyProjektAdresseSuggestion(
  nutzungsobjekt: AbrechnungNutzungsobjektForm,
  suggestion: ProjektAdresseSuggestion
): void {
  Object.assign(nutzungsobjekt, suggestion);
  nutzungsobjekt.uebernahme = { quelle: "PROJEKT" };
}
