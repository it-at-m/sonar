import type { ProjektTableRow } from "@/types/projekt/ProjektTableRow";
import type { DOMWrapper } from "@vue/test-utils";

import { enableAutoUnmount, mount } from "@vue/test-utils";
import { afterEach, describe, expect, it } from "vitest";

import ProjektTable from "@/components/projekt/ProjektTable.vue";
import vuetify from "@/plugins/vuetify";

function mountTable(rows: ProjektTableRow[]) {
  return mount(ProjektTable, {
    props: {
      page: 1,
      itemsPerPage: 10,
      sortBy: [{ key: "projektnummer", order: "desc" as const }],
      rows,
      totalProjekte: rows.length,
      loading: false,
      filtered: false,
    },
    global: { plugins: [vuetify] },
  });
}

function tooltipOf(button: DOMWrapper<Element>): HTMLElement | null {
  return document.getElementById(button.attributes("aria-describedby") ?? "");
}

enableAutoUnmount(afterEach);

describe("ProjektTable.vue", () => {
  describe("Verknuepfung", () => {
    it("givenClickedVerknuepfungButton_thenEmitVerknuepfenWithItsRow", async () => {
      const row: ProjektTableRow = {
        id: "123e4567-e89b-12d3-a456-426614174003",
        projektnummer: "2027-0003",
        abrechnungBeginn: "01.01.2027",
        abrechnungEnde: "31.03.2027",
        anzahlAdressen: 1,
        verknuepfungsstatus: "OFFEN",
        linkedProjekte: [],
      };
      const wrapper = mountTable([row]);

      await wrapper
        .find('[aria-label="Verknüpfung von Projekt 2027-0003 bearbeiten"]')
        .trigger("click");

      expect(wrapper.emitted("verknuepfen")).toEqual([[row]]);
    });

    it("givenLinkedProjekt_thenShowTheLinkedProjekteInTheTooltipWithTheProjektInBold", () => {
      const wrapper = mountTable([
        {
          id: "123e4567-e89b-12d3-a456-426614174003",
          projektnummer: "2026-0003",
          abrechnungBeginn: "01.01.2026",
          abrechnungEnde: "31.03.2026",
          anzahlAdressen: 1,
          verknuepfungsstatus: "VERKNUEPFT",
          linkedProjekte: [
            { projektnummer: "2026-0001", current: false },
            { projektnummer: "2026-0002", current: false },
            { projektnummer: "2026-0003", current: true },
            { projektnummer: "2026-0004", current: false },
          ],
        },
      ]);

      const button = wrapper.find(
        '[aria-label="Verknüpfung von Projekt 2026-0003 bearbeiten"]'
      );
      const tooltip = tooltipOf(button);

      expect(tooltip?.textContent?.trim()).toBe(
        "Verknüpfungen: 2026-0001 → 2026-0002 → 2026-0003 → 2026-0004"
      );
      expect(tooltip?.querySelector("strong")?.textContent).toBe("2026-0003");
      expect(
        wrapper
          .find(
            '[role="status"][aria-label="Verknüpfung möglich, noch nicht entschieden"]'
          )
          .isVisible()
      ).toBe(false);
    });

    it("givenAbgelehnteVerknuepfung_thenSaySoInTheTooltip", () => {
      const wrapper = mountTable([
        {
          id: "123e4567-e89b-12d3-a456-426614174003",
          projektnummer: "2027-0003",
          abrechnungBeginn: "01.01.2027",
          abrechnungEnde: "31.03.2027",
          anzahlAdressen: 1,
          verknuepfungsstatus: "ABGELEHNT",
          linkedProjekte: [],
        },
      ]);

      const button = wrapper.find(
        '[aria-label="Verknüpfung von Projekt 2027-0003 bearbeiten"]'
      );

      expect(tooltipOf(button)?.textContent?.trim()).toBe(
        "Verknüpfung abgelehnt"
      );
      expect(
        wrapper
          .find(
            '[role="status"][aria-label="Verknüpfung möglich, noch nicht entschieden"]'
          )
          .isVisible()
      ).toBe(false);
    });

    it("givenPossibleVerknuepfungWithoutDecision_thenMarkTheButtonAndSaySoInTheTooltip", () => {
      const wrapper = mountTable([
        {
          id: "123e4567-e89b-12d3-a456-426614174003",
          projektnummer: "2027-0003",
          abrechnungBeginn: "01.01.2027",
          abrechnungEnde: "31.03.2027",
          anzahlAdressen: 1,
          verknuepfungsstatus: "OFFEN",
          linkedProjekte: [],
        },
      ]);

      const button = wrapper.find(
        '[aria-label="Verknüpfung von Projekt 2027-0003 bearbeiten"]'
      );

      const mark = wrapper.find(
        '[role="status"][aria-label="Verknüpfung möglich, noch nicht entschieden"]'
      );
      expect(mark.isVisible()).toBe(true);
      expect(mark.text()).toBe("!");
      expect(tooltipOf(button)?.textContent?.trim()).toBe(
        "Verknüpfung möglich, noch nicht entschieden"
      );
    });

    it("givenNoPossibleVerknuepfung_thenShowNoButton", () => {
      const wrapper = mountTable([
        {
          id: "123e4567-e89b-12d3-a456-426614174003",
          projektnummer: "2027-0003",
          abrechnungBeginn: "01.01.2027",
          abrechnungEnde: "31.03.2027",
          anzahlAdressen: 1,
          verknuepfungsstatus: "NICHT_MOEGLICH",
          linkedProjekte: [],
        },
      ]);

      expect(
        wrapper
          .find('[aria-label="Verknüpfung von Projekt 2027-0003 bearbeiten"]')
          .exists()
      ).toBe(false);
    });
  });

  describe("Art", () => {
    it("givenProjektArt_thenShowItInAColumnThatCannotBeSorted", () => {
      const wrapper = mountTable([
        {
          id: "123e4567-e89b-12d3-a456-426614174003",
          projektnummer: "2027-0003",
          projektArt: "Überspannung",
          stadtbezirk: "06 Sendling",
          abrechnungBeginn: "01.01.2027",
          abrechnungEnde: "31.03.2027",
          anzahlAdressen: 1,
          verknuepfungsstatus: "NICHT_MOEGLICH",
          linkedProjekte: [],
        },
      ]);

      const header = wrapper.findAll("th").find((th) => th.text() === "Art");

      expect(header?.classes()).not.toContain("v-data-table__th--sortable");
      expect(wrapper.find("tbody").text()).toContain("Überspannung");
    });
  });
});
