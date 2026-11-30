<template>
  <v-list
    class="pa-0"
    max-height="200"
    tag="ol"
    aria-label="Reihenfolge der verknüpften Projekte"
  >
    <v-list-item
      v-for="(eintrag, index) in linkedProjekte"
      :key="index"
      :active="eintrag.current"
      color="primary"
      density="compact"
      :link="false"
      :prepend-icon="index > 0 ? mdiArrowDown : mdiCircleOutline"
      rounded
      :subtitle="rolle(eintrag, index)"
      tag="li"
      :title="`Projekt ${eintrag.projektnummer}`"
      variant="tonal"
    />
  </v-list>
</template>

<script setup lang="ts">
import type { LinkedProjektEintrag } from "@/types/projekt/LinkedProjektEintrag";

import { mdiArrowDown, mdiCircleOutline } from "@mdi/js";
import { computed } from "vue";

const { linkedProjekte } = defineProps<{
  linkedProjekte: LinkedProjektEintrag[];
}>();
const currentIndex = computed(() =>
  linkedProjekte.findIndex((eintrag) => eintrag.current)
);

function rolle(eintrag: LinkedProjektEintrag, index: number): string {
  if (eintrag.current) return "Dieses Projekt";
  return currentIndex.value >= 0 && index > currentIndex.value
    ? "Nachfolger"
    : "Vorgänger";
}
</script>
