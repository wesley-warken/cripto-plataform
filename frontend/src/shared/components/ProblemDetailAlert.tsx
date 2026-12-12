import { AlertCircle, X } from 'lucide-react';
import { useEffect, useState } from 'react';
import type { ProblemDetail } from '@/shared/api/types';
import { cn } from '@/shared/utils/cn';

export interface ProblemDetailAlertProps {
  problem: ProblemDetail | null | undefined;
  shakeKey?: number;
  onDismiss?: () => void;
  className?: string;
}

export function ProblemDetailAlert({
  problem,
  shakeKey = 0,
  onDismiss,
  className,
}: ProblemDetailAlertProps) {
  const [shaking, setShaking] = useState(false);

  useEffect(() => {
    if (!problem) {
      return;
    }
    setShaking(true);
    const timer = window.setTimeout(() => setShaking(false), 380);
    return () => window.clearTimeout(timer);
  }, [problem, shakeKey]);

  if (!problem) {
    return null;
  }

  return (
    <div
      role="alert"
      aria-live="assertive"
      className={cn(
        't-input-wrap is-error rounded-[var(--radius-panel)] border border-down/50 bg-surface p-4 text-ink',
        shaking && 'is-shaking',
        className,
      )}
    >
      <div className="flex items-start justify-between gap-3">
        <div className="flex items-start gap-3">
          <AlertCircle
            className="mt-0.5 h-5 w-5 shrink-0 text-down-text"
            strokeWidth={1.5}
            aria-hidden="true"
          />
          <div className="space-y-1.5">
            <p className="m-0 text-[15px] font-semibold text-ink">{problem.title}</p>
            <p className="t-error-msg m-0 text-[14px] leading-relaxed text-muted">
              {problem.detail}
            </p>

            {problem.violations && problem.violations.length > 0 ? (
              <ul className="mt-2 space-y-1 pl-4 text-[13px] text-down-text list-disc">
                {problem.violations.map((violation) => (
                  <li key={`${violation.field}-${violation.message}`}>
                    <span className="font-mono font-medium">{violation.field}:</span>{' '}
                    <span>{violation.message}</span>
                  </li>
                ))}
              </ul>
            ) : null}

            <p className="m-0 pt-1 font-mono text-[13px] text-muted">
              Código: {problem.code} · Ref: {problem.traceId}
            </p>
          </div>
        </div>

        {onDismiss ? (
          <button
            type="button"
            onClick={onDismiss}
            aria-label="Fechar aviso de erro"
            className="inline-flex h-9 w-9 shrink-0 items-center justify-center rounded-[var(--radius-control)] border border-transparent text-muted transition-colors hover:border-line-strong hover:bg-elevated hover:text-ink"
          >
            <X className="h-4 w-4" strokeWidth={1.5} aria-hidden="true" />
          </button>
        ) : null}
      </div>
    </div>
  );
}
