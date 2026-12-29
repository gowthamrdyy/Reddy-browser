export const themes = ["System", "Light", "Dark", "Midnight", "Glass"];
export const accents = ["#b42342", "#3768ce", "#7054c5", "#187761", "#a86217"];
export const wallpapers = ["Twilight", "Munnar", "Ocean", "Graphite"];
export const engines = ["Google", "DuckDuckGo", "Bing", "Brave"];
export const levels = ["Standard", "Strict", "Custom", "Disabled"];
export const stations = [
  "New Tab",
  "Settings",
  "Bookmarks",
  "History",
  "Downloads",
  "Quick Notes",
  "Privacy Protection",
  "Appearance",
];
export const article = "Munnar in the mist",
  journal = "The blue hour";
export const examples = [article, journal];
export const defaults = {
  theme: "Glass",
  accent: accents[0],
  side: false,
  collapsed: false,
  right: false,
  compact: false,
  wallpaper: "Twilight",
  custom: "",
  dim: 12,
  blur: 0,
  clock: true,
  format24: true,
  shortcuts: true,
  name: "",
  greet: false,
  engine: "Google",
  suggest: true,
  home: false,
  bar: false,
  reduce: false,
  opaque: false,
  protect: "Standard",
  ads: true,
  track: true,
  exceptions: {} as Record<string, string>,
  bookmarks: [article],
  pins: ["YouTube", "Gmail", "Drive", "Figma", "Spotify"],
  note: "",
  spaceNames: ["Personal", "College"],
  zoom: 100,
};
export type Prefs = typeof defaults;
export type Update = (patch: Partial<Prefs>) => void;
export type Tab = { id: number; stack: string[]; index: number; space: string };
export function page(t: Tab) {
  return t.stack[t.index];
}
export function visit(t: Tab, dest: string): Tab {
  if (dest === page(t)) return t;
  return {
    ...t,
    stack: [...t.stack.slice(0, t.index + 1), dest],
    index: t.index + 1,
  };
}
export function tab(id: number, dest = "New Tab", space = "Personal"): Tab {
  return { id, stack: [dest], index: 0, space };
}
export function reorder(tabs: Tab[], from: number, to: number) {
  const next = [...tabs],
    a = next.findIndex((t) => t.id === from),
    b = next.findIndex((t) => t.id === to);
  if (a >= 0 && b >= 0 && tabs[a].space === tabs[b].space)
    next.splice(b, 0, ...next.splice(a, 1));
  return next;
}
export function closeTab(
  tabs: Tab[],
  active: number,
  id: number,
  spare: number,
) {
  let next = tabs.filter((t) => t.id !== id);
  const old = tabs.find((t) => t.id === id);
  const remaining = next.filter((t) => t.space === old?.space);
  if (old && !remaining.length) {
    const fresh = tab(spare, "New Tab", old.space);
    next.push(fresh);
    remaining.push(fresh);
  }
  const position = tabs
    .filter((t) => t.space === old?.space)
    .findIndex((t) => t.id === id);
  return {
    tabs: next,
    active:
      id === active
        ? ((remaining[position] ?? remaining.at(-1))?.id ?? active)
        : active,
  };
}
export const localKey = "reddy.preview.1";
export function load(): Prefs {
  try {
    const value = JSON.parse(localStorage.getItem(localKey) || "{}");
    const opts = { ...defaults };
    for (const [k, v] of Object.entries(defaults)) {
      const item = value[k];
      if (
        Array.isArray(v)
          ? Array.isArray(item) && item.every((x) => typeof x === "string")
          : item !== null && typeof v === typeof item
      )
        Object.assign(opts, { [k]: item });
    }
    if (
      !/^data:image\/(png|jpeg|webp);base64,[A-Za-z0-9+/=]+$/.test(opts.custom)
    )
      opts.custom = "";
    if (!engines.includes(opts.engine)) opts.engine = defaults.engine;
    return opts;
  } catch {
    return { ...defaults };
  }
}
export const sites: Record<string, string> = {
  YouTube: "youtube.com",
  Drive: "drive.google.com",
  Spotify: "open.spotify.com",
  Gmail: "mail.google.com",
  Figma: "figma.com",
  [article]: "fieldnotes.example/munnar",
  [journal]: "fieldnotes.example/twilight",
};
export function address(s: string) {
  if (s === "New Tab") return "";
  if (stations.includes(s))
    return "reddy://" + s.toLowerCase().replaceAll(" ", "-");
  return Object.hasOwn(sites, s) ? "https://" + sites[s] : s;
}
export function interpret(input: string) {
  const v = input.trim();
  return (
    [...stations, ...Object.keys(sites)].find((s) =>
      [address(s), s, sites[s]].some(
        (item) => item?.toLowerCase() === v.toLowerCase(),
      ),
    ) || v
  );
}
export function domain(s: string) {
  try {
    const u = new URL(
      /^https?:\/\//i.test(address(s)) ? address(s) : "https://" + address(s),
    );
    if (
      !stations.includes(s) &&
      !address(s).includes(" ") &&
      u.hostname.includes(".")
    )
      return u.hostname;
  } catch {}
  return "";
}
export function toggle(xs: string[], s: string) {
  return xs.includes(s) ? xs.filter((x) => x !== s) : [...xs, s];
}
