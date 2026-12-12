import { Users } from 'lucide-react';
import type { SocialInfluencerItem } from '@/shared/api/types';
import { SafeExternalLink } from '@/shared/components/SafeExternalLink';
import { formatExactDecimal, formatIntegerCount } from '@/shared/utils/decimalFormat';
import { formatSourceNetworkLabel } from './socialHelpers';

export interface InfluencerListProps {
  influencers: SocialInfluencerItem[];
  loading?: boolean;
  hasDegradedSources?: boolean;
}

export function InfluencerList({
  influencers,
  loading = false,
  hasDegradedSources = false,
}: InfluencerListProps) {
  if (loading) {
    return (
      <div className="space-y-2.5" aria-busy="true" aria-label="Carregando influenciadores públicos">
        {Array.from({ length: 3 }).map((_, idx) => (
          <div
            key={`influencer-skeleton-${idx}`}
            className="t-skel h-[92px] rounded-[var(--radius-panel)] border border-line bg-surface p-3.5"
          >
            <div className="t-skel-skeleton space-y-2.5 p-3.5">
              <div className="h-4 w-44 rounded-[var(--radius-control)] bg-elevated" />
              <div className="h-4 w-64 rounded-[var(--radius-control)] bg-elevated" />
            </div>
          </div>
        ))}
      </div>
    );
  }

  if (influencers.length === 0) {
    return (
      <div className="rounded-[var(--radius-panel)] border border-line bg-surface p-4 text-[14px] text-muted">
        <div className="flex items-start gap-3">
          <Users className="mt-0.5 h-4 w-4 shrink-0 text-muted" strokeWidth={1.5} aria-hidden="true" />
          <div className="space-y-1">
            <p className="m-0 font-medium text-ink">
              Nenhum influenciador público destacado neste ciclo
            </p>
            <p className="m-0 text-[13px] leading-relaxed text-muted">
              {hasDegradedSources
                ? 'As redes públicas gratuitas operacionais não registraram perfis públicos destacados para este ativo nesta janela, e fontes externas restritas permanecem isoladas.'
                : 'Nenhum perfil público atingiu o critério mínimo de alcance na última coleta de 30 minutos.'}
            </p>
          </div>
        </div>
      </div>
    );
  }

  return (
    <ul className="m-0 list-none space-y-2.5 p-0" aria-label="Lista de principais influenciadores públicos">
      {influencers.map((influencer) => (
        <li
          key={`${influencer.sourceNetwork}:${influencer.profileHandle}`}
          className="rounded-[var(--radius-panel)] border border-line bg-surface p-3.5 transition-colors hover:border-line-strong"
        >
          <div className="flex flex-wrap items-start justify-between gap-2">
            <div className="min-w-0 space-y-0.5">
              <SafeExternalLink
                href={influencer.profileUrl}
                showExternalHint
                externalLabel="Perfil externo"
                ariaLabel={`Abrir perfil externo de ${influencer.displayName} (${influencer.profileHandle})`}
                className="text-[14px] font-semibold"
              >
                {influencer.displayName}
              </SafeExternalLink>
              <p className="m-0 truncate font-mono text-[13px] text-muted">
                {influencer.profileHandle}
              </p>
            </div>

            <span className="rounded-[var(--radius-control)] border border-line bg-elevated px-2 py-0.5 text-[13px] font-medium text-muted">
              {formatSourceNetworkLabel(influencer.sourceNetwork)}
            </span>
          </div>

          <dl className="mt-3 grid grid-cols-2 gap-x-4 gap-y-2 border-t border-line pt-2.5 text-[13px] sm:grid-cols-4">
            <div className="text-right">
              <dt className="text-muted">Seguidores</dt>
              <dd className="tabular-nums-mono m-0 mt-0.5 text-right font-medium text-ink">
                {formatIntegerCount(influencer.followerCount)}
              </dd>
            </div>
            <div className="text-right">
              <dt className="text-muted">Interações</dt>
              <dd className="tabular-nums-mono m-0 mt-0.5 text-right font-medium text-ink">
                {formatIntegerCount(influencer.interactionTotal)}
              </dd>
            </div>
            <div className="text-right">
              <dt className="text-muted">Menções</dt>
              <dd className="tabular-nums-mono m-0 mt-0.5 text-right font-medium text-ink">
                {formatIntegerCount(influencer.mentionCount)}
              </dd>
            </div>
            <div className="text-right">
              <dt className="text-muted">Relevância</dt>
              <dd className="tabular-nums-mono m-0 mt-0.5 text-right font-semibold text-action-strong">
                {formatExactDecimal(influencer.relevanceScore, { scale: 2 })}
              </dd>
            </div>
          </dl>
        </li>
      ))}
    </ul>
  );
}
