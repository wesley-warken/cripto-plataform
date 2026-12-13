/**
 * TypeScript types synchronized 1:1 with specs/004-stocks-inteligencia/contracts/openapi.yaml.
 * All financial, technical, and percentage decimals use exact DecimalString (BigDecimal, zero float drift).
 */

import type { DecimalString } from '@/shared/api/types';

export type SectorPeriod = 'DAY' | 'WEEK' | 'MONTH' | 'YEAR';

export type HighlightCategory = 'GAINERS' | 'LOSERS' | 'MOST_ACTIVE';

export type SectorCode =
  | 'INFORMATION_TECHNOLOGY'
  | 'HEALTH_CARE'
  | 'FINANCIALS'
  | 'CONSUMER_DISCRETIONARY'
  | 'COMMUNICATION_SERVICES'
  | 'INDUSTRIALS'
  | 'CONSUMER_STAPLES'
  | 'ENERGY'
  | 'UTILITIES'
  | 'REAL_ESTATE'
  | 'MATERIALS'
  | 'LIFE_SCIENCES';

export type ChartRange = 'ONE_MONTH' | 'SIX_MONTHS' | 'ONE_YEAR' | 'FIVE_YEARS';

export type EarningsHorizon = 'TODAY' | 'NEXT_7_DAYS' | 'NEXT_30_DAYS' | 'ALL';

export type EarningsStatusFilter = 'ALL' | 'SCHEDULED' | 'REPORTED';

export type GenerationSource = 'AI_GEMINI' | 'AI_OLLAMA' | 'DETERMINISTIC_FALLBACK';

export type MarketSessionState = 'OPEN' | 'PRE_MARKET' | 'AFTER_HOURS' | 'CLOSED';

export type SubviewCadenceTier = 'INTRADAY_15M' | 'DAILY' | 'QUARTERLY_13F' | 'WEEKDAY_TWICE';

export type SubviewFreshnessStatus = 'FRESH' | 'STALE' | 'DEGRADED';

export interface SubviewFreshnessDto {
  subviewKey: string;
  cadenceTier: SubviewCadenceTier;
  status: SubviewFreshnessStatus;
  stale: boolean;
  lastValidAsOfUtc: string | null;
  activeProvider?: string | null;
  displayTimezone?: string;
  userNoticePtBr?: string | null;
}

export type MacroIndexCode = 'IBOVESPA' | 'SP500' | 'NASDAQ' | 'USDBRL';

export interface MacroIndexDto {
  indexCode: MacroIndexCode;
  displayName: string;
  currentValue: DecimalString;
  dailyChangePct: DecimalString;
  unitCurrency: 'PTS' | 'USD' | 'BRL';
  marketStatus: MarketSessionState;
  referenceAsOfUtc: string;
}

export type LiquidityTier = 'MEGA' | 'LARGE' | 'MID' | 'SMALL';

export type PriceDirection = 'UP' | 'DOWN' | 'FLAT';

export interface HighlightStockItemDto {
  ticker: string;
  companyName: string;
  sectorNamePt?: string;
  priceUsd: DecimalString;
  dailyChangePct: DecimalString;
  priceDirection: PriceDirection;
  dailyVolume: DecimalString;
  dollarVolumeUsd: DecimalString;
  marketCapUsd?: DecimalString | null;
  liquidityTier: LiquidityTier;
  lowLiquidityWarning: boolean;
}

export interface SectorHeatmapTileDto {
  sectorCode: SectorCode;
  sectorNamePt: string;
  period: SectorPeriod;
  returnPct: DecimalString;
  monitoredStockCount: number;
  smallSampleWarning: boolean;
  leaderTicker?: string | null;
  laggardTicker?: string | null;
}

export interface ShortInterestSummaryItemDto {
  ticker: string;
  companyName: string;
  shortInterestPct: DecimalString;
  shortRatioDays?: DecimalString | null;
}

export interface RsiSummaryItemDto {
  ticker: string;
  companyName: string;
  rsi14: DecimalString;
  priceUsd: DecimalString;
  dailyChangePct: DecimalString;
}

export type UsIpoStatus = 'UPCOMING' | 'PRICED' | 'WITHDRAWN';

