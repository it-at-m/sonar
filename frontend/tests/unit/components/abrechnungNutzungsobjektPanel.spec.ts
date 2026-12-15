import type { AbrechnungNutzungsobjektForm } from "@/types/abrechnung/AbrechnungNutzungsobjektForm";
import type { NutzungsobjektSuggestion } from "@/types/abrechnung/NutzungsobjektSuggestion";
import type { ProjektAdresseSuggestion } from "@/types/projekt/ProjektAdresseSuggestion";

import { shallowMount } from "@vue/test-utils";
import { describe, expect, it } from "vitest";
import { nextTick, reactive } from "vue";

import {
  ProjektAdresseRequestDTOArtEnum,
  ProjektAdresseRequestDTONutzungenEnum,
  ProjektRequestDTOProjektArtEnum,
} from "@/api/generated/sonar-backend";
import AbrechnungMastenTable from "@/components/AbrechnungMastenTable.vue";
import AbrechnungNutzungsobjektPanel from "@/components/AbrechnungNutzungsobjektPanel.vue";
import AbrechnungPositionenTable from "@/components/AbrechnungPositionenTable.vue";
import AdresseFields from "@/components/common/AdresseFields.vue";
import UnerlaubteNutzungFields from "@/components/common/UnerlaubteNutzungFields.vue";
import { createAbrechnungNutzungsobjekt } from "@/util/abrechnung/abrechnungNutzungsobjektForm";

const NUTZUNGSOBJEKT_ID = "7c6b5a4d-3e2f-4a1b-9c8d-7e6f5a4b3c2d";

const SUGGESTION: ProjektAdresseSuggestion = {
  art: ProjektAdresseRequestDTOArtEnum.ADRESSE,
  adresse: "Marienplatz",
  hausnummerVon: "8",
  hausnummerBis: "",
  flurstueck: "",
  gemarkung: "",
  nutzungen: [ProjektAdresseRequestDTONutzungenEnum.BAUZAUN],
  nutzungSonstiges: "",
  unerlaubteNutzungVon: "2026-01-01",
  unerlaubteNutzungBis: "2026-01-31",
  tageUnerlaubteNutzung: 31,
};

const NUTZUNGSOBJEKT_SUGGESTION: NutzungsobjektSuggestion = {
  id: NUTZUNGSOBJEKT_ID,
  art: ProjektAdresseRequestDTOArtEnum.ADRESSE,
  adresse: "Sendlinger Straße",
  hausnummerVon: "1",
  hausnummerBis: "3",
  flurstueck: "",
  gemarkung: "",
  nutzungen: [ProjektAdresseRequestDTONutzungenEnum.CONTAINER],
  nutzungSonstiges: "",
  unerlaubteNutzungVon: "2026-02-01",
  unerlaubteNutzungBis: "2026-02-28",
  tageUnerlaubteNutzung: 28,
  bemerkung: "Aus der Erstabrechnung",
  aufschlag50prozent: true,
};

function mountPanel(
  nutzungsobjekt: AbrechnungNutzungsobjektForm,
  suggestions: ProjektAdresseSuggestion[] = [],
  readonly = false,
  nutzungsobjektSuggestions: NutzungsobjektSuggestion[] = [],
  projektArt: ProjektRequestDTOProjektArtEnum = ProjektRequestDTOProjektArtEnum.FLAECHE
) {
  return shallowMount(AbrechnungNutzungsobjektPanel, {
    props: {
      modelValue: reactive(nutzungsobjekt),
      idPrefix: "berechnung-nutzungsobjekt-0",
      label: "Adresse 1",
      nutzungsobjektSuggestions,
      projektArt,
      readonly,
      removable: true,
      suggestions,
    },
    global: { renderStubDefaultSlot: true },
  });
}

function entriesOf(wrapper: ReturnType<typeof mountPanel>, listId: string) {
  const list = wrapper.findComponent(`#berechnung-nutzungsobjekt-0-${listId}`);
  return list.exists() ? list.findAllComponents({ name: "v-list-item" }) : [];
}

