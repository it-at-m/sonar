import type { ProjektSuggestion } from "@/types/projekt/ProjektSuggestion";
import type { VorgaengerAuswahl } from "@/types/projekt/VorgaengerAuswahl";

import { flushPromises, mount } from "@vue/test-utils";
import { afterEach, describe, expect, it, vi } from "vitest";

import VorgaengerProjektList from "@/components/projekt/VorgaengerProjektList.vue";
import vuetify from "@/plugins/vuetify";
import { fetchVorgaengerSuggestionsSharingAnAdresse } from "@/util/projekt/projektSuggestion";

vi.mock("@/util/projekt/projektSuggestion", () => ({
  fetchVorgaengerSuggestionsSharingAnAdresse: vi.fn(),
}));

function stubSuggestions(suggestions: ProjektSuggestion[]): void {
  vi.mocked(fetchVorgaengerSuggestionsSharingAnAdresse).mockResolvedValue(
    suggestions
  );
}

function deferredSuggestions() {
  const answers: ((suggestions: ProjektSuggestion[]) => void)[] = [];
  vi.mocked(fetchVorgaengerSuggestionsSharingAnAdresse).mockImplementation(
    () => new Promise((resolve) => answers.push(resolve))
  );
  return {
    async respond(
      index: number,
      suggestions: ProjektSuggestion[]
    ): Promise<void> {
      answers[index]?.(suggestions);
      await flushPromises();
    },
  };
}

function mountList(props: {
  nachfolgerProjektId: string;
  offerKeinVorgaenger?: boolean;
  disabled?: boolean;
}) {
  const wrapper = mount(VorgaengerProjektList, {
    props: {
      ...props,
      modelValue: undefined,
      "onUpdate:modelValue": (auswahl?: VorgaengerAuswahl): void => {
        void wrapper.setProps({ modelValue: auswahl });
      },
    },
    // jsdom only turns a click on a radio into its input event when the radio is in the document.
    attachTo: document.body,
    global: { plugins: [vuetify] },
  });
  return wrapper;
}

type List = ReturnType<typeof mountList>;

function radioLabelled(wrapper: List, label: string) {
  return wrapper.find(`input[type="radio"][aria-label="${label}"]`);
}

function isLoading(wrapper: List): boolean {
  return wrapper.findComponent({ name: "VProgressLinear" }).exists();
}

afterEach(() => {
  vi.mocked(fetchVorgaengerSuggestionsSharingAnAdresse).mockReset();
  document.body.innerHTML = "";
});

