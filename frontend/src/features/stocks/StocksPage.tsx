import { useParams, useSearchParams } from 'react-router';
import { useCurrency } from '@/app/providers/CurrencyContext';
import { MarketSessionBadge } from '@/shared/components/MarketSessionBadge';
import { NonAdvisoryNotice } from '@/shared/components/NonAdvisoryNotice';
import { normalizeCurrencyCode } from '@/shared/utils/quoteLink';

export default function StocksPage() {
  const { currency } = useCurrency();

  return (
    <div className="space-y-6">
      <div className="flex flex-wrap items-center justify-between gap-3">
        <div className="space-y-1">
          <h1 className="m-0 text-[22px] font-semibold tracking-[-0.025em] text-ink">Stocks</h1>
          <p className="m-0 text-[14px] text-muted">
            Inteligência fundamentalista, insiders, ETFs e fundos 13F de ações dos EUA em{' '}
            <span className="tabular-nums-mono font-semibold text-ink">{currency}</span>.
          </p>
        </div>
        <MarketSessionBadge session="NYSE_CLOSED" />
      </div>

      <section className="panel-surface space-y-2 p-6">
        <h2 className="m-0 text-[18px] font-semibold text-ink">Top 200 Ações EUA</h2>
        <p className="m-0 max-w-[65ch] text-[14px] leading-relaxed text-muted">
          Base conectada ao Shell da plataforma e pronta para os dados do módulo Stocks (`004`).
        </p>
      </section>

      <NonAdvisoryNotice variant="banner" />
    </div>
  );
}

export function StockDetailPage() {
  const { symbol } = useParams<{ symbol: string }>();
  const [searchParams] = useSearchParams();
  const { currency } = useCurrency();
  const cleanSymbol = (symbol ?? 'NVDA').toUpperCase();
  const quote = normalizeCurrencyCode(searchParams.get('quote') ?? currency);

  return (
    <div className="space-y-6">
      <div className="flex flex-wrap items-center justify-between gap-3">
        <div className="space-y-1">
          <h1 className="m-0 text-[22px] font-semibold tracking-[-0.025em] text-ink">
            {cleanSymbol} · Cotação em {quote}
          </h1>
          <p className="m-0 text-[14px] text-muted">
            Detalhamento de ativo EUA com moeda preservada ({quote}).
          </p>
        </div>
        <MarketSessionBadge session="NYSE_CLOSED" />
      </div>

      <NonAdvisoryNotice variant="banner" />
    </div>
  );
}