function suggestionEntries(wrapper: ReturnType<typeof mountPanel>) {
  return entriesOf(wrapper, "projekt-adressen");
}

function nutzungsobjektEntries(wrapper: ReturnType<typeof mountPanel>) {
  return entriesOf(wrapper, "nutzungsobjekte");
}

function aufhebenButton(wrapper: ReturnType<typeof mountPanel>) {
  return wrapper.find("#berechnung-nutzungsobjekt-0-uebernahme-aufheben");
}

describe("AbrechnungNutzungsobjektPanel.vue", () => {
  it("givenLabel_thenNameTheEntryWithIt", () => {
    const wrapper = mountPanel(
      createAbrechnungNutzungsobjekt(ProjektRequestDTOProjektArtEnum.FLAECHE)
    );

    expect(wrapper.text()).toContain("Adresse 1");
  });

  it("givenClickedRemove_thenAskTheParentToDropTheEntry", async () => {
    const wrapper = mountPanel(
      createAbrechnungNutzungsobjekt(ProjektRequestDTOProjektArtEnum.FLAECHE)
    );

    await wrapper.find('[aria-label="Adresse 1 entfernen"]').trigger("click");

    expect(wrapper.emitted("remove")).toHaveLength(1);
  });

  it("givenProjektWithoutAdressen_thenOfferNothingToTakeOver", () => {
    const wrapper = mountPanel(
      createAbrechnungNutzungsobjekt(ProjektRequestDTOProjektArtEnum.FLAECHE)
    );

    expect(suggestionEntries(wrapper)).toHaveLength(0);
  });

  it("givenProjektAdressen_thenOfferThemWithTheNutzungTheyBring", () => {
    const wrapper = mountPanel(
      createAbrechnungNutzungsobjekt(ProjektRequestDTOProjektArtEnum.FLAECHE),
      [SUGGESTION]
    );

    const entries = suggestionEntries(wrapper);
    expect(entries).toHaveLength(1);
    expect(entries[0]?.props("title")).toBe("Marienplatz 8");
    expect(entries[0]?.props("subtitle")).toBe("Bauzaun");
  });

  it("givenTakenOverProjektAdresse_thenFillTheEntry", async () => {
    const nutzungsobjekt = createAbrechnungNutzungsobjekt(
      ProjektRequestDTOProjektArtEnum.FLAECHE
    );
    const wrapper = mountPanel(nutzungsobjekt, [SUGGESTION]);

    suggestionEntries(wrapper)[0]?.vm.$emit("click");
    await nextTick();

    expect(nutzungsobjekt.adresse).toBe("Marienplatz");
    expect(nutzungsobjekt.hausnummerVon).toBe("8");
    expect(nutzungsobjekt.nutzungen).toEqual([
      ProjektAdresseRequestDTONutzungenEnum.BAUZAUN,
    ]);
    expect(nutzungsobjekt.unerlaubteNutzungVon).toBe("2026-01-01");
    expect(nutzungsobjekt.tageUnerlaubteNutzung).toBe(31);
  });

  it("givenTakenOverProjektAdresse_thenKeepBemerkungAndPositionen", async () => {
    const nutzungsobjekt = createAbrechnungNutzungsobjekt(
      ProjektRequestDTOProjektArtEnum.FLAECHE
    );
    nutzungsobjekt.bemerkung = "Zweite Mahnung";
    const positionen = nutzungsobjekt.positionen;
    const wrapper = mountPanel(nutzungsobjekt, [SUGGESTION]);

    suggestionEntries(wrapper)[0]?.vm.$emit("click");
    await nextTick();

    expect(nutzungsobjekt.bemerkung).toBe("Zweite Mahnung");
    expect(nutzungsobjekt.positionen).toBe(positionen);
  });

  it("givenTakenOverProjektAdresse_thenLockEveryFieldButTheUnerlaubteNutzungAndThePositionen", async () => {
    const nutzungsobjekt = createAbrechnungNutzungsobjekt(
      ProjektRequestDTOProjektArtEnum.FLAECHE
    );
    const wrapper = mountPanel(nutzungsobjekt, [SUGGESTION]);

    suggestionEntries(wrapper)[0]?.vm.$emit("click");
    await nextTick();

    expect(wrapper.findComponent(AdresseFields).props("disabled")).toBe(true);
    expect(
      wrapper
        .findComponent("#berechnung-nutzungsobjekt-0-bemerkung")
        .props("disabled")
    ).toBe(true);
    expect(
      wrapper.findComponent(UnerlaubteNutzungFields).props("disabled")
    ).toBe(false);
    expect(
      wrapper.findComponent(AbrechnungPositionenTable).props("readonly")
    ).toBe(false);
  });

  it("givenTakenOverProjektAdresse_thenOfferNoTakeOverButARelease", () => {
    const nutzungsobjekt = createAbrechnungNutzungsobjekt(
      ProjektRequestDTOProjektArtEnum.FLAECHE
    );
    nutzungsobjekt.uebernahme = { quelle: "PROJEKT" };

    const wrapper = mountPanel(nutzungsobjekt, [SUGGESTION], false, [
      NUTZUNGSOBJEKT_SUGGESTION,
    ]);

    expect(suggestionEntries(wrapper)).toHaveLength(0);
    expect(nutzungsobjektEntries(wrapper)).toHaveLength(0);
    expect(aufhebenButton(wrapper).exists()).toBe(true);
  });

  it("givenReleasedProjektAdresse_thenEditTheAdresseAgain", async () => {
    const nutzungsobjekt = createAbrechnungNutzungsobjekt(
      ProjektRequestDTOProjektArtEnum.FLAECHE
    );
    nutzungsobjekt.uebernahme = { quelle: "PROJEKT" };
    nutzungsobjekt.adresse = "Marienplatz";
    const wrapper = mountPanel(nutzungsobjekt, [SUGGESTION]);

    await aufhebenButton(wrapper).trigger("click");

    expect(nutzungsobjekt.uebernahme).toBeNull();
    expect(nutzungsobjekt.adresse).toBe("Marienplatz");
    expect(wrapper.findComponent(AdresseFields).props("disabled")).toBe(false);
    expect(suggestionEntries(wrapper)).toHaveLength(1);
  });

  it("givenReadonly_thenOfferNeitherToRemoveTheEntryNorToTakeOverAnAdresse", () => {
    const wrapper = mountPanel(
      createAbrechnungNutzungsobjekt(ProjektRequestDTOProjektArtEnum.FLAECHE),
      [SUGGESTION],
      true
    );

    expect(wrapper.find('[aria-label="Adresse 1 entfernen"]').exists()).toBe(
      false
    );
    expect(suggestionEntries(wrapper)).toHaveLength(0);
  });

  it("givenReadonly_thenPassItOnToThePositionen", () => {
    const wrapper = mountPanel(
      createAbrechnungNutzungsobjekt(ProjektRequestDTOProjektArtEnum.FLAECHE),
      [],
      true
    );

    expect(
      wrapper.findComponent(AbrechnungPositionenTable).props("readonly")
    ).toBe(true);
  });

  it("givenReadonly_thenPassItOnToTheMasten", () => {
    const wrapper = mountPanel(
      createAbrechnungNutzungsobjekt(
        ProjektRequestDTOProjektArtEnum.UEBERSPANNUNG
      ),
      [],
      true,
      [],
      ProjektRequestDTOProjektArtEnum.UEBERSPANNUNG
    );

    expect(wrapper.findComponent(AbrechnungMastenTable).props("readonly")).toBe(
      true
    );
  });

  it("givenOnePositionAndNoMasten_thenKeepTheLastRow", () => {
    const wrapper = mountPanel(
      createAbrechnungNutzungsobjekt(ProjektRequestDTOProjektArtEnum.FLAECHE)
    );

    expect(
      wrapper.findComponent(AbrechnungPositionenTable).props("removable")
    ).toBe(false);
  });

  it("givenOneMastAndNoPosition_thenKeepTheLastRow", () => {
    const nutzungsobjekt = {
      ...createAbrechnungNutzungsobjekt(
        ProjektRequestDTOProjektArtEnum.UEBERSPANNUNG
      ),
      masten: [
        {
          id: "123e4567-e89b-12d3-a456-426614174004",
          beginn: "2026-01-01",
          ende: "2026-01-31",
        },
      ],
    };
    const wrapper = mountPanel(
      nutzungsobjekt,
      [],
      false,
      [],
      ProjektRequestDTOProjektArtEnum.UEBERSPANNUNG
    );

    expect(
      wrapper.findComponent(AbrechnungMastenTable).props("removable")
    ).toBe(false);
  });

  it("givenFlaeche_thenShowOnlyThePositionen", () => {
    const wrapper = mountPanel(
      createAbrechnungNutzungsobjekt(ProjektRequestDTOProjektArtEnum.FLAECHE)
    );

    expect(wrapper.findComponent(AbrechnungPositionenTable).exists()).toBe(
      true
    );
    expect(wrapper.findComponent(AbrechnungMastenTable).exists()).toBe(false);
    expect(wrapper.text()).not.toContain("Masten");
  });

  it("givenUeberspannung_thenShowOnlyTheMasten", () => {
    const wrapper = mountPanel(
      createAbrechnungNutzungsobjekt(
        ProjektRequestDTOProjektArtEnum.UEBERSPANNUNG
      ),
      [],
      false,
      [],
      ProjektRequestDTOProjektArtEnum.UEBERSPANNUNG
    );

    expect(wrapper.findComponent(AbrechnungMastenTable).exists()).toBe(true);
    expect(wrapper.findComponent(AbrechnungPositionenTable).exists()).toBe(
      false
    );
    expect(wrapper.text()).not.toContain("Positionen");
  });

  it("givenStoredPositionenInAnUeberspannungProjekt_thenStillShowThem", () => {
    const nutzungsobjekt = {
      ...createAbrechnungNutzungsobjekt(
        ProjektRequestDTOProjektArtEnum.UEBERSPANNUNG
      ),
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
    };

    const wrapper = mountPanel(
      nutzungsobjekt,
      [],
      true,
      [],
      ProjektRequestDTOProjektArtEnum.UEBERSPANNUNG
    );

    expect(
      wrapper.findComponent(AbrechnungPositionenTable).props("modelValue")
    ).toStrictEqual(nutzungsobjekt.positionen);
    expect(wrapper.findComponent(AbrechnungMastenTable).exists()).toBe(true);
  });

  it("givenProjektArt_thenPassItOnToTheAdresseFields", () => {
    const wrapper = mountPanel(
      createAbrechnungNutzungsobjekt(
        ProjektRequestDTOProjektArtEnum.UEBERSPANNUNG
      ),
      [],
      false,
      [],
      ProjektRequestDTOProjektArtEnum.UEBERSPANNUNG
    );

    expect(wrapper.findComponent(AdresseFields).props("projektArt")).toBe(
      ProjektRequestDTOProjektArtEnum.UEBERSPANNUNG
    );
  });

  it("givenOnePositionAndOneMast_thenAllowRemovingBoth", () => {
    const nutzungsobjekt = createAbrechnungNutzungsobjekt(
      ProjektRequestDTOProjektArtEnum.FLAECHE
    );
    nutzungsobjekt.masten.push({
      id: "123e4567-e89b-12d3-a456-426614174004",
      beginn: "2026-01-01",
      ende: "2026-01-31",
    });
    const wrapper = mountPanel(nutzungsobjekt);

    expect(
      wrapper.findComponent(AbrechnungPositionenTable).props("removable")
    ).toBe(true);
    expect(
      wrapper.findComponent(AbrechnungMastenTable).props("removable")
    ).toBe(true);
  });

  it("givenNutzungsobjekt_thenOfferItsMasten", () => {
    const nutzungsobjekt = createAbrechnungNutzungsobjekt(
      ProjektRequestDTOProjektArtEnum.FLAECHE
    );
    nutzungsobjekt.masten.push({
      id: "123e4567-e89b-12d3-a456-426614174004",
      beginn: "2026-01-01",
      ende: "2026-01-31",
    });
    const wrapper = mountPanel(nutzungsobjekt);

    expect(
      wrapper.findComponent(AbrechnungMastenTable).props("modelValue")
    ).toStrictEqual(nutzungsobjekt.masten);
  });

  it("givenProjektWithoutNutzungsobjekte_thenOfferNothingToTakeOver", () => {
    const wrapper = mountPanel(
      createAbrechnungNutzungsobjekt(ProjektRequestDTOProjektArtEnum.FLAECHE)
    );

    expect(nutzungsobjektEntries(wrapper)).toHaveLength(0);
  });

  it("givenNutzungsobjekteOfTheProjekt_thenOfferThemWithTheNutzungTheyBring", () => {
    const wrapper = mountPanel(
      createAbrechnungNutzungsobjekt(ProjektRequestDTOProjektArtEnum.FLAECHE),
      [],
      false,
      [NUTZUNGSOBJEKT_SUGGESTION]
    );

    const entries = nutzungsobjektEntries(wrapper);
    expect(entries).toHaveLength(1);
    expect(entries[0]?.props("title")).toBe("Sendlinger Straße 1–3");
    expect(entries[0]?.props("subtitle")).toBe("Container");
  });

  it("givenNutzungsobjektOfAVorgaengerProjekt_thenNameTheProjektInItsTitle", () => {
    const wrapper = mountPanel(
      createAbrechnungNutzungsobjekt(ProjektRequestDTOProjektArtEnum.FLAECHE),
      [],
      false,
      [
        {
          id: NUTZUNGSOBJEKT_ID,
          art: ProjektAdresseRequestDTOArtEnum.ADRESSE,
          adresse: "Sendlinger Straße",
          hausnummerVon: "1",
          hausnummerBis: "",
          flurstueck: "",
          gemarkung: "",
          nutzungen: [ProjektAdresseRequestDTONutzungenEnum.CONTAINER],
          nutzungSonstiges: "",
          unerlaubteNutzungVon: "",
          unerlaubteNutzungBis: "",
          tageUnerlaubteNutzung: null,
          bemerkung: "",
          aufschlag50prozent: false,
          vorgaengerProjektnummer: "2026-0001",
        },
      ]
    );

    expect(nutzungsobjektEntries(wrapper)[0]?.props("title")).toBe(
      "Projekt 2026-0001, Sendlinger Straße 1"
    );
  });

  it("givenNutzungsobjektTakenOverFromAVorgaengerProjekt_thenSayThatItsFlaechenKeepTheirAge", () => {
    const nutzungsobjekt = createAbrechnungNutzungsobjekt(
      ProjektRequestDTOProjektArtEnum.FLAECHE
    );
    nutzungsobjekt.uebernahme = {
      quelle: "NUTZUNGSOBJEKT",
      nutzungsobjektId: NUTZUNGSOBJEKT_ID,
      vorgaengerProjektnummer: "2026-0001",
    };

    const wrapper = mountPanel(nutzungsobjekt);

    expect(wrapper.findComponent({ name: "v-alert" }).props("text")).toBe(
      "Das Nutzungsobjekt stammt aus dem Vorgängerprojekt 2026-0001. Die Berechnung zählt das Alter seiner Flächen weiter. Seine Daten lassen sich hier nicht ändern, nur die Positionen gehören zu dieser Abrechnung."
    );
  });

  it("givenNutzungsobjektOfAVorgaengerTakenOverInAnUeberspannungProjekt_thenNameOnlyTheMasten", () => {
    const nutzungsobjekt = createAbrechnungNutzungsobjekt(
      ProjektRequestDTOProjektArtEnum.UEBERSPANNUNG
    );
    nutzungsobjekt.uebernahme = {
      quelle: "NUTZUNGSOBJEKT",
      nutzungsobjektId: NUTZUNGSOBJEKT_ID,
      vorgaengerProjektnummer: "2026-0001",
    };

    const wrapper = mountPanel(
      nutzungsobjekt,
      [],
      false,
      [],
      ProjektRequestDTOProjektArtEnum.UEBERSPANNUNG
    );

    expect(wrapper.findComponent({ name: "v-alert" }).props("text")).toBe(
      "Das Nutzungsobjekt stammt aus dem Vorgängerprojekt 2026-0001. Seine Daten lassen sich hier nicht ändern, nur die Masten gehören zu dieser Abrechnung."
    );
  });

  it("givenProjektAdresseTakenOverInAFlaecheProjekt_thenNameOnlyThePositionen", () => {
    const nutzungsobjekt = createAbrechnungNutzungsobjekt(
      ProjektRequestDTOProjektArtEnum.FLAECHE
    );
    nutzungsobjekt.uebernahme = { quelle: "PROJEKT" };

    const wrapper = mountPanel(nutzungsobjekt);

    expect(wrapper.findComponent({ name: "v-alert" }).props("text")).toBe(
      "Die Daten stammen aus dem Projekt und lassen sich hier nicht ändern, nur die unerlaubte Nutzung und die Positionen gehören zu dieser Abrechnung."
    );
  });

  it("givenNutzungsobjektOfAnotherAbrechnungTakenOverInAnUeberspannungProjekt_thenNameOnlyTheMasten", () => {
    const nutzungsobjekt = createAbrechnungNutzungsobjekt(
      ProjektRequestDTOProjektArtEnum.UEBERSPANNUNG
    );
    nutzungsobjekt.uebernahme = {
      quelle: "NUTZUNGSOBJEKT",
      nutzungsobjektId: NUTZUNGSOBJEKT_ID,
    };

    const wrapper = mountPanel(
      nutzungsobjekt,
      [],
      false,
      [],
      ProjektRequestDTOProjektArtEnum.UEBERSPANNUNG
    );

    expect(wrapper.findComponent({ name: "v-alert" }).props("text")).toBe(
      "Das Nutzungsobjekt gehört auch zu anderen Abrechnungen. Seine Daten lassen sich hier nicht ändern, nur die Masten gehören zu dieser Abrechnung."
    );
  });

  it("givenTakenOverNutzungsobjekt_thenFillTheEntryAndNameTheBilledOne", async () => {
    const nutzungsobjekt = createAbrechnungNutzungsobjekt(
      ProjektRequestDTOProjektArtEnum.FLAECHE
    );
    const wrapper = mountPanel(nutzungsobjekt, [], false, [
      NUTZUNGSOBJEKT_SUGGESTION,
    ]);

    nutzungsobjektEntries(wrapper)[0]?.vm.$emit("click");
    await nextTick();

    expect(nutzungsobjekt.uebernahme).toEqual({
      quelle: "NUTZUNGSOBJEKT",
      nutzungsobjektId: NUTZUNGSOBJEKT_ID,
    });
    expect(nutzungsobjekt.adresse).toBe("Sendlinger Straße");
    expect(nutzungsobjekt.bemerkung).toBe("Aus der Erstabrechnung");
    expect(nutzungsobjekt.aufschlag50prozent).toBe(true);
  });

  it("givenTakenOverNutzungsobjekt_thenKeepThePositionen", async () => {
    const nutzungsobjekt = createAbrechnungNutzungsobjekt(
      ProjektRequestDTOProjektArtEnum.FLAECHE
    );
    const positionen = nutzungsobjekt.positionen;
    const wrapper = mountPanel(nutzungsobjekt, [], false, [
      NUTZUNGSOBJEKT_SUGGESTION,
    ]);

    nutzungsobjektEntries(wrapper)[0]?.vm.$emit("click");
    await nextTick();

    expect(nutzungsobjekt.positionen).toBe(positionen);
  });

  it("givenReleasedNutzungsobjekt_thenEnterANewOneAgain", async () => {
    const nutzungsobjekt = createAbrechnungNutzungsobjekt(
      ProjektRequestDTOProjektArtEnum.FLAECHE
    );
    nutzungsobjekt.uebernahme = {
      quelle: "NUTZUNGSOBJEKT",
      nutzungsobjektId: NUTZUNGSOBJEKT_ID,
    };
    const wrapper = mountPanel(nutzungsobjekt, [], false, [
      NUTZUNGSOBJEKT_SUGGESTION,
    ]);

    await aufhebenButton(wrapper).trigger("click");

    expect(nutzungsobjekt.uebernahme).toBeNull();
    expect(wrapper.findComponent(AdresseFields).props("disabled")).toBe(false);
    expect(
      wrapper
        .findComponent("#berechnung-nutzungsobjekt-0-bemerkung")
        .props("disabled")
    ).toBeNull();
    expect(nutzungsobjektEntries(wrapper)).toHaveLength(1);
  });

  it("givenChosenNutzungsobjekt_thenLockEveryFieldButThePositionen", () => {
    const nutzungsobjekt = createAbrechnungNutzungsobjekt(
      ProjektRequestDTOProjektArtEnum.FLAECHE
    );
    nutzungsobjekt.uebernahme = {
      quelle: "NUTZUNGSOBJEKT",
      nutzungsobjektId: NUTZUNGSOBJEKT_ID,
    };

    const wrapper = mountPanel(nutzungsobjekt, [], false, [
      NUTZUNGSOBJEKT_SUGGESTION,
    ]);

    expect(wrapper.findComponent(AdresseFields).props("disabled")).toBe(true);
    expect(
      wrapper.findComponent(UnerlaubteNutzungFields).props("disabled")
    ).toBe(true);
    expect(
      wrapper
        .findComponent("#berechnung-nutzungsobjekt-0-bemerkung")
        .props("disabled")
    ).toBe(true);
    expect(
      wrapper.findComponent(AbrechnungPositionenTable).props("readonly")
    ).toBe(false);
  });

  it("givenChosenNutzungsobjekt_thenOfferNoTakeOverButARelease", () => {
    const nutzungsobjekt = createAbrechnungNutzungsobjekt(
      ProjektRequestDTOProjektArtEnum.FLAECHE
    );
    nutzungsobjekt.uebernahme = {
      quelle: "NUTZUNGSOBJEKT",
      nutzungsobjektId: NUTZUNGSOBJEKT_ID,
    };

    const wrapper = mountPanel(nutzungsobjekt, [SUGGESTION], false, [
      NUTZUNGSOBJEKT_SUGGESTION,
    ]);

    expect(suggestionEntries(wrapper)).toHaveLength(0);
    expect(nutzungsobjektEntries(wrapper)).toHaveLength(0);
    expect(aufhebenButton(wrapper).exists()).toBe(true);
  });

  it("givenReadonly_thenOfferNeitherTheTakeOverNorTheRelease", () => {
    const nutzungsobjekt = createAbrechnungNutzungsobjekt(
      ProjektRequestDTOProjektArtEnum.FLAECHE
    );
    nutzungsobjekt.uebernahme = {
      quelle: "NUTZUNGSOBJEKT",
      nutzungsobjektId: NUTZUNGSOBJEKT_ID,
    };

    const wrapper = mountPanel(nutzungsobjekt, [], true, [
      NUTZUNGSOBJEKT_SUGGESTION,
    ]);

    expect(nutzungsobjektEntries(wrapper)).toHaveLength(0);
    expect(aufhebenButton(wrapper).exists()).toBe(false);
  });
});
