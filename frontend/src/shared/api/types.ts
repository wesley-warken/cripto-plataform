/**
 * TypeScript types synchronized 1:1 with specs/007-social-noticias-plataforma/contracts/openapi.yaml.
 * Decimal values are strictly serialized as exact decimal strings (BigDecimal, zero double/float drift).
 */

export type CurrencyCode = 'USD' | 'BRL' | 'EUR';

export type MarketType = 'CRYPTO' | 'US_STOCK' | 'B3_STOCK' | 'ETF' | 'INDEX';

export type DecimalString = string;

export type DataFreshnessStatus = 'FRESH' | 'STALE' | 'PARTIAL' | 'UNAVAILABLE';

export type NavigationAvailabilityStatus = 'AVAILABLE' | 'FUTURE_EXTENSION';

export type NewsCategory = 'CRYPTO' | 'STOCKS' | 'MACRO' | 'B3' | 'REGULATION';

export type DeepChartMarketHint = 'AUTO' | 'CRYPTO' | 'STOCK';

export type DeepChartAnalysisStatus =
  | 'PROCESSING'
  | 'COMPLETED'
  | 'COMPLETED_PARTIAL_NO_SCALE'
  | 'FAILED_AI_QUOTA'
  | 'FAILED_PROVIDER';

export type SocialSourceAvailabilityStatus =
  | 'OPERATIONAL'
  | 'DEGRADED'
  | 'RATE_LIMITED'
  | 'UNAVAILABLE_REGIONAL'
  | 'UNAVAILABLE_PAID_ONLY'
  | 'DISABLED';

export type SocialSourceTier = 'FREE_PUBLIC' | 'OPTIONAL_FREE_AUTH' | 'RESTRICTED_OR_PAID';

export type PlatformModuleKey =
  | 'PORTFOLIO'
  | 'RADAR'
  | 'STOCKS'
  | 'BUBBLE'
  | 'TECHNICAL_ANALYSIS'
  | 'SOCIAL'
  | 'DEEP_CHART'
  | 'MONITOR'
  | 'MONITOR_ALERTS'
  | 'NEWS'
  | 'MONEY_FLOW'
  | 'TOPO_HUNTER';

export type ActiveModulePreferenceKey = Exclude<PlatformModuleKey, 'MONITOR'>;

export interface QuoteNavigationTarget {
  symbol: string;
  marketType: MarketType;
  requestedCurrency: CurrencyCode;
  resolvedCurrency: CurrencyCode;
  pairLabel: string;
  fallbackToUsdApplied: boolean;
  pairNoticePtBr: string | null;
  targetRoute: string;
}

export interface NavigationItem {
  moduleKey: PlatformModuleKey | string;
  labelPtBr: string;
  routePath: string;
  displayOrder: number;
  defaultLanding: boolean;
  availabilityStatus: NavigationAvailabilityStatus;
  futureNoticePtBr: string | null;
  children: NavigationItem[];
}

export interface PlatformNavigationResponse {
  defaultLandingRoute: '/portfolio';
  unrestrictedOpenAccess: true;
  items: NavigationItem[];
  universalNonAdvisoryNotice: string;
}

export interface GlobalPreferencesResponse {
  preferredCurrency: CurrencyCode;
  lastActiveModule: ActiveModulePreferenceKey | string;
  displayTimezone: string;
  updatedAt: string;
}

export interface UpdateGlobalPreferencesRequest {
  preferredCurrency: CurrencyCode;
  lastActiveModule?: ActiveModulePreferenceKey;
  displayTimezone?: string;
}

export interface SocialSourceStatusItem {
  sourceCode: string;
  displayName: string;
  sourceTier: SocialSourceTier;
  availabilityStatus: SocialSourceAvailabilityStatus;
  degraded: boolean;
  userNoticePtBr: string | null;
  lastSuccessAt: string | null;
  lastAttemptAt: string | null;
  nextRetryAt: string | null;
}

export interface SocialSourcesStatusResponse {
  overallStatus: DataFreshnessStatus;
  cadenceMinutes: 30;
  sources: SocialSourceStatusItem[];
  evaluatedAt: string;
}

export type SocialRankingSort =
  | 'rank,asc'
  | 'engagementScore,desc'
  | 'mentionCount,desc'
  | 'interactionCount,desc'
  | 'activityDeltaPct,desc'
  | 'activityDeltaPct,asc';

export interface SocialSignalSummary {
  assetSymbol: string;
  assetName: string;
  rankPosition: number;
  mentionCount: number;
  interactionCount: number;
  engagementScore: DecimalString;
  activityDeltaPct: DecimalString | null;
  trendingRank: number | null;
  contributingSources: string[];
  quoteNavigation: QuoteNavigationTarget;
  snapshotAt: string;
  stale: boolean;
}

