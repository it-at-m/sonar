import type { ProjektRequestDTOProjektArtEnum } from "@/api/generated/sonar-backend";
import type { ProjektForm } from "@/types/projekt/ProjektForm";

import { reactive } from "vue";

import {
  createProjektAdresse,
  isProjektAdresseDirty,
} from "@/util/projekt/projektAdresseForm";

export function useProjektForm(
  projektArt: ProjektRequestDTOProjektArtEnum,
  initialProjekt?: ProjektForm
) {
  const projekt = reactive<ProjektForm>(
    initialProjekt ?? {
      projektArt,
      projektnummer: "",
      stadtbezirk: null,
      abrechnungBeginn: "",
      abrechnungEnde: "",
      adressen: [createProjektAdresse(projektArt)],
    }
  );

  function addAdresse(): void {
    projekt.adressen.push(createProjektAdresse(projektArt));
  }

  function removeAdresse(index: number): void {
    projekt.adressen.splice(index, 1);
  }

  function isDirty(): boolean {
    if (
      projekt.projektnummer ||
      projekt.stadtbezirk ||
      projekt.abrechnungBeginn ||
      projekt.abrechnungEnde
    ) {
      return true;
    }
    if (projekt.adressen.length > 1) {
      return true;
    }
    return projekt.adressen.some((adresse) =>
      isProjektAdresseDirty(adresse, projektArt)
    );
  }

  return {
    addAdresse,
    isDirty,
    projekt,
    removeAdresse,
  };
}
