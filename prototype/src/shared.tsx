import {
  BookOpen,
  Check,
  Clock3,
  Download,
  Globe,
  PenLine,
  Settings,
  Shield,
  Star,
  Trees,
  Mountain,
} from "lucide-react";
import { article, journal, engines, wallpapers } from "./model.ts";
import type { Prefs, Update } from "./model.ts";
import type { CSSProperties, ReactNode, ButtonHTMLAttributes } from "react";
declare global {
  const art: Record<string, string>;
}
export type UI = {
  p: Prefs;
  set: Update;
  go: (s: string) => void;
  pop: (s: string) => void;
  notify: (s: string) => void;
};
export const mod =
  typeof navigator === "undefined" || /Mac/.test(navigator.platform)
    ? "⌘"
    : "Ctrl";
export function Button({
  label,
  children,
  ...rest
}: ButtonHTMLAttributes<HTMLButtonElement> & { label: string }) {
  return (
    <button
      type="button"
      className="icon"
      aria-label={label}
      title={label}
      {...rest}
    >
      {children}
    </button>
  );
}
export function Row({
  name,
  hint,
  children,
}: {
  name: string;
  hint?: string;
  children?: ReactNode;
}) {
  return (
    <div className="row">
      <div>
        <strong>{name}</strong>
        {hint && <small>{hint}</small>}
      </div>
      {children}
    </div>
  );
}
export function Switch({
  name,
  on,
  change,
}: {
  name: string;
  on: boolean;
  change: (v: boolean) => void;
}) {
  return (
    <button
      type="button"
      aria-label={name}
      role="switch"
      aria-checked={on}
      className="switch"
      onClick={() => change(!on)}
    >
      <span />
    </button>
  );
}
export function Select({
  name,
  val,
  list,
  change,
}: {
  name: string;
  val: string;
  list: string[];
  change: (v: string) => void;
}) {
  return (
    <select
      aria-label={name}
      value={val}
      onChange={(e) => change(e.target.value)}
    >
      {list.map((v) => (
        <option key={v}>{v}</option>
      ))}
    </select>
  );
}
export function Mark({ name, size = 17 }: { name: string; size?: number }) {
  const icons: Record<string, ReactNode> = {
    Google: (
      <>
        <path
          fill="#4285f4"
          d="M23.6 12.3c0-.83-.08-1.62-.22-2.38H12v4.52h6.5a5.58 5.58 0 0 1-2.43 3.63v3h3.9c2.3-2.12 3.63-5.25 3.63-8.77Z"
        />
        <path
          fill="#34a853"
          d="M12 24c3.24 0 5.96-1.08 7.97-2.93l-3.9-3c-3.47 2.33-9.04 1.01-10.68-3.83h-4v3.06A12 12 0 0 0 12 24Z"
        />
        <path
          fill="#fbbc05"
          d="M5.39 14.24a7.2 7.2 0 0 1 0-4.48V6.7h-4a12 12 0 0 0 0 10.6Z"
        />
        <path
          fill="#ea4335"
          d="M12 4.68c1.85 0 3.53.64 4.82 1.87l3.5-3.44C18.15 1.08 15.35 0 12 0A12 12 0 0 0 1.39 6.7l4 3.06A7 7 0 0 1 12 4.68Z"
        />
      </>
    ),
    YouTube: (
      <>
        <rect x="0" y="3.7" width="24" height="16.6" rx="5" fill="#ff0033" />
        <path fill="white" d="M10 8v8l6.7-4Z" />
      </>
    ),
    Gmail: (
      <>
        <path fill="#4285f4" d="M0 5Q0 1 4 4l1 1v16H2q-2 0-2-2Z" />
        <path fill="#34a853" d="M24 5Q24 1 20 4l-1 1v16h3q2 0 2-2Z" />
        <path fill="#ea4335" d="M0 5Q0 1 4 4l8 6 8-6q4-3 4 1v2L12 16 0 7Z" />
        <path fill="#fbbc04" d="M24 5q0-4-4-1l-1 1v6l5-4Z" />
        <path fill="#c5221f" d="M0 5Q0 1 4 4l1 1v6L0 7Z" />
      </>
    ),
    Drive: (
      <>
        <path fill="#0f9d58" d="M0 16 8 2h7L3.5 22Z" />
        <path fill="#4285f4" d="M0 16h24l-3.5 6h-17Z" />
        <path fill="#fbbc04" d="M8 2h8l8 14h-8Z" />
        <path fill="#1967d2" d="M16 16h8l-3.5 6Z" />
        <path fill="#006d41" d="M0 16h7l-3.5 6Z" />
      </>
    ),
    Figma: (
      <>
        <circle cx="8" cy="20" r="4" fill="#0acf83" />
        <path d="M12 16H8a4 4 0 0 1 0-8h4Z" fill="#a259ff" />
        <circle cx="16" cy="12" r="4" fill="#1abcfe" />
        <path d="M12 8H8a4 4 0 0 1 0-8h4Z" fill="#f24e1e" />
        <path d="M12 0h4a4 4 0 0 1 0 8h-4Z" fill="#ff7262" />
      </>
    ),
    Spotify: (
      <>
        <circle cx="12" cy="12" r="12" fill="#1ed760" />
        <g fill="none" stroke="#111" strokeLinecap="round">
          <path d="M5 8q8-2.6 14.5 1.1" strokeWidth="2.1" />
          <path d="M5.8 12q7-2.2 12.5 1.1" strokeWidth="1.8" />
          <path d="M6.4 15.7q6-1.7 10.7 1" strokeWidth="1.6" />
        </g>
      </>
    ),
  };
  if (Object.hasOwn(icons, name))
    return (
      <svg viewBox="0 0 24 24" width={size} height={size} aria-hidden="true">
        {icons[name]}
      </svg>
    );
  if (name === "New Tab")
    return <img alt="" width={size} src={size <= 17 ? art.small : art.tiger} />;
  const list: Record<string, typeof Globe> = {
    [article]: Trees,
    [journal]: Mountain,
    Settings,
    Bookmarks: Star,
    History: Clock3,
    Downloads: Download,
    "Quick Notes": PenLine,
    "Privacy Protection": Shield,
    "Reading List": BookOpen,
  };
  const Icon = Object.hasOwn(list, name) ? list[name] : Globe;
  return (
    <Icon
      size={size}
      color={
        name === article ? "#54a582" : name === journal ? "#879dfa" : undefined
      }
    />
  );
}
export function background(p: Prefs): CSSProperties {
  const src = p.wallpaper === "Custom" ? p.custom : art[p.wallpaper];
  return src
    ? { backgroundImage: 'url("' + src + '")' }
    : { backgroundColor: p.wallpaper === "Ocean" ? "#143652" : "#24252c" };
}
export function Wallpaper({ p, set, notify }: UI) {
  return (
    <>
      <div className="samples">
        {[...wallpapers, ...(p.custom ? ["Custom"] : [])].map((n) => (
          <button
            key={n}
            aria-label={n}
            title={n}
            aria-pressed={p.wallpaper === n}
            style={background({ ...p, wallpaper: n })}
            onClick={() => set({ wallpaper: n })}
          >
            {p.wallpaper === n && <Check size={17} />}
          </button>
        ))}
      </div>
      <label className="upload">
        Choose local image
        <input
          aria-label="Choose local image"
          type="file"
          accept="image/png,image/jpeg,image/webp"
          onChange={(e) => {
            const f = e.currentTarget.files?.[0];
            e.currentTarget.value = "";
            if (!f) return;
            if (f.size > 1800000 || !/^image\/(png|jpeg|webp)$/.test(f.type))
              return notify("Use a PNG, JPEG or WebP under 1.8 MB.");
            const reader = new FileReader();
            reader.onload = () => {
              const img = new Image();
              img.onload = () => set({ custom: img.src, wallpaper: "Custom" });
              img.onerror = () => notify("Cannot read this image.");
              img.src = String(reader.result);
            };
            reader.onerror = () => notify("Image could not be read.");
            reader.readAsDataURL(f);
          }}
        />
      </label>
      {p.custom && (
        <button
          className="subtle"
          onClick={() =>
            set({
              custom: "",
              wallpaper: p.wallpaper === "Custom" ? "Twilight" : p.wallpaper,
            })
          }
        >
          Remove custom image
        </button>
      )}
      {(["dim", "blur"] as const).map((k, i) => (
        <Row key={k} name={i ? "Blur" : "Dimming"}>
          <input
            type="range"
            aria-label={i ? "Blur" : "Dimming"}
            min="0"
            max={i ? 20 : 80}
            value={p[k]}
            onChange={(e) => set({ [k]: +e.target.value })}
          />
        </Row>
      ))}
    </>
  );
}
export function Engine({ p, set }: UI) {
  return (
    <Row name="Search engine" hint="Shown in the offline demo">
      <Select
        name="Search engine"
        val={p.engine}
        list={engines}
        change={(engine) => set({ engine })}
      />
    </Row>
  );
}
