import type { NavigationGuard } from "vue-router";

import { createTestingPinia } from "@pinia/testing";
import { flushPromises, mount } from "@vue/test-utils";
import { afterEach, beforeEach, describe, expect, it, vi } from "vitest";
import { onBeforeRouteLeave } from "vue-router";

import SonarDateField from "@/components/common/SonarDateField.vue";
import vuetify from "@/plugins/vuetify";
import { useSnackbarStore } from "@/stores/snackbar";
import AbrechnungAnlegenView from "@/views/AbrechnungAnlegenView.vue";

const PROJEKT_ID = "123e4567-e89b-12d3-a456-426614174000";
const ABRECHNUNG_ID = "123e4567-e89b-12d3-a456-426614174001";

const push = vi.fn();

vi.mock("vue-router", () => ({
  onBeforeRouteLeave: vi.fn(),
  useRouter: () => ({ push }),
}));

function jsonResponse(body: unknown): Response {
  return new Response(JSON.stringify(body), {
    status: 200,
    headers: { "Content-Type": "application/json" },
  });
}

function stubFetch(abrechnungsanschluss: unknown): ReturnType<typeof vi.fn> {
  const fetchSpy = vi.fn().mockImplementation((url: string) => {
    if (url.endsWith("/abrechnung/anschluss")) {
      return jsonResponse(abrechnungsanschluss);
    }
    if (url.endsWith("/abrechnung/nutzungsobjekt")) {
      return jsonResponse([]);
    }
    if (url.endsWith(`/abrechnung/${ABRECHNUNG_ID}`)) {
      return jsonResponse({
        id: ABRECHNUNG_ID,
        projektId: PROJEKT_ID,
        versionsnummer: 1,
        geschaeftspartnerId: "1000000001",
        zustellungsbevollmaechtigterGenutzt: false,
        zeitraumVon: "2026-01-01",
        zeitraumBis: "2026-03-31",
        abrechnungsArt: "ENDABRECHNUNG",
        nutzungsobjekte: [],
      });
    }
    return jsonResponse({ id: PROJEKT_ID, adressen: [] });
  });
  vi.stubGlobal("fetch", fetchSpy);
  return fetchSpy;
}

function requestedUrls(fetchSpy: ReturnType<typeof vi.fn>): string[] {
  return fetchSpy.mock.calls.map((call) => String(call[0]));
}

async function mountView(vorgaengerAbrechnungId?: string) {
  const wrapper = mount(AbrechnungAnlegenView, {
    props: { projektId: PROJEKT_ID, vorgaengerAbrechnungId },
    attachTo: document.body,
    global: {
      plugins: [
        vuetify,
        createTestingPinia({ createSpy: vi.fn, stubActions: false }),
      ],
    },
  });
  await flushPromises();
  return wrapper;
}

function zeitraumVonField(wrapper: Awaited<ReturnType<typeof mountView>>) {
  const field = wrapper
    .findAllComponents(SonarDateField)
    .find((candidate) => candidate.find("#berechnung-zeitraum-von").exists());
  if (field === undefined) {
    throw new Error("Das Feld Zeitraum von fehlt.");
  }
  return field;
}

describe("AbrechnungAnlegenView.vue", () => {
  beforeEach(() => {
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
    vi.mocked(onBeforeRouteLeave).mockReset();
    push.mockReset();
    document.body.innerHTML = "";
  });

  it("givenZeitraumVonVorgegeben_thenFillItAndDisableIt", async () => {
    stubFetch({ anlegenMoeglich: true, zeitraumVon: "2026-07-01" });

    const wrapper = await mountView();

    expect(zeitraumVonField(wrapper).props("modelValue")).toBe("2026-07-01");
    expect(zeitraumVonField(wrapper).props("disabled")).toBe(true);
    expect(wrapper.text()).toContain(
      "Schließt an die letzte Abrechnung des Vorgängerprojekts an"
    );
  });

  it("givenZeitraumVonVorgegeben_whenLeavingUntouched_thenLeaveWithoutAsking", async () => {
    stubFetch({ anlegenMoeglich: true, zeitraumVon: "2026-07-01" });
    await mountView();
    const guard = vi.mocked(onBeforeRouteLeave).mock.calls[0]?.[0] as
      NavigationGuard | undefined;
    const next = vi.fn();

    await guard?.call(undefined, {} as never, {} as never, next);

    expect(next).toHaveBeenCalledWith();
  });

  it("givenNoAnschluss_thenLeaveZeitraumVonEmptyAndOpen", async () => {
    stubFetch({ anlegenMoeglich: true });

    const wrapper = await mountView();

    expect(zeitraumVonField(wrapper).props("modelValue")).toBe("");
    expect(zeitraumVonField(wrapper).props("disabled")).toBe(false);
  });

  it("givenVorgaengerWithoutAbrechnung_thenReportItAndReturnToTheOverview", async () => {
    stubFetch({ anlegenMoeglich: false });

    await mountView();

    expect(push).toHaveBeenCalledWith(`/projekte/${PROJEKT_ID}/abrechnungen`);
    expect(useSnackbarStore().queue).toHaveLength(1);
  });

  it("givenFailingAnschlussRequest_thenReportItAndReturnToTheOverview", async () => {
    const fetchSpy = vi
      .fn()
      .mockImplementation((url: string) =>
        url.endsWith("/abrechnung/anschluss")
          ? Promise.reject(new Error("offline"))
          : jsonResponse([])
      );
    vi.stubGlobal("fetch", fetchSpy);

    await mountView();

    expect(push).toHaveBeenCalledWith(`/projekte/${PROJEKT_ID}/abrechnungen`);
    expect(useSnackbarStore().queue).toHaveLength(1);
  });

  it("givenNewVersion_thenDoNotAskForTheAnschluss", async () => {
    const fetchSpy = stubFetch({ anlegenMoeglich: false });

    const wrapper = await mountView(ABRECHNUNG_ID);

    expect(requestedUrls(fetchSpy)).not.toContainEqual(
      expect.stringContaining("/abrechnung/anschluss")
    );
    expect(push).not.toHaveBeenCalled();
    expect(zeitraumVonField(wrapper).props("disabled")).toBe(false);
  });
});
