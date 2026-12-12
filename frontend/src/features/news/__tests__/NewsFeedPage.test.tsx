import { QueryClient } from '@tanstack/react-query';
import { render, screen, waitFor, within } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { MemoryRouter, Route, Routes, useLocation } from 'react-router';
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest';
import { CurrencyProvider } from '@/app/providers/CurrencyContext';
import { QueryProvider } from '@/app/providers/QueryProvider';
import { ThemeProvider } from '@/app/providers/ThemeProvider';
import type { CurrencyCode, NewsItemResponse, NewsPageResponse } from '@/shared/api/types';
import { NewsFeedPage } from '../NewsFeedPage';

function createJsonResponse(body: unknown, status = 200, headers?: Record<string, string>): Response {
  return new Response(JSON.stringify(body), {
    status,
    headers: {
      'Content-Type': 'application/json',
      ...headers,
    },
  });
}

function LocationProbe() {
  const location = useLocation();
  return <div data-testid="current-location">{`${location.pathname}${location.search}`}</div>;
}

const SAMPLE_NEWS_ITEMS: NewsItemResponse[] = [
  {
    id: '11111111-1111-4111-8111-111111111111',
    title: 'Bitcoin renova volume institucional com fluxo positivo em ETFs globais',
    summary:
      'Fundos negociados em bolsa registraram entradas líquidas relevantes nas últimas sessões em meio à redução da volatilidade realizada.',
    sourceName: 'CoinDesk',
    sourceHost: 'www.coindesk.com',
    canonicalUrl: 'https://www.coindesk.com/markets/bitcoin-etf-volume',
    externalSource: true,
    publishedAt: '2026-12-12T15:00:00Z',
    categories: ['CRYPTO', 'MACRO'],
    citedAssets: [
      {
        displayLabel: 'Bitcoin (BTC)',
        quoteNavigation: {
          symbol: 'BTC',
          marketType: 'CRYPTO',
          requestedCurrency: 'USD',
          resolvedCurrency: 'USD',
          pairLabel: 'BTC/USD',
          fallbackToUsdApplied: false,
          pairNoticePtBr: null,
          targetRoute: '/radar?symbol=BTC&quote=USD',
        },
      },
      {
        displayLabel: 'Popcat (POPCAT)',
        quoteNavigation: {
          symbol: 'POPCAT',
          marketType: 'CRYPTO',
          requestedCurrency: 'USD',
          // Simulate accidental BRL from upstream to verify frontend USD guard prevents BRL redirect
          resolvedCurrency: 'BRL',
          pairLabel: 'POPCAT/BRL',
          fallbackToUsdApplied: false,
          pairNoticePtBr: null,
          targetRoute: '/radar?symbol=POPCAT&quote=BRL',
        },
      },
    ],
  },
  {
    id: '22222222-2222-4222-8222-222222222222',
    title: 'Nvidia apresenta nova geração de aceleradores de data center',
    summary:
      'Companhia detalhou eficiência energética superior e expansão da cadeia de fornecimento para servidores corporativos.',
    sourceName: 'Reuters',
    sourceHost: 'www.reuters.com',
    canonicalUrl: 'https://www.reuters.com/technology/nvidia-datacenter-chips',
    externalSource: true,
    publishedAt: '2026-12-12T14:20:00Z',
    categories: ['STOCKS'],
    citedAssets: [
      {
        displayLabel: 'Nvidia (NVDA)',
        quoteNavigation: {
          symbol: 'NVDA',
          marketType: 'US_STOCK',
          requestedCurrency: 'USD',
          resolvedCurrency: 'USD',
          pairLabel: 'NVDA/USD',
          fallbackToUsdApplied: false,
          pairNoticePtBr: null,
          targetRoute: '/stocks/ticker/NVDA?quote=USD',
        },
      },
    ],
  },
  {
    id: '33333333-3333-4333-8333-333333333333',
    title: 'Petrobras atualiza plano de investimentos e produção no pré-sal',
    summary:
      'Relatório operacional destacou evolução de poços marítimos e manutenção das metas anuais de extração.',
    sourceName: 'InfoMoney',
    sourceHost: 'www.infomoney.com.br',
    canonicalUrl: 'https://www.infomoney.com.br/mercados/petrobras-plano',
    externalSource: true,
    publishedAt: '2026-12-12T13:10:00Z',
    categories: ['B3', 'MACRO'],
    citedAssets: [
      {
        displayLabel: 'Petrobras (PETR4)',
        quoteNavigation: {
          symbol: 'PETR4',
          marketType: 'B3_STOCK',
          requestedCurrency: 'USD',
          resolvedCurrency: 'BRL',
          pairLabel: 'PETR4/BRL',
          fallbackToUsdApplied: false,
          pairNoticePtBr: null,
          targetRoute: '/bubble?market=B3&symbol=PETR4&quote=BRL',
        },
      },
    ],
  },
];

