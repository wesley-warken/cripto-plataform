import type { CurrencyCode, DataFreshnessStatus, DecimalString } from '@/shared/api/types';
import type { MarketSessionKind } from '@/shared/components/MarketSessionBadge';
import {
  formatExactCurrency,
  formatExactDecimal,
  formatExactPercent,
  getDecimalDirection,
} from '@/shared/utils/decimalFormat';
import { buildAssetRoute, normalizeCurrencyCode } from '@/shared/utils/quoteLink';
import type {
  GenerationSource,
  MarketSessionState,
  SectorCode,
  SubviewFreshnessDto,
} from '../api/stocksTypes';

export const SECTOR_LABELS_PT: Record<SectorCode, string> = {
  INFORMATION_TECHNOLOGY: 'Tecnologia da Informação',
  HEALTH_CARE: 'Saúde',
  FINANCIALS: 'Financeiro',
  CONSUMER_DISCRETIONARY: 'Consumo Discricionário',
  COMMUNICATION_SERVICES: 'Serviços de Comunicação',
  INDUSTRIALS: 'Indústria',
  CONSUMER_STAPLES: 'Consumo Básico',
  ENERGY: 'Energia',
  UTILITIES: 'Utilidades Públicas',
  REAL_ESTATE: 'Imobiliário',
  MATERIALS: 'Materiais',
  LIFE_SCIENCES: 'Ciências da Vida',
};

export const SECTOR_OPTIONS: Array<{ code: SectorCode; label: string }> = (
  Object.entries(SECTOR_LABELS_PT) as Array<[SectorCode, string]>
).map(([code, label]) => ({ code, label }));

/**
 * Pure string-based compact USD/count formatter (zero float drift).
 * Divides exact integer digits by 10^12 (T), 10^9 (B), 10^6 (M), or 10^3 (K).
 */
export function formatCompactDecimal(
  value: DecimalString | null | undefined,
  options: { prefix?: string; suffix?: string } = {},
): string {
  if (typeof value !== 'string') {
    return '—';
  }
  const trimmed = value.trim();
  const match = /^([+-])?(\d+)(?:\.(\d+))?$/.exec(trimmed);
  if (!match) {
    return '—';
  }
  const negative = match[1] === '-';
  const rawInt = match[2].replace(/^0+(?=\d)/, '');
  const rawFrac = match[3] ?? '';
  const isZero = /^0+$/.test(rawInt) && /^0*$/.test(rawFrac);
  const sign = negative && !isZero ? '−' : '';
  const prefix = options.prefix ?? '';
  const suffix = options.suffix ?? '';

  const len = rawInt.length;
  let shift = 0;
  let unit = '';
  if (len >= 13) {
    shift = 12;
    unit = ' T';
  } else if (len >= 10) {
    shift = 9;
    unit = ' B';
  } else if (len >= 7) {
    shift = 6;
    unit = ' M';
  } else if (len >= 4) {
    shift = 3;
    unit = ' K';
  }

  if (shift === 0) {
    const formatted = formatExactDecimal(trimmed, { scale: 2, locale: 'pt-BR' }).replace(/^−/, '');
    return `${sign}${prefix}${formatted}${suffix}`;
  }

  const scaledInt = rawInt.slice(0, len - shift) || '0';
  const scaledFrac = `${rawInt.slice(len - shift)}${rawFrac}`;
  const scaledDecimalString = `${scaledInt}.${scaledFrac}`;
  const formattedScaled = formatExactDecimal(scaledDecimalString, {
    scale: 2,
    locale: 'pt-BR',
  });
  return `${sign}${prefix}${formattedScaled}${unit}${suffix}`;
}

export function formatCompactUsd(value: DecimalString | null | undefined): string {
  return formatCompactDecimal(value, { prefix: 'US$ ' });
}

export function formatMacroValue(
  value: DecimalString,
  unitCurrency: 'PTS' | 'USD' | 'BRL',
): string {
  if (unitCurrency === 'USD') {
    return formatExactCurrency(value, 'USD');
  }
  if (unitCurrency === 'BRL') {
    return formatExactCurrency(value, 'BRL');
  }
  return `${formatExactDecimal(value, { scale: 2, locale: 'pt-BR' })} pts`;
}

