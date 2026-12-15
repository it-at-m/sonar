<template>
  <v-card
    class="mb-4"
    variant="outlined"
  >
    <v-card-title class="d-flex align-center">
      <span class="text-title-medium">{{ label }}</span>
      <v-spacer />
      <v-btn
        v-if="!readonly"
        :aria-label="`${label} entfernen`"
        :disabled="!removable"
        :icon="mdiDelete"
        variant="text"
        @click="emit('remove')"
      />
    </v-card-title>
    <v-card-text>
      <div class="d-flex align-center flex-wrap ga-2 mb-2">
        <v-menu v-if="!readonly && !uebernommen && suggestions.length > 0">
          <template #activator="{ props: activatorProps }">
            <v-btn
              v-bind="activatorProps"
              :prepend-icon="mdiContentCopy"
              variant="text"
            >
              Aus dem Projekt übernehmen
            </v-btn>
          </template>
          <v-list :id="`${idPrefix}-projekt-adressen`">
            <!-- Keyed by position, because two Adressen of a Projekt can read the same. -->
            <v-list-item
              v-for="(suggestion, index) in suggestions"
              :key="index"
              :subtitle="nutzungTitle(suggestion)"
              :title="adresseTitle(suggestion)"
              @click="applyProjektAdresseSuggestion(nutzungsobjekt, suggestion)"
            />
          </v-list>
        </v-menu>

        <v-menu
          v-if="
            !readonly && !uebernommen && nutzungsobjektSuggestions.length > 0
          "
        >
          <template #activator="{ props: activatorProps }">
            <v-btn
              v-bind="activatorProps"
              :prepend-icon="mdiLinkVariant"
              variant="text"
            >
              Aus einer anderen Abrechnung übernehmen
            </v-btn>
          </template>
          <v-list :id="`${idPrefix}-nutzungsobjekte`">
            <v-list-item
              v-for="suggestion in nutzungsobjektSuggestions"
              :key="suggestion.id"
              :subtitle="nutzungTitle(suggestion)"
              :title="nutzungsobjektSuggestionTitle(suggestion)"
              @click="applyNutzungsobjektSuggestion(nutzungsobjekt, suggestion)"
            />
          </v-list>
        </v-menu>

        <v-btn
          v-if="!readonly && uebernommen"
          :id="`${idPrefix}-uebernahme-aufheben`"
          :prepend-icon="mdiLinkVariantOff"
          variant="text"
          @click="nutzungsobjekt.uebernahme = null"
        >
          Übernahme aufheben
        </v-btn>
      </div>

      <v-alert
        v-if="nutzungsobjekt.uebernahme && !readonly"
        class="mb-4"
        density="compact"
        :text="uebernahmeHinweis(nutzungsobjekt.uebernahme)"
        type="info"
        variant="tonal"
      />

      <adresse-fields
        :disabled="uebernommen"
        :id-prefix="idPrefix"
        :model-value="nutzungsobjekt"
        :projekt-art="projektArt"
      >
        <template #after-nutzung>
          <v-checkbox
            :id="`${idPrefix}-aufschlag50prozent`"
            v-model="nutzungsobjekt.aufschlag50prozent"
            :disabled="uebernommen || undefined"
            hide-details
            label="Aufschlag 50 %"
          />
        </template>
      </adresse-fields>

      <template v-if="showsPositionen">
        <h3 class="text-title-small mt-2 mb-2">Positionen</h3>

        <abrechnung-positionen-table
          v-model="nutzungsobjekt.positionen"
          :id-prefix="`${idPrefix}-position`"
          :readonly="readonly"
          :removable="removableEintraege"
        />
      </template>

      <template v-if="showsMasten">
        <h3 class="text-title-small mt-4 mb-2">Masten</h3>

        <abrechnung-masten-table
          v-model="nutzungsobjekt.masten"
          :id-prefix="`${idPrefix}-mast`"
          :readonly="readonly"
          :removable="removableEintraege"
        />
      </template>

      <unerlaubte-nutzung-fields
        :disabled="nutzungsobjektUebernommen"
        :id-prefix="idPrefix"
        :model-value="nutzungsobjekt"
      />

      <v-row>
        <v-col cols="12">
          <v-textarea
            :id="`${idPrefix}-bemerkung`"
            v-model="nutzungsobjekt.bemerkung"
            auto-grow
            counter
            :disabled="uebernommen || undefined"
            label="Bemerkung"
            maxlength="10000"
            rows="2"
          />
        </v-col>
      </v-row>
    </v-card-text>
  </v-card>
