import { QueryClient } from '@tanstack/react-query';
import { render, screen, waitFor, within } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { MemoryRouter, Route, Routes, useLocation } from 'react-router';
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest';
import { CurrencyProvider } from '@/app/providers/CurrencyContext';
import { QueryProvider } from '@/app/providers/QueryProvider';
import type {
  CurrencyCode,
  SocialAssetDetailResponse,
  SocialRankingPageResponse,
  SocialSignalSummary,
  SocialSourceStatusItem,
  SocialSourcesStatusResponse,
} from '@/shared/api/types';
import { SocialRankingPage } from '@/features/social/SocialRankingPage';

function createJsonResponse(
  body: unknown,
  status = 200,
  extraHeaders: Record<string, string> = {},
): Response {
  return new Response(JSON.stringify(body), {
    status,
    headers: { 'Content-Type': 'application/json', ...extraHeaders },
  });
}

const DEFAULT_SOURCES: SocialSourceStatusItem[] = [
  {
    sourceCode: 'BLUESKY_PUBLIC',
    displayName: 'Bluesky Public',
    sourceTier: 'FREE_PUBLIC',
    availabilityStatus: 'OPERATIONAL',
    degraded: false,
    userNoticePtBr: null,
    lastSuccessAt: '2026-12-12T15:30:00Z',
    lastAttemptAt: '2026-12-12T15:30:00Z',
    nextRetryAt: null,
  },
  {
    sourceCode: 'COINGECKO_TRENDING',
    displayName: 'CoinGecko Trending',
    sourceTier: 'FREE_PUBLIC',
    availabilityStatus: 'OPERATIONAL',
    degraded: false,
    userNoticePtBr: null,
    lastSuccessAt: '2026-12-12T15:00:00Z',
    lastAttemptAt: '2026-12-12T15:00:00Z',
    nextRetryAt: null,
  },
  {
    sourceCode: 'X_TWITTER',
    displayName: 'X / Twitter',
    sourceTier: 'RESTRICTED_OR_PAID',
    availabilityStatus: 'UNAVAILABLE_REGIONAL',
    degraded: true,
    userNoticePtBr:
      'X / Twitter indisponível nesta região ou restrito a plano pago. As métricas comunitárias seguem ativas via Bluesky Public e CoinGecko Trending.',
    lastSuccessAt: null,
    lastAttemptAt: '2026-12-12T15:30:00Z',
    nextRetryAt: '2026-12-12T16:00:00Z',
  },
];

function buildSignals(currency: CurrencyCode = 'USD'): SocialSignalSummary[] {
  const isBrl = currency === 'BRL';
  return [
    {
      assetSymbol: 'POPCAT',
      assetName: 'Popcat',
      rankPosition: 1,
      mentionCount: 1420,
      interactionCount: 38900,
      engagementScore: '94.8500',
      activityDeltaPct: '24.60',
      trendingRank: 1,
      contributingSources: ['BLUESKY_PUBLIC', 'COINGECKO_TRENDING'],
      quoteNavigation: {
        symbol: 'POPCAT',
        marketType: 'CRYPTO',
        requestedCurrency: currency,
        resolvedCurrency: 'USD',
        pairLabel: 'POPCAT/USD',
        fallbackToUsdApplied: isBrl,
        pairNoticePtBr: isBrl
          ? 'Par direto em BRL indisponível para POPCAT; exibindo referência padrão em USD.'
          : null,
        targetRoute: '/radar?symbol=POPCAT&quote=USD',
      },
      snapshotAt: '2026-12-12T15:30:00Z',
      stale: false,
    },
    {
      assetSymbol: 'DOGE',
      assetName: 'Dogecoin',
      rankPosition: 2,
      mentionCount: 1180,
      interactionCount: 42150,
      engagementScore: '89.1200',
      activityDeltaPct: '-3.45',
      trendingRank: 2,
      contributingSources: ['BLUESKY_PUBLIC', 'COINGECKO_TRENDING'],
      quoteNavigation: {
        symbol: 'DOGE',
        marketType: 'CRYPTO',
        requestedCurrency: currency,
        resolvedCurrency: isBrl ? 'BRL' : 'USD',
        pairLabel: isBrl ? 'DOGE/BRL' : 'DOGE/USD',
        fallbackToUsdApplied: false,
        pairNoticePtBr: null,
        targetRoute: isBrl
          ? '/radar?symbol=DOGE&quote=BRL'
          : '/radar?symbol=DOGE&quote=USD',
      },
      snapshotAt: '2026-12-12T15:30:00Z',
      stale: false,
    },
    {
      assetSymbol: 'SUI',
      assetName: 'Sui',
      rankPosition: 3,
      mentionCount: 890,
      interactionCount: 19400,
      engagementScore: '81.4000',
      activityDeltaPct: '8.15',
      trendingRank: null,
      contributingSources: ['BLUESKY_PUBLIC'],
      quoteNavigation: {
        symbol: 'SUI',
        marketType: 'CRYPTO',
        requestedCurrency: currency,
        resolvedCurrency: 'USD',
        pairLabel: 'SUI/USD',
        fallbackToUsdApplied: isBrl,
        pairNoticePtBr: isBrl
          ? 'Par direto em BRL indisponível para SUI; exibindo referência padrão em USD.'
          : null,
        targetRoute: '/radar?symbol=SUI&quote=USD',
      },
      snapshotAt: '2026-12-12T15:30:00Z',
      stale: false,
    },
  ];
}

