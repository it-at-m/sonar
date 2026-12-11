<template>
  <v-container>
    <div class="d-flex align-center flex-wrap ga-4 mb-6">
      <h1 class="text-display-medium font-weight-bold">Projekt anlegen</h1>
      <v-chip
        v-if="formProjektArt !== undefined"
        id="projekt-art"
        color="primary"
        label
      >
        {{ projektArtLabel(formProjektArt) }}
      </v-chip>
    </div>

    <v-progress-circular
      v-if="formProjektArt === undefined"
      color="primary"
      indeterminate
    />

    <template v-else>
      <v-alert
        v-if="vorlage"
        class="mb-6"
        text="Die Angaben aus SpaKoo können nicht geändert werden."
        type="info"
        variant="tonal"
      />

      <projekt-form
        ref="projektForm"
        :projekt-art="formProjektArt"
        :vorlage="vorlage"
        :saving="saving"
        :stadtbezirk-options="stadtbezirkOptions"
        @cancel="abbrechen"
        @save="save"
      />
    </template>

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
import type {
  ProjektRequestDTO,
  ProjektRequestDTOProjektArtEnum,
} from "@/api/generated/sonar-backend";
import type { ProjektForm as ProjektFormValues } from "@/types/projekt/ProjektForm";
import type { StadtbezirkOption } from "@/types/projekt/StadtbezirkOption";

import { computed, onMounted, ref, useTemplateRef } from "vue";
import { useRouter } from "vue-router";

import { ApiFactory } from "@/api/ApiFactory.ts";
import {
  ProjektControllerApi,
  ResponseError,
} from "@/api/generated/sonar-backend";
import YesNoDialog from "@/components/common/YesNoDialog.vue";
import ProjektForm from "@/components/projekt/ProjektForm.vue";
import { useSaveLeave } from "@/composables/saveLeave.ts";
import { STATUS_INDICATORS } from "@/constants.ts";
import { useSnackbarStore } from "@/stores/snackbar.ts";
import { projektArtLabel } from "@/util/projekt/projektArt";
import { toProjektForm } from "@/util/projekt/projektVorlageMapper";
import { fetchStadtbezirkOptionsOfCurrentUser } from "@/util/projekt/stadtbezirk";
import { lookupProjektVorlage } from "@/util/spakoo/projektVorlageLookup";

const { projektArt = undefined, spakooProjektnummer = undefined } =
  defineProps<{
    projektArt?: ProjektRequestDTOProjektArtEnum;
    spakooProjektnummer?: string;
  }>();

const router = useRouter();
const snackbarStore = useSnackbarStore();

const projektForm =
  useTemplateRef<InstanceType<typeof ProjektForm>>("projektForm");
const saving = ref(false);
const stadtbezirkOptions = ref<StadtbezirkOption[]>([]);
const vorlage = ref<ProjektFormValues>();

const formProjektArt = computed(() => vorlage.value?.projektArt ?? projektArt);

const {
  cancel,
  isSave,
  leave,
  saveLeaveDialog,
  saveLeaveDialogText,
  saveLeaveDialogTitle,
} = useSaveLeave(() => projektForm.value?.isDirty() ?? false);

function errorText(error: unknown): string {
  if (error instanceof ResponseError) {
    if (error.response.status === 400) {
      return "Das Projekt konnte nicht gespeichert werden. Bitte prüfen Sie Ihre Eingaben.";
    }
    if (error.response.status === 403) {
      return "Sie sind für den gewählten Stadtbezirk nicht zuständig.";
    }
  }
  return "Das Projekt konnte nicht gespeichert werden.";
}

async function loadStadtbezirkOptions(): Promise<void> {
  try {
    stadtbezirkOptions.value = await fetchStadtbezirkOptionsOfCurrentUser();
  } catch {
    snackbarStore.push({
      text: "Die Stadtbezirke konnten nicht geladen werden.",
      color: STATUS_INDICATORS.ERROR,
    });
  }
}

async function leaveWithError(text: string): Promise<void> {
  snackbarStore.push({ text, color: STATUS_INDICATORS.ERROR });
  await router.push("/projekte");
}

async function loadVorlage(projektnummer: string): Promise<void> {
  const result = await lookupProjektVorlage(projektnummer);
  if (!result.data) {
    await leaveWithError(result.errorMessage);
    return;
  }
  const geladeneVorlage = toProjektForm(result.data);
  if (geladeneVorlage === undefined) {
    await leaveWithError(
      "Die Projektdaten aus SpaKoo konnten nicht übernommen werden."
    );
    return;
  }
  vorlage.value = geladeneVorlage;
}

async function save(request: ProjektRequestDTO): Promise<void> {
  saving.value = true;
  try {
    const projekt =
      await ApiFactory.getInstance(ProjektControllerApi).saveProjekt(request);
    snackbarStore.push({
      text: `Das Projekt ${projekt.projektnummer} wurde angelegt.`,
      color: STATUS_INDICATORS.SUCCESS,
    });
    isSave.value = true;
    await router.push("/projekte");
  } catch (error) {
    snackbarStore.push({
      text: errorText(error),
      color: STATUS_INDICATORS.ERROR,
    });
  } finally {
    saving.value = false;
  }
}

function abbrechen(): void {
  void router.push("/projekte");
}

onMounted(() => {
  void loadStadtbezirkOptions();
  if (spakooProjektnummer !== undefined) {
    void loadVorlage(spakooProjektnummer);
  }
});
</script>