</template>

<script setup lang="ts">
import type { AbrechnungNutzungsobjektForm } from "@/types/abrechnung/AbrechnungNutzungsobjektForm";
import type { NutzungsobjektSuggestion } from "@/types/abrechnung/NutzungsobjektSuggestion";
import type { Uebernahme } from "@/types/abrechnung/Uebernahme";
import type { ProjektAdresseSuggestion } from "@/types/projekt/ProjektAdresseSuggestion";

import {
  mdiContentCopy,
  mdiDelete,
  mdiLinkVariant,
  mdiLinkVariantOff,
} from "@mdi/js";
import { computed } from "vue";

import { ProjektRequestDTOProjektArtEnum } from "@/api/generated/sonar-backend";
import AbrechnungMastenTable from "@/components/AbrechnungMastenTable.vue";
import AbrechnungPositionenTable from "@/components/AbrechnungPositionenTable.vue";
import AdresseFields from "@/components/common/AdresseFields.vue";
import UnerlaubteNutzungFields from "@/components/common/UnerlaubteNutzungFields.vue";
import {
  applyNutzungsobjektSuggestion,
  nutzungsobjektSuggestionTitle,
} from "@/util/abrechnung/nutzungsobjektSuggestion";
import { adresseTitle, nutzungTitle } from "@/util/common/adresseLabel";
import { applyProjektAdresseSuggestion } from "@/util/projekt/projektAdresseSuggestion";

const nutzungsobjekt = defineModel<AbrechnungNutzungsobjektForm>({
  required: true,
});

const {
  nutzungsobjektSuggestions = [],
  projektArt,
  readonly = false,
} = defineProps<{
  idPrefix: string;
  label: string;
  projektArt: ProjektRequestDTOProjektArtEnum;
  removable: boolean;
  suggestions: ProjektAdresseSuggestion[];
  nutzungsobjektSuggestions?: NutzungsobjektSuggestion[];
  readonly?: boolean;
}>();

const emit = defineEmits<{ remove: [] }>();

const uebernommen = computed(() => nutzungsobjekt.value.uebernahme !== null);

const isUeberspannung = computed(
  () => projektArt === ProjektRequestDTOProjektArtEnum.UEBERSPANNUNG
);

// An Abrechnung stored before the Projektart existed may hold rows of the other kind.
const showsPositionen = computed(
  () => !isUeberspannung.value || nutzungsobjekt.value.positionen.length > 0
);
const showsMasten = computed(
  () => isUeberspannung.value || nutzungsobjekt.value.masten.length > 0
);

function uebernahmeHinweis(uebernahme: Uebernahme): string {
  const eintraege = isUeberspannung.value ? "die Masten" : "die Positionen";
  if (uebernahme.quelle === "PROJEKT") {
    return `Die Daten stammen aus dem Projekt und lassen sich hier nicht ändern, nur die unerlaubte Nutzung und ${eintraege} gehören zu dieser Abrechnung.`;
  }
  if (uebernahme.vorgaengerProjektnummer) {
    const alterDerFlaechen = isUeberspannung.value
      ? ""
      : " Die Berechnung zählt das Alter seiner Flächen weiter.";
    return `Das Nutzungsobjekt stammt aus dem Vorgängerprojekt ${uebernahme.vorgaengerProjektnummer}.${alterDerFlaechen} Seine Daten lassen sich hier nicht ändern, nur ${eintraege} gehören zu dieser Abrechnung.`;
  }
  return `Das Nutzungsobjekt gehört auch zu anderen Abrechnungen. Seine Daten lassen sich hier nicht ändern, nur ${eintraege} gehören zu dieser Abrechnung.`;
}

const nutzungsobjektUebernommen = computed(
  () => nutzungsobjekt.value.uebernahme?.quelle === "NUTZUNGSOBJEKT"
);

/**
 * Counted over both tables, because a Nutzungsobjekt has to keep either a Position or a Mast. The
 * last row left of the two therefore stays.
 */
const removableEintraege = computed(
  () =>
    nutzungsobjekt.value.positionen.length +
      nutzungsobjekt.value.masten.length >
    1
);
</script>
