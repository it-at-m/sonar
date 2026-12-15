import { createTestingPinia } from "@pinia/testing";
import { flushPromises, mount } from "@vue/test-utils";
import { afterEach, beforeEach, describe, expect, it, vi } from "vitest";

import {
  ProjektAdresseRequestDTONutzungenEnum,
  ProjektRequestDTOProjektArtEnum,
} from "@/api/generated/sonar-backend";
import ProjektForm from "@/components/projekt/ProjektForm.vue";
import vuetify from "@/plugins/vuetify";
import { useSnackbarStore } from "@/stores/snackbar";
import ProjektAnlegenView from "@/views/ProjektAnlegenView.vue";

const push = vi.fn();

vi.mock("vue-router", () => ({
  onBeforeRouteLeave: vi.fn(),
  useRouter: () => ({ push }),
}));

function jsonResponse(body: unknown, status = 200): Response {
  return new Response(JSON.stringify(body), {
    status,
    headers: { "Content-Type": "application/json" },
  });
}

function stubFetch(spakooResponse: () => Response): ReturnType<typeof vi.fn> {
  const fetchSpy = vi.fn().mockImplementation((url: string) => {
    if (url.includes("/spakoo/projekt/")) {
      return spakooResponse();
    }
    return jsonResponse([]);
  });
  vi.stubGlobal("fetch", fetchSpy);
  return fetchSpy;
}

function requestedUrls(fetchSpy: ReturnType<typeof vi.fn>): string[] {
  return fetchSpy.mock.calls.map((call) => String(call[0]));
}

function inputValues(wrapper: ReturnType<typeof mountView>): string[] {
  return wrapper
    .findAll("input")
    .map((input) => (input.element as HTMLInputElement).value);
}

function mountView(props: {
  projektArt?: ProjektRequestDTOProjektArtEnum;
  spakooProjektnummer?: string;
}) {
  return mount(ProjektAnlegenView, {
    props,
    global: {
      plugins: [
        vuetify,
        createTestingPinia({ createSpy: vi.fn, stubActions: false }),
      ],
      stubs: { YesNoDialog: true },
    },
  });
}

describe("ProjektAnlegenView.vue", () => {
  beforeEach(() => {
    push.mockClear();
    vi.stubGlobal(
      "ResizeObserver",
      class {
        observe = vi.fn();
        unobserve = vi.fn();
        disconnect = vi.fn();
      }
    );
  });

  afterEach(() => {
    vi.unstubAllGlobals();
    document.body.innerHTML = "";
  });

  it("givenSpakooProjektnummer_thenPrefillTheForm", async () => {
    stubFetch(() =>
      jsonResponse({
        projektArt: "FLAECHE",
        projektnummer: "2507318MMB0300",
        abrechnungBeginn: "2026-03-30",
        abrechnungEnde: "2026-09-02",
        adressen: [
          {
            art: "ADRESSE",
            adresse: "FINKENBOGEN",
            hausnummerVon: "27",
            nutzungen: ["BAUZAUN", "MATERIALLAGERUNG"],
          },
        ],
      })
    );

    const wrapper = mountView({ spakooProjektnummer: "2507318MMB0300" });
    await flushPromises();

    expect(inputValues(wrapper)).toEqual(
      expect.arrayContaining(["2507318MMB0300", "FINKENBOGEN", "27"])
    );
    expect(wrapper.text()).toContain(
      "Die Angaben aus SpaKoo können nicht geändert werden."
    );
  });

  it("givenSpakooVorlageOfAnUeberspannung_thenTakeTheProjektArtFromIt", async () => {
    stubFetch(() =>
      jsonResponse({
        projektArt: "UEBERSPANNUNG",
        projektnummer: "2608512MMB0300",
        adressen: [
          {
            art: "ADRESSE",
            adresse: "FINKENBOGEN",
            hausnummerVon: "27",
            nutzungen: ["UEBERSPANNUNG", "BAUZAUN"],
          },
        ],
      })
    );

    const wrapper = mountView({ spakooProjektnummer: "2608512MMB0300" });
    await flushPromises();

    expect(wrapper.find("#projekt-art").text()).toBe("Überspannung");
    expect(wrapper.findComponent(ProjektForm).props("projektArt")).toBe(
      ProjektRequestDTOProjektArtEnum.UEBERSPANNUNG
    );
  });

  it("givenUnknownSpakooProjektnummer_thenReportItAndReturnToTheProjekte", async () => {
    stubFetch(() => jsonResponse({}, 404));

    const wrapper = mountView({ spakooProjektnummer: "0000000XXX0000" });
    await flushPromises();

    expect(useSnackbarStore().queue).toEqual([
      expect.objectContaining({
        text: "Zu dieser Projektnummer gibt es in SpaKoo kein Projekt.",
      }),
    ]);
    expect(push).toHaveBeenCalledWith("/projekte");
    expect(wrapper.findComponent(ProjektForm).exists()).toBe(false);
  });

  it("givenSpakooVorlageWithoutProjektArt_thenReportItAndReturnToTheProjekte", async () => {
    stubFetch(() =>
      jsonResponse({
        projektnummer: "2507318MMB0300",
        adressen: [],
      })
    );

    const wrapper = mountView({ spakooProjektnummer: "2507318MMB0300" });
    await flushPromises();

    expect(useSnackbarStore().queue).toEqual([
      expect.objectContaining({
        text: "Die Projektdaten aus SpaKoo konnten nicht übernommen werden.",
      }),
    ]);
    expect(push).toHaveBeenCalledWith("/projekte");
    expect(wrapper.findComponent(ProjektForm).exists()).toBe(false);
  });

  it("givenNoSpakooProjektnummer_thenAskSpakooNothing", async () => {
    const fetchSpy = stubFetch(() => jsonResponse({}));

    const wrapper = mountView({
      projektArt: ProjektRequestDTOProjektArtEnum.FLAECHE,
    });
    await flushPromises();

    expect(
      requestedUrls(fetchSpy).filter((url) => url.includes("/spakoo/"))
    ).toEqual([]);
    expect(wrapper.text()).not.toContain(
      "Die Angaben aus SpaKoo können nicht geändert werden."
    );
  });

  it("givenUeberspannung_thenNameItAndPreselectItsNutzung", async () => {
    stubFetch(() => jsonResponse({}));

    const wrapper = mountView({
      projektArt: ProjektRequestDTOProjektArtEnum.UEBERSPANNUNG,
    });
    await flushPromises();

    expect(wrapper.find("#projekt-art").text()).toBe("Überspannung");
    expect(
      wrapper
        .findAllComponents({ name: "VSelect" })
        .find((select) => select.props("label") === "Nutzung")
        ?.props("modelValue")
    ).toEqual([ProjektAdresseRequestDTONutzungenEnum.UEBERSPANNUNG]);
  });
});
