import { mdiArrowUp, mdiCircleOutline } from "@mdi/js";
import { mount } from "@vue/test-utils";
import { describe, expect, it } from "vitest";

import LinkedProjekteList from "@/components/projekt/LinkedProjekteList.vue";
import vuetify from "@/plugins/vuetify";

describe("LinkedProjekteList.vue", () => {
  it("givenLinkedProjekte_thenListThemNewestFirstWithTheirRole", () => {
    const wrapper = mount(LinkedProjekteList, {
      props: {
        linkedProjekte: [
          { projektnummer: "2026-0001", current: false },
          { projektnummer: "2026-0002", current: true },
          { projektnummer: "2027-0003", current: false },
        ],
      },
      global: { plugins: [vuetify] },
    });

    expect(
      wrapper
        .findAll(".v-list-item")
        .map((item) => [
          item.find(".v-list-item-title").text(),
          item.find(".v-list-item-subtitle").text(),
        ])
    ).toEqual([
      ["Projekt 2027-0003", "Nachfolger"],
      ["Projekt 2026-0002", "Dieses Projekt"],
      ["Projekt 2026-0001", "Vorgänger"],
    ]);
  });

  it("givenLinkedProjekte_thenMarkTheStartOfTheChainWithACircleAndEveryLaterProjektWithAnUpwardArrow", () => {
    const wrapper = mount(LinkedProjekteList, {
      props: {
        linkedProjekte: [
          { projektnummer: "2026-0001", current: false },
          { projektnummer: "2026-0002", current: false },
          { projektnummer: "2027-0003", current: true },
        ],
      },
      global: { plugins: [vuetify] },
    });

    expect(
      wrapper
        .findAllComponents({ name: "VIcon" })
        .map((icon) => icon.props("icon"))
    ).toEqual([mdiArrowUp, mdiArrowUp, mdiCircleOutline]);
  });

  it("givenCurrentProjekt_thenHighlightOnlyIt", () => {
    const wrapper = mount(LinkedProjekteList, {
      props: {
        linkedProjekte: [
          { projektnummer: "2026-0001", current: true },
          { projektnummer: "2026-0002", current: false },
          { projektnummer: "2027-0003", current: false },
        ],
      },
      global: { plugins: [vuetify] },
    });

    expect(
      wrapper
        .findAll(".v-list-item")
        .map((item) => item.classes("v-list-item--active"))
    ).toEqual([false, false, true]);
  });
});