export interface UsIpoItemDto {
  ticker: string;
  companyName: string;
  exchange: string;
  expectedDate: string;
  priceRangeDisplay?: string | null;
  status: UsIpoStatus;
}

export interface OverviewSummaryBlocksDto {
  shortInterest: ShortInterestSummaryItemDto[];
  insiders: InsiderTradeDto[];
  institutionalFunds: InstitutionalFundSummaryDto[];
  rsiExtremes: {
    oversold: RsiSummaryItemDto[];
    overbought: RsiSummaryItemDto[];
  };
  latestNews: StockNewsItemDto[];
  usEventsAndIpos: {
    upcomingEvents: EconomicEventDto[];
    upcomingIpos: UsIpoItemDto[];
  };
  topDividendPayers: DividendItemDto[];
}

export interface OverviewResponse {
  marketFocusLabelPt: string;
  macroIndices: MacroIndexDto[];
  highlights: {
    gainers: HighlightStockItemDto[];
    losers: HighlightStockItemDto[];
    mostActive: HighlightStockItemDto[];
  };
  sectorHeatmap: SectorHeatmapTileDto[];
  summaryBlocks: OverviewSummaryBlocksDto;
  freshness: SubviewFreshnessDto;
  blockFreshness: Record<string, SubviewFreshnessDto>;
}

export interface HighlightsExpandedResponse {
  category: HighlightCategory;
  volumeDirectionHintPt: string | null;
  items: HighlightStockItemDto[];
  page: number;
  size: number;
  totalElements: number;
  totalPages: number;
  freshness: SubviewFreshnessDto;
}

export interface SectorConstituentDto {
  ticker: string;
  companyName: string;
  priceUsd: DecimalString;
  periodReturnPct: DecimalString;
  dailyChangePct: DecimalString;
  marketCapUsd?: DecimalString | null;
}

export interface SectorDetailResponse {
  sector: SectorHeatmapTileDto;
  constituents: SectorConstituentDto[];
  freshness: SubviewFreshnessDto;
}

export type MarketSortField =
  | 'ticker'
  | 'companyName'
  | 'sector'
  | 'priceUsd'
  | 'dailyChangePct'
  | 'marketCapUsd'
  | 'change12mPct'
  | 'peRatio'
  | 'roePct'
  | 'oscillation1yPct'
  | 'rsi14'
  | 'distanceFromHighPct'
  | 'daysToNextEarnings';

export type SortDirection = 'asc' | 'desc';

export type MarketSortParam = `${MarketSortField},${SortDirection}`;

export interface MarketStockRowDto {
  ticker: string;
  companyName: string;
  sectorCode: SectorCode;
  sectorNamePt: string;
  priceUsd: DecimalString;
  dailyChangePct: DecimalString;
  marketCapUsd?: DecimalString | null;
  change12mPct?: DecimalString | null;
  peRatio?: DecimalString | null;
  roePct?: DecimalString | null;
  oscillation1yPct?: DecimalString | null;
  rsi14?: DecimalString | null;
  distanceFromHighPct?: DecimalString | null;
  daysToNextEarnings?: number | null;
  marketStatus: MarketSessionState;
  liquidityTier?: LiquidityTier;
  lowLiquidityWarning?: boolean;
}

export interface MarketPageResponse {
  items: MarketStockRowDto[];
  page: number;
  size: number;
  totalElements: number;
  totalPages: number;
  freshness: SubviewFreshnessDto;
}

export interface TickerSearchItemDto {
  ticker: string;
  companyName: string;
  exchange: string;
  sectorNamePt?: string | null;
  priceUsd?: DecimalString | null;
  top200: boolean;
}

export interface TickerSearchResponse {
  items: TickerSearchItemDto[];
  queriedExternalSource: boolean;
}

export interface OhlcvPointDto {
  tradeDate: string;
  open: DecimalString;
  high: DecimalString;
  low: DecimalString;
  close: DecimalString;
  adjustedClose: DecimalString;
  volume: DecimalString;
}

export interface QualitativeContextDto {
  favorPoints: string[];
  attentionPoints: string[];
  riskPoints: string[];
  generationSource: GenerationSource;
  generatedAtUtc: string;
  nonAdvisoryDisclaimer: string;
}

