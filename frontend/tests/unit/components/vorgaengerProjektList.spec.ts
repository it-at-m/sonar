import { flushPromises, mount } from "@vue/test-utils";
import { afterEach, describe, expect, it, vi } from "vitest";
import { h } from "vue";

import VorgaengerProjektList from "@/components/projekt/VorgaengerProjektList.vue";
import vuetify from "@/plugins/vuetify";
import { toDateString } from "@/util/formatter";

function jsonResponse(body: unknown): Response {
  return new Response(JSON.stringify(body), {
    status: 200,
    headers: { "Content-Type": "application/json" },
  });
}

function stubFetch(body: unknown): ReturnType<typeof vi.fn> {
  const fetchSpy = vi.fn().mockImplementation(() => jsonResponse(body));
  vi.stubGlobal("fetch", fetchSpy);
  return fetchSpy;
}

function deferredFetch() {
  const requests: {
    resolve: (response: Response) => void;
    reject: (error: Error) => void;
  }[] = [];
  vi.stubGlobal(
    "fetch",
    vi.fn(
      () =>
        new Promise<Response>((resolve, reject) =>
          requests.push({ resolve, reject })
        )
    )
  );
  return {
    async respond(index: number, body: unknown): Promise<void> {
      requests[index]?.resolve(jsonResponse(body));
      await flushPromises();
    },
  };
}

function requestedUrl(fetchSpy: ReturnType<typeof vi.fn>, index: number): URL {
  return new URL(String(fetchSpy.mock.calls[index]?.[0]), location.href);
}

function mountList(
  nachfolgerProjektId: string,
  pendingProjektId?: string,
  disabled = false
) {
  return mount(VorgaengerProjektList, {
    props: { nachfolgerProjektId, pendingProjektId, disabled },
    global: { plugins: [vuetify] },
  });
}

type List = ReturnType<typeof mountList>;

function plusOf(wrapper: List, projektnummer: string) {
  return wrapper.find(
    `button[aria-label="Projekt ${projektnummer} als Vorgänger verknüpfen"]`
  );
}

function isLoading(wrapper: List): boolean {
  return wrapper.findComponent({ name: "VProgressLinear" }).exists();
}

afterEach(() => vi.unstubAllGlobals());

