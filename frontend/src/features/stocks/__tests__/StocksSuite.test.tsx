import { QueryClient } from '@tanstack/react-query';
import { render, screen, waitFor, within } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { MemoryRouter, Route, Routes, useLocation } from 'react-router';
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest';
import { CurrencyProvider } from '@/app/providers/CurrencyContext';
import { QueryProvider } from '@/app/providers/QueryProvider';
import type { CurrencyCode } from '@/shared/api/types';
import type {
  AccelerationPageResponse,
  DividendsPageResponse,
  EarningsPageResponse,
  EconomicCalendarResponse,
  EtfConstituentsResponse,
  EtfsPageResponse,
  FundHoldingsResponse,
  FundsPageResponse,
  InsidersPageResponse,
  MarketPageResponse,
  NewsPageResponse,
  OverviewResponse,
  ReportsPageResponse,
  SubviewFreshnessDto,
  TickerDetailResponse,
} from '../api/stocksTypes';
import StocksPage, { StockDetailPage } from '../StocksPage';

vi.mock('lightweight-charts', () => {
  const seriesStub = { setData: vi.fn() };
  const timeScaleStub = {
    fitContent: vi.fn(),
    getVisibleLogicalRange: vi.fn(() => ({ from: 0, to: 100 })),
    setVisibleLogicalRange: vi.fn(),
  };
  const priceScaleStub = { applyOptions: vi.fn() };
  const chartStub = {
    addSeries: vi.fn(() => seriesStub),
    priceScale: vi.fn(() => priceScaleStub),
    timeScale: vi.fn(() => timeScaleStub),
    applyOptions: vi.fn(),
    remove: vi.fn(),
  };
  return {
    ColorType: { Solid: 'solid' },
    CandlestickSeries: 'CandlestickSeries',
    HistogramSeries: 'HistogramSeries',
    createChart: vi.fn(() => chartStub),
  };
});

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

function makeFreshness(
  subviewKey: string,
  overrides: Partial<SubviewFreshnessDto> = {},
): SubviewFreshnessDto {
  return {
    subviewKey,
    cadenceTier: 'INTRADAY_15M',
    status: 'FRESH',
    stale: false,
    lastValidAsOfUtc: '2026-12-12T15:30:00Z',
    activeProvider: 'YAHOO_BATCH',
    displayTimezone: 'America/Sao_Paulo',
    userNoticePtBr: null,
    ...overrides,
  };
}

