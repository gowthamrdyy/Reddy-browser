import { useState, useEffect } from "react";
import {
  ArrowRight,
  Check,
  ChevronDown,
  ChevronRight,
  MapPin,
  Plus,
  Search,
  Shield,
  SlidersHorizontal,
  Trash2,
  X,
  Bookmark,
  ArrowUpRight,
} from "lucide-react";
import {
  domain,
  examples,
  article,
  journal,
  engines,
  toggle,
  levels,
  address,
} from "./model.ts";
import type { UI } from "./shared.tsx";
import { Button, Mark, Row, Switch, mod, Wallpaper } from "./shared.tsx";
function Clock({ p }: Pick<UI, "p">) {
  const [time, now] = useState(() => new Date());
  useEffect(() => {
    const timer = setInterval(() => now(new Date()), 1000);
    return () => clearInterval(timer);
  }, []);
  const hr = time.getHours(),
    period = hr < 12 ? "morning" : hr < 17 ? "afternoon" : "evening";
  return (
    <>
      {p.clock && (
        <>
          <time>
            {String(p.format24 ? hr : hr % 12 || 12).padStart(2, "0")}:
            {String(time.getMinutes()).padStart(2, "0")}
            {!p.format24 && <sup>{hr < 12 ? "AM" : "PM"}</sup>}
          </time>
          <div className="date">
            {time.toLocaleDateString("en-US", {
              weekday: "long",
              month: "long",
              day: "numeric",
            })}
          </div>
        </>
      )}
      {p.greet && (
        <div className="greeting">
          Good {period}
          {p.name ? ", " + p.name : ""}.
        </div>
      )}
    </>
  );
}
export function Home({ p, set, pop, go, menu }: { menu: string } & UI) {
  return (
    <div className="home">
      <div className="center">
        <Clock p={p} />
        <div className="homeSearch">
          <Button
            label="Choose search engine"
            className="engine"
            onClick={() => pop("engines")}
          >
            <Mark name={p.engine} size={20} />
            <ChevronDown size={13} />
          </Button>
          <button className="searchHit" onClick={() => pop("commands")}>
            Search {p.engine} or enter a URL<kbd>{mod} K</kbd>
          </button>
          {menu === "engines" && (
            <div className="float engineMenu">
              {engines.map((e) => (
                <button
                  key={e}
                  onClick={() => {
                    set({ engine: e });
                    pop("");
                  }}
                >
                  <Mark name={e} />
                  {e}
                  {p.engine === e && <Check size={15} />}
                </button>
              ))}
            </div>
          )}
        </div>
        {p.shortcuts && (
          <div className="pins">
            {p.pins.map((s) => (
              <div key={s}>
                <button title={s} onClick={() => go(s)}>
                  <span>
                    <Mark name={s} size={25} />
                  </span>
                  <em>{s}</em>
                </button>
                <Button
                  className="remove"
                  label={"Remove " + s}
                  onClick={() => set({ pins: toggle(p.pins, s) })}
                >
                  <X size={12} />
                </Button>
              </div>
            ))}
            {p.pins.length < 7 && (
              <div>
                <button onClick={() => pop("shortcut")}>
                  <span className="add">
                    <Plus size={23} />
                  </span>
                  <em>Add</em>
                </button>
              </div>
            )}
          </div>
        )}
      </div>
      <div className="foot">
        <span>
          {["Twilight", "Munnar"].includes(p.wallpaper) && (
            <>
              <MapPin size={14} />
              {p.wallpaper === "Twilight"
                ? "Western Ghats, India"
                : "Munnar, Kerala"}
            </>
          )}
        </span>
        <button className="glassButton" onClick={() => pop("custom")}>
          <SlidersHorizontal size={15} />
          Customize
        </button>
      </div>
    </div>
  );
}
export function Custom(ui: UI) {
  const { p, set, go, pop } = ui;
  return (
    <div className="float custom">
      <h2>
        Customize New Tab
        <Button label="Close customization" onClick={() => pop("")}>
          <X size={17} />
        </Button>
      </h2>
      <h3>Wallpaper</h3>
      <Wallpaper {...ui} />
      {(["clock", "format24", "greet", "shortcuts"] as const).map((key, i) => {
        const label = [
          "Show clock and date",
          "24-hour clock",
          "Personal greeting",
          "Show shortcuts",
        ][i];
        return (
          <Row name={label} key={key}>
            <Switch
              name={label}
              on={p[key]}
              change={(v) => set({ [key]: v })}
            />
          </Row>
        );
      })}
      {p.greet && (
        <input
          placeholder="Your name (optional)"
          aria-label="Greeting name"
          value={p.name}
          maxLength={24}
          onChange={(e) => set({ name: e.target.value })}
        />
      )}
      <button onClick={() => go("Appearance")} className="row">
        Appearance settings
        <ChevronRight size={15} />
      </button>
    </div>
  );
}
export function Privacy({ p, set, go, pop, site }: { site: string } & UI) {
  const host = domain(site);
  const [paused, pause] = useState(false);
  const current =
    host && Object.hasOwn(p.exceptions, host) ? p.exceptions[host] : p.protect;
  const apply = (v: string) => {
    pause(false);
    if (!host) return set({ protect: v });
    const next = { ...p.exceptions };
    if (v === p.protect) delete next[host];
    else next[host] = v;
    set({ exceptions: next });
  };
  return (
    <div className="float privacy">
      <h2>
        <Shield size={20} className="accent" />
        Privacy Protection
        <Button label="Close panel" onClick={() => pop("")}>
          <X size={17} />
        </Button>
      </h2>
      <div className="context">
        <strong>{host || "Default protection"}</strong>
        <small>
          {host
            ? "Site preference"
            : "Applies to example sites without exceptions"}
        </small>
      </div>
      <h3>Protection level</h3>
      {(host ? levels : levels.slice(0, 3)).map((s, i) => (
        <button
          key={s}
          role="radio"
          aria-checked={current === s}
          className="choice"
          onClick={() => apply(s)}
        >
          <i />
          <span>
            {i === 3 ? "Disabled for this website" : s}
            <small>
              {
                [
                  "Balance privacy and compatibility",
                  "Block more, with possible site issues",
                  "Choose what to block",
                  "Use the site without filtering",
                ][i]
              }
            </small>
          </span>
        </button>
      ))}
      {current === "Custom" && (
        <>
          {(["ads", "track"] as const).map((k, i) => (
            <Row key={k} name={i ? "Tracking Protection" : "Ad Blocking"}>
              <Switch name={k} on={p[k]} change={(v) => set({ [k]: v })} />
            </Row>
          ))}
        </>
      )}
      {host && current !== "Disabled" && (
        <Row name="Pause while panel is open">
          <Switch name="Pause protection" on={paused} change={pause} />
        </Row>
      )}
      <div className="notice">
        Design preview · {paused ? "Paused in this panel. " : ""}No requests are
        filtered. Blocking counts are unavailable.
      </div>
      <button className="row" onClick={() => go("Privacy Protection")}>
        Privacy &amp; Security
        <ChevronRight size={15} />
      </button>
    </div>
  );
}
export function Article({ page, go, p, set }: UI & { page: string }) {
  const tea = page === article;
  const next = tea ? journal : article;
  return (
    <div className="story scroll">
      <header>
        <div>
          <Mark name={article} size={21} />
          Field Notes
        </div>
        <span>Local sample page</span>
        <button onClick={() => set({ bookmarks: toggle(p.bookmarks, page) })}>
          <Bookmark
            size={16}
            fill={p.bookmarks.includes(page) ? "currentColor" : "none"}
          />
          {p.bookmarks.includes(page) ? "Saved" : "Save"}
        </button>
      </header>
      <main style={{ fontSize: p.zoom + "%" }}>
        <h4>THE WESTERN GHATS &nbsp; / &nbsp; {tea ? "01" : "02"}</h4>
        <h1>{page}</h1>
        <p>
          {tea
            ? "A walk through the tea gardens before the valley wakes up."
            : "Above the last bend in the road, the hills turn indigo."}
        </p>
        <img
          src={tea ? art.Munnar : art.Twilight}
          alt={
            tea
              ? "Tree above tea fields in the morning mist"
              : "Mountains at dusk"
          }
        />
        <div className="copy">
          {tea
            ? "By the time we found the footpath, the first bus had already gone. For a while we could still hear it changing gears, somewhere below the tea bushes. Then a narrow strip of sunlight crossed the path and the leaves began to shine."
            : "We stayed for the lights in the valley. They came on one by one, far enough apart that you could imagine the walk from one house to the next. Behind us, the tea stall owner was stacking the last glasses."}
          <button onClick={() => go(next)}>
            Next story &nbsp; / &nbsp; {next}
            <ArrowRight size={17} />
          </button>
        </div>
      </main>
    </div>
  );
}
export function LocalPage(
  ui: UI & { page: string; history: string[]; clear: () => void },
) {
  const { p, set, go, page, history, clear } = ui;
  const [q, query] = useState("");
  if (examples.includes(page)) return <Article {...ui} />;
  const saved = page === "Bookmarks",
    recent = page === "History",
    downloads = page === "Downloads",
    notes = page === "Quick Notes";
  const match = (saved ? p.bookmarks : recent ? history : examples).filter(
    (i) => i.toLowerCase().includes(q.toLowerCase()),
  );
  return (
    <div className="scroll library">
      <main>
        <h1>
          <Mark name={page} size={26} />
          {saved || recent || notes || downloads
            ? page
            : domain(page) || "Search preview"}
        </h1>
        {notes ? (
          <>
            <p>
              Local preview note · Shared across Spaces. Avoid sensitive
              information.
            </p>
            <textarea
              placeholder="Write a note…"
              aria-label="Quick Notes"
              value={p.note}
              maxLength={24000}
              onChange={(e) => set({ note: e.target.value })}
            />
          </>
        ) : downloads ? (
          <p>
            The preview does not download files. Your download list is empty.
          </p>
        ) : (
          <>
            {!saved && !recent ? (
              <>
                <div className="notice">
                  {domain(page)
                    ? address(page)
                    : p.engine + " · “" + page + "”"}
                  <br />
                  Offline demonstration. No website was loaded or search sent.
                </div>
                <h3>Try a local sample page</h3>
              </>
            ) : (
              <>
                <div className="listHead">
                  <label className="find">
                    <Search size={16} />
                    <input
                      placeholder={"Search " + page.toLowerCase()}
                      aria-label={"Search " + page.toLowerCase()}
                      value={q}
                      onChange={(e) => query(e.target.value)}
                    />
                  </label>
                  {recent && (
                    <button disabled={!history.length} onClick={clear}>
                      Clear list
                    </button>
                  )}
                </div>
                <p>
                  {saved
                    ? "Bookmarks are stored in this preview on your device."
                    : "This list lasts until you reload the preview."}
                </p>
              </>
            )}
            {match.map((s) => (
              <div className="row" key={s}>
                <button className="link" onClick={() => go(s)}>
                  <Mark name={s} size={20} />
                  <span>
                    {s}
                    <small>{address(s)}</small>
                  </span>
                  <ArrowUpRight size={15} />
                </button>
                {saved && (
                  <Button
                    label={"Delete " + s}
                    onClick={() => set({ bookmarks: toggle(p.bookmarks, s) })}
                  >
                    <Trash2 size={16} />
                  </Button>
                )}
              </div>
            ))}
            {!match.length && (
              <p>{q ? "No matches found." : "Nothing here yet."}</p>
            )}
          </>
        )}
      </main>
    </div>
  );
}
