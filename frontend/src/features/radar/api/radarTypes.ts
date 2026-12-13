import type { CurrencyCode, DataFreshnessStatus, DecimalString } from '@/shared/api/types';

export type NullableDecimalString = DecimalString | null;

/**
 * 12 technical Radar sub-tabs (paired with the 1st unified tab "Monitor" -> /monitor = 13 sub-tabs in Indicadores).
 * Maps 1-to-1 onto the 11 canonical OpenAPI POST /api/v1/radar/{endpoint}/query routes
 * ("sma" and "ema" both target /moving-averages/query with maType = SMA | EMA).
 */
export type RadarViewId =
  | 'btc-alt'
  | 'performance'
  | 'trends'
  | 'rsi'
  | 'stochastic'
  | 'supertrend'
  | 'attention-volume'
  | 'macd'
  | 'bollinger'
  | 'sma'
  | 'ema'
  | 'support-resistance';

export type UnifiedIndicadoresTabId = 'monitor' | RadarViewId;

export type RadarApiViewEndpoint =
  | 'btc-alt'
  | 'performance'
  | 'trends'
  | 'rsi'
  | 'stochastic'
  | 'supertrend'
  | 'attention-volume'
  | 'macd'
  | 'bollinger'
  | 'moving-averages'
  | 'support-resistance';

export type ChartOverlay =
  | 'BOLLINGER'
  | 'EMA_9'
  | 'EMA_12'
  | 'EMA_26'
  | 'EMA_50'
  | 'EMA_100'
  | 'SMA_9'
  | 'SMA_12'
  | 'SMA_26'
  | 'SMA_50'
  | 'SMA_100'
  | 'SUPERTREND'
  | 'PIVOTS';

export type ChartTimeframe = '30m' | '1h' | '4h' | '1d' | '1w';

export type FilterOperator = 'EQ' | 'GT' | 'GTE' | 'LT' | 'LTE' | 'IN';

export type TrendLevel = 'ALTA_FORTE' | 'ALTA' | 'NEUTRA' | 'BAIXA' | 'BAIXA_FORTE';

export type OscillatorZone = 'SOBREVENDIDO' | 'NEUTRO' | 'SOBRECOMPRADO';

export type SupertrendDirection = 'ALTA' | 'BAIXA';

export type SignedDirection = 'POSITIVO' | 'NEGATIVO';

export type RelativePosition = 'ACIMA' | 'ABAIXO';

export type MovingAverageType = 'SMA' | 'EMA';

export type MacroIndicatorKey =
  | 'BTC_DAILY_SENTIMENT'
  | 'BTC_DOMINANCE'
  | 'USD_TREND'
  | 'GOLD_TREND';

export type MacroIndicatorUnit = 'INDEX_0_100' | 'PERCENT' | 'INDEX_POINTS' | 'USD_OZ';

export type EmptyReason =
  | 'NO_MATCHING_ASSETS'
  | 'NO_FAVORITES_SELECTED'
  | 'NO_DATA_YET'
  | null;

export interface RadarTabDefinition {
  id: UnifiedIndicadoresTabId;
  label: string;
  shortDescription: string;
  apiEndpoint: RadarApiViewEndpoint | null;
  maType?: MovingAverageType;
  defaultSort: string;
  defaultOverlays: ChartOverlay[];
  externalRoute?: string;
}

