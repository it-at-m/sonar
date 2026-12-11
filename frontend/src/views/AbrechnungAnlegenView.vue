<template>
  <v-container>
    <v-btn
      class="mb-2"
      :prepend-icon="mdiArrowLeft"
      variant="text"
      :to="`/projekte/${projektId}/abrechnungen`"
    >
      Zurück zu den Abrechnungen
    </v-btn>

    <h1 class="text-display-medium font-weight-bold mb-6">
      {{ title }}
    </h1>

    <v-progress-circular
      v-if="loading || projektArt === undefined"
      color="primary"
      indeterminate
    />

    <v-form
      v-else
      ref="form"
      @submit.prevent="save"
    >
      <abrechnung-tabs
        ref="tabs"
        v-model="abrechnung"
        :invalid-nutzungsobjekte="invalidNutzungsobjekte"
        :nutzungsobjekt-suggestions="nutzungsobjektSuggestions"
        :projekt-art="projektArt"
        :suggestions="suggestions"
        :zeitraum-von-vorgegeben="zeitraumVonVorgegeben"
      />

      <div class="d-flex justify-end mt-6">
        <v-btn
          class="mr-2"
          variant="text"
          @click="abbrechen"
        >
          Abbrechen
        </v-btn>
        <berechnung-durchfuehren-button
          :projekt-id="projektId"
          :unsaved-abrechnung="abrechnung"
        >
          <template #activator="{ calculate, calculating }">
            <v-btn
              class="mr-2"
              :disabled="saving"
              :loading="calculating"
              :prepend-icon="mdiCalculator"
              variant="text"
              @click="calculateBerechnung(calculate)"
            >
              Berechnen
            </v-btn>
          </template>
        </berechnung-durchfuehren-button>
        <v-btn
          color="primary"
          :loading="saving"
          type="submit"
        >
          Speichern
        </v-btn>
      </div>
    </v-form>

    <yes-no-dialog
      v-model="saveLeaveDialog"
      :dialogtitle="saveLeaveDialogTitle"
      :dialogtext="saveLeaveDialogText"
      @no="cancel"
      @yes="leave"
    />
  </v-container>
</template>

<script setup lang="ts">
import type { AbrechnungResponseDTO } from "@/api/generated/sonar-backend";
import type { NutzungsobjektSuggestion } from "@/types/abrechnung/NutzungsobjektSuggestion";
import type { ProjektAdresseSuggestion } from "@/types/projekt/ProjektAdresseSuggestion";

import { mdiArrowLeft, mdiCalculator } from "@mdi/js";
import { computed, nextTick, onMounted, ref, useTemplateRef } from "vue";
import { useRouter } from "vue-router";

import { ApiFactory } from "@/api/ApiFactory";
import {
  AbrechnungControllerApi,
  ProjektControllerApi,
  ProjektRequestDTOProjektArtEnum,
  ResponseError,
} from "@/api/generated/sonar-backend";
import AbrechnungTabs from "@/components/AbrechnungTabs.vue";
import BerechnungDurchfuehrenButton from "@/components/berechnung/BerechnungDurchfuehrenButton.vue";
import YesNoDialog from "@/components/common/YesNoDialog.vue";
import { useAbrechnungForm } from "@/composables/abrechnungForm";
import { useSaveLeave } from "@/composables/saveLeave";
import { STATUS_INDICATORS } from "@/constants";
import { useSnackbarStore } from "@/stores/snackbar";
import {
  toAbrechnungForm,
  toAbrechnungRequestDTO,
} from "@/util/abrechnung/abrechnungMapper";
import { dropRowsOfOtherProjektArt } from "@/util/abrechnung/abrechnungNutzungsobjektForm";
import { nutzungsobjektOfError } from "@/util/abrechnung/abrechnungTabs";
import { fetchNutzungsobjektSuggestions } from "@/util/abrechnung/nutzungsobjektSuggestion";
import { toIsoDateString } from "@/util/formatter";
import { toProjektAdresseSuggestion } from "@/util/projekt/projektAdresseMapper";

const VORGAENGER_OHNE_ABRECHNUNG_TEXT =
  "Das Vorgängerprojekt hat noch keine Abrechnung. Es lässt sich daher keine Abrechnung anlegen.";

