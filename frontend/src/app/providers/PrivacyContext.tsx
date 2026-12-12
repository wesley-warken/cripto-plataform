import { createContext, useContext, useState, type ReactNode } from 'react';

const PRIVACY_STORAGE_KEY = 'bitkryn.privacyMode';

interface PrivacyContextValue {
  privacyMode: boolean;
  togglePrivacyMode: () => void;
}

const PrivacyContext = createContext<PrivacyContextValue | null>(null);

function readStoredPrivacy(): boolean {
  if (typeof window === 'undefined') {
    return false;
  }
  try {
    return window.localStorage.getItem(PRIVACY_STORAGE_KEY) === 'true';
  } catch {
    return false;
  }
}

export function PrivacyProvider({ children }: { children: ReactNode }) {
  const [privacyMode, setPrivacyMode] = useState<boolean>(readStoredPrivacy);

  const togglePrivacyMode = () => {
    setPrivacyMode((prev) => {
      const next = !prev;
      try {
        window.localStorage.setItem(PRIVACY_STORAGE_KEY, String(next));
      } catch {
        // Ignore restricted storage.
      }
      return next;
    });
  };

  return (
    <PrivacyContext.Provider value={{ privacyMode, togglePrivacyMode }}>
      {children}
    </PrivacyContext.Provider>
  );
}

export function usePrivacy(): PrivacyContextValue {
  const ctx = useContext(PrivacyContext);
  if (!ctx) {
    throw new Error('usePrivacy deve ser usado dentro de PrivacyProvider.');
  }
  return ctx;
}