function buildPopcatDetail(currency: CurrencyCode = 'USD'): SocialAssetDetailResponse {
  const signal = buildSignals(currency)[0];
  return {
    signal,
    influencers: [
      {
        sourceNetwork: 'BLUESKY_PUBLIC',
        profileHandle: '@macrocrypto.bsky.social',
        displayName: 'Macro Crypto Research',
        profileUrl: 'https://bsky.app/profile/macrocrypto.bsky.social',
        followerCount: 48200,
        interactionTotal: 6150,
        mentionCount: 14,
        relevanceScore: '96.4000',
        externalLink: true,
      },
      {
        sourceNetwork: 'BLUESKY_PUBLIC',
        profileHandle: '@unsafe.example',
        displayName: 'Perfil Sem HTTPS',
        profileUrl: 'javascript:alert(1)',
        followerCount: 1200,
        interactionTotal: 250,
        mentionCount: 2,
        relevanceScore: '42.0000',
        externalLink: true,
      },
    ],
    sourceStatuses: DEFAULT_SOURCES,
    nonAdvisoryNotice:
      'Alto engajamento comunitário ou menções por influenciadores não configuram recomendação de compra ou venda.',
  };
}

function LocationProbe() {
  const location = useLocation();
  return (
    <div data-testid="location-probe">
      {location.pathname}
      {location.search}
    </div>
  );
}

function renderSocialPage(options: { initialCurrency?: CurrencyCode } = {}) {
  const queryClient = new QueryClient({
    defaultOptions: {
      queries: { retry: false },
      mutations: { retry: false },
    },
  });

  return render(
    <QueryProvider client={queryClient}>
      <CurrencyProvider
        initialCurrency={options.initialCurrency ?? 'USD'}
        disableRemoteSync
      >
        <MemoryRouter initialEntries={['/social']}>
          <Routes>
            <Route path="/social" element={<SocialRankingPage />} />
            <Route path="/radar" element={<LocationProbe />} />
          </Routes>
        </MemoryRouter>
      </CurrencyProvider>
    </QueryProvider>,
  );
}