const DROPPED_ROWS_TEXT: Record<ProjektRequestDTOProjektArtEnum, string> = {
  [ProjektRequestDTOProjektArtEnum.FLAECHE]:
    "Die bisherige Version enthält Masten. Ein Projekt der Art Fläche rechnet nur Positionen ab, deshalb übernimmt die neue Version die Masten nicht.",
  [ProjektRequestDTOProjektArtEnum.UEBERSPANNUNG]:
    "Die bisherige Version enthält Positionen. Ein Projekt der Art Überspannung rechnet nur Masten ab, deshalb übernimmt die neue Version die Positionen nicht.",
};

const { projektId, vorgaengerAbrechnungId = undefined } = defineProps<{
  projektId: string;
  vorgaengerAbrechnungId?: string;
}>();

const router = useRouter();
const snackbarStore = useSnackbarStore();

const form = useTemplateRef("form");
const tabs = useTemplateRef("tabs");
const saving = ref(false);
const suggestions = ref<ProjektAdresseSuggestion[]>([]);
const nutzungsobjektSuggestions = ref<NutzungsobjektSuggestion[]>([]);
const loading = ref(true);

const {
  abrechnung,
  isDirty,
  projektArt,
  startWithProjektArt,
  uebernehmen,
  zeitraumVonVorgeben,
  zeitraumVonVorgegeben,
} = useAbrechnungForm();

const {
  cancel,
  isSave,
  leave,
  saveLeaveDialog,
  saveLeaveDialogText,
  saveLeaveDialogTitle,
} = useSaveLeave(isDirty);

const title = computed(() =>
  vorgaengerAbrechnungId === undefined
    ? "Abrechnung anlegen"
    : "Neue Version der Abrechnung anlegen"
);

const invalidNutzungsobjekte = computed(() =>
  (form.value?.errors ?? [])
    .map((error) => nutzungsobjektOfError(String(error.id)))
    .filter((index): index is number => index !== undefined)
);

function errorText(error: unknown): string {
  const isNewVersion = vorgaengerAbrechnungId !== undefined;
  if (error instanceof ResponseError) {
    if (error.response.status === 400) {
      return isNewVersion
        ? "Die neue Version konnte nicht gespeichert werden. Bitte prüfen Sie Ihre Eingaben."
        : "Die Abrechnung konnte nicht gespeichert werden. Bitte prüfen Sie Ihre Eingaben.";
    }
    if (error.response.status === 403) {
      return "Sie sind für den Stadtbezirk dieses Projekts nicht zuständig.";
    }
    if (error.response.status === 404) {
      return isNewVersion
        ? "Die Abrechnung, zu der die neue Version gehört, wurde nicht gefunden."
        : "Das Projekt wurde nicht gefunden.";
    }
    if (error.response.status === 409) {
      return isNewVersion
        ? "Zu dieser Abrechnung besteht bereits eine neuere Version."
        : VORGAENGER_OHNE_ABRECHNUNG_TEXT;
    }
  }
  return isNewVersion
    ? "Die neue Version konnte nicht gespeichert werden."
    : "Die Abrechnung konnte nicht gespeichert werden.";
}

function savedText(gespeicherteAbrechnung: AbrechnungResponseDTO): string {
  return vorgaengerAbrechnungId === undefined
    ? `Die Abrechnung ${gespeicherteAbrechnung.id} wurde angelegt.`
    : `Die Version ${gespeicherteAbrechnung.versionsnummer} der Abrechnung wurde angelegt.`;
}

async function showFirstError(
  errors: { id: string | number }[]
): Promise<void> {
  const first = errors[0];
  if (first === undefined) {
    return;
  }
  const id = String(first.id);
  tabs.value?.showError(id);
  await nextTick();
  document.getElementById(id)?.focus();
}

async function validateForm(): Promise<boolean> {
  const validation = await form.value?.validate();
  if (!validation?.valid) {
    await showFirstError(validation?.errors ?? []);
    return false;
  }
  return true;
}

async function save(): Promise<void> {
  if (!(await validateForm())) {
    return;
  }

  saving.value = true;
  try {
    const abrechnungApi = ApiFactory.getInstance(AbrechnungControllerApi);
    const requestDTO = toAbrechnungRequestDTO(abrechnung.value);
    const saved =
      vorgaengerAbrechnungId === undefined
        ? await abrechnungApi.saveAbrechnung(projektId, requestDTO)
        : await abrechnungApi.saveAbrechnungVersion(
            projektId,
            vorgaengerAbrechnungId,
            requestDTO
          );
    snackbarStore.push({
      text: savedText(saved),
      color: STATUS_INDICATORS.SUCCESS,
    });
    isSave.value = true;
    await router.push(`/projekte/${projektId}/abrechnungen`);
  } catch (error) {
    snackbarStore.push({
      text: errorText(error),
      color: STATUS_INDICATORS.ERROR,
    });
  } finally {
    saving.value = false;
  }
}

