(() => {
  "use strict";
  const one = (selector) => document.querySelector(selector);
  const providers = new Map([
    ["Google", "https://www.google.com/search"],
    ["DuckDuckGo", "https://duckduckgo.com/"],
    ["Bing", "https://www.bing.com/search"],
    ["Brave", "https://search.brave.com/search"],
  ]);
  const engine = one("#engine"),
    size = one("#size"),
    panel = one("dialog");
  const walls = [...document.querySelectorAll('input[name="wallpaper"]')];
  const key = "reddy.start.1";
  const privateStart = globalThis.location?.hash === "#private";
  if (privateStart) {
    document.documentElement.dataset.private = "true";
    one("#privateLabel").hidden = one("#privateNote").hidden = false;
    document.title = "Reddy · Private";
  }
  const connection = one("#connection");
  one("#connect").onclick = () => connection.showModal();
  one("#closeConnect").onclick = () => connection.close();
  let saved = null;
  try {
    if (!privateStart) saved = JSON.parse(localStorage.getItem(key));
  } catch {}
  const badges = ["✦","◆","❧","♥"];
  const badge = one("#badge"), identity = one("#identity");
  let alias = typeof saved?.alias === "string" ? saved.alias.slice(0,18) : "";
  let avatar = Number.isInteger(saved?.avatar) && badges[saved.avatar] ? saved.avatar : 0;
  let draft = avatar;
  function pick(i) {
    draft = i;
    badges.forEach((_,j) => one("#badge"+j).setAttribute("aria-pressed",String(i === j)));
  }
  function renderBadge() {
    badge.textContent = badges[avatar] + (alias ? "  " + alias : "");
    badge.setAttribute("data-avatar",String(avatar));
    badge.setAttribute("aria-label","Personalize this profile" + (alias ? " · "+alias : ""));
    badge.hidden = privateStart;
  }
  if (!privateStart) {
    badge.onclick = () => {
      one("#alias").value = alias;
      pick(avatar);
      identity.showModal();
    };
    badges.forEach((_,i) => { one("#badge"+i).onclick = () => pick(i); });
    one("#dismissIdentity").onclick = () => identity.close();
    one("#clearBadge").onclick = () => { one("#alias").value = ""; pick(0); };
    one("#saveBadge").onclick = () => {
      alias = one("#alias").value.trim().slice(0,18);
      avatar = draft;
      renderBadge();
      identity.close();
      update(true);
    };
  }
  renderBadge();
  if (providers.has(saved?.engine)) engine.value = saved.engine;
  const previous = saved?.wall === "Munnar" ? "Bengal" : saved?.wall;
  const wallpaper = walls.find((el) => el.value === previous);
  if (wallpaper) wallpaper.checked = true;
  let large = saved?.large === true;
  const layout = one("#layout");
  layout.value = ["Center", "Split", "Minimal"].includes(saved?.layout)
    ? saved.layout
    : "Center";
  const accent = one("#accent");
  const safeAccent = (name) =>
    ["Amber", "Rose", "Ocean", "Forest"].includes(name) ? name : "Amber";
  accent.value = safeAccent(saved?.accent);
  const visible = one("#timeVisible"),
    format = one("#format"),
    dim = one("#dim"),
    blur = one("#blur");
  visible.checked = saved?.visible !== false;
  format.checked = saved?.format !== false;
  const limit = (value, max) =>
    Number.isFinite(value) ? Math.min(max, Math.max(0, value)) : 0;
  dim.value = limit(saved?.dim, 55);
  blur.value = limit(saved?.blur, 10);
  const field = one("input[type=search]");
  const form = one("form");
  const hint = one("#hint");
  const shortcuts = new Map([
    ["!g", "Google"],
    ["!d", "DuckDuckGo"],
    ["!b", "Bing"],
    ["!br", "Brave"],
  ]);
  const buttons = [...document.querySelectorAll("#engines button")];
  const picker = one("#picker");
  const options = [...document.querySelectorAll("#picker button")];
  const settings = [
    [layout, [...document.querySelectorAll("#layouts button")]],
    [accent, [...document.querySelectorAll("#accents button")]],
  ];
  function position(list) {
    const bounds = form.getBoundingClientRect();
    list.classList.toggle("up", innerHeight - bounds.bottom < 240 && bounds.top > innerHeight - bounds.bottom);
  }
  function showPicker(open, last = false) {
    picker.hidden = !open;
    engine.setAttribute("aria-expanded", String(open));
    if (open) {
      one("#engines").hidden = true;
      position(picker);
      (last ? options.at(-1) : options.find(b => b.dataset.provider === engine.value) || options[0]).focus();
    }
  }
  engine.onclick = () => showPicker(picker.hidden);
  engine.onkeydown = (event) => {
    if (!["ArrowDown","ArrowUp"].includes(event.key)) return;
    event.preventDefault();
    showPicker(true, event.key === "ArrowUp");
  };
  picker.onkeydown = (event) => {
    const index = options.indexOf(event.target);
    if (event.key === "Escape") {
      showPicker(false);
      engine.focus();
    } else if (["ArrowUp","ArrowDown","Home","End"].includes(event.key)) {
      event.preventDefault();
      const step = event.key === "ArrowDown" ? 1 : -1;
      options[event.key === "Home" ? 0 : event.key === "End" ? options.length - 1 :
        (index + step + options.length) % options.length].focus();
    }
  };
  for (const button of options) {
    button.onclick = () => {
      engine.value = button.dataset.provider;
      showPicker(false);
      engine.onchange();
    };
  }
  for (const [input, group] of settings) {
    for (const button of group) button.onclick = () => {
      input.value = button.value;
      input.onchange();
    };
  }
  const outside = (e) => {
    if (!picker.hidden && !picker.contains(e.target) && !engine.contains(e.target)) showPicker(false);
  };
  document.addEventListener("pointerdown", outside);
  document.addEventListener("focusin", outside);
  function syncChoices(name) {
    one("#initial").textContent = name[0];
    engine.setAttribute("data-provider", name);
    engine.setAttribute("aria-label", "Choose search engine, " + name);
    for (const button of options)
      button.setAttribute("aria-pressed", String(button.dataset.provider === name));
    for (const [input, group] of settings)
      for (const button of group)
        button.setAttribute("aria-pressed", String(input.value === button.value));
  }

  const add = one("#add"), edit = one("#edit");
  const linkName = one("#shortcutName"), linkURL = one("#shortcutURL");
  let editing = -1;
  function safeLink(link) {
    if (typeof link?.name !== "string" || !link.name.trim() || link.name.length > 26 ||
        typeof link.url !== "string" || link.url.length > 2048) return false;
    try {
      const parsed = new URL(link.url);
      return parsed.protocol === "https:" && !parsed.username && !parsed.password;
    } catch { return false; }
  }
  const links = privateStart || !Array.isArray(saved?.links) ? [] :
    saved.links.slice(0,6).filter(safeLink).map(({name,url}) => ({name,url}));
  function editLink(index) {
    editing = index;
    one("#addTitle").textContent = index < 0 ? "Add shortcut" : "Edit shortcut";
    one("#deleteLink").hidden = index < 0;
    one("#linkError").textContent = "";
    linkName.value = links[index]?.name || "";
    linkURL.value = links[index]?.url || "";
    edit.showModal();
    linkName.focus();
  }
  function renderLinks() {
    add.hidden = privateStart || links.length >= 6;
    for (const node of document.querySelectorAll(".customLink")) node.remove();
    links.forEach(({name,url}, i) => {
      const a = document.createElement("a");
      a.className = "customLink";
      a.href = url;
      a.rel = "noreferrer";
      a.title = name + " · Right-click or press F2 to edit";
      const icon = document.createElement("i"), label = document.createElement("span");
      icon.textContent = name.slice(0,1).toUpperCase();
      label.textContent = name;
      a.append(icon, label);
      a.oncontextmenu = (event) => { event.preventDefault(); editLink(i); };
      a.onkeydown = (event) => { if (event.key === "F2") { event.preventDefault(); editLink(i); } };
      add.before(a);
    });
  }
  function commitLinks() {
    edit.close();
    renderLinks();
    update(true);
  }
  add.onclick = () => editLink(-1);
  one("#cancelEdit").onclick = () => edit.close();
  one("#deleteLink").onclick = () => {
    if (editing >= 0) { links.splice(editing, 1); commitLinks(); }
  };
  one("#saveLink").onclick = () => {
    if (privateStart || (editing < 0 && links.length >= 6)) return;
    const link = {name: linkName.value.trim(), url: linkURL.value.trim()};
    if (!safeLink(link)) {
      one("#linkError").textContent = "Use a name and an HTTPS address without credentials.";
      return;
    }
    links[editing < 0 ? links.length : editing] = link;
    commitLinks();
  };
  renderLinks();
  function preview() {
    const raw = field.value.trimStart();
    const key = raw.split(/ +/, 1)[0].toLowerCase();
    const once = shortcuts.get(key);
    const provider =
      once || (providers.has(engine.value) ? engine.value : "DuckDuckGo");
    const query = once ? raw.slice(key.length).trim() : raw.trim();
    form.action = providers.get(provider);
    const choosing =
      raw.startsWith("!") &&
      !raw.includes(" ") &&
      [...shortcuts.keys()].some((k) => k.startsWith(key));
    one("#engines").hidden = !choosing;
    if (choosing) position(one("#engines"));
    for (const button of buttons)
      button.hidden = !button.dataset.key.startsWith(key);
    hint.className = once || choosing ? "once" : "";
    hint.textContent = once
      ? (query ? "Search once with " : "Add search terms for ") + provider
      : choosing
        ? "Choose an engine for this search"
        : "Enter to search with " + provider;
    return { query, choosing };
  }
  for (const button of buttons)
    button.onclick = () => {
      field.value = button.dataset.key + " ";
      preview();
      field.focus();
    };
  field.oninput = preview;
  form.onsubmit = (event) => {
    const { query, choosing } = preview();
    if (!query || choosing) {
      event.preventDefault();
      field.focus();
    }
  };
  form.onformdata = (event) => {
    const { query } = preview();
    event.formData.set("q", query);
  };
  function paint() {
    for (const input of [dim, blur])
      input.style.setProperty("--pct", (100 * input.value / input.max) + "%");
    const root = document.documentElement.style;
    root.setProperty("--light", String(1 - Number(dim.value) / 100));
    root.setProperty("--blur", blur.value + "px");
  }
  function update(save) {
    paint();
    document.documentElement.dataset.accent = safeAccent(accent.value);
    const minimal = layout.value === "Minimal";
    const showClock = visible.checked && !minimal;
    document.documentElement.dataset.layout = layout.value;
    document.documentElement.dataset.clock = showClock ? "on" : "off";
    one("#clock").hidden = one("#date").hidden = !showClock;
    visible.disabled = minimal;
    format.disabled = !showClock;
    clock();
    const wall = walls.find((el) => el.checked)?.value || "Bengal";
    const name = providers.has(engine.value) ? engine.value : "DuckDuckGo";
    document.documentElement.dataset.wall = wall;
    document.body.classList.toggle("large", large);
    syncChoices(name);
    size.setAttribute("aria-pressed", String(large));
    preview();
    one("input[type=search]").placeholder = "Search " + name;
    if (save && !privateStart) {
      try {
        localStorage.setItem(
          key,
          JSON.stringify({
            engine: name,
            alias, avatar,
            links,
            wall,
            large,
            layout: layout.value,
            accent: safeAccent(accent.value),
            visible: visible.checked,
            format: format.checked,
            dim: Number(dim.value),
            blur: Number(blur.value),
          }),
        );
      } catch {
        one("#hint").className = "warning";
        one("#hint").textContent = "Settings apply to this page only";
      }
    }
  }
  dim.oninput = blur.oninput = paint;
  for (const control of [dim, blur, visible, format, accent, layout])
    control.onchange = () => update(true);
  one("#reset").onclick = () => {
    walls[0].checked = true;
    visible.checked = format.checked = true;
    dim.value = blur.value = 0;
    accent.value = "Amber";
    layout.value = "Center";
    large = false;
    update(true);
  };
  engine.onchange = () => {
    update(true);
    one("input[type=search]").focus();
  };
  walls.forEach((el) => (el.onchange = () => update(true)));
  size.onclick = () => {
    large = !large;
    update(true);
  };
  one("#custom").onclick = () => panel.showModal();
  one("#close").onclick = () => panel.close();
  for (const modal of [panel, connection, edit]) modal.onclick = (e) => {
    const r = modal.getBoundingClientRect();
    if (
      e.target === modal &&
      (e.clientX < r.left ||
        e.clientX > r.right ||
        e.clientY < r.top ||
        e.clientY > r.bottom)
    )
      modal.close();
  };
  function clock() {
    const now = new Date();
    one("#clock").textContent = now.toLocaleTimeString([], {
      hour: "2-digit",
      minute: "2-digit",
      hour12: !format.checked,
    });
    one("#date").textContent = now.toLocaleDateString([], {
      weekday: "long",
      month: "long",
      day: "numeric",
    });
  }
  setInterval(clock, 15000);
  update(false);
})();
