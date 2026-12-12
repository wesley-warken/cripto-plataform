import { useSearchParams } from 'react-router';
import { useCurrency } from '@/app/providers/CurrencyContext';
import { MarketSessionBadge } from '@/shared/components/MarketSessionBadge';
import { NonAdvisoryNotice } from '@/shared/components/NonAdvisoryNotice';
import { normalizeCurrencyCode } from '@/shared/utils/quoteLink';

export default function BubblePage() {
  const [searchParams] = useSearchParams();
  const { currency } = useCurrency();
  const market = searchParams.get('market')?.toUpperCase() ?? 'CRYPTO';
  const symbol = searchParams.get('symbol')?.toUpperCase() ?? null;
  const quote = normalizeCurrencyCode(searchParams.get('quote') ?? currency);

  return (
    <div className="space-y-6">
      <div className="flex flex-wrap items-center justify-between gap-3">
        <div className="space-y-1">
          <h1 className="m-0 text-[22px] font-semibold tracking-[-0.025em] text-ink">Bubble</h1>
          <p className="m-0 text-[14px] text-muted">
            Mapa visual de calor para Cripto Top 250, EUA Top 200 e B3 Top 100 · Mercado: {market}
            {symbol ? ` · Foco: ${symbol}/${quote}` : ''}.
          </p>
        </div>
        <MarketSessionBadge session={market === 'B3' ? 'B3_CLOSED' : 'CRYPTO_24_7'} />
      </div>

      <NonAdvisoryNotice variant="banner" />
    </div>
  );
}
