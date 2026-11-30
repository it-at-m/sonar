import { afterEach, describe, expect, it, vi } from "vitest";

import { toDateString } from "@/util/formatter";
import { fetchVorgaengerSuggestionsSharingAnAdresse } from "@/util/projekt/projektSuggestion";

function stubFetch(status: number, body: unknown): ReturnType<typeof vi.fn> {
  const fetchSpy = vi.fn().mockResolvedValue(
    new Response(JSON.stringify(body), {
      status,
      headers: { "Content-Type": "application/json" },
    })
  );
  vi.stubGlobal("fetch", fetchSpy);
  return fetchSpy;
}

function requestedUrl(fetchSpy: ReturnType<typeof vi.fn>): URL {
  return new URL(String(fetchSpy.mock.calls[0]?.[0]), location.href);
}

afterEach(() => vi.unstubAllGlobals());

describe("projektSuggestion.ts", () => {
  describe("fetchVorgaengerSuggestionsSharingAnAdresse", () => {
    it("givenNachfolgerProjekt_thenRequestItsVorgaengerVorschlaege", async () => {
      const fetchSpy = stubFetch(200, []);

      await fetchVorgaengerSuggestionsSharingAnAdresse(
        "123e4567-e89b-12d3-a456-426614174001"
      );

      expect(requestedUrl(fetchSpy).pathname).toMatch(
        /\/projekt\/123e4567-e89b-12d3-a456-426614174001\/vorgaenger-vorschlaege$/
      );
    });

    it("givenVorschlaege_thenSuggestThemInTheOrderOfTheBackend", async () => {
      stubFetch(200, [
        {
          id: "123e4567-e89b-12d3-a456-426614174002",
          projektnummer: "2026-0002",
          abrechnungBeginn: "2026-04-01",
          abrechnungEnde: "2026-06-30",
        },
        {
          id: "123e4567-e89b-12d3-a456-426614174001",
          projektnummer: "2026-0001",
          abrechnungBeginn: "2026-01-01",
          abrechnungEnde: "2026-03-31",
        },
      ]);

      const suggestions = await fetchVorgaengerSuggestionsSharingAnAdresse(
        "123e4567-e89b-12d3-a456-426614174003"
      );

      expect(suggestions).toEqual([
        {
          id: "123e4567-e89b-12d3-a456-426614174002",
          projektnummer: "2026-0002",
          title: `2026-0002 (${toDateString(new Date("2026-04-01"))} bis ${toDateString(new Date("2026-06-30"))})`,
          zeitraum: `${toDateString(new Date("2026-04-01"))} bis ${toDateString(new Date("2026-06-30"))}`,
          gemeinsameAdressen: [],
          vorgaengerProjektnummern: [],
        },
        {
          id: "123e4567-e89b-12d3-a456-426614174001",
          projektnummer: "2026-0001",
          title: `2026-0001 (${toDateString(new Date("2026-01-01"))} bis ${toDateString(new Date("2026-03-31"))})`,
          zeitraum: `${toDateString(new Date("2026-01-01"))} bis ${toDateString(new Date("2026-03-31"))}`,
          gemeinsameAdressen: [],
          vorgaengerProjektnummern: [],
        },
      ]);
    });

    it("zeigt nur tatsächlich gemeinsame Adressen und Flurstücke", async () => {
      stubFetch(200, [
        {
          id: "projekt-1",
          projektnummer: "1",
          adressen: [
            { art: "ADRESSE", adresse: "MUSTERSTRASSE", hausnummerVon: "12" },
            { art: "ADRESSE", adresse: "Andere Straße", hausnummerVon: "13" },
            { art: "FLURSTUECK", flurstueck: "123", gemarkung: "MÜNCHEN" },
          ],
          vorgaengerProjekte: [{ projektnummer: "0" }],
        },
      ]);
      const result = await fetchVorgaengerSuggestionsSharingAnAdresse(
        "projekt-2",
        [
          { art: "ADRESSE", adresse: "musterstrasse", hausnummerVon: "12" },
          { art: "FLURSTUECK", flurstueck: "123", gemarkung: "münchen" },
        ]
      );
      expect(result[0]?.gemeinsameAdressen).toEqual([
        "MUSTERSTRASSE 12",
        "Flurstück 123, MÜNCHEN",
      ]);
      expect(result[0]?.vorgaengerProjektnummern).toEqual(["0"]);
    });

    it("givenFailingRequest_thenFailSoTheListCanReportIt", async () => {
      stubFetch(500, {});

      await expect(
        fetchVorgaengerSuggestionsSharingAnAdresse(
          "123e4567-e89b-12d3-a456-426614174003"
        )
      ).rejects.toThrow();
    });
  });
});
