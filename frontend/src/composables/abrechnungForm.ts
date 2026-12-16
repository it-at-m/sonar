import type { AbrechnungForm } from "@/types/abrechnung/AbrechnungForm";

import { ref, watch } from "vue";

import {
  createAbrechnungNutzungsobjekt,
  isAbrechnungNutzungsobjektDirty,
} from "@/util/abrechnung/abrechnungNutzungsobjektForm";
import { alignPositionenToZeitraum } from "@/util/abrechnung/abrechnungPositionForm";

export function useAbrechnungForm() {
  const abrechnung = ref<AbrechnungForm>({
    geschaeftspartnerId: "",
    zustellungsbevollmaechtigterGenutzt: false,
    zustellungsbevollmaechtigterId: "",
    zustellungsbevollmaechtigterTyp: null,
    zeitraumVon: "",
    zeitraumBis: "",
    abrechnungsArt: null,
    verwaltungsgebuehr: null,
    nutzungsobjekte: [createAbrechnungNutzungsobjekt()],
  });

  const uebernommeneAbrechnung = ref<string | null>(null);

  const zeitraumVonVorgegeben = ref(false);

  watch(
    () => abrechnung.value.zustellungsbevollmaechtigterGenutzt,
    (genutzt) => {
      if (!genutzt) {
        abrechnung.value.zustellungsbevollmaechtigterId = "";
        abrechnung.value.zustellungsbevollmaechtigterTyp = null;
      }
    }
  );

  function uebernehmen(form: AbrechnungForm): void {
    abrechnung.value = form;
    uebernommeneAbrechnung.value = JSON.stringify(form);
  }

  function zeitraumVonVorgeben(zeitraumVon: string): void {
    const form = abrechnung.value;
    form.zeitraumVon = zeitraumVon;
    for (const nutzungsobjekt of form.nutzungsobjekte) {
      alignPositionenToZeitraum(
        nutzungsobjekt.positionen,
        zeitraumVon,
        form.zeitraumBis
      );
    }
    uebernehmen(form);
    zeitraumVonVorgegeben.value = true;
  }

  /**
   * Covers both tabs, because both fill the same Abrechnung and the guard has to fire wherever the
   * entry happened. A single Nutzungsobjekt is there from the start, so only a second one counts.
   * Taken over data fills the form without anyone entering it, so there a filled field says
   * nothing. Only a difference to what was taken over counts as a change.
   */
  function isDirty(): boolean {
    if (uebernommeneAbrechnung.value !== null) {
      return JSON.stringify(abrechnung.value) !== uebernommeneAbrechnung.value;
    }
    const form = abrechnung.value;
    if (
      form.geschaeftspartnerId ||
      form.zustellungsbevollmaechtigterGenutzt ||
      form.zustellungsbevollmaechtigterId ||
      form.zustellungsbevollmaechtigterTyp !== null ||
      form.zeitraumVon ||
      form.zeitraumBis ||
      form.abrechnungsArt !== null ||
      form.verwaltungsgebuehr !== null
    ) {
      return true;
    }
    if (form.nutzungsobjekte.length > 1) {
      return true;
    }
    return form.nutzungsobjekte.some(isAbrechnungNutzungsobjektDirty);
  }

  return {
    abrechnung,
    isDirty,
    uebernehmen,
    zeitraumVonVorgeben,
    zeitraumVonVorgegeben,
  };
}
