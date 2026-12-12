import { Eye, EyeOff, Menu, Moon, Sun, X } from 'lucide-react';
import { Link, useLocation } from 'react-router';
import { CurrencySelector } from '@/app/layout/CurrencySelector';
import { MonitorDropdown } from '@/app/layout/MonitorDropdown';
import { usePrivacy } from '@/app/providers/PrivacyContext';
import { useTheme } from '@/app/providers/ThemeProvider';
import type { NavigationItem } from '@/shared/api/types';
import { cn } from '@/shared/utils/cn';

export interface TopNavBarProps {
  items: NavigationItem[];
  mobileMenuOpen: boolean;
  onToggleMobileMenu: () => void;
}

export function TopNavBar({ items, mobileMenuOpen, onToggleMobileMenu }: TopNavBarProps) {
  const location = useLocation();
  const { theme, toggleTheme } = useTheme();
  const { privacyMode, togglePrivacyMode } = usePrivacy();
  const isPortfolioRoute = location.pathname === '/portfolio' || location.pathname === '/';

  return (
    <header className="nav sticky top-0 z-30 h-[56px] w-full border-b border-line bg-surface">
      <a className="skip-link" href="#main-content">
        Ir para o conteúdo
      </a>

      <div className="wrap flex h-full items-center justify-between gap-3">
        <div className="flex items-center gap-5">
          <Link
            to="/portfolio"
            className="inline-flex items-center gap-2.5 rounded-[var(--radius-control)] py-1 text-ink no-underline"
            aria-label="BitKryn — Ir para o Portfólio"
          >
            <span
              className="inline-flex h-8 w-8 flex-col items-center justify-center rounded-[var(--radius-control)] border border-action bg-action-tint font-mono leading-none text-action-strong"
              aria-hidden="true"
            >
              <span className="text-[13px] font-semibold">Kr</span>
            </span>
            <span className="text-[20px] font-semibold tracking-[-0.025em] text-ink">
              BitKryn
            </span>
          </Link>

          <nav aria-label="Navegação principal" className="hidden items-center lg:flex">
            {items.map((item) => {
              if (item.children.length > 0) {
                return <MonitorDropdown key={item.moduleKey} item={item} />;
              }

              const active = location.pathname.startsWith(item.routePath);
              return (
                <Link
                  key={item.moduleKey}
                  to={item.routePath}
                  aria-current={active ? 'page' : undefined}
                  className={cn(
                    'relative inline-flex h-[56px] items-center px-3 text-[14px] font-medium whitespace-nowrap transition-colors',
                    active
                      ? 'bg-action-tint text-action-strong after:absolute after:inset-x-0 after:bottom-0 after:h-[2px] after:bg-action'
                      : 'text-muted hover:bg-elevated hover:text-ink',
                  )}
                >
                  {item.labelPtBr}
                </Link>
              );
            })}
          </nav>
        </div>

        <div className="flex items-center gap-2">
          <CurrencySelector />

          {isPortfolioRoute ? (
            <button
              type="button"
              onClick={togglePrivacyMode}
              aria-label={privacyMode ? 'Mostrar valores financeiros' : 'Ocultar valores financeiros'}
              aria-pressed={privacyMode}
              className="t-icon-swap inline-flex h-[40px] w-[40px] items-center justify-center rounded-[var(--radius-control)] border border-line-strong bg-elevated text-ink transition-colors hover:border-action hover:text-action-strong"
            >
              {privacyMode ? (
                <EyeOff className="t-icon h-4 w-4" strokeWidth={1.5} aria-hidden="true" />
              ) : (
                <Eye className="t-icon h-4 w-4" strokeWidth={1.5} aria-hidden="true" />
              )}
            </button>
          ) : null}

          <button
            type="button"
            onClick={toggleTheme}
            aria-label={theme === 'dark' ? 'Ativar modo claro' : 'Ativar modo escuro'}
            className="t-icon-swap inline-flex h-[40px] w-[40px] items-center justify-center rounded-[var(--radius-control)] border border-line-strong bg-elevated text-ink transition-colors hover:border-action hover:text-action-strong"
          >
            {theme === 'dark' ? (
              <Sun className="t-icon h-4 w-4" strokeWidth={1.5} aria-hidden="true" />
            ) : (
              <Moon className="t-icon h-4 w-4" strokeWidth={1.5} aria-hidden="true" />
            )}
          </button>

          <button
            type="button"
            onClick={onToggleMobileMenu}
            aria-label={mobileMenuOpen ? 'Fechar menu' : 'Abrir menu de navegação'}
            aria-expanded={mobileMenuOpen}
            aria-controls="mobile-nav-drawer"
            className="inline-flex h-11 w-11 items-center justify-center rounded-[var(--radius-control)] border border-line-strong bg-elevated text-ink transition-colors hover:border-action lg:hidden"
          >
            {mobileMenuOpen ? (
              <X className="h-5 w-5" strokeWidth={1.5} aria-hidden="true" />
            ) : (
              <Menu className="h-5 w-5" strokeWidth={1.5} aria-hidden="true" />
            )}
          </button>
        </div>
      </div>
    </header>
  );
}
