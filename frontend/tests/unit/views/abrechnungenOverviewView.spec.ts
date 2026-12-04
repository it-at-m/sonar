import { createTestingPinia } from "@pinia/testing";
import { flushPromises, mount } from "@vue/test-utils";
import { afterEach, beforeEach, describe, expect, it, vi } from "vitest";

import AbrechnungTable from "@/components/AbrechnungTable.vue";
import vuetify from "@/plugins/vuetify";
import { useSnackbarStore } from "@/stores/snackbar";
import AbrechnungenOverviewView from "@/views/AbrechnungenOverviewView.vue";

const PROJEKT_ID = "123e4567-e89b-12d3-a456-426614174000";

const push = vi.fn();

vi.mock("vue-router", () => ({
  useRouter: () => ({ push }),
}));

function stubFetch(
  projekt: unknown = {},
  abrechnungsanschluss: unknown = { anlegenMoeglich: true }
): ReturnType<typeof vi.fn> {
  const fetchSpy = vi.fn().mockImplementation((url: string) => {
    let body: unknown = { content: [], page: { totalElements: 0 } };
    if (url.endsWith(`/projekt/${PROJEKT_ID}`)) {
      body = projekt;
    } else if (url.endsWith("/abrechnung/anschluss")) {
      body = abrechnungsanschluss;
    }
    return new Response(JSON.stringify(body), {
      status: 200,
      headers: { "Content-Type": "application/json" },
    });
  });
  vi.stubGlobal("fetch", fetchSpy);
  return fetchSpy;
}

function lastAbrechnungenUrl(fetchSpy: ReturnType<typeof vi.fn>): string {
  return (
    fetchSpy.mock.calls
      .map((call) => String(call[0]))
      .filter((url) => url.includes("/abrechnung"))
      .at(-1) ?? ""
  );
}

function stubFailingFetch(): ReturnType<typeof vi.fn> {
  const fetchSpy = vi.fn().mockRejectedValue(new Error("offline"));
  vi.stubGlobal("fetch", fetchSpy);
  return fetchSpy;
}

async function mountView(fetchSpy = stubFetch()) {
  const wrapper = mount(AbrechnungenOverviewView, {
    props: { projektId: PROJEKT_ID },
    attachTo: document.body,
    global: {
      plugins: [
        vuetify,
        createTestingPinia({ createSpy: vi.fn, stubActions: false }),
      ],
    },
  });
  await flushPromises();
  return { fetchSpy, wrapper };
}

async function clickColumn(
  wrapper: Awaited<ReturnType<typeof mountView>>["wrapper"],
  title: string
): Promise<void> {
  const header = wrapper
    .findAll("th")
    .find((candidate) => candidate.text().startsWith(title));
  await header?.trigger("click");
  await flushPromises();
}