export const RADAR_UNIFIED_TABS: readonly RadarTabDefinition[] = [
  {
    id: 'monitor',
    label: 'Monitor',
    shortDescription: 'Feed cronológico em tempo real e alertas customizados (módulo 003)',
    apiEndpoint: null,
    defaultSort: 'rank,asc',
    defaultOverlays: [],
    externalRoute: '/monitor',
  },
  {
    id: 'btc-alt',
    label: 'BTC vs Altcoins',
    shortDescription: 'Força relativa composta contra o Bitcoin em 1h, 1D, 7D, 30D e 120D',
    apiEndpoint: 'btc-alt',
    defaultSort: 'rank,asc',
    defaultOverlays: [],
  },
  {
    id: 'performance',
    label: 'Performance',
    shortDescription: 'Retornos em 6 janelas (1D a 1A) com Tendência de Curto Prazo',
    apiEndpoint: 'performance',
    defaultSort: 'rank,asc',
    defaultOverlays: [],
  },
  {
    id: 'trends',
    label: 'Tendência',
    shortDescription: 'Matriz de tendências Curto, Médio e Longo Prazo com transições',
    apiEndpoint: 'trends',
    defaultSort: 'rank,asc',
    defaultOverlays: [],
  },
  {
    id: 'rsi',
    label: 'RSI',
    shortDescription: 'RSI (14) e média móvel do RSI em 1h, 4h, 1D e 1W (fronteiras 30 / 70)',
    apiEndpoint: 'rsi',
    defaultSort: 'rank,asc',
    defaultOverlays: [],
  },
  {
    id: 'stochastic',
    label: 'Stoch',
    shortDescription: 'Oscilador Estocástico Rápido e Lento com status independentes',
    apiEndpoint: 'stochastic',
    defaultSort: 'rank,asc',
    defaultOverlays: [],
  },
  {
    id: 'supertrend',
    label: 'Supertrend',
    shortDescription: 'Direção e preço exato de virada do Supertrend em 1h, 4h, 1D e 1W',
    apiEndpoint: 'supertrend',
    defaultSort: 'rank,asc',
    defaultOverlays: ['SUPERTREND'],
  },
  {
    id: 'attention-volume',
    label: 'Volume de Atenção',
    shortDescription: 'Variação diária absoluta >= 2x média das últimas 10 barras diárias',
    apiEndpoint: 'attention-volume',
    defaultSort: 'attentionVolumeRatio,desc',
    defaultOverlays: [],
  },
  {
    id: 'macd',
    label: 'MACD Signal',
    shortDescription: 'MACD (12, 26, 9) preservando stablecoins como sinal heurístico risk-off',
    apiEndpoint: 'macd',
    defaultSort: 'rank,asc',
    defaultOverlays: [],
  },
  {
    id: 'bollinger',
    label: 'Bollinger',
    shortDescription: 'Posição relativa às bandas superior e inferior (20, 2 desvios)',
    apiEndpoint: 'bollinger',
    defaultSort: 'rank,asc',
    defaultOverlays: ['BOLLINGER'],
  },
  {
    id: 'sma',
    label: 'SMA',
    shortDescription: 'Alinhamento SMA 9 contra 12, 26, 50 e 100 + EMA 12 vs 50 multi-timeframe',
    apiEndpoint: 'moving-averages',
    maType: 'SMA',
    defaultSort: 'rank,asc',
    defaultOverlays: ['SMA_9', 'SMA_50'],
  },
  {
    id: 'ema',
    label: 'EMA',
    shortDescription: 'Alinhamento EMA 9 contra 12, 26, 50 e 100 + EMA 12 vs 50 multi-timeframe',
    apiEndpoint: 'moving-averages',
    maType: 'EMA',
    defaultSort: 'rank,asc',
    defaultOverlays: ['EMA_9', 'EMA_50'],
  },
  {
    id: 'support-resistance',
    label: 'Suportes e Resistências',
    shortDescription: 'Pivot Points Clássicos diários (S1-S3, PP, R1-R3) com cópia em 1 clique',
    apiEndpoint: 'support-resistance',
    defaultSort: 'rank,asc',
    defaultOverlays: ['PIVOTS'],
  },
] as const;

export function getRadarTabDefinition(viewId: RadarViewId): RadarTabDefinition {
  const found = RADAR_UNIFIED_TABS.find((tab) => tab.id === viewId);
  return found ?? RADAR_UNIFIED_TABS[1];
}