describe("VorgaengerProjektList.vue", () => {
  describe("loading", () => {
    it("givenNachfolgerProjekt_thenListTheProjekteSharingAnAdresseWithIt", async () => {
      const fetchSpy = stubFetch([
        {
          id: "123e4567-e89b-12d3-a456-426614174002",
          projektnummer: "2026-0002",
          abrechnungBeginn: "2026-04-01",
          abrechnungEnde: "2026-06-30",
        },
        {
          id: "123e4567-e89b-12d3-a456-426614174001",
          projektnummer: "2026-0001",
          abrechnungBeginn: "2026-01-01",
          abrechnungEnde: "2026-03-31",
        },
      ]);
      const wrapper = mountList("123e4567-e89b-12d3-a456-426614174003");

      await flushPromises();

      expect(requestedUrl(fetchSpy, 0).pathname).toMatch(
        /\/projekt\/123e4567-e89b-12d3-a456-426614174003\/vorgaenger-vorschlaege$/
      );
      expect(wrapper.text()).toContain(
        "Diese Projekte haben eine Adresse mit diesem Projekt gemeinsam und können sein Vorgänger werden."
      );
      expect(
        wrapper
          .findAll(".v-list-item-title")
          .map((title) => title.text().trim())
      ).toEqual([
        `2026-0002 (${toDateString(new Date("2026-04-01"))} bis ${toDateString(new Date("2026-06-30"))})`,
        `2026-0001 (${toDateString(new Date("2026-01-01"))} bis ${toDateString(new Date("2026-03-31"))})`,
      ]);
      expect(plusOf(wrapper, "2026-0002").exists()).toBe(true);
      expect(plusOf(wrapper, "2026-0001").exists()).toBe(true);
    });

    it("givenNoProjektSharingAnAdresse_thenSayThatNoneCanBecomeVorgaenger", async () => {
      stubFetch([]);
      const wrapper = mountList("123e4567-e89b-12d3-a456-426614174003");

      await flushPromises();

      expect(wrapper.text()).toContain(
        "Kein Projekt mit einer gemeinsamen Adresse kann Vorgänger dieses Projekts werden."
      );
      expect(wrapper.find(".v-list").exists()).toBe(false);
    });

    it("givenPendingRequest_thenShowLoadingUntilItAnswers", async () => {
      const fetchStub = deferredFetch();
      const wrapper = mountList("123e4567-e89b-12d3-a456-426614174003");
      await flushPromises();

      expect(isLoading(wrapper)).toBe(true);

      await fetchStub.respond(0, []);

      expect(isLoading(wrapper)).toBe(false);
    });

    it("givenFailingRequest_thenSayThatTheProjekteCouldNotBeLoaded", async () => {
      vi.stubGlobal("fetch", vi.fn().mockRejectedValue(new Error("offline")));
      const wrapper = mountList("123e4567-e89b-12d3-a456-426614174003");

      await flushPromises();

      expect(wrapper.text()).toContain(
        "Die Projekte für die Auswahl konnten nicht geladen werden."
      );
      expect(wrapper.text()).not.toContain("Kein Projekt");
    });

    it("givenChangedNachfolgerProjektWhileLoading_thenKeepTheListOfTheNewOne", async () => {
      const fetchStub = deferredFetch();
      const wrapper = mountList("123e4567-e89b-12d3-a456-426614174003");
      await flushPromises();

      await wrapper.setProps({
        nachfolgerProjektId: "123e4567-e89b-12d3-a456-426614174004",
      });
      await flushPromises();
      await fetchStub.respond(1, [
        {
          id: "123e4567-e89b-12d3-a456-426614174001",
          projektnummer: "2026-0001",
          abrechnungBeginn: "2026-01-01",
          abrechnungEnde: "2026-03-31",
        },
      ]);
      await fetchStub.respond(0, [
        {
          id: "123e4567-e89b-12d3-a456-426614174002",
          projektnummer: "2026-0002",
          abrechnungBeginn: "2026-04-01",
          abrechnungEnde: "2026-06-30",
        },
      ]);

      expect(plusOf(wrapper, "2026-0001").exists()).toBe(true);
      expect(plusOf(wrapper, "2026-0002").exists()).toBe(false);
      expect(isLoading(wrapper)).toBe(false);
    });
  });

  describe("before-suggestions", () => {
    it("givenNoProjektSharingAnAdresse_thenStillShowTheBeforeSuggestionsSlot", async () => {
      stubFetch([]);
      const wrapper = mount(VorgaengerProjektList, {
        props: { nachfolgerProjektId: "123e4567-e89b-12d3-a456-426614174003" },
        slots: { "before-suggestions": () => h("button", "Nicht verknüpfen") },
        global: { plugins: [vuetify] },
      });

      await flushPromises();

      expect(wrapper.text()).toContain("Kein Projekt");
      expect(wrapper.text()).toContain("Nicht verknüpfen");
    });
  });

  describe("verknuepfen", () => {
    it("givenPlus_thenEmitVerknuepfenWithThatProjekt", async () => {
      stubFetch([
        {
          id: "123e4567-e89b-12d3-a456-426614174002",
          projektnummer: "2026-0002",
          abrechnungBeginn: "2026-04-01",
          abrechnungEnde: "2026-06-30",
        },
        {
          id: "123e4567-e89b-12d3-a456-426614174001",
          projektnummer: "2026-0001",
          abrechnungBeginn: "2026-01-01",
          abrechnungEnde: "2026-03-31",
        },
      ]);
      const wrapper = mountList("123e4567-e89b-12d3-a456-426614174003");
      await flushPromises();

      await plusOf(wrapper, "2026-0001").trigger("click");

      expect(wrapper.emitted("verknuepfen")).toEqual([
        [
          expect.objectContaining({
            id: "123e4567-e89b-12d3-a456-426614174001",
            projektnummer: "2026-0001",
          }),
        ],
      ]);
    });

    it("givenPendingProjekt_thenShowOnlyItsPlusLoading", async () => {
      stubFetch([
        {
          id: "123e4567-e89b-12d3-a456-426614174002",
          projektnummer: "2026-0002",
          abrechnungBeginn: "2026-04-01",
          abrechnungEnde: "2026-06-30",
        },
        {
          id: "123e4567-e89b-12d3-a456-426614174001",
          projektnummer: "2026-0001",
          abrechnungBeginn: "2026-01-01",
          abrechnungEnde: "2026-03-31",
        },
      ]);
      const wrapper = mountList(
        "123e4567-e89b-12d3-a456-426614174003",
        "123e4567-e89b-12d3-a456-426614174001"
      );
      await flushPromises();

      expect(plusOf(wrapper, "2026-0001").classes()).toContain(
        "v-btn--loading"
      );
      expect(plusOf(wrapper, "2026-0002").classes()).not.toContain(
        "v-btn--loading"
      );
    });

    it("givenDisabled_thenDisableEveryPlus", async () => {
      stubFetch([
        {
          id: "123e4567-e89b-12d3-a456-426614174002",
          projektnummer: "2026-0002",
          abrechnungBeginn: "2026-04-01",
          abrechnungEnde: "2026-06-30",
        },
        {
          id: "123e4567-e89b-12d3-a456-426614174001",
          projektnummer: "2026-0001",
          abrechnungBeginn: "2026-01-01",
          abrechnungEnde: "2026-03-31",
        },
      ]);
      const wrapper = mountList(
        "123e4567-e89b-12d3-a456-426614174003",
        undefined,
        true
      );
      await flushPromises();

      expect(plusOf(wrapper, "2026-0001").attributes("disabled")).toBeDefined();
      expect(plusOf(wrapper, "2026-0002").attributes("disabled")).toBeDefined();
    });
  });
});
