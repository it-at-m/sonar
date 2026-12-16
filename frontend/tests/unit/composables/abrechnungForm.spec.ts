import { describe, expect, it } from "vitest";
import { nextTick } from "vue";

import { AbrechnungRequestDTOAbrechnungsArtEnum } from "@/api/generated/sonar-backend";
import { useAbrechnungForm } from "@/composables/abrechnungForm";
import { createAbrechnungNutzungsobjekt } from "@/util/abrechnung/abrechnungNutzungsobjektForm";

function itemAt<T>(items: readonly T[], index = 0): T {
  const item = items[index];
  if (item === undefined) {
    throw new Error(`Kein Element an Position ${index}.`);
  }
  return item;
}

describe("abrechnungForm.ts", () => {
  describe("nutzungsobjekte", () => {
    it("givenNewForm_thenStartWithOneNutzungsobjekt", () => {
      const { abrechnung } = useAbrechnungForm();

      expect(abrechnung.value.nutzungsobjekte).toHaveLength(1);
    });
  });

  describe("zustellungsbevollmaechtigterGenutzt", () => {
    it("givenToggleSwitchedOff_thenClearTheDetails", async () => {
      const { abrechnung } = useAbrechnungForm();
      abrechnung.value.zustellungsbevollmaechtigterGenutzt = true;
      await nextTick();
      abrechnung.value.zustellungsbevollmaechtigterId = "ZB-1";
      abrechnung.value.zustellungsbevollmaechtigterTyp =
        "GESETZLICHER_VERTRETER";

      abrechnung.value.zustellungsbevollmaechtigterGenutzt = false;
      await nextTick();

      expect(abrechnung.value.zustellungsbevollmaechtigterId).toBe("");
      expect(abrechnung.value.zustellungsbevollmaechtigterTyp).toBeNull();
    });

    it("givenToggleSwitchedOn_thenKeepTheDetails", async () => {
      const { abrechnung } = useAbrechnungForm();
      abrechnung.value.zustellungsbevollmaechtigterId = "ZB-1";

      abrechnung.value.zustellungsbevollmaechtigterGenutzt = true;
      await nextTick();

      expect(abrechnung.value.zustellungsbevollmaechtigterId).toBe("ZB-1");
    });
  });

  describe("isDirty", () => {
    it("givenUntouchedForm_thenReturnFalse", () => {
      const { isDirty } = useAbrechnungForm();

      expect(isDirty()).toBe(false);
    });

    it("givenFilledGeschaeftspartnerId_thenReturnTrue", () => {
      const { abrechnung, isDirty } = useAbrechnungForm();
      abrechnung.value.geschaeftspartnerId = "1000000001";

      expect(isDirty()).toBe(true);
    });

    it("givenSwitchedZustellungsbevollmaechtigter_thenReturnTrue", () => {
      const { abrechnung, isDirty } = useAbrechnungForm();
      abrechnung.value.zustellungsbevollmaechtigterGenutzt = true;

      expect(isDirty()).toBe(true);
    });

    it("givenFilledZeitraum_thenReturnTrue", () => {
      const { abrechnung, isDirty } = useAbrechnungForm();
      abrechnung.value.zeitraumVon = "2026-01-01";

      expect(isDirty()).toBe(true);
    });

    it("givenChosenAbrechnungsArt_thenReturnTrue", () => {
      const { abrechnung, isDirty } = useAbrechnungForm();
      abrechnung.value.abrechnungsArt =
        AbrechnungRequestDTOAbrechnungsArtEnum.ENDABRECHNUNG;

      expect(isDirty()).toBe(true);
    });

    it("givenVerwaltungsgebuehrOfZero_thenReturnTrue", () => {
      const { abrechnung, isDirty } = useAbrechnungForm();
      abrechnung.value.verwaltungsgebuehr = 0;

      expect(isDirty()).toBe(true);
    });

    it("givenFilledNutzungsobjekt_thenReturnTrue", () => {
      const { abrechnung, isDirty } = useAbrechnungForm();
      itemAt(abrechnung.value.nutzungsobjekte).adresse = "Marienplatz";

      expect(isDirty()).toBe(true);
    });

    it("givenFilledPosition_thenReturnTrue", () => {
      const { abrechnung, isDirty } = useAbrechnungForm();
      itemAt(itemAt(abrechnung.value.nutzungsobjekte).positionen).laenge = 12;

      expect(isDirty()).toBe(true);
    });

    it("givenSecondNutzungsobjekt_thenReturnTrue", () => {
      const { abrechnung, isDirty } = useAbrechnungForm();
      abrechnung.value.nutzungsobjekte.push(createAbrechnungNutzungsobjekt());

      expect(isDirty()).toBe(true);
    });

    it("givenUntouchedDataTakenOver_thenReturnFalse", () => {
      const { isDirty, uebernehmen } = useAbrechnungForm();
      uebernehmen({
        geschaeftspartnerId: "1000000001",
        zustellungsbevollmaechtigterGenutzt: false,
        zustellungsbevollmaechtigterId: "",
        zustellungsbevollmaechtigterTyp: null,
        zeitraumVon: "2026-01-01",
        zeitraumBis: "2026-03-31",
        abrechnungsArt: AbrechnungRequestDTOAbrechnungsArtEnum.ENDABRECHNUNG,
        verwaltungsgebuehr: 42,
        nutzungsobjekte: [createAbrechnungNutzungsobjekt()],
      });

      expect(isDirty()).toBe(false);
    });

    it("givenChangedDataTakenOver_thenReturnTrue", () => {
      const { abrechnung, isDirty, uebernehmen } = useAbrechnungForm();
      uebernehmen({
        geschaeftspartnerId: "1000000001",
        zustellungsbevollmaechtigterGenutzt: false,
        zustellungsbevollmaechtigterId: "",
        zustellungsbevollmaechtigterTyp: null,
        zeitraumVon: "2026-01-01",
        zeitraumBis: "2026-03-31",
        abrechnungsArt: AbrechnungRequestDTOAbrechnungsArtEnum.ENDABRECHNUNG,
        verwaltungsgebuehr: 42,
        nutzungsobjekte: [createAbrechnungNutzungsobjekt()],
      });

      abrechnung.value.geschaeftspartnerId = "1000000002";

      expect(isDirty()).toBe(true);
    });
  });

  describe("uebernehmen", () => {
    it("givenDataOfAnotherAbrechnung_thenFillTheFormWithThem", () => {
      const { abrechnung, uebernehmen } = useAbrechnungForm();
      const nutzungsobjekt = createAbrechnungNutzungsobjekt();
      nutzungsobjekt.adresse = "Marienplatz";

      uebernehmen({
        geschaeftspartnerId: "1000000001",
        zustellungsbevollmaechtigterGenutzt: false,
        zustellungsbevollmaechtigterId: "",
        zustellungsbevollmaechtigterTyp: null,
        zeitraumVon: "2026-01-01",
        zeitraumBis: "2026-03-31",
        abrechnungsArt: AbrechnungRequestDTOAbrechnungsArtEnum.ENDABRECHNUNG,
        verwaltungsgebuehr: 42,
        nutzungsobjekte: [nutzungsobjekt],
      });

      expect(abrechnung.value.geschaeftspartnerId).toBe("1000000001");
      expect(abrechnung.value.zeitraumVon).toBe("2026-01-01");
      expect(itemAt(abrechnung.value.nutzungsobjekte).adresse).toBe(
        "Marienplatz"
      );
    });
  });

  describe("zeitraumVonVorgeben", () => {
    it("givenNewForm_thenStartTheZeitraumAndTheFirstPositionOnThatDay", () => {
      const { abrechnung, zeitraumVonVorgeben, zeitraumVonVorgegeben } =
        useAbrechnungForm();

      zeitraumVonVorgeben("2026-07-01");

      expect(abrechnung.value.zeitraumVon).toBe("2026-07-01");
      expect(
        itemAt(itemAt(abrechnung.value.nutzungsobjekte).positionen).beginn
      ).toBe("2026-07-01");
      expect(zeitraumVonVorgegeben.value).toBe(true);
    });

    it("givenNewForm_thenItStaysClean", () => {
      const { isDirty, zeitraumVonVorgeben } = useAbrechnungForm();

      zeitraumVonVorgeben("2026-07-01");

      expect(isDirty()).toBe(false);
    });

    it("givenEntryAfterwards_thenReturnDirty", () => {
      const { abrechnung, isDirty, zeitraumVonVorgeben } = useAbrechnungForm();
      zeitraumVonVorgeben("2026-07-01");

      abrechnung.value.geschaeftspartnerId = "1000000001";

      expect(isDirty()).toBe(true);
    });

    it("givenNoVorgabe_thenLeaveZeitraumVonOpen", () => {
      const { zeitraumVonVorgegeben } = useAbrechnungForm();

      expect(zeitraumVonVorgegeben.value).toBe(false);
    });
  });
});
