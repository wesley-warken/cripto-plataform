import { useLayoutEffect, useRef, type ReactNode } from 'react';
import { cn } from '@/shared/utils/cn';

export interface SlidingTabItem<T extends string> {
  id: T;
  label: string;
  icon?: ReactNode;
  badge?: string | number;
}

export interface SlidingTabsProps<T extends string> {
  items: ReadonlyArray<SlidingTabItem<T>>;
  activeId: T;
  onChange: (nextId: T) => void;
  ariaLabel: string;
  className?: string;
  compact?: boolean;
}

export function SlidingTabs<T extends string>({
  items,
  activeId,
  onChange,
  ariaLabel,
  className,
  compact = false,
}: SlidingTabsProps<T>) {
  const barRef = useRef<HTMLDivElement>(null);
  const pillRef = useRef<HTMLSpanElement>(null);
  const tabRefs = useRef<Record<string, HTMLButtonElement | null>>({});
  const initializedRef = useRef(false);

  useLayoutEffect(() => {
    const bar = barRef.current;
    const pill = pillRef.current;
    const activeButton = tabRefs.current[activeId];
    if (!bar || !pill || !activeButton) {
      return;
    }

    const left = activeButton.offsetLeft;
    const width = activeButton.offsetWidth;

    if (!initializedRef.current) {
      pill.style.transition = 'none';
      pill.style.width = `${width}px`;
      pill.style.transform = `translateX(${left}px)`;
      // Force reflow on mount to avoid sliding flash from x=0 (DESIGN.md §5.1)
      void pill.offsetWidth;
      pill.style.transition = '';
      initializedRef.current = true;
      return;
    }

    pill.style.width = `${width}px`;
    pill.style.transform = `translateX(${left}px)`;
  }, [activeId, items]);

  return (
    <div className={cn('w-full overflow-x-auto pb-1', className)}>
      <div
        ref={barRef}
        role="tablist"
        aria-label={ariaLabel}
        className={cn(
          't-tabs inline-flex min-w-max items-center gap-1 rounded-[var(--radius-panel)] border border-line bg-surface p-1',
        )}
      >
        <span
          ref={pillRef}
          aria-hidden="true"
          className={cn(
            't-tabs-pill rounded-[var(--radius-control)] border border-action/40 bg-action-tint',
            compact ? 'top-1 h-[34px]' : 'top-1 h-[36px]',
          )}
        />
        {items.map((item) => {
          const isActive = item.id === activeId;
          return (
            <button
              key={item.id}
              ref={(node) => {
                tabRefs.current[item.id] = node;
              }}
              type="button"
              role="tab"
              aria-selected={isActive}
              onClick={() => onChange(item.id)}
              className={cn(
                't-tab relative z-10 inline-flex shrink-0 items-center gap-1.5 whitespace-nowrap rounded-[var(--radius-control)] px-3 text-[13px] font-medium transition-colors',
                compact ? 'h-[34px]' : 'h-[36px]',
                isActive ? 'text-action-strong' : 'text-muted hover:text-ink',
              )}
            >
              {item.icon}
              <span>{item.label}</span>
              {item.badge !== undefined ? (
                <span className="tabular-nums-mono rounded-[var(--radius-control)] bg-elevated px-1.5 py-0.5 text-[13px] text-muted">
                  {item.badge}
                </span>
              ) : null}
            </button>
          );
        })}
      </div>
    </div>
  );
}
