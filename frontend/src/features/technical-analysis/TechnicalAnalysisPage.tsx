import { NonAdvisoryNotice } from '@/shared/components/NonAdvisoryNotice';

export default function TechnicalAnalysisPage() {
  return (
    <div className="space-y-6">
      <div className="space-y-1">
        <h1 className="m-0 text-[22px] font-semibold tracking-[-0.025em] text-ink">
          Análise Técnica
        </h1>
        <p className="m-0 text-[14px] text-muted">
          Lote diário determinístico (`07:00 BRT`) com Pivot Points S1–S3/R1–R3 e Supertrend (`006`).
        </p>
      </div>

      <NonAdvisoryNotice variant="banner" />
    </div>
  );
}
