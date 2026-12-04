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
    it("givenNachfolgerProjekt_thenRequestOnlyItsVorgaengerVorschlaege", async () => {
      const fetchSpy = stubFetch(200, []);

      await fetchVorgaengerSuggestionsSharingAnAdresse(
        "123e4567-e89b-12d3-a456-426614174001"
      );

      expect(fetchSpy).toHaveBeenCalledTimes(1);
      expect(requestedUrl(fetchSpy).pathname).toMatch(
        /\/projekt\/123e4567-e89b-12d3-a456-426614174001\/vorgaenger-vorschlaege$/
      );
    });

    it("givenVorschlaege_thenSuggestThemInTheOrderOfTheBackend", async () => {
      stubFetch(200, [
        {
          projekt: {
            id: "123e4567-e89b-12d3-a456-426614174002",
            projektnummer: "2026-0002",
            abrechnungBeginn: "2026-04-01",
            abrechnungEnde: "2026-06-30",
          },
          gemeinsameAdressen: [
            { art: "ADRESSE", adresse: "Hauptstraße", hausnummerVon: "7" },
          ],
        },
        {
          projekt: {
            id: "123e4567-e89b-12d3-a456-426614174001",
            projektnummer: "2026-0001",
            abrechnungBeginn: "2026-01-01",
            abrechnungEnde: "2026-03-31",
          },
          gemeinsameAdressen: [
            { art: "ADRESSE", adresse: "Musterstraße", hausnummerVon: "1" },
          ],
        },
      ]);

      const suggestions = await fetchVorgaengerSuggestionsSharingAnAdresse(
        "123e4567-e89b-12d3-a456-426614174003"
      );

      expect(suggestions).toEqual([
        {
          id: "123e4567-e89b-12d3-a456-426614174002",
          projektnummer: "2026-0002",
          abrechnungBeginn: toDateString(new Date("2026-04-01")),
          abrechnungEnde: toDateString(new Date("2026-06-30")),
          gemeinsameAdressen: "Hauptstraße 7",
          vorgaengerProjektnummern: [],
        },
        {
          id: "123e4567-e89b-12d3-a456-426614174001",
          projektnummer: "2026-0001",
          abrechnungBeginn: toDateString(new Date("2026-01-01")),
          abrechnungEnde: toDateString(new Date("2026-03-31")),
          gemeinsameAdressen: "Musterstraße 1",
          vorgaengerProjektnummern: [],
        },
      ]);
    });

    it("givenSeveralGemeinsameAdressen_thenJoinThemWithSemicolons", async () => {
      stubFetch(200, [
        {
          projekt: {
            id: "123e4567-e89b-12d3-a456-426614174001",
            projektnummer: "2026-0001",
            abrechnungBeginn: "2026-01-01",
            abrechnungEnde: "2026-03-31",
          },
          gemeinsameAdressen: [
            { art: "ADRESSE", adresse: "Musterstraße", hausnummerVon: "1" },
            {
              art: "FLURSTUECK",
              flurstueck: "123/4",
              gemarkung: "Moosach",
            },
          ],
        },
      ]);

      const suggestions = await fetchVorgaengerSuggestionsSharingAnAdresse(
        "123e4567-e89b-12d3-a456-426614174003"
      );

      expect(suggestions[0]?.gemeinsameAdressen).toBe(
        "Musterstraße 1; Flurstück 123/4, Moosach"
      );
    });

    it("givenVorschlagWithVorgaengern_thenKeepTheirProjektnummernInChainOrder", async () => {
      stubFetch(200, [
        {
          projekt: {
            id: "123e4567-e89b-12d3-a456-426614174004",
            projektnummer: "2026-0004",
            abrechnungBeginn: "2026-07-01",
            abrechnungEnde: "2026-09-30",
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
          },
          gemeinsameAdressen: [
            { art: "ADRESSE", adresse: "Musterstraße", hausnummerVon: "1" },
          ],
        },
      ]);

      const suggestions = await fetchVorgaengerSuggestionsSharingAnAdresse(
        "123e4567-e89b-12d3-a456-426614174003"
      );

      expect(suggestions[0]?.vorgaengerProjektnummern).toEqual([
        "2026-0001",
        "2026-0002",
      ]);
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
