import { useState, useEffect, useRef, useLayoutEffect } from "react";
import {
  ArrowLeft,
  ArrowRight,
  ChevronDown,
  ChevronRight,
  ChevronsUpDown,
  Command,
  Download,
  Ellipsis,
  House,
  Layers,
  PanelLeft,
  PanelLeftClose,
  PanelLeftOpen,
  Plus,
  Puzzle,
  RotateCw,
  Search,
  Settings,
  Shield,
  SlidersHorizontal,
  Star,
  UserRound,
  X,
  SunMoon,
  Check,
} from "lucide-react";
import {
  address,
  article,
  closeTab,
  examples,
  interpret,
  load,
  localKey,
  page,
  reorder,
  tab,
  themes,
  toggle,
  visit,
  stations,
} from "./model.ts";
import type { Tab, Prefs } from "./model.ts";
import { Button, Mark, background, mod, Select } from "./shared.tsx";
import { Custom, Home, Privacy, LocalPage } from "./pages.tsx";
import { SettingsPage } from "./settings.tsx";

export type Initial = {
  start?: string;
  preferences?: Prefs;
  opened?: string;
  category?: string;
};
export function App({
  start = "New Tab",
  preferences,
  opened = "",
  category = "Appearance",
}: Initial) {
  const [refresh, refreshPage] = useState(0);
  const [p, prefs] = useState(() => preferences ?? load()),
    [menu, open] = useState(opened),
    [section, select] = useState(category);
  const [tabs, update] = useState([
    tab(1, start === article ? "New Tab" : article),
    tab(2, "Bookmarks"),
    tab(3, start),
  ]);
  const [id, choose] = useState(3),
    [history, record] = useState<string[]>([]),
    [message, tell] = useState("");
  const [query, type] = useState(""),
    [cursor, point] = useState(0),
    [dark, setDark] = useState(
      () =>
        typeof matchMedia === "function" &&
        matchMedia("(prefers-color-scheme:dark)").matches,
    );
  const serial = useRef(4),
    lastClosed = useRef<Tab[]>([]),
    dragged = useRef(0),
    timer = useRef(0),
    anchor = useRef<HTMLElement | null>(null);
  const active = tabs.find((t) => t.id === id)!,
    here = page(active),
    space = active.space;
  const visible = tabs.filter((t) => t.space === space),
    night = p.theme === "System" ? dark : !["Light"].includes(p.theme);
  const input = useRef<HTMLInputElement>(null);
  const set = (patch: Partial<Prefs>) =>
    prefs((prev) => ({ ...prev, ...patch }));
  const notify = (msg: string) => {
    clearTimeout(timer.current);
    tell(msg);
    timer.current = window.setTimeout(() => tell(""), 2700);
  };
  useEffect(() => {
    try {
      localStorage.setItem(localKey, JSON.stringify(p));
    } catch {
      notify("Storage unavailable. Changes last until refresh.");
    }
  }, [p]);
  useEffect(() => {
    const mq = matchMedia("(prefers-color-scheme:dark)"),
      sync = () => setDark(mq.matches);
    mq.addEventListener("change", sync);
    return () => mq.removeEventListener("change", sync);
  }, []);
  const pop = (which: string) => {
    if (which && which === menu && which !== "address") which = "";
    if (!menu && which) anchor.current = document.activeElement as HTMLElement;
    if (!which && menu) anchor.current?.focus({ preventScroll: true });
    open(which);
    type(which === "address" ? address(here) : "");
    point(0);
  };
  useEffect(() => {
    if (
      [
        "address",
        "commands",
        "tabs",
        "spaces",
        "shortcut",
        "bookmark",
      ].includes(menu)
    ) {
      input.current?.focus();
      input.current?.select();
    } else if (menu)
      document
        .querySelector<HTMLElement>(".float button:not([disabled])")
        ?.focus({ preventScroll: true });
  }, [menu]);
  useEffect(() => {
    document
      .querySelector(".tab.selected")
      ?.scrollIntoView({ block: "nearest", inline: "nearest" });
  }, [id, p.side]);
  const activate = (n: number) => {
    choose(n);
    pop("");
  };
  const create = (dest = "New Tab", s = space) => {
    const fresh = tab(serial.current++, dest, s);
    update([...tabs, fresh]);
    activate(fresh.id);
  };
  const close = (n: number, keepOpen = false) => {
    const old = tabs.find((t) => t.id === n);
    if (!old) return;
    lastClosed.current = [old, ...lastClosed.current].slice(0, 12);
    const result = closeTab(tabs, id, n, serial.current++);
    update(result.tabs);
    if (keepOpen) {
      choose(result.active);
      point(0);
      input.current?.focus();
    } else activate(result.active);
  };
  const restore = () => {
    const old = lastClosed.current.shift();
    if (old) {
      update([...tabs, old]);
      activate(old.id);
    } else notify("No recently closed tabs");
  };
  const step = (delta: number) => {
    const next = active.index + delta;
    if (next < 0 || next >= active.stack.length) return;
    update(tabs.map((t) => (t.id === id ? { ...t, index: next } : t)));
    pop("");
  };
  const go = (value: string) => {
    let dest = interpret(value).slice(0, 500);
    if (!dest) return pop("");
    if (dest === "Appearance" || dest === "Privacy Protection") {
      select(dest === "Appearance" ? "Appearance" : "Privacy & Security");
      dest = "Settings";
    }
    if (dest === "New Tab") return create();
    if (!stations.includes(dest))
      record((h) => [dest, ...h.filter((s) => s !== dest)].slice(0, 50));
    update(tabs.map((t) => (t.id === id ? visit(t, dest) : t)));
    pop("");
  };
  const settings = (s: string) => {
    select(s);
    go("Settings");
  };
  const newBookmark = () => {
    if (here === "New Tab") {
      pop("bookmark");
      return;
    }
    const had = p.bookmarks.includes(here);
    set({ bookmarks: toggle(p.bookmarks, here) });
    notify(had ? "Bookmark removed" : "Bookmark added");
    pop("");
  };
  const layout = () => {
    set({ side: !p.side, collapsed: false });
    pop("");
  };
  const collapse = () => set({ collapsed: !p.collapsed });
  const changeSpace = (s: string) => {
    const name = s.trim();
    if (!name) return;
    const found = p.spaceNames.find(
      (n) => n.toLowerCase() === name.toLowerCase(),
    );
    if (!found) set({ spaceNames: [...p.spaceNames, name] });
    const target = tabs.find((t) => t.space === found);
    if (target) activate(target.id);
    else create("New Tab", found || name);
  };
  const foundTabs = tabs.filter((t) =>
    [page(t), address(page(t)), t.space].some((label) =>
      label.toLowerCase().includes(query.trim().toLowerCase()),
    ),
  );
  useLayoutEffect(() => {
    if (menu === "tabs")
      document
        .querySelector(".overviewCard.pointed")
        ?.scrollIntoView({ block: "nearest" });
  }, [menu, cursor, query]);
  const positions = useRef(new Map<number, { page: string; top: number }>());
  const viewport = useRef<HTMLDivElement>(null);
  useLayoutEffect(() => {
    const pane = viewport.current?.querySelector<HTMLElement>(".scroll, .home");
    const saved = positions.current.get(id);
    if (pane && saved?.page === here) pane.scrollTop = saved.top;
    return () => {
      if (pane) positions.current.set(id, { page: here, top: pane.scrollTop });
      if (positions.current.size > 80)
        positions.current.delete(positions.current.keys().next().value!);
    };
  }, [id, here, refresh]);
  const common = { p, set, go, pop, notify };
  const appTheme = p.theme === "Glass" && p.opaque ? "Dark" : p.theme;
  const items: { name: string; info: string; run: () => void }[] = [];
  const add = (name: string, info: string, run: () => void) =>
    items.push({ name, info, run });
  if (menu === "commands" || p.suggest) {
    tabs.forEach((t) =>
      add(page(t), "Switch tab · " + t.space, () => activate(t.id)),
    );
    if (menu !== "tabs") {
      const linkList = [...new Set([...p.bookmarks, ...history, ...examples])];
      linkList.forEach((n) =>
        add(n, p.bookmarks.includes(n) ? "Bookmark" : "Local sample", () =>
          go(n),
        ),
      );
      [
        "Settings",
        "History",
        "Quick Notes",
        "Downloads",
        "New Tab",
        "Bookmarks",
      ].forEach((n) => add(n, "Open", () => go(n)));
      add("Toggle sidebar", "Layout", layout);
      add("Reopen closed tab", "Session", restore);
      add("Privacy Protection", "Preview", () => pop("privacy"));
    }
  }
  const match = items
    .filter((x) =>
      (x.name + " " + x.info + " " + address(x.name))
        .toLowerCase()
        .includes(query.toLowerCase().trim()),
    )
    .slice(0, menu === "tabs" ? 100 : 7);
  if (menu !== "tabs" && query.trim())
    match.unshift({
      name: query,
      info: p.engine + " · Offline preview",
      run: () => go(query),
    });
  function handle(e: KeyboardEvent) {
    const key = e.key.toLowerCase(),
      cmd = e.metaKey || e.ctrlKey,
      alt = e.altKey && !cmd;
    const code = e.code;
    if (e.key === "Escape" && menu) {
      pop("");
      e.preventDefault();
      return;
    }
    if (menu && e.key === "Tab") {
      const els = Array.from(
        document.querySelectorAll<HTMLElement>(
          ".float :is(button,input,select,textarea):not([disabled])",
        ),
      ).filter((b) => b.getClientRects().length);
      if (els.length) {
        const i = els.indexOf(document.activeElement as HTMLElement);
        if (
          (i === 0 && e.shiftKey) ||
          (i === els.length - 1 && !e.shiftKey) ||
          i < 0
        ) {
          e.preventDefault();
          els[e.shiftKey ? els.length - 1 : 0].focus();
        }
      }
      return;
    }
    if ((alt && code === "KeyA") || (cmd && e.shiftKey && key === "a"))
      pop("tabs");
    else if (alt && code === "BracketLeft")
      activate(
        visible[(visible.indexOf(active) + visible.length - 1) % visible.length]
          .id,
      );
    else if ((cmd && key === "k") || (alt && code === "KeyK")) pop("commands");
    else if ((cmd && key === "l") || key === "f6") pop("address");
    else if (cmd && e.shiftKey && key === "t") restore();
    else if ((cmd && key === "t") || (alt && code === "KeyT")) create();
    else if ((cmd && key === "w") || (alt && code === "KeyW")) close(id);
    else if ((cmd && key === "d") || (alt && code === "KeyD")) newBookmark();
    else if (alt && code === "KeyB") layout();
    else if (alt && code === "BracketRight")
      activate(visible[(visible.indexOf(active) + 1) % visible.length].id);
    else return;
    e.preventDefault();
  }
  useEffect(() => {
    document.addEventListener("keydown", handle);
    return () => document.removeEventListener("keydown", handle);
  });
  const dots = (
    <span
      className="traffic"
      title="Illustrative window controls"
      aria-hidden="true"
    >
      <i />
      <i />
      <i />
    </span>
  );
  const switcher = (
    <Button
      label={p.side ? "Use horizontal tabs" : "Use vertical tabs"}
      onClick={layout}
    >
      <PanelLeft size={17} />
    </Button>
  );
  const findTabs = (
    <Button
      className="tabTrigger"
      label="Search tabs"
      onClick={() => pop("tabs")}
    >
      <Search size={15} />
      {tabs.length}
    </Button>
  );
  const strip = (
    <div className="strip">
      {visible.map((t, i) => (
        <div
          draggable
          key={t.id}
          className={"tab " + (t.id === id ? "selected" : "")}
          onDragStart={(e) => {
            dragged.current = t.id;
            e.dataTransfer.setData("text/plain", String(t.id));
          }}
          onDragOver={(e) => e.preventDefault()}
          onDrop={(e) => {
            e.preventDefault();
            update(reorder(tabs, dragged.current, t.id));
            dragged.current = 0;
          }}
          onDragEnd={() => (dragged.current = 0)}
        >
          <button
            title={page(t)}
            aria-label={page(t)}
            aria-pressed={t.id === id}
            onClick={() => activate(t.id)}
            onAuxClick={(e) => {
              if (e.button === 1) close(t.id);
            }}
            onKeyDown={(e) => {
              if (e.altKey && ["ArrowLeft", "ArrowRight"].includes(e.key)) {
                e.preventDefault();
                const other = visible[i + (e.key === "ArrowLeft" ? -1 : 1)];
                if (other) update(reorder(tabs, t.id, other.id));
              }
            }}
          >
            <Mark name={page(t)} size={18} />
            <span>{page(t)}</span>
          </button>
          <Button
            label={"Close " + page(t)}
            onClick={() => close(t.id)}
            className="x"
          >
            <X size={13} />
          </Button>
        </div>
      ))}
    </div>
  );
  const plus = (
    <Button label="New tab" onClick={() => create()}>
      <Plus size={18} />
    </Button>
  );
  const rail = p.side && p.collapsed;
  const overlay = [
    "commands",
    "tabs",
    "shortcut",
    "spaces",
    "bookmark",
  ].includes(menu);
  return (
    <div
      className={
        "app " +
        (night ? "dark " : "light ") +
        appTheme +
        (p.side ? " vertical" : "") +
        (p.right ? " right" : "") +
        (rail ? " rail" : "") +
        (p.compact ? " compact" : "") +
        (p.reduce ? " reduced" : "") +
        (p.opaque ? " opaque" : "")
      }
      style={{ "--accent": p.accent } as React.CSSProperties}
    >
      <div
        className="scene"
        style={{
          ...background(p),
          filter:
            "blur(" + p.blur + "px) brightness(" + (1 - p.dim / 100) + ")",
        }}
      />
      {menu && (
        <div
          className={"dismiss " + (overlay ? "shade" : "")}
          aria-hidden="true"
          onClick={() => pop("")}
        />
      )}
      {p.side && (
        <aside className="side">
          <div className="sideTop">
            {dots}
            <Button
              label={rail ? "Expand sidebar" : "Collapse sidebar"}
              onClick={collapse}
            >
              {rail ? (
                <PanelLeftOpen size={18} />
              ) : (
                <PanelLeftClose size={18} />
              )}
            </Button>
          </div>
          <button
            className="workspace"
            onClick={() => pop("spaces")}
            title="Spaces"
          >
            <Layers size={17} />
            <strong>{space}</strong>
            <ChevronsUpDown size={15} />
          </button>
          <button className="new" title="New tab" onClick={() => create()}>
            <Plus size={17} />
            <span>New Tab</span>
            <kbd>{mod} T</kbd>
          </button>
          <div className="sideInfo">Open tabs {findTabs}</div>
          {strip}
          <div className="sideLinks">
            {[
              "Bookmarks",
              "History",
              "Downloads",
              "Quick Notes",
              "Settings",
            ].map((name) => (
              <button key={name} title={name} onClick={() => go(name)}>
                <Mark name={name} />
                <span>{name}</span>
              </button>
            ))}
          </div>
        </aside>
      )}
      <div className="window">
        {!p.side && (
          <div className="top">
            {dots}
            {switcher}
            <i className="sep" />
            {strip}
            {plus}
            <div className="end">
              <span>Design preview</span>
              {findTabs}
            </div>
          </div>
        )}
        <div className="toolbar">
          {p.side && (
            <>
              {switcher}
              <span className="previewLabel">Preview</span>
            </>
          )}
          <Button
            label="Back"
            disabled={active.index === 0}
            onClick={() => step(-1)}
          >
            <ArrowLeft />
          </Button>
          <Button
            label="Forward"
            disabled={active.index === active.stack.length - 1}
            onClick={() => step(1)}
          >
            <ArrowRight />
          </Button>
          <Button
            label="Reload local page"
            onClick={() => {
              document.querySelector(".view .scroll")?.scrollTo(0, 0);
              notify("Local view refreshed");
              pop("");
              refreshPage((v) => v + 1);
            }}
          >
            <RotateCw size={16} />
          </Button>
          {p.home && (
            <Button label="Home" onClick={() => create()}>
              <House size={17} />
            </Button>
          )}
          <div className="address">
            <Button label="Page information" onClick={() => pop("info")}>
              {here === "New Tab" ? (
                <Search size={16} />
              ) : (
                <SlidersHorizontal size={15} />
              )}
            </Button>
            <button
              className="url"
              aria-label="Address bar"
              onClick={() => pop("address")}
            >
              {address(here) || "Search or enter website name"}
            </button>
            <Button
              label={
                p.bookmarks.includes(here) ? "Remove bookmark" : "Add bookmark"
              }
              onClick={newBookmark}
            >
              <Star
                size={17}
                fill={p.bookmarks.includes(here) ? "currentColor" : "none"}
              />
            </Button>
            {menu === "address" && suggestions(true)}
          </div>
          <Button
            className={"icon protect " + (menu === "privacy" ? "pressed" : "")}
            label="Privacy Protection"
            onClick={() => pop("privacy")}
          >
            <Shield size={19} />
          </Button>
          <i className="sep" />
          <Button
            className="icon wide"
            label="Extensions"
            onClick={() => settings("Extensions")}
          >
            <Puzzle size={17} />
          </Button>
          <Button
            className="icon wide"
            label="Downloads"
            onClick={() => go("Downloads")}
          >
            <Download size={17} />
          </Button>
          <Button
            className="icon avatar"
            label="Profile"
            onClick={() => settings("Profiles")}
          >
            {p.name ? p.name.at(0)?.toUpperCase() : <UserRound size={15} />}
          </Button>
          <Button label="Main menu" onClick={() => pop("menu")}>
            <Ellipsis size={20} />
          </Button>
        </div>
        {p.bar && (
          <div className="bar">
            {p.bookmarks.length
              ? p.bookmarks.map((s) => (
                  <button key={s} onClick={() => go(s)}>
                    <Mark name={s} size={14} />
                    {s}
                  </button>
                ))
              : "No bookmarks"}
          </div>
        )}
        <div
          ref={viewport}
          className="view"
          key={id + "-" + here + "-" + refresh}
        >
          {here === "New Tab" ? (
            <Home {...common} menu={menu} />
          ) : here === "Settings" ? (
            <SettingsPage {...common} section={section} select={select} />
          ) : (
            <LocalPage
              {...common}
              page={here}
              history={history}
              clear={() => record([])}
            />
          )}
        </div>
        {menu === "privacy" && <Privacy {...common} site={here} />}
        {menu === "custom" && <Custom {...common} />}
        {menu === "info" && (
          <div className="float info">
            <h2>
              Page information
              <Button label="Close" onClick={() => pop("")}>
                <X size={16} />
              </Button>
            </h2>
            <p>
              This page is a local design sample. The address is illustrative.
              No site connection or certificate has been verified.
            </p>
          </div>
        )}
        {menu === "menu" && (
          <div className="float menu">
            <div className="menuBrand">
              <Mark name="New Tab" size={25} />
              <strong>Reddy</strong>
              <small>Design preview</small>
            </div>
            <button onClick={() => create()}>
              <Plus size={17} />
              New Tab<kbd>{mod} T</kbd>
            </button>
            <button onClick={() => pop("tabs")}>
              <Search size={17} />
              Search tabs<kbd>Alt A</kbd>
            </button>
            <button onClick={restore} disabled={!lastClosed.current.length}>
              <RotateCw size={17} />
              Reopen closed tab
            </button>
            <button onClick={layout}>
              <PanelLeft size={17} />
              {p.side ? "Use horizontal tabs" : "Use vertical tabs"}
            </button>
            <button onClick={() => pop("commands")}>
              <Command size={17} />
              Command Bar<kbd>{mod} K</kbd>
            </button>
            <button onClick={() => pop("spaces")}>
              <Layers size={17} />
              Spaces
              <ChevronRight size={14} />
            </button>
            <hr />
            {["Bookmarks", "History", "Downloads", "Quick Notes"].map((n) => (
              <button key={n} onClick={() => go(n)}>
                <Mark name={n} />
                {n}
              </button>
            ))}
            <hr />
            <label>
              <SunMoon size={17} />
              Theme
              <Select
                name="Theme"
                val={p.theme}
                list={themes}
                change={(theme) => set({ theme })}
              />
            </label>
            <button onClick={() => settings("Appearance")}>
              <Settings size={17} />
              Settings
            </button>
          </div>
        )}
      </div>
      {menu === "tabs" && (
        <section
          className="float overview"
          role="dialog"
          aria-modal="true"
          aria-label="Tab overview"
        >
          <header>
            <h2>
              Open tabs <span>{tabs.length}</span>
            </h2>
            <Button label="Close overview" onClick={() => pop("")}>
              <X size={18} />
            </Button>
          </header>
          <label className="tabFilter">
            <Search size={18} />
            <input
              ref={input}
              value={query}
              aria-label="Search open tabs"
              placeholder="Search by title, address or Space"
              onChange={(e) => {
                type(e.target.value);
                point(0);
              }}
              onKeyDown={(e) => {
                if (e.nativeEvent.isComposing || !foundTabs.length) return;
                if (e.key === "Enter") {
                  e.preventDefault();
                  activate(foundTabs[cursor]?.id ?? foundTabs[0].id);
                }
                if (["ArrowDown", "ArrowUp"].includes(e.key)) {
                  e.preventDefault();
                  point(
                    (cursor +
                      (e.key === "ArrowDown" ? 1 : -1) +
                      foundTabs.length) %
                      foundTabs.length,
                  );
                }
              }}
            />
            {query && (
              <Button
                label="Clear filter"
                onClick={() => {
                  type("");
                  point(0);
                  input.current?.focus();
                }}
              >
                <X size={15} />
              </Button>
            )}
          </label>
          <div className="tabGrid">
            {foundTabs.map((t, i) => (
              <div
                key={t.id}
                className={
                  "overviewCard" +
                  (cursor === i ? " pointed" : "") +
                  (id === t.id ? " live" : "")
                }
              >
                <button
                  className="jump"
                  onClick={() => activate(t.id)}
                  aria-pressed={id === t.id}
                >
                  <span className="cardHeader">
                    <Mark name={page(t)} size={22} />
                    {t.space}
                  </span>
                  <strong>{page(t)}</strong>
                  <small>{address(page(t)) || "Start page"}</small>
                  {id === t.id && <em>Current</em>}
                </button>
                <Button
                  label={"Close tab " + page(t)}
                  onClick={() => close(t.id, true)}
                >
                  <X size={16} />
                </Button>
              </div>
            ))}
            {!foundTabs.length && (
              <p role="status">No matching tabs. Try another title or Space.</p>
            )}
          </div>
          <footer>
            <button disabled={!lastClosed.current.length} onClick={restore}>
              <RotateCw size={15} /> Reopen last tab
            </button>
            <button className="primary" onClick={() => create()}>
              <Plus size={16} /> New tab
            </button>
          </footer>
        </section>
      )}
      {menu === "commands" && suggestions(false)}

      {["spaces", "shortcut", "bookmark"].includes(menu) && (
        <form
          className="float pop"
          onSubmit={(e) => {
            e.preventDefault();
            const v = query.trim();
            if (!v) return;
            if (menu === "spaces") return changeSpace(v);
            const key = menu === "bookmark" ? "bookmarks" : "pins";
            const value = interpret(v);
            if (!p[key].includes(value)) set({ [key]: [...p[key], value] });
            pop("");
            notify(key === "pins" ? "Shortcut saved" : "Bookmark saved");
          }}
        >
          <h2>
            {menu === "spaces"
              ? "Spaces"
              : menu === "bookmark"
                ? "Add bookmark"
                : "Add shortcut"}
            <Button label="Close" onClick={() => pop("")}>
              <X size={18} />
            </Button>
          </h2>
          {menu === "spaces" &&
            p.spaceNames.map((s) => (
              <button
                key={s}
                type="button"
                className="row"
                onClick={() => changeSpace(s)}
              >
                {s}
                {s === space && <Check size={16} />}
              </button>
            ))}
          <input
            ref={input}
            value={query}
            onChange={(e) => type(e.target.value)}
            maxLength={menu === "spaces" ? 24 : 160}
            placeholder={
              menu === "spaces" ? "Name a new Space" : "Website name or URL"
            }
            required
          />
          <small>
            {menu === "spaces"
              ? "Spaces share one local profile."
              : "Saved locally. Links open as offline samples."}
          </small>
          <button className="primary" disabled={!query.trim()}>
            {menu === "spaces" ? "Create or switch" : "Save"}
          </button>
        </form>
      )}
      {message && (
        <div className="toast" role="status">
          {message}
        </div>
      )}
    </div>
  );

  function suggestions(addressMode: boolean) {
    return (
      <div
        className={"float suggestions " + (addressMode ? "anchored" : "pop")}
      >
        <label>
          <Search size={18} />
          <input
            ref={input}
            aria-label={
              addressMode ? "Search or enter URL" : "Search commands and tabs"
            }
            placeholder={
              menu === "tabs"
                ? "Find an open tab"
                : "Search tabs, bookmarks or enter a URL"
            }
            value={query}
            maxLength={500}
            onChange={(e) => {
              type(e.target.value);
              point(0);
            }}
            onKeyDown={(e) => {
              if (e.key === "Enter") {
                e.preventDefault();
                match[cursor]?.run();
              }
              if (match.length && ["ArrowDown", "ArrowUp"].includes(e.key)) {
                e.preventDefault();
                point(
                  (cursor + (e.key === "ArrowDown" ? 1 : -1) + match.length) %
                    match.length,
                );
              }
            }}
          />
          <Button label="Close search" onClick={() => pop("")}>
            <X size={16} />
          </Button>
        </label>
        <div>
          {match.map(({ name, run, info }, i) => (
            <button
              className={cursor === i ? "current" : ""}
              key={i}
              onClick={run}
              onMouseMove={() => point(i)}
            >
              <Mark name={name} />
              <span>{name}</span>
              <small>{info}</small>
            </button>
          ))}
        </div>
        <small>Offline preview · No searches are sent</small>
      </div>
    );
  }
}
