import { QueryClient } from '@tanstack/react-query';
import { render, screen, waitFor, within } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { MemoryRouter } from 'react-router';
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest';
import { CurrencyProvider } from '@/app/providers/CurrencyContext';
import { PrivacyProvider } from '@/app/providers/PrivacyContext';
import { QueryProvider } from '@/app/providers/QueryProvider';
import { ThemeProvider } from '@/app/providers/ThemeProvider';
import { AppRoutes } from '@/app/router';
import { DEFAULT_PLATFORM_NAVIGATION } from '@/app/layout/navigationModel';
import { formatExactCurrency, formatExactDecimal, formatExactPercent } from '@/shared/utils/decimalFormat';
import { buildAssetRoute, resolveQuoteNavigation } from '@/shared/utils/quoteLink';

function createJsonResponse(body: unknown, status = 200): Response {
  return new Response(JSON.stringify(body), {
    status,
    headers: { 'Content-Type': 'application/json' },
  });
}

function renderApp(initialEntries: string[] = ['/']) {
  const queryClient = new QueryClient({
    defaultOptions: {
      queries: { retry: false },
      mutations: { retry: false },
    },
  });

  return render(
    <QueryProvider client={queryClient}>
      <ThemeProvider>
        <PrivacyProvider>
          <CurrencyProvider>
            <MemoryRouter initialEntries={initialEntries}>
              <AppRoutes />
            </MemoryRouter>
          </CurrencyProvider>
        </PrivacyProvider>
      </ThemeProvider>
    </QueryProvider>,
  );
}

