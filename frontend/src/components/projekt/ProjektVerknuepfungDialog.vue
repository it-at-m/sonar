<template>
  <v-dialog
    v-model="open"
    :persistent="saving"
    width="600"
  >
    <v-card>
      <v-card-title>
        Verknüpfung von Projekt {{ projekt.projektnummer }}
      </v-card-title>
      <v-card-text>
        <p v-if="projekt.linkedProjekte.length > 0">
          Verknüpfungen:
          <linked-projekte-text :linked-projekte="projekt.linkedProjekte" />
        </p>
        <p
          v-if="hasNachfolger"
          class="mt-2"
        >
          Nur das letzte der verknüpften Projekte lässt sich von seinem
          Vorgänger lösen.
        </p>
        <template v-else-if="isStandalone && projekt.id !== undefined">
          <p
            v-if="isAbgelehnt"
            class="mb-4"
          >
            Die Verknüpfung dieses Projekts mit einem Vorgänger ist abgelehnt.
            Über das Plus lässt es sich trotzdem verknüpfen.
          </p>
          <vorgaenger-projekt-list
            :disabled="saving"
            :nachfolger-projekt-id="projekt.id"
            :pending-projekt-id="pendingVorgaengerId"
            @verknuepfen="verknuepfen"
          >
            <template
              v-if="!isAbgelehnt"
              #before-suggestions
            >
              <v-btn
                :disabled="pendingVorgaengerId !== undefined"
                :loading="saving && pendingVorgaengerId === undefined"
                variant="outlined"
                @click="nichtVerknuepfen"
              >
                Nicht verknüpfen
              </v-btn>
            </template>
          </vorgaenger-projekt-list>
        </template>
      </v-card-text>
      <v-card-actions>
        <v-spacer />
        <v-btn
          :disabled="saving"
          variant="text"
          @click="open = false"
        >
          Abbrechen
        </v-btn>
        <v-btn
          v-if="isLastLinkedProjekt"
          color="primary"
          :loading="saving"
          @click="verknuepfungLoesen"
        >
          Vom Vorgänger lösen
        </v-btn>
      </v-card-actions>
    </v-card>
  </v-dialog>
</template>

<script setup lang="ts">
import type { ProjektSuggestion } from "@/types/projekt/ProjektSuggestion";
import type { ProjektTableRow } from "@/types/projekt/ProjektTableRow";

import { computed, ref } from "vue";

import { ApiFactory } from "@/api/ApiFactory";
import {
  ProjektControllerApi,
  ResponseError,
} from "@/api/generated/sonar-backend";
import LinkedProjekteText from "@/components/projekt/LinkedProjekteText.vue";
import VorgaengerProjektList from "@/components/projekt/VorgaengerProjektList.vue";
import { STATUS_INDICATORS } from "@/constants";
import { useSnackbarStore } from "@/stores/snackbar";

const open = defineModel<boolean>({ required: true });

const { projekt } = defineProps<{ projekt: ProjektTableRow }>();

const emit = defineEmits<{ saved: [] }>();

const snackbarStore = useSnackbarStore();

const saving = ref(false);
const pendingVorgaengerId = ref<string>();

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
  pendingVorgaengerId.value = vorgaenger.id;
  void save(
    () =>
      ApiFactory.getInstance(ProjektControllerApi).updateVorgaengerProjekt(
        projektId,
        { vorgaengerProjektId: vorgaenger.id }
      ),
    `Das Projekt ${projekt.projektnummer} folgt jetzt auf Projekt ${vorgaenger.projektnummer}.`,
    "Die Verknüpfungen haben sich inzwischen geändert. Laden Sie die Liste neu und wählen Sie das letzte der verknüpften Projekte."
  ).finally(() => (pendingVorgaengerId.value = undefined));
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