export interface FiveYearOverviewDto {
  hasFullFiveYears: boolean;
  historySpanDays: number;
  firstAvailableDate?: string | null;
  partialHistoryNoticePtBr?: string | null;
  totalReturnPct?: DecimalString | null;
  fiveYearHighUsd?: DecimalString | null;
  fiveYearLowUsd?: DecimalString | null;
  points: OhlcvPointDto[];
}

export interface TickerDetailMetricsDto extends MarketStockRowDto {
  high52wUsd?: DecimalString | null;
  low52wUsd?: DecimalString | null;
  shortInterestPct?: DecimalString | null;
  shortRatioDays?: DecimalString | null;
  dividendYieldPct?: DecimalString | null;
  quoteAsOfUtc?: string | null;
  fundamentalsAsOfUtc?: string | null;
  shortInterestAsOfUtc?: string | null;
}

export interface StockInstrumentDto {
  ticker: string;
  companyName: string;
  exchange: string;
  sectorCode: SectorCode;
  sectorNamePt: string;
  industryName?: string | null;
  ipoDate?: string | null;
  top200: boolean;
}

export interface TickerDetailResponse {
  instrument: StockInstrumentDto;
  metrics: TickerDetailMetricsDto;
  chartSeries: OhlcvPointDto[];
  qualitativeContext: QualitativeContextDto;
  earningsHistory: EarningsEventDto[];
  nextEarnings?: EarningsEventDto | null;
  recentInsiders: InsiderTradeDto[];
  companyNews: StockNewsItemDto[];
  fiveYearOverview: FiveYearOverviewDto;
  nonAdvisoryDisclaimer: string;
  freshness: SubviewFreshnessDto;
  sectionFreshness: Record<string, SubviewFreshnessDto>;
}

export interface NormalizedComparePointDto {
  tradeDate: string;
  normalizedReturnPct: DecimalString;
  closeUsd: DecimalString;
}

export interface NormalizedCompareSeriesDto {
  ticker: string;
  companyName: string;
  points: NormalizedComparePointDto[];
}

export interface CompareStocksResponse {
  maxAllowedTickers: 3;
  range: ChartRange;
  normalizedSeries: NormalizedCompareSeriesDto[];
  sideBySideMetrics: MarketStockRowDto[];
  freshness: SubviewFreshnessDto;
}

export type EarningsReleaseSession = 'BMO' | 'AMC' | 'DMT' | 'TBD';
export type EarningsEventStatus = 'SCHEDULED' | 'REPORTED';
export type ReactionReferenceType = 'PENDING' | 'INTRADAY_LATEST' | 'CLOSE_TO_CLOSE';

export interface EarningsEventDto {
  id: string;
  ticker: string;
  companyName: string;
  fiscalQuarter: string;
  reportDate: string;
  scheduledAtUtc?: string | null;
  displayTimezone?: string;
  releaseSession: EarningsReleaseSession;
  status: EarningsEventStatus;
  epsEstimate?: DecimalString | null;
  epsActual?: DecimalString | null;
  epsSurprisePct?: DecimalString | null;
  revenueEstimateUsd?: DecimalString | null;
  revenueActualUsd?: DecimalString | null;
  revenueSurprisePct?: DecimalString | null;
  priceReactionPct?: DecimalString | null;
  reactionReferenceType: ReactionReferenceType;
}

export interface EarningsPageResponse {
  horizon: EarningsHorizon;
  items: EarningsEventDto[];
  page: number;
  size: number;
  totalElements: number;
  totalPages: number;
  freshness: SubviewFreshnessDto;
}

export interface StockNewsItemDto {
  id: string;
  title: string;
  summary?: string | null;
  sourceName: string;
  externalUrl: string;
  publishedAtUtc: string;
  relatedTickers: string[];
}

export interface NewsPageResponse {
  items: StockNewsItemDto[];
  page: number;
  size: number;
  totalElements: number;
  totalPages: number;
  freshness: SubviewFreshnessDto;
}

export type InsiderTransactionType = 'BUY' | 'SELL';
export type InsiderTransactionFilter = 'ALL' | InsiderTransactionType;
export type InsiderSortField = 'transactionDate' | 'totalValueUsd' | 'sharesQuantity';
export type InsiderSortParam = `${InsiderSortField},${SortDirection}`;

