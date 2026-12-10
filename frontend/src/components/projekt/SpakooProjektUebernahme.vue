<template>
  <div class="d-flex">
    <v-text-field
      v-model="projektnummer"
      base-color="primary"
      density="compact"
      :error-messages="errorMessage"
      hide-details="auto"
      label="SpaKoo-Projektnummer"
      :maxlength="SPAKOO_PROJEKTNUMMER_LENGTH"
      rounded="e-0"
      variant="outlined"
      @keydown.enter.prevent="load"
      @update:model-value="errorMessage = ''"
    />
    <v-btn
      aria-label="Projekt aus SpaKoo anlegen"
      color="primary"
      height="40"
      :loading="loading"
      min-width="0"
      rounded="s-0"
      variant="flat"
      width="48"
      @click="load"
    >
      <v-icon :icon="mdiSend" />
    </v-btn>
  </div>
</template>

<script setup lang="ts">
import { mdiSend } from "@mdi/js";
import { onBeforeUnmount, ref, watch } from "vue";
import { useRouter } from "vue-router";

import {
  lookupProjektVorlage,
  SPAKOO_PROJEKTNUMMER_LENGTH,
} from "@/util/spakoo/projektVorlageLookup";

const { active } = defineProps<{ active: boolean }>();

const router = useRouter();

const projektnummer = ref("");
const loading = ref(false);
const errorMessage = ref("");
let lookupCancelled = false;

async function load(): Promise<void> {
  const gesuchteProjektnummer = projektnummer.value.trim();
  if (!gesuchteProjektnummer || loading.value) {
    return;
  }
  lookupCancelled = false;
  loading.value = true;
  const result = await lookupProjektVorlage(gesuchteProjektnummer);
  loading.value = false;
  if (lookupCancelled) {
    return;
  }
  errorMessage.value = result.errorMessage;
  if (!result.data) {
    return;
  }
  await router.push(
    `/projekte/spakoo/${encodeURIComponent(gesuchteProjektnummer)}/anlegen`
  );
}

watch(
  () => active,
  (isActive) => {
    if (!isActive) {
      lookupCancelled = true;
    }
  }
);

onBeforeUnmount(() => {
  lookupCancelled = true;
});
</script>
