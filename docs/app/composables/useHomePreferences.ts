import type { HomeMode, HomeTheme } from "../data/home";

const THEME_STORAGE_KEY = "qsc-docs-home-theme";
const MODE_STORAGE_KEY = "qsc-docs-home-mode";

const VALID_THEMES: readonly HomeTheme[] = ["organic", "telemetry", "kawaii"];
const VALID_MODES: readonly HomeMode[] = ["full", "compact"];

function isHomeTheme(value: string | null): value is HomeTheme {
  return value !== null && (VALID_THEMES as readonly string[]).includes(value);
}

function isHomeMode(value: string | null): value is HomeMode {
  return value !== null && (VALID_MODES as readonly string[]).includes(value);
}

export function useHomePreferences() {
  const theme = useState<HomeTheme>("qsc-home-theme", () => "organic");
  const mode = useState<HomeMode>("qsc-home-mode", () => "full");
  const hydrated = useState<boolean>("qsc-home-prefs-hydrated", () => false);

  const setTheme = (next: HomeTheme) => {
    theme.value = next;
    if (import.meta.client) {
      try {
        window.localStorage.setItem(THEME_STORAGE_KEY, next);
      } catch {
        // Ignore storage quota or private-mode restrictions.
      }
    }
  };

  const setMode = (next: HomeMode) => {
    mode.value = next;
    if (import.meta.client) {
      try {
        window.localStorage.setItem(MODE_STORAGE_KEY, next);
      } catch {
        // Ignore storage quota or private-mode restrictions.
      }
    }
  };

  onMounted(() => {
    if (hydrated.value) return;
    hydrated.value = true;

    const params = new URLSearchParams(window.location.search);
    const queryTheme = params.get("theme");
    const queryMode = params.get("mode");

    let savedTheme: string | null = null;
    let savedMode: string | null = null;
    try {
      savedTheme = window.localStorage.getItem(THEME_STORAGE_KEY);
      savedMode = window.localStorage.getItem(MODE_STORAGE_KEY);
    } catch {
      // Ignore storage access errors.
    }

    if (isHomeTheme(queryTheme)) {
      setTheme(queryTheme);
    } else if (isHomeTheme(savedTheme)) {
      theme.value = savedTheme;
    }

    if (isHomeMode(queryMode)) {
      setMode(queryMode);
    } else if (isHomeMode(savedMode)) {
      mode.value = savedMode;
    }
  });

  return {
    theme,
    mode,
    setTheme,
    setMode,
  };
}