export function formatIsoDatePtBr(isoDate: string | null | undefined): string {
  if (!isoDate) {
    return '—';
  }
  const match = /^(\d{4})-(\d{2})-(\d{2})/.exec(isoDate.trim());
  if (!match) {
    return isoDate;
  }
  return `${match[3]}/${match[2]}/${match[1]}`;
}

export function formatIsoTimeBrt(
  isoUtc: string | null | undefined,
  timezone = 'America/Sao_Paulo',
): { time: string; dateTime: string; isoUtc: string } {
  if (!isoUtc) {
    return { time: '—', dateTime: '—', isoUtc: '' };
  }
  const parsed = new Date(isoUtc);
  if (Number.isNaN(parsed.getTime())) {
    return { time: '—', dateTime: '—', isoUtc: '' };
  }
  try {
    const time = new Intl.DateTimeFormat('pt-BR', {
      timeZone: timezone,
      hour: '2-digit',
      minute: '2-digit',
    }).format(parsed);
    const dateTime = new Intl.DateTimeFormat('pt-BR', {
      timeZone: timezone,
      day: '2-digit',
      month: '2-digit',
      hour: '2-digit',
      minute: '2-digit',
    }).format(parsed);
    const tzLabel = timezone === 'America/Sao_Paulo' ? 'BRT' : timezone;
    return {
      time: `${time} ${tzLabel}`,
      dateTime: `${dateTime} ${tzLabel}`,
      isoUtc: parsed.toISOString(),
    };
  } catch {
    const iso = parsed.toISOString();
    return { time: `${iso.slice(11, 16)} UTC`, dateTime: `${iso.slice(0, 16)} UTC`, isoUtc: iso };
  }
}

export function mapUsSessionToBadgeKind(
  state: MarketSessionState | null | undefined,
): MarketSessionKind {
  if (state === 'OPEN') {
    return 'NYSE_OPEN';
  }
  return 'NYSE_CLOSED';
}

export function mapSessionStateLabelPt(state: MarketSessionState | null | undefined): string {
  switch (state) {
    case 'OPEN':
      return 'Pregão regular aberto · ET';
    case 'PRE_MARKET':
      return 'Pré-mercado EUA · ET';
    case 'AFTER_HOURS':
      return 'After-hours EUA · ET';
    case 'CLOSED':
    default:
      return 'Pregão EUA fechado · ET';
  }
}

export function mapSubviewFreshnessStatus(freshness?: SubviewFreshnessDto | null): DataFreshnessStatus {
  if (!freshness) {
    return 'FRESH';
  }
  if (freshness.status === 'DEGRADED') {
    return 'PARTIAL';
  }
  if (freshness.status === 'STALE' || freshness.stale) {
    return 'STALE';
  }
  return 'FRESH';
}

export function getGenerationSourceMeta(source: GenerationSource): {
  label: string;
  isAi: boolean;
} {
  if (source === 'AI_GEMINI') {
    return { label: 'Leitura IA · Gemini', isAi: true };
  }
  if (source === 'AI_OLLAMA') {
    return { label: 'Leitura IA · Ollama', isAi: true };
  }
  return { label: 'Resumo determinístico', isAi: false };
}

/**
 * Builds canonical US stock detail URL preserving USD default (0% accidental BRL redirect).
 */
export function buildStockDetailRoute(
  symbol: string,
  preferredCurrency: CurrencyCode = 'USD',
): string {
  const safeQuote = normalizeCurrencyCode(preferredCurrency);
  return buildAssetRoute(symbol, 'US_STOCK', safeQuote);
}

export function formatNullableUsd(value: DecimalString | null | undefined): string {
  if (value === null || value === undefined || value.trim() === '') {
    return '—';
  }
  return formatExactCurrency(value, 'USD');
}

export function formatNullablePercent(
  value: DecimalString | null | undefined,
  showPlusSign = true,
): string {
  if (value === null || value === undefined || value.trim() === '') {
    return '—';
  }
  return formatExactPercent(value, { showPlusSign });
}

export function getDirectionToneClass(value: DecimalString | null | undefined): string {
  const dir = getDecimalDirection(value);
  if (dir === 'up') {
    return 'text-up';
  }
  if (dir === 'down') {
    return 'text-down-text';
  }
  return 'text-muted';
}
