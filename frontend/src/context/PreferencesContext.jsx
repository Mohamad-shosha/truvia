import { createContext, useCallback, useContext, useEffect, useMemo, useRef, useState } from 'react';
import { accountService, withDefaults } from '../services/accountService';
import { setDateFormat } from '../utils/format';

const THEME_KEY = 'truvia-theme';
const PreferencesContext = createContext(null);

const systemDark = () => !!window.matchMedia?.('(prefers-color-scheme: dark)').matches;
const resolveTheme = (mode) => (mode === 'system' ? (systemDark() ? 'dark' : 'light') : mode);

function writeTheme(theme) {
  document.documentElement.dataset.theme = theme;
  try {
    localStorage.setItem(THEME_KEY, theme);
  } catch {
    /* storage unavailable */
  }
}

/** Applies everything that changes how the whole workspace looks. */
function applyLook(p) {
  const root = document.documentElement.classList;
  root.toggle('fs-small', p.fontSize === 'small');
  root.toggle('fs-large', p.fontSize === 'large');
  root.toggle('reduce-motion', !!p.reduceMotion);
  root.toggle('hi-contrast', !!p.highContrast);
  setDateFormat(p.dateFormat);
}

/**
 * Loads the signed-in user's preferences and profile photo once for the workspace and keeps the page in step
 * with them (theme, font size, motion, contrast, date format).
 */
export function PreferencesProvider({ children }) {
  const [prefs, setPrefs] = useState(() => {
    const local = document.documentElement.dataset.theme === 'dark' ? 'dark' : 'light';
    return withDefaults({ theme: local });
  });
  const [loaded, setLoaded] = useState(false);
  const [avatarUrl, setAvatarUrl] = useState(null);
  const avatarRef = useRef(null);

  useEffect(() => {
    let alive = true;
    accountService
      .getPreferencesWithMeta()
      .then(({ prefs: p, saved }) => {
        if (!alive) return;
        const merged = withDefaults(p);
        // Until the user saves Settings once, the theme they picked on this device wins over the default.
        if (!saved) merged.theme = document.documentElement.dataset.theme === 'dark' ? 'dark' : 'light';
        setPrefs(merged);
        setLoaded(true);
      })
      .catch(() => alive && setLoaded(true));
    return () => {
      alive = false;
    };
  }, []);

  useEffect(() => {
    applyLook(prefs);
    writeTheme(resolveTheme(prefs.theme));
    if (prefs.theme !== 'system' || !window.matchMedia) return undefined;
    const mq = window.matchMedia('(prefers-color-scheme: dark)');
    const onChange = () => writeTheme(resolveTheme('system'));
    mq.addEventListener?.('change', onChange);
    return () => mq.removeEventListener?.('change', onChange);
  }, [prefs]);

  // Undo workspace-only classes when leaving (sign-out shows the sign-in page with defaults).
  useEffect(
    () => () => {
      applyLook(withDefaults({}));
      setDateFormat(null);
    },
    [],
  );

  const setAvatarBlob = useCallback((blob) => {
    if (avatarRef.current) URL.revokeObjectURL(avatarRef.current);
    avatarRef.current = blob ? URL.createObjectURL(blob) : null;
    setAvatarUrl(avatarRef.current);
  }, []);

  const refreshAvatar = useCallback(async () => {
    try {
      setAvatarBlob(await accountService.getAvatar());
    } catch {
      /* keep the placeholder */
    }
  }, [setAvatarBlob]);

  useEffect(() => {
    refreshAvatar();
    return () => {
      if (avatarRef.current) URL.revokeObjectURL(avatarRef.current);
    };
  }, [refreshAvatar]);

  /** Applies immediately, then saves. Resolves to the saved document; rejects (and rolls back) on failure. */
  const savePrefs = useCallback(
    async (next) => {
      const previous = prefs;
      const merged = withDefaults(next);
      setPrefs(merged);
      try {
        const saved = withDefaults(await accountService.savePreferences(merged));
        setPrefs(saved);
        return saved;
      } catch (err) {
        setPrefs(previous);
        throw err;
      }
    },
    [prefs],
  );

  const theme = resolveTheme(prefs.theme);
  const toggleTheme = useCallback(() => {
    const next = { ...prefs, theme: theme === 'dark' ? 'light' : 'dark' };
    savePrefs(next).catch(() => {
      // Offline or rejected: still honour the switch on this device.
      setPrefs(next);
    });
  }, [prefs, theme, savePrefs]);

  const value = useMemo(
    () => ({ prefs, loaded, savePrefs, theme, toggleTheme, avatarUrl, setAvatarBlob, refreshAvatar }),
    [prefs, loaded, savePrefs, theme, toggleTheme, avatarUrl, setAvatarBlob, refreshAvatar],
  );
  return <PreferencesContext.Provider value={value}>{children}</PreferencesContext.Provider>;
}

const FALLBACK = {
  prefs: withDefaults({}),
  loaded: false,
  savePrefs: async (p) => p,
  theme: 'light',
  toggleTheme: () => {},
  avatarUrl: null,
  setAvatarBlob: () => {},
  refreshAvatar: async () => {},
};

/** Preferences of the signed-in user; harmless defaults outside the workspace. */
export function usePreferences() {
  return useContext(PreferencesContext) || FALLBACK;
}
