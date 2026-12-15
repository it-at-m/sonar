import type { StadtbezirkOption } from "@/types/projekt/StadtbezirkOption";

import { mount } from "@vue/test-utils";
import { afterEach, beforeEach, describe, expect, it, vi } from "vitest";

import {
  ProjektAdresseRequestDTOArtEnum,
  ProjektAdresseRequestDTONutzungenEnum,
  ProjektRequestDTOProjektArtEnum,
  ProjektRequestDTOStadtbezirkEnum,
} from "@/api/generated/sonar-backend";
import AdresseFields from "@/components/common/AdresseFields.vue";
import SonarDateField from "@/components/common/SonarDateField.vue";
import ProjektForm from "@/components/projekt/ProjektForm.vue";
import vuetify from "@/plugins/vuetify";
import { createProjektAdresse } from "@/util/projekt/projektAdresseForm";

function mountForm(stadtbezirkOptions: StadtbezirkOption[] = []) {
  return mount(ProjektForm, {
    props: {
      projektArt: ProjektRequestDTOProjektArtEnum.FLAECHE,
      saving: false,
      stadtbezirkOptions,
    },
    global: { plugins: [vuetify] },
  });
}

function dateField(wrapper: ReturnType<typeof mountForm>, label: string) {
  return wrapper
    .findAllComponents(SonarDateField)
    .find(
      (field) =>
        field.findComponent({ name: "VDateInput" }).props("label") === label
    );
}

function enabledInputLabels(wrapper: ReturnType<typeof mount>): string[] {
  return wrapper
    .findAll("input:not([type=hidden])")
    .filter((input) => !(input.element as HTMLInputElement).disabled)
    .map(
      (input) =>
        input.element.closest(".v-input")?.querySelector("label")
          ?.textContent ?? ""
    );
}

function allowedEnden(
  wrapper: ReturnType<typeof mountForm>
): (date: unknown) => boolean {
  return dateField(wrapper, "Abrechnung Ende")
    ?.findComponent({ name: "VDateInput" })
    .props("allowedDates") as (date: unknown) => boolean;
}

describe("ProjektForm.vue", () => {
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
    document.body.innerHTML = "";
  });

  it("givenAnAbrechnungBeginn_thenTakeEveryLaterDayAsEnde", async () => {
    const wrapper = mountForm();

    await dateField(wrapper, "Abrechnung Beginn")?.vm.$emit(
      "update:modelValue",
      "2026-01-05"
    );

    expect(allowedEnden(wrapper)(new Date(2026, 0, 15))).toBe(true);
    expect(allowedEnden(wrapper)(new Date(2026, 0, 5))).toBe(true);
  });

  it("givenAnAbrechnungBeginn_thenRejectAnEarlierEnde", async () => {
    const wrapper = mountForm();

    await dateField(wrapper, "Abrechnung Beginn")?.vm.$emit(
      "update:modelValue",
      "2026-01-05"
    );

    expect(allowedEnden(wrapper)(new Date(2026, 0, 4))).toBe(false);
  });

  it("givenVorlage_thenLockEveryInputEvenAnEmptyOne", () => {
    const wrapper = mount(ProjektForm, {
      props: {
        projektArt: ProjektRequestDTOProjektArtEnum.FLAECHE,
        saving: false,
        stadtbezirkOptions: [],
        vorlage: {
          projektArt: ProjektRequestDTOProjektArtEnum.FLAECHE,
          projektnummer: "2507318MMB0300",
          stadtbezirk: null,
          abrechnungBeginn: "2026-03-30",
          abrechnungEnde: "",
          adressen: [
            {
              ...createProjektAdresse(ProjektRequestDTOProjektArtEnum.FLAECHE),
              art: ProjektAdresseRequestDTOArtEnum.ADRESSE,
              adresse: "FINKENBOGEN",
              hausnummerVon: "27",
              nutzungen: [ProjektAdresseRequestDTONutzungenEnum.BAUZAUN],
            },
          ],
        },
      },
      global: { plugins: [vuetify] },
    });

    expect(wrapper.findAll("input").length).toBeGreaterThan(0);
    expect(enabledInputLabels(wrapper)).toEqual([]);
  });

  it("givenNoVorlage_thenLeaveTheInputsEditable", () => {
    const wrapper = mountForm();

    expect(enabledInputLabels(wrapper)).toEqual(
      expect.arrayContaining(["Projektnummer", "Stadtbezirk", "Adresse"])
    );
  });

  it("givenVorlage_thenKeepItsAdressen", () => {
    const wrapper = mount(ProjektForm, {
      props: {
        projektArt: ProjektRequestDTOProjektArtEnum.FLAECHE,
        saving: false,
        stadtbezirkOptions: [],
        vorlage: {
          projektArt: ProjektRequestDTOProjektArtEnum.FLAECHE,
          projektnummer: "2507318MMB0300",
          stadtbezirk: null,
          abrechnungBeginn: "",
          abrechnungEnde: "",
          adressen: [
            {
              ...createProjektAdresse(ProjektRequestDTOProjektArtEnum.FLAECHE),
              adresse: "FINKENBOGEN",
              hausnummerVon: "27",
            },
            {
              ...createProjektAdresse(ProjektRequestDTOProjektArtEnum.FLAECHE),
              adresse: "AHORNWINKEL",
              hausnummerVon: "12",
            },
          ],
        },
      },
      global: { plugins: [vuetify] },
    });

    const entfernenButtons = wrapper
      .findAll("button")
      .filter((button) =>
        button.attributes("aria-label")?.endsWith("entfernen")
      );

    expect(entfernenButtons).toHaveLength(2);
    expect(
      entfernenButtons.every(
        (button) => button.attributes("disabled") !== undefined
      )
    ).toBe(true);
    expect(wrapper.text()).not.toContain("Adresse/Flurstück hinzufügen");
  });

  it("givenStadtbezirkOptions_thenOfferOnlyThoseForSelection", () => {
    const sendling = {
      title: "06 Sendling",
      value: ProjektRequestDTOStadtbezirkEnum.BEZIRK_06_SENDLING,
    };
    const wrapper = mountForm([sendling]);

    expect(
      wrapper.findComponent({ name: "VAutocomplete" }).props("items")
    ).toEqual([sendling]);
  });

  it("givenProjektArt_thenPassItOnToTheAdresseFields", () => {
    const wrapper = mount(ProjektForm, {
      props: {
        projektArt: ProjektRequestDTOProjektArtEnum.UEBERSPANNUNG,
        saving: false,
        stadtbezirkOptions: [],
      },
      global: { plugins: [vuetify] },
    });

    expect(wrapper.findComponent(AdresseFields).props("projektArt")).toBe(
      ProjektRequestDTOProjektArtEnum.UEBERSPANNUNG
    );
  });
});
