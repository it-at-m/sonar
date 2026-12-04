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
    <template v-if="!loading">
      <v-radio-group
        v-if="suggestions.length > 0 || offerKeinVorgaenger"
        v-model="auswahl"
        :disabled="disabled"
        hide-details
      >
        <v-radio
          v-for="suggestion in suggestions"
          :key="suggestion.id"
          class="mb-2"
          :label="`Projekt ${suggestion.projektnummer}`"
          :value="suggestion"
        >
          <template #label="{ label }">
            <span class="font-weight-bold">{{ label }}</span>
          </template>
          <template #description>
            <div>
              {{ suggestion.abrechnungBeginn }} bis
              {{ suggestion.abrechnungEnde }}
            </div>
            <div>Gemeinsam: {{ suggestion.gemeinsameAdressen }}</div>
          </template>
        </v-radio>
        <v-divider
          v-if="offerKeinVorgaenger && suggestions.length > 0"
          class="mt-2 mb-4"
          thickness="2"
        />
        <v-radio
          v-if="offerKeinVorgaenger"
          class="mb-2"
          description="Projekt eigenständig führen"
          label="Kein Vorgänger"
          value="KEIN_VORGAENGER"
        >
          <template #label="{ label }">
            <span class="font-weight-bold">{{ label }}</span>
          </template>
        </v-radio>
      </v-radio-group>
      <p
        v-if="suggestions.length > 0"
        class="text-body-small text-medium-emphasis"
      >
        Die Berechnung zählt die Flächen des Vorgängerprojekts und seiner
        Vorgänger mit.
      </p>
    </template>
  </div>
</template>

<script setup lang="ts">
import type { ProjektSuggestion } from "@/types/projekt/ProjektSuggestion";
import type { VorgaengerAuswahl } from "@/types/projekt/VorgaengerAuswahl";

import { ref, watch } from "vue";

import { fetchVorgaengerSuggestionsSharingAnAdresse } from "@/util/projekt/projektSuggestion";

const auswahl = defineModel<VorgaengerAuswahl>();

const {
  nachfolgerProjektId,
  offerKeinVorgaenger = false,
  disabled = false,
} = defineProps<{
  nachfolgerProjektId: string;
  offerKeinVorgaenger?: boolean;
  disabled?: boolean;
}>();

const suggestions = ref<ProjektSuggestion[]>([]);
const loading = ref(false);
const failed = ref(false);

watch(
  () => nachfolgerProjektId,
  async (projektId, _previous, onCleanup) => {
    // The answer for a previous Projekt must not overwrite the list of the current one.
    let outdated = false;
    onCleanup(() => (outdated = true));

    auswahl.value = undefined;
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