export interface MacroIndicatorItem {
  key: MacroIndicatorKey | string;
  label: string;
  numericValue: NullableDecimalString;
  unit: MacroIndicatorUnit | string;
  classification: string | null;
  changePct24h: NullableDecimalString;
  status: DataFreshnessStatus;
  stale: boolean;
  sourceProvider: string | null;
  sourceAsOf: string | null;
  unavailableMessage: string | null;
}

export interface MacroHeaderResponse {
  indicators: MacroIndicatorItem[];
  refreshCadenceMinutes: number;
  asOf: string;
  nonAdvisoryNotice: string;
}

export interface RadarFilterableColumnMetadata {
  field: string;
  label: string;
  valueType: 'NUMERIC' | 'ENUM' | 'BOOLEAN';
  allowedOperators: FilterOperator[];
  allowedValues?: string[];
}

export interface RadarViewMetadata {
  viewKey: string;
  label: string;
  endpoint: string;
  defaultOverlays: ChartOverlay[];
  filterableColumns: RadarFilterableColumnMetadata[];
}

export interface RadarMetadataResponse {
  universeSize: number;
  indicatorCadenceMinutes: number;
  macroCadenceMinutes: number;
  latestCycleAsOf: string | null;
  dataStatus: DataFreshnessStatus;
  nonAdvisoryNotice: string;
  views: RadarViewMetadata[];
}

export interface RadarFilterCondition {
  id: string;
  field: string;
  operator: FilterOperator;
  value: DecimalString | string | boolean | string[];
}

export interface BaseFilterConditionPayload {
  field: string;
  operator: FilterOperator;
  value: DecimalString | string | boolean | string[];
}

/**
 * Exact OpenAPI BaseRadarQueryRequest payload (zero unknown properties for fail-on-unknown-properties=true).
 */
export interface BaseRadarQueryRequest {
  conditions: BaseFilterConditionPayload[];
  favoritesOnly: boolean;
  search: string | null;
  currency: CurrencyCode;
  sort: string;
  page: number;
  size: number;
}

export interface AttentionVolumeQueryRequest extends BaseRadarQueryRequest {
  onlyTriggered?: boolean;
}

export interface MovingAveragesQueryRequest extends BaseRadarQueryRequest {
  maType: MovingAverageType;
}

export type RadarViewQueryPayload =
  | BaseRadarQueryRequest
  | AttentionVolumeQueryRequest
  | MovingAveragesQueryRequest;

export interface RadarQueryParams {
  viewId: RadarViewId;
  conditions: BaseFilterConditionPayload[];
  favoritesOnly: boolean;
  search: string | null;
  currency: CurrencyCode;
  sort: string;
  page: number;
  size: number;
  onlyTriggered?: boolean;
}

export interface RadarAssetRow {
  id: string;
  symbol: string;
  name: string;
  rank: number;
  isStablecoin: boolean;
  isFavorite: boolean;
  currentPrice: DecimalString;
  priceDecimalPlaces: number;
  dataStatus: DataFreshnessStatus;

  // 1. BTC x ALT
  btcRel1h?: NullableDecimalString;
  btcRel1d?: NullableDecimalString;
  btcRel7d?: NullableDecimalString;
  btcRel30d?: NullableDecimalString;
  btcRel120d?: NullableDecimalString;

  // 2. Performance
  perf1d?: NullableDecimalString;
  perf1w?: NullableDecimalString;
  perf1m?: NullableDecimalString;
  perf3m?: NullableDecimalString;
  perf6m?: NullableDecimalString;
  perf1y?: NullableDecimalString;

  // 3. Trends (trendShortTerm is also returned in Performance)
  trendShortTerm?: TrendLevel | null;
  trendShortTransition?: string | null;
  trendShortTransitionLabel?: string | null;
  trendMediumTerm?: TrendLevel | null;
  trendMediumTransition?: string | null;
  trendMediumTransitionLabel?: string | null;
  trendLongTerm?: TrendLevel | null;
  trendLongTransition?: string | null;
  trendLongTransitionLabel?: string | null;

