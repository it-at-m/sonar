import type { ProjektSuggestion } from "@/types/projekt/ProjektSuggestion";

import { flushPromises, mount } from "@vue/test-utils";
import { afterEach, describe, expect, it, vi } from "vitest";

import VorgaengerProjektList from "@/components/projekt/VorgaengerProjektList.vue";
import vuetify from "@/plugins/vuetify";
import { toDateString } from "@/util/formatter";

function response(body: unknown): Response {
  return new Response(JSON.stringify(body), {
    status: 200,
    headers: { "Content-Type": "application/json" },
  });
}

function mountList(disabled = false) {
  return mount(VorgaengerProjektList, {
    props: {
      nachfolgerProjektId: "projekt-3",
      adressen: [
        { art: "ADRESSE", adresse: "Musterstraße", hausnummerVon: "12" },
      ],
      disabled,
    },
    global: { plugins: [vuetify] },
  });
}

afterEach(() => vi.unstubAllGlobals());

describe("VorgaengerProjektList.vue", () => {
  it("zeigt Vorschläge mit Zeitraum und gemeinsamer Adresse und wählt ohne zu speichern", async () => {
    const fetchSpy = vi.fn().mockResolvedValue(
      response([
        {
          id: "projekt-1",
          projektnummer: "2026-0001",
          abrechnungBeginn: "2026-01-01",
          abrechnungEnde: "2026-03-31",
          adressen: [
            { art: "ADRESSE", adresse: "musterstraße", hausnummerVon: "12" },
          ],
        },
      ])
    );
    vi.stubGlobal("fetch", fetchSpy);
    const wrapper = mountList();
    await flushPromises();

    expect(String(fetchSpy.mock.calls[0]?.[0])).toContain(
      "/projekt/projekt-3/vorgaenger-vorschlaege"
    );
    expect(wrapper.text()).toContain("Projekt 2026-0001");
    expect(wrapper.text()).toContain(
      `${toDateString(new Date("2026-01-01"))} bis ${toDateString(new Date("2026-03-31"))}`
    );
    expect(wrapper.text()).toContain("Gemeinsam: musterstraße 12");
    await wrapper.find('input[value="projekt-1"]').setValue();
    expect(wrapper.emitted("update:modelValue")?.[0]?.[0]).toMatchObject({
      id: "projekt-1",
    });
    await wrapper.setProps({
      modelValue: wrapper.emitted(
        "update:modelValue"
      )?.[0]?.[0] as ProjektSuggestion,
    });
    expect(
      wrapper.find<HTMLInputElement>('input[value="projekt-1"]').element.checked
    ).toBe(true);
    expect(
      wrapper
        .find<HTMLInputElement>('input[value="projekt-1"]')
        .element.closest(".v-card")
        ?.classList.contains("v-card--variant-tonal")
    ).toBe(true);
    expect(fetchSpy).toHaveBeenCalledTimes(1);
  });

  it("erlaubt die Auswahl ohne Vorgänger auch ohne Vorschläge", async () => {
    vi.stubGlobal("fetch", vi.fn().mockResolvedValue(response([])));
    const wrapper = mountList();
    await flushPromises();
    expect(wrapper.text()).toContain(
      "Keine passenden Projekte mit gemeinsamer Adresse"
    );
    await wrapper.find('input[value="kein-vorgaenger"]').setValue();
    expect(wrapper.emitted("update:modelValue")?.[0]).toEqual([null]);
  });

  it("zeigt Ladefehler und lässt weiterhin die Entscheidung ohne Vorgänger zu", async () => {
    vi.stubGlobal("fetch", vi.fn().mockRejectedValue(new Error("offline")));
    const wrapper = mountList();
    await flushPromises();
    expect(wrapper.text()).toContain(
      "Die Projekte für die Auswahl konnten nicht geladen werden."
    );
    expect(wrapper.find('input[value="kein-vorgaenger"]').exists()).toBe(true);
  });

  it("deaktiviert alle Auswahlmöglichkeiten während des Speicherns", async () => {
    vi.stubGlobal(
      "fetch",
      vi
        .fn()
        .mockResolvedValue(response([{ id: "projekt-1", projektnummer: "1" }]))
    );
    const wrapper = mountList(true);
    await flushPromises();
    expect(
      wrapper
        .findAll('input[type="radio"]')
        .every((input) => input.attributes("disabled") !== undefined)
    ).toBe(true);
  });

  it("verwirft verspätete Antworten für ein anderes Projekt", async () => {
    const pending: ((value: Response) => void)[] = [];
    vi.stubGlobal(
      "fetch",
      vi.fn(() => new Promise<Response>((resolve) => pending.push(resolve)))
    );
    const wrapper = mountList();
    await flushPromises();
    await wrapper.setProps({ nachfolgerProjektId: "projekt-4" });
    await flushPromises();
    pending[1]?.(response([{ id: "neu", projektnummer: "Neu" }]));
    await flushPromises();
    pending[0]?.(response([{ id: "alt", projektnummer: "Alt" }]));
    await flushPromises();
    expect(wrapper.text()).toContain("Projekt Neu");
    expect(wrapper.text()).not.toContain("Projekt Alt");
  });
});
