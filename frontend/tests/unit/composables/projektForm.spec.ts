import { describe, expect, it } from "vitest";

import {
  ProjektAdresseRequestDTONutzungenEnum,
  ProjektRequestDTOProjektArtEnum,
  ProjektRequestDTOStadtbezirkEnum,
} from "@/api/generated/sonar-backend";
import { useProjektForm } from "@/composables/projektForm";

/**
 * `noUncheckedIndexedAccess` makes every index access possibly undefined. Failing here keeps the
 * non-null assertion out of each single test.
 */
function itemAt<T>(items: readonly T[], index = 0): T {
  const item = items[index];
  if (item === undefined) {
    throw new Error(`Kein Element an Position ${index}.`);
  }
  return item;
}

describe("projektForm.ts", () => {
  describe("isDirty", () => {
    it("givenUntouchedForm_thenReturnFalse", () => {
      const { isDirty } = useProjektForm(
        ProjektRequestDTOProjektArtEnum.FLAECHE
      );

      expect(isDirty()).toBe(false);
    });

    it("givenUntouchedUeberspannungForm_thenReturnFalse", () => {
      const { isDirty } = useProjektForm(
        ProjektRequestDTOProjektArtEnum.UEBERSPANNUNG
      );

      expect(isDirty()).toBe(false);
    });

    it("givenFilledProjektnummer_thenReturnTrue", () => {
      const { isDirty, projekt } = useProjektForm(
        ProjektRequestDTOProjektArtEnum.FLAECHE
      );
      projekt.projektnummer = "2026-0001";

      expect(isDirty()).toBe(true);
    });

    it("givenSelectedStadtbezirk_thenReturnTrue", () => {
      const { isDirty, projekt } = useProjektForm(
        ProjektRequestDTOProjektArtEnum.FLAECHE
      );
      projekt.stadtbezirk = ProjektRequestDTOStadtbezirkEnum.BEZIRK_10_MOOSACH;

      expect(isDirty()).toBe(true);
    });

    it("givenAddedAdresse_thenReturnTrue", () => {
      const { addAdresse, isDirty } = useProjektForm(
        ProjektRequestDTOProjektArtEnum.FLAECHE
      );
      addAdresse();

      expect(isDirty()).toBe(true);
    });

    it("givenFilledAdresse_thenReturnTrue", () => {
      const { isDirty, projekt } = useProjektForm(
        ProjektRequestDTOProjektArtEnum.FLAECHE
      );
      itemAt(projekt.adressen).adresse = "Marienplatz";

      expect(isDirty()).toBe(true);
    });
  });

  describe("useProjektForm", () => {
    it("givenInitialProjekt_thenStartWithIt", () => {
      const { projekt } = useProjektForm(
        ProjektRequestDTOProjektArtEnum.FLAECHE,
        {
          projektArt: ProjektRequestDTOProjektArtEnum.FLAECHE,
          projektnummer: "2507318MMB0300",
          stadtbezirk:
            ProjektRequestDTOStadtbezirkEnum.BEZIRK_17_OBERGIESING_FASANGARTEN,
          abrechnungBeginn: "2026-03-30",
          abrechnungEnde: "2026-09-02",
          adressen: [],
        }
      );

      expect(projekt.projektnummer).toBe("2507318MMB0300");
      expect(projekt.stadtbezirk).toBe(
        ProjektRequestDTOStadtbezirkEnum.BEZIRK_17_OBERGIESING_FASANGARTEN
      );
      expect(projekt.abrechnungBeginn).toBe("2026-03-30");
      expect(projekt.abrechnungEnde).toBe("2026-09-02");
      expect(projekt.adressen).toEqual([]);
    });

    it("givenFlaeche_thenStartWithoutNutzung", () => {
      const { projekt } = useProjektForm(
        ProjektRequestDTOProjektArtEnum.FLAECHE
      );

      expect(projekt.projektArt).toBe(ProjektRequestDTOProjektArtEnum.FLAECHE);
      expect(itemAt(projekt.adressen).nutzungen).toEqual([]);
    });

    it("givenUeberspannung_thenPreselectUeberspannung", () => {
      const { projekt } = useProjektForm(
        ProjektRequestDTOProjektArtEnum.UEBERSPANNUNG
      );

      expect(projekt.projektArt).toBe(
        ProjektRequestDTOProjektArtEnum.UEBERSPANNUNG
      );
      expect(itemAt(projekt.adressen).nutzungen).toEqual([
        ProjektAdresseRequestDTONutzungenEnum.UEBERSPANNUNG,
      ]);
    });
  });

  describe("addAdresse", () => {
    it("givenUeberspannung_thenPreselectUeberspannungInTheAddedAdresse", () => {
      const { addAdresse, projekt } = useProjektForm(
        ProjektRequestDTOProjektArtEnum.UEBERSPANNUNG
      );

      addAdresse();

      expect(itemAt(projekt.adressen, 1).nutzungen).toEqual([
        ProjektAdresseRequestDTONutzungenEnum.UEBERSPANNUNG,
      ]);
    });
  });

  describe("removeAdresse", () => {
    it("givenIndex_thenRemoveOnlyThatAdresse", () => {
      const { addAdresse, projekt, removeAdresse } = useProjektForm(
        ProjektRequestDTOProjektArtEnum.FLAECHE
      );
      itemAt(projekt.adressen).adresse = "erste";
      addAdresse();
      itemAt(projekt.adressen, 1).adresse = "zweite";

      removeAdresse(0);

      expect(projekt.adressen).toHaveLength(1);
      expect(itemAt(projekt.adressen).adresse).toBe("zweite");
    });
  });
});