describe('AppShell, Navigation & CurrencyContext (US1 — T030)', () => {
  beforeEach(() => {
    window.localStorage.clear();
    document.documentElement.removeAttribute('data-theme');

    vi.spyOn(globalThis, 'fetch').mockImplementation(async (input, init) => {
      const url = typeof input === 'string' ? input : input instanceof URL ? input.toString() : input.url;
      const method = init?.method ?? 'GET';

      if (url.includes('/api/v1/platform/navigation') && method === 'GET') {
        return createJsonResponse(DEFAULT_PLATFORM_NAVIGATION);
      }

      if (url.includes('/api/v1/platform/preferences') && method === 'GET') {
        return createJsonResponse({
          preferredCurrency: 'USD',
          lastActiveModule: 'PORTFOLIO',
          displayTimezone: 'America/Sao_Paulo',
          updatedAt: '2026-12-12T12:00:00Z',
        });
      }

      if (url.includes('/api/v1/platform/preferences') && method === 'PUT') {
        const parsed = JSON.parse(String(init?.body ?? '{}')) as {
          preferredCurrency?: string;
          lastActiveModule?: string;
          displayTimezone?: string;
        };
        return createJsonResponse({
          preferredCurrency: parsed.preferredCurrency ?? 'USD',
          lastActiveModule: parsed.lastActiveModule ?? 'PORTFOLIO',
          displayTimezone: parsed.displayTimezone ?? 'America/Sao_Paulo',
          updatedAt: '2026-12-12T12:05:00Z',
        });
      }

      return createJsonResponse({ title: 'Not Found', status: 404, detail: 'Not found', code: 'RESOURCE_NOT_FOUND', type: 'about:blank', timestamp: '2026-12-12T12:00:00Z', traceId: 'test' }, 404);
    });
  });

  afterEach(() => {
    vi.restoreAllMocks();
  });

  it('opens immediately on /portfolio without credentials, highlights active link, and shows GlobalNonAdvisoryFooter', async () => {
    renderApp(['/']);

    const heading = await screen.findByRole('heading', { level: 1, name: 'Portfólio' });
    expect(heading).toBeInTheDocument();

    const nav = screen.getByRole('navigation', { name: 'Navegação principal' });
    const portfolioLink = within(nav).getByRole('link', { name: 'Portfólio' });
    expect(portfolioLink).toHaveAttribute('aria-current', 'page');

    const footer = screen.getByRole('contentinfo');
    expect(
      within(footer).getByText(/Não constitui recomendação de compra, venda ou alocação financeira/i),
    ).toBeInTheDocument();
  });

  it('opens Monitor dropdown via Portal and navigates to Notícias, Money Flow, and Topo Hunter without errors', async () => {
    const user = userEvent.setup();
    renderApp(['/portfolio']);

    await screen.findByRole('heading', { level: 1, name: 'Portfólio' });

    const monitorButton = screen.getByRole('button', { name: 'Monitor' });
    await user.click(monitorButton);

    const menu = screen.getByRole('menu', { name: 'Submenus de Monitor' });
    expect(within(menu).getByRole('menuitem', { name: 'Alertas' })).toBeInTheDocument();
    expect(within(menu).getByRole('menuitem', { name: 'Notícias' })).toBeInTheDocument();
    expect(within(menu).getByRole('menuitem', { name: /Money Flow/i })).toBeInTheDocument();
    expect(within(menu).getByRole('menuitem', { name: /Topo Hunter/i })).toBeInTheDocument();

    await user.click(within(menu).getByRole('menuitem', { name: /Money Flow/i }));
    expect(
      await screen.findByRole('heading', { level: 1, name: 'Money Flow' }),
    ).toBeInTheDocument();
    expect(screen.getByText('Disponibilidade futura')).toBeInTheDocument();

    await user.click(screen.getByRole('button', { name: 'Monitor' }));
    const menuAgain = screen.getByRole('menu', { name: 'Submenus de Monitor' });
    await user.click(within(menuAgain).getByRole('menuitem', { name: /Topo Hunter/i }));
    expect(
      await screen.findByRole('heading', { level: 1, name: 'Topo Hunter' }),
    ).toBeInTheDocument();

    await user.click(screen.getByRole('button', { name: 'Monitor' }));
    const menuThird = screen.getByRole('menu', { name: 'Submenus de Monitor' });
    await user.click(within(menuThird).getByRole('menuitem', { name: 'Notícias' }));
    expect(
      await screen.findByRole('heading', { level: 1, name: 'Notícias' }),
    ).toBeInTheDocument();
  });

  it('supports H2 legacy route aliases (/news and /stocks/:ticker) preserving quote query param', async () => {
    const first = renderApp(['/news']);
    expect(await screen.findByRole('heading', { level: 1, name: 'Notícias' })).toBeInTheDocument();
    first.unmount();

    renderApp(['/stocks/NVDA?quote=USD']);
    expect(await screen.findByRole('heading', { level: 1, name: /^NVDA/i })).toBeInTheDocument();
    expect(screen.getByText('Moeda: USD')).toBeInTheDocument();
  });

  it('opens and closes responsive MobileNavDrawer with all modules and Monitor submenus', async () => {
    const user = userEvent.setup();
    renderApp(['/portfolio']);
    await screen.findByRole('heading', { level: 1, name: 'Portfólio' });

    const toggleButton = screen.getByRole('button', { name: 'Abrir menu de navegação' });
    expect(toggleButton).toHaveAttribute('aria-expanded', 'false');

    await user.click(toggleButton);
    const drawer = screen.getByRole('dialog', { name: 'Menu de navegação principal' });
    expect(drawer).toBeInTheDocument();
    expect(within(drawer).getByRole('link', { name: 'Social' })).toBeInTheDocument();
    expect(within(drawer).getByRole('link', { name: 'Deep Chart' })).toBeInTheDocument();
    expect(within(drawer).getByRole('link', { name: /Money Flow/i })).toBeInTheDocument();

    await user.keyboard('{Escape}');
    expect(screen.queryByRole('dialog', { name: 'Menu de navegação principal' })).not.toBeInTheDocument();
  });

  it('defaults to USD (0% accidental BRL redirect), persists EUR update via PUT /api/v1/platform/preferences, and toggles Dark/Light theme', async () => {
    const user = userEvent.setup();
    renderApp(['/portfolio']);
    await screen.findByRole('heading', { level: 1, name: 'Portfólio' });

    const currencyButton = screen.getByRole('button', { name: 'Selecionar moeda global' });
    expect(currencyButton).toHaveTextContent('USD');

    await user.click(currencyButton);
    const listbox = screen.getByRole('listbox', { name: 'Moeda global de exibição e cotação' });
    await user.click(within(listbox).getByRole('option', { name: /EUR/i }));

    await waitFor(() => {
      expect(currencyButton).toHaveTextContent('EUR');
    });
    expect(window.localStorage.getItem('bitkryn.preferredCurrency')).toBe('EUR');
    expect(globalThis.fetch).toHaveBeenCalledWith(
      '/api/v1/platform/preferences',
      expect.objectContaining({ method: 'PUT' }),
    );

    expect(document.documentElement.getAttribute('data-theme')).toBe('dark');
    const themeToggle = screen.getByRole('button', { name: 'Ativar modo claro' });
    await user.click(themeToggle);
    expect(document.documentElement.getAttribute('data-theme')).toBe('light');
  });

  it('formats exact DecimalString values without float drift and builds canonical MarketType routes preserving USD', () => {
    expect(formatExactDecimal('0.00001234')).toBe('0,00001234');
    expect(formatExactCurrency('123456.78', 'USD')).toBe('US$ 123.456,78');
    expect(formatExactPercent('-4.25')).toBe('−4,25%');
    expect(formatExactPercent('12.5')).toBe('+12,50%');

    expect(buildAssetRoute('POPCAT', 'CRYPTO', 'USD')).toBe('/radar?symbol=POPCAT&quote=USD');
    expect(buildAssetRoute('NVDA', 'US_STOCK', 'USD')).toBe('/stocks/ticker/NVDA?quote=USD');
    expect(buildAssetRoute('PETR4', 'B3_STOCK', 'BRL')).toBe('/bubble?market=B3&symbol=PETR4&quote=BRL');

    const fallbackPopcat = resolveQuoteNavigation({
      symbol: 'POPCAT',
      marketType: 'CRYPTO',
      requestedCurrency: 'BRL',
      availableQuoteCurrencies: ['USD'],
    });
    expect(fallbackPopcat.resolvedCurrency).toBe('USD');
    expect(fallbackPopcat.fallbackToUsdApplied).toBe(true);
    expect(fallbackPopcat.targetRoute).toBe('/radar?symbol=POPCAT&quote=USD');
    expect(fallbackPopcat.pairNoticePtBr).toContain('USD');
  });
});