function buildNewsPage(
  items: NewsItemResponse[],
  overrides: Partial<NewsPageResponse> = {},
): NewsPageResponse {
  return {
    items,
    page: 0,
    size: 20,
    totalElements: items.length,
    totalPages: items.length > 0 ? 1 : 0,
    asOf: '2026-12-12T15:30:00Z',
    stale: false,
    dataStatus: 'FRESH',
    staleNoticePtBr: null,
    currency: 'USD',
    nonAdvisoryNotice:
      'Conteúdo estritamente informativo e de apoio à decisão autônoma. Não constitui recomendação de compra, venda ou alocação financeira.',
    ...overrides,
  };
}

function renderNewsPage(options: {
  initialEntries?: string[];
  initialCurrency?: CurrencyCode;
} = {}) {
  const { initialEntries = ['/monitor/news'], initialCurrency = 'USD' } = options;

  const queryClient = new QueryClient({
    defaultOptions: {
      queries: { retry: false },
      mutations: { retry: false },
    },
  });

  return render(
    <QueryProvider client={queryClient}>
      <ThemeProvider initialTheme="dark">
        <CurrencyProvider initialCurrency={initialCurrency} disableRemoteSync>
          <MemoryRouter initialEntries={initialEntries}>
            <Routes>
              <Route path="/monitor/news" element={<NewsFeedPage />} />
              <Route path="/radar" element={<LocationProbe />} />
              <Route path="/stocks/ticker/:symbol" element={<LocationProbe />} />
              <Route path="/bubble" element={<LocationProbe />} />
            </Routes>
          </MemoryRouter>
        </CurrencyProvider>
      </ThemeProvider>
    </QueryProvider>,
  );
}

