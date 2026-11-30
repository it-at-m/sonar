<template>
  <div>
    <v-radio-group
      :model-value="selectedId"
      :disabled="disabled"
      hide-details
      aria-label="Vorgänger auswählen"
      @update:model-value="waehlen"
    >
      <p class="text-subtitle-2 font-weight-medium mb-2">Passende Vorgänger</p>
      <v-progress-linear
        v-if="loading"
        class="my-2"
        indeterminate
      />
      <p
        v-if="loading"
        class="text-body-2 text-medium-emphasis py-2"
        role="status"
      >
        Vorschläge werden geladen …
      </p>
      <p
        v-else-if="failed"
        class="text-body-2 text-error py-2"
        role="alert"
      >
        Die Projekte für die Auswahl konnten nicht geladen werden.
      </p>
      <p
        v-else-if="suggestions.length === 0"
        class="text-body-2 text-medium-emphasis py-2"
      >
        Keine passenden Projekte mit gemeinsamer Adresse gefunden.
      </p>
      <v-sheet
        v-else
        class="overflow-y-auto pa-1"
        max-height="240"
      >
        <v-card
          v-for="suggestion in suggestions"
          :key="suggestion.id"
          class="mb-2"
          :color="selectedId === suggestion.id ? 'primary' : undefined"
          :variant="selectedId === suggestion.id ? 'tonal' : 'outlined'"
        >
          <v-radio
            class="px-3"
            :value="suggestion.id"
          >
            <template #label>
              <div class="py-2">
                <div class="font-weight-medium">
                  Projekt {{ suggestion.projektnummer }}
                </div>
                <div
                  v-if="suggestion.zeitraum"
                  class="text-body-2 text-medium-emphasis"
                >
                  {{ suggestion.zeitraum }}
                </div>
                <div
                  v-if="suggestion.gemeinsameAdressen?.length"
                  class="text-body-2 text-break"
                >
                  <span class="text-medium-emphasis">Gemeinsam: </span
                  >{{ suggestion.gemeinsameAdressen.join(", ") }}
                </div>
              </div>
            </template>
          </v-radio>
        </v-card>
      </v-sheet>

      <p class="text-subtitle-2 font-weight-medium mt-5 mb-2">Alternative</p>
      <v-card
        :color="selectedId === 'kein-vorgaenger' ? 'primary' : undefined"
        :variant="selectedId === 'kein-vorgaenger' ? 'tonal' : 'outlined'"
      >
        <v-radio
          class="px-3"
          value="kein-vorgaenger"
        >
          <template #label>
            <div class="py-2">
              <div class="font-weight-medium">Kein Vorgänger</div>
              <div class="text-body-2 text-medium-emphasis">
                Projekt eigenständig führen
              </div>
            </div>
          </template>
        </v-radio>
      </v-card>
    </v-radio-group>
  </div>
</template>

<script setup lang="ts">
import type { ProjektAdresseResponseDTO } from "@/api/generated/sonar-backend";
import type { ProjektSuggestion } from "@/types/projekt/ProjektSuggestion";

import { computed, ref, watch } from "vue";

import { fetchVorgaengerSuggestionsSharingAnAdresse } from "@/util/projekt/projektSuggestion";

const auswahl = defineModel<ProjektSuggestion | null>();

const {
  nachfolgerProjektId,
  adressen = [],
  disabled = false,
} = defineProps<{
  nachfolgerProjektId: string;
  adressen?: ProjektAdresseResponseDTO[];
  disabled?: boolean;
}>();

const suggestions = ref<ProjektSuggestion[]>([]);
const loading = ref(false);
const failed = ref(false);
const selectedId = computed(() =>
  auswahl.value === null ? "kein-vorgaenger" : auswahl.value?.id
);

function waehlen(id: unknown): void {
  if (id === "kein-vorgaenger") {
    auswahl.value = null;
  } else {
    auswahl.value = suggestions.value.find(
      (suggestion) => suggestion.id === id
    );
  }
}

watch(
  () => nachfolgerProjektId,
  async (projektId, _previous, onCleanup) => {
    let outdated = false;
    onCleanup(() => (outdated = true));

    suggestions.value = [];
    loading.value = true;
    failed.value = false;
    try {
      const found = await fetchVorgaengerSuggestionsSharingAnAdresse(
        projektId,
        adressen
      );
      if (!outdated) {
        suggestions.value = found;
      }
    } catch {
      if (!outdated) {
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
