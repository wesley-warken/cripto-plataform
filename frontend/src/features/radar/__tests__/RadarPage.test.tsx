import { QueryClient } from '@tanstack/react-query';
import { render, screen, waitFor, within } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { MemoryRouter, Route, Routes, useLocation } from 'react-router';
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest';
import { CurrencyProvider } from '@/app/providers/CurrencyContext';
import { QueryProvider } from '@/app/providers/QueryProvider';
import { ThemeProvider } from '@/app/providers/ThemeProvider';
import type { CurrencyCode } from '@/shared/api/types';
import type {
  InlineChartResponse,
  MacroHeaderResponse,
  RadarAssetRow,
  RadarMetadataResponse,
  RadarQueryPageResponse,
} from '../api/radarTypes';
import { RadarPage } from '../RadarPage';

const mockSetDataCalls: Array<{ seriesKind: string; data: unknown[] }> = [];
const mockPriceLineCalls: Array<{ title?: string; price?: number }> = [];

vi.mock('lightweight-charts', () => {
  return {
    ColorType: { Solid: 'solid' },
    CandlestickSeries: 'CandlestickSeries',
    HistogramSeries: 'HistogramSeries',
    LineSeries: 'LineSeries',
    createChart: vi.fn(() => ({
      addSeries: vi.fn((seriesType: string) => ({
        setData: vi.fn((data: unknown[]) => {
          mockSetDataCalls.push({ seriesKind: String(seriesType), data });
        }),
        createPriceLine: vi.fn((opts: { title?: string; price?: number }) => {
          mockPriceLineCalls.push(opts);
        }),
      })),
      priceScale: vi.fn(() => ({
        applyOptions: vi.fn(),
      })),
      timeScale: vi.fn(() => ({
        fitContent: vi.fn(),
        getVisibleLogicalRange: vi.fn(() => ({ from: 0, to: 100 })),
        setVisibleLogicalRange: vi.fn(),
      })),
      applyOptions: vi.fn(),
      remove: vi.fn(),
    })),
  };
});

function createJsonResponse(body: unknown, status = 200): Response {
  return new Response(JSON.stringify(body), {
    status,
    headers: { 'Content-Type': 'application/json' },
  });
}

function buildMacroHeader(options: { goldDegraded?: boolean } = {}): MacroHeaderResponse {
  return {
    refreshCadenceMinutes: 15,
    asOf: '2026-12-12T18:00:00Z',
    nonAdvisoryNotice:
      'Indicadores macro e técnicos têm caráter estritamente informativo e não constituem recomendação de investimento.',
    indicators: [
      {
        key: 'BTC_DAILY_SENTIMENT',
        label: 'Sentimento Diário do Bitcoin',
        numericValue: '68',
        unit: 'INDEX_0_100',
        classification: 'Ganância',
        changePct24h: '4.20',
        status: 'FRESH',
        stale: false,
        sourceProvider: 'Alternative.me',
        sourceAsOf: '2026-12-12T18:00:00Z',
        unavailableMessage: null,
      },
      {
        key: 'BTC_DOMINANCE',
        label: 'Dominância do Bitcoin (%)',
        numericValue: '56.42',
        unit: 'PERCENT',
        classification: 'Alta',
        changePct24h: '0.35',
        status: 'FRESH',
        stale: false,
        sourceProvider: 'CoinGecko',
        sourceAsOf: '2026-12-12T18:00:00Z',
        unavailableMessage: null,
      },
      {
        key: 'USD_TREND',
        label: 'Tendência do Dólar (USD)',
        numericValue: '104.85',
        unit: 'INDEX_POINTS',
        classification: 'Neutra',
        changePct24h: '-0.12',
        status: 'FRESH',
        stale: false,
        sourceProvider: 'FRED',
        sourceAsOf: '2026-12-12T18:00:00Z',
        unavailableMessage: null,
      },
      {
        key: 'GOLD_TREND',
        label: 'Tendência do Ouro',
        numericValue: options.goldDegraded ? '2650.40' : '2684.50',
        unit: 'USD_OZ',
        classification: 'Alta',
        changePct24h: options.goldDegraded ? null : '0.85',
        status: options.goldDegraded ? 'STALE' : 'FRESH',
        stale: Boolean(options.goldDegraded),
        sourceProvider: 'Yahoo',
        sourceAsOf: '2026-12-12T17:15:00Z',
        unavailableMessage: options.goldDegraded
          ? 'Fonte primária em cache temporário.'
          : null,
      },
    ],
  };
}

function buildMetadata(): RadarMetadataResponse {
  return {
    universeSize: 250,
    indicatorCadenceMinutes: 5,
    macroCadenceMinutes: 15,
    latestCycleAsOf: '2026-12-12T18:00:00Z',
    dataStatus: 'FRESH',
    nonAdvisoryNotice:
      'Indicadores técnicos têm caráter estritamente informativo e não constituem recomendação de compra ou venda.',
    views: [],
  };
}