function buildOverview(overrides: Partial<OverviewResponse> = {}): OverviewResponse {
  return {
    marketFocusLabelPt: 'Ações Americanas (EUA — Top 200)',
    macroIndices: [
      {
        indexCode: 'IBOVESPA',
        displayName: 'Ibovespa',
        currentValue: '132450.25',
        dailyChangePct: '0.84',
        unitCurrency: 'PTS',
        marketStatus: 'OPEN',
        referenceAsOfUtc: '2026-12-12T15:30:00Z',
      },
      {
        indexCode: 'SP500',
        displayName: 'S&P 500',
        currentValue: '6120.50',
        dailyChangePct: '1.12',
        unitCurrency: 'PTS',
        marketStatus: 'OPEN',
        referenceAsOfUtc: '2026-12-12T15:30:00Z',
      },
      {
        indexCode: 'NASDAQ',
        displayName: 'Nasdaq',
        currentValue: '19850.10',
        dailyChangePct: '1.65',
        unitCurrency: 'PTS',
        marketStatus: 'OPEN',
        referenceAsOfUtc: '2026-12-12T15:30:00Z',
      },
      {
        indexCode: 'USDBRL',
        displayName: 'Dólar',
        currentValue: '5.42',
        dailyChangePct: '-0.35',
        unitCurrency: 'BRL',
        marketStatus: 'OPEN',
        referenceAsOfUtc: '2026-12-12T15:30:00Z',
      },
    ],
    highlights: {
      gainers: [
        {
          ticker: 'NVDA',
          companyName: 'NVIDIA Corporation',
          sectorNamePt: 'Tecnologia da Informação',
          priceUsd: '148.50',
          dailyChangePct: '4.25',
          priceDirection: 'UP',
          dailyVolume: '52400000',
          dollarVolumeUsd: '7781400000',
          marketCapUsd: '3640000000000',
          liquidityTier: 'MEGA',
          lowLiquidityWarning: false,
        },
        {
          ticker: 'SMCP',
          companyName: 'SmallCap Biotech Inc.',
          sectorNamePt: 'Ciências da Vida',
          priceUsd: '8.20',
          dailyChangePct: '12.40',
          priceDirection: 'UP',
          dailyVolume: '145000',
          dollarVolumeUsd: '1189000',
          marketCapUsd: '210000000',
          liquidityTier: 'SMALL',
          lowLiquidityWarning: true,
        },
      ],
      losers: [
        {
          ticker: 'INTC',
          companyName: 'Intel Corporation',
          sectorNamePt: 'Tecnologia da Informação',
          priceUsd: '24.10',
          dailyChangePct: '-3.80',
          priceDirection: 'DOWN',
          dailyVolume: '41000000',
          dollarVolumeUsd: '988100000',
          marketCapUsd: '103000000000',
          liquidityTier: 'LARGE',
          lowLiquidityWarning: false,
        },
      ],
      mostActive: [
        {
          ticker: 'TSLA',
          companyName: 'Tesla, Inc.',
          sectorNamePt: 'Consumo Discricionário',
          priceUsd: '342.15',
          dailyChangePct: '-1.90',
          priceDirection: 'DOWN',
          dailyVolume: '88200000',
          dollarVolumeUsd: '30177630000',
          marketCapUsd: '1085000000000',
          liquidityTier: 'MEGA',
          lowLiquidityWarning: false,
        },
      ],
    },
    sectorHeatmap: [
      {
        sectorCode: 'INFORMATION_TECHNOLOGY',
        sectorNamePt: 'Tecnologia da Informação',
        period: 'DAY',
        returnPct: '2.14',
        monitoredStockCount: 38,
        smallSampleWarning: false,
        leaderTicker: 'NVDA',
        laggardTicker: 'INTC',
      },
      {
        sectorCode: 'LIFE_SCIENCES',
        sectorNamePt: 'Ciências da Vida',
        period: 'DAY',
        returnPct: '-0.85',
        monitoredStockCount: 5,
        smallSampleWarning: true,
        leaderTicker: 'ILMN',
        laggardTicker: 'SMCP',
      },
    ],
    summaryBlocks: {
      shortInterest: [
        { ticker: 'GME', companyName: 'GameStop Corp.', shortInterestPct: '18.40', shortRatioDays: '4.2' },
      ],
      insiders: [],
      institutionalFunds: [],
      rsiExtremes: {
        oversold: [
          { ticker: 'NKE', companyName: 'NIKE, Inc.', rsi14: '26.40', priceUsd: '74.10', dailyChangePct: '-1.20' },
        ],
        overbought: [
          { ticker: 'NVDA', companyName: 'NVIDIA Corporation', rsi14: '74.80', priceUsd: '148.50', dailyChangePct: '4.25' },
        ],
      },
      latestNews: [
        {
          id: 'n-ov-1',
          title: 'NVIDIA anuncia nova geração de aceleradores de data center',
          summary: 'Detalhamento técnico publicado em comunicado corporativo.',
          sourceName: 'Finnhub Company News',
          externalUrl: 'https://finance.example.com/nvda-launch',
          publishedAtUtc: '2026-12-12T14:00:00Z',
          relatedTickers: ['NVDA'],
        },
      ],
      usEventsAndIpos: {
        upcomingEvents: [],
        upcomingIpos: [
          {
            ticker: 'STRP',
            companyName: 'Stripe Holdings Inc.',
            exchange: 'NASDAQ',
            expectedDate: '2026-12-20',
            priceRangeDisplay: 'US$ 42,00 – US$ 48,00',
            status: 'UPCOMING',
          },
        ],
      },
      topDividendPayers: [
        {
          id: 'd-ov-1',
          ticker: 'JNJ',
          companyName: 'Johnson & Johnson',
          exDividendDate: '2026-12-18',
          paymentDate: '2027-01-05',
          amountPerShareUsd: '1.24',
          annualizedYieldPct: '3.25',
          frequency: 'QUARTERLY',
        },
      ],
    },
    freshness: makeFreshness('OVERVIEW'),
    blockFreshness: {},
    ...overrides,
  };
}

function buildMarketPage(): MarketPageResponse {
  return {
    items: [
      {
        ticker: 'NVDA',
        companyName: 'NVIDIA Corporation',
        sectorCode: 'INFORMATION_TECHNOLOGY',
        sectorNamePt: 'Tecnologia da Informação',
        priceUsd: '148.50',
        dailyChangePct: '4.25',
        marketCapUsd: '3640000000000',
        change12mPct: '165.40',
        peRatio: '52.10',
        roePct: '112.40',
        oscillation1yPct: '188.20',
        rsi14: '68.40',
        distanceFromHighPct: '-2.10',
        daysToNextEarnings: 42,
        marketStatus: 'OPEN',
        liquidityTier: 'MEGA',
        lowLiquidityWarning: false,
      },
      {
        ticker: 'RIVN',
        companyName: 'Rivian Automotive, Inc.',
        sectorCode: 'CONSUMER_DISCRETIONARY',
        sectorNamePt: 'Consumo Discricionário',
        priceUsd: '13.40',
        dailyChangePct: '-2.15',
        marketCapUsd: '13400000000',
        change12mPct: '-24.50',
        peRatio: null,
        roePct: null,
        oscillation1yPct: '95.10',
        rsi14: '34.20',
        distanceFromHighPct: '-48.30',
        daysToNextEarnings: 19,
        marketStatus: 'OPEN',
        liquidityTier: 'SMALL',
        lowLiquidityWarning: true,
      },
    ],
    page: 0,
    size: 50,
    totalElements: 2,
    totalPages: 1,
    freshness: makeFreshness('MARKET'),
  };
}

function buildFundsPage(): FundsPageResponse {
  return {
    global13fLagDisclosurePtBr:
      'Dados institucionais baseados no Formulário 13F-HR da SEC com defasagem trimestral oficial de até 45 dias após o encerramento do trimestre.',
    items: [
      {
        id: 'fund-berkshire',
        fundName: 'Berkshire Hathaway Inc.',
        managerName: 'Warren Buffett',
        reportQuarter: '2026Q3',
        quarterEndDate: '2026-09-30',
        filingDate: '2026-11-14',
        quarterlyReturnPct: '4.85',
        totalEquityValueUsd: '285000000000',
        totalPositionsCount: 41,
        newEntriesCount: 2,
        increasedCount: 5,
        reducedOrExitedCount: 4,
        lagDisclosureNotice:
          'Posição trimestral declarada via SEC 13F-HR em 14/11/2026 (defasagem de 45 dias sobre 30/09/2026).',
      },
    ],
    page: 0,
    size: 50,
    totalElements: 1,
    totalPages: 1,
    freshness: makeFreshness('FUNDS', { cadenceTier: 'QUARTERLY_13F', activeProvider: 'SEC_EDGAR' }),
  };
}

