import type { Adresse } from "@/types/common/Adresse";

import { flushPromises, mount, shallowMount } from "@vue/test-utils";
import { afterEach, beforeEach, describe, expect, it, vi } from "vitest";
import { reactive } from "vue";

import {
  ProjektAdresseRequestDTOArtEnum,
  ProjektAdresseRequestDTONutzungenEnum,
  ProjektRequestDTOProjektArtEnum,
} from "@/api/generated/sonar-backend";
import AdresseFields from "@/components/common/AdresseFields.vue";
import vuetify from "@/plugins/vuetify";
import { createProjektAdresse } from "@/util/projekt/projektAdresseForm";

function mountWithVuetify(
  adresse: Adresse,
  projektArt: ProjektRequestDTOProjektArtEnum
) {
  return mount(AdresseFields, {
    props: { modelValue: adresse, idPrefix: "adresse-0", projektArt },
    attachTo: document.body,
    global: { plugins: [vuetify] },
  });
}

async function openNutzungMenu(
  wrapper: ReturnType<typeof mountWithVuetify>
): Promise<void> {
  await wrapper.find(".v-select .v-field").trigger("mousedown");
  await flushPromises();
}

async function clickMenuItem(title: string): Promise<void> {
  [...document.querySelectorAll<HTMLElement>(".v-list-item")]
    .find((item) => item.textContent?.trim() === title)
    ?.click();
  await flushPromises();
}

function chipWithText(
  wrapper: ReturnType<typeof mountWithVuetify>,
  text: string
) {
  const chip = wrapper
    .findAll(".v-chip")
    .find((candidate) => candidate.text() === text);
  if (chip === undefined) {
    throw new Error(`Kein Chip ${text}.`);
  }
  return chip;
}

function fieldsFor(art: ProjektAdresseRequestDTOArtEnum) {
  return shallowMount(AdresseFields, {
    props: {
      modelValue: {
        ...createProjektAdresse(ProjektRequestDTOProjektArtEnum.FLAECHE),
        art,
      },
      idPrefix: "adresse-0",
      projektArt: ProjektRequestDTOProjektArtEnum.FLAECHE,
    },
    global: { renderStubDefaultSlot: true },
  });
}

function disabledOfEveryField(
  wrapper: ReturnType<typeof fieldsFor>
): unknown[] {
  return [
    wrapper.findComponent({ name: "v-radio-group" }),
    ...wrapper.findAllComponents({ name: "v-text-field" }),
    wrapper.findComponent({ name: "v-select" }),
  ].map((field) => field.props("disabled"));
}

function labelsFor(
  art: ProjektAdresseRequestDTOArtEnum
): (string | undefined)[] {
  return fieldsFor(art)
    .findAllComponents({ name: "v-text-field" })
    .map((field) => field.props("label") as string | undefined);
}

