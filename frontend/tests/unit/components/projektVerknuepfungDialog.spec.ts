import type { ProjektSuggestion } from "@/types/projekt/ProjektSuggestion";
import type { ProjektTableRow } from "@/types/projekt/ProjektTableRow";

import { createTestingPinia } from "@pinia/testing";
import { flushPromises, mount } from "@vue/test-utils";
import { afterEach, beforeEach, describe, expect, it, vi } from "vitest";

import ProjektVerknuepfungDialog from "@/components/projekt/ProjektVerknuepfungDialog.vue";
import VorgaengerProjektList from "@/components/projekt/VorgaengerProjektList.vue";
import { STATUS_INDICATORS } from "@/constants";
import vuetify from "@/plugins/vuetify";
import { useSnackbarStore } from "@/stores/snackbar";

// The list loads its suggestions itself.
vi.mock("@/util/projekt/projektSuggestion", () => ({
  fetchVorgaengerSuggestionsSharingAnAdresse: vi.fn().mockResolvedValue([]),
}));

function stubFetch(status: number, body?: unknown): ReturnType<typeof vi.fn> {
  const fetchSpy = vi.fn().mockImplementation(
    () =>
      new Response(body === undefined ? null : JSON.stringify(body), {
        status,
        headers: { "Content-Type": "application/json" },
      })
  );
  vi.stubGlobal("fetch", fetchSpy);
  return fetchSpy;
}

function sentRequest(fetchSpy: ReturnType<typeof vi.fn>) {
  const [url, init] = fetchSpy.mock.calls[0] as [string, RequestInit];
  return { path: new URL(url, location.href).pathname, init };
}

function mountDialog(projekt: ProjektTableRow) {
  const wrapper = mount(ProjektVerknuepfungDialog, {
    props: {
      modelValue: true,
      projekt,
      "onUpdate:modelValue": (open: boolean): void => {
        void wrapper.setProps({ modelValue: open });
      },
    },
    attachTo: document.body,
    global: {
      plugins: [
        vuetify,
        createTestingPinia({ createSpy: vi.fn, stubActions: false }),
      ],
    },
  });
  return wrapper;
}

type Dialog = ReturnType<typeof mountDialog>;

function isOpen(wrapper: Dialog): boolean {
  return wrapper.findComponent({ name: "VDialog" }).props("modelValue");
}

function button(text: string): HTMLButtonElement | undefined {
  return [...document.querySelectorAll<HTMLButtonElement>("button")].find(
    (candidate) => candidate.textContent?.trim() === text
  );
}

async function click(text: string): Promise<void> {
  const target = button(text);
  if (target === undefined) {
    throw new Error(`Kein Button "${text}" im Dialog.`);
  }
  target.click();
  await flushPromises();
}

async function chooseVorgaenger(
  wrapper: Dialog,
  vorgaenger: ProjektSuggestion
): Promise<void> {
  wrapper
    .findComponent(VorgaengerProjektList)
    .vm.$emit("verknuepfen", vorgaenger);
  await flushPromises();
}

