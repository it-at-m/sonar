<template>
  <slot
    name="activator"
    :calculate="calculate"
    :calculating="calculating"
  >
    <v-btn
      :aria-label="`Berechnung der Abrechnung ${geschaeftspartnerId} erstellen`"
      density="comfortable"
      :icon="mdiCalculator"
      :loading="calculating"
      variant="text"
      @click="calculate"
    />
  </slot>

  <berechnung-ergebnis-dialog
    v-if="ergebnis && kontext"
    v-model="ergebnisDialog"
    :ergebnis="ergebnis"
    :kontext="kontext"
  />
</template>

<script setup lang="ts">
import type { BerechnungResponseDTO } from "@/api/generated/sonar-backend";
import type { AbrechnungForm } from "@/types/abrechnung/AbrechnungForm";
import type { BerechnungsKontext } from "@/util/berechnung/berechnungsKontext";

import { mdiCalculator } from "@mdi/js";
import { ref, toRaw } from "vue";

import { ApiFactory } from "@/api/ApiFactory";
import {
  BerechnungControllerApi,
  ResponseError,
} from "@/api/generated/sonar-backend";
import BerechnungErgebnisDialog from "@/components/berechnung/BerechnungErgebnisDialog.vue";
import { STATUS_INDICATORS } from "@/constants";
import { useSnackbarStore } from "@/stores/snackbar";
import { toAbrechnungRequestDTO } from "@/util/abrechnung/abrechnungMapper";
import {
  fetchBerechnungsKontext,
  fetchBerechnungsKontextOfForm,
} from "@/util/berechnung/berechnungsKontext";

const {
  abrechnungId = undefined,
  geschaeftspartnerId = undefined,
  projektId,
  unsavedAbrechnung = undefined,
} = defineProps<{
  projektId: string;
  abrechnungId?: string;
  geschaeftspartnerId?: string;
  unsavedAbrechnung?: AbrechnungForm;
}>();

const snackbarStore = useSnackbarStore();

const ergebnisDialog = ref(false);
const calculating = ref(false);
const ergebnis = ref<BerechnungResponseDTO>();
const kontext = ref<BerechnungsKontext>();

function errorText(error: unknown): string {
  const isUnsaved = unsavedAbrechnung !== undefined;
  if (error instanceof ResponseError) {
    if (isUnsaved && error.response.status === 400) {
      return "Die Berechnung konnte nicht durchgeführt werden. Bitte prüfen Sie Ihre Eingaben.";
    }
    if (error.response.status === 403) {
      return "Sie sind für den Stadtbezirk dieses Projekts nicht zuständig.";
    }
    if (error.response.status === 404) {
      return isUnsaved
        ? "Das Projekt oder ein übernommenes Nutzungsobjekt wurde nicht gefunden."
        : "Die Abrechnung wurde nicht gefunden.";
    }
  }
  return "Die Berechnung konnte nicht durchgeführt werden.";
}

async function calculate(): Promise<void> {
  if (calculating.value) {
    return;
  }

  calculating.value = true;
  try {
    const berechnungApi = ApiFactory.getInstance(BerechnungControllerApi);
    if (unsavedAbrechnung !== undefined) {
      // The preview and the Kontrolldaten both use this copy.
      // So they show the same form while the user goes on editing it.
      const calculatedAbrechnung = structuredClone(toRaw(unsavedAbrechnung));
      const preview = await berechnungApi.previewBerechnungOfUnsavedAbrechnung(
        projektId,
        toAbrechnungRequestDTO(calculatedAbrechnung)
      );
      kontext.value = await fetchBerechnungsKontextOfForm(
        projektId,
        calculatedAbrechnung
      );
      ergebnis.value = preview;
    } else if (abrechnungId !== undefined) {
      const preview = await berechnungApi.previewBerechnungOfSavedAbrechnung(
        projektId,
        abrechnungId
      );
      kontext.value = await fetchBerechnungsKontext(projektId, abrechnungId);
      ergebnis.value = preview;
    } else {
      throw new Error("Es fehlt die Abrechnung, die berechnet werden soll.");
    }
    ergebnisDialog.value = true;
  } catch (error) {
    snackbarStore.push({
      text: errorText(error),
      color: STATUS_INDICATORS.ERROR,
    });
  } finally {
    calculating.value = false;
  }
}
</script>
