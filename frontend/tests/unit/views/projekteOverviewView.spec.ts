import { createTestingPinia } from "@pinia/testing";
import { flushPromises, mount } from "@vue/test-utils";
import { afterEach, describe, expect, it, vi } from "vitest";

import ProjektTable from "@/components/projekt/ProjektTable.vue";
import ProjektVerknuepfungDialog from "@/components/projekt/ProjektVerknuepfungDialog.vue";
import vuetify from "@/plugins/vuetify";
import ProjekteOverviewView from "@/views/ProjekteOverviewView.vue";

const SEARCH_DEBOUNCE_MS = 300;

function stubFetch(body: unknown): ReturnType<typeof vi.fn> {
  const fetchSpy = vi.fn().mockImplementation(
    () =>
      new Response(JSON.stringify(body), {
        status: 200,
        headers: { "Content-Type": "application/json" },
      })
  );
  vi.stubGlobal("fetch", fetchSpy);
  return fetchSpy;
}

function requestedUrl(fetchSpy: ReturnType<typeof vi.fn>, index: number) {
  return String(fetchSpy.mock.calls[index]?.[0]);
}

async function mountView() {
  const wrapper = mount(ProjekteOverviewView, {
    global: {
      plugins: [
        vuetify,
        createTestingPinia({ createSpy: vi.fn, stubActions: false }),
      ],
      stubs: { ProjektVerknuepfungDialog: true },
    },
  });
  await flushPromises();
  return wrapper;
}

describe("ProjekteOverviewView.vue", () => {
  afterEach(() => {
    vi.useRealTimers();
    vi.unstubAllGlobals();
  });

  describe("Verknuepfung", () => {
    it("givenVerknuepfenOfARow_thenOpenTheDialogForThatRow", async () => {
      stubFetch({
        content: [
          {
            id: "123e4567-e89b-12d3-a456-426614174003",
            projektnummer: "2027-0003",
            abrechnungBeginn: "2027-01-01",
            abrechnungEnde: "2027-03-31",
            adressen: [],
            vorgaengerProjekte: [],
            nachfolgerProjekte: [],
          },
        ],
        page: { size: 10, number: 0, totalElements: 1, totalPages: 1 },
      });
      const wrapper = await mountView();
      const [row] = wrapper.findComponent(ProjektTable).props("rows");

      await wrapper.findComponent(ProjektTable).vm.$emit("verknuepfen", row);

      const dialog = wrapper.findComponent(ProjektVerknuepfungDialog);
      expect(dialog.props("modelValue")).toBe(true);
      expect(dialog.props("projekt")).toBe(row);
    });

    it("givenSavedVerknuepfung_thenReloadTheCurrentPage", async () => {
      vi.useFakeTimers();
      const fetchSpy = stubFetch({
        content: [
          {
            id: "123e4567-e89b-12d3-a456-426614174003",
            projektnummer: "2027-0003",
            abrechnungBeginn: "2027-01-01",
            abrechnungEnde: "2027-03-31",
            adressen: [],
            vorgaengerProjekte: [],
            nachfolgerProjekte: [],
          },
        ],
        page: { size: 10, number: 1, totalElements: 11, totalPages: 2 },
      });
      const wrapper = await mountView();
      await wrapper.findComponent(ProjektTable).vm.$emit("update:page", 2);
      await vi.advanceTimersByTimeAsync(SEARCH_DEBOUNCE_MS);
      await flushPromises();
      const [row] = wrapper.findComponent(ProjektTable).props("rows");
      await wrapper.findComponent(ProjektTable).vm.$emit("verknuepfen", row);

      await wrapper.findComponent(ProjektVerknuepfungDialog).vm.$emit("saved");
      await flushPromises();

      expect(fetchSpy).toHaveBeenCalledTimes(3);
      expect(requestedUrl(fetchSpy, 1)).toContain("pageNumber=1");
      expect(requestedUrl(fetchSpy, 2)).toBe(requestedUrl(fetchSpy, 1));
    });
  });
});
