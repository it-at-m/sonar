import { afterEach, describe, expect, it, vi } from "vitest";

import { lookupProjektVorlage } from "@/util/spakoo/projektVorlageLookup";

function stubFetch(status: number, body: unknown) {
  const fetchSpy = vi.fn(
    () =>
      new Response(JSON.stringify(body), {
        status,
        headers: { "content-type": "application/json" },
      })
  );
  vi.stubGlobal("fetch", fetchSpy);
  return fetchSpy;
}

afterEach(() => vi.unstubAllGlobals());

describe("projektVorlageLookup.ts", () => {
  describe("lookupProjektVorlage", () => {
    it("givenKnownProjektnummer_thenReturnTheVorlage", async () => {
      stubFetch(200, {
        projektnummer: "2507318MMB0300",
        stadtbezirk: "BEZIRK_17_OBERGIESING_FASANGARTEN",
        abrechnungBeginn: "2026-03-30",
        abrechnungEnde: "2026-09-02",
        adressen: [],
      });

      const result = await lookupProjektVorlage("2507318MMB0300");

      expect(result.data?.projektnummer).toBe("2507318MMB0300");
      expect(result.data?.abrechnungBeginn).toEqual(new Date("2026-03-30"));
      expect(result.errorMessage).toBe("");
    });

    it("givenProjektnummer_thenRequestThatProjektnummer", async () => {
      const fetchSpy = stubFetch(200, { projektnummer: "2507318MMB0300" });

      await lookupProjektVorlage("2507318MMB0300");

      expect(String(fetchSpy.mock.calls[0]?.[0])).toContain(
        "/spakoo/projekt/2507318MMB0300"
      );
    });

    it("givenUnknownProjektnummer_thenReportNotFound", async () => {
      stubFetch(404, {});

      const result = await lookupProjektVorlage("0000000XXX0000");

      expect(result.data).toBeNull();
      expect(result.errorMessage).toBe(
        "Zu dieser Projektnummer gibt es in SpaKoo kein Projekt."
      );
    });

    it("givenStadtbezirkOutsideThoseOfTheUser_thenReportForbidden", async () => {
      stubFetch(403, {});

      const result = await lookupProjektVorlage("2507318MMB0300");

      expect(result.data).toBeNull();
      expect(result.errorMessage).toBe(
        "Sie sind für den Stadtbezirk dieses Projekts nicht zuständig."
      );
    });

    it("givenUnreachableSpakoo_thenReportFailure", async () => {
      stubFetch(502, {});

      const result = await lookupProjektVorlage("2507318MMB0300");

      expect(result.data).toBeNull();
      expect(result.errorMessage).toBe(
        "Die Projektdaten aus SpaKoo konnten nicht abgerufen werden."
      );
    });

    it("givenTooShortProjektnummer_thenReportItWithoutAskingSpakoo", async () => {
      const fetchSpy = stubFetch(200, { projektnummer: "2507318MMB030" });

      const result = await lookupProjektVorlage("2507318MMB030");

      expect(fetchSpy).not.toHaveBeenCalled();
      expect(result.data).toBeNull();
      expect(result.errorMessage).toBe(
        "Die SpaKoo-Projektnummer muss 14 Zeichen lang sein."
      );
    });

    it("givenTooLongProjektnummer_thenReportItWithoutAskingSpakoo", async () => {
      const fetchSpy = stubFetch(200, { projektnummer: "2507318MMB03000" });

      const result = await lookupProjektVorlage("2507318MMB03000");

      expect(fetchSpy).not.toHaveBeenCalled();
      expect(result.errorMessage).toBe(
        "Die SpaKoo-Projektnummer muss 14 Zeichen lang sein."
      );
    });
  });
});
