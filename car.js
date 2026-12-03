// The interactive car screen: a recreation of the app's Home, Browsing and Tab overview screens
// (app/src/main/java/be/capicharge/browser/ on main), drawn at 1920 x 720 design px.
(() => {
  const TILES = ["#FF8A7A", "#E8ECF2", "#6EE7D8", "#7DB8FF", "#FFB38A", "#A99BFF", "#C9D1DC", "#FFC56B"];
  const SITES = {
    "youtube.com": { label: "YouTube", tile: 0 },
    "wikipedia.org": { label: "Wikipedia", tile: 1 },
    "en.wikipedia.org": { label: "Wikipedia", tile: 1 },
    "vrt.be": { label: "VRT MAX", tile: 2 },
    "vtmgo.be": { label: "VTM GO", tile: 3 },
    "telenet.tv": { label: "Telenet TV", tile: 4 },
  };
  const DEFAULT_PINS = [
    { label: "YouTube", url: "https://www.youtube.com" },
    { label: "Wikipedia", url: "https://www.wikipedia.org" },
    { label: "VRT MAX", url: "https://www.vrt.be/vrtmax/" },
    { label: "VTM GO", url: "https://www.vtmgo.be" },
    { label: "Telenet TV", url: "https://www.telenet.tv" },
  ];
  const TITLES = { "https://en.wikipedia.org/wiki/Capybara": "Capybara" };

  const screen = document.getElementById("screen");
  const toastEl = document.getElementById("toast");
  const logo = "assets/capicharge-logo-256.png";

  let nextId = 1;
  const tab = (url) => ({ id: nextId++, hist: [url], at: 0 });
  const state = {
    view: "home",
    editing: false,
    pins: DEFAULT_PINS.map((p) => ({ ...p })),
    tabs: [tab("https://en.wikipedia.org/wiki/Capybara"), tab("https://www.youtube.com"), tab("")],
  };
  state.active = state.tabs[2].id;

  const esc = (s) => s.replace(/[&<>"]/g, (c) => ({ "&": "&amp;", "<": "&lt;", ">": "&gt;", '"': "&quot;" })[c]);
  const host = (url) => { try { return new URL(url).hostname.replace(/^www\./, ""); } catch { return ""; } };
  const path = (url) => { try { const u = new URL(url); return u.pathname === "/" ? "" : u.pathname; } catch { return ""; } };
  const site = (url) => SITES[host(url)] || { label: host(url), tile: 6 };
  const urlOf = (t) => t.hist[t.at];
  const activeTab = () => state.tabs.find((t) => t.id === state.active);
  const label = (t) => (urlOf(t) === "" ? "New tab" : TITLES[urlOf(t)] || site(urlOf(t)).label);
  const isPinned = (url) => state.pins.some((p) => host(p.url) === host(url) && path(p.url) === path(url));
  const icon = (id, cls = "") => `<svg class="${cls}" aria-hidden="true"><use href="#i-${id}"/></svg>`;
  const tile = (url, s, r, text) => {
    const st = site(url);
    const letter = (text || st.label || "?").trim()[0].toUpperCase();
    return `<span class="u-tile" style="--s:${s};--r:${r};background:${TILES[st.tile]}" aria-hidden="true">${esc(letter)}</span>`;
  };
  const count = (n, s) => `<span class="u-count" style="--s:${s}" aria-hidden="true">${n > 99 ? "99+" : n}</span>`;
  const wordmark = `<span class="u-wm">capi<span>charge</span></span>`;
  const logoTile = `<span class="u-logo"><img src="${logo}" alt=""></span>`;

  function home() {
    const pins = state.pins.slice(0, 8).map((p, i) => `
      <button class="pin${state.editing ? " editing" : ""}" data-act="pin" data-i="${i}"
        aria-label="${state.editing ? "Unpin " : "Open "}${esc(p.label)}">
        ${tile(p.url, 60, 19, p.label)}
        <span class="name"><b>${esc(p.label)}</b><small>${esc(host(p.url))}</small></span>
        ${state.editing ? icon("close") : ""}
      </button>`).join("");
    return `<div class="home">
      <div class="home-head">${logoTile}${wordmark}<span class="grow"></span>
        <button class="counter" data-act="tabs" aria-label="Show all ${state.tabs.length} tabs">${count(state.tabs.length, 30)}</button></div>
      <div class="headline">Where to, <span>next?</span></div>
      <button class="search" data-act="type">${icon("search")}Search or enter a website</button>
      <div class="pins-head"><span class="u-label">Pinned</span>
        ${state.pins.length ? `<button class="text-btn" data-act="edit">${state.editing ? "Done" : "Edit pins"}</button>` : ""}</div>
      ${state.pins.length ? `<div class="pins">${pins}</div>`
        : `<p class="empty">No pinned sites yet. Open a page and tap the pin in the address bar.</p>`}
    </div>`;
  }

  function browse() {
    const t = activeTab();
    const url = urlOf(t);
    const st = site(url);
    const fit = 4;
    const i = state.tabs.indexOf(t);
    const start = Math.max(0, Math.min(i - Math.floor(fit / 2), state.tabs.length - fit));
    const chips = state.tabs.slice(start, start + fit).map((x) => `
      <button class="chip${x === t ? " on" : ""}" data-act="select" data-id="${x.id}" aria-label="${esc(label(x))}"${x === t ? ' aria-current="true"' : ""}>
        ${urlOf(x) ? tile(urlOf(x), 38, 12, label(x)) : `<span class="u-tile" style="--s:38;--r:12;background:${TILES[7]}">N</span>`}<span>${esc(label(x))}</span></button>`).join("");
    const title = TITLES[url] || st.label;
    return `<div class="browse">
      <nav class="rail" aria-label="Browser">
        <button class="rail-btn${t.at > 0 ? " filled" : ""}" data-act="back" aria-label="Back"${t.at > 0 ? "" : " disabled"}>${icon("back")}</button>
        <button class="rail-btn" data-act="forward" aria-label="Forward"${t.at < t.hist.length - 1 ? "" : " disabled"}>${icon("forward")}</button>
        <button class="rail-btn" data-act="home" aria-label="Home">${icon("home")}</button>
        <span class="grow"></span>
        <button class="rail-btn tabs" data-act="tabs" aria-label="Show all ${state.tabs.length} tabs">${count(state.tabs.length, 32)}</button>
      </nav>
      <div class="browse-main">
        <div class="topbar">
          <div class="pill">${icon("lock")}
            <button class="addr" data-act="type" aria-label="Edit address"><b>${esc(host(url))}</b><span>${esc(path(url))}</span></button>
            <button class="pin-toggle" data-act="toggle-pin" aria-pressed="${isPinned(url)}" aria-label="${isPinned(url) ? "Unpin page" : "Pin page"}"><i>${icon("pin")}</i></button>
          </div>
          <div class="strip">${chips}</div>
        </div>
        <div class="page">
          <div class="web" style="--tint:${TILES[st.tile]}" aria-hidden="true">
            <div>
              <div class="web-site">${tile(url, 40, 12, st.label)}${esc(host(url))}</div>
              <h4>${esc(title)}</h4>
              <div class="line" style="width:92%"></div><div class="line"></div><div class="line" style="width:84%"></div>
              <div class="line" style="width:96%"></div><div class="line" style="width:60%"></div>
            </div>
            <div><div class="media"></div><div class="line" style="margin-top:calc(22 * var(--u));width:80%"></div><div class="line" style="width:55%"></div></div>
          </div>
          <span class="web-note">The page is a placeholder</span>
        </div>
      </div>
    </div>`;
  }

  function overview() {
    const cards = state.tabs.map((t) => {
      const url = urlOf(t);
      const on = t.id === state.active;
      return `<div class="card${on ? " on" : ""}">
        <button class="card-open" data-act="select" data-id="${t.id}" aria-label="Switch to ${esc(label(t))}"></button>
        <div class="preview" style="${url ? `background:${TILES[site(url).tile]}` : ""}">
          ${url ? tile(url, 72, 22, label(t)) : `<img src="${logo}" alt="">`}</div>
        <div class="card-foot">
          ${url ? tile(url, 48, 15, label(t)) : `<span class="u-tile" style="--s:48;--r:15;background:${TILES[7]}">N</span>`}
          <span class="name"><b>${esc(label(t))}</b>${url ? `<small>${esc(host(url))}</small>` : ""}</span>
          <button class="card-close" data-act="close" data-id="${t.id}" aria-label="Close ${esc(label(t))}"><i>${icon("close")}</i></button>
        </div>
      </div>`;
    }).join("");
    const chips = state.pins.map((p, i) => `<button class="pchip" data-act="pin-new" data-i="${i}" aria-label="Open ${esc(p.label)} in a new tab">${tile(p.url, 44, 14, p.label)}${esc(p.label)}</button>`).join("");
    return `<div class="tabs-view">
      <div class="tabs-head">${logoTile}<h3>Your tabs</h3>
        <button class="outline-btn" data-act="close-all">Close all</button>
        <button class="accent-btn" data-act="new">${icon("plus")}New tab</button></div>
      ${state.pins.length ? `<div class="chips"><span class="u-label">Pinned</span>${chips}</div>` : ""}
      <div class="cards">${cards}</div>
    </div>`;
  }

  function paint() {
    screen.innerHTML = state.view === "home" ? home() : state.view === "browse" ? browse() : overview();
    document.querySelectorAll("[data-go]").forEach((b) => b.setAttribute("aria-pressed", String(b.dataset.go === state.view)));
  }

  function render(animate = true) {
    const reduce = matchMedia("(prefers-reduced-motion: reduce)").matches;
    if (animate && !reduce && document.startViewTransition) {
      screen.style.viewTransitionName = "car-screen";
      document.startViewTransition(paint).finished.finally(() => { screen.style.viewTransitionName = ""; });
    } else paint();
  }

  let toastTimer;
  function toast(text) {
    toastEl.textContent = text;
    toastEl.classList.add("show");
    clearTimeout(toastTimer);
    toastTimer = setTimeout(() => toastEl.classList.remove("show"), 2600);
  }

  function navigate(url) {
    const t = activeTab();
    t.hist = t.hist.slice(0, t.at + 1).concat(url);
    t.at = t.hist.length - 1;
    state.view = "browse";
  }

  function show(view) {
    if (view === "browse" && urlOf(activeTab()) === "") {
      const withPage = [...state.tabs].reverse().find((t) => urlOf(t) !== "");
      if (withPage) state.active = withPage.id; else navigate(state.pins[0]?.url || "https://www.wikipedia.org");
    }
    if (view === "home") {
      const t = activeTab();
      if (urlOf(t) !== "") navigate("");
    }
    state.view = view;
    state.editing = false;
    render();
  }

  const actions = {
    pin(el) {
      const p = state.pins[+el.dataset.i];
      if (state.editing) {
        state.pins.splice(+el.dataset.i, 1);
        if (!state.pins.length) state.editing = false;
      } else navigate(p.url);
      render(!state.editing);
    },
    "pin-new"(el) {
      const t = tab(state.pins[+el.dataset.i].url);
      state.tabs.push(t);
      state.active = t.id;
      state.view = "browse";
      render();
    },
    edit() { state.editing = !state.editing; render(false); },
    type() { toast("Opens the car keyboard. Or type it on your phone."); },
    tabs() { state.view = "tabs"; render(); },
    home() { show("home"); },
    back() {
      const t = activeTab();
      if (t.at > 0) t.at--;
      state.view = urlOf(t) === "" ? "home" : "browse";
      render();
    },
    forward() {
      const t = activeTab();
      if (t.at < t.hist.length - 1) t.at++;
      state.view = urlOf(t) === "" ? "home" : "browse";
      render();
    },
    select(el) {
      state.active = +el.dataset.id;
      state.view = urlOf(activeTab()) === "" ? "home" : "browse";
      render();
    },
    close(el) {
      const id = +el.dataset.id;
      const i = state.tabs.findIndex((t) => t.id === id);
      state.tabs.splice(i, 1);
      if (!state.tabs.length) { state.tabs.push(tab("")); state.view = "home"; }
      if (!state.tabs.some((t) => t.id === state.active)) state.active = state.tabs[Math.min(i, state.tabs.length - 1)].id;
      render(state.view !== "tabs");
    },
    "close-all"() {
      state.tabs = [tab("")];
      state.active = state.tabs[0].id;
      state.view = "home";
      render();
    },
    new() {
      const t = tab("");
      state.tabs.push(t);
      state.active = t.id;
      state.view = "home";
      render();
    },
    "toggle-pin"() {
      const url = urlOf(activeTab());
      if (isPinned(url)) {
        state.pins = state.pins.filter((p) => !(host(p.url) === host(url) && path(p.url) === path(url)));
        toast("Unpinned from Home");
      } else if (state.pins.length >= 8) {
        toast("Home has room for eight pins");
        return;
      } else {
        state.pins.push({ label: TITLES[url] || site(url).label, url });
        toast("Pinned to Home");
      }
      render(false);
    },
  };

  screen.addEventListener("click", (e) => {
    const el = e.target.closest("[data-act]");
    if (el && !el.disabled && actions[el.dataset.act]) actions[el.dataset.act](el);
  });
  document.querySelectorAll("[data-go]").forEach((b) => b.addEventListener("click", () => show(b.dataset.go)));
  // Day / Night switches the whole page, like the car switches the app; the choice is remembered.
  const themeColor = document.querySelector('meta[name="theme-color"]');
  function setMode(mode) {
    if (mode === "night") document.documentElement.dataset.theme = "night";
    else delete document.documentElement.dataset.theme;
    themeColor.content = mode === "night" ? "#0A0C10" : "#F3F5F8";
    document.querySelectorAll("[data-mode]").forEach((x) => x.setAttribute("aria-pressed", String(x.dataset.mode === mode)));
  }
  document.querySelectorAll("[data-mode]").forEach((b) => b.addEventListener("click", () => {
    setMode(b.dataset.mode);
    try { localStorage.setItem("capicharge-mode", b.dataset.mode); } catch {}
  }));
  setMode(document.documentElement.dataset.theme === "night" ? "night" : "day");

  // Copy buttons in the install steps.
  document.querySelectorAll("[data-copy]").forEach((b) => b.addEventListener("click", async () => {
    const span = b.querySelector("span");
    try { await navigator.clipboard.writeText(b.dataset.copy); span.textContent = "Copied"; }
    catch { span.textContent = "Select and copy"; }
    setTimeout(() => (span.textContent = "Copy"), 1800);
  }));

  render(false);
})();
