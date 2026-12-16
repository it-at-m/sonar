<template>
  <v-row>
    <v-col
      cols="12"
      md="3"
    >
      <sonar-date-field
        id="berechnung-zeitraum-von"
        :disabled="zeitraumVonVorgegeben"
        :hint="
          zeitraumVonVorgegeben
            ? 'Schließt an die letzte Abrechnung des Vorgängerprojekts an'
            : undefined
        "
        label="Zeitraum von"
        :model-value="abrechnung.zeitraumVon"
        :persistent-hint="zeitraumVonVorgegeben"
        :rules="[requiredRule]"
        @update:model-value="setZeitraumVon"
      />
    </v-col>
    <v-col
      cols="12"
      md="3"
    >
      <sonar-date-field
        id="berechnung-zeitraum-bis"
        v-model="abrechnung.zeitraumBis"
        label="Zeitraum bis"
        :rules="[requiredRule]"
        :zeitraum-beginn="abrechnung.zeitraumVon"
        zeitraum-einheit="week"
      />
    </v-col>
    <v-col
      cols="12"
      md="2"
    >
      <v-number-input
        id="berechnung-verwaltungsgebuehr"
        v-model="abrechnung.verwaltungsgebuehr"
        control-variant="hidden"
        label="Verwaltungsgebühr"
        :max="999.99"
        :min="0"
        :precision="2"
        :rules="[requiredRule]"
        suffix="€"
      />
    </v-col>
    <v-col
      cols="12"
      md="4"
    >
      <v-select
        id="berechnung-abrechnungs-art"
        v-model="abrechnung.abrechnungsArt"
        :items="ABRECHNUNGS_ART_OPTIONS"
        label="Art der Abrechnung"
        :rules="[requiredRule]"
      />
    </v-col>
  </v-row>

  <h2 class="text-headline-small mt-4 mb-2">Adressen/Flurstücke</h2>

  <div class="d-flex align-center mb-4">
    <v-tabs
      v-model="activeNutzungsobjekt"
      show-arrows
    >
      <v-tab
        v-for="tab in nutzungsobjektTabs"
        :key="tab.nutzungsobjekt.id"
        :aria-label="tab.invalid ? `${tab.label} enthält Fehler` : undefined"
        :value="tab.nutzungsobjekt.id"
      >
        {{ tab.label }}
        <v-icon
          v-if="tab.invalid"
          class="ml-1"
          color="error"
          :icon="mdiAlertCircle"
          size="small"
          :title="`${tab.label} enthält Fehler`"
        />
      </v-tab>
    </v-tabs>
    <v-btn
      v-if="!readonly"
      class="ml-2 flex-shrink-0"
      :prepend-icon="mdiPlus"
      variant="text"
      @click="addNutzungsobjekt"
    >
      Adresse/Flurstück hinzufügen
    </v-btn>
  </div>

  <v-tabs-window v-model="activeNutzungsobjekt">
    <!-- eager, because the rules of an unmounted input never run -->
    <v-tabs-window-item
      v-for="tab in nutzungsobjektTabs"
      :key="tab.nutzungsobjekt.id"
      eager
      :value="tab.nutzungsobjekt.id"
    >
      <abrechnung-nutzungsobjekt-panel
        :model-value="tab.nutzungsobjekt"
        :id-prefix="tab.idPrefix"
        :label="tab.label"
        :nutzungsobjekt-suggestions="tab.nutzungsobjektSuggestions"
        :readonly="readonly"
        :removable="nutzungsobjektTabs.length > 1"
        :suggestions="suggestions"
        @remove="removeNutzungsobjekt(tab.index)"
      />
    </v-tabs-window-item>
  </v-tabs-window>
</template>

<script setup lang="ts">
import type { AbrechnungForm } from "@/types/abrechnung/AbrechnungForm";
import type { NutzungsobjektSuggestion } from "@/types/abrechnung/NutzungsobjektSuggestion";
import type { ProjektAdresseSuggestion } from "@/types/projekt/ProjektAdresseSuggestion";

import { mdiAlertCircle, mdiPlus } from "@mdi/js";
import { computed, ref, watchEffect } from "vue";

