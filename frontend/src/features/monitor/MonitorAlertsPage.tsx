import { NonAdvisoryNotice } from '@/shared/components/NonAdvisoryNotice';

export default function MonitorAlertsPage() {
  return (
    <div className="space-y-6">
      <div className="space-y-1">
        <h1 className="m-0 text-[22px] font-semibold tracking-[-0.025em] text-ink">
          Monitor · Alertas
        </h1>
        <p className="m-0 text-[14px] text-muted">
          Feed cronológico em tempo real e regras personalizadas compostas (`AND`) do módulo `003`.
        </p>
      </div>

      <section className="panel-surface space-y-2 p-6">
        <h2 className="m-0 text-[18px] font-semibold text-ink">Central de alertas técnicos</h2>
        <p className="m-0 max-w-[65ch] text-[14px] leading-relaxed text-muted">
          Estrutura pronta para receber os filtros compostos e alertas de RSI, volume e tendência do
          módulo Monitor (`003`).
        </p>
      </section>

      <NonAdvisoryNotice variant="banner" />
    </div>
  );
}