  // 4. RSI
  rsi1h?: NullableDecimalString;
  rsi1hZone?: OscillatorZone | null;
  rsiMa1h?: NullableDecimalString;
  rsi4h?: NullableDecimalString;
  rsi4hZone?: OscillatorZone | null;
  rsiMa4h?: NullableDecimalString;
  rsi1d?: NullableDecimalString;
  rsi1dZone?: OscillatorZone | null;
  rsiMa1d?: NullableDecimalString;
  rsi1w?: NullableDecimalString;
  rsi1wZone?: OscillatorZone | null;
  rsiMa1w?: NullableDecimalString;

  // 5. Stochastic
  stochFastValue?: NullableDecimalString;
  stochFastStatus?: OscillatorZone | null;
  stochSlowValue?: NullableDecimalString;
  stochSlowStatus?: OscillatorZone | null;

  // 6. Supertrend
  supertrend1hDir?: SupertrendDirection | null;
  supertrend1hFlipPrice?: NullableDecimalString;
  supertrend4hDir?: SupertrendDirection | null;
  supertrend4hFlipPrice?: NullableDecimalString;
  supertrend1dDir?: SupertrendDirection | null;
  supertrend1dFlipPrice?: NullableDecimalString;
  supertrend1wDir?: SupertrendDirection | null;
  supertrend1wFlipPrice?: NullableDecimalString;

  // 7. Attention Volume
  dailySignedChangePct?: NullableDecimalString;
  dailyAbsChangePct?: NullableDecimalString;
  avg10dAbsChangePct?: NullableDecimalString;
  attentionVolumeRatio?: NullableDecimalString;
  attentionVolumeTriggered?: boolean;
  attentionVolumeDirection?: SignedDirection | null;

  // 8. MACD
  macdStatus?: SignedDirection | null;
  macdLine?: NullableDecimalString;
  macdSignalLine?: NullableDecimalString;
  macdHistogram?: NullableDecimalString;

  // 9. Bollinger
  bbUpperPosition?: RelativePosition | null;
  bbLowerPosition?: RelativePosition | null;
  bbUpperPrice?: NullableDecimalString;
  bbMiddlePrice?: NullableDecimalString;
  bbLowerPrice?: NullableDecimalString;

  // 10. SMA / EMA
  maType?: MovingAverageType;
  ma9Vs12?: RelativePosition | null;
  ma9Vs26?: RelativePosition | null;
  ma9Vs50?: RelativePosition | null;
  ma9Vs100?: RelativePosition | null;
  ema12Vs50_1h?: RelativePosition | null;
  ema12Vs50_4h?: RelativePosition | null;
  ema12Vs50_1d?: RelativePosition | null;

  // 11. Support & Resistance (Classic Daily Pivot Points)
  pivotPoint?: NullableDecimalString;
  support1?: NullableDecimalString;
  support2?: NullableDecimalString;
  support3?: NullableDecimalString;
  resistance1?: NullableDecimalString;
  resistance2?: NullableDecimalString;
  resistance3?: NullableDecimalString;
}

export interface RadarQueryPageResponse {
  items: RadarAssetRow[];
  page: number;
  size: number;
  totalElements: number;
  totalPages: number;
  asOf: string | null;
  stale: boolean;
  dataStatus: DataFreshnessStatus;
  currency: CurrencyCode;
  favoritesOnly: boolean;
  activeConditionsCount: number;
  contradictoryFiltersDetected: boolean;
  emptyReason?: EmptyReason;
  nonAdvisoryNotice: string;
  maType?: MovingAverageType;
  method?: string;
}

export interface InlineChartCandle {
  openTime: string;
  open: DecimalString;
  high: DecimalString;
  low: DecimalString;
  close: DecimalString;
  volume: DecimalString;
}

export interface InlineChartRsiPoint {
  time: string;
  rsi: NullableDecimalString;
  rsiMa: NullableDecimalString;
}

export interface InlineChartBollingerPoint {
  time: string;
  upper: NullableDecimalString;
  middle: NullableDecimalString;
  lower: NullableDecimalString;
}

