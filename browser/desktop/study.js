(() => {
  "use strict";
  if (location.hash === "#private") return;
  const el = id => document.getElementById(id);
  const desk = el("desk"), status = msg => { el("deskStatus").textContent = msg; };
  const key = "reddy.study.1";
  const palette = [["▤","#ffb17a"],["◇","#97d9ff"],["❧","#9de1bb"],["✦","#ffacc2"]];
  const buttons = [...document.querySelectorAll("#palette button")];
  let records = [], current = null, colour = 0, pinned = false, dirty = false;
  function valid(value) {
    if (typeof value !== "string" || value.length > 4096) return false;
    if (!value) return true;
    try {
      const url = new URL(value);
      return url.protocol === "https:" && !url.username && !url.password;
    } catch { return false; }
  }
  function load() {
    try {
      const data = JSON.parse(localStorage.getItem(key) || "[]");
      return data.filter(x => typeof x?.name === "string" && x.name.length <= 60 &&
        typeof x.note === "string" && x.note.length <= 16000 && valid(x.a) && valid(x.b) &&
        Number.isInteger(x.colour) && !!palette[x.colour]).slice(0,60);
    } catch { return []; }
  }
  function store(items) {
    try {
      if (JSON.stringify(load()) !== JSON.stringify(records)) {
        status("Spaces changed in another tab. Reopen Study before saving.");
        return false;
      }
      localStorage.setItem(key, JSON.stringify(items));
      records = items;
      return true;
    } catch { status("Unable to save here. Export your notes before closing."); return false; }
  }
  function list() {
    const target = el("spaceList"), query = el("spaceFilter").value.trim().toLowerCase();
    target.replaceChildren();
    for (const item of records) {
      if (![item.name,item.note,item.a,item.b].join(" ").toLowerCase().includes(query)) continue;
      const button = document.createElement("button"), icon = document.createElement("i");
      icon.textContent = palette[item.colour][0];
      icon.style.color = palette[item.colour][1];
      button.append(icon, item.name + (item.pinned ? " ★" : ""));
      button.setAttribute("aria-pressed",String(current === item));
      button.onclick = () => { if (discardDraft()) show(item); };
      target.append(button);
    }
  }
  function discardDraft() { return !dirty || confirm("Discard unsaved changes?"); }
  function sync() {
    buttons.forEach((b,i) => {
      b.style.color = palette[i][1];
      b.setAttribute("aria-pressed",String(colour === i));
    });
    el("pinNote").setAttribute("aria-pressed",String(pinned));
    el("pinNote").textContent = pinned ? "Pinned" : "Pin";
  }
  function show(item) {
    current = item;
    el("spaceTitle").value = item?.name || "";
    el("lecture").value = item?.a || "";
    el("paper").value = item?.b || "";
    el("note").value = item?.note || "";
    colour = item?.colour || 0;
    pinned = !!item?.pinned;
    el("removeSpace").hidden = !item;
    el("linkCard").hidden = true;
    edit(false);
    dirty = false;
    sync(); list(); status("");
  }
  function draft() {
    return {name:el("spaceTitle").value.trim(),a:el("lecture").value.trim(),
      b:el("paper").value.trim(),note:el("note").value,colour,pinned};
  }
  el("study").hidden = false;
  el("study").onclick = () => {
    records = load();
    el("spaceFilter").value = "";
    show(records[0]);
    desk.showModal();
  };
  el("deskClose").onclick = () => { if (discardDraft()) desk.close(); };
  desk.oncancel = e => {
    if (!el("linkCard").hidden) { e.preventDefault(); el("linkCard").hidden = true; }
    else if (!discardDraft()) e.preventDefault();
  };
  desk.onclose = () => { discard(); show(null); };
  el("spaceFilter").oninput = list;
  el("createSpace").onclick = () => {
    if (discardDraft()) { show(null); el("spaceTitle").focus(); }
  };
  el("notebook").oninput = () => { dirty = true; el("linkCard").hidden = true; };
  buttons.forEach((b,i) => { b.onclick = () => { dirty = true; colour = i; sync(); }; });
  el("pinNote").onclick = () => { dirty = true; pinned = !pinned; sync(); };
  el("saveSpace").onclick = () => {
    const entry = draft();
    if (!entry.name || !valid(entry.a) || !valid(entry.b)) {
      status("Name the Space. Use HTTPS links without credentials or leave them empty."); return;
    }
    const next = [entry, ...records.filter(x => x !== current)];
    if (next.length > 60) { status("Remove a Space before adding another."); return; }
    if (store(next.sort((a,b) => Number(b.pinned)-Number(a.pinned)))) {
      el("spaceFilter").value = "";
      show(entry); status("Space saved on this device.");
    }
  };
  el("removeSpace").onclick = () => {
    if (current && confirm("Delete this Space and its notes?") &&
        store(records.filter(x => x !== current))) show(records[0]);
  };
  function preview(id) {
    const address = el(id).value.trim();
    if (!address || !valid(address)) { status("Enter an HTTPS address first."); return; }
    const url = new URL(address);
    el("previewHost").textContent = url.origin;
    el("previewURL").textContent = url.pathname + url.search + url.hash;
    el("openSource").href = url.href;
    el("linkCard").hidden = false;
    el("openSource").focus();
  }
  el("openLecture").onclick = () => preview("lecture");
  el("openPaper").onclick = () => preview("paper");
  el("hideLink").onclick = () => { el("linkCard").hidden = true; };
  for (const [id,prefix,end] of [["heading","## ",""],["bold","**","**"],["bullet","- ",""]]) {
    el(id).onclick = () => {
      const field = el("note"), start = field.selectionStart, stop = field.selectionEnd;
      if (field.value.length + prefix.length + end.length > field.maxLength) return;
      field.setRangeText(prefix + field.value.slice(start,stop) + end,start,stop);
      field.focus();
      field.setSelectionRange(start+prefix.length,stop+prefix.length);
      dirty = true;
    };
  }
  function download(name, data) {
    const link = document.createElement("a");
    link.download = name; const url = URL.createObjectURL(data);
    link.href = url; link.click();
    setTimeout(() => URL.revokeObjectURL(url),60000);
  }
  el("exportNote").onclick = () => {
    const e = draft();
    const text = ["# "+e.name,e.note,e.a,e.b].join("\n\n");
    download("Reddy-notes.md",new Blob([text],{type:"text/plain;charset=utf-8"}));
  };
  let endTime = 0, focusTimer;
  function tick() {
    if (focusTimer !== undefined) clearTimeout(focusTimer);
    focusTimer = undefined;
    if (document.hidden) return;
    const seconds = Math.max(0,Math.ceil((endTime-Date.now())/1000));
    const label = [Math.floor(seconds/60),seconds%60].map(n => String(n).padStart(2,"0")).join(":");
    el("focusClock").textContent = seconds ? "Stop · "+label : "Focus · 25:00";
    el("study").textContent = seconds ? label : "Study";
    if (endTime && !seconds) { status("Focus session complete."); endTime = 0; }
    if (endTime) focusTimer = setTimeout(tick,1000);
  }
  el("focusClock").onclick = () => { endTime = endTime ? 0 : Date.now()+1500000; tick(); };
  document.addEventListener("visibilitychange",()=>{ if(endTime)tick(); });
  const canvas = el("shot"), ctx = canvas.getContext("2d",{alpha:false});
  let mode = "cover", anchor = null, generation = 0, activeStream;
  function discard() {
    generation++;
    activeStream?.getTracks().forEach(t => t.stop());
    activeStream = null;
    canvas.width = canvas.height = 1;
    el("localShot").value = "";
    el("editShot").hidden = true;
    anchor = null;
  }
  function edit(on) {
    discard();
    el("notebook").hidden = on;
    el("redactor").hidden = !on;
    status("");
  }
  el("captureMode").onclick = () => edit(true);
  el("backNotes").onclick = () => edit(false);
  el("discardShot").onclick = discard;
  const tools = [...document.querySelectorAll("#tools button")];
  function choose(value) {
    mode = value;
    for (const button of tools) button.setAttribute("aria-pressed",String(button.value === mode));
  }
  for (const button of tools) button.onclick = () => choose(button.value);
  function paint(source,w,h,token) {
    if (token !== generation || !desk.open) return;
    if (w*h > 16000000 || !w || !h || w>8192 || h>8192) throw Error("Image size");
    canvas.width = w; canvas.height = h;
    ctx.drawImage(source,0,0);
    choose("cover");
    el("editShot").hidden = false;
    status("");
  }
  el("localShot").onchange = async event => {
    const file = event.target.files[0];
    if (!file) return;
    discard();
    const token = generation;
    if (!["image/png","image/jpeg"].includes(file.type) || file.size>16000000) {
      status("Choose a PNG or JPEG under 16 MB."); return;
    }
    let image;
    try {
      image = await createImageBitmap(file);
      paint(image,image.width,image.height,token);
    } catch { status("Cannot open that image. Try a smaller screenshot."); }
    finally { image?.close(); }
  };
  el("takeShot").onclick = async () => {
    discard();
    const token = generation;
    let stream;
    try {
      stream = await navigator.mediaDevices.getDisplayMedia({video:true,audio:false});
      if (token !== generation) return;
      activeStream = stream;
      const video = document.createElement("video");
      video.muted = true; video.srcObject = stream;
      await video.play();
      paint(video,video.videoWidth,video.videoHeight,token);
    } catch { status("Capture cancelled or unavailable. You can open a screenshot instead."); }
    finally { stream?.getTracks().forEach(track => track.stop()); }
  };
  function point(e) {
    const r = canvas.getBoundingClientRect();
    return [Math.max(0,Math.min(canvas.width,(e.clientX-r.left)*canvas.width/r.width)),
      Math.max(0,Math.min(canvas.height,(e.clientY-r.top)*canvas.height/r.height))];
  }
  canvas.onpointerdown = e => {
    if (!e.isPrimary) return;
    canvas.setPointerCapture(e.pointerId);
    anchor = point(e);
  };
  canvas.onpointercancel = () => { anchor = null; };
  canvas.onpointerup = e => {
    if (!anchor || !e.isPrimary) return;
    const [u,v] = anchor, [a,b] = point(e);
    anchor = null;
    const x = Math.floor(Math.min(a,u)), y = Math.floor(Math.min(b,v));
    const w = Math.ceil(Math.max(a,u))-x, h = Math.ceil(Math.max(b,v))-y;
    if (w<1 || h<1) return;
    if (mode === "crop") {
      const keep = ctx.getImageData(x,y,w,h);
      canvas.width = w; canvas.height = h; ctx.putImageData(keep,0,0);
    } else if (mode === "mark") {
      ctx.strokeStyle = "#ff961d"; ctx.lineWidth = 4; ctx.strokeRect(x,y,w,h);
    } else {
      ctx.fillStyle = "#000"; ctx.fillRect(x,y,w,h);
    }
  };
  el("downloadShot").onclick = () => {
    const token = generation;
    canvas.toBlob(blob => {
      if (blob && token === generation && desk.open) download("Reddy-capture.png",blob);
    },"image/png");
  };
  window.addEventListener("pagehide",discard);
})();
