import { DEFAULT_NON_ADVISORY_NOTICE, NonAdvisoryNotice } from '@/shared/components/NonAdvisoryNotice';

export interface GlobalNonAdvisoryFooterProps {
  notice?: string;
}

export function GlobalNonAdvisoryFooter({
  notice = DEFAULT_NON_ADVISORY_NOTICE,
}: GlobalNonAdvisoryFooterProps) {
  return (
    <footer className="mt-auto border-t border-line bg-surface">
      <div className="wrap flex flex-col gap-3 py-5 sm:flex-row sm:items-center sm:justify-between">
        <NonAdvisoryNotice message={notice} variant="footer" className="max-w-3xl" />

        <div className="flex shrink-0 items-center gap-2 font-mono text-[13px] text-muted">
          <span>BitKryn</span>
          <span aria-hidden="true">·</span>
          <span>Kr 36</span>
          <span aria-hidden="true">·</span>
          <span>Não-custodial</span>
        </div>
      </div>
    </footer>
  );
}
