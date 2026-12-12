import { Activity, Layers, ShieldCheck } from 'lucide-react';
import { Link } from 'react-router';
import { useCurrency } from '@/app/providers/CurrencyContext';
import { usePrivacy } from '@/app/providers/PrivacyContext';
import { KpiStatRow } from '@/shared/components/KpiStatRow';
import { MarketSessionBadge } from '@/shared/components/MarketSessionBadge';
import { NonAdvisoryNotice } from '@/shared/components/NonAdvisoryNotice';
import { buildAssetRoute } from '@/shared/utils/quoteLink';

export default function PortfolioPage() {
  const { currency } = useCurrency();
  const { privacyMode } = usePrivacy();

  const kpiItems = [
    {
      id: 'patrimonio',
      label: `Patrimônio consolidado (${currency})`,
      value: '0.00',
      valueKind: 'currency' as const,
      currency,
      helperText: 'Sem limite de ativos',
    },
    {
      id: 'pnl',
      label: 'Resultado acumulado',
      value: '0.00',
      valueKind: 'currency' as const,
      currency,
      deltaPct: '0.00',
    },
    {
      id: 'ativos',
      label: 'Ativos acompanhados',
      value: '0',
      valueKind: 'raw' as const,
      helperText: 'Cripto, EUA e B3',
    },
    {
      id: 'moeda',
      label: 'Moeda de referência ativa',
      value: currency,
      valueKind: 'raw' as const,
      helperText: '0% redirecionamento BRL',
    },
  ];

  return (
    <div className="space-y-6">
      <div className="flex flex-wrap items-center justify-between gap-4">
        <div className="space-y-1">
          <h1 className="m-0 text-[22px] font-semibold tracking-[-0.025em] text-ink">
            Portfólio
          </h1>
          <p className="m-0 text-[14px] text-muted">
            Visão consolidada em acesso aberto irrestrito, com cálculo de Custo Médio Proporcional em{' '}
            <span className="tabular-nums-mono font-medium text-ink">{currency}</span>.
          </p>
        </div>

        <div className="flex flex-wrap items-center gap-2">
          <MarketSessionBadge session="CRYPTO_24_7" />
          <span className="inline-flex items-center gap-1.5 rounded-[var(--radius-control)] border border-line bg-surface px-3 py-1 text-[13px] text-muted">
            <ShieldCheck className="h-4 w-4 text-info" strokeWidth={1.5} aria-hidden="true" />
            <span>Acesso irrestrito</span>
          </span>
        </div>
      </div>

      <KpiStatRow items={kpiItems} privacyMode={privacyMode} />

      <section
        aria-label="Atalhos analíticos"
        className="panel-surface grid gap-4 p-5 sm:grid-cols-2 lg:grid-cols-3"
      >
        <div className="space-y-2 rounded-[var(--radius-control)] border border-line bg-elevated p-4">
          <div className="flex items-center gap-2 text-ink">
            <Activity className="h-4 w-4 text-action-strong" strokeWidth={1.5} aria-hidden="true" />
            <h2 className="m-0 text-[16px] font-semibold">Radar &amp; Indicadores</h2>
          </div>
          <p className="m-0 text-[14px] leading-relaxed text-muted">
            Acompanhe o Top 250 Cripto em {currency} sem redirecionamento acidental para pares locais.
          </p>
          <Link
            to={buildAssetRoute('BTC', 'CRYPTO', currency)}
            className="btn btn--secondary mt-2 no-underline"
          >
            Abrir BTC/{currency} no Radar
          </Link>
        </div>

        <div className="space-y-2 rounded-[var(--radius-control)] border border-line bg-elevated p-4">
          <div className="flex items-center gap-2 text-ink">
            <Layers className="h-4 w-4 text-info" strokeWidth={1.5} aria-hidden="true" />
            <h2 className="m-0 text-[16px] font-semibold">Inteligência Social &amp; Notícias</h2>
          </div>
          <p className="m-0 text-[14px] leading-relaxed text-muted">
            Consulte engajamento comunitário e notícias curadas macro &amp; cripto em ciclo de 30 min.
          </p>
          <div className="flex flex-wrap gap-2 pt-2">
            <Link to="/social" className="btn btn--secondary no-underline">
              Abrir Social
            </Link>
            <Link to="/monitor/news" className="btn btn--secondary no-underline">
              Abrir Notícias
            </Link>
          </div>
        </div>

        <div className="space-y-2 rounded-[var(--radius-control)] border border-line bg-elevated p-4">
          <div className="flex items-center gap-2 text-ink">
            <ShieldCheck className="h-4 w-4 text-info" strokeWidth={1.5} aria-hidden="true" />
            <h2 className="m-0 text-[16px] font-semibold">Deep Chart</h2>
          </div>
          <p className="m-0 text-[14px] leading-relaxed text-muted">
            Envie capturas PNG, JPEG ou WebP (até 10 MB) para leitura técnica estruturada sob demanda.
          </p>
          <Link to="/deep-chart" className="btn btn--primary mt-2 no-underline">
            Analisar gráfico
          </Link>
        </div>
      </section>

      <NonAdvisoryNotice variant="banner" />
    </div>
  );
}