describe('SocialRankingPage (US2 — T041 / T048)', () => {
  beforeEach(() => {
    window.localStorage.clear();
  });

  afterEach(() => {
    vi.restoreAllMocks();
  });

  it('renders ranking, searches with input-clear-dissolve, sorts via controls/headers, and displays NonAdvisoryNotice', async () => {
    const user = userEvent.setup();
    const requestedUrls: string[] = [];

    vi.spyOn(globalThis, 'fetch').mockImplementation(async (input) => {
      const url = typeof input === 'string' ? input : input instanceof URL ? input.toString() : input.url;
      requestedUrls.push(url);

      if (url.startsWith('/api/v1/social/ranking')) {
        const parsed = new URL(url, 'http://localhost');
        const q = (parsed.searchParams.get('q') ?? '').trim().toUpperCase();
        const sort = parsed.searchParams.get('sort') ?? 'rank,asc';

        let items = buildSignals('USD');
        if (q) {
          items = items.filter(
            (item) =>
              item.assetSymbol.includes(q) || item.assetName.toUpperCase().includes(q),
          );
        }
        if (sort === 'mentionCount,desc') {
          items = [...items].sort((a, b) => b.mentionCount - a.mentionCount);
        } else if (sort === 'interactionCount,desc') {
          items = [...items].sort((a, b) => b.interactionCount - a.interactionCount);
        } else if (sort === 'activityDeltaPct,asc') {
          items = [...items].sort(
            (a, b) => Number(a.activityDeltaPct ?? 0) - Number(b.activityDeltaPct ?? 0),
          );
        }

        const payload: SocialRankingPageResponse = {
          items,
          page: 0,
          size: 25,
          totalElements: items.length,
          totalPages: 1,
          asOf: '2026-12-12T15:30:00Z',
          stale: false,
          dataStatus: 'PARTIAL',
          currency: 'USD',
          sourceStatuses: DEFAULT_SOURCES,
          nonAdvisoryNotice:
            'Alto engajamento comunitário ou menções por influenciadores não configuram recomendação de compra ou venda.',
        };
        return createJsonResponse(payload);
      }

      return createJsonResponse({ status: 404, title: 'Not Found', detail: 'Not found', code: 'RESOURCE_NOT_FOUND', type: 'about:blank', timestamp: '2026-12-12T15:30:00Z', traceId: 't1' }, 404);
    });

    renderSocialPage();

    expect(await screen.findByRole('heading', { level: 1, name: 'Social' })).toBeInTheDocument();
    expect(await screen.findByText('POPCAT')).toBeInTheDocument();
    expect(screen.getByText('DOGE')).toBeInTheDocument();
    expect(screen.getByText('SUI')).toBeInTheDocument();

    // NonAdvisoryNotice must be clearly visible
    expect(
      screen.getByText(/não configuram recomendação de compra ou venda/i),
    ).toBeInTheDocument();

    // Search for POPCAT
    const searchInput = screen.getByRole('searchbox', {
      name: 'Buscar criptoativo no ranking social',
    });
    await user.type(searchInput, 'POPCAT');

    await waitFor(() => {
      expect(requestedUrls.some((url) => url.includes('q=POPCAT'))).toBe(true);
    });
    await waitFor(() => {
      expect(screen.queryByText('DOGE')).not.toBeInTheDocument();
    });
    expect(screen.getByText('POPCAT')).toBeInTheDocument();

    // Clear search via input-clear-dissolve button
    const clearButton = screen.getByRole('button', { name: 'Limpar busca' });
    await user.click(clearButton);

    await waitFor(() => {
      expect(screen.getByText('DOGE')).toBeInTheDocument();
    });

    // Sort via dropdown selector
    const sortSelect = screen.getByLabelText('Ordenar por');
    await user.selectOptions(sortSelect, 'interactionCount,desc');

    await waitFor(() => {
      expect(
        requestedUrls.some((url) => url.includes('sort=interactionCount%2Cdesc')),
      ).toBe(true);
    });

    // Sort via DataTable column header button
    const mentionsHeaderBtn = screen.getByRole('button', { name: /Menções/i });
    await user.click(mentionsHeaderBtn);

    await waitFor(() => {
      expect(requestedUrls.some((url) => url.includes('sort=mentionCount%2Cdesc'))).toBe(true);
    });
  });

  it('opens AssetSocialDetailDrawer with panel-reveal, renders SafeExternalLink influencers, and closes on ESC', async () => {
    const user = userEvent.setup();

    vi.spyOn(globalThis, 'fetch').mockImplementation(async (input) => {
      const url = typeof input === 'string' ? input : input instanceof URL ? input.toString() : input.url;

      if (url.startsWith('/api/v1/social/ranking')) {
        const payload: SocialRankingPageResponse = {
          items: buildSignals('USD'),
          page: 0,
          size: 25,
          totalElements: 3,
          totalPages: 1,
          asOf: '2026-12-12T15:30:00Z',
          stale: false,
          dataStatus: 'PARTIAL',
          currency: 'USD',
          sourceStatuses: DEFAULT_SOURCES,
          nonAdvisoryNotice:
            'Alto engajamento comunitário ou menções por influenciadores não configuram recomendação de compra ou venda.',
        };
        return createJsonResponse(payload);
      }

      if (url.startsWith('/api/v1/social/assets/POPCAT')) {
        return createJsonResponse(buildPopcatDetail('USD'));
      }

      return createJsonResponse({ status: 404, title: 'Not Found', detail: 'Not found', code: 'RESOURCE_NOT_FOUND', type: 'about:blank', timestamp: '2026-12-12T15:30:00Z', traceId: 't2' }, 404);
    });

    renderSocialPage();

    const influencersBtn = await screen.findByRole('button', {
      name: 'Ver influenciadores de POPCAT',
    });
    await user.click(influencersBtn);

    const dialog = await screen.findByRole('dialog');
    expect(dialog).toBeInTheDocument();
    expect(dialog.querySelector('.t-panel-slide[data-open="true"]')).not.toBeNull();

    const influencerLink = await within(dialog).findByRole('link', {
      name: /Abrir perfil externo de Macro Crypto Research/i,
    });
    expect(influencerLink).toHaveAttribute(
      'href',
      'https://bsky.app/profile/macrocrypto.bsky.social',
    );
    expect(influencerLink).toHaveAttribute('target', '_blank');
    expect(influencerLink).toHaveAttribute('rel', 'noopener noreferrer');

    // Unsafe javascript: URL must NOT render as an interactive anchor
    expect(within(dialog).getByText('Perfil Sem HTTPS')).toBeInTheDocument();
    expect(
      within(dialog).queryByRole('link', { name: /Perfil Sem HTTPS/i }),
    ).not.toBeInTheDocument();

    // NonAdvisoryNotice inside drawer
    expect(
      within(dialog).getByText(/não configuram recomendação de compra ou venda/i),
    ).toBeInTheDocument();

    // ESC closes drawer
    await user.keyboard('{Escape}');
    await waitFor(() => {
      expect(screen.queryByRole('dialog')).not.toBeInTheDocument();
    });
  });

  it('strictly preserves ?quote=USD (0% accidental BRL redirect) in table and drawer chart links', async () => {
    const user = userEvent.setup();

    vi.spyOn(globalThis, 'fetch').mockImplementation(async (input) => {
      const url = typeof input === 'string' ? input : input instanceof URL ? input.toString() : input.url;

      if (url.startsWith('/api/v1/social/ranking')) {
        const tamperedSignals = buildSignals('USD');
        // Simulate accidental BRL target from upstream to verify frontend guard enforces USD
        tamperedSignals[0] = {
          ...tamperedSignals[0],
          quoteNavigation: {
            ...tamperedSignals[0].quoteNavigation,
            resolvedCurrency: 'BRL',
            pairLabel: 'POPCAT/BRL',
            targetRoute: '/radar?symbol=POPCAT&quote=BRL',
          },
        };
        const payload: SocialRankingPageResponse = {
          items: tamperedSignals,
          page: 0,
          size: 25,
          totalElements: 3,
          totalPages: 1,
          asOf: '2026-12-12T15:30:00Z',
          stale: false,
          dataStatus: 'FRESH',
          currency: 'USD',
          sourceStatuses: DEFAULT_SOURCES.slice(0, 2),
          nonAdvisoryNotice:
            'Alto engajamento comunitário não constitui recomendação de compra ou venda.',
        };
        return createJsonResponse(payload);
      }

      return createJsonResponse({ status: 404, title: 'Not Found', detail: 'Not found', code: 'RESOURCE_NOT_FOUND', type: 'about:blank', timestamp: '2026-12-12T15:30:00Z', traceId: 't3' }, 404);
    });

    renderSocialPage({ initialCurrency: 'USD' });

    const popcatChartLink = await screen.findByRole('link', {
      name: 'Abrir gráfico de POPCAT em USD',
    });
    expect(popcatChartLink).toHaveAttribute('href', '/radar?symbol=POPCAT&quote=USD');
    expect(popcatChartLink.getAttribute('href')).not.toContain('quote=BRL');

    await user.click(popcatChartLink);
    const probe = await screen.findByTestId('location-probe');
    expect(probe).toHaveTextContent('/radar?symbol=POPCAT&quote=USD');
  });

  it('shows transparent USD fallback notice in drawer when BRL is explicitly configured for an asset without BRL pair', async () => {
    const user = userEvent.setup();

    vi.spyOn(globalThis, 'fetch').mockImplementation(async (input) => {
      const url = typeof input === 'string' ? input : input instanceof URL ? input.toString() : input.url;

      if (url.startsWith('/api/v1/social/ranking')) {
        const payload: SocialRankingPageResponse = {
          items: buildSignals('BRL'),
          page: 0,
          size: 25,
          totalElements: 3,
          totalPages: 1,
          asOf: '2026-12-12T15:30:00Z',
          stale: false,
          dataStatus: 'FRESH',
          currency: 'BRL',
          sourceStatuses: DEFAULT_SOURCES.slice(0, 2),
          nonAdvisoryNotice:
            'Alto engajamento comunitário não constitui recomendação de compra ou venda.',
        };
        return createJsonResponse(payload);
      }

      if (url.startsWith('/api/v1/social/assets/POPCAT')) {
        return createJsonResponse(buildPopcatDetail('BRL'));
      }

      return createJsonResponse({ status: 404, title: 'Not Found', detail: 'Not found', code: 'RESOURCE_NOT_FOUND', type: 'about:blank', timestamp: '2026-12-12T15:30:00Z', traceId: 't4' }, 404);
    });

    renderSocialPage({ initialCurrency: 'BRL' });

    // DOGE supports BRL directly, POPCAT falls back to USD explicitly
    const dogeChartLink = await screen.findByRole('link', {
      name: 'Abrir gráfico de DOGE em BRL',
    });
    expect(dogeChartLink).toHaveAttribute('href', '/radar?symbol=DOGE&quote=BRL');

    const popcatChartLink = screen.getByRole('link', {
      name: 'Abrir gráfico de POPCAT em USD',
    });
    expect(popcatChartLink).toHaveAttribute('href', '/radar?symbol=POPCAT&quote=USD');

    await user.click(screen.getByRole('button', { name: 'Ver influenciadores de POPCAT' }));
    const dialog = await screen.findByRole('dialog');
    expect(
      await within(dialog).findByText(/Par direto em BRL indisponível para POPCAT/i),
    ).toBeInTheDocument();
  });

  it('renders isolated SourceDegradationBanner for degraded X/Twitter without breaking ranking and triggers POST /api/v1/social/sources/refresh on retry', async () => {
    const user = userEvent.setup();
    let refreshCalled = 0;

    vi.spyOn(globalThis, 'fetch').mockImplementation(async (input, init) => {
      const url = typeof input === 'string' ? input : input instanceof URL ? input.toString() : input.url;
      const method = init?.method ?? 'GET';

      if (url.startsWith('/api/v1/social/ranking') && method === 'GET') {
        const payload: SocialRankingPageResponse = {
          items: buildSignals('USD'),
          page: 0,
          size: 25,
          totalElements: 3,
          totalPages: 1,
          asOf: '2026-12-12T15:30:00Z',
          stale: false,
          dataStatus: 'PARTIAL',
          currency: 'USD',
          sourceStatuses: DEFAULT_SOURCES,
          nonAdvisoryNotice:
            'Alto engajamento comunitário não constitui recomendação de compra ou venda.',
        };
        return createJsonResponse(payload);
      }

      if (url.startsWith('/api/v1/social/sources/refresh') && method === 'POST') {
        refreshCalled += 1;
        const payload: SocialSourcesStatusResponse = {
          overallStatus: 'PARTIAL',
          cadenceMinutes: 30,
          sources: DEFAULT_SOURCES.map((source) =>
            source.sourceCode === 'X_TWITTER'
              ? {
                  ...source,
                  userNoticePtBr:
                    'Nova verificação concluída: X / Twitter segue indisponível nesta região; Bluesky e CoinGecko operacionais.',
                }
              : source,
          ),
          evaluatedAt: '2026-12-12T15:35:00Z',
        };
        return createJsonResponse(payload);
      }

      return createJsonResponse({ status: 404, title: 'Not Found', detail: 'Not found', code: 'RESOURCE_NOT_FOUND', type: 'about:blank', timestamp: '2026-12-12T15:30:00Z', traceId: 't5' }, 404);
    });

    renderSocialPage();

    // Isolated degradation stack is shown for X/Twitter while ranking remains operational
    const degradationStack = await screen.findByTestId('social-degradation-stack');
    expect(
      within(degradationStack).getByText(/Indisponibilidade parcial: X \/ Twitter/i),
    ).toBeInTheDocument();
    expect(screen.getByText('POPCAT')).toBeInTheDocument();

    const retryButton = within(degradationStack).getByRole('button', {
      name: 'Tentar novamente',
    });
    await user.click(retryButton);

    await waitFor(() => {
      expect(refreshCalled).toBe(1);
    });
    expect(
      await within(degradationStack).findByText(/Nova verificação concluída/i),
    ).toBeInTheDocument();
  });

  it('handles 429 rate-limit response on refresh gracefully while preserving the ranking table', async () => {
    const user = userEvent.setup();

    vi.spyOn(globalThis, 'fetch').mockImplementation(async (input, init) => {
      const url = typeof input === 'string' ? input : input instanceof URL ? input.toString() : input.url;
      const method = init?.method ?? 'GET';

      if (url.startsWith('/api/v1/social/ranking') && method === 'GET') {
        const payload: SocialRankingPageResponse = {
          items: buildSignals('USD'),
          page: 0,
          size: 25,
          totalElements: 3,
          totalPages: 1,
          asOf: '2026-12-12T15:30:00Z',
          stale: true,
          dataStatus: 'STALE',
          currency: 'USD',
          sourceStatuses: DEFAULT_SOURCES,
          nonAdvisoryNotice:
            'Alto engajamento comunitário não constitui recomendação de compra ou venda.',
        };
        return createJsonResponse(payload);
      }

      if (url.startsWith('/api/v1/social/sources/refresh') && method === 'POST') {
        return createJsonResponse(
          {
            type: 'https://cryptostocks.local/errors/rate-limit-exceeded',
            title: 'Muitas requisições',
            status: 429,
            detail: 'Aguarde antes de solicitar nova atualização das fontes sociais.',
            code: 'RATE_LIMIT_EXCEEDED',
            timestamp: '2026-12-12T15:35:00Z',
            traceId: 'rate-1',
            retryAfterSeconds: 45,
          },
          429,
          { 'Retry-After': '45' },
        );
      }

      return createJsonResponse({ status: 404, title: 'Not Found', detail: 'Not found', code: 'RESOURCE_NOT_FOUND', type: 'about:blank', timestamp: '2026-12-12T15:30:00Z', traceId: 't6' }, 404);
    });

    renderSocialPage();

    expect(await screen.findByText('POPCAT')).toBeInTheDocument();
    expect(screen.getByText(/Em cache/i)).toBeInTheDocument();

    const refreshButton = screen.getByRole('button', { name: 'Atualizar fontes' });
    await user.click(refreshButton);

    expect(await screen.findByText(/Nova tentativa sugerida em 45s/i)).toBeInTheDocument();
    // Ranking table stays intact
    expect(screen.getByText('POPCAT')).toBeInTheDocument();
  });
});
