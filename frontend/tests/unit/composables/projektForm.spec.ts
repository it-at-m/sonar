import { describe, expect, it } from "vitest";

import { ProjektRequestDTOStadtbezirkEnum } from "@/api/generated/sonar-backend";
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
      const { isDirty } = useProjektForm();

      expect(isDirty()).toBe(false);
    });

    it("givenFilledProjektnummer_thenReturnTrue", () => {
      const { isDirty, projekt } = useProjektForm();
      projekt.projektnummer = "2026-0001";

      expect(isDirty()).toBe(true);
    });

    it("givenSelectedStadtbezirk_thenReturnTrue", () => {
      const { isDirty, projekt } = useProjektForm();
      projekt.stadtbezirk = ProjektRequestDTOStadtbezirkEnum.BEZIRK_10_MOOSACH;

      expect(isDirty()).toBe(true);
    });

    it("givenAddedAdresse_thenReturnTrue", () => {
      const { addAdresse, isDirty } = useProjektForm();
      addAdresse();

      expect(isDirty()).toBe(true);
    });

    it("givenFilledAdresse_thenReturnTrue", () => {
      const { isDirty, projekt } = useProjektForm();
      itemAt(projekt.adressen).adresse = "Marienplatz";

      expect(isDirty()).toBe(true);
    });
  });

  describe("useProjektForm", () => {
    it("givenInitialProjekt_thenStartWithIt", () => {
      const { projekt } = useProjektForm({
        projektnummer: "2507318MMB0300",
        stadtbezirk:
          ProjektRequestDTOStadtbezirkEnum.BEZIRK_17_OBERGIESING_FASANGARTEN,
        abrechnungBeginn: "2026-03-30",
        abrechnungEnde: "2026-09-02",
        adressen: [],
      });

      expect(projekt.projektnummer).toBe("2507318MMB0300");
      expect(projekt.stadtbezirk).toBe(
        ProjektRequestDTOStadtbezirkEnum.BEZIRK_17_OBERGIESING_FASANGARTEN
      );
      expect(projekt.abrechnungBeginn).toBe("2026-03-30");
      expect(projekt.abrechnungEnde).toBe("2026-09-02");
      expect(projekt.adressen).toEqual([]);
    });
  });

  describe("removeAdresse", () => {
    it("givenIndex_thenRemoveOnlyThatAdresse", () => {
      const { addAdresse, projekt, removeAdresse } = useProjektForm();
      itemAt(projekt.adressen).adresse = "erste";
      addAdresse();
      itemAt(projekt.adressen, 1).adresse = "zweite";

      removeAdresse(0);

      expect(projekt.adressen).toHaveLength(1);
      expect(itemAt(projekt.adressen).adresse).toBe("zweite");
    });
  });
});
