import { useSearchParams } from 'react-router';
import { useCurrency } from '@/app/providers/CurrencyContext';
import { MarketSessionBadge } from '@/shared/components/MarketSessionBadge';
import { NonAdvisoryNotice } from '@/shared/components/NonAdvisoryNotice';
import { normalizeCurrencyCode } from '@/shared/utils/quoteLink';

export default function RadarPage() {
  const [searchParams] = useSearchParams();
  const { currency } = useCurrency();
  const symbol = searchParams.get('symbol')?.toUpperCase() ?? null;
  const quote = normalizeCurrencyCode(searchParams.get('quote') ?? currency);

  return (
    <div className="space-y-6">
      <div className="flex flex-wrap items-center justify-between gap-3">
        <div className="space-y-1">
          <h1 className="m-0 text-[22px] font-semibold tracking-[-0.025em] text-ink">Radar</h1>
          <p className="m-0 text-[14px] text-muted">
            Indicadores técnicos do Top 250 Cripto na moeda de cotação{' '}
            <span className="tabular-nums-mono font-semibold text-ink">{quote}</span>.
          </p>
        </div>
        <MarketSessionBadge session="CRYPTO_24_7" />
      </div>

      <section className="panel-surface space-y-2 p-6">
        <h2 className="m-0 text-[18px] font-semibold text-ink">
          {symbol ? `Contexto selecionado: ${symbol}/${quote}` : 'Painel de Indicadores Cripto'}
        </h2>
        <p className="m-0 max-w-[65ch] text-[14px] leading-relaxed text-muted">
          As 13 sub-abas unificadas de indicadores (`Monitor`, `BTC vs Altcoins`, `Performance`,
          `Tendência`, `RSI`, `Stoch`, `Supertrend`, `Volume de Atenção`, `MACD Signal`,
          `Bollinger`, `SMA`, `EMA` e `Suportes e Resistências`) serão conectadas pelo módulo `002`.
        </p>
      </section>

      <NonAdvisoryNotice variant="banner" />
    </div>
  );
}