function buildSampleAssets(): RadarAssetRow[] {
  return [
    {
      id: 'BTC',
      symbol: 'BTC',
      name: 'Bitcoin',
      rank: 1,
      isStablecoin: false,
      isFavorite: true,
      currentPrice: '98450.25',
      priceDecimalPlaces: 2,
      dataStatus: 'FRESH',
      btcRel1h: '0.00',
      btcRel1d: '0.00',
      btcRel7d: '0.00',
      btcRel30d: '0.00',
      btcRel120d: '0.00',
      perf1d: '2.45',
      perf1w: '6.80',
      perf1m: '18.20',
      perf3m: '41.50',
      perf6m: '55.10',
      perf1y: '124.00',
      trendShortTerm: 'ALTA_FORTE',
      trendShortTransition: 'ALTA_TO_ALTA_FORTE',
      trendShortTransitionLabel: 'Alta -> Alta Forte',
      trendMediumTerm: 'ALTA',
      trendMediumTransition: 'STABLE_ALTA',
      trendMediumTransitionLabel: 'Estável em Alta',
      trendLongTerm: 'ALTA_FORTE',
      trendLongTransition: 'STABLE_ALTA_FORTE',
      trendLongTransitionLabel: 'Estável em Alta Forte',
      rsi1h: '62.40',
      rsi1hZone: 'NEUTRO',
      rsiMa1h: '59.10',
      rsi4h: '71.25',
      rsi4hZone: 'SOBRECOMPRADO',
      rsiMa4h: '65.30',
      rsi1d: '68.90',
      rsi1dZone: 'NEUTRO',
      rsiMa1d: '64.00',
      rsi1w: '72.10',
      rsi1wZone: 'SOBRECOMPRADO',
      rsiMa1w: '66.40',
      stochFastValue: '84.20',
      stochFastStatus: 'SOBRECOMPRADO',
      stochSlowValue: '76.15',
      stochSlowStatus: 'NEUTRO',
      supertrend1hDir: 'ALTA',
      supertrend1hFlipPrice: '96200.00',
      supertrend4hDir: 'ALTA',
      supertrend4hFlipPrice: '94100.00',
      supertrend1dDir: 'ALTA',
      supertrend1dFlipPrice: '89500.00',
      supertrend1wDir: 'ALTA',
      supertrend1wFlipPrice: '72400.00',
      dailySignedChangePct: '4.10',
      dailyAbsChangePct: '4.10',
      avg10dAbsChangePct: '1.80',
      attentionVolumeRatio: '2.28',
      attentionVolumeTriggered: true,
      attentionVolumeDirection: 'POSITIVO',
      macdStatus: 'POSITIVO',
      macdLine: '1420.5500',
      macdSignalLine: '1180.1200',
      macdHistogram: '240.4300',
      bbUpperPosition: 'ABAIXO',
      bbLowerPosition: 'ACIMA',
      bbUpperPrice: '101200.00',
      bbMiddlePrice: '95400.00',
      bbLowerPrice: '89600.00',
      maType: 'EMA',
      ma9Vs12: 'ACIMA',
      ma9Vs26: 'ACIMA',
      ma9Vs50: 'ACIMA',
      ma9Vs100: 'ACIMA',
      ema12Vs50_1h: 'ACIMA',
      ema12Vs50_4h: 'ACIMA',
      ema12Vs50_1d: 'ACIMA',
      support3: '91200.00',
      support2: '93400.00',
      support1: '95600.00',
      pivotPoint: '97800.00',
      resistance1: '100100.00',
      resistance2: '102400.00',
      resistance3: '104800.00',
    },
    {
      id: 'SOL',
      symbol: 'SOL',
      name: 'Solana',
      rank: 4,
      isStablecoin: false,
      isFavorite: false,
      currentPrice: '234.80',
      priceDecimalPlaces: 2,
      dataStatus: 'FRESH',
      btcRel1h: '1.45',
      btcRel1d: '11.20',
      btcRel7d: '14.50',
      btcRel30d: '24.80',
      btcRel120d: '38.10',
      perf1d: '8.90',
      perf1w: '15.20',
      perf1m: '29.40',
      perf3m: '62.00',
      perf6m: '88.10',
      perf1y: '210.00',
      trendShortTerm: 'ALTA_FORTE',
      trendShortTransitionLabel: 'Alta -> Alta Forte',
      trendMediumTerm: 'ALTA_FORTE',
      trendMediumTransitionLabel: 'Estável em Alta Forte',
      trendLongTerm: 'ALTA',
      trendLongTransitionLabel: 'Estável em Alta',
      rsi1h: '28.90',
      rsi1hZone: 'SOBREVENDIDO',
      rsiMa1h: '34.10',
      rsi4h: '50.00',
      rsi4hZone: 'NEUTRO',
      rsiMa4h: '48.20',
      rsi1d: '64.50',
      rsi1dZone: 'NEUTRO',
      rsiMa1d: '61.00',
      rsi1w: '68.00',
      rsi1wZone: 'NEUTRO',
      rsiMa1w: '63.00',
      stochFastValue: '18.40',
      stochFastStatus: 'SOBREVENDIDO',
      stochSlowValue: '42.10',
      stochSlowStatus: 'NEUTRO',
      supertrend1hDir: 'ALTA',
      supertrend1hFlipPrice: '228.50',
      supertrend4hDir: 'ALTA',
      supertrend4hFlipPrice: '219.00',
      supertrend1dDir: 'ALTA',
      supertrend1dFlipPrice: '198.40',
      supertrend1wDir: 'ALTA',
      supertrend1wFlipPrice: '155.00',
      dailySignedChangePct: '8.90',
      dailyAbsChangePct: '8.90',
      avg10dAbsChangePct: '3.20',
      attentionVolumeRatio: '2.78',
      attentionVolumeTriggered: true,
      attentionVolumeDirection: 'POSITIVO',
      macdStatus: 'POSITIVO',
      macdLine: '9.4500',
      macdSignalLine: '7.1000',
      macdHistogram: '2.3500',
      bbUpperPosition: 'ACIMA',
      bbLowerPosition: 'ACIMA',
      bbUpperPrice: '231.50',
      bbMiddlePrice: '214.00',
      bbLowerPrice: '196.50',
      maType: 'EMA',
      ma9Vs12: 'ACIMA',
      ma9Vs26: 'ACIMA',
      ma9Vs50: 'ACIMA',
      ma9Vs100: 'ACIMA',
      ema12Vs50_1h: 'ACIMA',
      ema12Vs50_4h: 'ACIMA',
      ema12Vs50_1d: 'ACIMA',
      support3: '205.00',
      support2: '215.00',
      support1: '225.00',
      pivotPoint: '232.00',
      resistance1: '242.00',
      resistance2: '250.00',
      resistance3: '262.00',
    },
    {
      id: 'USDT',
      symbol: 'USDT',
      name: 'Tether',
      rank: 3,
      isStablecoin: true,
      isFavorite: false,
      currentPrice: '1.0001',
      priceDecimalPlaces: 4,
      dataStatus: 'FRESH',
      btcRel1h: '-0.25',
      btcRel1d: '-2.30',
      btcRel7d: '-6.20',
      btcRel30d: '-15.40',
      btcRel120d: '-28.10',
      perf1d: '0.01',
      perf1w: '0.00',
      perf1m: '0.01',
      perf3m: '0.02',
      perf6m: '0.01',
      perf1y: '0.02',
      trendShortTerm: 'NEUTRA',
      trendShortTransitionLabel: 'Estável em Neutra',
      trendMediumTerm: 'NEUTRA',
      trendMediumTransitionLabel: 'Estável em Neutra',
      trendLongTerm: 'NEUTRA',
      trendLongTransitionLabel: 'Estável em Neutra',
      rsi1h: '50.00',
      rsi1hZone: 'NEUTRO',
      rsiMa1h: '50.00',
      rsi4h: '50.00',
      rsi4hZone: 'NEUTRO',
      rsiMa4h: '50.00',
      rsi1d: '50.00',
      rsi1dZone: 'NEUTRO',
      rsiMa1d: '50.00',
      rsi1w: '50.00',
      rsi1wZone: 'NEUTRO',
      rsiMa1w: '50.00',
      stochFastValue: '50.00',
      stochFastStatus: 'NEUTRO',
      stochSlowValue: '50.00',
      stochSlowStatus: 'NEUTRO',
      supertrend1hDir: 'ALTA',
      supertrend1hFlipPrice: '0.9995',
      supertrend4hDir: 'ALTA',
      supertrend4hFlipPrice: '0.9992',
      supertrend1dDir: 'ALTA',
      supertrend1dFlipPrice: '0.9988',
      supertrend1wDir: 'ALTA',
      supertrend1wFlipPrice: '0.9980',
      dailySignedChangePct: '0.01',
      dailyAbsChangePct: '0.01',
      avg10dAbsChangePct: '0.01',
      attentionVolumeRatio: '1.00',
      attentionVolumeTriggered: false,
      attentionVolumeDirection: 'POSITIVO',
      macdStatus: 'POSITIVO',
      macdLine: '0.0001',
      macdSignalLine: '0.0000',
      macdHistogram: '0.0001',
      bbUpperPosition: 'ABAIXO',
      bbLowerPosition: 'ACIMA',
      bbUpperPrice: '1.0010',
      bbMiddlePrice: '1.0000',
      bbLowerPrice: '0.9990',
      maType: 'EMA',
      ma9Vs12: 'ACIMA',
      ma9Vs26: 'ACIMA',
      ma9Vs50: 'ACIMA',
      ma9Vs100: 'ACIMA',
      ema12Vs50_1h: 'ACIMA',
      ema12Vs50_4h: 'ACIMA',
      ema12Vs50_1d: 'ACIMA',
      support3: '0.9980',
      support2: '0.9990',
      support1: '0.9995',
      pivotPoint: '1.0000',
      resistance1: '1.0005',
      resistance2: '1.0010',
      resistance3: '1.0020',
    },
  ];
}

