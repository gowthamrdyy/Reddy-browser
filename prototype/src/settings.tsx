import { useState } from "react";
import {
  Settings2,
  Palette,
  SquarePlus,
  Search,
  PanelsTopLeft,
  Layers,
  Shield,
  ShieldOff,
  SlidersHorizontal,
  UserRound,
  KeyRound,
  Download,
  Puzzle,
  Gauge,
  Keyboard,
  Languages,
  Accessibility,
  Monitor,
  ArrowLeftRight,
  RotateCcw,
  Info,
  Check,
  ChevronRight,
  PanelLeft,
  Rows2,
  Sun,
  Moon,
  Contrast,
  Blend,
  MonitorCog,
} from "lucide-react";
import { defaults, themes, levels, accents } from "./model.ts";
import { Switch, Row, Select, Wallpaper, Engine, mod } from "./shared.tsx";
import type { UI } from "./shared.tsx";
import type { ReactNode } from "react";
export const sections = [
  "General",
  "Appearance",
  "New Tab",
  "Search Engine",
  "Tabs & Windows",
  "Spaces",
  "Privacy & Security",
  "Ad Blocking",
  "Site Permissions",
  "Profiles",
  "Passwords & Autofill",
  "Downloads",
  "Extensions",
  "Performance",
  "Keyboard Shortcuts",
  "Languages",
  "Accessibility",
  "System",
  "Import & Export",
  "Reset Settings",
  "About Reddy",
];
const icons = [
  Settings2,
  Palette,
  SquarePlus,
  Search,
  PanelsTopLeft,
  Layers,
  Shield,
  ShieldOff,
  SlidersHorizontal,
  UserRound,
  KeyRound,
  Download,
  Puzzle,
  Gauge,
  Keyboard,
  Languages,
  Accessibility,
  Monitor,
  ArrowLeftRight,
  RotateCcw,
  Info,
];
const appearanceIcons = [MonitorCog, Sun, Moon, Contrast, Blend];
export function SettingsPage(
  ui: UI & { section: string; select: (name: string) => void },
) {
  const { p, set, section, select, go, pop } = ui;
  const [q, query] = useState(""),
    [reset, confirm] = useState(false);
  const check = (
    key:
      | "side"
      | "home"
      | "greet"
      | "ads"
      | "track"
      | "bar"
      | "right"
      | "compact"
      | "shortcuts"
      | "clock"
      | "suggest"
      | "format24"
      | "reduce"
      | "opaque",
    name: string,
    hint?: string,
  ) => (
    <Row name={name} hint={hint}>
      <Switch name={name} on={p[key]} change={(v) => set({ [key]: v })} />
    </Row>
  );
  const jump = (dest: string, name = dest) => (
    <button className="row" onClick={() => go(dest)}>
      {name}
      <ChevronRight size={16} />
    </button>
  );
  const later = (text: string) => (
    <Row name="Native browser required" hint={text} />
  );
  const choices = (
    <div className="themeGrid">
      {themes.map((t, i) => {
        const Icon = appearanceIcons[i];
        return (
          <button
            key={t}
            aria-pressed={p.theme === t}
            onClick={() => set({ theme: t })}
          >
            <span className={"mini mini" + i}>
              <span />
              <i />
              {p.theme === t && (
                <b>
                  <Check size={12} />
                </b>
              )}
            </span>
            <em>
              <Icon size={14} />
              {t}
            </em>
          </button>
        );
      })}
    </div>
  );
  const layout = (
    <Row name="Tab layout" hint="Keep your open tabs on top or to the side.">
      <div className="segment">
        {["Horizontal", "Vertical"].map((s, i) => (
          <button
            aria-pressed={p.side === !!i}
            key={s}
            onClick={() => set({ side: !!i, collapsed: false })}
          >
            {i ? <PanelLeft size={15} /> : <Rows2 size={15} />}
            {s}
          </button>
        ))}
      </div>
    </Row>
  );
  const categories: [string, ReactNode][][] = [
    [
      [
        "Browser",
        <>
          <Row name="Reddy Browser" hint="0.1.0 · Local design prototype" />
          {jump("New Tab")}
          {jump("Bookmarks")}
          {jump("History")}
        </>,
      ],
      ["Toolbar", check("home", "Show Home button")],
    ],
    [
      ["Theme", choices],
      [
        "Accent color",
        <Row
          name="Accent color"
          hint="Used for selections and active controls."
        >
          <div className="colors">
            {accents.map((v, i) => (
              <button
                key={v}
                aria-label={["Crimson", "Blue", "Lavender", "Mint", "Amber"][i]}
                aria-pressed={p.accent === v}
                style={{ background: v }}
                onClick={() => set({ accent: v })}
              >
                {p.accent === v && <Check size={15} />}
              </button>
            ))}
          </div>
        </Row>,
      ],
      [
        "Layout",
        <>
          {layout}
          {p.side && check("right", "Sidebar on the right")}
          {check("bar", "Show bookmarks bar")}
          {check("compact", "Compact toolbar")}
        </>,
      ],
      [
        "Effects",
        <>
          {check("reduce", "Reduce motion")}
          {check("opaque", "Reduce transparency")}
        </>,
      ],
    ],
    [
      ["Wallpaper", <Wallpaper {...ui} />],
      [
        "Homepage",
        <>
          {check("clock", "Show clock and date")}
          {check("format24", "24-hour clock")}
          {check("shortcuts", "Show shortcuts")}
          {check("greet", "Show greeting")}
          <Row name="Display name">
            <input
              aria-label="Display name"
              placeholder="Optional"
              value={p.name}
              maxLength={24}
              onChange={(e) => set({ name: e.target.value })}
            />
          </Row>
        </>,
      ],
    ],
    [
      [
        "Search",
        <>
          <Engine {...ui} />
          {check(
            "suggest",
            "Show suggestions",
            "Matches open tabs, local examples and bookmarks only.",
          )}
        </>,
      ],
    ],
    [
      [
        "Organization",
        <>
          {layout}
          {check("compact", "Compact toolbar")}
          <Row
            name="Tab order"
            hint="Drag tabs to reorder them. Alt + Left or Right on a tab moves it one position."
          />
        </>,
      ],
    ],
    [
      [
        "Workspaces",
        <>
          {p.spaceNames.map((s) => (
            <Row key={s} name={s} hint="Shared preferences and bookmarks" />
          ))}
          <button className="row" onClick={() => pop("spaces")}>
            Manage Spaces
            <ChevronRight size={16} />
          </button>
        </>,
      ],
    ],
    [
      [
        "Protection preview",
        <>
          <Row
            name="Privacy Protection"
            hint="This preview cannot filter network traffic."
          >
            <Select
              name="Protection level"
              list={levels.slice(0, 3)}
              val={p.protect}
              change={(protect) => set({ protect })}
            />
          </Row>
          <button className="row" onClick={() => select("Ad Blocking")}>
            Ad Blocking
            <ChevronRight size={16} />
          </button>
        </>,
      ],
      [
        "Site exceptions",
        <>
          {Object.keys(p.exceptions).length === 0 && (
            <Row name="No exceptions" />
          )}
          {Object.entries(p.exceptions).map(([k, v]) => (
            <Row name={k} hint={v} key={k}>
              <button
                className="subtle"
                onClick={() => {
                  let exceptions = { ...p.exceptions };
                  delete exceptions[k];
                  set({ exceptions });
                }}
              >
                Remove
              </button>
            </Row>
          ))}
        </>,
      ],
    ],
    [
      [
        "Custom protection",
        <>
          <Row
            name="Simulation only"
            hint="These preferences apply to Custom in the design preview."
          />
          {check("ads", "Ad Blocking")}
          {check("track", "Tracking Protection")}
        </>,
      ],
    ],
    [
      [
        "Permissions",
        later(
          "Camera, microphone, clipboard and location permissions remain with your current browser.",
        ),
      ],
    ],
    [
      [
        "Local profile",
        <>
          <Row name="Display name">
            <input
              aria-label="Profile name"
              maxLength={24}
              value={p.name}
              placeholder="Personal"
              onChange={(e) => set({ name: e.target.value })}
            />
          </Row>
          {later(
            "The preview shares local storage across Spaces. Separate profiles will isolate site data.",
          )}
        </>,
      ],
    ],
    [
      [
        "Credentials",
        later(
          "This preview does not accept or save passwords, payment details or autofill data.",
        ),
      ],
    ],
    [
      [
        "Download manager",
        <>
          {jump("Downloads")}
          {later("No files are transferred in the preview.")}
        </>,
      ],
    ],
    [
      [
        "Extension management",
        later(
          "Extension installation and store integration need separate compatibility testing.",
        ),
      ],
    ],
    [
      [
        "Memory Saver",
        later(
          "Tab suspension and power consumption must be measured in the native application.",
        ),
      ],
    ],
    [
      [
        "Preview shortcuts",
        <>
          {[
            ["Command Bar", mod + " K"],
            ["Address bar", "F6"],
            ["New Tab", "Alt + T"],
            ["Close Tab", "Alt + W"],
            ["Toggle sidebar", "Alt + B"],
            ["Bookmark", "Alt + D"],
            ["Next tab", "Alt + ]"],
            ["Dismiss", "Esc"],
          ].map(([name, keys]) => (
            <Row key={name} name={name}>
              <kbd>{keys}</kbd>
            </Row>
          ))}
          <Row
            name="Host browser shortcuts"
            hint="Your browser may intercept shortcuts. Use the equivalent on-screen buttons. A shortcut editor is planned."
          />
        </>,
      ],
    ],
    [
      [
        "Language",
        <Row name="Display language" hint="The first design uses English." />,
      ],
    ],
    [
      [
        "Display",
        <>
          {check("reduce", "Reduce motion")}
          {check("opaque", "Reduce transparency")}
          <Row name="Reading text size">
            <Select
              name="Reading text size"
              list={["100%", "115%", "130%"]}
              val={p.zoom + "%"}
              change={(v) => set({ zoom: parseInt(v) })}
            />
          </Row>
        </>,
      ],
    ],
    [
      [
        "Platform integration",
        later(
          "Default browser registration, native window controls and system credentials are unavailable here.",
        ),
      ],
    ],
    [
      [
        "Bookmarks",
        <Row
          name="Copy bookmark list"
          hint="Copies titles and addresses as local text."
        >
          <button
            className="subtle"
            disabled={!p.bookmarks.length}
            onClick={async () => {
              try {
                await navigator.clipboard.writeText(p.bookmarks.join("\n"));
                ui.notify("Bookmarks copied");
              } catch {
                ui.notify("Clipboard unavailable");
              }
            }}
          >
            Copy
          </button>
        </Row>,
      ],
      [
        "Migration",
        later("HTML import and profile migration require the browser build."),
      ],
    ],
    [
      [
        "Appearance defaults",
        <Row
          name="Reset appearance"
          hint="Keeps your bookmarks, notes, wallpaper and Spaces."
        >
          <button
            className="subtle"
            onClick={() => {
              if (!reset) return confirm(true);
              set({
                theme: defaults.theme,
                accent: defaults.accent,
                side: false,
                right: false,
                compact: false,
                home: false,
                bar: false,
                reduce: false,
                opaque: false,
              });
              confirm(false);
              ui.notify("Appearance reset");
            }}
          >
            {reset ? "Confirm reset" : "Reset"}
          </button>
        </Row>,
      ],
    ],
    [
      [
        "Reddy Browser",
        <div className="about">
          <img src={art.tiger} width="64" alt="Crimson tiger" />
          <h2>Reddy</h2>
          <p>Simple. Private. Yours.</p>
          <p>0.1.0 · Offline design prototype</p>
          <small>Created by Gowtham Sree Charan Reddy</small>
        </div>,
      ],
      [
        "Preview limitations",
        <Row
          name="No browser engine attached"
          hint="Sites, navigation and protection settings are demonstrations. Only use sample data."
        />,
      ],
    ],
  ];
  const index = Math.max(0, sections.indexOf(section));
  const find = q.trim().toLowerCase();
  const matches = sections.map((s, i) =>
    [
      s,
      ...categories[i].map((c) => c[0]),
      [
        "home toolbar",
        "sidebar horizontal vertical accent color compact bookmarks transparency motion theme glass dark light midnight",
        "clock date greeting display name wallpaper dim blur shortcut",
        "suggestions google duckduckgo bing",
        "horizontal vertical compact",
        "workspace",
        "exceptions privacy protection",
        "tracking protection",
        "camera microphone location clipboard",
        "display name",
        "credentials payment",
        "files",
        "store",
        "memory",
        "keys command",
        "english",
        "reading text size motion transparency",
        "default",
        "copy bookmarks",
        "appearance defaults",
        "version",
      ][i],
    ]
      .join(" ")
      .toLowerCase()
      .includes(find),
  );
  const choose = (i: number) => {
    query("");
    select(sections[i]);
    confirm(false);
  };
  return (
    <div className="settings">
      <aside>
        <h1>
          <img src={art.tiger} width="28" alt="" />
          Settings
        </h1>
        <label className="find">
          <Search size={16} />
          <input
            type="search"
            value={q}
            aria-label="Search settings"
            placeholder="Search settings"
            onChange={(e) => query(e.target.value)}
            onKeyDown={(e) => {
              if (e.key === "Enter" && matches.includes(true))
                choose(matches.indexOf(true));
            }}
          />
        </label>
        <nav>
          {sections.map((s, i) => {
            const Icon = icons[i];
            return (
              matches[i] && (
                <button
                  key={s}
                  aria-current={i === index ? "page" : undefined}
                  onClick={() => choose(i)}
                >
                  <Icon size={16} />
                  {s}
                </button>
              )
            );
          })}
        </nav>
      </aside>
      <div className="scroll" key={find ? "query" : index}>
        <div className="settingsContent">
          <h1>{find ? "Search results" : sections[index]}</h1>
          {find ? (
            <div className="box">
              {matches.includes(true) ? (
                sections.map(
                  (s, i) =>
                    matches[i] && (
                      <button key={s} className="row" onClick={() => choose(i)}>
                        {s}
                        <ChevronRight size={16} />
                      </button>
                    ),
                )
              ) : (
                <Row
                  name="No matching settings"
                  hint="Try “clock”, “tabs” or “theme”."
                />
              )}
            </div>
          ) : (
            categories[index].map(([title, content]) => (
              <section key={title}>
                <h3>{title}</h3>
                <div className={title === "Theme" ? "" : "box"}>{content}</div>
              </section>
            ))
          )}
        </div>
      </div>
    </div>
  );
}
