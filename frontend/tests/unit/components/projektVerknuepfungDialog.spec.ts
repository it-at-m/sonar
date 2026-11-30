import type { ProjektTableRow } from "@/types/projekt/ProjektTableRow";

import { createTestingPinia } from "@pinia/testing";
import { flushPromises, mount } from "@vue/test-utils";
import { afterEach, beforeEach, describe, expect, it, vi } from "vitest";

import ProjektVerknuepfungDialog from "@/components/projekt/ProjektVerknuepfungDialog.vue";
import ProjektVerknuepfungKette from "@/components/projekt/ProjektVerknuepfungKette.vue";
import VorgaengerProjektList from "@/components/projekt/VorgaengerProjektList.vue";
import vuetify from "@/plugins/vuetify";
import { useSnackbarStore } from "@/stores/snackbar";
import { fetchVorgaengerSuggestionsSharingAnAdresse } from "@/util/projekt/projektSuggestion";

vi.mock("@/util/projekt/projektSuggestion", () => ({
  fetchVorgaengerSuggestionsSharingAnAdresse: vi.fn().mockResolvedValue([]),
}));

const projekt: ProjektTableRow = {
  id: "projekt-3",
  projektnummer: "2026-0003",
  abrechnungBeginn: "01.01.2026",
  abrechnungEnde: "31.03.2026",
  anzahlAdressen: 1,
  verknuepfungsstatus: "OFFEN",
  linkedProjekte: [],
};
const vorgaenger = {
  id: "projekt-2",
  projektnummer: "2026-0002",
  title: "2026-0002",
  vorgaengerProjektnummern: ["2026-0001"],
};

function mountDialog(row = projekt) {
  const wrapper = mount(ProjektVerknuepfungDialog, {
    props: {
      modelValue: true,
      projekt: row,
      "onUpdate:modelValue": (value: boolean) =>
        void wrapper.setProps({ modelValue: value }),
    },
    attachTo: document.body,
    global: {
      plugins: [
        vuetify,
        createTestingPinia({ createSpy: vi.fn, stubActions: false }),
      ],
    },
  });
  return wrapper;
}

function button(text: string): HTMLButtonElement {
  const found = [
    ...document.querySelectorAll<HTMLButtonElement>("button"),
  ].find((item) => item.textContent?.trim() === text);
  if (!found) throw new Error(`Button nicht gefunden: ${text}`);
  return found;
}

async function click(text: string) {
  button(text).click();
  await flushPromises();
}

function stubFetch(status = 200) {
  const spy = vi.fn().mockResolvedValue(
    new Response(status === 204 ? null : "{}", {
      status,
      headers: { "Content-Type": "application/json" },
    })
  );
  vi.stubGlobal("fetch", spy);
  return spy;
}

