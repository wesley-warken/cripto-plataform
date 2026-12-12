import { ExternalLink } from 'lucide-react';
import type { ReactNode } from 'react';
import { cn } from '@/shared/utils/cn';

export function isSafeHttpsUrl(rawUrl: string | null | undefined): boolean {
  if (!rawUrl || typeof rawUrl !== 'string') {
    return false;
  }
  try {
    const parsed = new URL(rawUrl.trim());
    return parsed.protocol === 'https:';
  } catch {
    return false;
  }
}

export interface SafeExternalLinkProps {
  href: string;
  children: ReactNode;
  className?: string;
  showExternalHint?: boolean;
  externalLabel?: string;
  ariaLabel?: string;
}

export function SafeExternalLink({
  href,
  children,
  className,
  showExternalHint = false,
  externalLabel = 'Fonte externa',
  ariaLabel,
}: SafeExternalLinkProps) {
  if (!isSafeHttpsUrl(href)) {
    return (
      <span
        className={cn('inline-flex items-center gap-1.5 text-[14px] text-muted', className)}
        title="Link externo indisponível"
      >
        {children}
      </span>
    );
  }

  return (
    <a
      href={href.trim()}
      target="_blank"
      rel="noopener noreferrer"
      aria-label={ariaLabel}
      className={cn(
        'inline-flex items-center gap-1.5 text-[14px] font-medium text-action-strong transition-colors hover:text-action-hover hover:underline',
        className,
      )}
    >
      <span>{children}</span>
      {showExternalHint ? (
        <span className="rounded-[var(--radius-control)] border border-line bg-surface px-1.5 py-0.5 text-[13px] font-normal text-muted">
          {externalLabel}
        </span>
      ) : null}
      <ExternalLink className="h-3.5 w-3.5 shrink-0" strokeWidth={1.5} aria-hidden="true" />
    </a>
  );
}
