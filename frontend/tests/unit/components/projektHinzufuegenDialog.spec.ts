import { flushPromises, mount } from "@vue/test-utils";
import { afterEach, beforeEach, describe, expect, it, vi } from "vitest";

import ProjektHinzufuegenDialog from "@/components/projekt/ProjektHinzufuegenDialog.vue";
import vuetify from "@/plugins/vuetify";

const push = vi.fn();

vi.mock("vue-router", () => ({
  useRouter: () => ({ push }),
}));

function mountDialog() {
  return mount(ProjektHinzufuegenDialog, {
    attachTo: document.body,
    global: { plugins: [vuetify] },
  });
}

function isOpen(wrapper: ReturnType<typeof mountDialog>): boolean {
  return wrapper.findComponent({ name: "VDialog" }).props("modelValue");
}

function buttonWithText(text: string): HTMLButtonElement | undefined {
  return [...document.querySelectorAll("button")].find(
    (button) => button.textContent?.trim() === text
  );
}

async function clickButton(text: string): Promise<void> {
  buttonWithText(text)?.click();
  await flushPromises();
}

describe("ProjektHinzufuegenDialog.vue", () => {
  beforeEach(() => {
    push.mockClear();
    vi.stubGlobal(
      "ResizeObserver",
      class {
        observe = vi.fn();
        unobserve = vi.fn();
        disconnect = vi.fn();
      }
    );
    vi.stubGlobal("visualViewport", {
      width: 1024,
      height: 768,
      offsetLeft: 0,
      offsetTop: 0,
      scale: 1,
      addEventListener: vi.fn(),
      removeEventListener: vi.fn(),
    });
  });

  afterEach(() => {
    vi.unstubAllGlobals();
    document.body.innerHTML = "";
  });

  it("givenClickedButton_thenOfferSpakooAndBothUnerlaubteNutzungen", async () => {
    const wrapper = mountDialog();

    await clickButton("Projekt hinzufügen");

    expect(isOpen(wrapper)).toBe(true);
    expect(document.body.textContent).toContain("SpaKoo-Projektnummer");
    expect(buttonWithText("Unerlaubte Nutzung Fläche")).toBeDefined();
    expect(buttonWithText("Unerlaubte Nutzung Überspannung")).toBeDefined();
  });

  it("givenUnerlaubteNutzungFlaeche_thenOpenProjektAnlegenForAFlaeche", async () => {
    mountDialog();
    await clickButton("Projekt hinzufügen");

    await clickButton("Unerlaubte Nutzung Fläche");

    expect(push).toHaveBeenCalledWith("/projekte/flaeche/anlegen");
  });

  it("givenUnerlaubteNutzungUeberspannung_thenOpenProjektAnlegenForAnUeberspannung", async () => {
    mountDialog();
    await clickButton("Projekt hinzufügen");

    await clickButton("Unerlaubte Nutzung Überspannung");

    expect(push).toHaveBeenCalledWith("/projekte/ueberspannung/anlegen");
  });

  it("givenAbbrechen_thenCloseWithoutLeaving", async () => {
    const wrapper = mountDialog();
    await clickButton("Projekt hinzufügen");

    await clickButton("Abbrechen");

    expect(isOpen(wrapper)).toBe(false);
    expect(push).not.toHaveBeenCalled();
  });
});
