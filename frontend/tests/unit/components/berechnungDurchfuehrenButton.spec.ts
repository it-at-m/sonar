import type { BerechnungResponseDTO } from "@/api/generated/sonar-backend";
import type { AbrechnungForm } from "@/types/abrechnung/AbrechnungForm";

import { createTestingPinia } from "@pinia/testing";
import { flushPromises, mount } from "@vue/test-utils";
import { afterEach, beforeEach, describe, expect, it, vi } from "vitest";
import { h } from "vue";

import {
  AbrechnungRequestDTOAbrechnungsArtEnum,
  ProjektRequestDTOProjektArtEnum,
} from "@/api/generated/sonar-backend";
import BerechnungDurchfuehrenButton from "@/components/berechnung/BerechnungDurchfuehrenButton.vue";
import { useAbrechnungForm } from "@/composables/abrechnungForm";
import vuetify from "@/plugins/vuetify";
import { useSnackbarStore } from "@/stores/snackbar";

const PROJEKT_ID = "123e4567-e89b-12d3-a456-426614174000";
const ABRECHNUNG_ID = "123e4567-e89b-12d3-a456-426614174001";
const GESCHAEFTSPARTNER_ID = "1000000001";

const ERGEBNIS: BerechnungResponseDTO = {
  lfdNr: 1,
  abrechnungszeitraumVon: new Date("2025-01-06"),
  abrechnungszeitraumBis: new Date("2025-01-26"),
  zusammenfassung: "Abrechnung 1 von Bauprojekt P-0001",
  berechnungslog: "====>>>> Die Gesamtgebühren betragen 225,00€",
  gebuehrFlaechen: 225,
  gebuehrUeberspannungen: 0,
  gebuehrVerwaltung: 0,
  gebuehrGesamt: 225,
  gebuehrZahlung: 225,
  bescheiddatenFlaechen: [],
  abrechnungenUeberspannungen: [],
};

function jsonResponse(body: unknown): Response {
  return new Response(JSON.stringify(body), {
    status: 200,
    headers: { "Content-Type": "application/json" },
  });
}

function stubFetch({
  projekt = { projektnummer: "P-0001", adressen: [] },
  previewResponse = () => jsonResponse(ERGEBNIS),
}: {
  projekt?: unknown;
  previewResponse?: () => Response | Promise<Response>;
} = {}): ReturnType<typeof vi.fn> {
  const fetchSpy = vi.fn().mockImplementation((url: string) => {
    if (url.includes("/berechnung/preview")) {
      return previewResponse();
    }
    if (url.includes("/geschaeftspartner/")) {
      return jsonResponse({ name1: "Bau GmbH" });
    }
    if (url.includes("/abrechnung/")) {
      return jsonResponse({
        geschaeftspartnerId: GESCHAEFTSPARTNER_ID,
        nutzungsobjekte: [],
      });
    }
    return jsonResponse(projekt);
  });
  vi.stubGlobal("fetch", fetchSpy);
  return fetchSpy;
}

function previewUrl(fetchSpy: ReturnType<typeof vi.fn>): string | undefined {
  return fetchSpy.mock.calls
    .map((call) => call[0] as string)
    .find((url) => url.includes("/berechnung/preview"));
}

function lastPreviewRequest(
  fetchSpy: ReturnType<typeof vi.fn>
): [string, RequestInit] | undefined {
  return fetchSpy.mock.calls
    .filter((call) => (call[0] as string).includes("/berechnung/preview"))
    .map((call): [string, RequestInit] => [
      call[0] as string,
      call[1] as RequestInit,
    ])
    .at(-1);
}

function itemAt<T>(items: readonly T[], index = 0): T {
  const item = items[index];
  if (item === undefined) {
    throw new Error(`Kein Element an Position ${index}.`);
  }
  return item;
}

function mountButton() {
  return mount(BerechnungDurchfuehrenButton, {
    props: {
      abrechnungId: ABRECHNUNG_ID,
      geschaeftspartnerId: GESCHAEFTSPARTNER_ID,
      projektId: PROJEKT_ID,
    },
    attachTo: document.body,
    global: {
      plugins: [
        vuetify,
        createTestingPinia({ createSpy: vi.fn, stubActions: false }),
      ],
    },
  });
}

