import type { AbrechnungForm } from "@/types/abrechnung/AbrechnungForm";
import type { NavigationGuard, RouteLocationNormalized } from "vue-router";

import { createTestingPinia } from "@pinia/testing";
import { flushPromises, mount } from "@vue/test-utils";
import { afterEach, beforeEach, describe, expect, it, vi } from "vitest";
import { onBeforeRouteLeave } from "vue-router";

import {
  AbrechnungRequestDTOAbrechnungsArtEnum,
  ProjektAdresseRequestDTONutzungenEnum,
  ProjektRequestDTOProjektArtEnum,
} from "@/api/generated/sonar-backend";
import AbrechnungTabs from "@/components/AbrechnungTabs.vue";
import SonarDateField from "@/components/common/SonarDateField.vue";
import { useAbrechnungForm } from "@/composables/abrechnungForm";
import vuetify from "@/plugins/vuetify";
import { useSnackbarStore } from "@/stores/snackbar";
import AbrechnungAnlegenView from "@/views/AbrechnungAnlegenView.vue";

const PROJEKT_ID = "123e4567-e89b-12d3-a456-426614174000";
const VORGAENGER_ABRECHNUNG_ID = "123e4567-e89b-12d3-a456-426614174001";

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

function stubFetch({
  projekt = { projektnummer: "P-0001", projektArt: "FLAECHE", adressen: [] },
  abrechnungsanschluss = { anlegenMoeglich: true },
  vorgaengerAbrechnung = {},
  saveResponse,
}: {
  projekt?: unknown;
  abrechnungsanschluss?: unknown;
  vorgaengerAbrechnung?: unknown;
  saveResponse?: () => Response | Promise<Response>;
} = {}): ReturnType<typeof vi.fn> {
  const fetchSpy = vi.fn().mockImplementation((url: string) => {
    if (url.endsWith(`/projekt/${PROJEKT_ID}`)) {
      return jsonResponse(projekt);
    }
    if (url.includes("/berechnung/preview")) {
      return jsonResponse({
        lfdNr: 1,
        abrechnungszeitraumVon: "2026-01-05",
        abrechnungszeitraumBis: "2026-01-25",
        zusammenfassung: "Abrechnung 1 von Bauprojekt P-0001",
        berechnungslog: "====>>>> Die Gesamtgebühren betragen 162,00€",
        gebuehrFlaechen: 162,
        gebuehrUeberspannungen: 0,
        gebuehrVerwaltung: 0,
        gebuehrGesamt: 162,
        gebuehrZahlung: 162,
        bescheiddatenFlaechen: [],
        abrechnungenUeberspannungen: [],
      });
    }
    if (url.endsWith("/abrechnung/anschluss")) {
      return jsonResponse(abrechnungsanschluss);
    }
    if (url.endsWith("/abrechnung/nutzungsobjekt")) {
      return jsonResponse([]);
    }
    if (url.includes(`/abrechnung/${VORGAENGER_ABRECHNUNG_ID}`)) {
      return jsonResponse(vorgaengerAbrechnung);
    }
    if (
      saveResponse !== undefined &&
      url.endsWith(`/projekt/${PROJEKT_ID}/abrechnung`)
    ) {
      return saveResponse();
    }
    if (url.includes("/geschaeftspartner/")) {
      return jsonResponse({ name1: "Bau GmbH" });
    }
    return jsonResponse({ projektnummer: "P-0001", adressen: [] });
  });
  vi.stubGlobal("fetch", fetchSpy);
  return fetchSpy;
}

function requests(
  fetchSpy: ReturnType<typeof vi.fn>
): { url: string; method: string | undefined; body: unknown }[] {
  return fetchSpy.mock.calls.map((call) => {
    const init = call[1] as RequestInit | undefined;
    return {
      url: call[0] as string,
      method: init?.method,
      body:
        init?.body === undefined ? undefined : JSON.parse(String(init.body)),
    };
  });
}

function itemAt<T>(items: readonly T[], index = 0): T {
  const item = items[index];
  if (item === undefined) {
    throw new Error(`Kein Element an Position ${index}.`);
  }
  return item;
}

