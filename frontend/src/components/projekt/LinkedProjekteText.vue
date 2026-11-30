<template>
  <span>
    <template
      v-for="(eintrag, index) in linkedProjekte"
      :key="index"
    >
      <template v-if="index > 0"> → </template>
      <strong v-if="eintrag.current">{{ eintrag.projektnummer }}</strong>
      <template v-else>{{ eintrag.projektnummer }}</template>
    </template>
  </span>
</template>

<script setup lang="ts">
import type { LinkedProjektEintrag } from "@/types/projekt/LinkedProjektEintrag";

defineProps<{ linkedProjekte: LinkedProjektEintrag[] }>();
</script>
