import { mount } from "@vue/test-utils";
import { describe, expect, it } from "vitest";

import ProjektVerknuepfungKette from "@/components/projekt/ProjektVerknuepfungKette.vue";
import vuetify from "@/plugins/vuetify";

describe("ProjektVerknuepfungKette.vue", () => {
  it("zeigt die Reihenfolge mit eindeutiger Rolle für jedes Projekt", () => {
    const wrapper = mount(ProjektVerknuepfungKette, {
      props: {
        linkedProjekte: [
          { projektnummer: "001", current: false },
          { projektnummer: "002", current: true },
          { projektnummer: "003", current: false },
        ],
      },
      global: { plugins: [vuetify] },
    });
    const eintraege = wrapper.findAll("li");
    expect(
      eintraege.map((eintrag) => eintrag.find(".v-list-item-subtitle").text())
    ).toEqual(["Vorgänger", "Dieses Projekt", "Nachfolger"]);
    expect(
      eintraege.map((eintrag) => eintrag.find(".v-list-item-title").text())
    ).toEqual(["Projekt 001", "Projekt 002", "Projekt 003"]);
    expect(eintraege[1]?.classes()).toContain("v-list-item--active");
  });
});