function buildFundHoldings(): FundHoldingsResponse {
  const fund = buildFundsPage().items[0];
  return {
    fund,
    items: [
      {
        ticker: 'AAPL',
        issuerName: 'Apple Inc.',
        cusip: '037833100',
        portfolioWeightPct: '26.40',
        positionValueUsd: '75240000000',
        sharesHeld: '300000000',
        changeType: 'UNCHANGED',
        sharesChangePct: '0.00',
        periodPerformancePct: '6.12',
      },
    ],
    page: 0,
    size: 50,
    totalElements: 1,
    totalPages: 1,
    freshness: makeFreshness('FUNDS', { cadenceTier: 'QUARTERLY_13F', activeProvider: 'SEC_EDGAR' }),
  };
}

function buildEtfsPage(): EtfsPageResponse {
  return {
    items: [
      {
        ticker: 'QQQ',
        name: 'Invesco QQQ Trust',
        category: 'BROAD_INDEX',
        themeLabelPt: 'Índice Amplo · Nasdaq 100',
        priceUsd: '524.80',
        dailyChangePct: '1.42',
        aumUsd: '310000000000',
        expenseRatioPct: '0.20',
        dividendYieldPct: '0.58',
        constituentsCount: 101,
      },
    ],
    page: 0,
    size: 50,
    totalElements: 1,
    totalPages: 1,
    freshness: makeFreshness('ETFS'),
  };
}

function buildEtfConstituents(): EtfConstituentsResponse {
  return {
    etf: buildEtfsPage().items[0],
    items: [
      {
        constituentTicker: 'NVDA',
        constituentName: 'NVIDIA Corporation',
        weightPct: '8.95',
        sharesHeld: '184500000',
        asOfDate: '2026-12-10',
      },
    ],
    page: 0,
    size: 50,
    totalElements: 1,
    totalPages: 1,
    freshness: makeFreshness('ETFS'),
  };
}

function buildAccelerationPage(): AccelerationPageResponse {
  return {
    nonAdvisoryDisclaimer:
      'Pontuação determinística 0–100 de caráter informativo. Não representa recomendação de compra ou venda.',
    items: [
      {
        id: 'acc-nvda',
        ticker: 'NVDA',
        companyName: 'NVIDIA Corporation',
        sectorNamePt: 'Tecnologia da Informação',
        calculationDate: '2026-12-12',
        score: 86,
        stage: 'BREAKOUT_ADVANCED',
        stageColor: 'CYAN',
        stageLabelPt: 'Rompimento avançado',
        explanationPtBr:
          'Momentum sustentado próximo à máxima de 52 semanas com volume relativo acima da média de 30 pregões.',
        generationSource: 'DETERMINISTIC_FALLBACK',
        scoreBreakdown: {
          momentumPts: 27,
          rsiZonePts: 16,
          highProximityPts: 18,
          relativeVolumePts: 13,
          catalystPts: 12,
        },
        keyMetrics: {
          priceUsd: '148.50',
          dailyChangePct: '4.25',
          rsi14: '68.40',
          distanceFromHighPct: '-2.10',
          relativeVolumeRatio: '1.85',
        },
        recentNews: [],
        nonAdvisoryDisclaimer:
          'Pontuação determinística 0–100 de caráter informativo. Não representa recomendação de compra ou venda.',
      },
    ],
    page: 0,
    size: 50,
    totalElements: 1,
    totalPages: 1,
    freshness: makeFreshness('ACCELERATION'),
  };
}

function buildReportsPage(): ReportsPageResponse {
  const latest = {
    summary: {
      id: 'rep-close-1',
      tradingDate: '2026-12-11',
      editionType: 'MARKET_CLOSE' as const,
      editionLabelPt: 'Fechamento EUA',
      generatedAtUtc: '2026-12-11T21:15:00Z',
      displayTimezone: 'America/Sao_Paulo',
      titlePtBr: 'Fechamento de Wall Street — Tecnologia lidera alta do S&P 500',
      generationSource: 'AI_GEMINI' as const,
    },
    executiveSummaryPtBr:
      'Os índices americanos encerraram o pregão em terreno positivo impulsionados por semicondutores e resultados corporativos acima da expectativa.',
    marketIndicators: buildOverview().macroIndices.slice(1, 3),
    stockHighlights: [
      {
        ticker: 'NVDA',
        companyName: 'NVIDIA Corporation',
        dailyChangePct: '4.25',
        contextPtBr: 'Destaque de liquidez no setor de semicondutores.',
      },
    ],
    nonAdvisoryDisclaimer:
      'Relatório automatizado de caráter informativo; não constitui recomendação de investimento.',
  };

  return {
    marketCalendarContext: {
      isTradingDayToday: false,
      latestPublishedTradingDate: '2026-12-11',
      nextExpectedPublicationAtUtc: '2026-12-14T10:50:00Z',
      nonTradingDayNoticePtBr:
        'Mercado americano fechado hoje (fim de semana). Exibindo a última edição válida; próxima publicação prevista na segunda-feira às 07:50 BRT.',
    },
    latestReport: latest,
    nonAdvisoryDisclaimer: latest.nonAdvisoryDisclaimer,
    items: [latest.summary],
    page: 0,
    size: 25,
    totalElements: 1,
    totalPages: 1,
    freshness: makeFreshness('REPORTS', { cadenceTier: 'WEEKDAY_TWICE' }),
  };
}

