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
  let saved = null;
  try {
    saved = JSON.parse(localStorage.getItem(key));
  } catch {}
  if (providers.has(saved?.engine)) engine.value = saved.engine;
  const wallpaper = walls.find((el) => el.value === saved?.wall);
  if (wallpaper) wallpaper.checked = true;
  let large = saved?.large === true;
  const layout = one("#layout");
  layout.value = ["Center", "Split", "Minimal"].includes(saved?.layout)
    ? saved.layout
    : "Center";
  const accent = one("#accent");
  const safeAccent = (name) =>
    ["Rose", "Ocean", "Forest"].includes(name) ? name : "Rose";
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
  function paint() {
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
    const wall = walls.find((el) => el.checked)?.value || "Munnar";
    const name = providers.has(engine.value) ? engine.value : "DuckDuckGo";
    document.documentElement.dataset.wall = wall;
    document.body.classList.toggle("large", large);
    one("#wall").textContent = wall;
    size.setAttribute("aria-pressed", String(large));
    one("form").action = providers.get(name);
    one("input[type=search]").placeholder = "Search " + name;
    one("#hint").className = "";
    one("#hint").textContent = "Enter to search with " + name;
    if (save) {
      try {
        localStorage.setItem(
          key,
          JSON.stringify({
            engine: name,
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
    accent.value = "Rose";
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
  panel.onclick = (e) => {
    const r = panel.getBoundingClientRect();
    if (
      e.target === panel &&
      (e.clientX < r.left ||
        e.clientX > r.right ||
        e.clientY < r.top ||
        e.clientY > r.bottom)
    )
      panel.close();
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