describe("AbrechnungenOverviewView.vue", () => {
  beforeEach(() => {
    vi.stubGlobal(
      "ResizeObserver",
      class {
        observe = vi.fn();
        unobserve = vi.fn();
        disconnect = vi.fn();
      }
    );
    vi.stubGlobal("visualViewport", {
      width: 1024,
      height: 768,
      offsetLeft: 0,
      offsetTop: 0,
      scale: 1,
      addEventListener: vi.fn(),
      removeEventListener: vi.fn(),
    });
  });

  afterEach(() => {
    vi.unstubAllGlobals();
    push.mockReset();
    document.body.innerHTML = "";
  });

  it("givenMount_thenRequestTheFirstPageWithTheDefaultSort", async () => {
    const { fetchSpy } = await mountView();

    expect(lastAbrechnungenUrl(fetchSpy)).toContain("pageNumber=0");
    expect(lastAbrechnungenUrl(fetchSpy)).toContain("sortBy=ZEITRAUM_VON");
    expect(lastAbrechnungenUrl(fetchSpy)).toContain("sortDirection=DESC");
  });

  it("givenSecondColumnClicked_thenRequestBothColumnsInOrder", async () => {
    const { fetchSpy, wrapper } = await mountView();

    await clickColumn(wrapper, "Art");

    expect(lastAbrechnungenUrl(fetchSpy)).toContain(
      "sortBy=ZEITRAUM_VON%2CABRECHNUNGS_ART"
    );
    expect(lastAbrechnungenUrl(fetchSpy)).toContain("sortDirection=DESC%2CASC");
  });

  it("givenThirdColumnClicked_thenRequestAllThreeColumns", async () => {
    const { fetchSpy, wrapper } = await mountView();

    await clickColumn(wrapper, "Art");
    await clickColumn(wrapper, "Geschäftspartner:in");

    expect(lastAbrechnungenUrl(fetchSpy)).toContain(
      "sortBy=ZEITRAUM_VON%2CABRECHNUNGS_ART%2CGESCHAEFTSPARTNER_ID"
    );
    expect(lastAbrechnungenUrl(fetchSpy)).toContain(
      "sortDirection=DESC%2CASC%2CASC"
    );
  });

  it("givenSecondColumnClickedTwice_thenRequestItsFlippedDirection", async () => {
    const { fetchSpy, wrapper } = await mountView();

    await clickColumn(wrapper, "Art");
    await clickColumn(wrapper, "Art");

    expect(lastAbrechnungenUrl(fetchSpy)).toContain(
      "sortBy=ZEITRAUM_VON%2CABRECHNUNGS_ART"
    );
    expect(lastAbrechnungenUrl(fetchSpy)).toContain(
      "sortDirection=DESC%2CDESC"
    );
  });

  it("givenUnsortableColumnClicked_thenSendNoRequest", async () => {
    const { fetchSpy, wrapper } = await mountView();
    const callsAfterMount = fetchSpy.mock.calls.length;

    await clickColumn(wrapper, "Nutzungsobjekte");

    expect(fetchSpy.mock.calls.length).toBe(callsAfterMount);
  });

  it("givenLoadedPage_thenShowItsRowsAndTotal", async () => {
    const fetchSpy = vi.fn().mockImplementation(
      () =>
        new Response(
          JSON.stringify({
            content: [
              {
                id: "123e4567-e89b-12d3-a456-426614174001",
                geschaeftspartnerId: "1000000001",
                zeitraumVon: "2026-01-01",
                zeitraumBis: "2026-03-31",
                abrechnungsArt: "ENDABRECHNUNG",
                nutzungsobjekte: [{ adresse: "A" }],
              },
            ],
            page: { size: 10, number: 0, totalElements: 42, totalPages: 5 },
          }),
          { status: 200, headers: { "Content-Type": "application/json" } }
        )
    );
    vi.stubGlobal("fetch", fetchSpy);

    const { wrapper } = await mountView(fetchSpy);
    const table = wrapper.findComponent(AbrechnungTable);

    expect(table.props("rows")).toHaveLength(1);
    expect(table.props("totalAbrechnungen")).toBe(42);
    expect(table.props("loading")).toBe(false);
  });

  it("givenFailingRequest_thenReportItAndStopTheLoadingIndicator", async () => {
    const { wrapper } = await mountView(stubFailingFetch());

    expect(wrapper.findComponent(AbrechnungTable).props("loading")).toBe(false);
    expect(useSnackbarStore().queue).toHaveLength(1);
  });

  describe("heading", () => {
    it("givenLinkedProjekt_thenNameItAndShowTheLinkedProjekteWithTheProjektInBold", async () => {
      const { wrapper } = await mountView(
        stubFetch({
          id: PROJEKT_ID,
          projektnummer: "2026-0003",
          vorgaengerProjektId: "123e4567-e89b-12d3-a456-426614174012",
          vorgaengerProjekte: [
            {
              id: "123e4567-e89b-12d3-a456-426614174011",
              projektnummer: "2026-0001",
            },
            {
              id: "123e4567-e89b-12d3-a456-426614174012",
              projektnummer: "2026-0002",
            },
          ],
          nachfolgerProjekte: [
            {
              id: "123e4567-e89b-12d3-a456-426614174014",
              projektnummer: "2026-0004",
            },
          ],
        })
      );

      expect(wrapper.find("h1").text()).toBe(
        "Abrechnungen zu Projekt 2026-0003"
      );
      expect(wrapper.text()).toContain(
        "Verknüpfungen: 2026-0001 → 2026-0002 → 2026-0003 → 2026-0004"
      );
      expect(wrapper.find("p strong").text()).toBe("2026-0003");
    });

    it("givenStandaloneProjekt_thenNameOnlyTheProjekt", async () => {
      const { wrapper } = await mountView(
        stubFetch({
          id: PROJEKT_ID,
          projektnummer: "2027-0003",
          vorgaengerProjekte: [],
          nachfolgerProjekte: [],
        })
      );

      expect(wrapper.find("h1").text()).toBe(
        "Abrechnungen zu Projekt 2027-0003"
      );
      expect(wrapper.text()).not.toContain("Verknüpfungen");
    });

    it("givenFailingProjektRequest_thenKeepThePlainHeadingWithoutReport", async () => {
      const fetchSpy = vi
        .fn()
        .mockImplementation((url: string) =>
          url.endsWith(`/projekt/${PROJEKT_ID}`)
            ? Promise.reject(new Error("offline"))
            : new Response(
                JSON.stringify({ content: [], page: { totalElements: 0 } }),
                { status: 200, headers: { "Content-Type": "application/json" } }
              )
        );
      vi.stubGlobal("fetch", fetchSpy);

      const { wrapper } = await mountView(fetchSpy);

      expect(wrapper.find("h1").text()).toBe("Abrechnungen");
      expect(wrapper.text()).not.toContain("Verknüpfungen");
      expect(useSnackbarStore().queue).toHaveLength(0);
    });
  });

  describe("Abrechnung anlegen", () => {
    async function clickAnlegen(
      wrapper: Awaited<ReturnType<typeof mountView>>["wrapper"]
    ): Promise<void> {
      const button = wrapper
        .findAll("button")
        .find((candidate) => candidate.text() === "Abrechnung anlegen");
      await button?.trigger("click");
      await flushPromises();
    }

    it("givenAnlegenMoeglich_thenOpenTheAnlegenView", async () => {
      const { fetchSpy, wrapper } = await mountView(
        stubFetch({}, { anlegenMoeglich: true, zeitraumVon: "2026-07-01" })
      );

      await clickAnlegen(wrapper);

      expect(fetchSpy.mock.calls.map((call) => String(call[0]))).toContainEqual(
        expect.stringContaining(`/projekt/${PROJEKT_ID}/abrechnung/anschluss`)
      );
      expect(push).toHaveBeenCalledWith(
        `/projekte/${PROJEKT_ID}/abrechnungen/anlegen`
      );
      expect(document.body.textContent).not.toContain(
        "Abrechnung kann nicht angelegt werden"
      );
    });

    it("givenVorgaengerWithoutAbrechnung_thenExplainItInADialogAndStay", async () => {
      const { wrapper } = await mountView(
        stubFetch(
          {
            id: PROJEKT_ID,
            projektnummer: "2026-0003",
            vorgaengerProjekte: [
              {
                id: "123e4567-e89b-12d3-a456-426614174011",
                projektnummer: "2026-0001",
              },
              {
                id: "123e4567-e89b-12d3-a456-426614174012",
                projektnummer: "2026-0002",
              },
            ],
            nachfolgerProjekte: [],
          },
          { anlegenMoeglich: false }
        )
      );

      await clickAnlegen(wrapper);

      expect(push).not.toHaveBeenCalled();
      expect(document.body.textContent).toContain(
        "Abrechnung kann nicht angelegt werden"
      );
      expect(document.body.textContent).toContain(
        "Das Vorgängerprojekt 2026-0002 hat noch keine Abrechnung."
      );
    });

    it("givenFailingAnschlussRequest_thenReportItAndStay", async () => {
      const fetchSpy = vi
        .fn()
        .mockImplementation((url: string) =>
          url.endsWith("/abrechnung/anschluss")
            ? Promise.reject(new Error("offline"))
            : new Response(
                JSON.stringify({ content: [], page: { totalElements: 0 } }),
                { status: 200, headers: { "Content-Type": "application/json" } }
              )
        );
      vi.stubGlobal("fetch", fetchSpy);
      const { wrapper } = await mountView(fetchSpy);

      await clickAnlegen(wrapper);

      expect(push).not.toHaveBeenCalled();
      expect(useSnackbarStore().queue).toHaveLength(1);
    });
  });
});