function mountButtonWithActivator(unsavedAbrechnung: AbrechnungForm) {
  return mount(BerechnungDurchfuehrenButton, {
    props: {
      projektId: PROJEKT_ID,
      unsavedAbrechnung,
    },
    slots: {
      activator: ({
        calculate,
        calculating,
      }: {
        calculate: () => Promise<void>;
        calculating: boolean;
      }) =>
        h(
          "button",
          {
            id: "berechnen",
            type: "button",
            "data-calculating": String(calculating),
            onClick: calculate,
          },
          "Berechnen"
        ),
    },
    attachTo: document.body,
    global: {
      plugins: [
        vuetify,
        createTestingPinia({ createSpy: vi.fn, stubActions: false }),
      ],
    },
  });
}

function isErgebnisOpen(wrapper: ReturnType<typeof mountButton>): boolean {
  const ergebnisDialog = wrapper.findComponent({ name: "VDialog" });
  return ergebnisDialog.exists() && ergebnisDialog.props("modelValue");
}

async function clickButton(
  wrapper: ReturnType<typeof mountButton>
): Promise<void> {
  await wrapper
    .find('[aria-label*="Berechnung der Abrechnung"]')
    .trigger("click");
  await flushPromises();
}

async function clickActivator(
  wrapper: ReturnType<typeof mountButtonWithActivator>
): Promise<void> {
  await wrapper.find("#berechnen").trigger("click");
  await flushPromises();
}

async function showTab(selector: string): Promise<void> {
  document.querySelector<HTMLElement>(selector)?.click();
  await flushPromises();
}

async function closeErgebnis(): Promise<void> {
  const buttons = [...document.querySelectorAll<HTMLElement>("button")];
  buttons.find((button) => button.textContent?.includes("Schließen"))?.click();
  await flushPromises();
}

