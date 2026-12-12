import type { CurrencyCode, DecimalString } from '@/shared/api/types';

export const PRIVACY_MASK = '••••••';

const DECIMAL_PATTERN = /^([+-])?(\d+)(?:\.(\d+))?$/;

interface ParsedDecimal {
  negative: boolean;
  integerPart: string;
  fractionPart: string;
  isZero: boolean;
}

function parseExactDecimal(value: DecimalString | null | undefined): ParsedDecimal | null {
  if (typeof value !== 'string') {
    return null;
  }
  const trimmed = value.trim();
  const match = DECIMAL_PATTERN.exec(trimmed);
  if (!match) {
    return null;
  }
  const sign = match[1] ?? '';
  const rawInt = match[2].replace(/^0+(?=\d)/, '');
  const rawFrac = match[3] ?? '';
  const isZero = /^0+$/.test(rawInt) && /^0*$/.test(rawFrac);
  return {
    negative: sign === '-' && !isZero,
    integerPart: rawInt,
    fractionPart: rawFrac,
    isZero,
  };
}

/**
 * Pure string-based HALF_EVEN rounding without converting to IEEE-754 Number (zero float drift).
 */
function roundFractionHalfEven(
  integerPart: string,
  fractionPart: string,
  scale: number,
): { integerPart: string; fractionPart: string } {
  if (scale <= 0) {
    return { integerPart, fractionPart: '' };
  }
  if (fractionPart.length <= scale) {
    return {
      integerPart,
      fractionPart: fractionPart.padEnd(scale, '0'),
    };
  }

  const kept = fractionPart.slice(0, scale);
  const nextDigit = fractionPart.charCodeAt(scale) - 48;
  const remainder = fractionPart.slice(scale + 1);
  const hasNonZeroRemainder = /[1-9]/.test(remainder);

  let shouldRoundUp = false;
  if (nextDigit > 5) {
    shouldRoundUp = true;
  } else if (nextDigit === 5) {
    if (hasNonZeroRemainder) {
      shouldRoundUp = true;
    } else {
      const lastKeptDigit = kept.charCodeAt(kept.length - 1) - 48;
      shouldRoundUp = lastKeptDigit % 2 === 1;
    }
  }

  if (!shouldRoundUp) {
    return { integerPart, fractionPart: kept };
  }

  const combinedDigits = `${integerPart}${kept}`.split('').map((d) => d.charCodeAt(0) - 48);
  let carry = 1;
  for (let i = combinedDigits.length - 1; i >= 0 && carry > 0; i -= 1) {
    const sum = combinedDigits[i] + carry;
    if (sum >= 10) {
      combinedDigits[i] = 0;
      carry = 1;
    } else {
      combinedDigits[i] = sum;
      carry = 0;
    }
  }
  if (carry > 0) {
    combinedDigits.unshift(1);
  }

  const combinedStr = combinedDigits.join('');
  const splitIndex = combinedStr.length - scale;
  return {
    integerPart: combinedStr.slice(0, splitIndex) || '0',
    fractionPart: combinedStr.slice(splitIndex),
  };
}

function addGrouping(integerPart: string, separator: string): string {
  return integerPart.replace(/\B(?=(\d{3})+(?!\d))/g, separator);
}

/**
 * Adaptive scale from DESIGN.md §4.2:
 * >= 1.00 -> 2 decimals; 0.01–0.9999 -> 4 decimals; < 0.01 -> up to 8 significant decimals.
 */
function inferAdaptiveScale(parsed: ParsedDecimal): number {
  if (parsed.isZero) {
    return 2;
  }
  if (parsed.integerPart !== '0') {
    return 2;
  }
  const firstNonZeroIndex = parsed.fractionPart.search(/[1-9]/);
  if (firstNonZeroIndex === -1) {
    return 2;
  }
  if (firstNonZeroIndex <= 1) {
    return 4;
  }
  return Math.min(8, Math.max(4, firstNonZeroIndex + 4));
}

export function getDecimalDirection(
  value: DecimalString | null | undefined,
): 'up' | 'down' | 'flat' {
  const parsed = parseExactDecimal(value);
  if (!parsed || parsed.isZero) {
    return 'flat';
  }
  return parsed.negative ? 'down' : 'up';
}