import AbrechnungNutzungsobjektPanel from "@/components/AbrechnungNutzungsobjektPanel.vue";
import SonarDateField from "@/components/common/SonarDateField.vue";
import {
  createAbrechnungNutzungsobjekt,
  uebernommenesNutzungsobjektId,
} from "@/util/abrechnung/abrechnungNutzungsobjektForm";
import {
  alignPositionenToZeitraum,
  moveBeginneWithZeitraumVon,
} from "@/util/abrechnung/abrechnungPositionForm";
import { ABRECHNUNGS_ART_OPTIONS } from "@/util/abrechnung/abrechnungsArt";
import {
  nutzungsobjektIdPrefix,
  nutzungsobjektOfError,
} from "@/util/abrechnung/abrechnungTabs";
import { adresseLabel } from "@/util/common/adresseLabel";
import { requiredRule } from "@/util/validationRules";

const abrechnung = defineModel<AbrechnungForm>({ required: true });

const {
  invalidNutzungsobjekte,
  nutzungsobjektSuggestions = [],
  readonly = false,
  zeitraumVonVorgegeben = false,
} = defineProps<{
  suggestions: ProjektAdresseSuggestion[];
  invalidNutzungsobjekte: number[];
  nutzungsobjektSuggestions?: NutzungsobjektSuggestion[];
  readonly?: boolean;
  zeitraumVonVorgegeben?: boolean;
}>();

watchEffect(() => {
  if (readonly) {
    return;
  }
  const { nutzungsobjekte, zeitraumBis, zeitraumVon } = abrechnung.value;
  for (const nutzungsobjekt of nutzungsobjekte) {
    alignPositionenToZeitraum(
      nutzungsobjekt.positionen,
      zeitraumVon,
      zeitraumBis
    );
  }
});

const activeNutzungsobjekt = ref(abrechnung.value.nutzungsobjekte[0]?.id ?? "");

const nutzungsobjektTabs = computed(() =>
  abrechnung.value.nutzungsobjekte.map((nutzungsobjekt, index) => ({
    nutzungsobjekt,
    index,
    label: adresseLabel(nutzungsobjekt, index + 1),
    idPrefix: nutzungsobjektIdPrefix(index),
    invalid: invalidNutzungsobjekte.includes(index),
    nutzungsobjektSuggestions: selectableNutzungsobjekte(index),
  }))
);

function selectableNutzungsobjekte(index: number): NutzungsobjektSuggestion[] {
  const selectedByOtherEntries = new Set(
    abrechnung.value.nutzungsobjekte
      .filter((_, other) => other !== index)
      .map(uebernommenesNutzungsobjektId)
  );
  return nutzungsobjektSuggestions.filter(
    (suggestion) => !selectedByOtherEntries.has(suggestion.id)
  );
}

function setZeitraumVon(zeitraumVon: string | null | undefined): void {
  const next = zeitraumVon ?? "";
  for (const nutzungsobjekt of abrechnung.value.nutzungsobjekte) {
    moveBeginneWithZeitraumVon(
      nutzungsobjekt.positionen,
      abrechnung.value.zeitraumVon,
      next
    );
  }
  abrechnung.value.zeitraumVon = next;
}

function addNutzungsobjekt(): void {
  const nutzungsobjekt = createAbrechnungNutzungsobjekt();
  abrechnung.value.nutzungsobjekte.push(nutzungsobjekt);
  activeNutzungsobjekt.value = nutzungsobjekt.id;
}

function removeNutzungsobjekt(index: number): void {
  const removed = abrechnung.value.nutzungsobjekte[index];
  abrechnung.value.nutzungsobjekte.splice(index, 1);
  if (removed?.id !== activeNutzungsobjekt.value) {
    return;
  }
  const next =
    abrechnung.value.nutzungsobjekte[
      Math.min(index, abrechnung.value.nutzungsobjekte.length - 1)
    ];
  activeNutzungsobjekt.value = next?.id ?? "";
}

/** Selects the tab of the Nutzungsobjekt an offending input belongs to, so it can take the focus. */
function showError(errorId: string): void {
  const index = nutzungsobjektOfError(errorId);
  if (index === undefined) {
    return;
  }
  const nutzungsobjekt = abrechnung.value.nutzungsobjekte[index];
  if (nutzungsobjekt !== undefined) {
    activeNutzungsobjekt.value = nutzungsobjekt.id;
  }
}

defineExpose({ showError });
</script>
