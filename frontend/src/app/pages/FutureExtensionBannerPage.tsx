import { ArrowLeft, Compass, Newspaper } from 'lucide-react';
import { Link } from 'react-router';
import { NonAdvisoryNotice } from '@/shared/components/NonAdvisoryNotice';

export interface FutureExtensionBannerPageProps {
  title: string;
  description: string;
  plannedScope: string;
}

export function FutureExtensionBannerPage({
  title,
  description,
  plannedScope,
}: FutureExtensionBannerPageProps) {
  return (
    <section aria-labelledby="future-extension-heading" className="mx-auto max-w-3xl space-y-6 py-4">
      <div className="panel-surface space-y-5 p-6 sm:p-8">
        <div className="flex flex-wrap items-center justify-between gap-3">
          <div className="flex items-center gap-3">
            <span className="inline-flex h-10 w-10 items-center justify-center rounded-[var(--radius-control)] border border-info/35 bg-info-tint text-info-text">
              <Compass className="h-5 w-5" strokeWidth={1.5} aria-hidden="true" />
            </span>
            <h1
              id="future-extension-heading"
              className="m-0 text-[22px] font-semibold tracking-[-0.025em] text-ink"
            >
              {title}
            </h1>
          </div>

          <span className="rounded-[var(--radius-control)] border border-info/35 bg-info-tint px-3 py-1 text-[13px] font-medium text-info-text">
            Disponibilidade futura
          </span>
        </div>

        <p className="m-0 max-w-[65ch] text-[16px] leading-[1.55] text-ink">{description}</p>
        <p className="m-0 max-w-[65ch] text-[14px] leading-relaxed text-muted">{plannedScope}</p>

        <div className="flex flex-wrap items-center gap-3 pt-2">
          <Link to="/portfolio" className="btn btn--primary no-underline">
            <ArrowLeft className="h-4 w-4" strokeWidth={1.5} aria-hidden="true" />
            <span>Voltar ao Portfólio</span>
          </Link>
          <Link to="/monitor/news" className="btn btn--secondary no-underline">
            <Newspaper className="h-4 w-4" strokeWidth={1.5} aria-hidden="true" />
            <span>Abrir Notícias</span>
          </Link>
        </div>
      </div>

      <NonAdvisoryNotice variant="banner" />
    </section>
  );
}
