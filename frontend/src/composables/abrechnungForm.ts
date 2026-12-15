import type { ProjektRequestDTOProjektArtEnum } from "@/api/generated/sonar-backend";
import type { AbrechnungForm } from "@/types/abrechnung/AbrechnungForm";

import { readonly, ref, watch } from "vue";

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
    nutzungsobjekte: [],
  });

  const projektArt = ref<ProjektRequestDTOProjektArtEnum>();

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

  function startWithProjektArt(art: ProjektRequestDTOProjektArtEnum): void {
    projektArt.value = art;
    if (abrechnung.value.nutzungsobjekte.length === 0) {
      abrechnung.value.nutzungsobjekte.push(
        createAbrechnungNutzungsobjekt(art)
      );
    }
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
      form.abrechnungsArt !== null
    ) {
      return true;
    }
    if (form.nutzungsobjekte.length > 1) {
      return true;
    }
    const art = projektArt.value;
    return (
      art !== undefined &&
      form.nutzungsobjekte.some((nutzungsobjekt) =>
        isAbrechnungNutzungsobjektDirty(nutzungsobjekt, art)
      )
    );
  }

  return {
    abrechnung,
    isDirty,
    projektArt: readonly(projektArt),
    startWithProjektArt,
    uebernehmen,
    zeitraumVonVorgeben,
    zeitraumVonVorgegeben,
  };
}
