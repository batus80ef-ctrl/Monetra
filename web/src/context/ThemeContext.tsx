import React, { createContext, useContext, useEffect, useState } from 'react';
import { flushSync } from 'react-dom';
import { ThemeMode } from '../types';
import { api } from '../api';

interface ThemeContextValue {
  theme: ThemeMode;
  isDark: boolean;
  privacyMode: boolean;
  toggleTheme: (e?: React.MouseEvent) => void;
  setTheme: (mode: ThemeMode) => void;
  togglePrivacy: () => void;
}

const ThemeContext = createContext<ThemeContextValue>({
  theme: 'DARK',
  isDark: true,
  privacyMode: false,
  toggleTheme: () => {},
  setTheme: () => {},
  togglePrivacy: () => {},
});

export function ThemeProvider({
  initialTheme = 'DARK',
  children,
}: {
  initialTheme?: ThemeMode;
  children: React.ReactNode;
}) {
  const [theme, setThemeState] = useState<ThemeMode>(initialTheme);
  const [privacyMode, setPrivacyMode] = useState(false);

  useEffect(() => {
    setThemeState(initialTheme);
  }, [initialTheme]);

  useEffect(() => {
    const root = document.documentElement;
    if (theme === 'DARK') {
      root.classList.add('dark');
      document.body.style.backgroundColor = '#050811';
      document.body.style.color = '#F8FAFC';
    } else {
      root.classList.remove('dark');
      document.body.style.backgroundColor = '#F8FAFC';
      document.body.style.color = '#0F172A';
    }
  }, [theme]);

  const setTheme = (mode: ThemeMode) => {
    setThemeState(mode);
    api.setThemeMode(mode).catch(() => {});
  };

  const toggleTheme = (e?: React.MouseEvent) => {
    const next: ThemeMode = theme === 'DARK' ? 'LIGHT' : 'DARK';
    const doc = document as Document & {
      startViewTransition?: (cb: () => void) => { ready: Promise<void> };
    };

    if (!doc.startViewTransition || window.matchMedia('(prefers-reduced-motion: reduce)').matches) {
      setTheme(next);
      return;
    }

    const x = e ? e.clientX : window.innerWidth - 60;
    const y = e ? e.clientY : 32;
    const maxRadius = Math.hypot(
      Math.max(x, window.innerWidth - x),
      Math.max(y, window.innerHeight - y)
    );

    const transition = doc.startViewTransition(() => {
      flushSync(() => {
        setThemeState(next);
      });
    });

    api.setThemeMode(next).catch(() => {});

    transition.ready
      .then(() => {
        document.documentElement.animate(
          {
            clipPath: [
              `circle(0px at ${x}px ${y}px)`,
              `circle(${maxRadius}px at ${x}px ${y}px)`,
            ],
          },
          {
            duration: 480,
            easing: 'cubic-bezier(0.22, 1, 0.36, 1)',
            pseudoElement: '::view-transition-new(root)',
          }
        );
      })
      .catch(() => {});
  };

  const togglePrivacy = () => setPrivacyMode((p) => !p);

  return (
    <ThemeContext.Provider
      value={{
        theme,
        isDark: theme === 'DARK',
        privacyMode,
        toggleTheme,
        setTheme,
        togglePrivacy,
      }}
    >
      {children}
    </ThemeContext.Provider>
  );
}

export function useTheme() {
  return useContext(ThemeContext);
}
