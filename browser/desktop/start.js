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
  function update(save) {
    const wall = walls.find((el) => el.checked)?.value || "Munnar";
    const name = providers.has(engine.value) ? engine.value : "DuckDuckGo";
    document.documentElement.dataset.wall = wall;
    document.body.classList.toggle("large", large);
    one("#wall").textContent = wall;
    size.setAttribute("aria-pressed", String(large));
    one("form").action = providers.get(name);
    one("input[type=search]").placeholder = "Search " + name;
    one("#hint").textContent = "Enter to search with " + name;
    if (save) {
      try {
        localStorage.setItem(
          key,
          JSON.stringify({ engine: name, wall, large }),
        );
      } catch {
        one("#hint").textContent = "Settings apply to this page only";
      }
    }
  }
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
      hour12: false,
    });
    one("#date").textContent = now.toLocaleDateString([], {
      weekday: "long",
      month: "long",
      day: "numeric",
    });
  }
  clock();
  setInterval(clock, 15000);
  update(false);
})();