export interface InlineChartResponse {
  symbol: string;
  name: string;
  rank: number;
  timeframe: ChartTimeframe;
  currency: CurrencyCode;
  priceDecimalPlaces: number;
  candles: InlineChartCandle[];
  rsiSeries: InlineChartRsiPoint[];
  activeOverlays: ChartOverlay[];
  bollingerOverlay?: InlineChartBollingerPoint[];
  asOf: string;
  stale: boolean;
  dataStatus: DataFreshnessStatus;
  nonAdvisoryNotice: string;
}

export interface CryptoFavoritesResponse {
  symbols: string[];
  total: number;
}

export interface FavoriteMutationResponse {
  symbol: string;
  favorited: boolean;
  totalFavorites: number;
}

export interface FilterFieldOption {
  field: string;
  label: string;
  valueType: 'NUMERIC' | 'ENUM' | 'BOOLEAN';
  allowedOperators: FilterOperator[];
  allowedValues?: ReadonlyArray<{ value: string; label: string }>;
  placeholder?: string;
}

const TREND_VALUES: ReadonlyArray<{ value: string; label: string }> = [
  { value: 'ALTA_FORTE', label: 'Alta Forte' },
  { value: 'ALTA', label: 'Alta' },
  { value: 'NEUTRA', label: 'Neutra' },
  { value: 'BAIXA', label: 'Baixa' },
  { value: 'BAIXA_FORTE', label: 'Baixa Forte' },
];

const OSCILLATOR_VALUES: ReadonlyArray<{ value: string; label: string }> = [
  { value: 'SOBREVENDIDO', label: 'Sobrevendido' },
  { value: 'NEUTRO', label: 'Neutro' },
  { value: 'SOBRECOMPRADO', label: 'Sobrecomprado' },
];

const SUPERTREND_VALUES: ReadonlyArray<{ value: string; label: string }> = [
  { value: 'ALTA', label: 'Alta' },
  { value: 'BAIXA', label: 'Baixa' },
];

const SIGNED_VALUES: ReadonlyArray<{ value: string; label: string }> = [
  { value: 'POSITIVO', label: 'Positivo' },
  { value: 'NEGATIVO', label: 'Negativo' },
];

const RELATIVE_POSITION_VALUES: ReadonlyArray<{ value: string; label: string }> = [
  { value: 'ACIMA', label: 'Acima' },
  { value: 'ABAIXO', label: 'Abaixo' },
];

const RANK_FIELD: FilterFieldOption = {
  field: 'rank',
  label: 'Rank (Market Cap)',
  valueType: 'NUMERIC',
  allowedOperators: ['LTE', 'LT', 'GTE', 'GT', 'EQ'],
  placeholder: 'Ex.: 100',
};

const PRICE_FIELD: FilterFieldOption = {
  field: 'currentPrice',
  label: 'Preço Atual',
  valueType: 'NUMERIC',
  allowedOperators: ['GTE', 'GT', 'LTE', 'LT', 'EQ'],
  placeholder: 'Ex.: 1.00',
};

/**
 * Per-view whitelisted filterable fields strictly synchronized with openapi.yaml
 * so switching tabs never sends out-of-view fields (zero HTTP 422).
 */
