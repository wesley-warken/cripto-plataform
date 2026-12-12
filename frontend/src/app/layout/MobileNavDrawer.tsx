import { Moon, Sun, X } from 'lucide-react';
import { useEffect, useRef } from 'react';
import { Link, useLocation } from 'react-router';
import { useCurrency } from '@/app/providers/CurrencyContext';
import { useTheme } from '@/app/providers/ThemeProvider';
import type { CurrencyCode, NavigationItem } from '@/shared/api/types';
import { cn } from '@/shared/utils/cn';

const CURRENCIES: CurrencyCode[] = ['USD', 'BRL', 'EUR'];

export interface MobileNavDrawerProps {
  open: boolean;
  onClose: () => void;
  items: NavigationItem[];
}

export function MobileNavDrawer({ open, onClose, items }: MobileNavDrawerProps) {
  const location = useLocation();
  const { currency, setCurrency } = useCurrency();
  const { theme, toggleTheme } = useTheme();
  const closeButtonRef = useRef<HTMLButtonElement>(null);

  useEffect(() => {
    if (!open) {
      return;
    }
    closeButtonRef.current?.focus();

    const handleKeyDown = (event: KeyboardEvent) => {
      if (event.key === 'Escape') {
        onClose();
      }
    };
    document.addEventListener('keydown', handleKeyDown);
    return () => document.removeEventListener('keydown', handleKeyDown);
  }, [open, onClose]);

  if (!open) {
    return null;
  }

  return (
    <div
      id="mobile-nav-drawer"
      role="dialog"
      aria-modal="true"
      aria-label="Menu de navegação principal"
      className="fixed inset-0 z-50 flex lg:hidden"
    >
      <div
        className="fixed inset-0 bg-canvas/80"
        aria-hidden="true"
        onClick={onClose}
      />

      <div className="t-panel-slide relative z-10 flex h-full w-full max-w-sm flex-col border-r border-line bg-surface">
        <div className="flex h-[56px] items-center justify-between border-b border-line px-4">
          <div className="flex items-center gap-2">
            <span className="inline-flex h-7 w-7 items-center justify-center rounded-[var(--radius-control)] border border-action bg-action-tint font-mono text-[13px] font-semibold text-action-strong">
              Kr
            </span>
            <span className="text-[18px] font-semibold tracking-[-0.025em] text-ink">
              BitKryn
            </span>
          </div>

          <button
            ref={closeButtonRef}
            type="button"
            onClick={onClose}
            aria-label="Fechar menu de navegação"
            className="inline-flex h-11 w-11 items-center justify-center rounded-[var(--radius-control)] border border-line-strong bg-elevated text-ink hover:border-action"
          >
            <X className="h-5 w-5" strokeWidth={1.5} aria-hidden="true" />
          </button>
        </div>

        <nav
          aria-label="Navegação móvel"
          className="flex-1 overflow-y-auto px-3 py-3"
        >
          <ul className="m-0 flex list-none flex-col gap-1 p-0">
            {items.map((item) => {
              if (item.children.length > 0) {
                return (
                  <li key={item.moduleKey} className="my-1 rounded-[var(--radius-panel)] border border-line bg-canvas/40 p-1.5">
                    <div className="px-3 py-2 text-[13px] font-semibold text-muted">
                      {item.labelPtBr}
                    </div>
                    <ul className="m-0 flex list-none flex-col gap-1 p-0">
                      {item.children.map((child) => {
                        const childActive =
                          child.routePath === '/monitor'
                            ? location.pathname === '/monitor'
                            : location.pathname.startsWith(child.routePath);
                        const isFuture = child.availabilityStatus === 'FUTURE_EXTENSION';

                        return (
                          <li key={child.moduleKey}>
                            <Link
                              to={child.routePath}
                              onClick={onClose}
                              aria-current={childActive ? 'page' : undefined}
                              className={cn(
                                'flex min-h-[52px] items-center justify-between rounded-[var(--radius-control)] px-3 text-[15px] font-medium transition-colors',
                                childActive
                                  ? 'bg-action-tint text-action-strong'
                                  : 'text-ink hover:bg-elevated',
                              )}
                            >
                              <span>{child.labelPtBr}</span>
                              {isFuture ? (
                                <span className="rounded-[var(--radius-control)] border border-info/35 bg-info-tint px-2 py-0.5 text-[13px] text-info-text">
                                  Em breve
                                </span>
                              ) : null}
                            </Link>
                          </li>
                        );
                      })}
                    </ul>
                  </li>
                );
              }

              const active = location.pathname.startsWith(item.routePath);
              return (
                <li key={item.moduleKey}>
                  <Link
                    to={item.routePath}
                    onClick={onClose}
                    aria-current={active ? 'page' : undefined}
                    className={cn(
                      'flex min-h-[56px] items-center rounded-[var(--radius-control)] px-3 text-[15px] font-medium transition-colors',
                      active
                        ? 'bg-action-tint text-action-strong'
                        : 'text-ink hover:bg-elevated',
                    )}
                  >
                    {item.labelPtBr}
                  </Link>
                </li>
              );
            })}
          </ul>
        </nav>

        <div className="space-y-3 border-t border-line p-4">
          <div className="space-y-1.5">
            <span className="block text-[13px] font-medium text-muted">
              Moeda global de cotação
            </span>
            <div className="grid grid-cols-3 gap-2">
              {CURRENCIES.map((code) => {
                const selected = currency === code;
                return (
                  <button
                    key={code}
                    type="button"
                    onClick={() => void setCurrency(code)}
                    aria-pressed={selected}
                    className={cn(
                      'tabular-nums-mono min-h-[44px] rounded-[var(--radius-control)] border text-[14px] font-semibold transition-colors',
                      selected
                        ? 'border-action bg-action-tint text-action-strong'
                        : 'border-line-strong bg-elevated text-ink hover:border-action',
                    )}
                  >
                    {code}
                  </button>
                );
              })}
            </div>
          </div>

          <button
            type="button"
            onClick={toggleTheme}
            className="btn btn--secondary w-full justify-between"
          >
            <span>Alternar aparência</span>
            {theme === 'dark' ? (
              <span className="inline-flex items-center gap-1.5 text-muted">
                <Sun className="h-4 w-4" strokeWidth={1.5} aria-hidden="true" />
                <span>Claro</span>
              </span>
            ) : (
              <span className="inline-flex items-center gap-1.5 text-muted">
                <Moon className="h-4 w-4" strokeWidth={1.5} aria-hidden="true" />
                <span>Escuro</span>
              </span>
            )}
          </button>
        </div>
      </div>
    </div>
  );
}