async function calculateBerechnung(
  calculate: () => Promise<void>
): Promise<void> {
  if (await validateForm()) {
    await calculate();
  }
}

function abbrechen(): void {
  void router.push(`/projekte/${projektId}/abrechnungen`);
}

async function loadProjekt(): Promise<void> {
  const projekt = await ApiFactory.getInstance(ProjektControllerApi)
    .getProjekt(projektId)
    .catch(() => undefined);
  if (projekt?.projektArt === undefined) {
    snackbarStore.push({
      text:
        vorgaengerAbrechnungId === undefined
          ? "Das Projekt konnte nicht geladen werden. Es lässt sich daher keine Abrechnung anlegen."
          : "Das Projekt konnte nicht geladen werden. Es lässt sich daher keine neue Version anlegen.",
      color: STATUS_INDICATORS.ERROR,
    });
    await router.push(`/projekte/${projektId}/abrechnungen`);
    return;
  }
  startWithProjektArt(projekt.projektArt);
  suggestions.value = (projekt.adressen ?? []).map(toProjektAdresseSuggestion);
}

async function loadNutzungsobjekte(): Promise<void> {
  try {
    nutzungsobjektSuggestions.value =
      await fetchNutzungsobjektSuggestions(projektId);
  } catch {
    snackbarStore.push({
      text: "Die Nutzungsobjekte des Projekts konnten nicht geladen werden. Sie lassen sich daher nicht übernehmen.",
      color: STATUS_INDICATORS.WARNING,
    });
  }
}

async function loadVorgaenger(
  abrechnungId: string,
  geladeneProjektArt: ProjektRequestDTOProjektArtEnum
): Promise<void> {
  try {
    const vorgaenger = await ApiFactory.getInstance(
      AbrechnungControllerApi
    ).getAbrechnung(projektId, abrechnungId);
    const form = toAbrechnungForm(vorgaenger);
    const droppedRows = dropRowsOfOtherProjektArt(
      form.nutzungsobjekte,
      geladeneProjektArt
    );
    uebernehmen(form);
    if (droppedRows) {
      snackbarStore.push({
        text: DROPPED_ROWS_TEXT[geladeneProjektArt],
        color: STATUS_INDICATORS.WARNING,
      });
    }
    loading.value = false;
  } catch {
    snackbarStore.push({
      text: "Die Abrechnung konnte nicht geladen werden. Es lässt sich daher keine neue Version anlegen.",
      color: STATUS_INDICATORS.ERROR,
    });
    await router.push(`/projekte/${projektId}/abrechnungen`);
  }
}

async function loadAbrechnungsanschluss(): Promise<void> {
  const abrechnungsanschluss = await ApiFactory.getInstance(
    AbrechnungControllerApi
  )
    .getAbrechnungsanschluss(projektId)
    .catch(() => undefined);
  if (!abrechnungsanschluss?.anlegenMoeglich) {
    snackbarStore.push({
      text:
        abrechnungsanschluss === undefined
          ? "Es konnte nicht geprüft werden, ob sich eine Abrechnung anlegen lässt."
          : VORGAENGER_OHNE_ABRECHNUNG_TEXT,
      color: STATUS_INDICATORS.ERROR,
    });
    await router.push(`/projekte/${projektId}/abrechnungen`);
    return;
  }
  if (abrechnungsanschluss.zeitraumVon !== undefined) {
    zeitraumVonVorgeben(toIsoDateString(abrechnungsanschluss.zeitraumVon));
  }
  loading.value = false;
}

async function loadForm(): Promise<void> {
  await loadProjekt();
  const geladeneProjektArt = projektArt.value;
  if (geladeneProjektArt === undefined) {
    return;
  }
  if (vorgaengerAbrechnungId === undefined) {
    await loadAbrechnungsanschluss();
  } else {
    await loadVorgaenger(vorgaengerAbrechnungId, geladeneProjektArt);
  }
}

onMounted(() => {
  void loadNutzungsobjekte();
  void loadForm();
});
</script>
