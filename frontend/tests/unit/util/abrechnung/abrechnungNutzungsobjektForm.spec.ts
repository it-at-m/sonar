import { describe, expect, it } from "vitest";

import {
  ProjektAdresseRequestDTOArtEnum,
  ProjektAdresseRequestDTONutzungenEnum,
  ProjektRequestDTOProjektArtEnum,
} from "@/api/generated/sonar-backend";
import { createAbrechnungMast } from "@/util/abrechnung/abrechnungMastForm";
import {
  createAbrechnungNutzungsobjekt,
  dropRowsOfOtherProjektArt,
  isAbrechnungNutzungsobjektDirty,
} from "@/util/abrechnung/abrechnungNutzungsobjektForm";
import { createAbrechnungPosition } from "@/util/abrechnung/abrechnungPositionForm";

describe("abrechnungNutzungsobjektForm.ts", () => {
  describe("createAbrechnungNutzungsobjekt", () => {
    it("givenFlaeche_thenStartItAsAdresseWithOnePositionAndNoMasten", () => {
      const nutzungsobjekt = createAbrechnungNutzungsobjekt(
        ProjektRequestDTOProjektArtEnum.FLAECHE
      );

      expect(nutzungsobjekt.art).toBe(ProjektAdresseRequestDTOArtEnum.ADRESSE);
      expect(nutzungsobjekt.nutzungen).toEqual([]);
      expect(nutzungsobjekt.positionen).toHaveLength(1);
      expect(nutzungsobjekt.masten).toHaveLength(0);
    });

    it("givenUeberspannung_thenPreselectTheNutzungAndStartWithTwoMastenAndNoPosition", () => {
      const nutzungsobjekt = createAbrechnungNutzungsobjekt(
        ProjektRequestDTOProjektArtEnum.UEBERSPANNUNG
      );

      expect(nutzungsobjekt.art).toBe(ProjektAdresseRequestDTOArtEnum.ADRESSE);
      expect(nutzungsobjekt.nutzungen).toEqual([
        ProjektAdresseRequestDTONutzungenEnum.UEBERSPANNUNG,
      ]);
      expect(nutzungsobjekt.positionen).toHaveLength(0);
      expect(nutzungsobjekt.masten).toHaveLength(2);
    });
  });

  describe("isAbrechnungNutzungsobjektDirty", () => {
    it("givenNewNutzungsobjekt_thenReturnFalse", () => {
      expect(
        isAbrechnungNutzungsobjektDirty(
          createAbrechnungNutzungsobjekt(
            ProjektRequestDTOProjektArtEnum.FLAECHE
          ),
          ProjektRequestDTOProjektArtEnum.FLAECHE
        )
      ).toBe(false);
    });

    it("givenNewUeberspannungNutzungsobjekt_thenReturnFalse", () => {
      expect(
        isAbrechnungNutzungsobjektDirty(
          createAbrechnungNutzungsobjekt(
            ProjektRequestDTOProjektArtEnum.UEBERSPANNUNG
          ),
          ProjektRequestDTOProjektArtEnum.UEBERSPANNUNG
        )
      ).toBe(false);
    });

    it("givenFilledMast_thenReturnTrue", () => {
      const nutzungsobjekt = createAbrechnungNutzungsobjekt(
        ProjektRequestDTOProjektArtEnum.UEBERSPANNUNG
      );
      const mast = nutzungsobjekt.masten[1];
      if (mast === undefined) {
        throw new Error("Das Nutzungsobjekt hat keinen zweiten Mast.");
      }
      mast.ende = "2026-01-31";

      expect(
        isAbrechnungNutzungsobjektDirty(
          nutzungsobjekt,
          ProjektRequestDTOProjektArtEnum.UEBERSPANNUNG
        )
      ).toBe(true);
    });

    it("givenRemovedMast_thenReturnTrue", () => {
      const nutzungsobjekt = createAbrechnungNutzungsobjekt(
        ProjektRequestDTOProjektArtEnum.UEBERSPANNUNG
      );
      nutzungsobjekt.masten.pop();

      expect(
        isAbrechnungNutzungsobjektDirty(
          nutzungsobjekt,
          ProjektRequestDTOProjektArtEnum.UEBERSPANNUNG
        )
      ).toBe(true);
    });

    it("givenChangedArt_thenReturnTrue", () => {
      const nutzungsobjekt = createAbrechnungNutzungsobjekt(
        ProjektRequestDTOProjektArtEnum.FLAECHE
      );
      nutzungsobjekt.art = ProjektAdresseRequestDTOArtEnum.FLURSTUECK;

      expect(
        isAbrechnungNutzungsobjektDirty(
          nutzungsobjekt,
          ProjektRequestDTOProjektArtEnum.FLAECHE
        )
      ).toBe(true);
    });

    it("givenAddedPosition_thenReturnTrue", () => {
      const nutzungsobjekt = createAbrechnungNutzungsobjekt(
        ProjektRequestDTOProjektArtEnum.FLAECHE
      );
      nutzungsobjekt.positionen.push(createAbrechnungPosition());

      expect(
        isAbrechnungNutzungsobjektDirty(
          nutzungsobjekt,
          ProjektRequestDTOProjektArtEnum.FLAECHE
        )
      ).toBe(true);
    });

    it("givenFilledPosition_thenReturnTrue", () => {
      const nutzungsobjekt = createAbrechnungNutzungsobjekt(
        ProjektRequestDTOProjektArtEnum.FLAECHE
      );
      const position = nutzungsobjekt.positionen[0];
      if (position === undefined) {
        throw new Error("Das Nutzungsobjekt hat keine Position.");
      }
      position.laenge = 12;

      expect(
        isAbrechnungNutzungsobjektDirty(
          nutzungsobjekt,
          ProjektRequestDTOProjektArtEnum.FLAECHE
        )
      ).toBe(true);
    });

    it("givenRemovedPosition_thenReturnTrue", () => {
      const nutzungsobjekt = createAbrechnungNutzungsobjekt(
        ProjektRequestDTOProjektArtEnum.FLAECHE
      );
      nutzungsobjekt.positionen = [];

      expect(
        isAbrechnungNutzungsobjektDirty(
          nutzungsobjekt,
          ProjektRequestDTOProjektArtEnum.FLAECHE
        )
      ).toBe(true);
    });

    it("givenAddedMast_thenReturnTrue", () => {
      const nutzungsobjekt = createAbrechnungNutzungsobjekt(
        ProjektRequestDTOProjektArtEnum.FLAECHE
      );
      nutzungsobjekt.masten.push(createAbrechnungMast());

      expect(
        isAbrechnungNutzungsobjektDirty(
          nutzungsobjekt,
          ProjektRequestDTOProjektArtEnum.FLAECHE
        )
      ).toBe(true);
    });

    it("givenAufschlag50prozent_thenReturnTrue", () => {
      const nutzungsobjekt = createAbrechnungNutzungsobjekt(
        ProjektRequestDTOProjektArtEnum.FLAECHE
      );
      nutzungsobjekt.aufschlag50prozent = true;

      expect(
        isAbrechnungNutzungsobjektDirty(
          nutzungsobjekt,
          ProjektRequestDTOProjektArtEnum.FLAECHE
        )
      ).toBe(true);
    });

    it("givenTageUnerlaubteNutzung_thenReturnTrue", () => {
      const nutzungsobjekt = createAbrechnungNutzungsobjekt(
        ProjektRequestDTOProjektArtEnum.FLAECHE
      );
      nutzungsobjekt.tageUnerlaubteNutzung = 3;

      expect(
        isAbrechnungNutzungsobjektDirty(
          nutzungsobjekt,
          ProjektRequestDTOProjektArtEnum.FLAECHE
        )
      ).toBe(true);
    });

    it("givenUebernommenesNutzungsobjekt_thenReturnTrue", () => {
      const nutzungsobjekt = createAbrechnungNutzungsobjekt(
        ProjektRequestDTOProjektArtEnum.FLAECHE
      );
      nutzungsobjekt.uebernahme = {
        quelle: "NUTZUNGSOBJEKT",
        nutzungsobjektId: "7c6b5a4d-3e2f-4a1b-9c8d-7e6f5a4b3c2d",
      };

      expect(
        isAbrechnungNutzungsobjektDirty(
          nutzungsobjekt,
          ProjektRequestDTOProjektArtEnum.FLAECHE
        )
      ).toBe(true);
    });
  });

  describe("dropRowsOfOtherProjektArt", () => {
    it("givenMastenInAFlaecheProjekt_thenDropThemAndKeepThePositionen", () => {
      const nutzungsobjekt = {
        ...createAbrechnungNutzungsobjekt(
          ProjektRequestDTOProjektArtEnum.FLAECHE
        ),
        positionen: [
          {
            id: "position-1",
            beginn: "2026-01-05",
            ende: "2026-01-25",
            laenge: 12,
            breite: 3,
            flaeche: 36,
          },
        ],
        masten: [{ id: "mast-1", beginn: "2026-01-01", ende: "2026-03-31" }],
      };

      const dropped = dropRowsOfOtherProjektArt(
        [nutzungsobjekt],
        ProjektRequestDTOProjektArtEnum.FLAECHE
      );

      expect(dropped).toBe(true);
      expect(nutzungsobjekt.positionen).toHaveLength(1);
      expect(nutzungsobjekt.masten).toEqual([]);
    });

    it("givenPositionenInAnUeberspannungProjekt_thenDropThemAndKeepTheMasten", () => {
      const nutzungsobjekt = {
        ...createAbrechnungNutzungsobjekt(
          ProjektRequestDTOProjektArtEnum.UEBERSPANNUNG
        ),
        positionen: [
          {
            id: "position-1",
            beginn: "2026-01-05",
            ende: "2026-01-25",
            laenge: 12,
            breite: 3,
            flaeche: 36,
          },
        ],
        masten: [{ id: "mast-1", beginn: "2026-01-01", ende: "2026-03-31" }],
      };

      const dropped = dropRowsOfOtherProjektArt(
        [nutzungsobjekt],
        ProjektRequestDTOProjektArtEnum.UEBERSPANNUNG
      );

      expect(dropped).toBe(true);
      expect(nutzungsobjekt.positionen).toEqual([]);
      expect(nutzungsobjekt.masten).toHaveLength(1);
    });

    it("givenOnlyRowsOfTheProjektArt_thenDropNothing", () => {
      const nutzungsobjekt = {
        ...createAbrechnungNutzungsobjekt(
          ProjektRequestDTOProjektArtEnum.UEBERSPANNUNG
        ),
        masten: [{ id: "mast-1", beginn: "2026-01-01", ende: "2026-03-31" }],
      };

      const dropped = dropRowsOfOtherProjektArt(
        [nutzungsobjekt],
        ProjektRequestDTOProjektArtEnum.UEBERSPANNUNG
      );

      expect(dropped).toBe(false);
      expect(nutzungsobjekt.masten).toHaveLength(1);
    });
  });
});
