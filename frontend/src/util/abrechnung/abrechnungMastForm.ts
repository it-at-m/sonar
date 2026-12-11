import type { AbrechnungMastForm } from "@/types/abrechnung/AbrechnungMastForm";

export function createAbrechnungMast(): AbrechnungMastForm {
  return {
    id: crypto.randomUUID(),
    beginn: "",
    ende: "",
  };
}

export function isAbrechnungMastDirty(mast: AbrechnungMastForm): boolean {
  return mast.beginn !== "" || mast.ende !== "";
}
