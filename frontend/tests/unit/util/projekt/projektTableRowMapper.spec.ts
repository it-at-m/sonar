import { describe, expect, it } from "vitest";

import {
  ProjektResponseDTOProjektArtEnum,
  ProjektResponseDTOStadtbezirkEnum,
} from "@/api/generated/sonar-backend";
import { toDateString } from "@/util/formatter";
import { toProjektTableRow } from "@/util/projekt/projektTableRowMapper";

describe("projektTableRowMapper.ts", () => {
  describe("toProjektTableRow", () => {
    it("givenProjekt_thenKeepIdAndProjektnummer", () => {
      const row = toProjektTableRow({
        id: "123e4567-e89b-12d3-a456-426614174000",
        projektnummer: "2026-0001",
      });

      expect(row.id).toBe("123e4567-e89b-12d3-a456-426614174000");
      expect(row.projektnummer).toBe("2026-0001");
    });

    it("givenStadtbezirk_thenShowItsNummerAndName", () => {
      const row = toProjektTableRow({
        stadtbezirk:
          ProjektResponseDTOStadtbezirkEnum.BEZIRK_19_THALKIRCHEN_OBERSENDLING_FORSTENRIED_FUERSTENRIED_SOLLN,
      });

      expect(row.stadtbezirk).toBe(
        "19 Thalkirchen-Obersendling-Forstenried-Fürstenried-Solln"
      );
    });

    it("givenFlaeche_thenShowFlaecheAsArt", () => {
      const row = toProjektTableRow({
        projektArt: ProjektResponseDTOProjektArtEnum.FLAECHE,
      });

      expect(row.projektArt).toBe("Fläche");
    });

    it("givenUeberspannung_thenShowUeberspannungAsArt", () => {
      const row = toProjektTableRow({
        projektArt: ProjektResponseDTOProjektArtEnum.UEBERSPANNUNG,
      });

      expect(row.projektArt).toBe("Überspannung");
    });

    it("givenNoProjektArt_thenLeaveTheArtEmpty", () => {
      const row = toProjektTableRow({ projektArt: undefined });

      expect(row.projektArt).toBe("");
    });

    it("givenNoStadtbezirk_thenLeaveItEmpty", () => {
      const row = toProjektTableRow({ stadtbezirk: undefined });

      expect(row.stadtbezirk).toBe("");
    });

    it("givenDates_thenFormatThemForDisplay", () => {
      const row = toProjektTableRow({
        abrechnungBeginn: new Date("2026-01-01"),
        abrechnungEnde: new Date("2026-03-31"),
      });

      expect(row.abrechnungBeginn).toBe(toDateString(new Date("2026-01-01")));
      expect(row.abrechnungEnde).toBe(toDateString(new Date("2026-03-31")));
    });

    it("givenMissingDates_thenLeaveThemEmpty", () => {
      const row = toProjektTableRow({
        abrechnungBeginn: undefined,
        abrechnungEnde: undefined,
      });

      expect(row.abrechnungBeginn).toBe("");
      expect(row.abrechnungEnde).toBe("");
    });

    it("givenAdressen_thenCountThem", () => {
      const row = toProjektTableRow({
        adressen: [{ adresse: "A" }, { adresse: "B" }],
      });

      expect(row.anzahlAdressen).toBe(2);
    });

    it("givenNoAdressen_thenCountZero", () => {
      const row = toProjektTableRow({ adressen: undefined });

      expect(row.anzahlAdressen).toBe(0);
    });

    it("givenProjektWithVorgaengerAndNachfolger_thenListTheLinkedProjekteInOrderWithTheProjektMarked", () => {
      const row = toProjektTableRow({
        id: "123e4567-e89b-12d3-a456-426614174003",
        projektnummer: "2026-0003",
        vorgaengerProjektId: "123e4567-e89b-12d3-a456-426614174002",
        vorgaengerProjekte: [
          {
            id: "123e4567-e89b-12d3-a456-426614174001",
            projektnummer: "2026-0001",
          },
          {
            id: "123e4567-e89b-12d3-a456-426614174002",
            projektnummer: "2026-0002",
          },
        ],
        nachfolgerProjekte: [
          {
            id: "123e4567-e89b-12d3-a456-426614174004",
            projektnummer: "2026-0004",
          },
        ],
      });

      expect(row.linkedProjekte).toEqual([
        { projektnummer: "2026-0001", current: false },
        { projektnummer: "2026-0002", current: false },
        { projektnummer: "2026-0003", current: true },
        { projektnummer: "2026-0004", current: false },
      ]);
    });

    it("givenStandaloneProjekt_thenLeaveTheLinkedProjekteEmpty", () => {
      const row = toProjektTableRow({
        id: "123e4567-e89b-12d3-a456-426614174003",
        projektnummer: "2026-0003",
        vorgaengerProjekte: [],
        nachfolgerProjekte: [],
      });

      expect(row.linkedProjekte).toEqual([]);
    });
  });

  describe("verknuepfungsstatus", () => {
    it("givenProjektWithVorgaenger_thenVerknuepft", () => {
      const row = toProjektTableRow({
        id: "123e4567-e89b-12d3-a456-426614174002",
        projektnummer: "2026-0002",
        vorgaengerProjektId: "123e4567-e89b-12d3-a456-426614174001",
        nachfolgerProjekte: [],
        verknuepfungAbgelehnt: false,
        verknuepfungMoeglich: false,
      });

      expect(row.verknuepfungsstatus).toBe("VERKNUEPFT");
    });

    it("givenAbgelehntProjektThatBecameAVorgaenger_thenVerknuepft", () => {
      const row = toProjektTableRow({
        id: "123e4567-e89b-12d3-a456-426614174001",
        projektnummer: "2026-0001",
        nachfolgerProjekte: [
          {
            id: "123e4567-e89b-12d3-a456-426614174002",
            projektnummer: "2026-0002",
          },
        ],
        verknuepfungAbgelehnt: true,
        verknuepfungMoeglich: false,
      });

      expect(row.verknuepfungsstatus).toBe("VERKNUEPFT");
    });

    it("givenAbgelehnteVerknuepfung_thenAbgelehnt", () => {
      const row = toProjektTableRow({
        id: "123e4567-e89b-12d3-a456-426614174003",
        projektnummer: "2026-0003",
        nachfolgerProjekte: [],
        verknuepfungAbgelehnt: true,
        verknuepfungMoeglich: true,
      });

      expect(row.verknuepfungsstatus).toBe("ABGELEHNT");
    });

    it("givenAbgelehnteVerknuepfungWithoutPossibleVorgaengerLeft_thenAbgelehnt", () => {
      const row = toProjektTableRow({
        id: "123e4567-e89b-12d3-a456-426614174003",
        projektnummer: "2026-0003",
        nachfolgerProjekte: [],
        verknuepfungAbgelehnt: true,
        verknuepfungMoeglich: false,
      });

      expect(row.verknuepfungsstatus).toBe("ABGELEHNT");
    });

    it("givenPossibleVorgaengerWithoutDecision_thenOffen", () => {
      const row = toProjektTableRow({
        id: "123e4567-e89b-12d3-a456-426614174003",
        projektnummer: "2026-0003",
        nachfolgerProjekte: [],
        verknuepfungAbgelehnt: false,
        verknuepfungMoeglich: true,
      });

      expect(row.verknuepfungsstatus).toBe("OFFEN");
    });

    it("givenNoPossibleVorgaenger_thenNichtMoeglich", () => {
      const row = toProjektTableRow({
        id: "123e4567-e89b-12d3-a456-426614174003",
        projektnummer: "2026-0003",
        nachfolgerProjekte: [],
        verknuepfungAbgelehnt: false,
        verknuepfungMoeglich: false,
      });

      expect(row.verknuepfungsstatus).toBe("NICHT_MOEGLICH");
    });
  });
});
