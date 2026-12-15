<template>
  <v-btn
    color="primary"
    :prepend-icon="mdiPlus"
    @click="dialog = true"
  >
    Projekt hinzufügen
  </v-btn>

  <v-dialog
    v-model="dialog"
    width="600"
  >
    <v-card>
      <v-card-title>Projekt hinzufügen</v-card-title>
      <v-card-text>
        <spakoo-projekt-uebernahme :active="dialog" />

        <v-row
          class="mt-4"
          dense
        >
          <v-col
            cols="12"
            sm="6"
          >
            <v-btn
              block
              color="primary"
              variant="outlined"
              @click="openUnerlaubteNutzungFlaeche"
            >
              Unerlaubte Nutzung Fläche
            </v-btn>
          </v-col>
          <v-col
            cols="12"
            sm="6"
          >
            <v-btn
              block
              color="primary"
              variant="outlined"
              @click="openUnerlaubteNutzungUeberspannung"
            >
              Unerlaubte Nutzung Überspannung
            </v-btn>
          </v-col>
        </v-row>
      </v-card-text>
      <v-card-actions>
        <v-spacer />
        <v-btn
          variant="text"
          @click="dialog = false"
        >
          Abbrechen
        </v-btn>
      </v-card-actions>
    </v-card>
  </v-dialog>
</template>

<script setup lang="ts">
import { mdiPlus } from "@mdi/js";
import { ref } from "vue";
import { useRouter } from "vue-router";

import SpakooProjektUebernahme from "@/components/projekt/SpakooProjektUebernahme.vue";

const router = useRouter();

const dialog = ref(false);

function openUnerlaubteNutzungFlaeche(): void {
  void router.push("/projekte/flaeche/anlegen");
}

function openUnerlaubteNutzungUeberspannung(): void {
  void router.push("/projekte/ueberspannung/anlegen");
}
</script>