export const VIEW_FILTER_FIELDS: Record<RadarViewId, readonly FilterFieldOption[]> = {
  'btc-alt': [
    RANK_FIELD,
    PRICE_FIELD,
    { field: 'btcRel1h', label: 'BTC x ALT 1h (%)', valueType: 'NUMERIC', allowedOperators: ['GTE', 'GT', 'LTE', 'LT', 'EQ'], placeholder: 'Ex.: 2.0' },
    { field: 'btcRel1d', label: 'BTC x ALT 1D (%)', valueType: 'NUMERIC', allowedOperators: ['GTE', 'GT', 'LTE', 'LT', 'EQ'], placeholder: 'Ex.: 10.0' },
    { field: 'btcRel7d', label: 'BTC x ALT 7D (%)', valueType: 'NUMERIC', allowedOperators: ['GTE', 'GT', 'LTE', 'LT', 'EQ'], placeholder: 'Ex.: 15.0' },
    { field: 'btcRel30d', label: 'BTC x ALT 30D (%)', valueType: 'NUMERIC', allowedOperators: ['GTE', 'GT', 'LTE', 'LT', 'EQ'], placeholder: 'Ex.: 20.0' },
    { field: 'btcRel120d', label: 'BTC x ALT 120D (%)', valueType: 'NUMERIC', allowedOperators: ['GTE', 'GT', 'LTE', 'LT', 'EQ'], placeholder: 'Ex.: 25.0' },
  ],
  performance: [
    RANK_FIELD,
    PRICE_FIELD,
    { field: 'perf1d', label: 'Performance 1D (%)', valueType: 'NUMERIC', allowedOperators: ['GTE', 'GT', 'LTE', 'LT', 'EQ'], placeholder: 'Ex.: 5.0' },
    { field: 'perf1w', label: 'Performance 1W (%)', valueType: 'NUMERIC', allowedOperators: ['GTE', 'GT', 'LTE', 'LT', 'EQ'], placeholder: 'Ex.: 10.0' },
    { field: 'perf1m', label: 'Performance 1M (%)', valueType: 'NUMERIC', allowedOperators: ['GTE', 'GT', 'LTE', 'LT', 'EQ'], placeholder: 'Ex.: 15.0' },
    { field: 'perf3m', label: 'Performance 3M (%)', valueType: 'NUMERIC', allowedOperators: ['GTE', 'GT', 'LTE', 'LT', 'EQ'], placeholder: 'Ex.: 20.0' },
    { field: 'perf6m', label: 'Performance 6M (%)', valueType: 'NUMERIC', allowedOperators: ['GTE', 'GT', 'LTE', 'LT', 'EQ'], placeholder: 'Ex.: 30.0' },
    { field: 'perf1y', label: 'Performance 1A (%)', valueType: 'NUMERIC', allowedOperators: ['GTE', 'GT', 'LTE', 'LT', 'EQ'], placeholder: 'Ex.: 50.0' },
    { field: 'trendShortTerm', label: 'Tendência Curto Prazo', valueType: 'ENUM', allowedOperators: ['EQ', 'IN'], allowedValues: TREND_VALUES },
  ],
  trends: [
    RANK_FIELD,
    PRICE_FIELD,
    { field: 'trendShortTerm', label: 'Tendência Curto Prazo', valueType: 'ENUM', allowedOperators: ['EQ', 'IN'], allowedValues: TREND_VALUES },
    { field: 'trendMediumTerm', label: 'Tendência Médio Prazo', valueType: 'ENUM', allowedOperators: ['EQ', 'IN'], allowedValues: TREND_VALUES },
    { field: 'trendLongTerm', label: 'Tendência Longo Prazo', valueType: 'ENUM', allowedOperators: ['EQ', 'IN'], allowedValues: TREND_VALUES },
  ],
  rsi: [
    RANK_FIELD,
    PRICE_FIELD,
    { field: 'rsi1h', label: 'RSI 1h', valueType: 'NUMERIC', allowedOperators: ['GTE', 'GT', 'LTE', 'LT', 'EQ'], placeholder: 'Ex.: 30' },
    { field: 'rsi4h', label: 'RSI 4h', valueType: 'NUMERIC', allowedOperators: ['GTE', 'GT', 'LTE', 'LT', 'EQ'], placeholder: 'Ex.: 45' },
    { field: 'rsi1d', label: 'RSI 1D', valueType: 'NUMERIC', allowedOperators: ['GTE', 'GT', 'LTE', 'LT', 'EQ'], placeholder: 'Ex.: 55' },
    { field: 'rsi1w', label: 'RSI 1W', valueType: 'NUMERIC', allowedOperators: ['GTE', 'GT', 'LTE', 'LT', 'EQ'], placeholder: 'Ex.: 70' },
    { field: 'rsi4hZone', label: 'Zona RSI 4h', valueType: 'ENUM', allowedOperators: ['EQ', 'IN'], allowedValues: OSCILLATOR_VALUES },
    { field: 'rsi1dZone', label: 'Zona RSI 1D', valueType: 'ENUM', allowedOperators: ['EQ', 'IN'], allowedValues: OSCILLATOR_VALUES },
  ],
  stochastic: [
    RANK_FIELD,
    PRICE_FIELD,
    { field: 'stochFastValue', label: 'Estocástico Rápido', valueType: 'NUMERIC', allowedOperators: ['GTE', 'GT', 'LTE', 'LT', 'EQ'], placeholder: 'Ex.: 20' },
    { field: 'stochFastStatus', label: 'Status Rápido', valueType: 'ENUM', allowedOperators: ['EQ', 'IN'], allowedValues: OSCILLATOR_VALUES },
    { field: 'stochSlowValue', label: 'Estocástico Lento', valueType: 'NUMERIC', allowedOperators: ['GTE', 'GT', 'LTE', 'LT', 'EQ'], placeholder: 'Ex.: 80' },
    { field: 'stochSlowStatus', label: 'Status Lento', valueType: 'ENUM', allowedOperators: ['EQ', 'IN'], allowedValues: OSCILLATOR_VALUES },
  ],
  supertrend: [
    RANK_FIELD,
    PRICE_FIELD,
    { field: 'supertrend1hDir', label: 'Supertrend 1h', valueType: 'ENUM', allowedOperators: ['EQ'], allowedValues: SUPERTREND_VALUES },
    { field: 'supertrend4hDir', label: 'Supertrend 4h', valueType: 'ENUM', allowedOperators: ['EQ'], allowedValues: SUPERTREND_VALUES },
    { field: 'supertrend1dDir', label: 'Supertrend Diário (1D)', valueType: 'ENUM', allowedOperators: ['EQ'], allowedValues: SUPERTREND_VALUES },
    { field: 'supertrend1wDir', label: 'Supertrend Semanal (1W)', valueType: 'ENUM', allowedOperators: ['EQ'], allowedValues: SUPERTREND_VALUES },
  ],
  'attention-volume': [
    RANK_FIELD,
    PRICE_FIELD,
    { field: 'attentionVolumeRatio', label: 'Razão Volume de Atenção (x)', valueType: 'NUMERIC', allowedOperators: ['GTE', 'GT', 'LTE', 'LT', 'EQ'], placeholder: 'Ex.: 2.0' },
    { field: 'dailySignedChangePct', label: 'Variação Diária (%)', valueType: 'NUMERIC', allowedOperators: ['GTE', 'GT', 'LTE', 'LT', 'EQ'], placeholder: 'Ex.: 5.0' },
    { field: 'attentionVolumeDirection', label: 'Direção do Volume', valueType: 'ENUM', allowedOperators: ['EQ'], allowedValues: SIGNED_VALUES },
  ],
  macd: [
    RANK_FIELD,
    PRICE_FIELD,
    { field: 'macdStatus', label: 'Status MACD', valueType: 'ENUM', allowedOperators: ['EQ'], allowedValues: SIGNED_VALUES },
    { field: 'macdHistogram', label: 'Histograma MACD', valueType: 'NUMERIC', allowedOperators: ['GTE', 'GT', 'LTE', 'LT', 'EQ'], placeholder: 'Ex.: 0' },
  ],
  bollinger: [
    RANK_FIELD,
    PRICE_FIELD,
    { field: 'bbUpperPosition', label: 'Posição Banda Superior', valueType: 'ENUM', allowedOperators: ['EQ'], allowedValues: RELATIVE_POSITION_VALUES },
    { field: 'bbLowerPosition', label: 'Posição Banda Inferior', valueType: 'ENUM', allowedOperators: ['EQ'], allowedValues: RELATIVE_POSITION_VALUES },
  ],
  sma: [
    RANK_FIELD,
    PRICE_FIELD,
    { field: 'ma9Vs12', label: 'SMA 9 vs 12', valueType: 'ENUM', allowedOperators: ['EQ'], allowedValues: RELATIVE_POSITION_VALUES },
    { field: 'ma9Vs26', label: 'SMA 9 vs 26', valueType: 'ENUM', allowedOperators: ['EQ'], allowedValues: RELATIVE_POSITION_VALUES },
    { field: 'ma9Vs50', label: 'SMA 9 vs 50', valueType: 'ENUM', allowedOperators: ['EQ'], allowedValues: RELATIVE_POSITION_VALUES },
    { field: 'ma9Vs100', label: 'SMA 9 vs 100', valueType: 'ENUM', allowedOperators: ['EQ'], allowedValues: RELATIVE_POSITION_VALUES },
    { field: 'ema12Vs50_1h', label: 'EMA 12 vs 50 (1h)', valueType: 'ENUM', allowedOperators: ['EQ'], allowedValues: RELATIVE_POSITION_VALUES },
    { field: 'ema12Vs50_4h', label: 'EMA 12 vs 50 (4h)', valueType: 'ENUM', allowedOperators: ['EQ'], allowedValues: RELATIVE_POSITION_VALUES },
    { field: 'ema12Vs50_1d', label: 'EMA 12 vs 50 (1D)', valueType: 'ENUM', allowedOperators: ['EQ'], allowedValues: RELATIVE_POSITION_VALUES },
  ],
  ema: [
    RANK_FIELD,
    PRICE_FIELD,
    { field: 'ma9Vs12', label: 'EMA 9 vs 12', valueType: 'ENUM', allowedOperators: ['EQ'], allowedValues: RELATIVE_POSITION_VALUES },
    { field: 'ma9Vs26', label: 'EMA 9 vs 26', valueType: 'ENUM', allowedOperators: ['EQ'], allowedValues: RELATIVE_POSITION_VALUES },
    { field: 'ma9Vs50', label: 'EMA 9 vs 50', valueType: 'ENUM', allowedOperators: ['EQ'], allowedValues: RELATIVE_POSITION_VALUES },
    { field: 'ma9Vs100', label: 'EMA 9 vs 100', valueType: 'ENUM', allowedOperators: ['EQ'], allowedValues: RELATIVE_POSITION_VALUES },
    { field: 'ema12Vs50_1h', label: 'EMA 12 vs 50 (1h)', valueType: 'ENUM', allowedOperators: ['EQ'], allowedValues: RELATIVE_POSITION_VALUES },
    { field: 'ema12Vs50_4h', label: 'EMA 12 vs 50 (4h)', valueType: 'ENUM', allowedOperators: ['EQ'], allowedValues: RELATIVE_POSITION_VALUES },
    { field: 'ema12Vs50_1d', label: 'EMA 12 vs 50 (1D)', valueType: 'ENUM', allowedOperators: ['EQ'], allowedValues: RELATIVE_POSITION_VALUES },
  ],
  'support-resistance': [
    RANK_FIELD,
    PRICE_FIELD,
    { field: 'pivotPoint', label: 'Pivot Point (PP)', valueType: 'NUMERIC', allowedOperators: ['GTE', 'GT', 'LTE', 'LT', 'EQ'], placeholder: 'Ex.: 50000' },
    { field: 'support1', label: 'Suporte S1', valueType: 'NUMERIC', allowedOperators: ['GTE', 'GT', 'LTE', 'LT', 'EQ'], placeholder: 'Ex.: 48000' },
    { field: 'resistance1', label: 'Resistência R1', valueType: 'NUMERIC', allowedOperators: ['GTE', 'GT', 'LTE', 'LT', 'EQ'], placeholder: 'Ex.: 52000' },
  ],
};

export const FILTER_OPERATOR_LABELS: Record<FilterOperator, string> = {
  EQ: 'igual a',
  GT: 'maior que (>)',
  GTE: 'maior ou igual (>=)',
  LT: 'menor que (<)',
  LTE: 'menor ou igual (<=)',
  IN: 'em lista',
};
