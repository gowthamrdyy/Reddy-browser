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
  const previous = saved?.wall;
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
  const eco = one("#eco");
  eco.checked = saved?.eco === true;
  let warmed, warmTimer;
  function dropWarm() {
    if (warmTimer !== undefined) clearTimeout(warmTimer);
    warmTimer = warmed = undefined;
  }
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
  const safeIcon = icon => typeof icon === "string" && icon.length <= 18000 &&
    /^data:image\/png;base64,[A-Za-z0-9+/]+=*$/.test(icon) ? icon : "";
  let draftIcon = "", iconSerial = 0;
  const links = privateStart || !Array.isArray(saved?.links) ? [] :
    saved.links.slice(0,6).filter(safeLink).map(({name,url,icon}) => ({name,url,...(safeIcon(icon) ? {icon} : {})}));
  function editLink(index) {
    editing = index;
    iconSerial++;
    draftIcon = safeIcon(links[index]?.icon);
    one("#iconFile").value = "";
    one("#saveLink").disabled = false;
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
    links.forEach(({name,url,icon:art}, i) => {
      const a = document.createElement("a");
      a.className = "customLink";
      a.href = url;
      a.rel = "noreferrer";
      a.title = name + " · Right-click or press F2 to edit";
      const icon = document.createElement("i"), label = document.createElement("span");
      icon.textContent = name.slice(0,1).toUpperCase();
      if (safeIcon(art)) {
        const img = document.createElement("img");
        img.alt = "";
        img.src = art;
        icon.replaceChildren(img);
      }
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
    if (draftIcon) link.icon = draftIcon;
    links[editing < 0 ? links.length : editing] = link;
    commitLinks();
  };
  one("#clearIcon").onclick = () => {
    draftIcon = ""; iconSerial++;
    one("#iconFile").value = "";
    one("#saveLink").disabled = false;
  };
  one("#iconFile").onchange = async e => {
    const f = e.target.files[0];
    if (!f) return;
    const revision = ++iconSerial;
    one("#saveLink").disabled = true;
    try {
      if (f.size > 2000000 || !["image/png","image/jpeg","image/webp","image/x-icon","image/vnd.microsoft.icon"].includes(f.type)) throw Error();
      const image = await createImageBitmap(f,{resizeWidth:48,resizeHeight:48});
      const canvas = document.createElement("canvas");
      canvas.width = canvas.height = 48;
      canvas.getContext("2d").drawImage(image,0,0);
      image.close();
      if (revision === iconSerial) {
        draftIcon = safeIcon(canvas.toDataURL());
        one("#linkError").textContent = draftIcon ? "Icon ready" : "Try a smaller icon";
      }
    } catch {
      if (revision === iconSerial) one("#linkError").textContent = "Choose a small PNG, JPEG, WebP or ICO file.";
    } finally { if (revision === iconSerial) one("#saveLink").disabled = false; }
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
  const finishes = ["Glass","Light","Dark","AMOLED"];
  const colors = {Amber:"#ffb17a",Rose:"#ffacc2",Ocean:"#97d9ff",Forest:"#9de1bb"};
  const validColor = hex => typeof hex==="string" && /^#[a-f0-9]{6}$/i.test(hex);
  let finish = finishes.includes(saved?.finish) ? saved.finish : "Glass";
  let customColor = validColor(saved?.customColor) ? saved.customColor : "";
  let follow = saved?.follow !== false, photoColor = "";
  const tools = ["connect","study","badge","size"];
  const toolOrder = Array.isArray(saved?.toolOrder) ?
    [...new Set([...saved.toolOrder.filter(x=>tools.includes(x)), ...tools])] : [...tools];
  function styleChrome() {
    const el = document.documentElement;
    const color = (follow && photoColor) || customColor || colors[safeAccent(accent.value)];
    el.dataset.finish = finish;
    el.style.setProperty("--accent",color);
    const [r,g,b] = color.slice(1).match(/../g).map(c=>parseInt(c,16)/255)
      .map(c=>c<=.04045 ? c/12.92 : ((c+.055)/1.055)**2.4);
    el.style.setProperty("--ink",r*.2126+g*.7152+b*.0722 > .179 ? "#080808" : "#ffffff");
    one("#customColor").value = color;
    one("#follow").checked = follow;
    for (const button of document.querySelectorAll("#finish button"))
      button.setAttribute("aria-pressed",String(button.textContent===finish));
    tools.forEach(id=>one("#"+id).style.setProperty("order",String(toolOrder.indexOf(id))));
    const bar=one(".tools");
    if (bar.children && toolOrder.some((id,i)=>bar.children[i]?.id!==id)) {
      for (const id of toolOrder) bar.append(one("#"+id));
    }
    if (!privateStart && globalThis.location?.protocol==="file:" && globalThis.location.pathname?.endsWith("/ReddyStart.html")) {
      const title = "New tab · "+finish+" "+color;
      if (document.title!==title) document.title=title;
    }
  }
  function update(save) {
    styleChrome();
    paint();
    document.documentElement.dataset.accent = safeAccent(accent.value);
    const minimal = layout.value === "Minimal";
    const showClock = visible.checked && !minimal;
    document.documentElement.dataset.layout = layout.value;
    document.documentElement.dataset.clock = showClock ? "on" : "off";
    one("#clock").hidden = one("#date").hidden = !showClock;
    visible.disabled = minimal;
    document.documentElement.dataset.eco = String(eco.checked);
    if (eco.checked) dropWarm();
    format.disabled = !showClock;
    clock();
    const wall = walls.find((el) => el.checked)?.value || "Dusk";
    const name = providers.has(engine.value) ? engine.value : "DuckDuckGo";
    document.documentElement.dataset.wall = document.documentElement.dataset.photo ? "Photo" : wall;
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
            alias, avatar, finish, customColor, follow, toolOrder,
            links,
            wall,
            large,
            layout: layout.value,
            accent: safeAccent(accent.value),
            eco: eco.checked,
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
  for (const control of [dim, blur, visible, format, accent, layout, eco])
    control.onchange = () => update(true);
  one("#reset").onclick = () => {
    finish = "Glass"; follow = true; customColor = "";
    toolOrder.splice(0,4,...tools);
    one("#sortTools").hidden = true;
    walls[1].checked = true;
    eco.checked = false;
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
  let clockTimer;
  function clock() {
    if (clockTimer !== undefined) clearTimeout(clockTimer);
    clockTimer = undefined;
    if (document.hidden || one("#clock").hidden) return;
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
    clockTimer = setTimeout(clock,60000 - now.getTime()%60000 + 20);
  }
  document.addEventListener("visibilitychange", clock);
  update(false);
  for (const btn of document.querySelectorAll("#finish button"))
    btn.onclick = () => { finish = btn.textContent; update(true); };
  one("#customColor").onchange = e => {
    if (!validColor(e.target.value)) return;
    follow = false; customColor = e.target.value; update(true);
  };
  one("#follow").onchange = e => { follow=e.target.checked; update(true); };
  for (const button of settings[1][1]) button.onclick = () => {
    follow=false; customColor=""; accent.value=button.value; update(true);
  };
  const orderPanel=one("#sortTools");
  function reorder(from,to) {
    if (from<0 || to<0 || from>=tools.length || to>=tools.length) return;
    toolOrder.splice(to,0,toolOrder.splice(from,1)[0]);
    update(true);
    renderOrder();
  }
  function renderOrder() {
    orderPanel.replaceChildren();
    const labels = {connect:"Protection",study:"Study",badge:"Profile",size:"Text size"};
    for (const [i,id] of toolOrder.entries()) {
      const row=document.createElement("div"),label=document.createElement("span");
      row.draggable=true;
      label.textContent="⠿   "+labels[id];
      row.append(label);
      row.ondragstart=e=>e.dataTransfer.setData("application/x-reddy-tool",id);
      row.ondragover=e=>e.preventDefault();
      row.ondrop=e=>{e.preventDefault();reorder(toolOrder.indexOf(e.dataTransfer.getData("application/x-reddy-tool")),i);};
      for(const delta of [-1,1]){
        const b=document.createElement("button");
        b.textContent=delta<0?"↑":"↓";
        b.setAttribute("aria-label","Move "+labels[id]+(delta<0?" earlier":" later"));
        b.disabled=i+delta<0||i+delta>=tools.length;
        b.onclick=()=>reorder(i,i+delta);
        row.append(b);
      }
      orderPanel.append(row);
    }
  }
  one("#arrange").onclick=()=>{orderPanel.hidden=!orderPanel.hidden;renderOrder();};
  one("#filterSettings").oninput=e=>{
    const term=e.target.value.trim().toLowerCase();
    orderPanel.hidden=true;
    for(const row of document.querySelectorAll('dialog[aria-labelledby="title"] > .line,#looks > .line,.choices,#studio')){
      if(privateStart && (row.id==="studio" || row.id==="toolRow")) continue;
      const words=row.textContent+(row.classList.contains("choices")?" wallpaper background":"")+
        (row.id==="studio"?" wallpaper gallery photos backup":"");
      row.hidden=!!term&&!words.toLowerCase().includes(term);
    }
  };
  if (privateStart) {one("#toolRow").hidden=true;return;}
  const welcome=one("#welcome");
  let provider=engine.value;
  function pickEngine(name) {
    provider=name;
    for(const b of document.querySelectorAll("#firstEngine button"))
      b.setAttribute("aria-pressed",String(b.textContent===name));
  }
  for(const b of document.querySelectorAll("#firstEngine button")) b.onclick=()=>pickEngine(b.textContent);
  function finishSetup(customize) {
    engine.value=provider;
    alias=one("#firstName").value.trim().slice(0,18);
    renderBadge();
    update(true);
    welcome.close();
    if(customize)panel.showModal();else field.focus();
  }
  one("#skipSetup").onclick=()=>{update(true);welcome.close();field.focus();};
  welcome.oncancel=()=>update(true);
  one("#finishSetup").onclick=()=>finishSetup(false);
  one("#pickPhoto").onclick=()=>finishSetup(true);
  if (!saved && typeof welcome.showModal==="function" && !globalThis.location?.hash) {
    pickEngine(provider);
    welcome.showModal();
  }
  if (!globalThis.indexedDB && !globalThis.Image) return;
  const root = document.documentElement;
  const status = one("#galleryStatus"), gallery = one("#gallery");
  const photoKey = key + ".photo";
  // Match the most prominent chromatic regions of each offline wallpaper.
  const themes = {
    Alpine:["ff9956","serif"], Summit:["ff9a92","serif"], Ember:["add984","modern"],
    Devotion:["c3dc68","serif"], Lotus:["ffc17a","serif"], Canopy:["ffbf54","modern"],
    Celestial:["ffac84","serif"], Fawn:["95b3ff","serif"], Meadow:["ff88b1","serif"],
    Moonlight:["f9ce70","round"], Assemble:["f2d27e","modern"], Eclipse:["eab681","mono"],
    Guardian:["ffa65b","serif"], Lantern:["64dfd5","serif"], Rosarium:["ed9761","serif"],
    Nebula:["5ac8ec","mono"], Thunder:["ff893c","modern"], Stargaze:["82bfff","round"],
    Tulips:["ff797f","round"], Zenith:["b7caff","serif"], Zephyr:["7bead2","modern"],
    Zinnia:["ffb782","round"]
  };
  // Group saturated pixels by hue so a neutral sky or a dark border cannot
  // wash the whole accent grey. Use a restrained silver for monochrome shots.
  function photoAccent(pixels) {
    const bins = new Float64Array(24);
    for(let i=0;i<pixels.length;i+=4){
      const r=pixels[i],g=pixels[i+1],b=pixels[i+2],v=Math.max(r,g,b);
      const c=v-Math.min(r,g,b);
      if(pixels[i+3]<128 || v<40 || c<18) continue;
      const hue=v===r?(g-b)/c:v===g?2+(b-r)/c:4+(r-g)/c;
      bins[(Math.round(hue*4)+24)%24]+=Math.sqrt(v)*c;
    }
    const peak=Math.max(...bins);
    if (!peak) return "bcc7d3";
    const h=bins.indexOf(peak)/4;
    return [2,0,4].map(k=>{
      const x=(h+k)%6;
      return Math.round(104+135*Math.max(0,Math.min(x,4-x,1))).toString(16);
    }).join("");
  }
  const faces = {serif:'Georgia,serif',modern:'Inter,system-ui,sans-serif',
    round:'ui-rounded,"Avenir Next",system-ui',mono:'ui-monospace,monospace'};
  const pack = (/*pack*/[]).map(slug=>({id:"bundle-"+slug, bundled:true,
    name:slug[0].toUpperCase()+slug.slice(1), thumb:"themes/thumbs/"+slug+".webp",
    path:"themes/"+slug+".webp", palette:["a0ebe1","modern"]}));
  let active = "", url = "", serial = 0;
  function clearPhoto() {
    serial++;
    if (url.startsWith("blob:")) URL.revokeObjectURL(url);
    active = url = "";
    delete root.dataset.photo;
    for (const prop of ["--photo","--veil","--face","--shade"]) root.style.removeProperty(prop);
    photoColor = "";
    styleChrome();
    one("#forget").hidden = true;
    for (const button of gallery.children) button.setAttribute("aria-pressed","false");
    try { localStorage.removeItem(photoKey); } catch {}
  }
  for (const wall of walls) wall.addEventListener("click",clearPhoto);
  one("#reset").addEventListener("click",clearPhoto);

  const database = new Promise((resolve,reject)=>{
    const req = indexedDB.open("reddy.wallpapers",1);
    req.onupgradeneeded = () => {
      req.result.createObjectStore("thumbs");
      req.result.createObjectStore("photos");
    };
    req.onerror = () => reject(req.error);
    req.onsuccess = () => resolve(req.result);
  });
  async function read(store,id) {
    const db = await database;
    return new Promise((resolve,reject)=>{
      const table = db.transaction(store).objectStore(store);
      const req = id ? table.get(id) : table.getAll();
      req.onsuccess = () => resolve(req.result);
      req.onerror = () => reject(req.error);
    });
  }
  async function write(id,meta,file) {
    const db = await database;
    await new Promise((resolve,reject)=>{
      const tx = db.transaction(["thumbs","photos"],"readwrite");
      tx.oncomplete = resolve;
      tx.onabort = () => reject(tx.error);
      for (const [name,data] of [["thumbs",meta],["photos",file]]) {
        const table = tx.objectStore(name);
        if (data) table.put(data,id); else table.delete(id);
      }
    });
  }
  // Only local bundled images qualify. Wait for intent and retain one decode.
  function warm(meta) {
    dropWarm();
    if (!meta.bundled || active === meta.id || eco.checked || document.hidden) return;
    warmTimer = setTimeout(() => {
      const img = new Image();
      img.decoding = "async";
      img.src = meta.path;
      warmed = {id:meta.id,img};
      img.decode().catch(()=>{ if (warmed?.img === img) dropWarm(); });
      warmTimer = setTimeout(dropWarm,4000);
    },160);
  }
  document.addEventListener("visibilitychange",()=>{ if(document.hidden) dropWarm(); });
  panel.addEventListener?.("close",dropWarm);
  async function select(meta) {
    const request = ++serial;
    if (active === meta.id && url) return;
    const file = meta.bundled ? meta.path : await read("photos",meta.id);
    if (!file || request !== serial) return;
    const next = meta.bundled ? file : URL.createObjectURL(file);
    const img = warmed?.id === meta.id ? warmed.img : new Image();
    dropWarm();
    if (!img.src) img.src = next;
    try { await img.decode(); } catch { URL.revokeObjectURL(next); return; }
    if (request !== serial) { URL.revokeObjectURL(next); return; }
    if (url.startsWith("blob:")) URL.revokeObjectURL(url);
    url = next;
    active = meta.id;
    root.dataset.photo = "true";
    const [color,font] = meta.bundled && Object.hasOwn(themes,meta.name) ? themes[meta.name] : meta.palette;
    root.style.setProperty("--photo",'url("'+url+'")');
    root.style.setProperty("--face",faces[font]);
    photoColor="#"+color;
    if (!meta.bundled) {
      // Also recolour photos imported before hue sampling was introduced.
      const sample=document.createElement("canvas");
      sample.width=96; sample.height=54;
      const ctx=sample.getContext("2d");
      if(ctx){
        ctx.drawImage(img,0,0,96,54);
        photoColor="#"+photoAccent(ctx.getImageData(0,0,96,54).data);
      }
    }
    styleChrome();
    root.style.setProperty("--veil","color-mix(in srgb,var(--accent) 16%,#081019ed)");
    root.style.setProperty("--shade",meta.bright ? "#05091322" : "#05091305");
    for (const wall of walls) wall.checked = false;
    root.dataset.wall = "Photo";
    one("#forget").hidden = !!meta.bundled;
    for (const b of gallery.children) b.setAttribute("aria-pressed",String(b.dataset.id===active));
    try { localStorage.setItem(photoKey,active); } catch {}
  }
  async function renderGallery() {
    const records = pack.concat(await read("thumbs").catch(()=>{
      one("#importArt").disabled=true;status.textContent="Only built-in themes available.";return [];
    }));
    gallery.replaceChildren();
    for (const meta of records) {
      const b = document.createElement("button"), img = new Image(), title = document.createElement("span");
      img.loading = "lazy"; img.decoding = "async";
      img.src = meta.thumb;
      img.alt = "";
      title.textContent = meta.name;
      b.dataset.id = meta.id;
      b.setAttribute("aria-pressed",String(active===meta.id));
      b.append(img,title);
      b.onpointerenter = b.onfocus = () => warm(meta);
      b.onpointerleave = b.onblur = dropWarm;
      b.onclick = () => select(meta);
      b.onkeydown = event => {
        if(event.metaKey || event.altKey || event.ctrlKey || event.shiftKey)return;
        const buttons=Array.from(gallery.children);
        const i=buttons.indexOf(b);
        const keys={ArrowLeft:i-1,ArrowRight:i+1,ArrowUp:i-3,ArrowDown:i+3,Home:0,End:buttons.length-1};
        if(!Object.hasOwn(keys,event.key))return;
        event.preventDefault();
        const next=buttons[Math.max(0,Math.min(buttons.length-1,keys[event.key]))];
        next.focus({preventScroll:true});
        next.scrollIntoView({block:'nearest',inline:'nearest'});
      };
      gallery.append(b);
    }
    return records;
  }
  async function addPhoto(file) {
    if (!["image/jpeg","image/png","image/webp"].includes(file.type) || file.size>24000000) throw Error();
    const image = await createImageBitmap(file,{resizeWidth:288,resizeQuality:"high"});
    const canvas = document.createElement("canvas");
    canvas.width = 288; canvas.height = 162;
    const ctx = canvas.getContext("2d");
    ctx.drawImage(image,0,0,288,162);
    image.close();
    const pixels = ctx.getImageData(0,0,288,162).data;
    let rgb = [0,0,0];
    for(let i=0;i<pixels.length;i+=4) for(let k=0;k<3;k++) rgb[k]+=pixels[i+k]/46656;
    const hex = photoAccent(pixels);
    const name = file.name.replace(/\.[^.]+$/,"").slice(0,45);
    const id = file.name+"-"+file.size;
    const meta = {id,name,thumb:canvas.toDataURL("image/webp",.82),bright:rgb[1]>120,
      palette:[hex,rgb[0]>rgb[2]?"serif":"modern"]};
    await write(id,meta,file);
    return meta;
  }
  one("#studio").hidden = false;
  one("#importArt").onclick = () => one("#photos").click();
  one("#photos").onchange = async e => {
    const files = Array.from(e.target.files);
    e.target.value = "";
    one("#importArt").disabled = true;
    const ids = new Set((await read("thumbs")).map(m=>m.id));
    let first, count = 0;
    for (const file of files) {
      if (ids.size>=20) break;
      try {
        const meta = await addPhoto(file);
        ids.add(meta.id);
        if (!first || meta.name==="Meadow") first=meta;
        status.textContent = "Imported "+(++count)+" of "+files.length;
      } catch {}
    }
    await renderGallery();
    if(first) await select(first);
    status.textContent = count+" imported · "+(files.length-count)+" skipped · "+ids.size+"/20 saved";
    one("#importArt").disabled = false;
  };
  one("#forget").onclick = async () => {
    const id = active;
    clearPhoto();
    walls[1].checked = true;
    update(true);
    await write(id);
    await renderGallery();
  };
  // Start decoding the selected built-in photo without waiting for IndexedDB.
  let initialId;
  try { initialId=localStorage.getItem(photoKey); } catch {}
  const bundled = pack.find(m=>m.id===initialId) ||
    (!initialId && !["Mist","Dusk","Solid"].includes(saved?.wall) && (pack.find(m=>m.id==="bundle-meadow") || pack.find(m=>m.id!=="bundle-alpine")));
  if (bundled) select(bundled);
  renderGallery().then(items=>{
    const meta = items.find(m=>m.id===initialId);
    if (!bundled && meta && !serial) return select(meta);
  }).catch(()=>{status.textContent="Photo storage unavailable";one("#importArt").disabled=true;});
  const report = one("#transferStatus"), pass = one("#transferPass");
  async function transfer(file) {
    const password = pass.value;
    pass.value = "";
    if(password.length<12){report.textContent="Enter at least 12 characters.";return;}
    one("#sendLinks").disabled = one("#getLinks").disabled = true;
    try {
      if(file){
        if(file.size>6291456)throw Error();
        const urls = await portableLinks(password,new Uint8Array(await file.arrayBuffer()));
        const incoming = urls.filter(url=>!links.some(x=>x.url===url)).slice(0,6-links.length);
        if(!incoming.length){report.textContent="No new links or no free slots.";return;}
        if(!confirm("Add "+incoming.length+" of "+urls.length+" links? Default settings stay unchanged."))return;
        for(const url of incoming)links.push({url,name:new URL(url).hostname.slice(0,26)});
        renderLinks();update(true);
        report.textContent="Added "+incoming.length+" shortcuts.";
      } else {
        if(!links.length){report.textContent="Add custom shortcuts first.";return;}
        const data=await portableLinks(password,links.map(x=>x.url));
        const a=document.createElement("a");
        a.href=URL.createObjectURL(new Blob([data],{type:"application/octet-stream"}));
        a.download="Reddy-links.reddy";a.click();
        setTimeout(()=>URL.revokeObjectURL(a.href),30000);
        report.textContent="Save the file and share the passphrase separately.";
      }
    }catch{report.textContent="Check the file, passphrase and browser encryption support.";}
    finally{one("#sendLinks").disabled=one("#getLinks").disabled=false;}
  }
  one("#sendLinks").onclick=()=>transfer(null);
  one("#getLinks").onclick=()=>one("#linkArchive").click();
  one("#linkArchive").onchange=e=>{const f=e.target.files[0];e.target.value="";if(f)transfer(f);};
  panel.addEventListener("close",()=>{pass.value="";});
  one("#exportPrefs").onclick = () => {
    update(true);
    const a = document.createElement("a");
    a.href = URL.createObjectURL(new Blob([localStorage.getItem(key)],{type:"application/json"}));
    a.download = "Reddy-start-settings.json";
    a.click();
    setTimeout(()=>URL.revokeObjectURL(a.href),30000);
  };
  one("#restorePrefs").onclick = () => one("#settingsFile").click();
  one("#settingsFile").onchange = async e => {
    const f = e.target.files[0];
    if (!f) return;
    try {
      if (f.size>150000) throw Error();
      const data = JSON.parse(await f.text());
      if (!providers.has(data?.engine) || !Array.isArray(data.links) || data.links.length>6 ||
          !data.links.every(safeLink)) throw Error();
      if (!confirm("Replace this start page’s settings and shortcuts? Photos stay on this device.")) return;
      localStorage.setItem(key,JSON.stringify(data));
      location.reload();
    } catch { status.textContent="Choose a valid Reddy start settings file."; }
  };
  field.addEventListener("input",()=>{
    const list = one("#localMatches"), term = field.value.trim().toLowerCase();
    list.replaceChildren();
    if (!term || term.startsWith("!")) return;
    for (const a of document.querySelectorAll(".shortcuts a")) {
      if (!(a.textContent+" "+a.hostname).toLowerCase().includes(term)) continue;
      const opt = document.createElement("option");
      opt.value = a.hostname;
      list.append(opt);
    }
  });
  form.addEventListener("submit",event=>{
    const match = [...document.querySelectorAll(".shortcuts a")].find(a=>a.hostname===field.value.trim() && !a.port);
    if (match) { event.preventDefault(); location.assign(match.origin); }
  });
})();

;(() => {
  const byId = id => document.getElementById(id);
  if (!document.getElementById || !byId('account') || location.hash === '#private') return;
  for (const id of ['account','campus']) {
    const dialog = byId(id+'Panel');
    byId(id).onclick = () => {
      byId('pinPortal').hidden = byId('add').hidden;
      dialog.showModal();
    };
    dialog.querySelector('[data-dismiss]').onclick = () => dialog.close();
    dialog.addEventListener('click', event => {
      if (event.target !== dialog) return;
      const r = dialog.getBoundingClientRect();
      if (event.clientX < r.left || event.clientX > r.right ||
          event.clientY < r.top || event.clientY > r.bottom) dialog.close();
    });
  }
  byId('pinPortal').onclick = () => {
    byId('campusPanel').close();
    byId('add').click();
  };
})();
