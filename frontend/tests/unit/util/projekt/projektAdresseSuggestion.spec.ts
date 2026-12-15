import type { ProjektAdresseSuggestion } from "@/types/projekt/ProjektAdresseSuggestion";

import { describe, expect, it } from "vitest";

import {
  ProjektAdresseRequestDTOArtEnum,
  ProjektAdresseRequestDTONutzungenEnum,
  ProjektRequestDTOProjektArtEnum,
} from "@/api/generated/sonar-backend";
import { createAbrechnungNutzungsobjekt } from "@/util/abrechnung/abrechnungNutzungsobjektForm";
import { applyProjektAdresseSuggestion } from "@/util/projekt/projektAdresseSuggestion";

function suggestion(
  overrides: Partial<ProjektAdresseSuggestion> = {}
): ProjektAdresseSuggestion {
  return {
    art: ProjektAdresseRequestDTOArtEnum.ADRESSE,
    adresse: "Marienplatz",
    hausnummerVon: "8",
    hausnummerBis: "",
    flurstueck: "",
    gemarkung: "",
    nutzungen: [],
    nutzungSonstiges: "",
    unerlaubteNutzungVon: "",
    unerlaubteNutzungBis: "",
    tageUnerlaubteNutzung: null,
    ...overrides,
  };
}

describe("projektAdresseSuggestion.ts", () => {
  describe("applyProjektAdresseSuggestion", () => {
    it("givenSuggestion_thenFillTheAdresseAndTheUnerlaubteNutzung", () => {
      const nutzungsobjekt = createAbrechnungNutzungsobjekt(
        ProjektRequestDTOProjektArtEnum.FLAECHE
      );

      applyProjektAdresseSuggestion(
        nutzungsobjekt,
        suggestion({
          nutzungen: [ProjektAdresseRequestDTONutzungenEnum.CONTAINER],
          unerlaubteNutzungVon: "2026-01-01",
          unerlaubteNutzungBis: "2026-01-31",
          tageUnerlaubteNutzung: 31,
        })
      );

      expect(nutzungsobjekt.art).toBe(ProjektAdresseRequestDTOArtEnum.ADRESSE);
      expect(nutzungsobjekt.adresse).toBe("Marienplatz");
      expect(nutzungsobjekt.hausnummerVon).toBe("8");
      expect(nutzungsobjekt.nutzungen).toEqual([
        ProjektAdresseRequestDTONutzungenEnum.CONTAINER,
      ]);
      expect(nutzungsobjekt.unerlaubteNutzungVon).toBe("2026-01-01");
      expect(nutzungsobjekt.unerlaubteNutzungBis).toBe("2026-01-31");
      expect(nutzungsobjekt.tageUnerlaubteNutzung).toBe(31);
    });

    it("givenFlurstueck_thenClearWhatBelongsToAnAdresse", () => {
      const nutzungsobjekt = createAbrechnungNutzungsobjekt(
        ProjektRequestDTOProjektArtEnum.FLAECHE
      );
      nutzungsobjekt.adresse = "Sendlinger Straße";
      nutzungsobjekt.hausnummerVon = "1";
      nutzungsobjekt.hausnummerBis = "3";

      applyProjektAdresseSuggestion(
        nutzungsobjekt,
        suggestion({
          art: ProjektAdresseRequestDTOArtEnum.FLURSTUECK,
          adresse: "",
          hausnummerVon: "",
          flurstueck: "1234/5",
          gemarkung: "Sendling",
        })
      );

      expect(nutzungsobjekt.art).toBe(
        ProjektAdresseRequestDTOArtEnum.FLURSTUECK
      );
      expect(nutzungsobjekt.flurstueck).toBe("1234/5");
      expect(nutzungsobjekt.gemarkung).toBe("Sendling");
      expect(nutzungsobjekt.adresse).toBe("");
      expect(nutzungsobjekt.hausnummerVon).toBe("");
      expect(nutzungsobjekt.hausnummerBis).toBe("");
    });

    it("givenSuggestion_thenMarkTheAdresseAsTakenOverFromTheProjekt", () => {
      const nutzungsobjekt = createAbrechnungNutzungsobjekt(
        ProjektRequestDTOProjektArtEnum.FLAECHE
      );

      applyProjektAdresseSuggestion(nutzungsobjekt, suggestion());

      expect(nutzungsobjekt.uebernahme).toEqual({ quelle: "PROJEKT" });
    });

    it("givenSuggestion_thenKeepWhatTheProjektDoesNotKnow", () => {
      const nutzungsobjekt = createAbrechnungNutzungsobjekt(
        ProjektRequestDTOProjektArtEnum.FLAECHE
      );
      nutzungsobjekt.bemerkung = "Zweite Mahnung";

      applyProjektAdresseSuggestion(nutzungsobjekt, suggestion());

      expect(nutzungsobjekt.bemerkung).toBe("Zweite Mahnung");
      expect(nutzungsobjekt.positionen).toHaveLength(1);
    });
  });
});