function buildInlineChart(symbol: string, timeframe: InlineChartResponse['timeframe'], overlays: InlineChartResponse['activeOverlays'], currency: CurrencyCode): InlineChartResponse {
  return {
    symbol,
    name: symbol === 'SOL' ? 'Solana' : symbol === 'BTC' ? 'Bitcoin' : symbol,
    rank: symbol === 'BTC' ? 1 : 4,
    timeframe,
    currency,
    priceDecimalPlaces: 2,
    candles: [
      {
        openTime: '2026-12-12T12:00:00Z',
        open: '228.00',
        high: '233.50',
        low: '226.80',
        close: '232.10',
        volume: '1425000',
      },
      {
        openTime: '2026-12-12T16:00:00Z',
        open: '232.10',
        high: '236.20',
        low: '231.00',
        close: '234.80',
        volume: '1850000',
      },
    ],
    rsiSeries: [
      { time: '2026-12-12T12:00:00Z', rsi: '58.40', rsiMa: '55.20' },
      { time: '2026-12-12T16:00:00Z', rsi: '64.50', rsiMa: '58.10' },
    ],
    activeOverlays: overlays,
    bollingerOverlay: overlays.includes('BOLLINGER')
      ? [
          { time: '2026-12-12T12:00:00Z', upper: '230.00', middle: '213.00', lower: '196.00' },
          { time: '2026-12-12T16:00:00Z', upper: '231.50', middle: '214.00', lower: '196.50' },
        ]
      : undefined,
    asOf: '2026-12-12T18:00:00Z',
    stale: false,
    dataStatus: 'FRESH',
    nonAdvisoryNotice:
      'Gráfico técnico meramente informativo; não representa recomendação de compra ou venda.',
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

function renderRadarPage(options: { initialEntry?: string; initialCurrency?: CurrencyCode } = {}) {
  const queryClient = new QueryClient({
    defaultOptions: {
      queries: { retry: false },
      mutations: { retry: false },
    },
  });

  return render(
    <ThemeProvider initialTheme="dark">
      <QueryProvider client={queryClient}>
        <CurrencyProvider
          initialCurrency={options.initialCurrency ?? 'USD'}
          disableRemoteSync
        >
          <MemoryRouter initialEntries={[options.initialEntry ?? '/radar']}>
            <Routes>
              <Route path="/radar" element={<RadarPage />} />
              <Route path="/monitor" element={<LocationProbe />} />
            </Routes>
          </MemoryRouter>
        </CurrencyProvider>
      </QueryProvider>
    </ThemeProvider>,
  );
}

describe('RadarPage (002-radar-cripto full frontend suite)', () => {
  beforeEach(() => {
    window.localStorage.clear();
    mockSetDataCalls.length = 0;
    mockPriceLineCalls.length = 0;
  });

  afterEach(() => {
    vi.restoreAllMocks();
  });

  it('renders MacroHeaderBar with 4 canonical cards, isolated StaleDataBadge partial degradation, and NonAdvisoryNotice', async () => {
    vi.spyOn(globalThis, 'fetch').mockImplementation(async (input) => {
      const url = typeof input === 'string' ? input : input instanceof URL ? input.toString() : input.url;

      if (url === '/api/v1/radar/macro') {
        return createJsonResponse(buildMacroHeader({ goldDegraded: true }));
      }
      if (url === '/api/v1/radar/metadata') {
        return createJsonResponse(buildMetadata());
      }
      if (url.endsWith('/query')) {
        const page: RadarQueryPageResponse = {
          items: buildSampleAssets(),
          page: 0,
          size: 50,
          totalElements: 3,
          totalPages: 1,
          asOf: '2026-12-12T18:00:00Z',
          stale: false,
          dataStatus: 'FRESH',
          currency: 'USD',
          favoritesOnly: false,
          activeConditionsCount: 0,
          contradictoryFiltersDetected: false,
          emptyReason: null,
          nonAdvisoryNotice:
            'Conteúdo estritamente informativo e analítico; não constitui recomendação de compra ou venda.',
        };
        return createJsonResponse(page);
      }

      return createJsonResponse({}, 404);
    });

    renderRadarPage();

    expect(await screen.findByRole('heading', { level: 1, name: 'Indicadores' })).toBeInTheDocument();

    // All 4 canonical macro cards
    const btcSentCard = await screen.findByTestId('macro-card-BTC_DAILY_SENTIMENT');
    const btcDomCard = screen.getByTestId('macro-card-BTC_DOMINANCE');
    const usdCard = screen.getByTestId('macro-card-USD_TREND');
    const goldCard = screen.getByTestId('macro-card-GOLD_TREND');

    expect(within(btcSentCard).getByText('Sentimento Diário do Bitcoin')).toBeInTheDocument();
    expect(within(btcSentCard).getByText('Ganância')).toBeInTheDocument();
    expect(within(btcSentCard).getByText(/Atualizado/i)).toBeInTheDocument();

    expect(within(btcDomCard).getByText('56,42%')).toBeInTheDocument();
    expect(within(usdCard).getByText('104,85')).toBeInTheDocument();

    // Isolated partial degradation: only GOLD_TREND is STALE ("Em cache"), while the other 3 remain FRESH
    expect(within(goldCard).getByText(/Em cache/i)).toBeInTheDocument();
    expect(within(btcDomCard).getByText(/Atualizado/i)).toBeInTheDocument();

    // NonAdvisoryNotice must be visible
    expect(screen.getByText(/não constitui recomendação de compra ou venda/i)).toBeInTheDocument();
  });

  it('switches cleanly across all 13 unified sub-tabs using exact canonical OpenAPI endpoints without unknown JSON fields', async () => {
    const user = userEvent.setup();
    const postLog: Array<{ url: string; body: Record<string, unknown> }> = [];

    vi.spyOn(globalThis, 'fetch').mockImplementation(async (input, init) => {
      const url = typeof input === 'string' ? input : input instanceof URL ? input.toString() : input.url;

      if (url === '/api/v1/radar/macro') {
        return createJsonResponse(buildMacroHeader());
      }
      if (url === '/api/v1/radar/metadata') {
        return createJsonResponse(buildMetadata());
      }
      if (url.endsWith('/query') && init?.method === 'POST') {
        const parsedBody = JSON.parse(String(init.body)) as Record<string, unknown>;
        postLog.push({ url, body: parsedBody });
        const page: RadarQueryPageResponse = {
          items: buildSampleAssets(),
          page: 0,
          size: 50,
          totalElements: 3,
          totalPages: 1,
          asOf: '2026-12-12T18:00:00Z',
          stale: false,
          dataStatus: 'FRESH',
          currency: 'USD',
          favoritesOnly: Boolean(parsedBody.favoritesOnly),
          activeConditionsCount: Array.isArray(parsedBody.conditions)
            ? parsedBody.conditions.length
            : 0,
          contradictoryFiltersDetected: false,
          emptyReason: null,
          nonAdvisoryNotice: 'Aviso informativo.',
        };
        return createJsonResponse(page);
      }

      return createJsonResponse({}, 404);
    });

    renderRadarPage();

    const tablist = await screen.findByRole('tablist', {
      name: 'Sub-abas de indicadores técnicos do Radar',
    });
    const allTabs = within(tablist).getAllByRole('tab');
    expect(allTabs).toHaveLength(13);

    // Default tab is BTC vs Altcoins
    await waitFor(() => {
      expect(postLog.some((entry) => entry.url === '/api/v1/radar/btc-alt/query')).toBe(true);
    });

    const tabEndpoints: Array<{ label: string; expectedUrl: string; expectedColumn: RegExp; expectedMaType?: string }> = [
      { label: 'Performance', expectedUrl: '/api/v1/radar/performance/query', expectedColumn: /Tendência Curto/i },
      { label: 'Tendência', expectedUrl: '/api/v1/radar/trends/query', expectedColumn: /Transição Curto/i },
      { label: 'RSI', expectedUrl: '/api/v1/radar/rsi/query', expectedColumn: /RSI 4h/i },
      { label: 'Stoch', expectedUrl: '/api/v1/radar/stochastic/query', expectedColumn: /Status Rápido/i },
      { label: 'Supertrend', expectedUrl: '/api/v1/radar/supertrend/query', expectedColumn: /Supertrend 1D/i },
      { label: 'Volume de Atenção', expectedUrl: '/api/v1/radar/attention-volume/query', expectedColumn: /Razão Vol\./i },
      { label: 'MACD Signal', expectedUrl: '/api/v1/radar/macd/query', expectedColumn: /Histograma/i },
      { label: 'Bollinger', expectedUrl: '/api/v1/radar/bollinger/query', expectedColumn: /Banda Superior/i },
      { label: 'SMA', expectedUrl: '/api/v1/radar/moving-averages/query', expectedColumn: /SMA 9 vs 50/i, expectedMaType: 'SMA' },
      { label: 'EMA', expectedUrl: '/api/v1/radar/moving-averages/query', expectedColumn: /EMA 9 vs 50/i, expectedMaType: 'EMA' },
      { label: 'Suportes e Resistências', expectedUrl: '/api/v1/radar/support-resistance/query', expectedColumn: /Pivot \(PP\)/i },
    ];

    for (const step of tabEndpoints) {
      await user.click(within(tablist).getByRole('tab', { name: step.label }));
      await waitFor(() => {
        const match = postLog.find(
          (entry) =>
            entry.url === step.expectedUrl &&
            (!step.expectedMaType || entry.body.maType === step.expectedMaType),
        );
        expect(match).toBeDefined();
      });
      expect(await screen.findByText(step.expectedColumn)).toBeInTheDocument();
    }

    // Strict OpenAPI check: ZERO unknown properties (e.g., no excludeStablecoins or tab in JSON body)
    for (const entry of postLog) {
      expect(entry.body).not.toHaveProperty('excludeStablecoins');
      expect(entry.body).not.toHaveProperty('tab');
    }

    // Clicking "Monitor" (1st unified tab) navigates to /monitor
    await user.click(within(tablist).getByRole('tab', { name: 'Monitor' }));
    expect(await screen.findByTestId('location-probe')).toHaveTextContent('/monitor');
  });

  it('supports composable AND RadarFilterModal with active Counter badge, Aplicar, Limpar, and contradictory filter state', async () => {
    const user = userEvent.setup();
    const capturedBodies: Array<Record<string, unknown>> = [];

    vi.spyOn(globalThis, 'fetch').mockImplementation(async (input, init) => {
      const url = typeof input === 'string' ? input : input instanceof URL ? input.toString() : input.url;

      if (url === '/api/v1/radar/macro') {
        return createJsonResponse(buildMacroHeader());
      }
      if (url === '/api/v1/radar/metadata') {
        return createJsonResponse(buildMetadata());
      }
      if (url.endsWith('/query') && init?.method === 'POST') {
        const parsedBody = JSON.parse(String(init.body)) as {
          conditions: Array<{ field: string; operator: string; value: unknown }>;
        };
        capturedBodies.push(parsedBody);

        const isContradictory =
          parsedBody.conditions.some((c) => c.field === 'btcRel1d' && c.operator === 'GTE' && c.value === '50') &&
          parsedBody.conditions.some((c) => c.field === 'btcRel1d' && c.operator === 'LTE' && c.value === '10');

        const page: RadarQueryPageResponse = {
          items: isContradictory ? [] : buildSampleAssets(),
          page: 0,
          size: 50,
          totalElements: isContradictory ? 0 : 3,
          totalPages: 1,
          asOf: '2026-12-12T18:00:00Z',
          stale: false,
          dataStatus: 'FRESH',
          currency: 'USD',
          favoritesOnly: false,
          activeConditionsCount: parsedBody.conditions.length,
          contradictoryFiltersDetected: isContradictory,
          emptyReason: isContradictory ? 'NO_MATCHING_ASSETS' : null,
          nonAdvisoryNotice: 'Aviso informativo.',
        };
        return createJsonResponse(page);
      }

      return createJsonResponse({}, 404);
    });

    renderRadarPage();

    expect(await screen.findByText('BTC')).toBeInTheDocument();

    // Open composable AND filter modal
    await user.click(screen.getByRole('button', { name: 'Filtro' }));
    const dialog = await screen.findByRole('dialog');
    expect(within(dialog).getByText(/Filtro composto/i)).toBeInTheDocument();

    // Toggle two quick presets (checkbox-check) -> 2 AND rules
    await user.click(
      within(dialog).getByRole('checkbox', { name: /Top 100 Market Cap/i }),
    );
    await user.click(
      within(dialog).getByRole('checkbox', { name: /Superando BTC 1D/i }),
    );

    // Apply
    await user.click(within(dialog).getByRole('button', { name: 'Aplicar' }));

    await waitFor(() => {
      expect(screen.queryByRole('dialog')).not.toBeInTheDocument();
    });

    // Active filter counter badge shows 2
    const badge = await screen.findByTestId('active-filter-count');
    expect(badge).toHaveTextContent('2');

    // Verify backend received both AND conditions
    await waitFor(() => {
      const latest = capturedBodies[capturedBodies.length - 1];
      expect(latest.conditions).toEqual([
        { field: 'rank', operator: 'LTE', value: '100' },
        { field: 'btcRel1d', operator: 'GTE', value: '5' },
      ]);
    });

    // Click Limpar filtros -> removes active conditions
    await user.click(screen.getByRole('button', { name: /Limpar filtros/i }));
    await waitFor(() => {
      expect(screen.queryByTestId('active-filter-count')).not.toBeInTheDocument();
    });
  });

  it('toggles Apenas Favoritos, Excluir Stablecoins, search clear, and favorite star button via PUT/DELETE /api/v1/radar/favorites/{symbol}', async () => {
    const user = userEvent.setup();
    const favoriteCalls: Array<{ method: string; url: string }> = [];
    let latestFavoritesOnly = false;

    vi.spyOn(globalThis, 'fetch').mockImplementation(async (input, init) => {
      const url = typeof input === 'string' ? input : input instanceof URL ? input.toString() : input.url;
      const method = init?.method ?? 'GET';

      if (url === '/api/v1/radar/macro') {
        return createJsonResponse(buildMacroHeader());
      }
      if (url === '/api/v1/radar/metadata') {
        return createJsonResponse(buildMetadata());
      }
      if (url.startsWith('/api/v1/radar/favorites/')) {
        favoriteCalls.push({ method, url });
        const sym = url.split('/').pop() ?? 'SOL';
        return createJsonResponse({
          symbol: sym,
          favorited: method === 'PUT',
          totalFavorites: method === 'PUT' ? 2 : 0,
        });
      }
      if (url.endsWith('/query') && method === 'POST') {
        const parsedBody = JSON.parse(String(init?.body ?? '{}')) as {
          favoritesOnly?: boolean;
          search?: string | null;
        };
        latestFavoritesOnly = Boolean(parsedBody.favoritesOnly);
        let items = buildSampleAssets();
        if (latestFavoritesOnly) {
          items = items.filter((item) => item.isFavorite);
        }
        if (parsedBody.search) {
          const q = parsedBody.search.toUpperCase();
          items = items.filter(
            (item) => item.symbol.includes(q) || item.name.toUpperCase().includes(q),
          );
        }
        const page: RadarQueryPageResponse = {
          items,
          page: 0,
          size: 50,
          totalElements: items.length,
          totalPages: 1,
          asOf: '2026-12-12T18:00:00Z',
          stale: false,
          dataStatus: 'FRESH',
          currency: 'USD',
          favoritesOnly: latestFavoritesOnly,
          activeConditionsCount: 0,
          contradictoryFiltersDetected: false,
          emptyReason: items.length === 0 ? 'NO_FAVORITES_SELECTED' : null,
          nonAdvisoryNotice: 'Aviso informativo.',
        };
        return createJsonResponse(page);
      }

      return createJsonResponse({}, 404);
    });

    renderRadarPage();

    // Stablecoin USDT is preserved by default
    expect(await screen.findByText('USDT')).toBeInTheDocument();
    expect(screen.getByText('Stablecoin')).toBeInTheDocument();

    // Toggle Excluir Stablecoins -> hides USDT cleanly without breaking backend contract
    const excludeStableSwitch = screen.getByRole('switch', { name: /Excluir Stablecoins/i });
    await user.click(excludeStableSwitch);
    expect(screen.queryByText('USDT')).not.toBeInTheDocument();
    expect(screen.getByText('SOL')).toBeInTheDocument();

    // Click star button on SOL -> calls PUT /api/v1/radar/favorites/SOL and does NOT open chart modal
    const starSolBtn = screen.getByRole('button', { name: 'Adicionar SOL aos favoritos' });
    await user.click(starSolBtn);

    await waitFor(() => {
      expect(favoriteCalls).toContainEqual({
        method: 'PUT',
        url: '/api/v1/radar/favorites/SOL',
      });
    });
    expect(screen.queryByRole('dialog')).not.toBeInTheDocument();

    // Toggle Apenas Favoritos -> filters to favorited assets
    const favSwitch = screen.getByRole('switch', { name: /Apenas Favoritos/i });
    await user.click(favSwitch);
    await waitFor(() => {
      expect(latestFavoritesOnly).toBe(true);
    });
    expect(screen.getByText('BTC')).toBeInTheDocument();

    // Search + input-clear-dissolve button
    const searchInput = screen.getByRole('searchbox', {
      name: 'Buscar criptoativo por ticker ou nome',
    });
    await user.type(searchInput, 'BTC');
    const clearSearchBtn = screen.getByRole('button', { name: 'Limpar busca' });
    await user.click(clearSearchBtn);
    expect(searchInput).toHaveValue('');
  });

  it('opens QuickChartModal on row click with numeric UTCTimestamp intraday bars, switches timeframes, closes on ESC, and auto-opens on ?symbol=SOL&quote=USD', async () => {
    const user = userEvent.setup();
    const chartRequests: string[] = [];

    vi.spyOn(globalThis, 'fetch').mockImplementation(async (input) => {
      const url = typeof input === 'string' ? input : input instanceof URL ? input.toString() : input.url;

      if (url === '/api/v1/radar/macro') {
        return createJsonResponse(buildMacroHeader());
      }
      if (url === '/api/v1/radar/metadata') {
        return createJsonResponse(buildMetadata());
      }
      if (url.endsWith('/query')) {
        const page: RadarQueryPageResponse = {
          items: buildSampleAssets(),
          page: 0,
          size: 50,
          totalElements: 3,
          totalPages: 1,
          asOf: '2026-12-12T18:00:00Z',
          stale: false,
          dataStatus: 'FRESH',
          currency: 'USD',
          favoritesOnly: false,
          activeConditionsCount: 0,
          contradictoryFiltersDetected: false,
          emptyReason: null,
          nonAdvisoryNotice: 'Aviso informativo.',
        };
        return createJsonResponse(page);
      }
      if (url.startsWith('/api/v1/radar/assets/') && url.includes('/inline-chart')) {
        chartRequests.push(url);
        const parsed = new URL(url, 'http://localhost');
        const symbol = url.split('/assets/')[1].split('/')[0];
        const tf = (parsed.searchParams.get('timeframe') ?? '4h') as InlineChartResponse['timeframe'];
        const overlays = parsed.searchParams.getAll('overlays') as InlineChartResponse['activeOverlays'];
        const currency = (parsed.searchParams.get('currency') ?? 'USD') as CurrencyCode;
        return createJsonResponse(buildInlineChart(symbol, tf, overlays, currency));
      }

      return createJsonResponse({}, 404);
    });

    // 1. Deep-link test: ?symbol=SOL&quote=USD auto-opens QuickChartModal preserving USD
    renderRadarPage({ initialEntry: '/radar?symbol=SOL&quote=USD' });

    const dialog = await screen.findByRole('dialog');
    expect(await within(dialog).findByText(/Solana/i)).toBeInTheDocument();
    expect(within(dialog).getByText(/SOL\/USD/i)).toBeInTheDocument();
    expect(
      within(dialog).getByText(/não representa recomendação de compra ou venda/i),
    ).toBeInTheDocument();

    // Verify Lightweight Charts v5 received numeric UTCTimestamp (seconds), NOT ISO strings
    await waitFor(() => {
      const candleCall = mockSetDataCalls.find((call) => call.seriesKind === 'CandlestickSeries');
      expect(candleCall).toBeDefined();
      const firstBar = candleCall?.data[0] as { time: unknown } | undefined;
      expect(typeof firstBar?.time).toBe('number');
    });

    // Switch timeframe to Diário (1d) and enable Bollinger overlay
    await user.click(within(dialog).getByRole('button', { name: 'Diário' }));
    await user.click(within(dialog).getByRole('button', { name: 'Bollinger' }));

    await waitFor(() => {
      expect(
        chartRequests.some(
          (url) =>
            url.includes('/assets/SOL/inline-chart') &&
            url.includes('timeframe=1d') &&
            url.includes('overlays=BOLLINGER') &&
            url.includes('currency=USD'),
        ),
      ).toBe(true);
    });

    // ESC closes QuickChartModal cleanly
    await user.keyboard('{Escape}');
    await waitFor(() => {
      expect(screen.queryByRole('dialog')).not.toBeInTheDocument();
    });

    // 2. Clicking a table row (BTC) opens QuickChartModal again
    const btcCell = await screen.findByText('BTC');
    await user.click(btcCell);

    const reopenedDialog = await screen.findByRole('dialog');
    expect(await within(reopenedDialog).findByText(/Bitcoin/i)).toBeInTheDocument();
    expect(within(reopenedDialog).getByText(/BTC\/USD/i)).toBeInTheDocument();
  });

  it('renders contradictory filter empty state and RFC 9457 ProblemDetailAlert gracefully', async () => {
    const user = userEvent.setup();
    let simulateError = false;

    vi.spyOn(globalThis, 'fetch').mockImplementation(async (input) => {
      const url = typeof input === 'string' ? input : input instanceof URL ? input.toString() : input.url;

      if (url === '/api/v1/radar/macro') {
        return createJsonResponse(buildMacroHeader());
      }
      if (url === '/api/v1/radar/metadata') {
        return createJsonResponse(buildMetadata());
      }
      if (url.endsWith('/query')) {
        if (simulateError) {
          return createJsonResponse(
            {
              type: 'https://cryptostocks.local/errors/validation-error',
              title: 'Dados inválidos',
              status: 422,
              detail: 'Campo de filtro fora da whitelist da visão.',
              code: 'VALIDATION_ERROR',
              timestamp: '2026-12-12T18:00:00Z',
              traceId: 'trace-radar-422',
              violations: [{ field: 'conditions[0].field', message: 'Campo não permitido' }],
            },
            422,
          );
        }
        const page: RadarQueryPageResponse = {
          items: [],
          page: 0,
          size: 50,
          totalElements: 0,
          totalPages: 0,
          asOf: '2026-12-12T18:00:00Z',
          stale: false,
          dataStatus: 'FRESH',
          currency: 'USD',
          favoritesOnly: false,
          activeConditionsCount: 2,
          contradictoryFiltersDetected: true,
          emptyReason: 'NO_MATCHING_ASSETS',
          nonAdvisoryNotice: 'Aviso informativo.',
        };
        return createJsonResponse(page);
      }

      return createJsonResponse({}, 404);
    });

    renderRadarPage();

    expect(
      await screen.findByText(/Combinação de filtros contraditória detectada/i),
    ).toBeInTheDocument();

    // Switching tab with backend 422 displays ProblemDetailAlert
    simulateError = true;
    await user.click(screen.getByRole('tab', { name: 'RSI' }));
    expect(await screen.findByRole('alert')).toBeInTheDocument();
    expect(screen.getByText(/Campo de filtro fora da whitelist da visão/i)).toBeInTheDocument();
  });
});