export function formatExactDecimal(
  value: DecimalString | null | undefined,
  options: {
    scale?: number;
    showPlusSign?: boolean;
    locale?: 'pt-BR' | 'en-US';
    privacyMode?: boolean;
  } = {},
): string {
  if (options.privacyMode) {
    return PRIVACY_MASK;
  }
  const parsed = parseExactDecimal(value);
  if (!parsed) {
    return '—';
  }

  const locale = options.locale ?? 'pt-BR';
  const groupSep = locale === 'pt-BR' ? '.' : ',';
  const decimalSep = locale === 'pt-BR' ? ',' : '.';
  const targetScale = options.scale ?? inferAdaptiveScale(parsed);
  const rounded = roundFractionHalfEven(parsed.integerPart, parsed.fractionPart, targetScale);
  const groupedInt = addGrouping(rounded.integerPart, groupSep);
  const prefix = parsed.negative
    ? '−'
    : options.showPlusSign && !parsed.isZero
      ? '+'
      : '';

  if (targetScale <= 0 || rounded.fractionPart.length === 0) {
    return `${prefix}${groupedInt}`;
  }

  return `${prefix}${groupedInt}${decimalSep}${rounded.fractionPart}`;
}

const CURRENCY_PREFIX: Record<CurrencyCode, string> = {
  USD: 'US$ ',
  BRL: 'R$ ',
  EUR: '€ ',
};

export function formatExactCurrency(
  value: DecimalString | null | undefined,
  currency: CurrencyCode = 'USD',
  options: {
    scale?: number;
    showPlusSign?: boolean;
    privacyMode?: boolean;
  } = {},
): string {
  if (options.privacyMode) {
    return PRIVACY_MASK;
  }
  const parsed = parseExactDecimal(value);
  if (!parsed) {
    return '—';
  }
  const formattedNumber = formatExactDecimal(value, {
    scale: options.scale,
    showPlusSign: false,
    locale: 'pt-BR',
  });
  const withoutSign = formattedNumber.replace(/^−/, '');
  const sign = parsed.negative ? '−' : options.showPlusSign && !parsed.isZero ? '+' : '';
  return `${sign}${CURRENCY_PREFIX[currency]}${withoutSign}`;
}

export function formatExactPercent(
  value: DecimalString | null | undefined,
  options: {
    scale?: number;
    showPlusSign?: boolean;
    privacyMode?: boolean;
  } = {},
): string {
  if (options.privacyMode) {
    return PRIVACY_MASK;
  }
  const parsed = parseExactDecimal(value);
  if (!parsed) {
    return '—';
  }
  const formatted = formatExactDecimal(value, {
    scale: options.scale ?? 2,
    showPlusSign: options.showPlusSign ?? true,
    locale: 'pt-BR',
  });
  return `${formatted}%`;
}

export function formatIntegerCount(value: number | null | undefined): string {
  if (typeof value !== 'number' || !Number.isFinite(value)) {
    return '—';
  }
  return new Intl.NumberFormat('pt-BR', { maximumFractionDigits: 0 }).format(value);
}

export function formatTimestampBrt(
  isoUtc: string | null | undefined,
  timezone = 'America/Sao_Paulo',
): { display: string; isoUtc: string } {
  if (!isoUtc) {
    return { display: '—', isoUtc: '' };
  }
  const date = new Date(isoUtc);
  if (Number.isNaN(date.getTime())) {
    return { display: '—', isoUtc: '' };
  }
  try {
    const formatter = new Intl.DateTimeFormat('pt-BR', {
      timeZone: timezone,
      day: '2-digit',
      month: '2-digit',
      hour: '2-digit',
      minute: '2-digit',
    });
    const suffix = timezone === 'America/Sao_Paulo' ? ' BRT' : ` ${timezone}`;
    return {
      display: `${formatter.format(date)}${suffix}`,
      isoUtc: date.toISOString(),
    };
  } catch {
    return {
      display: date.toISOString().slice(0, 16).replace('T', ' ') + ' UTC',
      isoUtc: date.toISOString(),
    };
  }
}