describe("VorgaengerProjektList.vue", () => {
  describe("loading", () => {
    it("givenNachfolgerProjekt_thenOfferTheProjekteSharingAnAdresseAsRadios", async () => {
      stubSuggestions([
        {
          id: "123e4567-e89b-12d3-a456-426614174002",
          projektnummer: "2026-0002",
          abrechnungBeginn: "01.04.2026",
          abrechnungEnde: "30.06.2026",
          gemeinsameAdressen: "Hauptstraße 7",
          vorgaengerProjektnummern: [],
        },
        {
          id: "123e4567-e89b-12d3-a456-426614174001",
          projektnummer: "2026-0001",
          abrechnungBeginn: "01.01.2026",
          abrechnungEnde: "31.03.2026",
          gemeinsameAdressen: "Musterstraße 1; Flurstück 123/4, Moosach",
          vorgaengerProjektnummern: [],
        },
      ]);
      const wrapper = mountList({
        nachfolgerProjektId: "123e4567-e89b-12d3-a456-426614174003",
      });

      await flushPromises();

      expect(fetchVorgaengerSuggestionsSharingAnAdresse).toHaveBeenCalledWith(
        "123e4567-e89b-12d3-a456-426614174003"
      );
      expect(wrapper.text()).toContain(
        "Diese Projekte haben eine Adresse mit diesem Projekt gemeinsam und können sein Vorgänger werden."
      );
      expect(
        wrapper
          .findAll(".v-radio")
          .map((radio) => [
            radio.find(".v-label .font-weight-bold").text(),
            ...radio
              .findAll(".v-selection-control__description > div")
              .map((line) => line.text()),
          ])
      ).toEqual([
        [
          "Projekt 2026-0002",
          "01.04.2026 bis 30.06.2026",
          "Gemeinsam: Hauptstraße 7",
        ],
        [
          "Projekt 2026-0001",
          "01.01.2026 bis 31.03.2026",
          "Gemeinsam: Musterstraße 1; Flurstück 123/4, Moosach",
        ],
      ]);
      expect(radioLabelled(wrapper, "Projekt 2026-0002").exists()).toBe(true);
      expect(radioLabelled(wrapper, "Projekt 2026-0001").exists()).toBe(true);
    });

    it("givenNoProjektSharingAnAdresse_thenSayThatNoneCanBecomeVorgaenger", async () => {
      stubSuggestions([]);
      const wrapper = mountList({
        nachfolgerProjektId: "123e4567-e89b-12d3-a456-426614174003",
      });

      await flushPromises();

      expect(wrapper.text()).toContain(
        "Kein Projekt mit einer gemeinsamen Adresse kann Vorgänger dieses Projekts werden."
      );
      expect(wrapper.find(".v-radio-group").exists()).toBe(false);
    });

    it("givenPendingRequest_thenShowLoadingUntilItAnswers", async () => {
      const suggestionsStub = deferredSuggestions();
      const wrapper = mountList({
        nachfolgerProjektId: "123e4567-e89b-12d3-a456-426614174003",
      });
      await flushPromises();

      expect(isLoading(wrapper)).toBe(true);

      await suggestionsStub.respond(0, []);

      expect(isLoading(wrapper)).toBe(false);
    });

    it("givenFailingRequest_thenSayThatTheProjekteCouldNotBeLoaded", async () => {
      vi.mocked(fetchVorgaengerSuggestionsSharingAnAdresse).mockRejectedValue(
        new Error("offline")
      );
      const wrapper = mountList({
        nachfolgerProjektId: "123e4567-e89b-12d3-a456-426614174003",
      });

      await flushPromises();

      expect(wrapper.text()).toContain(
        "Die Projekte für die Auswahl konnten nicht geladen werden."
      );
      expect(wrapper.text()).not.toContain("Kein Projekt");
    });

    it("givenChangedNachfolgerProjektWhileLoading_thenKeepTheListOfTheNewOne", async () => {
      const suggestionsStub = deferredSuggestions();
      const wrapper = mountList({
        nachfolgerProjektId: "123e4567-e89b-12d3-a456-426614174003",
      });
      await flushPromises();

      await wrapper.setProps({
        nachfolgerProjektId: "123e4567-e89b-12d3-a456-426614174004",
      });
      await flushPromises();
      await suggestionsStub.respond(1, [
        {
          id: "123e4567-e89b-12d3-a456-426614174001",
          projektnummer: "2026-0001",
          abrechnungBeginn: "01.01.2026",
          abrechnungEnde: "31.03.2026",
          gemeinsameAdressen: "Musterstraße 1",
          vorgaengerProjektnummern: [],
        },
      ]);
      await suggestionsStub.respond(0, [
        {
          id: "123e4567-e89b-12d3-a456-426614174002",
          projektnummer: "2026-0002",
          abrechnungBeginn: "01.04.2026",
          abrechnungEnde: "30.06.2026",
          gemeinsameAdressen: "Hauptstraße 7",
          vorgaengerProjektnummern: [],
        },
      ]);

      expect(radioLabelled(wrapper, "Projekt 2026-0001").exists()).toBe(true);
      expect(radioLabelled(wrapper, "Projekt 2026-0002").exists()).toBe(false);
      expect(isLoading(wrapper)).toBe(false);
    });
  });

  describe("keinVorgaenger", () => {
    it("givenOfferKeinVorgaenger_thenOfferItBelowTheProjekteSeparatedByADivider", async () => {
      stubSuggestions([
        {
          id: "123e4567-e89b-12d3-a456-426614174001",
          projektnummer: "2026-0001",
          abrechnungBeginn: "01.01.2026",
          abrechnungEnde: "31.03.2026",
          gemeinsameAdressen: "Musterstraße 1",
          vorgaengerProjektnummern: [],
        },
      ]);
      const wrapper = mountList({
        nachfolgerProjektId: "123e4567-e89b-12d3-a456-426614174003",
        offerKeinVorgaenger: true,
      });

      await flushPromises();

      const radios = wrapper.findAll(".v-radio");
      expect(
        radios.map((radio) => radio.find(".v-label .font-weight-bold").text())
      ).toEqual(["Projekt 2026-0001", "Kein Vorgänger"]);
      expect(
        radios.at(-1)?.find(".v-selection-control__description").text()
      ).toBe("Projekt eigenständig führen");
      expect(
        wrapper.find(".v-divider + .v-radio").find(".v-label").text()
      ).toBe("Kein Vorgänger");
    });

    it("givenNoProjektSharingAnAdresse_thenStillOfferKeinVorgaenger", async () => {
      stubSuggestions([]);
      const wrapper = mountList({
        nachfolgerProjektId: "123e4567-e89b-12d3-a456-426614174003",
        offerKeinVorgaenger: true,
      });

      await flushPromises();

      expect(wrapper.text()).toContain(
        "Kein Projekt mit einer gemeinsamen Adresse kann Vorgänger dieses Projekts werden."
      );
      expect(radioLabelled(wrapper, "Kein Vorgänger").exists()).toBe(true);
      expect(wrapper.find(".v-divider").exists()).toBe(false);
      expect(wrapper.text()).not.toContain("Die Berechnung zählt");
    });

    it("givenClickedKeinVorgaenger_thenChooseIt", async () => {
      stubSuggestions([
        {
          id: "123e4567-e89b-12d3-a456-426614174001",
          projektnummer: "2026-0001",
          abrechnungBeginn: "01.01.2026",
          abrechnungEnde: "31.03.2026",
          gemeinsameAdressen: "Musterstraße 1",
          vorgaengerProjektnummern: [],
        },
      ]);
      const wrapper = mountList({
        nachfolgerProjektId: "123e4567-e89b-12d3-a456-426614174003",
        offerKeinVorgaenger: true,
      });
      await flushPromises();

      await radioLabelled(wrapper, "Kein Vorgänger").trigger("click");

      expect(wrapper.emitted("update:modelValue")).toEqual([
        ["KEIN_VORGAENGER"],
      ]);
    });
  });

  describe("auswahl", () => {
    it("givenClickedRadio_thenChooseThatProjektAsVorgaenger", async () => {
      stubSuggestions([
        {
          id: "123e4567-e89b-12d3-a456-426614174002",
          projektnummer: "2026-0002",
          abrechnungBeginn: "01.04.2026",
          abrechnungEnde: "30.06.2026",
          gemeinsameAdressen: "Hauptstraße 7",
          vorgaengerProjektnummern: [],
        },
        {
          id: "123e4567-e89b-12d3-a456-426614174001",
          projektnummer: "2026-0001",
          abrechnungBeginn: "01.01.2026",
          abrechnungEnde: "31.03.2026",
          gemeinsameAdressen: "Musterstraße 1",
          vorgaengerProjektnummern: [],
        },
      ]);
      const wrapper = mountList({
        nachfolgerProjektId: "123e4567-e89b-12d3-a456-426614174003",
      });
      await flushPromises();

      await radioLabelled(wrapper, "Projekt 2026-0001").trigger("click");

      expect(wrapper.emitted("update:modelValue")).toEqual([
        [
          {
            id: "123e4567-e89b-12d3-a456-426614174001",
            projektnummer: "2026-0001",
            abrechnungBeginn: "01.01.2026",
            abrechnungEnde: "31.03.2026",
            gemeinsameAdressen: "Musterstraße 1",
            vorgaengerProjektnummern: [],
          },
        ],
      ]);
      expect(
        (
          radioLabelled(wrapper, "Projekt 2026-0001")
            .element as HTMLInputElement
        ).checked
      ).toBe(true);
      expect(
        (
          radioLabelled(wrapper, "Projekt 2026-0002")
            .element as HTMLInputElement
        ).checked
      ).toBe(false);
    });

    it("givenChangedNachfolgerProjekt_thenDropTheChoiceForThePreviousOne", async () => {
      stubSuggestions([
        {
          id: "123e4567-e89b-12d3-a456-426614174001",
          projektnummer: "2026-0001",
          abrechnungBeginn: "01.01.2026",
          abrechnungEnde: "31.03.2026",
          gemeinsameAdressen: "Musterstraße 1",
          vorgaengerProjektnummern: [],
        },
      ]);
      const wrapper = mountList({
        nachfolgerProjektId: "123e4567-e89b-12d3-a456-426614174003",
      });
      await flushPromises();
      await radioLabelled(wrapper, "Projekt 2026-0001").trigger("click");

      await wrapper.setProps({
        nachfolgerProjektId: "123e4567-e89b-12d3-a456-426614174004",
      });
      await flushPromises();

      expect(wrapper.emitted("update:modelValue")?.at(-1)).toEqual([undefined]);
      expect(
        (
          radioLabelled(wrapper, "Projekt 2026-0001")
            .element as HTMLInputElement
        ).checked
      ).toBe(false);
    });

    it("givenDisabled_thenDisableEveryRadio", async () => {
      stubSuggestions([
        {
          id: "123e4567-e89b-12d3-a456-426614174002",
          projektnummer: "2026-0002",
          abrechnungBeginn: "01.04.2026",
          abrechnungEnde: "30.06.2026",
          gemeinsameAdressen: "Hauptstraße 7",
          vorgaengerProjektnummern: [],
        },
        {
          id: "123e4567-e89b-12d3-a456-426614174001",
          projektnummer: "2026-0001",
          abrechnungBeginn: "01.01.2026",
          abrechnungEnde: "31.03.2026",
          gemeinsameAdressen: "Musterstraße 1",
          vorgaengerProjektnummern: [],
        },
      ]);
      const wrapper = mountList({
        nachfolgerProjektId: "123e4567-e89b-12d3-a456-426614174003",
        offerKeinVorgaenger: true,
        disabled: true,
      });
      await flushPromises();

      expect(
        radioLabelled(wrapper, "Projekt 2026-0001").attributes("disabled")
      ).toBeDefined();
      expect(
        radioLabelled(wrapper, "Projekt 2026-0002").attributes("disabled")
      ).toBeDefined();
      expect(
        radioLabelled(wrapper, "Kein Vorgänger").attributes("disabled")
      ).toBeDefined();
    });
  });
});