export interface InsiderTradeDto {
  id: string;
  ticker: string;
  companyName: string;
  insiderName: string;
  executiveRole: string;
  transactionType: InsiderTransactionType;
  sharesQuantity: DecimalString;
  pricePerShareUsd?: DecimalString | null;
  totalValueUsd: DecimalString;
  transactionDate: string;
  filingDate: string;
}

export interface InsidersPageResponse {
  items: InsiderTradeDto[];
  page: number;
  size: number;
  totalElements: number;
  totalPages: number;
  freshness: SubviewFreshnessDto;
}

export interface InstitutionalFundSummaryDto {
  id: string;
  fundName: string;
  managerName?: string | null;
  reportQuarter: string;
  quarterEndDate: string;
  filingDate: string;
  quarterlyReturnPct?: DecimalString | null;
  totalEquityValueUsd: DecimalString;
  totalPositionsCount: number;
  newEntriesCount: number;
  increasedCount: number;
  reducedOrExitedCount: number;
  lagDisclosureNotice: string;
}

export interface FundsPageResponse {
  global13fLagDisclosurePtBr: string;
  items: InstitutionalFundSummaryDto[];
  page: number;
  size: number;
  totalElements: number;
  totalPages: number;
  freshness: SubviewFreshnessDto;
}

export type FundHoldingChangeType = 'NEW' | 'INCREASED' | 'REDUCED' | 'UNCHANGED' | 'EXITED';
export type FundHoldingChangeFilter = 'ALL' | FundHoldingChangeType;

export interface FundHoldingItemDto {
  ticker?: string | null;
  issuerName: string;
  cusip: string;
  portfolioWeightPct: DecimalString;
  positionValueUsd: DecimalString;
  sharesHeld: DecimalString;
  changeType: FundHoldingChangeType;
  sharesChangePct?: DecimalString | null;
  periodPerformancePct?: DecimalString | null;
}

export interface FundHoldingsResponse {
  fund: InstitutionalFundSummaryDto;
  items: FundHoldingItemDto[];
  page: number;
  size: number;
  totalElements: number;
  totalPages: number;
  freshness: SubviewFreshnessDto;
}

export type EtfCategory = 'BROAD_INDEX' | 'THEMATIC' | 'SECTOR';
export type EtfCategoryFilter = 'ALL' | EtfCategory;

export interface EtfSummaryDto {
  ticker: string;
  name: string;
  category: EtfCategory;
  themeLabelPt: string;
  priceUsd: DecimalString;
  dailyChangePct: DecimalString;
  aumUsd?: DecimalString | null;
  expenseRatioPct?: DecimalString | null;
  dividendYieldPct?: DecimalString | null;
  constituentsCount: number;
}

export interface EtfsPageResponse {
  items: EtfSummaryDto[];
  page: number;
  size: number;
  totalElements: number;
  totalPages: number;
  freshness: SubviewFreshnessDto;
}

export interface EtfConstituentItemDto {
  constituentTicker: string;
  constituentName: string;
  weightPct: DecimalString;
  sharesHeld?: DecimalString | null;
  asOfDate: string;
}

export interface EtfConstituentsResponse {
  etf: EtfSummaryDto;
  items: EtfConstituentItemDto[];
  page: number;
  size: number;
  totalElements: number;
  totalPages: number;
  freshness: SubviewFreshnessDto;
}

export type DividendFrequency = 'MONTHLY' | 'QUARTERLY' | 'SEMI_ANNUAL' | 'ANNUAL' | 'SPECIAL';
export type DividendSortField =
  | 'annualizedYieldPct'
  | 'amountPerShareUsd'
  | 'exDividendDate'
  | 'paymentDate';
export type DividendSortParam = `${DividendSortField},${SortDirection}`;

export interface DividendItemDto {
  id: string;
  ticker: string;
  companyName: string;
  exDividendDate: string;
  recordDate?: string | null;
  paymentDate?: string | null;
  amountPerShareUsd: DecimalString;
  annualizedYieldPct?: DecimalString | null;
  frequency: DividendFrequency;
}

export interface DividendsPageResponse {
  items: DividendItemDto[];
  page: number;
  size: number;
  totalElements: number;
  totalPages: number;
  freshness: SubviewFreshnessDto;
}

