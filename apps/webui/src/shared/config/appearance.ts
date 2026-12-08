import type { ChipOption } from "@/shared/types";
import { ThemeMode, ThemePack } from "./enums";
import { MD3_CUSTOM_ID, THEME_DEFAULTS } from "./theme";

export const THEME_MODE_PRESETS: ChipOption[] = [
  { id: ThemeMode.Light, l: "webui.appearance.theme_mode.light" },
  { id: ThemeMode.Dark, l: "webui.appearance.theme_mode.dark" },
  { id: ThemeMode.System, l: "webui.appearance.theme_mode.system" },
];

export const PACK_PRESETS: ChipOption[] = [
  { id: ThemePack.Default, l: "webui.appearance.theme_pack.default" },
  { id: ThemePack.Md3, l: "webui.appearance.theme_pack.md3" },
  { id: ThemePack.Miuix, l: "webui.appearance.theme_pack.miuix" },
];

export const MD3_SEED_PRESETS: ChipOption[] = [
  { id: THEME_DEFAULTS.md3Seed, l: "webui.appearance.md3_seed.purple" },
  { id: "#0D9488", l: "webui.appearance.md3_seed.teal" },
  { id: "#1B6EF3", l: "webui.appearance.md3_seed.blue" },
  { id: "#E11D48", l: "webui.appearance.md3_seed.rose" },
  { id: "#D97706", l: "webui.appearance.md3_seed.orange" },
  { id: "#059669", l: "webui.appearance.md3_seed.green" },
  { id: MD3_CUSTOM_ID, l: "webui.appearance.md3_seed.custom" },
];

export const DEFAULT_ACCENTS: Record<
  string,
  { label: string; light: string; dark: string }
> = {
  teal: { label: "webui.appearance.accent.teal", light: "#0D9488", dark: "#2DD4BF" },
  ocean: { label: "webui.appearance.accent.ocean", light: "#0284C7", dark: "#38BDF8" },
  violet: { label: "webui.appearance.accent.violet", light: "#7C3AED", dark: "#A78BFA" },
  amber: { label: "webui.appearance.accent.amber", light: "#D97706", dark: "#FBBF24" },
  rose: { label: "webui.appearance.accent.rose", light: "#E11D48", dark: "#FB7185" },
  forest: { label: "webui.appearance.accent.forest", light: "#059669", dark: "#34D399" },
};
