import { describe, expect, it } from "vitest";

import {
  createAbrechnungMast,
  isAbrechnungMastDirty,
} from "@/util/abrechnung/abrechnungMastForm";

describe("abrechnungMastForm.ts", () => {
  describe("createAbrechnungMast", () => {
    it("givenNewMast_thenStartItWithAnEmptyZeitraum", () => {
      const mast = createAbrechnungMast();

      expect(mast.beginn).toBe("");
      expect(mast.ende).toBe("");
    });

    it("givenTwoNewMasten_thenGiveThemDifferentIds", () => {
      expect(createAbrechnungMast().id).not.toBe(createAbrechnungMast().id);
    });
  });

  describe("isAbrechnungMastDirty", () => {
    it("givenEmptyMast_thenReturnFalse", () => {
      expect(
        isAbrechnungMastDirty({ id: "mast-1", beginn: "", ende: "" })
      ).toBe(false);
    });

    it("givenBeginn_thenReturnTrue", () => {
      expect(
        isAbrechnungMastDirty({ id: "mast-1", beginn: "2026-01-01", ende: "" })
      ).toBe(true);
    });

    it("givenEnde_thenReturnTrue", () => {
      expect(
        isAbrechnungMastDirty({ id: "mast-1", beginn: "", ende: "2026-01-31" })
      ).toBe(true);
    });
  });
});