describe('NewsFeedPage (US3 — T052)', () => {
  beforeEach(() => {
    window.localStorage.clear();
  });

  afterEach(() => {
    vi.restoreAllMocks();
  });

  it('renders curated news feed with metadata, explicit external-source badge, and NonAdvisoryNotice', async () => {
    vi.spyOn(globalThis, 'fetch').mockImplementation(async (input) => {
      const url = typeof input === 'string' ? input : input.toString();
      if (url.startsWith('/api/v1/news')) {
        return createJsonResponse(buildNewsPage(SAMPLE_NEWS_ITEMS));
      }
      return createJsonResponse({}, 404);
    });

    renderNewsPage();

    expect(screen.getByRole('heading', { level: 1, name: 'Notícias' })).toBeInTheDocument();

    expect(
      await screen.findByRole('heading', {
        level: 2,
        name: /Bitcoin renova volume institucional/i,
      }),
    ).toBeInTheDocument();
    expect(screen.getByText('CoinDesk')).toBeInTheDocument();
    expect(screen.getByText('www.coindesk.com')).toBeInTheDocument();

    // SafeExternalLink explicit external source signaling
    const externalLink = screen.getByRole('link', {
      name: /Ler matéria completa em CoinDesk \(fonte externa\)/i,
    });
    expect(externalLink).toHaveAttribute(
      'href',
      'https://www.coindesk.com/markets/bitcoin-etf-volume',
    );
    expect(externalLink).toHaveAttribute('target', '_blank');
    expect(externalLink).toHaveAttribute('rel', 'noopener noreferrer');
    expect(within(externalLink).getByText('Fonte externa')).toBeInTheDocument();

    // Non-advisory posture notice is visibly rendered
    const notice = screen.getByRole('note', { name: 'Aviso de caráter informativo' });
    expect(notice).toHaveTextContent(
      /Não constitui recomendação de compra, venda ou alocação financeira/i,
    );
  });

  it('applies combined asset + category filters, handles EmptyNewsState, and restores feed via Limpar filtros', async () => {
    const requestedUrls: string[] = [];

    vi.spyOn(globalThis, 'fetch').mockImplementation(async (input) => {
      const url = typeof input === 'string' ? input : input.toString();
      requestedUrls.push(url);

      const parsed = new URL(url, 'http://localhost');
      const q = (parsed.searchParams.get('q') ?? '').toLowerCase();
      const symbol = (parsed.searchParams.get('symbol') ?? '').toUpperCase();
      const category = parsed.searchParams.get('category') ?? '';

      const filtered = SAMPLE_NEWS_ITEMS.filter((item) => {
        const matchesQ =
          !q ||
          item.title.toLowerCase().includes(q) ||
          item.summary.toLowerCase().includes(q);
        const matchesSymbol =
          !symbol ||
          item.citedAssets.some((asset) => asset.quoteNavigation.symbol === symbol);
        const matchesCategory =
          !category || item.categories.includes(category as NewsItemResponse['categories'][number]);
        return matchesQ && matchesSymbol && matchesCategory;
      });

      return createJsonResponse(buildNewsPage(filtered));
    });

    const user = userEvent.setup();
    renderNewsPage();

    await screen.findByText(/Bitcoin renova volume institucional/i);

    // Filter by category Stocks + search "Nvidia" + ticker NVDA
    await user.click(screen.getByRole('button', { name: 'Stocks' }));
    const searchInput = screen.getByLabelText('Pesquisar notícias por ativo ou tema');
    await user.type(searchInput, 'Nvidia');
    const symbolInput = screen.getByLabelText('Filtrar por ticker citado');
    await user.type(symbolInput, 'nvda');

    await waitFor(() => {
      expect(screen.getByText(/Nvidia apresenta nova geração/i)).toBeInTheDocument();
      expect(screen.queryByText(/Bitcoin renova volume institucional/i)).not.toBeInTheDocument();
      expect(
        requestedUrls.some(
          (url) =>
            url.includes('q=Nvidia') &&
            url.includes('symbol=NVDA') &&
            url.includes('category=STOCKS'),
        ),
      ).toBe(true);
    });

    // Trigger empty state by switching category to Cripto while searching Nvidia + NVDA
    await user.click(screen.getByRole('button', { name: 'Cripto' }));

    expect(
      await screen.findByRole('heading', {
        level: 2,
        name: 'Nenhuma notícia encontrada para os filtros aplicados',
      }),
    ).toBeInTheDocument();

    // Clear all filters via EmptyNewsState primary action
    await user.click(screen.getByRole('button', { name: 'Limpar filtros' }));

    await waitFor(() => {
      expect(screen.getByText(/Bitcoin renova volume institucional/i)).toBeInTheDocument();
      expect(screen.getByText(/Nvidia apresenta nova geração/i)).toBeInTheDocument();
      expect(screen.getByText(/Petrobras atualiza plano/i)).toBeInTheDocument();
    });
    expect(searchInput).toHaveValue('');
    expect(symbolInput).toHaveValue('');
  });

  it('clears search input cleanly with input-clear-dissolve button', async () => {
    vi.spyOn(globalThis, 'fetch').mockImplementation(async () =>
      createJsonResponse(buildNewsPage(SAMPLE_NEWS_ITEMS)),
    );

    const user = userEvent.setup();
    renderNewsPage();
    await screen.findByText(/Bitcoin renova volume institucional/i);

    const searchInput = screen.getByLabelText('Pesquisar notícias por ativo ou tema');
    await user.type(searchInput, 'Bitcoin');
    expect(searchInput).toHaveValue('Bitcoin');

    const clearQueryButton = screen.getByRole('button', { name: 'Limpar busca de notícias' });
    await user.click(clearQueryButton);

    expect(searchInput).toHaveValue('');
  });

  it('navigates from cited assets strictly preserving USD with 0% accidental BRL redirect', async () => {
    vi.spyOn(globalThis, 'fetch').mockImplementation(async () =>
      createJsonResponse(buildNewsPage(SAMPLE_NEWS_ITEMS)),
    );

    const user = userEvent.setup();
    renderNewsPage({ initialCurrency: 'USD' });

    // Even though POPCAT mock payload tried to return resolvedCurrency BRL, UI guard enforces USD
    const popcatLink = await screen.findByRole('link', {
      name: /Abrir gráfico de Popcat \(POPCAT\) em USD/i,
    });
    expect(popcatLink).toHaveAttribute('href', '/radar?symbol=POPCAT&quote=USD');
    expect(popcatLink.getAttribute('href')).not.toContain('quote=BRL');

    const nvdaLink = screen.getByRole('link', {
      name: /Abrir gráfico de Nvidia \(NVDA\) em USD/i,
    });
    expect(nvdaLink).toHaveAttribute('href', '/stocks/ticker/NVDA?quote=USD');

    await user.click(popcatLink);
    expect(await screen.findByTestId('current-location')).toHaveTextContent(
      '/radar?symbol=POPCAT&quote=USD',
    );
  });

  it('displays explicit USD fallback notice when BRL is configured for an asset without a BRL pair', async () => {
    const fallbackItem: NewsItemResponse = {
      ...SAMPLE_NEWS_ITEMS[0],
      citedAssets: [
        {
          displayLabel: 'Popcat (POPCAT)',
          quoteNavigation: {
            symbol: 'POPCAT',
            marketType: 'CRYPTO',
            requestedCurrency: 'BRL',
            resolvedCurrency: 'USD',
            pairLabel: 'POPCAT/USD',
            fallbackToUsdApplied: true,
            pairNoticePtBr:
              'Par direto em BRL indisponível para POPCAT; exibindo referência padrão em USD.',
            targetRoute: '/radar?symbol=POPCAT&quote=USD',
          },
        },
      ],
    };

    vi.spyOn(globalThis, 'fetch').mockImplementation(async () =>
      createJsonResponse(buildNewsPage([fallbackItem], { currency: 'BRL' })),
    );

    renderNewsPage({ initialCurrency: 'BRL' });

    const popcatLink = await screen.findByRole('link', {
      name: /Abrir gráfico de Popcat \(POPCAT\) em USD/i,
    });
    expect(popcatLink).toHaveAttribute('href', '/radar?symbol=POPCAT&quote=USD');
    expect(
      screen.getByText(/Par direto em BRL indisponível para POPCAT; exibindo referência padrão em USD\./i),
    ).toBeInTheDocument();
  });

  it('shows discrete stale badge & banner while preserving articles and supports manual refresh POST /api/v1/news/refresh', async () => {
    let isRefreshed = false;
    const postCalls: string[] = [];

    vi.spyOn(globalThis, 'fetch').mockImplementation(async (input, init) => {
      const url = typeof input === 'string' ? input : input.toString();
      const method = init?.method ?? 'GET';

      if (url.includes('/api/v1/news/refresh') && method === 'POST') {
        postCalls.push(url);
        isRefreshed = true;
        return createJsonResponse({
          refreshed: true,
          newlyIngestedCount: 2,
          asOf: '2026-12-12T16:00:00Z',
          stale: false,
          messagePtBr: 'Feed de notícias atualizado com sucesso.',
        });
      }

      if (url.startsWith('/api/v1/news') && method === 'GET') {
        if (!isRefreshed) {
          return createJsonResponse(
            buildNewsPage(SAMPLE_NEWS_ITEMS, {
              stale: true,
              dataStatus: 'STALE',
              staleNoticePtBr:
                'Provedor RSS temporariamente lento; mantendo últimas notícias salvas.',
            }),
          );
        }
        return createJsonResponse(
          buildNewsPage(SAMPLE_NEWS_ITEMS, {
            stale: false,
            dataStatus: 'FRESH',
            asOf: '2026-12-12T16:00:00Z',
          }),
        );
      }

      return createJsonResponse({}, 404);
    });

    const user = userEvent.setup();
    renderNewsPage();

    // Articles remain visible alongside stale badge and discrete notice
    expect(await screen.findByText(/Bitcoin renova volume institucional/i)).toBeInTheDocument();
    expect(screen.getByText(/Em cache ·/i)).toBeInTheDocument();
    expect(
      screen.getByText(/Provedor RSS temporariamente lento; mantendo últimas notícias salvas\./i),
    ).toBeInTheDocument();

    await user.click(screen.getByRole('button', { name: 'Atualizar agora' }));

    await waitFor(() => {
      expect(postCalls).toHaveLength(1);
      expect(screen.getByText(/Feed de notícias atualizado com sucesso\./i)).toBeInTheDocument();
      expect(screen.getByText(/Atualizado ·/i)).toBeInTheDocument();
    });
  });

  it('preserves previously loaded news when manual refresh hits RFC 9457 rate limit (429)', async () => {
    vi.spyOn(globalThis, 'fetch').mockImplementation(async (input, init) => {
      const url = typeof input === 'string' ? input : input.toString();
      const method = init?.method ?? 'GET';

      if (url.includes('/api/v1/news/refresh') && method === 'POST') {
        return createJsonResponse(
          {
            type: 'https://cryptostocks.local/errors/rate-limit-exceeded',
            title: 'Muitas Requisições',
            status: 429,
            detail: 'Limite temporário de atualização manual atingido. Aguarde alguns segundos.',
            code: 'RATE_LIMIT_EXCEEDED',
            timestamp: '2026-12-12T16:05:00Z',
            traceId: 'trace-news-429',
            retryAfterSeconds: 30,
          },
          429,
          { 'Retry-After': '30' },
        );
      }

      if (url.startsWith('/api/v1/news') && method === 'GET') {
        return createJsonResponse(buildNewsPage(SAMPLE_NEWS_ITEMS));
      }

      return createJsonResponse({}, 404);
    });

    const user = userEvent.setup();
    renderNewsPage();

    expect(await screen.findByText(/Bitcoin renova volume institucional/i)).toBeInTheDocument();

    await user.click(screen.getByRole('button', { name: 'Atualizar notícias' }));

    const alert = await screen.findByRole('alert');
    expect(alert).toHaveTextContent('Muitas Requisições');
    expect(alert).toHaveTextContent('RATE_LIMIT_EXCEEDED');

    // Previously loaded articles stay visible below the alert
    expect(screen.getByText(/Bitcoin renova volume institucional/i)).toBeInTheDocument();
    expect(screen.getByText(/Nvidia apresenta nova geração/i)).toBeInTheDocument();
  });

  it('switches to compact Lista rápida view powered by AnimatedList with lucide-react icons', async () => {
    vi.spyOn(globalThis, 'fetch').mockImplementation(async () =>
      createJsonResponse(buildNewsPage(SAMPLE_NEWS_ITEMS)),
    );

    const user = userEvent.setup();
    renderNewsPage();

    await screen.findByText(/Bitcoin renova volume institucional/i);

    await user.click(screen.getByRole('button', { name: 'Lista rápida' }));

    const listbox = await screen.findByRole('listbox');
    const options = within(listbox).getAllByRole('option');
    expect(options).toHaveLength(3);

    await user.click(options[1]);

    expect(
      screen.getByRole('heading', {
        level: 2,
        name: /Nvidia apresenta nova geração de aceleradores de data center/i,
      }),
    ).toBeInTheDocument();
  });
});
