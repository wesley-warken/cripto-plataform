import { QuotaRetryBanner as SharedQuotaRetryBanner } from '@/shared/components/QuotaRetryBanner';

export interface DeepChartQuotaRetryBannerProps {
  status: number;
  title?: string;
  detail: string;
  retryAfterSeconds?: number | null;
  onRetry: () => void;
  isRetrying?: boolean;
  className?: string;
}

export function QuotaRetryBanner({
  status,
  title,
  detail,
  retryAfterSeconds,
  onRetry,
  isRetrying = false,
  className,
}: DeepChartQuotaRetryBannerProps) {
  const resolvedTitle =
    title ??
    (status === 429
      ? 'Limite temporário de requisições atingido'
      : 'Limite temporário da IA gratuita atingido');

  return (
    <SharedQuotaRetryBanner
      title={resolvedTitle}
      detail={detail}
      retryAfterSeconds={retryAfterSeconds}
      onRetry={onRetry}
      isRetrying={isRetrying}
      className={className}
    />
  );
}