beforeEach(() => {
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

describe("ProjektVerknuepfungDialog.vue", () => {
  it("zeigt die Auswahl nach einem Klick auf einen Vorschlag und verknüpft erst nach Bestätigung", async () => {
    vi.mocked(fetchVorgaengerSuggestionsSharingAnAdresse).mockResolvedValueOnce(
      [vorgaenger]
    );
    const fetchSpy = stubFetch();
    const wrapper = mountDialog();
    await flushPromises();
    const input = wrapper
      .findComponent(VorgaengerProjektList)
      .find('input[value="projekt-2"]');
    await input.setValue();
    await flushPromises();
    const kette = wrapper.findComponent(ProjektVerknuepfungKette);
    expect(kette.findAll("li")[1]?.find(".v-list-item-subtitle").text()).toBe(
      "Vorgänger"
    );
    expect(kette.findAll("li")[1]?.find(".v-list-item-title").text()).toBe(
      "Projekt 2026-0002"
    );
    expect(kette.findAll("li")[2]?.find(".v-list-item-subtitle").text()).toBe(
      "Dieses Projekt"
    );
    expect(kette.findAll("li")[2]?.find(".v-list-item-title").text()).toBe(
      "Projekt 2026-0003"
    );
    expect(fetchSpy).not.toHaveBeenCalled();
    await click("Vorgänger verknüpfen");
    expect(fetchSpy).toHaveBeenCalledTimes(1);
  });

  it("zeigt die gewählte Kette und speichert erst nach Bestätigung", async () => {
    const fetchSpy = stubFetch();
    const wrapper = mountDialog();
    await flushPromises();
    expect(button("Auswahl speichern").disabled).toBe(true);
    wrapper
      .findComponent(VorgaengerProjektList)
      .vm.$emit("update:modelValue", vorgaenger);
    await flushPromises();
    expect(
      wrapper.findComponent(ProjektVerknuepfungKette).props("linkedProjekte")
    ).toEqual([
      { projektnummer: "2026-0001", current: false },
      { projektnummer: "2026-0002", current: false },
      { projektnummer: "2026-0003", current: true },
    ]);
    expect(document.body.textContent).toContain("Dieses Projekt");
    expect(fetchSpy).not.toHaveBeenCalled();
    await click("Vorgänger verknüpfen");
    expect(fetchSpy).toHaveBeenCalledTimes(1);
    const [url, init] = fetchSpy.mock.calls[0] as unknown as [
      string,
      RequestInit,
    ];
    expect(String(url)).toContain("/projekt/projekt-3/vorgaenger");
    expect(init.method).toBe("PUT");
    expect(JSON.parse(String(init.body))).toEqual({
      vorgaengerProjektId: "projekt-2",
    });
    expect(wrapper.emitted("saved")).toHaveLength(1);
  });

  it("speichert die Entscheidung ohne Vorgänger erst nach Bestätigung", async () => {
    const fetchSpy = stubFetch();
    const wrapper = mountDialog();
    await flushPromises();
    wrapper
      .findComponent(VorgaengerProjektList)
      .vm.$emit("update:modelValue", null);
    await flushPromises();
    expect(document.body.textContent).toContain(
      "Projekt 2026-0003 bleibt eigenständig."
    );
    expect(fetchSpy).not.toHaveBeenCalled();
    await click("Ohne Vorgänger speichern");
    expect(String(fetchSpy.mock.calls[0]?.[0])).toContain(
      "/verknuepfung-abgelehnt"
    );
    expect(wrapper.emitted("saved")).toHaveLength(1);
  });

  it("lässt eine bereits abgelehnte Verknüpfung ändern, aber nicht unverändert speichern", async () => {
    stubFetch();
    const wrapper = mountDialog({
      ...projekt,
      verknuepfungsstatus: "ABGELEHNT",
    });
    await flushPromises();
    expect(button("Ohne Vorgänger speichern").disabled).toBe(true);
    wrapper
      .findComponent(VorgaengerProjektList)
      .vm.$emit("update:modelValue", vorgaenger);
    await flushPromises();
    expect(button("Vorgänger verknüpfen").disabled).toBe(false);
  });

  it("zeigt die Kette und löst das letzte Projekt", async () => {
    const fetchSpy = stubFetch(204);
    const wrapper = mountDialog({
      ...projekt,
      verknuepfungsstatus: "VERKNUEPFT",
      linkedProjekte: [
        { projektnummer: "2026-0002", current: false },
        { projektnummer: "2026-0003", current: true },
      ],
    });
    await flushPromises();
    expect(
      wrapper.findComponent(ProjektVerknuepfungKette).props("linkedProjekte")
    ).toEqual([
      { projektnummer: "2026-0002", current: false },
      { projektnummer: "2026-0003", current: true },
    ]);
    await click("Verknüpfung lösen");
    expect(
      (fetchSpy.mock.calls[0] as unknown as [string, RequestInit])[1].method
    ).toBe("DELETE");
    expect(wrapper.emitted("saved")).toHaveLength(1);
  });

  it("bietet bei vorhandenem Nachfolger kein Lösen an", async () => {
    mountDialog({
      ...projekt,
      verknuepfungsstatus: "VERKNUEPFT",
      linkedProjekte: [
        { projektnummer: "2026-0003", current: true },
        { projektnummer: "2026-0004", current: false },
      ],
    });
    await flushPromises();
    expect(document.body.textContent).toContain(
      "Nur das letzte der verknüpften Projekte"
    );
    expect(
      [...document.querySelectorAll("button")].some((item) =>
        item.textContent?.includes("Verknüpfung lösen")
      )
    ).toBe(false);
  });

  it("meldet Konflikte und behält den Dialog geöffnet", async () => {
    stubFetch(409);
    const wrapper = mountDialog();
    await flushPromises();
    wrapper
      .findComponent(VorgaengerProjektList)
      .vm.$emit("update:modelValue", vorgaenger);
    await flushPromises();
    await click("Vorgänger verknüpfen");
    expect(useSnackbarStore().queue[0]?.text).toContain(
      "Verknüpfungen haben sich inzwischen geändert"
    );
    expect(wrapper.props("modelValue")).toBe(true);
    expect(wrapper.emitted("saved")).toBeUndefined();
  });

  it.each([
    [400, "Ein Projekt kann nicht sein eigener Vorgänger sein."],
    [404, "Das Projekt wurde nicht gefunden."],
    [500, "Die Verknüpfung konnte nicht gespeichert werden."],
  ])("meldet Fehler %s beim Speichern", async (status, text) => {
    stubFetch(status);
    const wrapper = mountDialog();
    await flushPromises();
    wrapper
      .findComponent(VorgaengerProjektList)
      .vm.$emit("update:modelValue", vorgaenger);
    await flushPromises();
    await click("Vorgänger verknüpfen");
    expect(useSnackbarStore().queue[0]?.text).toBe(text);
    expect(wrapper.props("modelValue")).toBe(true);
    expect(wrapper.emitted("saved")).toBeUndefined();
  });

  it("verhindert weitere Aktionen, während gespeichert wird", async () => {
    let antwort: (response: Response) => void = () => undefined;
    const fetchSpy = vi.fn(
      () => new Promise<Response>((resolve) => (antwort = resolve))
    );
    vi.stubGlobal("fetch", fetchSpy);
    const wrapper = mountDialog();
    await flushPromises();
    wrapper
      .findComponent(VorgaengerProjektList)
      .vm.$emit("update:modelValue", vorgaenger);
    await flushPromises();
    await click("Vorgänger verknüpfen");
    await click("Vorgänger verknüpfen");
    expect(button("Abbrechen").disabled).toBe(true);
    expect(wrapper.findComponent(VorgaengerProjektList).props("disabled")).toBe(
      true
    );
    expect(fetchSpy).toHaveBeenCalledTimes(1);
    antwort(
      new Response("{}", {
        status: 200,
        headers: { "Content-Type": "application/json" },
      })
    );
    await flushPromises();
    expect(wrapper.emitted("saved")).toHaveLength(1);
  });

  it("setzt die Auswahl beim erneuten Öffnen zurück", async () => {
    const wrapper = mountDialog();
    await flushPromises();
    wrapper
      .findComponent(VorgaengerProjektList)
      .vm.$emit("update:modelValue", vorgaenger);
    await flushPromises();
    await click("Abbrechen");
    await wrapper.setProps({ modelValue: true });
    await flushPromises();
    expect(button("Auswahl speichern").disabled).toBe(true);
    expect(document.body.textContent).not.toContain(
      "So sieht Ihre Auswahl aus"
    );
  });
});
