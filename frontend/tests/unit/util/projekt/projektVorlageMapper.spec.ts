import { describe, expect, it } from "vitest";

import {
  ProjektAdresseRequestDTOArtEnum,
  ProjektAdresseRequestDTONutzungenEnum,
  ProjektRequestDTOProjektArtEnum,
  ProjektRequestDTOStadtbezirkEnum,
  ProjektVorlageAdresseResponseDTOArtEnum,
  ProjektVorlageAdresseResponseDTONutzungenEnum,
  ProjektVorlageResponseDTOProjektArtEnum,
  ProjektVorlageResponseDTOStadtbezirkEnum,
} from "@/api/generated/sonar-backend";
import { toProjektForm } from "@/util/projekt/projektVorlageMapper";

describe("projektVorlageMapper.ts", () => {
  describe("toProjektForm", () => {
    it("givenVorlage_thenFillTheForm", () => {
      const form = toProjektForm({
        projektArt: ProjektVorlageResponseDTOProjektArtEnum.FLAECHE,
        projektnummer: "2507318MMB0300",
        stadtbezirk:
          ProjektVorlageResponseDTOStadtbezirkEnum.BEZIRK_17_OBERGIESING_FASANGARTEN,
        abrechnungBeginn: new Date("2026-03-30"),
        abrechnungEnde: new Date("2026-09-02"),
        adressen: [
          {
            art: ProjektVorlageAdresseResponseDTOArtEnum.ADRESSE,
            adresse: "FINKENBOGEN",
            hausnummerVon: "27",
            nutzungen: [
              ProjektVorlageAdresseResponseDTONutzungenEnum.BAUZAUN,
              ProjektVorlageAdresseResponseDTONutzungenEnum.MATERIALLAGERUNG,
            ],
          },
        ],
      });

      expect(form).toEqual({
        projektArt: ProjektRequestDTOProjektArtEnum.FLAECHE,
        projektnummer: "2507318MMB0300",
        stadtbezirk:
          ProjektRequestDTOStadtbezirkEnum.BEZIRK_17_OBERGIESING_FASANGARTEN,
        abrechnungBeginn: "2026-03-30",
        abrechnungEnde: "2026-09-02",
        adressen: [
          {
            id: expect.any(String),
            art: ProjektAdresseRequestDTOArtEnum.ADRESSE,
            adresse: "FINKENBOGEN",
            hausnummerVon: "27",
            hausnummerBis: "",
            flurstueck: "",
            gemarkung: "",
            nutzungen: [
              ProjektAdresseRequestDTONutzungenEnum.BAUZAUN,
              ProjektAdresseRequestDTONutzungenEnum.MATERIALLAGERUNG,
            ],
            nutzungSonstiges: "",
            unerlaubteNutzungVon: "",
            unerlaubteNutzungBis: "",
            tageUnerlaubteNutzung: null,
            anzahlMahnungen: 0,
            sondernutzungErlaubt: false,
          },
        ],
      });
    });

    it("givenFlurstueck_thenLeaveTheGemarkungEmpty", () => {
      const form = toProjektForm({
        projektArt: ProjektVorlageResponseDTOProjektArtEnum.FLAECHE,
        projektnummer: "2508427MMB0300",
        adressen: [
          {
            art: ProjektVorlageAdresseResponseDTOArtEnum.FLURSTUECK,
            flurstueck: "1234/5",
          },
        ],
      });

      expect(form?.adressen[0]?.art).toBe(
        ProjektAdresseRequestDTOArtEnum.FLURSTUECK
      );
      expect(form?.adressen[0]?.flurstueck).toBe("1234/5");
      expect(form?.adressen[0]?.gemarkung).toBe("");
    });

    it("givenNoStadtbezirkAndNoDates_thenLeaveThemEmpty", () => {
      const form = toProjektForm({
        projektArt: ProjektVorlageResponseDTOProjektArtEnum.FLAECHE,
        projektnummer: "2508427MMB0300",
      });

      expect(form?.stadtbezirk).toBeNull();
      expect(form?.abrechnungBeginn).toBe("");
      expect(form?.abrechnungEnde).toBe("");
    });

    it("givenNoAdressen_thenOfferOneEmptyAdresse", () => {
      const form = toProjektForm({
        projektArt: ProjektVorlageResponseDTOProjektArtEnum.FLAECHE,
        projektnummer: "2508427MMB0300",
        adressen: [],
      });

      expect(form?.adressen).toHaveLength(1);
      expect(form?.adressen[0]?.adresse).toBe("");
    });

    it("givenUeberspannung_thenTakeTheProjektArtAndKeepEveryNutzung", () => {
      const form = toProjektForm({
        projektArt: ProjektVorlageResponseDTOProjektArtEnum.UEBERSPANNUNG,
        projektnummer: "2608512MMB0300",
        adressen: [
          {
            art: ProjektVorlageAdresseResponseDTOArtEnum.ADRESSE,
            adresse: "FINKENBOGEN",
            hausnummerVon: "27",
            nutzungen: [
              ProjektVorlageAdresseResponseDTONutzungenEnum.BAUZAUN,
              ProjektVorlageAdresseResponseDTONutzungenEnum.UEBERSPANNUNG,
            ],
          },
        ],
      });

      expect(form?.projektArt).toBe(
        ProjektRequestDTOProjektArtEnum.UEBERSPANNUNG
      );
      expect(form?.adressen[0]?.nutzungen).toEqual([
        ProjektAdresseRequestDTONutzungenEnum.BAUZAUN,
        ProjektAdresseRequestDTONutzungenEnum.UEBERSPANNUNG,
      ]);
    });

    it("givenUeberspannungWithoutAdressen_thenPreselectUeberspannungInTheOfferedAdresse", () => {
      const form = toProjektForm({
        projektArt: ProjektVorlageResponseDTOProjektArtEnum.UEBERSPANNUNG,
        projektnummer: "2608512MMB0300",
        adressen: [],
      });

      expect(form?.adressen[0]?.nutzungen).toEqual([
        ProjektAdresseRequestDTONutzungenEnum.UEBERSPANNUNG,
      ]);
    });

    it("givenNoProjektArt_thenReturnUndefined", () => {
      const form = toProjektForm({ projektnummer: "2508427MMB0300" });

      expect(form).toBeUndefined();
    });
  });
});