function buildTickerDetail(
  ticker = 'PLTR',
  overrides: Partial<TickerDetailResponse> = {},
): TickerDetailResponse {
  return {
    instrument: {
      ticker,
      companyName: ticker === 'PLTR' ? 'Palantir Technologies Inc.' : 'NVIDIA Corporation',
      exchange: 'NASDAQ',
      sectorCode: 'INFORMATION_TECHNOLOGY',
      sectorNamePt: 'Tecnologia da Informação',
      industryName: 'Software & Data Analytics',
      ipoDate: '2020-09-30',
      top200: ticker !== 'PLTR',
    },
    metrics: {
      ticker,
      companyName: ticker === 'PLTR' ? 'Palantir Technologies Inc.' : 'NVIDIA Corporation',
      sectorCode: 'INFORMATION_TECHNOLOGY',
      sectorNamePt: 'Tecnologia da Informação',
      priceUsd: '72.45',
      dailyChangePct: '3.18',
      marketCapUsd: '164000000000',
      change12mPct: '210.50',
      peRatio: '185.20',
      roePct: '14.80',
      oscillation1yPct: '240.00',
      rsi14: '64.30',
      distanceFromHighPct: '-4.20',
      daysToNextEarnings: 28,
      marketStatus: 'OPEN',
      high52wUsd: '75.62',
      low52wUsd: '15.66',
      shortInterestPct: '4.15',
      shortRatioDays: '1.80',
      dividendYieldPct: null,
      quoteAsOfUtc: '2026-12-12T15:30:00Z',
    },
    chartSeries: [
      {
        tradeDate: '2026-12-10',
        open: '69.00',
        high: '71.10',
        low: '68.50',
        close: '70.22',
        adjustedClose: '70.22',
        volume: '48100000',
      },
      {
        tradeDate: '2026-12-11',
        open: '70.50',
        high: '73.00',
        low: '70.10',
        close: '72.45',
        adjustedClose: '72.45',
        volume: '55400000',
      },
    ],
    qualitativeContext: {
      favorPoints: ['Crescimento consistente de receita comercial nos EUA.'],
      attentionPoints: ['Múltiplo P/L elevado frente à média histórica do setor.'],
      riskPoints: ['Volatilidade elevada em reprecificações de software de alto crescimento.'],
      generationSource: 'DETERMINISTIC_FALLBACK',
      generatedAtUtc: '2026-12-12T15:00:00Z',
      nonAdvisoryDisclaimer:
        'Síntese qualitativa de caráter estritamente informativo. Não configura recomendação financeira.',
    },
    earningsHistory: [
      {
        id: 'earn-1',
        ticker,
        companyName: 'Palantir Technologies Inc.',
        fiscalQuarter: '2026Q3',
        reportDate: '2026-11-04',
        releaseSession: 'AMC',
        status: 'REPORTED',
        epsEstimate: '0.09',
        epsActual: '0.11',
        epsSurprisePct: '22.22',
        revenueEstimateUsd: '701000000',
        revenueActualUsd: '725500000',
        revenueSurprisePct: '3.50',
        priceReactionPct: '-2.40',
        reactionReferenceType: 'CLOSE_TO_CLOSE',
      },
    ],
    nextEarnings: {
      id: 'earn-next',
      ticker,
      companyName: 'Palantir Technologies Inc.',
      fiscalQuarter: '2026Q4',
      reportDate: '2027-02-03',
      releaseSession: 'AMC',
      status: 'SCHEDULED',
      epsEstimate: '0.12',
      epsActual: null,
      epsSurprisePct: null,
      priceReactionPct: null,
      reactionReferenceType: 'PENDING',
    },
    recentInsiders: [
      {
        id: 'ins-1',
        ticker,
        companyName: 'Palantir Technologies Inc.',
        insiderName: 'Alex Karp',
        executiveRole: 'CEO',
        transactionType: 'SELL',
        sharesQuantity: '150000',
        pricePerShareUsd: '71.00',
        totalValueUsd: '10650000',
        transactionDate: '2026-12-08',
        filingDate: '2026-12-10',
      },
    ],
    companyNews: [
      {
        id: 'news-pltr-1',
        title: 'Palantir amplia contrato governamental de dados nos EUA',
        summary: 'Documento SEC 8-K detalha renovação plurianual.',
        sourceName: 'SEC EDGAR 8-K',
        externalUrl: 'https://www.sec.gov/Archives/edgar/data/1321655/example',
        publishedAtUtc: '2026-12-11T16:30:00Z',
        relatedTickers: [ticker],
      },
    ],
    fiveYearOverview: {
      hasFullFiveYears: false,
      historySpanDays: 1420,
      firstAvailableDate: '2023-01-20',
      partialHistoryNoticePtBr:
        'Histórico disponível desde 20/01/2023 (menos de 5 anos completos na base).',
      totalReturnPct: '412.50',
      fiveYearHighUsd: '75.62',
      fiveYearLowUsd: '6.40',
      points: [],
    },
    nonAdvisoryDisclaimer:
      'Síntese qualitativa de caráter estritamente informativo. Não configura recomendação financeira.',
    freshness: makeFreshness('TICKER_DETAIL'),
    sectionFreshness: {},
    ...overrides,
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

function renderStocksApp(options: { initialRoute?: string; initialCurrency?: CurrencyCode } = {}) {
  const queryClient = new QueryClient({
    defaultOptions: {
      queries: { retry: false },
      mutations: { retry: false },
    },
  });

  return render(
    <QueryProvider client={queryClient}>
      <CurrencyProvider initialCurrency={options.initialCurrency ?? 'USD'} disableRemoteSync>
        <MemoryRouter initialEntries={[options.initialRoute ?? '/stocks']}>
          <Routes>
            <Route path="/stocks" element={<StocksPage />} />
            <Route path="/stocks/ticker/:symbol" element={<StockDetailPage />} />
            <Route path="/probe" element={<LocationProbe />} />
          </Routes>
          <LocationProbe />
        </MemoryRouter>
      </CurrencyProvider>
    </QueryProvider>,
  );
}

function createDefaultFetchMock(overrides: {
  overview?: OverviewResponse;
  tickerDetail?: TickerDetailResponse;
  tickerDetailStatus?: number;
} = {}) {
  const earningsPage: EarningsPageResponse = {
    horizon: 'TODAY',
    items: buildTickerDetail('PLTR').earningsHistory,
    page: 0,
    size: 50,
    totalElements: 1,
    totalPages: 1,
    freshness: makeFreshness('EARNINGS'),
  };
  const economicPage: EconomicCalendarResponse = {
    displayTimezone: 'America/Sao_Paulo',
    items: [
      {
        id: 'econ-cpi',
        eventName: 'CPI YoY (EUA)',
        category: 'Inflação',
        eventDate: '2026-12-12',
        scheduledAtUtc: '2026-12-12T13:30:00Z',
        displayTimezone: 'America/Sao_Paulo',
        importanceLevel: 3,
        status: 'RELEASED',
        actualDisplay: '2,6%',
        forecastDisplay: '2,7%',
        previousDisplay: '2,6%',
      },
    ],
    emptyPeriodMessagePtBr: null,
    freshness: makeFreshness('ECONOMIC_CALENDAR'),
  };
  const newsPage: NewsPageResponse = {
    items: [
      {
        id: 'news-1',
        title: 'NVIDIA registra expansão de receita em data centers',
        summary: 'Comunicado corporativo 8-K.',
        sourceName: 'Finnhub Company News',
        externalUrl: 'https://finance.example.com/nvda',
        publishedAtUtc: '2026-12-12T14:30:00Z',
        relatedTickers: ['NVDA'],
      },
      {
        id: 'news-bad',
        title: 'Link inseguro bloqueado',
        summary: null,
        sourceName: 'Unknown',
        externalUrl: 'javascript:alert(1)',
        publishedAtUtc: '2026-12-12T14:00:00Z',
        relatedTickers: ['NVDA'],
      },
    ],
    page: 0,
    size: 25,
    totalElements: 2,
    totalPages: 1,
    freshness: makeFreshness('NEWS'),
  };
  const insidersPage: InsidersPageResponse = {
    items: buildTickerDetail('PLTR').recentInsiders,
    page: 0,
    size: 50,
    totalElements: 1,
    totalPages: 1,
    freshness: makeFreshness('INSIDERS'),
  };
  const dividendsPage: DividendsPageResponse = {
    items: [
      {
        id: 'div-pltr',
        ticker: 'PLTR',
        companyName: 'Palantir Technologies Inc.',
        exDividendDate: '2026-12-20',
        paymentDate: '2027-01-10',
        amountPerShareUsd: '0.25',
        annualizedYieldPct: '1.38',
        frequency: 'QUARTERLY',
      },
    ],
    page: 0,
    size: 50,
    totalElements: 1,
    totalPages: 1,
    freshness: makeFreshness('DIVIDENDS'),
  };

  return vi.spyOn(globalThis, 'fetch').mockImplementation(async (input) => {
    const url =
      typeof input === 'string' ? input : input instanceof URL ? input.toString() : input.url;

    if (url.startsWith('/api/v1/stocks/overview')) {
      return createJsonResponse(overrides.overview ?? buildOverview());
    }
    if (url.startsWith('/api/v1/stocks/market')) {
      return createJsonResponse(buildMarketPage());
    }
    if (url.startsWith('/api/v1/stocks/tickers/search')) {
      return createJsonResponse({
        items: [
          {
            ticker: 'PLTR',
            companyName: 'Palantir Technologies Inc.',
            exchange: 'NASDAQ',
            sectorNamePt: 'Tecnologia da Informação',
            priceUsd: '72.45',
            top200: false,
          },
        ],
        queriedExternalSource: false,
      });
    }
    if (url.startsWith('/api/v1/stocks/tickers/')) {
      if (overrides.tickerDetailStatus === 429) {
        return createJsonResponse(
          {
            type: 'https://cryptostocks.local/errors/rate-limit-exceeded',
            title: 'Muitas requisições',
            status: 429,
            detail: 'Limite de consultas sob demanda atingido. Aguarde antes de consultar novamente.',
            code: 'RATE_LIMIT_EXCEEDED',
            timestamp: '2026-12-12T15:30:00Z',
            traceId: 'rate-stocks-1',
            retryAfterSeconds: 45,
          },
          429,
          { 'Retry-After': '45' },
        );
      }
      const match = /\/api\/v1\/stocks\/tickers\/([^?]+)/.exec(url);
      const ticker = match ? decodeURIComponent(match[1]).toUpperCase() : 'PLTR';
      return createJsonResponse(overrides.tickerDetail ?? buildTickerDetail(ticker));
    }
    if (url.startsWith('/api/v1/stocks/compare')) {
      return createJsonResponse({
        maxAllowedTickers: 3,
        range: 'ONE_YEAR',
        normalizedSeries: [
          {
            ticker: 'NVDA',
            companyName: 'NVIDIA Corporation',
            points: [{ tradeDate: '2026-12-11', normalizedReturnPct: '42.50', closeUsd: '148.50' }],
          },
          {
            ticker: 'AAPL',
            companyName: 'Apple Inc.',
            points: [{ tradeDate: '2026-12-11', normalizedReturnPct: '18.10', closeUsd: '242.00' }],
          },
        ],
        sideBySideMetrics: buildMarketPage().items.slice(0, 1),
        freshness: makeFreshness('COMPARE'),
      });
    }
    if (url.startsWith('/api/v1/stocks/earnings')) {
      return createJsonResponse(earningsPage);
    }
    if (url.startsWith('/api/v1/stocks/economic-calendar')) {
      return createJsonResponse(economicPage);
    }
    if (url.startsWith('/api/v1/stocks/news')) {
      return createJsonResponse(newsPage);
    }
    if (url.startsWith('/api/v1/stocks/insiders')) {
      return createJsonResponse(insidersPage);
    }
    if (url.includes('/api/v1/stocks/funds/') && url.includes('/holdings')) {
      return createJsonResponse(buildFundHoldings());
    }
    if (url.startsWith('/api/v1/stocks/funds')) {
      return createJsonResponse(buildFundsPage());
    }
    if (url.includes('/api/v1/stocks/etfs/') && url.includes('/constituents')) {
      return createJsonResponse(buildEtfConstituents());
    }
    if (url.startsWith('/api/v1/stocks/etfs')) {
      return createJsonResponse(buildEtfsPage());
    }
    if (url.startsWith('/api/v1/stocks/dividends')) {
      return createJsonResponse(dividendsPage);
    }
    if (url.startsWith('/api/v1/stocks/acceleration')) {
      return createJsonResponse(buildAccelerationPage());
    }
    if (url.startsWith('/api/v1/stocks/reports')) {
      return createJsonResponse(buildReportsPage());
    }

    return createJsonResponse(
      {
        type: 'about:blank',
        title: 'Not Found',
        status: 404,
        detail: `No mock for ${url}`,
        code: 'RESOURCE_NOT_FOUND',
        timestamp: '2026-12-12T15:30:00Z',
        traceId: 'mock-404',
      },
      404,
    );
  });
}

describe('Stocks Intelligence Suite (004)', () => {
  beforeEach(() => {
    window.localStorage.clear();
  });

  afterEach(() => {
    vi.restoreAllMocks();
  });

  it('renders StocksPage overview with macro SpotlightCards, NYSE session badge, small-sample warning, and global ticker search preserving USD', async () => {
    const user = userEvent.setup();
    createDefaultFetchMock();

    renderStocksApp({ initialCurrency: 'USD' });

    expect(await screen.findByRole('heading', { level: 1, name: 'Stocks' })).toBeInTheDocument();
    expect(await screen.findByText('S&P 500')).toBeInTheDocument();
    expect(screen.getByText('Nasdaq')).toBeInTheDocument();
    expect(screen.getByText('Ibovespa')).toBeInTheDocument();
    expect(screen.getAllByText('NYSE aberta · ET').length).toBeGreaterThan(0);

    // Low-liquidity badge in highlights & small-sample warning in GICS heatmap
    expect(screen.getByText('Baixa liquidez')).toBeInTheDocument();
    expect(screen.getByText('Amostra reduzida')).toBeInTheDocument();

    // NonAdvisoryNotice present
    expect(
      screen.getAllByText(/Não constitui recomendação de compra/i).length,
    ).toBeGreaterThan(0);

    // Global ticker jump navigates to /stocks/ticker/PLTR?quote=USD (zero accidental BRL redirect)
    const globalSearch = screen.getByRole('searchbox', {
      name: 'Buscar ticker americano para abrir detalhe',
    });
    await user.type(globalSearch, 'PLTR{Enter}');

    await waitFor(() => {
      expect(screen.getByTestId('location-probe')).toHaveTextContent('/stocks/ticker/PLTR?quote=USD');
    });
    expect(screen.getByTestId('location-probe').textContent).not.toContain('quote=BRL');
  });

  it('switches subviews across Market Screener (sort/filter/null metrics), 13F Funds (45-day lag notice + holdings drawer), Acceleration, and Daily Reports', async () => {
    const user = userEvent.setup();
    const fetchSpy = createDefaultFetchMock();

    renderStocksApp({ initialCurrency: 'USD' });
    expect(await screen.findByText('S&P 500')).toBeInTheDocument();

    // 1. Mercado (Market Screener)
    await user.click(screen.getByRole('tab', { name: 'Mercado' }));
    expect(await screen.findByText('NVIDIA Corporation')).toBeInTheDocument();
    expect(screen.getByText('Rivian Automotive, Inc.')).toBeInTheDocument();
    // Null P/L and ROE render em-dash
    expect(screen.getAllByText('—').length).toBeGreaterThanOrEqual(2);

    // Sort by P/L triggers manual server sorting query
    await user.click(screen.getByRole('button', { name: /P\/L/i }));
    await waitFor(() => {
      const calledUrls = fetchSpy.mock.calls.map(([arg]) => String(arg));
      expect(calledUrls.some((url) => url.includes('/api/v1/stocks/market') && url.includes('sort=peRatio'))).toBe(true);
    });

    // Liquidity filter isolates low liquidity stock
    const liquiditySelect = screen.getByLabelText('Liquidez');
    await user.selectOptions(liquiditySelect, 'LOW');
    expect(screen.queryByText('NVIDIA Corporation')).not.toBeInTheDocument();
    expect(screen.getByText('Rivian Automotive, Inc.')).toBeInTheDocument();

    // 2. Fundos 13F with permanent 45-day lag disclosure & panel-reveal drawer
    await user.click(screen.getByRole('tab', { name: 'Fundos 13F' }));
    expect(await screen.findByText(/Defasagem regulatória SEC 13F \(até 45 dias\)/i)).toBeInTheDocument();
    expect(screen.getByText('Berkshire Hathaway Inc.')).toBeInTheDocument();

    await user.click(screen.getByRole('button', { name: /Ver carteira/i }));
    const dialog = await screen.findByRole('dialog');
    expect(dialog.querySelector('.t-panel-slide[data-open="true"]')).not.toBeNull();
    expect(await within(dialog).findByText('Apple Inc.')).toBeInTheDocument();
    expect(within(dialog).getByText('26,40%')).toBeInTheDocument();
    expect(within(dialog).getByText(/defasagem de 45 dias/i)).toBeInTheDocument();

    await user.keyboard('{Escape}');
    await waitFor(() => {
      expect(screen.queryByRole('dialog')).not.toBeInTheDocument();
    });

    // 3. Aceleração (deterministic score card + Ice Cyan badge + NonAdvisoryNotice)
    await user.click(screen.getByRole('tab', { name: 'Aceleração' }));
    expect(await screen.findByText('Rompimento avançado')).toBeInTheDocument();
    expect(screen.getByText('86')).toBeInTheDocument();
    expect(screen.getByText('Resumo determinístico')).toBeInTheDocument();
    expect(screen.getByText(/Momentum sustentado próximo à máxima/i)).toBeInTheDocument();

    // 4. Relatórios Diários (weekend/holiday calendar notice + AI badge + NonAdvisoryNotice)
    await user.click(screen.getByRole('tab', { name: 'Relatórios' }));
    expect(
      await screen.findByRole('heading', {
        level: 2,
        name: /Fechamento de Wall Street — Tecnologia lidera alta do S&P 500/i,
      }),
    ).toBeInTheDocument();
    expect(screen.getByText(/Mercado americano fechado hoje/i)).toBeInTheDocument();
    expect(screen.getAllByText('Leitura IA · Gemini').length).toBeGreaterThan(0);

    // 5. Remaining subviews quick render checks: Setores, Balanços, Econômico, IPOs, Insiders, Dividendos
    await user.click(screen.getByRole('tab', { name: 'Setores' }));
    expect(await screen.findByText('Desempenho por setor GICS')).toBeInTheDocument();

    await user.click(screen.getByRole('tab', { name: 'Balanços' }));
    expect(await screen.findByText('+22,22%')).toBeInTheDocument();

    await user.click(screen.getByRole('tab', { name: 'Econômico' }));
    expect(await screen.findByText('CPI YoY (EUA)')).toBeInTheDocument();

    await user.click(screen.getByRole('tab', { name: 'IPOs' }));
    expect(await screen.findByText('Stripe Holdings Inc.')).toBeInTheDocument();

    await user.click(screen.getByRole('tab', { name: 'Insiders' }));
    expect(await screen.findByText('Alex Karp')).toBeInTheDocument();

    await user.click(screen.getByRole('tab', { name: 'Dividendos' }));
    expect(await screen.findByText('1,38%')).toBeInTheDocument();

    // 6. ETFs drawer check & Corporate News SafeExternalLink guard
    await user.click(screen.getByRole('tab', { name: 'ETFs' }));
    expect(await screen.findByText('Invesco QQQ Trust')).toBeInTheDocument();
    await user.click(screen.getByRole('button', { name: '101' }));
    const etfDialog = await screen.findByRole('dialog');
    expect(await within(etfDialog).findByText('8,95%')).toBeInTheDocument();
    await user.keyboard('{Escape}');

    await user.click(screen.getByRole('tab', { name: 'Notícias' }));
    const safeLink = await screen.findByRole('link', {
      name: /NVIDIA registra expansão de receita/i,
    });
    expect(safeLink).toHaveAttribute('href', 'https://finance.example.com/nvda');
    expect(screen.getByText('Link inseguro bloqueado')).toBeInTheDocument();
    expect(
      screen.queryByRole('link', { name: /Link inseguro bloqueado/i }),
    ).not.toBeInTheDocument();
  });

  it('renders StockDetailPage for on-demand ticker with fundamentals, qualitative AI/fallback card, NonAdvisoryNotice, and detail tabs', async () => {
    const user = userEvent.setup();
    createDefaultFetchMock();

    renderStocksApp({ initialRoute: '/stocks/ticker/PLTR?quote=USD', initialCurrency: 'USD' });

    expect(
      await screen.findByRole('heading', { level: 1, name: /PLTR · Palantir Technologies Inc\./i }),
    ).toBeInTheDocument();
    expect(screen.getByText('Consulta sob demanda')).toBeInTheDocument();
    expect(screen.getByText('Moeda: USD')).toBeInTheDocument();

    // Partial < 5 years history notice
    expect(
      screen.getByText(/Histórico disponível desde 20\/01\/2023/i),
    ).toBeInTheDocument();

    // Qualitative context card (Favor / Atenção / Risco) + Ice Cyan fallback badge + NonAdvisoryNotice
    expect(screen.getByText('Informações a favor')).toBeInTheDocument();
    expect(screen.getByText('Pontos de atenção')).toBeInTheDocument();
    expect(screen.getByText('Informações de risco')).toBeInTheDocument();
    expect(screen.getByText('Resumo determinístico')).toBeInTheDocument();
    expect(
      screen.getByText(/Síntese qualitativa de caráter estritamente informativo/i),
    ).toBeInTheDocument();

    // Earnings tab shows inverse price reaction faithfully (+22,22% EPS surprise vs -2,40% price reaction)
    expect(screen.getByText('+22,22%')).toBeInTheDocument();
    expect(screen.getByText('−2,40%')).toBeInTheDocument();

    // Switch to Insiders, Dividends, and Corporate News tabs
    await user.click(screen.getByRole('tab', { name: 'Insiders' }));
    expect(await screen.findByText('Alex Karp')).toBeInTheDocument();

    await user.click(screen.getByRole('tab', { name: 'Dividendos' }));
    expect(await screen.findByText('1,38%')).toBeInTheDocument();

    await user.click(screen.getByRole('tab', { name: 'Notícias' }));
    const secLink = await screen.findByRole('link', {
      name: /Palantir amplia contrato governamental/i,
    });
    expect(secLink).toHaveAttribute('href', 'https://www.sec.gov/Archives/edgar/data/1321655/example');
  });

  it('renders StaleDataBadge and SourceDegradationBanner when overview is degraded/stale, and QuotaRetryBanner on 429 cold lookup', async () => {
    createDefaultFetchMock({
      overview: buildOverview({
        freshness: makeFreshness('OVERVIEW', {
          status: 'DEGRADED',
          stale: true,
          activeProvider: 'STALE_CACHE',
          userNoticePtBr:
            'Yahoo Finance temporariamente limitado; exibindo último snapshot válido em cache.',
        }),
      }),
    });

    const { unmount } = renderStocksApp({ initialRoute: '/stocks', initialCurrency: 'USD' });

    expect(await screen.findByText(/Em cache ·/i)).toBeInTheDocument();
    expect(
      screen.getByText(/Yahoo Finance temporariamente limitado/i),
    ).toBeInTheDocument();
    unmount();

    vi.restoreAllMocks();
    createDefaultFetchMock({ tickerDetailStatus: 429 });

    renderStocksApp({ initialRoute: '/stocks/ticker/RKLB?quote=USD', initialCurrency: 'USD' });

    expect(
      await screen.findByText('Limite de consultas sob demanda atingido'),
    ).toBeInTheDocument();
    expect(screen.getByText(/Nova tentativa sugerida em 45s/i)).toBeInTheDocument();
  });

  it('enforces CompareStocksDrawer 1-3 distinct tickers limit without losing active selections', async () => {
    const user = userEvent.setup();
    createDefaultFetchMock();

    renderStocksApp({ initialRoute: '/stocks', initialCurrency: 'USD' });
    expect(await screen.findByText('S&P 500')).toBeInTheDocument();

    await user.click(screen.getByRole('button', { name: 'Comparar' }));
    const dialog = await screen.findByRole('dialog');
    const input = within(dialog).getByLabelText('Adicionar ticker para comparação');
    const addBtn = within(dialog).getByRole('button', { name: 'Adicionar ação' });

    // Duplicate NVDA blocked
    await user.type(input, 'NVDA');
    await user.click(addBtn);
    expect(within(dialog).getByText(/DUPLICATE_TICKER_IN_COMPARE/i)).toBeInTheDocument();

    // Add MSFT (3rd distinct ticker succeeds)
    await user.clear(input);
    await user.type(input, 'MSFT');
    await user.click(addBtn);
    expect(within(dialog).getByText('MSFT')).toBeInTheDocument();

    // 4th ticker GOOGL blocked while preserving NVDA, AAPL, MSFT
    await user.type(input, 'GOOGL');
    await user.click(addBtn);
    expect(within(dialog).getByText(/COMPARE_LIMIT_EXCEEDED/i)).toBeInTheDocument();
    expect(
      within(dialog).getByRole('button', { name: 'Remover NVDA da comparação' }),
    ).toBeInTheDocument();
    expect(
      within(dialog).getByRole('button', { name: 'Remover AAPL da comparação' }),
    ).toBeInTheDocument();
    expect(
      within(dialog).getByRole('button', { name: 'Remover MSFT da comparação' }),
    ).toBeInTheDocument();
  });
});
