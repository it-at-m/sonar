import { flushPromises, mount } from "@vue/test-utils";
import { afterEach, beforeEach, describe, expect, it, vi } from "vitest";

import SpakooProjektUebernahme from "@/components/projekt/SpakooProjektUebernahme.vue";
import vuetify from "@/plugins/vuetify";

const push = vi.fn();

vi.mock("vue-router", () => ({
  useRouter: () => ({ push }),
}));

function mountUebernahme() {
  return mount(SpakooProjektUebernahme, {
    props: { active: true },
    global: { plugins: [vuetify] },
  });
}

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

async function sendProjektnummer(
  wrapper: ReturnType<typeof mountUebernahme>,
  projektnummer: string
): Promise<void> {
  await wrapper.find("input").setValue(projektnummer);
  await wrapper.findComponent({ name: "VBtn" }).trigger("click");
  await flushPromises();
}

describe("SpakooProjektUebernahme.vue", () => {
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
  });

  afterEach(() => {
    vi.unstubAllGlobals();
    document.body.innerHTML = "";
  });

  it("givenKnownProjektnummer_thenOpenProjektAnlegenWithIt", async () => {
    stubFetch(200, { projektnummer: "2507318MMB0300", adressen: [] });
    const wrapper = mountUebernahme();

    await sendProjektnummer(wrapper, " 2507318MMB0300 ");

    expect(push).toHaveBeenCalledWith(
      "/projekte/spakoo/2507318MMB0300/anlegen"
    );
    expect(
      wrapper.findComponent({ name: "VTextField" }).props("errorMessages")
    ).toBe("");
  });

  it("givenUnknownProjektnummer_thenShowTheMessageAtTheFieldAndStay", async () => {
    stubFetch(404, {});
    const wrapper = mountUebernahme();

    await sendProjektnummer(wrapper, "0000000XXX0000");

    expect(push).not.toHaveBeenCalled();
    expect(wrapper.find(".v-messages").text()).toBe(
      "Zu dieser Projektnummer gibt es in SpaKoo kein Projekt."
    );
  });

  it("givenChangedProjektnummerAfterAnError_thenClearTheMessage", async () => {
    stubFetch(404, {});
    const wrapper = mountUebernahme();
    await sendProjektnummer(wrapper, "0000000XXX0000");

    await wrapper.find("input").setValue("2507318MMB0300");

    expect(wrapper.text()).not.toContain(
      "Zu dieser Projektnummer gibt es in SpaKoo kein Projekt."
    );
  });

  it("givenDeactivatedWhileLookupPending_thenStayAndStopLoading", async () => {
    let respond!: (response: Response) => void;
    vi.stubGlobal(
      "fetch",
      vi.fn(
        () =>
          new Promise<Response>((resolve) => {
            respond = resolve;
          })
      )
    );
    const wrapper = mountUebernahme();
    await sendProjektnummer(wrapper, "2507318MMB0300");

    await wrapper.setProps({ active: false });
    respond(
      new Response(
        JSON.stringify({ projektnummer: "2507318MMB0300", adressen: [] }),
        { status: 200, headers: { "content-type": "application/json" } }
      )
    );
    await flushPromises();

    expect(push).not.toHaveBeenCalled();
    expect(wrapper.findComponent({ name: "VBtn" }).props("loading")).toBe(
      false
    );
  });

  it("givenUnmountedWhileLookupPending_thenStay", async () => {
    let respond!: (response: Response) => void;
    vi.stubGlobal(
      "fetch",
      vi.fn(
        () =>
          new Promise<Response>((resolve) => {
            respond = resolve;
          })
      )
    );
    const wrapper = mountUebernahme();
    await sendProjektnummer(wrapper, "2507318MMB0300");

    wrapper.unmount();
    respond(
      new Response(
        JSON.stringify({ projektnummer: "2507318MMB0300", adressen: [] }),
        { status: 200, headers: { "content-type": "application/json" } }
      )
    );
    await flushPromises();

    expect(push).not.toHaveBeenCalled();
  });

  it("givenBlankProjektnummer_thenIgnoreIt", async () => {
    stubFetch(200, {});
    const wrapper = mountUebernahme();

    await sendProjektnummer(wrapper, "  ");

    expect(push).not.toHaveBeenCalled();
    expect(
      wrapper.findComponent({ name: "VTextField" }).props("errorMessages")
    ).toBe("");
  });
});
