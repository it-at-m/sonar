<template>
  <v-dialog
    v-model="open"
    :aria-label="`Projektverknüpfung für Projekt ${projekt.projektnummer}`"
    :persistent="saving"
    width="680"
  >
    <v-card>
      <v-card-title>Projektverknüpfung</v-card-title>
      <v-card-subtitle>Projekt {{ projekt.projektnummer }}</v-card-subtitle>
      <v-card-text>
        <template v-if="!isStandalone">
          <p class="text-subtitle-2 font-weight-medium mb-2">
            Reihenfolge der Projekte
          </p>
          <v-card
            class="pa-3"
            variant="tonal"
          >
            <projekt-verknuepfung-kette
              :linked-projekte="projekt.linkedProjekte"
            />
          </v-card>
        </template>
        <p
          v-if="hasNachfolger"
          class="mt-2"
        >
          Nur das letzte der verknüpften Projekte lässt sich von seinem
          Vorgänger lösen.
        </p>
        <template v-else-if="isStandalone && projekt.id !== undefined">
          <p class="mb-5">
            Wählen Sie das Projekt, das unmittelbar vor diesem Projekt liegt.
          </p>
          <vorgaenger-projekt-list
            v-model="auswahl"
            :adressen="projekt.adressen"
            :disabled="saving"
            :nachfolger-projekt-id="projekt.id"
          />
          <section
            v-if="auswahl !== undefined"
            class="mt-5"
            aria-live="polite"
          >
            <v-divider class="mb-4" />
            <p class="text-subtitle-2 font-weight-medium mb-2">
              So sieht Ihre Auswahl aus
            </p>
            <v-card
              class="pa-3 text-break"
              variant="tonal"
            >
              <projekt-verknuepfung-kette
                v-if="auswahl"
                :linked-projekte="vorschau"
              />
              <span v-else
                >Projekt {{ projekt.projektnummer }} bleibt eigenständig.</span
              >
            </v-card>
            <p
              v-if="auswahl"
              class="text-body-2 text-medium-emphasis mt-2"
            >
              Die Flächen des Vorgängers werden bei der Berechnung
              berücksichtigt.
            </p>
          </section>
        </template>
      </v-card-text>
      <v-card-actions>
        <v-spacer />
        <v-btn
          :disabled="saving"
          variant="text"
          @click="open = false"
        >
          {{ isStandalone ? "Abbrechen" : "Schließen" }}
        </v-btn>
        <v-btn
          v-if="isStandalone"
          color="primary"
          :disabled="auswahl === undefined || (auswahl === null && isAbgelehnt)"
          :loading="saving"
          variant="flat"
          @click="auswahlSpeichern"
        >
          {{ speichernText }}
        </v-btn>
        <v-btn
          v-if="isLastLinkedProjekt"
          color="primary"
          :loading="saving"
          @click="verknuepfungLoesen"
        >
          Verknüpfung lösen
        </v-btn>
      </v-card-actions>
    </v-card>
  </v-dialog>
</template>

<script setup lang="ts">
import type { ProjektSuggestion } from "@/types/projekt/ProjektSuggestion";
import type { ProjektTableRow } from "@/types/projekt/ProjektTableRow";

import { computed, ref, watch } from "vue";

import { ApiFactory } from "@/api/ApiFactory";
import {
  ProjektControllerApi,
  ResponseError,
} from "@/api/generated/sonar-backend";
import ProjektVerknuepfungKette from "@/components/projekt/ProjektVerknuepfungKette.vue";
import VorgaengerProjektList from "@/components/projekt/VorgaengerProjektList.vue";
import { STATUS_INDICATORS } from "@/constants";
import { useSnackbarStore } from "@/stores/snackbar";

const open = defineModel<boolean>({ required: true });

const { projekt } = defineProps<{ projekt: ProjektTableRow }>();

const emit = defineEmits<{ saved: [] }>();

const snackbarStore = useSnackbarStore();

const saving = ref(false);
const auswahl = ref<ProjektSuggestion | null>();