describe("BerechnungDurchfuehrenButton.vue", () => {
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
    document.body.innerHTML = "";
  });

  it("givenMount_thenShowOnlyTheButton", () => {
    const fetchSpy = stubFetch();
    const wrapper = mountButton();

    expect(
      wrapper
        .find('[aria-label*="Berechnung der Abrechnung"]')
        .attributes("aria-label")
    ).toBe("Berechnung der Abrechnung 1000000001 erstellen");
    expect(isErgebnisOpen(wrapper)).toBe(false);
    expect(previewUrl(fetchSpy)).toBeUndefined();
  });

  it("givenClickedButton_thenRequestThePreviewWithoutAnAbrechnungsdatum", async () => {
    const fetchSpy = stubFetch();
    const wrapper = mountButton();

    await clickButton(wrapper);

    expect(previewUrl(fetchSpy)).toContain(
      `/projekt/${PROJEKT_ID}/abrechnung/${ABRECHNUNG_ID}/berechnung/preview`
    );
    expect(previewUrl(fetchSpy)).not.toContain("berechnungsdatum");
  });

  it("givenAPreview_thenShowTheErgebnisStartingOnTheKontrolldaten", async () => {
    stubFetch();
    const wrapper = mountButton();

    await clickButton(wrapper);

    expect(isErgebnisOpen(wrapper)).toBe(true);
    expect(document.body.textContent).toContain("Ergebnis der Berechnung");
    expect(document.body.textContent).toContain("Projekt: P-0001");
    expect(document.body.textContent).not.toContain("Vorgängerprojekte");
    expect(document.body.textContent).toContain(
      "Geschäftspartner: Bau GmbH (1000000001)"
    );
  });

  it("givenVorgaengerProjekte_thenNameThemInTheKontrolldaten", async () => {
    stubFetch({
      projekt: {
        projektnummer: "P-0003",
        adressen: [],
        vorgaengerProjektId: "123e4567-e89b-12d3-a456-426614174012",
        vorgaengerProjekte: [
          {
            id: "123e4567-e89b-12d3-a456-426614174011",
            projektnummer: "P-0001",
          },
          {
            id: "123e4567-e89b-12d3-a456-426614174012",
            projektnummer: "P-0002",
          },
        ],
      },
    });
    const wrapper = mountButton();

    await clickButton(wrapper);

    expect(document.body.textContent).toContain(
      "Projekt: P-0003, Vorgängerprojekte: P-0001, P-0002"
    );
  });

  it("givenTheZusammenfassungTab_thenShowTheZusammenfassung", async () => {
    stubFetch();
    const wrapper = mountButton();

    await clickButton(wrapper);
    await showTab("#ergebnis-tab-zusammenfassung");

    expect(document.body.textContent).toContain(
      "Abrechnung 1 von Bauprojekt P-0001"
    );
  });

  it("givenTheBerechnungslogTab_thenShowTheGesamtgebuehren", async () => {
    stubFetch();
    const wrapper = mountButton();

    await clickButton(wrapper);
    await showTab("#ergebnis-tab-berechnungslog");

    expect(document.body.textContent).toContain(
      "Die Gesamtgebühren betragen 225,00€"
    );
  });

  it("givenTheBescheiddatenTab_thenShowTheGebuehrenInEuro", async () => {
    stubFetch();
    const wrapper = mountButton();

    await clickButton(wrapper);
    await showTab("#ergebnis-tab-bescheiddaten");

    expect(document.body.textContent).toContain("225,00 €");
  });

  it("givenAFailingPreview_thenReportItWithoutShowingAnErgebnis", async () => {
    vi.stubGlobal("fetch", vi.fn().mockRejectedValue(new Error("offline")));
    const wrapper = mountButton();

    await clickButton(wrapper);

    expect(useSnackbarStore().queue[0]?.text).toBe(
      "Die Berechnung konnte nicht durchgeführt werden."
    );
    expect(isErgebnisOpen(wrapper)).toBe(false);
  });

  it("givenAnUnknownAbrechnung_thenReportItAsNotFound", async () => {
    vi.stubGlobal(
      "fetch",
      vi.fn().mockResolvedValue(new Response("", { status: 404 }))
    );
    const wrapper = mountButton();

    await clickButton(wrapper);

    expect(useSnackbarStore().queue[0]?.text).toBe(
      "Die Abrechnung wurde nicht gefunden."
    );
  });

  it("givenAProjektOutsideTheStadtbezirkeOfTheUser_thenReportTheMissingZustaendigkeit", async () => {
    vi.stubGlobal(
      "fetch",
      vi.fn().mockResolvedValue(new Response("", { status: 403 }))
    );
    const wrapper = mountButton();

    await clickButton(wrapper);

    expect(useSnackbarStore().queue[0]?.text).toBe(
      "Sie sind für den Stadtbezirk dieses Projekts nicht zuständig."
    );
  });

  it("givenARunningBerechnung_thenShowTheButtonLoadingUntilItIsDone", async () => {
    let answerPreview: (response: Response) => void = () => undefined;
    stubFetch({
      previewResponse: () =>
        new Promise<Response>((resolve) => {
          answerPreview = resolve;
        }),
    });
    const wrapper = mountButton();

    await clickButton(wrapper);

    expect(wrapper.findComponent({ name: "VBtn" }).props("loading")).toBe(true);

    answerPreview(jsonResponse(ERGEBNIS));
    await flushPromises();

    expect(wrapper.findComponent({ name: "VBtn" }).props("loading")).toBe(
      false
    );
    expect(document.body.textContent).toContain("Ergebnis der Berechnung");
  });

  it("givenASecondClickWhileCalculating_thenRequestThePreviewOnlyOnce", async () => {
    let answerPreview: (response: Response) => void = () => undefined;
    const fetchSpy = stubFetch({
      previewResponse: () =>
        new Promise<Response>((resolve) => {
          answerPreview = resolve;
        }),
    });
    const wrapper = mountButton();

    await clickButton(wrapper);
    await clickButton(wrapper);
    answerPreview(jsonResponse(ERGEBNIS));
    await flushPromises();

    expect(
      fetchSpy.mock.calls.filter((call) =>
        (call[0] as string).includes("/berechnung/preview")
      )
    ).toHaveLength(1);
  });

  it("givenAnActivator_thenCalculateFromItInsteadOfTheIconButton", async () => {
    const fetchSpy = stubFetch();
    const { abrechnung, startWithProjektArt } = useAbrechnungForm();
    startWithProjektArt(ProjektRequestDTOProjektArtEnum.FLAECHE);
    abrechnung.value.geschaeftspartnerId = GESCHAEFTSPARTNER_ID;
    abrechnung.value.zeitraumVon = "2026-01-05";
    abrechnung.value.zeitraumBis = "2026-01-25";
    abrechnung.value.abrechnungsArt =
      AbrechnungRequestDTOAbrechnungsArtEnum.ENDABRECHNUNG;
    const nutzungsobjekt = itemAt(abrechnung.value.nutzungsobjekte);
    nutzungsobjekt.adresse = "Marienplatz";
    nutzungsobjekt.hausnummerVon = "8";
    const position = itemAt(nutzungsobjekt.positionen);
    position.beginn = "2026-01-05";
    position.ende = "2026-01-25";
    position.laenge = 12;
    position.breite = 3;
    position.flaeche = 36;
    const wrapper = mountButtonWithActivator(abrechnung.value);

    expect(
      wrapper.find('[aria-label*="Berechnung der Abrechnung"]').exists()
    ).toBe(false);

    await clickActivator(wrapper);

    expect(previewUrl(fetchSpy)).toBeDefined();
    expect(isErgebnisOpen(wrapper)).toBe(true);
  });

  it("givenAnActivator_thenTellItWhileTheBerechnungIsRunning", async () => {
    let answerPreview: (response: Response) => void = () => undefined;
    stubFetch({
      previewResponse: () =>
        new Promise<Response>((resolve) => {
          answerPreview = resolve;
        }),
    });
    const { abrechnung, startWithProjektArt } = useAbrechnungForm();
    startWithProjektArt(ProjektRequestDTOProjektArtEnum.FLAECHE);
    abrechnung.value.geschaeftspartnerId = GESCHAEFTSPARTNER_ID;
    abrechnung.value.zeitraumVon = "2026-01-05";
    abrechnung.value.zeitraumBis = "2026-01-25";
    abrechnung.value.abrechnungsArt =
      AbrechnungRequestDTOAbrechnungsArtEnum.ENDABRECHNUNG;
    const nutzungsobjekt = itemAt(abrechnung.value.nutzungsobjekte);
    nutzungsobjekt.adresse = "Marienplatz";
    nutzungsobjekt.hausnummerVon = "8";
    const position = itemAt(nutzungsobjekt.positionen);
    position.beginn = "2026-01-05";
    position.ende = "2026-01-25";
    position.laenge = 12;
    position.breite = 3;
    position.flaeche = 36;
    const wrapper = mountButtonWithActivator(abrechnung.value);

    expect(wrapper.find("#berechnen").attributes("data-calculating")).toBe(
      "false"
    );

    await clickActivator(wrapper);

    expect(wrapper.find("#berechnen").attributes("data-calculating")).toBe(
      "true"
    );

    answerPreview(jsonResponse(ERGEBNIS));
    await flushPromises();

    expect(wrapper.find("#berechnen").attributes("data-calculating")).toBe(
      "false"
    );
  });

  it("givenAnUnsavedAbrechnung_thenPostItForThePreview", async () => {
    const fetchSpy = stubFetch();
    const { abrechnung, startWithProjektArt } = useAbrechnungForm();
    startWithProjektArt(ProjektRequestDTOProjektArtEnum.FLAECHE);
    abrechnung.value.geschaeftspartnerId = GESCHAEFTSPARTNER_ID;
    abrechnung.value.zeitraumVon = "2026-01-05";
    abrechnung.value.zeitraumBis = "2026-01-25";
    abrechnung.value.abrechnungsArt =
      AbrechnungRequestDTOAbrechnungsArtEnum.ENDABRECHNUNG;
    const nutzungsobjekt = itemAt(abrechnung.value.nutzungsobjekte);
    nutzungsobjekt.adresse = "Marienplatz";
    nutzungsobjekt.hausnummerVon = "8";
    const position = itemAt(nutzungsobjekt.positionen);
    position.beginn = "2026-01-05";
    position.ende = "2026-01-25";
    position.laenge = 12;
    position.breite = 3;
    position.flaeche = 36;
    const wrapper = mountButtonWithActivator(abrechnung.value);

    await clickActivator(wrapper);

    const [url, init] = lastPreviewRequest(fetchSpy) ?? [];
    expect(url).toContain(
      `/projekt/${PROJEKT_ID}/abrechnung/berechnung/preview`
    );
    expect(url).not.toContain("berechnungsdatum");
    expect(init?.method).toBe("POST");
    expect(JSON.parse(String(init?.body))).toMatchObject({
      geschaeftspartnerId: GESCHAEFTSPARTNER_ID,
      zeitraumBis: "2026-01-25",
      nutzungsobjekte: [
        {
          adresse: "Marienplatz",
          hausnummerVon: "8",
          positionen: [{ flaeche: 36 }],
        },
      ],
    });
  });

  it("givenAnUnsavedAbrechnung_thenShowItsOwnDataAsKontrolldaten", async () => {
    const fetchSpy = stubFetch();
    const { abrechnung, startWithProjektArt } = useAbrechnungForm();
    startWithProjektArt(ProjektRequestDTOProjektArtEnum.FLAECHE);
    abrechnung.value.geschaeftspartnerId = GESCHAEFTSPARTNER_ID;
    abrechnung.value.zeitraumVon = "2026-01-05";
    abrechnung.value.zeitraumBis = "2026-01-25";
    abrechnung.value.abrechnungsArt =
      AbrechnungRequestDTOAbrechnungsArtEnum.ENDABRECHNUNG;
    const nutzungsobjekt = itemAt(abrechnung.value.nutzungsobjekte);
    nutzungsobjekt.adresse = "Marienplatz";
    nutzungsobjekt.hausnummerVon = "8";
    const position = itemAt(nutzungsobjekt.positionen);
    position.beginn = "2026-01-05";
    position.ende = "2026-01-25";
    position.laenge = 12;
    position.breite = 3;
    position.flaeche = 36;
    const wrapper = mountButtonWithActivator(abrechnung.value);

    await clickActivator(wrapper);

    expect(document.body.textContent).toContain("Projekt: P-0001");
    expect(document.body.textContent).toContain(
      "Geschäftspartner: Bau GmbH (1000000001)"
    );
    expect(document.body.textContent).toContain(
      "Marienplatz 8 (Aufschlag: false)"
    );
    expect(
      fetchSpy.mock.calls
        .map((call) => call[0] as string)
        .filter((url) => /\/abrechnung\/[0-9a-f-]{36}(\?|$)/.test(url))
    ).toEqual([]);
  });

  it("givenAFormChangedAfterThePreview_thenKeepTheKontrolldatenOfThePreview", async () => {
    stubFetch();
    const { abrechnung, startWithProjektArt } = useAbrechnungForm();
    startWithProjektArt(ProjektRequestDTOProjektArtEnum.FLAECHE);
    abrechnung.value.geschaeftspartnerId = GESCHAEFTSPARTNER_ID;
    abrechnung.value.zeitraumVon = "2026-01-05";
    abrechnung.value.zeitraumBis = "2026-01-25";
    abrechnung.value.abrechnungsArt =
      AbrechnungRequestDTOAbrechnungsArtEnum.ENDABRECHNUNG;
    const nutzungsobjekt = itemAt(abrechnung.value.nutzungsobjekte);
    nutzungsobjekt.adresse = "Marienplatz";
    nutzungsobjekt.hausnummerVon = "8";
    const position = itemAt(nutzungsobjekt.positionen);
    position.beginn = "2026-01-05";
    position.ende = "2026-01-25";
    position.laenge = 12;
    position.breite = 3;
    position.flaeche = 36;
    const wrapper = mountButtonWithActivator(abrechnung.value);

    await clickActivator(wrapper);
    itemAt(abrechnung.value.nutzungsobjekte).adresse = "Sendlinger Straße";
    await flushPromises();

    expect(itemAt(abrechnung.value.nutzungsobjekte).adresse).toBe(
      "Sendlinger Straße"
    );
    expect(document.body.textContent).toContain(
      "Marienplatz 8 (Aufschlag: false)"
    );
    expect(document.body.textContent).not.toContain("Sendlinger Straße");
  });

  it("givenAFormChangedWhileThePreviewIsRunning_thenShowTheKontrolldatenOfThePostedForm", async () => {
    let answerPreview: (response: Response) => void = () => undefined;
    const fetchSpy = stubFetch({
      previewResponse: () =>
        new Promise<Response>((resolve) => {
          answerPreview = resolve;
        }),
    });
    const { abrechnung, startWithProjektArt } = useAbrechnungForm();
    startWithProjektArt(ProjektRequestDTOProjektArtEnum.FLAECHE);
    abrechnung.value.geschaeftspartnerId = GESCHAEFTSPARTNER_ID;
    abrechnung.value.zeitraumVon = "2026-01-05";
    abrechnung.value.zeitraumBis = "2026-01-25";
    abrechnung.value.abrechnungsArt =
      AbrechnungRequestDTOAbrechnungsArtEnum.ENDABRECHNUNG;
    const nutzungsobjekt = itemAt(abrechnung.value.nutzungsobjekte);
    nutzungsobjekt.adresse = "Marienplatz";
    nutzungsobjekt.hausnummerVon = "8";
    const position = itemAt(nutzungsobjekt.positionen);
    position.beginn = "2026-01-05";
    position.ende = "2026-01-25";
    position.laenge = 12;
    position.breite = 3;
    position.flaeche = 36;
    const wrapper = mountButtonWithActivator(abrechnung.value);

    await clickActivator(wrapper);
    itemAt(abrechnung.value.nutzungsobjekte).adresse = "Sendlinger Straße";
    answerPreview(jsonResponse(ERGEBNIS));
    await flushPromises();

    const [, init] = lastPreviewRequest(fetchSpy) ?? [];
    expect(JSON.parse(String(init?.body))).toMatchObject({
      nutzungsobjekte: [{ adresse: "Marienplatz", hausnummerVon: "8" }],
    });
    expect(document.body.textContent).toContain(
      "Marienplatz 8 (Aufschlag: false)"
    );
    expect(document.body.textContent).not.toContain("Sendlinger Straße");
  });

  it("givenACalculationAfterAChange_thenPostAndShowTheChangedAbrechnung", async () => {
    const fetchSpy = stubFetch();
    const { abrechnung, startWithProjektArt } = useAbrechnungForm();
    startWithProjektArt(ProjektRequestDTOProjektArtEnum.FLAECHE);
    abrechnung.value.geschaeftspartnerId = GESCHAEFTSPARTNER_ID;
    abrechnung.value.zeitraumVon = "2026-01-05";
    abrechnung.value.zeitraumBis = "2026-01-25";
    abrechnung.value.abrechnungsArt =
      AbrechnungRequestDTOAbrechnungsArtEnum.ENDABRECHNUNG;
    const nutzungsobjekt = itemAt(abrechnung.value.nutzungsobjekte);
    nutzungsobjekt.adresse = "Marienplatz";
    nutzungsobjekt.hausnummerVon = "8";
    const position = itemAt(nutzungsobjekt.positionen);
    position.beginn = "2026-01-05";
    position.ende = "2026-01-25";
    position.laenge = 12;
    position.breite = 3;
    position.flaeche = 36;
    const wrapper = mountButtonWithActivator(abrechnung.value);

    await clickActivator(wrapper);
    await closeErgebnis();
    itemAt(abrechnung.value.nutzungsobjekte).adresse = "Sendlinger Straße";
    await clickActivator(wrapper);

    const [, init] = lastPreviewRequest(fetchSpy) ?? [];
    expect(JSON.parse(String(init?.body))).toMatchObject({
      nutzungsobjekte: [{ adresse: "Sendlinger Straße", hausnummerVon: "8" }],
    });
    expect(document.body.textContent).toContain(
      "Sendlinger Straße 8 (Aufschlag: false)"
    );
    expect(document.body.textContent).not.toContain("Marienplatz 8");
  });

  it("givenARejectedUnsavedAbrechnung_thenAskToCheckTheEntries", async () => {
    vi.stubGlobal(
      "fetch",
      vi.fn().mockResolvedValue(new Response("", { status: 400 }))
    );
    const { abrechnung, startWithProjektArt } = useAbrechnungForm();
    startWithProjektArt(ProjektRequestDTOProjektArtEnum.FLAECHE);
    abrechnung.value.geschaeftspartnerId = GESCHAEFTSPARTNER_ID;
    abrechnung.value.zeitraumVon = "2026-01-05";
    abrechnung.value.zeitraumBis = "2026-01-25";
    abrechnung.value.abrechnungsArt =
      AbrechnungRequestDTOAbrechnungsArtEnum.ENDABRECHNUNG;
    const nutzungsobjekt = itemAt(abrechnung.value.nutzungsobjekte);
    nutzungsobjekt.adresse = "Marienplatz";
    nutzungsobjekt.hausnummerVon = "8";
    const position = itemAt(nutzungsobjekt.positionen);
    position.beginn = "2026-01-05";
    position.ende = "2026-01-25";
    position.laenge = 12;
    position.breite = 3;
    position.flaeche = 36;
    const wrapper = mountButtonWithActivator(abrechnung.value);

    await clickActivator(wrapper);

    expect(useSnackbarStore().queue[0]?.text).toBe(
      "Die Berechnung konnte nicht durchgeführt werden. Bitte prüfen Sie Ihre Eingaben."
    );
    expect(isErgebnisOpen(wrapper)).toBe(false);
  });

  it("givenAnUnknownProjektOrNutzungsobjekt_thenReportItAsNotFound", async () => {
    vi.stubGlobal(
      "fetch",
      vi.fn().mockResolvedValue(new Response("", { status: 404 }))
    );
    const { abrechnung, startWithProjektArt } = useAbrechnungForm();
    startWithProjektArt(ProjektRequestDTOProjektArtEnum.FLAECHE);
    abrechnung.value.geschaeftspartnerId = GESCHAEFTSPARTNER_ID;
    abrechnung.value.zeitraumVon = "2026-01-05";
    abrechnung.value.zeitraumBis = "2026-01-25";
    abrechnung.value.abrechnungsArt =
      AbrechnungRequestDTOAbrechnungsArtEnum.ENDABRECHNUNG;
    const nutzungsobjekt = itemAt(abrechnung.value.nutzungsobjekte);
    nutzungsobjekt.adresse = "Marienplatz";
    nutzungsobjekt.hausnummerVon = "8";
    const position = itemAt(nutzungsobjekt.positionen);
    position.beginn = "2026-01-05";
    position.ende = "2026-01-25";
    position.laenge = 12;
    position.breite = 3;
    position.flaeche = 36;
    const wrapper = mountButtonWithActivator(abrechnung.value);

    await clickActivator(wrapper);

    expect(useSnackbarStore().queue[0]?.text).toBe(
      "Das Projekt oder ein übernommenes Nutzungsobjekt wurde nicht gefunden."
    );
  });

  it("givenAnUnsavedAbrechnungOfAProjektOutsideTheStadtbezirkeOfTheUser_thenReportTheMissingZustaendigkeit", async () => {
    vi.stubGlobal(
      "fetch",
      vi.fn().mockResolvedValue(new Response("", { status: 403 }))
    );
    const { abrechnung, startWithProjektArt } = useAbrechnungForm();
    startWithProjektArt(ProjektRequestDTOProjektArtEnum.FLAECHE);
    abrechnung.value.geschaeftspartnerId = GESCHAEFTSPARTNER_ID;
    abrechnung.value.zeitraumVon = "2026-01-05";
    abrechnung.value.zeitraumBis = "2026-01-25";
    abrechnung.value.abrechnungsArt =
      AbrechnungRequestDTOAbrechnungsArtEnum.ENDABRECHNUNG;
    const nutzungsobjekt = itemAt(abrechnung.value.nutzungsobjekte);
    nutzungsobjekt.adresse = "Marienplatz";
    nutzungsobjekt.hausnummerVon = "8";
    const position = itemAt(nutzungsobjekt.positionen);
    position.beginn = "2026-01-05";
    position.ende = "2026-01-25";
    position.laenge = 12;
    position.breite = 3;
    position.flaeche = 36;
    const wrapper = mountButtonWithActivator(abrechnung.value);

    await clickActivator(wrapper);

    expect(useSnackbarStore().queue[0]?.text).toBe(
      "Sie sind für den Stadtbezirk dieses Projekts nicht zuständig."
    );
  });
});