function mountView(props: {
  projektId: string;
  vorgaengerAbrechnungId?: string;
}) {
  return mount(AbrechnungAnlegenView, {
    props,
    attachTo: document.body,
    global: {
      plugins: [
        vuetify,
        createTestingPinia({ createSpy: vi.fn, stubActions: false }),
      ],
      stubs: { YesNoDialog: true },
    },
  });
}

async function enterAbrechnung(
  wrapper: ReturnType<typeof mountView>,
  abrechnung: AbrechnungForm
): Promise<void> {
  wrapper
    .findComponent(AbrechnungTabs)
    .vm.$emit("update:modelValue", abrechnung);
  await flushPromises();
}

function berechnenButton(wrapper: ReturnType<typeof mountView>) {
  return wrapper
    .findAll("button")
    .find((button) => button.text() === "Berechnen");
}

async function clickBerechnen(
  wrapper: ReturnType<typeof mountView>
): Promise<void> {
  await berechnenButton(wrapper)?.trigger("click");
  await flushPromises();
}

function zeitraumVonField(wrapper: ReturnType<typeof mountView>) {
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
    push.mockClear();
    vi.mocked(onBeforeRouteLeave).mockClear();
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

  it("givenAnInvalidForm_thenFocusTheFirstErrorInsteadOfCalculating", async () => {
    const fetchSpy = stubFetch();
    const wrapper = mountView({ projektId: PROJEKT_ID });
    await flushPromises();

    await clickBerechnen(wrapper);

    expect(document.activeElement?.id).toBe("basis-geschaeftspartner-id");
    expect(
      requests(fetchSpy).filter(({ url }) => url.includes("/berechnung/"))
    ).toEqual([]);
  });

  it("givenAValidForm_thenCalculateItWithoutSaving", async () => {
    const fetchSpy = stubFetch();
    const wrapper = mountView({ projektId: PROJEKT_ID });
    await flushPromises();
    const { abrechnung, startWithProjektArt } = useAbrechnungForm();
    startWithProjektArt(ProjektRequestDTOProjektArtEnum.FLAECHE);
    abrechnung.value.geschaeftspartnerId = "1000000001";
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
    await enterAbrechnung(wrapper, abrechnung.value);

    await clickBerechnen(wrapper);

    const previews = requests(fetchSpy).filter(({ url }) =>
      url.includes("/berechnung/preview")
    );
    expect(previews).toHaveLength(1);
    expect(itemAt(previews).url).toContain(
      `/projekt/${PROJEKT_ID}/abrechnung/berechnung/preview`
    );
    expect(itemAt(previews).url).not.toContain("berechnungsdatum");
    expect(itemAt(previews).method).toBe("POST");
    expect(
      requests(fetchSpy).filter(({ url }) =>
        url.endsWith(`/projekt/${PROJEKT_ID}/abrechnung`)
      )
    ).toEqual([]);
    expect(push).not.toHaveBeenCalled();
    expect(document.body.textContent).toContain("Ergebnis der Berechnung");
  });

  it("givenACalculatedForm_thenStillAskBeforeLeaving", async () => {
    stubFetch();
    const wrapper = mountView({ projektId: PROJEKT_ID });
    await flushPromises();
    const { abrechnung, startWithProjektArt } = useAbrechnungForm();
    startWithProjektArt(ProjektRequestDTOProjektArtEnum.FLAECHE);
    abrechnung.value.geschaeftspartnerId = "1000000001";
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
    await enterAbrechnung(wrapper, abrechnung.value);
    await clickBerechnen(wrapper);

    const next = vi.fn();
    const leaveGuard = vi.mocked(onBeforeRouteLeave).mock.calls[0]?.[0];
    await leaveGuard?.(
      {} as RouteLocationNormalized,
      {} as RouteLocationNormalized,
      next
    );
    await flushPromises();

    expect(next).not.toHaveBeenCalled();
    expect(
      wrapper.findComponent({ name: "YesNoDialog" }).props("modelValue")
    ).toBe(true);
  });

  it("givenANewVersion_thenCalculateItWithoutSavingIt", async () => {
    const fetchSpy = stubFetch({
      vorgaengerAbrechnung: {
        id: VORGAENGER_ABRECHNUNG_ID,
        projektId: PROJEKT_ID,
        versionsnummer: 1,
        geschaeftspartnerId: "1000000001",
        zustellungsbevollmaechtigterGenutzt: false,
        zeitraumVon: "2026-01-05",
        zeitraumBis: "2026-01-25",
        abrechnungsArt: "ENDABRECHNUNG",
        neuereVersionVorhanden: false,
        nutzungsobjekte: [
          {
            id: "123e4567-e89b-12d3-a456-426614174002",
            art: "ADRESSE",
            adresse: "Marienplatz",
            hausnummerVon: "8",
            nutzungen: ["BAUZAUN"],
            aufschlag50prozent: true,
            positionen: [
              {
                id: "123e4567-e89b-12d3-a456-426614174003",
                beginn: "2026-01-05",
                ende: "2026-01-25",
                laenge: 12,
                breite: 3,
                flaeche: 36,
              },
            ],
            masten: [],
          },
        ],
      },
    });
    const wrapper = mountView({
      projektId: PROJEKT_ID,
      vorgaengerAbrechnungId: VORGAENGER_ABRECHNUNG_ID,
    });
    await flushPromises();

    await clickBerechnen(wrapper);

    const previews = requests(fetchSpy).filter(({ url }) =>
      url.includes("/berechnung/preview")
    );
    expect(previews).toHaveLength(1);
    expect(itemAt(previews).url).toContain(
      `/projekt/${PROJEKT_ID}/abrechnung/berechnung/preview`
    );
    expect(itemAt(previews).body).toMatchObject({
      nutzungsobjekte: [{ adresse: "Marienplatz", aufschlag50prozent: true }],
    });
    expect(
      requests(fetchSpy).filter(({ url }) => url.endsWith("/version"))
    ).toEqual([]);
    expect(push).not.toHaveBeenCalled();
  });

  it("givenARunningSave_thenDisableTheBerechnenButton", async () => {
    let answerSave: (response: Response) => void = () => undefined;
    stubFetch({
      saveResponse: () =>
        new Promise<Response>((resolve) => {
          answerSave = resolve;
        }),
    });
    const wrapper = mountView({ projektId: PROJEKT_ID });
    await flushPromises();
    const { abrechnung, startWithProjektArt } = useAbrechnungForm();
    startWithProjektArt(ProjektRequestDTOProjektArtEnum.FLAECHE);
    abrechnung.value.geschaeftspartnerId = "1000000001";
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
    await enterAbrechnung(wrapper, abrechnung.value);

    await wrapper.find("form").trigger("submit");
    await flushPromises();

    expect(berechnenButton(wrapper)?.attributes("disabled")).toBeDefined();

    answerSave(
      jsonResponse(
        { id: "123e4567-e89b-12d3-a456-426614174004", versionsnummer: 1 },
        201
      )
    );
    await flushPromises();

    expect(berechnenButton(wrapper)?.attributes("disabled")).toBeUndefined();
  });

  it("givenZeitraumVonVorgegeben_thenFillItAndDisableIt", async () => {
    stubFetch({
      abrechnungsanschluss: {
        anlegenMoeglich: true,
        zeitraumVon: "2026-07-01",
      },
    });

    const wrapper = mountView({ projektId: PROJEKT_ID });
    await flushPromises();

    expect(zeitraumVonField(wrapper).props("modelValue")).toBe("2026-07-01");
    expect(zeitraumVonField(wrapper).props("disabled")).toBe(true);
    expect(wrapper.text()).toContain(
      "Schließt an die letzte Abrechnung des Vorgängerprojekts an"
    );
  });

  it("givenZeitraumVonVorgegeben_whenLeavingUntouched_thenLeaveWithoutAsking", async () => {
    stubFetch({
      abrechnungsanschluss: {
        anlegenMoeglich: true,
        zeitraumVon: "2026-07-01",
      },
    });
    mountView({ projektId: PROJEKT_ID });
    await flushPromises();
    const guard = vi.mocked(onBeforeRouteLeave).mock.calls[0]?.[0] as
      NavigationGuard | undefined;
    const next = vi.fn();

    await guard?.call(undefined, {} as never, {} as never, next);

    expect(next).toHaveBeenCalledWith();
  });

  it("givenNoAnschluss_thenLeaveZeitraumVonEmptyAndOpen", async () => {
    stubFetch({ abrechnungsanschluss: { anlegenMoeglich: true } });

    const wrapper = mountView({ projektId: PROJEKT_ID });
    await flushPromises();

    expect(zeitraumVonField(wrapper).props("modelValue")).toBe("");
    expect(zeitraumVonField(wrapper).props("disabled")).toBe(false);
  });

  it("givenVorgaengerWithoutAbrechnung_thenReportItAndReturnToTheOverview", async () => {
    stubFetch({ abrechnungsanschluss: { anlegenMoeglich: false } });

    mountView({ projektId: PROJEKT_ID });
    await flushPromises();

    expect(push).toHaveBeenCalledWith(`/projekte/${PROJEKT_ID}/abrechnungen`);
    expect(useSnackbarStore().queue).toHaveLength(1);
  });

  it("givenFailingAnschlussRequest_thenReportItAndReturnToTheOverview", async () => {
    const fetchSpy = vi.fn().mockImplementation((url: string) => {
      if (url.endsWith(`/projekt/${PROJEKT_ID}`)) {
        return jsonResponse({ projektArt: "FLAECHE", adressen: [] });
      }
      return url.endsWith("/abrechnung/anschluss")
        ? Promise.reject(new Error("offline"))
        : jsonResponse([]);
    });
    vi.stubGlobal("fetch", fetchSpy);

    mountView({ projektId: PROJEKT_ID });
    await flushPromises();

    expect(push).toHaveBeenCalledWith(`/projekte/${PROJEKT_ID}/abrechnungen`);
    expect(useSnackbarStore().queue).toHaveLength(1);
  });

  it("givenNewVersion_thenDoNotAskForTheAnschluss", async () => {
    const fetchSpy = stubFetch({
      abrechnungsanschluss: { anlegenMoeglich: false },
      vorgaengerAbrechnung: {
        id: VORGAENGER_ABRECHNUNG_ID,
        projektId: PROJEKT_ID,
        versionsnummer: 1,
        geschaeftspartnerId: "1000000001",
        zustellungsbevollmaechtigterGenutzt: false,
        zeitraumVon: "2026-01-01",
        zeitraumBis: "2026-03-31",
        abrechnungsArt: "ENDABRECHNUNG",
        nutzungsobjekte: [],
      },
    });

    const wrapper = mountView({
      projektId: PROJEKT_ID,
      vorgaengerAbrechnungId: VORGAENGER_ABRECHNUNG_ID,
    });
    await flushPromises();

    expect(
      requests(fetchSpy).filter(({ url }) =>
        url.endsWith("/abrechnung/anschluss")
      )
    ).toEqual([]);
    expect(push).not.toHaveBeenCalled();
    expect(zeitraumVonField(wrapper).props("disabled")).toBe(false);
  });

  it("givenUeberspannungProjekt_thenStartWithTheNutzungAndTwoMasten", async () => {
    stubFetch({
      projekt: {
        projektnummer: "P-0002",
        projektArt: "UEBERSPANNUNG",
        adressen: [],
      },
    });

    const wrapper = mountView({ projektId: PROJEKT_ID });
    await flushPromises();

    const tabs = wrapper.findComponent(AbrechnungTabs);
    expect(tabs.props("projektArt")).toBe(
      ProjektRequestDTOProjektArtEnum.UEBERSPANNUNG
    );
    const nutzungsobjekt = itemAt(tabs.props("modelValue").nutzungsobjekte);
    expect(nutzungsobjekt.nutzungen).toEqual([
      ProjektAdresseRequestDTONutzungenEnum.UEBERSPANNUNG,
    ]);
    expect(nutzungsobjekt.positionen).toEqual([]);
    expect(nutzungsobjekt.masten).toHaveLength(2);
  });

  it("givenProjektAdressen_thenOfferThemForTakeOverInTheirOrder", async () => {
    stubFetch({
      projekt: {
        projektnummer: "P-0001",
        projektArt: "FLAECHE",
        adressen: [
          {
            art: "ADRESSE",
            adresse: "Marienplatz",
            hausnummerVon: "8",
            unerlaubteNutzungVon: "2026-01-05",
            unerlaubteNutzungBis: "2026-01-10",
            tageUnerlaubteNutzung: 6,
            anzahlMahnungen: 2,
            sondernutzungErlaubt: true,
          },
          {
            art: "FLURSTUECK",
            flurstueck: "1234/5",
            gemarkung: "Sendling",
            anzahlMahnungen: 0,
            sondernutzungErlaubt: false,
          },
        ],
      },
    });

    const wrapper = mountView({ projektId: PROJEKT_ID });
    await flushPromises();

    const suggestions = wrapper
      .findComponent(AbrechnungTabs)
      .props("suggestions");
    expect(suggestions).toHaveLength(2);
    expect(suggestions?.[0]?.adresse).toBe("Marienplatz");
    expect(suggestions?.[0]?.unerlaubteNutzungVon).toBe("2026-01-05");
    expect(suggestions?.[1]?.flurstueck).toBe("1234/5");
  });

  it("givenFailingProjektRequest_thenReportItAndReturnToTheOverview", async () => {
    const fetchSpy = vi.fn().mockImplementation((url: string) => {
      if (url.endsWith(`/projekt/${PROJEKT_ID}`)) {
        return Promise.reject(new Error("offline"));
      }
      if (url.endsWith("/abrechnung/anschluss")) {
        return jsonResponse({ anlegenMoeglich: true });
      }
      return jsonResponse([]);
    });
    vi.stubGlobal("fetch", fetchSpy);

    const wrapper = mountView({ projektId: PROJEKT_ID });
    await flushPromises();

    expect(useSnackbarStore().queue).toEqual([
      expect.objectContaining({
        text: "Das Projekt konnte nicht geladen werden. Es lässt sich daher keine Abrechnung anlegen.",
      }),
    ]);
    expect(push).toHaveBeenCalledWith(`/projekte/${PROJEKT_ID}/abrechnungen`);
    expect(
      requests(fetchSpy).filter(({ url }) =>
        url.endsWith("/abrechnung/anschluss")
      )
    ).toEqual([]);
    expect(wrapper.findComponent(AbrechnungTabs).exists()).toBe(false);
  });

  it("givenProjektWithoutProjektArt_thenReportItAndReturnToTheOverview", async () => {
    stubFetch({
      projekt: { projektnummer: "P-0001", adressen: [] },
      vorgaengerAbrechnung: {
        id: VORGAENGER_ABRECHNUNG_ID,
        nutzungsobjekte: [],
      },
    });

    const wrapper = mountView({
      projektId: PROJEKT_ID,
      vorgaengerAbrechnungId: VORGAENGER_ABRECHNUNG_ID,
    });
    await flushPromises();

    expect(useSnackbarStore().queue).toEqual([
      expect.objectContaining({
        text: "Das Projekt konnte nicht geladen werden. Es lässt sich daher keine neue Version anlegen.",
      }),
    ]);
    expect(push).toHaveBeenCalledWith(`/projekte/${PROJEKT_ID}/abrechnungen`);
    expect(wrapper.findComponent(AbrechnungTabs).exists()).toBe(false);
  });

  it("givenNewVersionWithMastenInAFlaecheProjekt_thenDropTheMastenAndSaySo", async () => {
    stubFetch({
      vorgaengerAbrechnung: {
        id: VORGAENGER_ABRECHNUNG_ID,
        projektId: PROJEKT_ID,
        versionsnummer: 1,
        geschaeftspartnerId: "1000000001",
        zustellungsbevollmaechtigterGenutzt: false,
        zeitraumVon: "2026-01-05",
        zeitraumBis: "2026-01-25",
        abrechnungsArt: "ENDABRECHNUNG",
        nutzungsobjekte: [
          {
            id: "123e4567-e89b-12d3-a456-426614174002",
            art: "ADRESSE",
            adresse: "Marienplatz",
            hausnummerVon: "8",
            aufschlag50prozent: false,
            positionen: [
              {
                beginn: "2026-01-05",
                ende: "2026-01-25",
                flaeche: 36,
              },
            ],
            masten: [{ beginn: "2026-01-01", ende: "2026-01-31" }],
          },
        ],
      },
    });

    const wrapper = mountView({
      projektId: PROJEKT_ID,
      vorgaengerAbrechnungId: VORGAENGER_ABRECHNUNG_ID,
    });
    await flushPromises();

    const nutzungsobjekt = itemAt(
      wrapper.findComponent(AbrechnungTabs).props("modelValue").nutzungsobjekte
    );
    expect(nutzungsobjekt.positionen).toHaveLength(1);
    expect(nutzungsobjekt.masten).toEqual([]);
    expect(useSnackbarStore().queue).toEqual([
      expect.objectContaining({
        text: "Die bisherige Version enthält Masten. Ein Projekt der Art Fläche rechnet nur Positionen ab, deshalb übernimmt die neue Version die Masten nicht.",
      }),
    ]);
  });

  it("givenNewVersionWithPositionenInAnUeberspannungProjekt_thenDropThePositionenAndSaySo", async () => {
    stubFetch({
      projekt: {
        projektnummer: "P-0002",
        projektArt: "UEBERSPANNUNG",
        adressen: [],
      },
      vorgaengerAbrechnung: {
        id: VORGAENGER_ABRECHNUNG_ID,
        projektId: PROJEKT_ID,
        versionsnummer: 1,
        geschaeftspartnerId: "1000000001",
        zustellungsbevollmaechtigterGenutzt: false,
        zeitraumVon: "2026-01-05",
        zeitraumBis: "2026-01-25",
        abrechnungsArt: "ENDABRECHNUNG",
        nutzungsobjekte: [
          {
            id: "123e4567-e89b-12d3-a456-426614174002",
            art: "ADRESSE",
            adresse: "Marienplatz",
            hausnummerVon: "8",
            nutzungen: ["UEBERSPANNUNG"],
            aufschlag50prozent: false,
            positionen: [
              {
                beginn: "2026-01-05",
                ende: "2026-01-25",
                flaeche: 36,
              },
            ],
            masten: [{ beginn: "2026-01-01", ende: "2026-01-31" }],
          },
        ],
      },
    });

    const wrapper = mountView({
      projektId: PROJEKT_ID,
      vorgaengerAbrechnungId: VORGAENGER_ABRECHNUNG_ID,
    });
    await flushPromises();

    const nutzungsobjekt = itemAt(
      wrapper.findComponent(AbrechnungTabs).props("modelValue").nutzungsobjekte
    );
    expect(nutzungsobjekt.positionen).toEqual([]);
    expect(nutzungsobjekt.masten).toHaveLength(1);
    expect(useSnackbarStore().queue).toEqual([
      expect.objectContaining({
        text: "Die bisherige Version enthält Positionen. Ein Projekt der Art Überspannung rechnet nur Masten ab, deshalb übernimmt die neue Version die Positionen nicht.",
      }),
    ]);
  });

  it("givenNewVersionWithDroppedRows_whenLeavingUntouched_thenLeaveWithoutAsking", async () => {
    stubFetch({
      vorgaengerAbrechnung: {
        id: VORGAENGER_ABRECHNUNG_ID,
        projektId: PROJEKT_ID,
        versionsnummer: 1,
        geschaeftspartnerId: "1000000001",
        zustellungsbevollmaechtigterGenutzt: false,
        zeitraumVon: "2026-01-05",
        zeitraumBis: "2026-01-25",
        abrechnungsArt: "ENDABRECHNUNG",
        nutzungsobjekte: [
          {
            id: "123e4567-e89b-12d3-a456-426614174002",
            art: "ADRESSE",
            adresse: "Marienplatz",
            hausnummerVon: "8",
            aufschlag50prozent: false,
            positionen: [
              {
                beginn: "2026-01-05",
                ende: "2026-01-25",
                flaeche: 36,
              },
            ],
            masten: [{ beginn: "2026-01-01", ende: "2026-01-31" }],
          },
        ],
      },
    });
    mountView({
      projektId: PROJEKT_ID,
      vorgaengerAbrechnungId: VORGAENGER_ABRECHNUNG_ID,
    });
    await flushPromises();
    const guard = vi.mocked(onBeforeRouteLeave).mock.calls[0]?.[0] as
      NavigationGuard | undefined;
    const next = vi.fn();

    await guard?.call(undefined, {} as never, {} as never, next);

    expect(next).toHaveBeenCalledWith();
  });
});