const hasNachfolger = computed(
  () => projekt.linkedProjekte.at(-1)?.current === false
);
const isStandalone = computed(
  () => projekt.verknuepfungsstatus !== "VERKNUEPFT"
);
const isLastLinkedProjekt = computed(
  () => projekt.verknuepfungsstatus === "VERKNUEPFT" && !hasNachfolger.value
);
const isAbgelehnt = computed(() => projekt.verknuepfungsstatus === "ABGELEHNT");
const speichernText = computed(() => {
  if (auswahl.value === null) return "Ohne Vorgänger speichern";
  if (auswahl.value) return "Vorgänger verknüpfen";
  return "Auswahl speichern";
});
const vorschau = computed(() => {
  if (!auswahl.value) return [];
  return [
    ...(auswahl.value.vorgaengerProjektnummern ?? []).map((projektnummer) => ({
      projektnummer,
      current: false,
    })),
    { projektnummer: auswahl.value.projektnummer, current: false },
    { projektnummer: projekt.projektnummer ?? "", current: true },
  ];
});

watch(
  [open, () => projekt.id],
  ([isOpen]) => {
    if (isOpen) auswahl.value = isAbgelehnt.value ? null : undefined;
  },
  { immediate: true }
);

function errorText(error: unknown, conflictText: string): string {
  if (error instanceof ResponseError) {
    if (error.response.status === 400) {
      return "Ein Projekt kann nicht sein eigener Vorgänger sein.";
    }
    if (error.response.status === 404) {
      return "Das Projekt wurde nicht gefunden.";
    }
    if (error.response.status === 409) {
      return conflictText;
    }
  }
  return "Die Verknüpfung konnte nicht gespeichert werden.";
}

async function save(
  request: () => Promise<unknown>,
  savedText: string,
  conflictText: string
): Promise<void> {
  // A loading button still reacts to Enter and Space, so a second activation must not repeat the request.
  if (saving.value) {
    return;
  }
  saving.value = true;
  try {
    await request();
    snackbarStore.push({
      text: savedText,
      color: STATUS_INDICATORS.SUCCESS,
    });
    open.value = false;
    emit("saved");
  } catch (error) {
    snackbarStore.push({
      text: errorText(error, conflictText),
      color: STATUS_INDICATORS.ERROR,
    });
  } finally {
    saving.value = false;
  }
}

function verknuepfen(vorgaenger: ProjektSuggestion): void {
  const projektId = projekt.id;
  if (projektId === undefined || saving.value) {
    return;
  }
  void save(
    () =>
      ApiFactory.getInstance(ProjektControllerApi).updateVorgaengerProjekt(
        projektId,
        { vorgaengerProjektId: vorgaenger.id }
      ),
    `Das Projekt ${projekt.projektnummer} folgt jetzt auf Projekt ${vorgaenger.projektnummer}.`,
    "Die Verknüpfungen haben sich inzwischen geändert. Laden Sie die Liste neu und wählen Sie das letzte der verknüpften Projekte."
  );
}

function auswahlSpeichern(): void {
  if (auswahl.value === null && !isAbgelehnt.value) {
    nichtVerknuepfen();
  } else if (auswahl.value) {
    verknuepfen(auswahl.value);
  }
}

function nichtVerknuepfen(): void {
  const projektId = projekt.id;
  if (projektId === undefined) {
    return;
  }
  void save(
    () =>
      ApiFactory.getInstance(ProjektControllerApi).updateVerknuepfungAbgelehnt(
        projektId
      ),
    `Das Projekt ${projekt.projektnummer} wird mit keinem Vorgänger verknüpft.`,
    "Das Projekt ist inzwischen mit einem anderen Projekt verknüpft. Laden Sie die Liste neu."
  );
}

function verknuepfungLoesen(): void {
  const projektId = projekt.id;
  if (projektId === undefined) {
    return;
  }
  void save(
    () =>
      ApiFactory.getInstance(ProjektControllerApi).deleteVorgaengerProjekt(
        projektId
      ),
    `Das Projekt ${projekt.projektnummer} ist von seinem Vorgänger gelöst.`,
    "Das Projekt hat inzwischen einen Nachfolger. Nur das letzte der verknüpften Projekte lässt sich lösen."
  );
}
</script>
