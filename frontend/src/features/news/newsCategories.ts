import type { NewsCategory } from '@/shared/api/types';
import { formatTimestampBrt } from '@/shared/utils/decimalFormat';

export interface NewsCategoryOption {
  value: NewsCategory;
  label: string;
}

export const NEWS_CATEGORY_OPTIONS: readonly NewsCategoryOption[] = [
  { value: 'CRYPTO', label: 'Cripto' },
  { value: 'STOCKS', label: 'Stocks' },
  { value: 'MACRO', label: 'Macroeconomia' },
  { value: 'B3', label: 'B3' },
  { value: 'REGULATION', label: 'Regulação' },
] as const;

const CATEGORY_LABELS: Record<NewsCategory, string> = {
  CRYPTO: 'Cripto',
  STOCKS: 'Stocks',
  MACRO: 'Macroeconomia',
  B3: 'B3',
  REGULATION: 'Regulação',
};

export function getNewsCategoryLabel(category: NewsCategory): string {
  return CATEGORY_LABELS[category] ?? category;
}

export function isNewsCategory(raw: string | null | undefined): raw is NewsCategory {
  return (
    raw === 'CRYPTO' ||
    raw === 'STOCKS' ||
    raw === 'MACRO' ||
    raw === 'B3' ||
    raw === 'REGULATION'
  );
}

export interface FormattedNewsTimestamp {
  relative: string | null;
  absolute: string;
  isoUtc: string;
}

export function formatNewsPublishedAt(
  isoUtc: string | null | undefined,
  timezone = 'America/Sao_Paulo',
  nowMs: number = Date.now(),
): FormattedNewsTimestamp {
  const formatted = formatTimestampBrt(isoUtc, timezone);
  if (!isoUtc || !formatted.isoUtc) {
    return {
      relative: null,
      absolute: formatted.display,
      isoUtc: formatted.isoUtc,
    };
  }

  const parsedMs = Date.parse(isoUtc);
  if (Number.isNaN(parsedMs)) {
    return {
      relative: null,
      absolute: formatted.display,
      isoUtc: formatted.isoUtc,
    };
  }

  const diffSeconds = Math.floor((nowMs - parsedMs) / 1000);
  let relative: string | null = null;
  if (diffSeconds >= 0 && diffSeconds < 60) {
    relative = 'agora há pouco';
  } else if (diffSeconds >= 60 && diffSeconds < 3600) {
    const minutes = Math.floor(diffSeconds / 60);
    relative = `há ${minutes} min`;
  } else if (diffSeconds >= 3600 && diffSeconds < 86400) {
    const hours = Math.floor(diffSeconds / 3600);
    relative = `há ${hours} h`;
  }

  return {
    relative,
    absolute: formatted.display,
    isoUtc: formatted.isoUtc,
  };
}
