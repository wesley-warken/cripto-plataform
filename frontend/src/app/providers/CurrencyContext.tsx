import {
  createContext,
  useCallback,
  useContext,
  useEffect,
  useRef,
  useState,
  type ReactNode,
} from 'react';
import { platformApi } from '@/shared/api/client';
import type { ActiveModulePreferenceKey, CurrencyCode } from '@/shared/api/types';
import { DEFAULT_CURRENCY, normalizeCurrencyCode } from '@/shared/utils/quoteLink';

const CURRENCY_STORAGE_KEY = 'bitkryn.preferredCurrency';
const TIMEZONE_STORAGE_KEY = 'bitkryn.displayTimezone';
const DEFAULT_TIMEZONE = 'America/Sao_Paulo';

export interface CurrencyContextValue {
  currency: CurrencyCode;
  displayTimezone: string;
  lastActiveModule: ActiveModulePreferenceKey;
  isSyncing: boolean;
  storageRestricted: boolean;
  storageNoticePtBr: string | null;
  setCurrency: (nextCurrency: CurrencyCode) => Promise<void>;
  setLastActiveModule: (moduleKey: ActiveModulePreferenceKey) => void;
}

const CurrencyContext = createContext<CurrencyContextValue | null>(null);

function testLocalStorageAvailability(): boolean {
  if (typeof window === 'undefined') {
    return true;
  }
  try {
    const probeKey = '__bitkryn_storage_probe__';
    window.localStorage.setItem(probeKey, '1');
    window.localStorage.removeItem(probeKey);
    return true;
  } catch {
    return false;
  }
}

function readStoredCurrency(): CurrencyCode {
  if (typeof window === 'undefined') {
    return DEFAULT_CURRENCY;
  }
  try {
    const raw = window.localStorage.getItem(CURRENCY_STORAGE_KEY);
    // Strict USD default — NEVER infer BRL from navigator.language.
    return normalizeCurrencyCode(raw);
  } catch {
    return DEFAULT_CURRENCY;
  }
}

function readStoredTimezone(): string {
  if (typeof window === 'undefined') {
    return DEFAULT_TIMEZONE;
  }
  try {
    const raw = window.localStorage.getItem(TIMEZONE_STORAGE_KEY);
    return raw && raw.trim().length > 0 ? raw : DEFAULT_TIMEZONE;
  } catch {
    return DEFAULT_TIMEZONE;
  }
}

export interface CurrencyProviderProps {
  children: ReactNode;
  initialCurrency?: CurrencyCode;
  disableRemoteSync?: boolean;
}

export function CurrencyProvider({
  children,
  initialCurrency,
  disableRemoteSync = false,
}: CurrencyProviderProps) {
  const [storageRestricted] = useState<boolean>(() => !testLocalStorageAvailability());
  const [currency, setCurrencyState] = useState<CurrencyCode>(
    () => initialCurrency ?? readStoredCurrency(),
  );
  const [displayTimezone, setDisplayTimezone] = useState<string>(() => readStoredTimezone());
  const [lastActiveModule, setLastActiveModuleState] =
    useState<ActiveModulePreferenceKey>('PORTFOLIO');
  const [isSyncing, setIsSyncing] = useState<boolean>(false);
  const latestModuleRef = useRef<ActiveModulePreferenceKey>(lastActiveModule);
  latestModuleRef.current = lastActiveModule;

  useEffect(() => {
    if (disableRemoteSync) {
      return;
    }
    const controller = new AbortController();
    let mounted = true;

    async function hydratePreferences() {
      try {
        const remote = await platformApi.getPreferences({ signal: controller.signal });
        if (!mounted) {
          return;
        }
        const safeCurrency = normalizeCurrencyCode(remote.preferredCurrency);
        setCurrencyState(safeCurrency);
        if (remote.displayTimezone) {
          setDisplayTimezone(remote.displayTimezone);
        }
        try {
          window.localStorage.setItem(CURRENCY_STORAGE_KEY, safeCurrency);
          if (remote.displayTimezone) {
            window.localStorage.setItem(TIMEZONE_STORAGE_KEY, remote.displayTimezone);
          }
        } catch {
          // Restricted local storage handled gracefully.
        }
      } catch {
        // Offline or clean environment fallback — preserve USD default without blocking UI.
      }
    }

    void hydratePreferences();

    return () => {
      mounted = false;
      controller.abort();
    };
  }, [disableRemoteSync]);

  const setCurrency = useCallback(
    async (nextCurrency: CurrencyCode) => {
      const safeCurrency = normalizeCurrencyCode(nextCurrency);
      setCurrencyState(safeCurrency);
      try {
        window.localStorage.setItem(CURRENCY_STORAGE_KEY, safeCurrency);
      } catch {
        // Ignore storage write error in private/restricted browsers.
      }

      if (disableRemoteSync) {
        return;
      }

      setIsSyncing(true);
      try {
        const updated = await platformApi.updatePreferences({
          preferredCurrency: safeCurrency,
          lastActiveModule: latestModuleRef.current,
          displayTimezone,
        });
        const confirmedCurrency = normalizeCurrencyCode(updated.preferredCurrency);
        setCurrencyState(confirmedCurrency);
        try {
          window.localStorage.setItem(CURRENCY_STORAGE_KEY, confirmedCurrency);
        } catch {
          // Ignore restricted storage write failure.
        }
      } catch {
        // Keep optimistic local preference if backend is temporarily unreachable.
      } finally {
        setIsSyncing(false);
      }
    },
    [disableRemoteSync, displayTimezone],
  );

  const setLastActiveModule = useCallback((moduleKey: ActiveModulePreferenceKey) => {
    setLastActiveModuleState(moduleKey);
  }, []);

  const storageNoticePtBr = storageRestricted
    ? 'Armazenamento local restrito neste navegador: preferências permanecem ativas nesta sessão em USD padrão.'
    : null;

  return (
    <CurrencyContext.Provider
      value={{
        currency,
        displayTimezone,
        lastActiveModule,
        isSyncing,
        storageRestricted,
        storageNoticePtBr,
        setCurrency,
        setLastActiveModule,
      }}
    >
      {children}
    </CurrencyContext.Provider>
  );
}

export function useCurrency(): CurrencyContextValue {
  const ctx = useContext(CurrencyContext);
  if (!ctx) {
    throw new Error('useCurrency deve ser usado dentro de CurrencyProvider.');
  }
  return ctx;
}