export type EconomicImportanceLevel = 1 | 2 | 3;
export type EconomicEventStatus = 'SCHEDULED' | 'RELEASED';

export interface EconomicEventDto {
  id: string;
  eventName: string;
  category: string;
  eventDate: string;
  scheduledAtUtc: string;
  displayTimezone: string;
  importanceLevel: EconomicImportanceLevel;
  status: EconomicEventStatus;
  actualDisplay?: string | null;
  forecastDisplay?: string | null;
  previousDisplay?: string | null;
}

export interface EconomicCalendarResponse {
  displayTimezone: string;
  items: EconomicEventDto[];
  emptyPeriodMessagePtBr: string | null;
  freshness: SubviewFreshnessDto;
}

export type AccelerationStage = 'EARLY_GREEN' | 'HEATED_YELLOW' | 'BREAKOUT_ADVANCED';
export type AccelerationStageFilter = 'ALL' | AccelerationStage;
export type AccelerationStageColor = 'GREEN' | 'YELLOW' | 'CYAN';

export interface AccelerationScoreBreakdownDto {
  momentumPts: number;
  rsiZonePts: number;
  highProximityPts: number;
  relativeVolumePts: number;
  catalystPts: number;
}

export interface AccelerationKeyMetricsDto {
  priceUsd?: DecimalString;
  dailyChangePct?: DecimalString;
  rsi14?: DecimalString | null;
  distanceFromHighPct?: DecimalString | null;
  relativeVolumeRatio?: DecimalString | null;
}

export interface AccelerationCardDto {
  id: string;
  ticker: string;
  companyName: string;
  sectorNamePt: string;
  calculationDate: string;
  score: number;
  stage: AccelerationStage;
  stageColor: AccelerationStageColor;
  stageLabelPt: string;
  explanationPtBr: string;
  generationSource: GenerationSource;
  scoreBreakdown: AccelerationScoreBreakdownDto;
  keyMetrics: AccelerationKeyMetricsDto;
  recentNews: StockNewsItemDto[];
  nonAdvisoryDisclaimer: string;
}

export interface AccelerationPageResponse {
  nonAdvisoryDisclaimer: string;
  items: AccelerationCardDto[];
  page: number;
  size: number;
  totalElements: number;
  totalPages: number;
  freshness: SubviewFreshnessDto;
}

export type DailyReportEditionType = 'PRE_MARKET' | 'MARKET_CLOSE';
export type DailyReportEditionFilter = 'ALL' | DailyReportEditionType;

export interface DailyReportSummaryDto {
  id: string;
  tradingDate: string;
  editionType: DailyReportEditionType;
  editionLabelPt: string;
  generatedAtUtc: string;
  displayTimezone: string;
  titlePtBr: string;
  generationSource: GenerationSource;
}

export interface DailyReportStockHighlightDto {
  ticker: string;
  companyName: string;
  dailyChangePct: DecimalString;
  contextPtBr: string;
}

export interface DailyReportDetailResponse {
  summary: DailyReportSummaryDto;
  executiveSummaryPtBr: string;
  marketIndicators: MacroIndexDto[];
  stockHighlights: DailyReportStockHighlightDto[];
  nonAdvisoryDisclaimer: string;
}

export interface MarketCalendarContextDto {
  isTradingDayToday: boolean;
  latestPublishedTradingDate: string | null;
  nextExpectedPublicationAtUtc: string;
  nonTradingDayNoticePtBr?: string | null;
}

export interface ReportsPageResponse {
  marketCalendarContext: MarketCalendarContextDto;
  latestReport?: DailyReportDetailResponse | null;
  nonAdvisoryDisclaimer: string;
  items: DailyReportSummaryDto[];
  page: number;
  size: number;
  totalElements: number;
  totalPages: number;
  freshness: SubviewFreshnessDto;
}

export interface SubviewsStatusResponse {
  evaluatedAtUtc: string;
  subviews: SubviewFreshnessDto[];
}

export type StocksSubviewId =
  | 'overview'
  | 'market'
  | 'sectors'
  | 'earnings'
  | 'economic'
  | 'ipos'
  | 'news'
  | 'insiders'
  | 'funds'
  | 'etfs'
  | 'dividends'
  | 'acceleration'
  | 'reports';