export interface SocialRankingPageResponse {
  items: SocialSignalSummary[];
  page: number;
  size: number;
  totalElements: number;
  totalPages: number;
  asOf: string;
  stale: boolean;
  dataStatus: DataFreshnessStatus;
  currency: CurrencyCode;
  sourceStatuses: SocialSourceStatusItem[];
  nonAdvisoryNotice: string;
}

export interface SocialInfluencerItem {
  sourceNetwork: string;
  profileHandle: string;
  displayName: string;
  profileUrl: string;
  followerCount: number;
  interactionTotal: number;
  mentionCount: number;
  relevanceScore: DecimalString;
  externalLink: true;
}

export interface SocialAssetDetailResponse {
  signal: SocialSignalSummary;
  influencers: SocialInfluencerItem[];
  sourceStatuses: SocialSourceStatusItem[];
  nonAdvisoryNotice: string;
}

export interface NewsAssetMention {
  displayLabel: string;
  quoteNavigation: QuoteNavigationTarget;
}

export interface NewsItemResponse {
  id: string;
  title: string;
  summary: string;
  sourceName: string;
  sourceHost: string;
  canonicalUrl: string;
  externalSource: true;
  publishedAt: string;
  categories: NewsCategory[];
  citedAssets: NewsAssetMention[];
}

export interface NewsPageResponse {
  items: NewsItemResponse[];
  page: number;
  size: number;
  totalElements: number;
  totalPages: number;
  asOf: string;
  stale: boolean;
  dataStatus: DataFreshnessStatus;
  staleNoticePtBr: string | null;
  currency: CurrencyCode;
  nonAdvisoryNotice: string;
}

export interface NewsRefreshStatusResponse {
  refreshed: boolean;
  newlyIngestedCount: number;
  asOf: string;
  stale: boolean;
  messagePtBr: string;
}

export interface ObservedPatternItem {
  name: string;
  description: string;
  confidenceLabel: 'ALTA' | 'MEDIA' | 'BAIXA';
}

export interface PriceRegionItem {
  priceLow: DecimalString;
  priceHigh: DecimalString;
  note: string;
}

export type PredominantTrend = 'BULLISH' | 'BEARISH' | 'SIDEWAYS' | 'INCONCLUSIVE';

export interface DeepChartAnalysisResponse {
  id: string;
  status: DeepChartAnalysisStatus;
  previewImageUrl: string;
  sanitizedMimeType: 'image/png' | 'image/jpeg';
  sanitizedSizeBytes: number;
  imageWidth: number;
  imageHeight: number;
  marketHint: DeepChartMarketHint;
  detectedSymbol: string | null;
  detectedTimeframe: string | null;
  priceScaleDetected: boolean;
  predominantTrend: PredominantTrend | null;
  observedPatterns: ObservedPatternItem[];
  supportRegions: PriceRegionItem[];
  resistanceRegions: PriceRegionItem[];
  technicalSummary: string | null;
  partialScaleNotice: string | null;
  retryable: boolean;
  nonAdvisoryDisclaimer: string;
  aiProviderUsed: 'GEMINI_FREE' | 'OLLAMA_LOCAL' | null;
  aiModelUsed: string | null;
  processingDurationMs: number | null;
  createdAt: string;
}

export interface DeepChartHistoryPageResponse {
  items: DeepChartAnalysisResponse[];
  page: number;
  size: number;
  totalElements: number;
  totalPages: number;
  acceptedFormats: Array<'image/png' | 'image/jpeg' | 'image/webp'>;
  maxFileSizeBytes: 10485760;
}

export type ProblemDetailCode =
  | 'VALIDATION_ERROR'
  | 'RESOURCE_NOT_FOUND'
  | 'BUSINESS_RULE_VIOLATION'
  | 'RATE_LIMIT_EXCEEDED'
  | 'PAYLOAD_TOO_LARGE'
  | 'UNSUPPORTED_MEDIA_TYPE'
  | 'INVALID_IMAGE_CONTENT'
  | 'AI_QUOTA_EXCEEDED'
  | 'UPSTREAM_UNAVAILABLE';

export interface FieldViolation {
  field: string;
  message: string;
  rejectedValue?: string | null;
}

export interface ProblemDetail {
  type: string;
  title: string;
  status: number;
  detail: string;
  instance?: string;
  code: ProblemDetailCode | string;
  timestamp: string;
  traceId: string;
  violations?: FieldViolation[];
  analysisId?: string;
  retryable?: boolean;
  retryAfterSeconds?: number;
  [extensionKey: string]: unknown;
}
