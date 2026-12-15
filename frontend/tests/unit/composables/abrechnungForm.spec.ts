import { describe, expect, it } from "vitest";
import { nextTick } from "vue";

import {
  AbrechnungRequestDTOAbrechnungsArtEnum,
  ProjektAdresseRequestDTONutzungenEnum,
  ProjektRequestDTOProjektArtEnum,
} from "@/api/generated/sonar-backend";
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
    it("givenNewForm_thenStartWithoutNutzungsobjektUntilTheProjektArtIsKnown", () => {
      const { abrechnung, projektArt } = useAbrechnungForm();

      expect(abrechnung.value.nutzungsobjekte).toEqual([]);
      expect(projektArt.value).toBeUndefined();
    });
  });

  describe("startWithProjektArt", () => {
    it("givenFlaeche_thenStartWithANutzungsobjektWithOnePosition", () => {
      const { abrechnung, projektArt, startWithProjektArt } =
        useAbrechnungForm();

      startWithProjektArt(ProjektRequestDTOProjektArtEnum.FLAECHE);

      expect(projektArt.value).toBe(ProjektRequestDTOProjektArtEnum.FLAECHE);
      expect(abrechnung.value.nutzungsobjekte).toHaveLength(1);
      expect(itemAt(abrechnung.value.nutzungsobjekte).positionen).toHaveLength(
        1
      );
      expect(itemAt(abrechnung.value.nutzungsobjekte).masten).toEqual([]);
    });

    it("givenUeberspannung_thenStartWithANutzungsobjektWithTwoMasten", () => {
      const { abrechnung, startWithProjektArt } = useAbrechnungForm();

      startWithProjektArt(ProjektRequestDTOProjektArtEnum.UEBERSPANNUNG);

      const nutzungsobjekt = itemAt(abrechnung.value.nutzungsobjekte);
      expect(nutzungsobjekt.nutzungen).toEqual([
        ProjektAdresseRequestDTONutzungenEnum.UEBERSPANNUNG,
      ]);
      expect(nutzungsobjekt.positionen).toEqual([]);
      expect(nutzungsobjekt.masten).toHaveLength(2);
    });

    it("givenNutzungsobjekteTakenOver_thenKeepThem", () => {
      const { abrechnung, startWithProjektArt, uebernehmen } =
        useAbrechnungForm();
      const nutzungsobjekt = createAbrechnungNutzungsobjekt(
        ProjektRequestDTOProjektArtEnum.UEBERSPANNUNG
      );
      nutzungsobjekt.adresse = "Marienplatz";
      uebernehmen({
        geschaeftspartnerId: "1000000001",
        zustellungsbevollmaechtigterGenutzt: false,
        zustellungsbevollmaechtigterId: "",
        zustellungsbevollmaechtigterTyp: null,
        zeitraumVon: "2026-01-01",
        zeitraumBis: "2026-03-31",
        abrechnungsArt: AbrechnungRequestDTOAbrechnungsArtEnum.ENDABRECHNUNG,
        nutzungsobjekte: [nutzungsobjekt],
      });

      startWithProjektArt(ProjektRequestDTOProjektArtEnum.UEBERSPANNUNG);

      expect(abrechnung.value.nutzungsobjekte).toEqual([nutzungsobjekt]);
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
      const { isDirty, startWithProjektArt } = useAbrechnungForm();
      startWithProjektArt(ProjektRequestDTOProjektArtEnum.FLAECHE);

      expect(isDirty()).toBe(false);
    });

    it("givenUntouchedUeberspannungForm_thenReturnFalse", () => {
      const { isDirty, startWithProjektArt } = useAbrechnungForm();
      startWithProjektArt(ProjektRequestDTOProjektArtEnum.UEBERSPANNUNG);

      expect(isDirty()).toBe(false);
    });

    it("givenFormBeforeTheProjektArtIsKnown_thenReturnFalse", () => {
      const { isDirty } = useAbrechnungForm();

      expect(isDirty()).toBe(false);
    });

    it("givenFilledGeschaeftspartnerId_thenReturnTrue", () => {
      const { abrechnung, isDirty, startWithProjektArt } = useAbrechnungForm();
      startWithProjektArt(ProjektRequestDTOProjektArtEnum.FLAECHE);
      abrechnung.value.geschaeftspartnerId = "1000000001";

      expect(isDirty()).toBe(true);
    });

    it("givenSwitchedZustellungsbevollmaechtigter_thenReturnTrue", () => {
      const { abrechnung, isDirty, startWithProjektArt } = useAbrechnungForm();
      startWithProjektArt(ProjektRequestDTOProjektArtEnum.FLAECHE);
      abrechnung.value.zustellungsbevollmaechtigterGenutzt = true;

      expect(isDirty()).toBe(true);
    });

    it("givenFilledZeitraum_thenReturnTrue", () => {
      const { abrechnung, isDirty, startWithProjektArt } = useAbrechnungForm();
      startWithProjektArt(ProjektRequestDTOProjektArtEnum.FLAECHE);
      abrechnung.value.zeitraumVon = "2026-01-01";

      expect(isDirty()).toBe(true);
    });

    it("givenChosenAbrechnungsArt_thenReturnTrue", () => {
      const { abrechnung, isDirty, startWithProjektArt } = useAbrechnungForm();
      startWithProjektArt(ProjektRequestDTOProjektArtEnum.FLAECHE);
      abrechnung.value.abrechnungsArt =
        AbrechnungRequestDTOAbrechnungsArtEnum.ENDABRECHNUNG;

      expect(isDirty()).toBe(true);
    });

    it("givenFilledNutzungsobjekt_thenReturnTrue", () => {
      const { abrechnung, isDirty, startWithProjektArt } = useAbrechnungForm();
      startWithProjektArt(ProjektRequestDTOProjektArtEnum.FLAECHE);
      itemAt(abrechnung.value.nutzungsobjekte).adresse = "Marienplatz";

      expect(isDirty()).toBe(true);
    });

    it("givenFilledPosition_thenReturnTrue", () => {
      const { abrechnung, isDirty, startWithProjektArt } = useAbrechnungForm();
      startWithProjektArt(ProjektRequestDTOProjektArtEnum.FLAECHE);
      itemAt(itemAt(abrechnung.value.nutzungsobjekte).positionen).laenge = 12;

      expect(isDirty()).toBe(true);
    });

    it("givenSecondNutzungsobjekt_thenReturnTrue", () => {
      const { abrechnung, isDirty, startWithProjektArt } = useAbrechnungForm();
      startWithProjektArt(ProjektRequestDTOProjektArtEnum.FLAECHE);
      abrechnung.value.nutzungsobjekte.push(
        createAbrechnungNutzungsobjekt(ProjektRequestDTOProjektArtEnum.FLAECHE)
      );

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
        nutzungsobjekte: [
          createAbrechnungNutzungsobjekt(
            ProjektRequestDTOProjektArtEnum.FLAECHE
          ),
        ],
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
        nutzungsobjekte: [
          createAbrechnungNutzungsobjekt(
            ProjektRequestDTOProjektArtEnum.FLAECHE
          ),
        ],
      });

      abrechnung.value.geschaeftspartnerId = "1000000002";

      expect(isDirty()).toBe(true);
    });
  });

  describe("uebernehmen", () => {
    it("givenDataOfAnotherAbrechnung_thenFillTheFormWithThem", () => {
      const { abrechnung, uebernehmen } = useAbrechnungForm();
      const nutzungsobjekt = createAbrechnungNutzungsobjekt(
        ProjektRequestDTOProjektArtEnum.FLAECHE
      );
      nutzungsobjekt.adresse = "Marienplatz";

      uebernehmen({
        geschaeftspartnerId: "1000000001",
        zustellungsbevollmaechtigterGenutzt: false,
        zustellungsbevollmaechtigterId: "",
        zustellungsbevollmaechtigterTyp: null,
        zeitraumVon: "2026-01-01",
        zeitraumBis: "2026-03-31",
        abrechnungsArt: AbrechnungRequestDTOAbrechnungsArtEnum.ENDABRECHNUNG,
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
      const {
        abrechnung,
        startWithProjektArt,
        zeitraumVonVorgeben,
        zeitraumVonVorgegeben,
      } = useAbrechnungForm();
      startWithProjektArt(ProjektRequestDTOProjektArtEnum.FLAECHE);

      zeitraumVonVorgeben("2026-07-01");

      expect(abrechnung.value.zeitraumVon).toBe("2026-07-01");
      expect(
        itemAt(itemAt(abrechnung.value.nutzungsobjekte).positionen).beginn
      ).toBe("2026-07-01");
      expect(zeitraumVonVorgegeben.value).toBe(true);
    });

    it("givenNewForm_thenItStaysClean", () => {
      const { isDirty, startWithProjektArt, zeitraumVonVorgeben } =
        useAbrechnungForm();
      startWithProjektArt(ProjektRequestDTOProjektArtEnum.FLAECHE);

      zeitraumVonVorgeben("2026-07-01");

      expect(isDirty()).toBe(false);
    });

    it("givenEntryAfterwards_thenReturnDirty", () => {
      const { abrechnung, isDirty, startWithProjektArt, zeitraumVonVorgeben } =
        useAbrechnungForm();
      startWithProjektArt(ProjektRequestDTOProjektArtEnum.FLAECHE);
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
