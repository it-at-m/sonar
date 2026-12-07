<template>
  <v-list
    class="d-flex flex-column ga-1 pa-0"
    density="compact"
  >
    <v-list-item
      v-for="eintrag in newestFirst"
      :key="eintrag.chainIndex"
      :active="eintrag.current"
      variant="tonal"
      :prepend-icon="eintrag.chainIndex === 0 ? mdiCircleOutline : mdiArrowUp"
      rounded
      :subtitle="rolle(eintrag.chainIndex)"
      :title="`Projekt ${eintrag.projektnummer}`"
    />
  </v-list>
</template>

<script setup lang="ts">
import type { LinkedProjektEintrag } from "@/types/projekt/LinkedProjektEintrag";

import { mdiArrowUp, mdiCircleOutline } from "@mdi/js";
import { computed } from "vue";

const { linkedProjekte } = defineProps<{
  linkedProjekte: LinkedProjektEintrag[];
}>();

const currentIndex = computed(() =>
  linkedProjekte.findIndex((eintrag) => eintrag.current)
);

const newestFirst = computed(() =>
  linkedProjekte
    .map((eintrag, chainIndex) => ({ ...eintrag, chainIndex }))
    .reverse()
);

function rolle(chainIndex: number): string {
  if (chainIndex < currentIndex.value) {
    return "Vorgänger";
  }
  if (chainIndex > currentIndex.value) {
    return "Nachfolger";
  }
  return "Dieses Projekt";
}
</script>