describe("ProjektVerknuepfungDialog.vue", () => {
  beforeEach(() => {
    // jsdom has none, and the overlay of the dialog listens to it for its position.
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

  describe("display", () => {
    it("givenLastLinkedProjekt_thenShowTheLinkedProjekteAndOfferToReleaseIt", () => {
      stubFetch(204);
      const wrapper = mountDialog({
        id: "123e4567-e89b-12d3-a456-426614174003",
        projektnummer: "2027-0003",
        abrechnungBeginn: "01.01.2027",
        abrechnungEnde: "31.03.2027",
        anzahlAdressen: 1,
        verknuepfungsstatus: "VERKNUEPFT",
        linkedProjekte: [
          { projektnummer: "2026-0001", current: false },
          { projektnummer: "2026-0002", current: false },
          { projektnummer: "2027-0003", current: true },
        ],
      });

      expect(document.body.textContent).toContain(
        "Verknüpfungen: 2026-0001 → 2026-0002 → 2027-0003"
      );
      expect(button("Vom Vorgänger lösen")).toBeDefined();
      expect(button("Nicht verknüpfen")).toBeUndefined();
      expect(wrapper.findComponent(VorgaengerProjektList).exists()).toBe(false);
    });

    it("givenProjektWithNachfolger_thenShowTheLinkedProjekteAndExplainThatOnlyTheLastOneIsReleased", () => {
      stubFetch(204);
      const wrapper = mountDialog({
        id: "123e4567-e89b-12d3-a456-426614174002",
        projektnummer: "2026-0002",
        abrechnungBeginn: "01.01.2026",
        abrechnungEnde: "31.03.2026",
        anzahlAdressen: 1,
        verknuepfungsstatus: "VERKNUEPFT",
        linkedProjekte: [
          { projektnummer: "2026-0001", current: false },
          { projektnummer: "2026-0002", current: true },
          { projektnummer: "2027-0003", current: false },
        ],
      });

      expect(document.body.textContent).toContain(
        "Verknüpfungen: 2026-0001 → 2026-0002 → 2027-0003"
      );
      expect(document.body.textContent).toContain(
        "Nur das letzte der verknüpften Projekte lässt sich von seinem Vorgänger lösen."
      );
      expect(button("Vom Vorgänger lösen")).toBeUndefined();
      expect(button("Nicht verknüpfen")).toBeUndefined();
      expect(wrapper.findComponent(VorgaengerProjektList).exists()).toBe(false);
    });

    it("givenStandaloneProjekt_thenHandItToTheVorgaengerListAndOfferNichtVerknuepfen", () => {
      stubFetch(200);
      const wrapper = mountDialog({
        id: "123e4567-e89b-12d3-a456-426614174003",
        projektnummer: "2027-0003",
        abrechnungBeginn: "01.01.2027",
        abrechnungEnde: "31.03.2027",
        anzahlAdressen: 1,
        verknuepfungsstatus: "OFFEN",
        linkedProjekte: [],
      });

      expect(
        wrapper
          .findComponent(VorgaengerProjektList)
          .props("nachfolgerProjektId")
      ).toBe("123e4567-e89b-12d3-a456-426614174003");
      const nichtVerknuepfen = button("Nicht verknüpfen");
      expect(nichtVerknuepfen).toBeDefined();
      expect(nichtVerknuepfen?.closest(".v-card-actions")).toBeNull();
      expect(button("Abbrechen")).toBeDefined();
      expect(document.body.textContent).not.toContain("Verknüpfungen");
      expect(document.body.textContent).not.toContain("abgelehnt");
      expect(button("Vom Vorgänger lösen")).toBeUndefined();
    });

    it("givenAbgelehnteVerknuepfung_thenExplainTheDecisionAndStillHandItToTheVorgaengerList", () => {
      stubFetch(200);
      const wrapper = mountDialog({
        id: "123e4567-e89b-12d3-a456-426614174003",
        projektnummer: "2027-0003",
        abrechnungBeginn: "01.01.2027",
        abrechnungEnde: "31.03.2027",
        anzahlAdressen: 1,
        verknuepfungsstatus: "ABGELEHNT",
        linkedProjekte: [],
      });

      expect(document.body.textContent).toContain(
        "Die Verknüpfung dieses Projekts mit einem Vorgänger ist abgelehnt. Über das Plus lässt es sich trotzdem verknüpfen."
      );
      expect(
        wrapper
          .findComponent(VorgaengerProjektList)
          .props("nachfolgerProjektId")
      ).toBe("123e4567-e89b-12d3-a456-426614174003");
      expect(button("Nicht verknüpfen")).toBeUndefined();
      expect(button("Abbrechen")).toBeDefined();
    });
  });

  describe("verknuepfen", () => {
    it("givenChosenVorgaenger_thenPutItAsVorgaenger", async () => {
      const fetchSpy = stubFetch(200, {
        id: "123e4567-e89b-12d3-a456-426614174003",
        projektnummer: "2027-0003",
      });
      const wrapper = mountDialog({
        id: "123e4567-e89b-12d3-a456-426614174003",
        projektnummer: "2027-0003",
        abrechnungBeginn: "01.01.2027",
        abrechnungEnde: "31.03.2027",
        anzahlAdressen: 1,
        verknuepfungsstatus: "OFFEN",
        linkedProjekte: [],
      });

      await chooseVorgaenger(wrapper, {
        id: "123e4567-e89b-12d3-a456-426614174001",
        projektnummer: "2026-0001",
        title: "2026-0001 (01.01.2026 bis 31.03.2026)",
      });

      expect(sentRequest(fetchSpy).init.method).toBe("PUT");
      expect(sentRequest(fetchSpy).path).toMatch(
        /\/projekt\/123e4567-e89b-12d3-a456-426614174003\/vorgaenger$/
      );
      expect(JSON.parse(String(sentRequest(fetchSpy).init.body))).toEqual({
        vorgaengerProjektId: "123e4567-e89b-12d3-a456-426614174001",
      });
    });

    it("givenSavedVerknuepfung_thenReportItCloseAndEmitSaved", async () => {
      stubFetch(200, {
        id: "123e4567-e89b-12d3-a456-426614174003",
        projektnummer: "2027-0003",
      });
      const wrapper = mountDialog({
        id: "123e4567-e89b-12d3-a456-426614174003",
        projektnummer: "2027-0003",
        abrechnungBeginn: "01.01.2027",
        abrechnungEnde: "31.03.2027",
        anzahlAdressen: 1,
        verknuepfungsstatus: "OFFEN",
        linkedProjekte: [],
      });

      await chooseVorgaenger(wrapper, {
        id: "123e4567-e89b-12d3-a456-426614174001",
        projektnummer: "2026-0001",
        title: "2026-0001 (01.01.2026 bis 31.03.2026)",
      });

      expect(useSnackbarStore().queue).toEqual([
        expect.objectContaining({
          text: "Das Projekt 2027-0003 folgt jetzt auf Projekt 2026-0001.",
          color: STATUS_INDICATORS.SUCCESS,
        }),
      ]);
      expect(isOpen(wrapper)).toBe(false);
      expect(wrapper.emitted("saved")).toHaveLength(1);
    });

    it("givenConflict_thenExplainThatTheLinksHaveChangedAndStayOpen", async () => {
      stubFetch(409);
      const wrapper = mountDialog({
        id: "123e4567-e89b-12d3-a456-426614174003",
        projektnummer: "2027-0003",
        abrechnungBeginn: "01.01.2027",
        abrechnungEnde: "31.03.2027",
        anzahlAdressen: 1,
        verknuepfungsstatus: "OFFEN",
        linkedProjekte: [],
      });

      await chooseVorgaenger(wrapper, {
        id: "123e4567-e89b-12d3-a456-426614174001",
        projektnummer: "2026-0001",
        title: "2026-0001 (01.01.2026 bis 31.03.2026)",
      });

      expect(useSnackbarStore().queue).toEqual([
        expect.objectContaining({
          text: "Die Verknüpfungen haben sich inzwischen geändert. Laden Sie die Liste neu und wählen Sie das letzte der verknüpften Projekte.",
          color: STATUS_INDICATORS.ERROR,
        }),
      ]);
      expect(isOpen(wrapper)).toBe(true);
      expect(wrapper.emitted("saved")).toBeUndefined();
    });

    it("givenUnknownProjekt_thenReportItAsNotFound", async () => {
      stubFetch(404);
      const wrapper = mountDialog({
        id: "123e4567-e89b-12d3-a456-426614174003",
        projektnummer: "2027-0003",
        abrechnungBeginn: "01.01.2027",
        abrechnungEnde: "31.03.2027",
        anzahlAdressen: 1,
        verknuepfungsstatus: "OFFEN",
        linkedProjekte: [],
      });

      await chooseVorgaenger(wrapper, {
        id: "123e4567-e89b-12d3-a456-426614174001",
        projektnummer: "2026-0001",
        title: "2026-0001 (01.01.2026 bis 31.03.2026)",
      });

      expect(useSnackbarStore().queue[0]?.text).toBe(
        "Das Projekt wurde nicht gefunden."
      );
    });

    it("givenProjektItself_thenReportThatItCannotBeItsOwnVorgaenger", async () => {
      stubFetch(400);
      const wrapper = mountDialog({
        id: "123e4567-e89b-12d3-a456-426614174003",
        projektnummer: "2027-0003",
        abrechnungBeginn: "01.01.2027",
        abrechnungEnde: "31.03.2027",
        anzahlAdressen: 1,
        verknuepfungsstatus: "OFFEN",
        linkedProjekte: [],
      });

      await chooseVorgaenger(wrapper, {
        id: "123e4567-e89b-12d3-a456-426614174003",
        projektnummer: "2027-0003",
        title: "2027-0003 (01.01.2027 bis 31.03.2027)",
      });

      expect(useSnackbarStore().queue[0]?.text).toBe(
        "Ein Projekt kann nicht sein eigener Vorgänger sein."
      );
    });

    it("givenUnreachableBackend_thenReportThatTheVerknuepfungWasNotSaved", async () => {
      vi.stubGlobal("fetch", vi.fn().mockRejectedValue(new Error("offline")));
      const wrapper = mountDialog({
        id: "123e4567-e89b-12d3-a456-426614174003",
        projektnummer: "2027-0003",
        abrechnungBeginn: "01.01.2027",
        abrechnungEnde: "31.03.2027",
        anzahlAdressen: 1,
        verknuepfungsstatus: "OFFEN",
        linkedProjekte: [],
      });

      await chooseVorgaenger(wrapper, {
        id: "123e4567-e89b-12d3-a456-426614174001",
        projektnummer: "2026-0001",
        title: "2026-0001 (01.01.2026 bis 31.03.2026)",
      });

      expect(useSnackbarStore().queue[0]?.text).toBe(
        "Die Verknüpfung konnte nicht gespeichert werden."
      );
      expect(isOpen(wrapper)).toBe(true);
      expect(wrapper.emitted("saved")).toBeUndefined();
    });

    it("givenRunningRequest_thenMarkTheChosenVorgaengerAsPendingUntilItAnswers", async () => {
      let answer: (response: Response) => void = () => undefined;
      vi.stubGlobal(
        "fetch",
        vi.fn(
          () =>
            new Promise<Response>((resolve) => {
              answer = resolve;
            })
        )
      );
      const wrapper = mountDialog({
        id: "123e4567-e89b-12d3-a456-426614174003",
        projektnummer: "2027-0003",
        abrechnungBeginn: "01.01.2027",
        abrechnungEnde: "31.03.2027",
        anzahlAdressen: 1,
        verknuepfungsstatus: "OFFEN",
        linkedProjekte: [],
      });

      await chooseVorgaenger(wrapper, {
        id: "123e4567-e89b-12d3-a456-426614174001",
        projektnummer: "2026-0001",
        title: "2026-0001 (01.01.2026 bis 31.03.2026)",
      });

      expect(
        wrapper.findComponent(VorgaengerProjektList).props("pendingProjektId")
      ).toBe("123e4567-e89b-12d3-a456-426614174001");
      expect(
        wrapper.findComponent(VorgaengerProjektList).props("disabled")
      ).toBe(true);
      expect(button("Nicht verknüpfen")?.disabled).toBe(true);

      answer(new Response(null, { status: 409 }));
      await flushPromises();

      expect(
        wrapper.findComponent(VorgaengerProjektList).props("pendingProjektId")
      ).toBeUndefined();
      expect(
        wrapper.findComponent(VorgaengerProjektList).props("disabled")
      ).toBe(false);
      expect(button("Nicht verknüpfen")?.disabled).toBe(false);
    });
  });

  describe("nichtVerknuepfen", () => {
    it("givenNichtVerknuepfen_thenStoreTheDecision", async () => {
      const fetchSpy = stubFetch(200, {
        id: "123e4567-e89b-12d3-a456-426614174003",
        projektnummer: "2027-0003",
        verknuepfungAbgelehnt: true,
      });
      mountDialog({
        id: "123e4567-e89b-12d3-a456-426614174003",
        projektnummer: "2027-0003",
        abrechnungBeginn: "01.01.2027",
        abrechnungEnde: "31.03.2027",
        anzahlAdressen: 1,
        verknuepfungsstatus: "OFFEN",
        linkedProjekte: [],
      });

      await click("Nicht verknüpfen");

      expect(sentRequest(fetchSpy).init.method).toBe("PUT");
      expect(sentRequest(fetchSpy).path).toMatch(
        /\/projekt\/123e4567-e89b-12d3-a456-426614174003\/verknuepfung-abgelehnt$/
      );
    });

    it("givenStoredDecision_thenReportItCloseAndEmitSaved", async () => {
      stubFetch(200, {
        id: "123e4567-e89b-12d3-a456-426614174003",
        projektnummer: "2027-0003",
        verknuepfungAbgelehnt: true,
      });
      const wrapper = mountDialog({
        id: "123e4567-e89b-12d3-a456-426614174003",
        projektnummer: "2027-0003",
        abrechnungBeginn: "01.01.2027",
        abrechnungEnde: "31.03.2027",
        anzahlAdressen: 1,
        verknuepfungsstatus: "OFFEN",
        linkedProjekte: [],
      });

      await click("Nicht verknüpfen");

      expect(useSnackbarStore().queue).toEqual([
        expect.objectContaining({
          text: "Das Projekt 2027-0003 wird mit keinem Vorgänger verknüpft.",
          color: STATUS_INDICATORS.SUCCESS,
        }),
      ]);
      expect(isOpen(wrapper)).toBe(false);
      expect(wrapper.emitted("saved")).toHaveLength(1);
    });

    it("givenProjektLinkedMeanwhile_thenExplainItAndStayOpen", async () => {
      stubFetch(409);
      const wrapper = mountDialog({
        id: "123e4567-e89b-12d3-a456-426614174003",
        projektnummer: "2027-0003",
        abrechnungBeginn: "01.01.2027",
        abrechnungEnde: "31.03.2027",
        anzahlAdressen: 1,
        verknuepfungsstatus: "OFFEN",
        linkedProjekte: [],
      });

      await click("Nicht verknüpfen");

      expect(useSnackbarStore().queue).toEqual([
        expect.objectContaining({
          text: "Das Projekt ist inzwischen mit einem anderen Projekt verknüpft. Laden Sie die Liste neu.",
          color: STATUS_INDICATORS.ERROR,
        }),
      ]);
      expect(isOpen(wrapper)).toBe(true);
      expect(wrapper.emitted("saved")).toBeUndefined();
    });

    it("givenRunningDecision_thenDisableTheListUntilItAnswers", async () => {
      let answer: (response: Response) => void = () => undefined;
      vi.stubGlobal(
        "fetch",
        vi.fn(
          () =>
            new Promise<Response>((resolve) => {
              answer = resolve;
            })
        )
      );
      const wrapper = mountDialog({
        id: "123e4567-e89b-12d3-a456-426614174003",
        projektnummer: "2027-0003",
        abrechnungBeginn: "01.01.2027",
        abrechnungEnde: "31.03.2027",
        anzahlAdressen: 1,
        verknuepfungsstatus: "OFFEN",
        linkedProjekte: [],
      });

      await click("Nicht verknüpfen");

      expect(
        wrapper.findComponent(VorgaengerProjektList).props("disabled")
      ).toBe(true);
      expect(
        wrapper.findComponent(VorgaengerProjektList).props("pendingProjektId")
      ).toBeUndefined();

      answer(new Response(null, { status: 409 }));
      await flushPromises();

      expect(
        wrapper.findComponent(VorgaengerProjektList).props("disabled")
      ).toBe(false);
    });
  });

  describe("verknuepfungLoesen", () => {
    it("givenLastLinkedProjekt_thenDeleteItsVorgaenger", async () => {
      const fetchSpy = stubFetch(204);
      mountDialog({
        id: "123e4567-e89b-12d3-a456-426614174003",
        projektnummer: "2027-0003",
        abrechnungBeginn: "01.01.2027",
        abrechnungEnde: "31.03.2027",
        anzahlAdressen: 1,
        verknuepfungsstatus: "VERKNUEPFT",
        linkedProjekte: [
          { projektnummer: "2026-0001", current: false },
          { projektnummer: "2027-0003", current: true },
        ],
      });

      await click("Vom Vorgänger lösen");

      expect(sentRequest(fetchSpy).init.method).toBe("DELETE");
      expect(sentRequest(fetchSpy).path).toMatch(
        /\/projekt\/123e4567-e89b-12d3-a456-426614174003\/vorgaenger$/
      );
    });

    it("givenReleasedVerknuepfung_thenReportItCloseAndEmitSaved", async () => {
      stubFetch(204);
      const wrapper = mountDialog({
        id: "123e4567-e89b-12d3-a456-426614174003",
        projektnummer: "2027-0003",
        abrechnungBeginn: "01.01.2027",
        abrechnungEnde: "31.03.2027",
        anzahlAdressen: 1,
        verknuepfungsstatus: "VERKNUEPFT",
        linkedProjekte: [
          { projektnummer: "2026-0001", current: false },
          { projektnummer: "2027-0003", current: true },
        ],
      });

      await click("Vom Vorgänger lösen");

      expect(useSnackbarStore().queue).toEqual([
        expect.objectContaining({
          text: "Das Projekt 2027-0003 ist von seinem Vorgänger gelöst.",
          color: STATUS_INDICATORS.SUCCESS,
        }),
      ]);
      expect(isOpen(wrapper)).toBe(false);
      expect(wrapper.emitted("saved")).toHaveLength(1);
    });

    it("givenNachfolgerAddedMeanwhile_thenExplainThatOnlyTheLastProjektIsReleasedAndStayOpen", async () => {
      stubFetch(409);
      const wrapper = mountDialog({
        id: "123e4567-e89b-12d3-a456-426614174003",
        projektnummer: "2027-0003",
        abrechnungBeginn: "01.01.2027",
        abrechnungEnde: "31.03.2027",
        anzahlAdressen: 1,
        verknuepfungsstatus: "VERKNUEPFT",
        linkedProjekte: [
          { projektnummer: "2026-0001", current: false },
          { projektnummer: "2027-0003", current: true },
        ],
      });

      await click("Vom Vorgänger lösen");

      expect(useSnackbarStore().queue).toEqual([
        expect.objectContaining({
          text: "Das Projekt hat inzwischen einen Nachfolger. Nur das letzte der verknüpften Projekte lässt sich lösen.",
          color: STATUS_INDICATORS.ERROR,
        }),
      ]);
      expect(isOpen(wrapper)).toBe(true);
      expect(wrapper.emitted("saved")).toBeUndefined();
    });

    it("givenUnknownProjekt_thenReportItAndStayOpen", async () => {
      stubFetch(404);
      const wrapper = mountDialog({
        id: "123e4567-e89b-12d3-a456-426614174003",
        projektnummer: "2027-0003",
        abrechnungBeginn: "01.01.2027",
        abrechnungEnde: "31.03.2027",
        anzahlAdressen: 1,
        verknuepfungsstatus: "VERKNUEPFT",
        linkedProjekte: [
          { projektnummer: "2026-0001", current: false },
          { projektnummer: "2027-0003", current: true },
        ],
      });

      await click("Vom Vorgänger lösen");

      expect(useSnackbarStore().queue[0]?.text).toBe(
        "Das Projekt wurde nicht gefunden."
      );
      expect(isOpen(wrapper)).toBe(true);
      expect(wrapper.emitted("saved")).toBeUndefined();
    });

    it("givenSecondActivationWhileSaving_thenSendOneRequest", async () => {
      let answer: (response: Response) => void = () => undefined;
      const fetchSpy = vi.fn(
        () =>
          new Promise<Response>((resolve) => {
            answer = resolve;
          })
      );
      vi.stubGlobal("fetch", fetchSpy);
      const wrapper = mountDialog({
        id: "123e4567-e89b-12d3-a456-426614174003",
        projektnummer: "2027-0003",
        abrechnungBeginn: "01.01.2027",
        abrechnungEnde: "31.03.2027",
        anzahlAdressen: 1,
        verknuepfungsstatus: "VERKNUEPFT",
        linkedProjekte: [
          { projektnummer: "2026-0001", current: false },
          { projektnummer: "2027-0003", current: true },
        ],
      });

      await click("Vom Vorgänger lösen");
      await click("Vom Vorgänger lösen");
      answer(new Response(null, { status: 204 }));
      await flushPromises();

      expect(fetchSpy).toHaveBeenCalledTimes(1);
      expect(wrapper.emitted("saved")).toHaveLength(1);
    });
  });

  describe("abbrechen", () => {
    it("givenAbbrechen_thenCloseWithoutRequest", async () => {
      const fetchSpy = stubFetch(204);
      const wrapper = mountDialog({
        id: "123e4567-e89b-12d3-a456-426614174003",
        projektnummer: "2027-0003",
        abrechnungBeginn: "01.01.2027",
        abrechnungEnde: "31.03.2027",
        anzahlAdressen: 1,
        verknuepfungsstatus: "VERKNUEPFT",
        linkedProjekte: [
          { projektnummer: "2026-0001", current: false },
          { projektnummer: "2027-0003", current: true },
        ],
      });

      await click("Abbrechen");

      expect(isOpen(wrapper)).toBe(false);
      expect(fetchSpy).not.toHaveBeenCalled();
      expect(wrapper.emitted("saved")).toBeUndefined();
    });

    it("givenAbbrechenOfAStandaloneProjekt_thenCloseWithoutDecision", async () => {
      const fetchSpy = stubFetch(200);
      const wrapper = mountDialog({
        id: "123e4567-e89b-12d3-a456-426614174003",
        projektnummer: "2027-0003",
        abrechnungBeginn: "01.01.2027",
        abrechnungEnde: "31.03.2027",
        anzahlAdressen: 1,
        verknuepfungsstatus: "OFFEN",
        linkedProjekte: [],
      });

      await click("Abbrechen");

      expect(isOpen(wrapper)).toBe(false);
      expect(fetchSpy).not.toHaveBeenCalled();
      expect(wrapper.emitted("saved")).toBeUndefined();
    });

    it("givenRunningRequest_thenKeepTheDialogOpenUntilItAnswers", async () => {
      let answer: (response: Response) => void = () => undefined;
      vi.stubGlobal(
        "fetch",
        vi.fn(
          () =>
            new Promise<Response>((resolve) => {
              answer = resolve;
            })
        )
      );
      const wrapper = mountDialog({
        id: "123e4567-e89b-12d3-a456-426614174003",
        projektnummer: "2027-0003",
        abrechnungBeginn: "01.01.2027",
        abrechnungEnde: "31.03.2027",
        anzahlAdressen: 1,
        verknuepfungsstatus: "VERKNUEPFT",
        linkedProjekte: [
          { projektnummer: "2026-0001", current: false },
          { projektnummer: "2027-0003", current: true },
        ],
      });
      await click("Vom Vorgänger lösen");

      await click("Abbrechen");

      expect(isOpen(wrapper)).toBe(true);
      expect(
        wrapper.findComponent({ name: "VDialog" }).props("persistent")
      ).toBe(true);

      answer(new Response(null, { status: 204 }));
      await flushPromises();

      expect(isOpen(wrapper)).toBe(false);
      expect(wrapper.emitted("saved")).toHaveLength(1);
    });
  });
});