describe("AdresseFields.vue", () => {
  it("givenArtAdresse_thenOfferAdresseAndHausnummern", () => {
    const labels = labelsFor(ProjektAdresseRequestDTOArtEnum.ADRESSE);

    expect(labels).toContain("Adresse");
    expect(labels).toContain("Hausnummer von");
    expect(labels).toContain("Hausnummer bis");
    expect(labels).not.toContain("Flurstück");
    expect(labels).not.toContain("Gemarkung");
  });

  it("givenArtFlurstueck_thenOfferFlurstueckAndGemarkung", () => {
    const labels = labelsFor(ProjektAdresseRequestDTOArtEnum.FLURSTUECK);

    expect(labels).toContain("Flurstück");
    expect(labels).toContain("Gemarkung");
    expect(labels).not.toContain("Adresse");
    expect(labels).not.toContain("Hausnummer von");
  });

  it("givenNutzungSonstiges_thenOfferTheBeschreibung", () => {
    const adresse = {
      ...createProjektAdresse(ProjektRequestDTOProjektArtEnum.FLAECHE),
      nutzungen: [ProjektAdresseRequestDTONutzungenEnum.SONSTIGES],
    };
    const wrapper = shallowMount(AdresseFields, {
      props: {
        modelValue: adresse,
        idPrefix: "adresse-0",
        projektArt: ProjektRequestDTOProjektArtEnum.FLAECHE,
      },
      global: { renderStubDefaultSlot: true },
    });

    const beschreibung = wrapper.find("#adresse-0-nutzung-sonstiges");

    expect(beschreibung.exists()).toBe(true);
  });

  it("givenAndereNutzung_thenHideTheBeschreibung", () => {
    const adresse = {
      ...createProjektAdresse(ProjektRequestDTOProjektArtEnum.FLAECHE),
      nutzungen: [ProjektAdresseRequestDTONutzungenEnum.BAUZAUN],
    };
    const wrapper = shallowMount(AdresseFields, {
      props: {
        modelValue: adresse,
        idPrefix: "adresse-0",
        projektArt: ProjektRequestDTOProjektArtEnum.FLAECHE,
      },
      global: { renderStubDefaultSlot: true },
    });

    expect(wrapper.find("#adresse-0-nutzung-sonstiges").exists()).toBe(false);
  });

  it("givenNutzungChangedAwayFromSonstiges_thenDropTheBeschreibung", async () => {
    const adresse = {
      ...createProjektAdresse(ProjektRequestDTOProjektArtEnum.FLAECHE),
      nutzungen: [ProjektAdresseRequestDTONutzungenEnum.SONSTIGES],
      nutzungSonstiges: "Gerüst über dem Gehweg",
    };
    const wrapper = shallowMount(AdresseFields, {
      props: {
        modelValue: adresse,
        idPrefix: "adresse-0",
        projektArt: ProjektRequestDTOProjektArtEnum.FLAECHE,
      },
      global: { renderStubDefaultSlot: true },
    });

    await wrapper
      .findComponent({ name: "v-select" })
      .vm.$emit("update:modelValue", [
        ProjektAdresseRequestDTONutzungenEnum.BAUZAUN,
      ]);

    expect(adresse.nutzungSonstiges).toBe("");
  });

  it("givenSonstigesKeptAmongSeveral_thenKeepTheBeschreibung", async () => {
    const adresse = {
      ...createProjektAdresse(ProjektRequestDTOProjektArtEnum.FLAECHE),
      nutzungen: [ProjektAdresseRequestDTONutzungenEnum.SONSTIGES],
      nutzungSonstiges: "Gerüst über dem Gehweg",
    };
    const wrapper = shallowMount(AdresseFields, {
      props: {
        modelValue: adresse,
        idPrefix: "adresse-0",
        projektArt: ProjektRequestDTOProjektArtEnum.FLAECHE,
      },
      global: { renderStubDefaultSlot: true },
    });

    await wrapper
      .findComponent({ name: "v-select" })
      .vm.$emit("update:modelValue", [
        ProjektAdresseRequestDTONutzungenEnum.SONSTIGES,
        ProjektAdresseRequestDTONutzungenEnum.BAUZAUN,
      ]);

    expect(adresse.nutzungSonstiges).toBe("Gerüst über dem Gehweg");
    expect(wrapper.find("#adresse-0-nutzung-sonstiges").exists()).toBe(true);
  });

  it("givenNutzung_thenOfferEveryOptionForSeveralChoices", () => {
    const select = fieldsFor(
      ProjektAdresseRequestDTOArtEnum.ADRESSE
    ).findComponent({ name: "v-select" });

    expect(select.props("multiple")).toBe(true);
    expect(select.props("items")).toHaveLength(13);
  });

  it("givenIdPrefix_thenIdEveryField", () => {
    const ids = fieldsFor(ProjektAdresseRequestDTOArtEnum.ADRESSE)
      .findAllComponents({ name: "v-text-field" })
      .map((field) => field.attributes("id"));

    expect(ids).toStrictEqual([
      "adresse-0-adresse",
      "adresse-0-hausnummer-von",
      "adresse-0-hausnummer-bis",
    ]);
  });

  it("givenDisabled_thenDisableEveryField", () => {
    const wrapper = shallowMount(AdresseFields, {
      props: {
        modelValue: createProjektAdresse(
          ProjektRequestDTOProjektArtEnum.FLAECHE
        ),
        idPrefix: "adresse-0",
        projektArt: ProjektRequestDTOProjektArtEnum.FLAECHE,
        disabled: true,
      },
      global: { renderStubDefaultSlot: true },
    });

    expect(disabledOfEveryField(wrapper)).toStrictEqual([
      true,
      true,
      true,
      true,
      true,
    ]);
  });

  it("givenNotDisabled_thenLeaveEveryFieldToTheForm", () => {
    const wrapper = shallowMount(AdresseFields, {
      props: {
        modelValue: createProjektAdresse(
          ProjektRequestDTOProjektArtEnum.FLAECHE
        ),
        idPrefix: "adresse-0",
        projektArt: ProjektRequestDTOProjektArtEnum.FLAECHE,
        disabled: false,
      },
      global: { renderStubDefaultSlot: true },
    });

    expect(disabledOfEveryField(wrapper)).toStrictEqual([
      null,
      null,
      null,
      null,
      null,
    ]);
  });

  describe("Nutzung", () => {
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

    it("givenFlaeche_thenUeberspannungCannotBePicked", async () => {
      const adresse = reactive(
        createProjektAdresse(ProjektRequestDTOProjektArtEnum.FLAECHE)
      );
      const wrapper = mountWithVuetify(
        adresse,
        ProjektRequestDTOProjektArtEnum.FLAECHE
      );

      await openNutzungMenu(wrapper);
      await clickMenuItem("Überspannung");
      await clickMenuItem("Bauzaun");

      expect(adresse.nutzungen).toEqual([
        ProjektAdresseRequestDTONutzungenEnum.BAUZAUN,
      ]);
    });

    it("givenUeberspannung_thenItsChipCannotBeClosed", async () => {
      const adresse = reactive({
        ...createProjektAdresse(ProjektRequestDTOProjektArtEnum.UEBERSPANNUNG),
        nutzungen: [
          ProjektAdresseRequestDTONutzungenEnum.UEBERSPANNUNG,
          ProjektAdresseRequestDTONutzungenEnum.BAUZAUN,
        ],
      });
      const wrapper = mountWithVuetify(
        adresse,
        ProjektRequestDTOProjektArtEnum.UEBERSPANNUNG
      );
      const ueberspannungChip = chipWithText(wrapper, "Überspannung");

      ueberspannungChip.element.dispatchEvent(
        new KeyboardEvent("keydown", { key: "Enter" })
      );
      await flushPromises();

      expect(
        ueberspannungChip.find(".v-chip__close").attributes("disabled")
      ).toBeDefined();
      expect(adresse.nutzungen).toEqual([
        ProjektAdresseRequestDTONutzungenEnum.UEBERSPANNUNG,
        ProjektAdresseRequestDTONutzungenEnum.BAUZAUN,
      ]);
    });

    it("givenUeberspannung_thenOtherNutzungenCanBeAddedAndRemoved", async () => {
      const adresse = reactive(
        createProjektAdresse(ProjektRequestDTOProjektArtEnum.UEBERSPANNUNG)
      );
      const wrapper = mountWithVuetify(
        adresse,
        ProjektRequestDTOProjektArtEnum.UEBERSPANNUNG
      );

      await openNutzungMenu(wrapper);
      await clickMenuItem("Bauzaun");
      await clickMenuItem("Container");
      const nachDemHinzufuegen = [...adresse.nutzungen];
      await chipWithText(wrapper, "Bauzaun")
        .find(".v-chip__close")
        .trigger("click");

      expect(nachDemHinzufuegen).toEqual([
        ProjektAdresseRequestDTONutzungenEnum.UEBERSPANNUNG,
        ProjektAdresseRequestDTONutzungenEnum.BAUZAUN,
        ProjektAdresseRequestDTONutzungenEnum.CONTAINER,
      ]);
      expect(adresse.nutzungen).toEqual([
        ProjektAdresseRequestDTONutzungenEnum.UEBERSPANNUNG,
        ProjektAdresseRequestDTONutzungenEnum.CONTAINER,
      ]);
    });

    it("givenUeberspannung_whenCleared_thenKeepUeberspannung", async () => {
      const adresse = reactive({
        ...createProjektAdresse(ProjektRequestDTOProjektArtEnum.UEBERSPANNUNG),
        nutzungen: [
          ProjektAdresseRequestDTONutzungenEnum.UEBERSPANNUNG,
          ProjektAdresseRequestDTONutzungenEnum.SONSTIGES,
        ],
        nutzungSonstiges: "Gerüst über dem Gehweg",
      });
      const wrapper = mountWithVuetify(
        adresse,
        ProjektRequestDTOProjektArtEnum.UEBERSPANNUNG
      );

      await wrapper.find(".v-field__clearable .v-icon").trigger("click");

      expect(adresse.nutzungen).toEqual([
        ProjektAdresseRequestDTONutzungenEnum.UEBERSPANNUNG,
      ]);
      expect(adresse.nutzungSonstiges).toBe("");
    });

    it("givenFlaeche_whenCleared_thenLeaveNoNutzung", async () => {
      const adresse = reactive({
        ...createProjektAdresse(ProjektRequestDTOProjektArtEnum.FLAECHE),
        nutzungen: [ProjektAdresseRequestDTONutzungenEnum.BAUZAUN],
      });
      const wrapper = mountWithVuetify(
        adresse,
        ProjektRequestDTOProjektArtEnum.FLAECHE
      );

      await wrapper.find(".v-field__clearable .v-icon").trigger("click");

      expect(adresse.nutzungen).toEqual([]);
    });
  });
});
