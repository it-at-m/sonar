<template>
  <div>
    <v-progress-linear
      v-if="loading"
      indeterminate
    />
    <p v-else-if="failed">
      Die Projekte für die Auswahl konnten nicht geladen werden.
    </p>
    <p v-else-if="suggestions.length === 0">
      Kein Projekt mit einer gemeinsamen Adresse kann Vorgänger dieses Projekts
      werden.
    </p>
    <p v-else>
      Diese Projekte haben eine Adresse mit diesem Projekt gemeinsam und können
      sein Vorgänger werden.
    </p>
    <div
      v-if="$slots['before-suggestions']"
      class="d-flex justify-end mt-2"
    >
      <slot name="before-suggestions" />
    </div>
    <template v-if="!loading && suggestions.length > 0">
      <v-list density="compact">
        <v-list-item
          v-for="suggestion in suggestions"
          :key="suggestion.id"
          :title="suggestion.title"
        >
          <template #append>
            <v-btn
              :aria-label="`Projekt ${suggestion.projektnummer} als Vorgänger verknüpfen`"
              density="comfortable"
              :disabled="disabled"
              :icon="mdiPlus"
              :loading="suggestion.id === pendingProjektId"
              variant="text"
              @click="emit('verknuepfen', suggestion)"
            />
          </template>
        </v-list-item>
      </v-list>
      <p class="text-body-small text-medium-emphasis">
        Die Berechnung zählt die Flächen des Vorgängerprojekts und seiner
        Vorgänger mit.
      </p>
    </template>
  </div>
</template>

<script setup lang="ts">
import type { ProjektSuggestion } from "@/types/projekt/ProjektSuggestion";

import { mdiPlus } from "@mdi/js";
import { ref, watch } from "vue";

import { fetchVorgaengerSuggestionsSharingAnAdresse } from "@/util/projekt/projektSuggestion";

const {
  nachfolgerProjektId,
  pendingProjektId = undefined,
  disabled = false,
} = defineProps<{
  nachfolgerProjektId: string;
  pendingProjektId?: string;
  disabled?: boolean;
}>();

const emit = defineEmits<{ verknuepfen: [vorgaenger: ProjektSuggestion] }>();

const suggestions = ref<ProjektSuggestion[]>([]);
const loading = ref(false);
const failed = ref(false);

watch(
  () => nachfolgerProjektId,
  async (projektId, _previous, onCleanup) => {
    // The answer for a previous Projekt must not overwrite the list of the current one.
    let outdated = false;
    onCleanup(() => (outdated = true));

    loading.value = true;
    failed.value = false;
    try {
      const found = await fetchVorgaengerSuggestionsSharingAnAdresse(projektId);
      if (!outdated) {
        suggestions.value = found;
      }
    } catch {
      if (!outdated) {
        suggestions.value = [];
        failed.value = true;
      }
    } finally {
      if (!outdated) {
        loading.value = false;
      }
    }
  },
  { immediate: true }
);
</script>
