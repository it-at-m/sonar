<template>
  <v-container>
    <v-btn
      class="mb-2"
      :prepend-icon="mdiArrowLeft"
      variant="text"
      to="/projekte"
    >
      Zurück zu den Projekten
    </v-btn>

    <div class="d-flex align-center flex-wrap mb-6">
      <div>
        <h1 class="text-display-medium font-weight-bold">{{ title }}</h1>
        <p
          v-if="linkedProjekte.length > 0"
          class="text-title-medium text-medium-emphasis mt-2"
        >
          Verknüpfungen:
          <linked-projekte-text :linked-projekte="linkedProjekte" />
        </p>
      </div>
      <v-spacer />
      <v-btn
        color="primary"
        :loading="checkingAbrechnungsanschluss"
        :prepend-icon="mdiPlus"
        @click="abrechnungAnlegen"
      >
        Abrechnung anlegen
      </v-btn>
    </div>

    <abrechnung-table
      v-model:page="page"
      v-model:items-per-page="itemsPerPage"
      v-model:sort-by="sortBy"
      :projekt-id="projektId"
      :rows="rows"
      :total-abrechnungen="totalAbrechnungen"
      :loading="loading"
    />

    <v-dialog
      v-model="vorgaengerOhneAbrechnungDialog"
      width="600"
    >
      <v-card>
        <v-card-title>Abrechnung kann nicht angelegt werden</v-card-title>
        <v-card-text>
          Das Vorgängerprojekt {{ vorgaengerProjektnummer }} hat noch keine
          Abrechnung. Die erste Abrechnung dieses Projekts schließt an die
          letzte Abrechnung des Vorgängerprojekts an. Bitte legen Sie zuerst
          dort eine Abrechnung an.
        </v-card-text>
        <v-card-actions>
          <v-spacer />
          <v-btn
            color="primary"
            @click="vorgaengerOhneAbrechnungDialog = false"
          >
            OK
          </v-btn>
        </v-card-actions>
      </v-card>
    </v-dialog>
  </v-container>
</template>

<script setup lang="ts">
import type { ProjektResponseDTO } from "@/api/generated/sonar-backend";
import type { AbrechnungTableRow } from "@/types/abrechnung/AbrechnungTableRow";
import type { DataTableSortItem } from "@/types/DataTableSortItem";

import { mdiArrowLeft, mdiPlus } from "@mdi/js";
import { computed, onMounted, ref, watch } from "vue";
import { useRouter } from "vue-router";

import { ApiFactory } from "@/api/ApiFactory";
import {
  AbrechnungControllerApi,
  ProjektControllerApi,
} from "@/api/generated/sonar-backend";
import AbrechnungTable from "@/components/AbrechnungTable.vue";
import LinkedProjekteText from "@/components/projekt/LinkedProjekteText.vue";
import { STATUS_INDICATORS } from "@/constants";
import { useSnackbarStore } from "@/stores/snackbar";
import { fetchAbrechnungenPage } from "@/util/abrechnung/abrechnungenListe";
import { toAbrechnungSort } from "@/util/abrechnung/abrechnungSortMapper";
import { toLinkedProjekte } from "@/util/projekt/linkedProjektMapper";

const DEFAULT_ITEMS_PER_PAGE = 10;

const DEFAULT_SORT: DataTableSortItem[] = [
  { key: "zeitraumVon", order: "desc" },
];

const { projektId } = defineProps<{ projektId: string }>();

const router = useRouter();
const snackbarStore = useSnackbarStore();

const page = ref(1);
const itemsPerPage = ref(DEFAULT_ITEMS_PER_PAGE);
const sortBy = ref<DataTableSortItem[]>([...DEFAULT_SORT]);
const rows = ref<AbrechnungTableRow[]>([]);
const totalAbrechnungen = ref(0);
const loading = ref(false);
const projekt = ref<ProjektResponseDTO>();
const checkingAbrechnungsanschluss = ref(false);
const vorgaengerOhneAbrechnungDialog = ref(false);

const sort = computed(() => toAbrechnungSort(sortBy.value));

const title = computed(() => {
  const projektnummer = projekt.value?.projektnummer;
  return projektnummer
    ? `Abrechnungen zu Projekt ${projektnummer}`
    : "Abrechnungen";
});

const linkedProjekte = computed(() =>
  projekt.value ? toLinkedProjekte(projekt.value) : []
);

const vorgaengerProjektnummer = computed(
  () => projekt.value?.vorgaengerProjekte?.at(-1)?.projektnummer
);

async function abrechnungAnlegen(): Promise<void> {
  checkingAbrechnungsanschluss.value = true;
  const abrechnungsanschluss = await ApiFactory.getInstance(
    AbrechnungControllerApi
  )
    .getAbrechnungsanschluss(projektId)
    .catch(() => undefined);
  checkingAbrechnungsanschluss.value = false;
  if (abrechnungsanschluss === undefined) {
    snackbarStore.push({
      text: "Es konnte nicht geprüft werden, ob sich eine Abrechnung anlegen lässt.",
      color: STATUS_INDICATORS.ERROR,
    });
    return;
  }
  if (!abrechnungsanschluss.anlegenMoeglich) {
    vorgaengerOhneAbrechnungDialog.value = true;
    return;
  }
  await router.push(`/projekte/${projektId}/abrechnungen/anlegen`);
}

async function loadProjekt(): Promise<void> {
  projekt.value = await ApiFactory.getInstance(ProjektControllerApi)
    .getProjekt(projektId)
    .catch(() => undefined);
}

async function loadPage(): Promise<void> {
  loading.value = true;
  try {
    const abrechnungenPage = await fetchAbrechnungenPage(
      projektId,
      page.value,
      itemsPerPage.value,
      sort.value
    );
    rows.value = abrechnungenPage.rows;
    totalAbrechnungen.value = abrechnungenPage.totalAbrechnungen;
  } catch {
    snackbarStore.push({
      text: "Die Abrechnungen konnten nicht geladen werden.",
      color: STATUS_INDICATORS.ERROR,
    });
  } finally {
    loading.value = false;
  }
}

watch(sort, () => {
  page.value = 1;
});

watch([page, itemsPerPage, sort], () => void loadPage());

onMounted(() => {
  void loadProjekt();
  void loadPage();
});
</script>
